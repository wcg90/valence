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
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class LoggedBannerState(
    val checkIn: CheckIn,
    val bannerId: Long = System.nanoTime()
)

data class LogUiState(
    val pickerMode: PickerMode = PickerMode.UNIFIED_GRID,
    val selectedQuadrant: Quadrant? = null,
    val todayCount: Int = 0,
    val banner: LoggedBannerState? = null
)

class LogViewModel(
    private val checkInRepository: CheckInRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val selectedQuadrant = MutableStateFlow<Quadrant?>(null)
    private val bannerState = MutableStateFlow<LoggedBannerState?>(null)
    private var bannerDismissJob: Job? = null

    val uiState: StateFlow<LogUiState> = combine(
        settingsRepository.settingsFlow,
        checkInRepository.allCheckInsFlow,
        selectedQuadrant,
        bannerState
    ) { settings, checkIns, quadrant, banner ->
        val todayStr = LocalDate.now().toString()
        val todayCount = checkIns.count { it.logicalDate == todayStr }
        LogUiState(
            pickerMode = settings.pickerMode,
            selectedQuadrant = if (settings.pickerMode == PickerMode.QUADRANT_DRILLDOWN) quadrant else null,
            todayCount = todayCount,
            banner = banner
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LogUiState()
    )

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

    fun logEmotion(emotion: Emotion) {
        viewModelScope.launch {
            val saved = checkInRepository.logEmotionInstant(emotion)
            if (uiState.value.pickerMode == PickerMode.QUADRANT_DRILLDOWN) {
                selectedQuadrant.value = null
            }
            showBanner(saved)
        }
    }

    fun undoBanner() {
        val current = bannerState.value ?: return
        bannerDismissJob?.cancel()
        bannerState.value = null
        viewModelScope.launch {
            checkInRepository.deleteCheckIn(current.checkIn.id)
        }
    }

    fun dismissBanner() {
        bannerDismissJob?.cancel()
        bannerState.value = null
    }

    suspend fun getFreshCheckIn(id: String): CheckIn? = checkInRepository.getById(id)

    private fun showBanner(checkIn: CheckIn) {
        bannerDismissJob?.cancel()
        bannerState.value = LoggedBannerState(checkIn = checkIn)
        bannerDismissJob = viewModelScope.launch {
            delay(5_000L)
            bannerState.value = null
        }
    }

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
