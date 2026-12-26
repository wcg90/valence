package com.valence.app.domain.history

import com.valence.app.domain.analytics.AnalyticsCalculator
import com.valence.app.domain.analytics.DateRangeOption
import com.valence.app.domain.model.CheckIn
import com.valence.app.domain.model.CustomTag
import com.valence.app.domain.model.Quadrant
import java.time.LocalDate

data class HistoryFilter(
    val query: String = "",
    val quadrant: Quadrant? = null,
    val emotionName: String? = null,
    val tag: String? = null,
    val hasNoteOnly: Boolean = false,
    val dateRange: DateRangeOption? = null
) {
    val isActive: Boolean
        get() = query.isNotBlank() ||
            quadrant != null ||
            emotionName != null ||
            tag != null ||
            hasNoteOnly ||
            dateRange != null
}

object HistoryFilterEngine {

    fun filterCheckIns(
        checkIns: List<CheckIn>,
        filter: HistoryFilter,
        today: LocalDate = LocalDate.now()
    ): List<CheckIn> {
        if (!filter.isActive) return checkIns

        val dateFiltered = if (filter.dateRange != null && filter.dateRange != DateRangeOption.ALL) {
            AnalyticsCalculator.filterByDateRange(checkIns, filter.dateRange, today)
        } else {
            checkIns
        }

        val normalizedQuery = filter.query.trim().lowercase()
        val normalizedEmotion = filter.emotionName?.trim()?.lowercase()
        val normalizedTag = filter.tag?.trim()?.lowercase()

        return dateFiltered.filter { checkIn ->
            if (filter.quadrant != null && checkIn.quadrant != filter.quadrant) {
                return@filter false
            }
            if (!normalizedEmotion.isNullOrEmpty() &&
                !checkIn.emotionName.equals(normalizedEmotion, ignoreCase = true)
            ) {
                return@filter false
            }
            if (!normalizedTag.isNullOrEmpty()) {
                val hasTag = checkIn.tagsWho.any { it.equals(normalizedTag, ignoreCase = true) } ||
                    checkIn.tagsWhere.any { it.equals(normalizedTag, ignoreCase = true) } ||
                    checkIn.tagsActivity.any { it.equals(normalizedTag, ignoreCase = true) }
                if (!hasTag) return@filter false
            }
            if (filter.hasNoteOnly && checkIn.note.isNullOrBlank()) {
                return@filter false
            }
            if (normalizedQuery.isNotEmpty()) {
                val matchesEmotion = checkIn.emotionName.lowercase().contains(normalizedQuery)
                val matchesNote = checkIn.note?.lowercase()?.contains(normalizedQuery) == true
                val matchesTags = checkIn.tagsWho.any { it.lowercase().contains(normalizedQuery) } ||
                    checkIn.tagsWhere.any { it.lowercase().contains(normalizedQuery) } ||
                    checkIn.tagsActivity.any { it.lowercase().contains(normalizedQuery) }
                if (!matchesEmotion && !matchesNote && !matchesTags) {
                    return@filter false
                }
            }
            true
        }
    }

    fun collectAvailableTags(
        checkIns: List<CheckIn>,
        customTags: List<CustomTag>
    ): List<String> {
        val seen = linkedMapOf<String, String>()
        customTags.forEach { tag ->
            val trimmed = tag.name.trim()
            if (trimmed.isNotEmpty()) {
                seen.putIfAbsent(trimmed.lowercase(), trimmed)
            }
        }
        checkIns.forEach { checkIn ->
            (checkIn.tagsWho + checkIn.tagsWhere + checkIn.tagsActivity).forEach { raw ->
                val trimmed = raw.trim()
                if (trimmed.isNotEmpty()) {
                    seen.putIfAbsent(trimmed.lowercase(), trimmed)
                }
            }
        }
        return seen.values.sortedBy { it.lowercase() }
    }
}
