package com.screen.remote.android.feature.remote.widget.video

import android.view.SurfaceHolder
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.screen.remote.android.core.common.LogTags
import com.screen.remote.android.core.common.manager.LogManager
import com.screen.remote.android.core.i18n.RemoteTexts

/**
 * SurfaceView 组件（用于普通模式）
 *
 * 优势：
 * - 性能最优，直接渲染到屏幕
 * - 内存占用最低
 *
 * 劣势：
 * - 后台时 Surface 会被销毁（需要 dummy Surface 技术）
 * - 不支持某些 UI 变换
 *
 * @param onSurfaceCreated Surface 创建时的回调
 * @param onSurfaceChanged Surface 尺寸变化时的回调
 * @param onSurfaceDestroyed Surface 销毁时的回调
 * @param modifier 修饰符
 * @param onTouch 触摸事件回调
 */
@Composable
fun VideoSurfaceView(
    onSurfaceCreated: (SurfaceHolder) -> Unit,
    onSurfaceChanged: (SurfaceHolder, Int, Int) -> Unit,
    onSurfaceDestroyed: (SurfaceHolder) -> Unit,
    modifier: Modifier = Modifier,
    onTouch: ((android.view.View, android.view.MotionEvent) -> Boolean)? = null,
    onGenericMotion: ((android.view.View, android.view.MotionEvent) -> Boolean)? = null,
) {
    var lastSurfaceValid by remember { mutableStateOf(false) }

    AndroidView(
        factory = { ctx ->
            AccessibleVideoSurfaceView(ctx).apply {
                holder.addCallback(
                    object : SurfaceHolder.Callback {
                        override fun surfaceCreated(holder: SurfaceHolder) {
                            lastSurfaceValid = true
                            onSurfaceCreated(holder)
                        }

                        override fun surfaceChanged(
                            holder: SurfaceHolder,
                            format: Int,
                            width: Int,
                            height: Int,
                        ) {
                            if (width > 0 && height > 0) {
                                lastSurfaceValid = true
                                LogManager.d(
                                    LogTags.REMOTE_DISPLAY,
                                    "${RemoteTexts.REMOTE_SURFACE_READY.english}: ${width}x$height",
                                )
                                onSurfaceChanged(holder, width, height)
                            }
                        }

                        override fun surfaceDestroyed(holder: SurfaceHolder) {
                            lastSurfaceValid = false
                            LogManager.d(
                                LogTags.REMOTE_DISPLAY,
                                RemoteTexts.REMOTE_SURFACE_DESTROYED.english,
                            )
                            onSurfaceDestroyed(holder)
                        }
                    },
                )
            }
        },
        update = { view ->
            // 更新触摸与手势监听器
            view.setAccessibleOnTouchListener(onTouch)
            view.setOnGenericMotionListener(
                onGenericMotion?.let { listener ->
                    android.view.View.OnGenericMotionListener { v, event -> listener(v, event) }
                },
            )

            // 每次重组时立即检查并更新 Surface
            val holder = view.holder
            val surface = holder.surface
            val isSurfaceValid = surface != null && surface.isValid

            if (isSurfaceValid && !lastSurfaceValid) {
                lastSurfaceValid = true
                LogManager.d(
                    LogTags.REMOTE_DISPLAY,
                    "update: ${RemoteTexts.REMOTE_SURFACE_RESTORED.english}",
                )
                // 立即通知外部 Surface 已恢复
                val rect = holder.surfaceFrame
                onSurfaceChanged(holder, rect.width(), rect.height())
            } else if (!isSurfaceValid && lastSurfaceValid) {
                lastSurfaceValid = false
                LogManager.w(
                    LogTags.REMOTE_DISPLAY,
                    "update: ${RemoteTexts.REMOTE_SURFACE_UNAVAILABLE.english}",
                )
            }
        },
        modifier = modifier,
    )
}
