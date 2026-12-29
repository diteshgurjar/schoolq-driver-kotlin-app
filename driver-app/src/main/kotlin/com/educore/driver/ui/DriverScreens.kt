package com.educore.driver.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.EventNote
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DirectionsBus
import androidx.compose.material.icons.outlined.EditLocationAlt
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.GpsFixed
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.LocalGasStation
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Navigation
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material.icons.outlined.TurnRight
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.educore.driver.data.AssignedStudentItem
import com.educore.driver.data.RouteStopItem
import com.educore.driver.gps.GpsAdaptivePolicy
import com.educore.driver.gps.GpsTelemetryState
import com.educore.ui.components.EmptyStateCard
import com.educore.ui.components.EnterpriseCard
import com.educore.ui.components.StatusChip
import com.educore.ui.theme.EduColors
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DriverRootScreen(
    fineLocationGranted: Boolean,
    backgroundLocationGranted: Boolean,
    onRequestLocationPermissions: () -> Unit,
    onRefreshLocationStatus: () -> Unit,
    vm: DriverViewModel
) {
    val state by vm.uiState.collectAsState()
    val gps by vm.gpsTelemetry.collectAsState()
    val activeScan = state.faceScanRequest

    Box(modifier = Modifier.fillMaxSize()) {
        // Keep hardware-accelerated WebGL WebView mounted (1dp @ 1% alpha) across Dashboard & Scanner
        AndroidView(
            modifier = Modifier.size(1.dp).alpha(0.01f),
            factory = { ctx -> vm.obtainFaceEngineView(ctx) }
        )

        if (activeScan != null) {
            when (activeScan) {
                is FaceScanRequest.DriverShiftStart -> {
                    val shiftLabel = if (activeScan.tripType == "afternoon_drop") "Evening Shift" else "Morning Shift"
                    FaceScannerScreen(
                        title = "Driver Identity Scan",
                        subtitle = "Verify your face to start $shiftLabel",
                        subjectName = state.dashboard.driver.fullName.ifBlank { state.session.user.fullName },
                        subjectPhotoUrl = state.dashboard.driver.photoUrl.ifBlank { state.session.user.avatarUrl },
                        defaultFrontCamera = true,
                        isServerVerifying = state.faceScanVerifying,
                        serverError = state.faceScanError,
                        onCaptureAndVerify = vm::submitCapturedFaceForVerification,
                        onClearError = vm::clearFaceScanError,
                        onCancel = vm::dismissFaceScan
                    )
                }
                is FaceScanRequest.StudentAssignScan -> {
                    val stu = activeScan.student
                    FaceScannerScreen(
                        title = "Student Face Scan",
                        subtitle = "Verify ${stu.fullName} before assigning stop",
                        subjectName = "${stu.fullName} (${stu.className} ${stu.sectionName})",
                        subjectPhotoUrl = stu.photoUrl,
                        defaultFrontCamera = false,
                        isServerVerifying = state.faceScanVerifying,
                        serverError = state.faceScanError,
                        onCaptureAndVerify = vm::submitCapturedFaceForVerification,
                        onClearError = vm::clearFaceScanError,
                        onCancel = vm::dismissFaceScan
                    )
                }
            }
        } else {

    var showChangePwdDialog by remember { mutableStateOf(false) }
    var showExpensesModal by remember { mutableStateOf(false) }
    var showLeavesModal by remember { mutableStateOf(false) }
    var showSlipsModal by remember { mutableStateOf(false) }
    var showSessionsModal by remember { mutableStateOf(false) }
    var pendingCallParent by remember { mutableStateOf<Pair<String, String>?>(null) }

    Scaffold(
        bottomBar = {
            if (state.subPage == DriverSubPage.NONE) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 4.dp
                ) {
                    val items = listOf(
                        Triple(DriverTab.HOME, Icons.Outlined.Home, "Home"),
                        Triple(DriverTab.STUDENTS, Icons.Outlined.Groups, "Students"),
                        Triple(DriverTab.HISTORY, Icons.Outlined.History, "History"),
                        Triple(DriverTab.PROFILE, Icons.Outlined.Person, "Profile")
                    )
                    items.forEach { (tab, icon, label) ->
                        val selected = state.activeTab == tab
                        NavigationBarItem(
                            selected = selected,
                            onClick = { vm.selectTab(tab) },
                            icon = { Icon(icon, contentDescription = label) },
                            label = {
                                Text(
                                    label,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = EduColors.DriverRoyalBlue,
                                selectedTextColor = EduColors.DriverRoyalBlue,
                                indicatorColor = EduColors.DriverRoyalBlue.copy(alpha = 0.12f)
                            )
                        )
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding)
        ) {
            if (!state.errorMessage.isNullOrBlank()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .clickable { vm.clearBanners() },
                    shape = RoundedCornerShape(10.dp),
                    color = EduColors.Error.copy(alpha = 0.10f),
                    border = BorderStroke(1.dp, EduColors.Error.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(state.errorMessage!!, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = EduColors.Error, modifier = Modifier.weight(1f))
                        Icon(Icons.Outlined.Close, null, tint = EduColors.Error, modifier = Modifier.size(15.dp))
                    }
                }
            }
            if (!state.actionMessage.isNullOrBlank()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .clickable { vm.clearBanners() },
                    shape = RoundedCornerShape(10.dp),
                    color = EduColors.Success.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, EduColors.Success.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.CheckCircle, null, tint = EduColors.Success, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(state.actionMessage!!, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = EduColors.Success, modifier = Modifier.weight(1f))
                        Icon(Icons.Outlined.Close, null, tint = EduColors.Success, modifier = Modifier.size(14.dp))
                    }
                }
            }

            if (state.subPage != DriverSubPage.NONE) {
                val curLat = gps.lastLat ?: state.currentOneShotGps?.first ?: state.dashboard.bus.currentLat
                val curLng = gps.lastLng ?: state.currentOneShotGps?.second ?: state.dashboard.bus.currentLng
                when (state.subPage) {
                    DriverSubPage.PICKUP_POINTS -> PickupDropPointsScreen(
                        isDropMode = false,
                        stops = state.dashboard.stops,
                        students = state.students,
                        currentLat = curLat,
                        currentLng = curLng,
                        speedKmh = gps.lastSpeedKmh,
                        onBack = { vm.openSubPage(DriverSubPage.NONE) },
                        onNavigateStop = { vm.navigateToStop(it) },
                        onMarkArrived = { vm.notifyStopReached(it) },
                        onMarkStudentSafety = { st, action -> vm.requestStudentMarkConfirmation(st, action) }
                    )
                    DriverSubPage.DROP_POINTS -> PickupDropPointsScreen(
                        isDropMode = true,
                        stops = state.dashboard.stops,
                        students = state.students,
                        currentLat = curLat,
                        currentLng = curLng,
                        speedKmh = gps.lastSpeedKmh,
                        onBack = { vm.openSubPage(DriverSubPage.NONE) },
                        onNavigateStop = { vm.navigateToStop(it) },
                        onMarkArrived = { vm.notifyStopReached(it) },
                        onMarkStudentSafety = { st, action -> vm.requestStudentMarkConfirmation(st, action) }
                    )
                    DriverSubPage.EMERGENCY -> EmergencyHelpScreen(
                        adminPhone = state.dashboard.driver.adminPhone,
                        transportPhone = state.dashboard.driver.transportManagerPhone,
                        emergencyPhone = state.dashboard.driver.emergencyContact,
                        onBack = { vm.openSubPage(DriverSubPage.NONE) },
                        onTriggerSafety = { type, note -> vm.triggerEmergencyOrBreakdown(type, note) }
                    )
                    DriverSubPage.NOTIFICATIONS -> NotificationsScreen(
                        notifications = state.notifications,
                        notices = state.notices,
                        onBack = { vm.openSubPage(DriverSubPage.NONE) },
                        onMarkAllRead = { vm.markAllNotificationsRead() }
                    )
                    DriverSubPage.TRIP_HISTORY, DriverSubPage.NONE -> Unit
                }
            } else {
                when (state.activeTab) {
                    DriverTab.HOME -> DriverHomeScreen(
                        state = state,
                        gps = gps,
                        fineLocationGranted = fineLocationGranted,
                        backgroundLocationGranted = backgroundLocationGranted,
                        onRequestPermissions = onRequestLocationPermissions,
                        vm = vm
                    )
                    DriverTab.STUDENTS -> DriverStudentsScreen(
                        state = state,
                        onCallParent = { name, phone -> pendingCallParent = name to phone },
                        vm = vm
                    )
                    DriverTab.HISTORY -> DriverHistoryTabScreen(state = state, vm = vm)
                    DriverTab.PROFILE -> DriverProfileScreen(
                        state = state,
                        gps = gps,
                        fineLocationGranted = fineLocationGranted,
                        backgroundLocationGranted = backgroundLocationGranted,
                        onRequestPermissions = onRequestLocationPermissions,
                        onRefreshPermissions = onRefreshLocationStatus,
                        onOpenChangePassword = { showChangePwdDialog = true },
                        onOpenExpenses = { showExpensesModal = true },
                        onOpenLeaves = { showLeavesModal = true },
                        onOpenSalary = { showSlipsModal = true },
                        onOpenSessions = { showSessionsModal = true },
                        vm = vm
                    )
                }
            }
        }
    }

    // Expanded Full-Screen Map Overlay (accessible from Home live map expand button)
    if (state.isMapExpanded) {
        Dialog(
            onDismissRequest = { vm.toggleMapExpanded(false) },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            FullScreenMapOverlay(state = state, gps = gps, vm = vm)
        }
    }

    if (state.showEndTripDialog) {
        AlertDialog(
            onDismissRequest = vm::dismissEndTripConfirmation,
            title = { Text("Finish Active Shift?", fontWeight = FontWeight.Bold) },
            text = {
                Text("Select how to end this shift. Reached School notifies all families and pauses tracking safely.")
            },
            confirmButton = {
                Button(onClick = { vm.confirmEndTrip(atSchool = true) }, colors = ButtonDefaults.buttonColors(containerColor = EduColors.DriverRoyalBlue)) {
                    Text("Reached School")
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { vm.confirmEndTrip(atSchool = false) }) { Text("End Shift") }
                    TextButton(onClick = vm::dismissEndTripConfirmation) { Text("Keep Active") }
                }
            }
        )
    }

    if (state.showLogoutBlockedDialog) {
        AlertDialog(
            onDismissRequest = vm::dismissLogoutBlockedDialog,
            title = { Text("Active Shift Running", fontWeight = FontWeight.Bold) },
            text = { Text("Please end your active trip before signing out so live bus tracking stops cleanly.") },
            confirmButton = {
                Button(onClick = vm::dismissLogoutBlockedDialog) { Text("Stay Logged In") }
            },
            dismissButton = {
                TextButton(onClick = vm::signOutNow) {
                    Text("Stop GPS & Logout", color = EduColors.Error)
                }
            }
        )
    }

    if (pendingCallParent != null) {
        val (stuName, phone) = pendingCallParent!!
        val ctx = LocalContext.current
        AlertDialog(
            onDismissRequest = { pendingCallParent = null },
            title = { Text("Call Parent", fontWeight = FontWeight.Bold) },
            text = { Text("Call parent of $stuName at $phone?") },
            confirmButton = {
                Button(onClick = {
                    pendingCallParent = null
                    openDialer(ctx, phone)
                }) { Text("Call") }
            },
            dismissButton = {
                TextButton(onClick = { pendingCallParent = null }) { Text("Cancel") }
            }
        )
    }

    if (showChangePwdDialog) {
        ChangePasswordDialog(
            onDismiss = { showChangePwdDialog = false },
            onSubmit = { c, n, cf -> vm.changePassword(c, n, cf) { showChangePwdDialog = false } }
        )
    }

    val pendingMark = state.pendingStudentMark
    if (pendingMark != null) {
        AlertDialog(
            onDismissRequest = vm::dismissStudentMarkConfirmation,
            title = { Text("Confirm Student Status", fontWeight = FontWeight.Bold) },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RemoteAvatar(url = pendingMark.student.photoUrl, fallbackText = pendingMark.student.fullName, size = 44.dp)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(pendingMark.student.fullName, fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
                        Text("${pendingMark.student.className} ${pendingMark.student.sectionName} · ${pendingMark.student.stopName}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Mark as ${pendingMark.actionLabel}?",
                            fontWeight = FontWeight.SemiBold,
                            color = when (pendingMark.actionType) {
                                "pickup_ok" -> EduColors.Success
                                "drop_ok" -> EduColors.DriverAmber
                                else -> EduColors.Error
                            }
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = vm::confirmPendingStudentMark,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = when (pendingMark.actionType) {
                            "pickup_ok" -> EduColors.Success
                            "drop_ok" -> EduColors.DriverAmber
                            else -> EduColors.Error
                        }
                    )
                ) {
                    Text("Confirm ${pendingMark.actionLabel}")
                }
            },
            dismissButton = {
                TextButton(onClick = vm::dismissStudentMarkConfirmation) { Text("Cancel") }
            }
        )
    }

    if (state.showAssignSheet) {
        ModalBottomSheet(onDismissRequest = vm::closeAssignStudentSheet) {
            StudentAssignmentSheetContent(state = state, vm = vm)
        }
    }

    if (state.locationEditor.isOpen) {
        ModalBottomSheet(onDismissRequest = vm::closeLocationEditor) {
            StudentLocationEditorSheetContent(state = state, vm = vm)
        }
    }

    if (showExpensesModal) {
        ModalBottomSheet(onDismissRequest = { showExpensesModal = false }) {
            ExpensesModalContent(state = state, vm = vm)
        }
    }

    if (showLeavesModal) {
        ModalBottomSheet(onDismissRequest = { showLeavesModal = false }) {
            LeavesModalContent(state = state, vm = vm)
        }
    }

    if (showSlipsModal) {
        ModalBottomSheet(onDismissRequest = { showSlipsModal = false }) {
            SalarySlipsModalContent(state = state)
        }
    }

    if (showSessionsModal) {
        ModalBottomSheet(onDismissRequest = { showSessionsModal = false }) {
            SessionsModalContent(state = state)
        }
    }
    }
    }
}

// =========================================================================
// 1. COMPACT NON-SCROLLING HOME DASHBOARD
// =========================================================================
@Composable
private fun DriverHomeScreen(
    state: DriverUiState,
    gps: GpsTelemetryState,
    fineLocationGranted: Boolean,
    backgroundLocationGranted: Boolean,
    onRequestPermissions: () -> Unit,
    vm: DriverViewModel
) {
    val dash = state.dashboard
    val bus = dash.bus
    val stops = dash.stops
    val drvName = dash.driver.fullName.ifBlank { state.session.user.fullName }.ifBlank { "Driver" }
    val firstName = drvName.trim().substringBefore(" ")
    val shiftPeriod = state.currentShiftPeriod
    val isMorning = shiftPeriod == ShiftPeriod.MORNING
    val greeting = if (isMorning) "Good Morning, $firstName!" else "Good Evening, $firstName!"

    val busLat = if (bus.tripActive) gps.lastLat ?: state.currentOneShotGps?.first ?: bus.currentLat else null
    val busLng = if (bus.tripActive) gps.lastLng ?: state.currentOneShotGps?.second ?: bus.currentLng else null
    val headingDeg = if (bus.tripActive && gps.isTracking) gps.lastHeadingDeg else bus.currentHeadingDeg

    // Automatically track next upcoming stop that still has pending students or isn't completed
    var manualStopOffset by remember { mutableIntStateOf(-1) }
    val autoNextIndex = remember(stops, state.students) {
        val idx = stops.indexOfFirst { st ->
            !st.completedToday || state.students.any {
                ((it.stopId > 0 && it.stopId == st.id) || it.stopName.equals(st.stopName, true)) &&
                    it.pickupStatus == "pending" && it.dropStatus == "pending"
            }
        }
        if (idx >= 0) idx else 0
    }
    val activeIdx = if (stops.isEmpty()) 0 else (if (manualStopOffset in stops.indices) manualStopOffset else autoNextIndex)
    val activeStop = stops.getOrNull(activeIdx)
    val activeStopStudents = remember(activeStop, state.students) {
        if (activeStop == null) {
            state.students.take(4)
        } else {
            val matched = state.students.filter {
                (it.stopId > 0 && it.stopId == activeStop.id) ||
                    it.stopName.equals(activeStop.stopName, ignoreCase = true)
            }
            matched.ifEmpty { state.students.filter { it.pickupStatus == "pending" } }
        }
    }

    var recenterNonce by remember { mutableIntStateOf(0) }
    var overviewNonce by remember { mutableIntStateOf(0) }
    var zoomReq by remember { mutableStateOf(0 to 0) }
    val isDropTrip = bus.activeTripType == "afternoon_drop" || !isMorning

    // Non-scrolling single-viewport Column layout
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        // 1. TOP HEADER: School Logo + Name | Bus + Route | Driver Small Photo + Welcome
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = EduColors.DriverNavy,
            shadowElevation = 2.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(EduColors.DriverNavy, Color(0xFF1A3A6E))))
                    .padding(horizontal = 12.dp, vertical = 9.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RemoteAvatar(
                        url = dash.schoolCampus.logoUrl.ifBlank { state.branding.logoUrl },
                        fallbackText = dash.schoolCampus.name,
                        size = 34.dp,
                        containerColor = Color.White,
                        contentColor = EduColors.DriverNavy
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            dash.schoolCampus.name.ifBlank { state.branding.schoolName },
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "BUS ${bus.busNumber.ifBlank { "--" }} · ${bus.routeName.ifBlank { "No Route" }}",
                            color = Color(0xFF93C5FD),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = { vm.openSubPage(DriverSubPage.NOTIFICATIONS) }, modifier = Modifier.size(32.dp)) {
                        BadgedBox(
                            badge = {
                                if (state.unreadNotifications > 0) {
                                    Badge(containerColor = EduColors.Error) {
                                        Text("${state.unreadNotifications}", fontSize = 8.sp, color = Color.White)
                                    }
                                }
                            }
                        ) {
                            Icon(Icons.Outlined.Notifications, contentDescription = "Alerts", tint = Color.White, modifier = Modifier.size(19.dp))
                        }
                    }
                    Spacer(Modifier.width(4.dp))
                    RemoteAvatar(
                        url = dash.driver.photoUrl.ifBlank { state.session.user.avatarUrl },
                        fallbackText = drvName,
                        size = 32.dp,
                        containerColor = EduColors.DriverRoyalBlue,
                        contentColor = Color.White
                    )
                }

                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "$greeting Welcome back",
                        color = Color(0xFFD1FAE5),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = if (bus.tripActive) EduColors.Success else Color.White.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = if (bus.tripActive) (if (gps.isPaused) "PAUSED" else "SHIFT LIVE") else if (isMorning) "MORNING SLOT" else "EVENING SLOT",
                            color = Color.White,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }

        if (!fineLocationGranted || !backgroundLocationGranted) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onRequestPermissions),
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFFFFF7ED),
                border = BorderStroke(1.dp, Color(0xFFFED7AA))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.GpsFixed, null, tint = EduColors.DriverAmber, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (!fineLocationGranted) "Tap to enable Location permission for live bus map"
                        else "Allow 'All the time' GPS so tracking continues cleanly",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF9A3412),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // 2. LIVE GOOGLE/OSM MAP CARD (Always visible cleanly right on Home)
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                DriverGoogleMapView(
                    busLat = busLat,
                    busLng = busLng,
                    busNumber = bus.busNumber,
                    speedKmh = if (gps.isTracking) gps.lastSpeedKmh else bus.currentSpeedKmh,
                    headingDeg = headingDeg,
                    isTripActive = bus.tripActive,
                    stops = stops,
                    nextStopId = activeStop?.id,
                    schoolCampus = dash.schoolCampus,
                    routeCoordinates = state.roadRoute?.coordinates.orEmpty(),
                    autoFollow = state.autoFollowBus,
                    isSatellite = state.isSatelliteMap,
                    zoomDeltaRequest = zoomReq,
                    recenterNonce = recenterNonce,
                    overviewNonce = overviewNonce,
                    onStopSelected = { clicked ->
                        val idx = stops.indexOfFirst { it.id == clicked.id }
                        if (idx >= 0) manualStopOffset = idx
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // Top-left Live Stop / Distance Pill
                val nextDist = if (busLat != null && busLng != null && activeStop?.latitude != null && activeStop.longitude != null) {
                    GpsAdaptivePolicy.haversineMeters(busLat, busLng, activeStop.latitude, activeStop.longitude)
                } else state.roadRoute?.distanceMeters
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = EduColors.DriverNavy.copy(alpha = 0.90f)
                ) {
                    Text(
                        text = when {
                            !bus.tripActive -> "GPS Standby · Start Shift to Activate Live Tracking"
                            activeStop != null -> "Live: Next ${activeStop.stopName} · ${formatDistanceText(nextDist)}"
                            else -> "Live Route: ${bus.routeName}"
                        },
                        color = Color.White,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }

                // Bottom-right Compact Map Quick Tools (Recenter, Sat, Expand)
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CompactMapChip(Icons.Outlined.MyLocation, "Recenter") {
                        vm.setAutoFollowBus(true)
                        recenterNonce++
                    }
                    CompactMapChip(Icons.Outlined.Layers, "Map Layer") { vm.toggleSatelliteMap() }
                    CompactMapChip(Icons.Outlined.Fullscreen, "Full Map") { vm.toggleMapExpanded(true) }
                }
            }
        }

        // 3. TIME-GATED SHIFT START (w/ FACE SCAN) + STOP / SCHOOL REACHED OPTIONS
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!bus.tripActive) {
                    // Driver can only turn ON Morning Shift in the morning, or Evening Shift in the evening!
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = { vm.requestShiftStartWithFaceScan("morning_pickup") },
                            enabled = isMorning,
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EduColors.DriverRoyalBlue,
                                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        ) {
                            Icon(Icons.Outlined.Face, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(
                                if (isMorning) "Start Morning Shift" else "Morning (AM Only)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }

                        Button(
                            onClick = { vm.requestShiftStartWithFaceScan("afternoon_drop") },
                            enabled = !isMorning,
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EduColors.DriverAmber,
                                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        ) {
                            Icon(Icons.Outlined.Face, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(
                                if (!isMorning) "Start Evening Shift" else "Evening (PM Only)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                } else {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = vm::pauseOrResumeTrip,
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (gps.isPaused) EduColors.Success else EduColors.Warning
                            )
                        ) {
                            Icon(if (gps.isPaused) Icons.Outlined.PlayArrow else Icons.Outlined.PauseCircle, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (gps.isPaused) "Resume Route" else "Pause Route", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                        if (activeStop != null) {
                            Button(
                                onClick = { vm.notifyStopReached(activeStop) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = EduColors.DriverRoyalBlue)
                            ) {
                                Icon(Icons.Outlined.CheckCircle, null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Stop Arrived", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Close / School Reached Options directly underneath
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = {
                            if (bus.tripActive) vm.confirmEndTrip(atSchool = true) else vm.openSubPage(DriverSubPage.EMERGENCY)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp),
                        shape = RoundedCornerShape(9.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Icon(if (bus.tripActive) Icons.Outlined.School else Icons.Outlined.ReportProblem, null, modifier = Modifier.size(15.dp), tint = EduColors.DriverRoyalBlue)
                        Spacer(Modifier.width(4.dp))
                        Text(if (bus.tripActive) "Reached School" else "Emergency Help", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        onClick = {
                            if (bus.tripActive) vm.requestEndTripConfirmation() else vm.openSubPage(DriverSubPage.PICKUP_POINTS)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp),
                        shape = RoundedCornerShape(9.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Icon(if (bus.tripActive) Icons.Outlined.StopCircle else Icons.Outlined.PlaceStopIconPlaceholder, null, modifier = Modifier.size(15.dp), tint = if (bus.tripActive) EduColors.Error else EduColors.Success)
                        Spacer(Modifier.width(4.dp))
                        Text(
                            if (bus.tripActive) "End Shift" else "View Route Stops",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (bus.tripActive) EduColors.Error else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // 4. ACTIVE LOCATION STUDENTS (Photo + Name + Present [Check] + Absent)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (activeStop != null) "Stop: ${activeStop.stopName}" else "Assigned Students",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp,
                        color = EduColors.DriverNavy,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (stops.size > 1) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { manualStopOffset = (activeIdx - 1).coerceAtLeast(0) },
                                enabled = activeIdx > 0,
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(Icons.Outlined.ChevronLeft, contentDescription = "Previous Stop", modifier = Modifier.size(18.dp))
                            }
                            Text("${activeIdx + 1}/${stops.size}", fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            IconButton(
                                onClick = { manualStopOffset = (activeIdx + 1).coerceAtMost(stops.lastIndex) },
                                enabled = activeIdx < stops.lastIndex,
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(Icons.Outlined.ChevronRight, contentDescription = "Next Stop", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                if (activeStopStudents.isEmpty()) {
                    Text(
                        "No students assigned at this stop.",
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                } else {
                    // Display cleanly up to 2 students without outer Home scroll; show "More in Students" chip if >2
                    activeStopStudents.take(2).forEach { stu ->
                        val isPresent = if (isDropTrip) stu.dropStatus == "dropped" else stu.pickupStatus == "boarded"
                        val isAbsent = stu.pickupStatus == "absent" || stu.boardingStatus == "missing"

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RemoteAvatar(url = stu.photoUrl, fallbackText = stu.fullName, size = 32.dp)
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(stu.fullName, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${stu.className} ${stu.sectionName}", fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                            val isBusy = stu.studentId in state.markingStudentIds
                            Button(
                                onClick = {
                                    vm.requestStudentMarkConfirmation(stu, if (isDropTrip) "drop_ok" else "pickup_ok")
                                },
                                enabled = !isPresent && !isBusy,
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 2.dp),
                                modifier = Modifier.height(30.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EduColors.Success,
                                    disabledContainerColor = EduColors.Success.copy(alpha = 0.25f)
                                )
                            ) {
                                Icon(Icons.Outlined.Check, null, modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(3.dp))
                                Text(if (isBusy) "..." else "Present", fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.width(5.dp))
                            OutlinedButton(
                                onClick = { vm.requestStudentMarkConfirmation(stu, "missing_student") },
                                enabled = !isPresent && !isAbsent && !isBusy,
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.height(30.dp),
                                border = BorderStroke(1.dp, if (isAbsent) EduColors.Error else Color(0xFFFCA5A5))
                            ) {
                                Text("Absent", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = EduColors.Error)
                            }
                        }
                    }
                    if (activeStopStudents.size > 2) {
                        Text(
                            "+${activeStopStudents.size - 2} more student(s) at this stop — view in Students tab",
                            fontSize = 10.5.sp,
                            color = EduColors.DriverRoyalBlue,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clickable { vm.selectTab(DriverTab.STUDENTS) }
                        )
                    }
                }
            }
        }
    }
}

private val Icons.Outlined.PlaceStopIconPlaceholder: ImageVector
    get() = Icons.Outlined.LocationOn

@Composable
private fun CompactMapChip(icon: ImageVector, desc: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color.White.copy(alpha = 0.94f),
        shadowElevation = 4.dp,
        border = BorderStroke(1.dp, Color(0xFFDCE6F7)),
        modifier = Modifier.size(34.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = desc, tint = EduColors.DriverNavy, modifier = Modifier.size(18.dp))
        }
    }
}

// =========================================================================
// EXPANDED FULL-SCREEN MAP OVERLAY (Turn-by-Turn, Zoom, Marker Info)
// =========================================================================
@Composable
private fun FullScreenMapOverlay(state: DriverUiState, gps: GpsTelemetryState, vm: DriverViewModel) {
    val ctx = LocalContext.current
    val dash = state.dashboard
    val bus = dash.bus
    val stops = dash.stops

    val busLat = gps.lastLat ?: state.currentOneShotGps?.first ?: bus.currentLat
    val busLng = gps.lastLng ?: state.currentOneShotGps?.second ?: bus.currentLng
    val speedKmh = if (gps.isTracking) gps.lastSpeedKmh else bus.currentSpeedKmh
    val headingDeg = if (gps.isTracking) gps.lastHeadingDeg else bus.currentHeadingDeg

    val nextStop = state.selectedStopForNav ?: stops.firstOrNull { !it.completedToday } ?: stops.firstOrNull()
    var tappedStop by remember { mutableStateOf<RouteStopItem?>(null) }
    var zoomReq by remember { mutableStateOf(0 to 0) }
    var recenterNonce by remember { mutableIntStateOf(0) }
    var overviewNonce by remember { mutableIntStateOf(0) }

    val road = state.roadRoute
    val fallbackDist = if (busLat != null && busLng != null && nextStop?.latitude != null && nextStop.longitude != null) {
        GpsAdaptivePolicy.haversineMeters(busLat, busLng, nextStop.latitude, nextStop.longitude)
    } else null
    val displayDist = road?.distanceMeters ?: fallbackDist
    val displayEtaMin = if (road != null) (road.durationSeconds / 60.0).toInt().coerceAtLeast(1) else estimateEtaMinutes(displayDist, speedKmh)

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        DriverGoogleMapView(
            busLat = busLat,
            busLng = busLng,
            busNumber = bus.busNumber,
            speedKmh = speedKmh,
            headingDeg = headingDeg,
            isTripActive = bus.tripActive,
            stops = stops,
            nextStopId = nextStop?.id,
            schoolCampus = dash.schoolCampus,
            routeCoordinates = road?.coordinates.orEmpty(),
            autoFollow = state.autoFollowBus,
            isSatellite = state.isSatelliteMap,
            zoomDeltaRequest = zoomReq,
            recenterNonce = recenterNonce,
            overviewNonce = overviewNonce,
            onStopSelected = { tappedStop = it },
            modifier = Modifier.fillMaxSize()
        )

        Card(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(12.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = EduColors.DriverNavy.copy(alpha = 0.96f))
        ) {
            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = RoundedCornerShape(10.dp), color = EduColors.DriverRoyalBlue, modifier = Modifier.size(38.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.TurnRight, null, tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        if (nextStop != null) "NEXT: ${nextStop.stopName}" else dash.schoolCampus.name,
                        color = Color(0xFF93C5FD),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        road?.nextInstruction ?: "Follow route toward stop",
                        color = Color.White,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Text(
                        "${formatDistanceText(displayDist)} · ETA $displayEtaMin min · ${String.format(Locale.US, "%.0f km/h", speedKmh)}",
                        color = Color(0xFFE2E8F0),
                        fontSize = 11.sp
                    )
                }
                IconButton(onClick = { vm.toggleMapExpanded(false) }) {
                    Icon(Icons.Outlined.FullscreenExit, contentDescription = "Close Map", tint = Color.White)
                }
            }
        }

        Column(
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CompactMapChip(Icons.Outlined.MyLocation, "Recenter") { vm.setAutoFollowBus(true); recenterNonce++ }
            CompactMapChip(Icons.Outlined.Route, "Overview") { vm.setAutoFollowBus(false); overviewNonce++ }
            CompactMapChip(Icons.Outlined.Layers, "Satellite") { vm.toggleSatelliteMap() }
            CompactMapChip(Icons.Outlined.ZoomIn, "Zoom In") { zoomReq = (zoomReq.first + 1) to 1 }
            CompactMapChip(Icons.Outlined.ZoomOut, "Zoom Out") { zoomReq = (zoomReq.first + 1) to -1 }
        }

        val cardStop = tappedStop ?: nextStop
        if (cardStop != null) {
            Card(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(12.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(cardStop.stopName, fontWeight = FontWeight.Bold, color = EduColors.DriverNavy)
                        Text("Time: ${cardStop.arrivalTime} · ${cardStop.studentCount} students", fontSize = 11.5.sp, color = Color(0xFF475569))
                    }
                    OutlinedButton(onClick = {
                        if (cardStop.latitude != null && cardStop.longitude != null) {
                            openExternalGoogleMaps(ctx, cardStop.latitude, cardStop.longitude, cardStop.stopName)
                        }
                    }) { Text("G-Maps", fontSize = 11.5.sp) }
                    Spacer(Modifier.width(6.dp))
                    Button(
                        onClick = { vm.notifyStopReached(cardStop); tappedStop = null },
                        colors = ButtonDefaults.buttonColors(containerColor = EduColors.Success)
                    ) { Text("Arrived", fontSize = 11.5.sp) }
                }
            }
        }
    }
}

private fun openExternalGoogleMaps(context: Context, lat: Double, lng: Double, label: String) {
    val gmmIntentUri = Uri.parse("google.navigation:q=$lat,$lng")
    val mapIntent = Intent(Intent.ACTION_VIEW, gmmIntentUri).setPackage("com.google.android.apps.maps")
    runCatching { context.startActivity(mapIntent) }.onFailure {
        runCatching {
            val fallback = Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$lat,$lng(${Uri.encode(label)})")
            context.startActivity(Intent(Intent.ACTION_VIEW, fallback))
        }
    }
}

// =========================================================================
// 2. STUDENTS TAB — Search, Photo/Class List, Gated "+ Add Student" w/ Face Scan
// =========================================================================
@Composable
private fun DriverStudentsScreen(
    state: DriverUiState,
    onCallParent: (studentName: String, phone: String) -> Unit,
    vm: DriverViewModel
) {
    val bus = state.dashboard.bus
    val addUnlocked = bus.tripActive && bus.canAssignStudentLocation
    val classOptions = remember(state.students) {
        listOf("All") + state.students.map { it.className.trim() }.filter { it.isNotBlank() }.distinct()
    }

    val filtered = state.students.filter { st ->
        val qOk = state.manifestSearch.isBlank() ||
            st.fullName.contains(state.manifestSearch, ignoreCase = true) ||
            st.admissionNo.contains(state.manifestSearch, ignoreCase = true) ||
            st.stopName.contains(state.manifestSearch, ignoreCase = true)
        val cOk = state.selectedClassFilter == "All" || st.className.equals(state.selectedClassFilter, ignoreCase = true)
        qOk && cOk
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Bus Students (${filtered.size})", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text(
                            "Bus ${bus.busNumber} · ${bus.routeName}",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    Button(
                        onClick = vm::openAssignStudentSheet,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(36.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (addUnlocked) EduColors.DriverRoyalBlue else Color(0xFF64748B)
                        )
                    ) {
                        Icon(Icons.Outlined.PersonAdd, null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Add Student", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                }

                if (!addUnlocked) {
                    Text(
                        text = if (!bus.tripActive) "Note: Start active Morning/Evening shift to unlock Add Student."
                        else "Note: Admin permission disabled for adding students to this bus.",
                        fontSize = 11.sp,
                        color = EduColors.DriverAmber,
                        fontWeight = FontWeight.Medium
                    )
                }

                OutlinedTextField(
                    value = state.manifestSearch,
                    onValueChange = vm::updateManifestSearch,
                    placeholder = { Text("Search assigned student name, ID or stop...", fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Outlined.Search, null, modifier = Modifier.size(18.dp)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                if (classOptions.size > 2) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        classOptions.forEach { cls ->
                            FilterChip(
                                selected = state.selectedClassFilter == cls,
                                onClick = { vm.updateClassFilter(cls) },
                                label = { Text(cls, fontSize = 11.5.sp) }
                            )
                        }
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                EmptyStateCard(
                    icon = Icons.Outlined.Groups,
                    title = "No matching students",
                    description = "Students assigned to Bus ${bus.busNumber} appear here."
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filtered, key = { it.studentId }) { st ->
                    EnterpriseCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RemoteAvatar(url = st.photoUrl, fallbackText = st.fullName, size = 44.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(st.fullName, fontWeight = FontWeight.Bold, fontSize = 14.5.sp, maxLines = 1)
                                Text(
                                    "${st.className} ${st.sectionName} · Roll ${st.rollNo.ifBlank { st.admissionNo }}",
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    "Stop: ${st.stopName}",
                                    fontSize = 11.5.sp,
                                    color = EduColors.DriverRoyalBlue,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            if (st.parentPhone.isNotBlank()) {
                                IconButton(onClick = { onCallParent(st.fullName, st.parentPhone) }) {
                                    Icon(Icons.Outlined.Call, contentDescription = "Call Parent", tint = EduColors.DriverRoyalBlue)
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        val isBusy = st.studentId in state.markingStudentIds
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = { vm.requestStudentMarkConfirmation(st, "pickup_ok") },
                                enabled = st.pickupStatus != "boarded" && !isBusy,
                                modifier = Modifier.weight(1f).height(34.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = EduColors.Success)
                            ) {
                                Icon(Icons.Outlined.Check, null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isBusy) "..." else "Present", fontSize = 11.5.sp)
                            }

                            Button(
                                onClick = { vm.requestStudentMarkConfirmation(st, "drop_ok") },
                                enabled = st.dropStatus != "dropped" && !isBusy,
                                modifier = Modifier.weight(1f).height(34.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = EduColors.DriverAmber)
                            ) { Text(if (st.dropStatus == "dropped") "Dropped" else "Drop OK", fontSize = 11.5.sp) }

                            OutlinedButton(
                                onClick = { vm.requestStudentMarkConfirmation(st, "missing_student") },
                                enabled = st.pickupStatus != "absent" && !isBusy,
                                modifier = Modifier.weight(1f).height(34.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp)
                            ) { Text("Absent", fontSize = 11.5.sp, color = EduColors.Error) }
                        }
                    }
                }
            }
        }
    }
}

// =========================================================================
// 3. HISTORY TAB — Trips, Pickup/Drop Stop Logs & Emergency Help
// =========================================================================
@Composable
private fun DriverHistoryTabScreen(state: DriverUiState, vm: DriverViewModel) {
    val dash = state.dashboard
    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            EnterpriseCard {
                Text("Today's Summary · Bus ${dash.bus.busNumber}", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    HistoryStatTile("Stops", "${dash.stops.size}")
                    HistoryStatTile("Students", "${dash.totalStudents}")
                    HistoryStatTile("Present", "${dash.boardedToday}", EduColors.Success)
                    HistoryStatTile("Dropped", "${dash.droppedToday}", EduColors.DriverAmber)
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HistoryNavActionCard(
                    label = "Pickup Stops",
                    icon = Icons.Outlined.LocationOn,
                    tint = EduColors.Success,
                    modifier = Modifier.weight(1f),
                    onClick = { vm.openSubPage(DriverSubPage.PICKUP_POINTS) }
                )
                HistoryNavActionCard(
                    label = "Drop Stops",
                    icon = Icons.Outlined.Route,
                    tint = EduColors.DriverAmber,
                    modifier = Modifier.weight(1f),
                    onClick = { vm.openSubPage(DriverSubPage.DROP_POINTS) }
                )
                HistoryNavActionCard(
                    label = "Emergency",
                    icon = Icons.Outlined.ReportProblem,
                    tint = EduColors.Error,
                    modifier = Modifier.weight(1f),
                    onClick = { vm.openSubPage(DriverSubPage.EMERGENCY) }
                )
            }
        }

        item {
            Text("Trip Logs & Timings", fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
        }

        if (dash.recentTrips.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.History,
                    title = "No trip logs yet",
                    description = "Completed morning and evening trips will appear here."
                )
            }
        } else {
            items(dash.recentTrips, key = { it.id }) { trip ->
                val startFmt = formatTripClockTime(trip.startedAt)
                val endFmt = if (trip.endedAt.isNotBlank()) formatTripClockTime(trip.endedAt) else "Ongoing"
                val durationStr = computeTripDurationLabel(trip.startedAt, trip.endedAt, trip.durationMinutes)
                EnterpriseCard {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = CircleShape,
                                color = EduColors.DriverRoyalBlue.copy(alpha = 0.12f),
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Outlined.DirectionsBus, null, tint = EduColors.DriverRoyalBlue, modifier = Modifier.size(19.dp))
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    if (trip.tripType == "afternoon_drop") "Evening Drop Shift" else "Morning Pickup Shift",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    "Duration: $durationStr" + if (trip.distanceKm > 0) " · ${String.format(Locale.US, "%.1f km", trip.distanceKm)}" else "",
                                    fontSize = 11.5.sp,
                                    color = EduColors.DriverRoyalBlue,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            StatusChip(
                                label = trip.status.replaceFirstChar { it.uppercase() },
                                color = if (trip.status == "active") EduColors.Success else EduColors.DriverRoyalBlue
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text("Started At", fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(startFmt, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Ended At", fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(endFmt, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryNavActionCard(
    label: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = modifier.height(64.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(6.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(19.dp))
            Spacer(Modifier.height(4.dp))
            Text(label, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

fun formatTripClockTime(raw: String): String {
    val clean = raw.trim()
    if (clean.isBlank()) return "-"
    val patterns = listOf("yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm")
    for (p in patterns) {
        val parsed = runCatching {
            java.text.SimpleDateFormat(p, Locale.US).parse(clean)
        }.getOrNull()
        if (parsed != null) {
            return java.text.SimpleDateFormat("hh:mm a · dd MMM", Locale.US).format(parsed)
        }
    }
    return clean
}

fun computeTripDurationLabel(startedAt: String, endedAt: String, fallbackMinutes: Int): String {
    val mins = if (fallbackMinutes > 0) {
        fallbackMinutes
    } else if (startedAt.isNotBlank() && endedAt.isNotBlank()) {
        val fmt = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        val t1 = runCatching { fmt.parse(startedAt.trim())?.time }.getOrNull()
        val t2 = runCatching { fmt.parse(endedAt.trim())?.time }.getOrNull()
        if (t1 != null && t2 != null && t2 >= t1) ((t2 - t1) / 60_000L).toInt() else 0
    } else 0
    if (mins <= 0) return if (endedAt.isBlank()) "Running" else "< 1 min"
    val hrs = mins / 60
    val rem = mins % 60
    return if (hrs > 0) "${hrs}h ${rem}m" else "${rem} min"
}

@Composable
private fun HistoryStatTile(label: String, value: String, color: Color = EduColors.DriverRoyalBlue) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = color)
        Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// =========================================================================
// 4. PROFILE TAB — Driver Info, Settings, Operations & Logout
// =========================================================================
@Composable
private fun DriverProfileScreen(
    state: DriverUiState,
    gps: GpsTelemetryState,
    fineLocationGranted: Boolean,
    backgroundLocationGranted: Boolean,
    onRequestPermissions: () -> Unit,
    onRefreshPermissions: () -> Unit,
    onOpenChangePassword: () -> Unit,
    onOpenExpenses: () -> Unit,
    onOpenLeaves: () -> Unit,
    onOpenSalary: () -> Unit,
    onOpenSessions: () -> Unit,
    vm: DriverViewModel
) {
    val ctx = LocalContext.current
    val drv = state.dashboard.driver
    val bus = state.dashboard.bus

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            EnterpriseCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RemoteAvatar(
                        url = drv.photoUrl.ifBlank { state.session.user.avatarUrl },
                        fallbackText = drv.fullName.ifBlank { state.session.user.fullName },
                        size = 58.dp
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(drv.fullName.ifBlank { state.session.user.fullName }, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                        Text(
                            "Driver ID: ${drv.employeeId.ifBlank { state.session.user.employeeId.ifBlank { "DRV-${state.session.user.id}" } }}",
                            fontSize = 12.sp,
                            color = EduColors.DriverRoyalBlue,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text("Mobile: ${drv.phone.ifBlank { state.session.user.phone.ifBlank { "-" } }}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                ProfileMetaRow("Assigned Bus", "${bus.busNumber} (${bus.registrationNo.ifBlank { "-" }})")
                ProfileMetaRow("Assigned Route", bus.routeName.ifBlank { "Not assigned" })
                if (drv.licenseNo.isNotBlank()) ProfileMetaRow("Driving License", drv.licenseNo)
                if (drv.attendantName.isNotBlank()) ProfileMetaRow("Bus Attendant", "${drv.attendantName} (${drv.attendantPhone})")
                if (drv.emergencyContact.isNotBlank()) ProfileMetaRow("Emergency Contact", drv.emergencyContact)
            }
        }

        item {
            EnterpriseCard {
                Text("App Settings & Permissions", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Notifications, null, tint = EduColors.DriverRoyalBlue, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Push Notifications", fontWeight = FontWeight.Medium, fontSize = 13.5.sp)
                        Text("Route updates, instructions & alerts", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = state.pushAlertsEnabled, onCheckedChange = { vm.togglePushAlerts() })
                }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.DarkMode, null, tint = EduColors.DriverNavy, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Dark Theme", fontWeight = FontWeight.Medium, fontSize = 13.5.sp)
                        Text("Night mode for low-light driving", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = state.darkTheme, onCheckedChange = { vm.toggleDarkTheme() })
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("GPS & Background Location", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text(
                            if (fineLocationGranted && backgroundLocationGranted) "All-time GPS granted · ${gps.batteryMode.label}"
                            else if (fineLocationGranted) "Foreground GPS granted · Allow all time"
                            else "GPS permission required",
                            fontSize = 11.sp,
                            color = if (fineLocationGranted && backgroundLocationGranted) EduColors.Success else EduColors.DriverAmber
                        )
                    }
                    TextButton(onClick = { onRequestPermissions(); onRefreshPermissions() }) { Text("Configure") }
                    TextButton(onClick = {
                        runCatching {
                            ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null)))
                        }
                    }) { Text("Settings") }
                }
            }
        }

        item {
            EnterpriseCard {
                Text("Driver Operations & Security", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(Modifier.height(4.dp))
                ProfileActionRow(Icons.Outlined.Lock, "Change Password", "Update your driver login password", onOpenChangePassword)
                ProfileActionRow(Icons.Outlined.LocalGasStation, "Fuel & Maintenance (${state.expenses.size})", "Log diesel, repair & toll expenses", onOpenExpenses)
                ProfileActionRow(Icons.AutoMirrored.Outlined.EventNote, "Leave Requests (${state.leaves.size})", "Apply for leave & view approvals", onOpenLeaves)
                ProfileActionRow(Icons.AutoMirrored.Outlined.ReceiptLong, "Salary Slips (${state.salarySlips.size})", "View monthly payroll records", onOpenSalary)
                ProfileActionRow(Icons.Outlined.Security, "Active Sessions (${state.sessions.size})", "Signed-in mobile devices", onOpenSessions)
            }
        }

        item {
            Button(
                onClick = vm::requestLogout,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = EduColors.Error)
            ) {
                Icon(Icons.AutoMirrored.Outlined.Logout, null)
                Spacer(Modifier.width(8.dp))
                Text("Logout from Driver App", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ProfileMetaRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ProfileActionRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(shape = RoundedCornerShape(10.dp), color = EduColors.DriverRoyalBlue.copy(alpha = 0.1f), modifier = Modifier.size(36.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = EduColors.DriverRoyalBlue, modifier = Modifier.size(19.dp))
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
            Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.Outlined.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// =========================================================================
// 5. BOTTOM SHEET MODALS (Prefix Add Student -> Face Scan -> Location Submit)
// =========================================================================
@Composable
private fun StudentAssignmentSheetContent(state: DriverUiState, vm: DriverViewModel) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Add Student to Bus & Route", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text(
            "Type starting letters (e.g. 'Din') to list matching students, scan their face, and set Location Name.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = state.lookupQuery,
            onValueChange = vm::searchStudentsForAssignment,
            placeholder = { Text("Type student name prefix (e.g. Din)...") },
            leadingIcon = { Icon(Icons.Outlined.Search, null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        if (state.studentFaceWarning != null) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = EduColors.Error.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, EduColors.Error.copy(alpha = 0.6f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Face Verification Blocked", fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = EduColors.Error)
                        Spacer(Modifier.height(2.dp))
                        Text(state.studentFaceWarning!!, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurface)
                    }
                    IconButton(onClick = vm::dismissStudentFaceWarning, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Outlined.Close, contentDescription = "Dismiss warning", tint = EduColors.Error, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
        if (state.isSearchingLookup) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        LazyColumn(
            modifier = Modifier.height(340.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (state.lookupResults.isEmpty() && !state.isSearchingLookup) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.Groups,
                        title = "No matching students",
                        description = if (state.lookupQuery.isBlank()) "Enter the starting letters of a student's name." else "No active students start with '${state.lookupQuery}'."
                    )
                }
            } else {
                items(state.lookupResults, key = { it.studentId }) { stu ->
                    EnterpriseCard(onClick = { vm.startStudentFaceScan(stu) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RemoteAvatar(url = stu.photoUrl, fallbackText = stu.fullName, size = 44.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(stu.fullName, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text(
                                    "${stu.className} ${stu.sectionName} · ${stu.admissionNo}",
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (stu.busNumber.isNotBlank()) {
                                    Text("Bus: ${stu.busNumber} (${stu.stopName})", fontSize = 11.sp, color = EduColors.DriverRoyalBlue)
                                }
                                Text(
                                    text = if (stu.hasFaceSource) "Face ID / Photo Ready" else "Face Not Enrolled · Admin Upload Required",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (stu.hasFaceSource) EduColors.Success else EduColors.Error
                                )
                            }
                            Button(
                                onClick = { vm.startStudentFaceScan(stu) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (stu.hasFaceSource) EduColors.DriverRoyalBlue else EduColors.Error
                                )
                            ) {
                                Icon(Icons.Outlined.Face, null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (stu.hasFaceSource) "Scan" else "No Face", fontSize = 11.5.sp)
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun StudentLocationEditorSheetContent(state: DriverUiState, vm: DriverViewModel) {
    val ed = state.locationEditor
    val student = ed.student ?: return
    val bus = state.dashboard.bus
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RemoteAvatar(url = student.photoUrl, fallbackText = student.fullName, size = 44.dp)
            Spacer(Modifier.width(10.dp))
            Column {
                Text("Face Verified · Assign Location", fontWeight = FontWeight.Bold, fontSize = 15.5.sp, color = EduColors.Success)
                Text("${student.fullName} · ${student.className} ${student.sectionName}", fontSize = 12.5.sp, color = EduColors.DriverNavy, fontWeight = FontWeight.SemiBold)
            }
        }

        OutlinedTextField(
            value = ed.pickupAddress,
            onValueChange = { v -> vm.updateLocationEditor { it.copy(pickupAddress = v, dropAddress = v) } },
            label = { Text("Location Name / Bus Stop *") },
            placeholder = { Text("e.g. Nangli Circle / Main Gate") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        if (state.dashboard.stops.isNotEmpty()) {
            Text("Or pick an existing route stop:", fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                state.dashboard.stops.forEach { stop ->
                    FilterChip(
                        selected = ed.selectedStopId == stop.id,
                        onClick = {
                            vm.updateLocationEditor {
                                it.copy(selectedStopId = stop.id, pickupAddress = stop.stopName, dropAddress = stop.stopName)
                            }
                        },
                        label = { Text(stop.stopName, fontSize = 11.5.sp) }
                    )
                }
            }
        }

        OutlinedButton(
            onClick = { vm.captureCurrentGpsForEditor(GpsCaptureTarget.PICKUP) },
            enabled = !ed.isCapturingGps,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Outlined.GpsFixed, null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                if (ed.pickupLatText.isNotBlank()) "GPS Captured: ${ed.pickupLatText}, ${ed.pickupLngText} (Tap to refresh)"
                else "Capture Current Bus GPS",
                fontSize = 11.5.sp
            )
        }

        Text(
            "Submitting assigns ${student.fullName} to Bus ${bus.busNumber} (${bus.routeName}) and sends a bus assignment notification to the student.",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (!state.errorMessage.isNullOrBlank()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = EduColors.Error.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, EduColors.Error.copy(alpha = 0.5f))
            ) {
                Text(
                    text = state.errorMessage,
                    modifier = Modifier.padding(10.dp),
                    color = EduColors.Error,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Button(
            onClick = vm::saveStudentLocationAssignment,
            enabled = !ed.isSaving,
            modifier = Modifier.fillMaxWidth().height(46.dp),
            colors = ButtonDefaults.buttonColors(containerColor = EduColors.DriverRoyalBlue)
        ) {
            Text(if (ed.isSaving) "Assigning & Notifying..." else "Submit & Notify Student", fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(14.dp))
    }
}

@Composable
private fun ExpensesModalContent(state: DriverUiState, vm: DriverViewModel) {
    var category by remember { mutableStateOf("fuel") }
    var amount by remember { mutableStateOf("") }
    var liters by remember { mutableStateOf("") }
    var odo by remember { mutableStateOf("") }
    var vendor by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Fuel & Maintenance Logs", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("fuel", "maintenance", "repair", "other").forEach { cat ->
                FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat.replaceFirstChar { it.uppercase() }, fontSize = 11.sp) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Amount (Rs)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
            OutlinedTextField(value = liters, onValueChange = { liters = it }, label = { Text("Liters (opt)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = odo, onValueChange = { odo = it }, label = { Text("Odometer km") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
            OutlinedTextField(value = vendor, onValueChange = { vendor = it }, label = { Text("Pump / Workshop") }, modifier = Modifier.weight(1f))
        }
        OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth())
        Button(
            onClick = {
                vm.addExpense(category, amount, liters, odo, vendor, notes)
                amount = ""; liters = ""; odo = ""; notes = ""
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Outlined.Add, null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Save Expense")
        }

        state.expenses.forEach { e ->
            EnterpriseCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${e.title} (${e.category})", fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                        Text("${e.createdAt} · ${e.status}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("Rs ${String.format(Locale.US, "%.0f", e.amount)}", fontWeight = FontWeight.Bold, color = EduColors.DriverNavy)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun LeavesModalContent(state: DriverUiState, vm: DriverViewModel) {
    var from by remember { mutableStateOf("") }
    var to by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("Casual Leave") }
    var reason by remember { mutableStateOf("") }

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Driver Leave Requests", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = from, onValueChange = { from = it }, label = { Text("From YYYY-MM-DD") }, modifier = Modifier.weight(1f))
            OutlinedTextField(value = to, onValueChange = { to = it }, label = { Text("To YYYY-MM-DD") }, modifier = Modifier.weight(1f))
        }
        OutlinedTextField(value = type, onValueChange = { type = it }, label = { Text("Leave Type") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Reason") }, modifier = Modifier.fillMaxWidth())
        Button(
            onClick = { vm.applyLeave(from, to, type, reason); reason = "" },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Submit Leave Application") }

        state.leaves.forEach { lv ->
            EnterpriseCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${lv.leaveType}: ${lv.fromDate} -> ${lv.toDate}", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text(lv.reason, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    StatusChip(lv.status.replaceFirstChar { it.uppercase() }, if (lv.status == "approved") EduColors.Success else EduColors.Warning)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun SalarySlipsModalContent(state: DriverUiState) {
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("My Salary Slips", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        if (state.salarySlips.isEmpty()) {
            Text("No salary slips generated yet.", fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            state.salarySlips.forEach { sl ->
                EnterpriseCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Month ${sl.month}/${sl.year}", fontWeight = FontWeight.Bold)
                            Text("Status: ${sl.status}", fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("Rs ${String.format(Locale.US, "%.0f", sl.netSalary)}", fontWeight = FontWeight.ExtraBold, color = EduColors.Success)
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
    }
}

@Composable
private fun SessionsModalContent(state: DriverUiState) {
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Active Signed-In Sessions", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        state.sessions.forEach { s ->
            EnterpriseCard {
                Text(s.deviceName.ifBlank { "Android Device" }, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                Text("${s.devicePlatform} · ${s.ipAddress}", fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Last used: ${s.lastUsedAt}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(14.dp))
    }
}
