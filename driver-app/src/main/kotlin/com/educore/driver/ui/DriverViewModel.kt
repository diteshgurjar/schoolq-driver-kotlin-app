package com.educore.driver.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.educore.core.model.AcademicSessionInfo
import com.educore.core.model.AppClientId
import com.educore.core.model.DeviceSessionInfo
import com.educore.core.model.NoticeItem
import com.educore.core.model.SchoolTenantInfo
import com.educore.core.model.SessionState
import com.educore.core.model.UserProfile
import com.educore.core.network.ApiClient
import com.educore.core.network.ApiResult
import com.educore.core.security.EncryptedTokenStore
import com.educore.core.security.InputValidator
import com.educore.driver.data.AssignedBusInfo
import com.educore.driver.data.AssignedStudentItem
import com.educore.driver.data.DriverDashboardBundle
import com.educore.driver.data.DriverExpenseItem
import com.educore.driver.data.DriverLeaveItem
import com.educore.driver.data.DriverRepository
import com.educore.driver.data.DriverSalarySlip
import com.educore.driver.data.RouteStopItem
import com.educore.driver.data.StudentLookupItem
import com.educore.driver.data.TripLogItem
import com.educore.driver.gps.DriverLocationService
import com.educore.driver.gps.GpsOfflineStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject

enum class DriverTab(val label: String) {
    COCKPIT("Cockpit"),
    STUDENTS("Students"),
    SAFETY("Safety"),
    PROFILE("Profile")
}

enum class GpsCaptureTarget { PICKUP, DROP }

data class StudentLocationEditorState(
    val isOpen: Boolean = false,
    val student: StudentLookupItem? = null,
    val selectedStopId: Int? = null,
    val pickupLatText: String = "",
    val pickupLngText: String = "",
    val pickupAddress: String = "",
    val dropLatText: String = "",
    val dropLngText: String = "",
    val dropAddress: String = "",
    val isCapturingGps: Boolean = false,
    val isSaving: Boolean = false
)

data class DriverUiState(
    val session: SessionState = SessionState(),
    val darkTheme: Boolean = false,
    val activeTab: DriverTab = DriverTab.COCKPIT,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val actionMessage: String? = null,
    val dashboard: DriverDashboardBundle = DriverDashboardBundle(),
    val students: List<AssignedStudentItem> = emptyList(),
    val manifestSearch: String = "",
    val showAssignSheet: Boolean = false,
    val lookupQuery: String = "",
    val lookupResults: List<StudentLookupItem> = emptyList(),
    val isSearchingLookup: Boolean = false,
    val locationEditor: StudentLocationEditorState = StudentLocationEditorState(),
    val showEndTripDialog: Boolean = false,
    val showLogoutBlockedDialog: Boolean = false,
    val expenses: List<DriverExpenseItem> = emptyList(),
    val leaves: List<DriverLeaveItem> = emptyList(),
    val salarySlips: List<DriverSalarySlip> = emptyList(),
    val notices: List<NoticeItem> = emptyList(),
    val sessions: List<DeviceSessionInfo> = emptyList()
)

class DriverViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application
    private val tokenStore = EncryptedTokenStore(app, AppClientId.DRIVER_APP)
    private val apiClient = ApiClient(AppClientId.DRIVER_APP, tokenStore) {
        DriverLocationService.stopTracking(app)
        _uiState.update { DriverUiState(darkTheme = tokenStore.isDarkTheme(), errorMessage = "Session expired. Sign in again.") }
    }
    private val repo = DriverRepository(apiClient)
    private val offlineStore = GpsOfflineStore(app)

    private val _uiState = MutableStateFlow(DriverUiState(darkTheme = tokenStore.isDarkTheme()))
    val uiState: StateFlow<DriverUiState> = _uiState.asStateFlow()
    val gpsTelemetry = DriverLocationService.state

    init {
        val restored = tokenStore.loadSessionSnapshot()
        if (restored != null) {
            if (restored.isDemoMode) {
                enterDemoMode()
            } else {
                _uiState.update { it.copy(session = restored) }
                DriverLocationService.ensureRecoveryIfActive(app)
                refreshAll()
            }
        } else {
            val savedUrl = tokenStore.getServerUrl().ifBlank { DEFAULT_SERVER_URL }
            _uiState.update { it.copy(session = SessionState(serverUrl = savedUrl)) }
        }
    }

    fun selectTab(tab: DriverTab) {
        _uiState.update { it.copy(activeTab = tab, errorMessage = null) }
    }

    fun toggleDarkTheme() {
        val next = !_uiState.value.darkTheme
        tokenStore.setDarkTheme(next)
        _uiState.update { it.copy(darkTheme = next) }
    }

    fun clearBanners() {
        _uiState.update { it.copy(errorMessage = null, actionMessage = null) }
    }

    fun updateManifestSearch(query: String) {
        _uiState.update { it.copy(manifestSearch = query) }
    }

    fun login(serverUrl: String, identifier: String, password: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val r = apiClient.login(serverUrl, identifier, password, portal = "driver")) {
                is ApiResult.Failure -> _uiState.update { it.copy(isLoading = false, errorMessage = r.message) }
                is ApiResult.Success -> {
                    _uiState.update { it.copy(isLoading = false, session = r.data, activeTab = DriverTab.COCKPIT) }
                    refreshAll()
                }
            }
        }
    }

    fun requestForgotOtp(serverUrl: String, identifier: String) {
        if (identifier.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Enter your Driver ID or registered mobile/email first.") }
            return
        }
        viewModelScope.launch {
            tokenStore.saveServerUrl(serverUrl)
            val body = JSONObject().put("identifier", identifier.trim()).put("portal", "staff")
            when (val r = apiClient.postJson("auth.php?action=forgot_otp", body)) {
                is ApiResult.Failure -> _uiState.update { it.copy(errorMessage = r.message) }
                is ApiResult.Success -> _uiState.update {
                    it.copy(actionMessage = r.data.optString("message", "OTP sent to registered email."))
                }
            }
        }
    }

    fun resetPasswordWithOtp(
        serverUrl: String,
        identifier: String,
        otp: String,
        newPassword: String,
        confirmPassword: String,
        onSuccess: () -> Unit
    ) {
        if (identifier.isBlank() || otp.trim().length != 6 || newPassword.length < 6 || newPassword != confirmPassword) {
            _uiState.update { it.copy(errorMessage = "Enter valid 6-digit OTP and matching 6+ character password.") }
            return
        }
        viewModelScope.launch {
            tokenStore.saveServerUrl(serverUrl)
            val body = JSONObject()
                .put("identifier", identifier.trim())
                .put("portal", "staff")
                .put("otp", otp.trim())
                .put("new_password", newPassword)
                .put("confirm_password", confirmPassword)
            when (val r = apiClient.postJson("auth.php?action=reset_with_otp", body)) {
                is ApiResult.Failure -> _uiState.update { it.copy(errorMessage = r.message) }
                is ApiResult.Success -> {
                    _uiState.update { it.copy(actionMessage = r.data.optString("message", "Password updated. Sign in now.")) }
                    onSuccess()
                }
            }
        }
    }

    fun refreshAll() {
        if (_uiState.value.session.isDemoMode) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val dash = repo.fetchDashboard()) {
                is ApiResult.Failure -> _uiState.update { it.copy(isLoading = false, errorMessage = dash.message) }
                is ApiResult.Success -> {
                    val bundle = dash.data
                    val busId = bundle.bus.id
                    val students = repo.fetchAssignedStudents(busId)
                    val expenses = repo.fetchExpenses(busId)
                    val leaves = repo.fetchLeaves()
                    val slips = repo.fetchSalarySlips()
                    val notices = repo.fetchNotices()
                    val sessions = repo.fetchSessions()
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            dashboard = bundle,
                            students = students,
                            expenses = expenses,
                            leaves = leaves,
                            salarySlips = slips,
                            notices = notices,
                            sessions = sessions
                        )
                    }
                    // Ensure foreground location tracking stays alive if server reports an active non-paused trip
                    if (bundle.bus.tripActive && !DriverLocationService.isTrackingPaused(app) && busId > 0) {
                        DriverLocationService.startTracking(
                            context = app,
                            busId = busId,
                            tripId = bundle.bus.activeTripId,
                            busNumber = bundle.bus.busNumber,
                            routeName = bundle.bus.routeName
                        )
                    }
                }
            }
        }
    }

    fun startTrip(tripType: String = "morning_pickup") {
        val bus = _uiState.value.dashboard.bus
        if (bus.id <= 0) {
            _uiState.update { it.copy(errorMessage = "No bus assigned to your driver account.") }
            return
        }
        if (_uiState.value.session.isDemoMode) {
            DriverLocationService.startTracking(app, bus.id, 901, bus.busNumber, bus.routeName)
            _uiState.update {
                it.copy(
                    dashboard = it.dashboard.copy(
                        bus = it.dashboard.bus.copy(tripActive = true, activeTripId = 901),
                        todayTripStatus = tripType
                    ),
                    actionMessage = "Demo trip started with battery-adaptive background GPS."
                )
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val r = repo.startTrip(bus.id, tripType)) {
                is ApiResult.Failure -> _uiState.update { it.copy(isLoading = false, errorMessage = r.message) }
                is ApiResult.Success -> {
                    DriverLocationService.startTracking(
                        context = app,
                        busId = bus.id,
                        tripId = r.data,
                        busNumber = bus.busNumber,
                        routeName = bus.routeName
                    )
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            dashboard = it.dashboard.copy(
                                bus = it.dashboard.bus.copy(tripActive = true, activeTripId = r.data),
                                todayTripStatus = tripType
                            ),
                            actionMessage = "Trip started · Background GPS continues even if minimized"
                        )
                    }
                    refreshAll()
                }
            }
        }
    }

    fun pauseOrResumeTrip() {
        val bus = _uiState.value.dashboard.bus
        if (!bus.tripActive) return
        val currentlyPaused = gpsTelemetry.value.isPaused || DriverLocationService.isTrackingPaused(app)
        if (_uiState.value.session.isDemoMode) {
            if (currentlyPaused) DriverLocationService.resumeTracking(app)
            else DriverLocationService.pauseTracking(app)
            _uiState.update { it.copy(actionMessage = if (currentlyPaused) "Demo trip resumed" else "Demo trip paused · GPS sleep mode") }
            return
        }
        viewModelScope.launch {
            val res = if (currentlyPaused) repo.resumeTrip(bus.id) else repo.pauseTrip(bus.id)
            when (res) {
                is ApiResult.Failure -> _uiState.update { it.copy(errorMessage = res.message) }
                is ApiResult.Success -> {
                    if (currentlyPaused) DriverLocationService.resumeTracking(app)
                    else DriverLocationService.pauseTracking(app)
                    _uiState.update { it.copy(actionMessage = if (currentlyPaused) "Trip resumed · GPS active" else "Trip paused · GPS sleeping") }
                }
            }
        }
    }

    fun requestEndTripConfirmation() {
        _uiState.update { it.copy(showEndTripDialog = true) }
    }

    fun dismissEndTripConfirmation() {
        _uiState.update { it.copy(showEndTripDialog = false) }
    }

    fun confirmEndTrip(atSchool: Boolean) {
        val bus = _uiState.value.dashboard.bus
        _uiState.update { it.copy(showEndTripDialog = false) }
        if (_uiState.value.session.isDemoMode) {
            DriverLocationService.stopTracking(app)
            _uiState.update {
                it.copy(
                    dashboard = it.dashboard.copy(
                        bus = it.dashboard.bus.copy(tripActive = false, activeTripId = 0),
                        todayTripStatus = if (atSchool) "at_school" else "idle"
                    ),
                    actionMessage = "Demo trip ended · GPS stopped"
                )
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val r = repo.endTrip(bus.id, atSchool)) {
                is ApiResult.Failure -> _uiState.update { it.copy(isLoading = false, errorMessage = r.message) }
                is ApiResult.Success -> {
                    DriverLocationService.stopTracking(app)
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            dashboard = it.dashboard.copy(
                                bus = it.dashboard.bus.copy(tripActive = false, activeTripId = 0),
                                todayTripStatus = if (atSchool) "at_school" else "idle"
                            ),
                            actionMessage = r.data
                        )
                    }
                    refreshAll()
                }
            }
        }
    }

    fun notifyStopReached(stop: RouteStopItem) {
        val bus = _uiState.value.dashboard.bus
        if (_uiState.value.session.isDemoMode) {
            _uiState.update { it.copy(actionMessage = "Demo: Families at ${stop.stopName} notified") }
            return
        }
        viewModelScope.launch {
            when (val r = repo.notifyStopReached(bus.id, stop.id)) {
                is ApiResult.Failure -> _uiState.update { it.copy(errorMessage = r.message) }
                is ApiResult.Success -> _uiState.update { it.copy(actionMessage = r.data) }
            }
        }
    }

    fun markStudentSafety(student: AssignedStudentItem, actionType: String, note: String = "") {
        val bus = _uiState.value.dashboard.bus
        if (_uiState.value.session.isDemoMode) {
            val mapped = when (actionType) {
                "pickup_ok" -> "boarded"
                "drop_ok" -> "dropped"
                "missing_student" -> "missing"
                else -> student.boardingStatus
            }
            _uiState.update { s ->
                s.copy(
                    students = s.students.map { if (it.studentId == student.studentId) it.copy(boardingStatus = mapped) else it },
                    actionMessage = "Demo: ${student.fullName} updated ($mapped)"
                )
            }
            return
        }
        val pos = gpsTelemetry.value
        viewModelScope.launch {
            when (val r = repo.triggerSafetyAction(bus.id, student.studentId, actionType, note, pos.lastLat, pos.lastLng)) {
                is ApiResult.Failure -> _uiState.update { it.copy(errorMessage = r.message) }
                is ApiResult.Success -> {
                    _uiState.update { it.copy(actionMessage = r.data) }
                    refreshAll()
                }
            }
        }
    }

    fun triggerEmergencyOrBreakdown(actionType: String, note: String) {
        val bus = _uiState.value.dashboard.bus
        if (_uiState.value.session.isDemoMode) {
            _uiState.update { it.copy(actionMessage = "Demo $actionType alert dispatched to Transport Office") }
            return
        }
        val pos = gpsTelemetry.value
        viewModelScope.launch {
            val lat = pos.lastLat ?: repo.getOneShotCurrentGps(app)?.first
            val lng = pos.lastLng ?: repo.getOneShotCurrentGps(app)?.second
            when (val r = repo.triggerSafetyAction(bus.id, null, actionType, note, lat, lng)) {
                is ApiResult.Failure -> _uiState.update { it.copy(errorMessage = r.message) }
                is ApiResult.Success -> _uiState.update { it.copy(actionMessage = r.data) }
            }
        }
    }

    // --- Admin Permission-Gated Student Pickup/Drop Location & Bus Assignment ---

    fun openAssignStudentSheet() {
        if (!_uiState.value.dashboard.bus.canAssignStudentLocation) {
            _uiState.update {
                it.copy(errorMessage = "Student pickup/drop location permission is disabled by School Admin for your bus.")
            }
            return
        }
        _uiState.update { it.copy(showAssignSheet = true, lookupQuery = "", lookupResults = emptyList()) }
        searchStudentsForAssignment("")
    }

    fun closeAssignStudentSheet() {
        _uiState.update { it.copy(showAssignSheet = false, locationEditor = StudentLocationEditorState()) }
    }

    fun searchStudentsForAssignment(query: String) {
        _uiState.update { it.copy(lookupQuery = query) }
        if (!_uiState.value.dashboard.bus.canAssignStudentLocation) return
        if (_uiState.value.session.isDemoMode) {
            val sample = listOf(
                StudentLookupItem(101, "ADM-2026-01", "1", "Aarav Sharma", "Class 8", "A", "9810001122", 1, "BUS-01", 1, "Sector 14 -> Campus", 1, "Sector 14 Chowk", 28.4611, 77.0312, "Sector 14 Gate", 28.4595, 77.0266, "Sunrise Campus Gate"),
                StudentLookupItem(102, "ADM-2026-04", "4", "Ananya Verma", "Class 6", "B", "9810002233", 0, "", 0, "", null, "", null, null, "", null, null, ""),
                StudentLookupItem(103, "ADM-2026-09", "9", "Vihaan Singh", "Class 5", "A", "9810003344", 0, "", 0, "", null, "", null, null, "", null, null, "")
            ).filter {
                query.isBlank() || it.fullName.contains(query, ignoreCase = true) ||
                    it.admissionNo.contains(query, ignoreCase = true) || it.parentPhone.contains(query)
            }
            _uiState.update { it.copy(lookupResults = sample, isSearchingLookup = false) }
            return
        }
        val busId = _uiState.value.dashboard.bus.id
        viewModelScope.launch {
            _uiState.update { it.copy(isSearchingLookup = true) }
            when (val r = repo.searchStudentsForAssignment(query, busId)) {
                is ApiResult.Failure -> _uiState.update { it.copy(isSearchingLookup = false, errorMessage = r.message) }
                is ApiResult.Success -> _uiState.update { it.copy(isSearchingLookup = false, lookupResults = r.data) }
            }
        }
    }

    fun openLocationEditor(student: StudentLookupItem) {
        val curGps = gpsTelemetry.value
        val defStop = student.stopId ?: _uiState.value.dashboard.stops.firstOrNull()?.id
        _uiState.update {
            it.copy(
                locationEditor = StudentLocationEditorState(
                    isOpen = true,
                    student = student,
                    selectedStopId = defStop,
                    pickupLatText = student.pickupLat?.toString() ?: curGps.lastLat?.toString().orEmpty(),
                    pickupLngText = student.pickupLng?.toString() ?: curGps.lastLng?.toString().orEmpty(),
                    pickupAddress = student.pickupAddress,
                    dropLatText = student.dropLat?.toString().orEmpty(),
                    dropLngText = student.dropLng?.toString().orEmpty(),
                    dropAddress = student.dropAddress
                )
            )
        }
    }

    fun openLocationEditorForAssigned(student: AssignedStudentItem) {
        if (!_uiState.value.dashboard.bus.canAssignStudentLocation) {
            _uiState.update { it.copy(errorMessage = "Student location edit permission is disabled by School Admin.") }
            return
        }
        val lookup = StudentLookupItem(
            studentId = student.studentId,
            admissionNo = student.admissionNo,
            fullName = student.fullName,
            className = student.className,
            sectionName = student.sectionName,
            parentPhone = student.parentPhone,
            busId = _uiState.value.dashboard.bus.id,
            busNumber = _uiState.value.dashboard.bus.busNumber,
            routeId = _uiState.value.dashboard.bus.routeId,
            routeName = _uiState.value.dashboard.bus.routeName,
            stopName = student.stopName,
            pickupLat = student.pickupLat,
            pickupLng = student.pickupLng,
            pickupAddress = student.pickupAddress,
            dropLat = student.dropLat,
            dropLng = student.dropLng,
            dropAddress = student.dropAddress
        )
        openLocationEditor(lookup)
    }

    fun closeLocationEditor() {
        _uiState.update { it.copy(locationEditor = StudentLocationEditorState()) }
    }

    fun updateLocationEditor(transform: (StudentLocationEditorState) -> StudentLocationEditorState) {
        _uiState.update { it.copy(locationEditor = transform(it.locationEditor)) }
    }

    fun captureCurrentGpsForEditor(target: GpsCaptureTarget) {
        if (_uiState.value.session.isDemoMode) {
            val demoLat = if (target == GpsCaptureTarget.PICKUP) "28.46241" else "28.45952"
            val demoLng = if (target == GpsCaptureTarget.PICKUP) "77.03185" else "77.02664"
            _uiState.update {
                val ed = it.locationEditor
                it.copy(
                    locationEditor = if (target == GpsCaptureTarget.PICKUP) {
                        ed.copy(pickupLatText = demoLat, pickupLngText = demoLng)
                    } else {
                        ed.copy(dropLatText = demoLat, dropLngText = demoLng)
                    },
                    actionMessage = "Demo current GPS captured for ${target.name.lowercase()}"
                )
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(locationEditor = it.locationEditor.copy(isCapturingGps = true)) }
            val coords = repo.getOneShotCurrentGps(app)
            if (coords == null) {
                // Fall back to active trip telemetry if fused one-shot returns null indoors
                val t = gpsTelemetry.value
                if (t.lastLat != null && t.lastLng != null) {
                    applyCapturedCoords(target, t.lastLat, t.lastLng)
                } else {
                    _uiState.update {
                        it.copy(
                            locationEditor = it.locationEditor.copy(isCapturingGps = false),
                            errorMessage = "Could not read GPS fix. Ensure Location/GPS is turned ON."
                        )
                    }
                }
            } else {
                applyCapturedCoords(target, coords.first, coords.second)
            }
        }
    }

    private fun applyCapturedCoords(target: GpsCaptureTarget, lat: Double, lng: Double) {
        val latStr = String.format(java.util.Locale.US, "%.6f", lat)
        val lngStr = String.format(java.util.Locale.US, "%.6f", lng)
        _uiState.update { s ->
            val ed = s.locationEditor
            s.copy(
                locationEditor = if (target == GpsCaptureTarget.PICKUP) {
                    ed.copy(isCapturingGps = false, pickupLatText = latStr, pickupLngText = lngStr)
                } else {
                    ed.copy(isCapturingGps = false, dropLatText = latStr, dropLngText = lngStr)
                },
                actionMessage = "${target.name.lowercase().replaceFirstChar { it.uppercase() }} GPS captured ($latStr, $lngStr)"
            )
        }
    }

    fun saveStudentLocationAssignment() {
        val ed = _uiState.value.locationEditor
        val student = ed.student ?: return
        val bus = _uiState.value.dashboard.bus

        val pLat = ed.pickupLatText.trim().toDoubleOrNull()
        val pLng = ed.pickupLngText.trim().toDoubleOrNull()
        val dLat = ed.dropLatText.trim().toDoubleOrNull()
        val dLng = ed.dropLngText.trim().toDoubleOrNull()

        val hasPickup = pLat != null && pLng != null && pLat in -90.0..90.0 && pLng in -180.0..180.0 && (pLat != 0.0 || pLng != 0.0)
        val hasDrop = dLat != null && dLng != null && dLat in -90.0..90.0 && dLng in -180.0..180.0 && (dLat != 0.0 || dLng != 0.0)

        if (!hasPickup && !hasDrop) {
            _uiState.update { it.copy(errorMessage = "Capture or enter valid Pickup GPS or Drop GPS coordinates first.") }
            return
        }

        if (_uiState.value.session.isDemoMode) {
            _uiState.update {
                it.copy(
                    locationEditor = StudentLocationEditorState(),
                    showAssignSheet = false,
                    actionMessage = "Demo: ${student.fullName} assigned to ${bus.busNumber} (${bus.routeName})"
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(locationEditor = it.locationEditor.copy(isSaving = true)) }
            when (
                val r = repo.assignStudentLocation(
                    studentId = student.studentId,
                    busId = bus.id,
                    stopId = ed.selectedStopId,
                    pickupLat = if (hasPickup) pLat else null,
                    pickupLng = if (hasPickup) pLng else null,
                    pickupAddress = ed.pickupAddress,
                    dropLat = if (hasDrop) dLat else null,
                    dropLng = if (hasDrop) dLng else null,
                    dropAddress = ed.dropAddress
                )
            ) {
                is ApiResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            locationEditor = it.locationEditor.copy(isSaving = false),
                            errorMessage = r.message
                        )
                    }
                }
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            locationEditor = StudentLocationEditorState(),
                            showAssignSheet = false,
                            actionMessage = r.data
                        )
                    }
                    refreshAll()
                }
            }
        }
    }

    // --- Driver Expenses & Leave ---

    fun addExpense(expenseType: String, amountText: String, litersText: String, odometerText: String, vendor: String, notes: String) {
        val bus = _uiState.value.dashboard.bus
        val amt = InputValidator.parsePositiveAmount(amountText)
        if (amt == null) {
            _uiState.update { it.copy(errorMessage = "Enter a valid expense amount greater than 0.") }
            return
        }
        val liters = litersText.trim().toDoubleOrNull()
        val odo = odometerText.trim().toIntOrNull()
        if (_uiState.value.session.isDemoMode) {
            _uiState.update { s ->
                val item = DriverExpenseItem(
                    id = s.expenses.size + 1,
                    category = expenseType,
                    title = vendor.ifBlank { expenseType.replaceFirstChar { it.uppercase() } },
                    amount = amt,
                    status = notes.ifBlank { "logged" },
                    createdAt = "Today"
                )
                s.copy(expenses = listOf(item) + s.expenses, actionMessage = "Demo expense logged")
            }
            return
        }
        viewModelScope.launch {
            when (val r = repo.addExpense(bus.id, expenseType, amt, liters, odo, vendor, notes)) {
                is ApiResult.Failure -> _uiState.update { it.copy(errorMessage = r.message) }
                is ApiResult.Success -> {
                    _uiState.update { it.copy(actionMessage = r.data) }
                    refreshAll()
                }
            }
        }
    }

    fun applyLeave(from: String, to: String, type: String, reason: String) {
        if (!InputValidator.isIsoDate(from) || !InputValidator.isIsoDate(to) || reason.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Enter valid YYYY-MM-DD dates and reason.") }
            return
        }
        if (_uiState.value.session.isDemoMode) {
            _uiState.update { it.copy(actionMessage = "Demo leave request saved") }
            return
        }
        viewModelScope.launch {
            when (val r = repo.applyLeave(from, to, type, reason)) {
                is ApiResult.Failure -> _uiState.update { it.copy(errorMessage = r.message) }
                is ApiResult.Success -> {
                    _uiState.update { it.copy(actionMessage = r.data) }
                    refreshAll()
                }
            }
        }
    }

    fun requestLogout() {
        val tripActive = _uiState.value.dashboard.bus.tripActive || gpsTelemetry.value.isTracking
        if (tripActive) {
            _uiState.update { it.copy(showLogoutBlockedDialog = true) }
        } else {
            signOutNow()
        }
    }

    fun dismissLogoutBlockedDialog() {
        _uiState.update { it.copy(showLogoutBlockedDialog = false) }
    }

    fun signOutNow() {
        _uiState.update { it.copy(showLogoutBlockedDialog = false) }
        DriverLocationService.clearPersistedTripState(app)
        DriverLocationService.stopTracking(app)
        offlineStore.clearAll()
        if (_uiState.value.session.isDemoMode) {
            tokenStore.clearSession()
            _uiState.value = DriverUiState(
                darkTheme = tokenStore.isDarkTheme(),
                session = SessionState(serverUrl = tokenStore.getServerUrl().ifBlank { DEFAULT_SERVER_URL })
            )
            return
        }
        viewModelScope.launch {
            apiClient.postJson("auth.php?action=logout", JSONObject())
            tokenStore.clearSession()
            _uiState.value = DriverUiState(
                darkTheme = tokenStore.isDarkTheme(),
                session = SessionState(serverUrl = tokenStore.getServerUrl().ifBlank { DEFAULT_SERVER_URL })
            )
        }
    }

    fun enterDemoMode() {
        val sampleSession = SessionState(
            isAuthenticated = true,
            isDemoMode = true,
            serverUrl = DEFAULT_SERVER_URL,
            user = UserProfile(
                id = 55,
                schoolId = 1,
                fullName = "Ramesh Yadav",
                role = "bus_driver",
                roleLabel = "Senior Bus Driver",
                employeeId = "DRV-007",
                designation = "Heavy Vehicle Driver",
                phone = "9811007788"
            ),
            school = SchoolTenantInfo(id = 1, name = "Sunrise International School", tagline = "Safe Fleet Operations"),
            activeSession = AcademicSessionInfo(id = 1, name = "2025-26")
        )
        tokenStore.saveSessionSnapshot(sampleSession)
        _uiState.update {
            it.copy(
                session = sampleSession,
                activeTab = DriverTab.COCKPIT,
                dashboard = DriverDashboardBundle(
                    bus = AssignedBusInfo(
                        id = 1,
                        busNumber = "BUS-01",
                        registrationNo = "DL-1PC-1234",
                        routeId = 1,
                        routeName = "Sector 14 -> School Campus",
                        tripActive = false,
                        currentSpeedKmh = 0.0,
                        canAssignStudentLocation = true
                    ),
                    totalStudents = 3,
                    todayTripStatus = "Idle",
                    checkInStatus = "present",
                    stops = listOf(
                        RouteStopItem(1, "Sector 14 Chowk", "07:20 AM", "02:35 PM", 28.4611, 77.0312, 1),
                        RouteStopItem(2, "Green Park Gate", "07:35 AM", "02:48 PM", 28.4650, 77.0280, 2),
                        RouteStopItem(3, "City Center Metro", "07:45 AM", "03:00 PM", 28.4602, 77.0271, 3)
                    ),
                    recentTrips = listOf(
                        TripLogItem(1, "morning_pickup", "completed", "Today 07:15 AM", "Today 08:05 AM", 14.2),
                        TripLogItem(2, "afternoon_drop", "completed", "Yesterday 02:25 PM", "Yesterday 03:20 PM", 14.6)
                    )
                ),
                students = listOf(
                    AssignedStudentItem(101, "ADM-2026-01", "Aarav Sharma", "Class 8", "A", "Sector 14 Chowk", "07:20 AM", "9810001122", "pending", 28.4611, 77.0312, "Near Metro Pillar 42"),
                    AssignedStudentItem(102, "ADM-2026-04", "Ananya Verma", "Class 6", "B", "Green Park Gate", "07:35 AM", "9810002233", "boarded", 28.4650, 77.0280, "B-Block Main Gate"),
                    AssignedStudentItem(103, "ADM-2026-09", "Vihaan Singh", "Class 5", "A", "City Center Metro", "07:45 AM", "9810003344", "pending")
                ),
                expenses = listOf(
                    DriverExpenseItem(1, "fuel", "HP Petrol Pump", 3200.0, "55L Diesel", "Today"),
                    DriverExpenseItem(2, "maintenance", "Tyre Alignment", 850.0, "Checked", "Yesterday")
                ),
                leaves = listOf(DriverLeaveItem(1, "Casual Leave", "2026-04-12", "2026-04-12", "Personal work", "approved")),
                salarySlips = listOf(DriverSalarySlip(1, 3, 2026, 24500.0, "paid")),
                notices = listOf(NoticeItem(1, "Fog Advisory", "Maintain speed below 40 km/h before 8:00 AM.", "staff", "Today 06:30 AM"))
            )
        }
    }

    companion object {
        const val DEFAULT_SERVER_URL = "https://schoolq-erp-api.onrender.com"
    }
}
