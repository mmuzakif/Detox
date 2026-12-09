package com.ironlock.detox

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.ironlock.detox.domain.AppEntry
import com.ironlock.detox.domain.LockEngine
import com.ironlock.detox.ui.IronLockScreen
import com.ironlock.detox.ui.UiHealthState
import com.ironlock.detox.ui.theme.IronLockTheme
import com.ironlock.detox.util.PermissionHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    private lateinit var lockEngine: LockEngine
    private var refreshCounter by mutableStateOf(0)

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        refreshCounter++
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lockEngine = LockEngine(applicationContext)

        setContent {
            IronLockTheme {
                var snapshot by remember { mutableStateOf(lockEngine.tickAndEnforce()) }
                var health by remember { mutableStateOf(readHealth()) }
                var installedApps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }

                LaunchedEffect(refreshCounter) {
                    snapshot = lockEngine.tickAndEnforce()
                    health = readHealth()
                    if (installedApps.isEmpty()) {
                        installedApps = withContext(Dispatchers.IO) {
                            lockEngine.getBlockableApps()
                        }
                    }
                }

                // Live 1-second countdown refresh while locked
                LaunchedEffect(snapshot.isLocked) {
                    while (snapshot.isLocked) {
                        delay(1_000L)
                        snapshot = lockEngine.tickAndEnforce()
                        health = readHealth()
                    }
                }

                IronLockScreen(
                    snapshot = snapshot,
                    health = health,
                    installedApps = installedApps,
                    onSaveDraft = { pkgs, opts ->
                        lockEngine.saveDraft(pkgs, opts)
                    },
                    onStartLock = { pkgs, durationMs, opts ->
                        lockEngine.startLock(pkgs, durationMs, opts)
                        refreshCounter++
                    },
                    onOpenAccessibility = { PermissionHelper.openAccessibilitySettings(this) },
                    onRequestBattery = { PermissionHelper.requestIgnoreBatteryOptimizations(this) },
                    onRequestAdmin = { PermissionHelper.requestDeviceAdminActivation(this) },
                    onRequestNotification = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    onReleaseDeviceOwner = {
                        lockEngine.releaseDeviceOwnerWhenUnlocked()
                        refreshCounter++
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshCounter++
    }

    private fun readHealth(): UiHealthState {
        return UiHealthState(
            isDeviceOwner = lockEngine.isDeviceOwner(),
            isDeviceAdmin = lockEngine.isDeviceAdmin(),
            isAccessibilityEnabled = PermissionHelper.isAccessibilityEnabled(this),
            isBatteryUnrestricted = PermissionHelper.isIgnoringBatteryOptimizations(this),
            needsNotificationPermission = PermissionHelper.needsNotificationPermission(this)
        )
    }
}
