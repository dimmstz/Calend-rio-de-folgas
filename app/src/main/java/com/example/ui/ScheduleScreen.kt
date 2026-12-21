package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.ForecastStrategy
import com.example.ui.components.ApplyForecastDialog
import com.example.ui.components.ClearMonthDialog
import com.example.ui.components.CurrentMonthCalendarCard
import com.example.ui.components.FolgaTopBar
import com.example.ui.components.ForecastCalendarCard
import com.example.ui.components.MonthYearPickerDialog
import com.example.ui.components.QuickConfigCard
import com.example.ui.components.SummaryAndActionsCard
import kotlinx.coroutines.launch

@Composable
fun ScheduleScreen(
    viewModel: ScheduleViewModel,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var showClearDialog by remember { mutableStateOf(false) }
    var showApplyDialog by remember { mutableStateOf(false) }
    var showMonthPicker by remember { mutableStateOf(false) }

    val copiedMessage = stringResource(R.string.snackbar_copied)
    val clearedMessage = stringResource(R.string.snackbar_cleared)
    val holidayModeMessage = stringResource(R.string.snackbar_holiday_mode_on)
    val strategyAutoLabel = stringResource(R.string.strategy_auto)
    val strategySundaysLabel = stringResource(R.string.strategy_sundays)
    val strategyAlternatingLabel = stringResource(R.string.strategy_alternating)
    val strategyDoubleLabel = stringResource(R.string.strategy_double)
    val shareTitle = stringResource(R.string.share_sheet_title)
    val clipboardLabel = stringResource(R.string.clipboard_label)
    val copyErrorMessage = stringResource(R.string.snackbar_copy_error)
    val shareErrorMessage = stringResource(R.string.snackbar_share_error)

    val appliedMessageForNext = stringResource(
        R.string.snackbar_applied,
        state.forecast.targetMonth.displayTitle(),
    )
    val activeStrategyLabel = when (state.selectedStrategy) {
        ForecastStrategy.AUTO_PATTERN -> strategyAutoLabel
        ForecastStrategy.PRIORITIZE_SUNDAYS -> strategySundaysLabel
        ForecastStrategy.ALTERNATING -> strategyAlternatingLabel
        ForecastStrategy.DOUBLE_OFF -> strategyDoubleLabel
    }
    val nextVariationNumber = ((state.variationIndex + 1) % 6) + 1
    val nextVariationSnackbar = stringResource(
        R.string.snackbar_variation,
        nextVariationNumber,
        activeStrategyLabel,
    )

    val performCopy: () -> Unit = {
        val text = viewModel.buildWhatsAppSummary()
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val success = if (clipboard != null) {
            runCatching {
                clipboard.setPrimaryClip(ClipData.newPlainText(clipboardLabel, text))
            }.isSuccess
        } else {
            false
        }
        scope.launch {
            snackbarHostState.showSnackbar(if (success) copiedMessage else copyErrorMessage)
        }
    }

    val performShare: () -> Unit = {
        val text = viewModel.buildWhatsAppSummary()
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val launched = runCatching {
            context.startActivity(Intent.createChooser(shareIntent, shareTitle))
        }.isSuccess
        if (!launched) {
            scope.launch {
                snackbarHostState.showSnackbar(shareErrorMessage)
            }
        }
    }

    val performApplyForecast: () -> Unit = {
        val message = appliedMessageForNext
        viewModel.applyForecastAsCurrentMonth()
        scope.launch {
            snackbarHostState.showSnackbar(message)
        }
    }

    val performRecalculate: () -> Unit = {
        val message = nextVariationSnackbar
        viewModel.cycleForecastVariation()
        scope.launch {
            snackbarHostState.showSnackbar(message)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            val isExpanded = maxWidth >= 880.dp
            val scrollState = rememberScrollState()

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(PaddingValues(horizontal = 16.dp, vertical = 8.dp)),
                contentAlignment = Alignment.TopCenter,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = if (isExpanded) 1180.dp else 640.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    FolgaTopBar(
                        darkTheme = state.darkTheme,
                        onToggleTheme = viewModel::toggleDarkTheme,
                    )

                    QuickConfigCard(
                        currentMonth = state.currentMonth,
                        isViewingCurrentMonth = state.isViewingCurrentMonth,
                        weekStartMode = state.weekStartMode,
                        goalSummary = state.goalSummary,
                        onPreviousMonth = viewModel::selectPreviousMonth,
                        onNextMonth = viewModel::selectNextMonth,
                        onOpenMonthPicker = { showMonthPicker = true },
                        onJumpToToday = viewModel::jumpToToday,
                        onWeekStartChange = viewModel::setWeekStartMode,
                    )

                    if (isExpanded) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                CurrentMonthCalendarCard(
                                    currentMonth = state.currentMonth,
                                    today = state.today,
                                    weekStartMode = state.weekStartMode,
                                    weeks = state.currentMonthWeeks,
                                    weekSummaries = state.goalSummary.weeks,
                                    allMarks = state.allMarks,
                                    isHolidayBrushMode = state.isHolidayBrushMode,
                                    showTipBanner = state.showTipBanner,
                                    onToggleBrushMode = { holiday ->
                                        viewModel.setHolidayBrushMode(holiday)
                                        if (holiday) {
                                            scope.launch {
                                                snackbarHostState.showSnackbar(holidayModeMessage)
                                            }
                                        }
                                    },
                                    onDismissTip = viewModel::dismissTipBanner,
                                    onDayTap = viewModel::onDayTapped,
                                    onDayLongPress = viewModel::onDayLongPressed,
                                )

                                SummaryAndActionsCard(
                                    totalDaysOff = state.goalSummary.totalDaysOffInMonth,
                                    totalHolidays = state.goalSummary.totalHolidaysInMonth,
                                    nextDayOff = state.nextDayOff,
                                    onClearClick = { showClearDialog = true },
                                    onCopyWhatsAppClick = performCopy,
                                    onShareClick = performShare,
                                )
                            }

                            ForecastCalendarCard(
                                forecast = state.forecast,
                                weeks = state.nextMonthWeeks,
                                weekStartMode = state.weekStartMode,
                                today = state.today,
                                selectedStrategy = state.selectedStrategy,
                                allMarks = state.allMarks,
                                onSelectStrategy = viewModel::selectForecastStrategy,
                                onRecalculateVariation = performRecalculate,
                                onApplyForecast = {
                                    if (state.nextMonthExistingMarksCount > 0) {
                                        showApplyDialog = true
                                    } else {
                                        performApplyForecast()
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    } else {
                        CurrentMonthCalendarCard(
                            currentMonth = state.currentMonth,
                            today = state.today,
                            weekStartMode = state.weekStartMode,
                            weeks = state.currentMonthWeeks,
                            weekSummaries = state.goalSummary.weeks,
                            allMarks = state.allMarks,
                            isHolidayBrushMode = state.isHolidayBrushMode,
                            showTipBanner = state.showTipBanner,
                            onToggleBrushMode = { holiday ->
                                viewModel.setHolidayBrushMode(holiday)
                                if (holiday) {
                                    scope.launch {
                                        snackbarHostState.showSnackbar(holidayModeMessage)
                                    }
                                }
                            },
                            onDismissTip = viewModel::dismissTipBanner,
                            onDayTap = viewModel::onDayTapped,
                            onDayLongPress = viewModel::onDayLongPressed,
                        )

                        SummaryAndActionsCard(
                            totalDaysOff = state.goalSummary.totalDaysOffInMonth,
                            totalHolidays = state.goalSummary.totalHolidaysInMonth,
                            nextDayOff = state.nextDayOff,
                            onClearClick = { showClearDialog = true },
                            onCopyWhatsAppClick = performCopy,
                            onShareClick = performShare,
                        )

                        ForecastCalendarCard(
                            forecast = state.forecast,
                            weeks = state.nextMonthWeeks,
                            weekStartMode = state.weekStartMode,
                            today = state.today,
                            selectedStrategy = state.selectedStrategy,
                            allMarks = state.allMarks,
                            onSelectStrategy = viewModel::selectForecastStrategy,
                            onRecalculateVariation = performRecalculate,
                            onApplyForecast = {
                                if (state.nextMonthExistingMarksCount > 0) {
                                    showApplyDialog = true
                                } else {
                                    performApplyForecast()
                                }
                            },
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }

    if (showClearDialog) {
        ClearMonthDialog(
            monthTitle = state.currentMonth.displayTitle(),
            onConfirm = {
                showClearDialog = false
                viewModel.clearCurrentMonth()
                scope.launch {
                    snackbarHostState.showSnackbar(clearedMessage)
                }
            },
            onDismiss = { showClearDialog = false },
        )
    }

    if (showApplyDialog) {
        ApplyForecastDialog(
            targetMonthTitle = state.forecast.targetMonth.displayTitle(),
            existingCount = state.nextMonthExistingMarksCount,
            onConfirm = {
                showApplyDialog = false
                performApplyForecast()
            },
            onDismiss = { showApplyDialog = false },
        )
    }

    if (showMonthPicker) {
        MonthYearPickerDialog(
            initial = state.currentMonth,
            onSelect = viewModel::selectMonth,
            onDismiss = { showMonthPicker = false },
        )
    }
}
