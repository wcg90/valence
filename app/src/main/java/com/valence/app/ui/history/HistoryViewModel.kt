package com.valence.app.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.valence.app.data.repository.CheckInRepository
import com.valence.app.domain.analytics.DateRangeOption
import com.valence.app.domain.history.HistoryFilter
import com.valence.app.domain.history.HistoryFilterEngine
import com.valence.app.domain.model.CheckIn
import com.valence.app.domain.model.Quadrant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.LocalDate
import java.time.format.DateTimeFormatter

data class HistoryDayGroup(
    val logicalDate: String,
    val displayHeader: String,
    val entries: List<CheckIn>
)

data class HistoryUiState(
    val groups: List<HistoryDayGroup> = emptyList(),
    val totalCount: Int = 0,
    val filteredCount: Int = 0,
    val filter: HistoryFilter = HistoryFilter(),
    val availableTags: List<String> = emptyList()
)

class HistoryViewModel(
    checkInRepository: CheckInRepository
) : ViewModel() {

    private val headerFormatter = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy")
    private val filterFlow = MutableStateFlow(HistoryFilter())
    private val currentDate = MutableStateFlow(LocalDate.now())

    val uiState: StateFlow<HistoryUiState> = combine(
        checkInRepository.allCheckInsFlow,
        checkInRepository.customTagsFlow,
        filterFlow,
        currentDate
    ) { list, customTags, filter, today ->
        val filtered = HistoryFilterEngine.filterCheckIns(list, filter, today)
        val yesterday = today.minusDays(1)
        val grouped = filtered
            .groupBy { it.logicalDate }
            .entries
            .sortedByDescending { it.key }
            .map { (dateStr, entries) ->
                val parsed = runCatching { LocalDate.parse(dateStr) }.getOrNull()
                val header = when (parsed) {
                    today -> "Today • ${parsed.format(headerFormatter)}"
                    yesterday -> "Yesterday • ${parsed.format(headerFormatter)}"
                    null -> dateStr
                    else -> parsed.format(headerFormatter)
                }
                HistoryDayGroup(
                    logicalDate = dateStr,
                    displayHeader = header,
                    entries = entries.sortedByDescending { it.epochMillis }
                )
            }
        HistoryUiState(
            groups = grouped,
            totalCount = list.size,
            filteredCount = filtered.size,
            filter = filter,
            availableTags = HistoryFilterEngine.collectAvailableTags(list, customTags)
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HistoryUiState()
    )

    fun refreshCurrentDate() {
        val now = LocalDate.now()
        if (currentDate.value != now) {
            currentDate.value = now
        }
    }

    fun setSearchQuery(query: String) {
        filterFlow.update { it.copy(query = query) }
    }

    fun toggleQuadrant(quadrant: Quadrant) {
        filterFlow.update { current ->
            current.copy(quadrant = if (current.quadrant == quadrant) null else quadrant)
        }
    }

    fun setEmotionFilter(emotionName: String?) {
        filterFlow.update { it.copy(emotionName = emotionName) }
    }

    fun setTagFilter(tag: String?) {
        filterFlow.update { it.copy(tag = tag) }
    }

    fun toggleHasNoteOnly() {
        filterFlow.update { it.copy(hasNoteOnly = !it.hasNoteOnly) }
    }

    fun setDateRangeFilter(range: DateRangeOption?) {
        filterFlow.update { it.copy(dateRange = range?.takeIf { r -> r != DateRangeOption.ALL }) }
    }

    fun applyDrillDownFilter(
        quadrant: Quadrant? = null,
        emotionName: String? = null,
        tag: String? = null,
        dateRange: DateRangeOption? = null
    ) {
        filterFlow.value = HistoryFilter(
            query = "",
            quadrant = quadrant,
            emotionName = emotionName,
            tag = tag,
            hasNoteOnly = false,
            dateRange = dateRange?.takeIf { it != DateRangeOption.ALL }
        )
    }

    fun clearAllFilters() {
        filterFlow.value = HistoryFilter()
    }

    companion object {
        fun factory(checkInRepository: CheckInRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return HistoryViewModel(checkInRepository) as T
                }
            }
    }
}
