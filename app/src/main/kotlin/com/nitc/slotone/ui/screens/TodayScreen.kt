@file:OptIn(ExperimentalLayoutApi::class)

package com.nitc.slotone.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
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
import com.nitc.slotone.model.OverrideType
import com.nitc.slotone.model.PeriodId
import com.nitc.slotone.model.ResolvedClassSession
import com.nitc.slotone.model.ScheduleOverride
import com.nitc.slotone.model.SessionState
import com.nitc.slotone.model.StudentTask
import com.nitc.slotone.model.Subject
import com.nitc.slotone.model.TaskPriority
import com.nitc.slotone.ui.components.LivePulseDot
import com.nitc.slotone.ui.components.TactileCheckbox
import com.nitc.slotone.ui.components.bounceClick
import com.nitc.slotone.ui.components.currentMinute
import com.nitc.slotone.ui.sheets.formatTaskDueMeta
import com.nitc.slotone.ui.theme.SlotOneColors
import com.nitc.slotone.ui.theme.palette
import com.nitc.slotone.ui.theme.tone
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop

private const val DAY_PAGER_CENTER = 500
private data class WeekStripDay(
    val iso: String,
    val dayNumber: Int,
    val info: AcademicDayInfo,
)

private sealed interface AgendaGap {
    data class FreePeriods(val periods: List<PeriodId>) : AgendaGap
    data class Lunch(val hint: String?) : AgendaGap
}

@Composable
fun TodayScreen(
    subjects: List<Subject>,
    overrides: List<ScheduleOverride>,
    attendance: List<AttendanceRecord>,
    calendarOverrides: List<AcademicCalendarOverride>,
    tasks: List<StudentTask>,
    respectAcademicCalendar: Boolean,
    selectedDate: String,
    mondayIso: String,
    onShiftWeek: (Long) -> Unit,
    onJumpToDate: (String) -> Unit,
    onSelectDateInWeek: (String) -> Unit,
    onSelectSession: (ResolvedClassSession) -> Unit,
    onQuickMarkAttendance: (ResolvedClassSession, AttendanceStatus) -> Unit,
    onRestoreSession: (String, String, String, PeriodId) -> Unit,
    onOpenExtraClass: (dateIso: String, period: PeriodId?) -> Unit,
    onOpenAddSubject: () -> Unit,
    onOpenAcademicDayDetail: (AcademicDayInfo) -> Unit,
    onToggleTask: (String) -> Unit,
    onOpenTasksTab: () -> Unit,
    onMarkAllPresent: (List<ResolvedClassSession>) -> Unit = {},
    busHint: String? = null,
    lunchHint: String? = null,
    onOpenBusTool: () -> Unit = {},
    onOpenMessTool: () -> Unit = {},
) {
    val clock = currentMinute()
    val todayIso = clock.toLocalDate().toString()
    val todayDate = remember(todayIso) { LocalDate.parse(todayIso) }
    val tomorrowIso = remember(todayDate) { todayDate.plusDays(1).toString() }
    val nowMinutes = clock.hour * 60 + clock.minute
    val haptic = LocalHapticFeedback.current

    val subjectsById = remember(subjects) { subjects.associateBy { it.id } }

    val activeOverrides = remember(overrides, subjects, calendarOverrides, respectAcademicCalendar) {
        overrides.filter { ov ->
            ov.type == OverrideType.EXTRA ||
                (ov.type == OverrideType.CANCEL && TimetableEngine.isCancelOverrideApplicable(
                    ov = ov,
                    subjects = subjects,
                    calendarOverrides = calendarOverrides,
                    respectAcademicCalendar = respectAcademicCalendar,
                ))
        }
    }

    val initialPage = remember(selectedDate, todayDate) {
        val diff = ChronoUnit.DAYS.between(todayDate, LocalDate.parse(selectedDate)).toInt()
        (DAY_PAGER_CENTER + diff).coerceIn(0, DAY_PAGER_CENTER * 2)
    }
    val dayPagerState = rememberPagerState(
        initialPage = initialPage,
        pageCount = { DAY_PAGER_CENTER * 2 + 1 },
    )

    val currentDate by rememberUpdatedState(selectedDate)
    LaunchedEffect(dayPagerState, todayDate) {
        snapshotFlow { dayPagerState.settledPage }
            .distinctUntilChanged()
            .drop(1)
            .collect { page ->
                val iso = todayDate.plusDays((page - DAY_PAGER_CENTER).toLong()).toString()
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                if (iso != currentDate) {
                    onJumpToDate(iso)
                }
            }
    }

    LaunchedEffect(selectedDate, todayDate) {
        val diff = ChronoUnit.DAYS.between(todayDate, LocalDate.parse(selectedDate)).toInt()
        val targetPage = (DAY_PAGER_CENTER + diff).coerceIn(0, DAY_PAGER_CENTER * 2)
        if (dayPagerState.currentPage != targetPage && !dayPagerState.isScrollInProgress) {
            dayPagerState.animateScrollToPage(targetPage)
        }
    }

    val weekStripDays = remember(mondayIso, calendarOverrides, respectAcademicCalendar) {
        (0L..6L).map { offset ->
            val iso = TimetableEngine.addDaysIso(mondayIso, offset)
            WeekStripDay(
                iso = iso,
                dayNumber = iso.takeLast(2).toInt(),
                info = NitcAcademicCalendar.resolveDay(iso, calendarOverrides, respectAcademicCalendar),
            )
        }
    }

    val todaySessions = remember(
        todayIso,
        subjects,
        activeOverrides,
        attendance,
        calendarOverrides,
        respectAcademicCalendar,
    ) {
        TimetableEngine.resolveSessionsForDate(
            dateStr = todayIso,
            subjects = subjects,
            overrides = activeOverrides,
            attendanceRecords = attendance,
            calendarOverrides = calendarOverrides,
            respectAcademicCalendar = respectAcademicCalendar,
        )
    }

    val todayActiveSessions = remember(todaySessions) {
        todaySessions.filter { it.state != SessionState.CANCELED }
    }

    val ongoingSession = remember(todayActiveSessions, nowMinutes) {
        todayActiveSessions.firstOrNull { s ->
            val start = s.periodId.startMinutes
            val end = NitcSlots.getCoveredPeriods(s.periodId, s.spanPeriods).last().endMinutes
            nowMinutes in start until end
        }
    }

    val nextUpSession = remember(todayActiveSessions, nowMinutes) {
        todayActiveSessions.firstOrNull { it.periodId.startMinutes > nowMinutes }
    }

    val allTodayClassesDone = remember(todayActiveSessions, ongoingSession, nextUpSession) {
        todayActiveSessions.isNotEmpty() && ongoingSession == null && nextUpSession == null
    }

    val tomorrowPreview = remember(
        tomorrowIso,
        subjects,
        activeOverrides,
        calendarOverrides,
        respectAcademicCalendar,
        allTodayClassesDone,
    ) {
        if (!allTodayClassesDone) {
            null
        } else {
            val info = NitcAcademicCalendar.resolveDay(tomorrowIso, calendarOverrides, respectAcademicCalendar)
            val firstClass = TimetableEngine.resolveSessionsForDate(
                dateStr = tomorrowIso,
                subjects = subjects,
                overrides = activeOverrides,
                attendanceRecords = emptyList(),
                calendarOverrides = calendarOverrides,
                respectAcademicCalendar = respectAcademicCalendar,
            ).firstOrNull { it.state != SessionState.CANCELED }
            info to firstClass
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 2.dp, bottom = 24.dp),
    ) {
        item(key = "week_strip") {
            WeekDayStrip(
                days = weekStripDays,
                selectedDate = selectedDate,
                todayIso = todayIso,
                onSelectDay = onSelectDateInWeek,
                onShiftWeek = onShiftWeek,
            )
        }

        item(key = "day_pager") {
            HorizontalPager(
                state = dayPagerState,
                contentPadding = PaddingValues(horizontal = 20.dp),
                pageSpacing = 20.dp,
                beyondViewportPageCount = 0,
                verticalAlignment = Alignment.Top,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
            ) { page ->
                val pageIso = remember(page, todayDate) {
                    todayDate.plusDays((page - DAY_PAGER_CENTER).toLong()).toString()
                }
                val pageDayInfo = remember(pageIso, calendarOverrides, respectAcademicCalendar) {
                    NitcAcademicCalendar.resolveDay(pageIso, calendarOverrides, respectAcademicCalendar)
                }
                val pageSessions = remember(
                    pageIso,
                    todayIso,
                    subjects,
                    activeOverrides,
                    attendance,
                    calendarOverrides,
                    respectAcademicCalendar,
                ) {
                    if (pageIso == todayIso) todaySessions else TimetableEngine.resolveSessionsForDate(
                        dateStr = pageIso,
                        subjects = subjects,
                        overrides = activeOverrides,
                        attendanceRecords = attendance,
                        calendarOverrides = calendarOverrides,
                        respectAcademicCalendar = respectAcademicCalendar,
                    )
                }
                val pageSummary = remember(pageIso, pageSessions, tasks) {
                    TimetableEngine.computeDaySummary(pageIso, pageSessions, tasks)
                }
                val occupiedSet = remember(pageSessions) {
                    periodOccupancy(pageSessions).keys
                }
                val freePeriodsForDay = remember(occupiedSet) {
                    NitcSlots.ALL_PERIODS.filter { it !in occupiedSet }
                }
                val unmarkedActive = remember(pageSessions) {
                    pageSessions.filter { it.state != SessionState.CANCELED && it.attendance == null }
                }
                val pageTasks = remember(tasks, pageIso, todayIso, clock) {
                    val relevant = tasks.filter { task ->
                        if (task.completed || task.dueDate.isNullOrBlank()) return@filter false
                        if (pageIso == todayIso) task.dueDate <= todayIso else task.dueDate == pageIso
                    }
                    relevant.sortedWith(
                        compareBy<StudentTask>(
                            {
                                val dl = TaskTimes.deadline(it.dueDate, it.dueTime)
                                if (dl != null && dl.isBefore(clock)) 0 else 1
                            },
                            { if (it.priority == TaskPriority.HIGH) 0 else 1 },
                            { TaskTimes.deadline(it.dueDate, it.dueTime) ?: LocalDateTime.MAX },
                        ).thenByDescending { it.createdAt },
                    )
                }

                val isTodayPage = pageIso == todayIso
                val showEventNote = pageDayInfo.isTimetableSwap ||
                    pageDayInfo.isCustomOverride ||
                    (pageDayInfo.kind != AcademicDayKind.INSTRUCTIONAL &&
                        pageDayInfo.kind != AcademicDayKind.WEEKEND)

                var periodChooserOpen by remember(pageIso) { mutableStateOf(false) }

                Column(modifier = Modifier.fillMaxWidth()) {
                    if (showEventNote) {
                        AcademicEventNotice(
                            dayInfo = pageDayInfo,
                            onClick = { onOpenAcademicDayDetail(pageDayInfo) },
                        )
                        Spacer(Modifier.height(10.dp))
                    }

                    when {
                        subjects.isEmpty() -> EmptyTimetableInvitation(onAdd = onOpenAddSubject)
                        pageSessions.isEmpty() -> FreeDay(onAdd = { onOpenExtraClass(pageIso, null) })
                        else -> {
                            ScheduleSummaryBar(
                                dayNumber = pageDayInfo.instructionalDayNumber,
                                activeCount = pageSummary.activeClasses,
                                canceledCount = pageSummary.canceledClasses,
                                totalMinutes = pageSummary.totalClassMinutes,
                                canMarkAll = unmarkedActive.size >= 2 && pageIso <= todayIso,
                                chooserOpen = periodChooserOpen,
                                onMarkAll = { onMarkAllPresent(unmarkedActive) },
                                onClickExtra = {
                                    if (freePeriodsForDay.isEmpty()) {
                                        onOpenExtraClass(pageIso, null)
                                    } else {
                                        periodChooserOpen = !periodChooserOpen
                                    }
                                },
                            )

                            if (periodChooserOpen && freePeriodsForDay.isNotEmpty()) {
                                FreePeriodChooser(
                                    freePeriods = freePeriodsForDay,
                                    onSelectPeriod = { period ->
                                        periodChooserOpen = false
                                        onOpenExtraClass(pageIso, period)
                                    },
                                    onAnySlot = {
                                        periodChooserOpen = false
                                        onOpenExtraClass(pageIso, null)
                                    },
                                )
                            }

                            if (isTodayPage && !busHint.isNullOrBlank() && ongoingSession == null && nextUpSession != null) {
                                CommuteHintRow(hint = busHint, onClick = onOpenBusTool)
                            }

                            Spacer(Modifier.height(6.dp))

                            // Start with the current/next class on today; keep earlier classes below for late marking.
                            val focusSession = if (isTodayPage) ongoingSession ?: nextUpSession else null
                            val splitIndex = remember(pageSessions, focusSession) {
                                if (focusSession == null) 0
                                else pageSessions.indexOfFirst { it.instanceId == focusSession.instanceId }
                                    .coerceAtLeast(0)
                            }
                            val primarySessions = remember(pageSessions, splitIndex) {
                                if (splitIndex == 0) pageSessions else pageSessions.drop(splitIndex)
                            }
                            val earlierSessions = remember(pageSessions, splitIndex) {
                                if (splitIndex == 0) emptyList() else pageSessions.take(splitIndex)
                            }

                            AgendaSection(
                                sessions = primarySessions,
                                featuredSession = focusSession,
                                ongoingSession = if (isTodayPage) ongoingSession else null,
                                nextUpSession = if (isTodayPage && ongoingSession == null) nextUpSession else null,
                                nowMinutes = nowMinutes,
                                showGaps = true,
                                occupiedPeriods = occupiedSet,
                                lunchHint = if (isTodayPage) lunchHint else null,
                                onSelectSession = onSelectSession,
                                onQuickMark = onQuickMarkAttendance,
                                onRestoreSession = onRestoreSession,
                                onAddExtraAtPeriod = { period -> onOpenExtraClass(pageIso, period) },
                                onOpenMessTool = onOpenMessTool,
                            )

                            if (earlierSessions.isNotEmpty()) {
                                Spacer(Modifier.height(18.dp))
                                Text(
                                    text = "Earlier today",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SlotOneColors.InkMuted,
                                    modifier = Modifier
                                        .padding(bottom = 4.dp)
                                        .semantics { heading() },
                                )
                                AgendaSection(
                                    sessions = earlierSessions,
                                    featuredSession = null,
                                    ongoingSession = null,
                                    nextUpSession = null,
                                    nowMinutes = nowMinutes,
                                    showGaps = false,
                                    occupiedPeriods = occupiedSet,
                                    lunchHint = null,
                                    onSelectSession = onSelectSession,
                                    onQuickMark = onQuickMarkAttendance,
                                    onRestoreSession = onRestoreSession,
                                    onAddExtraAtPeriod = { period -> onOpenExtraClass(pageIso, period) },
                                    onOpenMessTool = onOpenMessTool,
                                )
                            }

                            if (isTodayPage && allTodayClassesDone && tomorrowPreview != null) {
                                Spacer(Modifier.height(14.dp))
                                TomorrowPreviewRow(
                                    info = tomorrowPreview.first,
                                    firstClass = tomorrowPreview.second,
                                    onClick = { onJumpToDate(tomorrowIso) },
                                )
                            }
                        }
                    }

                    if (pageTasks.isNotEmpty()) {
                        Spacer(Modifier.height(16.dp))
                        DeadlinesChecklist(
                            tasks = pageTasks,
                            subjectsById = subjectsById,
                            todayDate = todayDate,
                            clock = clock,
                            onToggleTask = onToggleTask,
                            onOpenPlanner = onOpenTasksTab,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekDayStrip(
    days: List<WeekStripDay>,
    selectedDate: String,
    todayIso: String,
    onSelectDay: (String) -> Unit,
    onShiftWeek: (Long) -> Unit,
) {
    val c = SlotOneColors
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { onShiftWeek(-1) }, modifier = Modifier.size(36.dp, 48.dp)) {
                Icon(Icons.Rounded.ChevronLeft, "Previous week", Modifier.size(18.dp), tint = c.InkMuted)
            }
            days.forEach { day ->
                val isSelected = day.iso == selectedDate
                val isToday = day.iso == todayIso
                val tone = day.info.kind.tone(day.info.isTimetableSwap)
                val isAcademicSpecial = day.info.isTimetableSwap || when (day.info.kind) {
                    AcademicDayKind.INSTRUCTIONAL,
                    AcademicDayKind.WEEKEND,
                    AcademicDayKind.BREAK,
                    -> false
                    else -> true
                }
                val numberColor = when {
                    isSelected -> c.OnDate
                    isToday -> c.Accent
                    isAcademicSpecial -> tone.fg
                    else -> c.InkPrimary
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .semantics {
                            selected = isSelected
                            contentDescription = buildString {
                                append(day.info.dayKey.fullLabel)
                                append(" ")
                                append(day.dayNumber)
                                if (isToday) append(", today")
                                if (isAcademicSpecial) append(", ${day.info.title}")
                            }
                        }
                        .clickable { onSelectDay(day.iso) }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = day.info.dayKey.shortLabel.take(1),
                        fontSize = 11.5.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = c.InkMuted,
                        maxLines = 1,
                    )
                    Spacer(Modifier.height(3.dp))
                    Box(
                        modifier = Modifier
                            .size(31.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) c.DateFill else Color.Transparent),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = day.dayNumber.toString(),
                            fontSize = 15.sp,
                            lineHeight = 20.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = numberColor,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            maxLines = 1,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .height(4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isToday && !isSelected) {
                            Box(
                                modifier = Modifier
                                    .size(4.dp)
                                    .background(c.Accent, CircleShape),
                            )
                        }
                    }
                }
            }
            IconButton(onClick = { onShiftWeek(1) }, modifier = Modifier.size(36.dp, 48.dp)) {
                Icon(Icons.Rounded.ChevronRight, "Next week", Modifier.size(18.dp), tint = c.InkMuted)
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun AcademicEventNotice(
    dayInfo: AcademicDayInfo,
    onClick: () -> Unit,
) {
    val tone = dayInfo.kind.tone(dayInfo.isTimetableSwap)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(tone.bg)
            .clickable(onClickLabel = "Edit academic day", onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(2.5.dp)
                .height(if (dayInfo.subtitle.isNotBlank()) 30.dp else 18.dp)
                .clip(CircleShape)
                .background(tone.fg),
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 10.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                text = dayInfo.title,
                color = tone.fg,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (dayInfo.subtitle.isNotBlank()) {
                Text(
                    text = dayInfo.subtitle,
                    color = SlotOneColors.InkSecondary,
                    fontSize = 12.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = tone.fg.copy(alpha = 0.7f),
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun ScheduleSummaryBar(
    dayNumber: Int?,
    activeCount: Int,
    canceledCount: Int,
    totalMinutes: Int,
    canMarkAll: Boolean,
    chooserOpen: Boolean,
    onMarkAll: () -> Unit,
    onClickExtra: () -> Unit,
) {
    val c = SlotOneColors
    val summaryText = remember(activeCount, canceledCount, totalMinutes) {
        if (activeCount == 0 && canceledCount > 0) {
            if (canceledCount == 1) "1 canceled" else "$canceledCount canceled"
        } else {
            val countLabel = if (activeCount == 1) "1 class" else "$activeCount classes"
            val duration = formatDurationCompact(totalMinutes)
            if (duration != null) "$countLabel  ·  $duration" else countLabel
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (dayNumber == null) summaryText else "Day $dayNumber  ·  $summaryText",
            color = c.InkMuted,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            style = TextStyle(fontFeatureSettings = "tnum"),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (canMarkAll) {
            Text(
                text = "Mark all",
                color = c.Accent,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onMarkAll)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .clickable(onClick = onClickExtra)
                .background(c.SurfaceMuted)
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Icon(
                imageVector = if (chooserOpen) Icons.Rounded.Close else Icons.Rounded.Add,
                contentDescription = null,
                tint = if (chooserOpen) c.Accent else c.InkPrimary,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = "Extra",
                color = if (chooserOpen) c.Accent else c.InkPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun FreePeriodChooser(
    freePeriods: List<PeriodId>,
    onSelectPeriod: (PeriodId) -> Unit,
    onAnySlot: () -> Unit,
) {
    val c = SlotOneColors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Choose a free period",
                fontSize = 12.sp,
                color = c.InkMuted,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "Any slot",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = c.Accent,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onAnySlot)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            freePeriods.forEach { period ->
                Text(
                    text = "${period.startTime} · ${period.name}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = c.InkPrimary,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(c.Surface)
                        .border(1.dp, c.Hairline, RoundedCornerShape(8.dp))
                        .clickable(onClickLabel = "Add extra class at ${period.startTime}") {
                            onSelectPeriod(period)
                        }
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                )
            }
        }
        HorizontalDivider(color = c.Hairline)
    }
}

@Composable
private fun CommuteHintRow(
    hint: String,
    onClick: () -> Unit,
) {
    val c = SlotOneColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(c.AccentSoft)
            .clickable(onClickLabel = "Open Bus schedule", onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = hint,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            color = c.Accent,
            style = TextStyle(fontFeatureSettings = "tnum"),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = "Open Bus",
            tint = c.Accent,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun AgendaSection(
    sessions: List<ResolvedClassSession>,
    featuredSession: ResolvedClassSession?,
    ongoingSession: ResolvedClassSession?,
    nextUpSession: ResolvedClassSession?,
    nowMinutes: Int,
    showGaps: Boolean,
    occupiedPeriods: Set<PeriodId>,
    lunchHint: String?,
    onSelectSession: (ResolvedClassSession) -> Unit,
    onQuickMark: (ResolvedClassSession, AttendanceStatus) -> Unit,
    onRestoreSession: (String, String, String, PeriodId) -> Unit,
    onAddExtraAtPeriod: (PeriodId) -> Unit,
    onOpenMessTool: () -> Unit,
) {
    val gapsBeforeSession = remember(sessions, showGaps, occupiedPeriods, lunchHint) {
        if (!showGaps) {
            emptyList()
        } else {
            List(sessions.size) { index ->
                if (index == 0) {
                    emptyList()
                } else {
                    computeAgendaGaps(sessions[index - 1], sessions[index], occupiedPeriods, lunchHint)
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        sessions.forEachIndexed { index, session ->
            val isFeatured = featuredSession != null && session.instanceId == featuredSession.instanceId
            val gaps = gapsBeforeSession.getOrElse(index) { emptyList() }

            gaps.forEach { gap ->
                AgendaGapRow(
                    gap = gap,
                    onAddExtraAtPeriod = onAddExtraAtPeriod,
                    onOpenMessTool = onOpenMessTool,
                )
            }

            if (isFeatured) {
                FeaturedAgendaBlock(
                    session = session,
                    live = ongoingSession != null && session.instanceId == ongoingSession.instanceId,
                    next = nextUpSession != null && session.instanceId == nextUpSession.instanceId,
                    nowMinutes = nowMinutes,
                    onClick = { onSelectSession(session) },
                    onMark = { onQuickMark(session, it) },
                )
                if (index < sessions.lastIndex) {
                    Spacer(Modifier.height(6.dp))
                }
            } else {
                AgendaClassRow(
                    session = session,
                    onClick = { onSelectSession(session) },
                    onMark = { onQuickMark(session, it) },
                    onRestore = {
                        session.override?.let {
                            onRestoreSession(it.id, session.subject.name, session.date, session.periodId)
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun FeaturedAgendaBlock(
    session: ResolvedClassSession,
    live: Boolean,
    next: Boolean,
    nowMinutes: Int,
    onClick: () -> Unit,
    onMark: (AttendanceStatus) -> Unit,
) {
    val c = SlotOneColors
    val pal = session.subject.color.palette()
    val status = session.attendance?.status
    var changing by remember(session.instanceId, status) { mutableStateOf(false) }

    val end = remember(session.periodId, session.spanPeriods) {
        NitcSlots.getCoveredPeriods(session.periodId, session.spanPeriods).last()
    }
    val slotLabel = if (session.state == SessionState.EXTRA) "Extra" else session.slotCode
    val secondary = listOfNotNull(
        slotLabel,
        session.subject.instructor.takeIf { it.isNotBlank() },
    ).joinToString("  ·  ")

    val marked = status == AttendanceStatus.PRESENT || status == AttendanceStatus.ABSENT
    val isPresent = status == AttendanceStatus.PRESENT
    val statusInk = if (isPresent) c.Safe else c.Danger

    val statusEyebrow = when {
        live -> {
            val remaining = (end.endMinutes - nowMinutes).coerceAtLeast(1)
            "Now  ·  ${formatMinutesReadable(remaining)} left"
        }
        next -> {
            val wait = (session.periodId.startMinutes - nowMinutes).coerceAtLeast(1)
            "Up next  ·  in ${formatMinutesReadable(wait)}"
        }
        else -> slotLabel
    }

    val liveProgress = if (live) {
        ((nowMinutes - session.periodId.startMinutes).toFloat() /
            (end.endMinutes - session.periodId.startMinutes).coerceAtLeast(1)).coerceIn(0f, 1f)
    } else {
        0f
    }

    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(pal.fill)
            .border(0.75.dp, pal.border.copy(alpha = 0.65f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.weight(1f),
            ) {
                if (live) {
                    LivePulseDot(color = pal.accent, size = 5.dp)
                }
                Text(
                    text = statusEyebrow,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = pal.onFill,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = "${session.periodId.startTime} – ${end.endTime}",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = pal.onFill.copy(alpha = 0.85f),
                style = TextStyle(fontFeatureSettings = "tnum"),
                maxLines = 1,
            )
        }

        Spacer(Modifier.height(6.dp))

        Text(
            text = session.subject.name,
            fontSize = 23.sp,
            lineHeight = 27.sp,
            letterSpacing = (-0.6).sp,
            fontWeight = FontWeight.Bold,
            color = c.InkPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        val metaLine = if (status == AttendanceStatus.NOT_TAKEN) "Not taken  ·  $secondary" else secondary
        if (metaLine.isNotBlank()) {
            Text(
                text = metaLine,
                fontSize = 13.sp,
                color = pal.onFill.copy(alpha = 0.82f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 3.dp),
            )
        }

        if (live) {
            Spacer(Modifier.height(12.dp))
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp),
            ) {
                val radius = CornerRadius(size.height / 2f, size.height / 2f)
                drawRoundRect(
                    color = pal.accent.copy(alpha = 0.2f),
                    size = size,
                    cornerRadius = radius,
                )
                val fillW = (size.width * liveProgress).coerceIn(0f, size.width)
                if (fillW > 0.5f) {
                    drawRoundRect(
                        color = pal.accent,
                        size = Size(fillW, size.height),
                        cornerRadius = radius,
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(thickness = 0.75.dp, color = pal.accent.copy(alpha = 0.18f))

        if (marked && !changing) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = if (isPresent) Icons.Rounded.Check else Icons.Rounded.Close,
                        contentDescription = null,
                        tint = statusInk,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = if (isPresent) "Present" else "Absent",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = statusInk,
                    )
                }
                Text(
                    text = "Change",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = pal.onFill,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClickLabel = "Change attendance") { changing = true }
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                UnboxedAttendanceAction(
                    label = "Present",
                    icon = Icons.Rounded.Check,
                    tint = c.Safe,
                    isSelected = status == AttendanceStatus.PRESENT,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        changing = false
                        onMark(AttendanceStatus.PRESENT)
                    },
                )
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(18.dp)
                        .background(pal.accent.copy(alpha = 0.22f)),
                )
                UnboxedAttendanceAction(
                    label = "Absent",
                    icon = Icons.Rounded.Close,
                    tint = c.Danger,
                    isSelected = status == AttendanceStatus.ABSENT,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        changing = false
                        onMark(AttendanceStatus.ABSENT)
                    },
                )
            }
        }
    }
}

@Composable
private fun UnboxedAttendanceAction(
    label: String,
    icon: ImageVector,
    tint: Color,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .semantics { selected = isSelected }
            .bounceClick(haptic = true, onClick = onClick)
            .heightIn(min = 40.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = SlotOneColors.InkPrimary,
        )
    }
}

@Composable
private fun AgendaClassRow(
    session: ResolvedClassSession,
    onClick: () -> Unit,
    onMark: (AttendanceStatus) -> Unit,
    onRestore: () -> Unit,
) {
    val c = SlotOneColors
    val pal = session.subject.color.palette()
    val canceled = session.state == SessionState.CANCELED
    val status = session.attendance?.status
    var changing by remember(session.instanceId, status) { mutableStateOf(false) }

    val end = remember(session.periodId, session.spanPeriods) {
        NitcSlots.getCoveredPeriods(session.periodId, session.spanPeriods).last()
    }
    val slotLabel = if (session.state == SessionState.EXTRA) "Extra" else session.slotCode
    val secondary = listOfNotNull(
        "${session.periodId.startTime}–${end.endTime}",
        when {
            canceled -> "Canceled"
            status == AttendanceStatus.NOT_TAKEN -> "Not taken"
            else -> slotLabel
        },
        session.subject.instructor.takeIf { it.isNotBlank() },
    ).joinToString("  ·  ")

    val marked = status == AttendanceStatus.PRESENT || status == AttendanceStatus.ABSENT
    val isPresent = status == AttendanceStatus.PRESENT
    val statusInk = if (isPresent) c.Safe else c.Danger

    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = session.subject.name,
                fontSize = 16.sp,
                lineHeight = 21.sp,
                fontWeight = FontWeight.Medium,
                color = if (canceled) c.InkMuted else c.InkPrimary,
                textDecoration = if (canceled) TextDecoration.LineThrough else null,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Icon(
                    Icons.Outlined.Schedule, null, Modifier.size(15.dp),
                    tint = if (canceled) c.InkMuted else pal.accent,
                )
                Text(
                    text = secondary,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = c.InkMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (canceled) {
            Text(
                text = "Restore",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = c.Accent,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onRestore)
                    .padding(horizontal = 6.dp, vertical = 8.dp),
            )
        } else if (marked && !changing) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(
                        onClickLabel = if (isPresent) "Present, change attendance" else "Absent, change attendance",
                    ) { changing = true },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isPresent) Icons.Rounded.Check else Icons.Rounded.Close,
                    contentDescription = if (isPresent) "Present, change attendance" else "Absent, change attendance",
                    tint = statusInk,
                    modifier = Modifier
                        .size(26.dp)
                        .background(statusInk.copy(alpha = 0.10f), CircleShape)
                        .padding(5.dp),
                )
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                QuickMarkButton(
                    present = true,
                    onClick = {
                        changing = false
                        onMark(AttendanceStatus.PRESENT)
                    },
                )
                QuickMarkButton(
                    present = false,
                    onClick = {
                        changing = false
                        onMark(AttendanceStatus.ABSENT)
                    },
                )
            }
        }
    }
}

@Composable
private fun QuickMarkButton(
    present: Boolean,
    onClick: () -> Unit,
) {
    val c = SlotOneColors
    val shape = if (present) RoundedCornerShape(20.dp, 4.dp, 4.dp, 20.dp)
        else RoundedCornerShape(4.dp, 20.dp, 20.dp, 4.dp)
    Box(
        modifier = Modifier
            .size(width = 44.dp, height = 44.dp)
            .clip(shape)
            .bounceClick(haptic = true, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (present) Icons.Rounded.Check else Icons.Rounded.Close,
            contentDescription = if (present) "Mark present" else "Mark absent",
            tint = c.InkSecondary,
            modifier = Modifier.size(44.dp, 36.dp).background(c.Toolbar, shape)
                .padding(horizontal = 12.dp, vertical = 9.dp),
        )
    }
}

@Composable
private fun AgendaGapRow(
    gap: AgendaGap,
    onAddExtraAtPeriod: (PeriodId) -> Unit,
    onOpenMessTool: () -> Unit,
) {
    val c = SlotOneColors
    val isLunchWithHint = gap is AgendaGap.Lunch && !gap.hint.isNullOrBlank()
    val singleFree = (gap as? AgendaGap.FreePeriods)?.periods?.singleOrNull()

    val rowClickable = when {
        isLunchWithHint -> Modifier.clickable(onClickLabel = "Open Mess menu", onClick = onOpenMessTool)
        singleFree != null -> Modifier.clickable(
            onClickLabel = "Add extra class at ${singleFree.startTime}",
        ) { onAddExtraAtPeriod(singleFree) }
        else -> Modifier
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(rowClickable)
            .heightIn(min = 40.dp)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when (gap) {
            is AgendaGap.Lunch -> {
                Text(
                    text = if (isLunchWithHint) "12:50  ·  Lunch  ·  ${gap.hint}" else "12:50  ·  Lunch",
                    fontSize = 12.5.sp,
                    fontWeight = if (isLunchWithHint) FontWeight.Medium else FontWeight.Normal,
                    color = if (isLunchWithHint) c.Warning else c.InkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (isLunchWithHint) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = "Open Mess menu",
                        tint = c.Warning,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }

            is AgendaGap.FreePeriods -> {
                if (singleFree != null) {
                    Text(
                        text = "${singleFree.startTime}  ·  Free period  ·  ${singleFree.name}",
                        fontSize = 12.5.sp,
                        color = c.InkMuted,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "+ Extra",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = c.InkMuted,
                    )
                } else {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "${gap.periods.size}h free",
                            fontSize = 12.5.sp,
                            color = c.InkMuted,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            gap.periods.forEach { period ->
                                Text(
                                    text = "+ ${period.name} (${period.startTime})",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = c.Accent,
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .clickable(onClickLabel = "Add extra class at ${period.startTime}") {
                                            onAddExtraAtPeriod(period)
                                        }
                                        .padding(vertical = 2.dp),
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
private fun TomorrowPreviewRow(
    info: AcademicDayInfo,
    firstClass: ResolvedClassSession?,
    onClick: () -> Unit,
) {
    val c = SlotOneColors
    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(color = c.Hairline)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = "Open tomorrow", onClick = onClick)
                .padding(vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Tomorrow",
                style = MaterialTheme.typography.bodyMedium,
                color = c.InkMuted,
            )
            Text(
                text = when {
                    firstClass != null -> "${firstClass.periodId.startTime}  ${firstClass.subject.name}"
                    info.kind == AcademicDayKind.WEEKEND || info.hasRegularClasses -> "No classes"
                    else -> info.title
                },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = c.InkPrimary,
                textAlign = TextAlign.End,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = c.InkMuted,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun DeadlinesChecklist(
    tasks: List<StudentTask>,
    subjectsById: Map<String, Subject>,
    todayDate: LocalDate,
    clock: LocalDateTime,
    onToggleTask: (String) -> Unit,
    onOpenPlanner: () -> Unit,
) {
    val c = SlotOneColors
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenPlanner)
                .padding(top = 14.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Deadlines",
                style = MaterialTheme.typography.titleSmall,
                color = c.InkMuted,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() },
            )
            Text(
                text = if (tasks.size > 2) "See all ${tasks.size}" else "Planner",
                color = c.InkSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = "Open Planner",
                tint = c.InkSecondary,
                modifier = Modifier.size(16.dp),
            )
        }
        tasks.take(2).forEach { task ->
            key(task.id) {
                val overdue = TaskTimes.deadline(task.dueDate, task.dueTime)?.isBefore(clock) == true
                val subject = task.subjectId?.let { subjectsById[it] }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TactileCheckbox(
                        checked = task.completed,
                        highPriority = task.priority == TaskPriority.HIGH,
                        onToggle = { onToggleTask(task.id) },
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onOpenPlanner)
                            .padding(start = 8.dp),
                    ) {
                        Text(
                            text = task.title,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = c.InkPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (subject != null) {
                            Text(
                                text = subject.name,
                                color = c.InkMuted,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    val due = formatTaskDueMeta(task, todayDate)
                    Text(
                        text = due.removePrefix("Overdue · ").replace(" · ", "\n"),
                        color = if (overdue) c.Danger else c.InkMuted,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.End,
                        modifier = Modifier.padding(start = 10.dp).semantics { contentDescription = due },
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyTimetableInvitation(onAdd: () -> Unit) {
    val c = SlotOneColors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 36.dp, bottom = 16.dp),
    ) {
        Text(
            text = "Add your first course",
            style = MaterialTheme.typography.headlineMedium.copy(
                color = c.InkPrimary,
                letterSpacing = (-0.6).sp,
            ),
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Choose a slot to see your classes here. The NITC calendar handles holidays and timetable swaps.",
            fontSize = 14.5.sp,
            lineHeight = 21.sp,
            color = c.InkSecondary,
        )
        Spacer(Modifier.height(22.dp))
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(c.Action)
                .bounceClick(haptic = true, onClick = onAdd)
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                tint = c.OnAction,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = "Add course",
                color = c.OnAction,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

private fun computeAgendaGaps(
    prev: ResolvedClassSession,
    next: ResolvedClassSession,
    occupiedPeriods: Set<PeriodId>,
    lunchHint: String?,
): List<AgendaGap> {
    val result = mutableListOf<AgendaGap>()
    val prevEndIdx = (prev.periodId.index + prev.spanPeriods - 1).coerceAtMost(NitcSlots.ALL_PERIODS.lastIndex)
    val gapStartIdx = prevEndIdx + 1
    val gapEndIdx = next.periodId.index - 1
    val crossesLunch = !prev.periodId.isAfternoon && next.periodId.isAfternoon

    if (crossesLunch) {
        val rawBetween = if (gapStartIdx <= gapEndIdx &&
            prev.state != SessionState.CANCELED &&
            next.state != SessionState.CANCELED
        ) {
            NitcSlots.ALL_PERIODS.subList(gapStartIdx, gapEndIdx + 1).filter { it !in occupiedPeriods }
        } else {
            emptyList()
        }
        val morningFree = rawBetween.filter { !it.isAfternoon }
        val afternoonFree = rawBetween.filter { it.isAfternoon }
        if (morningFree.isNotEmpty()) result += AgendaGap.FreePeriods(morningFree)
        result += AgendaGap.Lunch(lunchHint)
        if (afternoonFree.isNotEmpty()) result += AgendaGap.FreePeriods(afternoonFree)
    } else if (prev.state != SessionState.CANCELED && next.state != SessionState.CANCELED && gapStartIdx <= gapEndIdx) {
        val free = NitcSlots.ALL_PERIODS.subList(gapStartIdx, gapEndIdx + 1).filter { it !in occupiedPeriods }
        if (free.isNotEmpty()) result += AgendaGap.FreePeriods(free)
    }
    return result
}

private fun formatDurationCompact(totalMinutes: Int): String? {
    if (totalMinutes <= 0) return null
    val hours = totalMinutes / 60
    val mins = totalMinutes % 60
    return when {
        hours > 0 && mins > 0 -> "${hours}h ${mins}m"
        hours > 0 -> "${hours}h"
        else -> "${mins}m"
    }
}

private fun formatMinutesReadable(totalMinutes: Int): String {
    if (totalMinutes < 60) return "$totalMinutes min"
    return formatDurationCompact(totalMinutes) ?: "$totalMinutes min"
}
