# SchoolQ Bus Driver Android App

Production-grade Kotlin + Jetpack Compose Android application for school bus drivers connected to the SchoolQ Multi-Tenant ERP REST API (`api/v1/driver.php`).

## Key Capabilities
- **Driver Safety Login**: High-contrast Fleet Cockpit sign-in (`portal=driver`), Forgot Password OTP reset, collapsible HTTPS server config (`https://schoolq-erp-api.onrender.com`), and isolated Demo Mode.
- **Battery-Adaptive Background GPS**: Foreground service (`DriverLocationService`) + `TripRecoveryReceiver` keeps GPS active across Back press, app switching, and task removal while switching adaptively between High Accuracy (`20s` / `12m` moving) and Balanced Power (`60s` / `25m` stationary).
- **Offline Queue & Dedup**: SQLite offline GPS queue (`GpsOfflineStore`) with `client_ping_id` deduplication and automatic `batch_gps_sync` recovery.
- **Mandatory Trip Confirmations**: End Trip requires explicit confirmation (`at_school` toggle) before halting live tracking; Sign Out protects active trips.
- **Admin-Gated Student Pickup & Drop Assignment**: When enabled by School Admin (`can_assign_student_location`), drivers can search students, capture 1-tap GPS coordinates for Pickup & Drop, and assign them directly to their own bus and route.
- **Safety & Operations**: Stop-reached family notifications, Student Boarded/Dropped/Missing controls, SOS/Breakdown alerts, Bus Fuel/Maintenance Expenses, Leave requests, and Salary Slips.

## Build & Test
```bash
./gradlew :driver-app:testDebugUnitTest :driver-app:assembleDebug
```
