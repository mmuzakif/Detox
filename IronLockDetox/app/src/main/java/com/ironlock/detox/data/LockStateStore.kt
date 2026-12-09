package com.ironlock.detox.data

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock

data class LockOptions(
    val blockSafeMode: Boolean = true,
    val blockNewInstalls: Boolean = true,
    val blockSettingsTampering: Boolean = true,
    val keepUninstallBlockedWhenUnlocked: Boolean = false
)

data class LockSnapshot(
    val isLocked: Boolean,
    val durationMs: Long,
    val accumulatedElapsedMs: Long,
    val lastElapsedRealtimeMs: Long,
    val lastWallClockMs: Long,
    val remainingMs: Long,
    val blockedPackages: Set<String>,
    val fallbackPackages: Set<String>,
    val options: LockOptions
)

/**
 * Stores lock state in device-protected storage so it is immediately readable
 * during Direct Boot (LOCKED_BOOT_COMPLETED) before the user unlocks the screen.
 */
class LockStateStore(context: Context) {

    private val prefs: SharedPreferences =
        context.createDeviceProtectedStorageContext()
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun readSnapshot(): LockSnapshot {
        val isLocked = prefs.getBoolean(KEY_IS_LOCKED, false)
        val durationMs = prefs.getLong(KEY_DURATION_MS, 0L)
        val accumulated = prefs.getLong(KEY_ACCUMULATED_MS, 0L)
        val remaining = if (isLocked) (durationMs - accumulated).coerceAtLeast(0L) else 0L

        return LockSnapshot(
            isLocked = isLocked,
            durationMs = durationMs,
            accumulatedElapsedMs = accumulated,
            lastElapsedRealtimeMs = prefs.getLong(KEY_LAST_ELAPSED_REALTIME_MS, 0L),
            lastWallClockMs = prefs.getLong(KEY_LAST_WALL_CLOCK_MS, 0L),
            remainingMs = remaining,
            blockedPackages = prefs.getStringSet(KEY_BLOCKED_PACKAGES, emptySet())?.toSet() ?: emptySet(),
            fallbackPackages = prefs.getStringSet(KEY_FALLBACK_PACKAGES, emptySet())?.toSet() ?: emptySet(),
            options = LockOptions(
                blockSafeMode = prefs.getBoolean(KEY_OPT_SAFE_MODE, true),
                blockNewInstalls = prefs.getBoolean(KEY_OPT_NEW_INSTALLS, true),
                blockSettingsTampering = prefs.getBoolean(KEY_OPT_SETTINGS_GUARD, true),
                keepUninstallBlockedWhenUnlocked = prefs.getBoolean(KEY_OPT_KEEP_UNINSTALL_BLOCK, false)
            )
        )
    }

    @Synchronized
    fun saveDraftSelection(packages: Set<String>, options: LockOptions) {
        if (prefs.getBoolean(KEY_IS_LOCKED, false)) return
        prefs.edit()
            .putStringSet(KEY_BLOCKED_PACKAGES, packages.toSet())
            .putBoolean(KEY_OPT_SAFE_MODE, options.blockSafeMode)
            .putBoolean(KEY_OPT_NEW_INSTALLS, options.blockNewInstalls)
            .putBoolean(KEY_OPT_SETTINGS_GUARD, options.blockSettingsTampering)
            .putBoolean(KEY_OPT_KEEP_UNINSTALL_BLOCK, options.keepUninstallBlockedWhenUnlocked)
            .commit()
    }

    @Synchronized
    fun beginLock(
        packages: Set<String>,
        fallbackPackages: Set<String>,
        durationMs: Long,
        options: LockOptions
    ) {
        val nowElapsed = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()
        prefs.edit()
            .putBoolean(KEY_IS_LOCKED, true)
            .putLong(KEY_DURATION_MS, durationMs)
            .putLong(KEY_ACCUMULATED_MS, 0L)
            .putLong(KEY_LAST_ELAPSED_REALTIME_MS, nowElapsed)
            .putLong(KEY_LAST_WALL_CLOCK_MS, nowWall)
            .putStringSet(KEY_BLOCKED_PACKAGES, packages.toSet())
            .putStringSet(KEY_FALLBACK_PACKAGES, fallbackPackages.toSet())
            .putBoolean(KEY_OPT_SAFE_MODE, options.blockSafeMode)
            .putBoolean(KEY_OPT_NEW_INSTALLS, options.blockNewInstalls)
            .putBoolean(KEY_OPT_SETTINGS_GUARD, options.blockSettingsTampering)
            .putBoolean(KEY_OPT_KEEP_UNINSTALL_BLOCK, options.keepUninstallBlockedWhenUnlocked)
            .commit()
    }

    @Synchronized
    fun updateProgress(
        accumulatedElapsedMs: Long,
        lastElapsedRealtimeMs: Long,
        lastWallClockMs: Long
    ) {
        prefs.edit()
            .putLong(KEY_ACCUMULATED_MS, accumulatedElapsedMs)
            .putLong(KEY_LAST_ELAPSED_REALTIME_MS, lastElapsedRealtimeMs)
            .putLong(KEY_LAST_WALL_CLOCK_MS, lastWallClockMs)
            .commit()
    }

    @Synchronized
    fun updateFallbackPackages(fallbackPackages: Set<String>) {
        prefs.edit()
            .putStringSet(KEY_FALLBACK_PACKAGES, fallbackPackages.toSet())
            .commit()
    }

    @Synchronized
    fun addBlockedPackageDuringLock(packageName: String) {
        if (!prefs.getBoolean(KEY_IS_LOCKED, false)) return
        val current = prefs.getStringSet(KEY_BLOCKED_PACKAGES, emptySet())?.toMutableSet() ?: mutableSetOf()
        current.add(packageName)
        prefs.edit().putStringSet(KEY_BLOCKED_PACKAGES, current).commit()
    }

    @Synchronized
    fun markUnlocked() {
        prefs.edit()
            .putBoolean(KEY_IS_LOCKED, false)
            .putLong(KEY_DURATION_MS, 0L)
            .putLong(KEY_ACCUMULATED_MS, 0L)
            .putStringSet(KEY_FALLBACK_PACKAGES, emptySet())
            .commit()
    }

    companion object {
        private const val PREFS_NAME = "ironlock_state"
        private const val KEY_IS_LOCKED = "is_locked"
        private const val KEY_DURATION_MS = "duration_ms"
        private const val KEY_ACCUMULATED_MS = "accumulated_ms"
        private const val KEY_LAST_ELAPSED_REALTIME_MS = "last_elapsed_realtime_ms"
        private const val KEY_LAST_WALL_CLOCK_MS = "last_wall_clock_ms"
        private const val KEY_BLOCKED_PACKAGES = "blocked_packages"
        private const val KEY_FALLBACK_PACKAGES = "fallback_packages"
        private const val KEY_OPT_SAFE_MODE = "opt_safe_mode"
        private const val KEY_OPT_NEW_INSTALLS = "opt_new_installs"
        private const val KEY_OPT_SETTINGS_GUARD = "opt_settings_guard"
        private const val KEY_OPT_KEEP_UNINSTALL_BLOCK = "opt_keep_uninstall_block"
    }
}
