@file:OptIn(ExperimentalLayoutApi::class)

package com.nitc.slotone.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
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
import com.nitc.slotone.model.AttendanceRecord
import com.nitc.slotone.model.AttendanceStatus
import com.nitc.slotone.model.CalendarGridCell
import com.nitc.slotone.model.ResolvedClassSession
import com.nitc.slotone.model.ScheduleOverride
import com.nitc.slotone.model.SessionState
import com.nitc.slotone.model.StudentTask
import com.nitc.slotone.model.Subject
import com.nitc.slotone.model.TaskCategory
import com.nitc.slotone.model.TaskPriority
import com.nitc.slotone.ui.components.EmptyStatePlate
import com.nitc.slotone.ui.components.SegmentedPillBar
import com.nitc.slotone.ui.components.StatusPill
import com.nitc.slotone.ui.components.SurfaceCard
import com.nitc.slotone.ui.components.TactileCheckbox
import com.nitc.slotone.ui.components.bounceClick
import com.nitc.slotone.ui.components.currentMinute
import com.nitc.slotone.ui.sheets.TaskEditorSheet
import com.nitc.slotone.ui.sheets.formatDueTimeDisplay
import com.nitc.slotone.ui.sheets.formatTaskDueMeta
import com.nitc.slotone.ui.theme.SlotOneColors
import com.nitc.slotone.ui.theme.palette
import com.nitc.slotone.ui.theme.tone
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

private enum class PlannerTaskFilter(val label: String) {
    ALL("All"),
    OVERDUE("Overdue"),
    UPCOMING("Upcoming"),
    ANYTIME("Anytime"),
    DONE("Done"),
}

/**
 * Unified Calendar & Tasks Planner for NITC Winter Semester 2026–27.
 * Combines a fixed 6-row (42-cell) swipeable month calendar (with leading/trailing muted dates
 * and micro task/event dots), a context-bound 1-second quick-add bar, and a 3-mode
 * Day / Tasks / Key Dates planner lens.
 */
@Composable
fun CalendarScreen(
    subjects: List<Subject>,
    overrides: List<ScheduleOverride>,
    attendance: List<AttendanceRecord>,
    calendarOverrides: List<AcademicCalendarOverride>,
    tasks: List<StudentTask>,
    respectAcademicCalendar: Boolean,
    onJumpToDate: (String) -> Unit,
    onEditCalendarDay: (String) -> Unit,
    onSelectSession: (ResolvedClassSession) -> Unit,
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

    // Sync month swipes -> keep selectedDateIso inside the newly swiped month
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

    var plannerModeIndex by remember { mutableIntStateOf(0) } // 0 = Day, 1 = Tasks, 2 = Key Dates
    var quickTitle by remember { mutableStateOf("") }
    var bindQuickAddToDate by remember { mutableStateOf(true) }
    var taskFilter by remember { mutableStateOf(PlannerTaskFilter.ALL) }
    var completedExpanded by remember { mutableStateOf(false) }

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
    val overdueCount = taskBuckets.overdue.size

    val monthsWithOpenTasks = remember(tasks) {
        tasks.asSequence()
            .filter { !it.completed }
            .mapNotNull { t ->
                t.dueDate?.takeIf { it.isNotBlank() }?.let { iso ->
                    runCatching { YearMonth.from(LocalDate.parse(iso)) }.getOrNull()
                }
            }
            .toSet()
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
        contentPadding = PaddingValues(top = 14.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. Editorial Header
        item(key = "cal_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    val eyebrowText = when {
                        overdueCount > 0 -> "WINTER 2026–27 · $overdueCount OVERDUE"
                        openCount > 0 -> "WINTER 2026–27 · $openCount OPEN"
                        else -> "WINTER 2026–27 · ALL CLEAR"
                    }
                    Text(
                        text = eyebrowText,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.75.sp,
                        color = if (overdueCount > 0) SlotOneColors.Danger else SlotOneColors.InkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${currentMonth.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)} ${currentMonth.year}",
                        fontSize = 25.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.6).sp,
                        color = SlotOneColors.InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (awayFromToday) {
                        Surface(
                            modifier = Modifier
                                .clip(CircleShape)
                                .bounceClick(haptic = true) {
                                    selectDateAndNavigate(todayIso, false)
                                },
                            shape = CircleShape,
                            color = SlotOneColors.AccentSoft,
                            border = BorderStroke(0.75.dp, SlotOneColors.AccentBorder),
                        ) {
                            Text(
                                text = "Today",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SlotOneColors.Accent,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .bounceClick(haptic = true) {
                                openTaskEditorNew(selectedDateIso, "", false)
                            },
                        shape = CircleShape,
                        color = SlotOneColors.Action,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Add task",
                                tint = SlotOneColors.OnAction,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }

        // 2. 8-Month Compact Scrubber (Dec..Jul) with pending task indicator dots
        item(key = "month_scrubber") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                NitcAcademicCalendar.CALENDAR_MONTHS.forEachIndexed { idx, ym ->
                    val active = idx == monthIdx
                    val hasPendingTasks = ym in monthsWithOpenTasks
                    val pillBg by animateColorAsState(
                        targetValue = if (active) SlotOneColors.Action else Color.Transparent,
                        label = "scrubberBg",
                    )
                    val labelColor by animateColorAsState(
                        targetValue = if (active) SlotOneColors.OnAction else SlotOneColors.InkMuted,
                        label = "scrubberFg",
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(pillBg)
                            .bounceClick(haptic = true) {
                                if (!active) {
                                    scope.launch { monthPagerState.animateScrollToPage(idx) }
                                }
                            }
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = ym.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH),
                            fontSize = 10.5.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            color = labelColor,
                            maxLines = 1,
                        )
                        Box(
                            modifier = Modifier
                                .size(3.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        !hasPendingTasks -> Color.Transparent
                                        active -> SlotOneColors.OnAction.copy(alpha = 0.85f)
                                        else -> SlotOneColors.Accent
                                    },
                                ),
                        )
                    }
                }
            }
        }

        // 3. Fixed 6-Row (42-Cell) Swipeable Month Grid
        item(key = "cal_grid_pager") {
            HorizontalPager(
                state = monthPagerState,
                contentPadding = PaddingValues(horizontal = 18.dp),
                pageSpacing = 14.dp,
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
                    shape = RoundedCornerShape(22.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        // Weekday header row
                        Row(modifier = Modifier.fillMaxWidth()) {
                            listOf("M", "T", "W", "T", "F", "S", "S").forEachIndexed { idx, label ->
                                Text(
                                    text = label,
                                    modifier = Modifier.weight(1f),
                                    textAlign = TextAlign.Center,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (idx >= 5) {
                                        SlotOneColors.InkMuted.copy(alpha = 0.65f)
                                    } else {
                                        SlotOneColors.InkMuted
                                    },
                                )
                            }
                        }

                        // Fixed 6 rows x 7 columns = 42 cells (zero height jumping between months!)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (row in 0 until 6) {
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
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                selectDateAndNavigate(cell.dateIso, false)
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(1f),
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(1.dp))
                        // Compact legend strip
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            LegendDot("Holiday", SlotOneColors.Danger)
                            LegendDot("Exam", SlotOneColors.Exam)
                            LegendDot("Fri TT", SlotOneColors.Accent)
                            LegendDot("Ragam", SlotOneColors.Fest)
                            LegendDot("Task", SlotOneColors.Accent, hollowRing = false)
                        }
                    }
                }
            }
        }

        // 4. Context-Bound 1-Second Quick-Add Bar
        item(key = "quick_add_bar") {
            val boundChipLabel = when {
                !bindQuickAddToDate -> "Anytime"
                selectedDateIso == todayIso -> "Today"
                selectedDateIso == tomorrowIso -> "Tomorrow"
                else -> TimetableEngine.formatShortDate(selectedDateIso)
            }
            val placeholderText = if (bindQuickAddToDate) {
                val datePhrase = if (selectedDateIso == todayIso) "Today" else TimetableEngine.formatShortDate(selectedDateIso)
                "Add task for $datePhrase…"
            } else {
                "Add Anytime task…"
            }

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
                    // Tappable date-binding chip (Selected Date <-> Anytime)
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

                    // Inline 1-second input field
                    Box(modifier = Modifier.weight(1f)) {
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

                    // Tune button -> opens full TaskEditorSheet pre-filled with typed title + boundDate
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(SlotOneColors.SurfaceMuted)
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

                    // Circular quick-submit button
                    val hasDraft = quickTitle.isNotBlank()
                    val sendBg by animateColorAsState(
                        targetValue = if (hasDraft) SlotOneColors.Action else SlotOneColors.SurfaceMuted,
                        label = "quickSendBg",
                    )
                    val sendFg by animateColorAsState(
                        targetValue = if (hasDraft) SlotOneColors.OnAction else SlotOneColors.InkMuted,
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

        // 5. Unified Planner Switcher (Day | Tasks (N) | Key Dates)
        item(key = "planner_switcher") {
            SegmentedPillBar(
                items = listOf(
                    "Day",
                    "Tasks ($openCount)",
                    "Key Dates",
                ),
                selectedIndex = plannerModeIndex,
                onSelect = { plannerModeIndex = it },
                modifier = Modifier.padding(horizontal = 18.dp),
            )
        }

        // 6. Active Mode Content
        when (plannerModeIndex) {
            // ======================== DAY MODE ========================
            0 -> {
                // 6A. Academic Day Card
                item(key = "day_academic_card") {
                    AnimatedContent(
                        targetState = selectedDayInfo,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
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

                // 6B. Compact Horizontal Classes Strip (when active sessions > 0)
                if (activeSelectedSessions.isNotEmpty()) {
                    item(key = "day_classes_strip") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "CLASSES · ${TimetableEngine.formatShortDate(selectedDateIso).uppercase()}",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.75.sp,
                                    color = SlotOneColors.InkMuted,
                                )
                                Text(
                                    text = "${activeSelectedSessions.size} ${if (activeSelectedSessions.size == 1) "session" else "sessions"}",
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = SlotOneColors.InkMuted,
                                )
                            }

                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 18.dp),
                                horizontalArrangement = Arrangement.spacedBy(9.dp),
                            ) {
                                items(
                                    items = activeSelectedSessions,
                                    key = { it.instanceId },
                                ) { session ->
                                    CompactClassMiniCard(
                                        session = session,
                                        onClick = { onSelectSession(session) },
                                    )
                                }
                            }
                        }
                    }
                }

                // 6C. Selected-Date Tasks Card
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
                            val dayLabel = when (selectedDateIso) {
                                todayIso -> "TODAY"
                                tomorrowIso -> "TOMORROW"
                                else -> TimetableEngine.formatShortDate(selectedDateIso).uppercase()
                            }
                            Text(
                                text = "TASKS DUE · $dayLabel",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.75.sp,
                                color = SlotOneColors.InkMuted,
                            )
                            Surface(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .bounceClick(haptic = true) {
                                        openTaskEditorNew(selectedDateIso, "", false)
                                    },
                                shape = CircleShape,
                                color = SlotOneColors.SurfaceMuted,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        tint = SlotOneColors.InkPrimary,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Text(
                                        text = "Add",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = SlotOneColors.InkPrimary,
                                    )
                                }
                            }
                        }

                        if (selectedDateTasks.isEmpty()) {
                            val emptyLabel = if (selectedDateIso == todayIso) {
                                "today"
                            } else {
                                "on ${TimetableEngine.formatShortDate(selectedDateIso)}"
                            }
                            EmptyStatePlate(
                                icon = Icons.Rounded.TaskAlt,
                                title = "No tasks due $emptyLabel",
                                subtitle = "Use the quick-add bar above or tap Add to schedule a deadline with notes.",
                                ctaLabel = "Add Task",
                                onCta = { openTaskEditorNew(selectedDateIso, "", false) },
                            )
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

            // ======================== TASKS MODE ========================
            1 -> {
                // Filter pills row
                item(key = "tasks_filter_row") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        PlannerTaskFilter.entries.forEach { f ->
                            val count = when (f) {
                                PlannerTaskFilter.ALL -> openCount
                                PlannerTaskFilter.OVERDUE -> taskBuckets.overdue.size
                                PlannerTaskFilter.UPCOMING -> taskBuckets.today.size + taskBuckets.upcoming.size
                                PlannerTaskFilter.ANYTIME -> taskBuckets.anytime.size
                                PlannerTaskFilter.DONE -> taskBuckets.completed.size
                            }
                            val active = taskFilter == f
                            val isOverdueAlert = f == PlannerTaskFilter.OVERDUE && count > 0
                            val bg by animateColorAsState(
                                targetValue = when {
                                    active && isOverdueAlert -> SlotOneColors.Danger
                                    active -> SlotOneColors.Action
                                    isOverdueAlert -> SlotOneColors.DangerSoft
                                    else -> SlotOneColors.Surface
                                },
                                label = "taskFilterBg",
                            )
                            val fg by animateColorAsState(
                                targetValue = when {
                                    active && isOverdueAlert -> Color.White
                                    active -> SlotOneColors.OnAction
                                    isOverdueAlert -> SlotOneColors.Danger
                                    else -> SlotOneColors.InkSecondary
                                },
                                label = "taskFilterFg",
                            )
                            val borderColor = when {
                                active && isOverdueAlert -> SlotOneColors.Danger
                                active -> SlotOneColors.Action
                                isOverdueAlert -> SlotOneColors.DangerBorder
                                else -> SlotOneColors.Hairline
                            }
                            Surface(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .bounceClick(haptic = true) { taskFilter = f },
                                shape = CircleShape,
                                color = bg,
                                border = BorderStroke(0.75.dp, borderColor),
                            ) {
                                Text(
                                    text = if (count > 0) "${f.label} · $count" else f.label,
                                    fontSize = 12.sp,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                    color = fg,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                )
                            }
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
                            PlannerTaskFilter.ANYTIME -> "No anytime tasks" to "Tap the date chip in the quick-add bar to add an undated task."
                            PlannerTaskFilter.DONE -> "No completed tasks yet" to "Check off tasks as you finish them and they'll appear here."
                            PlannerTaskFilter.ALL -> "Nothing on your plate" to "Type in the quick-add bar above or tap + to add a task."
                        }
                        EmptyStatePlate(
                            icon = Icons.Rounded.TaskAlt,
                            title = emptyTitle,
                            subtitle = emptySub,
                            ctaLabel = if (taskFilter != PlannerTaskFilter.DONE && taskFilter != PlannerTaskFilter.OVERDUE) "New Task" else null,
                            onCta = if (taskFilter != PlannerTaskFilter.DONE && taskFilter != PlannerTaskFilter.OVERDUE) {
                                {
                                    val defaultDue = if (taskFilter == PlannerTaskFilter.ANYTIME) null else selectedDateIso
                                    openTaskEditorNew(defaultDue, "", false)
                                }
                            } else {
                                null
                            },
                            modifier = Modifier.padding(horizontal = 18.dp),
                        )
                    }
                }

                // Collapsible Completed section (shown on ALL and expanded on DONE)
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

            // ======================== KEY DATES MODE ========================
            else -> {
                item(key = "key_dates_list") {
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
                            Text(
                                text = "NITC Winter 2026–27 Milestones",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = SlotOneColors.InkPrimary,
                            )
                            Text(
                                text = "${NitcAcademicCalendar.OFFICIAL_MILESTONES.size}",
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                                color = SlotOneColors.InkMuted,
                            )
                        }
                        HorizontalDivider(thickness = 0.6.dp, color = SlotOneColors.Hairline)

                        NitcAcademicCalendar.OFFICIAL_MILESTONES.forEachIndexed { idx, milestone ->
                            val isSwap = milestone.title.contains("Friday's")
                            val tone = milestone.category.tone(isSwap = isSwap)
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
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(tone.dot),
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(1.dp),
                                ) {
                                    Text(
                                        text = milestone.title,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = SlotOneColors.InkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (milestone.detail.isNotBlank()) {
                                        Text(
                                            text = milestone.detail,
                                            fontSize = 11.sp,
                                            color = SlotOneColors.InkMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                StatusPill(
                                    text = dateRangeLabel,
                                    bg = tone.bg,
                                    fg = tone.fg,
                                    mono = true,
                                )
                            }
                            if (idx < NitcAcademicCalendar.OFFICIAL_MILESTONES.lastIndex) {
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
private fun CalendarMonthCell(
    cell: CalendarGridCell,
    isSelected: Boolean,
    isToday: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val info = cell.academicDay
    val isSpecialEvent = info.isTimetableSwap ||
        (info.kind != AcademicDayKind.INSTRUCTIONAL &&
            info.kind != AcademicDayKind.WEEKEND &&
            info.kind != AcademicDayKind.BREAK)
    val tone = info.kind.tone(isSwap = info.isTimetableSwap)
    val shape = RoundedCornerShape(13.dp)

    val bg = when {
        isSelected -> SlotOneColors.Action
        isToday && cell.inCurrentMonth -> SlotOneColors.AccentSoft
        isSpecialEvent && cell.inCurrentMonth -> tone.bg
        else -> Color.Transparent
    }

    val textColor = when {
        isSelected -> SlotOneColors.OnAction
        !cell.inCurrentMonth -> SlotOneColors.InkMuted.copy(alpha = 0.42f)
        isToday -> SlotOneColors.Accent
        isSpecialEvent -> tone.fg
        info.kind == AcademicDayKind.WEEKEND || info.kind == AcademicDayKind.BREAK ->
            SlotOneColors.InkMuted.copy(alpha = 0.72f)
        else -> SlotOneColors.InkPrimary
    }

    // Collect up to 3 semantic micro-dots for the bottom row
    val dots = ArrayList<Color>(3)
    if (cell.hasOverdueTask) {
        dots.add(SlotOneColors.Danger)
    }
    if (cell.openTaskCount > 0 && (!cell.hasOverdueTask || cell.openTaskCount > 1)) {
        dots.add(if (isSelected) SlotOneColors.OnAction.copy(alpha = 0.90f) else SlotOneColors.Accent)
    }
    if (isSpecialEvent && !info.isTimetableSwap && dots.size < 3) {
        dots.add(if (isSelected) SlotOneColors.OnAction.copy(alpha = 0.75f) else tone.dot)
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .then(
                if (isToday && !isSelected) {
                    Modifier.border(
                        width = 1.4.dp,
                        color = if (cell.inCurrentMonth) SlotOneColors.Accent else SlotOneColors.Accent.copy(alpha = 0.45f),
                        shape = shape,
                    )
                } else {
                    Modifier
                },
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        // Subtle corner dot if user customized this academic day
        if (info.isCustomOverride) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 4.dp, end = 4.dp)
                    .size(3.5.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            isSelected -> SlotOneColors.OnAction.copy(alpha = 0.8f)
                            cell.inCurrentMonth -> SlotOneColors.Accent
                            else -> SlotOneColors.Accent.copy(alpha = 0.45f)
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
                fontSize = 12.5.sp,
                fontWeight = if (isSelected || (isToday && cell.inCurrentMonth) || (isSpecialEvent && cell.inCurrentMonth)) {
                    FontWeight.Bold
                } else {
                    FontWeight.Medium
                },
                color = textColor,
                lineHeight = 14.sp,
            )

            // Fixed-height indicator row keeps numbers evenly aligned across all 42 cells
            Box(
                modifier = Modifier.height(8.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (info.isTimetableSwap && cell.inCurrentMonth && dots.isEmpty()) {
                    Text(
                        text = "FRI",
                        fontSize = 6.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isSelected) SlotOneColors.OnAction.copy(alpha = 0.85f) else SlotOneColors.Accent,
                        lineHeight = 7.sp,
                    )
                } else if (info.isTimetableSwap && cell.inCurrentMonth) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "FRI",
                            fontSize = 6.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isSelected) SlotOneColors.OnAction.copy(alpha = 0.85f) else SlotOneColors.Accent,
                            lineHeight = 7.sp,
                        )
                        Box(
                            modifier = Modifier
                                .size(3.5.dp)
                                .clip(CircleShape)
                                .background(dots.first()),
                        )
                    }
                } else if (dots.isNotEmpty()) {
                    val dotAlpha = if (!cell.inCurrentMonth && !isSelected) 0.45f else 1f
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        dots.take(3).forEach { color ->
                            Box(
                                modifier = Modifier
                                    .size(4.dp)
                                    .clip(CircleShape)
                                    .background(color.copy(alpha = color.alpha * dotAlpha)),
                            )
                        }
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
    val tone = info.kind.tone(isSwap = info.isTimetableSwap)
    SurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = TimetableEngine.formatFullDate(info.date),
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = SlotOneColors.InkMuted,
                    )
                    Text(
                        text = info.title,
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.2).sp,
                        color = SlotOneColors.InkPrimary,
                    )
                    if (info.subtitle.isNotBlank()) {
                        Text(
                            text = info.subtitle,
                            fontSize = 12.sp,
                            color = SlotOneColors.InkSecondary,
                            lineHeight = 16.sp,
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                StatusPill(
                    text = when {
                        info.isTimetableSwap && info.followsWeekday != null -> "${info.followsWeekday.name} TT"
                        info.instructionalDayNumber != null -> "Day ${info.instructionalDayNumber}"
                        else -> info.kind.label
                    },
                    bg = tone.bg,
                    fg = tone.fg,
                    mono = true,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .bounceClick(haptic = true, onClick = onJumpToDate),
                    shape = RoundedCornerShape(14.dp),
                    color = SlotOneColors.Action,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (activeClassCount > 0) {
                                "Open in Today ($activeClassCount ${if (activeClassCount == 1) "class" else "classes"})"
                            } else {
                                "Open in Today"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SlotOneColors.OnAction,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = SlotOneColors.OnAction,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .bounceClick(haptic = true, onClick = onEditDay),
                    shape = RoundedCornerShape(14.dp),
                    color = SlotOneColors.SurfaceMuted,
                    border = BorderStroke(0.75.dp, SlotOneColors.Hairline),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EditCalendar,
                            contentDescription = "Edit day",
                            tint = SlotOneColors.InkPrimary,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = if (info.isCustomOverride) "Edited" else "Edit Day",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SlotOneColors.InkPrimary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactClassMiniCard(
    session: ResolvedClassSession,
    onClick: () -> Unit,
) {
    val pal = session.subject.color.palette()
    val statusDotColor = when (session.attendance?.status) {
        AttendanceStatus.PRESENT -> SlotOneColors.Safe
        AttendanceStatus.ABSENT -> SlotOneColors.Danger
        AttendanceStatus.NOT_TAKEN -> SlotOneColors.Warning
        else -> null
    }

    SurfaceCard(
        modifier = Modifier
            .widthIn(min = 124.dp, max = 188.dp)
            .clip(RoundedCornerShape(16.dp))
            .bounceClick(haptic = true, onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        backgroundColor = pal.soft,
        borderColor = pal.accent.copy(alpha = 0.25f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(3.5.dp)
                    .height(30.dp)
                    .clip(CircleShape)
                    .background(pal.accent),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = session.periodId.startTime,
                        fontSize = 10.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = pal.onFill.copy(alpha = 0.8f),
                    )
                    Text(
                        text = if (session.state == SessionState.EXTRA) "EXTRA" else session.slotCode,
                        fontSize = 9.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        color = pal.accent,
                    )
                    if (statusDotColor != null) {
                        Box(
                            modifier = Modifier
                                .size(5.5.dp)
                                .clip(CircleShape)
                                .background(statusDotColor),
                        )
                    }
                }
                Text(
                    text = session.subject.name,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SlotOneColors.InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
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
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                color = titleColor,
            )
            Text(
                text = "$count",
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                color = SlotOneColors.InkMuted,
            )
        }

        SurfaceCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
        ) {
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
                        thickness = 0.5.dp,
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

    val (dueBg, dueFg) = when {
        task.completed -> SlotOneColors.SurfaceMuted to SlotOneColors.InkMuted
        isOverdue -> SlotOneColors.DangerSoft to SlotOneColors.Danger
        isDueToday -> SlotOneColors.AccentSoft to SlotOneColors.Accent
        isDueTomorrow -> SlotOneColors.WarningSoft to SlotOneColors.Warning
        else -> SlotOneColors.SurfaceMuted to SlotOneColors.InkSecondary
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
                    fontSize = 14.sp,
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

            val showQuickTomorrow = !task.completed && task.dueDate != tomorrowIso && (isOverdue || isDueToday || task.dueDate == null)
            val showQuickAnytime = !task.completed && task.dueDate != null

            val hasAnyPills = (showDateChip && !task.dueDate.isNullOrBlank()) ||
                (!showDateChip && timeOnlyLabel != null) ||
                (task.reminderMinutesBefore != null && !task.completed) ||
                subject != null ||
                task.category != TaskCategory.GENERAL ||
                showQuickTomorrow ||
                showQuickAnytime

            if (hasAnyPills) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    if (showDateChip && !task.dueDate.isNullOrBlank()) {
                        StatusPill(
                            text = dueLabel,
                            bg = dueBg,
                            fg = dueFg,
                            mono = true,
                            modifier = if (onTapDate != null) {
                                Modifier.bounceClick(haptic = true, onClick = onTapDate)
                            } else {
                                Modifier
                            },
                        )
                    } else if (!showDateChip && timeOnlyLabel != null) {
                        StatusPill(
                            text = timeOnlyLabel,
                            bg = dueBg,
                            fg = dueFg,
                            mono = true,
                        )
                    }

                    if (task.reminderMinutesBefore != null && !task.completed) {
                        StatusPill(
                            text = if (task.reminderMinutesBefore == 0) "At deadline" else "${task.reminderMinutesBefore}m early",
                            bg = SlotOneColors.AccentSoft,
                            fg = SlotOneColors.Accent,
                        )
                    }

                    if (subject != null && pal != null) {
                        StatusPill(
                            text = NitcSlots.getShortSubjectLabel(subject.name),
                            bg = pal.fill,
                            fg = pal.onFill,
                        )
                    }

                    if (task.category != TaskCategory.GENERAL) {
                        StatusPill(
                            text = task.category.label,
                            bg = SlotOneColors.SurfaceMuted,
                            fg = SlotOneColors.InkSecondary,
                        )
                    }

                    // Crisp 1-tap reschedule chip
                    if (showQuickTomorrow) {
                        StatusPill(
                            text = "→ Tomorrow",
                            bg = SlotOneColors.Surface,
                            fg = SlotOneColors.InkSecondary,
                            border = SlotOneColors.HairlineStrong,
                            modifier = Modifier.bounceClick(haptic = true) {
                                onReschedule(tomorrowIso)
                            },
                        )
                    }
                    if (showQuickAnytime && (isOverdue || !showQuickTomorrow)) {
                        StatusPill(
                            text = "→ Anytime",
                            bg = SlotOneColors.Surface,
                            fg = SlotOneColors.InkMuted,
                            border = SlotOneColors.Hairline,
                            modifier = Modifier.bounceClick(haptic = true) {
                                onReschedule(null)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(
    label: String,
    color: Color,
    hollowRing: Boolean = false,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(5.5.dp)
                .clip(CircleShape)
                .then(
                    if (hollowRing) {
                        Modifier.border(1.2.dp, color, CircleShape)
                    } else {
                        Modifier.background(color)
                    },
                ),
        )
        Text(
            text = label,
            fontSize = 10.sp,
            color = SlotOneColors.InkMuted,
            maxLines = 1,
        )
    }
}
