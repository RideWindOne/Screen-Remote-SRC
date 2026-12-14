package com.screen.remote.android.feature.remote.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import com.screen.remote.android.core.common.manager.rememberText
import com.screen.remote.android.core.common.util.FilePickerHelper
import com.screen.remote.android.core.i18n.RemoteTexts
import com.screen.remote.android.feature.remote.presentation.ConnectionViewModel
import com.screen.remote.android.feature.remote.presentation.ControlViewModel
import com.screen.remote.android.feature.remote.ui.internal.RemoteLayoutInspectorOverlay
import com.screen.remote.android.feature.remote.widget.connection.ConnectionActionOverlay
import com.screen.remote.android.feature.remote.widget.connection.ConnectionStateOverlay
import com.screen.remote.android.feature.remote.widget.floating.AutoFloatingMenu
import com.screen.remote.android.feature.remote.widget.touch.KeyboardInputHandler
import com.screen.remote.android.feature.remote.widget.video.RemotePerformanceStatsOverlay
import com.screen.remote.android.feature.remote.widget.video.VideoDisplayArea
import com.screen.remote.android.infrastructure.scrcpy.session.model.DecoderResolutionRecoveryRequest
import com.screen.remote.android.infrastructure.scrcpy.session.model.VideoResolutionRecoverySource
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

@Composable
internal fun RemoteDisplayScreenContent(
    sessionId: String,
    routeState: RemoteDisplayScreenRouteState,
    controlViewModel: ControlViewModel,
    connectionViewModel: ConnectionViewModel,
    onClose: () -> Unit,
) {
    val configuration = LocalConfiguration.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val activeSessionData by connectionViewModel.activeSessionData.collectAsState()
    val uploadLauncher =
        FilePickerHelper.rememberImportFileLauncher { uri ->
            uri?.let(routeState.sendSelectedFile)
        }

    LaunchedEffect(routeState.uploadPickerRequestToken) {
        if (routeState.uploadPickerRequestToken > 0) {
            uploadLauncher.launch(arrayOf("*/*"))
        }
    }

    LaunchedEffect(routeState.layoutInspectorState.isOverlayVisible) {
        if (routeState.layoutInspectorState.isOverlayVisible) {
            while (true) {
                delay(1000.milliseconds)
                routeState.refreshLayoutInspectorOverlay()
            }
        }
    }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(Color.Black),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (
                shouldShowFloatingMenu(
                    videoAvailable = routeState.videoStream != null || routeState.compatibilityFrame != null,
                    showFloatingBall = routeState.sessionData?.config?.showFloatingBall,
                )
            ) {
                AutoFloatingMenu(actions = routeState.floatingMenuActions)
            }

            VideoDisplayArea(
                controlViewModel = controlViewModel,
                sessionData = routeState.sessionData,
                videoAspectRatio = routeState.videoAspectRatio,
                videoWidth = routeState.videoWidth,
                videoHeight = routeState.videoHeight,
                compatibilityFrame = routeState.compatibilityFrame,
                configuration = configuration,
                isMirrorMode = routeState.isMirrorMode,
                onSurfaceHolderChanged = routeState.onSurfaceHolderChanged,
                onRenderSurfaceChanged = routeState.onRenderSurfaceChanged,
                videoDecoderManager = routeState.videoDecoderManager,
            ) {
                if (routeState.layoutInspectorState.isOverlayVisible) {
                    RemoteLayoutInspectorOverlay(
                        snapshot = routeState.layoutInspectorState.snapshot,
                        nodes = routeState.layoutInspectorState.nodes,
                        isLoading = routeState.layoutInspectorState.isLoading,
                        onRefresh = routeState.refreshLayoutInspectorOverlay,
                        onClose = routeState.hideLayoutInspectorOverlay,
                    )
                }

                if (
                    routeState.layoutInspectorState.isOverlayVisible &&
                    routeState.layoutInspectorState.isTargetKeyboardVisible
                ) {
                    Surface(
                        modifier =
                            Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 40.dp),
                        color = Color(0xCC1F2937),
                        shape = RoundedCornerShape(12.dp),
                        tonalElevation = 0.dp,
                    ) {
                        Text(
                            text = RemoteTexts.REMOTE_TARGET_KEYBOARD_OPEN.get(),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }

            if (
                routeState.settings.showPerformanceStats &&
                routeState.videoStream != null
            // && routeState.sessionData?.config?.gameMode != true // 游戏模式禁用帧率显示和网络速率
            ) {
                RemotePerformanceStatsOverlay(
                    videoDecoderManager = routeState.videoDecoderManager,
                    isNetworkSession = routeState.sessionData?.isUsbConnection() != true,
                    modifier =
                        Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp),
                )
            }

            ConnectionStateOverlay(
                connectionState =
                    connectionStateForRemoteOverlay(
                        connectionState = routeState.connectionState,
                        compatibilityMode = routeState.sessionData?.config?.compatibilityMode == true,
                        compatibilityFrameAvailable = routeState.compatibilityFrame != null,
                    ),
                sessionName = routeState.sessionData?.name.orEmpty(),
                messageListState = routeState.messageListState,
                onReconnect = connectionViewModel::reconnectActiveSession,
                onClose = onClose,
            )

            if (routeState.showKeyboardInput) {
                KeyboardInputHandler(
                    controlViewModel = controlViewModel,
                    keyboardController = keyboardController,
                    requestToken = routeState.keyboardRequestToken,
                    onDismiss = { routeState.onKeyboardInputVisibleChange(false) },
                )
            }
        }
    }

    routeState.decoderResolutionRecoveryRequest?.let { request ->
        DecoderResolutionRecoveryOverlay(
            request = request,
            onConfirm = connectionViewModel::confirmDecoderResolutionRecovery,
            onDismiss = {
                connectionViewModel.dismissDecoderResolutionRecovery()
                onClose()
            },
        )
    }

    // 密码输入对话框（图案密码/文本密码切换）
    if (routeState.showPatternLockDialog.value) {
        PatternLockInputDialog(
            onDismiss = { routeState.showPatternLockDialog.value = false },
            onPatternComplete = { pattern ->
                routeState.showPatternLockDialog.value = false
                scope.launch {
                    sendPatternToRemote(
                        pattern = pattern,
                        controlViewModel = controlViewModel,
                        screenWidth = routeState.videoWidth,
                        screenHeight = routeState.videoHeight,
                        context = context,
                        pollInterval = activeSessionData?.config?.patternLockPollInterval ?: 200,
                        sessionId = sessionId,
                        useCache = routeState.usePatternLockCache.value,
                    )
                }
            },
            onTextPasswordComplete = { password ->
                routeState.showPatternLockDialog.value = false
                scope.launch {
                    sendTextPasswordToRemote(
                        password = password,
                        controlViewModel = controlViewModel,
                        screenWidth = routeState.videoWidth,
                        screenHeight = routeState.videoHeight,
                        context = context,
                        pollInterval = activeSessionData?.config?.patternLockPollInterval ?: 200,
                    )
                }
            },
            onClearCache = {
                // 清除当前会话的持久化缓存位置
                if (sessionId.isNotBlank()) {
                    PatternLockCacheManager.clear(context, sessionId)
                }
                android.widget.Toast.makeText(context, "当前设备图案密码位置缓存已清除", android.widget.Toast.LENGTH_SHORT).show()
            },
            useCache = routeState.usePatternLockCache.value,
            onUseCacheChange = { routeState.usePatternLockCache.value = it },
        )
    }
}

/**
 * 将图案密码发送到远程设备
 * @param pattern 选中的点索引列表（0-8，按行优先排列）
 * @param controlViewModel ControlViewModel 用于发送触摸事件
 * @param screenWidth 远程设备屏幕宽度
 * @param screenHeight 远程设备屏幕高度
 * @param context Context 用于显示 Toast
 * @param pollInterval 图案密码循环检测间隔（毫秒）
 */
private suspend fun sendPatternToRemote(
    pattern: List<Int>,
    controlViewModel: ControlViewModel,
    screenWidth: Int,
    screenHeight: Int,
    context: android.content.Context,
    pollInterval: Int = 200,
    sessionId: String = "",
    useCache: Boolean = true,
) {
    if (pattern.isEmpty()) return

    try {
        // 获取远程设备的实际屏幕分辨率
        val displayInfo = controlViewModel.getTargetDisplayInfo(refresh = true).getOrNull()
        val actualWidth = displayInfo?.currentWidth ?: screenWidth
        val actualHeight = displayInfo?.currentHeight ?: screenHeight

        // 唤醒屏幕
        android.util.Log.d("PatternLock", "Waking up screen...")
        controlViewModel.sendKeyEvent(224) // KEYCODE_WAKEUP
        kotlinx.coroutines.delay(500)

        // 斜向上滑动（从右下角滑到左上角）
        swipeDiagonalUp(controlViewModel, actualWidth, actualHeight)
        kotlinx.coroutines.delay(500)

        // 循环检测图案锁，直到出现为止（自动滑动或用户手动滑动后自动检测）
        val patternArea = waitForPatternLock(controlViewModel, actualWidth, actualHeight, context, pollInterval, sessionId, useCache)
        if (patternArea == null) {
            // 探测不到就停止，不做几何盲点：盲点很可能落空并累积图案错误次数，导致设备被锁定
            android.util.Log.w("PatternLock", "Pattern lock area not detected, abort sending pattern")
            android.widget.Toast.makeText(
                context,
                "未检测到图案密码框，已停止发送。请手动点亮屏幕并滑到解锁界面后重试",
                android.widget.Toast.LENGTH_LONG,
            ).show()
            return
        }
        val patternAreaLeft = patternArea.left
        val patternAreaTop = patternArea.top
        val patternAreaWidth = patternArea.width
        val patternAreaHeight = patternArea.height

        android.util.Log.d("PatternLock", "actualWidth=$actualWidth, actualHeight=$actualHeight")
        android.util.Log.d("PatternLock", "patternArea: left=$patternAreaLeft, top=$patternAreaTop, width=$patternAreaWidth, height=$patternAreaHeight")

        // 计算9个点的实际坐标（3x3点阵）
        val pointCoordinates = List(9) { index ->
            val row = index / 3
            val col = index % 3
            val x = patternAreaLeft + (col + 0.5f) * (patternAreaWidth / 3f)
            val y = patternAreaTop + (row + 0.5f) * (patternAreaHeight / 3f)
            Pair(x.toInt(), y.toInt())
        }

        android.util.Log.d("PatternLock", "pointCoordinates: ${pointCoordinates.mapIndexed { i, p -> "$i=(${p.first},${p.second})" }.joinToString()}")
        android.util.Log.d("PatternLock", "pattern: $pattern")

        val pointerId = 1L

        // 发送 ACTION_DOWN
        val firstPoint = pointCoordinates[pattern[0]]
        val downResult = controlViewModel.sendTouchEvent(
            action = android.view.MotionEvent.ACTION_DOWN,
            pointerId = pointerId,
            x = firstPoint.first,
            y = firstPoint.second,
            screenWidth = actualWidth,
            screenHeight = actualHeight,
        )
        android.util.Log.d("PatternLock", "ACTION_DOWN at (${firstPoint.first},${firstPoint.second}), result=$downResult")
        kotlinx.coroutines.delay(100)

        // 发送 ACTION_MOVE（经过每个点）
        for (i in 1 until pattern.size) {
            val point = pointCoordinates[pattern[i]]
            // 在两个点之间插入一些中间点，模拟滑动
            val prevPoint = pointCoordinates[pattern[i - 1]]
            val steps = 10
            for (step in 1..steps) {
                val interpolatedX = prevPoint.first + (point.first - prevPoint.first) * step / steps
                val interpolatedY = prevPoint.second + (point.second - prevPoint.second) * step / steps
                val moveResult = controlViewModel.sendTouchEvent(
                    action = android.view.MotionEvent.ACTION_MOVE,
                    pointerId = pointerId,
                    x = interpolatedX,
                    y = interpolatedY,
                    screenWidth = actualWidth,
                    screenHeight = actualHeight,
                )
                if (step == steps) {
                    android.util.Log.d("PatternLock", "ACTION_MOVE to (${point.first},${point.second}), result=$moveResult")
                }
                kotlinx.coroutines.delay(15)
            }
        }

        // 发送 ACTION_UP
        val lastPoint = pointCoordinates[pattern.last()]
        val upResult = controlViewModel.sendTouchEvent(
            action = android.view.MotionEvent.ACTION_UP,
            pointerId = pointerId,
            x = lastPoint.first,
            y = lastPoint.second,
            screenWidth = actualWidth,
            screenHeight = actualHeight,
        )
        android.util.Log.d("PatternLock", "ACTION_UP at (${lastPoint.first},${lastPoint.second}), result=$upResult")

        android.widget.Toast.makeText(context, "图案密码已发送", android.widget.Toast.LENGTH_SHORT).show()
    } catch (e: Exception) {
        android.util.Log.e("PatternLock", "sendPatternToRemote exception", e)
        android.widget.Toast.makeText(context, "发送失败：${e.message}", android.widget.Toast.LENGTH_SHORT).show()
    }
}

/**
 * 将文本密码 / PIN 码发送到远程设备
 *
 * 锁屏状态下密码输入框没有焦点，直接 sendText 会被丢弃或写进壁纸，
 * 因此这里先亮屏、滑到密码输入界面，定位并点击输入框，再发送文本并回车确认。
 */
private suspend fun sendTextPasswordToRemote(
    password: String,
    controlViewModel: ControlViewModel,
    screenWidth: Int,
    screenHeight: Int,
    context: android.content.Context,
    pollInterval: Int = 200,
) {
    if (password.isEmpty()) return

    try {
        val displayInfo = controlViewModel.getTargetDisplayInfo(refresh = true).getOrNull()
        val actualWidth = displayInfo?.currentWidth ?: screenWidth
        val actualHeight = displayInfo?.currentHeight ?: screenHeight

        android.util.Log.d("PatternLock", "Waking up screen for text password...")
        controlViewModel.sendKeyEvent(224) // KEYCODE_WAKEUP
        delay(500)
        swipeDiagonalUp(controlViewModel, actualWidth, actualHeight)
        delay(800)

        val inputArea = waitForPasswordInput(controlViewModel, actualWidth, actualHeight, pollInterval)
        if (inputArea == null) {
            android.util.Log.w("PatternLock", "Password input not found, abort sending text")
            android.widget.Toast.makeText(
                context,
                "未找到密码输入框，已停止发送。请手动点亮屏幕并滑到密码输入界面后重试",
                android.widget.Toast.LENGTH_LONG,
            ).show()
            return
        }

        // 先点一下输入框，让锁屏密码框获得焦点
        val tapX = inputArea.left + inputArea.width / 2
        val tapY = inputArea.top + inputArea.height / 2
        val pointerId = 3L
        controlViewModel.sendTouchEvent(
            action = android.view.MotionEvent.ACTION_DOWN,
            pointerId = pointerId,
            x = tapX,
            y = tapY,
            screenWidth = actualWidth,
            screenHeight = actualHeight,
        )
        delay(60)
        controlViewModel.sendTouchEvent(
            action = android.view.MotionEvent.ACTION_UP,
            pointerId = pointerId,
            x = tapX,
            y = tapY,
            screenWidth = actualWidth,
            screenHeight = actualHeight,
        )
        delay(400)

        var sendError: String? = null
        controlViewModel.sendText(password).onFailure { sendError = it.message }
        if (sendError != null) {
            android.widget.Toast.makeText(context, "发送失败：$sendError", android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        delay(300)

        // 回车确认，等同用户按下软键盘的"完成"
        controlViewModel.sendKeyEvent(66) // KEYCODE_ENTER
        android.util.Log.d("PatternLock", "Text password sent to ($tapX,$tapY)")
        android.widget.Toast.makeText(context, "密码已发送", android.widget.Toast.LENGTH_SHORT).show()
    } catch (e: Exception) {
        android.util.Log.e("PatternLock", "sendTextPasswordToRemote exception", e)
        android.widget.Toast.makeText(context, "发送失败：${e.message}", android.widget.Toast.LENGTH_SHORT).show()
    }
}

/**
 * 循环查找锁屏密码输入框，找不到返回 null
 */
private suspend fun waitForPasswordInput(
    controlViewModel: ControlViewModel,
    screenWidth: Int,
    screenHeight: Int,
    pollInterval: Int = 200,
): PatternLockArea? {
    val maxWaitTime = 10000L
    val startTime = System.currentTimeMillis()
    var lastWakeSwipeTime = startTime

    while (System.currentTimeMillis() - startTime < maxWaitTime) {
        val snapshot = try {
            controlViewModel.captureCurrentUiLayout().getOrNull()
        } catch (e: Exception) {
            android.util.Log.w("PatternLock", "dump failed while looking for password input: ${e.message}")
            null
        }

        val node = snapshot?.nodes?.firstOrNull { item ->
            item.bounds.hasArea() && item.visibleToUser && (
                item.password ||
                    item.className.contains("EditText", ignoreCase = true) ||
                    item.className.contains("PasswordTextView", ignoreCase = true) ||
                    item.resourceId.contains("password", ignoreCase = true)
                )
        }
        if (node != null) {
            android.util.Log.d("PatternLock", "Password input detected: ${node.className} ${node.bounds}")
            return PatternLockArea(node.bounds.left, node.bounds.top, node.bounds.width, node.bounds.height)
        }

        val now = System.currentTimeMillis()
        if (now - lastWakeSwipeTime >= 2000L) {
            controlViewModel.sendKeyEvent(224) // KEYCODE_WAKEUP
            delay(300)
            swipeDiagonalUp(controlViewModel, screenWidth, screenHeight)
            lastWakeSwipeTime = System.currentTimeMillis()
        }
        delay(pollInterval.toLong())
    }
    return null
}

/**
 * 斜向上滑动（从右下角滑到左上角）
 */
private suspend fun swipeDiagonalUp(
    controlViewModel: ControlViewModel,
    screenWidth: Int,
    screenHeight: Int,
) {
    try {
        // 从右下角滑到左上角
        val startX = (screenWidth * 0.8).toInt()
        val startY = (screenHeight * 0.8).toInt()
        val endX = (screenWidth * 0.2).toInt()
        val endY = (screenHeight * 0.2).toInt()
        val pointerId = 2L

        android.util.Log.d("PatternLock", "Swiping diagonal up: from ($startX,$startY) to ($endX,$endY)")

        // ACTION_DOWN
        controlViewModel.sendTouchEvent(
            action = android.view.MotionEvent.ACTION_DOWN,
            pointerId = pointerId,
            x = startX,
            y = startY,
            screenWidth = screenWidth,
            screenHeight = screenHeight,
        )
        kotlinx.coroutines.delay(50)

        // ACTION_MOVE（插值滑动）
        val steps = 20
        for (step in 1..steps) {
            val interpolatedX = startX + (endX - startX) * step / steps
            val interpolatedY = startY + (endY - startY) * step / steps
            controlViewModel.sendTouchEvent(
                action = android.view.MotionEvent.ACTION_MOVE,
                pointerId = pointerId,
                x = interpolatedX,
                y = interpolatedY,
                screenWidth = screenWidth,
                screenHeight = screenHeight,
            )
            kotlinx.coroutines.delay(10)
        }

        // ACTION_UP
        controlViewModel.sendTouchEvent(
            action = android.view.MotionEvent.ACTION_UP,
            pointerId = pointerId,
            x = endX,
            y = endY,
            screenWidth = screenWidth,
            screenHeight = screenHeight,
        )

        android.util.Log.d("PatternLock", "Diagonal swipe up completed")
    } catch (e: Exception) {
        android.util.Log.w("PatternLock", "Failed to swipe diagonal up: ${e.message}")
    }
}

/**
 * 图案锁区域数据类
 */
private data class PatternLockArea(
    val left: Int,
    val top: Int,
    val width: Int,
    val height: Int,
)

/**
 * 图案锁位置缓存管理器（持久化到 SharedPreferences）
 * 以会话 ID 为 key 缓存图案框位置，同时记录探测时的屏幕分辨率：
 * 分辨率变化（旋转、投屏尺寸调整）后缓存失效，避免用旧坐标乱点
 */
private object PatternLockCacheManager {
    private const val PREFS_NAME = "pattern_lock_cache"
    private const val KEY_PREFIX = "pattern_lock_"

    fun save(
        context: android.content.Context,
        deviceIdentifier: String,
        area: PatternLockArea,
        screenWidth: Int,
        screenHeight: Int,
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
        val key = KEY_PREFIX + deviceIdentifier
        prefs.edit()
            .putInt("$key.left", area.left)
            .putInt("$key.top", area.top)
            .putInt("$key.width", area.width)
            .putInt("$key.height", area.height)
            .putInt("$key.screenWidth", screenWidth)
            .putInt("$key.screenHeight", screenHeight)
            .apply()
        android.util.Log.d("PatternLock", "Cached position saved for: $deviceIdentifier ($screenWidth x $screenHeight)")
    }

    fun load(
        context: android.content.Context,
        deviceIdentifier: String,
        screenWidth: Int,
        screenHeight: Int,
    ): PatternLockArea? {
        val prefs = context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
        val key = KEY_PREFIX + deviceIdentifier
        val left = prefs.getInt("$key.left", -1)
        if (left == -1) return null
        val cachedWidth = prefs.getInt("$key.screenWidth", -1)
        val cachedHeight = prefs.getInt("$key.screenHeight", -1)
        if (cachedWidth != screenWidth || cachedHeight != screenHeight) {
            android.util.Log.w(
                "PatternLock",
                "Cached position invalidated: $cachedWidth x $cachedHeight -> $screenWidth x $screenHeight",
            )
            clear(context, deviceIdentifier)
            return null
        }
        val top = prefs.getInt("$key.top", 0)
        val width = prefs.getInt("$key.width", 0)
        val height = prefs.getInt("$key.height", 0)
        if (width <= 0 || height <= 0) {
            clear(context, deviceIdentifier)
            return null
        }
        android.util.Log.d("PatternLock", "Cached position loaded for: $deviceIdentifier")
        return PatternLockArea(left, top, width, height)
    }

    fun clear(context: android.content.Context, deviceIdentifier: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
        val key = KEY_PREFIX + deviceIdentifier
        prefs.edit()
            .remove("$key.left")
            .remove("$key.top")
            .remove("$key.width")
            .remove("$key.height")
            .remove("$key.screenWidth")
            .remove("$key.screenHeight")
            .apply()
        android.util.Log.d("PatternLock", "Cached position cleared for: $deviceIdentifier")
    }
}

/**
 * 循环等待图案锁出现
 * 返回 null 表示超时仍未探测到图案框，调用方应放弃本次输入
 */
private suspend fun waitForPatternLock(
    controlViewModel: ControlViewModel,
    screenWidth: Int,
    screenHeight: Int,
    context: android.content.Context,
    pollInterval: Int = 200,
    sessionId: String = "",
    useCache: Boolean = true,
): PatternLockArea? {
    // 如果启用缓存且有持久化缓存（且分辨率一致），直接使用缓存位置，不再重新检测
    val cached = if (useCache && sessionId.isNotBlank()) {
        PatternLockCacheManager.load(context, sessionId, screenWidth, screenHeight)
    } else null
    if (cached != null) {
        android.util.Log.d("PatternLock", "Using cached pattern lock position directly for session: $sessionId")
        android.widget.Toast.makeText(context, "采用缓存位置，正在输入...", android.widget.Toast.LENGTH_SHORT).show()
        return cached
    }

    // 没有缓存位置，进行完整检测循环
    val maxWaitTime = 30000L // 最多等待30秒
    val startTime = System.currentTimeMillis()
    // 再次亮屏+滑动的最小间隔：锁屏壁纸界面没有图案输入框，且部分机型亮屏后很快又熄屏，
    // 检测不到时需要周期性重新亮屏并滑动一次，把图案输入框唤出来再继续检测
    val minWakeSwipeInterval = 2000L
    var lastWakeSwipeTime = startTime
    var consecutiveFailures = 0
    var failureWarned = false

    while (System.currentTimeMillis() - startTime < maxWaitTime) {
        val result = tryFindPatternLockArea(controlViewModel, screenWidth, screenHeight)
        if (result != null) {
            android.util.Log.d("PatternLock", "Pattern lock detected after ${System.currentTimeMillis() - startTime}ms")
            // 保存到持久化缓存（按会话ID存储，附带分辨率用于失效校验）
            if (sessionId.isNotBlank()) {
                PatternLockCacheManager.save(context, sessionId, result, screenWidth, screenHeight)
            }
            android.widget.Toast.makeText(context, "已检测到图案密码框，正在输入...", android.widget.Toast.LENGTH_SHORT).show()
            return result
        }

        // 连续抓不到界面（例如 Keyguard 安全窗口拒绝 uiautomator dump），提示一次，避免用户干等
        consecutiveFailures++
        if (!failureWarned && consecutiveFailures >= 5) {
            failureWarned = true
            android.util.Log.w("PatternLock", "UI layout dump keeps failing, Keyguard may reject uiautomator dump")
            android.widget.Toast.makeText(
                context,
                "连续抓取界面失败，系统可能拒绝读取锁屏界面，正在重试...",
                android.widget.Toast.LENGTH_SHORT,
            ).show()
        }

        // 未检测到图案输入框：可能处于锁屏壁纸界面（无图案框），或屏幕又已熄灭，
        // 此时先重新亮屏并滑动一次，再继续检测
        val now = System.currentTimeMillis()
        if (now - lastWakeSwipeTime >= minWakeSwipeInterval) {
            android.util.Log.d("PatternLock", "Pattern lock not found, waking screen and swiping again...")
            controlViewModel.sendKeyEvent(224) // KEYCODE_WAKEUP
            delay(300)
            swipeDiagonalUp(controlViewModel, screenWidth, screenHeight)
            lastWakeSwipeTime = System.currentTimeMillis()
        }
        delay(pollInterval.toLong())
    }

    // 超时：不做几何位置盲点，交给调用方提示并中止
    android.util.Log.w("PatternLock", "Timeout waiting for pattern lock after ${maxWaitTime}ms")
    return null
}

/**
 * 尝试查找图案锁区域，找不到返回null
 */
private suspend fun tryFindPatternLockArea(
    controlViewModel: ControlViewModel,
    screenWidth: Int,
    screenHeight: Int,
): PatternLockArea? {
    return try {
        val layoutResult = controlViewModel.captureCurrentUiLayout()
        layoutResult.fold(
            onSuccess = { snapshot ->
                val lockPatternNode = snapshot.nodes.find { node ->
                    node.className.contains("LockPattern", ignoreCase = true) ||
                        node.resourceId.contains("lockPattern", ignoreCase = true) ||
                        node.className.contains("PatternView", ignoreCase = true)
                }

                if (lockPatternNode != null && lockPatternNode.bounds.hasArea()) {
                    val bounds = lockPatternNode.bounds
                    // LockPatternView 的 bounds 在部分 ROM 上不是正方形（含 padding 或横向留白），
                    // 直接按宽高均分会把 9 个点拉偏，这里取短边居中，保证点阵等比
                    val side = minOf(bounds.width, bounds.height)
                    val squareLeft = bounds.left + (bounds.width - side) / 2
                    val squareTop = bounds.top + (bounds.height - side) / 2
                    PatternLockArea(squareLeft, squareTop, side, side)
                } else {
                    null
                }
            },
            onFailure = { error ->
                // 不能静默当作"没有图案框"：Keyguard 安全窗口会拒绝 uiautomator dump
                // （进程被 SIGKILL，表现为 exit=-119），需要留日志便于定位
                android.util.Log.w("PatternLock", "captureCurrentUiLayout failed: ${error.message}")
                null
            },
        )
    } catch (e: Exception) {
        null
    }
}

@Composable
private fun DecoderResolutionRecoveryOverlay(
    request: DecoderResolutionRecoveryRequest,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isServerCaptureFailure = request.source == VideoResolutionRecoverySource.ServerCapture
    val title =
        rememberText(
            if (isServerCaptureFailure) {
                RemoteTexts.REMOTE_CAPTURE_SIZE_UNSUPPORTED_TITLE
            } else {
                RemoteTexts.REMOTE_DECODER_SIZE_UNSUPPORTED_TITLE
            },
        )
    val confirm = rememberText(RemoteTexts.REMOTE_DECODER_SIZE_RECOVERY_CONFIRM)
    val cancel = rememberText(RemoteTexts.REMOTE_DECODER_SIZE_RECOVERY_CANCEL)

    ConnectionActionOverlay(
        title = title,
        message =
            if (isServerCaptureFailure) {
                RemoteTexts.REMOTE_CAPTURE_SIZE_UNSUPPORTED_MESSAGE.format(request.suggestedMaxSize)
            } else {
                RemoteTexts.REMOTE_DECODER_SIZE_UNSUPPORTED_MESSAGE.format(
                    request.decoderName,
                    request.width,
                    request.height,
                    request.suggestedMaxSize,
                )
            },
        confirmText = confirm,
        dismissText = cancel,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}
