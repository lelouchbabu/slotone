package com.nitc.slotone.ui.screens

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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Schedule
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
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
import com.nitc.slotone.ui.components.StatusPill
import com.nitc.slotone.ui.components.SurfaceCard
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
    onOpenExtraClass: (dateIso: String) -> Unit,
    onOpenAddSubject: () -> Unit,
    onOpenAcademicDayDetail: (AcademicDayInfo) -> Unit,
    onToggleTask: (String) -> Unit,
    onOpenTasksTab: () -> Unit,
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

    val selectedDayTasks = remember(tasks, selectedDate, todayIso, clock) {
        val relevant = tasks.filter { task ->
            if (task.completed || task.dueDate.isNullOrBlank()) return@filter false
            if (selectedDate == todayIso) {
                task.dueDate <= todayIso
            } else {
                task.dueDate == selectedDate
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

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 6.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "date") {
            Column(Modifier.padding(horizontal = 16.dp)) {
                val day = selectedDayInfo
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color(0xFFFFF3DB))) {
                    Image(painterResource(R.drawable.campus_poster), null, Modifier.matchParentSize(),
                        contentScale = ContentScale.FillBounds, alignment = Alignment.CenterEnd)
                    Box(Modifier.matchParentSize().background(Brush.horizontalGradient(
                        0f to Color(0xFFFFF4DC), 0.32f to Color(0xF5FFF4DC), 0.60f to Color.Transparent,
                    )))
                    Column(Modifier.fillMaxWidth().clickable { onOpenAcademicDayDetail(day) }
                        .padding(horizontal = 19.dp, vertical = 16.dp)) {
                        Text(day.dayKey.fullLabel, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Text(parsedSelected.dayOfMonth.toString().padStart(2, '0'), fontSize = 64.sp,
                            lineHeight = 65.sp, fontWeight = FontWeight.Bold, letterSpacing = (-4).sp)
                        Text(monthName, fontSize = 19.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp)
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    val description = listOfNotNull(
                        day.instructionalDayNumber?.let { "Day $it of 65" } ?: day.kind.label,
                        if (day.isTimetableSwap) "${day.followsWeekday?.shortLabel} timetable" else null,
                    ).joinToString("  ·  ")
                    Row(Modifier.weight(1f).clickable { onOpenAcademicDayDetail(day) }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(description, Modifier.weight(1f, fill = false), fontSize = 14.sp,
                            fontWeight = FontWeight.Medium, color = SlotOneColors.InkSecondary)
                        Icon(Icons.Rounded.ChevronRight, "Edit day", Modifier.size(16.dp), tint = SlotOneColors.InkMuted)
                    }
                    if (!isViewingToday) Text("Today", Modifier.clickable { onJumpToDate(todayIso) }.padding(6.dp),
                        fontWeight = FontWeight.Bold, color = SlotOneColors.Accent)
                    IconButton(onClick = { onShiftWeek(-1) }) {
                        Icon(Icons.Rounded.ChevronLeft, "Previous week")
                    }
                    IconButton(onClick = { onShiftWeek(1) }) {
                        Icon(Icons.Rounded.ChevronRight, "Next week")
                    }
                }
                Row(Modifier.fillMaxWidth()) {
                    weekStripDays.forEach { day ->
                        val active = day.iso == selectedDate
                        val tone = day.info.kind.tone(day.info.isTimetableSwap)
                        val special = day.info.isTimetableSwap || day.info.kind !in listOf(
                            AcademicDayKind.INSTRUCTIONAL, AcademicDayKind.WEEKEND, AcademicDayKind.BREAK)
                        Column(
                            Modifier.weight(1f).semantics { selected = active }
                                .clickable { onSelectDateInWeek(day.iso) }.padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(day.info.dayKey.shortLabel, fontSize = 12.sp, fontWeight = FontWeight.Medium,
                                color = if (active) SlotOneColors.Accent else SlotOneColors.InkMuted)
                            Spacer(Modifier.height(6.dp))
                            Box(Modifier.size(38.dp).background(when {
                                active -> SlotOneColors.AccentButton
                                day.iso == todayIso -> SlotOneColors.AccentSoft
                                else -> Color.Transparent
                            }, CircleShape), contentAlignment = Alignment.Center) {
                                Text(day.dayNumber.toString(), fontSize = 17.sp, fontWeight = FontWeight.Bold,
                                    color = when {
                                        active -> Color.White
                                        day.iso == todayIso -> SlotOneColors.Accent
                                        special -> tone.fg
                                        else -> SlotOneColors.InkPrimary
                                    })
                            }
                            Spacer(Modifier.height(4.dp))
                            Box(Modifier.height(4.dp).width((4 + day.activeClassCount * 2).dp).background(when {
                                special -> tone.dot
                                day.activeClassCount > 0 -> SlotOneColors.AccentButton
                                else -> Color.Transparent
                            }, CircleShape))
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = SlotOneColors.Hairline)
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
                            if (!showAcademicEventBanner) {
                                Text("No classes scheduled", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                            }
                            TextButton(onClick = { onOpenExtraClass(pageIso) }) {
                                Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                                Text("Add extra class")
                            }
                        }
                        else -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                val count = pageSummary.activeClasses
                                val duration = formatDurationCompact(pageSummary.totalClassMinutes)
                                Column(Modifier.weight(1f)) {
                                    Text(if (pageIso == todayIso && allTodayClassesDone) "Day complete" else "Schedule", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                                    val classes = if (count == 1) "1 class" else "$count classes"
                                    Text(listOfNotNull(classes, duration, "${pageSummary.markedCount} marked").joinToString(" · "),
                                        fontSize = 13.sp, color = SlotOneColors.InkMuted)
                                }
                                TextButton(onClick = { onOpenExtraClass(pageIso) }) {
                                    Icon(Icons.Rounded.Add, null, Modifier.size(17.dp))
                                    Text("Extra class")
                                }
                            }
                            // Start with the current class. Keep earlier entries reachable for late marking.
                            val focus = if (pageIso == todayIso) ongoingSession ?: nextUpSession else null
                            val split = pageSessions.indexOfFirst { it.instanceId == focus?.instanceId }.coerceAtLeast(0)
                            val ordered = remember(pageSessions, split) {
                                if (split == 0) pageSessions else pageSessions.drop(split) + pageSessions.take(split)
                            }
                            ordered.forEachIndexed { index, session ->
                                val earlier = split > 0 && index == ordered.size - split
                                if (earlier) Text("Earlier today", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                val prev = if (earlier) null else ordered.getOrNull(index - 1)
                                if (prev != null) {
                                    val gap = when {
                                        !prev.periodId.isAfternoon && session.periodId.isAfternoon -> "Lunch"
                                        prev.state == SessionState.CANCELED || session.state == SessionState.CANCELED -> null
                                        else -> computeFreeGapLabel(prev, session)
                                    }
                                    if (gap != null) Text(gap, Modifier.padding(start = 63.dp),
                                        color = SlotOneColors.InkMuted, fontSize = 13.sp)
                                }
                                ScheduleRow(
                                    session = session,
                                    live = pageIso == todayIso && session == ongoingSession,
                                    next = pageIso == todayIso && session == nextUpSession,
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
                                TextButton(onClick = { onJumpToDate(tomorrowIso) }) {
                                    Text("Tomorrow  ·  " + (first?.let { "${it.periodId.startTime}  ${it.subject.name}" }
                                        ?: if (info.hasRegularClasses) "No classes" else info.title))
                                    Icon(Icons.Rounded.ChevronRight, null)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (selectedDayTasks.isNotEmpty()) {
            item(key = "selected_day_tasks") {
                SelectedDayTasksCard(selectedDayTasks, subjectsById, selectedDate, todayDate, isViewingToday,
                    clock, onToggleTask, onOpenTasksTab, Modifier.padding(horizontal = 18.dp))
            }
        }
    }
}

@Composable
private fun CourseWelcome(addCourse: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 30.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Image(painterResource(R.drawable.glider), null, Modifier.fillMaxWidth().height(92.dp))
        Spacer(Modifier.height(22.dp))
        Text("Build your timetable", fontWeight = FontWeight.Bold, fontSize = 25.sp, letterSpacing = (-0.8).sp)
        Spacer(Modifier.height(7.dp))
        Text("Choose your course and its NITC slots.\nYour week fills in automatically.",
            textAlign = TextAlign.Center, fontSize = 15.sp, lineHeight = 22.sp, color = SlotOneColors.InkMuted)
        Spacer(Modifier.height(23.dp))
        Row(Modifier.clip(CircleShape).background(SlotOneColors.Action).bounceClick(onClick = addCourse)
            .padding(horizontal = 22.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Add, null, Modifier.size(20.dp), tint = Color.White)
            Text("Add first course", Modifier.padding(start = 7.dp), color = Color.White,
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
    Row(Modifier.fillMaxWidth()) {
        Column(Modifier.width(63.dp).padding(top = 13.dp)) {
            Text(session.periodId.startTime, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(end.endTime, fontSize = 13.sp, color = SlotOneColors.InkMuted)
        }
        Column(Modifier.weight(1f).clip(RoundedCornerShape(17.dp))
            .background(if (canceled) SlotOneColors.SurfaceMuted else pal.fill)
            .clickable(onClick = onClick).padding(horizontal = 15.dp, vertical = 13.dp)) {
            val slot = if (session.state == SessionState.EXTRA) "Extra" else session.slotCode
            val label = when {
                canceled -> "Canceled"
                live -> "Now  ·  ${formatDurationCompact(end.endMinutes - nowMinutes)} left"
                next -> "Up next  ·  in ${formatDurationCompact(session.periodId.startMinutes - nowMinutes)}"
                else -> null
            }
            Text(listOfNotNull(label, slot, session.subject.instructor.takeIf { it.isNotBlank() }).joinToString("  ·  "),
                color = if (canceled) SlotOneColors.Danger else pal.onFill, fontSize = 13.sp,
                maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
            Text(session.subject.name, Modifier.padding(top = 3.dp), fontSize = 19.sp, fontWeight = FontWeight.Bold,
                textDecoration = if (canceled) TextDecoration.LineThrough else null)
            if (live) {
                val elapsed = (nowMinutes - session.periodId.startMinutes).toFloat() /
                    (end.endMinutes - session.periodId.startMinutes)
                Box(Modifier.fillMaxWidth().padding(top = 10.dp).height(4.dp).background(pal.border, CircleShape)) {
                    Box(Modifier.fillMaxWidth(elapsed.coerceIn(0f, 1f)).fillMaxHeight().background(pal.accent, CircleShape))
                }
            }
            if (canceled) {
                TextButton(onClick = restore) { Text("Restore class") }
            } else if (!changing && (status == AttendanceStatus.PRESENT || status == AttendanceStatus.ABSENT)) {
                val present = status == AttendanceStatus.PRESENT
                val ink = if (present) SlotOneColors.Safe else SlotOneColors.Danger
                Row(Modifier.fillMaxWidth().clickable { changing = true }.padding(top = 9.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (present) Icons.Rounded.Check else Icons.Rounded.Close, null, Modifier.size(16.dp), ink)
                    Text(if (present) "Present" else "Absent", Modifier.weight(1f).padding(start = 4.dp),
                        fontSize = 13.sp, fontWeight = FontWeight.Bold, color = ink)
                    Text("Change", fontSize = 13.sp, color = SlotOneColors.InkSecondary)
                }
            } else {
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (choice in listOf(AttendanceStatus.PRESENT, AttendanceStatus.ABSENT)) {
                        val active = status == choice
                        val present = choice == AttendanceStatus.PRESENT
                        val ink = if (present) SlotOneColors.Safe else SlotOneColors.Danger
                        Row(Modifier.weight(1f).clip(RoundedCornerShape(11.dp))
                            .background(if (active) ink else Color.White.copy(alpha = 0.8f))
                            .semantics { selected = active }.bounceClick(haptic = true) { changing = false; mark(choice) }
                            .padding(vertical = 10.dp), horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically) {
                            val tint = if (active) Color.White else SlotOneColors.InkSecondary
                            Icon(if (present) Icons.Rounded.Check else Icons.Rounded.Close, null, Modifier.size(16.dp), tint)
                            Text(if (present) "Present" else "Absent", Modifier.padding(start = 4.dp),
                                fontSize = 13.sp, color = tint, fontWeight = FontWeight.Medium)
                        }
                    }
                }
                if (status == AttendanceStatus.NOT_TAKEN) Text("Not taken", fontSize = 13.sp, color = pal.onFill)
            }
        }
    }
}

@Composable
private fun SelectedDayTasksCard(
    tasks: List<StudentTask>,
    subjectsById: Map<String, Subject>,
    selectedDate: String,
    todayDate: LocalDate,
    isViewingToday: Boolean,
    clock: LocalDateTime,
    onToggleTask: (String) -> Unit,
    onOpenPlanner: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val visibleTasks = remember(tasks) { tasks.take(2) }
    val overflowCount = (tasks.size - visibleTasks.size).coerceAtLeast(0)
    val overdueCount = remember(tasks, clock) {
        tasks.count { TaskTimes.deadline(it.dueDate, it.dueTime)?.isBefore(clock) == true }
    }

    SurfaceCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = if (isViewingToday) {
                            "Due Today"
                        } else {
                            "Due ${TimetableEngine.formatShortDate(selectedDate)}"
                        },
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = SlotOneColors.InkPrimary,
                    )
                    if (overdueCount > 0) {
                        StatusPill(
                            text = "$overdueCount overdue",
                            bg = SlotOneColors.DangerSoft,
                            fg = SlotOneColors.Danger,
                            border = SlotOneColors.DangerBorder,
                        )
                    } else {
                        StatusPill(
                            text = "${tasks.size}",
                            bg = SlotOneColors.AccentSoft,
                            fg = SlotOneColors.Accent,
                            border = SlotOneColors.AccentBorder,
                            mono = true,
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .bounceClick(onClick = onOpenPlanner)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = "Planner",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SlotOneColors.Accent,
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = "Open Planner",
                        tint = SlotOneColors.Accent,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }

            visibleTasks.forEachIndexed { idx, task ->
                val isOverdue = TaskTimes.deadline(task.dueDate, task.dueTime)?.isBefore(clock) == true
                val dueMeta = formatTaskDueMeta(task, todayDate)
                val subject = task.subjectId?.let { subjectsById[it] }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TactileCheckbox(
                        checked = task.completed,
                        highPriority = task.priority == TaskPriority.HIGH,
                        onToggle = { onToggleTask(task.id) },
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = task.title,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SlotOneColors.InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = dueMeta,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isOverdue) SlotOneColors.Danger else SlotOneColors.InkMuted,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                                maxLines = 1,
                            )
                            if (subject != null) {
                                val pal = subject.color.palette()
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(pal.fill)
                                        .border(0.6.dp, pal.border, RoundedCornerShape(6.dp))
                                        .padding(horizontal = 5.dp, vertical = 1.dp),
                                ) {
                                    Text(
                                        text = NitcSlots.getShortSubjectLabel(subject.name),
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = pal.onFill,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }

                if (idx < visibleTasks.lastIndex) {
                    HorizontalDivider(thickness = 0.6.dp, color = SlotOneColors.Hairline)
                }
            }

            if (overflowCount > 0) {
                Text(
                    text = "+$overflowCount more in Planner →",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SlotOneColors.Accent,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onOpenPlanner)
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                )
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
