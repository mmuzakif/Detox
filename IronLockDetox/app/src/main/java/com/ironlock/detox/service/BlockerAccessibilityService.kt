package com.ironlock.detox.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.ironlock.detox.MainActivity
import com.ironlock.detox.data.LockStateStore
import com.ironlock.detox.domain.LockEngine

/**
 * Secondary guard that kicks the user back to Home if:
 * 1) A blocked/non-suspended package opens, or
 * 2) The user opens sensitive Settings/Installer pages (Device Admin, Accessibility,
 *    App Info for IronLock, Date & Time, Developer Options) while a lock is active.
 */
class BlockerAccessibilityService : AccessibilityService() {

    private lateinit var store: LockStateStore
    private lateinit var lockEngine: LockEngine
    private var lastTickCheckMs: Long = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        store = LockStateStore(applicationContext)
        lockEngine = LockEngine(applicationContext)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString() ?: return
        if (pkg == applicationContext.packageName) return

        val now = System.currentTimeMillis()
        val snapshot = if (now - lastTickCheckMs > 10_000L) {
            lastTickCheckMs = now
            lockEngine.tickAndEnforce()
        } else {
            store.readSnapshot()
        }

        if (!snapshot.isLocked) return

        if (pkg in snapshot.blockedPackages || pkg in snapshot.fallbackPackages) {
            blockAndRedirectHome()
            return
        }

        if (snapshot.options.blockSettingsTampering && pkg in TAMPER_CHECK_PACKAGES) {
            val root = rootInActiveWindow ?: return
            if (containsTamperKeywords(root, 0)) {
                blockAndRedirectHome()
            }
        }
    }

    private fun blockAndRedirectHome() {
        performGlobalAction(GLOBAL_ACTION_HOME)
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        runCatching { startActivity(intent) }
    }

    private fun containsTamperKeywords(node: AccessibilityNodeInfo?, depth: Int): Boolean {
        if (node == null || depth > 12) return false

        val text = node.text?.toString()?.lowercase().orEmpty()
        val desc = node.contentDescription?.toString()?.lowercase().orEmpty()
        val combined = "$text $desc"

        if (combined.isNotBlank() && TAMPER_KEYWORDS.any { combined.contains(it) }) {
            return true
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i)
            if (containsTamperKeywords(child, depth + 1)) {
                return true
            }
        }
        return false
    }

    override fun onInterrupt() = Unit

    companion object {
        private val TAMPER_CHECK_PACKAGES = setOf(
            "com.android.settings",
            "com.google.android.packageinstaller",
            "com.android.packageinstaller",
            "com.samsung.android.packageinstaller"
        )

        private val TAMPER_KEYWORDS = listOf(
            "ironlock",
            "device admin",
            "device administrator",
            "accessibility",
            "date & time",
            "date and time",
            "set time",
            "developer options",
            "reset options",
            "factory data reset",
            "uninstall",
            "force stop"
        )
    }
}
