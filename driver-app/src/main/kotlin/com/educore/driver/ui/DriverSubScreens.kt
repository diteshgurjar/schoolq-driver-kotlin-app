package com.educore.driver.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DirectionsBus
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Navigation
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PersonOff
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.educore.driver.data.AssignedStudentItem
import com.educore.driver.data.RouteStopItem
import com.educore.driver.gps.GpsAdaptivePolicy
import com.educore.ui.components.EmptyStateCard
import com.educore.ui.components.EnterpriseCard
import com.educore.ui.components.StatusChip
import com.educore.ui.theme.EduColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

private object AvatarBitmapCache {
    private val cache = LruCache<String, Bitmap>(48)
    fun get(url: String): Bitmap? = cache.get(url)
    fun put(url: String, bmp: Bitmap) { cache.put(url, bmp) }
}

@Composable
fun RemoteAvatar(
    url: String,
    fallbackText: String,
    size: Dp = 42.dp,
    containerColor: Color = Color(0xFFEFF6FF),
    contentColor: Color = EduColors.DriverNavy
) {
    var bitmap by remember(url) { mutableStateOf(if (url.isNotBlank()) AvatarBitmapCache.get(url) else null) }

    LaunchedEffect(url) {
        if (url.isNotBlank() && bitmap == null && url.startsWith("http")) {
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    val conn = URL(url).openConnection() as HttpURLConnection
                    conn.connectTimeout = 5000
                    conn.readTimeout = 5000
                    conn.doInput = true
                    conn.connect()
                    conn.inputStream.use { stream -> BitmapFactory.decodeStream(stream) }
                }.getOrNull()
            }
            if (loaded != null) {
                AvatarBitmapCache.put(url, loaded)
                bitmap = loaded
            }
        }
    }

    Surface(
        modifier = Modifier
            .size(size)
            .clip(CircleShape),
        shape = CircleShape,
        color = containerColor
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap!!.asImageBitmap(),
                contentDescription = fallbackText,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            val initials = fallbackText.trim()
                .split(" ")
                .filter { it.isNotBlank() }
                .take(2)
                .joinToString("") { it.first().uppercaseChar().toString() }
                .ifBlank { "DR" }
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Text(
                    text = initials,
                    fontWeight = FontWeight.Bold,
                    color = contentColor,
                    fontSize = (size.value * 0.34f).sp
                )
            }
        }
    }
}

fun formatDistanceText(meters: Double?): String {
    if (meters == null || meters.isNaN()) return "--"
    return if (meters < 1000.0) {
        "${meters.toInt()} m"
    } else {
        String.format(Locale.US, "%.1f km", meters / 1000.0)
    }
}

fun estimateEtaMinutes(meters: Double?, speedKmh: Double): Int {
    if (meters == null || meters <= 0.0) return 0
    val effectiveSpeedMps = (if (speedKmh > 12.0) speedKmh else 26.0) / 3.6
    return ((meters / effectiveSpeedMps) / 60.0).toInt().coerceAtLeast(1)
}

@Composable
fun SubPageTopBar(title: String, subtitle: String, onBack: () -> Unit, trailing: @Composable (() -> Unit)? = null) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onSurface)
            }
            Spacer(Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle.isNotBlank()) {
                    Text(subtitle, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
            trailing?.invoke()
        }
    }
}

@Composable
fun PickupDropPointsScreen(
    isDropMode: Boolean,
    stops: List<RouteStopItem>,
    students: List<AssignedStudentItem>,
    currentLat: Double?,
    currentLng: Double?,
    speedKmh: Double,
    onBack: () -> Unit,
    onNavigateStop: (RouteStopItem) -> Unit,
    onMarkArrived: (RouteStopItem) -> Unit,
    onMarkStudentSafety: (AssignedStudentItem, String) -> Unit
) {
    var expandedStopId by remember { mutableStateOf<Int?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        SubPageTopBar(
            title = if (isDropMode) "Drop Points" else "Pickup Points",
            subtitle = "${stops.size} stops · Tap a stop to manage assigned students",
            onBack = onBack
        )

        if (stops.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                EmptyStateCard(
                    icon = Icons.Outlined.LocationOn,
                    title = "No stops assigned",
                    description = "No route stops are configured for this bus yet."
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(stops, key = { it.id }) { stop ->
                    val distMeters = if (currentLat != null && currentLng != null && stop.latitude != null && stop.longitude != null) {
                        GpsAdaptivePolicy.haversineMeters(currentLat, currentLng, stop.latitude, stop.longitude)
                    } else null
                    val stopStudents = students.filter {
                        (it.stopId > 0 && it.stopId == stop.id) ||
                            it.stopName.equals(stop.stopName, ignoreCase = true)
                    }
                    val count = if (stopStudents.isNotEmpty()) stopStudents.size else stop.studentCount
                    val isExpanded = expandedStopId == stop.id
                    val accent = if (stop.completedToday) EduColors.Success else if (isDropMode) EduColors.DriverAmber else EduColors.DriverRoyalBlue

                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, if (isExpanded) accent.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { expandedStopId = if (isExpanded) null else stop.id },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = accent.copy(alpha = 0.14f),
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (stop.completedToday) {
                                            Icon(Icons.Outlined.CheckCircle, null, tint = EduColors.Success, modifier = Modifier.size(20.dp))
                                        } else {
                                            Text("#${stop.sequenceOrder}", fontWeight = FontWeight.Bold, color = accent, fontSize = 13.sp)
                                        }
                                    }
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(stop.stopName, fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
                                    val timeLabel = if (isDropMode && stop.afternoonTime.isNotBlank()) stop.afternoonTime else stop.arrivalTime
                                    val distLabel = if (distMeters != null) " · ${formatDistanceText(distMeters)} (~${estimateEtaMinutes(distMeters, speedKmh)} min)" else ""
                                    Text(
                                        "Time: $timeLabel · $count student${if (count == 1) "" else "s"}$distLabel",
                                        fontSize = 11.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusChip(
                                    label = if (stop.completedToday) "Completed" else "Pending",
                                    color = if (stop.completedToday) EduColors.Success else EduColors.Warning
                                )
                                Icon(
                                    if (isExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Spacer(Modifier.height(10.dp))

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = { onNavigateStop(stop) },
                                    modifier = Modifier.weight(1f).height(38.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Outlined.Navigation, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Navigate", fontSize = 12.sp)
                                }
                                Button(
                                    onClick = {
                                        onMarkArrived(stop)
                                        expandedStopId = stop.id
                                    },
                                    modifier = Modifier.weight(1f).height(38.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (stop.completedToday) EduColors.Success else accent
                                    )
                                ) {
                                    Icon(Icons.Outlined.CheckCircle, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (stop.completedToday) "Arrived" else "Mark Arrived", fontSize = 12.sp)
                                }
                            }

                            if (isExpanded) {
                                Spacer(Modifier.height(10.dp))
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "Students at ${stop.stopName} (${stopStudents.size})",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (stopStudents.isEmpty()) {
                                    Text(
                                        "No students mapped to this stop.",
                                        fontSize = 11.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                } else {
                                    stopStudents.forEach { st ->
                                        val isDone = if (isDropMode) st.dropStatus == "dropped" else st.pickupStatus == "boarded"
                                        val isAbsent = st.pickupStatus == "absent" || st.boardingStatus == "missing"
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            RemoteAvatar(url = st.photoUrl, fallbackText = st.fullName, size = 34.dp)
                                            Spacer(Modifier.width(8.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(st.fullName, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1)
                                                Text(
                                                    "${st.className} ${st.sectionName} · Roll ${st.rollNo.ifBlank { st.admissionNo }}",
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (isDropMode) {
                                                Button(
                                                    onClick = { onMarkStudentSafety(st, "drop_ok") },
                                                    enabled = !isDone,
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                                    modifier = Modifier.height(32.dp),
                                                    colors = ButtonDefaults.buttonColors(containerColor = EduColors.DriverAmber)
                                                ) {
                                                    Text(if (isDone) "Dropped" else "Drop OK", fontSize = 11.sp)
                                                }
                                            } else {
                                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    Button(
                                                        onClick = { onMarkStudentSafety(st, "pickup_ok") },
                                                        enabled = !isDone,
                                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                        modifier = Modifier.height(32.dp),
                                                        colors = ButtonDefaults.buttonColors(containerColor = EduColors.Success)
                                                    ) {
                                                        Text(if (isDone) "Boarded" else "Board", fontSize = 11.sp)
                                                    }
                                                    OutlinedButton(
                                                        onClick = { onMarkStudentSafety(st, "missing_student") },
                                                        enabled = !isDone && !isAbsent,
                                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                        modifier = Modifier.height(32.dp)
                                                    ) {
                                                        Text(if (isAbsent) "Absent" else "Not Avail", fontSize = 11.sp)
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
            }
        }
    }
}

@Composable
fun TripHistoryScreen(
    trips: List<com.educore.driver.data.TripLogItem>,
    busNumber: String,
    totalStudents: Int,
    boardedToday: Int,
    droppedToday: Int,
    stopsCount: Int,
    onBack: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        SubPageTopBar(
            title = "Trip History",
            subtitle = "$busNumber · Recent trips & distance logs",
            onBack = onBack
        )

        LazyColumn(
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                EnterpriseCard {
                    Text("Today's Summary", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        SummaryStatTile("Stops", "$stopsCount")
                        SummaryStatTile("Students", "$totalStudents")
                        SummaryStatTile("Picked Up", "$boardedToday", EduColors.Success)
                        SummaryStatTile("Dropped", "$droppedToday", EduColors.DriverAmber)
                    }
                }
            }

            if (trips.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.History,
                        title = "No trip logs yet",
                        description = "Completed pickup and drop trips will appear here."
                    )
                }
            } else {
                items(trips, key = { it.id }) { trip ->
                    EnterpriseCard {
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
                                    if (trip.tripType == "afternoon_drop") "Afternoon Drop Trip" else "Morning Pickup Trip",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    "Start: ${trip.startedAt}" + if (trip.endedAt.isNotBlank()) "\nEnd: ${trip.endedAt}" else "",
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                StatusChip(
                                    label = trip.status.replaceFirstChar { it.uppercase() },
                                    color = if (trip.status == "active") EduColors.Success else EduColors.DriverRoyalBlue
                                )
                                Spacer(Modifier.height(4.dp))
                                val extra = buildString {
                                    if (trip.distanceKm > 0) append(String.format(Locale.US, "%.1f km", trip.distanceKm))
                                    if (trip.durationMinutes > 0) {
                                        if (isNotEmpty()) append(" · ")
                                        append("${trip.durationMinutes} min")
                                    }
                                }
                                if (extra.isNotBlank()) {
                                    Text(extra, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
private fun SummaryStatTile(label: String, value: String, color: Color = EduColors.DriverRoyalBlue) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = color)
        Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun EmergencyHelpScreen(
    adminPhone: String,
    transportPhone: String,
    emergencyPhone: String,
    onBack: () -> Unit,
    onTriggerSafety: (actionType: String, note: String) -> Unit
) {
    val context = LocalContext.current
    var pendingDialTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    var problemNote by remember { mutableStateOf("") }
    var reportMode by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        SubPageTopBar(
            title = "Emergency & Help",
            subtitle = "Authorized school contacts & instant fleet alerts",
            onBack = onBack
        )

        LazyColumn(
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                EnterpriseCard {
                    Text("Authorized Emergency Contacts", fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
                    Spacer(Modifier.height(8.dp))
                    ContactActionRow(
                        title = "Call School Admin",
                        phone = adminPhone,
                        accent = EduColors.DriverRoyalBlue,
                        onCall = { pendingDialTarget = "School Admin" to adminPhone }
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    ContactActionRow(
                        title = "Call Transport Manager",
                        phone = transportPhone,
                        accent = EduColors.DriverNavy,
                        onCall = { pendingDialTarget = "Transport Manager" to transportPhone }
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    ContactActionRow(
                        title = "Emergency Helpline",
                        phone = emergencyPhone,
                        accent = EduColors.Error,
                        onCall = { pendingDialTarget = "Emergency Helpline" to emergencyPhone }
                    )
                }
            }

            item {
                EnterpriseCard {
                    Text("Fleet Incident Reporting", fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { reportMode = "breakdown" },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.Build, null, tint = EduColors.Warning, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Vehicle Problem", fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = { reportMode = "delayed" },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.Schedule, null, tint = EduColors.DriverAmber, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Route Delay", fontSize = 12.sp)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { reportMode = "sos" },
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = EduColors.Error)
                    ) {
                        Icon(Icons.Outlined.WarningAmber, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Send Immediate SOS Alert", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (pendingDialTarget != null) {
        val (label, phone) = pendingDialTarget!!
        AlertDialog(
            onDismissRequest = { pendingDialTarget = null },
            title = { Text("Confirm Phone Call", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    if (phone.isBlank()) "$label phone number is not configured in School Admin settings."
                    else "Call $label at $phone?"
                )
            },
            confirmButton = {
                if (phone.isNotBlank()) {
                    Button(onClick = {
                        pendingDialTarget = null
                        openDialer(context, phone)
                    }) { Text("Call Now") }
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDialTarget = null }) { Text("Cancel") }
            }
        )
    }

    if (reportMode != null) {
        val mode = reportMode!!
        AlertDialog(
            onDismissRequest = { reportMode = null },
            title = {
                Text(
                    when (mode) {
                        "sos" -> "Confirm Emergency SOS"
                        "breakdown" -> "Report Vehicle Problem"
                        else -> "Report Route Problem / Delay"
                    },
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "This alert with your current GPS coordinates will immediately notify Transport Manager & School Admin.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = problemNote,
                        onValueChange = { problemNote = it },
                        label = { Text("Short note (optional)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val note = problemNote.ifBlank {
                            when (mode) {
                                "sos" -> "Emergency SOS triggered by driver"
                                "breakdown" -> "Vehicle mechanical breakdown reported on route"
                                else -> "Traffic / route diversion delay reported"
                            }
                        }
                        onTriggerSafety(if (mode == "delayed") "breakdown" else mode, note)
                        problemNote = ""
                        reportMode = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (mode == "sos") EduColors.Error else EduColors.DriverAmber
                    )
                ) { Text("Dispatch Alert") }
            },
            dismissButton = {
                TextButton(onClick = { reportMode = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ContactActionRow(title: String, phone: String, accent: Color, onCall: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
            Text(
                phone.ifBlank { "Not configured" },
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Button(
            onClick = onCall,
            enabled = phone.isNotBlank(),
            colors = ButtonDefaults.buttonColors(containerColor = accent),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = Modifier.height(34.dp)
        ) {
            Icon(Icons.Outlined.Call, null, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text("Call", fontSize = 12.sp)
        }
    }
}

@Composable
fun NotificationsScreen(
    notifications: List<com.educore.driver.data.DriverNotificationItem>,
    notices: List<com.educore.core.model.NoticeItem>,
    onBack: () -> Unit,
    onMarkAllRead: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        SubPageTopBar(
            title = "Notification Centre",
            subtitle = "Route updates, instructions & school announcements",
            onBack = onBack,
            trailing = {
                if (notifications.any { !it.isRead }) {
                    TextButton(onClick = onMarkAllRead) {
                        Icon(Icons.Outlined.DoneAll, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Mark Read", fontSize = 11.5.sp)
                    }
                }
            }
        )

        LazyColumn(
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (notifications.isEmpty() && notices.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.Notifications,
                        title = "You're all caught up",
                        description = "Route changes, trip instructions, and school alerts will appear here."
                    )
                }
            } else {
                items(notifications, key = { "n_${it.id}" }) { n ->
                    EnterpriseCard(
                        containerColor = if (n.isRead) MaterialTheme.colorScheme.surface else Color(0xFFEFF6FF)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                if (n.type == "emergency") Icons.Outlined.ReportProblem else Icons.Outlined.Notifications,
                                null,
                                tint = if (n.type == "emergency") EduColors.Error else EduColors.DriverRoyalBlue,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(n.title, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, modifier = Modifier.weight(1f))
                            if (!n.isRead) StatusChip("New", EduColors.DriverRoyalBlue)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(n.body, fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (n.createdAt.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(n.createdAt, fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                if (notices.isNotEmpty()) {
                    item {
                        Text(
                            "School Announcements",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                    items(notices, key = { "notice_${it.id}" }) { notice ->
                        EnterpriseCard {
                            Text(notice.title, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                            Spacer(Modifier.height(4.dp))
                            Text(notice.body, fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (notice.publishAt.isNotBlank()) {
                                Text(notice.publishAt, fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ChangePasswordDialog(
    onDismiss: () -> Unit,
    onSubmit: (current: String, newPwd: String, confirmPwd: String) -> Unit
) {
    var current by remember { mutableStateOf("") }
    var newPwd by remember { mutableStateOf("") }
    var confirmPwd by remember { mutableStateOf("") }
    var show by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Change Password", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = current,
                    onValueChange = { current = it },
                    label = { Text("Current Password") },
                    visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { show = !show }) {
                            Icon(if (show) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, null)
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = newPwd,
                    onValueChange = { newPwd = it },
                    label = { Text("New Password (min 6 chars)") },
                    visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirmPwd,
                    onValueChange = { confirmPwd = it },
                    label = { Text("Confirm New Password") },
                    visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSubmit(current, newPwd, confirmPwd) }) { Text("Update") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

fun openDialer(context: Context, phone: String) {
    val clean = phone.filter { it.isDigit() || it == '+' }
    if (clean.isBlank()) return
    runCatching {
        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean")))
    }
}
