package com.valence.app.ui.trends

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.valence.app.data.repository.CheckInRepository
import com.valence.app.domain.analytics.AnalyticsCalculator
import com.valence.app.domain.analytics.CalendarDaySummary
import com.valence.app.domain.analytics.DailyAveragePoint
import com.valence.app.domain.analytics.DateRangeOption
import com.valence.app.domain.analytics.QuadrantBreakdown
import com.valence.app.domain.analytics.TagCorrelation
import com.valence.app.domain.analytics.TimeOfDayStats
import com.valence.app.domain.model.CheckIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.YearMonth

data class TrendsUiState(
    val selectedRange: DateRangeOption = DateRangeOption.DAYS_30,
    val selectedMonth: YearMonth = YearMonth.now(),
    val allCheckIns: List<CheckIn> = emptyList(),
    val filteredCheckIns: List<CheckIn> = emptyList(),
    val quadrantBreakdown: QuadrantBreakdown = AnalyticsCalculator.computeQuadrantBreakdown(emptyList()),
    val dailyAverages: List<DailyAveragePoint> = emptyList(),
    val calendarDays: Map<LocalDate, CalendarDaySummary> = emptyMap(),
    val timeOfDayStats: List<TimeOfDayStats> = AnalyticsCalculator.computeTimeOfDayStats(emptyList()),
    val tagCorrelations: List<TagCorrelation> = emptyList(),
    val selectedCalendarDay: CalendarDaySummary? = null
)

class TrendsViewModel(
    checkInRepository: CheckInRepository
) : ViewModel() {

    private val selectedRange = MutableStateFlow(DateRangeOption.DAYS_30)
    private val selectedMonth = MutableStateFlow(YearMonth.now())
    private val selectedCalendarDate = MutableStateFlow<LocalDate?>(null)

    val uiState: StateFlow<TrendsUiState> = combine(
        checkInRepository.allCheckInsFlow,
        selectedRange,
        selectedMonth,
        selectedCalendarDate
    ) { allCheckIns, range, month, selectedDate ->
        val filtered = AnalyticsCalculator.filterByDateRange(allCheckIns, range)
        val calendarMap = AnalyticsCalculator.computeCalendarMonth(allCheckIns, month)
        TrendsUiState(
            selectedRange = range,
            selectedMonth = month,
            allCheckIns = allCheckIns,
            filteredCheckIns = filtered,
            quadrantBreakdown = AnalyticsCalculator.computeQuadrantBreakdown(filtered),
            dailyAverages = AnalyticsCalculator.computeDailyAverages(filtered),
            calendarDays = calendarMap,
            timeOfDayStats = AnalyticsCalculator.computeTimeOfDayStats(filtered),
            tagCorrelations = AnalyticsCalculator.computeTagCorrelations(filtered),
            selectedCalendarDay = selectedDate?.let { calendarMap[it] }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TrendsUiState()
    )

    fun selectRange(range: DateRangeOption) {
        selectedRange.value = range
    }

    fun previousMonth() {
        selectedMonth.value = selectedMonth.value.minusMonths(1)
        selectedCalendarDate.value = null
    }

    fun nextMonth() {
        selectedMonth.value = selectedMonth.value.plusMonths(1)
        selectedCalendarDate.value = null
    }

    fun selectCalendarDay(date: LocalDate?) {
        selectedCalendarDate.value = date
    }

    companion object {
        fun factory(checkInRepository: CheckInRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return TrendsViewModel(checkInRepository) as T
                }
            }
    }
}
