package com.screen.remote.android.infrastructure.adb.local

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.service.quicksettings.TileService
import com.screen.remote.android.core.common.LogTags
import com.screen.remote.android.core.common.manager.LogManager

internal object LocalAdbSettingsNavigator {

    private val AUTO_START_INTENTS =
        listOf(
            // Xiaomi / Redmi / POCO
            listOf("xiaomi", "redmi", "blackshark") to
                listOf(
                    "com.miui.securitycenter/com.miui.permcenter.autostart.AutoStartManagementActivity",
                    "com.miui.securitycenter",
                ),
            // Huawei / Honor
            listOf("huawei", "honor") to
                listOf(
                    "com.huawei.systemmanager/.startupmgr.ui.StartupNormalAppListActivity",
                    "com.huawei.systemmanager/.appcontrol.activity.StartupAppControlActivity",
                    "com.huawei.systemmanager/.optimize.process.ProtectActivity",
                    "com.huawei.systemmanager/.optimize.bootstart.BootStartActivity",
                    "com.hihonor.systemmanager/.startupmgr.ui.StartupNormalAppListActivity",
                    "com.hihonor.systemmanager",
                    "com.huawei.systemmanager",
                ),
            // vivo / iQOO
            listOf("vivo", "iqoo") to
                listOf(
                    "com.iqoo.secure/.ui.phoneoptimize.BgStartUpManager",
                    "com.iqoo.secure/.safeguard.PurviewTabActivity",
                    "com.vivo.permissionmanager/.activity.BgStartUpManagerActivity",
                    "com.iqoo.secure",
                    "com.vivo.permissionmanager",
                ),
            // OPPO / Realme / OnePlus
            listOf("oppo", "realme", "oneplus") to
                listOf(
                    "com.coloros.safecenter/.startupapp.StartupAppListActivity",
                    "com.coloros.safecenter/.permission.startup.StartupAppListActivity",
                    "com.oppo.safe/.permission.startup.StartupAppListActivity",
                    "com.oneplus.security/.chainlaunch.view.ChainLaunchAppListActivity",
                    "com.coloros.oppoguardelf/com.coloros.powermanager.fuelgaue.PowerUsageModelActivity",
                    "com.coloros.safecenter/com.coloros.privacypermissionsentry.PermissionTopActivity",
                    "com.coloros.safecenter",
                    "com.oppo.safe",
                    "com.oneplus.security",
                    "com.coloros.oppoguardelf",
                ),
            // Samsung
            listOf("samsung") to
                listOf(
                    "com.samsung.android.sm_cn/com.samsung.android.sm.ui.ram.AutoRunActivity",
                    "com.samsung.android.sm_cn/com.samsung.android.sm.ui.appmanagement.AppManagementActivity",
                    "com.samsung.android.sm_cn/com.samsung.android.sm.ui.cstyleboard.SmartManagerDashBoardActivity",
                    "com.samsung.android.sm_cn/.ui.ram.RamActivity",
                    "com.samsung.android.sm_cn/.app.dashboard.SmartManagerDashBoardActivity",
                    "com.samsung.android.sm/com.samsung.android.sm.ui.ram.AutoRunActivity",
                    "com.samsung.android.sm/com.samsung.android.sm.ui.appmanagement.AppManagementActivity",
                    "com.samsung.android.sm/com.samsung.android.sm.ui.cstyleboard.SmartManagerDashBoardActivity",
                    "com.samsung.android.sm/.ui.ram.RamActivity",
                    "com.samsung.android.sm/.app.dashboard.SmartManagerDashBoardActivity",
                    "com.samsung.android.lool/com.samsung.android.sm.ui.battery.BatteryActivity",
                    "com.samsung.android.sm_cn",
                    "com.samsung.android.sm",
                ),
            // Meizu
            listOf("meizu") to
                listOf(
                    "com.meizu.safe/.permission.SmartBGActivity",
                    "com.meizu.safe/.permission.PermissionMainActivity",
                    "com.meizu.safe",
                ),
        )

    private val BATTERY_OPTIMIZATION_INTENTS =
        listOf(
            // vivo / iQOO
            listOf("vivo", "iqoo") to
                listOf(
                    "com.iqoo.powersaving/.BackgroundHighUsageActivity",
                    "com.iqoo.powersaving/.PowerUsageModelActivity",
                    "com.vivo.abe/.feature.mone.activity.BatterySavingStrategyActivity",
                    "com.iqoo.powersaving",
                ),
            // Xiaomi / MIUI / HyperOS
            listOf("xiaomi", "redmi", "blackshark") to
                listOf(
                    "com.miui.powerkeeper/.ui.HiddenAppsConfigActivity",
                    "com.miui.powerkeeper",
                ),
            // Huawei / Honor
            listOf("huawei", "honor") to
                listOf(
                    "com.huawei.systemmanager/.power.ui.HwPowerManagerActivity",
                    "com.huawei.systemmanager",
                ),
            // OPPO / Realme / OnePlus
            listOf("oppo", "realme", "oneplus") to
                listOf(
                    "com.coloros.oppoguardelf/com.coloros.powermanager.fuelgaue.PowerUsageModelActivity",
                    "com.coloros.oppoguardelf",
                ),
        )

    fun isIgnoringBatteryOptimizations(context: Context): Boolean =
        runCatching {
            val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            powerManager?.isIgnoringBatteryOptimizations(context.packageName) ?: false
        }.getOrDefault(false)

    fun requestIgnoreBatteryOptimizations(context: Context) {
        runCatching {
            val intent =
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.parse("package:${context.packageName}")
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
            context.startActivity(intent)
            LogManager.i(LogTags.SETTINGS_VM, "Requested ignore battery optimizations for ${context.packageName}")
        }.recoverCatching {
            val fallbackIntent =
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
            context.startActivity(fallbackIntent)
            LogManager.i(LogTags.SETTINGS_VM, "Fallback to ignore battery optimization settings page")
        }.onFailure { e ->
            LogManager.e(LogTags.SETTINGS_VM, "Failed to request ignore battery optimizations: ${e.message}", e)
        }
    }

    fun openBatteryOptimizationSettings(context: Context) {
        val manufacturer = Build.MANUFACTURER.orEmpty().lowercase()
        LogManager.i(LogTags.SETTINGS_VM, "Opening battery optimization settings for manufacturer: $manufacturer")

        val targetList =
            BATTERY_OPTIMIZATION_INTENTS.firstOrNull { (brands, _) ->
                brands.any { manufacturer.contains(it) }
            }?.second.orEmpty()

        for (target in targetList) {
            val launched =
                runCatching {
                    val intent =
                        if (target.contains("/")) {
                            val comp = ComponentName.unflattenFromString(target) ?: return@runCatching false
                            Intent().apply {
                                component = comp
                                putExtra("package_name", context.packageName)
                                putExtra("package", context.packageName)
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                            }
                        } else {
                            context.packageManager.getLaunchIntentForPackage(target)?.apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                            }
                        }
                    if (intent != null) {
                        context.startActivity(intent)
                        true
                    } else {
                        false
                    }
                }.getOrDefault(false)

            if (launched) {
                LogManager.i(LogTags.SETTINGS_VM, "Successfully launched OEM battery optimization settings: $target")
                return
            }
        }

        // 兜底方案 1：系统标准忽略电池优化白名单页面
        val standardLaunched =
            runCatching {
                val intent =
                    Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                context.startActivity(intent)
                true
            }.getOrDefault(false)

        if (standardLaunched) {
            LogManager.i(LogTags.SETTINGS_VM, "Successfully launched standard battery optimization settings")
            return
        }

        // 兜底方案 2：跳转至应用详情设置
        runCatching {
            val fallbackIntent =
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.parse("package:${context.packageName}")
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
            context.startActivity(fallbackIntent)
            LogManager.i(LogTags.SETTINGS_VM, "Successfully launched application details settings as fallback")
        }.onFailure { e ->
            LogManager.e(LogTags.SETTINGS_VM, "Failed to open any battery optimization settings: ${e.message}", e)
        }
    }

    fun openWirelessDebuggingSettings(context: Context) {
        runCatching {
            val directIntent =
                Intent(TileService.ACTION_QS_TILE_PREFERENCES).apply {
                    putExtra(
                        Intent.EXTRA_COMPONENT_NAME,
                        ComponentName(
                            "com.android.settings",
                            "com.android.settings.development.qstile.DevelopmentTiles\$WirelessDebugging",
                        ),
                    )
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
            context.startActivity(directIntent)
            LogManager.i(LogTags.SETTINGS_VM, "Opened wireless debugging settings via QS tile component")
        }.recoverCatching { directError ->
            LogManager.w(
                LogTags.SETTINGS_VM,
                "Failed to open wireless debugging direct page, fallback to dev settings: ${directError.message}",
            )
            val fallbackIntent =
                Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
            context.startActivity(fallbackIntent)
            LogManager.i(LogTags.SETTINGS_VM, "Opened development settings fallback")
        }.onFailure { e ->
            LogManager.e(LogTags.SETTINGS_VM, "Failed to open wireless debugging or development settings: ${e.message}", e)
        }
    }

    fun openAccessibilitySettings(context: Context) {
        runCatching {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
            LogManager.i(LogTags.SETTINGS_VM, "Opened accessibility settings")
        }.onFailure { e ->
            LogManager.e(LogTags.SETTINGS_VM, "Failed to open accessibility settings: ${e.message}", e)
        }
    }

    fun openDevelopmentSettings(context: Context) {
        runCatching {
            val intent =
                Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
            context.startActivity(intent)
            LogManager.i(LogTags.SETTINGS_VM, "Opened development settings")
        }.onFailure { e ->
            LogManager.e(LogTags.SETTINGS_VM, "Failed to open development settings: ${e.message}", e)
        }
    }

    fun openSystemAutoStartSettings(context: Context) {
        val manufacturer = Build.MANUFACTURER.orEmpty().lowercase()
        LogManager.i(LogTags.SETTINGS_VM, "Opening system autostart settings for manufacturer: $manufacturer")

        val targetList =
            AUTO_START_INTENTS.firstOrNull { (brands, _) ->
                brands.any { manufacturer.contains(it) }
            }?.second.orEmpty()

        for (target in targetList) {
            val launched =
                runCatching {
                    val intent =
                        if (target.contains("/")) {
                            val comp = ComponentName.unflattenFromString(target) ?: return@runCatching false
                            Intent().apply {
                                component = comp
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                            }
                        } else {
                            context.packageManager.getLaunchIntentForPackage(target)?.apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                            }
                        }
                    if (intent != null) {
                        context.startActivity(intent)
                        true
                    } else {
                        false
                    }
                }.getOrDefault(false)

            if (launched) {
                LogManager.i(LogTags.SETTINGS_VM, "Successfully launched system autostart with: $target")
                return
            }
        }

        // 兜底方案：跳转至应用详情设置
        runCatching {
            val intent =
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
            context.startActivity(intent)
            LogManager.i(LogTags.SETTINGS_VM, "Fallback to application details settings for autostart")
        }.recoverCatching {
            val intent =
                Intent(Settings.ACTION_SETTINGS).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
            context.startActivity(intent)
            LogManager.i(LogTags.SETTINGS_VM, "Fallback to general settings for autostart")
        }.onFailure { e ->
            LogManager.e(LogTags.SETTINGS_VM, "Failed to open any autostart or settings page: ${e.message}", e)
        }
    }
}
