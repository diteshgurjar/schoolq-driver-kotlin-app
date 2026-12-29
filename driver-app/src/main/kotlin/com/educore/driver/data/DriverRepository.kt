package com.educore.driver.data

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.educore.core.model.DeviceSessionInfo
import com.educore.core.model.NoticeItem
import com.educore.core.network.ApiClient
import com.educore.core.network.ApiResult
import com.educore.core.security.EncryptedTokenStore
import com.educore.core.security.optArr
import com.educore.core.security.optBoolSafe
import com.educore.core.security.optDbl
import com.educore.core.security.optIntSafe
import com.educore.core.security.optStr
import com.educore.driver.gps.GpsOfflineStore
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONArray
import org.json.JSONObject
import kotlin.coroutines.resume

class DriverRepository(
    private val api: ApiClient,
    private val tokenStore: EncryptedTokenStore,
    private val offlineStore: GpsOfflineStore
) {

    suspend fun fetchBranding(serverUrl: String): ApiResult<SchoolBrandingInfo> {
        return when (val r = api.publicGet(serverUrl, "auth.php?action=branding")) {
            is ApiResult.Failure -> r
            is ApiResult.Success -> {
                val s = r.data.optJSONObject("school") ?: r.data
                val tagline = s.optStr("tagline").ifBlank { "Alwar" }
                ApiResult.Success(
                    SchoolBrandingInfo(
                        schoolName = s.optStr("name", "Gurjar Public School"),
                        subtitle = tagline,
                        logoUrl = s.optStr("logo_url"),
                        supportPhone = s.optStr("phone")
                    )
                )
            }
        }
    }

    suspend fun sendLoginOtp(serverUrl: String, mobileOrId: String, channel: String = "whatsapp"): ApiResult<OtpDispatchResult> {
        val body = JSONObject()
            .put("identifier", mobileOrId.trim())
            .put("portal", "driver")
            .put("channel", channel)
        return when (val r = api.publicPost(serverUrl, "auth.php?action=send_login_otp", body)) {
            is ApiResult.Failure -> r
            is ApiResult.Success -> ApiResult.Success(parseOtpResult(r.data))
        }
    }

    suspend fun requestPasswordResetOtp(serverUrl: String, identifier: String, channel: String = "auto"): ApiResult<OtpDispatchResult> {
        val body = JSONObject()
            .put("identifier", identifier.trim())
            .put("portal", "driver")
            .put("channel", channel)
        return when (val r = api.publicPost(serverUrl, "auth.php?action=forgot_otp", body)) {
            is ApiResult.Failure -> r
            is ApiResult.Success -> ApiResult.Success(parseOtpResult(r.data))
        }
    }

    suspend fun verifyResetOtp(serverUrl: String, identifier: String, otp: String): ApiResult<String> {
        val body = JSONObject()
            .put("identifier", identifier.trim())
            .put("portal", "driver")
            .put("otp", otp.trim())
        return when (val r = api.publicPost(serverUrl, "auth.php?action=verify_reset_otp", body)) {
            is ApiResult.Failure -> r
            is ApiResult.Success -> ApiResult.Success(r.data.optStr("message", "OTP verified"))
        }
    }

    suspend fun resetPasswordWithOtp(
        serverUrl: String,
        identifier: String,
        otp: String,
        newPassword: String,
        confirmPassword: String
    ): ApiResult<String> {
        val body = JSONObject()
            .put("identifier", identifier.trim())
            .put("portal", "driver")
            .put("otp", otp.trim())
            .put("new_password", newPassword)
            .put("confirm_password", confirmPassword)
        return when (val r = api.publicPost(serverUrl, "auth.php?action=reset_with_otp", body)) {
            is ApiResult.Failure -> r
            is ApiResult.Success -> ApiResult.Success(r.data.optStr("message", "Password updated"))
        }
    }

    suspend fun changePassword(currentPassword: String, newPassword: String, confirmPassword: String): ApiResult<String> {
        val body = JSONObject()
            .put("current_password", currentPassword)
            .put("new_password", newPassword)
            .put("confirm_password", confirmPassword)
        return when (val r = api.postJson("auth.php?action=change_password", body)) {
            is ApiResult.Failure -> r
            is ApiResult.Success -> ApiResult.Success(r.data.optStr("message", "Password changed successfully."))
        }
    }

    suspend fun fetchDashboard(): ApiResult<DriverDashboardBundle> {
        return when (val r = api.getJson("driver.php?action=dashboard")) {
            is ApiResult.Success -> {
                tokenStore.saveOfflineCache(CACHE_DASHBOARD, r.data.toString())
                val staffDash = api.getJson("staff.php?action=dashboard")
                val checkInStatus = if (staffDash is ApiResult.Success) {
                    val att = staffDash.data.optJSONObject("today_att") ?: JSONObject()
                    att.optStr("status", "not_checked_in")
                } else "not_checked_in"
                ApiResult.Success(parseDashboardJson(r.data, checkInStatus, isCachedOffline = false))
            }
            is ApiResult.Failure -> {
                val cached = tokenStore.loadOfflineCache(CACHE_DASHBOARD)
                if (r.isNetworkError && cached.isNotBlank()) {
                    val json = runCatching { JSONObject(cached) }.getOrNull()
                    if (json != null) {
                        return ApiResult.Success(parseDashboardJson(json, "offline", isCachedOffline = true))
                    }
                }
                r
            }
        }
    }

    private fun parseDashboardJson(
        d: JSONObject,
        checkInStatus: String,
        isCachedOffline: Boolean
    ): DriverDashboardBundle {
        val b = d.optJSONObject("bus") ?: JSONObject()
        val activeTripObj = d.optJSONObject("active_trip")
        val tripStatus = b.optStr("trip_status", "idle")
        val activeTripType = activeTripObj?.optStr("trip_type") ?: when {
            tripStatus.contains("drop", ignoreCase = true) -> "afternoon_drop"
            tripStatus.contains("pickup", ignoreCase = true) -> "morning_pickup"
            else -> ""
        }
        val isTripActive = (activeTripObj != null && activeTripObj.optIntSafe("id") > 0) ||
            b.optBoolSafe("trip_active") ||
            tripStatus.lowercase() in setOf(
                "en_route_pickup", "en_route_drop",
                "morning_pickup", "afternoon_drop", "on_route",
                "delayed", "emergency", "paused"
            )

        val canAssign = d.optBoolSafe("can_assign_student_location") ||
            b.optBoolSafe("can_assign_student_location") ||
            b.optIntSafe("driver_can_assign_location") == 1

        val bus = AssignedBusInfo(
            id = b.optIntSafe("id", b.optIntSafe("bus_id")),
            busNumber = b.optStr("bus_number", "Not Assigned"),
            registrationNo = b.optStr("registration_no"),
            routeId = b.optIntSafe("route_id"),
            routeName = b.optStr("route_name", "No Route Assigned"),
            tripActive = isTripActive,
            activeTripId = activeTripObj?.optIntSafe("id") ?: b.optIntSafe("active_trip_id"),
            activeTripType = activeTripType,
            tripStatus = tripStatus,
            currentLat = b.nullableDouble("current_lat"),
            currentLng = b.nullableDouble("current_lng"),
            currentSpeedKmh = b.optDbl("current_speed_kmh"),
            currentHeadingDeg = b.optDbl("current_heading"),
            lastGpsAt = b.optStr("last_gps_at"),
            canAssignStudentLocation = canAssign
        )

        val drv = d.optJSONObject("driver") ?: JSONObject()
        val driver = DriverProfileInfo(
            userId = drv.optIntSafe("user_id"),
            fullName = drv.optStr("full_name", b.optStr("driver_name", "Driver")),
            employeeId = drv.optStr("employee_id"),
            phone = drv.optStr("phone", b.optStr("driver_phone")),
            photoUrl = drv.optStr("photo_url"),
            licenseNo = drv.optStr("license_no", b.optStr("driver_license_no")),
            attendantName = drv.optStr("attendant_name", b.optStr("attendant_name")),
            attendantPhone = drv.optStr("attendant_phone", b.optStr("attendant_phone")),
            emergencyContact = drv.optStr("emergency_contact"),
            adminPhone = drv.optStr("admin_phone"),
            transportManagerPhone = drv.optStr("transport_manager_phone")
        )

        val campusObj = d.optJSONObject("school_campus") ?: JSONObject()
        val campus = SchoolCampusInfo(
            name = campusObj.optStr("name", "School Campus"),
            logoUrl = campusObj.optStr("logo_url"),
            lat = campusObj.optDbl("lat").takeIf { it != 0.0 } ?: 28.4595,
            lng = campusObj.optDbl("lng").takeIf { it != 0.0 } ?: 77.0266
        )

        val stopArr = if (d.has("stops")) d.optArr("stops") else d.optArr("route_stops")
        val stops = List(stopArr.length()) { i ->
            val s = stopArr.optJSONObject(i) ?: JSONObject()
            RouteStopItem(
                id = s.optIntSafe("id"),
                stopName = s.optStr("stop_name"),
                arrivalTime = s.optStr("pickup_time", s.optStr("morning_time", s.optStr("arrival_time", "-"))),
                afternoonTime = s.optStr("drop_time", s.optStr("afternoon_time", "")),
                latitude = s.nullableDouble("latitude"),
                longitude = s.nullableDouble("longitude"),
                sequenceOrder = s.optIntSafe("stop_order", s.optIntSafe("sequence_order", i + 1)),
                studentCount = s.optIntSafe("student_count"),
                completedToday = s.optBoolSafe("completed_today"),
                arrivedAtToday = s.optStr("arrived_at_today")
            )
        }

        val tripArr = d.optArr("recent_trips")
        val trips = List(tripArr.length()) { i ->
            val t = tripArr.optJSONObject(i) ?: JSONObject()
            val ended = t.optStr("ended_at")
            TripLogItem(
                id = t.optIntSafe("id"),
                tripType = t.optStr("trip_type", "morning_pickup"),
                status = if (ended.isBlank() || ended == "null") "active" else t.optStr("status", "completed"),
                startedAt = t.optStr("started_at"),
                endedAt = if (ended == "null") "" else ended,
                distanceKm = t.optDbl("distance_km"),
                durationMinutes = t.optIntSafe("duration_minutes")
            )
        }

        return DriverDashboardBundle(
            bus = bus,
            driver = driver,
            schoolCampus = campus,
            totalStudents = d.optIntSafe("total_students", d.optIntSafe("total_assigned_students")),
            boardedToday = d.optIntSafe("boarded_today"),
            droppedToday = d.optIntSafe("dropped_today"),
            todayTripStatus = tripStatus,
            checkInStatus = checkInStatus,
            stops = stops,
            recentTrips = trips,
            isCachedOffline = isCachedOffline
        )
    }

    suspend fun fetchAssignedStudents(busId: Int = 0): List<AssignedStudentItem> {
        val qs = if (busId > 0) "driver.php?action=students&bus_id=$busId" else "driver.php?action=students"
        val r = api.getJson(qs)
        val dataJson: JSONObject = when (r) {
            is ApiResult.Success -> {
                tokenStore.saveOfflineCache(CACHE_STUDENTS, r.data.toString())
                r.data
            }
            is ApiResult.Failure -> {
                val cached = tokenStore.loadOfflineCache(CACHE_STUDENTS)
                runCatching { JSONObject(cached) }.getOrNull() ?: return emptyList()
            }
        }
        val arr = dataJson.optArr("students")
        return List(arr.length()) { i ->
            val s = arr.optJSONObject(i) ?: JSONObject()
            val rawSafety = s.optStr("boarding_status", s.optStr("safety_event_today", "pending"))
            val mappedStatus = when (rawSafety) {
                "pickup_ok", "boarded" -> "boarded"
                "drop_ok", "dropped" -> "dropped"
                "missing_student", "missing" -> "missing"
                else -> "pending"
            }
            val pickupStatus = s.optStr("pickup_status").ifBlank {
                when (mappedStatus) {
                    "boarded", "dropped" -> "boarded"
                    "missing" -> "absent"
                    else -> "pending"
                }
            }
            val dropStatus = s.optStr("drop_status").ifBlank {
                if (mappedStatus == "dropped") "dropped" else "pending"
            }
            AssignedStudentItem(
                studentId = s.optIntSafe("student_id", s.optIntSafe("id")),
                admissionNo = s.optStr("admission_no"),
                rollNo = s.optStr("roll_no"),
                fullName = s.optStr("full_name"),
                photoUrl = s.optStr("photo_url"),
                className = s.optStr("class_name"),
                sectionName = s.optStr("section_name"),
                stopId = s.optIntSafe("stop_id"),
                stopName = s.optStr("stop_name", "Stop Unassigned"),
                pickupTime = s.optStr("pickup_time", s.optStr("morning_time", "-")),
                parentPhone = s.optStr("parent_phone", s.optStr("father_phone", "")),
                boardingStatus = mappedStatus,
                pickupStatus = pickupStatus,
                dropStatus = dropStatus,
                pickupLat = s.nullableDouble("pickup_lat"),
                pickupLng = s.nullableDouble("pickup_lng"),
                pickupAddress = s.optStr("pickup_address"),
                dropLat = s.nullableDouble("drop_lat"),
                dropLng = s.nullableDouble("drop_lng"),
                dropAddress = s.optStr("drop_address")
            )
        }
    }

    suspend fun searchStudentsForAssignment(query: String, busId: Int = 0, prefixOnly: Boolean = true): ApiResult<List<StudentLookupItem>> {
        val encoded = java.net.URLEncoder.encode(query.trim(), "UTF-8")
        val qs = buildString {
            append("driver.php?action=student_lookup&q=").append(encoded)
            if (prefixOnly) append("&mode=prefix")
            if (busId > 0) append("&bus_id=").append(busId)
        }
        return when (val r = api.getJson(qs)) {
            is ApiResult.Failure -> r
            is ApiResult.Success -> {
                val arr = r.data.optArr("students")
                val list = List(arr.length()) { i ->
                    val o = arr.optJSONObject(i) ?: JSONObject()
                    StudentLookupItem(
                        studentId = o.optIntSafe("student_id", o.optIntSafe("id")),
                        admissionNo = o.optStr("admission_no"),
                        rollNo = o.optStr("roll_no"),
                        fullName = o.optStr("full_name"),
                        photoUrl = o.optStr("photo_url"),
                        className = o.optStr("class_name"),
                        sectionName = o.optStr("section_name"),
                        parentPhone = o.optStr("parent_phone", o.optStr("father_phone", "")),
                        busId = o.optIntSafe("bus_id"),
                        busNumber = o.optStr("bus_number"),
                        routeId = o.optIntSafe("route_id"),
                        routeName = o.optStr("route_name"),
                        stopId = o.optIntSafe("stop_id").takeIf { it > 0 },
                        stopName = o.optStr("stop_name"),
                        pickupLat = o.nullableDouble("pickup_lat"),
                        pickupLng = o.nullableDouble("pickup_lng"),
                        pickupAddress = o.optStr("pickup_address"),
                        dropLat = o.nullableDouble("drop_lat"),
                        dropLng = o.nullableDouble("drop_lng"),
                        dropAddress = o.optStr("drop_address"),
                        hasFaceDescriptor = o.optBoolSafe("has_face_descriptor"),
                        hasFaceSource = o.optBoolSafe("has_face_source") || o.optStr("photo_url").isNotBlank()
                    )
                }
                ApiResult.Success(list)
            }
        }
    }

    suspend fun assignStudentLocation(
        studentId: Int,
        busId: Int,
        stopId: Int?,
        pickupLat: Double?,
        pickupLng: Double?,
        pickupAddress: String,
        dropLat: Double?,
        dropLng: Double?,
        dropAddress: String,
        faceVerificationToken: String = ""
    ): ApiResult<String> {
        val body = JSONObject().put("student_id", studentId)
        if (busId > 0) body.put("bus_id", busId)
        if (stopId != null && stopId > 0) body.put("stop_id", stopId)
        if (pickupLat != null && pickupLng != null) {
            body.put("pickup_lat", pickupLat).put("pickup_lng", pickupLng)
        }
        if (pickupAddress.isNotBlank()) body.put("pickup_address", pickupAddress.trim())
        if (dropLat != null && dropLng != null) {
            body.put("drop_lat", dropLat).put("drop_lng", dropLng)
        }
        if (dropAddress.isNotBlank()) body.put("drop_address", dropAddress.trim())
        if (faceVerificationToken.isNotBlank()) {
            body.put("face_verification_token", faceVerificationToken)
        }

        return when (val r = api.postJson("driver.php?action=assign_student_location", body)) {
            is ApiResult.Failure -> r
            is ApiResult.Success -> ApiResult.Success(r.data.optStr("message", "Student location & bus assignment saved."))
        }
    }

    suspend fun fetchDriverFaceProfile(): ApiResult<DriverFaceProfileStatus> {
        return when (val r = api.getJson("driver.php?action=driver_face_profile")) {
            is ApiResult.Failure -> r
            is ApiResult.Success -> {
                val d = r.data
                ApiResult.Success(
                    DriverFaceProfileStatus(
                        staffId = d.optIntSafe("staff_id"),
                        enrolledDescriptor = d.optBoolSafe("enrolled_descriptor"),
                        referencePhotoUrl = d.optStr("reference_photo_url"),
                        hasAnyFaceSource = d.optBoolSafe("has_any_face_source")
                    )
                )
            }
        }
    }

    suspend fun downloadPhotoBytes(url: String): ByteArray? = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        if (url.isBlank() || !url.startsWith("http")) return@withContext null
        runCatching {
            val conn = java.net.URL(url).openConnection() as java.net.HttpURLConnection
            conn.instanceFollowRedirects = true
            conn.connectTimeout = 8000
            conn.readTimeout = 10000
            conn.setRequestProperty("Accept", "image/*")
            val tok = tokenStore.getAccessToken().orEmpty()
            if (tok.isNotBlank()) {
                conn.setRequestProperty("Authorization", "Bearer $tok")
            }
            conn.doInput = true
            conn.connect()
            if (conn.responseCode in 200..299) {
                conn.inputStream.use { it.readBytes() }
            } else null
        }.getOrNull()
    }

    suspend fun verifyDriverFace(
        busId: Int,
        liveDescriptor: List<Double>,
        referenceDescriptor: List<Double>? = null,
        autoStartTripType: String? = null
    ): ApiResult<DriverFaceVerifyOutcome> {
        val body = JSONObject()
            .put("bus_id", busId)
            .put("descriptor", JSONArray(liveDescriptor))
        if (referenceDescriptor != null && referenceDescriptor.size == 128) {
            body.put("reference_descriptor", JSONArray(referenceDescriptor))
        }
        if (!autoStartTripType.isNullOrBlank()) {
            body.put("auto_start_trip_type", autoStartTripType)
        }
        return when (val r = api.postJson("driver.php?action=verify_driver_face", body)) {
            is ApiResult.Failure -> r
            is ApiResult.Success -> {
                val token = r.data.optStr("face_verification_token")
                if (token.isBlank()) ApiResult.Failure("Server did not return verification token.")
                else ApiResult.Success(
                    DriverFaceVerifyOutcome(
                        token = token,
                        tripId = r.data.optIntSafe("trip_id"),
                        tripStatus = r.data.optStr("trip_status"),
                        tripType = r.data.optStr("trip_type"),
                        message = r.data.optStr("message")
                    )
                )
            }
        }
    }

    suspend fun verifyStudentFace(
        busId: Int,
        studentId: Int,
        liveDescriptor: List<Double>,
        referenceDescriptor: List<Double>? = null,
        snapshotDataUri: String? = null
    ): ApiResult<String> {
        val body = JSONObject()
            .put("bus_id", busId)
            .put("student_id", studentId)
            .put("descriptor", JSONArray(liveDescriptor))
        if (referenceDescriptor != null && referenceDescriptor.size == 128) {
            body.put("reference_descriptor", JSONArray(referenceDescriptor))
        }
        if (!snapshotDataUri.isNullOrBlank()) {
            body.put("snapshot_data", snapshotDataUri)
        }
        return when (val r = api.postJson("driver.php?action=verify_student_face", body)) {
            is ApiResult.Failure -> r
            is ApiResult.Success -> {
                val token = r.data.optStr("face_verification_token")
                if (token.isBlank()) ApiResult.Failure("Server did not verify student face.")
                else ApiResult.Success(token)
            }
        }
    }

    suspend fun startTrip(busId: Int, tripType: String, faceVerificationToken: String = ""): ApiResult<Int> {
        val payload = JSONObject()
            .put("bus_id", busId)
            .put("trip_type", tripType)
            .put("face_verified", faceVerificationToken.isNotBlank())
            .put("face_verification_token", faceVerificationToken)
        return when (val r = api.postJson("driver.php?action=start_trip", payload)) {
            is ApiResult.Failure -> r
            is ApiResult.Success -> ApiResult.Success(r.data.optIntSafe("trip_id", 1))
        }
    }

    suspend fun pauseTrip(busId: Int): ApiResult<Unit> =
        when (val r = api.postJson("driver.php?action=pause_trip", JSONObject().put("bus_id", busId))) {
            is ApiResult.Failure -> r
            is ApiResult.Success -> ApiResult.Success(Unit)
        }

    suspend fun resumeTrip(busId: Int): ApiResult<Unit> =
        when (val r = api.postJson("driver.php?action=resume_trip", JSONObject().put("bus_id", busId))) {
            is ApiResult.Failure -> r
            is ApiResult.Success -> ApiResult.Success(Unit)
        }

    suspend fun endTrip(busId: Int, atSchool: Boolean): ApiResult<String> {
        val body = JSONObject()
            .put("bus_id", busId)
            .put("at_school", atSchool)
        return when (val r = api.postJson("driver.php?action=end_trip", body)) {
            is ApiResult.Failure -> r
            is ApiResult.Success -> ApiResult.Success(r.data.optStr("message", "Trip ended safely."))
        }
    }

    suspend fun notifyStopReached(busId: Int, stopId: Int, stopName: String = "Stop"): ApiResult<String> {
        val endpoint = "driver.php?action=stop_reached"
        val body = JSONObject().put("bus_id", busId).put("stop_id", stopId)
        return when (val r = api.postJson(endpoint, body)) {
            is ApiResult.Success -> ApiResult.Success(r.data.optStr("stop_name", stopName) + " · ${r.data.optIntSafe("notified_users")} families notified")
            is ApiResult.Failure -> {
                if (r.isNetworkError) {
                    offlineStore.enqueueAction(endpoint, body.toString(), "Stop arrived: $stopName")
                    ApiResult.Success("Saved offline · will notify families when online")
                } else r
            }
        }
    }

    suspend fun triggerSafetyAction(
        busId: Int,
        studentId: Int?,
        actionType: String,
        notes: String = "",
        lat: Double? = null,
        lng: Double? = null,
        stopId: Int = 0
    ): ApiResult<String> {
        val endpoint = "driver.php?action=safety_action"
        val body = JSONObject()
            .put("bus_id", busId)
            .put("event_type", actionType)
            .put("notes", notes)
        if (stopId > 0) body.put("stop_id", stopId)
        if (studentId != null && studentId > 0) body.put("student_id", studentId)
        if (lat != null && lng != null) body.put("latitude", lat).put("longitude", lng)

        return when (val r = api.postJson(endpoint, body)) {
            is ApiResult.Success -> ApiResult.Success(r.data.optStr("message", "Safety update logged."))
            is ApiResult.Failure -> {
                if (r.isNetworkError && actionType in setOf("pickup_ok", "drop_ok", "missing_student", "not_available")) {
                    offlineStore.enqueueAction(endpoint, body.toString(), "Attendance: $actionType (#${studentId ?: 0})")
                    ApiResult.Success("Saved offline · will auto-sync when online")
                } else r
            }
        }
    }

    suspend fun syncPendingOfflineActions(): Int {
        val pending = offlineStore.peekActions(50)
        if (pending.isEmpty()) return 0
        var synced = 0
        for (item in pending) {
            val payload = runCatching { JSONObject(item.payloadJson) }.getOrNull() ?: continue
            when (val r = api.postJson(item.actionEndpoint, payload)) {
                is ApiResult.Success -> {
                    offlineStore.deleteAction(item.id)
                    synced++
                }
                is ApiResult.Failure -> {
                    if (r.isNetworkError) break
                    // Non-network rejection (4xx/already handled): remove stale row so queue does not stick
                    if (r.httpCode in 400..499) {
                        offlineStore.deleteAction(item.id)
                    }
                }
            }
        }
        return synced
    }

    suspend fun fetchRoadRoute(
        fromLat: Double,
        fromLng: Double,
        toLat: Double,
        toLng: Double
    ): RoadNavigationRoute? {
        val url = "https://router.project-osrm.org/route/v1/driving/$fromLng,$fromLat;$toLng,$toLat?overview=full&geometries=geojson&steps=true"
        val res = api.getExternalJson(url)
        if (res !is ApiResult.Success) return null
        val routes = res.data.optArr("routes")
        if (routes.length() == 0) return null
        val r0 = routes.optJSONObject(0) ?: return null
        val totalDist = r0.optDbl("distance")
        val totalDur = r0.optDbl("duration")
        val geom = r0.optJSONObject("geometry")
        val coordsArr = geom?.optArr("coordinates") ?: JSONArray()
        val path = ArrayList<Pair<Double, Double>>(coordsArr.length())
        for (i in 0 until coordsArr.length()) {
            val pair = coordsArr.optJSONArray(i) ?: continue
            if (pair.length() >= 2) {
                path += (pair.optDouble(1) to pair.optDouble(0))
            }
        }
        var nextInstruction = "Continue on assigned route"
        var nextDist = totalDist
        val legs = r0.optArr("legs")
        if (legs.length() > 0) {
            val steps = legs.optJSONObject(0)?.optArr("steps")
            if (steps != null && steps.length() > 0) {
                val targetStep = if (steps.length() > 1) steps.optJSONObject(1) else steps.optJSONObject(0)
                val stepZero = steps.optJSONObject(0)
                val maneuver = targetStep?.optJSONObject("maneuver") ?: stepZero?.optJSONObject("maneuver")
                val type = maneuver?.optStr("type").orEmpty()
                val mod = maneuver?.optStr("modifier").orEmpty()
                val roadName = targetStep?.optStr("name").orEmpty()
                val verb = when (type) {
                    "turn" -> if (mod.isNotBlank()) "Turn $mod" else "Turn"
                    "roundabout" -> "Enter roundabout"
                    "arrive" -> "Arrive at stop"
                    "depart" -> "Head out"
                    else -> if (mod.isNotBlank()) "Keep $mod" else "Continue straight"
                }
                nextInstruction = if (roadName.isNotBlank()) "$verb onto $roadName" else verb
                nextDist = stepZero?.optDbl("distance")?.takeIf { it > 0.0 } ?: totalDist
            }
        }
        return RoadNavigationRoute(
            coordinates = path,
            distanceMeters = totalDist,
            durationSeconds = totalDur,
            nextInstruction = nextInstruction,
            nextDistanceMeters = nextDist
        )
    }

    suspend fun fetchNotifications(): List<DriverNotificationItem> {
        val r = api.getJson("driver.php?action=notifications")
        val raw = if (r is ApiResult.Success) r else api.getJson("common.php?action=notifications")
        if (raw !is ApiResult.Success) return emptyList()
        val arr = raw.data.optArr("items")
        return List(arr.length()) { i ->
            val n = arr.optJSONObject(i) ?: JSONObject()
            DriverNotificationItem(
                id = n.optIntSafe("id"),
                title = n.optStr("title"),
                body = n.optStr("body"),
                type = n.optStr("type", "general"),
                isRead = n.optIntSafe("is_read") == 1 || n.optBoolSafe("is_read"),
                createdAt = n.optStr("created_at")
            )
        }
    }

    suspend fun markNotificationRead(id: Int? = null, all: Boolean = false) {
        val body = JSONObject()
        if (all) body.put("all", true)
        if (id != null && id > 0) body.put("id", id)
        api.postJson("driver.php?action=mark_notification_read", body)
    }

    suspend fun fetchExpenses(busId: Int = 0): List<DriverExpenseItem> {
        val qs = if (busId > 0) "driver.php?action=expenses&bus_id=$busId" else "driver.php?action=expenses"
        val r = api.getJson(qs)
        if (r !is ApiResult.Success) return emptyList()
        val arr = r.data.optArr("expenses")
        return List(arr.length()) { i ->
            val e = arr.optJSONObject(i) ?: JSONObject()
            DriverExpenseItem(
                id = e.optIntSafe("id"),
                category = e.optStr("expense_type", "fuel"),
                title = e.optStr("vendor_name").ifBlank { e.optStr("expense_type", "Fuel") },
                amount = e.optDbl("amount"),
                status = e.optStr("notes").ifBlank { "logged" },
                createdAt = e.optStr("expense_date", e.optStr("created_at"))
            )
        }
    }

    suspend fun addExpense(
        busId: Int,
        expenseType: String,
        amount: Double,
        liters: Double?,
        odometerKm: Int?,
        vendor: String,
        notes: String
    ): ApiResult<String> {
        val body = JSONObject()
            .put("bus_id", busId)
            .put("expense_type", expenseType)
            .put("amount", amount)
            .put("vendor_name", vendor)
            .put("notes", notes)
        if (liters != null && liters > 0) body.put("liters", liters)
        if (odometerKm != null && odometerKm > 0) body.put("odometer_km", odometerKm)
        return when (val r = api.postJson("driver.php?action=add_expense", body)) {
            is ApiResult.Failure -> r
            is ApiResult.Success -> ApiResult.Success(r.data.optStr("message", "Expense saved."))
        }
    }

    suspend fun fetchLeaves(): List<DriverLeaveItem> {
        val r = api.getJson("staff.php?action=leaves")
        if (r !is ApiResult.Success) return emptyList()
        val arr = r.data.optArr("leaves")
        return List(arr.length()) { i ->
            val l = arr.optJSONObject(i) ?: JSONObject()
            DriverLeaveItem(
                id = l.optIntSafe("id"),
                leaveType = l.optStr("leave_type", "Casual Leave"),
                fromDate = l.optStr("from_date"),
                toDate = l.optStr("to_date"),
                reason = l.optStr("reason"),
                status = l.optStr("status", "pending")
            )
        }
    }

    suspend fun applyLeave(from: String, to: String, type: String, reason: String): ApiResult<String> {
        val p = JSONObject()
            .put("from_date", from)
            .put("to_date", to)
            .put("leave_type", type)
            .put("reason", reason)
        return when (val r = api.postJson("driver.php?action=apply_leave", p)) {
            is ApiResult.Failure -> r
            is ApiResult.Success -> ApiResult.Success(r.data.optStr("message", "Leave request submitted."))
        }
    }

    suspend fun fetchSalarySlips(): List<DriverSalarySlip> {
        val r = api.getJson("driver.php?action=salary_slips")
        if (r !is ApiResult.Success) return emptyList()
        val arr = if (r.data.has("salary_slips")) r.data.optArr("salary_slips") else r.data.optArr("slips")
        return List(arr.length()) { i ->
            val s = arr.optJSONObject(i) ?: JSONObject()
            DriverSalarySlip(
                id = s.optIntSafe("id"),
                month = s.optIntSafe("salary_month", s.optIntSafe("month")),
                year = s.optIntSafe("salary_year", s.optIntSafe("year")),
                netSalary = s.optDbl("net_salary"),
                status = s.optStr("status", "paid")
            )
        }
    }

    suspend fun fetchNotices(): List<NoticeItem> {
        val r = api.getJson("common.php?action=notices")
        if (r !is ApiResult.Success) return emptyList()
        val arr = r.data.optArr("notices")
        return List(arr.length()) { i ->
            val n = arr.optJSONObject(i) ?: JSONObject()
            NoticeItem(
                id = n.optIntSafe("id"),
                title = n.optStr("title"),
                body = n.optStr("body"),
                audience = n.optStr("target_audience", "all"),
                publishAt = n.optStr("publish_at", n.optStr("created_at")),
                attachmentUrl = n.optStr("attachment_url")
            )
        }
    }

    suspend fun fetchSessions(): List<DeviceSessionInfo> {
        val r = api.getJson("auth.php?action=sessions")
        if (r !is ApiResult.Success) return emptyList()
        val arr = r.data.optArr("sessions")
        return List(arr.length()) { i ->
            val s = arr.optJSONObject(i) ?: JSONObject()
            DeviceSessionInfo(
                id = s.optIntSafe("id"),
                appClient = s.optStr("app_client"),
                deviceName = s.optStr("device_name"),
                devicePlatform = s.optStr("device_platform"),
                ipAddress = s.optStr("ip_address"),
                lastUsedAt = s.optStr("last_used_at"),
                expiresAt = s.optStr("expires_at")
            )
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun getOneShotCurrentGps(context: Context): Pair<Double, Double>? {
        val fine = ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!fine && !coarse) return null

        val client = LocationServices.getFusedLocationProviderClient(context)
        return suspendCancellableCoroutine { cont ->
            val cts = CancellationTokenSource()
            cont.invokeOnCancellation { cts.cancel() }
            client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token)
                .addOnSuccessListener { loc ->
                    if (loc != null && (loc.latitude != 0.0 || loc.longitude != 0.0)) {
                        cont.resume(loc.latitude to loc.longitude)
                    } else {
                        client.lastLocation
                            .addOnSuccessListener { last ->
                                if (last != null && (last.latitude != 0.0 || last.longitude != 0.0)) {
                                    cont.resume(last.latitude to last.longitude)
                                } else {
                                    cont.resume(null)
                                }
                            }
                            .addOnFailureListener { cont.resume(null) }
                    }
                }
                .addOnFailureListener {
                    client.lastLocation
                        .addOnSuccessListener { last ->
                            if (last != null && (last.latitude != 0.0 || last.longitude != 0.0)) {
                                cont.resume(last.latitude to last.longitude)
                            } else {
                                cont.resume(null)
                            }
                        }
                        .addOnFailureListener { cont.resume(null) }
                }
        }
    }

    private fun parseOtpResult(json: JSONObject): OtpDispatchResult =
        OtpDispatchResult(
            channel = json.optStr("channel", "whatsapp"),
            maskedTarget = json.optStr("masked_target"),
            maskedEmail = json.optStr("masked_email"),
            emailFallbackAvailable = json.optBoolSafe("email_fallback_available"),
            cooldownSeconds = json.optIntSafe("cooldown", 30),
            expiresInSec = json.optIntSafe("expires_in_sec", 300),
            message = json.optStr("message", "OTP sent.")
        )

    private fun JSONObject.nullableDouble(key: String): Double? {
        if (!has(key) || isNull(key)) return null
        val v = optDbl(key)
        return if (v == 0.0) null else v
    }

    private companion object {
        const val CACHE_DASHBOARD = "driver_dashboard_json"
        const val CACHE_STUDENTS = "driver_students_json"
    }
}
