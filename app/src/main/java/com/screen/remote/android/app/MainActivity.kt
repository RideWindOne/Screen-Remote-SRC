package com.screen.remote.android.app

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.core.net.toUri
import androidx.lifecycle.ViewModelProvider
import com.screen.remote.android.app.deeplink.ScreenRemoteDeepLink
import com.screen.remote.android.app.deeplink.parseScreenRemoteDeepLink
import com.screen.remote.android.core.common.manager.LanguageManager
import com.screen.remote.android.core.common.manager.LogManager
import com.screen.remote.android.core.common.util.ApiCompatHelper
import com.screen.remote.android.core.common.util.compat.canDrawOverlaysCompat
import com.screen.remote.android.core.data.datastore.PreferencesManager
import com.screen.remote.android.core.designsystem.theme.ScreenRemoteTheme
import com.screen.remote.android.feature.remote.input.RemoteHardwareKeyEventHandler
import com.screen.remote.android.feature.remote.input.RemoteHardwareKeyEventHost
import com.screen.remote.android.feature.session.ui.MainScreen
import com.screen.remote.android.feature.settings.ui.DebugLogOverlay
import com.screen.remote.android.feature.settings.viewmodel.SettingsViewModel
import com.screen.remote.android.infrastructure.adb.mdns.MdnsSessionDiscoveryManager

class MainActivity : ComponentActivity(), RemoteHardwareKeyEventHost {
    private val overlayPermissionGranted = mutableStateOf(false)
    private val pendingDeepLink = mutableStateOf<ScreenRemoteDeepLink?>(null)
    private var remoteHardwareKeyEventHandler: RemoteHardwareKeyEventHandler? = null

    override fun setRemoteHardwareKeyEventHandler(handler: RemoteHardwareKeyEventHandler?) {
        remoteHardwareKeyEventHandler = handler
    }

    override fun onKeyDown(
        keyCode: Int,
        event: KeyEvent,
    ): Boolean = remoteHardwareKeyEventHandler?.onKeyEvent(event) == true || super.onKeyDown(keyCode, event)

    override fun onKeyUp(
        keyCode: Int,
        event: KeyEvent,
    ): Boolean = remoteHardwareKeyEventHandler?.onKeyEvent(event) == true || super.onKeyUp(keyCode, event)

    override fun onResume() {
        super.onResume()
        overlayPermissionGranted.value = canDrawOverlaysCompat(this)
        MdnsSessionDiscoveryManager.get().onAppForegrounded()
    }

    override fun onPause() {
        MdnsSessionDiscoveryManager.get().onAppBackgrounded()
        super.onPause()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        acceptDeepLink(intent)

        runCatching {
            val startupHooksClass = Class.forName("com.screen.remote.android.debug.DebugUsbAdbCommands")
            val method = startupHooksClass.getMethod("handleActivityLaunch", ComponentActivity::class.java)
            method.invoke(null, this)
        }

        // 普通页面必须避开系统栏；远程画面进入全屏时再临时启用 edge-to-edge。
        ApiCompatHelper.setDecorFitsSystemWindows(window, decorFitsSystemWindows = true)

        setContent {
            // 获取 SettingsViewModel 以读取主题和语言设置
            val preferencesManager = PreferencesManager(this)
            val settingsViewModel = ViewModelProvider(
                this,
                SettingsViewModel.provideFactory(preferencesManager)
            )[SettingsViewModel::class.java]
            val settings by settingsViewModel.settings.collectAsState()
            val runtimeLoggingSuppressed by LogManager.runtimeLoggingSuppressed.collectAsState()
            val canDrawOverlays by overlayPermissionGranted
            val deepLink by pendingDeepLink
            val overlayPermissionLauncher =
                rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
                    overlayPermissionGranted.value = canDrawOverlaysCompat(this)
                }

            LaunchedEffect(settings.allowScreenCapture) {
                if (settings.allowScreenCapture) {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            LaunchedEffect(settings.enableDebugMode) {
                val permissionGranted = canDrawOverlaysCompat(this@MainActivity)
                overlayPermissionGranted.value = permissionGranted
                if (settings.enableDebugMode && !permissionGranted) {
                    overlayPermissionLauncher.launch(
                        Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            "package:$packageName".toUri(),
                        ),
                    )
                }
            }

            // 初始化语言管理器
            LaunchedEffect(settings.language) {
                LanguageManager.setLanguage(settings.language)
            }

            ScreenRemoteTheme(themeMode = settings.themeMode) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        MainScreen(
                            deepLink = deepLink,
                            onDeepLinkConsumed = { pendingDeepLink.value = null },
                        )
                        DebugLogOverlay(
                            enabled = settings.enableDebugMode && canDrawOverlays && !runtimeLoggingSuppressed,
                            themeMode = settings.themeMode,
                        )
                        DebugComposeViewRegistration()
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        acceptDeepLink(intent)
    }

    private fun acceptDeepLink(source: Intent) {
        val data = source.dataString ?: return
        val parsed = parseScreenRemoteDeepLink(data)
        if (parsed == null) {
            LogManager.w("DeepLink", "Unsupported Screen Remote URL: $data")
            return
        }
        pendingDeepLink.value = parsed
        intent = Intent(source).setData(null)
        LogManager.i("DeepLink", "Accepted Screen Remote URL: $data")
    }
}

/**
 * Debug-only hook: registers the current Compose view with the debug semantics
 * exporter (debug source set) so `dump_semantics` can dump the UI tree via
 * logcat. No-op on release builds via reflection failure.
 */
@Composable
private fun DebugComposeViewRegistration() {
    val view = LocalView.current
    DisposableEffect(view) {
        val registered =
            runCatching {
                val exporterClass = Class.forName("com.screen.remote.android.debug.DebugSemanticsExporter")
                val register = exporterClass.getMethod("register", View::class.java)
                register.invoke(null, view)
                true
            }.getOrDefault(false)
        onDispose {
            if (registered) {
                runCatching {
                    val exporterClass = Class.forName("com.screen.remote.android.debug.DebugSemanticsExporter")
                    val unregister = exporterClass.getMethod("unregister", View::class.java)
                    unregister.invoke(null, view)
                }
            }
        }
    }
}
