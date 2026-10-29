package com.screen.remote.android.infrastructure.adb.local

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalAdbBatteryOptimizationTest {
    @Suppress("UNCHECKED_CAST")
    @Test
    fun `battery optimization OEM intents contain expected manufacturer targets`() {
        val companionField = LocalAdbSettingsNavigator::class.java.getDeclaredField("BATTERY_OPTIMIZATION_INTENTS")
        companionField.isAccessible = true
        val intents = companionField.get(null) as List<Pair<List<String>, List<String>>>

        assertNotNull(intents)
        assertFalse(intents.isEmpty())

        // Check vivo / iQOO
        val vivoTargets = intents.firstOrNull { it.first.contains("vivo") }?.second
        assertNotNull("vivo targets should be defined", vivoTargets)
        assertTrue(vivoTargets!!.contains("com.iqoo.powersaving/.BackgroundHighUsageActivity"))
        assertTrue(vivoTargets.contains("com.iqoo.powersaving/.PowerUsageModelActivity"))
        assertTrue(vivoTargets.contains("com.vivo.abe/.feature.mone.activity.BatterySavingStrategyActivity"))

        // Check Xiaomi / MIUI / HyperOS
        val xiaomiTargets = intents.firstOrNull { it.first.contains("xiaomi") }?.second
        assertNotNull("xiaomi targets should be defined", xiaomiTargets)
        assertTrue(xiaomiTargets!!.contains("com.miui.powerkeeper/.ui.HiddenAppsConfigActivity"))

        // Check Huawei / Honor
        val huaweiTargets = intents.firstOrNull { it.first.contains("huawei") }?.second
        assertNotNull("huawei targets should be defined", huaweiTargets)
        assertTrue(huaweiTargets!!.contains("com.huawei.systemmanager/.power.ui.HwPowerManagerActivity"))

        // Check OPPO / OnePlus
        val oppoTargets = intents.firstOrNull { it.first.contains("oppo") }?.second
        assertNotNull("oppo targets should be defined", oppoTargets)
        assertTrue(oppoTargets!!.contains("com.coloros.oppoguardelf/com.coloros.powermanager.fuelgaue.PowerUsageModelActivity"))
    }
}
