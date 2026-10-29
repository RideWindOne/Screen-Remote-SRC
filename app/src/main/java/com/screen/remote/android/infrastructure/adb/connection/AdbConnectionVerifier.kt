package com.screen.remote.android.infrastructure.adb.connection

import com.screen.remote.android.core.common.LogTags
import com.screen.remote.android.core.common.manager.LogManager
import com.screen.remote.android.core.i18n.AdbTexts
import com.screen.remote.android.infrastructure.scrcpy.session.model.AdbConnectionContext
import com.screen.remote.android.infrastructure.scrcpy.session.model.AdbIssue
import com.screen.remote.android.infrastructure.scrcpy.session.model.AdbIssueKind
import com.screen.remote.android.infrastructure.scrcpy.session.model.SessionEvent
import com.screen.remote.android.infrastructure.scrcpy.session.runtime.SessionContext
import dadb.Dadb
import java.io.EOFException
import java.net.ConnectException
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

internal object AdbConnectionVerifier {
    suspend fun verifyDadb(
        dadb: Dadb,
        deviceId: String,
        timeoutMs: Long = 5000,
        sessionContext: SessionContext? = null,
    ): Result<String> {
        var errorMsg: String? = null
        var shouldCloseDadb = true
        CoroutineScope(Dispatchers.IO).launch {
            emit(sessionContext, SessionEvent.AdbVerifying)
        }

        try {
            val serialOutput = withContext(Dispatchers.IO) {
                val executor =
                    AdbConnectionShellExecutor(
                        dadb = dadb,
                        deviceId = deviceId,
                    )
                val command = "getprop ro.serialno"
                try {
                    withTimeout(timeoutMs.milliseconds) {
                        executor.execute(
                            command = command,
                            retryOnFailure = false,
                        ).getOrThrow()
                    }
                } catch (e: TimeoutCancellationException) {
                    runCatching { dadb.close() }
                    throw e
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    throw error
                }
            }

            val finalSerial = serialOutput.trim().ifBlank { deviceId }

            CoroutineScope(Dispatchers.IO).launch {
                emit(
                    sessionContext,
                    SessionEvent.AdbConnected(
                        AdbConnectionContext(
                            deviceId = deviceId,
                            serial = finalSerial,
                        ),
                    ),
                )
            }

            shouldCloseDadb = false
            return Result.success(finalSerial)
        } catch (e: TimeoutCancellationException) {
            errorMsg = AdbTexts.ADB_VERIFY_TIMEOUT.get()
            emit(
                sessionContext,
                SessionEvent.AdbDisconnected(
                    AdbIssue(
                        kind = AdbIssueKind.VerifyTimeout,
                        detail = errorMsg,
                    ),
                ),
            )
            LogManager.d(LogTags.ADB_CONNECTION, errorMsg)
            return Result.failure(Exception(errorMsg, e))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            val issue = when (e) {
                is ConnectException -> AdbIssue(
                    kind = AdbIssueKind.ConnectionDisconnected,
                    detail = AdbTexts.ERROR_ADB_CONNECTION_DISCONNECTED.get(),
                )

                is EOFException -> AdbIssue(
                    kind = AdbIssueKind.HandshakeFailed,
                    detail = AdbTexts.ERROR_ADB_HANDSHAKE_FAILED.get(),
                )

                else -> AdbIssue(
                    kind = AdbIssueKind.ConnectionUnavailable,
                    detail = "${AdbTexts.ERROR_ADB_CONNECTION_UNAVAILABLE.get()}: ${e.message}",
                )
            }
            errorMsg = issue.message
            emit(sessionContext, SessionEvent.AdbDisconnected(issue))
            return Result.failure(Exception(errorMsg, e))
        } finally {
            if (shouldCloseDadb) {
                try {
                    dadb.close()
                } catch (closeException: Exception) {
                    LogManager.w(
                        LogTags.ADB_CONNECTION,
                        "${AdbTexts.ADB_CLOSE_DADB_ERROR.english}: ${closeException.message}",
                    )
                }
            }
            if (errorMsg != null) {
                LogManager.w(LogTags.ADB_CONNECTION, errorMsg)
            }
        }
    }

    private fun emit(
        sessionContext: SessionContext?,
        event: SessionEvent,
    ) {
        sessionContext?.emit(event)
    }
}
