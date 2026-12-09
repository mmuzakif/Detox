package com.ironlock.detox.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ironlock.detox.domain.LockEngine

class SystemEventReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val engine = LockEngine(context.applicationContext)

        when (action) {
            Intent.ACTION_SHUTDOWN -> {
                engine.tickAndEnforce()
            }
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            LockEngine.ACTION_CHECK_TIMER -> {
                engine.ensureServiceRunningIfLocked()
            }
        }
    }
}
