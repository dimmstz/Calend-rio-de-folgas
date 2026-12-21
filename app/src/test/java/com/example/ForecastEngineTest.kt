package com.example

import com.example.domain.CalendarDay
import com.example.domain.DayMarkType
import com.example.domain.ForecastEngine
import com.example.domain.ForecastStrategy
import com.example.domain.WeekGoalStatus
import com.example.domain.WeekStartMode
import com.example.domain.YearMonthKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ForecastEngineTest {

    @Test
    fun leapYearAndDecemberRolloverAreAccurate() {
        assertEquals(29, YearMonthKey(2024, 2).daysInMonth())
        assertEquals(28, YearMonthKey(2025, 2).daysInMonth())
        assertEquals(YearMonthKey(2027, 1), YearMonthKey(2026, 12).next())
        assertEquals(YearMonthKey(2025, 12), YearMonthKey(2026, 1).previous())
    }

    @Test
    fun evaluateMonthGoalDetectsUnderOkAndOverWeeks() {
        val month = YearMonthKey(2026, 12)
        val marks = mapOf(
            CalendarDay(2026, 12, 5) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 6) to DayMarkType.DAY_OFF, // Week 1 = 2 (OK)
            CalendarDay(2026, 12, 12) to DayMarkType.DAY_OFF, // Week 2 = 1 (UNDER)
            CalendarDay(2026, 12, 18) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 19) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 20) to DayMarkType.DAY_OFF, // Week 3 = 3 (OVER)
        )
        val summary = ForecastEngine.evaluateMonthGoal(month, WeekStartMode.MONDAY_FIRST, marks)
        assertEquals(6, summary.totalDaysOffInMonth)
        assertTrue(summary.weeks.any { it.status == WeekGoalStatus.OK })
        assertTrue(summary.weeks.any { it.status == WeekGoalStatus.UNDER })
        assertTrue(summary.weeks.any { it.status == WeekGoalStatus.OVER })
    }

    @Test
    fun forecastGuaranteesTwoDaysOffPerWeekAndNoStreakOverSix() {
        val december = YearMonthKey(2026, 12)
        val marks = mapOf(
            CalendarDay(2026, 12, 5) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 6) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 12) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 13) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 19) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 20) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 26) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 27) to DayMarkType.DAY_OFF,
        )

        val forecast = ForecastEngine.generateNextMonthForecast(
            currentMonth = december,
            weekStartMode = WeekStartMode.MONDAY_FIRST,
            allMarks = marks,
            strategy = ForecastStrategy.AUTO_PATTERN,
            variationIndex = 0,
        )

        assertEquals(YearMonthKey(2027, 1), forecast.targetMonth)
        assertTrue(forecast.forecastedDays.all { it.toYearMonth() == YearMonthKey(2027, 1) })
        assertTrue(
            "Max work streak should be <= 6 but was ${forecast.maxWorkStreakDays}",
            forecast.maxWorkStreakDays <= 6
        )

        // Verify every full week inside January 2027 has exactly 2 days off.
        val janWeeks = ForecastEngine.buildMonthWeeks(YearMonthKey(2027, 1), WeekStartMode.MONDAY_FIRST)
        janWeeks.forEach { row ->
            val totalOffInWeek = row.count { day ->
                if (day.toYearMonth() == YearMonthKey(2027, 1)) {
                    day in forecast.forecastedDays
                } else {
                    marks[day] == DayMarkType.DAY_OFF
                }
            }
            if (row.all { it.toYearMonth() == YearMonthKey(2027, 1) }) {
                assertEquals("Full week $row must have 2 days off", 2, totalOffInWeek)
            }
        }
    }

    @Test
    fun whatsAppSummaryIncludesBothMonths() {
        val december = YearMonthKey(2026, 12)
        val marks = mapOf(
            CalendarDay(2026, 12, 12) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 25) to DayMarkType.HOLIDAY,
        )
        val goal = ForecastEngine.evaluateMonthGoal(december, WeekStartMode.MONDAY_FIRST, marks)
        val forecast = ForecastEngine.generateNextMonthForecast(
            currentMonth = december,
            weekStartMode = WeekStartMode.MONDAY_FIRST,
            allMarks = marks,
            strategy = ForecastStrategy.PRIORITIZE_SUNDAYS,
            variationIndex = 0,
        )
        val text = ForecastEngine.formatWhatsAppSummary(december, goal, marks, forecast)
        assertTrue(text.contains("Dezembro 2026"))
        assertTrue(text.contains("Janeiro 2027"))
        assertTrue(text.contains("12/12"))
        assertTrue(text.contains("25/12"))
    }
}
