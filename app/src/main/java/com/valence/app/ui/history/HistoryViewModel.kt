package com.valence.app.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.valence.app.data.repository.CheckInRepository
import com.valence.app.domain.model.CheckIn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.format.DateTimeFormatter

data class HistoryDayGroup(
    val logicalDate: String,
    val displayHeader: String,
    val entries: List<CheckIn>
)

data class HistoryUiState(
    val groups: List<HistoryDayGroup> = emptyList(),
    val totalCount: Int = 0
)

class HistoryViewModel(
    checkInRepository: CheckInRepository
) : ViewModel() {

    private val headerFormatter = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy")

    val uiState: StateFlow<HistoryUiState> = checkInRepository.allCheckInsFlow
        .map { list ->
            val today = LocalDate.now()
            val yesterday = today.minusDays(1)
            val grouped = list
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
            HistoryUiState(groups = grouped, totalCount = list.size)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = HistoryUiState()
        )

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
