package com.ironlock.detox.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ironlock.detox.domain.LockEngine

class PackageMonitorReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_PACKAGE_ADDED) return
        if (intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)) return

        val pkg = intent.data?.schemeSpecificPart ?: return
        LockEngine(context.applicationContext).handleNewPackageInstalled(pkg)
    }
}
