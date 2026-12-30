@file:OptIn(ExperimentalLayoutApi::class)

package com.nitc.slotone.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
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
import com.nitc.slotone.model.AttendanceRecord
import com.nitc.slotone.model.AttendanceStatus
import com.nitc.slotone.model.DaySummaryStats
import com.nitc.slotone.model.OverrideType
import com.nitc.slotone.model.PeriodId
import com.nitc.slotone.model.ResolvedClassSession
import com.nitc.slotone.model.ScheduleOverride
import com.nitc.slotone.model.SessionState
import com.nitc.slotone.model.StudentTask
import com.nitc.slotone.model.Subject
import com.nitc.slotone.model.TaskCategory
import com.nitc.slotone.model.TaskPriority
import com.nitc.slotone.ui.components.EmptyStatePlate
import com.nitc.slotone.ui.components.StatusPill
import com.nitc.slotone.ui.components.SurfaceCard
import com.nitc.slotone.ui.components.TactileCheckbox
import com.nitc.slotone.ui.components.bounceClick
import com.nitc.slotone.ui.components.currentMinute
import com.nitc.slotone.ui.sheets.formatTaskDueMeta
import com.nitc.slotone.ui.theme.SlotOneColors
import com.nitc.slotone.ui.theme.palette
import com.nitc.slotone.ui.theme.tone
import kotlinx.coroutines.flow.distinctUntilChanged
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private val HERO_DATE_FMT = DateTimeFormatter.ofPattern("d MMMM", Locale.ENGLISH)
private const val DAY_PAGER_CENTER = 500

/**
 * Calm, spacious Gallery-Light Daily Home Screen.
 * Supports smooth horizontal swipe between days (`beyondViewportPageCount = 0`),
 * a live "Happening Now / Up Next / All Done" focus card, Structured-style free-gap
 * connectors, tactile attendance marking, and a selected-day tasks card.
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
    val clock = currentMinute()
    val todayIso = clock.toLocalDate().toString()
    val todayDate = remember(todayIso) { LocalDate.parse(todayIso) }
    val nowMinutes = clock.hour * 60 + clock.minute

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
            .collect { page ->
                val iso = todayDate.plusDays((page - DAY_PAGER_CENTER).toLong()).toString()
                if (iso != currentDate) {
                    onJumpToDate(iso)
                }
            }
    }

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

    val selectedDayInfo = remember(selectedDate, calendarOverrides, respectAcademicCalendar) {
        NitcAcademicCalendar.resolveDay(selectedDate, calendarOverrides, respectAcademicCalendar)
    }

    val parsedSelected = remember(selectedDate) { LocalDate.parse(selectedDate) }
    val heroDateTitle = remember(parsedSelected) { parsedSelected.format(HERO_DATE_FMT) }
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

    val todaySummary = remember(todayIso, todaySessions, tasks) {
        TimetableEngine.computeDaySummary(todayIso, todaySessions, tasks)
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
                            modifier = Modifier.bounceClick(haptic = true, onClick = { onJumpToDate(todayIso) }),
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
                        Icon(
                            Icons.Rounded.ChevronLeft,
                            contentDescription = "Previous week",
                            tint = SlotOneColors.InkSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .bounceClick(onClick = { onShiftWeek(1) }),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.ChevronRight,
                            contentDescription = "Next week",
                            tint = SlotOneColors.InkSecondary,
                            modifier = Modifier.size(20.dp),
                        )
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
                    val bg by animateColorAsState(
                        targetValue = when {
                            !selected -> Color.Transparent
                            SlotOneColors.dark -> SlotOneColors.Action
                            else -> SlotOneColors.AccentButton
                        },
                        label = "dayScrubBg",
                    )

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

        // 3. Upgraded Live "Now / Up Next / All Done" Focus Card (only when viewing today)
        if (isViewingToday && subjects.isNotEmpty() && (ongoingSession != null || nextUpSession != null || allTodayClassesDone)) {
            item(key = "live_focus_strip") {
                LiveFocusHeroStrip(
                    ongoing = ongoingSession,
                    nextUp = nextUpSession,
                    todaySummary = todaySummary,
                    nowMinutes = nowMinutes,
                    onSelectSession = onSelectSession,
                    onQuickMarkAttendance = onQuickMarkAttendance,
                    modifier = Modifier.padding(horizontal = 18.dp),
                )
            }
        }

        // 4. Swipeable Daily Cards (HorizontalPager, beyondViewportPageCount = 0)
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
                val pageSessions = remember(
                    pageIso,
                    subjects,
                    activeOverrides,
                    attendance,
                    calendarOverrides,
                    respectAcademicCalendar,
                ) {
                    TimetableEngine.resolveSessionsForDate(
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
                            Icon(
                                Icons.Rounded.SwapHoriz,
                                contentDescription = null,
                                tint = SlotOneColors.Accent,
                                modifier = Modifier.size(16.dp),
                            )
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
                            EmptyStatePlate(
                                icon = Icons.Rounded.School,
                                title = "Welcome to SlotOne",
                                subtitle = "Add your NITC Slot 1 courses or sign in with Google to sync your saved timetable.",
                                ctaLabel = "Add First Course",
                                onCta = onOpenAddSubject,
                            )
                        }

                        pageSessions.isEmpty() -> {
                            EmptyStatePlate(
                                icon = if (!pageDayInfo.hasRegularClasses) Icons.Rounded.EventAvailable else Icons.Rounded.WbSunny,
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
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    val classCountLabel = if (pageSummary.activeClasses == 1) {
                                        "1 class"
                                    } else {
                                        "${pageSummary.activeClasses} classes"
                                    }
                                    val durationSuffix = formatDurationCompact(pageSummary.totalClassMinutes)
                                    Text(
                                        text = if (durationSuffix != null) "$classCountLabel · $durationSuffix" else classCountLabel,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = SlotOneColors.InkPrimary,
                                    )
                                    if (pageSummary.activeClasses > 0) {
                                        Text(
                                            text = "${pageSummary.markedCount} of ${pageSummary.activeClasses} marked",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = if (pageSummary.markedCount == pageSummary.activeClasses) {
                                                SlotOneColors.Safe
                                            } else {
                                                SlotOneColors.InkSecondary
                                            },
                                        )
                                    }
                                }

                                pageSessions.forEachIndexed { idx, session ->
                                    if (idx > 0) {
                                        val prev = pageSessions[idx - 1]
                                        val crossesLunch = !prev.periodId.isAfternoon && session.periodId.isAfternoon
                                        if (crossesLunch) {
                                            LunchDividerRow()
                                        } else if (
                                            prev.state != SessionState.CANCELED &&
                                            session.state != SessionState.CANCELED &&
                                            prev.periodId.isAfternoon == session.periodId.isAfternoon
                                        ) {
                                            val gapLabel = computeFreeGapLabel(prev, session)
                                            if (gapLabel != null) {
                                                FreeGapConnectorRow(label = gapLabel)
                                            }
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
                                            .bounceClick(onClick = { onOpenExtraClass(pageIso) })
                                            .background(if (SlotOneColors.dark) Color.Transparent else SlotOneColors.AccentSoft)
                                            .padding(horizontal = 16.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Icon(
                                            Icons.Rounded.Add,
                                            contentDescription = null,
                                            tint = if (SlotOneColors.dark) SlotOneColors.InkMuted else SlotOneColors.Accent,
                                            modifier = Modifier.size(15.dp),
                                        )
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

        // 5. Selected-Day Tasks Card (uses TactileCheckbox + Planner link)
        if (selectedDayTasks.isNotEmpty()) {
            item(key = "selected_day_tasks") {
                SelectedDayTasksCard(
                    tasks = selectedDayTasks,
                    subjectsById = subjectsById,
                    selectedDate = selectedDate,
                    todayDate = todayDate,
                    isViewingToday = isViewingToday,
                    clock = clock,
                    onToggleTask = onToggleTask,
                    onOpenPlanner = onOpenTasksTab,
                    modifier = Modifier.padding(horizontal = 18.dp),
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

@Composable
private fun LunchDividerRow() {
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

@Composable
private fun FreeGapConnectorRow(label: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Subtle vertical timeline stem aligned with the time column
        Box(
            modifier = Modifier
                .width(44.dp)
                .height(22.dp),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Box(
                modifier = Modifier
                    .padding(end = 6.dp)
                    .width(1.25.dp)
                    .height(18.dp)
                    .clip(CircleShape)
                    .background(SlotOneColors.HairlineStrong.copy(alpha = 0.75f)),
            )
        }

        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(SlotOneColors.HairlineStrong),
            )
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = FontFamily.Monospace,
                color = SlotOneColors.InkMuted,
            )
            HorizontalDivider(
                modifier = Modifier.weight(1f),
                thickness = 0.75.dp,
                color = SlotOneColors.Hairline,
            )
        }
    }
}

@Composable
private fun LiveFocusHeroStrip(
    ongoing: ResolvedClassSession?,
    nextUp: ResolvedClassSession?,
    todaySummary: DaySummaryStats,
    nowMinutes: Int,
    onSelectSession: (ResolvedClassSession) -> Unit,
    onQuickMarkAttendance: (ResolvedClassSession, AttendanceStatus) -> Unit,
    modifier: Modifier = Modifier,
) {
    when {
        ongoing != null -> {
            val start = ongoing.periodId.startMinutes
            val end = NitcSlots.getCoveredPeriods(ongoing.periodId, ongoing.spanPeriods).last().endMinutes
            val total = (end - start).coerceAtLeast(1)
            val elapsed = (nowMinutes - start).coerceAtLeast(0)
            val remaining = (end - nowMinutes).coerceAtLeast(1)
            val rawProgress = (elapsed.toFloat() / total.toFloat()).coerceIn(0f, 1f)
            val progress by animateFloatAsState(rawProgress, label = "liveClassProgress")

            val pulseTransition = rememberInfiniteTransition(label = "liveDotPulse")
            val pulseAlpha by pulseTransition.animateFloat(
                initialValue = 0.35f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 950),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "liveDotAlpha",
            )

            val attendanceStatus = ongoing.attendance?.status
            val dotTint = if (attendanceStatus == AttendanceStatus.PRESENT) {
                Color(0xFF34D399)
            } else {
                Color(0xFF60A5FA)
            }

            val metaChip = buildString {
                append(if (ongoing.state == SessionState.EXTRA) "Extra" else "Slot ${ongoing.slotCode}")
                when {
                    ongoing.spanPeriods > 1 -> append(" · ${ongoing.spanPeriods}h lab")
                    ongoing.subject.instructor.isNotBlank() -> append(" · ${ongoing.subject.instructor}")
                }
            }

            Surface(
                modifier = modifier
                    .fillMaxWidth()
                    .bounceClick(onClick = { onSelectSession(ongoing) }),
                shape = RoundedCornerShape(20.dp),
                color = SlotOneColors.Hero,
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .alpha(pulseAlpha)
                                    .clip(CircleShape)
                                    .background(dotTint),
                            )
                            Text(
                                text = "HAPPENING NOW",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                                color = Color(0xFF93C5FD),
                            )
                        }
                        Text(
                            text = "${elapsed}m in · ${remaining}m left",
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
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = ongoing.subject.name,
                                fontSize = 16.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.11f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            ) {
                                Text(
                                    text = metaChip,
                                    fontSize = 10.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Medium,
                                    color = Color(0xFFE2E8F0),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        // 1-tap attendance controls right from the live hero card
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            HeroTickButton(
                                active = attendanceStatus == AttendanceStatus.PRESENT,
                                activeColor = Color(0xFF10B981),
                                icon = Icons.Rounded.Check,
                                contentDescription = "Mark Present",
                                onClick = { onQuickMarkAttendance(ongoing, AttendanceStatus.PRESENT) },
                            )
                            HeroTickButton(
                                active = attendanceStatus == AttendanceStatus.ABSENT,
                                activeColor = Color(0xFFEF4444),
                                icon = Icons.Rounded.Close,
                                contentDescription = "Mark Absent",
                                onClick = { onQuickMarkAttendance(ongoing, AttendanceStatus.ABSENT) },
                            )
                        }
                    }

                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(CircleShape),
                        color = dotTint,
                        trackColor = Color.White.copy(alpha = 0.15f),
                        strokeCap = StrokeCap.Round,
                    )
                }
            }
        }

        nextUp != null -> {
            val mins = (nextUp.periodId.startMinutes - nowMinutes).coerceAtLeast(1)
            val inText = if (mins < 60) "in ${mins}m" else "in ${mins / 60}h ${mins % 60}m"
            val timeRange = NitcSlots.getPeriodTimeRange(nextUp.periodId, nextUp.spanPeriods)
            val slotTag = buildString {
                append(if (nextUp.state == SessionState.EXTRA) "Extra" else "Slot ${nextUp.slotCode}")
                if (nextUp.spanPeriods > 1) append(" · ${nextUp.spanPeriods}h")
            }

            SurfaceCard(
                modifier = modifier
                    .fillMaxWidth()
                    .bounceClick(onClick = { onSelectSession(nextUp) }),
                shape = RoundedCornerShape(18.dp),
                backgroundColor = SlotOneColors.AccentSoft,
                borderColor = SlotOneColors.AccentBorder,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(SlotOneColors.Accent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = SlotOneColors.Accent,
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "UP NEXT ${inText.uppercase()}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.7.sp,
                            color = SlotOneColors.Accent,
                        )
                        Text(
                            text = nextUp.subject.name,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SlotOneColors.InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = timeRange,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = SlotOneColors.InkSecondary,
                        )
                    }

                    StatusPill(
                        text = slotTag,
                        bg = SlotOneColors.Surface,
                        fg = SlotOneColors.Accent,
                        border = SlotOneColors.AccentBorder,
                        mono = true,
                    )
                }
            }
        }

        else -> {
            // All classes finished for today
            val allMarked = todaySummary.markedCount >= todaySummary.activeClasses
            val durationText = formatDurationCompact(todaySummary.totalClassMinutes)
            SurfaceCard(
                modifier = modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                backgroundColor = if (allMarked) SlotOneColors.SafeSoft else SlotOneColors.Surface,
                borderColor = if (allMarked) SlotOneColors.SafeBorder else SlotOneColors.Hairline,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(11.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(if (allMarked) SlotOneColors.Safe.copy(alpha = 0.14f) else SlotOneColors.SurfaceMuted),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = if (allMarked) SlotOneColors.Safe else SlotOneColors.InkSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(1.dp),
                    ) {
                        Text(
                            text = "All done · ${todaySummary.markedCount}/${todaySummary.activeClasses} marked",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (allMarked) SlotOneColors.Safe else SlotOneColors.InkPrimary,
                        )
                        val detail = buildString {
                            if (durationText != null) append("$durationText completed today")
                            if (!allMarked) {
                                if (isNotEmpty()) append(" · ")
                                val remainingToMark = (todaySummary.activeClasses - todaySummary.markedCount).coerceAtLeast(1)
                                append("$remainingToMark unmarked")
                            }
                        }
                        if (detail.isNotBlank()) {
                            Text(
                                text = detail,
                                fontSize = 11.5.sp,
                                color = SlotOneColors.InkSecondary,
                            )
                        }
                    }
                    StatusPill(
                        text = if (allMarked) "Complete" else "Review",
                        bg = if (allMarked) SlotOneColors.Surface else SlotOneColors.SurfaceMuted,
                        fg = if (allMarked) SlotOneColors.Safe else SlotOneColors.InkSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroTickButton(
    active: Boolean,
    activeColor: Color,
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    val bg by animateColorAsState(
        targetValue = if (active) activeColor else Color.White.copy(alpha = 0.13f),
        label = "heroTickBg",
    )
    val fg by animateColorAsState(
        targetValue = if (active) Color.White else Color(0xFFE2E8F0),
        label = "heroTickFg",
    )
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(bg)
            .bounceClick(pressedScale = 0.88f, haptic = true, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = fg, modifier = Modifier.size(16.dp))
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
    val visibleTasks = remember(tasks) { tasks.take(5) }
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
            verticalArrangement = Arrangement.spacedBy(10.dp),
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
                            "Tasks & Deadlines"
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
                        )
                    } else {
                        StatusPill(
                            text = "${tasks.size}",
                            bg = SlotOneColors.AccentSoft,
                            fg = SlotOneColors.Accent,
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
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TactileCheckbox(
                        checked = task.completed,
                        highPriority = task.priority == TaskPriority.HIGH,
                        onToggle = { onToggleTask(task.id) },
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(top = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Text(
                            text = task.title,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SlotOneColors.InkPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            StatusPill(
                                text = dueMeta,
                                bg = if (isOverdue) SlotOneColors.DangerSoft else SlotOneColors.AccentSoft,
                                fg = if (isOverdue) SlotOneColors.Danger else SlotOneColors.Accent,
                                mono = true,
                            )
                            if (subject != null) {
                                val pal = subject.color.palette()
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
                            if (task.priority == TaskPriority.HIGH) {
                                StatusPill(
                                    text = "High",
                                    bg = SlotOneColors.DangerSoft,
                                    fg = SlotOneColors.Danger,
                                )
                            }
                        }
                    }
                }

                if (idx < visibleTasks.lastIndex) {
                    HorizontalDivider(
                        thickness = 0.6.dp,
                        color = SlotOneColors.Hairline,
                    )
                }
            }

            if (overflowCount > 0) {
                Text(
                    text = "+$overflowCount more in Planner",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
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
                        modifier = Modifier.bounceClick(haptic = true, onClick = onRestore),
                        shape = CircleShape,
                        color = SlotOneColors.Surface,
                        border = BorderStroke(0.75.dp, SlotOneColors.HairlineStrong),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                Icons.Rounded.Replay,
                                contentDescription = "Restore",
                                tint = SlotOneColors.InkPrimary,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = "Restore",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SlotOneColors.InkPrimary,
                            )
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
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    val present = activeBg == SlotOneColors.SafeButton
    val selectedBg = if (!SlotOneColors.dark) activeBg else if (present) SlotOneColors.Safe else SlotOneColors.Danger
    val bg by animateColorAsState(if (active) selectedBg else SlotOneColors.SurfaceMuted, label = "tickBg")
    val fg by animateColorAsState(if (active) SlotOneColors.OnAction else SlotOneColors.InkSecondary, label = "tickFg")
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(bg)
            .bounceClick(pressedScale = 0.88f, haptic = true, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = fg, modifier = Modifier.size(16.dp))
    }
}
