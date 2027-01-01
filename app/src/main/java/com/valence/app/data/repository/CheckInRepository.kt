package com.valence.app.data.repository

import androidx.room.withTransaction
import com.valence.app.data.backup.RestoreSummary
import com.valence.app.data.backup.ValenceBackupPayload
import com.valence.app.data.backup.toDomainOrNull
import com.valence.app.data.health.HealthConnectAvailability
import com.valence.app.data.health.HealthConnectManager
import com.valence.app.data.health.HealthContextBackfillPolicy
import com.valence.app.data.local.CustomTagEntity
import com.valence.app.data.local.HealthContextEmbedded
import com.valence.app.data.local.ValenceDatabase
import com.valence.app.data.local.toDomain
import com.valence.app.data.local.toEntity
import com.valence.app.domain.catalog.EmotionCatalog
import com.valence.app.domain.model.CheckIn
import com.valence.app.domain.model.CustomTag
import com.valence.app.domain.model.Emotion
import com.valence.app.domain.model.HealthContext
import com.valence.app.domain.model.TagCategory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong

class CheckInRepository(
    private val database: ValenceDatabase,
    private val healthConnectManager: HealthConnectManager,
    private val appScope: CoroutineScope,
    private val onCheckInsChanged: () -> Unit = {}
) {
    private val checkInDao = database.checkInDao()
    private val customTagDao = database.customTagDao()
    private val backfillMutex = Mutex()
    private val lastBackfillEpochMillis = AtomicLong(0L)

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
        onCheckInsChanged()
        launchHealthContextCapture(checkIn.id, instant)
        return checkIn
    }

    suspend fun logStructuredCheckIn(
        emotion: Emotion,
        tagsWho: List<String>,
        tagsWhere: List<String>,
        tagsActivity: List<String>,
        note: String?
    ): CheckIn {
        val now = ZonedDateTime.now()
        val instant = now.toInstant()
        val cleanedNote = note?.trim()?.takeIf { it.isNotEmpty() }
        val checkIn = CheckIn(
            id = UUID.randomUUID().toString(),
            timestampUtc = instant.toString(),
            timezoneOffset = formatZoneOffset(now),
            logicalDate = now.toLocalDate().toString(),
            epochMillis = instant.toEpochMilli(),
            emotionName = emotion.name,
            quadrant = emotion.quadrant,
            energyScore = emotion.energy,
            pleasantnessScore = emotion.pleasantness,
            tagsWho = tagsWho.distinct(),
            tagsWhere = tagsWhere.distinct(),
            tagsActivity = tagsActivity.distinct(),
            note = cleanedNote
        )
        checkInDao.upsert(checkIn.toEntity())
        onCheckInsChanged()
        launchHealthContextCapture(checkIn.id, instant)
        return checkIn
    }

    suspend fun getAllTagsSnapshot(): List<CustomTag> =
        customTagDao.getAllSnapshot().map { it.toDomain() }

    suspend fun getAllCheckInsSnapshot(): List<CheckIn> =
        checkInDao.getAllSnapshot().map { it.toDomain() }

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
        onCheckInsChanged()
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
            }
        }
    }

    suspend fun deleteCheckIn(id: String) {
        checkInDao.deleteById(id)
        onCheckInsChanged()
    }

    suspend fun getById(id: String): CheckIn? = checkInDao.getById(id)?.toDomain()

    suspend fun getLatestSnapshot(): CheckIn? = checkInDao.getLatest()?.toDomain()

    suspend fun countForDate(logicalDate: String): Int =
        checkInDao.countForLogicalDate(logicalDate)

    companion object {
        fun replaceTag(
            tags: List<String>,
            oldName: String,
            newName: String
        ): Pair<List<String>, Boolean> {
            var changed = false
            val replaced = tags.map { current ->
                if (current.equals(oldName, ignoreCase = true) && current != newName) {
                    changed = true
                    newName
                } else {
                    current
                }
            }.distinct()
            if (replaced.size != tags.size) {
                changed = true
            }
            return replaced to changed
        }
    }

    suspend fun backfillMissingHealthContext(
        daysBack: Int = HealthContextBackfillPolicy.DEFAULT_BACKFILL_DAYS,
        force: Boolean = false,
        limit: Int = 500
    ): Int = backfillMutex.withLock {
        withContext(Dispatchers.IO) {
            val nowMillis = System.currentTimeMillis()
            if (!HealthContextBackfillPolicy.shouldRunThrottled(
                    lastRunEpochMillis = lastBackfillEpochMillis.get(),
                    nowEpochMillis = nowMillis,
                    force = force
                )
            ) {
                return@withContext 0
            }

            val status = healthConnectManager.getStatus()
            if (status.availability != HealthConnectAvailability.AVAILABLE || !status.anyGranted) {
                return@withContext 0
            }

            lastBackfillEpochMillis.set(nowMillis)
            val sinceMillis = Instant.now().minus(daysBack.toLong(), ChronoUnit.DAYS).toEpochMilli()
            val candidates = checkInDao.getRecentMissingHealthContext(
                sinceEpochMillis = sinceMillis,
                limit = limit
            )
            var updatedCount = 0

            for (entity in candidates) {
                val existing = HealthContext(
                    sleepDurationMinutes = entity.healthContext.sleepDurationMinutes,
                    hrvRmssdMs = entity.healthContext.hrvRmssdMs,
                    restingHrBpm = entity.healthContext.restingHrBpm,
                    stepsToday = entity.healthContext.stepsToday,
                    drinksToday = entity.healthContext.drinksToday,
                    drinksYesterday = entity.healthContext.drinksYesterday
                )
                if (!HealthContextBackfillPolicy.isMissingGrantedMetric(existing, status)) {
                    continue
                }
                val fresh = runCatching {
                    healthConnectManager.captureSnapshot(Instant.ofEpochMilli(entity.epochMillis))
                }.getOrNull() ?: continue

                val merged = HealthContextBackfillPolicy.mergeForBackfill(existing, fresh)
                if (merged != existing) {
                    checkInDao.updateHealthContext(
                        id = entity.id,
                        sleepMinutes = merged.sleepDurationMinutes,
                        hrvMs = merged.hrvRmssdMs,
                        restingHrBpm = merged.restingHrBpm,
                        stepsToday = merged.stepsToday,
                        drinksToday = merged.drinksToday,
                        drinksYesterday = merged.drinksYesterday
                    )
                    updatedCount++
                }
            }
            updatedCount
        }
    }

    suspend fun refreshHealthContext(
        daysBack: Int = HealthContextBackfillPolicy.DEFAULT_REFRESH_DAYS,
        limit: Int = 500
    ): Int = backfillMutex.withLock {
        withContext(Dispatchers.IO) {
            val status = healthConnectManager.getStatus()
            if (status.availability != HealthConnectAvailability.AVAILABLE || !status.anyGranted) {
                return@withContext 0
            }

            lastBackfillEpochMillis.set(System.currentTimeMillis())
            val sinceMillis = Instant.now().minus(daysBack.toLong(), ChronoUnit.DAYS).toEpochMilli()
            val candidates = checkInDao.getRecentCheckIns(
                sinceEpochMillis = sinceMillis,
                limit = limit
            ).map { it.toDomain() }

            val updates = HealthContextBackfillPolicy.planRefreshUpdates(
                checkIns = candidates,
                status = status,
                fetchSnapshot = { instant ->
                    runCatching { healthConnectManager.captureSnapshot(instant) }.getOrNull()
                }
            )
            for (update in updates) {
                val context = update.updatedContext
                checkInDao.updateHealthContext(
                    id = update.checkInId,
                    sleepMinutes = context.sleepDurationMinutes,
                    hrvMs = context.hrvRmssdMs,
                    restingHrBpm = context.restingHrBpm,
                    stepsToday = context.stepsToday,
                    drinksToday = context.drinksToday,
                    drinksYesterday = context.drinksYesterday
                )
            }
            updates.size
        }
    }

    suspend fun getAllSnapshot(): List<CheckIn> = checkInDao.getAllSnapshot().map { it.toDomain() }

    suspend fun getTagsSnapshot(): List<CustomTag> = customTagDao.getAllSnapshot().map { it.toDomain() }

    suspend fun addCustomTag(category: TagCategory, name: String): Boolean {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return false
        val rowId = customTagDao.insertIgnore(
            CustomTagEntity(category = category.name, name = trimmed)
        )
        return rowId != -1L
    }

    suspend fun addOrGetExistingTag(category: TagCategory, name: String): String? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return null
        val existing = customTagDao.getAllSnapshot().firstOrNull {
            it.category == category.name && it.name.equals(trimmed, ignoreCase = true)
        }
        if (existing != null) return existing.name
        val rowId = customTagDao.insertIgnore(
            CustomTagEntity(category = category.name, name = trimmed)
        )
        return if (rowId != -1L) {
            trimmed
        } else {
            customTagDao.getAllSnapshot().firstOrNull {
                it.category == category.name && it.name.equals(trimmed, ignoreCase = true)
            }?.name ?: trimmed
        }
    }

    suspend fun renameCustomTag(id: Long, newName: String): Boolean {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return false
        var checkInsModified = false
        val succeeded = runCatching {
            database.withTransaction {
                val existing = customTagDao.getById(id) ?: return@withTransaction false
                if (existing.name == trimmed) return@withTransaction true

                // If UNIQUE(category, name) fails, SQLite throws and rolls back the transaction.
                customTagDao.updateName(id, trimmed)

                val category = runCatching { TagCategory.valueOf(existing.category) }.getOrNull()
                if (category != null) {
                    val allEntries = checkInDao.getAllSnapshot()
                    val modified = allEntries.mapNotNull { entity ->
                        when (category) {
                            TagCategory.WHO -> {
                                val (updatedList, changed) = replaceTag(entity.tagsWho, existing.name, trimmed)
                                if (changed) entity.copy(tagsWho = updatedList) else null
                            }
                            TagCategory.WHERE -> {
                                val (updatedList, changed) = replaceTag(entity.tagsWhere, existing.name, trimmed)
                                if (changed) entity.copy(tagsWhere = updatedList) else null
                            }
                            TagCategory.ACTIVITY -> {
                                val (updatedList, changed) = replaceTag(entity.tagsActivity, existing.name, trimmed)
                                if (changed) entity.copy(tagsActivity = updatedList) else null
                            }
                        }
                    }
                    if (modified.isNotEmpty()) {
                        checkInDao.upsertAll(modified)
                        checkInsModified = true
                    }
                }
                true
            }
        }.getOrDefault(false)

        if (succeeded && checkInsModified) {
            onCheckInsChanged()
        }
        return succeeded
    }

    suspend fun deleteCustomTag(id: Long) {
        customTagDao.deleteById(id)
    }

    suspend fun restoreFromBackup(payload: ValenceBackupPayload): RestoreSummary {
        val domainCheckIns = payload.checkIns.mapNotNull { it.toDomainOrNull() }
        val skippedCount = payload.checkIns.size - domainCheckIns.size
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
        onCheckInsChanged()
        return RestoreSummary(restoredCount = domainCheckIns.size, skippedCount = skippedCount)
    }

    private fun formatZoneOffset(zonedDateTime: ZonedDateTime): String {
        val id = zonedDateTime.offset.id
        return if (id == "Z") "+00:00" else id
    }
}
