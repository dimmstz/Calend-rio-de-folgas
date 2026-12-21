package com.example.domain

import java.util.Calendar
import java.util.Locale

enum class DayMarkType(val storageValue: String) {
    WORK("WORK"),
    DAY_OFF("DAY_OFF"),
    HOLIDAY("HOLIDAY");

    companion object {
        fun fromStorage(value: String?): DayMarkType =
            entries.firstOrNull { it.storageValue == value } ?: WORK
    }
}

enum class WeekStartMode(val storageValue: String) {
    MONDAY_FIRST("MONDAY_FIRST"),
    SUNDAY_FIRST("SUNDAY_FIRST");

    companion object {
        fun fromStorage(value: String?): WeekStartMode =
            entries.firstOrNull { it.storageValue == value } ?: MONDAY_FIRST
    }

    fun weekdayHeaders(): List<String> = when (this) {
        MONDAY_FIRST -> listOf("Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom")
        SUNDAY_FIRST -> listOf("Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "Sáb")
    }
}

enum class ForecastStrategy(val storageValue: String) {
    AUTO_PATTERN("AUTO_PATTERN"),
    PRIORITIZE_SUNDAYS("PRIORITIZE_SUNDAYS"),
    ALTERNATING("ALTERNATING"),
    DOUBLE_OFF("DOUBLE_OFF");

    companion object {
        fun fromStorage(value: String?): ForecastStrategy =
            entries.firstOrNull { it.storageValue == value } ?: AUTO_PATTERN
    }
}

data class YearMonthKey(val year: Int, val month: Int) : Comparable<YearMonthKey> {
    init {
        require(month in 1..12) { "Mês inválido: $month" }
    }

    fun previous(): YearMonthKey =
        if (month == 1) YearMonthKey(year - 1, 12) else YearMonthKey(year, month - 1)

    fun next(): YearMonthKey =
        if (month == 12) YearMonthKey(year + 1, 1) else YearMonthKey(year, month + 1)

    fun daysInMonth(): Int {
        val cal = Calendar.getInstance(Locale.forLanguageTag("pt-BR"))
        cal.clear()
        cal.set(year, month - 1, 1)
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun storagePrefix(): String = String.format(Locale.US, "%04d-%02d-", year, month)

    fun monthNamePt(): String = MONTH_NAMES_PT[month - 1]

    fun shortMonthNamePt(): String = SHORT_MONTH_NAMES_PT[month - 1]

    fun displayTitle(): String = "${monthNamePt()} $year"

    override fun compareTo(other: YearMonthKey): Int {
        val byYear = year.compareTo(other.year)
        return if (byYear != 0) byYear else month.compareTo(other.month)
    }

    companion object {
        private val MONTH_NAMES_PT = listOf(
            "Janeiro", "Fevereiro", "Março", "Abril", "Maio", "Junho",
            "Julho", "Agosto", "Setembro", "Outubro", "Novembro", "Dezembro"
        )
        private val SHORT_MONTH_NAMES_PT = listOf(
            "Jan", "Fev", "Mar", "Abr", "Mai", "Jun",
            "Jul", "Ago", "Set", "Out", "Nov", "Dez"
        )

        fun current(): YearMonthKey {
            val cal = Calendar.getInstance()
            return YearMonthKey(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
        }
    }
}

data class CalendarDay(val year: Int, val month: Int, val day: Int) : Comparable<CalendarDay> {
    fun toKey(): String = String.format(Locale.US, "%04d-%02d-%02d", year, month, day)

    fun toYearMonth(): YearMonthKey = YearMonthKey(year, month)

    /**
     * Returns Java Calendar.DAY_OF_WEEK (1=Sunday, 2=Monday, ..., 7=Saturday).
     */
    fun javaDayOfWeek(): Int {
        val cal = Calendar.getInstance()
        cal.clear()
        cal.set(year, month - 1, day)
        return cal.get(Calendar.DAY_OF_WEEK)
    }

    /**
     * 0..6 index within the chosen week cycle.
     */
    fun columnIndex(weekStartMode: WeekStartMode): Int {
        val dow = javaDayOfWeek() // 1=Sun..7=Sat
        return when (weekStartMode) {
            WeekStartMode.SUNDAY_FIRST -> dow - 1
            WeekStartMode.MONDAY_FIRST -> (dow + 5) % 7
        }
    }

    /**
     * Normalized day of week: 0=Monday, 1=Tuesday, ..., 5=Saturday, 6=Sunday.
     */
    fun mondayBasedDow(): Int = (javaDayOfWeek() + 5) % 7

    fun isWeekend(): Boolean {
        val dow = javaDayOfWeek()
        return dow == Calendar.SATURDAY || dow == Calendar.SUNDAY
    }

    fun isSunday(): Boolean = javaDayOfWeek() == Calendar.SUNDAY

    fun plusDays(delta: Int): CalendarDay {
        val cal = Calendar.getInstance()
        cal.clear()
        cal.set(year, month - 1, day)
        cal.add(Calendar.DAY_OF_MONTH, delta)
        return CalendarDay(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH) + 1,
            day = cal.get(Calendar.DAY_OF_MONTH),
        )
    }

    fun startOfWeek(weekStartMode: WeekStartMode): CalendarDay =
        plusDays(-columnIndex(weekStartMode))

    fun shortWeekdayPt(): String {
        val dow = mondayBasedDow()
        return WEEKDAY_SHORT_PT[dow]
    }

    fun formatShortPt(): String =
        String.format(Locale.forLanguageTag("pt-BR"), "%02d/%02d (%s)", day, month, shortWeekdayPt())

    fun formatDayMonth(): String =
        String.format(Locale.forLanguageTag("pt-BR"), "%02d/%02d", day, month)

    override fun compareTo(other: CalendarDay): Int {
        val y = year.compareTo(other.year)
        if (y != 0) return y
        val m = month.compareTo(other.month)
        if (m != 0) return m
        return day.compareTo(other.day)
    }

    companion object {
        private val WEEKDAY_SHORT_PT = listOf("Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom")

        fun today(): CalendarDay {
            val cal = Calendar.getInstance()
            return CalendarDay(
                year = cal.get(Calendar.YEAR),
                month = cal.get(Calendar.MONTH) + 1,
                day = cal.get(Calendar.DAY_OF_MONTH),
            )
        }

        fun fromKey(key: String): CalendarDay? {
            val parts = key.split("-")
            if (parts.size != 3) return null
            val y = parts[0].toIntOrNull() ?: return null
            val m = parts[1].toIntOrNull() ?: return null
            val d = parts[2].toIntOrNull() ?: return null
            if (m !in 1..12 || d < 1 || d > YearMonthKey(y, m).daysInMonth()) return null
            return CalendarDay(y, m, d)
        }
    }
}
