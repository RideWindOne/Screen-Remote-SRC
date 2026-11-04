package com.screen.remote.android.infrastructure.adb.helper

import android.content.Context
import com.screen.remote.android.BuildConfig
import dadb.helper.DADB_HELPER_VERSION
import java.io.File

private const val DADB_HELPER_ASSET_NAME = "dadb-helper.jar"
private const val DADB_HELPER_VERSION_FILE = "dadb-helper.version"

internal object DadbHelperAsset {
    private val extractionLock = Any()
    @Volatile
    private var cachedHelperFile: File? = null

    fun extract(context: Context, force: Boolean = false): File =
        synchronized(extractionLock) {
            val helperDir = File(context.filesDir, "dadb-helpers").apply { mkdirs() }
            val helperFile = File(helperDir, DADB_HELPER_ASSET_NAME)
            val versionFile = File(helperDir, DADB_HELPER_VERSION_FILE)
            val expectedVersionSignature = "${BuildConfig.VERSION_CODE}_$DADB_HELPER_VERSION"

            if (!force) {
                cachedHelperFile?.takeIf { it.isFile && it.length() > 0L }?.let { return it }

                val isVersionMatched = runCatching {
                    versionFile.takeIf { it.isFile }?.readText()?.trim() == expectedVersionSignature
                }.getOrDefault(false)

                if (isVersionMatched && helperFile.isFile && helperFile.length() > 0L) {
                    cachedHelperFile = helperFile
                    return helperFile
                }
            }

            val temporaryFile = File(helperDir, "$DADB_HELPER_ASSET_NAME.tmp")
            context.assets.open(DADB_HELPER_ASSET_NAME).use { input ->
                temporaryFile.outputStream().use { output -> input.copyTo(output) }
            }
            if (!temporaryFile.renameTo(helperFile)) {
                temporaryFile.copyTo(helperFile, overwrite = true)
                temporaryFile.delete()
            }
            check(helperFile.isFile) { "Unable to extract the bundled DADB helper" }
            runCatching { versionFile.writeText(expectedVersionSignature) }
            cachedHelperFile = helperFile
            helperFile
        }
}
