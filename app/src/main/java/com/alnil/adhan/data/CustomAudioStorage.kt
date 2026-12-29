package com.alnil.adhan.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Copies user-selected MP3 files from the Android document picker into internal app storage
 * so background Adhan playback remains 100% reliable offline and across device reboots without
 * losing SAF URI read grants.
 */
object CustomAudioStorage {

    private const val DIR_NAME = "custom_adhan_audio"
    private const val STANDARD_FILE_NAME = "custom_adhan_standard.mp3"
    private const val FAJR_FILE_NAME = "custom_adhan_fajr.mp3"
    private const val IQAMAH_FILE_NAME = "custom_iqamah.mp3"

    data class ImportedAudio(
        val absolutePath: String,
        val displayName: String
    )

    suspend fun importAudio(
        context: Context,
        sourceUri: Uri,
        isFajr: Boolean
    ): Result<ImportedAudio> = importToFile(
        context = context,
        sourceUri = sourceUri,
        targetName = if (isFajr) FAJR_FILE_NAME else STANDARD_FILE_NAME
    )

    suspend fun importIqamahAudio(
        context: Context,
        sourceUri: Uri
    ): Result<ImportedAudio> = importToFile(
        context = context,
        sourceUri = sourceUri,
        targetName = IQAMAH_FILE_NAME
    )

    private suspend fun importToFile(
        context: Context,
        sourceUri: Uri,
        targetName: String
    ): Result<ImportedAudio> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.filesDir, DIR_NAME).apply { mkdirs() }
            val targetFile = File(dir, targetName)
            val displayName = resolveDisplayName(context, sourceUri) ?: targetName

            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                targetFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: error("Unable to open selected audio file")

            if (targetFile.length() == 0L) {
                targetFile.delete()
                error("Selected audio file is empty")
            }

            ImportedAudio(
                absolutePath = targetFile.absolutePath,
                displayName = displayName
            )
        }
    }

    fun clearAudio(context: Context, isFajr: Boolean) {
        val dir = File(context.filesDir, DIR_NAME)
        val file = File(dir, if (isFajr) FAJR_FILE_NAME else STANDARD_FILE_NAME)
        if (file.exists()) {
            file.delete()
        }
    }

    fun clearIqamahAudio(context: Context) {
        val dir = File(context.filesDir, DIR_NAME)
        val file = File(dir, IQAMAH_FILE_NAME)
        if (file.exists()) {
            file.delete()
        }
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
        }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')
    }
}
