package com.screen.remote.android.infrastructure.adb.connection

import com.screen.remote.android.core.common.LogTags
import com.screen.remote.android.core.common.manager.LogManager
import com.screen.remote.android.core.common.manager.LogManager.dShell
import com.screen.remote.android.core.i18n.AdbTexts
import dadb.AdbShellStream
import dadb.Dadb
import java.io.EOFException
import java.net.ConnectException
import java.net.SocketException
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

internal class AdbConnectionShellExecutor(
    private val dadb: Dadb,
    private val deviceId: String,
) {
    suspend fun execute(
        command: String,
        retryOnFailure: Boolean,
        useShellPassword: Boolean = false,
    ): Result<String> = withContext(Dispatchers.IO) {
        executeShellCommand(command, retryOnFailure, useShellPassword)
    }

    suspend fun executeAsync(command: String) = withContext(Dispatchers.IO) {
        try {
            logShellCommandStart(LogTags.ADB_CONNECTION, command)
            dadb.openShell(command)
            logShellStreamReady(LogTags.ADB_CONNECTION, command)
        } catch (e: Exception) {
            logShellCommandFailure(LogTags.ADB_CONNECTION, command, e)
            LogManager.e(LogTags.ADB_CONNECTION, "${AdbTexts.ADB_ASYNC_EXECUTE_FAILED.english}: ${e.message}", e)
        }
    }

    suspend fun openStream(command: String): AdbShellStream? = withContext(Dispatchers.IO) {
        try {
            logShellStreamOpen(LogTags.ADB_CONNECTION, command)
            dadb.openShell(command).also {
                logShellStreamReady(LogTags.ADB_CONNECTION, command)
            }
        } catch (e: Exception) {
            logShellCommandFailure(LogTags.ADB_CONNECTION, command, e)
            LogManager.e(
                LogTags.ADB_CONNECTION, "${AdbTexts.ADB_OPEN_SHELL_STREAM_FAILED.english}: ${e.message}", e
            )
            null
        }
    }

    private suspend fun retryShellCommand(
        command: String,
        retryOnFailure: Boolean,
        useShellPassword: Boolean,
        originalError: Exception,
        commandForLog: String = command,
    ): Result<String> {
        if (!retryOnFailure) {
            LogManager.d(
                LogTags.ADB_CONNECTION,
                "${AdbTexts.ADB_CONNECTION_CLOSED.english}，${AdbTexts.ADB_CANNOT_EXECUTE_COMMAND.english}: $commandForLog",
            )
            return Result.failure(originalError)
        }

        LogManager.d(LogTags.ADB_CONNECTION, "${AdbTexts.ADB_AUTO_RECONNECT_RETRY.english}: $commandForLog")
        return try {
            delay(100.milliseconds)
            val retryResponse = executeDadbShell(command, useShellPassword)
            logShellCommandResult(
                tag = LogTags.ADB_CONNECTION,
                command = commandForLog,
                exitCode = retryResponse.exitCode,
                output = retryResponse.output,
                errorOutput = retryResponse.errorOutput,
            )
            LogManager.d(LogTags.ADB_CONNECTION, AdbTexts.ADB_AUTO_RECONNECT_SUCCESS.english)
            if (retryResponse.exitCode == 0) {
                Result.success(retryResponse.output)
            } else {
                Result.failure(
                    ShellCommandException(
                        command = commandForLog,
                        exitCode = retryResponse.exitCode,
                        output = retryResponse.output,
                        stderr = retryResponse.errorOutput,
                    ),
                )
            }
        } catch (retryException: Exception) {
            logShellCommandFailure(LogTags.ADB_CONNECTION, commandForLog, retryException)
            LogManager.d(
                LogTags.ADB_CONNECTION,
                "${AdbTexts.ADB_AUTO_RECONNECT_STILL_FAILED.english}: ${retryException.message}",
            )
            Result.failure(retryException)
        }
    }

    private suspend fun executeShellCommand(
        command: String,
        retryOnFailure: Boolean,
        useShellPassword: Boolean,
    ): Result<String> {
        return try {
            logShellCommandStart(LogTags.ADB_CONNECTION, command)
            val response = executeDadbShell(command, useShellPassword)
            logShellCommandResult(
                tag = LogTags.ADB_CONNECTION,
                command = command,
                exitCode = response.exitCode,
                output = response.output,
                errorOutput = response.errorOutput,
            )

            if (response.exitCode == 0) {
                Result.success(response.output)
            } else {
                Result.failure(
                    ShellCommandException(
                        command = command,
                        exitCode = response.exitCode,
                        output = response.output,
                        stderr = response.errorOutput,
                    ),
                )
            }
        } catch (e: ConnectException) {
            logShellCommandFailure(LogTags.ADB_CONNECTION, command, e)
            LogManager.d(
                LogTags.ADB_CONNECTION,
                "${AdbTexts.ADB_DISCONNECTED_ECONNREFUSED.english} (ECONNREFUSED)，${AdbTexts.ADB_CANNOT_EXECUTE_COMMAND.english}: $command - ${e.message}",
            )
            Result.failure(Exception(AdbTexts.ERROR_ADB_CONNECTION_DISCONNECTED.get(), e))
        } catch (e: EOFException) {
            logShellCommandFailure(LogTags.ADB_CONNECTION, command, e)
            retryShellCommand(command, retryOnFailure, useShellPassword, e, command)
        } catch (e: SocketException) {
            logShellCommandFailure(LogTags.ADB_CONNECTION, command, e)
            if (e.message?.contains("ECONNREFUSED", ignoreCase = true) == true) {
                LogManager.d(
                    LogTags.ADB_CONNECTION,
                    "${AdbTexts.ADB_SOCKET_EXCEPTION.english} (ECONNREFUSED): $command - ${e.message}",
                )
                Result.failure(Exception(AdbTexts.ERROR_ADB_CONNECTION_DISCONNECTED.get(), e))
            } else {
                retryShellCommand(command, retryOnFailure, useShellPassword, e, command)
            }
        } catch (e: Exception) {
            logShellCommandFailure(LogTags.ADB_CONNECTION, command, e)
            LogManager.e(
                LogTags.ADB_CONNECTION,
                "${AdbTexts.ADB_EXECUTE_COMMAND_FAILED.english}: device=$deviceId, msg=${e.message}",
                e,
            )
            Result.failure(e)
        }
    }

    private fun executeDadbShell(
        command: String,
        useShellPassword: Boolean,
    ) = if (useShellPassword) dadb.shellWithSuPassword(command) else dadb.shell(command)
}

internal data class ShellCommandException(
    val command: String,
    val exitCode: Int,
    val output: String,
    val stderr: String,
) : Exception("Shell command failed: exitCode=$exitCode, command=$command")

private const val SHELL_LOG_MAX_PREVIEW_LENGTH = 240

internal fun logShellCommandStart(
    tag: String,
    command: String,
) {
    dShell(tag) {
        "shell start: ${shellLogPreview(command)}"
    }
}

internal fun logShellCommandResult(
    tag: String,
    command: String,
    exitCode: Int,
    output: String,
    errorOutput: String,
) {
    dShell(tag) {
        buildString {
            append("shell result: command=")
            append(shellLogPreview(command))
            append(" exit=")
            append(exitCode)
            append(" stdout=")
            append(shellLogPreview(output))
            append(" stderr=")
            append(shellLogPreview(errorOutput))
        }
    }
}

internal fun logShellCommandFailure(
    tag: String,
    command: String,
    error: Throwable,
) {
    dShell(tag) {
        "shell failure: command=${shellLogPreview(command)} error=${error.javaClass.simpleName}: ${error.message ?: "<no-message>"}"
    }
}

internal fun logShellStreamOpen(
    tag: String,
    command: String,
) {
    dShell(tag) {
        "shell stream open: ${shellLogPreview(command)}"
    }
}

internal fun logShellStreamReady(
    tag: String,
    command: String,
) {
    dShell(tag) {
        "shell stream ready: ${shellLogPreview(command)}"
    }
}

internal fun shellLogPreview(
    value: String,
    maxLength: Int = SHELL_LOG_MAX_PREVIEW_LENGTH,
): String {
    val normalized = value.replace('\n', ' ').replace('\r', ' ').trim()

    if (normalized.isBlank()) {
        return "<empty>"
    }

    return if (normalized.length <= maxLength) {
        normalized
    } else {
        normalized.take(maxLength) + "..."
    }
}
