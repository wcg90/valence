package com.valence.app

import com.valence.app.data.backup.BackupTagsConfig
import com.valence.app.data.backup.ValenceBackupPayload
import com.valence.app.data.backup.toBackupCheckIn
import com.valence.app.data.backup.toDomainOrNull
import com.valence.app.domain.analytics.DateRangeOption
import com.valence.app.domain.export.GeminiExportFormat
import com.valence.app.domain.export.GeminiExportFormatter
import com.valence.app.domain.model.CheckIn
import com.valence.app.domain.model.HealthContext
import com.valence.app.domain.model.Quadrant
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupAndGeminiExportTest {

    private val prettyJson = Json {
        prettyPrint = true
        encodeDefaults = true
        explicitNulls = true
    }

    @Test
    fun backupJsonContainsExactCrossAppSchemaAndRoundTrips() {
        val original = CheckIn(
            id = "550e8400-e29b-41d4-a716-446655440000",
            timestampUtc = "2026-12-17T15:02:00Z",
            timezoneOffset = "-05:00",
            logicalDate = "2026-12-17",
            epochMillis = 1_797_519_720_000L,
            emotionName = "Motivated",
            quadrant = Quadrant.HIGH_PLEASANT,
            energyScore = 5,
            pleasantnessScore = 5,
            tagsWho = listOf("Alone"),
            tagsWhere = listOf("Office"),
            tagsActivity = listOf("Working"),
            note = "Deep focus morning",
            healthContext = HealthContext(
                sleepDurationMinutes = 455,
                hrvRmssdMs = 58.4,
                restingHrBpm = 54,
                stepsToday = 3210,
                drinksToday = 1,
                drinksYesterday = 2
            )
        )

        val payload = ValenceBackupPayload(
            schemaVersion = 1,
            app = "Valence",
            exportedAtUtc = "2026-12-17T15:05:00Z",
            tags = BackupTagsConfig(who = listOf("Alone"), where = listOf("Office"), activity = listOf("Working")),
            checkIns = listOf(original.toBackupCheckIn())
        )

        val encoded = prettyJson.encodeToString(payload)
        assertTrue(encoded.contains("\"timestamp_utc\""))
        assertTrue(encoded.contains("\"timezone_offset\""))
        assertTrue(encoded.contains("\"logical_date\""))
        assertTrue(encoded.contains("\"emotion_name\""))
        assertTrue(encoded.contains("\"energy_score\""))
        assertTrue(encoded.contains("\"pleasantness_score\""))
        assertTrue(encoded.contains("\"tags_who\""))
        assertTrue(encoded.contains("\"tags_where\""))
        assertTrue(encoded.contains("\"tags_activity\""))
        assertTrue(encoded.contains("\"health_context\""))
        assertTrue(encoded.contains("\"sleep_duration_minutes\""))
        assertTrue(encoded.contains("\"hrv_rmssd_ms\""))
        assertTrue(encoded.contains("\"resting_hr_bpm\""))
        assertTrue(encoded.contains("\"steps_today\""))
        assertTrue(encoded.contains("\"drinks_today\""))
        assertTrue(encoded.contains("\"drinks_yesterday\""))

        val decoded = prettyJson.decodeFromString<ValenceBackupPayload>(encoded)
        val restored = decoded.checkIns.first().toDomainOrNull()
        assertNotNull(restored)
        assertEquals(original, restored)
    }

    @Test
    fun geminiExportBuildsCompactCsvAndJsonPrompts() {
        val checkIn = CheckIn(
            id = "1",
            timestampUtc = "2026-12-17T15:02:00Z",
            timezoneOffset = "-05:00",
            logicalDate = "2026-12-17",
            epochMillis = 1_797_519_720_000L,
            emotionName = "Calm",
            quadrant = Quadrant.LOW_PLEASANT,
            energyScore = 2,
            pleasantnessScore = 5,
            tagsWho = listOf("Alone"),
            tagsWhere = listOf("Home"),
            tagsActivity = listOf("Relaxing"),
            note = "Tea, quiet morning",
            healthContext = HealthContext(
                sleepDurationMinutes = 460,
                stepsToday = 1500,
                drinksToday = 0,
                drinksYesterday = 2
            )
        )

        val csvPrompt = GeminiExportFormatter.buildPrompt(
            checkIns = listOf(checkIn),
            range = DateRangeOption.DAYS_7,
            format = GeminiExportFormat.CSV
        )
        assertTrue(csvPrompt.contains("logical_date,local_time,tz,emotion"))
        assertTrue(csvPrompt.contains("2026-12-17,10:02,-05:00,Calm,LOW_PLEASANT,5,2"))
        assertTrue(csvPrompt.contains("460,,,1500,0,2,"))
        assertTrue(csvPrompt.contains("\"Tea, quiet morning\""))

        val jsonPrompt = GeminiExportFormatter.buildPrompt(
            checkIns = listOf(checkIn),
            range = DateRangeOption.DAYS_30,
            format = GeminiExportFormat.JSON
        )
        assertTrue(jsonPrompt.contains("\"emotion\":\"Calm\""))
        assertTrue(jsonPrompt.contains("\"sleep_min\":460"))
        assertTrue(jsonPrompt.contains("\"drinks_yesterday\":2"))
    }
}
