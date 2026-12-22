package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AppPreferences
import com.example.data.ScheduleRepository
import com.example.domain.CalendarDay
import com.example.domain.DayMarkType
import com.example.domain.ForecastEngine
import com.example.domain.ForecastResult
import com.example.domain.ForecastStrategy
import com.example.domain.MonthGoalSummary
import com.example.domain.WeekStartMode
import com.example.domain.YearMonthKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ScheduleUiState(
    val currentMonth: YearMonthKey = YearMonthKey.current(),
    val today: CalendarDay = CalendarDay.today(),
    val weekStartMode: WeekStartMode = WeekStartMode.MONDAY_FIRST,
    val darkTheme: Boolean = false,
    val selectedStrategy: ForecastStrategy = ForecastStrategy.AUTO_PATTERN,
    val variationIndex: Int = 0,
    val isHolidayBrushMode: Boolean = false,
    val showTipBanner: Boolean = true,
    val allMarks: Map<CalendarDay, DayMarkType> = emptyMap(),
    val currentMonthWeeks: List<List<CalendarDay>> = emptyList(),
    val nextMonthWeeks: List<List<CalendarDay>> = emptyList(),
    val goalSummary: MonthGoalSummary = MonthGoalSummary(emptyList(), 0, 0, 0, 0, 0),
    val forecast: ForecastResult = ForecastResult(
        targetMonth = YearMonthKey.current().next(),
        forecastedDays = emptySet(),
        patternDescription = "",
        maxWorkStreakDays = 0,
        effectiveStrategy = ForecastStrategy.DOUBLE_OFF,
        variationNumber = 1,
    ),
    val nextDayOff: CalendarDay? = null,
    val nextMonthExistingMarksCount: Int = 0,
) {
    val isViewingCurrentMonth: Boolean
        get() = currentMonth == today.toYearMonth()
}

private data class LocalUiControls(
    val currentMonth: YearMonthKey = YearMonthKey.current(),
    val variationIndex: Int = 0,
    val isHolidayBrushMode: Boolean = false,
    val showTipBanner: Boolean = true,
)

class ScheduleViewModel(
    private val repository: ScheduleRepository,
) : ViewModel() {

    private val localControls = MutableStateFlow(LocalUiControls())

    val uiState: StateFlow<ScheduleUiState> = combine(
        localControls,
        repository.allMarksFlow,
        repository.settingsFlow,
    ) { controls, allMarks, prefs ->
        buildState(controls, allMarks, prefs)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = buildState(LocalUiControls(), emptyMap(), AppPreferences()),
    )

    private fun buildState(
        controls: LocalUiControls,
        allMarks: Map<CalendarDay, DayMarkType>,
        prefs: AppPreferences,
    ): ScheduleUiState {
        val today = CalendarDay.today()
        val month = controls.currentMonth
        val nextMonth = month.next()
        val currentWeeks = ForecastEngine.buildMonthWeeks(month, prefs.weekStartMode)
        val nextWeeks = ForecastEngine.buildMonthWeeks(nextMonth, prefs.weekStartMode)
        val goalSummary = ForecastEngine.evaluateMonthGoal(month, prefs.weekStartMode, allMarks)
        val forecast = ForecastEngine.generateNextMonthForecast(
            currentMonth = month,
            weekStartMode = prefs.weekStartMode,
            allMarks = allMarks,
            strategy = ForecastStrategy.AUTO_PATTERN,
            variationIndex = 0,
        )
        val nextDayOff = ForecastEngine.findNextDayOff(today, allMarks)
        val nextMonthCount = allMarks.keys.count { it.toYearMonth() == nextMonth }

        return ScheduleUiState(
            currentMonth = month,
            today = today,
            weekStartMode = prefs.weekStartMode,
            darkTheme = prefs.darkTheme,
            selectedStrategy = prefs.forecastStrategy,
            variationIndex = controls.variationIndex,
            isHolidayBrushMode = controls.isHolidayBrushMode,
            showTipBanner = controls.showTipBanner,
            allMarks = allMarks,
            currentMonthWeeks = currentWeeks,
            nextMonthWeeks = nextWeeks,
            goalSummary = goalSummary,
            forecast = forecast,
            nextDayOff = nextDayOff,
            nextMonthExistingMarksCount = nextMonthCount,
        )
    }

    fun onDayTapped(day: CalendarDay) {
        val state = uiState.value
        val currentMark = state.allMarks[day] ?: DayMarkType.WORK
        val targetMark = if (state.isHolidayBrushMode) {
            if (currentMark == DayMarkType.HOLIDAY) DayMarkType.WORK else DayMarkType.HOLIDAY
        } else {
            if (currentMark == DayMarkType.DAY_OFF) DayMarkType.WORK else DayMarkType.DAY_OFF
        }
        viewModelScope.launch {
            repository.setDayMark(day, targetMark)
        }
    }

    fun onDayLongPressed(day: CalendarDay) {
        val currentMark = uiState.value.allMarks[day] ?: DayMarkType.WORK
        val targetMark = if (currentMark == DayMarkType.HOLIDAY) DayMarkType.WORK else DayMarkType.HOLIDAY
        viewModelScope.launch {
            repository.setDayMark(day, targetMark)
        }
    }

    fun selectPreviousMonth() {
        localControls.value = localControls.value.copy(
            currentMonth = localControls.value.currentMonth.previous(),
            variationIndex = 0,
        )
    }

    fun selectNextMonth() {
        localControls.value = localControls.value.copy(
            currentMonth = localControls.value.currentMonth.next(),
            variationIndex = 0,
        )
    }

    fun selectMonth(yearMonth: YearMonthKey) {
        localControls.value = localControls.value.copy(
            currentMonth = yearMonth,
            variationIndex = 0,
        )
    }

    fun jumpToToday() {
        localControls.value = localControls.value.copy(
            currentMonth = YearMonthKey.current(),
            variationIndex = 0,
        )
    }

    fun setWeekStartMode(mode: WeekStartMode) {
        viewModelScope.launch {
            repository.setWeekStartMode(mode)
        }
    }

    fun toggleDarkTheme() {
        val nextValue = !uiState.value.darkTheme
        viewModelScope.launch {
            repository.setDarkTheme(nextValue)
        }
    }

    fun setHolidayBrushMode(enabled: Boolean) {
        localControls.value = localControls.value.copy(isHolidayBrushMode = enabled)
    }

    fun dismissTipBanner() {
        localControls.value = localControls.value.copy(showTipBanner = false)
    }

    fun selectForecastStrategy(strategy: ForecastStrategy) {
        localControls.value = localControls.value.copy(variationIndex = 0)
        viewModelScope.launch {
            repository.setForecastStrategy(strategy)
        }
    }

    fun cycleForecastVariation(): Int {
        val nextIndex = localControls.value.variationIndex + 1
        localControls.value = localControls.value.copy(variationIndex = nextIndex)
        return (nextIndex % 6) + 1
    }

    fun clearCurrentMonth() {
        val month = uiState.value.currentMonth
        viewModelScope.launch {
            repository.clearMonth(month)
        }
    }

    fun calculateAndMarkNextMonth(): ForecastResult {
        val snapshot = uiState.value
        val result = ForecastEngine.generateNextMonthForecast(
            currentMonth = snapshot.currentMonth,
            weekStartMode = snapshot.weekStartMode,
            allMarks = snapshot.allMarks,
            strategy = ForecastStrategy.AUTO_PATTERN,
            variationIndex = 0,
        )
        viewModelScope.launch {
            repository.applyForecastToMonth(result.targetMonth, result.forecastedDays)
        }
        return result
    }

    fun applyForecastAsCurrentMonth(): YearMonthKey {
        val snapshot = uiState.value
        val targetMonth = snapshot.forecast.targetMonth
        val forecastedDays = snapshot.forecast.forecastedDays
        viewModelScope.launch {
            repository.applyForecastToMonth(targetMonth, forecastedDays)
        }
        localControls.value = localControls.value.copy(
            currentMonth = targetMonth,
            variationIndex = 0,
        )
        return targetMonth
    }

    fun buildWhatsAppSummary(): String {
        val state = uiState.value
        return ForecastEngine.formatWhatsAppSummary(
            currentMonth = state.currentMonth,
            goalSummary = state.goalSummary,
            allMarks = state.allMarks,
            forecast = null,
        )
    }

    class Factory(private val repository: ScheduleRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(ScheduleViewModel::class.java)) {
                return ScheduleViewModel(repository) as T
            }
            throw IllegalArgumentException("ViewModel desconhecido: ${modelClass.name}")
        }
    }
}
