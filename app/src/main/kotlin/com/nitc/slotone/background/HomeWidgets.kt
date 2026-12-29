package com.nitc.slotone.background

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import com.nitc.slotone.R
import com.nitc.slotone.data.NitcSlots
import com.nitc.slotone.engine.TaskTimes
import com.nitc.slotone.engine.TimetableEngine
import com.nitc.slotone.model.SessionState
import com.nitc.slotone.model.TaskPriority
import com.nitc.slotone.model.ThemeMode
import com.nitc.slotone.model.WorkspaceSnapshot
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

class TodayWidget : SlotWidget()
class TasksWidget : SlotWidget()

open class SlotWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refresh(context)
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        refresh(context)

    private fun refresh(context: Context) {
        context.sendBroadcast(Intent(context, RefreshReceiver::class.java))
    }
}

data class WidgetText(val heading: String, val title: String, val detail: String, val next: String = "")

object HomeWidgets {
    fun content(state: WorkspaceSnapshot, tasks: Boolean, now: LocalDateTime): WidgetText {
        if (tasks) {
            val open = state.tasks.filterNot { it.completed }.sortedWith(
                compareBy<com.nitc.slotone.model.StudentTask> {
                    TaskTimes.deadline(it.dueDate, it.dueTime) ?: LocalDateTime.MAX
                }.thenByDescending { it.priority == TaskPriority.HIGH },
            )
            val first = open.firstOrNull() ?: return WidgetText("SLOTONE   /   TASKS", "All clear", "Tap to add a task")
            val due = TaskTimes.deadline(first.dueDate, first.dueTime)
            val label = when {
                due == null -> "Anytime"
                due < now -> "Overdue · ${first.dueDate}"
                due.toLocalDate() == now.toLocalDate() -> "Today"
                else -> due.format(DateTimeFormatter.ofPattern("EEE, d MMM"))
            }
            return WidgetText("TASKS   /   ${open.size} PENDING", first.title,
                label + (first.dueTime?.let { " · $it" } ?: ""), open.getOrNull(1)?.let { "Next · ${it.title}" }.orEmpty())
        }
        val heading = "TODAY   /   " + now.format(DateTimeFormatter.ofPattern("EEE, d MMM")).uppercase()
        val minute = now.hour * 60 + now.minute
        val remaining = TimetableEngine.resolveSessionsForDate(
            now.toLocalDate().toString(), state.subjects, state.overrides, emptyList(),
            state.calendarOverrides, state.settings.respectAcademicCalendar,
        ).filter {
            it.state != SessionState.CANCELED &&
                NitcSlots.getCoveredPeriods(it.periodId, it.spanPeriods).last().endMinutes > minute
        }
        val current = remaining.firstOrNull() ?: return WidgetText(heading,
            if (state.subjects.isEmpty()) "Add your first course" else "No more classes", "Open today's schedule")
        val end = NitcSlots.getCoveredPeriods(current.periodId, current.spanPeriods).last().endTime
        val label = if (current.state == SessionState.EXTRA) "Extra" else current.slotCode
        return WidgetText(heading, current.subject.name, "${current.periodId.startTime} – $end · $label",
            remaining.getOrNull(1)?.let { "${it.periodId.startTime} · ${it.subject.name}" }.orEmpty())
    }

    fun update(context: Context, state: WorkspaceSnapshot) {
        val manager = AppWidgetManager.getInstance(context)
        val night = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        val dark = state.settings.themeMode == ThemeMode.DARK ||
            (state.settings.themeMode == ThemeMode.SYSTEM && night == Configuration.UI_MODE_NIGHT_YES)
        for (provider in listOf(TodayWidget::class.java, TasksWidget::class.java)) {
            val ids = manager.getAppWidgetIds(ComponentName(context, provider))
            if (ids.isEmpty()) continue
            val tasks = provider == TasksWidget::class.java
            val text = content(state, tasks, LocalDateTime.now())
            for (id in ids) {
                val height = manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
                val tall = height >= 128
                val views = RemoteViews(context.packageName, R.layout.home_widget).apply {
                    setInt(R.id.widget, "setBackgroundResource", if (dark) R.drawable.widget_dark else R.drawable.widget_light)
                    setTextViewText(R.id.widget_heading, text.heading)
                    setViewVisibility(R.id.widget_heading, if (height in 1..72) View.GONE else View.VISIBLE)
                    setTextViewText(R.id.widget_title, text.title)
                    setTextViewText(R.id.widget_detail, text.detail)
                    setTextViewText(R.id.widget_next, text.next)
                    setViewVisibility(R.id.widget_next, if (tall && text.next.isNotEmpty()) View.VISIBLE else View.GONE)
                    setTextColor(R.id.widget_heading, (if (dark) 0xFFB2C4FF else 0xFF245DDA).toInt())
                    setTextColor(R.id.widget_title, (if (dark) 0xFFF6F6F7 else 0xFF0F172A).toInt())
                    val muted = (if (dark) 0xFFC3C3C9 else 0xFF526075).toInt()
                    setTextColor(R.id.widget_detail, muted)
                    setTextColor(R.id.widget_next, muted)
                    setOnClickPendingIntent(R.id.widget, shortcut(context, tasks))
                }
                manager.updateAppWidget(id, views)
            }
        }
    }
}
