package com.example.data

import com.example.data.local.AppSettingEntity
import com.example.data.local.DayMarkEntity
import com.example.data.local.ScheduleDao
import com.example.domain.CalendarDay
import com.example.domain.DayMarkType
import com.example.domain.ForecastStrategy
import com.example.domain.WeekStartMode
import com.example.domain.YearMonthKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ScheduleRepository(private val dao: ScheduleDao) {

    val allMarksFlow: Flow<Map<CalendarDay, DayMarkType>> = dao.observeAllMarks()
        .map { entities ->
            buildMap {
                entities.forEach { entity ->
                    val day = CalendarDay.fromKey(entity.dateKey) ?: return@forEach
                    val type = DayMarkType.fromStorage(entity.markType)
                    if (type != DayMarkType.WORK) {
                        put(day, type)
                    }
                }
            }
        }

    val settingsFlow: Flow<AppPreferences> = dao.observeSettings()
        .map { list ->
            val map = list.associate { it.key to it.value }
            AppPreferences(
                weekStartMode = WeekStartMode.fromStorage(map[KEY_WEEK_START]),
                darkTheme = map[KEY_DARK_THEME]?.toBooleanStrictOrNull() ?: false,
                forecastStrategy = ForecastStrategy.fromStorage(map[KEY_FORECAST_STRATEGY]),
            )
        }

    suspend fun setDayMark(day: CalendarDay, type: DayMarkType) {
        val key = day.toKey()
        if (type == DayMarkType.WORK) {
            dao.deleteMark(key)
        } else {
            dao.upsertMark(DayMarkEntity(dateKey = key, markType = type.storageValue))
        }
    }

    suspend fun clearMonth(yearMonth: YearMonthKey) {
        dao.deleteMarksByPrefix(yearMonth.storagePrefix())
    }

    suspend fun applyForecastToMonth(
        targetMonth: YearMonthKey,
        forecastedDays: Set<CalendarDay>,
    ) {
        // Remove previous DAY_OFF marks in the target month, keep HOLIDAY adjustments intact.
        dao.deleteMarksByPrefixAndType(
            prefix = targetMonth.storagePrefix(),
            markType = DayMarkType.DAY_OFF.storageValue,
        )
        val entities = forecastedDays
            .filter { it.toYearMonth() == targetMonth }
            .map { DayMarkEntity(dateKey = it.toKey(), markType = DayMarkType.DAY_OFF.storageValue) }
        if (entities.isNotEmpty()) {
            dao.upsertMarks(entities)
        }
    }

    suspend fun setWeekStartMode(mode: WeekStartMode) {
        dao.upsertSetting(AppSettingEntity(KEY_WEEK_START, mode.storageValue))
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        dao.upsertSetting(AppSettingEntity(KEY_DARK_THEME, enabled.toString()))
    }

    suspend fun setForecastStrategy(strategy: ForecastStrategy) {
        dao.upsertSetting(AppSettingEntity(KEY_FORECAST_STRATEGY, strategy.storageValue))
    }

    companion object {
        private const val KEY_WEEK_START = "week_start_mode"
        private const val KEY_DARK_THEME = "dark_theme_enabled"
        private const val KEY_FORECAST_STRATEGY = "forecast_strategy"
    }
}

data class AppPreferences(
    val weekStartMode: WeekStartMode = WeekStartMode.MONDAY_FIRST,
    val darkTheme: Boolean = false,
    val forecastStrategy: ForecastStrategy = ForecastStrategy.AUTO_PATTERN,
)
