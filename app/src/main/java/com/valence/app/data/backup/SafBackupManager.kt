package com.valence.app.data.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import com.valence.app.data.repository.CheckInRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import java.io.FileOutputStream
import java.io.OutputStream
import java.time.Instant
import java.time.LocalDate

data class ExportResult(
    val checkInCount: Int,
    val exportedAtUtc: String
)

data class RestoreResult(
    val restoredCount: Int,
    val skippedCount: Int = 0
)

class SafBackupManager(
    private val context: Context,
    private val checkInRepository: CheckInRepository
) {
    companion object {
        const val DEFAULT_AUTO_BACKUP_FILENAME = "valence-auto-backup.json"

        fun defaultManualExportFilename(date: LocalDate = LocalDate.now()): String =
            "valence-backup-$date.json"
    }

    fun persistSafUriPermission(uri: Uri): Boolean {
        val resolver = context.contentResolver
        val readWriteFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION or
            Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        val persistedBoth = runCatching {
            resolver.takePersistableUriPermission(uri, readWriteFlags)
        }.isSuccess
        if (!persistedBoth) {
            runCatching {
                resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            }
        }
        return hasPersistedWritePermission(uri.toString())
    }

    fun hasPersistedWritePermission(uriString: String?): Boolean {
        if (uriString.isNullOrBlank()) return false
        val targetUri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return false
        return context.contentResolver.persistedUriPermissions.any { permission ->
            permission.uri == targetUri && permission.isWritePermission
        }
    }

    fun resolveDisplayName(uri: Uri): String {
        val queried = runCatching {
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
        }.getOrNull()

        return queried?.takeIf { it.isNotBlank() }
            ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            ?: DEFAULT_AUTO_BACKUP_FILENAME
    }

    suspend fun exportToUri(uri: Uri): Result<ExportResult> = withContext(Dispatchers.IO) {
        runCatching {
            val checkIns = checkInRepository.getAllSnapshot()
            val tags = checkInRepository.getTagsSnapshot()
            val exportedAtUtc = Instant.now().toString()
            val payload = ValenceBackupPayload(
                schemaVersion = 1,
                app = "Valence",
                exportedAtUtc = exportedAtUtc,
                tags = tags.toBackupTagsConfig(),
                checkIns = checkIns.map { it.toBackupCheckIn() }
            )
            val json = BackupJsonCodec.prettyJson.encodeToString(payload)

            val (stream, needsManualTruncate) = openWriteStream(uri)
                ?: error("Unable to open destination file for writing.")

            stream.use { out ->
                if (needsManualTruncate && out is FileOutputStream) {
                    runCatching { out.channel.truncate(0) }
                }
                out.write(json.toByteArray(Charsets.UTF_8))
                out.flush()
            }

            ExportResult(
                checkInCount = checkIns.size,
                exportedAtUtc = exportedAtUtc
            )
        }
    }

    suspend fun restoreFromUri(uri: Uri): Result<RestoreResult> = withContext(Dispatchers.IO) {
        runCatching {
            val rawJson = context.contentResolver.openInputStream(uri)?.use { stream ->
                stream.bufferedReader(Charsets.UTF_8).readText()
            } ?: error("Unable to read selected backup file.")

            val payload = BackupJsonCodec.lenientJson.decodeFromString<ValenceBackupPayload>(rawJson)
            val summary = checkInRepository.restoreFromBackup(payload)
            RestoreResult(
                restoredCount = summary.restoredCount,
                skippedCount = summary.skippedCount
            )
        }
    }

    private fun openWriteStream(uri: Uri): Pair<OutputStream, Boolean>? {
        val resolver = context.contentResolver
        for (mode in listOf("wt", "w")) {
            try {
                val stream = resolver.openOutputStream(uri, mode)
                if (stream != null) {
                    return stream to (mode != "wt")
                }
            } catch (sec: SecurityException) {
                throw sec
            } catch (_: Exception) {
                // Provider may reject truncate or explicit mode; try next fallback.
            }
        }
        return resolver.openOutputStream(uri)?.let { it to true }
    }
}
