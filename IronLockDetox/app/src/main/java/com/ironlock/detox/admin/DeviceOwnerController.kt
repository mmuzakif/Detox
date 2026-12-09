package com.ironlock.detox.admin

import android.app.admin.DevicePolicyManager
import android.content.Context
import android.os.UserManager
import com.ironlock.detox.data.LockOptions

/**
 * Interfaces with Android DevicePolicyManager to enforce unbreakable Device Owner policies:
 * - OS-level package suspension (setPackagesSuspended)
 * - Uninstall lock (setUninstallBlocked)
 * - Date/time tampering block (DISALLOW_CONFIG_DATE_TIME)
 * - Safe mode block (DISALLOW_SAFE_BOOT)
 * - Additional user/guest profile block (DISALLOW_ADD_USER)
 * - Unknown-source APK & new app install blocks
 */
class DeviceOwnerController(private val context: Context) {

    private val dpm: DevicePolicyManager =
        context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager

    private val admin = IronLockDeviceAdminReceiver.getComponentName(context)

    fun isDeviceOwner(): Boolean = dpm.isDeviceOwnerApp(context.packageName)

    fun isDeviceAdmin(): Boolean = dpm.isAdminActive(admin)

    /**
     * Applies full Device Owner restrictions and suspends all target packages.
     * Returns the set of packages that Android refused to suspend (handled by Accessibility fallback).
     */
    fun applyLockPolicies(packages: Set<String>, options: LockOptions): Set<String> {
        if (!isDeviceOwner()) return packages

        runCatching { dpm.setUninstallBlocked(admin, context.packageName, true) }
        runCatching { dpm.addUserRestriction(admin, UserManager.DISALLOW_CONFIG_DATE_TIME) }
        runCatching { dpm.addUserRestriction(admin, UserManager.DISALLOW_ADD_USER) }
        runCatching { dpm.addUserRestriction(admin, UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES) }

        if (options.blockSafeMode) {
            runCatching { dpm.addUserRestriction(admin, UserManager.DISALLOW_SAFE_BOOT) }
        } else {
            runCatching { dpm.clearUserRestriction(admin, UserManager.DISALLOW_SAFE_BOOT) }
        }

        if (options.blockNewInstalls) {
            runCatching { dpm.addUserRestriction(admin, UserManager.DISALLOW_INSTALL_APPS) }
        } else {
            runCatching { dpm.clearUserRestriction(admin, UserManager.DISALLOW_INSTALL_APPS) }
        }

        return suspendPackages(packages)
    }

    fun suspendPackages(packages: Set<String>): Set<String> {
        if (!isDeviceOwner() || packages.isEmpty()) return packages

        val sanitized = packages.filter { it != context.packageName }.toTypedArray()
        if (sanitized.isEmpty()) return emptySet()

        return try {
            val failed = dpm.setPackagesSuspended(admin, sanitized, true)
            failed.toSet()
        } catch (_: Exception) {
            packages
        }
    }

    fun unsuspendPackages(packages: Set<String>) {
        if (!isDeviceOwner() || packages.isEmpty()) return
        val sanitized = packages.filter { it != context.packageName }.toTypedArray()
        if (sanitized.isEmpty()) return

        try {
            dpm.setPackagesSuspended(admin, sanitized, false)
        } catch (_: Exception) {
            // Fall back to per-package unsuspension so one uninstalled package doesn't block others
            sanitized.forEach { pkg ->
                runCatching { dpm.setPackagesSuspended(admin, arrayOf(pkg), false) }
            }
        }
    }

    fun releaseLockPolicies(packages: Set<String>, keepUninstallProtection: Boolean) {
        if (!isDeviceOwner()) return

        unsuspendPackages(packages)
        runCatching { dpm.clearUserRestriction(admin, UserManager.DISALLOW_CONFIG_DATE_TIME) }
        runCatching { dpm.clearUserRestriction(admin, UserManager.DISALLOW_SAFE_BOOT) }
        runCatching { dpm.clearUserRestriction(admin, UserManager.DISALLOW_ADD_USER) }
        runCatching { dpm.clearUserRestriction(admin, UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES) }
        runCatching { dpm.clearUserRestriction(admin, UserManager.DISALLOW_INSTALL_APPS) }
        runCatching { dpm.setUninstallBlocked(admin, context.packageName, keepUninstallProtection) }
    }

    fun setUninstallProtection(enabled: Boolean) {
        if (!isDeviceOwner()) return
        runCatching { dpm.setUninstallBlocked(admin, context.packageName, enabled) }
    }

    @Suppress("DEPRECATION")
    fun clearDeviceOwnerSafely(): Boolean {
        if (!isDeviceOwner()) return false
        return try {
            dpm.setUninstallBlocked(admin, context.packageName, false)
            dpm.clearDeviceOwnerApp(context.packageName)
            true
        } catch (_: Exception) {
            false
        }
    }
}
