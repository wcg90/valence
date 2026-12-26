package com.valence.app

import com.valence.app.data.repository.CheckInRepository
import com.valence.app.domain.analytics.DateRangeOption
import com.valence.app.domain.history.HistoryFilter
import com.valence.app.domain.history.HistoryFilterEngine
import com.valence.app.domain.model.CheckIn
import com.valence.app.domain.model.CustomTag
import com.valence.app.domain.model.Quadrant
import com.valence.app.domain.model.TagCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HistoryFilterEngineTest {

    private val today = LocalDate.of(2026, 12, 25)

    private fun sample(): List<CheckIn> = listOf(
        CheckIn(
            id = "1",
            timestampUtc = "2026-12-25T14:00:00Z",
            timezoneOffset = "-05:00",
            logicalDate = "2026-12-25",
            epochMillis = 100L,
            emotionName = "Focused",
            quadrant = Quadrant.HIGH_PLEASANT,
            energyScore = 4,
            pleasantnessScore = 4,
            tagsWho = listOf("Alone"),
            tagsWhere = listOf("Office"),
            tagsActivity = listOf("Coding"),
            note = "Deep work sprint before lunch"
        ),
        CheckIn(
            id = "2",
            timestampUtc = "2026-12-20T18:00:00Z",
            timezoneOffset = "-05:00",
            logicalDate = "2026-12-20",
            epochMillis = 90L,
            emotionName = "Anxious",
            quadrant = Quadrant.HIGH_UNPLEASANT,
            energyScore = 5,
            pleasantnessScore = 2,
            tagsWho = listOf("Coworkers"),
            tagsWhere = listOf("Office"),
            tagsActivity = listOf("Meetings"),
            note = null
        ),
        CheckIn(
            id = "3",
            timestampUtc = "2026-11-01T12:00:00Z",
            timezoneOffset = "-05:00",
            logicalDate = "2026-11-01",
            epochMillis = 50L,
            emotionName = "Calm",
            quadrant = Quadrant.LOW_PLEASANT,
            energyScore = 2,
            pleasantnessScore = 5,
            tagsWho = listOf("Family"),
            tagsWhere = listOf("Home"),
            tagsActivity = listOf("Relaxing"),
            note = "Quiet Sunday coffee"
        )
    )

    @Test
    fun filtersByQueryAcrossEmotionNoteAndTagsCaseInsensitive() {
        val data = sample()
        assertEquals(listOf("1"), HistoryFilterEngine.filterCheckIns(data, HistoryFilter(query = "sprint"), today).map { it.id })
        assertEquals(listOf("2"), HistoryFilterEngine.filterCheckIns(data, HistoryFilter(query = "anx"), today).map { it.id })
        assertEquals(listOf("1", "2"), HistoryFilterEngine.filterCheckIns(data, HistoryFilter(query = "OFFICE"), today).map { it.id })
        assertEquals(listOf("3"), HistoryFilterEngine.filterCheckIns(data, HistoryFilter(query = "coffee"), today).map { it.id })
    }

    @Test
    fun filtersByQuadrantEmotionTagHasNoteAndDateRange() {
        val data = sample()

        assertEquals(
            listOf("2"),
            HistoryFilterEngine.filterCheckIns(data, HistoryFilter(quadrant = Quadrant.HIGH_UNPLEASANT), today).map { it.id }
        )
        assertEquals(
            listOf("3"),
            HistoryFilterEngine.filterCheckIns(data, HistoryFilter(emotionName = "calm"), today).map { it.id }
        )
        assertEquals(
            listOf("1", "2"),
            HistoryFilterEngine.filterCheckIns(data, HistoryFilter(tag = "office"), today).map { it.id }
        )
        assertEquals(
            listOf("1", "3"),
            HistoryFilterEngine.filterCheckIns(data, HistoryFilter(hasNoteOnly = true), today).map { it.id }
        )
        assertEquals(
            listOf("1", "2"),
            HistoryFilterEngine.filterCheckIns(data, HistoryFilter(dateRange = DateRangeOption.DAYS_7), today).map { it.id }
        )
        assertEquals(
            listOf("1"),
            HistoryFilterEngine.filterCheckIns(
                data,
                HistoryFilter(
                    tag = "Office",
                    hasNoteOnly = true,
                    dateRange = DateRangeOption.DAYS_30
                ),
                today
            ).map { it.id }
        )
    }

    @Test
    fun collectAvailableTagsMergesAndDeduplicatesCaseInsensitively() {
        val tags = HistoryFilterEngine.collectAvailableTags(
            checkIns = sample(),
            customTags = listOf(
                CustomTag(id = 1, category = TagCategory.WHERE, name = "office"),
                CustomTag(id = 2, category = TagCategory.ACTIVITY, name = "Walking")
            )
        )
        assertTrue(tags.contains("office"))
        assertFalse(tags.contains("Office"))
        assertTrue(tags.contains("Walking"))
        assertTrue(tags.contains("Coding"))
    }

    @Test
    fun replaceTagRenamesCaseInsensitivelyAndDeduplicates() {
        val (renamed, changed1) = CheckInRepository.replaceTag(
            tags = listOf("Office", "Home"),
            oldName = "office",
            newName = "Work"
        )
        assertTrue(changed1)
        assertEquals(listOf("Work", "Home"), renamed)

        val (deduped, changed2) = CheckInRepository.replaceTag(
            tags = listOf("Office", "Work", "Home"),
            oldName = "Office",
            newName = "Work"
        )
        assertTrue(changed2)
        assertEquals(listOf("Work", "Home"), deduped)

        val (unchanged, changed3) = CheckInRepository.replaceTag(
            tags = listOf("Home", "Gym"),
            oldName = "Office",
            newName = "Work"
        )
        assertFalse(changed3)
        assertEquals(listOf("Home", "Gym"), unchanged)
    }
}
