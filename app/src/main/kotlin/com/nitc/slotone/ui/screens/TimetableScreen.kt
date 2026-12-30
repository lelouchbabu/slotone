@file:OptIn(ExperimentalLayoutApi::class)

package com.nitc.slotone.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nitc.slotone.data.FriendQrCodec
import com.nitc.slotone.data.LinkStatus
import com.nitc.slotone.data.NitcSlots
import com.nitc.slotone.engine.TimetableEngine
import com.nitc.slotone.model.AcademicCalendarOverride
import com.nitc.slotone.model.AcademicDayInfo
import com.nitc.slotone.model.AttendanceRecord
import com.nitc.slotone.model.FriendProfile
import com.nitc.slotone.model.OverrideType
import com.nitc.slotone.model.PeriodId
import com.nitc.slotone.model.ResolvedClassSession
import com.nitc.slotone.model.ScheduleOverride
import com.nitc.slotone.model.SessionState
import com.nitc.slotone.model.StudentTask
import com.nitc.slotone.model.Subject
import com.nitc.slotone.model.WeeklyLoadInsights
import com.nitc.slotone.ui.components.EmptyStatePlate
import com.nitc.slotone.ui.components.LivePulseDot
import com.nitc.slotone.ui.components.LiveTimetableSheetCard
import com.nitc.slotone.ui.components.SectionTabs
import com.nitc.slotone.ui.components.StandardTimetableSheetCard
import com.nitc.slotone.ui.components.StatusPill
import com.nitc.slotone.ui.components.SurfaceCard
import com.nitc.slotone.ui.components.bounceClick
import com.nitc.slotone.ui.components.currentMinute
import com.nitc.slotone.ui.sheets.computeLivePersonStatus
import com.nitc.slotone.ui.theme.SlotOneColors
import com.nitc.slotone.ui.theme.palette
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlinx.coroutines.flow.distinctUntilChanged

private enum class TimetableTabMode {
    LIVE_WEEK,
    SLOT_1,
    FRIENDS,
}

private val TIMETABLE_MODE_LABELS = listOf("Week", "Slot 1", "Friends")
private const val WEEK_PAGER_CENTER = 500

@Composable
fun TimetableScreen(
    subjects: List<Subject>,
    overrides: List<ScheduleOverride>,
    attendance: List<AttendanceRecord>,
    calendarOverrides: List<AcademicCalendarOverride>,
    friends: List<FriendProfile>,
    friendLink: (FriendProfile) -> LinkStatus,
    respectAcademicCalendar: Boolean,
    mondayIso: String,
    onShiftWeek: (Long) -> Unit,
    onJumpToDate: (String) -> Unit,
    onSelectSession: (ResolvedClassSession) -> Unit,
    onOpenExtraClass: (dateIso: String, periodId: PeriodId?) -> Unit,
    onOpenAddSubject: (slotCode: String?) -> Unit,
    onEditSubject: (Subject) -> Unit,
    onDeleteSubject: (String) -> Unit,
    onOpenAcademicDayDetail: (AcademicDayInfo) -> Unit,
    onOpenScanFriendQr: () -> Unit,
    onOpenMyQr: () -> Unit,
    onSelectFriend: (FriendProfile) -> Unit,
    tasks: List<StudentTask> = emptyList(),
) {
    val clock = currentMinute()
    val todayIso = clock.toLocalDate().toString()
    val baseMondayIso = remember(todayIso) { TimetableEngine.getMondayOfWeek(todayIso) }
    val baseMondayDate = remember(baseMondayIso) { LocalDate.parse(baseMondayIso) }

    var mode by rememberSaveable { mutableStateOf(TimetableTabMode.LIVE_WEEK) }
    var showSlotCodes by remember { mutableStateOf(false) }
    var fullscreenOpen by remember { mutableStateOf(false) }
    var confirmDeleteId by remember { mutableStateOf<String?>(null) }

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

    val initialWeekPage = remember(mondayIso, baseMondayDate) {
        val diffWeeks = (ChronoUnit.DAYS.between(baseMondayDate, LocalDate.parse(mondayIso)) / 7L).toInt()
        (WEEK_PAGER_CENTER + diffWeeks).coerceIn(0, WEEK_PAGER_CENTER * 2)
    }
    val weekPagerState = rememberPagerState(
        initialPage = initialWeekPage,
        pageCount = { WEEK_PAGER_CENTER * 2 + 1 },
    )

    val currentMonday by rememberUpdatedState(mondayIso)
    LaunchedEffect(weekPagerState, baseMondayDate) {
        snapshotFlow { weekPagerState.settledPage }
            .distinctUntilChanged()
            .collect { page ->
                val targetMonday = baseMondayDate.plusWeeks((page - WEEK_PAGER_CENTER).toLong()).toString()
                if (targetMonday != currentMonday) {
                    onJumpToDate(targetMonday)
                }
            }
    }

    LaunchedEffect(mondayIso) {
        val diffWeeks = (ChronoUnit.DAYS.between(baseMondayDate, LocalDate.parse(mondayIso)) / 7L).toInt()
        val targetPage = (WEEK_PAGER_CENTER + diffWeeks).coerceIn(0, WEEK_PAGER_CENTER * 2)
        if (weekPagerState.currentPage != targetPage && !weekPagerState.isScrollInProgress) {
            weekPagerState.animateScrollToPage(targetPage)
        }
    }

    val standardCells = remember(subjects) { TimetableEngine.buildStandardTimetable(subjects) }
    val weekEndIso = remember(mondayIso) { TimetableEngine.addDaysIso(mondayIso, 4L) }
    val isCurrentWeek = mondayIso == baseMondayIso

    val activeWeekBundle = remember(
        mondayIso,
        subjects,
        activeOverrides,
        attendance,
        calendarOverrides,
        respectAcademicCalendar,
    ) {
        TimetableEngine.resolveWeekSessions(
            mondayIso = mondayIso,
            subjects = subjects,
            overrides = activeOverrides,
            attendanceRecords = attendance,
            calendarOverrides = calendarOverrides,
            respectAcademicCalendar = respectAcademicCalendar,
        )
    }

    val weeklyLoad = remember(activeWeekBundle, tasks) {
        val sessionsByDate = activeWeekBundle.days.associate { it.date to it.sessions }
        TimetableEngine.computeWeeklyLoad(
            mondayIso = activeWeekBundle.mondayIso,
            weekSessions = sessionsByDate,
            tasks = tasks,
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 8.dp, bottom = 124.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        item(key = "timetable") {
            Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp).clip(RoundedCornerShape(20.dp))) {
                Image(painterResource(com.nitc.slotone.R.drawable.week_poster), null, Modifier.matchParentSize(),
                    contentScale = ContentScale.FillBounds)
                Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                    Text("Timetable", fontSize = 32.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1.2).sp)
                    if (mode != TimetableTabMode.FRIENDS) {
                        Row(Modifier.padding(top = 8.dp).clip(CircleShape).background(SlotOneColors.Action)
                            .clickable { onOpenAddSubject(null) }.padding(horizontal = 13.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Add, null, Modifier.size(17.dp), tint = Color.White)
                            Text("Add course", Modifier.padding(start = 5.dp), fontSize = 13.sp,
                                fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    } else {
                        Text("Shared schedules", Modifier.padding(vertical = 12.dp), fontSize = 14.sp)
                    }
                }
            }
        }
        item(key = "mode") {
            SectionTabs(TIMETABLE_MODE_LABELS, mode.ordinal,
                { mode = TimetableTabMode.entries[it] }, Modifier.padding(horizontal = 18.dp))
        }
        if (mode == TimetableTabMode.LIVE_WEEK) {
            item(key = "week_nav") {
                Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).clickable { onJumpToDate(todayIso) }) {
                        Text("${TimetableEngine.formatShortDate(mondayIso)} – ${TimetableEngine.formatShortDate(weekEndIso)}",
                            fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        if (!isCurrentWeek) Text("Jump to this week", color = SlotOneColors.Accent, fontSize = 13.sp)
                    }
                    IconButton(onClick = { fullscreenOpen = true }) { Icon(Icons.Rounded.OpenInFull, "Landscape view", Modifier.size(19.dp)) }
                    IconButton(onClick = { onShiftWeek(-1) }) { Icon(Icons.Rounded.ChevronLeft, "Previous week") }
                    IconButton(onClick = { onShiftWeek(1) }) { Icon(Icons.Rounded.ChevronRight, "Next week") }
                }
            }
        } else if (mode == TimetableTabMode.SLOT_1) {
            item(key = "slot1_header") {
                Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("NITC Slot 1", Modifier.weight(1f), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    IconButton(onClick = { fullscreenOpen = true }) { Icon(Icons.Rounded.OpenInFull, "Landscape view", Modifier.size(19.dp)) }
                    androidx.compose.material3.TextButton(onClick = { showSlotCodes = !showSlotCodes }) {
                        Text(if (showSlotCodes) "Hide codes" else "Show codes")
                    }
                }
            }
        }

        item(key = "main_mode_${mode.name}") {
            when (mode) {
                TimetableTabMode.LIVE_WEEK -> {
                    HorizontalPager(
                        state = weekPagerState,
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        pageSpacing = 18.dp,
                        beyondViewportPageCount = 0,
                        modifier = Modifier.fillMaxWidth(),
                    ) { page ->
                        val pageMondayIso = remember(page, baseMondayDate) {
                            baseMondayDate.plusWeeks((page - WEEK_PAGER_CENTER).toLong()).toString()
                        }
                        val pageBundle = remember(
                            pageMondayIso,
                            mondayIso,
                            activeWeekBundle,
                            subjects,
                            activeOverrides,
                            attendance,
                            calendarOverrides,
                            respectAcademicCalendar,
                        ) {
                            if (pageMondayIso == mondayIso) {
                                activeWeekBundle
                            } else {
                                TimetableEngine.resolveWeekSessions(
                                    mondayIso = pageMondayIso,
                                    subjects = subjects,
                                    overrides = activeOverrides,
                                    attendanceRecords = attendance,
                                    calendarOverrides = calendarOverrides,
                                    respectAcademicCalendar = respectAcademicCalendar,
                                )
                            }
                        }
                        val pageEndIso = pageBundle.days.lastOrNull()?.date ?: TimetableEngine.addDaysIso(pageMondayIso, 4L)
                        LiveTimetableSheetCard(
                            days = pageBundle.days,
                            todayIso = todayIso,
                            fullscreenTitle = "${TimetableEngine.formatShortDate(pageMondayIso)} – ${TimetableEngine.formatShortDate(pageEndIso)}",
                            fullscreenOpen = fullscreenOpen && page == weekPagerState.currentPage,
                            onDismissFullscreen = { fullscreenOpen = false },
                            onSelectSession = onSelectSession,
                            onTapEmptyCell = onOpenExtraClass,
                            onTapNonInstructionalRow = onOpenAcademicDayDetail,
                        )
                    }
                }

                TimetableTabMode.SLOT_1 -> {
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        StandardTimetableSheetCard(
                            cells = standardCells,
                            showSlotCodes = showSlotCodes,
                            fullscreenOpen = fullscreenOpen,
                            onDismissFullscreen = { fullscreenOpen = false },
                            onEditSubject = { onEditSubject(it.subject) },
                            onAssignSlot = { slotCode -> onOpenAddSubject(slotCode) },
                        )
                    }
                }

                TimetableTabMode.FRIENDS -> {
                    FriendsHubSection(
                        friends = friends,
                        mySubjects = subjects,
                        myOverrides = activeOverrides,
                        calendarOverrides = calendarOverrides,
                        respectAcademicCalendar = respectAcademicCalendar,
                        friendLink = friendLink,
                        minute = clock.minute + clock.hour * 60,
                        todayIso = todayIso,
                        onScanQr = onOpenScanFriendQr,
                        onShowMyQr = onOpenMyQr,
                        onSelectFriend = onSelectFriend,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }
        }

        if (mode != TimetableTabMode.FRIENDS) {
            item(key = "courses_section") {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (mode == TimetableTabMode.LIVE_WEEK &&
                        (subjects.isNotEmpty() || weeklyLoad.tasksDueThisWeek > 0)) {
                        WeeklyLoadInsightsStrip(weeklyLoad)
                    }
                    if (subjects.isNotEmpty()) Text("Courses", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    if (subjects.isEmpty()) {
                        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("No courses yet", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                Text("Add a course to fill your week.", fontSize = 13.sp, color = SlotOneColors.InkMuted)
                            }
                            androidx.compose.material3.TextButton(onClick = { onOpenAddSubject(null) }) {
                                Text("Add course")
                            }
                        }
                    } else {
                        SurfaceCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                        ) {
                            subjects.forEachIndexed { idx, sub ->
                                val pal = sub.color.palette()
                                val isConfirming = confirmDeleteId == sub.id

                                AnimatedContent(
                                    targetState = isConfirming,
                                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                                    label = "courseRow_${sub.id}",
                                ) { confirming ->
                                    if (confirming) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(SlotOneColors.DangerSoft)
                                                .padding(horizontal = 14.dp, vertical = 13.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = "Remove ${sub.name}?",
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = SlotOneColors.Danger,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .padding(end = 8.dp),
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Surface(
                                                    modifier = Modifier.bounceClick(onClick = { confirmDeleteId = null }),
                                                    shape = CircleShape,
                                                    color = SlotOneColors.Surface,
                                                    tonalElevation = 0.dp,
                                                    border = BorderStroke(0.75.dp, SlotOneColors.Hairline),
                                                ) {
                                                    Text(
                                                        text = "Cancel",
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = SlotOneColors.InkSecondary,
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                                    )
                                                }
                                                Surface(
                                                    modifier = Modifier.bounceClick(
                                                        haptic = true,
                                                        onClick = {
                                                            onDeleteSubject(sub.id)
                                                            confirmDeleteId = null
                                                        },
                                                    ),
                                                    shape = CircleShape,
                                                    color = SlotOneColors.DangerButton,
                                                    tonalElevation = 0.dp,
                                                ) {
                                                    Text(
                                                        text = "Delete",
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = SlotOneColors.OnDangerButton,
                                                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 6.dp),
                                                    )
                                                }
                                            }
                                        }
                                    } else {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { onEditSubject(sub) }
                                                .padding(start = 14.dp, end = 6.dp, top = 13.dp, bottom = 13.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            // Crisp vertical color accent bar
                                            Box(
                                                modifier = Modifier
                                                    .width(4.dp)
                                                    .height(40.dp)
                                                    .clip(CircleShape)
                                                    .background(pal.accent),
                                            )

                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                                    Text(
                                                        text = sub.name,
                                                        fontSize = 14.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        letterSpacing = (-0.15).sp,
                                                        color = SlotOneColors.InkPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    if (sub.instructor.isNotBlank()) {
                                                        Text(
                                                            text = sub.instructor,
                                                            fontSize = 11.5.sp,
                                                            color = SlotOneColors.InkMuted,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                    }
                                                }

                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                                ) {
                                                    sub.slots.forEach { slotCode ->
                                                        Box(
                                                            modifier = Modifier
                                                                .clip(RoundedCornerShape(7.dp))
                                                                .background(pal.fill)
                                                                .border(0.75.dp, pal.border, RoundedCornerShape(7.dp))
                                                                .padding(horizontal = 7.dp, vertical = 2.5.dp),
                                                        ) {
                                                            Text(
                                                                text = slotCode,
                                                                fontSize = 10.5.sp,
                                                                fontFamily = FontFamily.Monospace,
                                                                fontWeight = FontWeight.Bold,
                                                                color = pal.onFill,
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                            ) {
                                                StatusPill(
                                                    text = "${sub.targetAttendance}%",
                                                    bg = SlotOneColors.SurfaceMuted,
                                                    fg = SlotOneColors.InkSecondary,
                                                    border = SlotOneColors.Hairline,
                                                    mono = true,
                                                )
                                                IconButton(
                                                    onClick = { confirmDeleteId = sub.id },
                                                    modifier = Modifier.size(36.dp),
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.DeleteOutline,
                                                        contentDescription = "Remove ${sub.name}",
                                                        tint = SlotOneColors.InkMuted,
                                                        modifier = Modifier.size(18.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                if (idx < subjects.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 14.dp),
                                        thickness = 0.75.dp,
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
}

@Composable
private fun WeeklyLoadInsightsStrip(
    insights: WeeklyLoadInsights,
) {
    val hoursLabel = remember(insights.totalClassMinutes) {
        val mins = insights.totalClassMinutes
        when {
            mins <= 0 -> "0h classes"
            mins % 60 == 0 -> "${mins / 60}h classes"
            else -> "${String.format(Locale.ENGLISH, "%.1f", mins / 60.0)}h classes"
        }
    }

    val labels = listOfNotNull(
        hoursLabel,
        if (insights.labSessionCount > 0) "Labs ${insights.labSessionCount}" else null,
        if (insights.tasksDueThisWeek > 0) "Tasks due ${insights.tasksDueThisWeek}" else null,
        insights.busiestDayLabel?.let { "Busiest $it (${insights.busiestDayCount})" },
    )
    Text(labels.joinToString("  ·  "), color = SlotOneColors.InkMuted, fontSize = 13.sp)
}

@Composable
private fun FriendsHubSection(
    friends: List<FriendProfile>,
    mySubjects: List<Subject>,
    myOverrides: List<ScheduleOverride>,
    calendarOverrides: List<AcademicCalendarOverride>,
    respectAcademicCalendar: Boolean,
    friendLink: (FriendProfile) -> LinkStatus,
    minute: Int,
    todayIso: String,
    onScanQr: () -> Unit,
    onShowMyQr: () -> Unit,
    onSelectFriend: (FriendProfile) -> Unit,
    modifier: Modifier = Modifier,
) {
    val myTodayBusy = remember(mySubjects, myOverrides, calendarOverrides, respectAcademicCalendar, todayIso) {
        val mySessions = TimetableEngine.resolveSessionsForDate(
            dateStr = todayIso,
            subjects = mySubjects,
            overrides = myOverrides,
            attendanceRecords = emptyList(),
            calendarOverrides = calendarOverrides,
            respectAcademicCalendar = respectAcademicCalendar,
        ).filter { it.state != SessionState.CANCELED }
        buildSet {
            mySessions.forEach { s ->
                addAll(NitcSlots.getCoveredPeriods(s.periodId, s.spanPeriods))
            }
        }
    }

    val friendItems = remember(friends, todayIso, minute, myTodayBusy) {
        friends.map { friend ->
            val friendSubjects = FriendQrCodec.toSubjects(friend)
            val friendOverrides = friend.schedule?.overrides().orEmpty()
            val friendCal = friend.schedule?.calendar().orEmpty()
            val friendRespect = friend.schedule?.respectCalendar ?: true
            val status = computeLivePersonStatus(
                subjects = friendSubjects,
                overrides = friendOverrides,
                calendarOverrides = friendCal,
                respectAcademicCalendar = friendRespect,
                todayIso = todayIso,
                nowMinutes = minute,
            )
            val friendSessions = TimetableEngine.resolveSessionsForDate(
                dateStr = todayIso,
                subjects = friendSubjects,
                overrides = friendOverrides,
                attendanceRecords = emptyList(),
                calendarOverrides = friendCal,
                respectAcademicCalendar = friendRespect,
            ).filter { it.state != SessionState.CANCELED }
            val friendBusy = buildSet {
                friendSessions.forEach { s ->
                    addAll(NitcSlots.getCoveredPeriods(s.periodId, s.spanPeriods))
                }
            }
            val sharedFreeRemaining = NitcSlots.ALL_PERIODS.filter { p ->
                p.endMinutes > minute && p !in myTodayBusy && p !in friendBusy
            }
            Triple(friend, status, sharedFreeRemaining)
        }
    }

    val freeNowCount = remember(friendItems) {
        friendItems.count { !it.second.isInClass }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .bounceClick(haptic = true, onClick = onScanQr),
                shape = RoundedCornerShape(18.dp),
                color = SlotOneColors.AccentButton,
                tonalElevation = 0.dp,
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 14.dp, horizontal = 14.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.QrCodeScanner, null, tint = SlotOneColors.OnAccent, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Scan QR", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = SlotOneColors.OnAccent)
                }
            }

            Surface(
                modifier = Modifier
                    .weight(1f)
                    .bounceClick(haptic = true, onClick = onShowMyQr),
                shape = RoundedCornerShape(18.dp),
                color = SlotOneColors.SurfaceElevated,
                tonalElevation = 0.dp,
                border = BorderStroke(0.85.dp, SlotOneColors.HairlineStrong),
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 14.dp, horizontal = 14.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.QrCode2, null, tint = SlotOneColors.InkPrimary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("My QR code", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = SlotOneColors.InkPrimary)
                }
            }
        }

        if (friends.isEmpty()) {
            EmptyStatePlate(
                icon = Icons.Rounded.QrCodeScanner,
                title = "Share your schedule",
                subtitle = "Scan a friend’s QR code to see when you’re both free.",
                artwork = com.nitc.slotone.R.drawable.glider,
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Friends · ${friends.size}",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = SlotOneColors.InkMuted,
                )
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (freeNowCount > 0) SlotOneColors.SafeSoft else SlotOneColors.AccentSoft)
                        .border(
                            width = 0.75.dp,
                            color = if (freeNowCount > 0) SlotOneColors.SafeBorder else SlotOneColors.AccentBorder,
                            shape = CircleShape,
                        )
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    LivePulseDot(
                        color = if (freeNowCount > 0) SlotOneColors.Safe else SlotOneColors.Accent,
                        size = 5.5.dp,
                    )
                    Text(
                        text = if (freeNowCount > 0) "$freeNowCount free right now" else "All in class",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (freeNowCount > 0) SlotOneColors.Safe else SlotOneColors.Accent,
                    )
                }
            }

            SurfaceCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
                friendItems.forEachIndexed { idx, (friend, status, sharedFree) ->
                    val statusTint = if (status.isInClass) SlotOneColors.Accent else SlotOneColors.Safe
                    val statusBg = if (status.isInClass) SlotOneColors.AccentSoft else SlotOneColors.SafeSoft
                    val statusBorder = if (status.isInClass) SlotOneColors.AccentBorder else SlotOneColors.SafeBorder

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectFriend(friend) }
                            .padding(horizontal = 14.dp, vertical = 13.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            // 44dp Avatar with status ring
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(statusBg)
                                    .border(1.25.dp, statusBorder, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = friend.name.take(2).uppercase(),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = statusTint,
                                )
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = friend.name,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SlotOneColors.InkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${friendLink(friend).label} · ${status.detail}",
                                    fontSize = 11.5.sp,
                                    color = SlotOneColors.InkMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            StatusPill(
                                text = status.label,
                                bg = statusBg,
                                fg = statusTint,
                                border = statusBorder,
                            )

                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = "View timetable",
                                tint = SlotOneColors.InkSubtle,
                                modifier = Modifier.size(18.dp),
                            )
                        }

                        // Compact Shared-Free Availability Rail (when mutual free slots remain today)
                        if (sharedFree.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 56.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Text(
                                    text = "Free together:",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = SlotOneColors.InkMuted,
                                )
                                sharedFree.take(3).forEach { p ->
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(SlotOneColors.SafeSoft)
                                            .border(0.6.dp, SlotOneColors.SafeBorder, RoundedCornerShape(6.dp))
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                    ) {
                                        Text(
                                            text = p.startTime,
                                            fontSize = 10.sp,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.SemiBold,
                                            color = SlotOneColors.Safe,
                                        )
                                    }
                                }
                                if (sharedFree.size > 3) {
                                    Text(
                                        text = "+${sharedFree.size - 3}",
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.SemiBold,
                                        color = SlotOneColors.InkMuted,
                                    )
                                }
                            }
                        }
                    }

                    if (idx < friendItems.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            thickness = 0.75.dp,
                            color = SlotOneColors.Hairline,
                        )
                    }
                }
            }
        }
    }
}
