package com.valence.app.data.repository

import androidx.room.withTransaction
import com.valence.app.data.backup.ValenceBackupPayload
import com.valence.app.data.backup.toDomainOrNull
import com.valence.app.data.health.HealthConnectManager
import com.valence.app.data.local.CustomTagEntity
import com.valence.app.data.local.HealthContextEmbedded
import com.valence.app.data.local.ValenceDatabase
import com.valence.app.data.local.toDomain
import com.valence.app.data.local.toEntity
import com.valence.app.data.preferences.SettingsRepository
import com.valence.app.domain.catalog.EmotionCatalog
import com.valence.app.domain.model.CheckIn
import com.valence.app.domain.model.CustomTag
import com.valence.app.domain.model.Emotion
import com.valence.app.domain.model.TagCategory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.UUID

class CheckInRepository(
    private val database: ValenceDatabase,
    private val settingsRepository: SettingsRepository,
    private val healthConnectManager: HealthConnectManager,
    private val appScope: CoroutineScope
) {
    private val checkInDao = database.checkInDao()
    private val customTagDao = database.customTagDao()

    val allCheckInsFlow: Flow<List<CheckIn>> =
        checkInDao.observeAll().map { entities -> entities.map { it.toDomain() } }

    val customTagsFlow: Flow<List<CustomTag>> =
        customTagDao.observeAll().map { entities -> entities.map { it.toDomain() } }

    suspend fun ensureDefaultTagsSeeded() {
        if (customTagDao.count() == 0) {
            val defaults = EmotionCatalog.defaultTags.flatMap { (category, names) ->
                names.map { name ->
                    CustomTagEntity(category = category.name, name = name)
                }
            }
            customTagDao.insertAllIgnore(defaults)
        }
    }

    suspend fun logEmotionInstant(emotion: Emotion): CheckIn {
        val now = ZonedDateTime.now()
        val instant = now.toInstant()
        val checkIn = CheckIn(
            id = UUID.randomUUID().toString(),
            timestampUtc = instant.toString(),
            timezoneOffset = formatZoneOffset(now),
            logicalDate = now.toLocalDate().toString(),
            epochMillis = instant.toEpochMilli(),
            emotionName = emotion.name,
            quadrant = emotion.quadrant,
            energyScore = emotion.energy,
            pleasantnessScore = emotion.pleasantness
        )
        checkInDao.upsert(checkIn.toEntity())
        settingsRepository.markBackupDirty()
        launchHealthContextCapture(checkIn.id, instant)
        return checkIn
    }

    suspend fun updateCheckIn(
        id: String,
        emotion: Emotion,
        timestampMillis: Long,
        tagsWho: List<String>,
        tagsWhere: List<String>,
        tagsActivity: List<String>,
        note: String?
    ) {
        val existing = checkInDao.getById(id) ?: return
        val zoned = Instant.ofEpochMilli(timestampMillis).atZone(ZoneId.systemDefault())
        val cleanedNote = note?.trim()?.takeIf { it.isNotEmpty() }
        val timestampChangedSignificantly =
            kotlin.math.abs(timestampMillis - existing.epochMillis) > 5 * 60_000L

        val updated = existing.copy(
            timestampUtc = zoned.toInstant().toString(),
            timezoneOffset = formatZoneOffset(zoned),
            logicalDate = zoned.toLocalDate().toString(),
            epochMillis = timestampMillis,
            emotionName = emotion.name,
            quadrant = emotion.quadrant.name,
            energyScore = emotion.energy,
            pleasantnessScore = emotion.pleasantness,
            tagsWho = tagsWho.distinct(),
            tagsWhere = tagsWhere.distinct(),
            tagsActivity = tagsActivity.distinct(),
            note = cleanedNote,
            healthContext = if (timestampChangedSignificantly) {
                HealthContextEmbedded()
            } else {
                existing.healthContext
            }
        )
        checkInDao.upsert(updated)
        settingsRepository.markBackupDirty()
        if (timestampChangedSignificantly) {
            launchHealthContextCapture(id, zoned.toInstant())
        }
    }

    private fun launchHealthContextCapture(checkInId: String, instant: Instant) {
        // Capture Health Connect metrics asynchronously without blocking the logging/editing flow.
        appScope.launch(Dispatchers.IO) {
            val snapshot = runCatching {
                healthConnectManager.captureSnapshot(instant)
            }.getOrNull() ?: return@launch

            if (snapshot.hasAnyMetric) {
                checkInDao.updateHealthContext(
                    id = checkInId,
                    sleepMinutes = snapshot.sleepDurationMinutes,
                    hrvMs = snapshot.hrvRmssdMs,
                    restingHrBpm = snapshot.restingHrBpm,
                    stepsToday = snapshot.stepsToday,
                    drinksToday = snapshot.drinksToday,
                    drinksYesterday = snapshot.drinksYesterday
                )
                settingsRepository.markBackupDirty()
            }
        }
    }

    suspend fun deleteCheckIn(id: String) {
        checkInDao.deleteById(id)
        settingsRepository.markBackupDirty()
    }

    suspend fun getById(id: String): CheckIn? = checkInDao.getById(id)?.toDomain()

    suspend fun getAllSnapshot(): List<CheckIn> = checkInDao.getAllSnapshot().map { it.toDomain() }

    suspend fun getTagsSnapshot(): List<CustomTag> = customTagDao.getAllSnapshot().map { it.toDomain() }

    suspend fun addCustomTag(category: TagCategory, name: String): Boolean {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return false
        val rowId = customTagDao.insertIgnore(
            CustomTagEntity(category = category.name, name = trimmed)
        )
        if (rowId != -1L) {
            settingsRepository.markBackupDirty()
            return true
        }
        return false
    }

    suspend fun renameCustomTag(id: Long, newName: String): Boolean {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return false
        return runCatching {
            customTagDao.updateName(id, trimmed)
        }.fold(
            onSuccess = {
                settingsRepository.markBackupDirty()
                true
            },
            onFailure = { false }
        )
    }

    suspend fun deleteCustomTag(id: Long) {
        customTagDao.deleteById(id)
        settingsRepository.markBackupDirty()
    }

    suspend fun restoreFromBackup(payload: ValenceBackupPayload): Int {
        val domainCheckIns = payload.checkIns.mapNotNull { it.toDomainOrNull() }
        val tagEntities = buildList {
            payload.tags.who.forEach { name ->
                val trimmed = name.trim()
                if (trimmed.isNotEmpty()) add(CustomTagEntity(category = TagCategory.WHO.name, name = trimmed))
            }
            payload.tags.where.forEach { name ->
                val trimmed = name.trim()
                if (trimmed.isNotEmpty()) add(CustomTagEntity(category = TagCategory.WHERE.name, name = trimmed))
            }
            payload.tags.activity.forEach { name ->
                val trimmed = name.trim()
                if (trimmed.isNotEmpty()) add(CustomTagEntity(category = TagCategory.ACTIVITY.name, name = trimmed))
            }
        }

        database.withTransaction {
            if (domainCheckIns.isNotEmpty()) {
                checkInDao.upsertAll(domainCheckIns.map { it.toEntity() })
            }
            if (tagEntities.isNotEmpty()) {
                customTagDao.insertAllIgnore(tagEntities)
            }
        }
        settingsRepository.markBackupDirty()
        return domainCheckIns.size
    }

    private fun formatZoneOffset(zonedDateTime: ZonedDateTime): String {
        val id = zonedDateTime.offset.id
        return if (id == "Z") "+00:00" else id
    }
}
