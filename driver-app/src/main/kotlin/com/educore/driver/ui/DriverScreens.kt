package com.educore.driver.ui

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.material.icons.outlined.AddLocationAlt
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DirectionsBus
import androidx.compose.material.icons.outlined.EditLocationAlt
import androidx.compose.material.icons.outlined.GpsFixed
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.LocalGasStation
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PersonAddAlt1
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.educore.driver.data.AssignedStudentItem
import com.educore.driver.data.RouteStopItem
import com.educore.driver.data.StudentLookupItem
import com.educore.driver.gps.GpsBatteryMode
import com.educore.driver.gps.GpsTelemetryState
import com.educore.ui.components.EmptyStateCard
import com.educore.ui.components.EnterpriseCard
import com.educore.ui.components.ErrorStateBanner
import com.educore.ui.components.LoadingSkeletonList
import com.educore.ui.components.StatusChip
import com.educore.ui.theme.EduColors
import com.educore.ui.theme.Spacing
import java.time.LocalDate
import java.util.Locale

@Composable
fun DriverRootScreen(
    state: DriverUiState,
    gps: GpsTelemetryState,
    hasFineLocation: Boolean,
    hasBackgroundLocation: Boolean,
    onRequestPermissions: () -> Unit,
    onRefreshLocationStatus: () -> Unit,
    vm: DriverViewModel
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) onRefreshLocationStatus()
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    Scaffold(
        topBar = {
            DriverTopBar(
                state = state,
                gps = gps,
                onRefresh = vm::refreshAll,
                onToggleTheme = vm::toggleDarkTheme,
                onLogout = vm::requestLogout
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                DriverTab.entries.forEach { tab ->
                    val icon = when (tab) {
                        DriverTab.COCKPIT -> Icons.Outlined.DirectionsBus
                        DriverTab.STUDENTS -> Icons.Outlined.Groups
                        DriverTab.SAFETY -> Icons.Outlined.Shield
                        DriverTab.PROFILE -> Icons.Outlined.Person
                    }
                    NavigationBarItem(
                        selected = state.activeTab == tab,
                        onClick = { vm.selectTab(tab) },
                        icon = { Icon(icon, contentDescription = tab.label) },
                        label = { Text(tab.label, maxLines = 1) }
                    )
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (!state.errorMessage.isNullOrBlank()) {
                Box(Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs)) {
                    ErrorStateBanner(
                        message = state.errorMessage,
                        onRetry = {
                            vm.clearBanners()
                            vm.refreshAll()
                        }
                    )
                }
            }
            if (!state.actionMessage.isNullOrBlank()) {
                Surface(
                    color = EduColors.Success.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, EduColors.Success.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Spacing.md, vertical = Spacing.xs)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = EduColors.Success, modifier = Modifier.size(18.dp))
                            Text(state.actionMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                        }
                        IconButton(onClick = vm::clearBanners, modifier = Modifier.size(24.dp)) {
                            Icon(Icons.Outlined.Close, contentDescription = "Dismiss", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            if (state.isLoading && state.dashboard.bus.id == 0) {
                Box(Modifier.padding(Spacing.md)) { LoadingSkeletonList(4) }
            } else {
                when (state.activeTab) {
                    DriverTab.COCKPIT -> CockpitScreen(
                        state = state,
                        gps = gps,
                        hasFineLocation = hasFineLocation,
                        hasBackgroundLocation = hasBackgroundLocation,
                        onRequestPermissions = onRequestPermissions,
                        vm = vm
                    )
                    DriverTab.STUDENTS -> StudentsManifestScreen(state = state, vm = vm)
                    DriverTab.SAFETY -> SafetyEmergencyScreen(state = state, vm = vm)
                    DriverTab.PROFILE -> DriverProfileScreen(state = state, vm = vm)
                }
            }
        }
    }

    // Mandatory End Trip Confirmation Dialog
    if (state.showEndTripDialog) {
        var reachedSchool by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = vm::dismissEndTripConfirmation,
            icon = {
                Icon(
                    Icons.Outlined.Stop,
                    contentDescription = null,
                    tint = EduColors.Error,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = { Text("Confirm End Trip?", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "Ending this trip will immediately stop live GPS tracking and notify parents and the school transport desk.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("Bus Reached School Safely", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Turn off if ending after afternoon drop",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(checked = reachedSchool, onCheckedChange = { reachedSchool = it })
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { vm.confirmEndTrip(reachedSchool) },
                    colors = ButtonDefaults.buttonColors(containerColor = EduColors.Error, contentColor = Color.White)
                ) {
                    Text("Yes, End Trip", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = vm::dismissEndTripConfirmation) {
                    Text("Keep Running")
                }
            }
        )
    }

    // Active Trip Sign-Out Protection Dialog
    if (state.showLogoutBlockedDialog) {
        AlertDialog(
            onDismissRequest = vm::dismissLogoutBlockedDialog,
            title = { Text("Trip Still Active", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Your bus trip and background GPS are currently running. End your trip first, or force sign-out to stop GPS.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.dismissLogoutBlockedDialog()
                        vm.requestEndTripConfirmation()
                    }
                ) { Text("End Trip First") }
            },
            dismissButton = {
                TextButton(
                    onClick = vm::signOutNow,
                    colors = ButtonDefaults.textButtonColors(contentColor = EduColors.Error)
                ) { Text("Stop GPS & Sign Out") }
            }
        )
    }

    // Permission-Gated Student Lookup Sheet
    if (state.showAssignSheet) {
        StudentAssignmentSearchDialog(state = state, vm = vm)
    }

    // Pickup & Drop Location GPS Editor Dialog
    if (state.locationEditor.isOpen) {
        StudentLocationEditorDialog(
            stops = state.dashboard.stops,
            busNumber = state.dashboard.bus.busNumber,
            routeName = state.dashboard.bus.routeName,
            editor = state.locationEditor,
            onUpdate = vm::updateLocationEditor,
            onCaptureGps = vm::captureCurrentGpsForEditor,
            onSave = vm::saveStudentLocationAssignment,
            onDismiss = vm::closeLocationEditor
        )
    }
}

@Composable
private fun DriverTopBar(
    state: DriverUiState,
    gps: GpsTelemetryState,
    onRefresh: () -> Unit,
    onToggleTheme: () -> Unit,
    onLogout: () -> Unit
) {
    val bus = state.dashboard.bus
    val isLive = bus.tripActive || gps.isTracking
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        shadowElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = Spacing.md, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isLive) EduColors.DriverAmber else MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.DirectionsBus, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                }
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = bus.busNumber.ifBlank { "Driver Cockpit" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        StatusChip(
                            label = when {
                                gps.isPaused -> "PAUSED"
                                isLive -> "LIVE"
                                else -> "IDLE"
                            },
                            color = when {
                                gps.isPaused -> EduColors.Warning
                                isLive -> EduColors.Success
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    Text(
                        text = "${state.session.user.fullName.ifBlank { "Bus Driver" }} · ${state.session.school.name}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Refresh")
                }
                IconButton(onClick = onToggleTheme) {
                    Icon(
                        imageVector = if (state.darkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                        contentDescription = "Theme"
                    )
                }
                IconButton(onClick = onLogout) {
                    Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = "Sign Out")
                }
            }
        }
    }
}

@Composable
private fun CockpitScreen(
    state: DriverUiState,
    gps: GpsTelemetryState,
    hasFineLocation: Boolean,
    hasBackgroundLocation: Boolean,
    onRequestPermissions: () -> Unit,
    vm: DriverViewModel
) {
    val bus = state.dashboard.bus
    val isLive = bus.tripActive || gps.isTracking

    LazyColumn(
        contentPadding = PaddingValues(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        // Location Permission Warning Card if Background or Fine permission missing
        if (!hasFineLocation || !hasBackgroundLocation) {
            item {
                Surface(
                    color = EduColors.Warning.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, EduColors.Warning.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Outlined.GpsFixed, contentDescription = null, tint = EduColors.DriverAmber, modifier = Modifier.size(26.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = if (!hasFineLocation) "Location Permission Needed" else "Enable Background GPS (Allow all the time)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Needed so live location continues seamlessly if you press Back or turn off the screen during a trip.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = onRequestPermissions,
                            colors = ButtonDefaults.buttonColors(containerColor = EduColors.DriverAmber, contentColor = Color.White),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text("Allow", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // High-Contrast Active Fleet Hero Card
        item {
            val heroColors = if (isLive) {
                listOf(Color(0xFF0F172A), Color(0xFF1E3A5F))
            } else {
                listOf(Color(0xFF1E293B), Color(0xFF334155))
            }
            Surface(
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .background(Brush.linearGradient(heroColors))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = bus.routeName.ifBlank { "No Assigned Route" },
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Reg: ${bus.registrationNo.ifBlank { "-" }} · ${state.dashboard.totalStudents} Students",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFCBD5E1)
                            )
                        }
                        Surface(
                            color = (if (gps.isOnline) EduColors.Success else EduColors.Warning).copy(alpha = 0.2f),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (gps.isOnline) Icons.Outlined.Wifi else Icons.Outlined.WifiOff,
                                    contentDescription = null,
                                    tint = if (gps.isOnline) Color(0xFF4ADE80) else Color(0xFFFBBF24),
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (gps.isOnline) "Online" else "${gps.pendingOfflineCount} Queued",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.14f))

                    // Telemetry Mini Grid
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TelemetryStatPill(
                            icon = Icons.Outlined.Speed,
                            label = "Speed",
                            value = String.format(Locale.US, "%.0f km/h", gps.lastSpeedKmh)
                        )
                        TelemetryStatPill(
                            icon = Icons.Outlined.GpsFixed,
                            label = "Last Sync",
                            value = gps.lastUploadedAt
                        )
                        TelemetryStatPill(
                            icon = Icons.Outlined.BatteryChargingFull,
                            label = "GPS Queue",
                            value = "${gps.pendingOfflineCount} pts"
                        )
                    }

                    // Battery Mode Strip
                    Surface(
                        color = Color.White.copy(alpha = 0.10f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Outlined.MyLocation,
                                contentDescription = null,
                                tint = when (gps.batteryMode) {
                                    GpsBatteryMode.HIGH_ACCURACY -> Color(0xFF4ADE80)
                                    GpsBatteryMode.BALANCED_STATIONARY -> Color(0xFF60A5FA)
                                    GpsBatteryMode.PAUSED -> Color(0xFFFBBF24)
                                    GpsBatteryMode.STOPPED -> Color(0xFF94A3B8)
                                },
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = gps.batteryMode.label,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        // Driver-Safe Large Touch Controls for Trip Lifecycle
        item {
            EnterpriseCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (isLive) "Active Trip Controls" else "Start School Bus Trip",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (isLive) {
                        "Background GPS stays active even if you press Back or switch apps. Confirm End Trip when finished."
                    } else {
                        "Battery-adaptive GPS (20s moving / 60s stopped) begins only after you start a trip."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(14.dp))

                if (!isLive) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { vm.startTrip("morning_pickup") },
                            enabled = !state.isLoading,
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EduColors.Success,
                                contentColor = Color.White
                            )
                        ) {
                            Icon(Icons.Outlined.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Morning Pickup", fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                        Button(
                            onClick = { vm.startTrip("afternoon_drop") },
                            enabled = !state.isLoading,
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EduColors.DriverAmber,
                                contentColor = Color.White
                            )
                        ) {
                            Icon(Icons.Outlined.DirectionsBus, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Afternoon Drop", fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = vm::pauseOrResumeTrip,
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(
                                imageVector = if (gps.isPaused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                                contentDescription = null
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (gps.isPaused) "Resume GPS" else "Pause Trip", fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = vm::requestEndTripConfirmation,
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = EduColors.Error, contentColor = Color.White)
                        ) {
                            Icon(Icons.Outlined.Stop, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("End Trip", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Route Stops Timeline
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Route Stops (${state.dashboard.stops.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (bus.canAssignStudentLocation) {
                    TextButton(onClick = vm::openAssignStudentSheet) {
                        Icon(Icons.Outlined.AddLocationAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Assign Student Stop")
                    }
                }
            }
        }

        if (state.dashboard.stops.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No Route Stops Configured",
                    description = "Ask Transport Admin to configure route stops for ${bus.busNumber}.",
                    icon = Icons.Outlined.Route
                )
            }
        } else {
            items(state.dashboard.stops, key = { it.id }) { stop ->
                EnterpriseCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stop.sequenceOrder.toString(),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            Text(stop.stopName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = buildString {
                                    append("Pickup: ${stop.arrivalTime}")
                                    if (stop.afternoonTime.isNotBlank()) append(" · Drop: ${stop.afternoonTime}")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isLive) {
                            OutlinedButton(
                                onClick = { vm.notifyStopReached(stop) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Outlined.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Reached", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }

        // Recent Trips Summary
        if (state.dashboard.recentTrips.isNotEmpty()) {
            item {
                Text("Recent Trips", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            items(state.dashboard.recentTrips.take(4), key = { it.id }) { trip ->
                EnterpriseCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = trip.tripType.replace('_', ' ').replaceFirstChar { it.uppercase() },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Started: ${trip.startedAt}${if (trip.endedAt.isNotBlank()) " · Ended: ${trip.endedAt}" else ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusChip(
                            label = trip.status.replaceFirstChar { it.uppercase() },
                            color = if (trip.status == "active") EduColors.Success else EduColors.Blue
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryStatPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    Column(horizontalAlignment = Alignment.Start) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(icon, contentDescription = null, tint = Color(0xFF94A3B8), modifier = Modifier.size(14.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
        }
        Text(value, style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun StudentsManifestScreen(
    state: DriverUiState,
    vm: DriverViewModel
) {
    val context = LocalContext.current
    val bus = state.dashboard.bus
    val filtered = remember(state.students, state.manifestSearch) {
        val q = state.manifestSearch.trim()
        if (q.isEmpty()) state.students
        else state.students.filter {
            it.fullName.contains(q, ignoreCase = true) ||
                it.admissionNo.contains(q, ignoreCase = true) ||
                it.stopName.contains(q, ignoreCase = true) ||
                it.parentPhone.contains(q)
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        // Admin-Permission-Gated Student Assignment Card
        item {
            if (bus.canAssignStudentLocation) {
                Surface(
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Outlined.AddLocationAlt, contentDescription = null, tint = EduColors.DriverAmber, modifier = Modifier.size(26.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Add Student Pickup / Drop Location", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "Admin enabled · Search any student & assign pickup/drop GPS directly to ${bus.busNumber} (${bus.routeName}).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Button(
                            onClick = vm::openAssignStudentSheet,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = EduColors.DriverAmber, contentColor = Color.White)
                        ) {
                            Icon(Icons.Outlined.PersonAddAlt1, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Search Student & Assign to My Bus", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Outlined.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "Adding or editing student pickup/drop locations is currently locked by School Admin.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Manifest Counts & Search
        item {
            val boarded = state.students.count { it.boardingStatus == "boarded" }
            val dropped = state.students.count { it.boardingStatus == "dropped" }
            val missing = state.students.count { it.boardingStatus == "missing" }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatusChip("Total: ${state.students.size}", MaterialTheme.colorScheme.primary)
                StatusChip("Boarded: $boarded", EduColors.Success)
                StatusChip("Dropped: $dropped", EduColors.Blue)
                if (missing > 0) StatusChip("Missing: $missing", EduColors.Error)
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = state.manifestSearch,
                onValueChange = vm::updateManifestSearch,
                label = { Text("Filter assigned students") },
                placeholder = { Text("Name, admission no, stop...") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No Students Found",
                    description = if (state.students.isEmpty()) "No students assigned to ${bus.busNumber} yet." else "No student matches '${state.manifestSearch}'.",
                    icon = Icons.Outlined.Groups
                )
            }
        } else {
            items(filtered, key = { it.studentId }) { stu ->
                EnterpriseCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(stu.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                text = "${stu.className} ${stu.sectionName} · ${stu.admissionNo}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Stop: ${stu.stopName} (${stu.pickupTime})",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        StatusChip(
                            label = stu.boardingStatus.replaceFirstChar { it.uppercase() },
                            color = when (stu.boardingStatus) {
                                "boarded" -> EduColors.Success
                                "dropped" -> EduColors.Blue
                                "missing" -> EduColors.Error
                                else -> EduColors.Warning
                            }
                        )
                    }

                    // Saved GPS status & Parent Call + Edit Location shortcut
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            val hasPickup = stu.pickupLat != null && stu.pickupLng != null
                            val hasDrop = stu.dropLat != null && stu.dropLng != null
                            Icon(
                                Icons.Outlined.LocationOn,
                                contentDescription = null,
                                tint = if (hasPickup || hasDrop) EduColors.Success else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = when {
                                    hasPickup && hasDrop -> "Pickup & Drop GPS saved"
                                    hasPickup -> "Pickup GPS saved"
                                    hasDrop -> "Drop GPS saved"
                                    else -> "GPS coordinates not set"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row {
                            if (stu.parentPhone.isNotBlank()) {
                                IconButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${stu.parentPhone}")))
                                        }
                                    },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.Outlined.Call, contentDescription = "Call Parent", tint = EduColors.Blue, modifier = Modifier.size(18.dp))
                                }
                            }
                            if (bus.canAssignStudentLocation) {
                                IconButton(
                                    onClick = { vm.openLocationEditorForAssigned(stu) },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.Outlined.EditLocationAlt, contentDescription = "Edit Pickup/Drop Location", tint = EduColors.DriverAmber, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { vm.markStudentSafety(stu, "pickup_ok") },
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = EduColors.Success, contentColor = Color.White),
                            contentPadding = PaddingValues(horizontal = 6.dp)
                        ) {
                            Text("Boarded", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { vm.markStudentSafety(stu, "drop_ok") },
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp)
                        ) {
                            Text("Dropped", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            onClick = { vm.markStudentSafety(stu, "missing_student", "Absent at stop") },
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = EduColors.Error),
                            border = BorderStroke(1.dp, EduColors.Error.copy(alpha = 0.6f)),
                            contentPadding = PaddingValues(horizontal = 6.dp)
                        ) {
                            Text("Missing", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudentAssignmentSearchDialog(
    state: DriverUiState,
    vm: DriverViewModel
) {
    Dialog(
        onDismissRequest = vm::closeAssignStudentSheet,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Assign Student to ${state.dashboard.bus.busNumber}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            "Route: ${state.dashboard.bus.routeName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = vm::closeAssignStudentSheet) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close")
                    }
                }

                OutlinedTextField(
                    value = state.lookupQuery,
                    onValueChange = { vm.searchStudentsForAssignment(it) },
                    label = { Text("Search Student Name / Admission No / Mobile") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = {
                        if (state.isSearchingLookup) {
                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (state.lookupResults.isEmpty() && !state.isSearchingLookup) {
                        item {
                            EmptyStateCard(
                                title = "Search Any Student",
                                description = "Type student name, roll no, or admission no to attach them to ${state.dashboard.bus.busNumber} with Pickup & Drop GPS.",
                                icon = Icons.Outlined.Search
                            )
                        }
                    } else {
                        items(state.lookupResults, key = { it.studentId }) { stu ->
                            EnterpriseCard(
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { vm.openLocationEditor(stu) }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(stu.fullName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(
                                            "${stu.className} ${stu.sectionName} · Adm: ${stu.admissionNo}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (stu.busNumber.isNotBlank()) {
                                            Text(
                                                "Current: ${stu.busNumber}${if (stu.routeName.isNotBlank()) " · ${stu.routeName}" else ""}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = EduColors.Blue
                                            )
                                        }
                                    }
                                    Button(
                                        onClick = { vm.openLocationEditor(stu) },
                                        colors = ButtonDefaults.buttonColors(containerColor = EduColors.DriverAmber, contentColor = Color.White),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                    ) {
                                        Text("Set Location", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudentLocationEditorDialog(
    stops: List<RouteStopItem>,
    busNumber: String,
    routeName: String,
    editor: StudentLocationEditorState,
    onUpdate: ((StudentLocationEditorState) -> StudentLocationEditorState) -> Unit,
    onCaptureGps: (GpsCaptureTarget) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    val student = editor.student ?: return
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(student.fullName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            "Attaching to $busNumber · $routeName",
                            style = MaterialTheme.typography.bodySmall,
                            color = EduColors.DriverAmber,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close")
                    }
                }

                if (stops.isNotEmpty()) {
                    Text("Nearest Route Stop", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        stops.forEach { stop ->
                            FilterChip(
                                selected = editor.selectedStopId == stop.id,
                                onClick = { onUpdate { it.copy(selectedStopId = stop.id) } },
                                label = { Text("${stop.sequenceOrder}. ${stop.stopName}") }
                            )
                        }
                    }
                }

                HorizontalDivider()

                // Pickup Location Section
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Pickup Location", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    OutlinedButton(
                        onClick = { onCaptureGps(GpsCaptureTarget.PICKUP) },
                        enabled = !editor.isCapturingGps,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Outlined.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (editor.isCapturingGps) "Reading GPS..." else "Use Current GPS")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editor.pickupLatText,
                        onValueChange = { v -> onUpdate { it.copy(pickupLatText = v) } },
                        label = { Text("Pickup Lat") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = editor.pickupLngText,
                        onValueChange = { v -> onUpdate { it.copy(pickupLngText = v) } },
                        label = { Text("Pickup Lng") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = editor.pickupAddress,
                    onValueChange = { v -> onUpdate { it.copy(pickupAddress = v) } },
                    label = { Text("Pickup Landmark / Address") },
                    placeholder = { Text("e.g. Near Sector 14 Metro Pillar 42") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider()

                // Drop Location Section
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Drop Location", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(
                            onClick = {
                                onUpdate {
                                    it.copy(
                                        dropLatText = it.pickupLatText,
                                        dropLngText = it.pickupLngText,
                                        dropAddress = it.pickupAddress
                                    )
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text("Same as Pickup", style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(
                            onClick = { onCaptureGps(GpsCaptureTarget.DROP) },
                            enabled = !editor.isCapturingGps,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Outlined.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Capture GPS")
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editor.dropLatText,
                        onValueChange = { v -> onUpdate { it.copy(dropLatText = v) } },
                        label = { Text("Drop Lat") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = editor.dropLngText,
                        onValueChange = { v -> onUpdate { it.copy(dropLngText = v) } },
                        label = { Text("Drop Lng") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = editor.dropAddress,
                    onValueChange = { v -> onUpdate { it.copy(dropAddress = v) } },
                    label = { Text("Drop Landmark / Address") },
                    placeholder = { Text("e.g. B-Block Society Main Gate") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) { Text("Cancel") }
                    Button(
                        onClick = onSave,
                        enabled = !editor.isSaving,
                        modifier = Modifier
                            .weight(1.4f)
                            .height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = EduColors.DriverAmber, contentColor = Color.White)
                    ) {
                        if (editor.isSaving) {
                            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                        }
                        Text("Save & Assign Bus", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun SafetyEmergencyScreen(
    state: DriverUiState,
    vm: DriverViewModel
) {
    var safetyNote by remember { mutableStateOf("") }
    var confirmActionType by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        contentPadding = PaddingValues(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        item {
            EnterpriseCard(modifier = Modifier.fillMaxWidth()) {
                Text("Emergency & Vehicle Breakdown Dispatch", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Sends immediate alert with live GPS coordinates to Transport Manager, School Admin, and parents on your bus.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = safetyNote,
                    onValueChange = { safetyNote = it },
                    label = { Text("Details / Reason (optional)") },
                    placeholder = { Text("e.g. Tyre puncture near Metro Gate / Medical assist") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { confirmActionType = "sos" },
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = EduColors.Error, contentColor = Color.White)
                    ) {
                        Icon(Icons.Outlined.WarningAmber, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("SOS Alert", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { confirmActionType = "breakdown" },
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = EduColors.Warning, contentColor = Color.Black)
                    ) {
                        Icon(Icons.Outlined.Build, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Breakdown", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            Text("Transport & School Notices", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        if (state.notices.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No Active Notices",
                    description = "Circulars and route advisories from the school office will appear here."
                )
            }
        } else {
            items(state.notices, key = { it.id }) { n ->
                EnterpriseCard(modifier = Modifier.fillMaxWidth()) {
                    Text(n.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(n.body, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(4.dp))
                    Text(n.publishAt, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }

    confirmActionType?.let { type ->
        val isSos = type == "sos"
        AlertDialog(
            onDismissRequest = { confirmActionType = null },
            title = { Text(if (isSos) "Confirm Emergency SOS?" else "Confirm Breakdown Report?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    if (isSos) {
                        "This immediately alerts School Admin, Transport Manager, and bus parents as an EMERGENCY."
                    } else {
                        "This marks the bus delayed and notifies Transport Office & families."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.triggerEmergencyOrBreakdown(type, safetyNote)
                        confirmActionType = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isSos) EduColors.Error else EduColors.DriverAmber,
                        contentColor = Color.White
                    )
                ) { Text("Send Alert", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                OutlinedButton(onClick = { confirmActionType = null }) { Text("Cancel") }
            }
        )
    }
}

private enum class DriverProfileSubTab(val label: String) {
    EXPENSES("Bus Expenses"),
    LEAVE("Leave"),
    SALARY("Salary Slips")
}

@Composable
private fun DriverProfileScreen(
    state: DriverUiState,
    vm: DriverViewModel
) {
    var subTab by remember { mutableStateOf(DriverProfileSubTab.EXPENSES) }

    // Expense inputs
    var expenseType by remember { mutableStateOf("fuel") }
    var amountText by remember { mutableStateOf("") }
    var litersText by remember { mutableStateOf("") }
    var odoText by remember { mutableStateOf("") }
    var vendorText by remember { mutableStateOf("") }
    var notesText by remember { mutableStateOf("") }

    // Leave inputs
    var leaveFrom by remember { mutableStateOf(LocalDate.now().toString()) }
    var leaveTo by remember { mutableStateOf(LocalDate.now().toString()) }
    var leaveType by remember { mutableStateOf("Casual Leave") }
    var leaveReason by remember { mutableStateOf("") }

    LazyColumn(
        contentPadding = PaddingValues(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        item {
            EnterpriseCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(state.session.user.fullName.ifBlank { "Bus Driver" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = "ID: ${state.session.user.employeeId.ifBlank { "-" }} · ${state.dashboard.bus.busNumber}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = state.session.school.name,
                            style = MaterialTheme.typography.labelMedium,
                            color = EduColors.DriverAmber
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DriverProfileSubTab.entries.forEach { t ->
                    FilterChip(
                        selected = subTab == t,
                        onClick = { subTab = t },
                        label = { Text(t.label) }
                    )
                }
            }
        }

        when (subTab) {
            DriverProfileSubTab.EXPENSES -> {
                item {
                    EnterpriseCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.LocalGasStation, contentDescription = null, tint = EduColors.DriverAmber)
                            Text("Log Bus Expense", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("fuel", "maintenance", "repair", "challan", "other").forEach { kind ->
                                FilterChip(
                                    selected = expenseType == kind,
                                    onClick = { expenseType = kind },
                                    label = { Text(kind.replaceFirstChar { it.uppercase() }) }
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = amountText,
                                onValueChange = { amountText = it },
                                label = { Text("Amount (₹)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = litersText,
                                onValueChange = { litersText = it },
                                label = { Text("Liters (opt)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = odoText,
                                onValueChange = { odoText = it.filter { ch -> ch.isDigit() } },
                                label = { Text("Odometer km") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = vendorText,
                                onValueChange = { vendorText = it },
                                label = { Text("Pump / Vendor") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = notesText,
                            onValueChange = { notesText = it },
                            label = { Text("Notes / Bill Ref") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = {
                                vm.addExpense(expenseType, amountText, litersText, odoText, vendorText, notesText)
                                amountText = ""
                                litersText = ""
                                notesText = ""
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = EduColors.DriverAmber, contentColor = Color.White)
                        ) { Text("Submit Expense", fontWeight = FontWeight.Bold) }
                    }
                }
                items(state.expenses, key = { it.id }) { exp ->
                    EnterpriseCard(modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                Text(exp.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text("${exp.category.uppercase()} · ${exp.createdAt}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(String.format(Locale.US, "₹%.0f", exp.amount), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = EduColors.DriverAmber)
                        }
                    }
                }
            }

            DriverProfileSubTab.LEAVE -> {
                item {
                    EnterpriseCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.AutoMirrored.Outlined.EventNote, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Apply Leave", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("Casual Leave", "Sick Leave", "Emergency Leave").forEach { lt ->
                                FilterChip(selected = leaveType == lt, onClick = { leaveType = lt }, label = { Text(lt) })
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = leaveFrom, onValueChange = { leaveFrom = it }, label = { Text("From") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = leaveTo, onValueChange = { leaveTo = it }, label = { Text("To") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(value = leaveReason, onValueChange = { leaveReason = it }, label = { Text("Reason") }, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = {
                                vm.applyLeave(leaveFrom, leaveTo, leaveType, leaveReason)
                                leaveReason = ""
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) { Text("Submit Leave Request", fontWeight = FontWeight.Bold) }
                    }
                }
                items(state.leaves, key = { it.id }) { lv ->
                    EnterpriseCard(modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(lv.leaveType, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text("${lv.fromDate} -> ${lv.toDate}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (lv.reason.isNotBlank()) Text(lv.reason, style = MaterialTheme.typography.bodySmall)
                            }
                            StatusChip(
                                label = lv.status.replaceFirstChar { it.uppercase() },
                                color = when (lv.status.lowercase()) {
                                    "approved" -> EduColors.Success
                                    "rejected" -> EduColors.Error
                                    else -> EduColors.Warning
                                }
                            )
                        }
                    }
                }
            }

            DriverProfileSubTab.SALARY -> {
                if (state.salarySlips.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "No Salary Slips Yet",
                            description = "Published monthly salary slips will appear here.",
                            icon = Icons.AutoMirrored.Outlined.ReceiptLong
                        )
                    }
                } else {
                    items(state.salarySlips, key = { it.id }) { slip ->
                        EnterpriseCard(modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column {
                                    Text("Month ${slip.month} / ${slip.year}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(String.format(Locale.US, "Net Pay: ₹%.0f", slip.netSalary), style = MaterialTheme.typography.bodyMedium)
                                }
                                StatusChip(slip.status.uppercase(), if (slip.status == "paid") EduColors.Success else EduColors.Warning)
                            }
                        }
                    }
                }
            }
        }
    }
}
