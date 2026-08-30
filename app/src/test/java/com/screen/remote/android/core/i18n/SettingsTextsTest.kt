package com.screen.remote.android.core.i18n

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsTextsTest {
    @Test
    fun `battery optimization text pairs match expected content`() {
        assertEquals("已通过 ADB/Root 恢复电池优化", SettingsTexts.LOCAL_ADB_BATTERY_REVOKED_SUCCESS.chinese)
        assertEquals("Battery optimization restored via ADB/Root", SettingsTexts.LOCAL_ADB_BATTERY_REVOKED_SUCCESS.english)

        assertEquals("未检测到 ADB/Root 权限，正在为您打开系统电池设置...", SettingsTexts.LOCAL_ADB_BATTERY_RESTORE_PROMPT.chinese)
        assertEquals("No ADB/Root permission; opening system battery settings...", SettingsTexts.LOCAL_ADB_BATTERY_RESTORE_PROMPT.english)

        assertEquals(
            "加入白名单以防系统杀死后台常驻。若厂商系统显示‘智能控制’，建议点击「配置」设为「允许高耗电」",
            SettingsTexts.LOCAL_ADB_BATTERY_OPTIMIZATION_HELP.chinese,
        )
        assertEquals(
            "Whitelist app to prevent background kill. If system displays 'Smart Control', tap 'Config' to set 'Allow High Power Usage'",
            SettingsTexts.LOCAL_ADB_BATTERY_OPTIMIZATION_HELP.english,
        )
    }

    @Test
    fun `all settings text pairs are non blank and have consistent formats`() {
        val pairs =
            SettingsTexts::class.java.declaredMethods
                .filter { it.parameterCount == 0 && it.returnType == TextPair::class.java }
                .map { it.invoke(SettingsTexts) as TextPair }

        assertTrue("SettingsTexts should declare text pairs", pairs.isNotEmpty())
        for (pair in pairs) {
            assertTrue("Chinese text must not be blank", pair.chinese.isNotBlank())
            assertTrue("English text must not be blank", pair.english.isNotBlank())
        }
    }
}
