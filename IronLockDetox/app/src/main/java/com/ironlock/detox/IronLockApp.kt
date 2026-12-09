package com.ironlock.detox

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.ironlock.detox.domain.LockEngine

class IronLockApp : Application() {

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        runCatching {
            LockEngine(this).ensureServiceRunningIfLocked()
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "IronLock Active Timer",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows remaining lock duration while IronLock is active."
                setShowBadge(false)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
    }

    companion object {
        const val CHANNEL_ID = "ironlock_timer_channel"
    }
}
