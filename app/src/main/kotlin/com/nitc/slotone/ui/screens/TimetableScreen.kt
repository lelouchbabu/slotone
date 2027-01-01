package com.nitc.slotone.ui.screens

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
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
import com.nitc.slotone.ui.components.LiveTimetableSheetCard
import com.nitc.slotone.ui.components.SectionTabs
import com.nitc.slotone.ui.components.StandardTimetableSheetCard
import com.nitc.slotone.ui.components.bounceClick
import com.nitc.slotone.ui.components.currentMinute
import com.nitc.slotone.ui.sheets.computeLivePersonStatus
import com.nitc.slotone.ui.theme.SlotOneColors
import com.nitc.slotone.ui.theme.palette
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.flow.distinctUntilChanged

private enum class TimetableTabMode {
    LIVE_WEEK,
    SLOT_1,
    FRIENDS,
}

private val TIMETABLE_MODE_LABELS = listOf("Week", "Slot 1", "Friends")
private const val WEEK_PAGER_CENTER = 500
private val ActionButtonShape = RoundedCornerShape(8.dp)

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
    onOpenDay: (String) -> Unit,
    onSelectSession: (ResolvedClassSession) -> Unit,
    onOpenExtraClass: (dateIso: String, periodId: PeriodId?) -> Unit,
    onOpenAddSubject: (slotCode: String?) -> Unit,
    onEditSubject: (Subject) -> Unit,
    onDeleteSubject: (String) -> Unit,
    onOpenAcademicDayDetail: (AcademicDayInfo) -> Unit,
    onOpenScanFriendQr: () -> Unit,
    onOpenMyQr: () -> Unit,
    onSelectFriend: (FriendProfile) -> Unit,
    onOpenGroupFree: () -> Unit = {},
    onOpenExportImage: () -> Unit = {},
    tasks: List<StudentTask> = emptyList(),
) {
    val clock = currentMinute()
    val todayIso = clock.toLocalDate().toString()
    val baseMondayIso = remember(todayIso) { TimetableEngine.getMondayOfWeek(todayIso) }
    val baseMondayDate = remember(baseMondayIso) { LocalDate.parse(baseMondayIso) }

    var mode by rememberSaveable { mutableStateOf(TimetableTabMode.LIVE_WEEK) }
    var showSlotCodes by rememberSaveable { mutableStateOf(subjects.isEmpty()) }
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

    val weekEndIso = activeWeekBundle.days.lastOrNull()?.date ?: TimetableEngine.addDaysIso(mondayIso, 4L)
    val weekDayRangeLabel = remember(activeWeekBundle) {
        val dayNums = activeWeekBundle.days.mapNotNull { it.academicDay.instructionalDayNumber }
        when {
            dayNums.size >= 2 -> "D${dayNums.first()}–D${dayNums.last()}"
            dayNums.size == 1 -> "Day ${dayNums.first()}"
            else -> activeWeekBundle.days.firstOrNull { !it.academicDay.hasRegularClasses }?.academicDay?.kind?.label
        }
    }

    val isFirstUseWeek = subjects.isEmpty() && activeWeekBundle.days.all { it.sessions.isEmpty() }

    val weeklyLoad = remember(activeWeekBundle, tasks) {
        val sessionsByDate = activeWeekBundle.days.associate { it.date to it.sessions }
        TimetableEngine.computeWeeklyLoad(
            mondayIso = activeWeekBundle.mondayIso,
            weekSessions = sessionsByDate,
            tasks = tasks,
        )
    }

    val c = SlotOneColors

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 6.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "mode") {
            SectionTabs(
                items = TIMETABLE_MODE_LABELS,
                selectedIndex = mode.ordinal,
                onSelect = { mode = TimetableTabMode.entries[it] },
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        }

        if (mode == TimetableTabMode.LIVE_WEEK) {
            item(key = "week_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clickable(onClickLabel = "Jump to this week") { onJumpToDate(todayIso) },
                        ) {
                            BasicText(
                                text = "${TimetableEngine.formatShortDate(mondayIso)} – ${TimetableEngine.formatShortDate(weekEndIso)}",
                                modifier = Modifier.semantics { heading() },
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    color = c.InkPrimary,
                                    fontFeatureSettings = "tnum",
                                ),
                                autoSize = TextAutoSize.StepBased(20.sp, 30.sp, 0.5.sp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { onShiftWeek(-1) },
                                modifier = Modifier.size(38.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ChevronLeft,
                                    contentDescription = "Previous week",
                                    tint = c.InkPrimary,
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                            IconButton(
                                onClick = { onShiftWeek(1) },
                                modifier = Modifier.size(38.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = "Next week",
                                    tint = c.InkPrimary,
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f, fill = false),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (isCurrentWeek) {
                                Text(
                                    text = "This week",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = c.Accent,
                                    maxLines = 1,
                                )
                            } else {
                                Text(
                                    text = "Jump to today",
                                    modifier = Modifier
                                        .clickable(role = Role.Button) { onJumpToDate(todayIso) }
                                        .padding(vertical = 4.dp),
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = c.Accent,
                                    maxLines = 1,
                                )
                            }
                            if (!weekDayRangeLabel.isNullOrBlank()) {
                                Text(
                                    text = "· $weekDayRangeLabel",
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Medium,
                                    color = c.InkMuted,
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        if (!isFirstUseWeek) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (subjects.isNotEmpty()) {
                                    InlineActionLink(
                                        icon = Icons.Rounded.Image,
                                        label = "Export",
                                        contentDescription = "Export timetable image",
                                        onClick = onOpenExportImage,
                                    )
                                }
                                InlineActionLink(
                                    icon = Icons.Rounded.OpenInFull,
                                    label = "Rotate",
                                    contentDescription = "Landscape view",
                                    onClick = { fullscreenOpen = true },
                                )
                            }
                        }
                    }
                }
            }
        } else if (mode == TimetableTabMode.SLOT_1) {
            item(key = "slot1_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    BasicText(
                        text = "Slot System 1",
                        modifier = Modifier.semantics { heading() },
                        style = MaterialTheme.typography.headlineMedium.copy(color = c.InkPrimary),
                        autoSize = TextAutoSize.StepBased(20.sp, 30.sp, 0.5.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = if (showSlotCodes) "Hide codes" else "Show codes",
                            modifier = Modifier
                                .semantics { selected = showSlotCodes }
                                .clickable(role = Role.Button) { showSlotCodes = !showSlotCodes }
                                .padding(vertical = 4.dp),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (showSlotCodes) c.Accent else c.InkSecondary,
                            maxLines = 1,
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (subjects.isNotEmpty()) {
                                InlineActionLink(
                                    icon = Icons.Rounded.Image,
                                    label = "Export",
                                    contentDescription = "Export timetable image",
                                    onClick = onOpenExportImage,
                                )
                            }
                            InlineActionLink(
                                icon = Icons.Rounded.OpenInFull,
                                label = "Rotate",
                                contentDescription = "Landscape view",
                                onClick = { fullscreenOpen = true },
                            )
                        }
                    }
                }
            }
        }

        item(key = "main_mode_${mode.name}") {
            when (mode) {
                TimetableTabMode.LIVE_WEEK -> {
                    if (isFirstUseWeek) {
                        EmptyWeekSection(
                            onAddCourse = { onOpenAddSubject(null) },
                            onExploreSlot1 = {
                                showSlotCodes = true
                                mode = TimetableTabMode.SLOT_1
                            },
                            modifier = Modifier.padding(horizontal = 20.dp),
                        )
                    } else {
                        HorizontalPager(
                            state = weekPagerState,
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            pageSpacing = 12.dp,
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
                }

                TimetableTabMode.SLOT_1 -> {
                    Box(modifier = Modifier.padding(horizontal = 12.dp)) {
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
                    FriendsSection(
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
                        onOpenGroupFree = onOpenGroupFree,
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                }
            }
        }

        if (mode != TimetableTabMode.FRIENDS) {
            val showWeeklyLoad = mode == TimetableTabMode.LIVE_WEEK &&
                (subjects.isNotEmpty() || weeklyLoad.tasksDueThisWeek > 0)
            val showCoursesSection = subjects.isNotEmpty() || mode == TimetableTabMode.SLOT_1

            if (showWeeklyLoad) {
                item(key = "weekly_load") {
                    Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                        WeeklyLoadChart(weeklyLoad, activeWeekBundle.days, onOpenDay)
                    }
                }
            }

            if (showCoursesSection) {
                item(key = "courses_section") {
                    CoursesOpenList(
                        subjects = subjects,
                        friends = friends,
                        confirmDeleteId = confirmDeleteId,
                        onRequestDelete = { confirmDeleteId = it },
                        onCancelDelete = { confirmDeleteId = null },
                        onConfirmDelete = { id ->
                            onDeleteSubject(id)
                            confirmDeleteId = null
                        },
                        onEditSubject = onEditSubject,
                        onAddCourse = { onOpenAddSubject(null) },
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun InlineActionLink(
    icon: ImageVector,
    label: String,
    contentDescription: String,
    onClick: () -> Unit,
) {
    val c = SlotOneColors
    Row(
        modifier = Modifier
            .heightIn(min = 32.dp)
            .semantics(mergeDescendants = true) { this.contentDescription = contentDescription }
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = c.InkSecondary,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = label,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            color = c.InkSecondary,
            maxLines = 1,
        )
    }
}

@Composable
private fun EmptyWeekSection(
    onAddCourse: () -> Unit,
    onExploreSlot1: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = SlotOneColors
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        HorizontalDivider(thickness = 1.dp, color = c.HairlineStrong)

        Column(
            modifier = Modifier.padding(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "SLOT SYSTEM 1 · WINTER 2026–27",
                fontSize = 10.5.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.8.sp,
                color = c.InkSubtle,
            )
            Text(
                text = "No courses scheduled",
                fontSize = 20.sp,
                lineHeight = 26.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.4).sp,
                color = c.InkPrimary,
            )
            Text(
                text = "Assign your NITC slots once. Holidays, exams, and timetable swaps update automatically.",
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = c.InkMuted,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Surface(
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .bounceClick(haptic = true, onClick = onAddCourse),
                    shape = ActionButtonShape,
                    color = c.Action,
                    shadowElevation = 0.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = c.OnAction,
                            modifier = Modifier.size(17.dp),
                        )
                        Text(
                            text = "Add course",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = c.OnAction,
                        )
                    }
                }

                Text(
                    text = "Browse Slot 1",
                    modifier = Modifier
                        .clickable(role = Role.Button, onClick = onExploreSlot1)
                        .padding(vertical = 10.dp),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = c.Accent,
                )
            }
        }

        HorizontalDivider(thickness = 0.75.dp, color = c.Hairline)
    }
}

@Composable
private fun CoursesOpenList(
    subjects: List<Subject>,
    friends: List<FriendProfile>,
    confirmDeleteId: String?,
    onRequestDelete: (String) -> Unit,
    onCancelDelete: () -> Unit,
    onConfirmDelete: (String) -> Unit,
    onEditSubject: (Subject) -> Unit,
    onAddCourse: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = SlotOneColors
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Courses",
                    modifier = Modifier.semantics { heading() },
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.3).sp,
                    color = c.InkPrimary,
                )
                if (subjects.isNotEmpty()) {
                    Text(
                        text = "${subjects.size}",
                        fontSize = 13.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Medium,
                        color = c.InkMuted,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                    )
                }
            }

            Row(
                modifier = Modifier
                    .heightIn(min = 36.dp)
                    .clickable(role = Role.Button, onClick = onAddCourse)
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    tint = c.Accent,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "Add course",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = c.Accent,
                )
            }
        }

        HorizontalDivider(thickness = 1.dp, color = c.HairlineStrong)

        if (subjects.isEmpty()) {
            Text(
                text = "Tap any slot cell above to assign a course, or add one directly.",
                modifier = Modifier.padding(vertical = 16.dp),
                fontSize = 13.5.sp,
                lineHeight = 19.sp,
                color = c.InkMuted,
            )
            HorizontalDivider(thickness = 0.75.dp, color = c.Hairline)
        } else {
            subjects.forEachIndexed { idx, sub ->
                val isConfirming = confirmDeleteId == sub.id
                val pal = sub.color.palette()

                if (isConfirming) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(c.DangerSoft)
                            .padding(horizontal = 10.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Remove ${sub.name}?",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = c.Danger,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp),
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Cancel",
                                modifier = Modifier
                                    .clickable(role = Role.Button, onClick = onCancelDelete)
                                    .padding(vertical = 4.dp),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = c.InkSecondary,
                            )
                            Text(
                                text = "Delete",
                                modifier = Modifier
                                    .clickable(role = Role.Button) { onConfirmDelete(sub.id) }
                                    .padding(vertical = 4.dp),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = c.Danger,
                            )
                        }
                    }
                } else {
                    val sharedFriends = remember(sub.slots, friends) {
                        sub.slots.flatMap { sl -> TimetableEngine.friendsSharingSlot(sl, friends) }
                            .distinctBy { it.id }
                    }
                    val secondaryMeta = remember(sub.instructor, sharedFriends) {
                        val sharedTag = if (sharedFriends.isNotEmpty()) {
                            val names = sharedFriends.take(2).joinToString(", ") { it.name.substringBefore(" ") }
                            "With $names" + if (sharedFriends.size > 2) " +${sharedFriends.size - 2}" else ""
                        } else {
                            null
                        }
                        listOfNotNull(
                            sub.instructor.takeIf { it.isNotBlank() },
                            sharedTag,
                        ).joinToString(" · ")
                    }
                    val slotLine = remember(sub.slots) { sub.slots.joinToString(" · ") }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onEditSubject(sub) }
                            .padding(vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(34.dp)
                                .clip(RoundedCornerShape(1.5.dp))
                                .background(pal.accent),
                        )

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = sub.name,
                                fontSize = 15.5.sp,
                                lineHeight = 20.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = (-0.2).sp,
                                color = c.InkPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = slotLine,
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold,
                                    color = c.InkSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                Text(
                                    text = "· ${sub.targetAttendance}%",
                                    fontSize = 11.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Medium,
                                    color = c.InkSubtle,
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                    maxLines = 1,
                                )
                            }
                            if (secondaryMeta.isNotBlank()) {
                                Text(
                                    text = secondaryMeta,
                                    fontSize = 12.sp,
                                    color = c.InkMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        IconButton(
                            onClick = { onRequestDelete(sub.id) },
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Remove ${sub.name}",
                                tint = c.InkSubtle,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                if (idx < subjects.lastIndex) {
                    HorizontalDivider(thickness = 0.75.dp, color = c.Hairline)
                }
            }
        }
    }
}

@Composable
private fun FriendsSection(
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
    onOpenGroupFree: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = SlotOneColors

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
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            BasicText(
                text = "Friends",
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineMedium.copy(color = c.InkPrimary),
                autoSize = TextAutoSize.StepBased(20.sp, 30.sp, 0.5.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            if (friends.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (freeNowCount > 0) "$freeNowCount of ${friends.size} free now" else "All ${friends.size} in class",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (freeNowCount > 0) c.Safe else c.InkMuted,
                        maxLines = 1,
                    )
                    if (friends.size >= 2) {
                        Text(
                            text = "Group free",
                            modifier = Modifier
                                .clickable(role = Role.Button, onClick = onOpenGroupFree)
                                .padding(vertical = 4.dp),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = c.Accent,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .bounceClick(haptic = true, onClick = onScanQr),
                shape = ActionButtonShape,
                color = c.Action,
                shadowElevation = 0.dp,
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 11.dp, horizontal = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.QrCodeScanner, null, tint = c.OnAction, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(7.dp))
                    Text("Scan QR", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = c.OnAction)
                }
            }

            Surface(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .bounceClick(haptic = true, onClick = onShowMyQr),
                shape = ActionButtonShape,
                color = c.Surface,
                border = BorderStroke(1.dp, c.HairlineStrong),
                shadowElevation = 0.dp,
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 11.dp, horizontal = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.QrCode2, null, tint = c.InkPrimary, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(7.dp))
                    Text("My QR", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = c.InkPrimary)
                }
            }
        }

        if (friends.isEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                HorizontalDivider(thickness = 1.dp, color = c.HairlineStrong)
                Column(
                    modifier = Modifier.padding(vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Compare schedules",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.3).sp,
                        color = c.InkPrimary,
                    )
                    Text(
                        text = "Scan a friend’s QR code to check who’s in class and find shared free hours.",
                        fontSize = 13.5.sp,
                        lineHeight = 19.5.sp,
                        color = c.InkMuted,
                    )
                }
                HorizontalDivider(thickness = 0.75.dp, color = c.Hairline)
            }
        } else {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(thickness = 1.dp, color = c.HairlineStrong)

                friendItems.forEachIndexed { idx, (friend, status, sharedFree) ->
                    val statusTint = if (status.isInClass) c.Accent else c.Safe
                    val sharedTimes = remember(sharedFree) {
                        val shown = sharedFree.take(4).joinToString(" · ") { it.startTime }
                        if (sharedFree.size > 4) "$shown +${sharedFree.size - 4}" else shown
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectFriend(friend) }
                            .padding(vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(36.dp)
                                .clip(RoundedCornerShape(1.5.dp))
                                .background(statusTint),
                        )

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = friend.name,
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = c.InkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp),
                                )
                                Text(
                                    text = status.label,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = statusTint,
                                    maxLines = 1,
                                )
                            }

                            Text(
                                text = "${status.detail} · ${friendLink(friend).label}",
                                fontSize = 12.5.sp,
                                color = c.InkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )

                            if (sharedTimes.isNotEmpty()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "Free together",
                                        fontSize = 11.5.sp,
                                        color = c.InkSubtle,
                                    )
                                    Text(
                                        text = sharedTimes,
                                        fontSize = 11.5.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Medium,
                                        color = c.Safe,
                                        style = TextStyle(fontFeatureSettings = "tnum"),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }

                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "View timetable",
                            tint = c.InkSubtle,
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    if (idx < friendItems.lastIndex) {
                        HorizontalDivider(thickness = 0.75.dp, color = c.Hairline)
                    }
                }
            }
        }
    }
}
