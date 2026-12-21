package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.ScheduleRepository
import com.example.data.local.ScheduleDatabase
import com.example.ui.ScheduleScreen
import com.example.ui.ScheduleViewModel
import com.example.ui.theme.Folga5x2Theme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val database = ScheduleDatabase.getInstance(applicationContext)
        val repository = ScheduleRepository(database.scheduleDao())

        setContent {
            val scheduleViewModel: ScheduleViewModel = viewModel(
                factory = ScheduleViewModel.Factory(repository)
            )
            val uiState by scheduleViewModel.uiState.collectAsStateWithLifecycle()

            Folga5x2Theme(darkTheme = uiState.darkTheme) {
                ScheduleScreen(viewModel = scheduleViewModel)
            }
        }
    }
}
