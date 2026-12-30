package com.nitc.slotone.background

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import com.nitc.slotone.MainActivity
import com.nitc.slotone.R
import com.nitc.slotone.data.NitcAcademicCalendar
import com.nitc.slotone.data.NitcSlots
import com.nitc.slotone.engine.TaskTimes
import com.nitc.slotone.engine.TimetableEngine
import com.nitc.slotone.model.AcademicDayKind
import com.nitc.slotone.model.AttendanceHealth
import com.nitc.slotone.model.SessionState
import com.nitc.slotone.model.StudentTask
import com.nitc.slotone.model.SubjectColorId
import com.nitc.slotone.model.TaskCategory
import com.nitc.slotone.model.TaskPriority
import com.nitc.slotone.model.ThemeMode
import com.nitc.slotone.model.WorkspaceSnapshot
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

class TodayWidget : SlotWidget()
class TasksWidget : SlotWidget()
class AttendanceWidget : SlotWidget()

open class SlotWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refresh(context)
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        refresh(context)

    private fun refresh(context: Context) {
        context.sendBroadcast(Intent(context, RefreshReceiver::class.java))
    }
}

data class WidgetText(val heading: String, val title: String, val detail: String, val next: String = "")

enum class WidgetTone { COBALT, SAFE, WARNING, DANGER, FEST, MUTED }

data class TodayHeroItem(
    val title: String,
    val slotLabel: String,
    val statusLabel: String,
    val meta: String,
    val timeOnlyMeta: String,
    val isLive: Boolean,
    val isExtra: Boolean,
    val progressPercent: Int,
    val color: SubjectColorId,
)

data class TodayUpcomingItem(
    val startTime: String,
    val title: String,
    val slotLabel: String,
    val color: SubjectColorId,
)

data class TodayWidgetModel(
    val dateLabel: String,
    val academicPillLabel: String,
    val academicPillTone: WidgetTone,
    val hero: TodayHeroItem?,
    val upcoming: List<TodayUpcomingItem>,
    val emptyTitle: String,
    val emptySubtitle: String,
    val emptyTone: WidgetTone,
    val footerText: String,
    val footerTone: WidgetTone,
)

data class TaskRowItem(
    val title: String,
    val meta: String,
    val dueLabel: String,
    val dueTone: WidgetTone,
    val isOverdue: Boolean,
    val isHighPriority: Boolean,
    val isDueToday: Boolean,
)

data class TasksWidgetModel(
    val badgeText: String,
    val badgeTone: WidgetTone,
    val rows: List<TaskRowItem>,
    val totalOpen: Int,
)

data class AttendanceSubjectRow(
    val name: String,
    val pctLabel: String,
    val marginLabel: String,
    val marginTone: WidgetTone,
    val color: SubjectColorId,
)

data class AttendanceWidgetModel(
    val percentText: String,
    val progressPercent: Int,
    val metaText: String,
    val healthLabel: String,
    val healthTone: WidgetTone,
    val rows: List<AttendanceSubjectRow>,
    val emptyHint: String?,
)

object HomeWidgets {
    const val ACTION_OPEN_ATTENDANCE = "com.nitc.slotone.OPEN_ATTENDANCE"

    private val HEADER_DATE_FMT = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH)
    private val DUE_DATE_FMT = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH)

    /**
     * Backward-compatible summary helper covered by unit tests.
     */
    fun content(state: WorkspaceSnapshot, tasks: Boolean, now: LocalDateTime): WidgetText {
        if (tasks) {
            val open = state.tasks.filterNot { it.completed }.sortedWith(
                compareBy<StudentTask> {
                    TaskTimes.deadline(it.dueDate, it.dueTime) ?: LocalDateTime.MAX
                }.thenByDescending { it.priority == TaskPriority.HIGH },
            )
            val first = open.firstOrNull() ?: return WidgetText("SLOTONE   /   TASKS", "All clear", "Tap to add a task")
            val due = TaskTimes.deadline(first.dueDate, first.dueTime)
            val label = when {
                due == null -> "Anytime"
                due < now -> "Overdue · ${first.dueDate}"
                due.toLocalDate() == now.toLocalDate() -> "Today"
                else -> due.format(DUE_DATE_FMT)
            }
            return WidgetText(
                "TASKS   /   ${open.size} PENDING",
                first.title,
                label + (first.dueTime?.let { " · $it" } ?: ""),
                open.getOrNull(1)?.let { "Next · ${it.title}" }.orEmpty(),
            )
        }
        val heading = "TODAY   /   " + now.format(HEADER_DATE_FMT).uppercase(Locale.ENGLISH)
        val minute = now.hour * 60 + now.minute
        val remaining = TimetableEngine.resolveSessionsForDate(
            now.toLocalDate().toString(),
            state.subjects,
            state.overrides,
            emptyList(),
            state.calendarOverrides,
            state.settings.respectAcademicCalendar,
        ).filter {
            it.state != SessionState.CANCELED &&
                NitcSlots.getCoveredPeriods(it.periodId, it.spanPeriods).last().endMinutes > minute
        }
        val current = remaining.firstOrNull() ?: return WidgetText(
            heading,
            if (state.subjects.isEmpty()) "Add your first course" else "No more classes",
            "Open today's schedule",
        )
        val end = NitcSlots.getCoveredPeriods(current.periodId, current.spanPeriods).last().endTime
        val label = if (current.state == SessionState.EXTRA) "Extra" else current.slotCode
        return WidgetText(
            heading,
            current.subject.name,
            "${current.periodId.startTime} – $end · $label",
            remaining.getOrNull(1)?.let { "${it.periodId.startTime} · ${it.subject.name}" }.orEmpty(),
        )
    }

    fun buildTodayModel(state: WorkspaceSnapshot, now: LocalDateTime = LocalDateTime.now()): TodayWidgetModel {
        val today = now.toLocalDate()
        val todayIso = today.toString()
        val minute = now.hour * 60 + now.minute
        val dateLabel = "Today · ${now.format(HEADER_DATE_FMT)}"

        val academicDay = NitcAcademicCalendar.resolveDay(
            dateStr = todayIso,
            customOverrides = state.calendarOverrides,
            respectAcademicCalendar = state.settings.respectAcademicCalendar,
        )

        val (pillLabel, pillTone) = when {
            academicDay.isTimetableSwap -> "${academicDay.followsWeekday?.shortLabel ?: "Fri"} TT" to WidgetTone.COBALT
            academicDay.instructionalDayNumber != null -> "Day ${academicDay.instructionalDayNumber}" to WidgetTone.COBALT
            academicDay.kind == AcademicDayKind.HOLIDAY -> "Holiday" to WidgetTone.DANGER
            academicDay.kind == AcademicDayKind.MID_SEM -> "Mid Sem" to WidgetTone.WARNING
            academicDay.kind == AcademicDayKind.END_SEM -> "End Sem" to WidgetTone.WARNING
            academicDay.kind == AcademicDayKind.FEST -> "Ragam '27" to WidgetTone.FEST
            academicDay.kind == AcademicDayKind.BUFFER -> "Buffer Day" to WidgetTone.SAFE
            academicDay.kind == AcademicDayKind.ENROLLMENT -> "Enrollment" to WidgetTone.WARNING
            academicDay.kind == AcademicDayKind.WEEKEND -> "Weekend" to WidgetTone.MUTED
            else -> "Slot 1" to WidgetTone.MUTED
        }

        val allActiveToday = TimetableEngine.resolveSessionsForDate(
            dateStr = todayIso,
            subjects = state.subjects,
            overrides = state.overrides,
            attendanceRecords = state.attendance,
            calendarOverrides = state.calendarOverrides,
            respectAcademicCalendar = state.settings.respectAcademicCalendar,
        ).filter { it.state != SessionState.CANCELED }

        val remaining = allActiveToday.filter {
            NitcSlots.getCoveredPeriods(it.periodId, it.spanPeriods).last().endMinutes > minute
        }
        val finishedCount = allActiveToday.size - remaining.size

        val hero = remaining.firstOrNull()?.let { session ->
            val covered = NitcSlots.getCoveredPeriods(session.periodId, session.spanPeriods)
            val startMin = session.periodId.startMinutes
            val endMin = covered.last().endMinutes
            val endTime = covered.last().endTime
            val isLive = minute in startMin until endMin
            val isExtra = session.state == SessionState.EXTRA
            val slotLabel = if (isExtra) "EXTRA" else session.slotCode
            val progress = if (isLive) {
                (((minute - startMin).toFloat() / (endMin - startMin).coerceAtLeast(1)) * 100f)
                    .roundToInt()
                    .coerceIn(5, 100)
            } else {
                0
            }
            val minsUntil = (startMin - minute).coerceAtLeast(0)
            val statusLabel = when {
                isLive -> "LIVE NOW · ENDS $endTime"
                isExtra && minsUntil < 60 -> "EXTRA CLASS · IN ${minsUntil}M"
                isExtra -> "EXTRA CLASS · AT ${session.periodId.startTime}"
                minsUntil < 60 -> "UP NEXT · IN ${minsUntil}M"
                else -> "UP NEXT · AT ${session.periodId.startTime}"
            }
            val timeSpan = "${session.periodId.startTime} – $endTime"
            val extraTag = when {
                session.spanPeriods > 1 -> "${session.spanPeriods}h Lab"
                session.subject.instructor.isNotBlank() -> session.subject.instructor
                else -> ""
            }
            val fullMeta = if (extraTag.isNotEmpty()) "$timeSpan · $extraTag" else timeSpan
            TodayHeroItem(
                title = session.subject.name,
                slotLabel = slotLabel,
                statusLabel = statusLabel,
                meta = fullMeta,
                timeOnlyMeta = timeSpan,
                isLive = isLive,
                isExtra = isExtra,
                progressPercent = progress,
                color = session.subject.color,
            )
        }

        val upcoming = remaining.drop(1).take(3).map { session ->
            TodayUpcomingItem(
                startTime = session.periodId.startTime,
                title = session.subject.name,
                slotLabel = if (session.state == SessionState.EXTRA) "EXTRA" else session.slotCode,
                color = session.subject.color,
            )
        }

        val (emptyTitle, emptySubtitle, emptyTone) = when {
            state.subjects.isEmpty() -> Triple(
                "Add your first course",
                "Set up NITC Slot 1 timetable in SlotOne",
                WidgetTone.COBALT,
            )
            !academicDay.hasRegularClasses && allActiveToday.isEmpty() -> Triple(
                academicDay.title.ifBlank { "No classes today" },
                academicDay.subtitle.ifBlank { "Enjoy your day off · Tap to view schedule" },
                pillTone,
            )
            finishedCount > 0 -> Triple(
                "All done for today",
                "$finishedCount ${if (finishedCount == 1) "class" else "classes"} completed · No more classes",
                WidgetTone.SAFE,
            )
            else -> Triple(
                "No classes today",
                "Free schedule · Tap to open Today",
                WidgetTone.SAFE,
            )
        }

        val buckets = TaskTimes.bucketTasks(state.tasks, now)
        val overdueCount = buckets.overdue.size
        val dueTodayCount = buckets.today.size
        val openTotal = overdueCount + dueTodayCount + buckets.upcoming.size + buckets.anytime.size

        val (footerText, footerTone) = when {
            overdueCount > 0 && dueTodayCount > 0 ->
                "$overdueCount overdue · $dueTodayCount due today" to WidgetTone.DANGER
            overdueCount > 0 ->
                "$overdueCount overdue ${if (overdueCount == 1) "task" else "tasks"}" to WidgetTone.DANGER
            dueTodayCount > 0 ->
                "$dueTodayCount ${if (dueTodayCount == 1) "task" else "tasks"} due today" to WidgetTone.COBALT
            openTotal > 0 ->
                "$openTotal upcoming in planner" to WidgetTone.MUTED
            else ->
                "All clear today" to WidgetTone.SAFE
        }

        return TodayWidgetModel(
            dateLabel = dateLabel,
            academicPillLabel = pillLabel,
            academicPillTone = pillTone,
            hero = hero,
            upcoming = upcoming,
            emptyTitle = emptyTitle,
            emptySubtitle = emptySubtitle,
            emptyTone = emptyTone,
            footerText = footerText,
            footerTone = footerTone,
        )
    }

    fun buildTasksModel(state: WorkspaceSnapshot, now: LocalDateTime = LocalDateTime.now()): TasksWidgetModel {
        val buckets = TaskTimes.bucketTasks(state.tasks, now)
        val subjectNames = state.subjects.associate { it.id to it.name }
        val today = now.toLocalDate()
        val tomorrow = today.plusDays(1)

        val ordered = buckets.overdue + buckets.today + buckets.upcoming + buckets.anytime
        val overdueCount = buckets.overdue.size
        val totalOpen = ordered.size

        val (badgeText, badgeTone) = when {
            overdueCount > 0 -> "$overdueCount overdue" to WidgetTone.DANGER
            totalOpen > 0 -> "$totalOpen open" to WidgetTone.COBALT
            else -> "All clear" to WidgetTone.SAFE
        }

        val rows = ordered.take(4).map { task ->
            val due = TaskTimes.deadline(task.dueDate, task.dueTime)
            val dueDay = due?.toLocalDate()
            val isOverdue = due != null && due.isBefore(now)
            val isDueToday = dueDay != null && dueDay.isEqual(today)
            val isHigh = task.priority == TaskPriority.HIGH

            val dueLabel = when {
                due == null -> "Anytime"
                isOverdue && isDueToday -> task.dueTime?.let { "Late · $it" } ?: "Overdue"
                isOverdue -> "Overdue · ${TimetableEngine.formatShortDate(task.dueDate ?: "")}"
                isDueToday -> task.dueTime?.let { "Today · $it" } ?: "Today"
                dueDay != null && dueDay.isEqual(tomorrow) -> "Tomorrow"
                else -> due.format(DUE_DATE_FMT)
            }

            val dueTone = when {
                isOverdue -> WidgetTone.DANGER
                isDueToday -> WidgetTone.COBALT
                isHigh -> WidgetTone.WARNING
                else -> WidgetTone.MUTED
            }

            val metaParts = buildList {
                task.subjectId?.let { subjectNames[it] }?.takeIf { it.isNotBlank() }?.let { add(it) }
                if (task.category != TaskCategory.GENERAL) add(task.category.label)
            }

            TaskRowItem(
                title = task.title,
                meta = metaParts.joinToString(" · "),
                dueLabel = dueLabel,
                dueTone = dueTone,
                isOverdue = isOverdue,
                isHighPriority = isHigh,
                isDueToday = isDueToday,
            )
        }

        return TasksWidgetModel(
            badgeText = badgeText,
            badgeTone = badgeTone,
            rows = rows,
            totalOpen = totalOpen,
        )
    }

    fun buildAttendanceModel(state: WorkspaceSnapshot): AttendanceWidgetModel {
        val target = state.settings.targetAttendance
        val overall = TimetableEngine.computeOverallAttendance(
            subjects = state.subjects,
            attendanceRecords = state.attendance,
            overrides = state.overrides,
            globalTarget = target,
            calendarOverrides = state.calendarOverrides,
            respectAcademicCalendar = state.settings.respectAcademicCalendar,
        )

        val subjectMap = state.subjects.associateBy { it.id }
        val pct = overall.percentage

        val (healthLabel, healthTone) = when {
            overall.conducted == 0 || pct == null -> "No data" to WidgetTone.MUTED
            overall.shortageCount > 0 ->
                "${overall.shortageCount} shortage" to WidgetTone.DANGER
            pct < target -> "Shortage" to WidgetTone.DANGER
            pct < target + 5.0 -> "Borderline" to WidgetTone.WARNING
            else -> "Safe" to WidgetTone.SAFE
        }

        val percentText = pct?.let { String.format(Locale.US, "%.1f%%", it) } ?: "—%"
        val progressPercent = pct?.roundToInt()?.coerceIn(0, 100) ?: 0
        val metaText = when {
            state.subjects.isEmpty() -> "No courses yet"
            overall.conducted == 0 -> "${state.subjects.size} courses · Target ${target}%"
            else -> "${overall.present}/${overall.conducted} · Target ${target}%"
        }

        val prioritized = overall.perSubject.sortedWith(
            compareBy<com.nitc.slotone.model.SubjectAttendanceStats>(
                {
                    when (it.health) {
                        AttendanceHealth.SHORTAGE -> 0
                        AttendanceHealth.BORDERLINE -> 1
                        AttendanceHealth.SAFE -> 2
                        AttendanceHealth.NO_DATA -> 3
                    }
                },
                { -it.mustAttend },
                { it.percentage ?: 999.0 },
                { it.canMiss },
            ),
        )

        val rows = prioritized.take(3).mapNotNull { stat ->
            val sub = subjectMap[stat.subjectId] ?: return@mapNotNull null
            val pctLabel = stat.percentage?.let { String.format(Locale.US, "%.0f%%", it) } ?: "—"
            val (marginLabel, marginTone) = when (stat.health) {
                AttendanceHealth.SHORTAGE -> "Need ${stat.mustAttend}" to WidgetTone.DANGER
                AttendanceHealth.BORDERLINE ->
                    (if (stat.canMiss > 0) "Miss ${stat.canMiss}" else "On edge") to WidgetTone.WARNING
                AttendanceHealth.SAFE -> "Miss ${stat.canMiss}" to WidgetTone.SAFE
                AttendanceHealth.NO_DATA -> "0/0" to WidgetTone.MUTED
            }
            AttendanceSubjectRow(
                name = sub.name,
                pctLabel = pctLabel,
                marginLabel = marginLabel,
                marginTone = marginTone,
                color = sub.color,
            )
        }

        val emptyHint = when {
            state.subjects.isEmpty() -> "Add courses in SlotOne to track safe bunk & recovery margins"
            overall.conducted == 0 -> "Mark attendance in SlotOne to unlock per-course margins"
            else -> null
        }

        return AttendanceWidgetModel(
            percentText = percentText,
            progressPercent = progressPercent,
            metaText = metaText,
            healthLabel = healthLabel,
            healthTone = healthTone,
            rows = rows,
            emptyHint = emptyHint,
        )
    }

    fun update(context: Context, state: WorkspaceSnapshot) {
        val manager = AppWidgetManager.getInstance(context)
        val night = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        val dark = state.settings.themeMode == ThemeMode.DARK ||
            (state.settings.themeMode == ThemeMode.SYSTEM && night == Configuration.UI_MODE_NIGHT_YES)
        val now = LocalDateTime.now()

        updateTodayWidgets(context, manager, state, dark, now)
        updateTasksWidgets(context, manager, state, dark, now)
        updateAttendanceWidgets(context, manager, state, dark)
    }

    private fun updateTodayWidgets(
        context: Context,
        manager: AppWidgetManager,
        state: WorkspaceSnapshot,
        dark: Boolean,
        now: LocalDateTime,
    ) {
        val ids = manager.getAppWidgetIds(ComponentName(context, TodayWidget::class.java))
        if (ids.isEmpty()) return
        val model = buildTodayModel(state, now)

        val inkPrimary = if (dark) 0xFFF6F6F7.toInt() else 0xFF0F172A.toInt()
        val inkSecondary = if (dark) 0xFFC3C3C9.toInt() else 0xFF525D70.toInt()
        val inkMuted = if (dark) 0xFF9C9CA5.toInt() else 0xFF64748B.toInt()
        val accentColor = if (dark) 0xFFB2C4FF.toInt() else 0xFF2563EB.toInt()
        val liveColor = if (dark) 0xFF83DAB2.toInt() else 0xFF15803D.toInt()
        val extraColor = if (dark) 0xFFC5B2FA.toInt() else 0xFF7C3AED.toInt()

        val openTodayPi = launchIntent(context, MainActivity.OPEN_TODAY, 101)
        val openPlannerPi = launchIntent(context, MainActivity.OPEN_TASKS, 102)

        for (id in ids) {
            val options = manager.getAppWidgetOptions(id)
            val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
            val isCompact = height in 1..95
            val maxUpcoming = when {
                isCompact -> 0
                height in 96..147 -> 0
                height == 0 || height in 148..194 -> 1
                height in 195..245 -> 2
                else -> 3
            }

            val views = RemoteViews(context.packageName, R.layout.widget_today_layout).apply {
                setInt(R.id.today_root, "setBackgroundResource", if (dark) R.drawable.widget_dark else R.drawable.widget_light)
                setImageViewResource(R.id.today_brand, if (dark) R.drawable.widget_brand_mark_dark else R.drawable.widget_brand_mark)
                setTextViewText(R.id.today_date, model.dateLabel)
                setTextColor(R.id.today_date, inkPrimary)
                applyPill(this, R.id.today_academic_pill, model.academicPillLabel, model.academicPillTone, dark)
                setViewVisibility(R.id.today_header, if (isCompact) View.GONE else View.VISIBLE)

                val hero = model.hero
                if (hero != null) {
                    setViewVisibility(R.id.today_hero_card, View.VISIBLE)
                    setViewVisibility(R.id.today_empty_card, View.GONE)

                    val heroBg = when {
                        hero.isLive && dark -> R.drawable.widget_hero_live_dark
                        hero.isLive -> R.drawable.widget_hero_live_light
                        dark -> R.drawable.widget_surface_dark
                        else -> R.drawable.widget_surface_light
                    }
                    setInt(R.id.today_hero_card, "setBackgroundResource", heroBg)
                    setInt(R.id.today_hero_bar, "setColorFilter", subjectAccent(hero.color, dark))

                    val statusColor = when {
                        hero.isLive -> liveColor
                        hero.isExtra -> extraColor
                        else -> accentColor
                    }
                    setInt(R.id.today_hero_dot, "setColorFilter", statusColor)
                    setTextViewText(R.id.today_hero_status, hero.statusLabel)
                    setTextColor(R.id.today_hero_status, statusColor)

                    setTextViewText(R.id.today_hero_title, hero.title)
                    setTextColor(R.id.today_hero_title, inkPrimary)

                    val slotTone = if (hero.isExtra) WidgetTone.FEST else WidgetTone.COBALT
                    applyPill(this, R.id.today_hero_slot, hero.slotLabel, slotTone, dark)

                    // When upcoming rows are hidden on 4x2/4x1, surface the next class right in hero_meta!
                    val metaLine = if (maxUpcoming == 0 && model.upcoming.isNotEmpty()) {
                        val nextItem = model.upcoming.first()
                        "${hero.timeOnlyMeta} · Next: ${nextItem.title}"
                    } else {
                        hero.meta
                    }
                    setTextViewText(R.id.today_hero_meta, metaLine)
                    setTextColor(R.id.today_hero_meta, inkSecondary)

                    if (hero.isLive && !isCompact) {
                        setViewVisibility(R.id.today_hero_progress_wrap, View.VISIBLE)
                        setViewVisibility(R.id.today_hero_progress_light, if (dark) View.GONE else View.VISIBLE)
                        setViewVisibility(R.id.today_hero_progress_dark, if (dark) View.VISIBLE else View.GONE)
                        setProgressBar(
                            if (dark) R.id.today_hero_progress_dark else R.id.today_hero_progress_light,
                            100,
                            hero.progressPercent,
                            false,
                        )
                    } else {
                        setViewVisibility(R.id.today_hero_progress_wrap, View.GONE)
                    }
                } else {
                    setViewVisibility(R.id.today_hero_card, View.GONE)
                    setViewVisibility(R.id.today_empty_card, View.VISIBLE)
                    setInt(
                        R.id.today_empty_card,
                        "setBackgroundResource",
                        if (dark) R.drawable.widget_surface_dark else R.drawable.widget_surface_light,
                    )
                    setInt(R.id.today_empty_icon, "setColorFilter", toneTextColor(model.emptyTone, dark))
                    setTextViewText(R.id.today_empty_title, model.emptyTitle)
                    setTextColor(R.id.today_empty_title, inkPrimary)
                    setTextViewText(R.id.today_empty_subtitle, model.emptySubtitle)
                    setTextColor(R.id.today_empty_subtitle, inkSecondary)
                }

                // Upcoming class rows
                val visibleUpcoming = model.upcoming.take(maxUpcoming)
                setViewVisibility(
                    R.id.today_upcoming_box,
                    if (visibleUpcoming.isNotEmpty()) View.VISIBLE else View.GONE,
                )
                val rowIds = listOf(
                    TodayRowIds(R.id.today_row_1, R.id.today_row_1_bar, R.id.today_row_1_time, R.id.today_row_1_title, R.id.today_row_1_slot),
                    TodayRowIds(R.id.today_row_2, R.id.today_row_2_bar, R.id.today_row_2_time, R.id.today_row_2_title, R.id.today_row_2_slot),
                    TodayRowIds(R.id.today_row_3, R.id.today_row_3_bar, R.id.today_row_3_time, R.id.today_row_3_title, R.id.today_row_3_slot),
                )
                rowIds.forEachIndexed { idx, idsSet ->
                    val item = visibleUpcoming.getOrNull(idx)
                    if (item != null) {
                        setViewVisibility(idsSet.container, View.VISIBLE)
                        setInt(idsSet.bar, "setColorFilter", subjectAccent(item.color, dark))
                        setTextViewText(idsSet.time, item.startTime)
                        setTextColor(idsSet.time, inkMuted)
                        setTextViewText(idsSet.title, item.title)
                        setTextColor(idsSet.title, inkPrimary)
                        val rowTone = if (item.slotLabel == "EXTRA") WidgetTone.FEST else WidgetTone.MUTED
                        applyPill(this, idsSet.slot, item.slotLabel, rowTone, dark)
                    } else {
                        setViewVisibility(idsSet.container, View.GONE)
                    }
                }

                // Footer tasks strip (hidden in compact 4x1)
                val footerVis = if (isCompact) View.GONE else View.VISIBLE
                setViewVisibility(R.id.today_spacer, footerVis)
                setViewVisibility(R.id.today_divider, footerVis)
                setViewVisibility(R.id.today_footer, footerVis)
                setImageViewResource(R.id.today_divider, if (dark) R.drawable.widget_divider_dark else R.drawable.widget_divider_light)
                setInt(R.id.today_footer_dot, "setColorFilter", toneTextColor(model.footerTone, dark))
                setTextViewText(R.id.today_footer_text, model.footerText)
                setTextColor(
                    R.id.today_footer_text,
                    if (model.footerTone == WidgetTone.DANGER) toneTextColor(WidgetTone.DANGER, dark) else inkSecondary,
                )
                setTextColor(R.id.today_footer_cta, accentColor)

                setOnClickPendingIntent(R.id.today_root, openTodayPi)
                setOnClickPendingIntent(R.id.today_footer, openPlannerPi)
            }
            manager.updateAppWidget(id, views)
        }
    }

    private fun updateTasksWidgets(
        context: Context,
        manager: AppWidgetManager,
        state: WorkspaceSnapshot,
        dark: Boolean,
        now: LocalDateTime,
    ) {
        val ids = manager.getAppWidgetIds(ComponentName(context, TasksWidget::class.java))
        if (ids.isEmpty()) return
        val model = buildTasksModel(state, now)

        val inkPrimary = if (dark) 0xFFF6F6F7.toInt() else 0xFF0F172A.toInt()
        val inkSecondary = if (dark) 0xFFC3C3C9.toInt() else 0xFF525D70.toInt()
        val inkMuted = if (dark) 0xFF9C9CA5.toInt() else 0xFF64748B.toInt()
        val accentColor = if (dark) 0xFFB2C4FF.toInt() else 0xFF2563EB.toInt()
        val openPlannerPi = launchIntent(context, MainActivity.OPEN_TASKS, 103)

        for (id in ids) {
            val height = manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
            val isCompact = height in 1..95
            val maxRows = when {
                isCompact -> 1
                height in 96..145 -> 2
                height == 0 || height in 146..204 -> 3
                else -> 4
            }

            val views = RemoteViews(context.packageName, R.layout.widget_tasks_layout).apply {
                setInt(R.id.tasks_root, "setBackgroundResource", if (dark) R.drawable.widget_dark else R.drawable.widget_light)
                setImageViewResource(R.id.tasks_brand, if (dark) R.drawable.widget_brand_mark_dark else R.drawable.widget_brand_mark)
                setTextColor(R.id.tasks_heading, inkPrimary)
                applyPill(this, R.id.tasks_badge, model.badgeText, model.badgeTone, dark)
                setViewVisibility(R.id.tasks_header, if (isCompact) View.GONE else View.VISIBLE)

                if (model.rows.isEmpty()) {
                    setViewVisibility(R.id.tasks_empty_card, View.VISIBLE)
                    setViewVisibility(R.id.tasks_list, View.GONE)
                    setInt(
                        R.id.tasks_empty_card,
                        "setBackgroundResource",
                        if (dark) R.drawable.widget_surface_dark else R.drawable.widget_surface_light,
                    )
                    setInt(R.id.tasks_empty_icon, "setColorFilter", toneTextColor(WidgetTone.SAFE, dark))
                    setTextColor(R.id.tasks_empty_title, inkPrimary)
                    setTextColor(R.id.tasks_empty_subtitle, inkSecondary)
                } else {
                    setViewVisibility(R.id.tasks_empty_card, View.GONE)
                    setViewVisibility(R.id.tasks_list, View.VISIBLE)
                    setInt(
                        R.id.task_row_1,
                        "setBackgroundResource",
                        if (dark) R.drawable.widget_surface_dark else R.drawable.widget_surface_light,
                    )

                    val rowSets = listOf(
                        TaskRowIds(R.id.task_row_1, R.id.task_row_1_ring, R.id.task_row_1_title, R.id.task_row_1_meta, R.id.task_row_1_due),
                        TaskRowIds(R.id.task_row_2, R.id.task_row_2_ring, R.id.task_row_2_title, R.id.task_row_2_meta, R.id.task_row_2_due),
                        TaskRowIds(R.id.task_row_3, R.id.task_row_3_ring, R.id.task_row_3_title, R.id.task_row_3_meta, R.id.task_row_3_due),
                        TaskRowIds(R.id.task_row_4, R.id.task_row_4_ring, R.id.task_row_4_title, R.id.task_row_4_meta, R.id.task_row_4_due),
                    )
                    val shown = model.rows.take(maxRows)
                    rowSets.forEachIndexed { idx, rowIds ->
                        val item = shown.getOrNull(idx)
                        if (item != null) {
                            setViewVisibility(rowIds.container, View.VISIBLE)
                            val ringColor = when {
                                item.isOverdue -> toneTextColor(WidgetTone.DANGER, dark)
                                item.isHighPriority -> toneTextColor(WidgetTone.WARNING, dark)
                                item.isDueToday -> accentColor
                                else -> inkMuted
                            }
                            setInt(rowIds.ring, "setColorFilter", ringColor)
                            setTextViewText(rowIds.title, item.title)
                            setTextColor(rowIds.title, inkPrimary)

                            // Show meta subtitle on the primary highlight card (and on secondary rows if roomy)
                            val showMeta = item.meta.isNotEmpty() && (idx == 0 || height >= 205)
                            setViewVisibility(rowIds.meta, if (showMeta) View.VISIBLE else View.GONE)
                            if (showMeta) {
                                setTextViewText(rowIds.meta, item.meta)
                                setTextColor(rowIds.meta, inkMuted)
                            }
                            applyPill(this, rowIds.due, item.dueLabel, item.dueTone, dark)
                        } else {
                            setViewVisibility(rowIds.container, View.GONE)
                        }
                    }
                }

                val overflow = (model.totalOpen - maxRows).coerceAtLeast(0)
                val showFooter = !isCompact && (height == 0 || height >= 132 || overflow > 0)
                val footerVis = if (showFooter) View.VISIBLE else View.GONE
                setViewVisibility(R.id.tasks_spacer, footerVis)
                setViewVisibility(R.id.tasks_divider, footerVis)
                setViewVisibility(R.id.tasks_footer, footerVis)
                setImageViewResource(R.id.tasks_divider, if (dark) R.drawable.widget_divider_dark else R.drawable.widget_divider_light)
                setTextViewText(
                    R.id.tasks_footer_left,
                    when {
                        overflow > 0 -> "+$overflow more in planner"
                        model.totalOpen > 0 -> "Calendar & deadlines"
                        else -> "Tap to add a deadline"
                    },
                )
                setTextColor(R.id.tasks_footer_left, inkMuted)
                setTextColor(R.id.tasks_footer_cta, accentColor)

                setOnClickPendingIntent(R.id.tasks_root, openPlannerPi)
            }
            manager.updateAppWidget(id, views)
        }
    }

    private fun updateAttendanceWidgets(
        context: Context,
        manager: AppWidgetManager,
        state: WorkspaceSnapshot,
        dark: Boolean,
    ) {
        val ids = manager.getAppWidgetIds(ComponentName(context, AttendanceWidget::class.java))
        if (ids.isEmpty()) return
        val model = buildAttendanceModel(state)

        val inkPrimary = if (dark) 0xFFF6F6F7.toInt() else 0xFF0F172A.toInt()
        val inkSecondary = if (dark) 0xFFC3C3C9.toInt() else 0xFF525D70.toInt()
        val inkMuted = if (dark) 0xFF9C9CA5.toInt() else 0xFF64748B.toInt()
        val openAttendancePi = launchIntent(context, ACTION_OPEN_ATTENDANCE, 104)

        for (id in ids) {
            val options = manager.getAppWidgetOptions(id)
            val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
            val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
            val isNarrow = width in 1..205
            val maxRows = when {
                isNarrow && height in 1..155 -> 1
                height == 0 || height < 185 -> 2
                else -> 3
            }

            val views = RemoteViews(context.packageName, R.layout.widget_attendance_layout).apply {
                setInt(R.id.att_root, "setBackgroundResource", if (dark) R.drawable.widget_dark else R.drawable.widget_light)
                setImageViewResource(R.id.att_brand, if (dark) R.drawable.widget_brand_mark_dark else R.drawable.widget_brand_mark)
                setTextColor(R.id.att_heading, inkPrimary)
                applyPill(this, R.id.att_health_pill, model.healthLabel, model.healthTone, dark)

                setTextViewText(R.id.att_percent, model.percentText)
                setTextColor(R.id.att_percent, inkPrimary)
                setTextViewText(R.id.att_meta, model.metaText)
                setTextColor(R.id.att_meta, inkSecondary)
                setViewVisibility(R.id.att_meta, if (isNarrow) View.GONE else View.VISIBLE)

                // Toggle the exact semantic + theme rounded ProgressBar (100% RemoteViews-safe)
                val activeProgressId = when (model.healthTone) {
                    WidgetTone.DANGER -> if (dark) R.id.att_progress_danger_dark else R.id.att_progress_danger_light
                    WidgetTone.WARNING -> if (dark) R.id.att_progress_warning_dark else R.id.att_progress_warning_light
                    else -> if (dark) R.id.att_progress_safe_dark else R.id.att_progress_safe_light
                }
                val allProgressIds = listOf(
                    R.id.att_progress_safe_light,
                    R.id.att_progress_safe_dark,
                    R.id.att_progress_warning_light,
                    R.id.att_progress_warning_dark,
                    R.id.att_progress_danger_light,
                    R.id.att_progress_danger_dark,
                )
                for (pid in allProgressIds) {
                    setViewVisibility(pid, if (pid == activeProgressId) View.VISIBLE else View.GONE)
                }
                setProgressBar(activeProgressId, 100, model.progressPercent, false)

                if (model.emptyHint != null) {
                    setViewVisibility(R.id.att_empty_hint, View.VISIBLE)
                    setViewVisibility(R.id.att_subjects_box, View.GONE)
                    setInt(
                        R.id.att_empty_hint,
                        "setBackgroundResource",
                        if (dark) R.drawable.widget_surface_dark else R.drawable.widget_surface_light,
                    )
                    setTextViewText(R.id.att_empty_hint, model.emptyHint)
                    setTextColor(R.id.att_empty_hint, inkSecondary)
                } else {
                    setViewVisibility(R.id.att_empty_hint, View.GONE)
                    setViewVisibility(R.id.att_subjects_box, View.VISIBLE)

                    val rowSets = listOf(
                        AttendanceRowIds(R.id.att_row_1, R.id.att_row_1_dot, R.id.att_row_1_name, R.id.att_row_1_pct, R.id.att_row_1_margin),
                        AttendanceRowIds(R.id.att_row_2, R.id.att_row_2_dot, R.id.att_row_2_name, R.id.att_row_2_pct, R.id.att_row_2_margin),
                        AttendanceRowIds(R.id.att_row_3, R.id.att_row_3_dot, R.id.att_row_3_name, R.id.att_row_3_pct, R.id.att_row_3_margin),
                    )
                    val shown = model.rows.take(maxRows)
                    rowSets.forEachIndexed { idx, rowIds ->
                        val item = shown.getOrNull(idx)
                        if (item != null) {
                            setViewVisibility(rowIds.container, View.VISIBLE)
                            setInt(rowIds.dot, "setColorFilter", subjectAccent(item.color, dark))
                            setTextViewText(rowIds.name, item.name)
                            setTextColor(rowIds.name, inkPrimary)
                            setTextViewText(rowIds.pct, item.pctLabel)
                            setTextColor(rowIds.pct, inkMuted)
                            setViewVisibility(rowIds.pct, if (isNarrow) View.GONE else View.VISIBLE)
                            applyPill(this, rowIds.margin, item.marginLabel, item.marginTone, dark)
                        } else {
                            setViewVisibility(rowIds.container, View.GONE)
                        }
                    }
                }

                setOnClickPendingIntent(R.id.att_root, openAttendancePi)
            }
            manager.updateAppWidget(id, views)
        }
    }

    private fun launchIntent(context: Context, actionName: String, requestCode: Int): PendingIntent =
        PendingIntent.getActivity(
            context,
            requestCode,
            Intent(context, MainActivity::class.java).apply {
                action = actionName
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun applyPill(
        views: RemoteViews,
        viewId: Int,
        label: String,
        tone: WidgetTone,
        dark: Boolean,
    ) {
        views.setTextViewText(viewId, label)
        views.setInt(viewId, "setBackgroundResource", pillDrawable(tone, dark))
        views.setTextColor(viewId, toneTextColor(tone, dark))
    }

    private fun pillDrawable(tone: WidgetTone, dark: Boolean): Int = when (tone) {
        WidgetTone.COBALT -> if (dark) R.drawable.widget_pill_cobalt_dark else R.drawable.widget_pill_cobalt_light
        WidgetTone.SAFE -> if (dark) R.drawable.widget_pill_safe_dark else R.drawable.widget_pill_safe_light
        WidgetTone.WARNING -> if (dark) R.drawable.widget_pill_warning_dark else R.drawable.widget_pill_warning_light
        WidgetTone.DANGER -> if (dark) R.drawable.widget_pill_danger_dark else R.drawable.widget_pill_danger_light
        WidgetTone.FEST -> if (dark) R.drawable.widget_pill_fest_dark else R.drawable.widget_pill_fest_light
        WidgetTone.MUTED -> if (dark) R.drawable.widget_pill_muted_dark else R.drawable.widget_pill_muted_light
    }

    private fun toneTextColor(tone: WidgetTone, dark: Boolean): Int = when (tone) {
        WidgetTone.COBALT -> if (dark) 0xFFB2C4FF.toInt() else 0xFF2563EB.toInt()
        WidgetTone.SAFE -> if (dark) 0xFF83DAB2.toInt() else 0xFF15803D.toInt()
        WidgetTone.WARNING -> if (dark) 0xFFFFC871.toInt() else 0xFFA85B08.toInt()
        WidgetTone.DANGER -> if (dark) 0xFFFF9F9D.toInt() else 0xFFDC2626.toInt()
        WidgetTone.FEST -> if (dark) 0xFFC5B2FA.toInt() else 0xFF7C3AED.toInt()
        WidgetTone.MUTED -> if (dark) 0xFFC3C3C9.toInt() else 0xFF525D70.toInt()
    }

    private fun subjectAccent(color: SubjectColorId, dark: Boolean): Int = if (dark) {
        when (color) {
            SubjectColorId.COBALT -> 0xFF87CFFF.toInt()
            SubjectColorId.INDIGO -> 0xFFB8A6FF.toInt()
            SubjectColorId.AMBER -> 0xFFF4CE79.toInt()
            SubjectColorId.ORANGE -> 0xFFFFAC79.toInt()
            SubjectColorId.ROSE -> 0xFFF39EC4.toInt()
            SubjectColorId.EMERALD -> 0xFF82D9AC.toInt()
            SubjectColorId.TEAL -> 0xFF78DBD4.toInt()
            SubjectColorId.SLATE -> 0xFFBCC2CD.toInt()
        }
    } else {
        when (color) {
            SubjectColorId.COBALT -> 0xFF0284C7.toInt()
            SubjectColorId.INDIGO -> 0xFF7C3AED.toInt()
            SubjectColorId.AMBER -> 0xFFA85B08.toInt()
            SubjectColorId.ORANGE -> 0xFFC0470B.toInt()
            SubjectColorId.ROSE -> 0xFFDB2777.toInt()
            SubjectColorId.EMERALD -> 0xFF16A34A.toInt()
            SubjectColorId.TEAL -> 0xFF0D9488.toInt()
            SubjectColorId.SLATE -> 0xFF64748B.toInt()
        }
    }

    private data class TodayRowIds(
        val container: Int,
        val bar: Int,
        val time: Int,
        val title: Int,
        val slot: Int,
    )

    private data class TaskRowIds(
        val container: Int,
        val ring: Int,
        val title: Int,
        val meta: Int,
        val due: Int,
    )

    private data class AttendanceRowIds(
        val container: Int,
        val dot: Int,
        val name: Int,
        val pct: Int,
        val margin: Int,
    )
}
