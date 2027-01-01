package com.nitc.slotone.background

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.Build
import android.os.Bundle
import android.util.LruCache
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.nitc.slotone.MainActivity
import com.nitc.slotone.R
import com.nitc.slotone.data.CampusToolsRepository
import com.nitc.slotone.data.NitcAcademicCalendar
import com.nitc.slotone.data.NitcSlots
import com.nitc.slotone.data.WorkspaceRepository
import com.nitc.slotone.engine.CampusToolsEngine
import com.nitc.slotone.engine.TaskTimes
import com.nitc.slotone.engine.TimetableEngine
import com.nitc.slotone.model.AcademicDayKind
import com.nitc.slotone.model.AttendanceHealth
import com.nitc.slotone.model.AttendanceRecord
import com.nitc.slotone.model.AttendanceStatus
import com.nitc.slotone.model.MealTimeState
import com.nitc.slotone.model.PeriodId
import com.nitc.slotone.model.SessionState
import com.nitc.slotone.model.StudentTask
import com.nitc.slotone.model.SubjectAttendanceStats
import com.nitc.slotone.model.SubjectColorId
import com.nitc.slotone.model.TaskCategory
import com.nitc.slotone.model.TaskPriority
import com.nitc.slotone.model.WeekdayKey
import com.nitc.slotone.model.WorkspaceSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

class TodayWidget : SlotWidget() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_MARK_ATTENDANCE) {
            val instanceId = intent.getStringExtra(EXTRA_INSTANCE_ID)
            val subjectId = intent.getStringExtra(EXTRA_SUBJECT_ID)
            val date = intent.getStringExtra(EXTRA_DATE)
            val periodName = intent.getStringExtra(EXTRA_PERIOD)
            val slotCode = intent.getStringExtra(EXTRA_SLOT).orEmpty()
            val statusName = intent.getStringExtra(EXTRA_STATUS)
            val period = periodName?.let { runCatching { PeriodId.valueOf(it) }.getOrNull() }
            val status = statusName?.let { runCatching { AttendanceStatus.valueOf(it) }.getOrNull() }
            if (!instanceId.isNullOrBlank() && !subjectId.isNullOrBlank() && !date.isNullOrBlank() && period != null && status != null) {
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val repo = WorkspaceRepository(context)
                        val snap = repo.load()
                        val record = AttendanceRecord(
                            id = instanceId,
                            subjectId = subjectId,
                            date = date,
                            periodId = period,
                            slotCode = slotCode,
                            status = status,
                            updatedAt = Instant.now().toString(),
                        )
                        val exists = snap.attendance.any { it.id == record.id }
                        val nextAtt = if (exists) {
                            snap.attendance.map { if (it.id == record.id) record else it }
                        } else {
                            snap.attendance + record
                        }
                        repo.save(snap.copy(attendance = nextAtt))
                        attendanceMarks.emit(record)
                        DeviceUpdates.refresh(context)
                    } finally {
                        pending.finish()
                    }
                }
            }
            return
        }
        super.onReceive(context, intent)
    }

    companion object {
        internal val attendanceMarks = kotlinx.coroutines.flow.MutableSharedFlow<AttendanceRecord>()
        const val ACTION_MARK_ATTENDANCE = "com.nitc.slotone.WIDGET_MARK_ATTENDANCE"
        const val EXTRA_INSTANCE_ID = "instance_id"
        const val EXTRA_SUBJECT_ID = "subject_id"
        const val EXTRA_DATE = "date"
        const val EXTRA_PERIOD = "period"
        const val EXTRA_SLOT = "slot"
        const val EXTRA_STATUS = "status"
    }
}

class CampusToolsWidget : SlotWidget()

class AcademicCalendarWidget : SlotWidget()

class TasksWidget : SlotWidget() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_TOGGLE_TASK) {
            val taskId = intent.getStringExtra(EXTRA_TASK_ID)
            if (!taskId.isNullOrBlank()) {
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val repo = WorkspaceRepository(context)
                        val snap = repo.load()
                        var changed = false
                        val nowIso = Instant.now().toString()
                        val updated = snap.tasks.map { task ->
                            if (task.id == taskId && !task.completed) {
                                changed = true
                                task.copy(completed = true, completedAt = nowIso)
                            } else {
                                task
                            }
                        }
                        if (changed) {
                            repo.save(snap.copy(tasks = updated))
                            completions.emit(taskId to nowIso)
                        }
                        DeviceUpdates.refresh(context)
                    } finally {
                        pending.finish()
                    }
                }
            }
            return
        }
        super.onReceive(context, intent)
    }

    companion object {
        internal val completions = kotlinx.coroutines.flow.MutableSharedFlow<Pair<String, String>>()
        const val ACTION_TOGGLE_TASK = "com.nitc.slotone.WIDGET_TOGGLE_TASK"
        const val EXTRA_TASK_ID = "task_id"
    }
}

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

enum class WidgetTone { COBALT, SAFE, WARNING, DANGER, EXAM, FEST, MUTED }

data class TodayHeroItem(
    val instanceId: String = "",
    val subjectId: String = "",
    val dateIso: String = "",
    val periodId: PeriodId = PeriodId.P1,
    val title: String,
    val slotLabel: String,
    val statusLabel: String,
    val meta: String,
    val timeOnlyMeta: String,
    val isLive: Boolean,
    val isExtra: Boolean,
    val progressPercent: Int,
    val color: SubjectColorId,
    val attendanceStatus: AttendanceStatus? = null,
)

data class CampusWidgetModel(
    val badge: String,
    val statusLabel: String,
    val title: String,
    val meta: String,
    val rows: List<Pair<String, String>>,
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

data class CalendarStripDay(
    val dateIso: String,
    val dowLetter: String,
    val dayNumberText: String,
    val isToday: Boolean,
    val kind: AcademicDayKind,
    val isSwap: Boolean,
    val followsWeekday: WeekdayKey?,
    val classCount: Int,
    val hasTasks: Boolean,
)

data class CalendarUpcomingEvent(
    val title: String,
    val dateLabel: String,
    val countdownLabel: String,
    val tone: WidgetTone,
)

data class AcademicCalendarWidgetModel(
    val monthTitle: String,
    val dayPillLabel: String,
    val dayPillTone: WidgetTone,
    val weekDays: List<CalendarStripDay>,
    val bannerText: String,
    val bannerPill: String,
    val bannerTone: WidgetTone,
    val upcomingEvents: List<CalendarUpcomingEvent>,
    val completedInstructionalDays: Int,
    val totalInstructionalDays: Int,
    val semesterMeta: String,
)

data class TaskRowItem(
    val taskId: String,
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
    val nextMilestoneHint: String?,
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
    val rawPercentage: Float?,
    val target: Int,
    val conductedMeta: String,
    val fullMeta: String,
    val healthLabel: String,
    val healthTone: WidgetTone,
    val rows: List<AttendanceSubjectRow>,
    val emptyHint: String?,
)

object HomeWidgets {
    const val ACTION_OPEN_ATTENDANCE = "com.nitc.slotone.OPEN_ATTENDANCE"

    private val HEADER_DATE_FMT = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH)
    private val MONTH_YEAR_FMT = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)
    private val DUE_DATE_FMT = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH)
    private val SHORT_DATE_FMT = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)

    private val ringBitmapCache = LruCache<String, Bitmap>(16)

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
        val dateLabel = now.format(HEADER_DATE_FMT)

        val academicDay = NitcAcademicCalendar.resolveDay(
            dateStr = todayIso,
            customOverrides = state.calendarOverrides,
            respectAcademicCalendar = state.settings.respectAcademicCalendar,
        )

        val (pillLabel, pillTone) = formatAcademicPill(academicDay)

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
            // True elapsed progress with no artificial minimum floor
            val progress = if (isLive) {
                (((minute - startMin).toFloat() / (endMin - startMin).coerceAtLeast(1)) * 100f)
                    .roundToInt()
                    .coerceIn(0, 100)
            } else {
                0
            }
            val statusLabel = when {
                isLive -> "Now  ·  $slotLabel"
                else -> "Up next  ·  $slotLabel"
            }
            val timeSpan = "${session.periodId.startTime} – $endTime"
            val extraTag = when {
                session.spanPeriods > 1 -> "${session.spanPeriods}h Lab"
                session.subject.instructor.isNotBlank() -> session.subject.instructor
                else -> ""
            }
            val fullMeta = if (extraTag.isNotEmpty()) "$timeSpan · $extraTag" else timeSpan
            TodayHeroItem(
                instanceId = session.instanceId,
                subjectId = session.subject.id,
                dateIso = session.date,
                periodId = session.periodId,
                title = session.subject.name,
                slotLabel = slotLabel,
                statusLabel = statusLabel,
                meta = fullMeta,
                timeOnlyMeta = timeSpan,
                isLive = isLive,
                isExtra = isExtra,
                progressPercent = progress,
                color = session.subject.color,
                attendanceStatus = session.attendance?.status,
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

        // Smart after-hours / holiday tomorrow preview
        val tomorrowPreview = if (hero == null && state.subjects.isNotEmpty()) {
            buildTomorrowOrNextPreview(today, state)
        } else {
            null
        }

        val (emptyTitle, emptySubtitle, emptyTone) = when {
            state.subjects.isEmpty() -> Triple(
                "Add your first course",
                tomorrowPreview ?: "Set up your timetable",
                WidgetTone.COBALT,
            )
            !academicDay.hasRegularClasses && allActiveToday.isEmpty() -> Triple(
                academicDay.title.ifBlank { "No classes today" },
                tomorrowPreview ?: academicDay.subtitle.ifBlank { "No regular classes" },
                pillTone,
            )
            finishedCount > 0 -> Triple(
                "Finished · $finishedCount ${if (finishedCount == 1) "class" else "classes"}",
                tomorrowPreview ?: "No more classes today",
                WidgetTone.SAFE,
            )
            else -> Triple(
                "No classes today",
                tomorrowPreview ?: "Open your schedule",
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
                "$openTotal open in planner" to WidgetTone.MUTED
            else -> {
                val nextHighlight = NitcAcademicCalendar.findUpcomingHighlights(
                    todayIso,
                    state.calendarOverrides,
                    limit = 1,
                ).firstOrNull()
                if (nextHighlight != null && nextHighlight.date != todayIso) {
                    val days = ChronoUnit.DAYS.between(today, LocalDate.parse(nextHighlight.date))
                    val whenLabel = if (days == 1L) "tomorrow" else "in ${days}d"
                    "Next: ${nextHighlight.title} ($whenLabel)" to academicTone(nextHighlight.kind, nextHighlight.isTimetableSwap)
                } else {
                    "All clear today" to WidgetTone.SAFE
                }
            }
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

    fun buildCalendarModel(state: WorkspaceSnapshot, now: LocalDateTime = LocalDateTime.now()): AcademicCalendarWidgetModel {
        val today = now.toLocalDate()
        val todayIso = today.toString()
        val monthTitle = today.format(MONTH_YEAR_FMT)

        val todayInfo = NitcAcademicCalendar.resolveDay(
            dateStr = todayIso,
            customOverrides = state.calendarOverrides,
            respectAcademicCalendar = state.settings.respectAcademicCalendar,
        )
        val (pillLabel, pillTone) = formatAcademicPill(todayInfo)

        val monday = LocalDate.parse(TimetableEngine.getMondayOfWeek(todayIso))
        val tasksByDate = TaskTimes.tasksByDateMap(state.tasks)
        val dowLetters = listOf("M", "T", "W", "T", "F", "S", "S")

        val weekInfos = (0L..6L).map { offset ->
            val d = monday.plusDays(offset)
            val iso = d.toString()
            val info = NitcAcademicCalendar.resolveDay(
                dateStr = iso,
                customOverrides = state.calendarOverrides,
                respectAcademicCalendar = state.settings.respectAcademicCalendar,
            )
            val sessions = if (state.subjects.isNotEmpty()) {
                TimetableEngine.resolveSessionsForDate(
                    dateStr = iso,
                    subjects = state.subjects,
                    overrides = state.overrides,
                    attendanceRecords = emptyList(),
                    calendarOverrides = state.calendarOverrides,
                    respectAcademicCalendar = state.settings.respectAcademicCalendar,
                ).count { it.state != SessionState.CANCELED }
            } else {
                0
            }
            val openTasks = tasksByDate[iso]?.count { !it.completed } ?: 0
            d to Triple(info, sessions, openTasks)
        }

        val weekDays = weekInfos.mapIndexed { idx, (date, triple) ->
            val (info, sessions, openTasks) = triple
            val dayNum = date.dayOfMonth.toString()
            CalendarStripDay(
                dateIso = info.date,
                dowLetter = dowLetters[idx],
                dayNumberText = if (info.isTimetableSwap) "${dayNum}↪" else dayNum,
                isToday = info.date == todayIso,
                kind = info.kind,
                isSwap = info.isTimetableSwap,
                followsWeekday = info.followsWeekday,
                classCount = sessions,
                hasTasks = openTasks > 0,
            )
        }

        val completedDays = when {
            todayInfo.instructionalDayNumber != null -> todayInfo.instructionalDayNumber
            todayIso < NitcAcademicCalendar.FIRST_INSTRUCTIONAL_DATE -> 0
            todayIso > NitcAcademicCalendar.LAST_INSTRUCTIONAL_DATE -> NitcAcademicCalendar.TOTAL_INSTRUCTIONAL_DAYS
            else -> NitcAcademicCalendar.INSTRUCTIONAL_DAY_NUMBERS.keys.count { it <= todayIso }
        }

        val highlights = NitcAcademicCalendar.findUpcomingHighlights(
            fromDateStr = todayIso,
            customOverrides = state.calendarOverrides,
            limit = 4,
        )

        // Banner priority: Today swap -> Swap this week -> Today special event -> Next upcoming milestone
        val weekSwap = weekInfos.firstOrNull { it.second.first.isTimetableSwap && it.second.first.date >= todayIso }
        val (bannerText, bannerPill, bannerTone) = when {
            todayInfo.isTimetableSwap -> Triple(
                "↪ Today follows ${todayInfo.followsWeekday?.fullLabel ?: "Friday"}’s timetable",
                "Today",
                WidgetTone.COBALT,
            )
            weekSwap != null -> {
                val swapInfo = weekSwap.second.first
                val swapDate = weekSwap.first
                val days = ChronoUnit.DAYS.between(today, swapDate)
                Triple(
                    "↪ ${swapInfo.dayKey.fullLabel} (${swapDate.format(SHORT_DATE_FMT)}) follows ${swapInfo.followsWeekday?.fullLabel ?: "Friday"}’s TT",
                    if (days == 1L) "Tomorrow" else "In ${days}d",
                    WidgetTone.COBALT,
                )
            }
            !todayInfo.hasRegularClasses && todayInfo.kind != AcademicDayKind.WEEKEND && todayInfo.kind != AcademicDayKind.BREAK -> Triple(
                todayInfo.title + (if (todayInfo.subtitle.isNotBlank()) " · ${todayInfo.subtitle}" else ""),
                "Today",
                academicTone(todayInfo.kind, false),
            )
            highlights.isNotEmpty() -> {
                val first = highlights.first()
                val days = ChronoUnit.DAYS.between(today, LocalDate.parse(first.date))
                val label = when {
                    days <= 0L -> "Today"
                    days == 1L -> "Tomorrow"
                    else -> "In ${days}d"
                }
                val title = if (first.isTimetableSwap) {
                    "↪ ${first.dayKey.shortLabel} follows ${first.followsWeekday?.shortLabel ?: "Fri"} TT"
                } else {
                    first.title
                }
                Triple(
                    "$title · ${TimetableEngine.formatShortDate(first.date)}",
                    label,
                    academicTone(first.kind, first.isTimetableSwap),
                )
            }
            else -> Triple(
                "Winter Semester 2026–27 · NITC",
                "65 days",
                WidgetTone.MUTED,
            )
        }

        val upcomingEvents = highlights.take(3).map { info ->
            val days = ChronoUnit.DAYS.between(today, LocalDate.parse(info.date))
            val countdown = when {
                days <= 0L -> "Today"
                days == 1L -> "Tmrw"
                days < 14L -> "${days}d"
                else -> "${days / 7}w"
            }
            val cleanTitle = if (info.isTimetableSwap) {
                "↪ ${info.followsWeekday?.shortLabel ?: "Fri"} TT (${info.dayKey.shortLabel})"
            } else {
                info.title
            }
            CalendarUpcomingEvent(
                title = cleanTitle,
                dateLabel = TimetableEngine.formatShortDate(info.date),
                countdownLabel = countdown,
                tone = academicTone(info.kind, info.isTimetableSwap),
            )
        }

        val semesterMeta = when {
            completedDays == 0 -> "Classes begin Dec 29 · 65 days"
            completedDays >= NitcAcademicCalendar.TOTAL_INSTRUCTIONAL_DAYS -> "65 / 65 instructional days complete"
            else -> "Day $completedDays of ${NitcAcademicCalendar.TOTAL_INSTRUCTIONAL_DAYS} · Winter ’26–27"
        }

        return AcademicCalendarWidgetModel(
            monthTitle = monthTitle,
            dayPillLabel = pillLabel,
            dayPillTone = pillTone,
            weekDays = weekDays,
            bannerText = bannerText,
            bannerPill = bannerPill,
            bannerTone = bannerTone,
            upcomingEvents = upcomingEvents,
            completedInstructionalDays = completedDays,
            totalInstructionalDays = NitcAcademicCalendar.TOTAL_INSTRUCTIONAL_DAYS,
            semesterMeta = semesterMeta,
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
                taskId = task.id,
                title = task.title,
                meta = metaParts.joinToString(" · "),
                dueLabel = dueLabel,
                dueTone = dueTone,
                isOverdue = isOverdue,
                isHighPriority = isHigh,
                isDueToday = isDueToday,
            )
        }

        val nextMilestone = NitcAcademicCalendar.findUpcomingHighlights(
            today.toString(),
            state.calendarOverrides,
            limit = 1,
        ).firstOrNull()?.let { hl ->
            val days = ChronoUnit.DAYS.between(today, LocalDate.parse(hl.date))
            if (days in 0L..21L) {
                val whenStr = when (days) {
                    0L -> "today"
                    1L -> "tomorrow"
                    else -> TimetableEngine.formatShortDate(hl.date)
                }
                "Next: ${hl.title} ($whenStr)"
            } else {
                null
            }
        }

        return TasksWidgetModel(
            badgeText = badgeText,
            badgeTone = badgeTone,
            rows = rows,
            totalOpen = totalOpen,
            nextMilestoneHint = nextMilestone,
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
                "${overall.shortageCount} below target" to WidgetTone.DANGER
            pct < target -> "Shortage" to WidgetTone.DANGER
            pct < target + 5.0 -> "Borderline" to WidgetTone.WARNING
            else -> "On target" to WidgetTone.SAFE
        }

        // Never show a misleading 0% when no classes have been conducted
        val percentText = pct?.let { String.format(Locale.US, "%.0f%%", it) } ?: "—"
        val conductedMeta = when {
            overall.conducted == 0 -> "Target ${target}%"
            else -> "${overall.present}/${overall.conducted}"
        }
        val fullMeta = when {
            state.subjects.isEmpty() -> "No courses yet"
            overall.conducted == 0 -> "${state.subjects.size} courses · Target ${target}%"
            else -> "${overall.present}/${overall.conducted} · Target ${target}%"
        }

        val prioritized = overall.perSubject.sortedWith(
            compareBy<SubjectAttendanceStats>(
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
            state.subjects.isEmpty() -> "Add your first course"
            overall.conducted == 0 -> "Mark a class on Today"
            else -> null
        }

        return AttendanceWidgetModel(
            percentText = percentText,
            rawPercentage = pct?.toFloat(),
            target = target,
            conductedMeta = conductedMeta,
            fullMeta = fullMeta,
            healthLabel = healthLabel,
            healthTone = healthTone,
            rows = rows,
            emptyHint = emptyHint,
        )
    }

    fun update(context: Context, state: WorkspaceSnapshot) {
        val manager = AppWidgetManager.getInstance(context)
        val now = LocalDateTime.now()
        val today by lazy { buildTodayModel(state, now) }
        val tasks by lazy { buildTasksModel(state, now) }
        val calendar by lazy { buildCalendarModel(state, now) }
        val attendance by lazy { buildAttendanceModel(state) }

        fun render(provider: Class<out SlotWidget>, layout: Int, action: String,
                   bind: RemoteViews.(Int, Int) -> Unit) {
            for (id in manager.getAppWidgetIds(ComponentName(context, provider))) {
                val options = manager.getAppWidgetOptions(id)
                fun views(width: Int, height: Int) = RemoteViews(context.packageName, layout).apply {
                    setOnClickPendingIntent(R.id.widget_root, launchIntent(context, action, id))
                    setOnClickPendingIntent(R.id.widget_refresh, refreshIntent(context, id))
                    // Launchers may reapply a layout to existing views after a change of size or data.
                    removeAllViews(R.id.widget_rows)
                    visible(R.id.widget_footer, false)
                    val usable = (height / context.resources.configuration.fontScale.coerceAtLeast(1f)).toInt()
                    visible(R.id.widget_refresh, width >= 210 && usable >= 86)
                    visible(R.id.widget_header, usable >= 86)
                    bind(width, usable)
                }
                // Launchers report narrow/tall and wide/short bounds for the two orientations.
                val w = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 260)
                val h = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110)
                val portrait = views(w, options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, h))
                val landscape = views(options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, w), h)
                manager.updateAppWidget(id, RemoteViews(landscape, portrait))
            }
        }

        render(TodayWidget::class.java, R.layout.widget_today_layout, MainActivity.OPEN_TODAY) { w, h ->
            val model = today
            val hero = model.hero
            heading(context, model.dateLabel, model.academicPillLabel, model.academicPillTone, w)
            visible(R.id.widget_art, w >= 280)
            setInt(R.id.widget_scenery, "setImageAlpha", if (w >= 280 && h < 190) 255 else 112)
            setTextViewTextSize(R.id.widget_title, TypedValue.COMPLEX_UNIT_SP, if (w < 245 || h < 108) 16f else 21f)
            visible(R.id.widget_status, hero != null && h >= 114)
            val statusWithMark = when (hero?.attendanceStatus) {
                AttendanceStatus.PRESENT -> "${hero.statusLabel}  ·  ✓ Present"
                AttendanceStatus.ABSENT -> "${hero.statusLabel}  ·  ✕ Absent"
                else -> hero?.statusLabel
            }
            setTextViewText(R.id.widget_status, statusWithMark)
            setTextViewText(R.id.widget_title, hero?.title ?: model.emptyTitle)
            setTextViewText(R.id.widget_meta, when {
                hero == null -> model.emptySubtitle
                w >= 365 -> hero.meta
                else -> hero.timeOnlyMeta
            })
            visible(R.id.widget_meta, h >= 90 || h in 55..85)
            visible(R.id.widget_progress, hero?.isLive == true && h >= 124)
            setProgressBar(R.id.widget_progress, 100, hero?.progressPercent ?: 0, false)
            val showQuickAtt = hero != null && hero.attendanceStatus == null && h >= 142 && w >= 210
            visible(R.id.widget_att_bar, showQuickAtt)
            if (showQuickAtt) {
                setOnClickPendingIntent(
                    R.id.widget_mark_present,
                    markTodayAttendanceIntent(context, hero, AttendanceStatus.PRESENT, 501),
                )
                setOnClickPendingIntent(
                    R.id.widget_mark_absent,
                    markTodayAttendanceIntent(context, hero, AttendanceStatus.ABSENT, 502),
                )
            }
            val rowTopReserve = if (showQuickAtt) 186 else 154
            for (item in model.upcoming.take(((h - rowTopReserve) / 36).coerceAtLeast(0))) {
                row(context, item.title, item.slotLabel, time = item.startTime)
            }
            if (h >= rowTopReserve) {
                footer(context, model.footerText, if (model.footerTone == WidgetTone.COBALT) WidgetTone.MUTED else model.footerTone)
                setOnClickPendingIntent(R.id.widget_footer, launchIntent(context, MainActivity.OPEN_TASKS, 302))
            }
        }

        val campusIds = manager.getAppWidgetIds(ComponentName(context, CampusToolsWidget::class.java))
        if (campusIds.isNotEmpty()) {
            val campusModel = buildCampusModel(context)
            render(CampusToolsWidget::class.java, R.layout.widget_campus_layout, MainActivity.OPEN_TOOLS) { w, h ->
                heading(context, "Campus", campusModel.badge, WidgetTone.COBALT, w)
                setTextViewText(R.id.widget_status, campusModel.statusLabel)
                setTextViewText(R.id.widget_title, campusModel.title)
                setTextViewText(R.id.widget_meta, campusModel.meta)
                visible(R.id.widget_meta, h >= 92)
                for ((label, note) in campusModel.rows.take(((h - 140) / 36).coerceAtLeast(0))) {
                    row(context, label, note, WidgetTone.MUTED)
                }
            }
        }

        render(AcademicCalendarWidget::class.java, R.layout.widget_calendar_layout, MainActivity.OPEN_CALENDAR) { w, h ->
            val model = calendar
            heading(context, model.monthTitle, model.dayPillLabel, model.dayPillTone, w)
            removeAllViews(R.id.widget_week)
            val compact = w < 215 || h in 86..95 || h < 60
            for (day in model.weekDays) {
                val cell = RemoteViews(context.packageName, R.layout.widget_day)
                val number = day.dayNumberText + if (day.hasTasks && !compact) "•" else ""
                cell.setTextViewText(R.id.day_content, if (compact) number else "${day.dowLetter}\n$number")
                cell.setTextViewTextSize(R.id.day_content, TypedValue.COMPLEX_UNIT_SP,
                    if (w < 240) 11f else 14f)
                val tone = academicTone(day.kind, day.isSwap)
                cell.applyColor(context, R.id.day_content, when {
                    day.isToday -> R.color.widget_day_today_fg
                    day.kind == AcademicDayKind.INSTRUCTIONAL && !day.isSwap -> R.color.widget_ink_primary
                    else -> toneTextColor(tone)
                })
                if (day.isToday) cell.setInt(R.id.day_content, "setBackgroundResource", R.drawable.widget_day_today_light)
                cell.setContentDescription(R.id.day_content, "${day.dateIso}, ${day.kind.label}, ${day.classCount} classes" +
                    if (day.hasTasks) ", tasks due" else "")
                addView(R.id.widget_week, cell)
            }
            visible(R.id.widget_progress, h >= 156)
            setProgressBar(R.id.widget_progress, model.totalInstructionalDays, model.completedInstructionalDays, false)
            if (h >= 124) {
                val event = model.bannerText.substringAfter(" · ", model.bannerText)
                    .takeIf { model.bannerText.startsWith("Day ") } ?: model.bannerText
                footer(context, "${model.bannerPill}  ·  $event", model.bannerTone)
            }
            for (event in model.upcomingEvents.filterNot { model.bannerText.contains(it.title) }
                .take(((h - 156) / 36).coerceAtLeast(0))) {
                row(context, event.title, event.dateLabel, event.tone)
            }
        }

        render(TasksWidget::class.java, R.layout.widget_tasks_layout, MainActivity.OPEN_TASKS) { w, h ->
            val model = tasks
            heading(context, "Tasks", model.badgeText, model.badgeTone, w)
            setOnClickPendingIntent(R.id.widget_add, launchIntent(context, MainActivity.ADD_TASK, 301))
            visible(R.id.widget_empty, model.rows.isEmpty())
            visible(R.id.widget_meta, h >= 106 || h in 60..85)
            setInt(R.id.widget_scenery, "setImageAlpha", if (model.rows.isEmpty() && w >= 260) 255 else 42)
            val capacity = ((h - if (h >= 86) 50 else 18) / 36).coerceIn(1, 4)
            for ((index, item) in model.rows.take(capacity).withIndex()) {
                val due = if (w < 230) "" else item.dueLabel
                row(context, item.title, due, item.dueTone,
                    check = toggleTaskIntent(context, item.taskId, 400 + index))
            }
            val more = model.totalOpen - capacity
            if (more > 0 && h >= 74 + capacity * 36) footer(context, if (more == 1) "1 more task" else "$more more tasks", WidgetTone.MUTED)
            if (model.rows.isEmpty() && h >= 158) model.nextMilestoneHint?.let { footer(context, it, WidgetTone.MUTED) }
        }

        render(AttendanceWidget::class.java, R.layout.widget_attendance_layout, ACTION_OPEN_ATTENDANCE) { w, h ->
            val model = attendance
            heading(context, "Attendance", "Target ${model.target}%", WidgetTone.MUTED, w)
            setImageViewBitmap(R.id.widget_ring, getOrRenderAttendanceRingBitmap(
                context, model.rawPercentage, model.target, model.healthTone))
            setTextViewText(R.id.widget_percent, model.percentText)
            setTextViewTextSize(R.id.widget_percent, TypedValue.COMPLEX_UNIT_SP,
                if (h < 75 || h in 86..115) 12f else 17f)
            visible(R.id.widget_copy, w >= 215)
            setInt(R.id.widget_scenery, "setImageAlpha", if (h >= 172) 36 else 255)
            setInt(R.id.widget_focus, "setGravity", android.view.Gravity.CENTER)
            setTextViewText(R.id.widget_title, model.emptyHint ?: model.healthLabel)
            setTextViewTextSize(R.id.widget_title, TypedValue.COMPLEX_UNIT_SP,
                if (model.emptyHint != null || w < 270) 14f else 17f)
            applyColor(context, R.id.widget_title, toneTextColor(model.healthTone))
            visible(R.id.widget_meta, h >= 96 || h in 60..85)
            setTextViewText(R.id.widget_meta, if (w >= 260 && model.rawPercentage != null) "${model.conductedMeta} attended" else model.conductedMeta)
            for (item in model.rows.take(((h - 136) / 36).coerceAtLeast(0))) {
                row(context, item.name, if (w >= 260) "${item.pctLabel}  ·  ${item.marginLabel}" else item.pctLabel,
                    item.marginTone)
            }
        }
    }

    private fun RemoteViews.visible(id: Int, show: Boolean) =
        setViewVisibility(id, if (show) View.VISIBLE else View.GONE)

    private fun RemoteViews.heading(context: Context, label: String, detail: String, tone: WidgetTone, width: Int) {
        setTextViewText(R.id.widget_heading, label)
        visible(R.id.widget_badge, width >= 260)
        setTextViewText(R.id.widget_badge, detail)
        applyColor(context, R.id.widget_badge, toneTextColor(tone))
    }

    private fun RemoteViews.footer(context: Context, label: String, tone: WidgetTone) {
        visible(R.id.widget_footer, true)
        setTextViewText(R.id.widget_footer, label)
        applyColor(context, R.id.widget_footer, toneTextColor(tone))
    }

    private fun RemoteViews.row(
        context: Context,
        title: String,
        note: String,
        tone: WidgetTone = WidgetTone.MUTED,
        time: String? = null,
        check: PendingIntent? = null,
    ) {
        val row = RemoteViews(context.packageName, R.layout.widget_row)
        row.setTextViewText(R.id.row_title, title)
        row.setTextViewText(R.id.row_note, note)
        row.applyColor(context, R.id.row_note, toneTextColor(tone))
        if (time != null) {
            row.visible(R.id.row_time, true)
            row.setTextViewText(R.id.row_time, time)
        }
        if (check != null) {
            row.visible(R.id.row_check, true)
            row.applyColor(context, R.id.row_check, toneTextColor(tone), "setColorFilter")
            row.setContentDescription(R.id.row_check, "Complete $title")
            row.setOnClickPendingIntent(R.id.row_check, check)
        }
        addView(R.id.widget_rows, row)
    }

    private fun getOrRenderAttendanceRingBitmap(
        context: Context,
        percent: Float?,
        target: Int,
        tone: WidgetTone,
    ): Bitmap {
        val pctKey = percent?.roundToInt()?.coerceIn(0, 100) ?: -1
        val key = "ring_${pctKey}_${target}_${tone.name}_${context.getColor(R.color.widget_ring_track)}"
        synchronized(ringBitmapCache) {
            ringBitmapCache.get(key)?.takeIf { !it.isRecycled }?.let { return it }
            val bmp = renderAttendanceRingBitmap(context, percent, target, tone)
            ringBitmapCache.put(key, bmp)
            return bmp
        }
    }

    private fun renderAttendanceRingBitmap(
        context: Context,
        percent: Float?,
        target: Int,
        tone: WidgetTone,
    ): Bitmap {
        val size = 180
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val stroke = 15f
        val pad = stroke + 6f
        val bounds = RectF(pad, pad, size - pad, size - pad)

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = stroke
            color = context.getColor(R.color.widget_ring_track)
        }
        canvas.drawArc(bounds, 135f, 270f, false, trackPaint)

        if (percent != null) {
            val fraction = (percent / 100f).coerceIn(0f, 1f)
            if (fraction > 0f) {
                val activePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeCap = Paint.Cap.ROUND
                    strokeWidth = stroke
                    color = context.getColor(toneTextColor(tone))
                }
                canvas.drawArc(bounds, 135f, 270f * fraction, false, activePaint)
            }
        }

        // Target threshold notch extending slightly across the track
        val cx = size / 2f
        val cy = size / 2f
        val radius = (size / 2f) - pad
        val targetAngleRad = Math.toRadians(135.0 + 270.0 * (target.coerceIn(1, 100) / 100.0))
        val innerR = radius - stroke * 0.65f
        val outerR = radius + stroke * 0.65f
        val notchPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 4.2f
            color = context.getColor(R.color.widget_ink_primary)
        }
        canvas.drawLine(
            (cx + innerR * cos(targetAngleRad)).toFloat(),
            (cy + innerR * sin(targetAngleRad)).toFloat(),
            (cx + outerR * cos(targetAngleRad)).toFloat(),
            (cy + outerR * sin(targetAngleRad)).toFloat(),
            notchPaint,
        )
        return bmp
    }

    private fun formatAcademicPill(
        academicDay: com.nitc.slotone.model.AcademicDayInfo,
    ): Pair<String, WidgetTone> = when {
        academicDay.isTimetableSwap && academicDay.instructionalDayNumber != null ->
            "Day ${academicDay.instructionalDayNumber}/${NitcAcademicCalendar.TOTAL_INSTRUCTIONAL_DAYS} · ↪ ${academicDay.followsWeekday?.shortLabel ?: "Fri"} TT" to WidgetTone.COBALT
        academicDay.isTimetableSwap ->
            "↪ ${academicDay.followsWeekday?.shortLabel ?: "Fri"} TT" to WidgetTone.COBALT
        academicDay.instructionalDayNumber != null ->
            "Day ${academicDay.instructionalDayNumber}/${NitcAcademicCalendar.TOTAL_INSTRUCTIONAL_DAYS}" to WidgetTone.COBALT
        academicDay.kind == AcademicDayKind.HOLIDAY -> "Holiday" to WidgetTone.DANGER
        academicDay.kind == AcademicDayKind.MID_SEM -> "Mid Sem" to WidgetTone.EXAM
        academicDay.kind == AcademicDayKind.END_SEM -> "End Sem" to WidgetTone.EXAM
        academicDay.kind == AcademicDayKind.FEST -> "Ragam '27" to WidgetTone.FEST
        academicDay.kind == AcademicDayKind.BUFFER -> "Buffer Day" to WidgetTone.SAFE
        academicDay.kind == AcademicDayKind.ENROLLMENT -> "Enrollment" to WidgetTone.WARNING
        academicDay.kind == AcademicDayKind.WEEKEND -> "Weekend" to WidgetTone.MUTED
        else -> "Slot 1" to WidgetTone.MUTED
    }

    private fun buildTomorrowOrNextPreview(today: LocalDate, state: WorkspaceSnapshot): String? {
        val tomorrow = today.plusDays(1)
        val tmrIso = tomorrow.toString()
        val tmrAcademic = NitcAcademicCalendar.resolveDay(
            dateStr = tmrIso,
            customOverrides = state.calendarOverrides,
            respectAcademicCalendar = state.settings.respectAcademicCalendar,
        )
        val tmrSessions = TimetableEngine.resolveSessionsForDate(
            dateStr = tmrIso,
            subjects = state.subjects,
            overrides = state.overrides,
            attendanceRecords = emptyList(),
            calendarOverrides = state.calendarOverrides,
            respectAcademicCalendar = state.settings.respectAcademicCalendar,
        ).filter { it.state != SessionState.CANCELED }

        if (tmrSessions.isNotEmpty()) {
            val first = tmrSessions.first()
            val swapTag = if (tmrAcademic.isTimetableSwap) {
                " (↪ ${tmrAcademic.followsWeekday?.shortLabel ?: "Fri"} TT)"
            } else {
                ""
            }
            return "Tomorrow$swapTag · ${first.periodId.startTime} ${first.subject.name}"
        }

        // Tomorrow has no classes: disclose tomorrow's academic status + scan ahead up to 14 days for next class
        val tmrStatus = when {
            tmrAcademic.kind == AcademicDayKind.WEEKEND -> "Tomorrow: ${tmrAcademic.dayKey.fullLabel}"
            tmrAcademic.title.isNotBlank() -> "Tomorrow: ${tmrAcademic.title}"
            else -> "Tomorrow: Free day"
        }
        for (offset in 2L..14L) {
            val future = today.plusDays(offset)
            val futureSessions = TimetableEngine.resolveSessionsForDate(
                dateStr = future.toString(),
                subjects = state.subjects,
                overrides = state.overrides,
                attendanceRecords = emptyList(),
                calendarOverrides = state.calendarOverrides,
                respectAcademicCalendar = state.settings.respectAcademicCalendar,
            ).filter { it.state != SessionState.CANCELED }
            if (futureSessions.isNotEmpty()) {
                val first = futureSessions.first()
                val dayShort = NitcAcademicCalendar.dayKeyFromLocalDate(future).shortLabel
                return "$tmrStatus · Next $dayShort ${first.periodId.startTime}"
            }
        }
        return tmrStatus
    }

    private fun academicTone(kind: AcademicDayKind, isSwap: Boolean): WidgetTone = when {
        isSwap -> WidgetTone.COBALT
        kind == AcademicDayKind.HOLIDAY -> WidgetTone.DANGER
        kind == AcademicDayKind.MID_SEM || kind == AcademicDayKind.END_SEM -> WidgetTone.EXAM
        kind == AcademicDayKind.FEST || kind == AcademicDayKind.RESULTS -> WidgetTone.FEST
        kind == AcademicDayKind.BUFFER -> WidgetTone.SAFE
        kind == AcademicDayKind.ENROLLMENT -> WidgetTone.WARNING
        kind == AcademicDayKind.MILESTONE || kind == AcademicDayKind.INSTRUCTIONAL -> WidgetTone.COBALT
        else -> WidgetTone.MUTED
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

    private fun refreshIntent(context: Context, requestCode: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            requestCode,
            Intent(context, RefreshReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun toggleTaskIntent(context: Context, taskId: String, requestCode: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            requestCode,
            Intent(context, TasksWidget::class.java).apply {
                action = TasksWidget.ACTION_TOGGLE_TASK
                data = android.net.Uri.fromParts("slotone-task", taskId, null)
                putExtra(TasksWidget.EXTRA_TASK_ID, taskId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun markTodayAttendanceIntent(
        context: Context,
        hero: TodayHeroItem,
        status: AttendanceStatus,
        requestCode: Int,
    ): PendingIntent = PendingIntent.getBroadcast(
        context,
        requestCode,
        Intent(context, TodayWidget::class.java).apply {
            action = TodayWidget.ACTION_MARK_ATTENDANCE
            data = android.net.Uri.fromParts("slotone-att", "${hero.instanceId}_${status.name}", null)
            putExtra(TodayWidget.EXTRA_INSTANCE_ID, hero.instanceId)
            putExtra(TodayWidget.EXTRA_SUBJECT_ID, hero.subjectId)
            putExtra(TodayWidget.EXTRA_DATE, hero.dateIso)
            putExtra(TodayWidget.EXTRA_PERIOD, hero.periodId.name)
            putExtra(TodayWidget.EXTRA_SLOT, hero.slotLabel)
            putExtra(TodayWidget.EXTRA_STATUS, status.name)
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun buildCampusModel(context: Context): CampusWidgetModel {
        val repo = CampusToolsRepository(context)
        val prefs = repo.loadPreferences()
        val istNow = LocalDateTime.now()
            .atZone(java.time.ZoneId.systemDefault())
            .withZoneSameInstant(java.time.ZoneId.of("Asia/Kolkata"))
        val today = istNow.toLocalDate()
        val nowMinutes = istNow.hour * 60 + istNow.minute

        val busDataset = runCatching {
            kotlinx.coroutines.runBlocking { repo.loadBundledBusDataset() }
        }.getOrNull()
        val messDataset = runCatching {
            kotlinx.coroutines.runBlocking { repo.loadBundledMessDataset() }
        }.getOrNull()
        val timer = repo.loadLaundryTimer()
        val remainingTimerMins = timer?.let {
            ((it.endEpochMillis - System.currentTimeMillis()) / 60_000L).toInt()
        }

        val nextBus = if (busDataset != null && !CampusToolsEngine.isWeekend(today)) {
            CampusToolsEngine.resolveBusTrips(busDataset, prefs.busStop, nowMinutes).first.firstOrNull()
        } else null

        val activeMeal = messDataset?.let { ds ->
            val meals = CampusToolsEngine.resolveMealsForDate(ds, today, today, nowMinutes, messCode = prefs.messCode)
            meals.firstOrNull { it.state == MealTimeState.NOW || it.state == MealTimeState.NEXT }
                ?: meals.lastOrNull()
        }
        val mealSummary = activeMeal?.let { m ->
            "${m.meal.meal} · ${m.meal.items.take(2).joinToString(", ")}"
        } ?: "Open Tools for mess menu"

        val rows = mutableListOf<Pair<String, String>>()
        val statusLabel: String
        val title: String
        val meta: String

        when {
            remainingTimerMins != null && remainingTimerMins > 0 -> {
                statusLabel = "Laundry timer active"
                title = "${timer.label} · ${remainingTimerMins}m left"
                meta = mealSummary
                nextBus?.let {
                    rows += ("Bus ${it.depart12h} → ${it.trip.destination}" to CampusToolsEngine.formatCountdown(it.minutesFromNow))
                }
            }
            nextBus != null -> {
                statusLabel = "Next bus · ${CampusToolsEngine.formatCountdown(nextBus.minutesFromNow)}"
                title = "${nextBus.depart12h} → ${nextBus.trip.destination}"
                meta = mealSummary
                rows += ("${activeMeal?.meal?.meal ?: "Mess"} (${prefs.messCode})" to (activeMeal?.meal?.timeWindow ?: ""))
            }
            else -> {
                statusLabel = "Mess ${prefs.messCode}"
                title = activeMeal?.meal?.meal ?: "Campus Tools"
                meta = activeMeal?.meal?.items?.take(3)?.joinToString(" · ") ?: "Bus, Mess, Laundry & Essentials"
                rows += ("Bus (${CampusToolsEngine.shortStopLabel(prefs.busStop)})" to "Weekday service")
            }
        }

        val badge = "${CampusToolsEngine.shortStopLabel(prefs.busStop)} · ${prefs.messCode}"
        return CampusWidgetModel(
            badge = badge,
            statusLabel = statusLabel,
            title = title,
            meta = meta,
            rows = rows,
        )
    }

    // Let the launcher resolve the color again when Android switches night mode.
    private fun RemoteViews.applyColor(context: Context, id: Int, resource: Int, method: String = "setTextColor") {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setColor(id, method, resource)
        else setInt(id, method, context.getColor(resource))
    }

    private fun toneTextColor(tone: WidgetTone): Int = when (tone) {
        WidgetTone.COBALT -> R.color.widget_link
        WidgetTone.SAFE -> R.color.widget_safe
        WidgetTone.WARNING -> R.color.widget_warning
        WidgetTone.DANGER -> R.color.widget_danger
        WidgetTone.EXAM -> R.color.widget_exam
        WidgetTone.FEST -> R.color.widget_fest
        WidgetTone.MUTED -> R.color.widget_note
    }
}
