package com.educore.driver.gps

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.educore.core.model.AppClientId
import com.educore.core.network.ApiClient
import com.educore.core.network.ApiResult
import com.educore.core.notifications.NotificationChannels
import com.educore.core.security.EncryptedTokenStore
import com.educore.driver.MainActivity
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class GpsBatteryMode(val label: String) {
    STOPPED("Standby"),
    HIGH_ACCURACY("Moving · High Accuracy (20s)"),
    BALANCED_STATIONARY("Stationary · Battery Saver (60s)"),
    PAUSED("Trip Paused · GPS Sleep")
}

data class GpsTelemetryState(
    val isTracking: Boolean = false,
    val isPaused: Boolean = false,
    val isOnline: Boolean = true,
    val busId: Int = 0,
    val tripId: Int = 0,
    val lastLat: Double? = null,
    val lastLng: Double? = null,
    val lastSpeedKmh: Double = 0.0,
    val lastHeadingDeg: Double = 0.0,
    val lastAccuracyMeters: Double = 0.0,
    val lastUploadedAt: String = "Not started",
    val pendingOfflineCount: Int = 0,
    val batteryMode: GpsBatteryMode = GpsBatteryMode.STOPPED,
    val statusMessage: String = "GPS idle until trip starts"
)

class DriverLocationService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var fusedClient: FusedLocationProviderClient
    private lateinit var offlineStore: GpsOfflineStore
    private lateinit var tokenStore: EncryptedTokenStore
    private lateinit var api: ApiClient
    private var connectivityManager: ConnectivityManager? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    private var busId: Int = 0
    private var tripId: Int = 0
    private var busNumber: String = ""
    private var routeName: String = ""
    private var isPaused: Boolean = false
    private var currentStationaryMode: Boolean = false
    private var consecutiveStationaryCount: Int = 0

    private var lastLat: Double? = null
    private var lastLng: Double? = null
    private var lastPingAtMs: Long = 0L
    private var uploadJob: Job? = null

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            if (isPaused || busId <= 0) return
            val location = result.lastLocation ?: return
            val speedKmh = if (location.hasSpeed()) (location.speed * 3.6).coerceAtLeast(0.0) else 0.0
            val heading = if (location.hasBearing()) location.bearing.toDouble() else 0.0
            val accuracy = if (location.hasAccuracy()) location.accuracy.toDouble() else 25.0
            val now = System.currentTimeMillis()

            // Switch power mode adaptively after 2 consecutive stationary fixes to protect battery
            if (GpsAdaptivePolicy.isStationary(speedKmh)) {
                consecutiveStationaryCount++
                if (consecutiveStationaryCount >= 2 && !currentStationaryMode) {
                    currentStationaryMode = true
                    requestAdaptiveLocationUpdates(stationary = true)
                }
            } else {
                consecutiveStationaryCount = 0
                if (currentStationaryMode) {
                    currentStationaryMode = false
                    requestAdaptiveLocationUpdates(stationary = false)
                }
            }

            if (!GpsAdaptivePolicy.shouldAcceptPing(
                    lastLat = lastLat,
                    lastLng = lastLng,
                    lastPingAtMs = lastPingAtMs,
                    newLat = location.latitude,
                    newLng = location.longitude,
                    newSpeedKmh = speedKmh,
                    accuracyMeters = accuracy,
                    nowMs = now
                )
            ) {
                return
            }

            lastLat = location.latitude
            lastLng = location.longitude
            lastPingAtMs = now

            val batteryPct = readBatteryPercent()
            val ping = QueuedGpsPing(
                clientPingId = UUID.randomUUID().toString(),
                busId = busId,
                tripId = tripId,
                latitude = location.latitude,
                longitude = location.longitude,
                speedKmh = speedKmh,
                headingDeg = heading,
                accuracyMeters = accuracy,
                batteryPercent = batteryPct,
                recordedAtEpochMs = now
            )

            val mode = if (currentStationaryMode) GpsBatteryMode.BALANCED_STATIONARY else GpsBatteryMode.HIGH_ACCURACY
            _state.value = _state.value.copy(
                isTracking = true,
                isPaused = false,
                busId = busId,
                tripId = tripId,
                lastLat = location.latitude,
                lastLng = location.longitude,
                lastSpeedKmh = speedKmh,
                lastHeadingDeg = heading,
                lastAccuracyMeters = accuracy,
                batteryMode = mode,
                pendingOfflineCount = offlineStore.pendingCount()
            )
            refreshNotification(
                if (currentStationaryMode) {
                    "Stationary (Battery Saver) · %.0f km/h".format(Locale.US, speedKmh)
                } else {
                    "Live GPS Active · %.0f km/h".format(Locale.US, speedKmh)
                }
            )

            uploadOrQueue(ping)
        }
    }

    override fun onCreate() {
        super.onCreate()
        fusedClient = LocationServices.getFusedLocationProviderClient(this)
        offlineStore = GpsOfflineStore(applicationContext)
        tokenStore = EncryptedTokenStore(applicationContext, AppClientId.DRIVER_APP)
        api = ApiClient(AppClientId.DRIVER_APP, tokenStore) {}
        NotificationChannels.ensureAll(this)
        registerNetworkObserver()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        when (intent?.action) {
            ACTION_STOP -> {
                cancelRecoveryAlarm()
                isPaused = false
                clearTripPrefs(prefs)
                stopLocationUpdates()
                // Attempt one final quick queue flush on stop without blocking foreground teardown
                val stopBusId = busId
                if (stopBusId > 0) {
                    serviceScope.launch { flushPendingQueue() }
                }
                _state.value = GpsTelemetryState(
                    isTracking = false,
                    isPaused = false,
                    isOnline = isOnlineNow(),
                    batteryMode = GpsBatteryMode.STOPPED,
                    pendingOfflineCount = offlineStore.pendingCount(),
                    statusMessage = "Trip ended · GPS stopped"
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                } else {
                    @Suppress("DEPRECATION")
                    stopForeground(true)
                }
                stopSelf()
                return START_NOT_STICKY
            }

            ACTION_PAUSE -> {
                isPaused = true
                prefs.edit().putBoolean(KEY_PAUSED, true).apply()
                stopLocationUpdates()
                promoteToForeground("Trip paused · GPS sleeping to save battery")
                _state.value = _state.value.copy(
                    isTracking = true,
                    isPaused = true,
                    batteryMode = GpsBatteryMode.PAUSED,
                    statusMessage = "Trip paused · GPS paused"
                )
                return START_STICKY
            }

            ACTION_RESUME -> {
                restoreTripFromIntentOrPrefs(intent, prefs)
                isPaused = false
                prefs.edit().putBoolean(KEY_PAUSED, false).apply()
                promoteToForeground("Trip resumed · Live GPS active")
                requestAdaptiveLocationUpdates(stationary = false)
                _state.value = _state.value.copy(
                    isTracking = true,
                    isPaused = false,
                    busId = busId,
                    tripId = tripId,
                    batteryMode = GpsBatteryMode.HIGH_ACCURACY,
                    statusMessage = "Trip resumed · Adaptive GPS active"
                )
                return START_STICKY
            }

            else -> {
                restoreTripFromIntentOrPrefs(intent, prefs)
                if (busId <= 0) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                isPaused = prefs.getBoolean(KEY_PAUSED, false)
                persistTripPrefs(prefs)
                promoteToForeground(
                    if (isPaused) "Trip paused · GPS sleeping"
                    else "${busNumber.ifBlank { "Bus #$busId" }} · Live tracking active"
                )
                if (!isPaused) {
                    currentStationaryMode = false
                    consecutiveStationaryCount = 0
                    requestAdaptiveLocationUpdates(stationary = false)
                    serviceScope.launch { flushPendingQueue() }
                }
                _state.value = _state.value.copy(
                    isTracking = true,
                    isPaused = isPaused,
                    isOnline = isOnlineNow(),
                    busId = busId,
                    tripId = tripId,
                    pendingOfflineCount = offlineStore.pendingCount(),
                    batteryMode = if (isPaused) GpsBatteryMode.PAUSED else GpsBatteryMode.HIGH_ACCURACY,
                    statusMessage = if (isPaused) "Trip paused" else "Adaptive GPS running (20s moving / 60s idle)"
                )
                return START_STICKY
            }
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        if (prefs.getBoolean(KEY_ACTIVE, false) && !prefs.getBoolean(KEY_PAUSED, false)) {
            scheduleRecoveryAlarm()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        stopLocationUpdates()
        unregisterNetworkObserver()
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        if (prefs.getBoolean(KEY_ACTIVE, false) && !prefs.getBoolean(KEY_PAUSED, false)) {
            scheduleRecoveryAlarm()
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun restoreTripFromIntentOrPrefs(intent: Intent?, prefs: android.content.SharedPreferences) {
        val intentBus = intent?.getIntExtra(EXTRA_BUS_ID, 0) ?: 0
        val intentTrip = intent?.getIntExtra(EXTRA_TRIP_ID, 0) ?: 0
        val intentBusNo = intent?.getStringExtra(EXTRA_BUS_NUMBER).orEmpty()
        val intentRoute = intent?.getStringExtra(EXTRA_ROUTE_NAME).orEmpty()

        busId = if (intentBus > 0) intentBus else prefs.getInt(KEY_BUS_ID, 0)
        tripId = if (intentTrip > 0) intentTrip else prefs.getInt(KEY_TRIP_ID, 0)
        busNumber = intentBusNo.ifBlank { prefs.getString(KEY_BUS_NUMBER, "").orEmpty() }
        routeName = intentRoute.ifBlank { prefs.getString(KEY_ROUTE_NAME, "").orEmpty() }
    }

    private fun persistTripPrefs(prefs: android.content.SharedPreferences) {
        prefs.edit()
            .putBoolean(KEY_ACTIVE, true)
            .putInt(KEY_BUS_ID, busId)
            .putInt(KEY_TRIP_ID, tripId)
            .putString(KEY_BUS_NUMBER, busNumber)
            .putString(KEY_ROUTE_NAME, routeName)
            .apply()
    }

    private fun clearTripPrefs(prefs: android.content.SharedPreferences) {
        prefs.edit()
            .putBoolean(KEY_ACTIVE, false)
            .putBoolean(KEY_PAUSED, false)
            .remove(KEY_TRIP_ID)
            .apply()
    }

    private fun promoteToForeground(statusText: String) {
        val notif = buildNotification(statusText)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        } else {
            startForeground(NOTIF_ID, notif)
        }
    }

    private fun refreshNotification(statusText: String) {
        runCatching {
            val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as? android.app.NotificationManager
            mgr?.notify(NOTIF_ID, buildNotification(statusText))
        }
    }

    @SuppressLint("MissingPermission")
    private fun requestAdaptiveLocationUpdates(stationary: Boolean) {
        val hasFine = ContextCompat.checkSelfPermission(
            this,
            android.Manifest.permission.ACCESS_FINE_LOCATION
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            this,
            android.Manifest.permission.ACCESS_COARSE_LOCATION
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (!hasFine && !hasCoarse) {
            _state.value = _state.value.copy(statusMessage = "Location permission missing")
            return
        }

        val interval = if (stationary) GpsAdaptivePolicy.STATIONARY_INTERVAL_MS else GpsAdaptivePolicy.ACTIVE_INTERVAL_MS
        val minInterval = if (stationary) GpsAdaptivePolicy.ACTIVE_INTERVAL_MS else GpsAdaptivePolicy.MIN_ACTIVE_INTERVAL_MS
        val priority = if (stationary) Priority.PRIORITY_BALANCED_POWER_ACCURACY else Priority.PRIORITY_HIGH_ACCURACY
        val minDistance = if (stationary) {
            GpsAdaptivePolicy.STATIONARY_MIN_DISPLACEMENT_METERS.toFloat()
        } else {
            GpsAdaptivePolicy.MOVING_MIN_DISPLACEMENT_METERS.toFloat()
        }

        val request = LocationRequest.Builder(priority, interval)
            .setMinUpdateIntervalMillis(minInterval)
            .setMinUpdateDistanceMeters(minDistance)
            .setMaxUpdateDelayMillis(interval + 5_000L)
            .setWaitForAccurateLocation(false)
            .build()

        runCatching {
            fusedClient.removeLocationUpdates(locationCallback)
            fusedClient.requestLocationUpdates(request, locationCallback, Looper.getMainLooper())
        }.onFailure {
            _state.value = _state.value.copy(statusMessage = "GPS listener error: ${it.message}")
        }
    }

    private fun stopLocationUpdates() {
        runCatching { fusedClient.removeLocationUpdates(locationCallback) }
    }

    private fun uploadOrQueue(ping: QueuedGpsPing) {
        if (uploadJob?.isActive == true) {
            offlineStore.enqueue(ping)
            _state.value = _state.value.copy(
                pendingOfflineCount = offlineStore.pendingCount(),
                statusMessage = "Queued GPS ping (sync busy)"
            )
            return
        }
        uploadJob = serviceScope.launch {
            val online = isOnlineNow()
            val isDemo = tokenStore.loadSessionSnapshot()?.isDemoMode == true
            _state.value = _state.value.copy(isOnline = online)
            if (!online || isDemo) {
                if (!isDemo) {
                    offlineStore.enqueue(ping)
                }
                val ts = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(ping.recordedAtEpochMs))
                _state.value = _state.value.copy(
                    lastUploadedAt = if (isDemo) "$ts (Demo)" else _state.value.lastUploadedAt,
                    pendingOfflineCount = offlineStore.pendingCount(),
                    statusMessage = if (isDemo) "Demo telemetry simulated" else "Offline · Saved locally (${offlineStore.pendingCount()} queued)"
                )
                return@launch
            }

            // Flush backlog first so server gets chronological path
            flushPendingQueue()

            val body = JSONObject()
                .put("bus_id", ping.busId)
                .put("trip_id", ping.tripId)
                .put("client_ping_id", ping.clientPingId)
                .put("latitude", ping.latitude)
                .put("longitude", ping.longitude)
                .put("speed_kmh", ping.speedKmh)
                .put("heading_deg", ping.headingDeg)
                .put("accuracy_meters", ping.accuracyMeters)
                .put("battery_percent", ping.batteryPercent)
                .put("recorded_at", formatServerTimestamp(ping.recordedAtEpochMs))

            when (api.postJson("driver.php?action=gps_ping", body)) {
                is ApiResult.Success -> {
                    val ts = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(ping.recordedAtEpochMs))
                    _state.value = _state.value.copy(
                        isOnline = true,
                        lastUploadedAt = ts,
                        pendingOfflineCount = offlineStore.pendingCount(),
                        statusMessage = "Live GPS synced at $ts"
                    )
                }

                is ApiResult.Failure -> {
                    offlineStore.enqueue(ping)
                    _state.value = _state.value.copy(
                        isOnline = isOnlineNow(),
                        pendingOfflineCount = offlineStore.pendingCount(),
                        statusMessage = "Sync retry queued (${offlineStore.pendingCount()} pending)"
                    )
                }
            }
        }
    }

    private suspend fun flushPendingQueue() {
        val isDemo = tokenStore.loadSessionSnapshot()?.isDemoMode == true
        if (!isOnlineNow() || isDemo) return
        var batch = offlineStore.peekBatch()
        while (batch.isNotEmpty() && isOnlineNow()) {
            val arr = JSONArray()
            batch.forEach { p ->
                arr.put(
                    JSONObject()
                        .put("client_ping_id", p.clientPingId)
                        .put("bus_id", p.busId)
                        .put("trip_id", p.tripId)
                        .put("latitude", p.latitude)
                        .put("longitude", p.longitude)
                        .put("speed_kmh", p.speedKmh)
                        .put("heading_deg", p.headingDeg)
                        .put("accuracy_meters", p.accuracyMeters)
                        .put("battery_percent", p.batteryPercent)
                        .put("recorded_at", formatServerTimestamp(p.recordedAtEpochMs))
                )
            }
            val payload = JSONObject()
                .put("bus_id", batch.last().busId)
                .put("pings", arr)
            when (api.postJson("driver.php?action=batch_gps_sync", payload)) {
                is ApiResult.Success -> {
                    offlineStore.deleteIds(batch.map { it.id })
                    _state.value = _state.value.copy(pendingOfflineCount = offlineStore.pendingCount())
                    batch = offlineStore.peekBatch()
                }
                is ApiResult.Failure -> break
            }
        }
    }

    private fun registerNetworkObserver() {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        connectivityManager = cm
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                _state.value = _state.value.copy(isOnline = true)
                serviceScope.launch { flushPendingQueue() }
            }

            override fun onLost(network: Network) {
                _state.value = _state.value.copy(isOnline = isOnlineNow())
            }
        }
        networkCallback = callback
        runCatching {
            cm.registerNetworkCallback(NetworkRequest.Builder().build(), callback)
        }
    }

    private fun unregisterNetworkObserver() {
        val cm = connectivityManager ?: return
        val cb = networkCallback ?: return
        runCatching { cm.unregisterNetworkCallback(cb) }
    }

    private fun scheduleRecoveryAlarm() {
        runCatching {
            val am = getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val pi = recoveryPendingIntent()
            val triggerAt = SystemClock.elapsedRealtime() + 1_500L
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAt, pi)
            } else {
                am.set(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAt, pi)
            }
        }
    }

    private fun cancelRecoveryAlarm() {
        runCatching {
            val am = getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            am.cancel(recoveryPendingIntent())
        }
    }

    private fun recoveryPendingIntent(): PendingIntent {
        val intent = Intent(applicationContext, TripRecoveryReceiver::class.java).apply {
            action = TripRecoveryReceiver.ACTION_RECOVER_TRIP
        }
        return PendingIntent.getBroadcast(
            applicationContext,
            9021,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun readBatteryPercent(): Int {
        val bm = getSystemService(Context.BATTERY_SERVICE) as? BatteryManager ?: return -1
        return bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
    }

    private fun isOnlineNow(): Boolean {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun formatServerTimestamp(epochMs: Long): String {
        return SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(epochMs))
    }

    private fun buildNotification(statusText: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            this,
            100,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val subtitle = buildString {
            append(statusText)
            if (routeName.isNotBlank()) append(" · $routeName")
        }
        return NotificationCompat.Builder(this, NotificationChannels.CHANNEL_TRANSPORT)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("${busNumber.ifBlank { "School Bus" }} · Active Trip")
            .setContentText(subtitle)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(contentPi)
            .build()
    }

    companion object {
        private const val PREFS_NAME = "driver_trip_state"
        private const val KEY_ACTIVE = "is_active"
        private const val KEY_PAUSED = "is_paused"
        private const val KEY_BUS_ID = "bus_id"
        private const val KEY_TRIP_ID = "trip_id"
        private const val KEY_BUS_NUMBER = "bus_number"
        private const val KEY_ROUTE_NAME = "route_name"

        private const val ACTION_START = "com.educore.driver.ACTION_START"
        private const val ACTION_PAUSE = "com.educore.driver.ACTION_PAUSE"
        private const val ACTION_RESUME = "com.educore.driver.ACTION_RESUME"
        private const val ACTION_STOP = "com.educore.driver.ACTION_STOP"
        private const val EXTRA_BUS_ID = "bus_id"
        private const val EXTRA_TRIP_ID = "trip_id"
        private const val EXTRA_BUS_NUMBER = "bus_number"
        private const val EXTRA_ROUTE_NAME = "route_name"
        private const val NOTIF_ID = 4401

        private val _state = MutableStateFlow(GpsTelemetryState())
        val state: StateFlow<GpsTelemetryState> = _state.asStateFlow()

        fun startTracking(
            context: Context,
            busId: Int,
            tripId: Int = 0,
            busNumber: String = "",
            routeName: String = ""
        ) {
            val intent = Intent(context, DriverLocationService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_BUS_ID, busId)
                putExtra(EXTRA_TRIP_ID, tripId)
                putExtra(EXTRA_BUS_NUMBER, busNumber)
                putExtra(EXTRA_ROUTE_NAME, routeName)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun pauseTracking(context: Context) {
            context.startService(Intent(context, DriverLocationService::class.java).apply { action = ACTION_PAUSE })
        }

        fun resumeTracking(context: Context) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, DriverLocationService::class.java).apply { action = ACTION_RESUME }
            )
        }

        fun stopTracking(context: Context) {
            context.startService(Intent(context, DriverLocationService::class.java).apply { action = ACTION_STOP })
        }

        fun ensureRecoveryIfActive(context: Context) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val active = prefs.getBoolean(KEY_ACTIVE, false)
            val paused = prefs.getBoolean(KEY_PAUSED, false)
            val busId = prefs.getInt(KEY_BUS_ID, 0)
            val tripId = prefs.getInt(KEY_TRIP_ID, 0)
            val busNo = prefs.getString(KEY_BUS_NUMBER, "").orEmpty()
            val route = prefs.getString(KEY_ROUTE_NAME, "").orEmpty()
            if (active && !paused && busId > 0) {
                startTracking(context, busId, tripId, busNo, route)
            }
        }

        fun isTrackingPaused(context: Context): Boolean {
            return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(KEY_PAUSED, false)
        }

        fun clearPersistedTripState(context: Context) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_ACTIVE, false)
                .putBoolean(KEY_PAUSED, false)
                .apply()
        }
    }
}
