package com.example.chineselearningapp.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.chineselearningapp.core.datastore.AppPreferences
import com.example.chineselearningapp.domain.model.CheckInDay
import com.example.chineselearningapp.domain.model.CheckInDayState
import com.example.chineselearningapp.domain.model.CheckInResult
import com.example.chineselearningapp.domain.model.LevelState
import com.example.chineselearningapp.domain.model.StreakDisplay
import com.example.chineselearningapp.domain.model.StreakState
import com.example.chineselearningapp.domain.repository.CheckInRepository
import com.example.chineselearningapp.domain.repository.GoldRepository
import com.example.chineselearningapp.domain.repository.LevelRepository
import com.example.chineselearningapp.domain.repository.StreakRepository
import com.example.chineselearningapp.feature.home.data.RemoteHomeSystemsStore
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val levelState: LevelState = LevelState(level = 1, xpIntoLevel = 0, xpNeeded = 200),
    val streakDisplay: StreakDisplay = StreakDisplay(count = 0, isActiveToday = false),
    val streakState: StreakState = StreakState(),
    val goldBalance: Int = 0,
    val checkInWeek: List<CheckInDay> = emptyList(),
    val checkingIn: Boolean = false,
    val checkInError: String? = null,
    val audioVolume: Float = 1.0f,
    val completedLessonsCount: Int = 0,
) {
    val isCheckedInToday: Boolean
        get() = checkInWeek.any { it.state == CheckInDayState.TODAY_DONE }
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    levelRepository: LevelRepository,
    streakRepository: StreakRepository,
    goldRepository: GoldRepository,
    private val checkInRepository: CheckInRepository,
    private val homeSystemsStore: RemoteHomeSystemsStore,
    appPreferences: AppPreferences,
) : ViewModel() {

    private val checkingIn = MutableStateFlow(false)
    private val checkInError = MutableStateFlow<String?>(null)
    private val mutableCheckInEvents = MutableSharedFlow<CheckInResult.CheckedIn>(extraBufferCapacity = 1)
    val checkInEvents: SharedFlow<CheckInResult.CheckedIn> = mutableCheckInEvents.asSharedFlow()

    private val baseData = combine(
        levelRepository.observeLevel(),
        streakRepository.observeDisplay(),
        streakRepository.observeState(),
        goldRepository.observeBalance(),
        checkInRepository.observeWeek(),
    ) { level, streak, streakState, gold, week ->
        HomeBaseData(level, streak, streakState, gold, week)
    }

    val state: StateFlow<HomeUiState> = combine(
        baseData,
        checkingIn,
        checkInError,
        appPreferences.audioVolume,
        homeSystemsStore.completedLessonsCount,
    ) { base, isCheckingIn, error, volume, completedLessons ->
        HomeUiState(
            levelState = base.level,
            streakDisplay = base.streak,
            streakState = base.streakState,
            goldBalance = base.gold,
            checkInWeek = base.week,
            checkingIn = isCheckingIn,
            checkInError = error,
            audioVolume = volume,
            completedLessonsCount = completedLessons,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(),
    )

    fun bindIdentity(userId: String?) {
        viewModelScope.launch {
            try {
                homeSystemsStore.bindAndRefresh(userId)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Keep UI responsive if network is temporarily unavailable.
            }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            try {
                homeSystemsStore.refresh()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
            }
        }
    }

    fun observeMonth(yearMonth: com.example.chineselearningapp.domain.model.YearMonth) =
        checkInRepository.observeMonth(yearMonth)

    fun goldReceivedInMonth(yearMonth: com.example.chineselearningapp.domain.model.YearMonth) =
        checkInRepository.goldReceivedInMonth(yearMonth)

    val earliestMonth = checkInRepository.earliestMonth

    fun refreshMonth(yearMonth: com.example.chineselearningapp.domain.model.YearMonth) {
        viewModelScope.launch {
            try {
                checkInRepository.refreshMonth(yearMonth)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
            }
        }
    }

    fun checkInToday() {
        if (checkingIn.value || state.value.isCheckedInToday) return
        checkingIn.value = true
        checkInError.value = null
        viewModelScope.launch {
            try {
                val result = checkInRepository.checkInToday()
                if (result is CheckInResult.CheckedIn) {
                    mutableCheckInEvents.tryEmit(result)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                checkInError.value = "Không thể điểm danh lúc này. Vui lòng thử lại."
            } finally {
                checkingIn.value = false
            }
        }
    }

    private data class HomeBaseData(
        val level: LevelState,
        val streak: StreakDisplay,
        val streakState: StreakState,
        val gold: Int,
        val week: List<CheckInDay>,
    )
}
