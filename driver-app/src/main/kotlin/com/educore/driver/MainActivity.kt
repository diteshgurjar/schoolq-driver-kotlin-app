package com.educore.driver

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.educore.core.notifications.NotificationChannels
import com.educore.driver.ui.DriverLoginScreen
import com.educore.driver.ui.DriverRootScreen
import com.educore.driver.ui.DriverViewModel
import com.educore.driver.ui.LoginMode
import com.educore.ui.theme.BrandFlavor
import com.educore.ui.theme.EduCoreTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        NotificationChannels.ensureAll(this)
        setContent {
            val vm: DriverViewModel = viewModel()
            val state by vm.uiState.collectAsStateWithLifecycle()
            val gps by vm.gpsTelemetry.collectAsStateWithLifecycle()

            LaunchedEffect(state.darkTheme, state.session.isAuthenticated) {
                val isDarkBar = state.session.isAuthenticated && state.darkTheme
                enableEdgeToEdge(
                    statusBarStyle = if (isDarkBar) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    }
                )
            }

            fun hasFineLocation(): Boolean {
                return ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.ACCESS_FINE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
            }

            fun hasBackgroundLocation(): Boolean {
                return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ContextCompat.checkSelfPermission(
                        this,
                        Manifest.permission.ACCESS_BACKGROUND_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED
                } else {
                    true
                }
            }

            var fineGranted by remember { mutableStateOf(hasFineLocation()) }
            var backgroundGranted by remember { mutableStateOf(hasBackgroundLocation()) }

            val bgPermissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { granted ->
                backgroundGranted = granted || hasBackgroundLocation()
            }

            val fgPermissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestMultiplePermissions()
            ) { results ->
                fineGranted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true || hasFineLocation()
                backgroundGranted = hasBackgroundLocation()
                if (fineGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !backgroundGranted) {
                    // Android 10+ requires requesting background permission only after foreground location is granted
                    bgPermissionLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                }
            }

            LaunchedEffect(state.session.isAuthenticated) {
                fineGranted = hasFineLocation()
                backgroundGranted = hasBackgroundLocation()
                if (state.session.isAuthenticated && !fineGranted) {
                    val perms = buildList {
                        add(Manifest.permission.ACCESS_FINE_LOCATION)
                        add(Manifest.permission.ACCESS_COARSE_LOCATION)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            add(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }.toTypedArray()
                    fgPermissionLauncher.launch(perms)
                }
            }

            var lastBackPressMs by remember { mutableLongStateOf(0L) }

            BackHandler(enabled = true) {
                if (!state.session.isAuthenticated) {
                    when {
                        state.forgotPassword.isOpen -> vm.closeForgotPassword()
                        state.otpLogin.step == 2 -> vm.backToOtpPhoneStep()
                        state.loginMode == LoginMode.PASSWORD -> vm.setLoginMode(LoginMode.WHATSAPP_OTP)
                        else -> {
                            val now = System.currentTimeMillis()
                            if (now - lastBackPressMs < 2000L) finish()
                            else {
                                lastBackPressMs = now
                                Toast.makeText(this@MainActivity, "Press back again to exit", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                    return@BackHandler
                }
                when {
                    state.pendingStudentMark != null -> vm.dismissStudentMarkConfirmation()
                    state.showEndTripDialog -> vm.dismissEndTripConfirmation()
                    state.showLogoutBlockedDialog -> vm.dismissLogoutBlockedDialog()
                    vm.handleBackPress() -> Unit
                    state.dashboard.bus.tripActive || gps.isTracking -> moveTaskToBack(true)
                    else -> {
                        val now = System.currentTimeMillis()
                        if (now - lastBackPressMs < 2000L) finish()
                        else {
                            lastBackPressMs = now
                            Toast.makeText(this@MainActivity, "Press back again to exit", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }

            EduCoreTheme(flavor = BrandFlavor.DRIVER, darkTheme = state.darkTheme) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    if (!state.session.isAuthenticated) {
                        DriverLoginScreen(
                            uiState = state,
                            vm = vm
                        )
                    } else {
                        DriverRootScreen(
                            fineLocationGranted = fineGranted,
                            backgroundLocationGranted = backgroundGranted,
                            onRequestLocationPermissions = {
                                val perms = buildList {
                                    add(Manifest.permission.ACCESS_FINE_LOCATION)
                                    add(Manifest.permission.ACCESS_COARSE_LOCATION)
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        add(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                }.toTypedArray()
                                if (!hasFineLocation()) {
                                    fgPermissionLauncher.launch(perms)
                                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !hasBackgroundLocation()) {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                        // Android 11+ navigates cleanly to App Location settings ("Allow all the time")
                                        runCatching {
                                            startActivity(
                                                Intent(
                                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                                    Uri.fromParts("package", packageName, null)
                                                )
                                            )
                                        }.onFailure {
                                            bgPermissionLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                                        }
                                    } else {
                                        bgPermissionLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                                    }
                                }
                            },
                            onRefreshLocationStatus = {
                                fineGranted = hasFineLocation()
                                backgroundGranted = hasBackgroundLocation()
                            },
                            vm = vm
                        )
                    }
                }
            }
        }
    }
}
