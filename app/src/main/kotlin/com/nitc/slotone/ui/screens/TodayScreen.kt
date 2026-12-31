package com.nitc.slotone.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nitc.slotone.R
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
import java.util.Locale
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop

private const val DAY_PAGER_CENTER = 500

private data class WeekStripDay(
    val iso: String,
    val dayNumber: Int,
    val info: AcademicDayInfo,
    val activeClassCount: Int,
)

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

    val weekStripDays = remember(
        mondayIso,
        subjects,
        activeOverrides,
        calendarOverrides,
        respectAcademicCalendar,
    ) {
        (0L..6L).map { offset ->
            val iso = TimetableEngine.addDaysIso(mondayIso, offset)
            val info = NitcAcademicCalendar.resolveDay(iso, calendarOverrides, respectAcademicCalendar)
            val activeCount = if (subjects.isEmpty()) {
                0
            } else {
                TimetableEngine.resolveSessionsForDate(
                    dateStr = iso,
                    subjects = subjects,
                    overrides = activeOverrides,
                    attendanceRecords = emptyList(),
                    calendarOverrides = calendarOverrides,
                    respectAcademicCalendar = respectAcademicCalendar,
                ).count { it.state != SessionState.CANCELED }
            }
            WeekStripDay(
                iso = iso,
                dayNumber = iso.takeLast(2).toInt(),
                info = info,
                activeClassCount = activeCount,
            )
        }
    }

    val selectedDayInfo = remember(selectedDate, calendarOverrides, respectAcademicCalendar) {
        NitcAcademicCalendar.resolveDay(selectedDate, calendarOverrides, respectAcademicCalendar)
    }

    val parsedSelected = remember(selectedDate) { LocalDate.parse(selectedDate) }
    val monthName = remember(parsedSelected) { parsedSelected.month.getDisplayName(java.time.format.TextStyle.FULL, Locale.ENGLISH) }
    val isViewingToday = selectedDate == todayIso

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
        contentPadding = PaddingValues(top = 0.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        item(key = "date") {
            Column(Modifier.padding(horizontal = 16.dp)) {
                val day = selectedDayInfo
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(1f).clickable { onOpenAcademicDayDetail(day) }.padding(start = 5.dp, top = 9.dp, bottom = 9.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        val date = if (isViewingToday && LocalDensity.current.fontScale <= 1.15f) "${parsedSelected.dayOfMonth} $monthName"
                            else TimetableEngine.formatShortDate(selectedDate)
                        val note = day.instructionalDayNumber?.let { "Day $it of 65" } ?: day.kind.label
                        Text("$date  ·  $note", Modifier.weight(1f, fill = false), fontSize = 15.sp,
                            color = SlotOneColors.InkSecondary)
                        Icon(Icons.Rounded.ChevronRight, "Edit day", Modifier.size(16.dp), tint = SlotOneColors.InkMuted)
                    }
                    if (!isViewingToday) Text("Today", Modifier.clickable { onJumpToDate(todayIso) }.padding(7.dp),
                        fontWeight = FontWeight.Bold, color = SlotOneColors.Accent)
                    IconButton(onClick = { onShiftWeek(-1) }, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Rounded.ChevronLeft, "Previous week")
                    }
                    IconButton(onClick = { onShiftWeek(1) }, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Rounded.ChevronRight, "Next week")
                    }
                }
                val c = SlotOneColors
                Row(
                    Modifier.fillMaxWidth()
                        .padding(top = 6.dp, bottom = 3.dp)
                        .clip(RoundedCornerShape(23.dp))
                        .background(c.Surface)
                        .border(1.dp, c.Hairline, RoundedCornerShape(23.dp))
                        .padding(5.dp),
                ) {
                    weekStripDays.forEach { day ->
                        val active = day.iso == selectedDate
                        val today = day.iso == todayIso
                        val tone = day.info.kind.tone(day.info.isTimetableSwap)
                        val special = day.info.isTimetableSwap || when (day.info.kind) {
                            AcademicDayKind.INSTRUCTIONAL, AcademicDayKind.WEEKEND, AcademicDayKind.BREAK -> false
                            else -> true
                        }
                        Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(18.dp))
                                .background(when {
                                    active -> c.DateFill
                                    today -> c.AccentSoft
                                    else -> Color.Transparent
                                })
                                .semantics { selected = active }
                                .clickable { onSelectDateInWeek(day.iso) }.padding(vertical = 9.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(day.info.dayKey.shortLabel, fontSize = 12.sp, lineHeight = 16.sp,
                                fontWeight = FontWeight.Medium, maxLines = 1,
                                color = if (active) c.OnDate else if (today) c.Accent else c.InkMuted)
                            Spacer(Modifier.height(3.dp))
                            Text(day.dayNumber.toString(), fontSize = 18.sp, lineHeight = 22.sp,
                                fontWeight = FontWeight.Bold, color = when {
                                    active -> c.OnDate
                                    today -> c.Accent
                                    special -> tone.fg
                                    else -> c.InkPrimary
                                })
                            Spacer(Modifier.height(6.dp))
                            Box(Modifier.height(4.dp).width((4 + day.activeClassCount * 2).dp).background(when {
                                !special && day.activeClassCount == 0 -> Color.Transparent
                                active -> c.OnDate
                                special -> tone.dot
                                else -> c.InkMuted
                            }, CircleShape))
                        }
                    }
                }
            }
        }

        item(key = "swipeable_day_pager") {
            HorizontalPager(
                state = dayPagerState,
                contentPadding = PaddingValues(horizontal = 18.dp),
                pageSpacing = 18.dp,
                beyondViewportPageCount = 0,
                verticalAlignment = Alignment.Top,
                modifier = Modifier.fillMaxWidth(),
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

                val pageTasks = remember(tasks, pageIso, todayIso, clock) {
                    val relevant = tasks.filter { task ->
                        if (task.completed || task.dueDate.isNullOrBlank()) return@filter false
                        if (pageIso == todayIso) {
                            task.dueDate <= todayIso
                        } else {
                            task.dueDate == pageIso
                        }
                    }
                    relevant.sortedWith(
                        compareBy<StudentTask>(
                            {
                                val dl = TaskTimes.deadline(it.dueDate, it.dueTime)
                                if (dl != null && dl.isBefore(clock)) 0 else 1
                            },
                            { if (it.priority == TaskPriority.HIGH) 0 else 1 },
                            { TaskTimes.deadline(it.dueDate, it.dueTime) ?: LocalDateTime.MAX },
                        ).thenByDescending { it.createdAt }
                    )
                }

                val showAcademicEventBanner = pageDayInfo.isTimetableSwap ||
                    pageDayInfo.isCustomOverride ||
                    (pageDayInfo.kind != AcademicDayKind.INSTRUCTIONAL &&
                        pageDayInfo.kind != AcademicDayKind.WEEKEND)

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (showAcademicEventBanner) {
                        val tone = pageDayInfo.kind.tone(pageDayInfo.isTimetableSwap)
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(tone.bg)
                            .clickable { onOpenAcademicDayDetail(pageDayInfo) }.padding(15.dp)) {
                            Text(pageDayInfo.title, color = tone.fg, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            if (pageDayInfo.subtitle.isNotBlank()) Text(pageDayInfo.subtitle,
                                color = SlotOneColors.InkSecondary, fontSize = 14.sp)
                        }
                    }

                    when {
                        subjects.isEmpty() -> CourseWelcome(onOpenAddSubject)
                        pageSessions.isEmpty() -> {
                            FreeDay(onAdd = { onOpenExtraClass(pageIso, null) })
                        }
                        else -> {
                            if (pageIso == todayIso && !busHint.isNullOrBlank() && ongoingSession == null && nextUpSession != null) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(SlotOneColors.AccentSoft)
                                        .clickable(onClick = onOpenBusTool)
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = busHint,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = SlotOneColors.Accent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Icon(
                                        Icons.Rounded.ChevronRight,
                                        contentDescription = "Open Bus",
                                        tint = SlotOneColors.Accent,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                            val unmarkedActive = remember(pageSessions) {
                                pageSessions.filter { it.state != SessionState.CANCELED && it.attendance == null }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                val count = pageSummary.activeClasses
                                val duration = formatDurationCompact(pageSummary.totalClassMinutes)
                                val classes = if (count == 1) "1 class" else "$count classes"
                                Text(if (pageIso == todayIso && allTodayClassesDone) classes
                                    else listOfNotNull(classes, duration).joinToString("  ·  "),
                                    Modifier.weight(1f), fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                if (unmarkedActive.size >= 2 && pageIso <= todayIso) {
                                    TextButton(onClick = { onMarkAllPresent(unmarkedActive) }) {
                                        Text("Mark all")
                                    }
                                }
                                TextButton(onClick = { onOpenExtraClass(pageIso, null) }) {
                                    Icon(Icons.Rounded.Add, null, Modifier.size(17.dp))
                                    Text("Extra")
                                }
                            }
                            if (pageSummary.activeClasses > 0) {
                                DayTimeline(
                                    sessions = pageSessions,
                                    nowMinutes = nowMinutes.takeIf { pageIso == todayIso },
                                    onOpenClass = onSelectSession,
                                    onFreePeriod = { onOpenExtraClass(pageIso, it) },
                                )
                            }
                            // Start with the current class. Keep earlier entries reachable for late marking.
                            val focus = if (pageIso == todayIso) ongoingSession ?: nextUpSession else null
                            val split = pageSessions.indexOfFirst { it.instanceId == focus?.instanceId }.coerceAtLeast(0)
                            val ordered = remember(pageSessions, split) {
                                if (split == 0) pageSessions else pageSessions.drop(split) + pageSessions.take(split)
                            }
                            ordered.forEachIndexed { index, session ->
                                val earlier = split > 0 && index == ordered.size - split
                                if (earlier) Text("Earlier today", Modifier.padding(top = 9.dp), fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                val prev = if (earlier) null else ordered.getOrNull(index - 1)
                                if (prev != null && !(split > 0 && index > ordered.size - split)) {
                                    val isLunchGap = !prev.periodId.isAfternoon && session.periodId.isAfternoon
                                    val gap = when {
                                        isLunchGap -> if (pageIso == todayIso && !lunchHint.isNullOrBlank()) "Lunch  ·  $lunchHint" else "Lunch"
                                        prev.state == SessionState.CANCELED || session.state == SessionState.CANCELED -> null
                                        else -> computeFreeGapLabel(prev, session)
                                    }
                                    if (gap != null) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .then(if (isLunchGap && pageIso == todayIso && !lunchHint.isNullOrBlank()) Modifier.clickable(onClick = onOpenMessTool) else Modifier)
                                                .padding(start = 63.dp, top = 2.dp, bottom = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = gap,
                                                color = if (isLunchGap && pageIso == todayIso && !lunchHint.isNullOrBlank()) SlotOneColors.Warning else SlotOneColors.InkMuted,
                                                fontSize = 13.sp,
                                                fontWeight = if (isLunchGap && pageIso == todayIso && !lunchHint.isNullOrBlank()) FontWeight.Medium else FontWeight.Normal,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false),
                                            )
                                            if (isLunchGap && pageIso == todayIso && !lunchHint.isNullOrBlank()) {
                                                Icon(
                                                    Icons.Rounded.ChevronRight,
                                                    contentDescription = "Open Mess menu",
                                                    tint = SlotOneColors.Warning,
                                                    modifier = Modifier.size(15.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                                ScheduleRow(
                                    session = session,
                                    live = pageIso == todayIso && session == ongoingSession,
                                    next = pageIso == todayIso && ongoingSession == null && session == nextUpSession,
                                    nowMinutes = nowMinutes,
                                    onClick = { onSelectSession(session) },
                                    mark = { onQuickMarkAttendance(session, it) },
                                    restore = {
                                        session.override?.let { onRestoreSession(it.id, session.subject.name, session.date, session.periodId) }
                                    },
                                )
                            }
                            if (pageIso == todayIso && allTodayClassesDone && tomorrowPreview != null) {
                                val (info, first) = tomorrowPreview
                                val firstPal = first?.subject?.color?.palette()
                                val c = SlotOneColors
                                Row(
                                    Modifier.fillMaxWidth()
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(if (c.dark) c.Surface else c.AccentSoft)
                                        .border(1.dp, if (c.dark) c.Hairline else c.AccentBorder, RoundedCornerShape(18.dp))
                                        .clickable { onJumpToDate(tomorrowIso) }
                                        .padding(horizontal = 15.dp, vertical = 13.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    if (firstPal != null) {
                                        Box(
                                            Modifier.width(3.5.dp).height(32.dp)
                                                .clip(CircleShape)
                                                .background(firstPal.accent),
                                        )
                                    }
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            "Tomorrow" + (first?.let { "  ·  ${it.periodId.startTime}" } ?: ""),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = c.Accent,
                                        )
                                        Text(
                                            first?.subject?.name ?: if (info.hasRegularClasses) "No classes" else info.title,
                                            fontSize = 15.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = c.InkPrimary,
                                        )
                                    }
                                    if (first != null && firstPal != null) {
                                        Text(
                                            text = if (first.state == SessionState.EXTRA) "EXTRA" else first.slotCode,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = firstPal.onFill,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(firstPal.fill)
                                                .border(0.75.dp, firstPal.border, RoundedCornerShape(6.dp))
                                                .padding(horizontal = 7.dp, vertical = 3.dp),
                                        )
                                    }
                                    Icon(Icons.Rounded.ChevronRight, null, tint = c.InkMuted)
                                }
                            }
                        }
                    }
                    if (pageTasks.isNotEmpty()) {
                        SelectedDayTasks(pageTasks, subjectsById, todayDate, clock, onToggleTask, onOpenTasksTab)
                    }
                }
            }
        }
    }
}

@Composable
private fun CourseWelcome(addCourse: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 30.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Image(
            painterResource(if (SlotOneColors.dark) R.drawable.glider_dark else R.drawable.glider),
            null,
            Modifier.fillMaxWidth().height(92.dp),
        )
        Spacer(Modifier.height(22.dp))
        Text("Build your timetable", fontWeight = FontWeight.Bold, fontSize = 25.sp, letterSpacing = (-0.8).sp)
        Spacer(Modifier.height(7.dp))
        Text("Choose your course and its NITC slots.\nYour week fills in automatically.",
            textAlign = TextAlign.Center, fontSize = 15.sp, lineHeight = 22.sp, color = SlotOneColors.InkMuted)
        Spacer(Modifier.height(23.dp))
        Row(Modifier.clip(CircleShape).background(SlotOneColors.Action).bounceClick(onClick = addCourse)
            .padding(horizontal = 22.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Add, null, Modifier.size(20.dp), tint = SlotOneColors.OnAction)
            Text("Add first course", Modifier.padding(start = 7.dp), color = SlotOneColors.OnAction,
                fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ScheduleRow(
    session: ResolvedClassSession,
    live: Boolean,
    next: Boolean,
    nowMinutes: Int,
    onClick: () -> Unit,
    mark: (AttendanceStatus) -> Unit,
    restore: () -> Unit,
) {
    val pal = session.subject.color.palette()
    val canceled = session.state == SessionState.CANCELED
    val status = session.attendance?.status
    var changing by remember(session.instanceId, status) { mutableStateOf(false) }
    val end = remember(session.periodId, session.spanPeriods) {
        NitcSlots.getCoveredPeriods(session.periodId, session.spanPeriods).last()
    }
    val slot = if (session.state == SessionState.EXTRA) "Extra" else session.slotCode
    val details = listOfNotNull(slot, session.subject.instructor.takeIf { it.isNotBlank() }).joinToString("  ·  ")
    val featured = live || next
    val time = session.periodId.startTime
    val marked = status == AttendanceStatus.PRESENT || status == AttendanceStatus.ABSENT
    val present = status == AttendanceStatus.PRESENT
    val ink = if (present) SlotOneColors.Safe else SlotOneColors.Danger
    val c = SlotOneColors
    val shape = RoundedCornerShape(if (featured) 24.dp else 19.dp)
    val backdrop = if (featured) {
        Modifier.background(pal.soft)
            .border(1.dp, pal.border, shape)
    } else Modifier.background(c.Surface).border(1.dp, c.Hairline, shape)
    Column(Modifier.fillMaxWidth().clip(shape).then(backdrop).clickable(onClick = onClick)
        .padding(horizontal = if (featured) 18.dp else 12.dp, vertical = if (featured) 15.dp else 10.dp)) {
        if (featured) {
            val liveProgress = if (live) {
                ((nowMinutes - session.periodId.startMinutes).toFloat() /
                    (end.endMinutes - session.periodId.startMinutes).coerceAtLeast(1)).coerceIn(0f, 1f)
            } else 0f
            val label = if (live) "Now  ·  ${formatDurationCompact(end.endMinutes - nowMinutes)} left"
                else "Up next  ·  in ${formatDurationCompact(session.periodId.startMinutes - nowMinutes)}"
            Row(Modifier.padding(top = 4.dp, bottom = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        if (live) {
                            LivePulseDot(color = pal.accent, size = 6.dp)
                        }
                        Text(label, fontSize = 13.5.sp, color = pal.onFill, fontWeight = FontWeight.Bold)
                    }
                    Text(session.subject.name, Modifier.padding(vertical = 5.dp), fontSize = 25.sp,
                        lineHeight = 29.sp, letterSpacing = (-0.9).sp, fontWeight = FontWeight.Bold)
                    if (details.isNotEmpty()) Text(details, fontSize = 13.5.sp, color = pal.onFill)
                }
                ClassClock(
                    minutes = if (live) nowMinutes else session.periodId.startMinutes,
                    progress = liveProgress,
                    accent = pal.accent,
                )
            }
            if (live) {
                // 20-segment discrete hardware LED minute-bar
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                        .height(7.dp),
                ) {
                    val segs = 20
                    val gap = 2.5.dp.toPx()
                    val segW = (size.width - gap * (segs - 1)) / segs
                    val lit = (liveProgress * segs).toInt().coerceIn(0, segs)
                    for (i in 0 until segs) {
                        drawRoundRect(
                            color = if (i < lit) pal.accent else pal.border.copy(alpha = 0.5f),
                            topLeft = Offset(i * (segW + gap), 0f),
                            size = Size(segW, size.height),
                            cornerRadius = CornerRadius(1.8.dp.toPx()),
                        )
                    }
                }
            }
            HorizontalDivider(color = pal.border)
            Row(Modifier.fillMaxWidth().padding(top = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("$time – ${end.endTime}", Modifier.weight(1f), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                if (marked && !changing) {
                    Row(Modifier.clickable { changing = true }.padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (present) Icons.Rounded.Check else Icons.Rounded.Close, null, Modifier.size(17.dp), ink)
                        Text(if (present) " Present" else " Absent", fontSize = 14.sp, color = ink, fontWeight = FontWeight.Bold)
                        Icon(Icons.Rounded.ChevronRight, "Change attendance", Modifier.size(16.dp), tint = ink)
                    }
                }
            }
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.width(3.5.dp).height(38.dp)
                        .clip(CircleShape)
                        .background(if (canceled) c.HairlineStrong else pal.accent),
                )
                Spacer(Modifier.width(8.dp))
                Column(Modifier.width(56.dp)
                    .background(if (canceled) c.SurfaceMuted else pal.fill, RoundedCornerShape(12.dp))
                    .border(0.75.dp, if (canceled) c.Hairline else pal.border, RoundedCornerShape(12.dp))
                    .padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    val tint = if (canceled) c.InkMuted else pal.onFill
                    Text(time, fontSize = 13.5.sp, lineHeight = 17.sp, fontWeight = FontWeight.Bold, color = tint)
                    Text(end.endTime, fontSize = 11.5.sp, lineHeight = 15.sp, color = tint)
                }
                Column(Modifier.weight(1f).padding(start = 11.dp, end = 5.dp)) {
                    Text(session.subject.name, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold,
                        textDecoration = if (canceled) TextDecoration.LineThrough else null)
                    val meta = when {
                        canceled -> "Canceled"
                        status == AttendanceStatus.NOT_TAKEN -> "Not taken"
                        else -> details
                    }
                    if (meta.isNotBlank()) Text(meta, fontSize = 13.sp, lineHeight = 18.sp, color = c.InkMuted)
                }
                if (canceled) {
                    TextButton(onClick = restore) { Text("Restore") }
                } else if (marked && !changing) {
                    IconButton(onClick = { changing = true }) {
                        Icon(if (present) Icons.Rounded.Check else Icons.Rounded.Close,
                            if (present) "Present, change attendance" else "Absent, change attendance",
                            Modifier.size(28.dp).background(ink.copy(alpha = 0.09f), CircleShape).padding(5.dp), tint = ink)
                    }
                } else {
                    AttendanceChoice(true) { changing = false; mark(AttendanceStatus.PRESENT) }
                    AttendanceChoice(false) { changing = false; mark(AttendanceStatus.ABSENT) }
                }
            }
        }
        if (featured && !canceled && (changing || !marked)) {
            if (status == AttendanceStatus.NOT_TAKEN) Text("Not taken", fontSize = 13.sp, color = pal.onFill)
            Row(Modifier.padding(top = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (choice in listOf(AttendanceStatus.PRESENT, AttendanceStatus.ABSENT)) {
                    val yes = choice == AttendanceStatus.PRESENT
                    Row(Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                        .background(c.Surface.copy(alpha = .82f))
                        .semantics { selected = status == choice }.bounceClick(haptic = true) { changing = false; mark(choice) }
                        .padding(vertical = 12.dp), horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (yes) Icons.Rounded.Check else Icons.Rounded.Close, null, Modifier.size(17.dp),
                            tint = if (yes) SlotOneColors.Safe else SlotOneColors.Danger)
                        Text(if (yes) " Present" else " Absent", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

@Composable
private fun AttendanceChoice(present: Boolean, onClick: () -> Unit) {
    val c = SlotOneColors
    Box(Modifier.size(48.dp).clip(CircleShape).bounceClick(haptic = true, onClick = onClick),
        contentAlignment = Alignment.Center) {
        Icon(
            if (present) Icons.Rounded.Check else Icons.Rounded.Close,
            if (present) "Mark present" else "Mark absent",
            Modifier.size(37.dp).background(if (present) c.SafeSoft else c.DangerSoft, CircleShape).padding(8.dp),
            tint = if (present) c.Safe else c.Danger,
        )
    }
}

@Composable
private fun ClassClock(minutes: Int, progress: Float, accent: Color) {
    val colors = SlotOneColors
    Canvas(Modifier.size(75.dp)) {
        val radius = size.minDimension / 2
        val ink = colors.InkPrimary
        drawCircle(accent.copy(alpha = .18f))
        drawCircle(colors.Surface, radius * .92f)
        drawArc(accent, -90f, 360f * progress.coerceIn(0f, 1f), false, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
        repeat(60) { index ->
            rotate(index * 6f) {
                val major = index % 5 == 0
                drawLine(if (major) ink else colors.HairlineStrong, Offset(radius, radius * .18f),
                    Offset(radius, radius * (if (major) .29f else .21f)),
                    (if (major) 1.5.dp else .75.dp).toPx(), StrokeCap.Round)
            }
        }
        rotate(minutes * .5f) { drawLine(ink, center, Offset(radius, radius * .62f), 3.dp.toPx(), StrokeCap.Round) }
        rotate(minutes * 6f) { drawLine(ink, center, Offset(radius, radius * .41f), 2.dp.toPx(), StrokeCap.Round) }
        drawCircle(accent, 3.dp.toPx())
    }
}

@Composable
private fun SelectedDayTasks(
    tasks: List<StudentTask>,
    subjectsById: Map<String, Subject>,
    todayDate: LocalDate,
    clock: LocalDateTime,
    onToggleTask: (String) -> Unit,
    onOpenPlanner: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().clickable(onClick = onOpenPlanner).padding(vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text("Deadlines", Modifier.weight(1f), fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text(if (tasks.size > 2) "See all ${tasks.size}" else "Planner", color = SlotOneColors.Accent,
                fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Icon(Icons.Rounded.ChevronRight, "Open Planner", Modifier.size(17.dp), tint = SlotOneColors.Accent)
        }
        tasks.take(2).forEach { task ->
            androidx.compose.runtime.key(task.id) {
                val overdue = TaskTimes.deadline(task.dueDate, task.dueTime)?.isBefore(clock) == true
                val subject = task.subjectId?.let { subjectsById[it] }
                Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    TactileCheckbox(checked = task.completed, highPriority = task.priority == TaskPriority.HIGH,
                        onToggle = { onToggleTask(task.id) })
                    Column(Modifier.weight(1f).clickable(onClick = onOpenPlanner).padding(start = 9.dp)) {
                        Text(task.title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 2,
                            overflow = TextOverflow.Ellipsis)
                        Text(listOfNotNull(formatTaskDueMeta(task, todayDate), subject?.name).joinToString("  ·  "),
                            fontSize = 13.sp, color = if (overdue) SlotOneColors.Danger else SlotOneColors.InkMuted)
                    }
                }
            }
        }
    }
}

private fun computeFreeGapLabel(
    prev: ResolvedClassSession,
    next: ResolvedClassSession,
): String? {
    val prevEndIdx = (prev.periodId.index + prev.spanPeriods - 1).coerceAtMost(NitcSlots.ALL_PERIODS.lastIndex)
    val gapStartIdx = prevEndIdx + 1
    val gapEndIdx = next.periodId.index - 1
    if (gapStartIdx > gapEndIdx) return null

    val freePeriods = NitcSlots.ALL_PERIODS.subList(gapStartIdx, gapEndIdx + 1)
    val hours = freePeriods.size
    val periodSpan = if (hours == 1) {
        freePeriods.first().name
    } else {
        "${freePeriods.first().name}–${freePeriods.last().name}"
    }
    return "${hours}h free · $periodSpan"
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
