package com.educore.driver.data

data class AssignedBusInfo(
    val id: Int = 0,
    val busNumber: String = "",
    val registrationNo: String = "",
    val routeId: Int = 0,
    val routeName: String = "",
    val tripActive: Boolean = false,
    val activeTripId: Int = 0,
    val currentLat: Double? = null,
    val currentLng: Double? = null,
    val currentSpeedKmh: Double = 0.0,
    val lastGpsAt: String = "",
    val canAssignStudentLocation: Boolean = false
)

data class RouteStopItem(
    val id: Int,
    val stopName: String,
    val arrivalTime: String,
    val afternoonTime: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val sequenceOrder: Int
)

data class AssignedStudentItem(
    val studentId: Int,
    val admissionNo: String,
    val fullName: String,
    val className: String,
    val sectionName: String,
    val stopName: String,
    val pickupTime: String,
    val parentPhone: String,
    val boardingStatus: String = "pending",
    val pickupLat: Double? = null,
    val pickupLng: Double? = null,
    val pickupAddress: String = "",
    val dropLat: Double? = null,
    val dropLng: Double? = null,
    val dropAddress: String = ""
)

data class StudentLookupItem(
    val studentId: Int,
    val admissionNo: String,
    val rollNo: String = "",
    val fullName: String,
    val className: String,
    val sectionName: String,
    val parentPhone: String = "",
    val busId: Int = 0,
    val busNumber: String = "",
    val routeId: Int = 0,
    val routeName: String = "",
    val stopId: Int? = null,
    val stopName: String = "",
    val pickupLat: Double? = null,
    val pickupLng: Double? = null,
    val pickupAddress: String = "",
    val dropLat: Double? = null,
    val dropLng: Double? = null,
    val dropAddress: String = ""
)

data class TripLogItem(
    val id: Int,
    val tripType: String,
    val status: String,
    val startedAt: String,
    val endedAt: String,
    val distanceKm: Double = 0.0
)

data class DriverLeaveItem(
    val id: Int,
    val leaveType: String,
    val fromDate: String,
    val toDate: String,
    val reason: String,
    val status: String
)

data class DriverExpenseItem(
    val id: Int,
    val category: String,
    val title: String,
    val amount: Double,
    val status: String,
    val createdAt: String
)

data class DriverSalarySlip(
    val id: Int,
    val month: Int,
    val year: Int,
    val netSalary: Double,
    val status: String
)

data class DriverDashboardBundle(
    val bus: AssignedBusInfo = AssignedBusInfo(),
    val totalStudents: Int = 0,
    val todayTripStatus: String = "Idle",
    val checkInStatus: String = "not_checked_in",
    val stops: List<RouteStopItem> = emptyList(),
    val recentTrips: List<TripLogItem> = emptyList()
)
