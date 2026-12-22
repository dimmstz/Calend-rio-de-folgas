package com.example

import com.example.domain.CalendarDay
import com.example.domain.DayMarkType
import com.example.domain.DetectedModelKind
import com.example.domain.ForecastEngine
import com.example.domain.ForecastStrategy
import com.example.domain.WeekGoalStatus
import com.example.domain.WeekStartMode
import com.example.domain.YearMonthKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ForecastEngineTest {

    @Test
    fun leapYearAndDecemberRolloverAreAccurate() {
        assertEquals(29, YearMonthKey(2024, 2).daysInMonth())
        assertEquals(28, YearMonthKey(2025, 2).daysInMonth())
        assertEquals(YearMonthKey(2027, 1), YearMonthKey(2026, 12).next())
        assertEquals(YearMonthKey(2025, 12), YearMonthKey(2026, 1).previous())
        assertEquals(CalendarDay(2024, 2, 29), CalendarDay.fromKey("2024-02-29"))
        assertEquals(null, CalendarDay.fromKey("2025-02-29"))
        assertEquals(null, CalendarDay.fromKey("2026-02-31"))
        assertEquals(null, CalendarDay.fromKey("2026-04-31"))
    }

    @Test
    fun evaluateMonthGoalDetectsUnderOkAndOverWeeks() {
        val month = YearMonthKey(2026, 12)
        val marks = mapOf(
            CalendarDay(2026, 12, 5) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 6) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 12) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 18) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 19) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 20) to DayMarkType.DAY_OFF,
        )
        val summary = ForecastEngine.evaluateMonthGoal(month, WeekStartMode.MONDAY_FIRST, marks)
        assertEquals(6, summary.totalDaysOffInMonth)
        assertTrue(summary.weeks.any { it.status == WeekGoalStatus.OK })
        assertTrue(summary.weeks.any { it.status == WeekGoalStatus.UNDER })
        assertTrue(summary.weeks.any { it.status == WeekGoalStatus.OVER })
    }

    @Test
    fun fixedWeekdayDoubleOffPreservesExactUserPairInNextMonth() {
        // Every week in Dec 2026 user is off on Tuesday (1) and Wednesday (2)
        val december = YearMonthKey(2026, 12)
        val marks = mapOf(
            CalendarDay(2026, 12, 1) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 2) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 8) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 9) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 15) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 16) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 22) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 23) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 29) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 30) to DayMarkType.DAY_OFF,
        )

        val forecast = ForecastEngine.generateNextMonthForecast(
            currentMonth = december,
            weekStartMode = WeekStartMode.MONDAY_FIRST,
            allMarks = marks,
            strategy = ForecastStrategy.AUTO_PATTERN,
            variationIndex = 0,
        )

        assertEquals(DetectedModelKind.FIXED, forecast.detectedModel)
        assertTrue(forecast.patternDescription.contains("Ter e Qua"))
        val fullJanWeeks = ForecastEngine.buildMonthWeeks(YearMonthKey(2027, 1), WeekStartMode.MONDAY_FIRST)
            .filter { row -> row.all { it.toYearMonth() == YearMonthKey(2027, 1) } }
        fullJanWeeks.forEach { row ->
            val dows = row.filter { it in forecast.forecastedDays }.map { it.mondayBasedDow() }.sorted()
            assertEquals("Expected exact Tue+Wed fixed pair in $row", listOf(1, 2), dows)
        }
        assertTrue(forecast.maxWorkStreakDays <= 6)
    }

    @Test
    fun alternatingABPatternContinuesAlternatingInNextMonth() {
        // Dec 2026 Mon-Sun weeks:
        // W1 (Nov30-Dec6): Sat Dec 5 + Sun Dec 6 (5,6)
        // W2 (Dec7-Dec13): Wed Dec 9 + Thu Dec 10 (2,3)
        // W3 (Dec14-Dec20): Sat Dec 19 + Sun Dec 20 (5,6)
        // W4 (Dec21-Dec27): Wed Dec 23 + Thu Dec 24 (2,3)
        val december = YearMonthKey(2026, 12)
        val marks = mapOf(
            CalendarDay(2026, 12, 5) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 6) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 9) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 10) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 19) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 20) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 23) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 24) to DayMarkType.DAY_OFF,
        )

        val forecast = ForecastEngine.generateNextMonthForecast(
            currentMonth = december,
            weekStartMode = WeekStartMode.MONDAY_FIRST,
            allMarks = marks,
            strategy = ForecastStrategy.AUTO_PATTERN,
            variationIndex = 0,
        )

        assertEquals(DetectedModelKind.ALTERNATING_AB, forecast.detectedModel)
        assertTrue(forecast.patternDescription.startsWith("A/B:"))
        // Dec 25..31 already has 7 unmarked days in December, so the engine must not worsen it past 7.
        assertTrue(
            "Expected minimal transition streak (<= 7) but was ${forecast.maxWorkStreakDays}",
            forecast.maxWorkStreakDays <= 7,
        )
        // Verify full weeks inside January each preserve exactly 2 days off, with the first week
        // matching Wed+Thu (2,3) and subsequent weeks adjusted automatically to avoid > 6 work days.
        val fullJanWeeks = ForecastEngine.buildMonthWeeks(YearMonthKey(2027, 1), WeekStartMode.MONDAY_FIRST)
            .filter { row -> row.all { it.toYearMonth() == YearMonthKey(2027, 1) } }
        val janPairs = fullJanWeeks.map { row ->
            row.filter { it in forecast.forecastedDays }.map { it.mondayBasedDow() }.sorted()
        }
        assertEquals(listOf(2, 3), janPairs[0])
        assertTrue(janPairs.all { it.size == 2 })

        // Verify exact untouched A/B alternation when the two pairs don't violate the 6-day streak cap:
        // Sat+Sun (5,6) <-> Fri+Sat (4,5) -> max streak is 5-6 days!
        val safeMarks = mapOf(
            CalendarDay(2026, 12, 5) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 6) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 11) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 12) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 19) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 20) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 25) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 26) to DayMarkType.DAY_OFF,
        )
        val safeForecast = ForecastEngine.generateNextMonthForecast(
            currentMonth = december,
            weekStartMode = WeekStartMode.MONDAY_FIRST,
            allMarks = safeMarks,
            strategy = ForecastStrategy.AUTO_PATTERN,
            variationIndex = 0,
        )
        assertEquals(DetectedModelKind.ALTERNATING_AB, safeForecast.detectedModel)
        assertTrue(safeForecast.maxWorkStreakDays <= 6)
        val safeJanPairs = fullJanWeeks.map { row ->
            row.filter { it in safeForecast.forecastedDays }.map { it.mondayBasedDow() }.sorted()
        }
        assertEquals(listOf(4, 5), safeJanPairs[0])
        assertEquals(listOf(5, 6), safeJanPairs[1])
        assertEquals(listOf(4, 5), safeJanPairs[2])
    }

    @Test
    fun rotatingPlusOnePatternProjectsForwardIntoNextMonth() {
        // Consecutive weeks in Dec 2026 shifting +1 day each week:
        // W1 (Nov30-Dec6): Mon+Tue (0,1)
        // W2 (Dec7-Dec13): Tue+Wed (1,2)
        // W3 (Dec14-Dec20): Wed+Thu (2,3)
        // W4 (Dec21-Dec27): Thu+Fri (3,4)
        // W5 (Dec28-Jan3): Fri+Sat (4,5) -> Jan 1 (Fri) + Jan 2 (Sat)!
        val december = YearMonthKey(2026, 12)
        val marks = mapOf(
            CalendarDay(2026, 11, 30) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 1) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 8) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 9) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 16) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 17) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 24) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 25) to DayMarkType.DAY_OFF,
        )

        val forecast = ForecastEngine.generateNextMonthForecast(
            currentMonth = december,
            weekStartMode = WeekStartMode.MONDAY_FIRST,
            allMarks = marks,
            strategy = ForecastStrategy.AUTO_PATTERN,
            variationIndex = 0,
        )

        assertEquals(DetectedModelKind.ROTATING, forecast.detectedModel)
        assertTrue(forecast.patternDescription.contains("+1 dia/sem."))
        assertTrue(CalendarDay(2027, 1, 1) in forecast.forecastedDays)
        assertTrue(CalendarDay(2027, 1, 2) in forecast.forecastedDays)
        assertTrue(forecast.maxWorkStreakDays <= 6)
    }

    @Test
    fun prioritizeSundaysHonorsUserPreferredPartnerDay() {
        val december = YearMonthKey(2026, 12)
        val marks = mapOf(
            CalendarDay(2026, 12, 7) to DayMarkType.DAY_OFF,  // Mon
            CalendarDay(2026, 12, 13) to DayMarkType.DAY_OFF, // Sun
            CalendarDay(2026, 12, 14) to DayMarkType.DAY_OFF, // Mon
            CalendarDay(2026, 12, 20) to DayMarkType.DAY_OFF, // Sun
            CalendarDay(2026, 12, 21) to DayMarkType.DAY_OFF, // Mon
            CalendarDay(2026, 12, 27) to DayMarkType.DAY_OFF, // Sun
        )

        val forecast = ForecastEngine.generateNextMonthForecast(
            currentMonth = december,
            weekStartMode = WeekStartMode.MONDAY_FIRST,
            allMarks = marks,
            strategy = ForecastStrategy.PRIORITIZE_SUNDAYS,
            variationIndex = 0,
        )

        val fullJanWeeks = ForecastEngine.buildMonthWeeks(YearMonthKey(2027, 1), WeekStartMode.MONDAY_FIRST)
            .filter { row -> row.all { it.toYearMonth() == YearMonthKey(2027, 1) } }
        fullJanWeeks.forEach { row ->
            val dows = row.filter { it in forecast.forecastedDays }.map { it.mondayBasedDow() }.sorted()
            assertEquals("Expected Mon+Sun respecting user history in $row", listOf(0, 6), dows)
        }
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
            forecast.maxWorkStreakDays <= 6,
        )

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
    fun sundayFirstAndEmptyMonthProduceValidForecast() {
        val february = YearMonthKey(2026, 2)
        val forecast = ForecastEngine.generateNextMonthForecast(
            currentMonth = february,
            weekStartMode = WeekStartMode.SUNDAY_FIRST,
            allMarks = emptyMap(),
            strategy = ForecastStrategy.AUTO_PATTERN,
            variationIndex = 0,
        )
        assertEquals(YearMonthKey(2026, 3), forecast.targetMonth)
        assertEquals(DetectedModelKind.NONE, forecast.detectedModel)
        assertTrue(forecast.forecastedDays.isNotEmpty())
        assertTrue(forecast.forecastedDays.all { it.toYearMonth() == YearMonthKey(2026, 3) })
    }

    @Test
    fun alternatingAndVariationToggleChangeForecast() {
        val december = YearMonthKey(2026, 12)
        val base = ForecastEngine.generateNextMonthForecast(
            currentMonth = december,
            weekStartMode = WeekStartMode.MONDAY_FIRST,
            allMarks = emptyMap(),
            strategy = ForecastStrategy.ALTERNATING,
            variationIndex = 0,
        )
        val varied = ForecastEngine.generateNextMonthForecast(
            currentMonth = december,
            weekStartMode = WeekStartMode.MONDAY_FIRST,
            allMarks = emptyMap(),
            strategy = ForecastStrategy.ALTERNATING,
            variationIndex = 1,
        )
        assertNotEquals(base.forecastedDays, varied.forecastedDays)
    }

    @Test
    fun doubleOffStrategyPairsAdjacentDaysInFullWeeks() {
        val month = YearMonthKey(2026, 10)
        val forecast = ForecastEngine.generateNextMonthForecast(
            currentMonth = month,
            weekStartMode = WeekStartMode.MONDAY_FIRST,
            allMarks = emptyMap(),
            strategy = ForecastStrategy.DOUBLE_OFF,
            variationIndex = 0,
        )
        val fullNovWeeks = ForecastEngine.buildMonthWeeks(YearMonthKey(2026, 11), WeekStartMode.MONDAY_FIRST)
            .filter { row -> row.all { it.toYearMonth() == YearMonthKey(2026, 11) } }

        fullNovWeeks.forEach { row ->
            val offs = row.filter { it in forecast.forecastedDays }.sorted()
            assertEquals(2, offs.size)
            assertEquals(offs[0].plusDays(1), offs[1])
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

    @Test
    fun respects42HourWeeklyRuleWithTwoDaysOffPerWeek() {
        val december = YearMonthKey(2026, 12)
        val marks = mapOf(
            CalendarDay(2026, 12, 1) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 2) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 8) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 9) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 15) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 16) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 22) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 23) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 29) to DayMarkType.DAY_OFF,
            CalendarDay(2026, 12, 30) to DayMarkType.DAY_OFF,
        )
        val result = ForecastEngine.generateNextMonthForecast(
            currentMonth = december,
            weekStartMode = WeekStartMode.MONDAY_FIRST,
            allMarks = marks,
            strategy = ForecastStrategy.AUTO_PATTERN,
            variationIndex = 0,
        )
        assertEquals(5, result.maxWorkDaysInAnyWeek)
        assertEquals(42, result.weeklyHoursEstimate)
        assertEquals("8h24", result.dailyHoursLabel)
        assertTrue(result.patternDescription.contains("42h/sem"))
    }
}
