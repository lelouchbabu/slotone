package com.nitc.slotone

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nitc.slotone.background.HomeWidgets
import com.nitc.slotone.engine.TimetableEngine
import com.nitc.slotone.model.ThemeMode
import com.nitc.slotone.ui.SlotOneApp
import com.nitc.slotone.ui.theme.SlotOneTheme
import com.nitc.slotone.viewmodel.NavTab
import com.nitc.slotone.viewmodel.SlotOneViewModel

class MainActivity : ComponentActivity() {
    private val model by viewModels<SlotOneViewModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handleShortcut(intent)
        setContent {
            val state by model.uiState.collectAsStateWithLifecycle()
            val dark = when (state.settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
            }
            LaunchedEffect(dark) {
                val bars = if (dark) SystemBarStyle.dark(Color.TRANSPARENT)
                else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
            }
            SlotOneTheme(dark) {
                if (state.loaded) SlotOneApp(model)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        model.refreshReminders()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShortcut(intent)
    }

    private fun handleShortcut(intent: Intent) {
        when (intent.action) {
            OPEN_TASKS -> model.selectTab(NavTab.CALENDAR)
            OPEN_TODAY -> model.jumpToDate(TimetableEngine.todayIso(), switchToToday = true)
            HomeWidgets.ACTION_OPEN_ATTENDANCE -> model.selectTab(NavTab.ATTENDANCE)
        }
    }

    companion object {
        const val OPEN_TASKS = "com.nitc.slotone.OPEN_TASKS"
        const val OPEN_TODAY = "com.nitc.slotone.OPEN_TODAY"
    }
}
