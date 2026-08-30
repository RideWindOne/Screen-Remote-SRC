package com.screen.remote.android.infrastructure.accessibility

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.text.TextUtils
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.screen.remote.android.core.common.constants.LogTags
import com.screen.remote.android.core.common.manager.LogManager

class AdbAuthAccessibilityService : AccessibilityService() {

    companion object {
        var isRunning: Boolean = false
            private set

        @Volatile
        var isAutoConfirmEnabled: Boolean = false

        @Volatile
        private var authPermitExpiryTime: Long = 0L

        /**
         * Grant a temporary lease token for automatic dialog confirmation.
         * Only active when our application initiates loopback ADB operations.
         */
        fun grantAuthPermit(durationMs: Long = 15000L) {
            authPermitExpiryTime = System.currentTimeMillis() + durationMs
            LogManager.d(LogTags.ADB_CONNECTION, "AdbAuthAccessibilityService: Permit granted for ${durationMs}ms")
        }

        fun isAuthPermitActive(): Boolean {
            return System.currentTimeMillis() < authPermitExpiryTime
        }

        fun consumeAuthPermit() {
            if (authPermitExpiryTime != 0L) {
                authPermitExpiryTime = 0L
                LogManager.d(LogTags.ADB_CONNECTION, "AdbAuthAccessibilityService: Permit consumed")
            }
        }

        /**
         * Check if this accessibility service is currently enabled in system settings.
         */
        fun isServiceEnabled(context: Context): Boolean {
            val a11yEnabled = try {
                Settings.Secure.getInt(context.contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED, 0) == 1
            } catch (_: Throwable) {
                false
            }
            if (!a11yEnabled) return false

            val expectedComponent = ComponentName(context, AdbAuthAccessibilityService::class.java)
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false

            val colonSplitter = TextUtils.SimpleStringSplitter(':')
            colonSplitter.setString(enabledServices)
            while (colonSplitter.hasNext()) {
                val componentStr = colonSplitter.next()
                val enabledComponent = ComponentName.unflattenFromString(componentStr)
                if (enabledComponent != null &&
                    enabledComponent.packageName == expectedComponent.packageName &&
                    enabledComponent.className == expectedComponent.className
                ) {
                    return true
                }
            }
            return false
        }

        // Whitelist of packages responsible for system dialogs across AOSP and major OEMs
        private val ALLOWED_PACKAGES = setOf(
            "com.android.systemui",
            "com.google.android.systemui",
            "android",
            "com.android.settings",
            // MIUI / HyperOS
            "com.miui.securitycenter",
            "com.miui.securityadd",
            // ColorOS / Realme / OnePlus
            "com.coloros.safecenter",
            "com.oplus.safecenter",
            // OriginOS / Vivo
            "com.iqoo.secure",
            "com.vivo.permissionmanager",
            // EMUI / HarmonyOS / MagicOS
            "com.huawei.systemmanager",
            "com.hihonor.systemmanager",
            // Samsung OneUI
            "com.samsung.android.app.cocktailbarservice"
        )

        private val ADB_DIALOG_KEYWORDS = arrayOf(
            "RSA",
            "指纹",
            "fingerprint",
            "USB 调试",
            "USB debugging",
            "无线调试",
            "Wireless debugging",
            "允许调试",
            "调试授权",
            "计算机的 RSA",
            "Allow USB debugging",
            "Allow wireless debugging",
            "始终允许在此网络上进行调试",
            "Always allow on this network",
            "允许在此网络上"
        )

        private val ALWAYS_ALLOW_KEYWORDS = arrayOf(
            "始终允许在此网络上进行调试",
            "Always allow on this network",
            "在此网络上进行调试",
            "一律允许",
            "始终允许",
            "总是允许",
            "不再询问",
            "Always allow",
            "always allow from this computer"
        )

        private val ALLOW_BUTTON_KEYWORDS = arrayOf(
            "允许",
            "确定",
            "OK",
            "Allow",
            "ALLOW",
            "总是允许",
            "确定授权"
        )

        private const val MAX_TRAVERSE_DEPTH = 8
        private const val ACTION_COOLDOWN_MS = 600L
    }

    private var lastActionTime = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        isRunning = true
        LogManager.i(LogTags.ADB_CONNECTION, "AdbAuthAccessibilityService: Connected")
    }

    override fun onDestroy() {
        super.onDestroy()
        isRunning = false
        LogManager.i(LogTags.ADB_CONNECTION, "AdbAuthAccessibilityService: Destroyed")
    }

    override fun onInterrupt() {
        LogManager.w(LogTags.ADB_CONNECTION, "AdbAuthAccessibilityService: Interrupted")
    }

    @Suppress("DEPRECATION")
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return

        // Gate 1: User explicitly enabled in Settings
        if (!isAutoConfirmEnabled) return

        // Gate 2: Active permit window from our app's loopback connection
        if (!isAuthPermitActive()) return

        // Throttle cooldown
        val now = System.currentTimeMillis()
        if (now - lastActionTime < ACTION_COOLDOWN_MS) return

        // Gate 3: Source package whitelist verification
        val pkg = event.packageName?.toString() ?: ""
        if (!ALLOWED_PACKAGES.contains(pkg)) return

        val rootNode = rootInActiveWindow ?: return
        try {
            if (!isAdbAuthDialog(rootNode, 0)) return

            val checkedAlways = findAndCheckAlwaysAllow(rootNode, 0)
            val clickedButton = findAndClickAllowButton(rootNode, 0)
            if (checkedAlways || clickedButton) {
                lastActionTime = System.currentTimeMillis()
                LogManager.i(
                    LogTags.ADB_CONNECTION,
                    "AdbAuthAccessibilityService: Handled auth dialog (checked=$checkedAlways, clicked=$clickedButton)"
                )
            }
            if (clickedButton) {
                consumeAuthPermit()
            }
        } finally {
            rootNode.recycle()
        }
    }

    @Suppress("DEPRECATION")
    private fun isAdbAuthDialog(node: AccessibilityNodeInfo, depth: Int): Boolean {
        if (depth > MAX_TRAVERSE_DEPTH) return false
        val text = (node.text ?: node.contentDescription)?.toString() ?: ""
        if (text.isNotBlank()) {
            for (keyword in ADB_DIALOG_KEYWORDS) {
                if (text.contains(keyword, ignoreCase = true)) {
                    return true
                }
            }
        }

        val childCount = node.childCount
        for (i in 0 until childCount) {
            val child = node.getChild(i) ?: continue
            val found = isAdbAuthDialog(child, depth + 1)
            child.recycle()
            if (found) return true
        }
        return false
    }

    @Suppress("DEPRECATION")
    private fun findAndCheckAlwaysAllow(node: AccessibilityNodeInfo, depth: Int): Boolean {
        if (depth > MAX_TRAVERSE_DEPTH) return false
        val text = (node.text ?: node.contentDescription)?.toString() ?: ""
        if (node.isCheckable) {
            var isTargetCheckbox = false
            for (keyword in ALWAYS_ALLOW_KEYWORDS) {
                if (text.contains(keyword, ignoreCase = true)) {
                    isTargetCheckbox = true
                    break
                }
            }
            if (!isTargetCheckbox) {
                val resId = node.viewIdResourceName ?: ""
                if (resId.contains("always", ignoreCase = true)) {
                    isTargetCheckbox = true
                } else {
                    for (i in 0 until node.childCount) {
                        val child = node.getChild(i) ?: continue
                        val childText = (child.text ?: child.contentDescription)?.toString() ?: ""
                        child.recycle()
                        for (keyword in ALWAYS_ALLOW_KEYWORDS) {
                            if (childText.contains(keyword, ignoreCase = true)) {
                                isTargetCheckbox = true
                                break
                            }
                        }
                        if (isTargetCheckbox) break
                    }
                }
            }

            if (isTargetCheckbox) {
                if (!node.isChecked) {
                    node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                    LogManager.d(LogTags.ADB_CONNECTION, "AdbAuthAccessibilityService: Checked 'Always allow' checkbox")
                }
                return true
            }
        }

        val childCount = node.childCount
        for (i in 0 until childCount) {
            val child = node.getChild(i) ?: continue
            val handled = findAndCheckAlwaysAllow(child, depth + 1)
            child.recycle()
            if (handled) return true
        }
        return false
    }

    @Suppress("DEPRECATION")
    private fun findAndClickAllowButton(node: AccessibilityNodeInfo, depth: Int): Boolean {
        if (depth > MAX_TRAVERSE_DEPTH) return false
        val text = (node.text ?: node.contentDescription)?.toString()?.trim() ?: ""
        if (node.isClickable && text.isNotBlank()) {
            for (keyword in ALLOW_BUTTON_KEYWORDS) {
                if (text.equals(keyword, ignoreCase = true)) {
                    node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                    LogManager.d(LogTags.ADB_CONNECTION, "AdbAuthAccessibilityService: Clicked allow button ($text)")
                    return true
                }
            }
        }

        val childCount = node.childCount
        for (i in 0 until childCount) {
            val child = node.getChild(i) ?: continue
            val handled = findAndClickAllowButton(child, depth + 1)
            child.recycle()
            if (handled) return true
        }
        return false
    }
}
