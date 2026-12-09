package com.ironlock.detox.domain

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.ironlock.detox.admin.DeviceOwnerController
import com.ironlock.detox.data.LockOptions
import com.ironlock.detox.data.LockSnapshot
import com.ironlock.detox.data.LockStateStore
import com.ironlock.detox.receiver.SystemEventReceiver
import com.ironlock.detox.service.LockMonitorService
import com.ironlock.detox.worker.LockCheckWorker
import java.util.concurrent.TimeUnit

data class AppEntry(
    val packageName: String,
    val label: String,
    val isSystemApp: Boolean,
    val isBrowserOrSocialHint: Boolean
)

class LockEngine(private val context: Context) {

    private val store = LockStateStore(context)
    private val deviceOwner = DeviceOwnerController(context)

    fun getSnapshot(): LockSnapshot = store.readSnapshot()

    fun isDeviceOwner(): Boolean = deviceOwner.isDeviceOwner()

    fun isDeviceAdmin(): Boolean = deviceOwner.isDeviceAdmin()

    fun saveDraft(packages: Set<String>, options: LockOptions) {
        store.saveDraftSelection(packages, options)
    }

    fun startLock(packages: Set<String>, durationMs: Long, options: LockOptions): Boolean {
        val current = store.readSnapshot()
        if (current.isLocked) return false
        if (packages.isEmpty() || durationMs < MIN_DURATION_MS) return false

        val cleanPackages = packages.filter { !isProtectedPackage(it) }.toSet()
        if (cleanPackages.isEmpty()) return false

        val fallback = deviceOwner.applyLockPolicies(cleanPackages, options)
        store.beginLock(
            packages = cleanPackages,
            fallbackPackages = fallback,
            durationMs = durationMs,
            options = options
        )

        ensureBackgroundEnforcement(durationMs)
        return true
    }

    /**
     * Advances the monotonic timer, checks for expiration, and self-heals
     * Device Owner restrictions/suspensions while locked.
     */
    @Synchronized
    fun tickAndEnforce(): LockSnapshot {
        val snapshot = store.readSnapshot()
        if (!snapshot.isLocked) return snapshot

        val progress = TimerMath.computeProgress(
            durationMs = snapshot.durationMs,
            accumulatedElapsedMs = snapshot.accumulatedElapsedMs,
            lastElapsedRealtimeMs = snapshot.lastElapsedRealtimeMs,
            lastWallClockMs = snapshot.lastWallClockMs,
            currentElapsedRealtimeMs = SystemClock.elapsedRealtime(),
            currentWallClockMs = System.currentTimeMillis()
        )

        if (progress.isExpired) {
            unlockNowInternal(snapshot)
            return store.readSnapshot()
        }

        store.updateProgress(
            accumulatedElapsedMs = progress.newAccumulatedElapsedMs,
            lastElapsedRealtimeMs = progress.newLastElapsedRealtimeMs,
            lastWallClockMs = progress.newLastWallClockMs
        )

        val fallback = deviceOwner.applyLockPolicies(snapshot.blockedPackages, snapshot.options)
        if (fallback != snapshot.fallbackPackages) {
            store.updateFallbackPackages(fallback)
        }

        scheduleUnlockAlarm(progress.remainingMs)
        return store.readSnapshot()
    }

    fun handleNewPackageInstalled(packageName: String) {
        val snapshot = store.readSnapshot()
        if (!snapshot.isLocked || !snapshot.options.blockNewInstalls) return
        if (isProtectedPackage(packageName)) return

        store.addBlockedPackageDuringLock(packageName)
        val updated = store.readSnapshot()
        val fallback = deviceOwner.suspendPackages(updated.blockedPackages)
        store.updateFallbackPackages(fallback)
    }

    fun releaseDeviceOwnerWhenUnlocked(): Boolean {
        val snapshot = store.readSnapshot()
        if (snapshot.isLocked) return false
        return deviceOwner.clearDeviceOwnerSafely()
    }

    fun ensureServiceRunningIfLocked() {
        val snapshot = tickAndEnforce()
        if (snapshot.isLocked) {
            ensureBackgroundEnforcement(snapshot.remainingMs)
        }
    }

    private fun unlockNowInternal(snapshot: LockSnapshot) {
        store.markUnlocked()
        deviceOwner.releaseLockPolicies(
            packages = snapshot.blockedPackages,
            keepUninstallProtection = snapshot.options.keepUninstallBlockedWhenUnlocked
        )
        cancelBackgroundEnforcement()
    }

    private fun ensureBackgroundEnforcement(remainingMs: Long) {
        val serviceIntent = Intent(context, LockMonitorService::class.java)
        runCatching {
            ContextCompat.startForegroundService(context, serviceIntent)
        }
        schedulePeriodicWorker()
        scheduleUnlockAlarm(remainingMs)
    }

    private fun cancelBackgroundEnforcement() {
        runCatching {
            context.stopService(Intent(context, LockMonitorService::class.java))
        }
        runCatching {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        }
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(buildUnlockPendingIntent())
    }

    private fun schedulePeriodicWorker() {
        val work = PeriodicWorkRequestBuilder<LockCheckWorker>(15, TimeUnit.MINUTES).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            work
        )
    }

    private fun scheduleUnlockAlarm(remainingMs: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val triggerAt = SystemClock.elapsedRealtime() + remainingMs.coerceAtLeast(1_000L)
        val pendingIntent = buildUnlockPendingIntent()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAt, pendingIntent)
        } else {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAt, pendingIntent)
        }
    }

    private fun buildUnlockPendingIntent(): PendingIntent {
        val intent = Intent(context, SystemEventReceiver::class.java).apply {
            action = ACTION_CHECK_TIMER
        }
        return PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun getBlockableApps(): List<AppEntry> {
        val pm = context.packageManager
        val launcherPkg = resolveDefaultLauncherPackage(pm)
        val apps = pm.getInstalledApplications(PackageManager.GET_META_DATA)

        return apps.mapNotNull { info ->
            val pkg = info.packageName
            if (isProtectedPackage(pkg) || pkg == launcherPkg) return@mapNotNull null

            val launchIntent = pm.getLaunchIntentForPackage(pkg)
            val isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            // Include all user-launchable apps (even system browsers/YouTube/Chrome)
            if (launchIntent == null && isSystem) return@mapNotNull null

            val label = pm.getApplicationLabel(info)?.toString()?.trim().orEmpty()
                .ifEmpty { pkg }
            AppEntry(
                packageName = pkg,
                label = label,
                isSystemApp = isSystem,
                isBrowserOrSocialHint = isCommonTriggerApp(pkg)
            )
        }.sortedWith(compareByDescending<AppEntry> { it.isBrowserOrSocialHint }.thenBy { it.label.lowercase() })
    }

    fun isProtectedPackage(packageName: String): Boolean {
        return packageName == context.packageName ||
            packageName == "com.android.settings" ||
            packageName == "com.android.systemui" ||
            packageName == "com.android.phone" ||
            packageName == "com.android.server.telecom" ||
            packageName == "com.android.dialer" ||
            packageName == "com.google.android.dialer" ||
            packageName == "com.samsung.android.dialer" ||
            packageName == "android"
    }

    private fun resolveDefaultLauncherPackage(pm: PackageManager): String? {
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return pm.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName
    }

    private fun isCommonTriggerApp(pkg: String): Boolean {
        val lower = pkg.lowercase()
        val keywords = listOf(
            "chrome", "browser", "firefox", "opera", "brave", "duckduckgo", "ucmobile", "edge",
            "reddit", "twitter", "x.", "instagram", "tiktok", "musically", "telegram", "discord",
            "snapchat", "facebook", "threads", "tumblr", "pinterest", "youtube", "vending"
        )
        return keywords.any { lower.contains(it) }
    }

    companion object {
        const val MIN_DURATION_MS = 60_000L
        const val ACTION_CHECK_TIMER = "com.ironlock.detox.ACTION_CHECK_TIMER"
        private const val WORK_NAME = "ironlock_periodic_check"
        private const val ALARM_REQUEST_CODE = 4091
    }
}
