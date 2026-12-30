@file:OptIn(ExperimentalLayoutApi::class)

package com.nitc.slotone.ui.screens

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.TrendingUp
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nitc.slotone.data.FriendQrCodec
import com.nitc.slotone.data.LinkStatus
import com.nitc.slotone.engine.TimetableEngine
import com.nitc.slotone.model.AcademicCalendarOverride
import com.nitc.slotone.model.AcademicDayInfo
import com.nitc.slotone.model.AttendanceRecord
import com.nitc.slotone.model.FriendProfile
import com.nitc.slotone.model.OverrideType
import com.nitc.slotone.model.PeriodId
import com.nitc.slotone.model.ResolvedClassSession
import com.nitc.slotone.model.ScheduleOverride
import com.nitc.slotone.model.StudentTask
import com.nitc.slotone.model.Subject
import com.nitc.slotone.model.WeeklyLoadInsights
import com.nitc.slotone.ui.components.EmptyStatePlate
import com.nitc.slotone.ui.components.LiveTimetableSheetCard
import com.nitc.slotone.ui.components.SegmentedPillBar
import com.nitc.slotone.ui.components.StandardTimetableSheetCard
import com.nitc.slotone.ui.components.StatusPill
import com.nitc.slotone.ui.components.SurfaceCard
import com.nitc.slotone.ui.components.bounceClick
import com.nitc.slotone.ui.components.currentMinute
import com.nitc.slotone.ui.sheets.computeLivePersonStatus
import com.nitc.slotone.ui.theme.SlotOneColors
import com.nitc.slotone.ui.theme.palette
import kotlinx.coroutines.flow.distinctUntilChanged
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale

private enum class TimetableTabMode {
    LIVE_WEEK,
    SLOT_1,
    FRIENDS,
}

private val TIMETABLE_MODE_LABELS = listOf("Week", "Slot 1", "Friends")
private const val WEEK_PAGER_CENTER = 500

/**
 * Clean Dedicated Timetable, Courses & Friends Hub:
 * - "Week": Swipeable HorizontalPager weekly live cards + Weekly Load Insights strip
 * - "Slot 1": NITC Master Sheet + Enriched Course Management
 * - "Friends": QR Code Share & Scan + Live Free-Now Summary & Friend Comparison
 */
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
        contentPadding = PaddingValues(top = 12.dp, bottom = 106.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. Shared Gliding 3-Way Segmented Switch
        item(key = "tt_segmented_bar") {
            SegmentedPillBar(
                items = TIMETABLE_MODE_LABELS,
                selectedIndex = mode.ordinal,
                onSelect = { idx -> mode = TimetableTabMode.entries[idx] },
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }

        // 2. Contextual Header Bar (Week Stepper or Slot 1 Actions)
        if (mode == TimetableTabMode.LIVE_WEEK) {
            item(key = "week_nav") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onJumpToDate(todayIso) },
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "${TimetableEngine.formatShortDate(mondayIso)} – ${TimetableEngine.formatShortDate(weekEndIso)}",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.3).sp,
                            color = SlotOneColors.InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = if (isCurrentWeek) "This week" else "Weekly schedule",
                                fontSize = 11.sp,
                                color = SlotOneColors.InkMuted,
                            )
                            if (!isCurrentWeek) {
                                Text(
                                    text = "· Back to today",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SlotOneColors.Accent,
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .bounceClick(onClick = { onShiftWeek(-1) }),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.ChevronLeft,
                                contentDescription = "Previous week",
                                tint = SlotOneColors.InkSecondary,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .bounceClick(onClick = { onShiftWeek(1) }),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.ChevronRight,
                                contentDescription = "Next week",
                                tint = SlotOneColors.InkSecondary,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                        Surface(
                            modifier = Modifier
                                .size(34.dp)
                                .bounceClick(onClick = { fullscreenOpen = true }),
                            shape = CircleShape,
                            color = SlotOneColors.Surface,
                            border = BorderStroke(0.75.dp, SlotOneColors.Hairline),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Rounded.OpenInFull,
                                    contentDescription = "Landscape view",
                                    tint = SlotOneColors.InkSecondary,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        }
                        Surface(
                            modifier = Modifier
                                .size(34.dp)
                                .bounceClick(haptic = true, onClick = { onOpenAddSubject(null) }),
                            shape = CircleShape,
                            color = SlotOneColors.Action,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Rounded.Add,
                                    contentDescription = "Add course",
                                    tint = SlotOneColors.OnAction,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }

            // 2b. Compact Weekly Load Insights Strip
            if (subjects.isNotEmpty() || weeklyLoad.tasksDueThisWeek > 0) {
                item(key = "weekly_load_insights") {
                    WeeklyLoadInsightsStrip(
                        insights = weeklyLoad,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }
        } else if (mode == TimetableTabMode.SLOT_1) {
            item(key = "slot1_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = "NITC Slot 1",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.3).sp,
                            color = SlotOneColors.InkPrimary,
                        )
                        Text(
                            text = "Master timetable grid",
                            fontSize = 11.sp,
                            color = SlotOneColors.InkMuted,
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val codesBg by animateColorAsState(
                            if (showSlotCodes) SlotOneColors.Action else SlotOneColors.Surface,
                            label = "codesBg",
                        )
                        val codesFg by animateColorAsState(
                            if (showSlotCodes) SlotOneColors.OnAction else SlotOneColors.InkSecondary,
                            label = "codesFg",
                        )
                        Surface(
                            modifier = Modifier.bounceClick(haptic = true, onClick = { showSlotCodes = !showSlotCodes }),
                            shape = CircleShape,
                            color = codesBg,
                            border = BorderStroke(0.75.dp, if (showSlotCodes) SlotOneColors.Action else SlotOneColors.Hairline),
                        ) {
                            Text(
                                text = "Codes",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = codesFg,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            )
                        }

                        Surface(
                            modifier = Modifier
                                .size(34.dp)
                                .bounceClick(onClick = { fullscreenOpen = true }),
                            shape = CircleShape,
                            color = SlotOneColors.Surface,
                            border = BorderStroke(0.75.dp, SlotOneColors.Hairline),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Rounded.OpenInFull,
                                    contentDescription = "Landscape view",
                                    tint = SlotOneColors.InkSecondary,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .size(34.dp)
                                .bounceClick(haptic = true, onClick = { onOpenAddSubject(null) }),
                            shape = CircleShape,
                            color = SlotOneColors.Action,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Rounded.Add,
                                    contentDescription = "Add course",
                                    tint = SlotOneColors.OnAction,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Main Mode Content (Instant zero-jank switch; HorizontalPager at beyondViewportPageCount = 0)
        item(key = "main_mode_${mode.name}") {
            when (mode) {
                TimetableTabMode.LIVE_WEEK -> {
                    HorizontalPager(
                        state = weekPagerState,
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        pageSpacing = 20.dp,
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

        // 4. Enriched Courses List (visible in Week & Slot 1 modes)
        if (mode != TimetableTabMode.FRIENDS) {
            item(key = "courses_section") {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Courses",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = SlotOneColors.InkPrimary,
                        )
                        StatusPill(
                            text = "${subjects.size} enrolled",
                            bg = SlotOneColors.SurfaceMuted,
                            fg = SlotOneColors.InkSecondary,
                        )
                    }

                    if (subjects.isEmpty()) {
                        EmptyStatePlate(
                            icon = Icons.Rounded.School,
                            title = "No courses yet",
                            subtitle = "Add your NITC Slot System 1 courses to build your weekly timetable.",
                            ctaLabel = "Add First Course",
                            onCta = { onOpenAddSubject(null) },
                        )
                    } else {
                        SurfaceCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                        ) {
                            subjects.forEachIndexed { idx, sub ->
                                val pal = sub.color.palette()
                                val isConfirming = confirmDeleteId == sub.id

                                if (isConfirming) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(SlotOneColors.DangerSoft)
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "Remove ${sub.name}?",
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = SlotOneColors.Danger,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(
                                                text = "Cancel",
                                                fontSize = 12.sp,
                                                color = SlotOneColors.InkSecondary,
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .clickable { confirmDeleteId = null }
                                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                            )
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
                                            ) {
                                                Text(
                                                    text = "Delete",
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = Color.White,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onEditSubject(sub) }
                                            .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        // Crisp color accent bar
                                        Box(
                                            modifier = Modifier
                                                .width(4.dp)
                                                .height(38.dp)
                                                .clip(CircleShape)
                                                .background(pal.accent),
                                        )

                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                                Text(
                                                    text = sub.name,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = SlotOneColors.InkPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                if (sub.instructor.isNotBlank()) {
                                                    Text(
                                                        text = sub.instructor,
                                                        fontSize = 11.sp,
                                                        color = SlotOneColors.InkMuted,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }

                                            // Individual monospace slot pills
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                sub.slots.forEach { slotCode ->
                                                    Box(
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(7.dp))
                                                            .background(pal.fill)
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

                                        // Target attendance badge + remove action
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
                                                modifier = Modifier.size(34.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.DeleteOutline,
                                                    contentDescription = "Remove ${sub.name}",
                                                    tint = SlotOneColors.InkMuted.copy(alpha = 0.72f),
                                                    modifier = Modifier.size(17.dp),
                                                )
                                            }
                                        }
                                    }
                                }

                                if (idx < subjects.lastIndex) {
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
    }
}

@Composable
private fun WeeklyLoadInsightsStrip(
    insights: WeeklyLoadInsights,
    modifier: Modifier = Modifier,
) {
    val hoursLabel = remember(insights.totalClassMinutes) {
        val mins = insights.totalClassMinutes
        when {
            mins <= 0 -> "0h classes"
            mins % 60 == 0 -> "${mins / 60}h classes"
            else -> "${String.format(Locale.ENGLISH, "%.1f", mins / 60.0)}h classes"
        }
    }

    SurfaceCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            InsightMetricChip(
                icon = Icons.Rounded.Schedule,
                label = hoursLabel,
                bg = SlotOneColors.AccentSoft,
                fg = SlotOneColors.Accent,
            )

            if (insights.labSessionCount > 0) {
                InsightMetricChip(
                    icon = Icons.Rounded.Science,
                    label = if (insights.labSessionCount == 1) "1 lab" else "${insights.labSessionCount} labs",
                    bg = SlotOneColors.FestSoft,
                    fg = SlotOneColors.Fest,
                )
            }

            if (insights.tasksDueThisWeek > 0) {
                InsightMetricChip(
                    icon = Icons.Rounded.TaskAlt,
                    label = if (insights.tasksDueThisWeek == 1) "1 task due" else "${insights.tasksDueThisWeek} tasks due",
                    bg = SlotOneColors.WarningSoft,
                    fg = SlotOneColors.Warning,
                )
            }

            if (insights.busiestDayLabel != null && insights.busiestDayCount > 0) {
                InsightMetricChip(
                    icon = Icons.Rounded.TrendingUp,
                    label = "Peak: ${insights.busiestDayLabel} · ${insights.busiestDayCount}",
                    bg = SlotOneColors.SurfaceMuted,
                    fg = SlotOneColors.InkSecondary,
                )
            }
        }
    }
}

@Composable
private fun InsightMetricChip(
    icon: ImageVector,
    label: String,
    bg: Color,
    fg: Color,
) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(13.dp),
        )
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            maxLines = 1,
        )
    }
}

@Composable
private fun FriendsHubSection(
    friends: List<FriendProfile>,
    friendLink: (FriendProfile) -> LinkStatus,
    minute: Int,
    todayIso: String,
    onScanQr: () -> Unit,
    onShowMyQr: () -> Unit,
    onSelectFriend: (FriendProfile) -> Unit,
    modifier: Modifier = Modifier,
) {
    val friendStatuses = remember(friends, todayIso, minute) {
        friends.map { friend ->
            val friendSubjects = FriendQrCodec.toSubjects(friend)
            val status = computeLivePersonStatus(
                subjects = friendSubjects,
                overrides = friend.schedule?.overrides().orEmpty(),
                calendarOverrides = friend.schedule?.calendar().orEmpty(),
                respectAcademicCalendar = friend.schedule?.respectCalendar ?: true,
                todayIso = todayIso,
                nowMinutes = minute,
            )
            friend to status
        }
    }

    val freeNowCount = remember(friendStatuses) {
        friendStatuses.count { !it.second.isInClass }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Quick Action Pair: Scan QR & My QR
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .bounceClick(haptic = true, onClick = onScanQr),
                shape = RoundedCornerShape(18.dp),
                color = SlotOneColors.Action,
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 14.dp, horizontal = 14.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.QrCodeScanner, null, tint = SlotOneColors.OnAction, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Scan Friend QR", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = SlotOneColors.OnAction)
                }
            }

            Surface(
                modifier = Modifier
                    .weight(1f)
                    .bounceClick(haptic = true, onClick = onShowMyQr),
                shape = RoundedCornerShape(18.dp),
                color = SlotOneColors.Surface,
                border = BorderStroke(0.75.dp, SlotOneColors.Hairline),
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 14.dp, horizontal = 14.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.QrCode2, null, tint = SlotOneColors.InkPrimary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("My QR Code", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = SlotOneColors.InkPrimary)
                }
            }
        }

        if (friends.isEmpty()) {
            EmptyStatePlate(
                icon = Icons.Rounded.QrCodeScanner,
                title = "Add Friends via QR",
                subtitle = "Scan a live code to follow changes and find free slots together. Older codes save an offline copy.",
                ctaLabel = "Scan Friend QR",
                onCta = onScanQr,
            )
        } else {
            // Crisp live free-now summary eyebrow
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "CAMPUS CIRCLE · ${friends.size}",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.7.sp,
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
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (freeNowCount > 0) SlotOneColors.Safe else SlotOneColors.Accent),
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
                friendStatuses.forEachIndexed { idx, (friend, status) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectFriend(friend) }
                            .padding(horizontal = 14.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(if (status.isInClass) SlotOneColors.AccentSoft else SlotOneColors.SafeSoft),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = friend.name.take(2).uppercase(),
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (status.isInClass) SlotOneColors.Accent else SlotOneColors.Safe,
                            )
                        }

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = friend.name,
                                fontSize = 14.sp,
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
                            bg = if (status.isInClass) SlotOneColors.AccentSoft else SlotOneColors.SafeSoft,
                            fg = if (status.isInClass) SlotOneColors.Accent else SlotOneColors.Safe,
                        )
                    }

                    if (idx < friendStatuses.lastIndex) {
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
