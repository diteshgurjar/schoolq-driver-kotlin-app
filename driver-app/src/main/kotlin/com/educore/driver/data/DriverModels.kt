package com.educore.driver.data

data class AssignedBusInfo(
    val id: Int = 0,
    val busNumber: String = "",
    val registrationNo: String = "",
    val routeId: Int = 0,
    val routeName: String = "",
    val tripActive: Boolean = false,
    val activeTripId: Int = 0,
    val activeTripType: String = "",
    val tripStatus: String = "idle",
    val currentLat: Double? = null,
    val currentLng: Double? = null,
    val currentSpeedKmh: Double = 0.0,
    val currentHeadingDeg: Double = 0.0,
    val lastGpsAt: String = "",
    val canAssignStudentLocation: Boolean = false
)

data class DriverProfileInfo(
    val userId: Int = 0,
    val fullName: String = "Driver",
    val employeeId: String = "",
    val phone: String = "",
    val photoUrl: String = "",
    val licenseNo: String = "",
    val attendantName: String = "",
    val attendantPhone: String = "",
    val emergencyContact: String = "",
    val adminPhone: String = "",
    val transportManagerPhone: String = ""
)

data class SchoolCampusInfo(
    val name: String = "Gurjar Public School",
    val logoUrl: String = "",
    val lat: Double = 28.4595,
    val lng: Double = 77.0266
)

data class SchoolBrandingInfo(
    val schoolName: String = "Gurjar Public School",
    val subtitle: String = "Alwar",
    val logoUrl: String = "",
    val supportPhone: String = ""
)

data class RouteStopItem(
    val id: Int,
    val stopName: String,
    val arrivalTime: String,
    val afternoonTime: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val sequenceOrder: Int,
    val studentCount: Int = 0,
    val completedToday: Boolean = false,
    val arrivedAtToday: String = ""
)

data class AssignedStudentItem(
    val studentId: Int,
    val admissionNo: String,
    val rollNo: String = "",
    val fullName: String,
    val photoUrl: String = "",
    val className: String,
    val sectionName: String,
    val stopId: Int = 0,
    val stopName: String,
    val pickupTime: String,
    val parentPhone: String,
    val boardingStatus: String = "pending",
    val pickupStatus: String = "pending",
    val dropStatus: String = "pending",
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
    val photoUrl: String = "",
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
    val dropAddress: String = "",
    val hasFaceDescriptor: Boolean = false,
    val hasFaceSource: Boolean = false
)

data class TripLogItem(
    val id: Int,
    val tripType: String,
    val status: String,
    val startedAt: String,
    val endedAt: String,
    val distanceKm: Double = 0.0,
    val durationMinutes: Int = 0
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

data class DriverNotificationItem(
    val id: Int,
    val title: String,
    val body: String,
    val type: String,
    val isRead: Boolean,
    val createdAt: String
)

data class RoadNavigationRoute(
    val coordinates: List<Pair<Double, Double>>,
    val distanceMeters: Double,
    val durationSeconds: Double,
    val nextInstruction: String,
    val nextDistanceMeters: Double
)

data class OfflinePendingAction(
    val id: Long,
    val actionEndpoint: String,
    val payloadJson: String,
    val description: String,
    val createdAtMs: Long
)

data class OtpDispatchResult(
    val channel: String,
    val maskedTarget: String,
    val maskedEmail: String,
    val emailFallbackAvailable: Boolean,
    val cooldownSeconds: Int,
    val expiresInSec: Int,
    val message: String
)

data class DriverFaceProfileStatus(
    val staffId: Int = 0,
    val enrolledDescriptor: Boolean = false,
    val referencePhotoUrl: String = "",
    val hasAnyFaceSource: Boolean = false
)

data class DriverFaceVerifyOutcome(
    val token: String,
    val tripId: Int = 0,
    val tripStatus: String = "",
    val tripType: String = "",
    val message: String = ""
)

data class DriverDashboardBundle(
    val bus: AssignedBusInfo = AssignedBusInfo(),
    val driver: DriverProfileInfo = DriverProfileInfo(),
    val schoolCampus: SchoolCampusInfo = SchoolCampusInfo(),
    val totalStudents: Int = 0,
    val boardedToday: Int = 0,
    val droppedToday: Int = 0,
    val todayTripStatus: String = "Idle",
    val checkInStatus: String = "not_checked_in",
    val stops: List<RouteStopItem> = emptyList(),
    val recentTrips: List<TripLogItem> = emptyList(),
    val isCachedOffline: Boolean = false
)
