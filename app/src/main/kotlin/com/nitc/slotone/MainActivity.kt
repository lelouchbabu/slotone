package com.nitc.slotone

import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nitc.slotone.background.HomeWidgets
import com.nitc.slotone.engine.TimetableEngine
import com.nitc.slotone.ui.SlotOneApp
import com.nitc.slotone.ui.theme.Appearance
import com.nitc.slotone.ui.theme.SlotOneColors
import com.nitc.slotone.ui.theme.SlotOneTheme
import com.nitc.slotone.ui.theme.paletteFor
import com.nitc.slotone.viewmodel.NavTab
import com.nitc.slotone.viewmodel.SlotOneViewModel

class MainActivity : ComponentActivity() {
    private var plannerAction by mutableStateOf<String?>(null)
    private val model by viewModels<SlotOneViewModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val preferences = getSharedPreferences("appearance", MODE_PRIVATE)
        val saved = preferences.getString("mode", null)
        val initial = Appearance.entries.firstOrNull { it.name == saved } ?: Appearance.System
        val systemDark = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
            Configuration.UI_MODE_NIGHT_YES
        applyWindowTheme(if (initial == Appearance.System) systemDark else initial == Appearance.Dark)

        if (savedInstanceState == null) handleShortcut(intent)
        setContent {
            val state by model.uiState.collectAsStateWithLifecycle()
            var appearance by remember { mutableStateOf(initial) }
            val dark = when (appearance) {
                Appearance.System -> isSystemInDarkTheme()
                Appearance.Light -> false
                Appearance.Dark -> true
            }
            SlotOneTheme(appearance, dark, onAppearanceChange = {
                appearance = it
                preferences.edit().putString("mode", it.name).apply()
            }) {
                LaunchedEffect(dark) { applyWindowTheme(dark) }
                if (state.loaded) {
                    SlotOneApp(model, plannerAction) { plannerAction = null }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(SlotOneColors.Canvas),
                    )
                }
            }
        }
    }

    private fun applyWindowTheme(dark: Boolean) {
        val bars = if (dark) SystemBarStyle.dark(Color.TRANSPARENT)
            else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        window.setBackgroundDrawable(ColorDrawable(paletteFor(dark).Canvas.toArgb()))
    }

    override fun onResume() {
        super.onResume()
        model.refreshReminders()
        model.resumePendingInstallIfAllowed(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShortcut(intent)
    }

    private fun handleShortcut(intent: Intent) {
        when (intent.action) {
            OPEN_TASKS, OPEN_CALENDAR, ADD_TASK -> {
                plannerAction = intent.action
                model.selectTab(NavTab.CALENDAR)
            }
            OPEN_TODAY -> model.jumpToDate(TimetableEngine.todayIso(), switchToToday = true)
            HomeWidgets.ACTION_OPEN_ATTENDANCE -> model.selectTab(NavTab.ATTENDANCE)
            OPEN_TOOLS -> model.selectTab(NavTab.TOOLS)
        }
    }

    companion object {
        const val OPEN_CALENDAR = "com.nitc.slotone.OPEN_CALENDAR"
        const val ADD_TASK = "com.nitc.slotone.ADD_TASK"
        const val OPEN_TASKS = "com.nitc.slotone.OPEN_TASKS"
        const val OPEN_TODAY = "com.nitc.slotone.OPEN_TODAY"
        const val OPEN_TOOLS = "com.nitc.slotone.OPEN_TOOLS"
    }
}
