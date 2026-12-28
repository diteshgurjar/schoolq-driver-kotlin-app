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
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DirectionsBus
import androidx.compose.material.icons.outlined.EditLocationAlt
import androidx.compose.material.icons.outlined.EventNote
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
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.Route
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
import com.educore.driver.data.AssignedStudentItem
import com.educore.driver.data.RouteStopItem
import com.educore.driver.gps.GpsAdaptivePolicy
import com.educore.driver.gps.GpsBatteryMode
import com.educore.driver.gps.GpsTelemetryState
import com.educore.ui.components.EmptyStateCard
import com.educore.ui.components.EnterpriseCard
import com.educore.ui.components.ErrorStateBanner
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
                        Triple(DriverTab.NAVIGATION, Icons.Outlined.Navigation, "Navigation"),
                        Triple(DriverTab.STUDENTS, Icons.Outlined.Groups, "Students"),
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
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(state.errorMessage!!, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = EduColors.Error, modifier = Modifier.weight(1f))
                        Icon(Icons.Outlined.Close, null, tint = EduColors.Error, modifier = Modifier.size(16.dp))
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
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.CheckCircle, null, tint = EduColors.Success, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(state.actionMessage!!, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = EduColors.Success, modifier = Modifier.weight(1f))
                        Icon(Icons.Outlined.Close, null, tint = EduColors.Success, modifier = Modifier.size(15.dp))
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
                        onMarkStudentSafety = { st, action -> vm.markStudentSafety(st, action) }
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
                        onMarkStudentSafety = { st, action -> vm.markStudentSafety(st, action) }
                    )
                    DriverSubPage.TRIP_HISTORY -> TripHistoryScreen(
                        trips = state.dashboard.recentTrips,
                        busNumber = state.dashboard.bus.busNumber,
                        totalStudents = state.dashboard.totalStudents,
                        boardedToday = state.dashboard.boardedToday,
                        droppedToday = state.dashboard.droppedToday,
                        stopsCount = state.dashboard.stops.size,
                        onBack = { vm.openSubPage(DriverSubPage.NONE) }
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
                    DriverSubPage.NONE -> Unit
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
                    DriverTab.NAVIGATION -> DriverNavigationScreen(
                        state = state,
                        gps = gps,
                        vm = vm
                    )
                    DriverTab.STUDENTS -> DriverStudentsScreen(
                        state = state,
                        onCallParent = { name, phone -> pendingCallParent = name to phone },
                        vm = vm
                    )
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

    // End Trip Mandatory Confirmation Dialog
    if (state.showEndTripDialog) {
        AlertDialog(
            onDismissRequest = vm::dismissEndTripConfirmation,
            title = { Text("End Active Bus Trip?", fontWeight = FontWeight.Bold) },
            text = {
                Text("Ending the trip immediately stops background GPS updates and notifies families. Confirm how this trip concluded.")
            },
            confirmButton = {
                Button(onClick = { vm.confirmEndTrip(atSchool = true) }, colors = ButtonDefaults.buttonColors(containerColor = EduColors.DriverRoyalBlue)) {
                    Text("Reached School")
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { vm.confirmEndTrip(atSchool = false) }) { Text("End & Park") }
                    TextButton(onClick = vm::dismissEndTripConfirmation) { Text("Keep Active") }
                }
            }
        )
    }

    if (state.showLogoutBlockedDialog) {
        AlertDialog(
            onDismissRequest = vm::dismissLogoutBlockedDialog,
            title = { Text("Active Trip Running", fontWeight = FontWeight.Bold) },
            text = { Text("You have an active trip transmitting GPS coordinates. Please end the trip first, or force sign out below.") },
            confirmButton = {
                Button(onClick = vm::dismissLogoutBlockedDialog) { Text("Stay on Trip") }
            },
            dismissButton = {
                TextButton(onClick = vm::signOutNow) {
                    Text("End Tracking & Logout", color = EduColors.Error)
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

    // Student Assignment Lookup Sheet (Admin Permission Gated)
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

// =========================================================================
// 1. HOME DASHBOARD — Exact A to G Order, Compact Single-Viewport Priority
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
    val completedStops = stops.count { it.completedToday }
    val remainingStops = (stops.size - completedStops).coerceAtLeast(0)
    val totalStudents = if (dash.totalStudents > 0) dash.totalStudents else state.students.size
    val pickedStudents = maxOf(dash.boardedToday, state.students.count { it.pickupStatus == "boarded" || it.boardingStatus == "boarded" })
    val remainingStudents = (totalStudents - pickedStudents).coerceAtLeast(0)
    val nextStop = stops.firstOrNull { !it.completedToday } ?: stops.firstOrNull()

    val curLat = gps.lastLat ?: state.currentOneShotGps?.first ?: bus.currentLat
    val curLng = gps.lastLng ?: state.currentOneShotGps?.second ?: bus.currentLng
    val nextDistMeters = if (curLat != null && curLng != null && nextStop?.latitude != null && nextStop.longitude != null) {
        GpsAdaptivePolicy.haversineMeters(curLat, curLng, nextStop.latitude, nextStop.longitude)
    } else null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Compact App Bar (School Name + Offline/Online Pill + Notifications Bell)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RemoteAvatar(
                url = dash.schoolCampus.logoUrl.ifBlank { state.branding.logoUrl },
                fallbackText = dash.schoolCampus.name,
                size = 34.dp
            )
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    dash.schoolCampus.name.ifBlank { state.branding.schoolName },
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val isOffline = dash.isCachedOffline || !gps.isOnline
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = if (isOffline) EduColors.Warning.copy(alpha = 0.14f) else EduColors.Success.copy(alpha = 0.14f)
                    ) {
                        Text(
                            if (isOffline) "Offline Cache" else if (gps.isTracking) "GPS Live" else "Connected",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isOffline) EduColors.DriverAmber else EduColors.Success,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                        )
                    }
                    if (state.pendingOfflineActionCount > 0 || gps.pendingOfflineCount > 0) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "${state.pendingOfflineActionCount + gps.pendingOfflineCount} queued",
                            fontSize = 10.sp,
                            color = EduColors.DriverRoyalBlue,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            IconButton(onClick = vm::refreshAll, modifier = Modifier.size(34.dp)) {
                if (state.isRefreshing) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                else Icon(Icons.Outlined.Refresh, contentDescription = "Refresh", modifier = Modifier.size(19.dp))
            }
            IconButton(onClick = { vm.openSubPage(DriverSubPage.NOTIFICATIONS) }, modifier = Modifier.size(36.dp)) {
                BadgedBox(
                    badge = {
                        if (state.unreadNotifications > 0) {
                            Badge(containerColor = EduColors.Error) {
                                Text("${state.unreadNotifications}", fontSize = 9.sp, color = Color.White)
                            }
                        }
                    }
                ) {
                    Icon(Icons.Outlined.Notifications, contentDescription = "Notifications", modifier = Modifier.size(21.dp))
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
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.GpsFixed, null, tint = EduColors.DriverAmber, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (!fineLocationGranted) "Tap to allow GPS permission for live route tracking"
                        else "Allow 'All the time' location so background GPS stays active",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF9A3412)
                    )
                }
            }
        }

        // A. BUS NUMBER + B. ROUTE NAME (Unified Premium Navy Hero Card)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = EduColors.DriverNavy,
            shadowElevation = 3.dp
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            listOf(EduColors.DriverNavy, Color(0xFF1A3A6E))
                        )
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    // A. BUS NUMBER
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = EduColors.DriverRoyalBlue,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Outlined.DirectionsBus, null, tint = Color.White, modifier = Modifier.size(20.dp))
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "BUS ${bus.busNumber.ifBlank { "UNASSIGNED" }}",
                                    color = Color.White,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.4.sp
                                )
                                if (bus.registrationNo.isNotBlank() && !bus.registrationNo.equals(bus.busNumber, true)) {
                                    Text(bus.registrationNo, color = Color(0xFFCBD5E1), fontSize = 11.sp)
                                }
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (bus.tripActive) EduColors.Success else Color.White.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = when {
                                    gps.isPaused -> "PAUSED"
                                    bus.tripActive -> "LIVE TRIP"
                                    else -> bus.tripStatus.replace("_", " ").uppercase()
                                },
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }

                    // B. ROUTE NAME
                    HorizontalDivider(color = Color.White.copy(alpha = 0.12f), modifier = Modifier.padding(vertical = 3.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.Route, null, tint = Color(0xFF93C5FD), modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = bus.routeName.ifBlank { "No Route Assigned" },
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        val tripBadge = when {
                            bus.activeTripType == "afternoon_drop" -> "Afternoon Drop"
                            bus.activeTripType == "morning_pickup" -> "Morning Pickup"
                            else -> "Ready"
                        }
                        Text(tripBadge, color = Color(0xFF93C5FD), fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }

        // C. DRIVER INFORMATION
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RemoteAvatar(
                    url = dash.driver.photoUrl.ifBlank { state.session.user.avatarUrl },
                    fallbackText = dash.driver.fullName.ifBlank { state.session.user.fullName },
                    size = 40.dp
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        dash.driver.fullName.ifBlank { state.session.user.fullName.ifBlank { "Driver" } },
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        maxLines = 1
                    )
                    Text(
                        "ID: ${dash.driver.employeeId.ifBlank { state.session.user.employeeId.ifBlank { "DRV-${state.session.user.id}" } }} · Bus ${bus.busNumber}",
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                StatusChip(
                    label = if (dash.checkInStatus == "present") "On Duty" else "Active",
                    color = EduColors.DriverRoyalBlue
                )
            }
        }

        // D. TODAY'S TRIP (Compact 4-Metric Row)
        val pickupLabel = if (bus.activeTripType == "morning_pickup" && bus.tripActive) "Live" else if (pickedStudents > 0 || completedStops > 0) "Done" else "Pending"
        val dropLabel = if (bus.activeTripType == "afternoon_drop" && bus.tripActive) "Live" else if (dash.droppedToday > 0) "Done" else "Pending"
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CompactMetricBox("Pickup", pickupLabel, if (pickupLabel == "Live") EduColors.Success else EduColors.DriverRoyalBlue, Modifier.weight(1f))
            CompactMetricBox("Drop", dropLabel, if (dropLabel == "Live") EduColors.DriverAmber else EduColors.DriverNavy, Modifier.weight(1f))
            CompactMetricBox("Stops", "$completedStops/${stops.size}", EduColors.DriverRoyalBlue, Modifier.weight(1f))
            CompactMetricBox("Students", "$pickedStudents/$totalStudents", EduColors.Success, Modifier.weight(1f))
        }

        // E. QUICK ACTIONS (4x2 Crisp Enterprise Grid)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                QuickActionTile(
                    label = if (bus.tripActive) (if (gps.isPaused) "Resume" else "Pause Trip") else "Start Pickup",
                    icon = if (bus.tripActive) (if (gps.isPaused) Icons.Outlined.PlayArrow else Icons.Outlined.PauseCircle) else Icons.Outlined.PlayArrow,
                    tint = if (bus.tripActive) EduColors.Warning else EduColors.Success,
                    modifier = Modifier.weight(1f)
                ) {
                    if (bus.tripActive) vm.pauseOrResumeTrip() else vm.startTrip("morning_pickup")
                }
                QuickActionTile(
                    label = if (bus.tripActive) "End Trip" else "Start Drop",
                    icon = if (bus.tripActive) Icons.Outlined.StopCircle else Icons.Outlined.DirectionsBus,
                    tint = if (bus.tripActive) EduColors.Error else EduColors.DriverAmber,
                    modifier = Modifier.weight(1f)
                ) {
                    if (bus.tripActive) vm.requestEndTripConfirmation() else vm.startTrip("afternoon_drop")
                }
                QuickActionTile(
                    label = "Live Nav",
                    icon = Icons.Outlined.Navigation,
                    tint = EduColors.DriverRoyalBlue,
                    modifier = Modifier.weight(1f)
                ) { vm.selectTab(DriverTab.NAVIGATION) }
                QuickActionTile(
                    label = "Pickup Pts",
                    icon = Icons.Outlined.Place,
                    tint = EduColors.Success,
                    modifier = Modifier.weight(1f)
                ) { vm.openSubPage(DriverSubPage.PICKUP_POINTS) }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                QuickActionTile(
                    label = "Drop Pts",
                    icon = Icons.Outlined.LocationOn,
                    tint = EduColors.DriverAmber,
                    modifier = Modifier.weight(1f)
                ) { vm.openSubPage(DriverSubPage.DROP_POINTS) }
                QuickActionTile(
                    label = "Students",
                    icon = Icons.Outlined.Groups,
                    tint = EduColors.DriverRoyalBlue,
                    modifier = Modifier.weight(1f)
                ) { vm.selectTab(DriverTab.STUDENTS) }
                QuickActionTile(
                    label = "History",
                    icon = Icons.Outlined.History,
                    tint = EduColors.DriverNavy,
                    modifier = Modifier.weight(1f)
                ) { vm.openSubPage(DriverSubPage.TRIP_HISTORY) }
                QuickActionTile(
                    label = "Emergency",
                    icon = Icons.Outlined.ReportProblem,
                    tint = EduColors.Error,
                    modifier = Modifier.weight(1f)
                ) { vm.openSubPage(DriverSubPage.EMERGENCY) }
            }
        }

        // F. TRIP PROGRESS
        val progress = if (stops.isNotEmpty()) completedStops.toFloat() / stops.size.toFloat() else 0f
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Trip Progress", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                    Text(
                        "$completedStops of ${stops.size} stops · $remainingStops left · $remainingStudents stu pending",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(99.dp)),
                    color = EduColors.DriverRoyalBlue,
                    trackColor = EduColors.DriverRoyalBlue.copy(alpha = 0.14f)
                )
            }
        }

        // G. NEXT STOP
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFEFF6FF)),
            border = BorderStroke(1.dp, EduColors.DriverRoyalBlue.copy(alpha = 0.25f))
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("NEXT STOP", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = EduColors.DriverRoyalBlue)
                    Text(
                        text = nextStop?.stopName ?: "All stops completed / Campus",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = EduColors.DriverNavy,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (nextStop != null) {
                        val stuCount = state.students.count {
                            (it.stopId > 0 && it.stopId == nextStop.id) || it.stopName.equals(nextStop.stopName, true)
                        }.let { if (it > 0) it else nextStop.studentCount }
                        val distStr = formatDistanceText(nextDistMeters)
                        val etaStr = if (nextDistMeters != null) "${estimateEtaMinutes(nextDistMeters, gps.lastSpeedKmh)} min" else nextStop.arrivalTime
                        Text(
                            "$distStr · ETA $etaStr · $stuCount student${if (stuCount == 1) "" else "s"}",
                            fontSize = 11.5.sp,
                            color = Color(0xFF334155),
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        if (nextStop != null) vm.navigateToStop(nextStop) else vm.selectTab(DriverTab.NAVIGATION)
                    },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = EduColors.DriverRoyalBlue)
                ) {
                    Icon(Icons.Outlined.Navigation, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Navigate", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun CompactMetricBox(title: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, fontWeight = FontWeight.ExtraBold, fontSize = 13.5.sp, color = color, maxLines = 1)
            Text(title, fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = modifier.height(66.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(shape = CircleShape, color = tint.copy(alpha = 0.12f), modifier = Modifier.size(28.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(16.dp))
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(label, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

// =========================================================================
// 2. LIVE GOOGLE MAPS + TURN-BY-TURN NAVIGATION SCREEN
// =========================================================================
@Composable
private fun DriverNavigationScreen(
    state: DriverUiState,
    gps: GpsTelemetryState,
    vm: DriverViewModel
) {
    val ctx = LocalContext.current
    val dash = state.dashboard
    val bus = dash.bus
    val stops = dash.stops

    val busLat = gps.lastLat ?: state.currentOneShotGps?.first ?: bus.currentLat
    val busLng = gps.lastLng ?: state.currentOneShotGps?.second ?: bus.currentLng
    val speedKmh = if (gps.isTracking) gps.lastSpeedKmh else bus.currentSpeedKmh
    val headingDeg = if (gps.isTracking) gps.lastHeadingDeg else bus.currentHeadingDeg

    val nextStop = state.selectedStopForNav
        ?: stops.firstOrNull { !it.completedToday }
        ?: stops.firstOrNull()

    var tappedStop by remember { mutableStateOf<RouteStopItem?>(null) }
    var zoomReq by remember { mutableStateOf(0 to 0) }
    var recenterNonce by remember { mutableIntStateOf(0) }
    var overviewNonce by remember { mutableIntStateOf(0) }

    val road = state.roadRoute
    val fallbackDist = if (busLat != null && busLng != null && nextStop?.latitude != null && nextStop.longitude != null) {
        GpsAdaptivePolicy.haversineMeters(busLat, busLng, nextStop.latitude, nextStop.longitude)
    } else null
    val displayDist = road?.distanceMeters ?: fallbackDist
    val displayEtaMin = if (road != null) (road.durationSeconds / 60.0).toInt().coerceAtLeast(1)
    else estimateEtaMinutes(displayDist, speedKmh)

    Box(modifier = Modifier.fillMaxSize()) {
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
            onStopSelected = { clicked -> tappedStop = clicked },
            modifier = Modifier.fillMaxSize()
        )

        // Top Turn-by-Turn Instruction Banner
        Card(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = EduColors.DriverNavy.copy(alpha = 0.96f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = EduColors.DriverRoyalBlue,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.TurnRight, null, tint = Color.White, modifier = Modifier.size(24.dp))
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (nextStop != null) "NEXT STOP: ${nextStop.stopName}" else "DESTINATION: ${dash.schoolCampus.name}",
                        color = Color(0xFF93C5FD),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = road?.nextInstruction ?: if (nextStop != null) "Head toward ${nextStop.stopName}" else "Follow route to campus",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val speedStr = String.format(Locale.US, "%.0f km/h", speedKmh)
                    Text(
                        text = "Distance: ${formatDistanceText(displayDist)} · ETA: $displayEtaMin min · $speedStr",
                        color = Color(0xFFE2E8F0),
                        fontSize = 11.5.sp
                    )
                }
            }
        }

        // Right-side Map Controls (Auto-follow, Satellite, Overview, Recenter, Zoom +/-)
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MapControlFab(
                icon = Icons.Outlined.MyLocation,
                tint = if (state.autoFollowBus) EduColors.DriverRoyalBlue else EduColors.DriverNavy,
                desc = "Recenter"
            ) {
                vm.setAutoFollowBus(true)
                recenterNonce++
            }
            MapControlFab(icon = Icons.Outlined.Route, tint = EduColors.DriverNavy, desc = "Route Overview") {
                vm.setAutoFollowBus(false)
                overviewNonce++
            }
            MapControlFab(
                icon = Icons.Outlined.Layers,
                tint = if (state.isSatelliteMap) EduColors.DriverRoyalBlue else EduColors.DriverNavy,
                desc = "Satellite View"
            ) { vm.toggleSatelliteMap() }
            MapControlFab(icon = Icons.Outlined.ZoomIn, tint = EduColors.DriverNavy, desc = "Zoom In") {
                zoomReq = (zoomReq.first + 1) to 1
            }
            MapControlFab(icon = Icons.Outlined.ZoomOut, tint = EduColors.DriverNavy, desc = "Zoom Out") {
                zoomReq = (zoomReq.first + 1) to -1
            }
        }

        // Bottom Card: Marker Info Popup OR Active Trip / Next Stop Controls
        val cardStop = tappedStop ?: nextStop
        Card(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(12.dp),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
            border = BorderStroke(1.dp, Color(0xFFDCE6F7))
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (cardStop != null) {
                    val stopDist = if (busLat != null && busLng != null && cardStop.latitude != null && cardStop.longitude != null) {
                        GpsAdaptivePolicy.haversineMeters(busLat, busLng, cardStop.latitude, cardStop.longitude)
                    } else null
                    val stuCount = state.students.count {
                        (it.stopId > 0 && it.stopId == cardStop.id) || it.stopName.equals(cardStop.stopName, true)
                    }.let { if (it > 0) it else cardStop.studentCount }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    cardStop.stopName,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.5.sp,
                                    color = EduColors.DriverNavy,
                                    maxLines = 1
                                )
                                Spacer(Modifier.width(6.dp))
                                StatusChip(
                                    label = if (cardStop.completedToday) "Completed" else "#${cardStop.sequenceOrder}",
                                    color = if (cardStop.completedToday) EduColors.Success else EduColors.DriverRoyalBlue
                                )
                            }
                            Text(
                                "Scheduled: ${cardStop.arrivalTime} · $stuCount students · ${formatDistanceText(stopDist)}",
                                fontSize = 11.5.sp,
                                color = Color(0xFF475569)
                            )
                        }
                        if (tappedStop != null) {
                            IconButton(onClick = { tappedStop = null }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Outlined.Close, contentDescription = "Close", modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                if (cardStop.latitude != null && cardStop.longitude != null) {
                                    openExternalGoogleMaps(ctx, cardStop.latitude, cardStop.longitude, cardStop.stopName)
                                }
                            },
                            modifier = Modifier.weight(1f).height(38.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Outlined.Navigation, null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("G-Maps", fontSize = 11.5.sp)
                        }
                        Button(
                            onClick = {
                                vm.notifyStopReached(cardStop)
                                tappedStop = null
                            },
                            modifier = Modifier.weight(1f).height(38.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = EduColors.Success)
                        ) {
                            Icon(Icons.Outlined.CheckCircle, null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Mark Arrived", fontSize = 11.5.sp)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val modeColor = when (gps.batteryMode) {
                        GpsBatteryMode.HIGH_ACCURACY -> EduColors.Success
                        GpsBatteryMode.BALANCED_STATIONARY -> EduColors.DriverRoyalBlue
                        GpsBatteryMode.PAUSED -> EduColors.Warning
                        GpsBatteryMode.STOPPED -> Color(0xFF64748B)
                    }
                    Text(
                        text = if (gps.isTracking) "GPS ±${gps.lastAccuracyMeters.toInt()}m · ${gps.batteryMode.label}" else "Trip Idle",
                        fontSize = 10.5.sp,
                        color = modeColor,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (bus.tripActive) {
                        OutlinedButton(
                            onClick = vm::pauseOrResumeTrip,
                            modifier = Modifier.height(34.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp)
                        ) { Text(if (gps.isPaused) "Resume" else "Pause", fontSize = 11.sp) }
                        Button(
                            onClick = vm::requestEndTripConfirmation,
                            modifier = Modifier.height(34.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = EduColors.Error)
                        ) { Text("End Trip", fontSize = 11.sp) }
                    } else {
                        Button(
                            onClick = { vm.startTrip("morning_pickup") },
                            modifier = Modifier.height(34.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = EduColors.DriverRoyalBlue)
                        ) { Text("Start Trip", fontSize = 11.5.sp) }
                    }
                }
            }
        }
    }
}

@Composable
private fun MapControlFab(icon: ImageVector, tint: Color, desc: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color.White,
        shadowElevation = 4.dp,
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        modifier = Modifier.size(40.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = desc, tint = tint, modifier = Modifier.size(20.dp))
        }
    }
}

private fun openExternalGoogleMaps(context: Context, lat: Double, lng: Double, label: String) {
    val gmmIntentUri = Uri.parse("google.navigation:q=$lat,$lng")
    val mapIntent = Intent(Intent.ACTION_VIEW, gmmIntentUri).setPackage("com.google.android.apps.maps")
    runCatching {
        context.startActivity(mapIntent)
    }.onFailure {
        runCatching {
            val fallback = Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$lat,$lng(${Uri.encode(label)})")
            context.startActivity(Intent(Intent.ACTION_VIEW, fallback))
        }
    }
}

// =========================================================================
// 3. STUDENTS SCREEN — Filters, Pickup & Drop Status, Call & Assign Location
// =========================================================================
@Composable
private fun DriverStudentsScreen(
    state: DriverUiState,
    onCallParent: (studentName: String, phone: String) -> Unit,
    vm: DriverViewModel
) {
    val classOptions = remember(state.students) {
        listOf("All") + state.students.map { it.className.trim() }.filter { it.isNotBlank() }.distinct()
    }
    val statusOptions = listOf("All", "Pending", "Boarded", "Dropped", "Absent")

    val filtered = state.students.filter { st ->
        val qOk = state.manifestSearch.isBlank() ||
            st.fullName.contains(state.manifestSearch, ignoreCase = true) ||
            st.admissionNo.contains(state.manifestSearch, ignoreCase = true) ||
            st.stopName.contains(state.manifestSearch, ignoreCase = true)
        val cOk = state.selectedClassFilter == "All" || st.className.equals(state.selectedClassFilter, ignoreCase = true)
        val sOk = when (state.selectedStatusFilter) {
            "Pending" -> st.pickupStatus == "pending" && st.dropStatus == "pending"
            "Boarded" -> st.pickupStatus == "boarded"
            "Dropped" -> st.dropStatus == "dropped"
            "Absent" -> st.pickupStatus == "absent" || st.boardingStatus == "missing"
            else -> true
        }
        qOk && cOk && sOk
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header + Search + Assign Button
        Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Assigned Students (${filtered.size})", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text("Bus ${state.dashboard.bus.busNumber} · ${state.dashboard.bus.routeName}", fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                    if (state.dashboard.bus.canAssignStudentLocation) {
                        Button(
                            onClick = vm::openAssignStudentSheet,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(34.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = EduColors.DriverRoyalBlue)
                        ) {
                            Icon(Icons.Outlined.EditLocationAlt, null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Assign Stop", fontSize = 11.5.sp)
                        }
                    }
                }

                OutlinedTextField(
                    value = state.manifestSearch,
                    onValueChange = vm::updateManifestSearch,
                    placeholder = { Text("Search name, ID or stop...", fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Outlined.Search, null, modifier = Modifier.size(18.dp)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    statusOptions.forEach { st ->
                        FilterChip(
                            selected = state.selectedStatusFilter == st,
                            onClick = { vm.updateStatusFilter(st) },
                            label = { Text(st, fontSize = 11.5.sp) }
                        )
                    }
                    if (classOptions.size > 2) {
                        classOptions.drop(1).forEach { cls ->
                            FilterChip(
                                selected = state.selectedClassFilter == cls,
                                onClick = {
                                    vm.updateClassFilter(if (state.selectedClassFilter == cls) "All" else cls)
                                },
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
                    description = "Students assigned to Bus ${state.dashboard.bus.busNumber} appear here."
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
                                    "Stop: ${st.stopName} (${st.pickupTime})",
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
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusChip(
                                label = "Pickup: ${st.pickupStatus.replaceFirstChar { it.uppercase() }}",
                                color = when (st.pickupStatus) {
                                    "boarded" -> EduColors.Success
                                    "absent" -> EduColors.Error
                                    else -> EduColors.Warning
                                }
                            )
                            StatusChip(
                                label = "Drop: ${st.dropStatus.replaceFirstChar { it.uppercase() }}",
                                color = if (st.dropStatus == "dropped") EduColors.DriverRoyalBlue else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (!st.pickupAddress.isNullOrBlank() || st.pickupLat != null) {
                            val gpsLine = st.pickupAddress.ifBlank {
                                String.format(Locale.US, "GPS %.4f, %.4f", st.pickupLat, st.pickupLng)
                            }
                            Text(
                                "Location: $gpsLine",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }

                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = { vm.markStudentSafety(st, "pickup_ok") },
                                enabled = st.pickupStatus != "boarded",
                                modifier = Modifier.weight(1f).height(34.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = EduColors.Success)
                            ) { Text(if (st.pickupStatus == "boarded") "Boarded" else "Board", fontSize = 11.sp) }

                            Button(
                                onClick = { vm.markStudentSafety(st, "drop_ok") },
                                enabled = st.dropStatus != "dropped",
                                modifier = Modifier.weight(1f).height(34.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = EduColors.DriverAmber)
                            ) { Text(if (st.dropStatus == "dropped") "Dropped" else "Drop OK", fontSize = 11.sp) }

                            OutlinedButton(
                                onClick = { vm.markStudentSafety(st, "missing_student") },
                                enabled = st.pickupStatus != "absent",
                                modifier = Modifier.weight(1f).height(34.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp)
                            ) { Text("Absent", fontSize = 11.sp) }

                            if (state.dashboard.bus.canAssignStudentLocation) {
                                OutlinedButton(
                                    onClick = { vm.openLocationEditorForAssigned(st) },
                                    modifier = Modifier.height(34.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp)
                                ) { Icon(Icons.Outlined.EditLocationAlt, null, modifier = Modifier.size(15.dp)) }
                            }
                        }
                    }
                }
            }
        }
    }
}

// =========================================================================
// 4. PROFILE SCREEN — Details, License, Settings, Operations & Logout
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
        // Profile Header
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
                        Text(
                            drv.fullName.ifBlank { state.session.user.fullName },
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 17.sp
                        )
                        Text(
                            "Driver ID: ${drv.employeeId.ifBlank { state.session.user.employeeId.ifBlank { "DRV-${state.session.user.id}" } }}",
                            fontSize = 12.sp,
                            color = EduColors.DriverRoyalBlue,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "Mobile: ${drv.phone.ifBlank { state.session.user.phone.ifBlank { "-" } }}",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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

        // Settings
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
                            else if (fineLocationGranted) "Foreground GPS granted · Allow all time for closed app"
                            else "GPS permission required",
                            fontSize = 11.sp,
                            color = if (fineLocationGranted && backgroundLocationGranted) EduColors.Success else EduColors.DriverAmber
                        )
                    }
                    TextButton(onClick = {
                        onRequestPermissions()
                        onRefreshPermissions()
                    }) { Text("Configure") }
                    TextButton(onClick = {
                        runCatching {
                            ctx.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null))
                            )
                        }
                    }) { Text("App Settings") }
                }
            }
        }

        // Driver Operations & Security Links
        item {
            EnterpriseCard {
                Text("Driver Operations & Security", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(Modifier.height(4.dp))
                ProfileActionRow(Icons.Outlined.Lock, "Change Password", "Update your driver login password", onOpenChangePassword)
                ProfileActionRow(Icons.Outlined.LocalGasStation, "Fuel & Maintenance (${state.expenses.size})", "Log diesel, repair & toll expenses", onOpenExpenses)
                ProfileActionRow(Icons.Outlined.EventNote, "Leave Requests (${state.leaves.size})", "Apply for leave & view approvals", onOpenLeaves)
                ProfileActionRow(Icons.Outlined.ReceiptLong, "Salary Slips (${state.salarySlips.size})", "View monthly payroll records", onOpenSalary)
                ProfileActionRow(Icons.Outlined.Security, "Active Sessions (${state.sessions.size})", "Signed-in mobile devices", onOpenSessions)
            }
        }

        // Logout Button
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ProfileActionRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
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
        Icon(Icons.Outlined.Badge, null, tint = Color.Transparent)
    }
}

// =========================================================================
// 5. BOTTOM SHEET MODALS (Student Assign / GPS Editor / Expenses / Leaves / Slips)
// =========================================================================
@Composable
private fun StudentAssignmentSheetContent(state: DriverUiState, vm: DriverViewModel) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Assign Student Pickup & Drop Stop", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text(
            "Bus ${state.dashboard.bus.busNumber} · Route ${state.dashboard.bus.routeName}",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = state.lookupQuery,
            onValueChange = vm::searchStudentsForAssignment,
            placeholder = { Text("Search student name, admission no or phone...") },
            leadingIcon = { Icon(Icons.Outlined.Search, null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        if (state.isSearchingLookup) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        LazyColumn(
            modifier = Modifier.height(340.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(state.lookupResults, key = { it.studentId }) { stu ->
                EnterpriseCard(onClick = { vm.openLocationEditor(stu) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stu.fullName, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("${stu.className} ${stu.sectionName} · ${stu.admissionNo}", fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (stu.busNumber.isNotBlank()) {
                                Text("Currently: ${stu.busNumber} (${stu.stopName})", fontSize = 11.sp, color = EduColors.DriverRoyalBlue)
                            }
                        }
                        Button(onClick = { vm.openLocationEditor(stu) }) {
                            Text("Select", fontSize = 12.sp)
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
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Set Pickup & Drop Location", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text("${student.fullName} · ${student.className} ${student.sectionName}", fontSize = 12.5.sp, color = EduColors.DriverRoyalBlue)

        if (state.dashboard.stops.isNotEmpty()) {
            Text("Assigned Route Stop", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                state.dashboard.stops.forEach { stop ->
                    FilterChip(
                        selected = ed.selectedStopId == stop.id,
                        onClick = { vm.updateLocationEditor { it.copy(selectedStopId = stop.id) } },
                        label = { Text(stop.stopName, fontSize = 11.5.sp) }
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { vm.captureCurrentGpsForEditor(GpsCaptureTarget.PICKUP) },
                enabled = !ed.isCapturingGps,
                modifier = Modifier.weight(1f)
            ) { Text("Capture Pickup GPS", fontSize = 11.5.sp) }
            OutlinedButton(
                onClick = { vm.captureCurrentGpsForEditor(GpsCaptureTarget.DROP) },
                enabled = !ed.isCapturingGps,
                modifier = Modifier.weight(1f)
            ) { Text("Capture Drop GPS", fontSize = 11.5.sp) }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = ed.pickupLatText,
                onValueChange = { v -> vm.updateLocationEditor { it.copy(pickupLatText = v) } },
                label = { Text("Pickup Lat") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = ed.pickupLngText,
                onValueChange = { v -> vm.updateLocationEditor { it.copy(pickupLngText = v) } },
                label = { Text("Pickup Lng") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        OutlinedTextField(
            value = ed.pickupAddress,
            onValueChange = { v -> vm.updateLocationEditor { it.copy(pickupAddress = v) } },
            label = { Text("Pickup Landmark / Address") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = ed.dropLatText,
                onValueChange = { v -> vm.updateLocationEditor { it.copy(dropLatText = v) } },
                label = { Text("Drop Lat") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = ed.dropLngText,
                onValueChange = { v -> vm.updateLocationEditor { it.copy(dropLngText = v) } },
                label = { Text("Drop Lng") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        OutlinedTextField(
            value = ed.dropAddress,
            onValueChange = { v -> vm.updateLocationEditor { it.copy(dropAddress = v) } },
            label = { Text("Drop Landmark / Address") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = vm::saveStudentLocationAssignment,
            enabled = !ed.isSaving,
            modifier = Modifier.fillMaxWidth().height(46.dp),
            colors = ButtonDefaults.buttonColors(containerColor = EduColors.DriverRoyalBlue)
        ) {
            Text(if (ed.isSaving) "Saving..." else "Save Student Stop & Location")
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
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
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
                amount = ""
                liters = ""
                odo = ""
                notes = ""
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
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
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
            onClick = {
                vm.applyLeave(from, to, type, reason)
                reason = ""
            },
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
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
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
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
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
