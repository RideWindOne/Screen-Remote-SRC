package com.screen.remote.android.feature.session.ui.component

import org.junit.Assert.assertEquals
import org.junit.Test

class RemoteAppSelectionTest {
    @Test
    fun `parseRemoteLaunchableApps pairs labels and sorts by display name then package`() {
        val output = """
            priority=0 preferredOrder=0 match=0x108000 specificIndex=-1 isDefault=true
            com.tencent.mm/.ui.LauncherUI
            com.android.settings/.Settings
            bin.mt.plus/.Main
            com.tencent.mm/.plugin.webview.ui.tools.WebViewUI
        """.trimIndent()

        val result = parseRemoteLaunchableApps(
            output = output,
            labelsByPackage = mapOf(
                "com.tencent.mm" to "微信",
                "com.android.settings" to "Settings",
                "bin.mt.plus" to "bin.mt.plus",
            ),
        )

        assertEquals(
            listOf(
                RemoteLaunchableApp(packageName = "bin.mt.plus", appName = ""),
                RemoteLaunchableApp(packageName = "com.android.settings", appName = "Settings"),
                RemoteLaunchableApp(packageName = "com.tencent.mm", appName = "微信"),
            ),
            result,
        )
    }

    @Test
    fun `filterRemoteLaunchableApps matches both app name and package name case-insensitively`() {
        val apps = listOf(
            RemoteLaunchableApp(packageName = "com.tencent.mm", appName = "WeChat"),
            RemoteLaunchableApp(packageName = "com.android.settings", appName = "设置"),
            RemoteLaunchableApp(packageName = "bin.mt.plus", appName = ""),
        )

        assertEquals(listOf(apps[0]), filterRemoteLaunchableApps(apps, "wechat"))
        assertEquals(listOf(apps[0]), filterRemoteLaunchableApps(apps, "TENCENT.MM"))
        assertEquals(listOf(apps[1]), filterRemoteLaunchableApps(apps, "设置"))
        assertEquals(listOf(apps[2]), filterRemoteLaunchableApps(apps, "mt.plus"))
        assertEquals(apps, filterRemoteLaunchableApps(apps, "   "))
    }

    @Test
    fun `formatStartAppDisplayText shows app name with package while preserving raw config`() {
        assertEquals(
            "微信 (com.tencent.mm)",
            formatStartAppDisplayText("com.tencent.mm", "微信"),
        )
        assertEquals(
            "微信 (com.tencent.mm/.MainActivity)",
            formatStartAppDisplayText("com.tencent.mm/.MainActivity", "微信"),
        )
        assertEquals(
            "com.tencent.mm",
            formatStartAppDisplayText("com.tencent.mm", null),
        )
        assertEquals(
            "com.tencent.mm",
            formatStartAppDisplayText("com.tencent.mm", "com.tencent.mm"),
        )
    }

    @Test
    fun `SessionDialogState caches remote app labels and preserves raw packageName in SessionData`() {
        val state = SessionDialogState(sessionData = null)
        state.rememberRemoteAppLabels(mapOf("com.tencent.mm" to "微信"))
        state.updateConfig { copy(startApp = "com.tencent.mm") }

        assertEquals("微信", state.remoteAppLabelFor("com.tencent.mm"))
        assertEquals("微信", state.remoteAppLabelFor("com.tencent.mm/.ui.LauncherUI"))
        assertEquals("com.tencent.mm", state.toSessionData().config.startApp)
    }
}
