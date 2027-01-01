@file:OptIn(ExperimentalLayoutApi::class)

package com.nitc.slotone.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle as ComposeTextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nitc.slotone.MainActivity
import com.nitc.slotone.data.NitcAcademicCalendar
import com.nitc.slotone.data.NitcSlots
import com.nitc.slotone.engine.TaskTimes
import com.nitc.slotone.engine.TimetableEngine
import com.nitc.slotone.model.AcademicCalendarOverride
import com.nitc.slotone.model.AcademicDayInfo
import com.nitc.slotone.model.AcademicDayKind
import com.nitc.slotone.model.AcademicMilestone
import com.nitc.slotone.model.AttendanceRecord
import com.nitc.slotone.model.AttendanceStatus
import com.nitc.slotone.model.CalendarGridCell
import com.nitc.slotone.model.ExamKind
import com.nitc.slotone.model.ExamScheduleEntry
import com.nitc.slotone.model.ExamSessionSlot
import com.nitc.slotone.model.ResolvedClassSession
import com.nitc.slotone.model.ResolvedExamItem
import com.nitc.slotone.model.ScheduleOverride
import com.nitc.slotone.model.SessionState
import com.nitc.slotone.model.StudentTask
import com.nitc.slotone.model.Subject
import com.nitc.slotone.model.TaskCategory
import com.nitc.slotone.model.TaskPriority
import com.nitc.slotone.ui.components.SectionTabs
import com.nitc.slotone.ui.components.SlotOneMotion
import com.nitc.slotone.ui.components.TactileCheckbox
import com.nitc.slotone.ui.components.bounceClick
import com.nitc.slotone.ui.components.currentMinute
import com.nitc.slotone.ui.sheets.ExamScheduleSheet
import com.nitc.slotone.ui.sheets.TaskEditorSheet
import com.nitc.slotone.ui.sheets.formatDueTimeDisplay
import com.nitc.slotone.ui.sheets.formatTaskDueMeta
import com.nitc.slotone.ui.theme.DmSans
import com.nitc.slotone.ui.theme.SlotOneColors
import com.nitc.slotone.ui.theme.palette
import com.nitc.slotone.ui.theme.tone
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlinx.coroutines.launch

private enum class PlannerTaskFilter(val label: String) {
    ALL("All"),
    OVERDUE("Overdue"),
    UPCOMING("Upcoming"),
    ANYTIME("Anytime"),
    DONE("Done"),
}

private data class MilestoneStatus(
    val milestone: AcademicMilestone,
    val badgeText: String,
    val isPast: Boolean,
    val isActiveNow: Boolean,
    val isSwap: Boolean,
)

private val WEEKDAY_HEADERS = listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN")
private val PAGE_MARGIN = 20.dp

@Composable
fun CalendarScreen(
    plannerAction: String?,
    onPlannerActionHandled: () -> Unit,
    subjects: List<Subject>,
    overrides: List<ScheduleOverride>,
    attendance: List<AttendanceRecord>,
    calendarOverrides: List<AcademicCalendarOverride>,
    tasks: List<StudentTask>,
    examSchedule: List<ExamScheduleEntry> = emptyList(),
    respectAcademicCalendar: Boolean,
    onJumpToDate: (String) -> Unit,
    onEditCalendarDay: (String) -> Unit,
    onSelectSession: (ResolvedClassSession) -> Unit,
    onSaveExam: (id: String?, slotCode: String, kind: ExamKind, date: String, session: ExamSessionSlot, venue: String) -> Unit = { _, _, _, _, _, _ -> },
    onDeleteExam: (String) -> Unit = {},
    onQuickAddTask: (title: String, dueDate: String?) -> Unit,
    onSaveTask: (
        id: String?,
        title: String,
        notes: String,
        dueDate: String?,
        dueTime: String?,
        reminderMinutesBefore: Int?,
        subjectId: String?,
        category: TaskCategory,
        priority: TaskPriority,
    ) -> Unit,
    onToggleTask: (String) -> Unit,
    onRescheduleTask: (String, String?) -> Unit,
    onDeleteTask: (String) -> Unit,
    onClearCompleted: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val clock = currentMinute()
    val todayDate = remember(clock.toLocalDate()) { clock.toLocalDate() }
    val todayIso = remember(todayDate) { todayDate.toString() }
    val tomorrowIso = remember(todayDate) { todayDate.plusDays(1).toString() }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    val initialMonthIdx = remember(todayIso) {
        NitcAcademicCalendar.monthIndexForDate(todayIso) ?: 0
    }
    val monthPagerState = rememberPagerState(
        initialPage = initialMonthIdx,
        pageCount = { NitcAcademicCalendar.CALENDAR_MONTHS.size },
    )

    var selectedDateIso by remember {
        mutableStateOf(
            if (NitcAcademicCalendar.monthIndexForDate(todayIso) != null) {
                todayIso
            } else {
                NitcAcademicCalendar.FIRST_INSTRUCTIONAL_DATE
            },
        )
    }
    var lastSettledPage by remember { mutableIntStateOf(initialMonthIdx) }

    LaunchedEffect(monthPagerState.settledPage) {
        val settled = monthPagerState.settledPage
        if (settled != lastSettledPage) {
            lastSettledPage = settled
            val month = NitcAcademicCalendar.CALENDAR_MONTHS[settled]
            val selected = runCatching { LocalDate.parse(selectedDateIso) }.getOrNull()
            if (selected == null || YearMonth.from(selected) != month) {
                selectedDateIso = if (YearMonth.from(todayDate) == month) {
                    todayIso
                } else {
                    val targetDay = (selected?.dayOfMonth ?: 1).coerceAtMost(month.lengthOfMonth())
                    month.atDay(targetDay).toString()
                }
            }
        }
    }

    var plannerModeIndex by remember { mutableIntStateOf(0) } // 0 = Calendar, 1 = Tasks, 2 = Key dates
    var quickTitle by remember { mutableStateOf("") }
    var bindQuickAddToDate by remember { mutableStateOf(true) }
    var taskFilter by remember { mutableStateOf(PlannerTaskFilter.ALL) }
    var completedExpanded by remember { mutableStateOf(false) }
    var showAllMilestones by remember { mutableStateOf(false) }
    var examSheetOpen by remember { mutableStateOf(false) }
    var showMonths by remember { mutableStateOf(false) }

    var editorOpen by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<StudentTask?>(null) }
    var editorDefaultDueDate by remember { mutableStateOf<String?>(null) }
    var editorInitialTitle by remember { mutableStateOf("") }
    var editorOpenedFromQuickAdd by remember { mutableStateOf(false) }

    val monthIdx = monthPagerState.currentPage
    val currentMonth = NitcAcademicCalendar.CALENDAR_MONTHS[monthIdx]

    val subjectById = remember(subjects) { subjects.associateBy { it.id } }
    val taskBuckets = remember(tasks, clock) { TaskTimes.bucketTasks(tasks, clock) }
    val tasksByDate = remember(tasks) { TaskTimes.tasksByDateMap(tasks) }
    val openCount = taskBuckets.overdue.size +
        taskBuckets.today.size +
        taskBuckets.upcoming.size +
        taskBuckets.anytime.size

    val resolvedExams = remember(examSchedule, subjects) {
        TimetableEngine.resolveExamsForSubjects(examSchedule, subjects)
    }
    val selectedDateExams = remember(resolvedExams, selectedDateIso) {
        resolvedExams.filter { it.entry.date == selectedDateIso }
    }

    val semesterCurrentDay = remember(todayIso) {
        NitcAcademicCalendar.INSTRUCTIONAL_DAY_NUMBERS[todayIso]
            ?: NitcAcademicCalendar.INSTRUCTIONAL_DAY_NUMBERS.entries
                .count { (iso, _) -> iso <= todayIso }
                .coerceIn(0, NitcAcademicCalendar.TOTAL_INSTRUCTIONAL_DAYS)
    }

    val milestoneStatuses = remember(todayDate) {
        NitcAcademicCalendar.OFFICIAL_MILESTONES.map { m ->
            val start = LocalDate.parse(m.startDate)
            val end = m.endDate?.let { LocalDate.parse(it) } ?: start
            val daysUntilStart = ChronoUnit.DAYS.between(todayDate, start).toInt()
            val isPast = todayDate.isAfter(end)
            val isActiveNow = !todayDate.isBefore(start) && !todayDate.isAfter(end)
            val badge = when {
                isActiveNow && start == end -> "Today"
                isActiveNow -> "Now"
                isPast -> "Done"
                daysUntilStart == 1 -> "Tomorrow"
                else -> "In ${daysUntilStart}d"
            }
            MilestoneStatus(
                milestone = m,
                badgeText = badge,
                isPast = isPast,
                isActiveNow = isActiveNow,
                isSwap = m.title.contains("Friday's"),
            )
        }
    }

    val selectedDayInfo = remember(selectedDateIso, calendarOverrides, respectAcademicCalendar) {
        NitcAcademicCalendar.resolveDay(selectedDateIso, calendarOverrides, respectAcademicCalendar)
    }
    val selectedDaySessions = remember(
        selectedDateIso,
        subjects,
        overrides,
        attendance,
        calendarOverrides,
        respectAcademicCalendar,
    ) {
        TimetableEngine.resolveSessionsForDate(
            dateStr = selectedDateIso,
            subjects = subjects,
            overrides = overrides,
            attendanceRecords = attendance,
            calendarOverrides = calendarOverrides,
            respectAcademicCalendar = respectAcademicCalendar,
        )
    }
    val activeSelectedSessions = remember(selectedDaySessions) {
        selectedDaySessions.filter { it.state != SessionState.CANCELED }
    }
    val selectedDateTasks = remember(selectedDateIso, tasksByDate) {
        tasksByDate[selectedDateIso].orEmpty()
    }

    val selectDateAndNavigate: (String, Boolean) -> Unit = { targetIso, switchToCalendar ->
        selectedDateIso = targetIso
        NitcAcademicCalendar.monthIndexForDate(targetIso)?.let { targetPage ->
            if (targetPage != monthPagerState.currentPage) {
                scope.launch { monthPagerState.animateScrollToPage(targetPage) }
            }
        }
        if (switchToCalendar) {
            plannerModeIndex = 0
        }
    }

    val openTaskEditorNew: (String?, String, Boolean) -> Unit = { dueIso, seedTitle, fromQuickAdd ->
        editingTask = null
        editorDefaultDueDate = dueIso
        editorInitialTitle = seedTitle
        editorOpenedFromQuickAdd = fromQuickAdd
        editorOpen = true
    }

    val openTaskEditorExisting: (StudentTask) -> Unit = { task ->
        editingTask = task
        editorDefaultDueDate = task.dueDate
        editorInitialTitle = ""
        editorOpenedFromQuickAdd = false
        editorOpen = true
    }

    LaunchedEffect(plannerAction) {
        if (plannerAction != null) {
            plannerModeIndex = if (plannerAction == MainActivity.OPEN_CALENDAR) 0 else 1
            if (plannerAction == MainActivity.ADD_TASK) openTaskEditorNew(todayIso, "", false)
            onPlannerActionHandled()
        }
    }

    val quickBoundDate = if (bindQuickAddToDate) selectedDateIso else null
    val submitQuickAdd: () -> Unit = {
        val clean = quickTitle.trim()
        if (clean.isNotEmpty()) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onQuickAddTask(clean, quickBoundDate)
            quickTitle = ""
        }
    }

    val awayFromToday = selectedDateIso != todayIso || monthIdx != initialMonthIdx

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 6.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "planner_tabs") {
            SectionTabs(
                items = listOf(
                    "Calendar",
                    if (openCount > 0) "Tasks ($openCount)" else "Tasks",
                    "Key dates",
                ),
                selectedIndex = plannerModeIndex,
                onSelect = { plannerModeIndex = it },
                modifier = Modifier.padding(horizontal = PAGE_MARGIN),
            )
        }

        when (plannerModeIndex) {
            0 -> {
                item(key = "month_masthead") {
                    MonthMasthead(
                        currentMonth = currentMonth,
                        monthIdx = monthIdx,
                        showMonths = showMonths,
                        onToggleMonths = { showMonths = it },
                        onSelectMonth = { index ->
                            showMonths = false
                            scope.launch { monthPagerState.scrollToPage(index) }
                        },
                        examCount = examSchedule.size,
                        showTodayAction = awayFromToday && NitcAcademicCalendar.monthIndexForDate(todayIso) != null,
                        onOpenExams = { examSheetOpen = true },
                        onJumpToday = { selectDateAndNavigate(todayIso, false) },
                        onAddTask = { openTaskEditorNew(selectedDateIso, "", false) },
                        modifier = Modifier.padding(horizontal = PAGE_MARGIN),
                    )
                }

                item(key = "month_grid_pager") {
                    HorizontalPager(
                        state = monthPagerState,
                        contentPadding = PaddingValues(horizontal = PAGE_MARGIN),
                        pageSpacing = 24.dp,
                        beyondViewportPageCount = 0,
                        modifier = Modifier.fillMaxWidth(),
                    ) { page ->
                        val ym = NitcAcademicCalendar.CALENDAR_MONTHS[page]
                        val cells = remember(
                            ym,
                            tasks,
                            subjects,
                            overrides,
                            calendarOverrides,
                            respectAcademicCalendar,
                            todayDate,
                        ) {
                            TimetableEngine.buildMonthGridCells(
                                yearMonth = ym,
                                tasks = tasks,
                                subjects = subjects,
                                overrides = overrides,
                                calendarOverrides = calendarOverrides,
                                respectAcademicCalendar = respectAcademicCalendar,
                                today = todayDate,
                            )
                        }

                        OpenMonthGrid(
                            cells = cells,
                            selectedDateIso = selectedDateIso,
                            todayIso = todayIso,
                            onSelectDate = { iso ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectDateAndNavigate(iso, false)
                            },
                        )
                    }
                }

                item(key = "selected_day_agenda") {
                    SelectedDayAgenda(
                        info = selectedDayInfo,
                        isToday = selectedDateIso == todayIso,
                        sessions = activeSelectedSessions,
                        exams = selectedDateExams,
                        tasks = selectedDateTasks,
                        clock = clock,
                        todayDate = todayDate,
                        tomorrowIso = tomorrowIso,
                        subjectById = subjectById,
                        onEditDay = { onEditCalendarDay(selectedDayInfo.date) },
                        onJumpToDate = { onJumpToDate(selectedDayInfo.date) },
                        onSelectSession = onSelectSession,
                        onOpenExams = { examSheetOpen = true },
                        onAddDeadline = { openTaskEditorNew(selectedDateIso, "", false) },
                        onToggleTask = onToggleTask,
                        onEditTask = openTaskEditorExisting,
                        onRescheduleTask = onRescheduleTask,
                        modifier = Modifier.padding(horizontal = PAGE_MARGIN),
                    )
                }
            }

            1 -> {
                if (tasks.isNotEmpty()) {
                    item(key = "task_progress") {
                        TaskProgress(
                            done = taskBuckets.completed.size,
                            total = tasks.size,
                            showingDone = taskFilter == PlannerTaskFilter.DONE,
                        ) {
                            taskFilter = if (taskFilter == PlannerTaskFilter.DONE) {
                                PlannerTaskFilter.ALL
                            } else {
                                PlannerTaskFilter.DONE
                            }
                        }
                    }
                }

                item(key = "tasks_quick_add") {
                    val boundLabel = when {
                        !bindQuickAddToDate -> "Anytime"
                        selectedDateIso == todayIso -> "Today"
                        selectedDateIso == tomorrowIso -> "Tomorrow"
                        else -> TimetableEngine.formatShortDate(selectedDateIso)
                    }
                    PaperQuickAddRow(
                        title = quickTitle,
                        boundLabel = boundLabel,
                        isBoundToDate = bindQuickAddToDate,
                        onTitleChange = { quickTitle = it.take(120) },
                        onToggleDateBinding = { bindQuickAddToDate = !bindQuickAddToDate },
                        onOpenOptions = { openTaskEditorNew(quickBoundDate, quickTitle.trim(), true) },
                        onSubmit = submitQuickAdd,
                        modifier = Modifier.padding(horizontal = PAGE_MARGIN),
                    )
                }

                if (tasks.isNotEmpty() || taskFilter != PlannerTaskFilter.ALL) {
                    item(key = "tasks_filter_strip") {
                        TaskFilterStrip(
                            selected = taskFilter,
                            overdueCount = taskBuckets.overdue.size,
                            onSelect = { taskFilter = it },
                            modifier = Modifier.padding(horizontal = PAGE_MARGIN),
                        )
                    }
                }

                val showOverdue = (taskFilter == PlannerTaskFilter.ALL || taskFilter == PlannerTaskFilter.OVERDUE) &&
                    taskBuckets.overdue.isNotEmpty()
                val showToday = (taskFilter == PlannerTaskFilter.ALL || taskFilter == PlannerTaskFilter.UPCOMING) &&
                    taskBuckets.today.isNotEmpty()
                val showUpcoming = (taskFilter == PlannerTaskFilter.ALL || taskFilter == PlannerTaskFilter.UPCOMING) &&
                    taskBuckets.upcoming.isNotEmpty()
                val showAnytime = (taskFilter == PlannerTaskFilter.ALL || taskFilter == PlannerTaskFilter.ANYTIME) &&
                    taskBuckets.anytime.isNotEmpty()
                val showDoneOnly = taskFilter == PlannerTaskFilter.DONE

                if (showOverdue) {
                    item(key = "tasks_overdue") {
                        PaperTaskGroup(
                            title = "Overdue",
                            count = taskBuckets.overdue.size,
                            accentColor = SlotOneColors.Danger,
                            ruleColor = SlotOneColors.DangerBorder,
                            tasks = taskBuckets.overdue,
                            clock = clock,
                            todayDate = todayDate,
                            tomorrowIso = tomorrowIso,
                            subjectById = subjectById,
                            omitOverduePrefix = true,
                            onToggle = onToggleTask,
                            onEdit = openTaskEditorExisting,
                            onReschedule = onRescheduleTask,
                            onTapDate = { iso -> selectDateAndNavigate(iso, true) },
                            modifier = Modifier.padding(horizontal = PAGE_MARGIN),
                        )
                    }
                }

                if (showToday) {
                    item(key = "tasks_today") {
                        PaperTaskGroup(
                            title = "Today",
                            count = taskBuckets.today.size,
                            accentColor = SlotOneColors.Accent,
                            ruleColor = SlotOneColors.AccentBorder,
                            tasks = taskBuckets.today,
                            clock = clock,
                            todayDate = todayDate,
                            tomorrowIso = tomorrowIso,
                            subjectById = subjectById,
                            onToggle = onToggleTask,
                            onEdit = openTaskEditorExisting,
                            onReschedule = onRescheduleTask,
                            onTapDate = { iso -> selectDateAndNavigate(iso, true) },
                            modifier = Modifier.padding(horizontal = PAGE_MARGIN),
                        )
                    }
                }

                if (showUpcoming) {
                    item(key = "tasks_upcoming") {
                        PaperTaskGroup(
                            title = "Upcoming",
                            count = taskBuckets.upcoming.size,
                            accentColor = SlotOneColors.InkSecondary,
                            ruleColor = SlotOneColors.HairlineStrong,
                            tasks = taskBuckets.upcoming,
                            clock = clock,
                            todayDate = todayDate,
                            tomorrowIso = tomorrowIso,
                            subjectById = subjectById,
                            onToggle = onToggleTask,
                            onEdit = openTaskEditorExisting,
                            onReschedule = onRescheduleTask,
                            onTapDate = { iso -> selectDateAndNavigate(iso, true) },
                            modifier = Modifier.padding(horizontal = PAGE_MARGIN),
                        )
                    }
                }

                if (showAnytime) {
                    item(key = "tasks_anytime") {
                        PaperTaskGroup(
                            title = "Anytime",
                            count = taskBuckets.anytime.size,
                            accentColor = SlotOneColors.InkSecondary,
                            ruleColor = SlotOneColors.HairlineStrong,
                            tasks = taskBuckets.anytime,
                            clock = clock,
                            todayDate = todayDate,
                            tomorrowIso = tomorrowIso,
                            subjectById = subjectById,
                            onToggle = onToggleTask,
                            onEdit = openTaskEditorExisting,
                            onReschedule = onRescheduleTask,
                            onTapDate = { iso -> selectDateAndNavigate(iso, true) },
                            modifier = Modifier.padding(horizontal = PAGE_MARGIN),
                        )
                    }
                }

                val isFilterEmpty = when (taskFilter) {
                    PlannerTaskFilter.ALL -> openCount == 0
                    PlannerTaskFilter.OVERDUE -> taskBuckets.overdue.isEmpty()
                    PlannerTaskFilter.UPCOMING -> taskBuckets.today.isEmpty() && taskBuckets.upcoming.isEmpty()
                    PlannerTaskFilter.ANYTIME -> taskBuckets.anytime.isEmpty()
                    PlannerTaskFilter.DONE -> taskBuckets.completed.isEmpty()
                }
                if (isFilterEmpty) {
                    item(key = "tasks_empty") {
                        val (emptyTitle, emptySub) = when (taskFilter) {
                            PlannerTaskFilter.OVERDUE -> "Nothing overdue" to "Every deadline is on track."
                            PlannerTaskFilter.UPCOMING -> "No upcoming deadlines" to "Pick a date on the calendar or add a dated task above."
                            PlannerTaskFilter.ANYTIME -> "No anytime tasks" to "Switch the quick-add date to Anytime for undated notes."
                            PlannerTaskFilter.DONE -> "Nothing completed yet" to "Finished items collect here once checked off."
                            PlannerTaskFilter.ALL -> "No open tasks" to "Jot down an assignment or deadline on the line above."
                        }
                        EditorialEmptyNote(
                            title = emptyTitle,
                            subtitle = emptySub,
                            modifier = Modifier.padding(horizontal = PAGE_MARGIN),
                        )
                    }
                }

                if (taskBuckets.completed.isNotEmpty() && (taskFilter == PlannerTaskFilter.ALL || showDoneOnly)) {
                    item(key = "tasks_completed") {
                        CompletedTasksSection(
                            tasks = taskBuckets.completed,
                            expanded = showDoneOnly || completedExpanded,
                            collapsible = !showDoneOnly,
                            clock = clock,
                            todayDate = todayDate,
                            tomorrowIso = tomorrowIso,
                            subjectById = subjectById,
                            onToggleExpand = { completedExpanded = !completedExpanded },
                            onClearCompleted = onClearCompleted,
                            onToggleTask = onToggleTask,
                            onEditTask = openTaskEditorExisting,
                            onRescheduleTask = onRescheduleTask,
                            onTapDate = { iso -> selectDateAndNavigate(iso, true) },
                            modifier = Modifier.padding(horizontal = PAGE_MARGIN),
                        )
                    }
                }
            }

            else -> {
                item(key = "semester_flight") {
                    SemesterFlight(semesterCurrentDay)
                }

                val nextMilestone = milestoneStatuses.firstOrNull { !it.isPast }
                if (nextMilestone != null) {
                    item(key = "key_dates_spotlight") {
                        KeyDateSpotlight(
                            status = nextMilestone,
                            todayDate = todayDate,
                            onInspect = { selectDateAndNavigate(nextMilestone.milestone.startDate, true) },
                            modifier = Modifier.padding(horizontal = PAGE_MARGIN),
                        )
                    }
                }

                item(key = "key_dates_almanac") {
                    val displayedMilestones = remember(milestoneStatuses, showAllMilestones) {
                        if (showAllMilestones) {
                            milestoneStatuses
                        } else {
                            val upcoming = milestoneStatuses.filter { !it.isPast }
                            val lastPast = milestoneStatuses.lastOrNull { it.isPast }
                            if (upcoming.isEmpty()) milestoneStatuses else listOfNotNull(lastPast) + upcoming
                        }
                    }
                    KeyDatesAlmanac(
                        milestones = displayedMilestones,
                        totalCount = milestoneStatuses.size,
                        showAll = showAllMilestones,
                        onToggleShowAll = { showAllMilestones = !showAllMilestones },
                        onInspectDate = { iso -> selectDateAndNavigate(iso, true) },
                        modifier = Modifier.padding(horizontal = PAGE_MARGIN),
                    )
                }
            }
        }
    }

    if (examSheetOpen) {
        ExamScheduleSheet(
            subjects = subjects,
            examSchedule = examSchedule,
            onSaveExam = onSaveExam,
            onDeleteExam = onDeleteExam,
            onDismiss = { examSheetOpen = false },
        )
    }

    if (editorOpen) {
        TaskEditorSheet(
            editingTask = editingTask,
            subjects = subjects,
            defaultDueDateIso = editorDefaultDueDate,
            initialTitle = editorInitialTitle,
            onDismiss = { editorOpen = false },
            onSave = { id, title, notes, dueDate, dueTime, reminderMinutesBefore, subjectId, category, priority ->
                onSaveTask(
                    id,
                    title,
                    notes,
                    dueDate,
                    dueTime,
                    reminderMinutesBefore,
                    subjectId,
                    category,
                    priority,
                )
                if (editorOpenedFromQuickAdd) {
                    quickTitle = ""
                }
                editorOpen = false
            },
            onDelete = { id ->
                onDeleteTask(id)
                editorOpen = false
            },
        )
    }
}

@Composable
private fun MonthMasthead(
    currentMonth: YearMonth,
    monthIdx: Int,
    showMonths: Boolean,
    onToggleMonths: (Boolean) -> Unit,
    onSelectMonth: (Int) -> Unit,
    examCount: Int,
    showTodayAction: Boolean,
    onOpenExams: () -> Unit,
    onJumpToday: () -> Unit,
    onAddTask: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val monthName = remember(currentMonth) {
        currentMonth.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Button, onClickLabel = "Choose month") {
                        onToggleMonths(true)
                    }
                    .heightIn(min = 42.dp)
                    .padding(end = 4.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                BasicText(
                    text = monthName,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .semantics { heading() },
                    style = MaterialTheme.typography.headlineMedium.copy(
                        color = SlotOneColors.InkPrimary,
                    ),
                    autoSize = TextAutoSize.StepBased(minFontSize = 20.sp, maxFontSize = 30.sp, stepSize = 1.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = currentMonth.year.toString(),
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = SlotOneColors.InkMuted,
                    style = ComposeTextStyle(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Select month",
                    tint = SlotOneColors.InkMuted,
                    modifier = Modifier
                        .padding(start = 1.dp, bottom = 3.dp)
                        .size(18.dp),
                )
            }

            DropdownMenu(
                expanded = showMonths,
                onDismissRequest = { onToggleMonths(false) },
                containerColor = SlotOneColors.Surface,
            ) {
                NitcAcademicCalendar.CALENDAR_MONTHS.forEachIndexed { index, ym ->
                    val isCurrent = index == monthIdx
                    DropdownMenuItem(
                        text = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "${ym.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)} ${ym.year}",
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isCurrent) SlotOneColors.Accent else SlotOneColors.InkPrimary,
                                )
                                if (isCurrent) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = SlotOneColors.Accent,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                            }
                        },
                        onClick = { onSelectMonth(index) },
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            EditorialActionText(
                label = if (examCount > 0) "Exams · $examCount" else "Exams",
                color = if (examCount > 0) SlotOneColors.Exam else SlotOneColors.InkSecondary,
                onClick = onOpenExams,
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(13.dp)
                    .background(SlotOneColors.HairlineStrong),
            )
            if (showTodayAction) {
                EditorialActionText(
                    label = "Today",
                    color = SlotOneColors.Accent,
                    fontWeight = FontWeight.Bold,
                    onClick = onJumpToday,
                )
            } else {
                EditorialActionText(
                    label = "+ Task",
                    color = SlotOneColors.Accent,
                    fontWeight = FontWeight.Bold,
                    onClick = onAddTask,
                )
            }
        }
    }
}

@Composable
private fun EditorialActionText(
    label: String,
    color: Color,
    fontWeight: FontWeight = FontWeight.SemiBold,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .semantics { contentDescription = label }
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 40.dp)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = fontWeight,
            color = color,
            maxLines = 1,
        )
    }
}

private fun CalendarGridCell.connectedRangeKind(): AcademicDayKind? = when (academicDay.kind) {
    AcademicDayKind.MID_SEM,
    AcademicDayKind.END_SEM,
    AcademicDayKind.FEST,
    -> academicDay.kind
    else -> null
}

@Composable
private fun OpenMonthGrid(
    cells: List<CalendarGridCell>,
    selectedDateIso: String,
    todayIso: String,
    onSelectDate: (String) -> Unit,
) {
    val examBg = SlotOneColors.ExamSoft
    val festBg = SlotOneColors.FestSoft

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 2.dp),
        ) {
            WEEKDAY_HEADERS.forEachIndexed { idx, label ->
                Text(
                    text = label,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.75.sp,
                    color = if (idx >= 5) SlotOneColors.InkSubtle else SlotOneColors.InkMuted,
                    maxLines = 1,
                )
            }
        }

        HorizontalDivider(
            thickness = 0.75.dp,
            color = SlotOneColors.HairlineStrong.copy(alpha = 0.65f),
        )

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            for (row in 0 until 6) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    // Restrained pastel highlighter bands spanning consecutive Mid-Sem, End-Sem, and Ragam days.
                    Canvas(modifier = Modifier.matchParentSize()) {
                        val gapPx = 2.dp.toPx()
                        val cellW = (size.width - gapPx * 6f) / 7f
                        val outerR = CornerRadius(10.dp.toPx())
                        val innerR = CornerRadius(2.dp.toPx())
                        val insetY = 2.dp.toPx()
                        val bandH = size.height - insetY * 2f

                        var col = 0
                        while (col < 7) {
                            val cell = cells[row * 7 + col]
                            val rangeKind = cell.connectedRangeKind()
                            if (rangeKind != null && cell.inCurrentMonth) {
                                var endCol = col
                                while (endCol + 1 < 7) {
                                    val next = cells[row * 7 + endCol + 1]
                                    if (next.inCurrentMonth && next.connectedRangeKind() == rangeKind) {
                                        endCol++
                                    } else {
                                        break
                                    }
                                }
                                val left = col * (cellW + gapPx)
                                val right = endCol * (cellW + gapPx) + cellW
                                val fillColor = if (rangeKind == AcademicDayKind.FEST) festBg else examBg

                                val roundLeft = col == 0 ||
                                    !cells[row * 7 + col - 1].inCurrentMonth ||
                                    cells[row * 7 + col - 1].connectedRangeKind() != rangeKind
                                val roundRight = endCol == 6 ||
                                    !cells[row * 7 + endCol + 1].inCurrentMonth ||
                                    cells[row * 7 + endCol + 1].connectedRangeKind() != rangeKind

                                val leftR = if (roundLeft) outerR else innerR
                                val rightR = if (roundRight) outerR else innerR
                                val path = Path().apply {
                                    addRoundRect(
                                        RoundRect(
                                            rect = Rect(left, insetY, right, insetY + bandH),
                                            topLeft = leftR,
                                            bottomLeft = leftR,
                                            topRight = rightR,
                                            bottomRight = rightR,
                                        ),
                                    )
                                }
                                drawPath(path = path, color = fillColor)
                                col = endCol + 1
                            } else {
                                col++
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        for (col in 0 until 7) {
                            val cell = cells[row * 7 + col]
                            OpenMonthCell(
                                cell = cell,
                                isSelected = cell.dateIso == selectedDateIso,
                                isToday = cell.dateIso == todayIso,
                                isInConnectedBand = cell.inCurrentMonth && cell.connectedRangeKind() != null,
                                onClick = { onSelectDate(cell.dateIso) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp),
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(
            modifier = Modifier.padding(top = 4.dp),
            thickness = 0.6.dp,
            color = SlotOneColors.Hairline,
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LegendDot("Holiday", SlotOneColors.Danger)
            LegendBand("Exam", SlotOneColors.ExamSoft, SlotOneColors.Exam)
            LegendBand("Ragam", SlotOneColors.FestSoft, SlotOneColors.Fest)
            LegendSwap("Swap", SlotOneColors.Accent)
            LegendDiamond("Task", SlotOneColors.Accent)
        }
    }
}

@Composable
private fun OpenMonthCell(
    cell: CalendarGridCell,
    isSelected: Boolean,
    isToday: Boolean,
    isInConnectedBand: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val info = cell.academicDay
    val isSpecialEvent = info.isTimetableSwap ||
        (info.kind != AcademicDayKind.INSTRUCTIONAL &&
            info.kind != AcademicDayKind.WEEKEND &&
            info.kind != AcademicDayKind.BREAK)
    val tone = info.kind.tone(isSwap = info.isTimetableSwap)

    val numeralColor = when {
        isSelected -> SlotOneColors.OnDate
        !cell.inCurrentMonth -> SlotOneColors.InkSubtle.copy(alpha = 0.36f)
        isToday -> SlotOneColors.Accent
        isSpecialEvent -> tone.fg
        info.kind == AcademicDayKind.WEEKEND || info.kind == AcademicDayKind.BREAK -> SlotOneColors.InkMuted
        else -> SlotOneColors.InkPrimary
    }

    val swapLetter = info.followsWeekday?.shortLabel?.take(1)?.uppercase() ?: "T"

    Box(
        modifier = modifier
            .semantics {
                selected = isSelected
                contentDescription = buildString {
                    append(cell.dayOfMonth)
                    if (isToday) append(", Today")
                    if (info.isTimetableSwap && info.followsWeekday != null) {
                        append(", ${info.followsWeekday.fullLabel} timetable")
                    } else if (isSpecialEvent) {
                        append(", ${info.title}")
                    }
                    if (cell.openTaskCount > 0) {
                        append(", ${cell.openTaskCount} task")
                        if (cell.openTaskCount > 1) append("s")
                    }
                }
            }
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (info.isCustomOverride) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 4.dp, end = 5.dp)
                    .size(3.5.dp)
                    .clip(CircleShape)
                    .background(
                        if (cell.inCurrentMonth) SlotOneColors.Accent else SlotOneColors.Accent.copy(alpha = 0.4f),
                    ),
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            // Single cobalt circular selection; Today gets a quiet hairline ring when unselected.
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .then(
                        when {
                            isSelected -> Modifier.background(SlotOneColors.DateFill)
                            isToday && cell.inCurrentMonth -> Modifier.border(
                                width = 1.25.dp,
                                color = SlotOneColors.Accent,
                                shape = CircleShape,
                            )
                            else -> Modifier
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = cell.dayOfMonth.toString(),
                    fontSize = 14.sp,
                    lineHeight = 16.sp,
                    fontWeight = when {
                        isSelected || (isToday && cell.inCurrentMonth) -> FontWeight.Bold
                        isSpecialEvent && cell.inCurrentMonth -> FontWeight.SemiBold
                        else -> FontWeight.Medium
                    },
                    color = numeralColor,
                    style = ComposeTextStyle(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                )
            }

            // Fixed-height indicator row keeps every numeral aligned across all 42 cells.
            Box(
                modifier = Modifier.height(10.dp),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    info.isTimetableSwap && cell.inCurrentMonth -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "↪$swapLetter",
                                fontSize = 8.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = SlotOneColors.Accent,
                                lineHeight = 8.5.sp,
                                maxLines = 1,
                            )
                            if (cell.openTaskCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .size(3.8.dp)
                                        .rotate(45f)
                                        .background(
                                            if (cell.hasOverdueTask) SlotOneColors.Danger else SlotOneColors.Accent,
                                        ),
                                )
                            }
                        }
                    }

                    cell.openTaskCount > 0 || (isSpecialEvent && !isInConnectedBand && cell.inCurrentMonth) -> {
                        val alpha = if (!cell.inCurrentMonth && !isSelected) 0.4f else 1f
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (isSpecialEvent && !isInConnectedBand && cell.inCurrentMonth) {
                                Box(
                                    modifier = Modifier
                                        .size(4.dp)
                                        .clip(CircleShape)
                                        .background(tone.dot),
                                )
                            }
                            if (cell.openTaskCount > 0) {
                                val taskColor = if (cell.hasOverdueTask) SlotOneColors.Danger else SlotOneColors.Accent
                                Box(
                                    modifier = Modifier
                                        .size(4.dp)
                                        .rotate(45f)
                                        .background(taskColor.copy(alpha = alpha)),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectedDayAgenda(
    info: AcademicDayInfo,
    isToday: Boolean,
    sessions: List<ResolvedClassSession>,
    exams: List<ResolvedExamItem>,
    tasks: List<StudentTask>,
    clock: LocalDateTime,
    todayDate: LocalDate,
    tomorrowIso: String,
    subjectById: Map<String, Subject>,
    onEditDay: () -> Unit,
    onJumpToDate: () -> Unit,
    onSelectSession: (ResolvedClassSession) -> Unit,
    onOpenExams: () -> Unit,
    onAddDeadline: () -> Unit,
    onToggleTask: (String) -> Unit,
    onEditTask: (StudentTask) -> Unit,
    onRescheduleTask: (String, String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val date = remember(info.date) { LocalDate.parse(info.date) }
    val headingText = remember(date) {
        val dow = date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
        val mon = date.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
        "$dow, ${date.dayOfMonth} $mon"
    }

    val isNotableKind = info.kind != AcademicDayKind.INSTRUCTIONAL &&
        info.kind != AcademicDayKind.WEEKEND &&
        info.kind != AcademicDayKind.BREAK
    val tone = info.kind.tone(info.isTimetableSwap)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        HorizontalDivider(
            thickness = 0.9.dp,
            color = SlotOneColors.HairlineStrong.copy(alpha = 0.7f),
        )

        // Selected day header: single concise heading + legible actions, zero boxed frames.
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BasicText(
                    text = headingText,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { heading() },
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 22.sp,
                        lineHeight = 27.sp,
                        color = SlotOneColors.InkPrimary,
                    ),
                    autoSize = TextAutoSize.StepBased(minFontSize = 17.sp, maxFontSize = 22.sp, stepSize = 1.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    EditorialActionText(
                        label = if (info.isCustomOverride) "Edited" else "Edit",
                        color = if (info.isCustomOverride) SlotOneColors.Accent else SlotOneColors.InkSecondary,
                        onClick = onEditDay,
                    )
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .bounceClick(haptic = true, onClick = onJumpToDate)
                            .heightIn(min = 40.dp)
                            .padding(start = 6.dp, end = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Open",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = SlotOneColors.Accent,
                            maxLines = 1,
                        )
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = SlotOneColors.Accent,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            SelectedDayNoteLine(
                info = info,
                isToday = isToday,
                isNotableKind = isNotableKind,
                toneFg = tone.fg,
                toneDot = tone.dot,
                hasSessions = sessions.isNotEmpty(),
            )
        }

        // Exams on this date
        if (exams.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                AgendaSectionRule(
                    label = "Exams",
                    count = exams.size,
                    labelColor = SlotOneColors.Exam,
                    actionLabel = "Edit",
                    onAction = onOpenExams,
                )
                exams.forEachIndexed { idx, ex ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(2.5.dp)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(SlotOneColors.Exam),
                        )
                        Text(
                            text = ex.entry.slotCode,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = SlotOneColors.Exam,
                            modifier = Modifier.width(38.dp),
                            maxLines = 1,
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = ex.subject?.name ?: "Slot ${ex.entry.slotCode}",
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SlotOneColors.InkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val details = listOfNotNull(
                                ex.entry.kind.label,
                                "${ex.entry.session.label} · ${ex.entry.session.timeRange}",
                                ex.entry.venue.takeIf { it.isNotBlank() },
                            ).joinToString(" · ")
                            Text(
                                text = details,
                                fontSize = 12.sp,
                                color = SlotOneColors.InkMuted,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (idx < exams.lastIndex) {
                        HorizontalDivider(thickness = 0.55.dp, color = SlotOneColors.Hairline)
                    }
                }
            }
        }

        // Open class schedule for the selected date
        if (sessions.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                AgendaSectionRule(
                    label = "Classes",
                    count = sessions.size,
                    labelColor = SlotOneColors.InkMuted,
                )
                sessions.forEachIndexed { idx, session ->
                    OpenAgendaClassRow(
                        session = session,
                        onClick = { onSelectSession(session) },
                    )
                    if (idx < sessions.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 56.dp),
                            thickness = 0.55.dp,
                            color = SlotOneColors.Hairline,
                        )
                    }
                }
            }
        }

        // Deadlines for the selected date
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            AgendaSectionRule(
                label = "Deadlines",
                count = tasks.size.takeIf { it > 0 },
                labelColor = if (tasks.isNotEmpty()) SlotOneColors.Accent else SlotOneColors.InkMuted,
                actionLabel = "+ Add",
                onAction = onAddDeadline,
            )
            if (tasks.isEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(role = Role.Button, onClick = onAddDeadline)
                        .heightIn(min = 44.dp)
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "No deadlines — tap to add",
                        fontSize = 13.5.sp,
                        color = SlotOneColors.InkMuted,
                    )
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Add deadline",
                        tint = SlotOneColors.Accent,
                        modifier = Modifier.size(18.dp),
                    )
                }
            } else {
                tasks.forEachIndexed { idx, task ->
                    PaperTaskRow(
                        task = task,
                        clock = clock,
                        todayDate = todayDate,
                        tomorrowIso = tomorrowIso,
                        subject = task.subjectId?.let { subjectById[it] },
                        showDate = false,
                        onToggle = { onToggleTask(task.id) },
                        onEdit = { onEditTask(task) },
                        onReschedule = { nextDate -> onRescheduleTask(task.id, nextDate) },
                        onTapDate = null,
                    )
                    if (idx < tasks.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 42.dp),
                            thickness = 0.55.dp,
                            color = SlotOneColors.Hairline,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectedDayNoteLine(
    info: AcademicDayInfo,
    isToday: Boolean,
    isNotableKind: Boolean,
    toneFg: Color,
    toneDot: Color,
    hasSessions: Boolean,
) {
    val showAccentBlock = isNotableKind || info.isTimetableSwap || info.isCustomOverride

    if (showAccentBlock) {
        val headline = when {
            info.isTimetableSwap && info.instructionalDayNumber != null && info.followsWeekday != null ->
                "Day ${info.instructionalDayNumber} of ${NitcAcademicCalendar.TOTAL_INSTRUCTIONAL_DAYS} · Follows ${info.followsWeekday.fullLabel}'s timetable"
            info.isTimetableSwap && info.followsWeekday != null ->
                "Follows ${info.followsWeekday.fullLabel}'s timetable"
            else -> info.title
        }
        val detail = when {
            info.isTimetableSwap -> info.milestoneNote?.takeIf {
                it.contains("Last Instructional", ignoreCase = true)
            }?.let { "Last instructional day" }
            else -> listOfNotNull(
                info.subtitle.takeIf { it.isNotBlank() && !it.equals(info.title, ignoreCase = true) },
                if (info.isMoonDependent && !info.subtitle.contains("moon", ignoreCase = true)) {
                    "Subject to moon sighting"
                } else {
                    null
                },
                if (info.isOptionalExam && !info.subtitle.contains("Optional", ignoreCase = true)) {
                    "Optional exam slot"
                } else {
                    null
                },
            ).joinToString(" · ").takeIf { it.isNotBlank() }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(toneDot),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (isToday) "Today · $headline" else headline,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = toneFg,
                    style = ComposeTextStyle(fontFeatureSettings = "tnum"),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!detail.isNullOrBlank()) {
                    Text(
                        text = detail,
                        fontSize = 12.5.sp,
                        color = SlotOneColors.InkSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    } else {
        val parts = buildList {
            if (isToday) add("Today")
            if (info.instructionalDayNumber != null) {
                add("Day ${info.instructionalDayNumber} of ${NitcAcademicCalendar.TOTAL_INSTRUCTIONAL_DAYS}")
            } else if (info.kind == AcademicDayKind.BREAK) {
                add(info.title)
                if (info.subtitle.isNotBlank()) add(info.subtitle)
            } else {
                add(info.kind.label)
            }
            if (!info.milestoneNote.isNullOrBlank()) {
                add(info.milestoneNote)
            }
            if (!hasSessions && info.kind != AcademicDayKind.BREAK) {
                add(if (info.hasRegularClasses) "No classes scheduled" else "No regular classes")
            }
        }
        Text(
            text = parts.joinToString(" · "),
            fontSize = 13.sp,
            color = if (isToday) SlotOneColors.Accent else SlotOneColors.InkMuted,
            fontWeight = if (isToday) FontWeight.Medium else FontWeight.Normal,
            style = ComposeTextStyle(fontFeatureSettings = "tnum"),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AgendaSectionRule(
    label: String,
    count: Int? = null,
    labelColor: Color = SlotOneColors.InkMuted,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = label.uppercase(Locale.ENGLISH),
                    modifier = Modifier.semantics { heading() },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = labelColor,
                    maxLines = 1,
                )
                if (count != null) {
                    Text(
                        text = count.toString(),
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        color = SlotOneColors.InkSubtle,
                        style = ComposeTextStyle(fontFeatureSettings = "tnum"),
                    )
                }
            }

            if (actionLabel != null && onAction != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .bounceClick(haptic = true, onClick = onAction)
                        .heightIn(min = 32.dp)
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = actionLabel,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SlotOneColors.Accent,
                        maxLines = 1,
                    )
                }
            }
        }
        HorizontalDivider(
            thickness = 0.65.dp,
            color = SlotOneColors.Hairline,
        )
    }
}

@Composable
private fun OpenAgendaClassRow(
    session: ResolvedClassSession,
    onClick: () -> Unit,
) {
    val pal = session.subject.color.palette()
    val timeRange = remember(session.periodId, session.spanPeriods) {
        NitcSlots.getPeriodTimeRange(session.periodId, session.spanPeriods)
    }
    val startTime = timeRange.substringBefore(" – ")
    val endTime = timeRange.substringAfter(" – ")
    val statusDotColor = when (session.attendance?.status) {
        AttendanceStatus.PRESENT -> SlotOneColors.Safe
        AttendanceStatus.ABSENT -> SlotOneColors.Danger
        AttendanceStatus.NOT_TAKEN -> SlotOneColors.Warning
        else -> null
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .bounceClick(pressedScale = 0.99f, haptic = true, onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(
            modifier = Modifier.width(44.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            Text(
                text = startTime,
                fontSize = 12.5.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = SlotOneColors.InkPrimary,
                style = ComposeTextStyle(fontFeatureSettings = "tnum"),
                maxLines = 1,
            )
            Text(
                text = endTime,
                fontSize = 10.5.sp,
                fontFamily = FontFamily.Monospace,
                color = SlotOneColors.InkMuted,
                style = ComposeTextStyle(fontFeatureSettings = "tnum"),
                maxLines = 1,
            )
        }

        Box(
            modifier = Modifier
                .width(2.5.dp)
                .height(28.dp)
                .clip(CircleShape)
                .background(pal.accent),
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = session.subject.name,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = SlotOneColors.InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (session.subject.instructor.isNotBlank()) {
                Text(
                    text = session.subject.instructor,
                    fontSize = 12.sp,
                    color = SlotOneColors.InkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (statusDotColor != null) {
                Box(
                    modifier = Modifier
                        .size(6.5.dp)
                        .clip(CircleShape)
                        .background(statusDotColor),
                )
            }
            Text(
                text = if (session.state == SessionState.EXTRA) "EXTRA" else session.slotCode,
                fontSize = 11.5.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                color = pal.onFill,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun PaperQuickAddRow(
    title: String,
    boundLabel: String,
    isBoundToDate: Boolean,
    onTitleChange: (String) -> Unit,
    onToggleDateBinding: () -> Unit,
    onOpenOptions: () -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hasDraft = title.isNotBlank()
    val ruleColor by animateColorAsState(
        targetValue = if (hasDraft) SlotOneColors.Accent else SlotOneColors.HairlineStrong,
        animationSpec = tween(SlotOneMotion.FastMs),
        label = "quickAddRule",
    )
    val submitTint by animateColorAsState(
        targetValue = if (hasDraft) SlotOneColors.OnAccent else SlotOneColors.InkSubtle,
        animationSpec = tween(SlotOneMotion.FastMs),
        label = "quickAddSubmitTint",
    )
    val submitBg by animateColorAsState(
        targetValue = if (hasDraft) SlotOneColors.AccentButton else Color.Transparent,
        animationSpec = tween(SlotOneMotion.FastMs),
        label = "quickAddSubmitBg",
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(
                        role = Role.Button,
                        onClickLabel = "Toggle quick-add date",
                        onClick = onToggleDateBinding,
                    )
                    .heightIn(min = 38.dp)
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = boundLabel,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isBoundToDate) SlotOneColors.Accent else SlotOneColors.InkMuted,
                    maxLines = 1,
                )
            }

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(16.dp)
                    .background(SlotOneColors.HairlineStrong),
            )

            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (title.isEmpty()) {
                    Text(
                        text = "Add a task…",
                        fontSize = 15.sp,
                        color = SlotOneColors.InkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = title,
                    onValueChange = onTitleChange,
                    singleLine = true,
                    textStyle = ComposeTextStyle(
                        fontFamily = DmSans,
                        fontSize = 15.sp,
                        color = SlotOneColors.InkPrimary,
                        fontWeight = FontWeight.Medium,
                    ),
                    cursorBrush = SolidColor(SlotOneColors.Accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onSubmit() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                )
            }

            IconButton(
                onClick = onOpenOptions,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = "More task options",
                    tint = SlotOneColors.InkMuted,
                    modifier = Modifier.size(18.dp),
                )
            }

            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(submitBg)
                    .bounceClick(enabled = hasDraft, haptic = true, onClick = onSubmit),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.ArrowUpward,
                    contentDescription = "Add quick task",
                    tint = submitTint,
                    modifier = Modifier.size(17.dp),
                )
            }
        }
        HorizontalDivider(
            thickness = if (hasDraft) 1.25.dp else 0.75.dp,
            color = ruleColor,
        )
    }
}

@Composable
private fun TaskFilterStrip(
    selected: PlannerTaskFilter,
    overdueCount: Int,
    onSelect: (PlannerTaskFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlannerTaskFilter.entries.forEach { filter ->
                val isSelected = selected == filter
                val emphasizeOverdue = isSelected && filter == PlannerTaskFilter.OVERDUE && overdueCount > 0
                val ink = when {
                    emphasizeOverdue -> SlotOneColors.Danger
                    isSelected -> SlotOneColors.InkPrimary
                    else -> SlotOneColors.InkMuted
                }
                val rule = when {
                    emphasizeOverdue -> SlotOneColors.Danger
                    isSelected -> SlotOneColors.Accent
                    else -> Color.Transparent
                }

                Column(
                    modifier = Modifier
                        .semantics { this.selected = isSelected }
                        .clickable(role = Role.Tab) { onSelect(filter) }
                        .heightIn(min = 38.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier.padding(top = 6.dp, bottom = 7.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = filter.label,
                            fontSize = 13.5.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = ink,
                            maxLines = 1,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(24.dp)
                            .height(2.dp)
                            .background(rule),
                    )
                }
            }
        }
        HorizontalDivider(
            thickness = 0.65.dp,
            color = SlotOneColors.Hairline,
        )
    }
}

@Composable
private fun PaperTaskGroup(
    title: String,
    count: Int,
    accentColor: Color,
    ruleColor: Color,
    tasks: List<StudentTask>,
    clock: LocalDateTime,
    todayDate: LocalDate,
    tomorrowIso: String,
    subjectById: Map<String, Subject>,
    omitOverduePrefix: Boolean = false,
    onToggle: (String) -> Unit,
    onEdit: (StudentTask) -> Unit,
    onReschedule: (String, String?) -> Unit,
    onTapDate: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title.uppercase(Locale.ENGLISH),
                modifier = Modifier.semantics { heading() },
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                color = accentColor,
            )
            Text(
                text = count.toString(),
                fontSize = 11.5.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                color = SlotOneColors.InkSubtle,
                style = ComposeTextStyle(fontFeatureSettings = "tnum"),
            )
        }
        HorizontalDivider(thickness = 0.75.dp, color = ruleColor)

        tasks.forEachIndexed { idx, task ->
            PaperTaskRow(
                task = task,
                clock = clock,
                todayDate = todayDate,
                tomorrowIso = tomorrowIso,
                subject = task.subjectId?.let { subjectById[it] },
                showDate = !task.dueDate.isNullOrBlank(),
                omitOverduePrefix = omitOverduePrefix,
                onToggle = { onToggle(task.id) },
                onEdit = { onEdit(task) },
                onReschedule = { nextDate -> onReschedule(task.id, nextDate) },
                onTapDate = task.dueDate?.let { iso -> { onTapDate(iso) } },
            )
            if (idx < tasks.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = 42.dp),
                    thickness = 0.55.dp,
                    color = SlotOneColors.Hairline,
                )
            }
        }
    }
}

@Composable
private fun CompletedTasksSection(
    tasks: List<StudentTask>,
    expanded: Boolean,
    collapsible: Boolean,
    clock: LocalDateTime,
    todayDate: LocalDate,
    tomorrowIso: String,
    subjectById: Map<String, Subject>,
    onToggleExpand: () -> Unit,
    onClearCompleted: () -> Unit,
    onToggleTask: (String) -> Unit,
    onEditTask: (StudentTask) -> Unit,
    onRescheduleTask: (String, String?) -> Unit,
    onTapDate: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = collapsible, onClick = onToggleExpand)
                .heightIn(min = 40.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "COMPLETED",
                    modifier = Modifier.semantics { heading() },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = SlotOneColors.InkMuted,
                )
                Text(
                    text = tasks.size.toString(),
                    fontSize = 11.5.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    color = SlotOneColors.InkSubtle,
                    style = ComposeTextStyle(fontFeatureSettings = "tnum"),
                )
                if (collapsible) {
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = "Toggle completed tasks",
                        tint = SlotOneColors.InkMuted,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            EditorialActionText(
                label = "Clear",
                color = SlotOneColors.Danger,
                onClick = onClearCompleted,
            )
        }
        HorizontalDivider(thickness = 0.65.dp, color = SlotOneColors.Hairline)

        AnimatedVisibility(visible = expanded) {
            Column {
                tasks.forEachIndexed { idx, task ->
                    PaperTaskRow(
                        task = task,
                        clock = clock,
                        todayDate = todayDate,
                        tomorrowIso = tomorrowIso,
                        subject = task.subjectId?.let { subjectById[it] },
                        showDate = !task.dueDate.isNullOrBlank(),
                        onToggle = { onToggleTask(task.id) },
                        onEdit = { onEditTask(task) },
                        onReschedule = { nextDate -> onRescheduleTask(task.id, nextDate) },
                        onTapDate = task.dueDate?.let { iso -> { onTapDate(iso) } },
                    )
                    if (idx < tasks.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 42.dp),
                            thickness = 0.55.dp,
                            color = SlotOneColors.Hairline,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PaperTaskRow(
    task: StudentTask,
    clock: LocalDateTime,
    todayDate: LocalDate,
    tomorrowIso: String,
    subject: Subject?,
    showDate: Boolean,
    omitOverduePrefix: Boolean = false,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onReschedule: (String?) -> Unit,
    onTapDate: (() -> Unit)?,
) {
    val pal = subject?.color?.palette()
    val deadline = remember(task.dueDate, task.dueTime) { TaskTimes.deadline(task.dueDate, task.dueTime) }
    val isOverdue = !task.completed && deadline != null && deadline.isBefore(clock)
    val isDueToday = !task.completed && task.dueDate == todayDate.toString() && !isOverdue
    val isDueTomorrow = !task.completed && task.dueDate == tomorrowIso

    val dueLabel = remember(task.dueDate, task.dueTime, task.completed, todayDate, omitOverduePrefix) {
        val formatted = formatTaskDueMeta(task, todayDate)
        if (omitOverduePrefix) formatted.removePrefix("Overdue · ") else formatted
    }
    val timeOnlyLabel = remember(task.dueTime) { formatDueTimeDisplay(task.dueTime) }

    val dueFg = when {
        task.completed -> SlotOneColors.InkMuted
        isOverdue -> SlotOneColors.Danger
        isDueToday -> SlotOneColors.Accent
        isDueTomorrow -> SlotOneColors.Warning
        else -> SlotOneColors.InkSecondary
    }

    val due = if (showDate && task.dueDate != null) dueLabel else timeOnlyLabel
    val showHighPriority = !task.completed && task.priority == TaskPriority.HIGH
    val secondaryMeta = listOfNotNull(
        task.category.takeIf { it != TaskCategory.GENERAL }?.label,
        task.reminderMinutesBefore?.takeUnless { task.completed }?.let { mins ->
            if (mins == 0) "At deadline" else "${mins}m early"
        },
    ).joinToString(" · ").takeIf { it.isNotEmpty() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        TactileCheckbox(
            checked = task.completed,
            highPriority = task.priority == TaskPriority.HIGH,
            onToggle = onToggle,
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(top = 5.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = task.title,
                fontSize = 15.sp,
                lineHeight = 20.sp,
                fontWeight = if (task.completed) FontWeight.Normal else FontWeight.Medium,
                color = if (task.completed) SlotOneColors.InkMuted else SlotOneColors.InkPrimary,
                textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            if (task.notes.isNotBlank()) {
                Text(
                    text = task.notes,
                    fontSize = 12.5.sp,
                    color = SlotOneColors.InkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (due != null || subject != null || showHighPriority || secondaryMeta != null) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    var hasPreceding = false
                    if (due != null) {
                        Text(
                            text = due,
                            modifier = if (onTapDate != null) {
                                Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .bounceClick(onClick = onTapDate)
                            } else {
                                Modifier
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = dueFg,
                            maxLines = 1,
                        )
                        hasPreceding = true
                    }

                    if (subject != null && pal != null) {
                        if (hasPreceding) {
                            Text(text = "·", fontSize = 12.sp, color = SlotOneColors.InkSubtle)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(5.5.dp)
                                    .clip(CircleShape)
                                    .background(pal.accent),
                            )
                            Text(
                                text = NitcSlots.getShortSubjectLabel(subject.name),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = SlotOneColors.InkSecondary,
                                maxLines = 1,
                            )
                        }
                        hasPreceding = true
                    }

                    if (showHighPriority) {
                        if (hasPreceding) {
                            Text(text = "·", fontSize = 12.sp, color = SlotOneColors.InkSubtle)
                        }
                        Text(
                            text = "High",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SlotOneColors.Danger,
                            maxLines = 1,
                        )
                        hasPreceding = true
                    }

                    if (secondaryMeta != null) {
                        if (hasPreceding) {
                            Text(text = "·", fontSize = 12.sp, color = SlotOneColors.InkSubtle)
                        }
                        Text(
                            text = secondaryMeta,
                            fontSize = 12.sp,
                            color = SlotOneColors.InkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        if (!task.completed) {
            var options by remember(task.id) { mutableStateOf(false) }
            Box {
                IconButton(
                    onClick = { options = true },
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreHoriz,
                        contentDescription = "Task options",
                        tint = SlotOneColors.InkSubtle,
                        modifier = Modifier.size(18.dp),
                    )
                }
                DropdownMenu(
                    expanded = options,
                    onDismissRequest = { options = false },
                    containerColor = SlotOneColors.Surface,
                ) {
                    DropdownMenuItem(
                        text = { Text("Edit task") },
                        onClick = { options = false; onEdit() },
                    )
                    if (task.dueDate != tomorrowIso) {
                        DropdownMenuItem(
                            text = { Text("Move to tomorrow") },
                            onClick = { options = false; onReschedule(tomorrowIso) },
                        )
                    }
                    if (task.dueDate != null) {
                        DropdownMenuItem(
                            text = { Text("Remove date") },
                            onClick = { options = false; onReschedule(null) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorialEmptyNote(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium.copy(
                fontSize = 22.sp,
                lineHeight = 28.sp,
                color = SlotOneColors.InkPrimary,
            ),
            textAlign = TextAlign.Center,
        )
        Text(
            text = subtitle,
            fontSize = 13.5.sp,
            lineHeight = 20.sp,
            color = SlotOneColors.InkMuted,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun KeyDateSpotlight(
    status: MilestoneStatus,
    todayDate: LocalDate,
    onInspect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val milestone = status.milestone
    val tone = milestone.category.tone(isSwap = status.isSwap)
    val daysUntil = remember(todayDate, milestone.startDate) {
        ChronoUnit.DAYS.between(todayDate, LocalDate.parse(milestone.startDate)).toInt().coerceAtLeast(0)
    }
    val countdownLabel = when {
        status.isActiveNow -> "Active now"
        daysUntil == 0 -> "Today"
        daysUntil == 1 -> "Tomorrow"
        else -> "In $daysUntil days"
    }
    val dateRangeLabel = remember(milestone.startDate, milestone.endDate) {
        if (milestone.endDate != null) {
            "${TimetableEngine.formatShortDate(milestone.startDate)} – ${TimetableEngine.formatShortDate(milestone.endDate)}"
        } else {
            TimetableEngine.formatShortDate(milestone.startDate)
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        HorizontalDivider(thickness = 0.75.dp, color = tone.border)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(tone.bg.copy(alpha = 0.45f))
                .bounceClick(pressedScale = 0.99f, haptic = true, onClick = onInspect)
                .height(IntrinsicSize.Min)
                .padding(vertical = 14.dp, horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(tone.dot),
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (status.isActiveNow) "HAPPENING NOW" else "UP NEXT",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        color = tone.fg,
                    )
                    Text(
                        text = countdownLabel,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = tone.fg,
                        style = ComposeTextStyle(fontFeatureSettings = "tnum"),
                    )
                }

                Text(
                    text = milestone.title,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 21.sp,
                        lineHeight = 26.sp,
                        color = SlotOneColors.InkPrimary,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                val meta = listOfNotNull(
                    dateRangeLabel,
                    milestone.detail.takeIf { it.isNotBlank() },
                ).joinToString(" · ")
                Text(
                    text = meta,
                    fontSize = 12.5.sp,
                    color = SlotOneColors.InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = "Inspect milestone date",
                tint = SlotOneColors.InkSubtle,
                modifier = Modifier.size(18.dp),
            )
        }
        HorizontalDivider(thickness = 0.75.dp, color = tone.border)
    }
}

@Composable
private fun KeyDatesAlmanac(
    milestones: List<MilestoneStatus>,
    totalCount: Int,
    showAll: Boolean,
    onToggleShowAll: () -> Unit,
    onInspectDate: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "WINTER 2026–27 ALMANAC",
                modifier = Modifier.semantics { heading() },
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                color = SlotOneColors.InkMuted,
            )
            EditorialActionText(
                label = if (showAll) "Upcoming" else "All ($totalCount)",
                color = SlotOneColors.Accent,
                onClick = onToggleShowAll,
            )
        }

        HorizontalDivider(
            thickness = 0.75.dp,
            color = SlotOneColors.HairlineStrong.copy(alpha = 0.75f),
        )

        milestones.forEachIndexed { idx, status ->
            val milestone = status.milestone
            val tone = milestone.category.tone(isSwap = status.isSwap)
            val startLabel = remember(milestone.startDate) { TimetableEngine.formatShortDate(milestone.startDate) }
            val endLabel = remember(milestone.endDate) {
                milestone.endDate?.let { TimetableEngine.formatShortDate(it) }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (status.isActiveNow) tone.bg.copy(alpha = 0.5f) else Color.Transparent)
                    .clickable(role = Role.Button) { onInspectDate(milestone.startDate) }
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(
                    modifier = Modifier.width(58.dp),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Text(
                        text = startLabel,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = if (status.isPast) FontWeight.Normal else FontWeight.SemiBold,
                        color = if (status.isPast) SlotOneColors.InkMuted else SlotOneColors.InkPrimary,
                        style = ComposeTextStyle(fontFeatureSettings = "tnum"),
                        maxLines = 1,
                    )
                    if (endLabel != null) {
                        Text(
                            text = "– $endLabel",
                            fontSize = 10.5.sp,
                            fontFamily = FontFamily.Monospace,
                            color = SlotOneColors.InkSubtle,
                            style = ComposeTextStyle(fontFeatureSettings = "tnum"),
                            maxLines = 1,
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .width(2.5.dp)
                        .height(24.dp)
                        .clip(CircleShape)
                        .background(if (status.isPast) SlotOneColors.HairlineStrong else tone.dot),
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = milestone.title,
                        fontSize = 14.sp,
                        fontWeight = if (status.isActiveNow) FontWeight.Bold else FontWeight.Medium,
                        color = if (status.isPast) SlotOneColors.InkMuted else SlotOneColors.InkPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (milestone.detail.isNotBlank()) {
                        Text(
                            text = milestone.detail,
                            fontSize = 12.sp,
                            color = SlotOneColors.InkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Text(
                    text = status.badgeText,
                    fontSize = 11.5.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = if (status.isActiveNow) FontWeight.Bold else FontWeight.Medium,
                    color = if (status.isPast) SlotOneColors.InkSubtle else tone.fg,
                    style = ComposeTextStyle(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                )
            }

            if (idx < milestones.lastIndex) {
                HorizontalDivider(thickness = 0.55.dp, color = SlotOneColors.Hairline)
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Medium,
            color = SlotOneColors.InkMuted,
            maxLines = 1,
        )
    }
}

@Composable
private fun LegendBand(label: String, fill: Color, accent: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .width(12.dp)
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(fill)
                .border(0.75.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(3.dp)),
        )
        Text(
            text = label,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Medium,
            color = SlotOneColors.InkMuted,
            maxLines = 1,
        )
    }
}

@Composable
private fun LegendSwap(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(
            text = "↪",
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            color = color,
            maxLines = 1,
        )
        Text(
            text = label,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Medium,
            color = SlotOneColors.InkMuted,
            maxLines = 1,
        )
    }
}

@Composable
private fun LegendDiamond(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(4.5.dp)
                .rotate(45f)
                .background(color),
        )
        Text(
            text = label,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Medium,
            color = SlotOneColors.InkMuted,
            maxLines = 1,
        )
    }
}
