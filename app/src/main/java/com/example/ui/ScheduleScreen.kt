package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import com.example.ui.components.ClearMonthDialog
import com.example.ui.components.ConfirmCalculateNextMonthDialog
import com.example.ui.components.CurrentMonthCalendarCard
import com.example.ui.components.FolgaTopBar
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
    var showRecalcDialog by remember { mutableStateOf(false) }
    var showMonthPicker by remember { mutableStateOf(false) }

    val copiedMessage = stringResource(R.string.snackbar_copied)
    val clearedMessage = stringResource(R.string.snackbar_cleared)
    val holidayModeMessage = stringResource(R.string.snackbar_holiday_mode_on)
    val shareTitle = stringResource(R.string.share_sheet_title)
    val clipboardLabel = stringResource(R.string.clipboard_label)
    val copyErrorMessage = stringResource(R.string.snackbar_copy_error)
    val shareErrorMessage = stringResource(R.string.snackbar_share_error)
    val markCurrentFirstMessage = stringResource(R.string.snackbar_mark_current_first)
    val viewMonthActionLabel = stringResource(R.string.snackbar_view_month)
    val nextCalculatedMessage = stringResource(
        R.string.snackbar_next_calculated,
        state.forecast.targetMonth.displayTitle(),
        state.forecast.forecastedDays.size,
        state.forecast.weeklyHoursEstimate,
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

    val executeCalculateNextMonth: () -> Unit = {
        val message = nextCalculatedMessage
        val result = viewModel.calculateAndMarkNextMonth()
        scope.launch {
            val action = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = viewMonthActionLabel,
                duration = SnackbarDuration.Long,
            )
            if (action == SnackbarResult.ActionPerformed) {
                viewModel.selectMonth(result.targetMonth)
            }
        }
    }

    val onCalculateNextMonthClick: () -> Unit = {
        if (state.goalSummary.totalDaysOffInMonth == 0) {
            scope.launch {
                snackbarHostState.showSnackbar(markCurrentFirstMessage)
            }
        } else if (state.nextMonthExistingMarksCount > 0) {
            showRecalcDialog = true
        } else {
            executeCalculateNextMonth()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { innerPadding ->
        val scrollState = rememberScrollState()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(scrollState)
                .padding(PaddingValues(horizontal = 16.dp, vertical = 8.dp)),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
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
                    onCalculateNextMonthClick = onCalculateNextMonthClick,
                    onClearClick = { showClearDialog = true },
                    onCopyWhatsAppClick = performCopy,
                    onShareClick = performShare,
                )

                Spacer(modifier = Modifier.height(16.dp))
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

    if (showRecalcDialog) {
        ConfirmCalculateNextMonthDialog(
            sourceMonthTitle = state.currentMonth.displayTitle(),
            targetMonthTitle = state.forecast.targetMonth.displayTitle(),
            existingCount = state.nextMonthExistingMarksCount,
            onConfirm = {
                showRecalcDialog = false
                executeCalculateNextMonth()
            },
            onDismiss = { showRecalcDialog = false },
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
