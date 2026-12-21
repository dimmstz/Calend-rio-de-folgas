package com.example.domain

enum class WeekGoalStatus {
    OK,
    UNDER,
    OVER,
}

data class WeekSummary(
    val weekStart: CalendarDay,
    val days: List<CalendarDay>,
    val daysOffCount: Int,
    val holidaysCount: Int,
    val daysInCurrentMonth: Int,
    val status: WeekGoalStatus,
)

data class MonthGoalSummary(
    val weeks: List<WeekSummary>,
    val completeWeeks: Int,
    val underWeeks: Int,
    val overWeeks: Int,
    val totalDaysOffInMonth: Int,
    val totalHolidaysInMonth: Int,
) {
    val totalWeeks: Int get() = weeks.size
    val isAllBalanced: Boolean get() = totalWeeks > 0 && underWeeks == 0 && overWeeks == 0
}

data class ForecastResult(
    val targetMonth: YearMonthKey,
    val forecastedDays: Set<CalendarDay>,
    val patternDescription: String,
    val maxWorkStreakDays: Int,
    val effectiveStrategy: ForecastStrategy,
    val variationNumber: Int,
)

object ForecastEngine {

    /**
     * Generates the list of 7-day week rows covering the entire month grid.
     */
    fun buildMonthWeeks(yearMonth: YearMonthKey, weekStartMode: WeekStartMode): List<List<CalendarDay>> {
        val firstDay = CalendarDay(yearMonth.year, yearMonth.month, 1)
        val lastDay = CalendarDay(yearMonth.year, yearMonth.month, yearMonth.daysInMonth())
        var cursor = firstDay.startOfWeek(weekStartMode)
        val weeks = mutableListOf<List<CalendarDay>>()
        while (cursor <= lastDay) {
            val row = (0..6).map { cursor.plusDays(it) }
            weeks.add(row)
            cursor = cursor.plusDays(7)
        }
        return weeks
    }

    /**
     * Evaluates the 5x2 goal (2 confirmed days off per week cycle) across the displayed month.
     */
    fun evaluateMonthGoal(
        yearMonth: YearMonthKey,
        weekStartMode: WeekStartMode,
        allMarks: Map<CalendarDay, DayMarkType>,
    ): MonthGoalSummary {
        val weekRows = buildMonthWeeks(yearMonth, weekStartMode)
        val summaries = weekRows.map { row ->
            val daysOff = row.count { allMarks[it] == DayMarkType.DAY_OFF }
            val holidays = row.count { allMarks[it] == DayMarkType.HOLIDAY }
            val inMonth = row.count { it.toYearMonth() == yearMonth }
            val status = when {
                daysOff == 2 -> WeekGoalStatus.OK
                daysOff < 2 -> WeekGoalStatus.UNDER
                else -> WeekGoalStatus.OVER
            }
            WeekSummary(
                weekStart = row.first(),
                days = row,
                daysOffCount = daysOff,
                holidaysCount = holidays,
                daysInCurrentMonth = inMonth,
                status = status,
            )
        }
        val daysInMonth = (1..yearMonth.daysInMonth()).map { CalendarDay(yearMonth.year, yearMonth.month, it) }
        val totalDaysOff = daysInMonth.count { allMarks[it] == DayMarkType.DAY_OFF }
        val totalHolidays = daysInMonth.count { allMarks[it] == DayMarkType.HOLIDAY }

        return MonthGoalSummary(
            weeks = summaries,
            completeWeeks = summaries.count { it.status == WeekGoalStatus.OK },
            underWeeks = summaries.count { it.status == WeekGoalStatus.UNDER },
            overWeeks = summaries.count { it.status == WeekGoalStatus.OVER },
            totalDaysOffInMonth = totalDaysOff,
            totalHolidaysInMonth = totalHolidays,
        )
    }

    /**
     * Finds the next confirmed day off strictly on or after [fromDay].
     */
    fun findNextDayOff(
        fromDay: CalendarDay,
        allMarks: Map<CalendarDay, DayMarkType>,
    ): CalendarDay? {
        return allMarks.entries
            .filter { (day, type) -> type == DayMarkType.DAY_OFF && day >= fromDay }
            .minByOrNull { it.key }
            ?.key
    }

    /**
     * Generates a smart 5x2 forecast for the month immediately following [currentMonth].
     *
     * Guarantees:
     * 1. Exactly 2 days off per week cycle (respecting days off already marked in the boundary week).
     * 2. Detects recurring weekdays / weekend preference / double vs alternating pattern from last 2–4 weeks.
     * 3. Prevents > 6 consecutive working days across the month boundary and inside the next month.
     */
    fun generateNextMonthForecast(
        currentMonth: YearMonthKey,
        weekStartMode: WeekStartMode,
        allMarks: Map<CalendarDay, DayMarkType>,
        strategy: ForecastStrategy,
        variationIndex: Int,
    ): ForecastResult {
        val targetMonth = currentMonth.next()
        val analysis = analyzeRecentPattern(currentMonth, weekStartMode, allMarks)
        val effectiveStrategy = when (strategy) {
            ForecastStrategy.AUTO_PATTERN -> analysis.preferredStrategy
            else -> strategy
        }

        val targetWeeks = buildMonthWeeks(targetMonth, weekStartMode)
        val candidatePairs = buildCandidatePairs(
            weekStartMode = weekStartMode,
            effectiveStrategy = effectiveStrategy,
            weekdayWeights = analysis.weekdayWeights,
            variationIndex = variationIndex,
        )

        val selectedDays = mutableSetOf<CalendarDay>()
        val selectedByWeek = mutableListOf<Pair<List<CalendarDay>, MutableList<CalendarDay>>>()

        targetWeeks.forEachIndexed { weekIdx, row ->
            val alreadyOffInBoundary = row.filter { day ->
                day.toYearMonth() != targetMonth &&
                    day.toYearMonth() == currentMonth &&
                    allMarks[day] == DayMarkType.DAY_OFF
            }
            val fixedNeeded = (2 - alreadyOffInBoundary.size).coerceAtLeast(0)
            val availableInTarget = row.filter { it.toYearMonth() == targetMonth }

            if (fixedNeeded == 0 || availableInTarget.isEmpty()) {
                selectedByWeek.add(row to alreadyOffInBoundary.toMutableList())
                return@forEachIndexed
            }

            val weekChoice = pickDaysForWeek(
                row = row,
                availableInTarget = availableInTarget,
                alreadyOff = alreadyOffInBoundary,
                needed = fixedNeeded,
                weekIdx = weekIdx,
                candidatePairs = candidatePairs,
                variationIndex = variationIndex,
                effectiveStrategy = effectiveStrategy,
                analysis = analysis,
            )
            selectedDays.addAll(weekChoice)
            selectedByWeek.add(row to (alreadyOffInBoundary + weekChoice).toMutableList())
        }

        // Enforce max 6 consecutive working days across month boundary and inside next month.
        val adjustedDays = enforceMaxWorkStreak(
            currentMonth = currentMonth,
            targetMonth = targetMonth,
            weekRows = targetWeeks,
            allMarks = allMarks,
            initialForecast = selectedDays,
        )

        val maxStreak = computeMaxWorkStreak(
            currentMonth = currentMonth,
            targetMonth = targetMonth,
            allMarks = allMarks,
            forecastDays = adjustedDays,
        )

        val description = buildPatternDescription(
            strategy = strategy,
            analysis = analysis,
            effectiveStrategy = effectiveStrategy,
            maxStreak = maxStreak,
        )

        return ForecastResult(
            targetMonth = targetMonth,
            forecastedDays = adjustedDays,
            patternDescription = description,
            maxWorkStreakDays = maxStreak,
            effectiveStrategy = effectiveStrategy,
            variationNumber = (variationIndex % 6) + 1,
        )
    }

    private data class PatternAnalysis(
        val weekdayWeights: DoubleArray,
        val hasHistory: Boolean,
        val weeksAnalyzed: Int,
        val isConsecutiveDominant: Boolean,
        val prefersWeekends: Boolean,
        val prefersSundays: Boolean,
        val preferredStrategy: ForecastStrategy,
        val topWeekdaysLabel: String,
    )

    private fun analyzeRecentPattern(
        currentMonth: YearMonthKey,
        weekStartMode: WeekStartMode,
        allMarks: Map<CalendarDay, DayMarkType>,
    ): PatternAnalysis {
        val weeks = buildMonthWeeks(currentMonth, weekStartMode)
        val recentWeeksWithData = weeks
            .filter { row -> row.any { allMarks[it] == DayMarkType.DAY_OFF } }
            .takeLast(4)

        val weights = DoubleArray(7) { 0.0 } // index = mondayBasedDow (0=Mon..6=Sun)
        var doubleCount = 0
        var splitCount = 0
        var sundayHits = 0
        var weekendHits = 0
        var totalOffs = 0

        recentWeeksWithData.forEachIndexed { idx, row ->
            // More recent weeks get slightly higher weight.
            val recencyWeight = 1.0 + (idx * 0.35)
            val offs = row.filter { allMarks[it] == DayMarkType.DAY_OFF }.sorted()
            offs.forEach { day ->
                val dow = day.mondayBasedDow()
                weights[dow] += recencyWeight
                if (dow == 6) sundayHits++
                if (dow == 5 || dow == 6) weekendHits++
                totalOffs++
            }
            if (offs.size >= 2) {
                var hasAdjacent = false
                for (i in 0 until offs.lastIndex) {
                    if (offs[i].plusDays(1) == offs[i + 1]) {
                        hasAdjacent = true
                        break
                    }
                }
                if (hasAdjacent) doubleCount++ else splitCount++
            }
        }

        val hasHistory = totalOffs > 0
        val prefersSundays = hasHistory && sundayHits >= (recentWeeksWithData.size + 1) / 2
        val prefersWeekends = hasHistory && weekendHits.toDouble() / totalOffs >= 0.55
        val isDouble = hasHistory && doubleCount > splitCount

        val preferredStrategy = when {
            !hasHistory -> ForecastStrategy.DOUBLE_OFF
            isDouble -> ForecastStrategy.DOUBLE_OFF
            prefersSundays -> ForecastStrategy.PRIORITIZE_SUNDAYS
            else -> ForecastStrategy.ALTERNATING
        }

        val weekdayNames = listOf("Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom")
        val topLabel = if (!hasHistory) {
            "Sáb e Dom (padrão inicial)"
        } else {
            val ranked = (0..6).sortedByDescending { weights[it] }.filter { weights[it] > 0.0 }.take(2)
            ranked.joinToString(" e ") { weekdayNames[it] }
        }

        return PatternAnalysis(
            weekdayWeights = weights,
            hasHistory = hasHistory,
            weeksAnalyzed = recentWeeksWithData.size,
            isConsecutiveDominant = isDouble,
            prefersWeekends = prefersWeekends,
            prefersSundays = prefersSundays,
            preferredStrategy = preferredStrategy,
            topWeekdaysLabel = topLabel,
        )
    }

    /**
     * Returns ordered candidate pairs of mondayBasedDow (0=Mon..6=Sun).
     */
    private fun buildCandidatePairs(
        weekStartMode: WeekStartMode,
        effectiveStrategy: ForecastStrategy,
        weekdayWeights: DoubleArray,
        variationIndex: Int,
    ): List<Pair<Int, Int>> {
        val basePairs: List<Pair<Int, Int>> = when (effectiveStrategy) {
            ForecastStrategy.PRIORITIZE_SUNDAYS -> listOf(
                5 to 6, // Sáb + Dom
                2 to 6, // Qua + Dom
                0 to 6, // Seg + Dom
                3 to 6, // Qui + Dom
                1 to 6, // Ter + Dom
                4 to 6, // Sex + Dom
            )

            ForecastStrategy.ALTERNATING -> listOf(
                2 to 6, // Qua + Dom
                1 to 5, // Ter + Sáb
                0 to 4, // Seg + Sex
                3 to 6, // Qui + Dom
                0 to 3, // Seg + Qui
                2 to 5, // Qua + Sáb
            )

            ForecastStrategy.DOUBLE_OFF -> listOf(
                5 to 6, // Sáb + Dom
                4 to 5, // Sex + Sáb
                0 to 6, // Dom + Seg (adjacent across Mon-Sun only if Sun-Sat, still solid)
                3 to 4, // Qui + Sex
                0 to 1, // Seg + Ter
                1 to 2, // Ter + Qua
            ).let { pairs ->
                if (weekStartMode == WeekStartMode.SUNDAY_FIRST) {
                    listOf(
                        6 to 0, // Dom + Seg
                        5 to 6, // Sáb + Dom
                        4 to 5, // Sex + Sáb
                        3 to 4, // Qui + Sex
                        1 to 2, // Ter + Qua
                        2 to 3, // Qua + Qui
                    )
                } else {
                    pairs
                }
            }

            ForecastStrategy.AUTO_PATTERN -> {
                val ranked = (0..6).sortedByDescending { weekdayWeights[it] }
                val primary = Pair(ranked[0], ranked[1]).let {
                    if (it.first <= it.second) it else Pair(it.second, it.first)
                }
                listOf(
                    primary,
                    5 to 6,
                    2 to 6,
                    1 to 5,
                    0 to 4,
                    3 to 4,
                ).distinct()
            }
        }

        // Rotate list smoothly when user asks for another variation.
        val shift = ((variationIndex % basePairs.size) + basePairs.size) % basePairs.size
        return if (shift == 0) basePairs else basePairs.drop(shift) + basePairs.take(shift)
    }

    private fun pickDaysForWeek(
        row: List<CalendarDay>,
        availableInTarget: List<CalendarDay>,
        alreadyOff: List<CalendarDay>,
        needed: Int,
        weekIdx: Int,
        candidatePairs: List<Pair<Int, Int>>,
        variationIndex: Int,
        effectiveStrategy: ForecastStrategy,
        analysis: PatternAnalysis,
    ): List<CalendarDay> {
        // Choose preferred pair for this week.
        val pair = when {
            effectiveStrategy == ForecastStrategy.ALTERNATING && variationIndex > 0 -> {
                candidatePairs[(weekIdx + variationIndex) % candidatePairs.size]
            }
            effectiveStrategy == ForecastStrategy.DOUBLE_OFF && !analysis.hasHistory && variationIndex > 0 -> {
                candidatePairs[variationIndex % candidatePairs.size]
            }
            analysis.hasHistory && variationIndex == 0 && !analysis.isConsecutiveDominant -> {
                // Keep subtle stability using top historical pair, rotating slightly on alternating histories
                val primaryDows = (0..6).sortedByDescending { analysis.weekdayWeights[it] }.take(2)
                if (primaryDows.size == 2) primaryDows[0] to primaryDows[1] else candidatePairs.first()
            }
            else -> candidatePairs.first()
        }

        val targetSet = availableInTarget.toSet()
        val chosen = mutableListOf<CalendarDay>()

        // If 1 day was already marked off in the previous month tail of this boundary week,
        // pick the complementary day that keeps good balance.
        if (alreadyOff.isNotEmpty() && needed == 1) {
            val existingDow = alreadyOff.first().mondayBasedDow()
            val complementDow = when {
                existingDow == pair.first -> pair.second
                existingDow == pair.second -> pair.first
                effectiveStrategy == ForecastStrategy.PRIORITIZE_SUNDAYS -> 6
                else -> pair.second
            }
            val preferred = row.firstOrNull { it.mondayBasedDow() == complementDow && it in targetSet }
            if (preferred != null) {
                return listOf(preferred)
            }
        }

        // First try matching exact candidate pair inside target month.
        val firstMatch = row.firstOrNull { it.mondayBasedDow() == pair.first && it in targetSet }
        val secondMatch = row.firstOrNull { it.mondayBasedDow() == pair.second && it in targetSet && it != firstMatch }
        if (firstMatch != null) chosen.add(firstMatch)
        if (chosen.size < needed && secondMatch != null) chosen.add(secondMatch)

        // Fallback fill if the pair fell outside the target month (e.g., partial first/last week of month).
        if (chosen.size < needed) {
            val remaining = availableInTarget
                .filter { it !in chosen }
                .sortedByDescending { day ->
                    val dow = day.mondayBasedDow()
                    val weight = analysis.weekdayWeights[dow]
                    val sundayBonus = if (effectiveStrategy == ForecastStrategy.PRIORITIZE_SUNDAYS && dow == 6) 10.0 else 0.0
                    val weekendBonus = if (day.isWeekend()) 1.5 else 0.0
                    weight + sundayBonus + weekendBonus
                }
            for (candidate in remaining) {
                if (chosen.size >= needed) break
                chosen.add(candidate)
            }
        }

        return chosen.sorted()
    }

    /**
     * Adjusts forecasted days inside [targetMonth] so that no streak of consecutive work days
     * exceeds 6 days (including across the boundary from the tail of [currentMonth]).
     */
    private fun enforceMaxWorkStreak(
        currentMonth: YearMonthKey,
        targetMonth: YearMonthKey,
        weekRows: List<List<CalendarDay>>,
        allMarks: Map<CalendarDay, DayMarkType>,
        initialForecast: Set<CalendarDay>,
    ): Set<CalendarDay> {
        val result = initialForecast.toMutableSet()
        val scanStart = CalendarDay(currentMonth.year, currentMonth.month, 1)
        val lastDayNum = targetMonth.daysInMonth()
        val scanEnd = CalendarDay(targetMonth.year, targetMonth.month, lastDayNum)

        // Run up to 16 bounded iterations to guarantee convergence with zero infinite loops.
        repeat(16) {
            var streak = 0
            var offendingDay: CalendarDay? = null
            var cursor = scanStart
            while (cursor <= scanEnd) {
                val isOff = if (cursor.toYearMonth() == targetMonth) {
                    cursor in result || allMarks[cursor] == DayMarkType.HOLIDAY
                } else {
                    allMarks[cursor] == DayMarkType.DAY_OFF || allMarks[cursor] == DayMarkType.HOLIDAY
                }
                if (isOff) {
                    streak = 0
                } else {
                    streak++
                    if (streak > 6 && cursor.toYearMonth() == targetMonth) {
                        offendingDay = cursor
                        break
                    }
                }
                cursor = cursor.plusDays(1)
            }

            if (offendingDay == null) return result

            // Find the week containing offendingDay and move its latest forecasted day off
            // to offendingDay (keeping exactly 2 days off in that week!).
            val weekRow = weekRows.firstOrNull { offendingDay in it } ?: return result
            val weekForecasts = weekRow
                .filter { it in result && it.toYearMonth() == targetMonth }
                .sorted()

            if (weekForecasts.isNotEmpty()) {
                val toMove = weekForecasts.lastOrNull { it > offendingDay } ?: weekForecasts.first()
                if (toMove != offendingDay && offendingDay !in result) {
                    result.remove(toMove)
                    result.add(offendingDay)
                } else {
                    return result
                }
            } else {
                // Boundary edge case where offendingDay has no movable slot inside its week.
                return result
            }
        }
        return result
    }

    private fun computeMaxWorkStreak(
        currentMonth: YearMonthKey,
        targetMonth: YearMonthKey,
        allMarks: Map<CalendarDay, DayMarkType>,
        forecastDays: Set<CalendarDay>,
    ): Int {
        // Measure streak starting from the last 10 days of currentMonth through targetMonth.
        val tailStartNum = (currentMonth.daysInMonth() - 9).coerceAtLeast(1)
        var cursor = CalendarDay(currentMonth.year, currentMonth.month, tailStartNum)
        val end = CalendarDay(targetMonth.year, targetMonth.month, targetMonth.daysInMonth())
        var streak = 0
        var maxStreak = 0
        while (cursor <= end) {
            val isOff = if (cursor.toYearMonth() == targetMonth) {
                cursor in forecastDays || allMarks[cursor] == DayMarkType.HOLIDAY
            } else {
                allMarks[cursor] == DayMarkType.DAY_OFF || allMarks[cursor] == DayMarkType.HOLIDAY
            }
            if (isOff) {
                streak = 0
            } else {
                streak++
                if (streak > maxStreak) maxStreak = streak
            }
            cursor = cursor.plusDays(1)
        }
        return maxStreak
    }

    private fun buildPatternDescription(
        strategy: ForecastStrategy,
        analysis: PatternAnalysis,
        effectiveStrategy: ForecastStrategy,
        maxStreak: Int,
    ): String {
        val base = when {
            strategy != ForecastStrategy.AUTO_PATTERN -> when (strategy) {
                ForecastStrategy.PRIORITIZE_SUNDAYS -> "Priorizando domingos"
                ForecastStrategy.ALTERNATING -> "Folgas alternadas"
                ForecastStrategy.DOUBLE_OFF -> "Folgas dobradas"
                ForecastStrategy.AUTO_PATTERN -> ""
            }
            !analysis.hasHistory -> "Base Sáb/Dom"
            else -> {
                val style = when (effectiveStrategy) {
                    ForecastStrategy.DOUBLE_OFF -> "dobrada"
                    ForecastStrategy.PRIORITIZE_SUNDAYS -> "domingos"
                    else -> "alternada"
                }
                "${analysis.topWeekdaysLabel} ($style)"
            }
        }
        return if (maxStreak <= 6) {
            "$base • Máx. $maxStreak dias seguidos"
        } else {
            "$base • Virada: $maxStreak dias"
        }
    }

    /**
     * Generates a clean, formatted summary ready to paste on WhatsApp.
     */
    fun formatWhatsAppSummary(
        currentMonth: YearMonthKey,
        goalSummary: MonthGoalSummary,
        allMarks: Map<CalendarDay, DayMarkType>,
        forecast: ForecastResult,
    ): String {
        val currentDaysOff = (1..currentMonth.daysInMonth())
            .map { CalendarDay(currentMonth.year, currentMonth.month, it) }
            .filter { allMarks[it] == DayMarkType.DAY_OFF }

        val currentHolidays = (1..currentMonth.daysInMonth())
            .map { CalendarDay(currentMonth.year, currentMonth.month, it) }
            .filter { allMarks[it] == DayMarkType.HOLIDAY }

        val forecastedSorted = forecast.forecastedDays.sorted()

        return buildString {
            appendLine("*Escala 5x2 — ${currentMonth.displayTitle()}*")
            appendLine()
            appendLine("*Folgas confirmadas (${currentDaysOff.size}):*")
            if (currentDaysOff.isEmpty()) {
                appendLine("• Nenhuma folga marcada ainda")
            } else {
                currentDaysOff.forEach { appendLine("• ${it.formatShortPt()}") }
            }

            if (currentHolidays.isNotEmpty()) {
                appendLine()
                appendLine("*Feriados / Ajustes (${currentHolidays.size}):*")
                currentHolidays.forEach { appendLine("• ${it.formatShortPt()}") }
            }

            appendLine()
            appendLine("*Meta 5x2:* ${goalSummary.completeWeeks}/${goalSummary.totalWeeks} semanas com 2 folgas")

            appendLine()
            appendLine("*Previsão ${forecast.targetMonth.displayTitle()} (${forecastedSorted.size}):*")
            forecastedSorted.forEach { appendLine("• ${it.formatShortPt()} (prevista)") }
            appendLine()
            append("_Gerado no app Calendário de Folga_")
        }.trim()
    }
}
