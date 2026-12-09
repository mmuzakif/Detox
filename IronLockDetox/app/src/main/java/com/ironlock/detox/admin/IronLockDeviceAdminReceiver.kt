package com.ironlock.detox.admin

import android.app.admin.DeviceAdminReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import com.ironlock.detox.data.LockStateStore

class IronLockDeviceAdminReceiver : DeviceAdminReceiver() {

    override fun onDisableRequested(context: Context, intent: Intent): CharSequence {
        val store = LockStateStore(context)
        return if (store.readSnapshot().isLocked) {
            "IronLock timer is active. Deactivation is blocked until the timer finishes."
        } else {
            "Deactivating IronLock admin."
        }
    }

    override fun onEnabled(context: Context, intent: Intent) {
        super.onEnabled(context, intent)
    }

    companion object {
        fun getComponentName(context: Context): ComponentName {
            return ComponentName(context, IronLockDeviceAdminReceiver::class.java)
        }
    }
}
