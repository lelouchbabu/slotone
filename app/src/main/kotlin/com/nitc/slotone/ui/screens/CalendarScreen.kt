@file:OptIn(ExperimentalLayoutApi::class)

package com.nitc.slotone.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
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
import com.nitc.slotone.model.ScheduleOverride
import com.nitc.slotone.model.SessionState
import com.nitc.slotone.model.StudentTask
import com.nitc.slotone.model.Subject
import com.nitc.slotone.model.TaskCategory
import com.nitc.slotone.model.TaskPriority
import com.nitc.slotone.ui.components.EmptyStatePlate
import com.nitc.slotone.ui.components.SectionTabs
import com.nitc.slotone.ui.components.SlotOneMotion
import com.nitc.slotone.ui.components.StatusPill
import com.nitc.slotone.ui.components.SurfaceCard
import com.nitc.slotone.ui.components.TactileCheckbox
import com.nitc.slotone.ui.components.bounceClick
import com.nitc.slotone.ui.components.currentMinute
import com.nitc.slotone.ui.sheets.ExamScheduleSheet
import com.nitc.slotone.ui.sheets.TaskEditorSheet
import com.nitc.slotone.ui.sheets.formatDueTimeDisplay
import com.nitc.slotone.ui.sheets.formatTaskDueMeta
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

    var plannerModeIndex by remember { mutableIntStateOf(0) } // 0 = Day, 1 = Tasks, 2 = Milestones
    var quickTitle by remember { mutableStateOf("") }
    var bindQuickAddToDate by remember { mutableStateOf(true) }
    var taskFilter by remember { mutableStateOf(PlannerTaskFilter.ALL) }
    var completedExpanded by remember { mutableStateOf(false) }
    var showAllMilestones by remember { mutableStateOf(false) }
    var examSheetOpen by remember { mutableStateOf(false) }

    val resolvedExams = remember(examSchedule, subjects) {
        TimetableEngine.resolveExamsForSubjects(examSchedule, subjects)
    }
    val selectedDateExams = remember(resolvedExams, selectedDateIso) {
        resolvedExams.filter { it.entry.date == selectedDateIso }
    }

    // Task Editor Sheet state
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

    // Instructional progress out of 65 days (advances only on instructional days)
    val semesterCurrentDay = remember(todayIso) {
        NitcAcademicCalendar.INSTRUCTIONAL_DAY_NUMBERS[todayIso]
            ?: NitcAcademicCalendar.INSTRUCTIONAL_DAY_NUMBERS.entries
                .count { (iso, _) -> iso <= todayIso }
                .coerceIn(0, NitcAcademicCalendar.TOTAL_INSTRUCTIONAL_DAYS)
    }

    // Precompute milestone statuses & countdowns once per day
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

    var showMonths by remember { mutableStateOf(false) }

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

    val selectDateAndNavigate: (String, Boolean) -> Unit = { targetIso, switchToDay ->
        selectedDateIso = targetIso
        NitcAcademicCalendar.monthIndexForDate(targetIso)?.let { targetPage ->
            if (targetPage != monthPagerState.currentPage) {
                scope.launch { monthPagerState.animateScrollToPage(targetPage) }
            }
        }
        if (switchToDay) {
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

    LaunchedEffect(plannerAction) {
        if (plannerAction != null) {
            plannerModeIndex = if (plannerAction == com.nitc.slotone.MainActivity.OPEN_CALENDAR) 0 else 1
            if (plannerAction == com.nitc.slotone.MainActivity.ADD_TASK) openTaskEditorNew(todayIso, "", false)
            onPlannerActionHandled()
        }
    }

    val openTaskEditorExisting: (StudentTask) -> Unit = { task ->
        editingTask = task
        editorDefaultDueDate = task.dueDate
        editorInitialTitle = ""
        editorOpenedFromQuickAdd = false
        editorOpen = true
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
        contentPadding = PaddingValues(top = 8.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        item(key = "planner_switcher") {
            SectionTabs(
                listOf("Calendar", if (openCount > 0) "Tasks ($openCount)" else "Tasks", "Key dates"),
                plannerModeIndex, { plannerModeIndex = it }, Modifier.padding(horizontal = 18.dp),
            )
        }
        if (plannerModeIndex == 0) {
            item(key = "month") {
                Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        Row(Modifier.clickable { showMonths = true }.padding(vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            val month = currentMonth.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
                            Text("$month ${currentMonth.year}", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            Icon(Icons.Rounded.KeyboardArrowDown, "Select month", Modifier.size(21.dp))
                        }
                        DropdownMenu(expanded = showMonths, onDismissRequest = { showMonths = false }) {
                            NitcAcademicCalendar.CALENDAR_MONTHS.forEachIndexed { index, ym ->
                                DropdownMenuItem(
                                    text = { Text("${ym.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)} ${ym.year}") },
                                    onClick = {
                                        showMonths = false
                                        scope.launch { monthPagerState.scrollToPage(index) }
                                    },
                                )
                            }
                        }
                    }
                    TextButton(onClick = { examSheetOpen = true }) {
                        Text(if (examSchedule.isEmpty()) "Exams" else "Exams (${examSchedule.size})")
                    }
                    if (awayFromToday && NitcAcademicCalendar.monthIndexForDate(todayIso) != null) {
                        TextButton(onClick = { selectDateAndNavigate(todayIso, false) }) { Text("Today") }
                    } else {
                        TextButton(onClick = { openTaskEditorNew(selectedDateIso, "", false) }) {
                            Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                            Text("Task")
                        }
                    }
                }
            }
            // Keep the month height fixed when paging.
            item(key = "cal_grid_pager") {
                HorizontalPager(
                    state = monthPagerState,
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    pageSpacing = 18.dp,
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

                    SurfaceCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        borderColor = Color.Transparent,
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            // Weekday Header Row
                            Row(modifier = Modifier.fillMaxWidth()) {
                                listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEachIndexed { idx, label ->
                                    Text(
                                        text = label,
                                        modifier = Modifier.weight(1f),
                                        textAlign = TextAlign.Center,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = if (idx >= 5) {
                                            SlotOneColors.InkSubtle
                                        } else {
                                            SlotOneColors.InkMuted
                                        },
                                    )
                                }
                            }

                            // Fixed 6 rows x 7 columns = 42 cells + connected multi-day bands on shared Canvas
                            val examBg = SlotOneColors.ExamSoft
                            val examBorder = SlotOneColors.ExamBorder
                            val festBg = SlotOneColors.FestSoft
                            val festBorder = SlotOneColors.FestBorder

                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                for (row in 0 until 6) {
                                    Box(modifier = Modifier.fillMaxWidth()) {
                                        // Shared Canvas drawing connected range bands for Mid-Sem, End-Sem, Ragam '27
                                        Canvas(modifier = Modifier.matchParentSize()) {
                                            val gapPx = 4.dp.toPx()
                                            val cellW = (size.width - gapPx * 6f) / 7f
                                            val radius = 12.dp.toPx()
                                            val strokePx = 0.85.dp.toPx()
                                            val insetY = 1.dp.toPx()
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
                                                    val strokeColor = if (rangeKind == AcademicDayKind.FEST) festBorder else examBorder

                                                    val roundLeft = col == 0 ||
                                                        cells[row * 7 + col - 1].connectedRangeKind() != rangeKind
                                                    val roundRight = endCol == 6 ||
                                                        cells[row * 7 + endCol + 1].connectedRangeKind() != rangeKind

                                                    val path = Path().apply {
                                                        addRoundRect(
                                                            RoundRect(
                                                                rect = Rect(left, insetY, right, insetY + bandH),
                                                                topLeft = CornerRadius(if (roundLeft) radius else 4.dp.toPx()),
                                                                bottomLeft = CornerRadius(if (roundLeft) radius else 4.dp.toPx()),
                                                                topRight = CornerRadius(if (roundRight) radius else 4.dp.toPx()),
                                                                bottomRight = CornerRadius(if (roundRight) radius else 4.dp.toPx()),
                                                            ),
                                                        )
                                                    }
                                                    drawPath(path = path, color = fillColor)
                                                    drawPath(
                                                        path = path,
                                                        color = strokeColor,
                                                        style = Stroke(width = strokePx),
                                                    )
                                                    col = endCol + 1
                                                } else {
                                                    col++
                                                }
                                            }
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            for (col in 0 until 7) {
                                                val cell = cells[row * 7 + col]
                                                CalendarMonthCell(
                                                    cell = cell,
                                                    isSelected = cell.dateIso == selectedDateIso,
                                                    isToday = cell.dateIso == todayIso,
                                                    isInConnectedBand = cell.inCurrentMonth && cell.connectedRangeKind() != null,
                                                    onClick = {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        selectDateAndNavigate(cell.dateIso, false)
                                                    },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(42.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Unambiguous 5-item visual legend (distinct symbols for Swap vs Task vs Exam)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                LegendDotItem("Holiday", SlotOneColors.Danger)
                                LegendPillItem("Exam", SlotOneColors.Exam)
                                LegendDotItem("Ragam", SlotOneColors.Fest)
                                LegendSwapItem("Swap", SlotOneColors.Accent)
                                LegendDiamondItem("Task", SlotOneColors.Accent)
                            }
                        }
                    }
                }
            }

        }

        when (plannerModeIndex) {
            0 -> {
                item(key = "day_academic_card") {
                    AnimatedContent(
                        targetState = selectedDayInfo,
                        transitionSpec = {
                            (fadeIn(tween(SlotOneMotion.FastMs)) + slideInVertically(tween(SlotOneMotion.FastMs)) { it / 10 }) togetherWith
                                fadeOut(tween(120))
                        },
                        label = "selectedDayInfoAnim",
                        modifier = Modifier.padding(horizontal = 18.dp),
                    ) { info ->
                        AcademicDayCard(
                            info = info,
                            activeClassCount = activeSelectedSessions.size,
                            onJumpToDate = { onJumpToDate(info.date) },
                            onEditDay = { onEditCalendarDay(info.date) },
                        )
                    }
                }

                if (activeSelectedSessions.isNotEmpty()) {
                    item(key = "day_schedule_agenda") {
                        SelectedDayScheduleCard(
                            sessions = activeSelectedSessions,
                            onSelectSession = onSelectSession,
                            modifier = Modifier.padding(horizontal = 18.dp),
                        )
                    }
                }

                if (selectedDateExams.isNotEmpty()) {
                    item(key = "day_exams_card") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Scheduled exams", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                TextButton(onClick = { examSheetOpen = true }) { Text("Edit slots") }
                            }
                            SurfaceCard(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(18.dp),
                                backgroundColor = SlotOneColors.ExamSoft,
                                borderColor = SlotOneColors.ExamBorder,
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    selectedDateExams.forEachIndexed { idx, ex ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            StatusPill(
                                                text = ex.entry.slotCode,
                                                bg = SlotOneColors.Surface,
                                                fg = SlotOneColors.Exam,
                                                border = SlotOneColors.ExamBorder,
                                                mono = true,
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = ex.subject?.name ?: "Slot ${ex.entry.slotCode}",
                                                    fontSize = 14.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = SlotOneColors.InkPrimary,
                                                )
                                                val details = listOfNotNull(
                                                    ex.entry.kind.label,
                                                    "${ex.entry.session.label} · ${ex.entry.session.timeRange}",
                                                    ex.entry.venue.takeIf { it.isNotBlank() },
                                                ).joinToString(" · ")
                                                Text(details, fontSize = 12.sp, color = SlotOneColors.InkSecondary)
                                            }
                                        }
                                        if (idx < selectedDateExams.lastIndex) {
                                            HorizontalDivider(thickness = 0.6.dp, color = SlotOneColors.ExamBorder)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "day_tasks_card") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Deadlines", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            TextButton(onClick = { openTaskEditorNew(selectedDateIso, "", false) }) {
                                Text("Add task")
                            }
                        }
                        if (selectedDateTasks.isEmpty()) {
                            Text("Nothing due", color = SlotOneColors.InkMuted, fontSize = 14.sp)
                        } else {
                            SurfaceCard(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                            ) {
                                selectedDateTasks.forEachIndexed { idx, task ->
                                    PlannerTaskRow(
                                        task = task,
                                        clock = clock,
                                        todayDate = todayDate,
                                        tomorrowIso = tomorrowIso,
                                        subject = task.subjectId?.let { subjectById[it] },
                                        showDateChip = false,
                                        onToggle = { onToggleTask(task.id) },
                                        onEdit = { openTaskEditorExisting(task) },
                                        onReschedule = { nextDate -> onRescheduleTask(task.id, nextDate) },
                                        onTapDate = null,
                                    )
                                    if (idx < selectedDateTasks.lastIndex) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(horizontal = 14.dp),
                                            thickness = 0.6.dp,
                                            color = SlotOneColors.Hairline,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                if (tasks.isNotEmpty()) item(key = "task_progress") {
                    TaskProgress(taskBuckets.completed.size, tasks.size, taskBuckets.overdue.size) {
                        taskFilter = if (taskFilter == PlannerTaskFilter.DONE) PlannerTaskFilter.ALL else PlannerTaskFilter.DONE
                    }
                }
                item(key = "tasks_quick_add_bar") {
                    val boundChipLabel = when {
                        !bindQuickAddToDate -> "Anytime"
                        selectedDateIso == todayIso -> "Today"
                        selectedDateIso == tomorrowIso -> "Tomorrow"
                        else -> TimetableEngine.formatShortDate(selectedDateIso)
                    }
                    val placeholderText = "Add a task…"

                    SurfaceCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp),
                        shape = RoundedCornerShape(18.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 10.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Surface(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .bounceClick(haptic = true) {
                                        bindQuickAddToDate = !bindQuickAddToDate
                                    },
                                shape = CircleShape,
                                color = if (bindQuickAddToDate) SlotOneColors.AccentSoft else SlotOneColors.SurfaceMuted,
                                border = BorderStroke(
                                    0.75.dp,
                                    if (bindQuickAddToDate) SlotOneColors.AccentBorder else SlotOneColors.Hairline,
                                ),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = if (bindQuickAddToDate) {
                                            Icons.Rounded.CalendarToday
                                        } else {
                                            Icons.Rounded.AllInclusive
                                        },
                                        contentDescription = "Toggle date binding",
                                        tint = if (bindQuickAddToDate) SlotOneColors.Accent else SlotOneColors.InkSecondary,
                                        modifier = Modifier.size(12.dp),
                                    )
                                    Text(
                                        text = boundChipLabel,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (bindQuickAddToDate) SlotOneColors.Accent else SlotOneColors.InkSecondary,
                                        maxLines = 1,
                                    )
                                }
                            }

                            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                if (quickTitle.isEmpty()) {
                                    Text(
                                        text = placeholderText,
                                        fontSize = 13.5.sp,
                                        color = SlotOneColors.InkMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                BasicTextField(
                                    value = quickTitle,
                                    onValueChange = { quickTitle = it.take(120) },
                                    singleLine = true,
                                    textStyle = ComposeTextStyle(
                                        fontSize = 13.5.sp,
                                        color = SlotOneColors.InkPrimary,
                                        fontWeight = FontWeight.Medium,
                                    ),
                                    cursorBrush = SolidColor(SlotOneColors.Accent),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(onDone = { submitQuickAdd() }),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(SlotOneColors.SurfaceMuted)
                                    .border(0.75.dp, SlotOneColors.Hairline, CircleShape)
                                    .bounceClick(haptic = true) {
                                        openTaskEditorNew(quickBoundDate, quickTitle.trim(), true)
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = "More task options",
                                    tint = SlotOneColors.InkSecondary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }

                            val hasDraft = quickTitle.isNotBlank()
                            val sendBg by animateColorAsState(
                                targetValue = if (hasDraft) SlotOneColors.AccentButton else SlotOneColors.SurfaceMuted,
                                label = "quickSendBg",
                            )
                            val sendFg by animateColorAsState(
                                targetValue = if (hasDraft) SlotOneColors.OnAccent else SlotOneColors.InkMuted,
                                label = "quickSendFg",
                            )
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(sendBg)
                                    .bounceClick(enabled = hasDraft, haptic = true, onClick = submitQuickAdd),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowUpward,
                                    contentDescription = "Add quick task",
                                    tint = sendFg,
                                    modifier = Modifier.size(17.dp),
                                )
                            }
                        }
                    }
                }

                if (tasks.isNotEmpty() || taskFilter != PlannerTaskFilter.ALL) item(key = "tasks_filter_row") {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PlannerTaskFilter.entries.forEach { filter ->
                            val selected = taskFilter == filter
                            Text(filter.label, Modifier.clip(CircleShape)
                                .background(if (selected) SlotOneColors.TabFill else Color.Transparent)
                                .semantics { this.selected = selected }
                                .clickable { taskFilter = filter }.padding(horizontal = 10.dp, vertical = 9.dp),
                                color = if (selected) SlotOneColors.TabInk else SlotOneColors.InkMuted,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, fontSize = 14.sp)
                        }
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
                    item(key = "tasks_sec_overdue") {
                        PlannerTaskGroupCard(
                            title = "Overdue",
                            count = taskBuckets.overdue.size,
                            titleColor = SlotOneColors.Danger,
                            tasks = taskBuckets.overdue,
                            clock = clock,
                            todayDate = todayDate,
                            tomorrowIso = tomorrowIso,
                            subjectById = subjectById,
                            onToggle = onToggleTask,
                            onEdit = openTaskEditorExisting,
                            onReschedule = onRescheduleTask,
                            onTapDate = { iso -> selectDateAndNavigate(iso, true) },
                            modifier = Modifier.padding(horizontal = 18.dp),
                        )
                    }
                }

                if (showToday) {
                    item(key = "tasks_sec_today") {
                        PlannerTaskGroupCard(
                            title = "Today",
                            count = taskBuckets.today.size,
                            titleColor = SlotOneColors.Accent,
                            tasks = taskBuckets.today,
                            clock = clock,
                            todayDate = todayDate,
                            tomorrowIso = tomorrowIso,
                            subjectById = subjectById,
                            onToggle = onToggleTask,
                            onEdit = openTaskEditorExisting,
                            onReschedule = onRescheduleTask,
                            onTapDate = { iso -> selectDateAndNavigate(iso, true) },
                            modifier = Modifier.padding(horizontal = 18.dp),
                        )
                    }
                }

                if (showUpcoming) {
                    item(key = "tasks_sec_upcoming") {
                        PlannerTaskGroupCard(
                            title = "Upcoming",
                            count = taskBuckets.upcoming.size,
                            titleColor = SlotOneColors.InkPrimary,
                            tasks = taskBuckets.upcoming,
                            clock = clock,
                            todayDate = todayDate,
                            tomorrowIso = tomorrowIso,
                            subjectById = subjectById,
                            onToggle = onToggleTask,
                            onEdit = openTaskEditorExisting,
                            onReschedule = onRescheduleTask,
                            onTapDate = { iso -> selectDateAndNavigate(iso, true) },
                            modifier = Modifier.padding(horizontal = 18.dp),
                        )
                    }
                }

                if (showAnytime) {
                    item(key = "tasks_sec_anytime") {
                        PlannerTaskGroupCard(
                            title = "Anytime",
                            count = taskBuckets.anytime.size,
                            titleColor = SlotOneColors.InkPrimary,
                            tasks = taskBuckets.anytime,
                            clock = clock,
                            todayDate = todayDate,
                            tomorrowIso = tomorrowIso,
                            subjectById = subjectById,
                            onToggle = onToggleTask,
                            onEdit = openTaskEditorExisting,
                            onReschedule = onRescheduleTask,
                            onTapDate = { iso -> selectDateAndNavigate(iso, true) },
                            modifier = Modifier.padding(horizontal = 18.dp),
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
                            PlannerTaskFilter.OVERDUE -> "No overdue tasks" to "Everything is on track."
                            PlannerTaskFilter.UPCOMING -> "No upcoming deadlines" to "Tap a calendar date or add a task with a deadline."
                            PlannerTaskFilter.ANYTIME -> "No anytime tasks" to "Toggle the date chip in the quick-add bar to add an undated task."
                            PlannerTaskFilter.DONE -> "No completed tasks yet" to "Check off tasks as you finish them and they'll appear here."
                            PlannerTaskFilter.ALL -> "No open tasks" to "Add an assignment or a deadline above."
                        }
                        EmptyStatePlate(
                            icon = Icons.Rounded.TaskAlt,
                            title = emptyTitle,
                            artwork = if (SlotOneColors.dark) com.nitc.slotone.R.drawable.notebook_dark else com.nitc.slotone.R.drawable.notebook,
                            subtitle = emptySub,
                            modifier = Modifier.padding(horizontal = 18.dp),
                        )
                    }
                }

                if (taskBuckets.completed.isNotEmpty() && (taskFilter == PlannerTaskFilter.ALL || showDoneOnly)) {
                    item(key = "tasks_sec_completed") {
                        val expanded = showDoneOnly || completedExpanded
                        SurfaceCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp),
                            shape = RoundedCornerShape(20.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { if (!showDoneOnly) completedExpanded = !completedExpanded }
                                    .padding(horizontal = 16.dp, vertical = 13.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Completed (${taskBuckets.completed.size})",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SlotOneColors.InkSecondary,
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = "Clear",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = SlotOneColors.Danger,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .bounceClick(haptic = true, onClick = onClearCompleted)
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                    if (!showDoneOnly) {
                                        Icon(
                                            imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                            contentDescription = "Toggle completed",
                                            tint = SlotOneColors.InkMuted,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }

                            AnimatedVisibility(visible = expanded) {
                                Column {
                                    HorizontalDivider(thickness = 0.6.dp, color = SlotOneColors.Hairline)
                                    taskBuckets.completed.forEachIndexed { idx, task ->
                                        PlannerTaskRow(
                                            task = task,
                                            clock = clock,
                                            todayDate = todayDate,
                                            tomorrowIso = tomorrowIso,
                                            subject = task.subjectId?.let { subjectById[it] },
                                            showDateChip = !task.dueDate.isNullOrBlank(),
                                            onToggle = { onToggleTask(task.id) },
                                            onEdit = { openTaskEditorExisting(task) },
                                            onReschedule = { nextDate -> onRescheduleTask(task.id, nextDate) },
                                            onTapDate = task.dueDate?.let { iso ->
                                                { selectDateAndNavigate(iso, true) }
                                            },
                                        )
                                        if (idx < taskBuckets.completed.lastIndex) {
                                            HorizontalDivider(
                                                modifier = Modifier.padding(horizontal = 14.dp),
                                                thickness = 0.5.dp,
                                                color = SlotOneColors.Hairline,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                item(key = "progress") { SemesterFlight(semesterCurrentDay) }

                val nextMilestone = milestoneStatuses.firstOrNull { !it.isPast }
                if (nextMilestone != null) {
                    item(key = "next_milestone_spotlight") {
                        val m = nextMilestone.milestone
                        val tone = m.category.tone(isSwap = nextMilestone.isSwap)
                        val daysNum = ChronoUnit.DAYS.between(todayDate, LocalDate.parse(m.startDate)).toInt().coerceAtLeast(0)
                        val countLabel = when {
                            nextMilestone.isActiveNow -> "NOW"
                            daysNum == 1 -> "DAY"
                            else -> "DAYS"
                        }
                        val countNumber = if (nextMilestone.isActiveNow) "00" else daysNum.toString().padStart(2, '0')
                        val dateRangeLabel = if (m.endDate != null) {
                            "${TimetableEngine.formatShortDate(m.startDate)} – ${TimetableEngine.formatShortDate(m.endDate)}"
                        } else {
                            TimetableEngine.formatShortDate(m.startDate)
                        }
                        val c = SlotOneColors
                        SurfaceCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp),
                            shape = RoundedCornerShape(20.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .bounceClick(haptic = true) {
                                        selectDateAndNavigate(m.startDate, true)
                                    }
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                // Mechanical Split-Flap Departure-Board Countdown Tile
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(width = 58.dp, height = 46.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(c.SurfaceElevated)
                                            .border(1.dp, c.HairlineStrong, RoundedCornerShape(10.dp)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = countNumber,
                                            fontSize = 24.sp,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 1.sp,
                                            color = tone.fg,
                                        )
                                        // Center split-flap hinge seam + side rivets
                                        Canvas(Modifier.fillMaxSize()) {
                                            val cy = size.height / 2f
                                            drawLine(
                                                color = c.Canvas.copy(alpha = 0.78f),
                                                start = androidx.compose.ui.geometry.Offset(0f, cy),
                                                end = androidx.compose.ui.geometry.Offset(size.width, cy),
                                                strokeWidth = 1.6.dp.toPx(),
                                            )
                                            drawCircle(c.HairlineStrong, 2.dp.toPx(), androidx.compose.ui.geometry.Offset(4.dp.toPx(), cy))
                                            drawCircle(c.HairlineStrong, 2.dp.toPx(), androidx.compose.ui.geometry.Offset(size.width - 4.dp.toPx(), cy))
                                        }
                                    }
                                    Text(
                                        text = countLabel,
                                        fontSize = 9.5.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.1.sp,
                                        color = c.InkMuted,
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = m.title,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = c.InkPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = listOfNotNull(dateRangeLabel, m.detail.takeIf { it.isNotBlank() }).joinToString(" · "),
                                        fontSize = 12.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = c.InkMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

                // Full NITC Winter 2026-27 Timeline with Upcoming / Full Semester toggle
                item(key = "key_dates_list") {
                    val displayedMilestones = remember(milestoneStatuses, showAllMilestones) {
                        if (showAllMilestones) {
                            milestoneStatuses
                        } else {
                            val upcoming = milestoneStatuses.filter { !it.isPast }
                            val lastPast = milestoneStatuses.lastOrNull { it.isPast }
                            if (upcoming.isEmpty()) {
                                milestoneStatuses
                            } else {
                                listOfNotNull(lastPast) + upcoming
                            }
                        }
                    }

                    SurfaceCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp),
                        shape = RoundedCornerShape(20.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 13.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = "NITC Winter 2026–27",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SlotOneColors.InkPrimary,
                                )
                                Text(
                                    text = "Tap any milestone to inspect its date",
                                    fontSize = 11.sp,
                                    color = SlotOneColors.InkMuted,
                                )
                            }
                            Surface(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .bounceClick(haptic = true) { showAllMilestones = !showAllMilestones },
                                shape = CircleShape,
                                color = SlotOneColors.SurfaceMuted,
                                border = BorderStroke(0.75.dp, SlotOneColors.Hairline),
                            ) {
                                Text(
                                    text = if (showAllMilestones) "Upcoming" else "All (${milestoneStatuses.size})",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SlotOneColors.InkPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                        }
                        HorizontalDivider(thickness = 0.6.dp, color = SlotOneColors.Hairline)

                        displayedMilestones.forEachIndexed { idx, status ->
                            val milestone = status.milestone
                            val tone = milestone.category.tone(isSwap = status.isSwap)
                            val dateRangeLabel = if (milestone.endDate != null) {
                                "${TimetableEngine.formatShortDate(milestone.startDate)} – ${TimetableEngine.formatShortDate(milestone.endDate)}"
                            } else {
                                TimetableEngine.formatShortDate(milestone.startDate)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .bounceClick(haptic = true) {
                                        selectDateAndNavigate(milestone.startDate, true)
                                    }
                                    .padding(horizontal = 16.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(11.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (status.isPast) SlotOneColors.InkSubtle else tone.dot),
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = milestone.title,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (status.isPast) SlotOneColors.InkMuted else SlotOneColors.InkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val sub = buildString {
                                        append(dateRangeLabel)
                                        if (milestone.detail.isNotBlank()) {
                                            append(" · ${milestone.detail}")
                                        }
                                    }
                                    Text(
                                        text = sub,
                                        fontSize = 11.sp,
                                        color = SlotOneColors.InkMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                StatusPill(
                                    text = status.badgeText,
                                    bg = if (status.isPast) SlotOneColors.SurfaceMuted else tone.bg,
                                    fg = if (status.isPast) SlotOneColors.InkMuted else tone.fg,
                                    border = if (status.isPast) SlotOneColors.Hairline else tone.border,
                                    mono = true,
                                )
                            }
                            if (idx < displayedMilestones.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    thickness = 0.5.dp,
                                    color = SlotOneColors.Hairline,
                                )
                            }
                        }
                    }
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

private fun CalendarGridCell.connectedRangeKind(): AcademicDayKind? = when (academicDay.kind) {
    AcademicDayKind.MID_SEM,
    AcademicDayKind.END_SEM,
    AcademicDayKind.FEST,
    -> academicDay.kind
    else -> null
}

@Composable
private fun CalendarMonthCell(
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
    val shape = RoundedCornerShape(14.dp)
    val bg = when {
        isSelected -> SlotOneColors.DateFill
        isToday -> SlotOneColors.AccentSoft
        else -> Color.Transparent
    }

    val textColor = when {
        isSelected -> SlotOneColors.OnDate
        !cell.inCurrentMonth -> SlotOneColors.InkMuted.copy(alpha = 0.72f)
        isToday -> SlotOneColors.Accent
        isSpecialEvent -> tone.fg
        info.kind == AcademicDayKind.WEEKEND || info.kind == AcademicDayKind.BREAK ->
            SlotOneColors.InkMuted
        else -> SlotOneColors.InkPrimary
    }

    val swapCode = info.followsWeekday?.shortLabel?.uppercase() ?: "TT"

    Box(
        modifier = modifier
            .semantics { selected = isSelected }
            .clip(shape)
            .background(bg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        // Subtle top-right dot if user applied a custom academic override
        if (info.isCustomOverride) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp, end = 6.dp)
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            isSelected -> SlotOneColors.OnDate
                            cell.inCurrentMonth -> SlotOneColors.Accent
                            else -> SlotOneColors.Accent.copy(alpha = 0.5f)
                        },
                    ),
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = cell.dayOfMonth.toString(),
                fontSize = 15.sp,
                fontWeight = if (isSelected || (isToday && cell.inCurrentMonth) || (isSpecialEvent && cell.inCurrentMonth)) {
                    FontWeight.Bold
                } else {
                    FontWeight.Medium
                },
                color = textColor,
                style = ComposeTextStyle(fontFeatureSettings = "tnum"),
                lineHeight = 14.sp,
            )

            // Fixed-height semantic indicator row keeps numbers evenly aligned across all 42 cells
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
                                text = "↪${swapCode.take(1)}",
                                fontSize = 8.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isSelected) SlotOneColors.OnDate else SlotOneColors.Accent,
                                lineHeight = 8.5.sp,
                                maxLines = 1,
                            )
                            if (cell.openTaskCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .size(4.dp)
                                        .rotate(45f)
                                        .background(
                                            when {
                                                isSelected -> SlotOneColors.OnDate
                                                cell.hasOverdueTask -> SlotOneColors.Danger
                                                else -> SlotOneColors.Accent
                                            },
                                        ),
                                )
                            }
                        }
                    }

                    cell.openTaskCount > 0 || (isSpecialEvent && !isInConnectedBand && cell.inCurrentMonth) -> {
                        val indicatorAlpha = if (!cell.inCurrentMonth && !isSelected) 0.55f else 1f
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (isSpecialEvent && !isInConnectedBand && cell.inCurrentMonth) {
                                Box(
                                    modifier = Modifier
                                        .size(4.5.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isSelected) SlotOneColors.OnDate.copy(alpha = 0.85f) else tone.dot,
                                        ),
                                )
                            }
                            if (cell.openTaskCount > 0) {
                                val taskColor = when {
                                    isSelected -> SlotOneColors.OnDate
                                    cell.hasOverdueTask -> SlotOneColors.Danger
                                    else -> SlotOneColors.Accent
                                }
                                Box(
                                    modifier = Modifier
                                        .size(4.5.dp)
                                        .rotate(45f)
                                        .background(taskColor.copy(alpha = taskColor.alpha * indicatorAlpha)),
                                )
                            }
                        }
                    }

                    cell.classCount > 0 && cell.inCurrentMonth && !isInConnectedBand -> {
                        Box(
                            modifier = Modifier
                                .width(8.dp)
                                .height(2.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isSelected) {
                                        SlotOneColors.OnDate
                                    } else {
                                        SlotOneColors.HairlineStrong.copy(alpha = 0.7f)
                                    },
                                ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AcademicDayCard(
    info: AcademicDayInfo,
    activeClassCount: Int,
    onJumpToDate: () -> Unit,
    onEditDay: () -> Unit,
) {
    val tone = info.kind.tone(info.isTimetableSwap)
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val date = remember(info.date) { LocalDate.parse(info.date) }
            Column(Modifier.padding(end = 12.dp).width(48.dp).clip(RoundedCornerShape(11.dp))
                .background(SlotOneColors.Surface), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(date.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH).uppercase(),
                    Modifier.fillMaxWidth().background(SlotOneColors.DateFill).padding(vertical = 2.dp),
                    color = SlotOneColors.OnDate, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold,
                    fontSize = 10.sp, lineHeight = 13.sp, letterSpacing = .7.sp)
                Text(date.dayOfMonth.toString(), Modifier.padding(vertical = 3.dp),
                    fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold)
            }
            Column(Modifier.weight(1f)) {
                Text(date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH),
                    fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text("${date.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)} ${date.year}",
                    color = SlotOneColors.InkMuted, fontSize = 13.sp)
            }
            TextButton(onClick = onEditDay) { Text(if (info.isCustomOverride) "Edited" else "Edit day") }
        }
        if (info.kind != AcademicDayKind.INSTRUCTIONAL || info.isCustomOverride) {
            Text(info.title, color = tone.fg, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            if (info.subtitle.isNotBlank()) Text(info.subtitle, fontSize = 14.sp, color = SlotOneColors.InkSecondary)
        }
        val detail = listOfNotNull(
            info.instructionalDayNumber?.let { "Day $it of 65" },
            if (info.isTimetableSwap) "${info.followsWeekday?.fullLabel} timetable" else null,
            if (info.isMoonDependent) "Subject to moon sighting" else null,
            if (info.isOptionalExam) "Optional exam" else null,
            info.milestoneNote,
        ).joinToString("  ·  ")
        if (detail.isNotBlank()) Text(detail, fontSize = 14.sp, color = SlotOneColors.InkMuted)
        Text(when (activeClassCount) {
            0 -> "View day"
            1 -> "View 1 class"
            else -> "View $activeClassCount classes"
        }, Modifier.clickable(onClick = onJumpToDate).padding(vertical = 10.dp),
            fontSize = 14.sp, fontWeight = FontWeight.Bold, color = SlotOneColors.Accent)
    }
}

@Composable
private fun SelectedDayScheduleCard(
    sessions: List<ResolvedClassSession>,
    onSelectSession: (ResolvedClassSession) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        SurfaceCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
        ) {
            sessions.forEachIndexed { idx, session ->
                val pal = session.subject.color.palette()
                val timeRange = NitcSlots.getPeriodTimeRange(session.periodId, session.spanPeriods)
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
                        .bounceClick(pressedScale = 0.985f, haptic = true) { onSelectSession(session) }
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(
                        modifier = Modifier.width(44.dp),
                        horizontalAlignment = Alignment.End,
                    ) {
                        Text(
                            text = startTime,
                            fontSize = 11.5.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = SlotOneColors.InkPrimary,
                            style = ComposeTextStyle(fontFeatureSettings = "tnum"),
                            maxLines = 1,
                        )
                        Text(
                            text = endTime,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = SlotOneColors.InkMuted,
                            style = ComposeTextStyle(fontFeatureSettings = "tnum"),
                            maxLines = 1,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .width(3.5.dp)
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
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SlotOneColors.InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (session.subject.instructor.isNotBlank()) {
                            Text(
                                text = session.subject.instructor,
                                fontSize = 11.sp,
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
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(statusDotColor),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(pal.fill)
                                .border(0.75.dp, pal.border, RoundedCornerShape(7.dp))
                                .padding(horizontal = 7.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = if (session.state == SessionState.EXTRA) "EXTRA" else session.slotCode,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = pal.onFill,
                                maxLines = 1,
                            )
                        }
                    }
                }

                if (idx < sessions.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        thickness = 0.55.dp,
                        color = SlotOneColors.Hairline,
                    )
                }
            }
        }
    }
}

@Composable
private fun PlannerTaskGroupCard(
    title: String,
    count: Int,
    titleColor: Color,
    tasks: List<StudentTask>,
    clock: LocalDateTime,
    todayDate: LocalDate,
    tomorrowIso: String,
    subjectById: Map<String, Subject>,
    onToggle: (String) -> Unit,
    onEdit: (StudentTask) -> Unit,
    onReschedule: (String, String?) -> Unit,
    onTapDate: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = titleColor,
            )
            Text(
                text = "$count",
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                color = SlotOneColors.InkMuted,
                style = ComposeTextStyle(fontFeatureSettings = "tnum"),
            )
        }

        Column(Modifier.fillMaxWidth()) {
            tasks.forEachIndexed { idx, task ->
                PlannerTaskRow(
                    task = task,
                    clock = clock,
                    todayDate = todayDate,
                    tomorrowIso = tomorrowIso,
                    subject = task.subjectId?.let { subjectById[it] },
                    showDateChip = !task.dueDate.isNullOrBlank(),
                    onToggle = { onToggle(task.id) },
                    onEdit = { onEdit(task) },
                    onReschedule = { nextDate -> onReschedule(task.id, nextDate) },
                    onTapDate = task.dueDate?.let { iso -> { onTapDate(iso) } },
                )
                if (idx < tasks.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        thickness = 0.55.dp,
                        color = SlotOneColors.Hairline,
                    )
                }
            }
        }
    }
}

@Composable
private fun PlannerTaskRow(
    task: StudentTask,
    clock: LocalDateTime,
    todayDate: LocalDate,
    tomorrowIso: String,
    subject: Subject?,
    showDateChip: Boolean,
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

    val dueLabel = remember(task.dueDate, task.dueTime, task.completed, todayDate) {
        formatTaskDueMeta(task, todayDate)
    }
    val timeOnlyLabel = remember(task.dueTime) { formatDueTimeDisplay(task.dueTime) }

    val dueFg = when {
        task.completed -> SlotOneColors.InkMuted
        isOverdue -> SlotOneColors.Danger
        isDueToday -> SlotOneColors.Accent
        isDueTomorrow -> SlotOneColors.Warning
        else -> SlotOneColors.InkSecondary
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .padding(start = 10.dp, end = 14.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TactileCheckbox(
            checked = task.completed,
            highPriority = task.priority == TaskPriority.HIGH,
            onToggle = onToggle,
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(top = 4.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = task.title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (task.completed) SlotOneColors.InkMuted else SlotOneColors.InkPrimary,
                    textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (!task.completed && task.priority == TaskPriority.HIGH) {
                    Icon(
                        imageVector = Icons.Rounded.Flag,
                        contentDescription = "High priority",
                        tint = SlotOneColors.Warning,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }

            if (task.notes.isNotBlank()) {
                Text(
                    text = task.notes,
                    fontSize = 12.sp,
                    color = SlotOneColors.InkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }


            val due = if (showDateChip && task.dueDate != null) dueLabel else timeOnlyLabel
            val meta = listOfNotNull(
                subject?.let { NitcSlots.getShortSubjectLabel(it.name) },
                task.category.takeIf { it != TaskCategory.GENERAL }?.label,
                task.reminderMinutesBefore?.takeUnless { task.completed }?.let { if (it == 0) "At deadline" else "${it}m early" },
            )
            if (due != null || meta.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (due != null) Text(due, if (onTapDate != null) Modifier.bounceClick(onClick = onTapDate) else Modifier,
                        fontSize = 13.sp, fontWeight = FontWeight.Medium, color = dueFg)
                    if (meta.isNotEmpty()) Text(meta.joinToString("  ·  "), fontSize = 13.sp,
                        color = pal?.onFill ?: SlotOneColors.InkMuted)
                }
            }
        }
        if (!task.completed) {
            var options by remember(task.id) { mutableStateOf(false) }
            Box {
                IconButton(onClick = { options = true }) {
                    Icon(Icons.Rounded.MoreHoriz, "Task options", tint = SlotOneColors.InkMuted)
                }
                DropdownMenu(expanded = options, onDismissRequest = { options = false }) {
                    DropdownMenuItem(text = { Text("Edit task") }, onClick = { options = false; onEdit() })
                    if (task.dueDate != tomorrowIso) DropdownMenuItem(text = { Text("Move to tomorrow") },
                        onClick = { options = false; onReschedule(tomorrowIso) })
                    if (task.dueDate != null) DropdownMenuItem(text = { Text("Remove date") },
                        onClick = { options = false; onReschedule(null) })
                }
            }
        }
    }
}

@Composable
private fun LegendDotItem(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            color = SlotOneColors.InkMuted,
            maxLines = 1,
        )
    }
}

@Composable
private fun LegendPillItem(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .width(12.dp)
                .height(5.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = 0.85f)),
        )
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            color = SlotOneColors.InkMuted,
            maxLines = 1,
        )
    }
}

@Composable
private fun LegendSwapItem(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(
            text = "↪",
            fontSize = 10.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = color,
            maxLines = 1,
        )
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            color = SlotOneColors.InkMuted,
            maxLines = 1,
        )
    }
}

@Composable
private fun LegendDiamondItem(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(5.5.dp)
                .rotate(45f)
                .background(color),
        )
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            color = SlotOneColors.InkMuted,
            maxLines = 1,
        )
    }
}
