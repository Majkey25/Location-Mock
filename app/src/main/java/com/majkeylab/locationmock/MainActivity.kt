package com.majkeylab.locationmock

import android.Manifest
import android.app.AppOpsManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val preferences = remember {
                getSharedPreferences(MockLocationService.PREFERENCES, MODE_PRIVATE)
            }
            val addressSearchRepository = remember { AddressSearchRepository(this) }
            var phase by remember { mutableStateOf(MockLocationService.phase) }
            var serviceError by remember { mutableStateOf(preferences.getString(MockLocationService.KEY_ERROR, null)) }
            var actionError by remember { mutableStateOf<Int?>(null) }
            var setup by remember { mutableStateOf(readSetup()) }
            var pendingLatitude by rememberSaveable { mutableStateOf<Double?>(null) }
            var pendingLongitude by rememberSaveable { mutableStateOf<Double?>(null) }

            fun start(coordinates: Coordinates) {
                actionError = null
                serviceError = null
                MockLocationService.start(this, coordinates)
                phase = MockLocationService.phase
            }

            val permissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestMultiplePermissions(),
            ) { grants ->
                val locationGranted = grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
                    hasLocationPermission()
                setup = setup.copy(locationGranted = locationGranted)
                if (locationGranted) {
                    val latitude = pendingLatitude
                    val longitude = pendingLongitude
                    if (latitude != null && longitude != null) {
                        start(Coordinates.of(latitude, longitude))
                    }
                } else {
                    actionError = R.string.error_location_permission
                }
                pendingLatitude = null
                pendingLongitude = null
            }

            DisposableEffect(lifecycle) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        setup = readSetup()
                        actionError = setup.unresolvedError(actionError)
                    }
                }
                lifecycle.addObserver(observer)
                onDispose { lifecycle.removeObserver(observer) }
            }

            LaunchedEffect(preferences) {
                lifecycle.refreshWhileVisible {
                    phase = MockLocationService.phase
                    serviceError = preferences.getString(MockLocationService.KEY_ERROR, null)
                }
            }

            LocationMockTheme {
                LocationMockScreen(
                    initialLatitude = preferences.getString(MockLocationService.KEY_LATITUDE, "50.0755")
                        ?: "50.0755",
                    initialLongitude = preferences.getString(MockLocationService.KEY_LONGITUDE, "14.4378")
                        ?: "14.4378",
                    active = phase == MockPhase.ACTIVE,
                    starting = phase == MockPhase.STARTING,
                    stopping = phase == MockPhase.STOPPING,
                    setup = setup,
                    serviceError = actionError?.let(::getString) ?: serviceError,
                    onStart = { coordinates ->
                        if (!setup.mockAppAllowed) {
                            actionError = R.string.error_select_mock_app
                            openDeveloperOptions()
                        } else {
                            val permissions = buildList {
                                if (!hasLocationPermission()) {
                                    add(Manifest.permission.ACCESS_COARSE_LOCATION)
                                }
                                if (
                                    android.os.Build.VERSION.SDK_INT >= 33 &&
                                    ContextCompat.checkSelfPermission(
                                        this@MainActivity,
                                        Manifest.permission.POST_NOTIFICATIONS,
                                    ) != PackageManager.PERMISSION_GRANTED
                                ) {
                                    add(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }
                            if (permissions.isEmpty()) {
                                start(coordinates)
                            } else {
                                pendingLatitude = coordinates.latitude
                                pendingLongitude = coordinates.longitude
                                permissionLauncher.launch(permissions.toTypedArray())
                            }
                        }
                    },
                    onStop = {
                        MockLocationService.stop(this)
                        phase = MockLocationService.phase
                    },
                    onAddressSearch = addressSearchRepository::search,
                    onOpenDeveloperOptions = ::openDeveloperOptions,
                )
            }
        }
    }

    private fun readSetup() = LocationSetup(isMockLocationApp(), hasLocationPermission())

    private fun hasLocationPermission(): Boolean = ContextCompat.checkSelfPermission(
        this,
        Manifest.permission.ACCESS_COARSE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED

    private fun isMockLocationApp(): Boolean = runCatching {
        getSystemService(AppOpsManager::class.java).checkOpNoThrow(
            AppOpsManager.OPSTR_MOCK_LOCATION,
            Process.myUid(),
            packageName,
        ) == AppOpsManager.MODE_ALLOWED
    }.getOrDefault(false)

    private fun openDeveloperOptions() {
        val intent = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }
}
