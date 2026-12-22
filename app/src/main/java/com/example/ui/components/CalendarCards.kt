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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
