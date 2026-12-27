package com.educore.driver.data

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.educore.core.model.DeviceSessionInfo
import com.educore.core.model.NoticeItem
import com.educore.core.network.ApiClient
import com.educore.core.network.ApiResult
import com.educore.core.security.optArr
import com.educore.core.security.optBoolSafe
import com.educore.core.security.optDbl
import com.educore.core.security.optIntSafe
import com.educore.core.security.optStr
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONObject
import kotlin.coroutines.resume

class DriverRepository(private val api: ApiClient) {

    suspend fun fetchDashboard(): ApiResult<DriverDashboardBundle> =
        when (val r = api.getJson("driver.php?action=dashboard")) {
            is ApiResult.Failure -> r
            is ApiResult.Success -> {
                val d = r.data
                val b = d.optJSONObject("bus") ?: JSONObject()
                val activeTripObj = d.optJSONObject("active_trip")
                val tripStatus = b.optStr("trip_status", "idle")
                val isTripActive = (activeTripObj != null && activeTripObj.optIntSafe("id") > 0) ||
                    b.optBoolSafe("trip_active") ||
                    tripStatus.lowercase() in setOf("morning_pickup", "afternoon_drop", "on_route", "delayed", "emergency", "paused")

                val canAssign = d.optBoolSafe("can_assign_student_location") ||
                    b.optBoolSafe("can_assign_student_location") ||
                    b.optIntSafe("driver_can_assign_location") == 1

                val bus = AssignedBusInfo(
                    id = b.optIntSafe("id", b.optIntSafe("bus_id")),
                    busNumber = b.optStr("bus_number", "Not Assigned"),
                    registrationNo = b.optStr("registration_no"),
                    routeId = b.optIntSafe("route_id"),
                    routeName = b.optStr("route_name", "No Route"),
                    tripActive = isTripActive,
                    activeTripId = activeTripObj?.optIntSafe("id") ?: b.optIntSafe("active_trip_id"),
                    currentLat = if (b.has("current_lat") && !b.isNull("current_lat")) b.optDbl("current_lat") else null,
                    currentLng = if (b.has("current_lng") && !b.isNull("current_lng")) b.optDbl("current_lng") else null,
                    currentSpeedKmh = b.optDbl("current_speed_kmh"),
                    lastGpsAt = b.optStr("last_gps_at"),
                    canAssignStudentLocation = canAssign
                )

                val stopArr = if (d.has("stops")) d.optArr("stops") else d.optArr("route_stops")
                val stops = List(stopArr.length()) { i ->
                    val s = stopArr.optJSONObject(i) ?: JSONObject()
                    RouteStopItem(
                        id = s.optIntSafe("id"),
                        stopName = s.optStr("stop_name"),
                        arrivalTime = s.optStr("pickup_time", s.optStr("morning_time", s.optStr("arrival_time", "-"))),
                        afternoonTime = s.optStr("drop_time", s.optStr("afternoon_time", "")),
                        latitude = if (s.has("latitude") && !s.isNull("latitude")) s.optDbl("latitude") else null,
                        longitude = if (s.has("longitude") && !s.isNull("longitude")) s.optDbl("longitude") else null,
                        sequenceOrder = s.optIntSafe("stop_order", s.optIntSafe("sequence_order", i + 1))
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
                        distanceKm = t.optDbl("distance_km")
                    )
                }

                val staffDash = api.getJson("staff.php?action=dashboard")
                val checkInStatus = if (staffDash is ApiResult.Success) {
                    val att = staffDash.data.optJSONObject("today_att") ?: JSONObject()
                    att.optStr("status", "not_checked_in")
                } else "not_checked_in"

                ApiResult.Success(
                    DriverDashboardBundle(
                        bus = bus,
                        totalStudents = d.optIntSafe("total_students", d.optIntSafe("total_assigned_students")),
                        todayTripStatus = tripStatus,
                        checkInStatus = checkInStatus,
                        stops = stops,
                        recentTrips = trips
                    )
                )
            }
        }

    suspend fun fetchAssignedStudents(busId: Int = 0): List<AssignedStudentItem> {
        val qs = if (busId > 0) "driver.php?action=students&bus_id=$busId" else "driver.php?action=students"
        val r = api.getJson(qs)
        if (r !is ApiResult.Success) return emptyList()
        val arr = r.data.optArr("students")
        return List(arr.length()) { i ->
            val s = arr.optJSONObject(i) ?: JSONObject()
            val rawSafety = s.optStr("boarding_status", s.optStr("safety_event_today", "pending"))
            val mappedStatus = when (rawSafety) {
                "pickup_ok", "boarded" -> "boarded"
                "drop_ok", "dropped" -> "dropped"
                "missing_student", "missing" -> "missing"
                else -> "pending"
            }
            AssignedStudentItem(
                studentId = s.optIntSafe("student_id", s.optIntSafe("id")),
                admissionNo = s.optStr("admission_no"),
                fullName = s.optStr("full_name"),
                className = s.optStr("class_name"),
                sectionName = s.optStr("section_name"),
                stopName = s.optStr("stop_name", "Stop Unassigned"),
                pickupTime = s.optStr("pickup_time", s.optStr("morning_time", "-")),
                parentPhone = s.optStr("parent_phone", s.optStr("father_phone", "")),
                boardingStatus = mappedStatus,
                pickupLat = s.nullableDouble("pickup_lat"),
                pickupLng = s.nullableDouble("pickup_lng"),
                pickupAddress = s.optStr("pickup_address"),
                dropLat = s.nullableDouble("drop_lat"),
                dropLng = s.nullableDouble("drop_lng"),
                dropAddress = s.optStr("drop_address")
            )
        }
    }

    suspend fun searchStudentsForAssignment(query: String, busId: Int = 0): ApiResult<List<StudentLookupItem>> {
        val encoded = java.net.URLEncoder.encode(query.trim(), "UTF-8")
        val qs = buildString {
            append("driver.php?action=student_lookup&q=").append(encoded)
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
                        dropAddress = o.optStr("drop_address")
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
        dropAddress: String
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

        return when (val r = api.postJson("driver.php?action=assign_student_location", body)) {
            is ApiResult.Failure -> r
            is ApiResult.Success -> ApiResult.Success(r.data.optStr("message", "Student location & bus assignment saved."))
        }
    }

    suspend fun startTrip(busId: Int, tripType: String): ApiResult<Int> {
        val payload = JSONObject()
            .put("bus_id", busId)
            .put("trip_type", tripType)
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

    suspend fun notifyStopReached(busId: Int, stopId: Int): ApiResult<String> {
        val body = JSONObject().put("bus_id", busId).put("stop_id", stopId)
        return when (val r = api.postJson("driver.php?action=stop_reached", body)) {
            is ApiResult.Failure -> r
            is ApiResult.Success -> ApiResult.Success(r.data.optStr("stop_name", "Stop") + " · ${r.data.optIntSafe("notified_users")} families notified")
        }
    }

    suspend fun triggerSafetyAction(
        busId: Int,
        studentId: Int?,
        actionType: String,
        notes: String = "",
        lat: Double? = null,
        lng: Double? = null
    ): ApiResult<String> {
        val body = JSONObject()
            .put("bus_id", busId)
            .put("event_type", actionType)
            .put("notes", notes)
        if (studentId != null && studentId > 0) body.put("student_id", studentId)
        if (lat != null && lng != null) body.put("latitude", lat).put("longitude", lng)
        return when (val r = api.postJson("driver.php?action=safety_action", body)) {
            is ApiResult.Failure -> r
            is ApiResult.Success -> ApiResult.Success(r.data.optStr("message", "Safety update logged."))
        }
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

    private fun JSONObject.nullableDouble(key: String): Double? {
        if (!has(key) || isNull(key)) return null
        val v = optDbl(key)
        return if (v == 0.0) null else v
    }
}
