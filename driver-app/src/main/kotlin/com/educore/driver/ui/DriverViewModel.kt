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
import com.educore.core.security.optBoolSafe
import com.educore.core.security.optIntSafe
import com.educore.core.security.optStr
import com.educore.driver.data.AssignedBusInfo
import com.educore.driver.data.AssignedStudentItem
import com.educore.driver.data.DriverDashboardBundle
import com.educore.driver.data.DriverExpenseItem
import com.educore.driver.data.DriverLeaveItem
import com.educore.driver.data.DriverNotificationItem
import com.educore.driver.data.DriverProfileInfo
import com.educore.driver.data.DriverRepository
import com.educore.driver.data.DriverSalarySlip
import com.educore.driver.data.RoadNavigationRoute
import com.educore.driver.data.RouteStopItem
import com.educore.driver.data.SchoolBrandingInfo
import com.educore.driver.data.SchoolCampusInfo
import com.educore.driver.data.StudentLookupItem
import com.educore.driver.data.TripLogItem
import com.educore.driver.gps.DriverLocationService
import com.educore.driver.gps.GpsAdaptivePolicy
import com.educore.driver.gps.GpsOfflineStore
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject

import java.util.Calendar

enum class DriverTab(val label: String) {
    HOME("Home"),
    STUDENTS("Students"),
    HISTORY("History"),
    PROFILE("Profile")
}

enum class ShiftPeriod { MORNING, EVENING }

sealed class FaceScanRequest {
    data class DriverShiftStart(val tripType: String) : FaceScanRequest()
    data class StudentAssignScan(val student: StudentLookupItem) : FaceScanRequest()
}

enum class DriverSubPage(val title: String) {
    NONE(""),
    PICKUP_POINTS("Pickup Points"),
    DROP_POINTS("Drop Points"),
    TRIP_HISTORY("Trip History"),
    EMERGENCY("Emergency & Help"),
    NOTIFICATIONS("Notifications")
}

enum class LoginMode { WHATSAPP_OTP, PASSWORD }

enum class GpsCaptureTarget { PICKUP, DROP }

data class OtpAuthUiState(
    val step: Int = 1, // 1 = enter number, 2 = enter OTP
    val identifier: String = "",
    val channel: String = "whatsapp",
    val maskedTarget: String = "",
    val maskedEmail: String = "",
    val emailFallbackAvailable: Boolean = false,
    val cooldownSeconds: Int = 0,
    val isSending: Boolean = false,
    val isVerifying: Boolean = false,
    val error: String? = null,
    val info: String? = null
)

data class ForgotPasswordUiState(
    val isOpen: Boolean = false,
    val step: Int = 1, // 1 = identifier, 2 = otp, 3 = new password, 4 = success
    val identifier: String = "",
    val otp: String = "",
    val channel: String = "auto",
    val maskedTarget: String = "",
    val maskedEmail: String = "",
    val emailFallbackAvailable: Boolean = false,
    val cooldownSeconds: Int = 0,
    val isBusy: Boolean = false,
    val error: String? = null,
    val info: String? = null
)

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
    val isSaving: Boolean = false,
    val faceVerificationToken: String = ""
)

data class PendingStudentMark(
    val student: AssignedStudentItem,
    val actionType: String,
    val actionLabel: String
)

data class DriverUiState(
    val session: SessionState = SessionState(serverUrl = DriverViewModel.DEFAULT_SERVER_URL),
    val branding: SchoolBrandingInfo = SchoolBrandingInfo(),
    val loginMode: LoginMode = LoginMode.WHATSAPP_OTP,
    val rememberMe: Boolean = true,
    val rememberedIdentifier: String = "",
    val otpLogin: OtpAuthUiState = OtpAuthUiState(),
    val forgotPassword: ForgotPasswordUiState = ForgotPasswordUiState(),
    val darkTheme: Boolean = false,
    val pushAlertsEnabled: Boolean = true,
    val activeTab: DriverTab = DriverTab.HOME,
    val subPage: DriverSubPage = DriverSubPage.NONE,
    val currentShiftPeriod: ShiftPeriod = DriverViewModel.detectShiftPeriod(),
    val faceScanRequest: FaceScanRequest? = null,
    val faceScanVerifying: Boolean = false,
    val faceScanError: String? = null,
    val studentFaceWarning: String? = null,
    val isMapExpanded: Boolean = false,
    val markingStudentIds: Set<Int> = emptySet(),
    val pendingStudentMark: PendingStudentMark? = null,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val actionMessage: String? = null,
    val dashboard: DriverDashboardBundle = DriverDashboardBundle(),
    val students: List<AssignedStudentItem> = emptyList(),
    val manifestSearch: String = "",
    val selectedClassFilter: String = "All",
    val selectedStatusFilter: String = "All",
    val selectedStopForNav: RouteStopItem? = null,
    val roadRoute: RoadNavigationRoute? = null,
    val isRouting: Boolean = false,
    val autoFollowBus: Boolean = true,
    val isSatelliteMap: Boolean = false,
    val currentOneShotGps: Pair<Double, Double>? = null,
    val showAssignSheet: Boolean = false,
    val lookupQuery: String = "",
    val lookupResults: List<StudentLookupItem> = emptyList(),
    val isSearchingLookup: Boolean = false,
    val locationEditor: StudentLocationEditorState = StudentLocationEditorState(),
    val showEndTripDialog: Boolean = false,
    val showLogoutBlockedDialog: Boolean = false,
    val pendingOfflineActionCount: Int = 0,
    val expenses: List<DriverExpenseItem> = emptyList(),
    val leaves: List<DriverLeaveItem> = emptyList(),
    val salarySlips: List<DriverSalarySlip> = emptyList(),
    val notices: List<NoticeItem> = emptyList(),
    val notifications: List<DriverNotificationItem> = emptyList(),
    val unreadNotifications: Int = 0,
    val sessions: List<DeviceSessionInfo> = emptyList()
)

class DriverViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application
    private val tokenStore = EncryptedTokenStore(app, AppClientId.DRIVER_APP)
    private val offlineStore = GpsOfflineStore(app)
    private val apiClient = ApiClient(AppClientId.DRIVER_APP, tokenStore) {
        DriverLocationService.stopTracking(app)
        _uiState.update {
            DriverUiState(
                branding = it.branding,
                darkTheme = tokenStore.isDarkTheme(),
                pushAlertsEnabled = tokenStore.isPushAlertsEnabled(),
                rememberMe = tokenStore.isRememberMe(),
                rememberedIdentifier = tokenStore.getRememberedIdentifier(),
                errorMessage = "Session expired. Please sign in again."
            )
        }
    }
    private val repo = DriverRepository(apiClient, tokenStore, offlineStore)
    private val faceEngine = FaceDescriptorEngine(app)

    private val _uiState = MutableStateFlow(
        DriverUiState(
            darkTheme = tokenStore.isDarkTheme(),
            pushAlertsEnabled = tokenStore.isPushAlertsEnabled(),
            rememberMe = tokenStore.isRememberMe(),
            rememberedIdentifier = tokenStore.getRememberedIdentifier()
        )
    )
    val uiState: StateFlow<DriverUiState> = _uiState.asStateFlow()
    val gpsTelemetry = DriverLocationService.state

    private var otpTimerJob: Job? = null
    private var forgotTimerJob: Job? = null
    private var routeFetchJob: Job? = null
    private var lastRouteKey: String = ""

    init {
        val cleanedUrl = normalizeOrDefaultUrl(tokenStore.getServerUrl())
        tokenStore.saveServerUrl(cleanedUrl)

        val restored = tokenStore.loadSessionSnapshot()
        if (restored != null) {
            val fixedSession = restored.copy(serverUrl = cleanedUrl)
            if (fixedSession.isDemoMode) {
                enterDemoMode()
            } else {
                _uiState.update { it.copy(session = fixedSession) }
                DriverLocationService.ensureRecoveryIfActive(app)
                refreshAll()
            }
        } else {
            _uiState.update { it.copy(session = SessionState(serverUrl = cleanedUrl)) }
        }
        loadBranding(cleanedUrl)
        observeGpsForRouting()
    }

    private fun normalizeOrDefaultUrl(raw: String): String {
        val n = InputValidator.normalizeBaseUrl(raw)
        return if (n.isBlank() ||
            n.contains("your-school", ignoreCase = true) ||
            n.contains("yourschool", ignoreCase = true) ||
            n.contains("example.com", ignoreCase = true) ||
            n.contains("infinityfree", ignoreCase = true)
        ) {
            DEFAULT_SERVER_URL
        } else n
    }

    private fun loadBranding(serverUrl: String) {
        viewModelScope.launch {
            when (val r = repo.fetchBranding(serverUrl)) {
                is ApiResult.Success -> _uiState.update { it.copy(branding = r.data) }
                is ApiResult.Failure -> Unit
            }
        }
    }

    private fun observeGpsForRouting() {
        viewModelScope.launch {
            gpsTelemetry.collect { tele ->
                if (_uiState.value.session.isAuthenticated &&
                    _uiState.value.subPage == DriverSubPage.NONE &&
                    _uiState.value.activeTab == DriverTab.HOME
                ) {
                    val busLat = tele.lastLat ?: _uiState.value.currentOneShotGps?.first
                    val busLng = tele.lastLng ?: _uiState.value.currentOneShotGps?.second
                    val target = currentNextStopOrCampus()
                    if (busLat != null && busLng != null && target != null) {
                        val key = "%.3f,%.3f->%.4f,%.4f".format(busLat, busLng, target.first, target.second)
                        if (key != lastRouteKey) {
                            lastRouteKey = key
                            fetchRoadRoute(busLat, busLng, target.first, target.second)
                        }
                    }
                }
                if (tele.isOnline && _uiState.value.pendingOfflineActionCount > 0 && !_uiState.value.session.isDemoMode) {
                    val synced = repo.syncPendingOfflineActions()
                    if (synced > 0) {
                        _uiState.update { it.copy(pendingOfflineActionCount = offlineStore.pendingActionCount()) }
                    }
                }
            }
        }
    }

    fun selectTab(tab: DriverTab) {
        _uiState.update {
            it.copy(
                activeTab = tab,
                subPage = DriverSubPage.NONE,
                isMapExpanded = false,
                currentShiftPeriod = detectShiftPeriod(),
                errorMessage = null
            )
        }
        if (tab == DriverTab.HOME) {
            ensureCurrentGpsAndRoute()
        }
    }

    fun toggleMapExpanded(expanded: Boolean? = null) {
        _uiState.update { it.copy(isMapExpanded = expanded ?: !it.isMapExpanded) }
    }

    fun openSubPage(page: DriverSubPage) {
        _uiState.update { it.copy(subPage = page, errorMessage = null) }
        if (page == DriverSubPage.NOTIFICATIONS && !_uiState.value.session.isDemoMode) {
            viewModelScope.launch {
                val items = repo.fetchNotifications()
                _uiState.update {
                    it.copy(
                        notifications = items,
                        unreadNotifications = items.count { n -> !n.isRead }
                    )
                }
            }
        }
    }

    fun handleBackPress(): Boolean {
        val s = _uiState.value
        return when {
            s.faceScanRequest != null -> {
                _uiState.update { it.copy(faceScanRequest = null) }
                true
            }
            s.isMapExpanded -> {
                _uiState.update { it.copy(isMapExpanded = false) }
                true
            }
            s.locationEditor.isOpen -> {
                closeLocationEditor()
                true
            }
            s.showAssignSheet -> {
                closeAssignStudentSheet()
                true
            }
            s.subPage != DriverSubPage.NONE -> {
                _uiState.update { it.copy(subPage = DriverSubPage.NONE) }
                true
            }
            s.activeTab != DriverTab.HOME -> {
                _uiState.update { it.copy(activeTab = DriverTab.HOME) }
                true
            }
            else -> false
        }
    }

    fun setLoginMode(mode: LoginMode) {
        _uiState.update {
            it.copy(
                loginMode = mode,
                errorMessage = null,
                otpLogin = it.otpLogin.copy(error = null)
            )
        }
    }

    fun setRememberMe(remember: Boolean) {
        tokenStore.saveRememberedLogin(remember, _uiState.value.rememberedIdentifier)
        _uiState.update { it.copy(rememberMe = remember) }
    }

    fun toggleDarkTheme() {
        val next = !_uiState.value.darkTheme
        tokenStore.setDarkTheme(next)
        _uiState.update { it.copy(darkTheme = next) }
    }

    fun togglePushAlerts() {
        val next = !_uiState.value.pushAlertsEnabled
        tokenStore.setPushAlertsEnabled(next)
        _uiState.update { it.copy(pushAlertsEnabled = next, actionMessage = if (next) "Push alerts enabled" else "Push alerts muted") }
    }

    fun clearBanners() {
        _uiState.update { it.copy(errorMessage = null, actionMessage = null) }
    }

    fun updateManifestSearch(query: String) {
        _uiState.update { it.copy(manifestSearch = query) }
    }

    fun updateClassFilter(cls: String) {
        _uiState.update { it.copy(selectedClassFilter = cls) }
    }

    fun updateStatusFilter(status: String) {
        _uiState.update { it.copy(selectedStatusFilter = status) }
    }

    fun toggleAutoFollowBus() {
        _uiState.update { it.copy(autoFollowBus = !it.autoFollowBus) }
    }

    fun setAutoFollowBus(follow: Boolean) {
        _uiState.update { it.copy(autoFollowBus = follow) }
    }

    fun toggleSatelliteMap() {
        _uiState.update { it.copy(isSatelliteMap = !it.isSatelliteMap) }
    }

    // --- Authentication: ID + Password ---

    fun login(identifier: String, password: String) {
        val serverUrl = DEFAULT_SERVER_URL
        if (identifier.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Please enter your Driver ID, mobile, or email.") }
            return
        }
        if (password.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Please enter your password.") }
            return
        }
        if (_uiState.value.isLoading) return

        tokenStore.saveRememberedLogin(_uiState.value.rememberMe, identifier)
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, rememberedIdentifier = if (it.rememberMe) identifier.trim() else "") }
            when (val r = apiClient.login(serverUrl, identifier, password, portal = "driver")) {
                is ApiResult.Failure -> _uiState.update { it.copy(isLoading = false, errorMessage = r.message) }
                is ApiResult.Success -> {
                    _uiState.update { it.copy(isLoading = false, session = r.data, activeTab = DriverTab.HOME, subPage = DriverSubPage.NONE) }
                    refreshAll()
                }
            }
        }
    }

    // --- Authentication: WhatsApp OTP Login ---

    fun updateOtpMobile(mobile: String) {
        val digits = mobile.filter { it.isDigit() }.take(10)
        _uiState.update { it.copy(otpLogin = it.otpLogin.copy(identifier = digits, error = null)) }
    }

    fun backToOtpPhoneStep() {
        _uiState.update { it.copy(otpLogin = it.otpLogin.copy(step = 1, error = null, info = null)) }
    }

    fun sendWhatsAppLoginOtp(channel: String = "whatsapp") {
        val mobile = _uiState.value.otpLogin.identifier.trim()
        if (mobile.length < 10) {
            _uiState.update { it.copy(otpLogin = it.otpLogin.copy(error = "Enter a valid 10-digit WhatsApp mobile number.")) }
            return
        }
        if (_uiState.value.otpLogin.isSending) return
        viewModelScope.launch {
            _uiState.update { it.copy(otpLogin = it.otpLogin.copy(isSending = true, error = null, info = null)) }
            when (val r = repo.sendLoginOtp(DEFAULT_SERVER_URL, mobile, channel)) {
                is ApiResult.Success -> {
                    val res = r.data
                    _uiState.update {
                        it.copy(
                            otpLogin = it.otpLogin.copy(
                                isSending = false,
                                step = 2,
                                channel = res.channel,
                                maskedTarget = res.maskedTarget,
                                maskedEmail = res.maskedEmail,
                                emailFallbackAvailable = res.emailFallbackAvailable,
                                cooldownSeconds = res.cooldownSeconds.coerceAtLeast(30),
                                info = res.message,
                                error = null
                            )
                        )
                    }
                    startOtpCooldown(res.cooldownSeconds.coerceAtLeast(30))
                }
                is ApiResult.Failure -> {
                    val payload = r.payload
                    val notLinked = payload?.optBoolSafe("not_linked") == true || r.httpCode == 404
                    val emailAvail = payload?.optBoolSafe("email_fallback_available") == true
                    val maskedEmail = payload?.optStr("masked_email").orEmpty()
                    val cooldown = payload?.optIntSafe("cooldown") ?: 0
                    val msg = if (notLinked && channel == "whatsapp") {
                        "This WhatsApp number is not linked with your driver record. Please contact school administration."
                    } else r.message
                    _uiState.update {
                        it.copy(
                            otpLogin = it.otpLogin.copy(
                                isSending = false,
                                error = msg,
                                emailFallbackAvailable = emailAvail,
                                maskedEmail = maskedEmail,
                                cooldownSeconds = cooldown
                            )
                        )
                    }
                    if (cooldown > 0) startOtpCooldown(cooldown)
                }
            }
        }
    }

    fun verifyWhatsAppLoginOtp(otpCode: String) {
        val code = otpCode.filter { it.isDigit() }
        if (code.length != 6) {
            _uiState.update { it.copy(otpLogin = it.otpLogin.copy(error = "Enter the 6-digit OTP sent to you.")) }
            return
        }
        if (_uiState.value.otpLogin.isVerifying) return
        val mobile = _uiState.value.otpLogin.identifier.trim()
        viewModelScope.launch {
            _uiState.update { it.copy(otpLogin = it.otpLogin.copy(isVerifying = true, error = null)) }
            when (val r = apiClient.verifyLoginOtp(DEFAULT_SERVER_URL, mobile, code, portal = "driver")) {
                is ApiResult.Failure -> {
                    _uiState.update { it.copy(otpLogin = it.otpLogin.copy(isVerifying = false, error = r.message)) }
                }
                is ApiResult.Success -> {
                    otpTimerJob?.cancel()
                    _uiState.update {
                        it.copy(
                            session = r.data,
                            otpLogin = OtpAuthUiState(),
                            activeTab = DriverTab.HOME,
                            subPage = DriverSubPage.NONE
                        )
                    }
                    refreshAll()
                }
            }
        }
    }

    private fun startOtpCooldown(seconds: Int) {
        otpTimerJob?.cancel()
        otpTimerJob = viewModelScope.launch {
            var rem = seconds
            while (rem > 0) {
                delay(1000L)
                rem--
                _uiState.update { it.copy(otpLogin = it.otpLogin.copy(cooldownSeconds = rem)) }
            }
        }
    }

    // --- Forgot Password Flow ---

    fun openForgotPassword(prefill: String = "") {
        _uiState.update {
            it.copy(
                forgotPassword = ForgotPasswordUiState(
                    isOpen = true,
                    step = 1,
                    identifier = prefill.trim()
                )
            )
        }
    }

    fun closeForgotPassword() {
        forgotTimerJob?.cancel()
        _uiState.update { it.copy(forgotPassword = ForgotPasswordUiState()) }
    }

    fun sendForgotOtp(identifier: String, channel: String = "auto") {
        val clean = identifier.trim()
        if (clean.isBlank()) {
            _uiState.update { it.copy(forgotPassword = it.forgotPassword.copy(error = "Enter your registered mobile number, email, or Driver ID.")) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(forgotPassword = it.forgotPassword.copy(isBusy = true, identifier = clean, error = null)) }
            when (val r = repo.requestPasswordResetOtp(DEFAULT_SERVER_URL, clean, channel)) {
                is ApiResult.Success -> {
                    val res = r.data
                    _uiState.update {
                        it.copy(
                            forgotPassword = it.forgotPassword.copy(
                                isBusy = false,
                                step = 2,
                                channel = res.channel,
                                maskedTarget = res.maskedTarget,
                                maskedEmail = res.maskedEmail,
                                emailFallbackAvailable = res.emailFallbackAvailable,
                                cooldownSeconds = res.cooldownSeconds.coerceAtLeast(30),
                                info = res.message,
                                error = null
                            )
                        )
                    }
                    startForgotCooldown(res.cooldownSeconds.coerceAtLeast(30))
                }
                is ApiResult.Failure -> {
                    val payload = r.payload
                    val emailAvail = payload?.optBoolSafe("email_fallback_available") == true
                    val maskedEmail = payload?.optStr("masked_email").orEmpty()
                    val cooldown = payload?.optIntSafe("cooldown") ?: 0
                    _uiState.update {
                        it.copy(
                            forgotPassword = it.forgotPassword.copy(
                                isBusy = false,
                                error = r.message,
                                emailFallbackAvailable = emailAvail,
                                maskedEmail = maskedEmail,
                                cooldownSeconds = cooldown
                            )
                        )
                    }
                    if (cooldown > 0) startForgotCooldown(cooldown)
                }
            }
        }
    }

    fun verifyForgotOtpStep(otp: String) {
        val cleanOtp = otp.filter { it.isDigit() }
        if (cleanOtp.length != 6) {
            _uiState.update { it.copy(forgotPassword = it.forgotPassword.copy(error = "Enter the 6-digit verification code.")) }
            return
        }
        val id = _uiState.value.forgotPassword.identifier
        viewModelScope.launch {
            _uiState.update { it.copy(forgotPassword = it.forgotPassword.copy(isBusy = true, otp = cleanOtp, error = null)) }
            when (val r = repo.verifyResetOtp(DEFAULT_SERVER_URL, id, cleanOtp)) {
                is ApiResult.Failure -> _uiState.update { it.copy(forgotPassword = it.forgotPassword.copy(isBusy = false, error = r.message)) }
                is ApiResult.Success -> _uiState.update {
                    it.copy(forgotPassword = it.forgotPassword.copy(isBusy = false, step = 3, info = r.data, error = null))
                }
            }
        }
    }

    fun submitNewPasswordFromReset(newPassword: String, confirmPassword: String) {
        if (newPassword.length < 6) {
            _uiState.update { it.copy(forgotPassword = it.forgotPassword.copy(error = "Password must be at least 6 characters.")) }
            return
        }
        if (newPassword != confirmPassword) {
            _uiState.update { it.copy(forgotPassword = it.forgotPassword.copy(error = "Passwords do not match.")) }
            return
        }
        val fp = _uiState.value.forgotPassword
        viewModelScope.launch {
            _uiState.update { it.copy(forgotPassword = it.forgotPassword.copy(isBusy = true, error = null)) }
            when (val r = repo.resetPasswordWithOtp(DEFAULT_SERVER_URL, fp.identifier, fp.otp, newPassword, confirmPassword)) {
                is ApiResult.Failure -> _uiState.update { it.copy(forgotPassword = it.forgotPassword.copy(isBusy = false, error = r.message)) }
                is ApiResult.Success -> {
                    forgotTimerJob?.cancel()
                    _uiState.update {
                        it.copy(
                            forgotPassword = it.forgotPassword.copy(isBusy = false, step = 4, info = r.data, error = null),
                            actionMessage = r.data
                        )
                    }
                }
            }
        }
    }

    private fun startForgotCooldown(seconds: Int) {
        forgotTimerJob?.cancel()
        forgotTimerJob = viewModelScope.launch {
            var rem = seconds
            while (rem > 0) {
                delay(1000L)
                rem--
                _uiState.update { it.copy(forgotPassword = it.forgotPassword.copy(cooldownSeconds = rem)) }
            }
        }
    }

    fun changePassword(current: String, newPwd: String, confirmPwd: String, onSuccess: () -> Unit) {
        if (current.isBlank() || newPwd.length < 6 || newPwd != confirmPwd) {
            _uiState.update { it.copy(errorMessage = "Enter current password and matching 6+ character new password.") }
            return
        }
        if (_uiState.value.session.isDemoMode) {
            _uiState.update { it.copy(actionMessage = "Demo password updated") }
            onSuccess()
            return
        }
        viewModelScope.launch {
            when (val r = repo.changePassword(current, newPwd, confirmPwd)) {
                is ApiResult.Failure -> _uiState.update { it.copy(errorMessage = r.message) }
                is ApiResult.Success -> {
                    _uiState.update { it.copy(actionMessage = r.data) }
                    onSuccess()
                }
            }
        }
    }

    // --- Dashboard, Sync & Routing ---

    fun refreshAll() {
        if (_uiState.value.session.isDemoMode) return
        // Pre-warm offline face model engine immediately on dashboard load (0 server load)
        viewModelScope.launch { faceEngine.ensureInitialized() }
        viewModelScope.launch {
            val isFirstLoad = _uiState.value.dashboard.bus.id == 0
            _uiState.update { it.copy(isLoading = isFirstLoad, isRefreshing = !isFirstLoad, errorMessage = null) }
            repo.syncPendingOfflineActions()
            when (val dash = repo.fetchDashboard()) {
                is ApiResult.Failure -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        errorMessage = dash.message,
                        pendingOfflineActionCount = offlineStore.pendingActionCount()
                    )
                }
                is ApiResult.Success -> {
                    val bundle = dash.data
                    val busId = bundle.bus.id
                    val students = repo.fetchAssignedStudents(busId)
                    val notifications = if (!bundle.isCachedOffline) repo.fetchNotifications() else _uiState.value.notifications
                    val expenses = if (!bundle.isCachedOffline) repo.fetchExpenses(busId) else _uiState.value.expenses
                    val leaves = if (!bundle.isCachedOffline) repo.fetchLeaves() else _uiState.value.leaves
                    val slips = if (!bundle.isCachedOffline) repo.fetchSalarySlips() else _uiState.value.salarySlips
                    val notices = if (!bundle.isCachedOffline) repo.fetchNotices() else _uiState.value.notices
                    val sessions = if (!bundle.isCachedOffline) repo.fetchSessions() else _uiState.value.sessions
                    // Turn ON GPS only when an active shift/trip is running
                    val oneShot = if (bundle.bus.tripActive) repo.getOneShotCurrentGps(app) else null

                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            dashboard = bundle,
                            students = students,
                            notifications = notifications,
                            unreadNotifications = notifications.count { n -> !n.isRead },
                            expenses = expenses,
                            leaves = leaves,
                            salarySlips = slips,
                            notices = notices,
                            sessions = sessions,
                            currentOneShotGps = if (bundle.bus.tripActive) (oneShot ?: it.currentOneShotGps) else null,
                            pendingOfflineActionCount = offlineStore.pendingActionCount()
                        )
                    }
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

    fun markAllNotificationsRead() {
        _uiState.update { state ->
            state.copy(
                notifications = state.notifications.map { it.copy(isRead = true) },
                unreadNotifications = 0
            )
        }
        if (!_uiState.value.session.isDemoMode) {
            viewModelScope.launch { repo.markNotificationRead(all = true) }
        }
    }

    fun navigateToStop(stop: RouteStopItem) {
        _uiState.update {
            it.copy(
                selectedStopForNav = stop,
                activeTab = DriverTab.HOME,
                subPage = DriverSubPage.NONE,
                isMapExpanded = true,
                autoFollowBus = true
            )
        }
        ensureCurrentGpsAndRoute(explicitStop = stop)
    }

    private fun currentNextStopOrCampus(): Pair<Double, Double>? {
        val state = _uiState.value
        val selected = state.selectedStopForNav
        if (selected?.latitude != null && selected.longitude != null) {
            return selected.latitude to selected.longitude
        }
        val nextStop = state.dashboard.stops.firstOrNull { !it.completedToday && it.latitude != null && it.longitude != null }
            ?: state.dashboard.stops.firstOrNull { it.latitude != null && it.longitude != null }
        if (nextStop?.latitude != null && nextStop.longitude != null) {
            return nextStop.latitude to nextStop.longitude
        }
        val campus = state.dashboard.schoolCampus
        return campus.lat to campus.lng
    }

    fun ensureCurrentGpsAndRoute(explicitStop: RouteStopItem? = null) {
        if (!_uiState.value.dashboard.bus.tripActive) return
        viewModelScope.launch {
            val tele = gpsTelemetry.value
            val busPos = if (tele.lastLat != null && tele.lastLng != null) {
                tele.lastLat to tele.lastLng
            } else {
                val gps = repo.getOneShotCurrentGps(app)
                if (gps != null) {
                    _uiState.update { it.copy(currentOneShotGps = gps) }
                    gps
                } else {
                    val b = _uiState.value.dashboard.bus
                    if (b.currentLat != null && b.currentLng != null) b.currentLat to b.currentLng else null
                }
            }
            val target = if (explicitStop?.latitude != null && explicitStop.longitude != null) {
                explicitStop.latitude to explicitStop.longitude
            } else currentNextStopOrCampus()
            if (busPos != null && target != null) {
                fetchRoadRoute(busPos.first, busPos.second, target.first, target.second)
            }
        }
    }

    private fun fetchRoadRoute(fromLat: Double, fromLng: Double, toLat: Double, toLng: Double) {
        if (GpsAdaptivePolicy.haversineMeters(fromLat, fromLng, toLat, toLng) < 25.0) return
        routeFetchJob?.cancel()
        routeFetchJob = viewModelScope.launch {
            _uiState.update { it.copy(isRouting = true) }
            val route = repo.fetchRoadRoute(fromLat, fromLng, toLat, toLng)
            _uiState.update {
                it.copy(
                    isRouting = false,
                    roadRoute = route ?: it.roadRoute
                )
            }
        }
    }

    // --- Trip Controls with Time-Aware Shift + Driver Face Scan Verification ---

    fun requestShiftStartWithFaceScan(tripType: String) {
        val bus = _uiState.value.dashboard.bus
        if (bus.id <= 0) {
            _uiState.update { it.copy(errorMessage = "No bus assigned to your driver account.") }
            return
        }
        val period = detectShiftPeriod()
        _uiState.update { it.copy(currentShiftPeriod = period) }
        if (period == ShiftPeriod.MORNING && tripType != "morning_pickup") {
            _uiState.update { it.copy(errorMessage = "Evening shift can only be started after 12:00 PM.") }
            return
        }
        if (period == ShiftPeriod.EVENING && tripType != "afternoon_drop") {
            _uiState.update { it.copy(errorMessage = "Morning shift is only available before 12:00 PM.") }
            return
        }
        viewModelScope.launch { faceEngine.ensureInitialized() }
        _uiState.update {
            it.copy(
                faceScanRequest = FaceScanRequest.DriverShiftStart(tripType),
                faceScanError = null,
                faceScanVerifying = false,
                errorMessage = null
            )
        }
    }

    fun startStudentFaceScan(student: StudentLookupItem) {
        if (!_uiState.value.session.isDemoMode && !student.hasFaceSource) {
            _uiState.update {
                it.copy(
                    studentFaceWarning = "Warning: Student face is not enrolled! ${student.fullName} does not have an AI Face or Profile Photo in the School ERP. Please ask the School Admin to enroll their face or upload a photo before assigning a bus."
                )
            }
            return
        }
        viewModelScope.launch { faceEngine.ensureInitialized() }
        _uiState.update {
            it.copy(
                faceScanRequest = FaceScanRequest.StudentAssignScan(student),
                faceScanError = null,
                faceScanVerifying = false,
                studentFaceWarning = null,
                errorMessage = null
            )
        }
    }

    fun dismissStudentFaceWarning() {
        _uiState.update { it.copy(studentFaceWarning = null) }
    }

    fun obtainFaceEngineView(hostContext: android.content.Context): android.view.View {
        return faceEngine.acquireHostWebView(hostContext)
    }

    fun dismissFaceScan() {
        _uiState.update { it.copy(faceScanRequest = null, faceScanVerifying = false, faceScanError = null) }
    }

    fun clearFaceScanError() {
        _uiState.update { it.copy(faceScanError = null) }
    }

    fun submitCapturedFaceForVerification(jpegBytes: ByteArray) {
        val req = _uiState.value.faceScanRequest ?: return
        if (_uiState.value.faceScanVerifying) return
        val bus = _uiState.value.dashboard.bus

        if (_uiState.value.session.isDemoMode) {
            _uiState.update { it.copy(faceScanRequest = null, faceScanVerifying = false, faceScanError = null) }
            when (req) {
                is FaceScanRequest.DriverShiftStart -> startTrip(req.tripType, faceVerificationToken = "demo_token")
                is FaceScanRequest.StudentAssignScan -> openLocationEditor(req.student)
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(faceScanVerifying = true, faceScanError = null) }

            when (req) {
                is FaceScanRequest.DriverShiftStart -> {
                    val (liveOutcome, profileRes) = coroutineScope {
                        val extractJob = async { faceEngine.extractDescriptorDetailed(jpegBytes) }
                        val profileJob = async { repo.fetchDriverFaceProfile() }
                        extractJob.await() to profileJob.await()
                    }
                    val liveVec = when (liveOutcome) {
                        is FaceExtractOutcome.Success -> liveOutcome.descriptor
                        is FaceExtractOutcome.Failure -> {
                            _uiState.update { it.copy(faceScanVerifying = false, faceScanError = liveOutcome.reason) }
                            return@launch
                        }
                    }
                    if (profileRes is ApiResult.Failure) {
                        _uiState.update {
                            it.copy(
                                faceScanVerifying = false,
                                faceScanError = profileRes.message
                            )
                        }
                        return@launch
                    }
                    val profile = (profileRes as ApiResult.Success).data
                    if (!profile.hasAnyFaceSource) {
                        _uiState.update {
                            it.copy(
                                faceScanVerifying = false,
                                faceScanError = "Driver face is not enrolled in Attendance System! Ask School Admin to enroll your AI Face or upload Staff Photo."
                            )
                        }
                        return@launch
                    }

                    var refVec: List<Double>? = null
                    if (!profile.enrolledDescriptor && profile.referencePhotoUrl.isNotBlank()) {
                        val refBytes = repo.downloadPhotoBytes(profile.referencePhotoUrl)
                        if (refBytes == null) {
                            _uiState.update {
                                it.copy(
                                    faceScanVerifying = false,
                                    faceScanError = "Could not load your registered staff photo from server. Enroll your AI Face in Admin Attendance first."
                                )
                            }
                            return@launch
                        }
                        when (val refRes = faceEngine.extractDescriptorDetailed(refBytes)) {
                            is FaceExtractOutcome.Success -> refVec = refRes.descriptor
                            is FaceExtractOutcome.Failure -> {
                                _uiState.update {
                                    it.copy(
                                        faceScanVerifying = false,
                                        faceScanError = "No clear face detected in your registered Staff Photo. Please ask School Admin to enroll your AI Face in Face Attendance."
                                    )
                                }
                                return@launch
                            }
                        }
                    }

                    when (val r = repo.verifyDriverFace(bus.id, liveVec, refVec, autoStartTripType = req.tripType)) {
                        is ApiResult.Failure -> {
                            _uiState.update { it.copy(faceScanVerifying = false, faceScanError = r.message) }
                        }
                        is ApiResult.Success -> {
                            val res = r.data
                            _uiState.update { it.copy(faceScanRequest = null, faceScanVerifying = false, faceScanError = null) }
                            if (res.tripId > 0) {
                                val statusLabel = res.tripStatus.ifBlank {
                                    if (req.tripType == "afternoon_drop") "en_route_drop" else "en_route_pickup"
                                }
                                DriverLocationService.startTracking(
                                    context = app,
                                    busId = bus.id,
                                    tripId = res.tripId,
                                    busNumber = bus.busNumber,
                                    routeName = bus.routeName
                                )
                                _uiState.update {
                                    it.copy(
                                        isLoading = false,
                                        dashboard = it.dashboard.copy(
                                            bus = it.dashboard.bus.copy(
                                                tripActive = true,
                                                activeTripId = res.tripId,
                                                activeTripType = req.tripType,
                                                tripStatus = statusLabel
                                            ),
                                            todayTripStatus = statusLabel
                                        ),
                                        actionMessage = res.message.ifBlank { "Face verified · Trip started with live GPS" }
                                    )
                                }
                                refreshAll()
                            } else {
                                startTrip(req.tripType, faceVerificationToken = res.token)
                            }
                        }
                    }
                }
                is FaceScanRequest.StudentAssignScan -> {
                    if (!req.student.hasFaceSource) {
                        _uiState.update {
                            it.copy(
                                faceScanVerifying = false,
                                faceScanError = "Warning: Student face is not enrolled! Ask School Admin to add ${req.student.fullName}'s face or photo first."
                            )
                        }
                        return@launch
                    }
                    val (liveOutcome, refBytes) = coroutineScope {
                        val extractJob = async { faceEngine.extractDescriptorDetailed(jpegBytes) }
                        val refJob = async {
                            if (!req.student.hasFaceDescriptor && req.student.photoUrl.isNotBlank()) {
                                repo.downloadPhotoBytes(req.student.photoUrl)
                            } else null
                        }
                        extractJob.await() to refJob.await()
                    }
                    val liveVec = when (liveOutcome) {
                        is FaceExtractOutcome.Success -> liveOutcome.descriptor
                        is FaceExtractOutcome.Failure -> {
                            _uiState.update { it.copy(faceScanVerifying = false, faceScanError = liveOutcome.reason) }
                            return@launch
                        }
                    }
                    var refVec: List<Double>? = null
                    if (!req.student.hasFaceDescriptor) {
                        if (refBytes == null) {
                            _uiState.update {
                                it.copy(
                                    faceScanVerifying = false,
                                    faceScanError = "Warning: Could not download ${req.student.fullName}'s registered School ERP photo. Ask School Admin to enroll their AI Face first."
                                )
                            }
                            return@launch
                        }
                        when (val refRes = faceEngine.extractDescriptorDetailed(refBytes)) {
                            is FaceExtractOutcome.Success -> refVec = refRes.descriptor
                            is FaceExtractOutcome.Failure -> {
                                _uiState.update {
                                    it.copy(
                                        faceScanVerifying = false,
                                        faceScanError = "Warning: No clear face detected in ${req.student.fullName}'s School ERP profile photo. Ask School Admin to enroll their AI Face first."
                                    )
                                }
                                return@launch
                            }
                        }
                    }
                    val snapUri = "data:image/jpeg;base64," + android.util.Base64.encodeToString(jpegBytes, android.util.Base64.NO_WRAP)
                    when (val r = repo.verifyStudentFace(bus.id, req.student.studentId, liveVec, refVec, snapUri)) {
                        is ApiResult.Failure -> {
                            _uiState.update { it.copy(faceScanVerifying = false, faceScanError = r.message) }
                        }
                        is ApiResult.Success -> {
                            _uiState.update { it.copy(faceScanRequest = null, faceScanVerifying = false, faceScanError = null) }
                            openLocationEditor(req.student, faceVerificationToken = r.data)
                        }
                    }
                }
            }
        }
    }

    fun startTrip(tripType: String = "morning_pickup", faceVerificationToken: String = "") {
        val bus = _uiState.value.dashboard.bus
        if (bus.id <= 0) {
            _uiState.update { it.copy(errorMessage = "No bus assigned to your driver account.") }
            return
        }
        val statusLabel = if (tripType == "afternoon_drop") "en_route_drop" else "en_route_pickup"
        if (_uiState.value.session.isDemoMode) {
            DriverLocationService.startTracking(app, bus.id, 901, bus.busNumber, bus.routeName)
            _uiState.update {
                it.copy(
                    dashboard = it.dashboard.copy(
                        bus = it.dashboard.bus.copy(tripActive = true, activeTripId = 901, activeTripType = tripType, tripStatus = statusLabel),
                        todayTripStatus = statusLabel
                    ),
                    actionMessage = "Shift verified & started with live GPS tracking."
                )
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val r = repo.startTrip(bus.id, tripType, faceVerificationToken = faceVerificationToken)) {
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
                                bus = it.dashboard.bus.copy(tripActive = true, activeTripId = r.data, activeTripType = tripType, tripStatus = statusLabel),
                                todayTripStatus = statusLabel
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
            _uiState.update { it.copy(actionMessage = if (currentlyPaused) "Demo trip resumed" else "Demo trip paused · GPS sleeping") }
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
                        bus = it.dashboard.bus.copy(tripActive = false, activeTripId = 0, currentLat = null, currentLng = null, tripStatus = if (atSchool) "at_school" else "idle"),
                        todayTripStatus = if (atSchool) "at_school" else "idle"
                    ),
                    currentOneShotGps = null,
                    roadRoute = null,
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
                                bus = it.dashboard.bus.copy(tripActive = false, activeTripId = 0, currentLat = null, currentLng = null, tripStatus = if (atSchool) "at_school" else "idle"),
                                todayTripStatus = if (atSchool) "at_school" else "idle"
                            ),
                            currentOneShotGps = null,
                            roadRoute = null,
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
            _uiState.update { s ->
                s.copy(
                    dashboard = s.dashboard.copy(
                        stops = s.dashboard.stops.map {
                            if (it.id == stop.id) it.copy(completedToday = true) else it
                        }
                    ),
                    actionMessage = "Demo: ${stop.stopName} marked arrived · families notified"
                )
            }
            return
        }
        viewModelScope.launch {
            when (val r = repo.notifyStopReached(bus.id, stop.id, stop.stopName)) {
                is ApiResult.Failure -> _uiState.update { it.copy(errorMessage = r.message) }
                is ApiResult.Success -> _uiState.update { s ->
                    s.copy(
                        dashboard = s.dashboard.copy(
                            stops = s.dashboard.stops.map {
                                if (it.id == stop.id) it.copy(completedToday = true) else it
                            }
                        ),
                        pendingOfflineActionCount = offlineStore.pendingActionCount(),
                        actionMessage = r.data
                    )
                }
            }
        }
    }

    fun requestStudentMarkConfirmation(student: AssignedStudentItem, actionType: String) {
        if (student.studentId in _uiState.value.markingStudentIds) return
        if (actionType == "pickup_ok" && student.pickupStatus == "boarded") {
            _uiState.update { it.copy(actionMessage = "${student.fullName} is already marked Present today.") }
            return
        }
        if (actionType == "drop_ok" && student.dropStatus == "dropped") {
            _uiState.update { it.copy(actionMessage = "${student.fullName} is already marked Dropped today.") }
            return
        }
        if (actionType == "missing_student" && (student.pickupStatus == "absent" || student.boardingStatus == "missing")) {
            _uiState.update { it.copy(actionMessage = "${student.fullName} is already marked Absent today.") }
            return
        }
        val label = when (actionType) {
            "pickup_ok" -> "Present"
            "drop_ok" -> "Dropped"
            else -> "Absent"
        }
        _uiState.update { it.copy(pendingStudentMark = PendingStudentMark(student, actionType, label)) }
    }

    fun dismissStudentMarkConfirmation() {
        _uiState.update { it.copy(pendingStudentMark = null) }
    }

    fun confirmPendingStudentMark() {
        val pending = _uiState.value.pendingStudentMark ?: return
        _uiState.update { it.copy(pendingStudentMark = null) }
        markStudentSafety(pending.student, pending.actionType)
    }

    fun markStudentSafety(student: AssignedStudentItem, actionType: String, note: String = "") {
        val bus = _uiState.value.dashboard.bus
        if (student.studentId in _uiState.value.markingStudentIds) return

        // Duplicate prevention guard locally
        if (actionType == "pickup_ok" && student.pickupStatus == "boarded") {
            _uiState.update { it.copy(actionMessage = "${student.fullName} is already marked Boarded today.") }
            return
        }
        if (actionType == "drop_ok" && student.dropStatus == "dropped") {
            _uiState.update { it.copy(actionMessage = "${student.fullName} is already marked Dropped today.") }
            return
        }

        val mappedBoarding = when (actionType) {
            "pickup_ok" -> "boarded"
            "drop_ok" -> "dropped"
            "missing_student", "not_available" -> "missing"
            else -> student.boardingStatus
        }
        val nextPickup = if (actionType == "pickup_ok") "boarded" else if (actionType == "missing_student" || actionType == "not_available") "absent" else student.pickupStatus
        val nextDrop = if (actionType == "drop_ok") "dropped" else student.dropStatus

        if (_uiState.value.session.isDemoMode) {
            _uiState.update { s ->
                s.copy(
                    students = s.students.map {
                        if (it.studentId == student.studentId) {
                            it.copy(boardingStatus = mappedBoarding, pickupStatus = nextPickup, dropStatus = nextDrop)
                        } else it
                    },
                    actionMessage = "Demo: ${student.fullName} marked ($mappedBoarding)"
                )
            }
            return
        }
        val pos = gpsTelemetry.value
        _uiState.update { it.copy(markingStudentIds = it.markingStudentIds + student.studentId) }
        viewModelScope.launch {
            try {
                when (val r = repo.triggerSafetyAction(bus.id, student.studentId, actionType, note, pos.lastLat, pos.lastLng, student.stopId)) {
                    is ApiResult.Failure -> _uiState.update {
                        it.copy(markingStudentIds = it.markingStudentIds - student.studentId, errorMessage = r.message)
                    }
                    is ApiResult.Success -> {
                        _uiState.update { s ->
                            s.copy(
                                markingStudentIds = s.markingStudentIds - student.studentId,
                                students = s.students.map {
                                    if (it.studentId == student.studentId) {
                                        it.copy(boardingStatus = mappedBoarding, pickupStatus = nextPickup, dropStatus = nextDrop)
                                    } else it
                                },
                                pendingOfflineActionCount = offlineStore.pendingActionCount(),
                                actionMessage = r.data
                            )
                        }
                        if (!r.data.contains("offline", ignoreCase = true)) {
                            refreshAll()
                        }
                    }
                }
            } finally {
                _uiState.update { it.copy(markingStudentIds = it.markingStudentIds - student.studentId) }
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

    // --- Admin & Active-Trip Gated Student Pickup/Drop Location & Bus Assignment ---

    fun openAssignStudentSheet() {
        val bus = _uiState.value.dashboard.bus
        if (!bus.tripActive) {
            _uiState.update {
                it.copy(errorMessage = "Start the active Morning or Evening shift first before adding a student.")
            }
            return
        }
        if (!bus.canAssignStudentLocation) {
            _uiState.update {
                it.copy(errorMessage = "Permission disabled by School Admin: You cannot add or assign students.")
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
        val bus = _uiState.value.dashboard.bus
        if (!bus.canAssignStudentLocation || !bus.tripActive) return
        val trimmed = query.trim()
        if (_uiState.value.session.isDemoMode) {
            val sample = listOf(
                StudentLookupItem(101, "ADM-2026-01", "1", "Dinesh Kumar", "", "Class 7", "A", "9810001122", 1, "RJ-02-PB-4412", 1, "Alwar City -> School Campus", 1, "Nangli Circle", 27.5612, 76.6251, "Near Nangli Gate", 27.5535, 76.6345, "Campus Main Gate"),
                StudentLookupItem(102, "ADM-2026-04", "4", "Dinkar Meena", "", "Class 5", "B", "9810002233", 0, "", 0, "", null, "", null, null, "", null, null, ""),
                StudentLookupItem(103, "ADM-2026-09", "9", "Dineshwar Singh", "", "Class 9", "A", "9810003344", 0, "", 0, "", null, "", null, null, "", null, null, ""),
                StudentLookupItem(104, "ADM-2026-12", "12", "Nandini Gupta", "", "Class 6", "A", "9810004455", 0, "", 0, "", null, "", null, null, "", null, null, "")
            ).filter {
                trimmed.isBlank() ||
                    it.fullName.startsWith(trimmed, ignoreCase = true) ||
                    it.admissionNo.startsWith(trimmed, ignoreCase = true) ||
                    it.rollNo.startsWith(trimmed, ignoreCase = true)
            }
            _uiState.update { it.copy(lookupResults = sample, isSearchingLookup = false) }
            return
        }
        val busId = bus.id
        viewModelScope.launch {
            _uiState.update { it.copy(isSearchingLookup = true) }
            when (val r = repo.searchStudentsForAssignment(trimmed, busId, prefixOnly = true)) {
                is ApiResult.Failure -> _uiState.update { it.copy(isSearchingLookup = false, errorMessage = r.message) }
                is ApiResult.Success -> {
                    val strictPrefix = if (trimmed.isBlank()) r.data else r.data.filter {
                        it.fullName.startsWith(trimmed, ignoreCase = true) ||
                            it.admissionNo.startsWith(trimmed, ignoreCase = true) ||
                            it.rollNo.startsWith(trimmed, ignoreCase = true)
                    }
                    _uiState.update { it.copy(isSearchingLookup = false, lookupResults = strictPrefix) }
                }
            }
        }
    }

    fun openLocationEditor(student: StudentLookupItem, faceVerificationToken: String = "") {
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
                    dropAddress = student.dropAddress,
                    faceVerificationToken = faceVerificationToken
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
            rollNo = student.rollNo,
            fullName = student.fullName,
            className = student.className,
            sectionName = student.sectionName,
            parentPhone = student.parentPhone,
            busId = _uiState.value.dashboard.bus.id,
            busNumber = _uiState.value.dashboard.bus.busNumber,
            routeId = _uiState.value.dashboard.bus.routeId,
            routeName = _uiState.value.dashboard.bus.routeName,
            stopId = student.stopId.takeIf { it > 0 },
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
            val demoLat = if (target == GpsCaptureTarget.PICKUP) "27.56124" else "27.55351"
            val demoLng = if (target == GpsCaptureTarget.PICKUP) "76.62512" else "76.63450"
            applyCapturedCoords(target, demoLat.toDouble(), demoLng.toDouble())
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(locationEditor = it.locationEditor.copy(isCapturingGps = true)) }
            val coords = repo.getOneShotCurrentGps(app)
            if (coords == null) {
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

        val pLat = ed.pickupLatText.trim().toDoubleOrNull() ?: _uiState.value.currentOneShotGps?.first ?: _uiState.value.dashboard.bus.currentLat ?: _uiState.value.dashboard.schoolCampus.lat
        val pLng = ed.pickupLngText.trim().toDoubleOrNull() ?: _uiState.value.currentOneShotGps?.second ?: _uiState.value.dashboard.bus.currentLng ?: _uiState.value.dashboard.schoolCampus.lng
        val dLat = ed.dropLatText.trim().toDoubleOrNull()
        val dLng = ed.dropLngText.trim().toDoubleOrNull()

        val hasPickup = pLat in -90.0..90.0 && pLng in -180.0..180.0 && (pLat != 0.0 || pLng != 0.0)
        val hasDrop = dLat != null && dLng != null && dLat in -90.0..90.0 && dLng in -180.0..180.0 && (dLat != 0.0 || dLng != 0.0)

        if (ed.pickupAddress.isBlank() && ed.selectedStopId == null) {
            _uiState.update { it.copy(errorMessage = "Please enter the Location Name or select a route stop.") }
            return
        }
        if (!hasPickup && !hasDrop && ed.selectedStopId == null) {
            _uiState.update { it.copy(errorMessage = "Capture Pickup GPS or select a route stop first.") }
            return
        }

        if (_uiState.value.session.isDemoMode) {
            _uiState.update {
                it.copy(
                    locationEditor = StudentLocationEditorState(),
                    showAssignSheet = false,
                    actionMessage = "Demo: ${student.fullName} assigned to ${bus.busNumber}"
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(locationEditor = it.locationEditor.copy(isSaving = true), errorMessage = null) }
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
                    dropAddress = ed.dropAddress,
                    faceVerificationToken = ed.faceVerificationToken
                )
            ) {
                is ApiResult.Failure -> _uiState.update {
                    it.copy(locationEditor = it.locationEditor.copy(isSaving = false), errorMessage = r.message)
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

    fun addExpense(category: String, amountStr: String, litersStr: String, odoStr: String, vendor: String, notes: String) {
        val amount = amountStr.toDoubleOrNull()
        if (amount == null || amount <= 0.0) {
            _uiState.update { it.copy(errorMessage = "Enter a valid positive amount.") }
            return
        }
        val bus = _uiState.value.dashboard.bus
        if (_uiState.value.session.isDemoMode) {
            _uiState.update { it.copy(actionMessage = "Demo expense logged") }
            return
        }
        viewModelScope.launch {
            when (val r = repo.addExpense(bus.id, category, amount, litersStr.toDoubleOrNull(), odoStr.toIntOrNull(), vendor, notes)) {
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
        val preservedBranding = _uiState.value.branding
        if (_uiState.value.session.isDemoMode) {
            tokenStore.clearSession()
            _uiState.value = DriverUiState(
                branding = preservedBranding,
                darkTheme = tokenStore.isDarkTheme(),
                pushAlertsEnabled = tokenStore.isPushAlertsEnabled(),
                rememberMe = tokenStore.isRememberMe(),
                rememberedIdentifier = tokenStore.getRememberedIdentifier(),
                session = SessionState(serverUrl = DEFAULT_SERVER_URL)
            )
            return
        }
        viewModelScope.launch {
            apiClient.postJson("auth.php?action=logout", JSONObject())
            tokenStore.clearSession()
            _uiState.value = DriverUiState(
                branding = preservedBranding,
                darkTheme = tokenStore.isDarkTheme(),
                pushAlertsEnabled = tokenStore.isPushAlertsEnabled(),
                rememberMe = tokenStore.isRememberMe(),
                rememberedIdentifier = tokenStore.getRememberedIdentifier(),
                session = SessionState(serverUrl = DEFAULT_SERVER_URL)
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
            school = SchoolTenantInfo(id = 1, name = "Gurjar Public School", tagline = "Alwar"),
            activeSession = AcademicSessionInfo(id = 1, name = "2026-27")
        )
        tokenStore.saveSessionSnapshot(sampleSession)
        _uiState.update {
            it.copy(
                session = sampleSession,
                activeTab = DriverTab.HOME,
                subPage = DriverSubPage.NONE,
                dashboard = DriverDashboardBundle(
                    bus = AssignedBusInfo(
                        id = 1,
                        busNumber = "RJ02-PB-4412",
                        registrationNo = "RJ02-PB-4412",
                        routeId = 1,
                        routeName = "Alwar City – School Route 01",
                        tripActive = false,
                        tripStatus = "idle",
                        currentSpeedKmh = 0.0,
                        currentHeadingDeg = 45.0,
                        canAssignStudentLocation = true
                    ),
                    driver = DriverProfileInfo(
                        userId = 55,
                        fullName = "Ramesh Yadav",
                        employeeId = "DRV-007",
                        phone = "9811007788",
                        licenseNo = "RJ02-20180045912",
                        attendantName = "Suresh Kumar",
                        attendantPhone = "9811007799",
                        emergencyContact = "112",
                        adminPhone = "0144-2700100",
                        transportManagerPhone = "9811008800"
                    ),
                    schoolCampus = SchoolCampusInfo("Gurjar Public School", "", 27.5535, 76.6345),
                    totalStudents = 3,
                    boardedToday = 1,
                    droppedToday = 0,
                    todayTripStatus = "idle",
                    checkInStatus = "present",
                    stops = listOf(
                        RouteStopItem(1, "Nangli Circle", "07:20 AM", "02:35 PM", 27.5612, 76.6251, 1, studentCount = 1, completedToday = true),
                        RouteStopItem(2, "Bhagat Singh Chauraha", "07:35 AM", "02:48 PM", 27.5665, 76.6285, 2, studentCount = 1, completedToday = false),
                        RouteStopItem(3, "Company Bagh Road", "07:45 AM", "03:00 PM", 27.5582, 76.6311, 3, studentCount = 1, completedToday = false)
                    ),
                    recentTrips = listOf(
                        TripLogItem(1, "morning_pickup", "completed", "Today 07:15 AM", "Today 08:05 AM", 14.2, 50),
                        TripLogItem(2, "afternoon_drop", "completed", "Yesterday 02:25 PM", "Yesterday 03:20 PM", 14.6, 55)
                    )
                ),
                students = listOf(
                    AssignedStudentItem(101, "ADM-2026-01", "12", "Aarav Sharma", "", "Class 8", "A", 1, "Nangli Circle", "07:20 AM", "9810001122", "boarded", "boarded", "pending", 27.5612, 76.6251, "Near Nangli Gate"),
                    AssignedStudentItem(102, "ADM-2026-04", "18", "Ananya Verma", "", "Class 6", "B", 2, "Bhagat Singh Chauraha", "07:35 AM", "9810002233", "pending", "pending", "pending", 27.5665, 76.6285, "B-Block Corner"),
                    AssignedStudentItem(103, "ADM-2026-09", "07", "Vihaan Singh", "", "Class 5", "A", 3, "Company Bagh Road", "07:45 AM", "9810003344", "pending", "pending", "pending")
                ),
                notifications = listOf(
                    DriverNotificationItem(1, "Route Update", "Route 01 morning schedule starts 10 mins early.", "route", false, "Today 06:30 AM"),
                    DriverNotificationItem(2, "Safety Check", "Verify all students before closing doors at Campus.", "admin", true, "Yesterday")
                ),
                unreadNotifications = 1,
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

    override fun onCleared() {
        faceEngine.destroy()
        super.onCleared()
    }

    companion object {
        const val DEFAULT_SERVER_URL = "https://schoolq-erp-api.onrender.com"

        fun detectShiftPeriod(hour24: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): ShiftPeriod {
            return if (hour24 < 12) ShiftPeriod.MORNING else ShiftPeriod.EVENING
        }
    }
}
