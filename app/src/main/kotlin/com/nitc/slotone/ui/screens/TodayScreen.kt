package com.nitc.slotone.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nitc.slotone.data.NitcAcademicCalendar
import com.nitc.slotone.data.NitcSlots
import com.nitc.slotone.engine.TimetableEngine
import com.nitc.slotone.model.AcademicCalendarOverride
import com.nitc.slotone.model.AcademicDayInfo
import com.nitc.slotone.model.AttendanceRecord
import com.nitc.slotone.model.AttendanceStatus
import com.nitc.slotone.model.OverrideType
import com.nitc.slotone.model.PeriodId
import com.nitc.slotone.model.ResolvedClassSession
import com.nitc.slotone.model.ScheduleOverride
import com.nitc.slotone.model.SessionState
import com.nitc.slotone.model.StudentTask
import com.nitc.slotone.model.Subject
import com.nitc.slotone.ui.components.StatusPill
import com.nitc.slotone.ui.components.SurfaceCard
import com.nitc.slotone.ui.components.bounceClick
import com.nitc.slotone.ui.theme.SlotOneColors
import com.nitc.slotone.ui.theme.palette
import com.nitc.slotone.ui.theme.tone
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private val HERO_DATE_FMT = DateTimeFormatter.ofPattern("d MMMM", Locale.ENGLISH)
private const val DAY_PAGER_CENTER = 500

/**
 * Calm, spacious Things-3 / Apple-Calendar inspired Daily Home Screen.
 * Supports smooth horizontal swipe cards to glide between previous/next days,
 * plus a live "Happening Now / Up Next" focus strip when viewing today.
 */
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
    val clock = com.nitc.slotone.ui.components.currentMinute()
    val todayIso = clock.toLocalDate().toString()
    val todayDate = remember(todayIso) { LocalDate.parse(todayIso) }

    val nowMinutes = clock.hour * 60 + clock.minute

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

    val currentDate by androidx.compose.runtime.rememberUpdatedState(selectedDate)
    // Sync swipe -> selectedDate
    LaunchedEffect(dayPagerState, todayDate) {
        snapshotFlow { dayPagerState.settledPage }
            .distinctUntilChanged()
            .collect { page ->
                val iso = todayDate.plusDays((page - DAY_PAGER_CENTER).toLong()).toString()
                if (iso != currentDate) {
                    onJumpToDate(iso)
                }
            }
    }

    // Sync external date taps -> smooth pager scroll
    LaunchedEffect(selectedDate) {
        val diff = ChronoUnit.DAYS.between(todayDate, LocalDate.parse(selectedDate)).toInt()
        val targetPage = (DAY_PAGER_CENTER + diff).coerceIn(0, DAY_PAGER_CENTER * 2)
        if (dayPagerState.currentPage != targetPage && !dayPagerState.isScrollInProgress) {
            dayPagerState.animateScrollToPage(targetPage)
        }
    }

    val weekDayInfos = remember(mondayIso, calendarOverrides, respectAcademicCalendar) {
        (0L..6L).map { offset ->
            val iso = TimetableEngine.addDaysIso(mondayIso, offset)
            iso to NitcAcademicCalendar.resolveDay(iso, calendarOverrides, respectAcademicCalendar)
        }
    }

    val dueSoonTasks = remember(tasks, todayIso) {
        tasks.filter { !it.completed && it.dueDate != null && it.dueDate <= todayIso }
            .sortedBy { com.nitc.slotone.engine.TaskTimes.deadline(it.dueDate, it.dueTime) }
            .take(3)
    }

    val selectedDayInfo = remember(selectedDate, calendarOverrides, respectAcademicCalendar) {
        NitcAcademicCalendar.resolveDay(selectedDate, calendarOverrides, respectAcademicCalendar)
    }

    val parsedSelected = remember(selectedDate) { LocalDate.parse(selectedDate) }
    val heroDateTitle = remember(parsedSelected) { parsedSelected.format(HERO_DATE_FMT) }
    val isViewingToday = selectedDate == todayIso

    val todaySessions = remember(todayIso, subjects, activeOverrides, attendance, calendarOverrides, respectAcademicCalendar) {
        TimetableEngine.resolveSessionsForDate(
            dateStr = todayIso,
            subjects = subjects,
            overrides = activeOverrides,
            attendanceRecords = attendance,
            calendarOverrides = calendarOverrides,
            respectAcademicCalendar = respectAcademicCalendar,
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 14.dp, bottom = 106.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // 1. Editorial Date Header
        item(key = "editorial_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onOpenAcademicDayDetail(selectedDayInfo) },
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    val kicker = buildString {
                        append(selectedDayInfo.dayKey.fullLabel.uppercase())
                        when {
                            selectedDayInfo.isTimetableSwap && selectedDayInfo.followsWeekday != null ->
                                append(" · ${selectedDayInfo.followsWeekday.name} TIMETABLE")
                            selectedDayInfo.instructionalDayNumber != null ->
                                append(" · DAY ${selectedDayInfo.instructionalDayNumber} OF ${NitcAcademicCalendar.TOTAL_INSTRUCTIONAL_DAYS}")
                            !selectedDayInfo.hasRegularClasses ->
                                append(" · ${selectedDayInfo.kind.label.uppercase()}")
                        }
                    }
                    Text(
                        text = kicker,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.7.sp,
                        color = if (selectedDayInfo.isTimetableSwap) {
                            SlotOneColors.Accent
                        } else if (!selectedDayInfo.hasRegularClasses) {
                            selectedDayInfo.kind.tone().fg
                        } else {
                            SlotOneColors.InkMuted
                        },
                    )
                    Text(
                        text = heroDateTitle,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.8).sp,
                        color = SlotOneColors.InkPrimary,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (!isViewingToday) {
                        Surface(
                            modifier = Modifier.bounceClick(onClick = { onJumpToDate(todayIso) }),
                            shape = CircleShape,
                            color = SlotOneColors.AccentSoft,
                        ) {
                            Text(
                                text = "Today",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SlotOneColors.Accent,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .bounceClick(onClick = { onShiftWeek(-1) }),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.ChevronLeft, "Previous week", tint = SlotOneColors.InkSecondary, modifier = Modifier.size(20.dp))
                    }
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .bounceClick(onClick = { onShiftWeek(1) }),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.ChevronRight, "Next week", tint = SlotOneColors.InkSecondary, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }

        // 2. Pure Typographic 7-Day Week Scrubber
        item(key = "week_scrubber") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(if (SlotOneColors.dark) Color.Transparent else SlotOneColors.Surface)
                    .padding(if (SlotOneColors.dark) 0.dp else 5.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                weekDayInfos.forEach { (iso, info) ->
                    val selected = iso == selectedDate
                    val isToday = iso == todayIso
                    val bg = animateColorAsState(
                        targetValue = when {
                            !selected -> Color.Transparent
                            SlotOneColors.dark -> SlotOneColors.Action
                            else -> SlotOneColors.AccentButton
                        },
                        label = "dayScrubBg",
                    ).value

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(bg)
                            .bounceClick(onClick = { onSelectDateInWeek(iso) })
                            .padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = info.dayKey.shortLabel,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (selected) SlotOneColors.OnAction.copy(alpha = 0.85f) else SlotOneColors.InkMuted,
                        )
                        Text(
                            text = iso.takeLast(2).toInt().toString(),
                            fontSize = 14.5.sp,
                            fontWeight = if (selected || isToday) FontWeight.Bold else FontWeight.Medium,
                            color = when {
                                selected -> SlotOneColors.OnAction
                                isToday -> SlotOneColors.Accent
                                !info.hasRegularClasses && info.dayKey.toWeekdayOrNull() != null -> info.kind.tone().fg
                                else -> SlotOneColors.InkPrimary
                            },
                        )
                        val dotColor = when {
                            isToday && selected -> SlotOneColors.OnAction
                            isToday -> SlotOneColors.Accent
                            info.isTimetableSwap -> SlotOneColors.Accent
                            !info.hasRegularClasses && info.dayKey.toWeekdayOrNull() != null -> info.kind.tone().dot
                            else -> Color.Transparent
                        }
                        Box(
                            modifier = Modifier
                                .size(4.dp)
                                .clip(CircleShape)
                                .background(dotColor),
                        )
                    }
                }
            }
        }

        // 3. Live "Now / Up Next" Focus Strip (only when viewing today & active/upcoming class exists)
        if (isViewingToday && subjects.isNotEmpty()) {
            val activeSessions = todaySessions.filter { it.state != SessionState.CANCELED }
            val ongoing = activeSessions.firstOrNull { s ->
                val start = s.periodId.startMinutes
                val end = NitcSlots.getCoveredPeriods(s.periodId, s.spanPeriods).last().endMinutes
                nowMinutes in start until end
            }
            val nextUp = activeSessions.firstOrNull { it.periodId.startMinutes > nowMinutes }

            if (ongoing != null || nextUp != null) {
                item(key = "live_focus_strip") {
                    LiveFocusHeroStrip(
                        ongoing = ongoing,
                        nextUp = nextUp,
                        nowMinutes = nowMinutes,
                        onSelectSession = onSelectSession,
                        modifier = Modifier.padding(horizontal = 18.dp),
                    )
                }
            }
        }

        // 4. Swipeable Daily Cards (HorizontalPager!)
        item(key = "swipeable_day_pager") {
            HorizontalPager(
                state = dayPagerState,
                contentPadding = PaddingValues(horizontal = 18.dp),
                pageSpacing = 20.dp,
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
                val pageSessions = remember(pageIso, subjects, activeOverrides, attendance, calendarOverrides, respectAcademicCalendar) {
                    TimetableEngine.resolveSessionsForDate(
                        dateStr = pageIso,
                        subjects = subjects,
                        overrides = activeOverrides,
                        attendanceRecords = attendance,
                        calendarOverrides = calendarOverrides,
                        respectAcademicCalendar = respectAcademicCalendar,
                    )
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (pageDayInfo.isTimetableSwap && pageDayInfo.followsWeekday != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(SlotOneColors.AccentSoft)
                                .clickable { onOpenAcademicDayDetail(pageDayInfo) }
                                .padding(horizontal = 13.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.SwapHoriz, null, tint = SlotOneColors.Accent, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Follows ${pageDayInfo.followsWeekday.fullLabel}'s NITC Slot 1 timetable today",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = SlotOneColors.Accent,
                            )
                        }
                    }

                    when {
                        subjects.isEmpty() -> {
                            EmptyStateCard(
                                title = "Welcome to SlotOne",
                                subtitle = "Add your NITC Slot 1 courses or sign in with Google to sync your saved timetable.",
                                ctaLabel = "Add First Course",
                                onCta = onOpenAddSubject,
                            )
                        }

                        pageSessions.isEmpty() -> {
                            EmptyStateCard(
                                title = if (!pageDayInfo.hasRegularClasses) pageDayInfo.title else "Clear day",
                                subtitle = if (!pageDayInfo.hasRegularClasses) {
                                    pageDayInfo.subtitle.ifBlank { "No regular classes per NITC Winter 2026–27 calendar." }
                                } else {
                                    "No classes scheduled for ${pageDayInfo.dayKey.fullLabel}. Swipe left or right to check other days."
                                },
                                ctaLabel = "Add Extra Class",
                                onCta = { onOpenExtraClass(pageIso) },
                            )
                        }

                        else -> {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                val classes = pageSessions.count { it.state != SessionState.CANCELED }
                                val marked = pageSessions.count { it.state != SessionState.CANCELED && it.attendance != null }
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(if (classes == 1) "1 class" else "$classes classes", fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold, color = SlotOneColors.InkPrimary)
                                    if (classes > 0) Text("$marked of $classes marked", fontSize = 12.sp,
                                        color = if (marked == classes) SlotOneColors.Safe else SlotOneColors.InkSecondary)
                                }
                                pageSessions.forEachIndexed { idx, session ->
                                    if (idx > 0 && !pageSessions[idx - 1].periodId.isAfternoon && session.periodId.isAfternoon) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Text(
                                                text = "12:50",
                                                fontSize = 10.5.sp,
                                                fontFamily = FontFamily.Monospace,
                                                color = SlotOneColors.InkMuted,
                                                modifier = Modifier.width(44.dp),
                                            )
                                            HorizontalDivider(
                                                modifier = Modifier.weight(1f),
                                                thickness = 0.75.dp,
                                                color = SlotOneColors.Hairline,
                                            )
                                            Text(
                                                text = "Lunch",
                                                fontSize = 11.sp,
                                                color = SlotOneColors.InkMuted,
                                            )
                                            HorizontalDivider(
                                                modifier = Modifier.weight(1f),
                                                thickness = 0.75.dp,
                                                color = SlotOneColors.Hairline,
                                            )
                                        }
                                    }

                                    TimelineSessionRow(
                                        session = session,
                                        isLiveNow = pageIso == todayIso && session.state != SessionState.CANCELED && run {
                                            val start = session.periodId.startMinutes
                                            val end = NitcSlots.getCoveredPeriods(session.periodId, session.spanPeriods).last().endMinutes
                                            nowMinutes in start until end
                                        },
                                        onClick = { onSelectSession(session) },
                                        onQuickMark = { st -> onQuickMarkAttendance(session, st) },
                                        onRestore = {
                                            session.override?.let { ov ->
                                                onRestoreSession(ov.id, session.subject.name, session.date, session.periodId)
                                            }
                                        },
                                    )
                                }

                                Spacer(modifier = Modifier.height(4.dp))

                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable { onOpenExtraClass(pageIso) }
                                            .background(if (SlotOneColors.dark) Color.Transparent else SlotOneColors.AccentSoft)
                                            .padding(horizontal = 16.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Icon(Icons.Rounded.Add, null, tint = SlotOneColors.InkMuted, modifier = Modifier.size(15.dp))
                                        Text(
                                            text = "Add extra class",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (SlotOneColors.dark) SlotOneColors.InkSecondary else SlotOneColors.Accent,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. Optional Whisper-Clean Due Today Tasks Strip (only shown if open tasks are due today or overdue)
        if (dueSoonTasks.isNotEmpty()) {
            item(key = "due_today_tasks") {
                SurfaceCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp),
                    shape = RoundedCornerShape(18.dp),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Deadlines",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = SlotOneColors.InkPrimary,
                            )
                            Text(
                                text = "All tasks",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SlotOneColors.Accent,
                                modifier = Modifier.clickable(onClick = onOpenTasksTab),
                            )
                        }
                        dueSoonTasks.forEach { task ->
                            val isOverdue = com.nitc.slotone.engine.TaskTimes.deadline(task.dueDate, task.dueTime)?.isBefore(clock) == true
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onToggleTask(task.id) }
                                    .padding(vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(SlotOneColors.SurfaceMuted),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(if (isOverdue) SlotOneColors.Danger else SlotOneColors.Accent),
                                    )
                                }
                                Text(
                                    text = task.title,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = SlotOneColors.InkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                StatusPill(
                                    text = if (isOverdue) "Overdue" else task.dueTime ?: "Today",
                                    bg = if (isOverdue) SlotOneColors.DangerSoft else SlotOneColors.AccentSoft,
                                    fg = if (isOverdue) SlotOneColors.Danger else SlotOneColors.Accent,
                                    mono = true,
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
private fun LiveFocusHeroStrip(
    ongoing: ResolvedClassSession?,
    nextUp: ResolvedClassSession?,
    nowMinutes: Int,
    onSelectSession: (ResolvedClassSession) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (ongoing != null) {
        val start = ongoing.periodId.startMinutes
        val end = NitcSlots.getCoveredPeriods(ongoing.periodId, ongoing.spanPeriods).last().endMinutes
        val total = (end - start).coerceAtLeast(1)
        val remaining = (end - nowMinutes).coerceAtLeast(1)
        val rawProgress = ((nowMinutes - start).toFloat() / total.toFloat()).coerceIn(0f, 1f)
        val progress by animateFloatAsState(rawProgress, label = "liveClassProgress")

        Surface(
            modifier = modifier
                .fillMaxWidth()
                .bounceClick(onClick = { onSelectSession(ongoing) }),
            shape = RoundedCornerShape(18.dp),
            color = SlotOneColors.Hero,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 15.dp, vertical = 13.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF60A5FA)),
                        )
                        Text(
                            text = "HAPPENING NOW",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.7.sp,
                            color = Color(0xFF93C5FD),
                        )
                    }
                    Text(
                        text = "${remaining}m left",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFCBD5E1),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = ongoing.subject.name,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "Slot ${ongoing.slotCode}",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = Color(0xFF94A3B8),
                    )
                }

                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape),
                    color = Color(0xFF60A5FA),
                    trackColor = Color.White.copy(alpha = 0.14f),
                    strokeCap = StrokeCap.Round,
                )
            }
        }
    } else if (nextUp != null) {
        val mins = (nextUp.periodId.startMinutes - nowMinutes).coerceAtLeast(1)
        val inText = if (mins < 60) "in ${mins}m" else "in ${mins / 60}h ${mins % 60}m"
        SurfaceCard(
            modifier = modifier
                .fillMaxWidth()
                .bounceClick(onClick = { onSelectSession(nextUp) }),
            shape = RoundedCornerShape(16.dp),
            backgroundColor = SlotOneColors.AccentSoft,
            borderColor = SlotOneColors.AccentBorder,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Rounded.Schedule, null, tint = SlotOneColors.Accent, modifier = Modifier.size(16.dp))
                Text(
                    text = "Up next $inText · ${nextUp.subject.name}",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SlotOneColors.InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = nextUp.periodId.startTime,
                    fontSize = 11.5.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = SlotOneColors.Accent,
                )
            }
        }
    }
}

@Composable
private fun TimelineSessionRow(
    session: ResolvedClassSession,
    isLiveNow: Boolean,
    onClick: () -> Unit,
    onQuickMark: (AttendanceStatus) -> Unit,
    onRestore: () -> Unit,
) {
    val pal = session.subject.color.palette()
    val isCanceled = session.state == SessionState.CANCELED
    val isExtra = session.state == SessionState.EXTRA
    val status = session.attendance?.status
    val timeRange = NitcSlots.getPeriodTimeRange(session.periodId, session.spanPeriods)
    val startTime = timeRange.substringBefore(" – ")
    val endTime = timeRange.substringAfter(" – ")

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(
            modifier = Modifier.width(44.dp),
            horizontalAlignment = Alignment.End,
        ) {
            Text(
                text = startTime,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                color = when {
                    isLiveNow -> SlotOneColors.Accent
                    isCanceled -> SlotOneColors.InkMuted
                    else -> SlotOneColors.InkPrimary
                },
            )
            Text(
                text = endTime,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                color = SlotOneColors.InkMuted,
            )
        }

        SurfaceCard(
            modifier = Modifier
                .weight(1f)
                .bounceClick(pressedScale = 0.985f, onClick = onClick),
            shape = RoundedCornerShape(18.dp),
            backgroundColor = if (isCanceled) SlotOneColors.SurfaceSubtle else SlotOneColors.Surface,
            borderColor = if (isLiveNow) SlotOneColors.Accent else if (SlotOneColors.dark) Color.Transparent else SlotOneColors.Hairline,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 13.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(34.dp)
                        .clip(CircleShape)
                        .background(if (isCanceled) SlotOneColors.Danger.copy(alpha = 0.35f) else pal.accent),
                )

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = session.subject.name,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isCanceled) SlotOneColors.InkMuted else SlotOneColors.InkPrimary,
                        textDecoration = if (isCanceled) TextDecoration.LineThrough else TextDecoration.None,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val subtitle = buildString {
                        append(if (isExtra) "Extra class" else "Slot ${session.slotCode}")
                        if (isCanceled) {
                            append(" · Canceled")
                        } else if (isLiveNow) {
                            append(" · Live now")
                        } else if (status == AttendanceStatus.NOT_TAKEN) {
                            append(" · Not taken")
                        } else if (session.spanPeriods > 1) {
                            append(" · ${session.spanPeriods}h lab")
                        }
                    }
                    Text(
                        text = subtitle,
                        fontSize = 11.5.sp,
                        color = when {
                            isCanceled -> SlotOneColors.Danger
                            isLiveNow -> SlotOneColors.Accent
                            else -> SlotOneColors.InkMuted
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (isCanceled) {
                    Surface(
                        modifier = Modifier.bounceClick(onClick = onRestore),
                        shape = CircleShape,
                        color = SlotOneColors.Surface,
                        border = BorderStroke(0.75.dp, SlotOneColors.HairlineStrong),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Rounded.Replay, "Restore", tint = SlotOneColors.InkPrimary, modifier = Modifier.size(13.dp))
                            Text("Restore", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = SlotOneColors.InkPrimary)
                        }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MinimalTickButton(
                            active = status == AttendanceStatus.PRESENT,
                            activeBg = SlotOneColors.SafeButton,
                            icon = Icons.Rounded.Check,
                            contentDescription = "Present",
                            onClick = { onQuickMark(AttendanceStatus.PRESENT) },
                        )
                        MinimalTickButton(
                            active = status == AttendanceStatus.ABSENT,
                            activeBg = SlotOneColors.DangerButton,
                            icon = Icons.Rounded.Close,
                            contentDescription = "Absent",
                            onClick = { onQuickMark(AttendanceStatus.ABSENT) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MinimalTickButton(
    active: Boolean,
    activeBg: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    val present = activeBg == SlotOneColors.SafeButton
    val selectedBg = if (!SlotOneColors.dark) activeBg else if (present) SlotOneColors.Safe else SlotOneColors.Danger
    val bg = animateColorAsState(if (active) selectedBg else SlotOneColors.SurfaceMuted, label = "tickBg").value
    val fg = animateColorAsState(if (active) SlotOneColors.OnAction else SlotOneColors.InkSecondary, label = "tickFg").value
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(bg)
            .bounceClick(pressedScale = 0.88f, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, tint = fg, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun EmptyStateCard(
    title: String,
    subtitle: String,
    ctaLabel: String,
    onCta: () -> Unit,
) {
    SurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = SlotOneColors.InkPrimary,
            )
            Text(
                text = subtitle,
                fontSize = 12.5.sp,
                color = SlotOneColors.InkSecondary,
                lineHeight = 18.sp,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                modifier = Modifier.bounceClick(onClick = onCta),
                shape = CircleShape,
                color = SlotOneColors.Action,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(Icons.Rounded.Add, null, tint = SlotOneColors.OnAction, modifier = Modifier.size(15.dp))
                    Text(ctaLabel, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = SlotOneColors.OnAction)
                }
            }
        }
    }
}
