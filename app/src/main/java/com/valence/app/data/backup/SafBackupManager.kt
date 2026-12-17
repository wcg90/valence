package com.valence.app.data.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.valence.app.data.preferences.SettingsRepository
import com.valence.app.data.repository.CheckInRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.LocalDate

data class BackupResult(
    val checkInCount: Int,
    val primaryFileName: String,
    val rollingFileName: String?,
    val exportedAtUtc: String
)

data class RestoreResult(
    val restoredCount: Int
)

class SafBackupManager(
    private val context: Context,
    private val checkInRepository: CheckInRepository,
    private val settingsRepository: SettingsRepository
) {
    private val mutex = Mutex()

    private val prettyJson = Json {
        prettyPrint = true
        encodeDefaults = true
        explicitNulls = true
    }

    private val lenientJson = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    companion object {
        const val PRIMARY_BACKUP_FILENAME = "valence_backup.json"
        fun rollingFilename(date: LocalDate = LocalDate.now()): String =
            "valence_backup_$date.json"
    }

    suspend fun persistBackupFolderUri(treeUri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(treeUri, flags)
            val treeDoc = DocumentFile.fromTreeUri(context, treeUri)
                ?: error("Unable to open selected folder.")
            if (!treeDoc.canWrite()) {
                error("Selected folder is not writable.")
            }
            val displayName = treeDoc.name ?: treeUri.lastPathSegment ?: "Selected Folder"
            settingsRepository.setBackupFolder(treeUri.toString(), displayName)
            displayName
        }
    }

    suspend fun clearBackupFolder() {
        settingsRepository.setBackupFolder(null, null)
    }

    suspend fun backupNow(force: Boolean = true): Result<BackupResult> = mutex.withLock {
        withContext(Dispatchers.IO) {
            runCatching {
                val settings = settingsRepository.getSnapshot()
                val uriString = settings.backupTreeUri
                    ?: error("No backup folder configured.")
                if (!force && !settings.backupDirty) {
                    error("No new changes to back up.")
                }

                val treeUri = Uri.parse(uriString)
                val treeDoc = DocumentFile.fromTreeUri(context, treeUri)
                    ?: error("Backup folder permission lost. Please re-select the folder.")
                if (!treeDoc.canWrite()) {
                    error("Backup folder is not writable. Please re-select the folder.")
                }

                val checkIns = checkInRepository.getAllSnapshot()
                val tags = checkInRepository.getTagsSnapshot()
                val nowUtc = Instant.now().toString()
                val payload = ValenceBackupPayload(
                    schemaVersion = 1,
                    app = "Valence",
                    exportedAtUtc = nowUtc,
                    tags = tags.toBackupTagsConfig(),
                    checkIns = checkIns.map { it.toBackupCheckIn() }
                )
                val jsonText = prettyJson.encodeToString(payload)

                writeJsonFile(treeDoc, PRIMARY_BACKUP_FILENAME, jsonText)

                var rollingName: String? = null
                if (settings.rollingDailyBackupEnabled) {
                    val candidateName = rollingFilename()
                    writeJsonFile(treeDoc, candidateName, jsonText)
                    rollingName = candidateName
                }

                val statusMsg = "Backed up ${checkIns.size} entries"
                settingsRepository.recordBackupOutcome(
                    timestampUtc = nowUtc,
                    statusMessage = statusMsg,
                    clearDirty = true,
                    autoBackupMillis = if (force) null else System.currentTimeMillis()
                )

                BackupResult(
                    checkInCount = checkIns.size,
                    primaryFileName = PRIMARY_BACKUP_FILENAME,
                    rollingFileName = rollingName,
                    exportedAtUtc = nowUtc
                )
            }.onFailure { error ->
                settingsRepository.recordBackupOutcome(
                    timestampUtc = null,
                    statusMessage = "Backup failed: ${error.message ?: "Unknown error"}",
                    clearDirty = false
                )
            }
        }
    }

    suspend fun autoBackupIfNeeded(): Result<BackupResult>? {
        val settings = settingsRepository.getSnapshot()
        if (settings.backupTreeUri == null || !settings.backupDirty) return null
        val elapsedSinceLastAuto = System.currentTimeMillis() - settings.lastAutoBackupEpochMillis
        if (elapsedSinceLastAuto < 60_000L) return null
        return backupNow(force = false)
    }

    suspend fun restoreFromUri(fileUri: Uri): Result<RestoreResult> = withContext(Dispatchers.IO) {
        runCatching {
            val rawJson = context.contentResolver.openInputStream(fileUri)?.use { stream ->
                stream.bufferedReader(Charsets.UTF_8).readText()
            } ?: error("Unable to read selected backup file.")

            val payload = lenientJson.decodeFromString<ValenceBackupPayload>(rawJson)
            val restoredCount = checkInRepository.restoreFromBackup(payload)
            RestoreResult(restoredCount = restoredCount)
        }
    }

    private fun writeJsonFile(treeDoc: DocumentFile, fileName: String, content: String) {
        val existing = treeDoc.findFile(fileName)
        val target = existing ?: treeDoc.createFile("application/json", fileName)
            ?: error("Could not create $fileName in backup folder.")
        context.contentResolver.openOutputStream(target.uri, "wt")?.use { out ->
            out.write(content.toByteArray(Charsets.UTF_8))
            out.flush()
        } ?: error("Could not open output stream for $fileName.")
    }
}
