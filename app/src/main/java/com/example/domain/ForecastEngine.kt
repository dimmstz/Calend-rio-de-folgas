package com.example.domain

import kotlin.math.abs

enum class WeekGoalStatus {
    OK,
    UNDER,
    OVER,
}

enum class DetectedModelKind {
    NONE,
    FIXED,
    ALTERNATING_AB,
    ROTATING,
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
    val detectedModel: DetectedModelKind = DetectedModelKind.NONE,
    val maxWorkDaysInAnyWeek: Int = ForecastEngine.WORK_DAYS_PER_WEEK,
    val weeklyHoursEstimate: Int = ForecastEngine.WEEKLY_HOURS_LIMIT,
    val dailyHoursLabel: String = ForecastEngine.DAILY_HOURS_LABEL_5X2,
)

object ForecastEngine {

    const val WEEKLY_HOURS_LIMIT = 42
    const val WORK_DAYS_PER_WEEK = 5
    const val DAYS_OFF_PER_WEEK = 2
    const val DAILY_HOURS_LABEL_5X2 = "8h24"
    private const val HOURS_PER_WORK_DAY = WEEKLY_HOURS_LIMIT.toDouble() / WORK_DAYS_PER_WEEK

    private val WEEKDAY_SHORT_PT = listOf("Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom")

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
     * Projects the next month's 5x2 schedule strictly from the current month's confirmed days off
     * and detected day-off model:
     * - Fixed pair (same 2 weekdays every week, e.g., Ter+Qua, Qua+Dom, Sáb+Dom)
     * - Alternating A/B cycle (two distinct pairs alternating week by week)
     * - Progressive rotation (+d / -d weekdays shift per week, modulo 7)
     *
     * Always enforces:
     * 1. Exactly 2 days off per 7-day cycle (counting confirmed days already in the boundary week).
     * 2. No more than 6 consecutive work days across the month transition and within the next month.
     */
    fun generateNextMonthForecast(
        currentMonth: YearMonthKey,
        weekStartMode: WeekStartMode,
        allMarks: Map<CalendarDay, DayMarkType>,
        strategy: ForecastStrategy,
        variationIndex: Int,
    ): ForecastResult {
        val targetMonth = currentMonth.next()
        val analysis = analyzeCurrentMonthModel(currentMonth, weekStartMode, allMarks)
        val effectiveStrategy = if (strategy == ForecastStrategy.AUTO_PATTERN) {
            analysis.preferredStrategy
        } else {
            strategy
        }

        val targetWeeks = buildMonthWeeks(targetMonth, weekStartMode)
        val candidatePairs = buildCandidatePairs(
            weekStartMode = weekStartMode,
            effectiveStrategy = effectiveStrategy,
            analysis = analysis,
            variationIndex = variationIndex,
        )

        val selectedDays = mutableSetOf<CalendarDay>()

        targetWeeks.forEachIndexed { weekIdx, row ->
            val alreadyOffInBoundary = row.filter { day ->
                day.toYearMonth() == currentMonth && allMarks[day] == DayMarkType.DAY_OFF
            }
            val needed = (2 - alreadyOffInBoundary.size).coerceAtLeast(0)
            val availableInTarget = row.filter { it.toYearMonth() == targetMonth }

            if (needed == 0 || availableInTarget.isEmpty()) return@forEachIndexed

            // Compute step offset relative to the last analyzed week of the current month.
            val stepFromLastAnalyzed = computeStepsFromLastAnalyzed(
                rowStart = row.first(),
                lastAnalyzedWeekStart = analysis.lastAnalyzedWeekStart,
                fallbackIdx = weekIdx + 1,
            )

            val desiredPair = resolvePairForWeek(
                strategy = strategy,
                effectiveStrategy = effectiveStrategy,
                analysis = analysis,
                candidatePairs = candidatePairs,
                stepFromLastAnalyzed = stepFromLastAnalyzed,
                weekIdx = weekIdx,
                variationIndex = variationIndex,
            )

            val weekChoice = pickDaysForWeek(
                row = row,
                availableInTarget = availableInTarget,
                alreadyOff = alreadyOffInBoundary,
                needed = needed,
                desiredPair = desiredPair,
                effectiveStrategy = effectiveStrategy,
                analysis = analysis,
            )
            selectedDays.addAll(weekChoice)
        }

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

        val maxWorkDaysInWeek = computeMaxWorkDaysInTargetWeeks(
            targetMonth = targetMonth,
            weekRows = targetWeeks,
            allMarks = allMarks,
            forecastDays = adjustedDays,
        )
        val weeklyHoursEstimate = kotlin.math.round(maxWorkDaysInWeek * HOURS_PER_WORK_DAY).toInt()

        val description = buildPatternDescription(
            strategy = strategy,
            analysis = analysis,
            primaryPair = candidatePairs.firstOrNull() ?: (5 to 6),
            maxStreak = maxStreak,
            weeklyHoursEstimate = weeklyHoursEstimate,
        )

        return ForecastResult(
            targetMonth = targetMonth,
            forecastedDays = adjustedDays,
            patternDescription = description,
            maxWorkStreakDays = maxStreak,
            effectiveStrategy = effectiveStrategy,
            variationNumber = (variationIndex % 6) + 1,
            detectedModel = if (strategy == ForecastStrategy.AUTO_PATTERN) {
                analysis.modelKind
            } else {
                DetectedModelKind.FIXED
            },
            maxWorkDaysInAnyWeek = maxWorkDaysInWeek,
            weeklyHoursEstimate = weeklyHoursEstimate,
            dailyHoursLabel = DAILY_HOURS_LABEL_5X2,
        )
    }

    private fun computeMaxWorkDaysInTargetWeeks(
        targetMonth: YearMonthKey,
        weekRows: List<List<CalendarDay>>,
        allMarks: Map<CalendarDay, DayMarkType>,
        forecastDays: Set<CalendarDay>,
    ): Int {
        if (weekRows.isEmpty()) return WORK_DAYS_PER_WEEK
        return weekRows.maxOf { row ->
            row.count { day ->
                val isOff = if (day.toYearMonth() == targetMonth) {
                    day in forecastDays || allMarks[day] == DayMarkType.HOLIDAY
                } else {
                    allMarks[day] == DayMarkType.DAY_OFF || allMarks[day] == DayMarkType.HOLIDAY
                }
                !isOff
            }
        }
    }

    private data class WeekPatternRecord(
        val weekStart: CalendarDay,
        val dows: List<Int>,
        val isAdjacent: Boolean,
    )

    private data class PatternAnalysis(
        val weekdayWeights: DoubleArray,
        val hasHistory: Boolean,
        val modelKind: DetectedModelKind,
        val primaryPair: Pair<Int, Int>,
        val secondaryPair: Pair<Int, Int>?,
        val rotationStep: Int,
        val lastAnalyzedWeekStart: CalendarDay?,
        val lastAnalyzedPair: Pair<Int, Int>?,
        val isConsecutiveDominant: Boolean,
        val preferredStrategy: ForecastStrategy,
        val preferredNonSundayPartner: Int?,
    )

    private fun analyzeCurrentMonthModel(
        currentMonth: YearMonthKey,
        weekStartMode: WeekStartMode,
        allMarks: Map<CalendarDay, DayMarkType>,
    ): PatternAnalysis {
        val weeks = buildMonthWeeks(currentMonth, weekStartMode)
        val records = mutableListOf<WeekPatternRecord>()
        val weights = DoubleArray(7)
        var doubleCount = 0
        var splitCount = 0
        var sundayHits = 0
        var totalOffs = 0

        val weeksWithMarks = weeks.filter { row -> row.any { allMarks[it] == DayMarkType.DAY_OFF } }
        weeksWithMarks.forEachIndexed { idx, row ->
            val recencyWeight = 1.0 + (idx * 0.4)
            val offs = row.filter { allMarks[it] == DayMarkType.DAY_OFF }.sorted()
            offs.forEach { day ->
                val dow = day.mondayBasedDow()
                weights[dow] += recencyWeight
                if (dow == 6) sundayHits++
                totalOffs++
            }

            if (offs.size >= 2) {
                // Take the 2 days belonging most clearly to currentMonth if there are > 2 marked.
                val chosenOffs = offs
                    .sortedByDescending { if (it.toYearMonth() == currentMonth) 1 else 0 }
                    .take(2)
                    .sorted()
                val adjacent = areAdjacentInCycle(chosenOffs[0].mondayBasedDow(), chosenOffs[1].mondayBasedDow())
                if (adjacent) doubleCount++ else splitCount++
                records.add(
                    WeekPatternRecord(
                        weekStart = row.first(),
                        dows = chosenOffs.map { it.mondayBasedDow() }.sorted(),
                        isAdjacent = adjacent,
                    )
                )
            }
        }

        if (totalOffs == 0) {
            return PatternAnalysis(
                weekdayWeights = weights,
                hasHistory = false,
                modelKind = DetectedModelKind.NONE,
                primaryPair = 5 to 6,
                secondaryPair = null,
                rotationStep = 0,
                lastAnalyzedWeekStart = null,
                lastAnalyzedPair = null,
                isConsecutiveDominant = true,
                preferredStrategy = ForecastStrategy.DOUBLE_OFF,
                preferredNonSundayPartner = 5,
            )
        }

        val ranked = (0..6).sortedByDescending { weights[it] }
        val fallbackPrimary = canonicalPair(ranked[0], ranked[1])
        val isDouble = doubleCount > splitCount || (records.isEmpty() && areAdjacentInCycle(fallbackPrimary.first, fallbackPrimary.second))
        val prefersSundays = sundayHits >= (weeksWithMarks.size + 1) / 2
        val preferredPartner = (0..5).maxByOrNull { weights[it] }?.takeIf { weights[it] > 0.0 }

        val preferredStrategy = when {
            isDouble -> ForecastStrategy.DOUBLE_OFF
            prefersSundays -> ForecastStrategy.PRIORITIZE_SUNDAYS
            else -> ForecastStrategy.ALTERNATING
        }

        // Detect exact weekly model from complete 2-day-off weeks of the current month.
        val lastRec = records.lastOrNull()
        val recentPairs = records.takeLast(4).map { canonicalPair(it.dows[0], it.dows[1]) }

        // 1) Check progressive rotation (constant step +1/+2/-1/-2 mod 7 between consecutive weeks)
        val detectedRotation = detectRotationStep(records.takeLast(4))
        if (detectedRotation != null && lastRec != null) {
            val lastPair = canonicalPair(lastRec.dows[0], lastRec.dows[1])
            return PatternAnalysis(
                weekdayWeights = weights,
                hasHistory = true,
                modelKind = DetectedModelKind.ROTATING,
                primaryPair = lastPair,
                secondaryPair = null,
                rotationStep = detectedRotation,
                lastAnalyzedWeekStart = lastRec.weekStart,
                lastAnalyzedPair = lastPair,
                isConsecutiveDominant = isDouble,
                preferredStrategy = preferredStrategy,
                preferredNonSundayPartner = preferredPartner,
            )
        }

        // 2) Check alternating A/B two-week cycle (e.g., Sáb+Dom / Qua+Qui / Sáb+Dom / Qua+Qui)
        if (recentPairs.size >= 2) {
            val unique = recentPairs.distinct()
            if (unique.size == 2) {
                val isAlternating = recentPairs.zipWithNext().all { (a, b) -> a != b }
                if (isAlternating && lastRec != null) {
                    val lastPair = recentPairs.last()
                    val otherPair = unique.first { it != lastPair }
                    return PatternAnalysis(
                        weekdayWeights = weights,
                        hasHistory = true,
                        modelKind = DetectedModelKind.ALTERNATING_AB,
                        primaryPair = lastPair,
                        secondaryPair = otherPair,
                        rotationStep = 0,
                        lastAnalyzedWeekStart = lastRec.weekStart,
                        lastAnalyzedPair = lastPair,
                        isConsecutiveDominant = isDouble,
                        preferredStrategy = preferredStrategy,
                        preferredNonSundayPartner = preferredPartner,
                    )
                }
            }
        }

        // 3) Default to fixed pair weighted by recent frequency (honors exact user pair like Ter+Qua!)
        val weightedPairCounts = mutableMapOf<Pair<Int, Int>, Double>()
        records.forEachIndexed { idx, rec ->
            val pair = canonicalPair(rec.dows[0], rec.dows[1])
            val w = 1.0 + idx * 0.4
            weightedPairCounts[pair] = (weightedPairCounts[pair] ?: 0.0) + w
        }
        val bestPair = weightedPairCounts.maxByOrNull { it.value }?.key ?: fallbackPrimary

        return PatternAnalysis(
            weekdayWeights = weights,
            hasHistory = true,
            modelKind = DetectedModelKind.FIXED,
            primaryPair = bestPair,
            secondaryPair = null,
            rotationStep = 0,
            lastAnalyzedWeekStart = lastRec?.weekStart,
            lastAnalyzedPair = lastRec?.let { canonicalPair(it.dows[0], it.dows[1]) } ?: bestPair,
            isConsecutiveDominant = isDouble,
            preferredStrategy = preferredStrategy,
            preferredNonSundayPartner = preferredPartner,
        )
    }

    private fun detectRotationStep(records: List<WeekPatternRecord>): Int? {
        if (records.size < 3) return null
        val steps = mutableListOf<Int>()
        for (i in 0 until records.lastIndex) {
            val wGap = weeksBetween(records[i].weekStart, records[i + 1].weekStart)
            if (wGap != 1) return null
            val a = records[i].dows
            val b = records[i + 1].dows
            if (a.size != 2 || b.size != 2) return null

            val candidate = (-3..3).firstOrNull { step ->
                step != 0 && setOf((a[0] + step + 7) % 7, (a[1] + step + 7) % 7) == setOf(b[0], b[1])
            } ?: return null
            steps.add(candidate)
        }
        val first = steps.first()
        return if (steps.all { it == first }) first else null
    }

    private fun weeksBetween(start: CalendarDay, end: CalendarDay): Int {
        var cursor = start
        var days = 0
        if (end >= start) {
            while (cursor < end && days < 120) {
                cursor = cursor.plusDays(1)
                days++
            }
            return days / 7
        }
        return -1
    }

    private fun computeStepsFromLastAnalyzed(
        rowStart: CalendarDay,
        lastAnalyzedWeekStart: CalendarDay?,
        fallbackIdx: Int,
    ): Int {
        if (lastAnalyzedWeekStart == null) return fallbackIdx
        val w = weeksBetween(lastAnalyzedWeekStart, rowStart)
        return if (w > 0) w else fallbackIdx
    }

    /**
     * Builds ordered candidate pairs of mondayBasedDow (0=Mon..6=Sun), always putting the user's
     * real current-month pattern first!
     */
    private fun buildCandidatePairs(
        weekStartMode: WeekStartMode,
        effectiveStrategy: ForecastStrategy,
        analysis: PatternAnalysis,
        variationIndex: Int,
    ): List<Pair<Int, Int>> {
        val basePairs: List<Pair<Int, Int>> = when (effectiveStrategy) {
            ForecastStrategy.PRIORITIZE_SUNDAYS -> {
                val preferredPartner = analysis.preferredNonSundayPartner ?: 5
                val seeded = canonicalPair(preferredPartner, 6)
                listOf(
                    seeded,
                    5 to 6,
                    2 to 6,
                    0 to 6,
                    3 to 6,
                    1 to 6,
                    4 to 6,
                ).distinct()
            }

            ForecastStrategy.ALTERNATING -> {
                val list = mutableListOf<Pair<Int, Int>>()
                if (analysis.hasHistory && !analysis.isConsecutiveDominant) {
                    list.add(analysis.primaryPair)
                    analysis.secondaryPair?.let { list.add(it) }
                }
                list.addAll(
                    listOf(
                        2 to 6, // Qua + Dom
                        1 to 5, // Ter + Sáb
                        0 to 4, // Seg + Sex
                        3 to 6, // Qui + Dom
                        0 to 3, // Seg + Qui
                        2 to 5, // Qua + Sáb
                    )
                )
                list.distinct()
            }

            ForecastStrategy.DOUBLE_OFF -> {
                val list = mutableListOf<Pair<Int, Int>>()
                if (analysis.hasHistory && areAdjacentInCycle(analysis.primaryPair.first, analysis.primaryPair.second)) {
                    list.add(analysis.primaryPair)
                    analysis.secondaryPair?.let {
                        if (areAdjacentInCycle(it.first, it.second)) list.add(it)
                    }
                }
                val defaults = if (weekStartMode == WeekStartMode.SUNDAY_FIRST) {
                    listOf(
                        canonicalPair(6, 0), // Dom + Seg
                        5 to 6, // Sáb + Dom
                        4 to 5, // Sex + Sáb
                        3 to 4, // Qui + Sex
                        2 to 3, // Qua + Qui
                        1 to 2, // Ter + Qua
                        0 to 1, // Seg + Ter
                    )
                } else {
                    listOf(
                        5 to 6, // Sáb + Dom
                        4 to 5, // Sex + Sáb
                        3 to 4, // Qui + Sex
                        2 to 3, // Qua + Qui
                        1 to 2, // Ter + Qua
                        0 to 1, // Seg + Ter
                    )
                }
                list.addAll(defaults)
                list.distinct()
            }

            ForecastStrategy.AUTO_PATTERN -> {
                val list = mutableListOf<Pair<Int, Int>>()
                if (analysis.hasHistory) {
                    list.add(analysis.primaryPair)
                    analysis.secondaryPair?.let { list.add(it) }
                }
                list.addAll(
                    listOf(
                        5 to 6,
                        2 to 6,
                        1 to 5,
                        0 to 4,
                        3 to 4,
                    )
                )
                list.distinct()
            }
        }

        val shift = ((variationIndex % basePairs.size) + basePairs.size) % basePairs.size
        return if (shift == 0) basePairs else basePairs.drop(shift) + basePairs.take(shift)
    }

    private fun resolvePairForWeek(
        strategy: ForecastStrategy,
        effectiveStrategy: ForecastStrategy,
        analysis: PatternAnalysis,
        candidatePairs: List<Pair<Int, Int>>,
        stepFromLastAnalyzed: Int,
        weekIdx: Int,
        variationIndex: Int,
    ): Pair<Int, Int> {
        // When following AUTO_PATTERN directly (variation 0), faithfully project the detected model.
        if (strategy == ForecastStrategy.AUTO_PATTERN && variationIndex == 0 && analysis.hasHistory) {
            return when (analysis.modelKind) {
                DetectedModelKind.ROTATING -> {
                    val base = analysis.lastAnalyzedPair ?: analysis.primaryPair
                    val totalShift = analysis.rotationStep * stepFromLastAnalyzed
                    canonicalPair(
                        (base.first + totalShift + 70) % 7,
                        (base.second + totalShift + 70) % 7,
                    )
                }
                DetectedModelKind.ALTERNATING_AB -> {
                    val other = analysis.secondaryPair ?: analysis.primaryPair
                    if (stepFromLastAnalyzed % 2 == 1) other else analysis.primaryPair
                }
                DetectedModelKind.FIXED, DetectedModelKind.NONE -> analysis.primaryPair
            }
        }

        // For explicit alternating strategy + variation > 0, rotate pairs smoothly week by week.
        if (effectiveStrategy == ForecastStrategy.ALTERNATING && variationIndex > 0) {
            return candidatePairs[(weekIdx + variationIndex) % candidatePairs.size]
        }

        return candidatePairs.first()
    }

    private fun pickDaysForWeek(
        row: List<CalendarDay>,
        availableInTarget: List<CalendarDay>,
        alreadyOff: List<CalendarDay>,
        needed: Int,
        desiredPair: Pair<Int, Int>,
        effectiveStrategy: ForecastStrategy,
        analysis: PatternAnalysis,
    ): List<CalendarDay> {
        val targetSet = availableInTarget.toSet()
        val chosen = mutableListOf<CalendarDay>()

        // Boundary week with 1 confirmed day off in the tail of current month: pick the matching partner.
        if (alreadyOff.isNotEmpty() && needed == 1) {
            val existingDow = alreadyOff.first().mondayBasedDow()
            val complementDow = when {
                existingDow == desiredPair.first -> desiredPair.second
                existingDow == desiredPair.second -> desiredPair.first
                effectiveStrategy == ForecastStrategy.PRIORITIZE_SUNDAYS && existingDow != 6 -> 6
                effectiveStrategy == ForecastStrategy.DOUBLE_OFF -> (existingDow + 1) % 7
                else -> desiredPair.second
            }
            val preferred = row.firstOrNull { it.mondayBasedDow() == complementDow && it in targetSet }
            if (preferred != null) return listOf(preferred)
        }

        // Try matching the exact target pair inside the target month.
        val firstMatch = row.firstOrNull { it.mondayBasedDow() == desiredPair.first && it in targetSet }
        val secondMatch = row.firstOrNull { it.mondayBasedDow() == desiredPair.second && it in targetSet && it != firstMatch }
        if (firstMatch != null) chosen.add(firstMatch)
        if (chosen.size < needed && secondMatch != null) chosen.add(secondMatch)

        // Fallback fill for partial boundary weeks respecting user weights & strategy.
        if (chosen.size < needed) {
            val remaining = availableInTarget
                .filter { it !in chosen }
                .sortedByDescending { day ->
                    val dow = day.mondayBasedDow()
                    val weight = analysis.weekdayWeights[dow]
                    val sundayBonus = if (effectiveStrategy == ForecastStrategy.PRIORITIZE_SUNDAYS && dow == 6) 10.0 else 0.0
                    val pairBonus = if (dow == desiredPair.first || dow == desiredPair.second) 5.0 else 0.0
                    val weekendBonus = if (day.isWeekend()) 1.0 else 0.0
                    weight + sundayBonus + pairBonus + weekendBonus
                }
            for (candidate in remaining) {
                if (chosen.size >= needed) break
                chosen.add(candidate)
            }
        }

        return chosen.sorted()
    }

    /**
     * Ensures no consecutive work streak exceeds 6 days across the month transition or inside
     * the next month while strictly preserving the 2-days-off-per-week rule.
     */
    private fun enforceMaxWorkStreak(
        currentMonth: YearMonthKey,
        targetMonth: YearMonthKey,
        weekRows: List<List<CalendarDay>>,
        allMarks: Map<CalendarDay, DayMarkType>,
        initialForecast: Set<CalendarDay>,
    ): Set<CalendarDay> {
        val result = initialForecast.toMutableSet()
        val tailStart = CalendarDay(currentMonth.year, currentMonth.month, (currentMonth.daysInMonth() - 10).coerceAtLeast(1))
        val scanEnd = CalendarDay(targetMonth.year, targetMonth.month, targetMonth.daysInMonth())

        repeat(24) {
            var streak = 0
            var offendingDay: CalendarDay? = null
            var cursor = tailStart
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

            val weekRow = weekRows.firstOrNull { offendingDay in it } ?: return result
            val weekForecasts = weekRow
                .filter { it in result && it.toYearMonth() == targetMonth }
                .sorted()

            if (weekForecasts.isNotEmpty() && offendingDay !in result) {
                val toMove = weekForecasts.lastOrNull { it > offendingDay } ?: weekForecasts.first()
                if (toMove != offendingDay) {
                    result.remove(toMove)
                    result.add(offendingDay)
                } else {
                    return result
                }
            } else {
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
        primaryPair: Pair<Int, Int>,
        maxStreak: Int,
        weeklyHoursEstimate: Int,
    ): String {
        val pairLabel = formatPairLabel(primaryPair)
        val base = when {
            strategy != ForecastStrategy.AUTO_PATTERN -> when (strategy) {
                ForecastStrategy.PRIORITIZE_SUNDAYS -> "Domingos ($pairLabel)"
                ForecastStrategy.ALTERNATING -> "Alternadas ($pairLabel)"
                ForecastStrategy.DOUBLE_OFF -> "Dobrada ($pairLabel)"
                ForecastStrategy.AUTO_PATTERN -> ""
            }
            !analysis.hasHistory -> "Base: Sáb e Dom"
            analysis.modelKind == DetectedModelKind.ROTATING -> {
                val sign = if (analysis.rotationStep > 0) "+${analysis.rotationStep}" else "${analysis.rotationStep}"
                "Rodízio ($sign dia/sem.)"
            }
            analysis.modelKind == DetectedModelKind.ALTERNATING_AB -> {
                val otherLabel = analysis.secondaryPair?.let { formatPairCompact(it) } ?: ""
                "A/B: ${formatPairCompact(analysis.primaryPair)} ↔ $otherLabel"
            }
            else -> "Fixo: $pairLabel"
        }

        val hoursTag = "${weeklyHoursEstimate}h/sem"
        return if (maxStreak <= 6) {
            "$base • $hoursTag"
        } else {
            "$base • $hoursTag • Virada: $maxStreak d"
        }
    }

    private fun canonicalPair(a: Int, b: Int): Pair<Int, Int> =
        if (a <= b) a to b else b to a

    private fun areAdjacentInCycle(a: Int, b: Int): Boolean {
        val diff = abs(a - b)
        return diff == 1 || diff == 6
    }

    private fun formatPairLabel(pair: Pair<Int, Int>): String =
        "${WEEKDAY_SHORT_PT[pair.first]} e ${WEEKDAY_SHORT_PT[pair.second]}"

    private fun formatPairCompact(pair: Pair<Int, Int>): String =
        "${WEEKDAY_SHORT_PT[pair.first]}/${WEEKDAY_SHORT_PT[pair.second]}"

    /**
     * Generates a clean, formatted summary ready to paste on WhatsApp.
     */
    fun formatWhatsAppSummary(
        currentMonth: YearMonthKey,
        goalSummary: MonthGoalSummary,
        allMarks: Map<CalendarDay, DayMarkType>,
        forecast: ForecastResult? = null,
    ): String {
        val currentDaysOff = (1..currentMonth.daysInMonth())
            .map { CalendarDay(currentMonth.year, currentMonth.month, it) }
            .filter { allMarks[it] == DayMarkType.DAY_OFF }

        val currentHolidays = (1..currentMonth.daysInMonth())
            .map { CalendarDay(currentMonth.year, currentMonth.month, it) }
            .filter { allMarks[it] == DayMarkType.HOLIDAY }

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

            if (forecast != null) {
                val forecastedSorted = forecast.forecastedDays.sorted()
                appendLine()
                appendLine("*Previsão ${forecast.targetMonth.displayTitle()} (${forecastedSorted.size}):*")
                forecastedSorted.forEach { appendLine("• ${it.formatShortPt()} (prevista)") }
            }
            appendLine()
            append("_Gerado no app Calendário de Folga_")
        }.trim()
    }
}
