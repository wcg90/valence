package com.valence.app.ui.log

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.valence.app.data.preferences.PickerMode
import com.valence.app.data.preferences.SettingsRepository
import com.valence.app.data.repository.CheckInRepository
import com.valence.app.domain.model.CheckIn
import com.valence.app.domain.model.Emotion
import com.valence.app.domain.model.Quadrant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class LogUiState(
    val pickerMode: PickerMode = PickerMode.UNIFIED_GRID,
    val selectedQuadrant: Quadrant? = null,
    val todayCount: Int = 0
)

class LogViewModel(
    private val checkInRepository: CheckInRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val selectedQuadrant = MutableStateFlow<Quadrant?>(null)
    private val currentDate = MutableStateFlow(LocalDate.now())

    val uiState: StateFlow<LogUiState> = combine(
        settingsRepository.settingsFlow,
        checkInRepository.allCheckInsFlow,
        selectedQuadrant,
        currentDate
    ) { settings, checkIns, quadrant, today ->
        val todayStr = today.toString()
        val todayCount = checkIns.count { it.logicalDate == todayStr }
        LogUiState(
            pickerMode = settings.pickerMode,
            selectedQuadrant = quadrant,
            todayCount = todayCount
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LogUiState()
    )

    fun refreshCurrentDate() {
        val now = LocalDate.now()
        if (currentDate.value != now) {
            currentDate.value = now
        }
    }

    fun togglePickerMode() {
        viewModelScope.launch {
            val next = if (uiState.value.pickerMode == PickerMode.UNIFIED_GRID) {
                PickerMode.QUADRANT_DRILLDOWN
            } else {
                PickerMode.UNIFIED_GRID
            }
            selectedQuadrant.value = null
            settingsRepository.setPickerMode(next)
        }
    }

    fun selectQuadrant(quadrant: Quadrant?) {
        selectedQuadrant.value = quadrant
    }

    fun logEmotion(emotion: Emotion, onLogged: (CheckIn) -> Unit = {}) {
        viewModelScope.launch {
            val saved = checkInRepository.logEmotionInstant(emotion)
            selectedQuadrant.value = null
            onLogged(saved)
        }
    }

    suspend fun getFreshCheckIn(id: String): CheckIn? = checkInRepository.getById(id)

    companion object {
        fun factory(
            checkInRepository: CheckInRepository,
            settingsRepository: SettingsRepository
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return LogViewModel(checkInRepository, settingsRepository) as T
            }
        }
    }
}
