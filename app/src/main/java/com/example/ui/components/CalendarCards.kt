package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.CalendarDay
import com.example.domain.DayMarkType
import com.example.domain.ForecastResult
import com.example.domain.ForecastStrategy
import com.example.domain.WeekGoalStatus
import com.example.domain.WeekStartMode
import com.example.domain.WeekSummary
import com.example.domain.YearMonthKey
import com.example.ui.theme.FolgaTheme

@Composable
fun CurrentMonthCalendarCard(
    currentMonth: YearMonthKey,
    today: CalendarDay,
    weekStartMode: WeekStartMode,
    weeks: List<List<CalendarDay>>,
    weekSummaries: List<WeekSummary>,
    allMarks: Map<CalendarDay, DayMarkType>,
    isHolidayBrushMode: Boolean,
    showTipBanner: Boolean,
    onToggleBrushMode: (Boolean) -> Unit,
    onDismissTip: () -> Unit,
    onDayTap: (CalendarDay) -> Unit,
    onDayLongPress: (CalendarDay) -> Unit,
    modifier: Modifier = Modifier,
) {
    val folgaColors = FolgaTheme.colors
    val headers = weekStartMode.weekdayHeaders()
    val haptics = LocalHapticFeedback.current

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, folgaColors.cardBorder),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Card header + quick paint brush toggle (Folga vs Feriado)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EventNote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "Calendário • ${currentMonth.shortMonthNamePt()}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // Brush mode chips for easy single-tap holiday marking on mobile
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = !isHolidayBrushMode,
                        onClick = { onToggleBrushMode(false) },
                        label = {
                            Text(
                                text = stringResource(R.string.brush_day_off),
                                style = MaterialTheme.typography.labelSmall,
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = folgaColors.dayOffBg,
                            selectedLabelColor = folgaColors.dayOffText,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = !isHolidayBrushMode,
                            borderColor = folgaColors.cardBorder,
                            selectedBorderColor = folgaColors.dayOffBorder,
                        ),
                        modifier = Modifier.testTag("brush_day_off_chip"),
                    )
                    FilterChip(
                        selected = isHolidayBrushMode,
                        onClick = { onToggleBrushMode(true) },
                        label = {
                            Text(
                                text = stringResource(R.string.brush_holiday),
                                style = MaterialTheme.typography.labelSmall,
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = folgaColors.holidayBg,
                            selectedLabelColor = folgaColors.holidayText,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isHolidayBrushMode,
                            borderColor = folgaColors.cardBorder,
                            selectedBorderColor = folgaColors.holidayBorder,
                        ),
                        modifier = Modifier.testTag("brush_holiday_chip"),
                    )
                }
            }

            // First-launch friendly tip banner
            AnimatedVisibility(
                visible = showTipBanner,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.tip_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = onDismissTip,
                            modifier = Modifier.testTag("dismiss_tip_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Fechar dica",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }

            // Weekday header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                headers.forEach { header ->
                    val isWeekendHeader = header == "Sáb" || header == "Dom"
                    Text(
                        text = header,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isWeekendHeader) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(modifier = Modifier.width(26.dp))
            }

            // Week rows
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                weeks.forEachIndexed { rowIdx, weekDays ->
                    val summary = weekSummaries.getOrNull(rowIdx)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        weekDays.forEach { day ->
                            val isCurrentMonth = day.toYearMonth() == currentMonth
                            val mark = allMarks[day] ?: DayMarkType.WORK
                            val isToday = day == today
                            CurrentDayCell(
                                day = day,
                                isCurrentMonth = isCurrentMonth,
                                isToday = isToday,
                                mark = mark,
                                onTap = { onDayTap(day) },
                                onLongPress = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onDayLongPress(day)
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }

                        // Compact week balance dot indicator (2/2)
                        val dotColor = when (summary?.status) {
                            WeekGoalStatus.OK -> folgaColors.statusOk
                            WeekGoalStatus.OVER -> folgaColors.statusOver
                            else -> folgaColors.statusWarn
                        }
                        Box(
                            modifier = Modifier
                                .width(24.dp)
                                .height(48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(dotColor.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "${summary?.daysOffCount ?: 0}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = dotColor,
                                )
                            }
                        }
                    }
                }
            }

            // Clean legend strip
            CalendarLegendRow()
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CurrentDayCell(
    day: CalendarDay,
    isCurrentMonth: Boolean,
    isToday: Boolean,
    mark: DayMarkType,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val folgaColors = FolgaTheme.colors

    val targetBg = when {
        mark == DayMarkType.DAY_OFF -> folgaColors.dayOffBg
        mark == DayMarkType.HOLIDAY -> folgaColors.holidayBg
        !isCurrentMonth -> Color.Transparent
        day.isWeekend() -> folgaColors.weekendTint
        else -> folgaColors.elevatedSurface
    }
    val bgColor by animateColorAsState(targetValue = targetBg, label = "cell_bg")

    val borderColor = when {
        isToday -> MaterialTheme.colorScheme.primary
        mark == DayMarkType.DAY_OFF -> folgaColors.dayOffBorder
        mark == DayMarkType.HOLIDAY -> folgaColors.holidayBorder
        isCurrentMonth -> folgaColors.cardBorder
        else -> folgaColors.cardBorder.copy(alpha = 0.35f)
    }

    val textColor = when {
        mark == DayMarkType.DAY_OFF -> folgaColors.dayOffText
        mark == DayMarkType.HOLIDAY -> folgaColors.holidayText
        isCurrentMonth -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)
    }

    val stateLabel = when (mark) {
        DayMarkType.DAY_OFF -> "Folga confirmada"
        DayMarkType.HOLIDAY -> "Feriado ou ajuste"
        DayMarkType.WORK -> "Trabalho"
    }

    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .height(50.dp)
            .clip(shape)
            .background(bgColor)
            .border(
                width = if (isToday) 1.8.dp else 1.dp,
                color = borderColor,
                shape = shape,
            )
            .combinedClickable(
                onClick = onTap,
                onLongClick = onLongPress,
            )
            .semantics {
                contentDescription = "${day.formatShortPt()}, $stateLabel"
            }
            .testTag("day_cell_${day.toKey()}"),
    ) {
        // Optional subtle badge "F" or "H" in top-right
        if (mark != DayMarkType.WORK) {
            val badgeText = if (mark == DayMarkType.DAY_OFF) "F" else "H"
            val badgeColor = if (mark == DayMarkType.DAY_OFF) folgaColors.dayOffBar else folgaColors.holidayBar
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(3.dp)
                    .size(15.dp)
                    .clip(CircleShape)
                    .background(badgeColor),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
            }
        } else if (isToday) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(5.dp)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
            )
        }

        // Day number
        Text(
            text = day.day.toString(),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (isToday || mark != DayMarkType.WORK) FontWeight.Bold else FontWeight.Medium,
            color = textColor,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(bottom = if (mark != DayMarkType.WORK) 4.dp else 0.dp),
        )

        // Horizontal bottom indicator bar for confirmed day off (orange) or holiday (green)
        if (mark != DayMarkType.WORK) {
            val barColor = if (mark == DayMarkType.DAY_OFF) folgaColors.dayOffBar else folgaColors.holidayBar
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 6.dp, vertical = 5.dp)
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(barColor),
            )
        }
    }
}

@Composable
fun ForecastCalendarCard(
    forecast: ForecastResult,
    weeks: List<List<CalendarDay>>,
    weekStartMode: WeekStartMode,
    today: CalendarDay,
    selectedStrategy: ForecastStrategy,
    allMarks: Map<CalendarDay, DayMarkType>,
    onSelectStrategy: (ForecastStrategy) -> Unit,
    onRecalculateVariation: () -> Unit,
    onApplyForecast: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val folgaColors = FolgaTheme.colors
    val headers = weekStartMode.weekdayHeaders()

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, folgaColors.forecastBorder.copy(alpha = 0.45f)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header with subtle gradient badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(folgaColors.subtleGradient),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = folgaColors.forecastAccent,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.forecast_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = forecast.targetMonth.displayTitle(),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = folgaColors.forecastText,
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = folgaColors.forecastBg,
                    border = BorderStroke(1.dp, folgaColors.forecastBorder.copy(alpha = 0.5f)),
                ) {
                    Text(
                        text = "${forecast.forecastedDays.size} folgas",
                        style = MaterialTheme.typography.labelMedium,
                        color = folgaColors.forecastText,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }

            // Detected pattern & streak assurance pill
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = folgaColors.forecastBg.copy(alpha = 0.7f),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircleOutline,
                        contentDescription = null,
                        tint = folgaColors.forecastAccent,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = forecast.patternDescription,
                        style = MaterialTheme.typography.bodySmall,
                        color = folgaColors.forecastText,
                    )
                }
            }

            // Strategy selector chips (horizontal scroll for small phones)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                StrategyChip(
                    label = stringResource(R.string.strategy_auto),
                    selected = selectedStrategy == ForecastStrategy.AUTO_PATTERN,
                    onClick = { onSelectStrategy(ForecastStrategy.AUTO_PATTERN) },
                    testTag = "strategy_auto_chip",
                )
                StrategyChip(
                    label = stringResource(R.string.strategy_sundays),
                    selected = selectedStrategy == ForecastStrategy.PRIORITIZE_SUNDAYS,
                    onClick = { onSelectStrategy(ForecastStrategy.PRIORITIZE_SUNDAYS) },
                    testTag = "strategy_sundays_chip",
                )
                StrategyChip(
                    label = stringResource(R.string.strategy_alternating),
                    selected = selectedStrategy == ForecastStrategy.ALTERNATING,
                    onClick = { onSelectStrategy(ForecastStrategy.ALTERNATING) },
                    testTag = "strategy_alternating_chip",
                )
                StrategyChip(
                    label = stringResource(R.string.strategy_double),
                    selected = selectedStrategy == ForecastStrategy.DOUBLE_OFF,
                    onClick = { onSelectStrategy(ForecastStrategy.DOUBLE_OFF) },
                    testTag = "strategy_double_chip",
                )
            }

            // Weekday header row
            Row(modifier = Modifier.fillMaxWidth()) {
                headers.forEach { header ->
                    val isWeekend = header == "Sáb" || header == "Dom"
                    Text(
                        text = header,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isWeekend) {
                            folgaColors.forecastAccent
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Forecast month grid
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                weeks.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        row.forEach { day ->
                            val isTargetMonth = day.toYearMonth() == forecast.targetMonth
                            val isForecasted = isTargetMonth && day in forecast.forecastedDays
                            val existingMark = allMarks[day] ?: DayMarkType.WORK
                            val isBoundaryConfirmedOff = !isTargetMonth && existingMark == DayMarkType.DAY_OFF
                            val isHoliday = existingMark == DayMarkType.HOLIDAY
                            ForecastDayCell(
                                day = day,
                                isTargetMonth = isTargetMonth,
                                isToday = day == today,
                                isForecasted = isForecasted,
                                isBoundaryConfirmedOff = isBoundaryConfirmedOff,
                                isHoliday = isHoliday,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            // Action buttons: Recalculate variation + Apply forecast as current month
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onRecalculateVariation,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, folgaColors.forecastBorder.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("recalculate_forecast_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = folgaColors.forecastAccent,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${stringResource(R.string.forecast_recalculate)} (#${forecast.variationNumber})",
                        style = MaterialTheme.typography.labelLarge,
                        color = folgaColors.forecastText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(folgaColors.accentGradient)
                        .clickable(onClick = onApplyForecast)
                        .padding(horizontal = 16.dp)
                        .testTag("apply_forecast_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.forecast_apply),
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ForecastDayCell(
    day: CalendarDay,
    isTargetMonth: Boolean,
    isToday: Boolean,
    isForecasted: Boolean,
    isBoundaryConfirmedOff: Boolean,
    isHoliday: Boolean,
    modifier: Modifier = Modifier,
) {
    val folgaColors = FolgaTheme.colors
    val shape = RoundedCornerShape(12.dp)

    val bgColor = when {
        isForecasted -> folgaColors.forecastBg
        isBoundaryConfirmedOff -> folgaColors.dayOffBg.copy(alpha = 0.55f)
        isHoliday && isTargetMonth -> folgaColors.holidayBg.copy(alpha = 0.7f)
        !isTargetMonth -> Color.Transparent
        day.isWeekend() -> folgaColors.weekendTint
        else -> folgaColors.elevatedSurface
    }

    val textColor = when {
        isForecasted -> folgaColors.forecastText
        isBoundaryConfirmedOff -> folgaColors.dayOffText.copy(alpha = 0.75f)
        isHoliday && isTargetMonth -> folgaColors.holidayText
        isTargetMonth -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
    }

    val dashedStrokeColor = folgaColors.forecastBorder
    val baseModifier = modifier
        .height(48.dp)
        .clip(shape)
        .background(bgColor)
        .let { m ->
            if (isForecasted) {
                m.drawBehind {
                    drawRoundRect(
                        color = dashedStrokeColor,
                        cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
                        style = Stroke(
                            width = 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 7f), 0f),
                        ),
                    )
                }
            } else {
                val borderCol = when {
                    isToday -> MaterialTheme.colorScheme.primary
                    isBoundaryConfirmedOff -> folgaColors.dayOffBorder.copy(alpha = 0.5f)
                    isHoliday && isTargetMonth -> folgaColors.holidayBorder.copy(alpha = 0.6f)
                    isTargetMonth -> folgaColors.cardBorder
                    else -> folgaColors.cardBorder.copy(alpha = 0.3f)
                }
                m.border(1.dp, borderCol, shape)
            }
        }

    Box(modifier = baseModifier) {
        if (isForecasted) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(3.dp)
                    .size(15.dp)
                    .clip(CircleShape)
                    .background(folgaColors.forecastAccent),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "P",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
            }
        } else if (isBoundaryConfirmedOff) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(3.dp)
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(folgaColors.dayOffBar.copy(alpha = 0.6f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "F",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
            }
        }

        Text(
            text = day.day.toString(),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (isForecasted || isToday) FontWeight.Bold else FontWeight.Medium,
            color = textColor,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(bottom = if (isForecasted) 3.dp else 0.dp),
        )

        if (isForecasted) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 8.dp, vertical = 5.dp)
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(folgaColors.forecastAccent.copy(alpha = 0.75f)),
            )
        }
    }
}

@Composable
private fun StrategyChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val folgaColors = FolgaTheme.colors
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
            )
        },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = folgaColors.forecastBg,
            selectedLabelColor = folgaColors.forecastText,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = folgaColors.cardBorder,
            selectedBorderColor = folgaColors.forecastBorder,
        ),
        modifier = Modifier.testTag(testTag),
    )
}

@Composable
private fun CalendarLegendRow() {
    val folgaColors = FolgaTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LegendItem(
            color = folgaColors.dayOffBar,
            label = stringResource(R.string.legend_day_off),
        )
        LegendItem(
            color = folgaColors.holidayBar,
            label = stringResource(R.string.legend_holiday),
        )
        LegendItem(
            color = folgaColors.forecastAccent,
            label = stringResource(R.string.legend_forecast),
        )
        LegendItem(
            color = MaterialTheme.colorScheme.primary,
            label = stringResource(R.string.legend_today),
            isRing = true,
        )
    }
}

@Composable
private fun LegendItem(
    color: Color,
    label: String,
    isRing: Boolean = false,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .let { m ->
                    if (isRing) {
                        m.border(2.dp, color, CircleShape)
                    } else {
                        m.clip(CircleShape).background(color)
                    }
                },
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
