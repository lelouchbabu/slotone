package com.nitc.slotone.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nitc.slotone.data.FriendQrCodec
import com.nitc.slotone.engine.TimetableEngine
import com.nitc.slotone.model.AcademicCalendarOverride
import com.nitc.slotone.model.AcademicDayInfo
import com.nitc.slotone.model.AttendanceRecord
import com.nitc.slotone.model.FriendProfile
import com.nitc.slotone.model.OverrideType
import com.nitc.slotone.model.PeriodId
import com.nitc.slotone.model.ResolvedClassSession
import com.nitc.slotone.model.ScheduleOverride
import com.nitc.slotone.model.Subject
import com.nitc.slotone.ui.components.LiveTimetableSheetCard
import com.nitc.slotone.ui.components.StandardTimetableSheetCard
import com.nitc.slotone.ui.components.StatusPill
import com.nitc.slotone.ui.components.SurfaceCard
import com.nitc.slotone.ui.components.bounceClick
import com.nitc.slotone.ui.sheets.computeLivePersonStatus
import com.nitc.slotone.ui.theme.SlotOneColors
import com.nitc.slotone.ui.theme.palette
import kotlinx.coroutines.flow.distinctUntilChanged
import java.time.LocalDate
import java.time.temporal.ChronoUnit

private enum class TimetableTabMode {
    LIVE_WEEK,
    SLOT_1,
    FRIENDS,
}

private const val WEEK_PAGER_CENTER = 500

/**
 * Clean Dedicated Timetable, Courses & Friends Hub:
 * - "Week": Swipeable HorizontalPager weekly live cards with NITC holidays/exams/swaps
 * - "Slot 1": NITC Master Sheet + Course Management
 * - "Friends": QR Code Share & Scan + Friend Live Status & Free Together comparison
 */
@Composable
fun TimetableScreen(
    subjects: List<Subject>,
    overrides: List<ScheduleOverride>,
    attendance: List<AttendanceRecord>,
    calendarOverrides: List<AcademicCalendarOverride>,
    friends: List<FriendProfile>,
    friendLink: (FriendProfile) -> com.nitc.slotone.data.LinkStatus,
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
) {
    val clock = com.nitc.slotone.ui.components.currentMinute()
    val todayIso = clock.toLocalDate().toString()
    val baseMondayIso = remember(todayIso) { TimetableEngine.getMondayOfWeek(todayIso) }
    val baseMondayDate = remember(baseMondayIso) { LocalDate.parse(baseMondayIso) }

    var mode by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(TimetableTabMode.LIVE_WEEK) }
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

    val currentMonday by androidx.compose.runtime.rememberUpdatedState(mondayIso)
    // Sync swipe -> mondayIso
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

    // Sync external arrow/Today clicks -> smooth pager animation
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

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 12.dp, bottom = 106.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. Minimal 3-Way Segmented Switch + Contextual Actions
        item(key = "tt_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = SlotOneColors.SurfaceMuted,
                ) {
                    Row(modifier = Modifier.padding(3.dp)) {
                        SegmentPill(
                            label = "Week",
                            selected = mode == TimetableTabMode.LIVE_WEEK,
                            onClick = { mode = TimetableTabMode.LIVE_WEEK },
                        )
                        SegmentPill(
                            label = "Slot 1",
                            selected = mode == TimetableTabMode.SLOT_1,
                            onClick = { mode = TimetableTabMode.SLOT_1 },
                        )
                        SegmentPill(
                            label = "Friends",
                            selected = mode == TimetableTabMode.FRIENDS,
                            onClick = { mode = TimetableTabMode.FRIENDS },
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (mode == TimetableTabMode.SLOT_1) {
                        val codesBg by animateColorAsState(
                            if (showSlotCodes) SlotOneColors.Action else SlotOneColors.Surface,
                            label = "codesBg",
                        )
                        val codesFg by animateColorAsState(
                            if (showSlotCodes) SlotOneColors.OnAction else SlotOneColors.InkSecondary,
                            label = "codesFg",
                        )
                        Surface(
                            modifier = Modifier.bounceClick(onClick = { showSlotCodes = !showSlotCodes }),
                            shape = CircleShape,
                            color = codesBg,
                            border = BorderStroke(0.75.dp, if (showSlotCodes) SlotOneColors.Action else SlotOneColors.Hairline),
                        ) {
                            Text(
                                text = "Codes",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = codesFg,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                            )
                        }
                    }

                    if (mode != TimetableTabMode.FRIENDS) {
                        Surface(
                            modifier = Modifier
                                .size(34.dp)
                                .bounceClick(onClick = { fullscreenOpen = true }),
                            shape = CircleShape,
                            color = SlotOneColors.Surface,
                            border = BorderStroke(0.75.dp, SlotOneColors.Hairline),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.OpenInFull, "Landscape view", tint = SlotOneColors.InkSecondary, modifier = Modifier.size(15.dp))
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .size(34.dp)
                                .bounceClick(onClick = { onOpenAddSubject(null) }),
                            shape = CircleShape,
                            color = SlotOneColors.Action,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Add, "Add course", tint = SlotOneColors.OnAction, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        // 2. Week Stepper (only in Week mode)
        if (mode == TimetableTabMode.LIVE_WEEK) {
            item(key = "week_nav") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.clickable { onJumpToDate(todayIso) }) {
                        Text(
                            text = "${TimetableEngine.formatShortDate(mondayIso)} – ${TimetableEngine.formatShortDate(weekEndIso)}",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            color = SlotOneColors.InkPrimary,
                        )
                        Text(
                            text = if (isCurrentWeek) "This week" else "Weekly schedule",
                            fontSize = 10.5.sp,
                            color = SlotOneColors.InkMuted,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (!isCurrentWeek) {
                            Text(
                                text = "Today",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SlotOneColors.Accent,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { onJumpToDate(todayIso) }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .bounceClick(onClick = { onShiftWeek(-1) }),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.ChevronLeft, "Previous week", tint = SlotOneColors.InkSecondary, modifier = Modifier.size(19.dp))
                        }
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .bounceClick(onClick = { onShiftWeek(1) }),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.ChevronRight, "Next week", tint = SlotOneColors.InkSecondary, modifier = Modifier.size(19.dp))
                        }
                    }
                }
            }
        }

        // 3. Main Mode Content (Swipeable Week Cards / Slot 1 / Friends)
        item(key = "main_mode_${mode.name}") {
            AnimatedContent(
                targetState = mode,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "sheetModeAnim",
            ) { m ->
                when (m) {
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
                                subjects,
                                activeOverrides,
                                attendance,
                                calendarOverrides,
                                respectAcademicCalendar,
                            ) {
                                TimetableEngine.resolveWeekSessions(
                                    mondayIso = pageMondayIso,
                                    subjects = subjects,
                                    overrides = activeOverrides,
                                    attendanceRecords = attendance,
                                    calendarOverrides = calendarOverrides,
                                    respectAcademicCalendar = respectAcademicCalendar,
                                )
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
        }

        // 4. Clean Minimal Courses List (visible in Week & Slot 1 modes)
        if (mode != TimetableTabMode.FRIENDS) {
            item(key = "courses_section") {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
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
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = SlotOneColors.InkPrimary,
                        )
                        Text(
                            text = "${subjects.size} enrolled",
                            fontSize = 11.5.sp,
                            color = SlotOneColors.InkMuted,
                        )
                    }

                    if (subjects.isEmpty()) {
                        SurfaceCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenAddSubject(null) }
                                    .padding(18.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.Add, null, tint = SlotOneColors.Accent, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "  Add your first NITC course",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SlotOneColors.Accent,
                                )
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

                                if (isConfirming) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(SlotOneColors.DangerSoft)
                                            .padding(horizontal = 14.dp, vertical = 11.dp),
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
                                                modifier = Modifier.bounceClick(onClick = {
                                                    onDeleteSubject(sub.id)
                                                    confirmDeleteId = null
                                                }),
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
                                            .padding(start = 14.dp, end = 6.dp, top = 11.dp, bottom = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(11.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(pal.accent),
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = sub.name,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = SlotOneColors.InkPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = sub.slots.joinToString(" · "),
                                                fontSize = 11.sp,
                                                fontFamily = FontFamily.Monospace,
                                                color = SlotOneColors.InkMuted,
                                            )
                                        }
                                        IconButton(
                                            onClick = { confirmDeleteId = sub.id },
                                            modifier = Modifier.size(34.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = "Remove ${sub.name}",
                                                tint = SlotOneColors.InkMuted.copy(alpha = 0.7f),
                                                modifier = Modifier.size(17.dp),
                                            )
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
private fun FriendsHubSection(
    friends: List<FriendProfile>,
    friendLink: (FriendProfile) -> com.nitc.slotone.data.LinkStatus,
    minute: Int,
    todayIso: String,
    onScanQr: () -> Unit,
    onShowMyQr: () -> Unit,
    onSelectFriend: (FriendProfile) -> Unit,
    modifier: Modifier = Modifier,
) {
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
                    .bounceClick(onClick = onScanQr),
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
                    .bounceClick(onClick = onShowMyQr),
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
            SurfaceCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(SlotOneColors.AccentSoft),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.QrCodeScanner, null, tint = SlotOneColors.Accent, modifier = Modifier.size(22.dp))
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Add Friends via QR",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = SlotOneColors.InkPrimary,
                    )
                    Text(
                        text = "Scan a live code to follow changes and find time together. Older codes save an offline copy.",
                        fontSize = 12.5.sp,
                        color = SlotOneColors.InkSecondary,
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp,
                    )
                }
            }
        } else {
            SurfaceCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
                friends.forEachIndexed { idx, friend ->
                    val friendSubjects = remember(friend) { FriendQrCodec.toSubjects(friend) }
                    val status = remember(friend, todayIso, minute) {
                        computeLivePersonStatus(friendSubjects, friend.schedule?.overrides().orEmpty(),
                            friend.schedule?.calendar().orEmpty(), friend.schedule?.respectCalendar ?: true, todayIso, minute)
                    }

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
                                text = buildString {
                                    append("${friendLink(friend).label} · ${status.detail}")
                                },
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

                    if (idx < friends.lastIndex) {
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

@Composable
private fun SegmentPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val bg by animateColorAsState(if (selected) SlotOneColors.Surface else Color.Transparent, label = "segBg")
    val fg by animateColorAsState(if (selected) SlotOneColors.InkPrimary else SlotOneColors.InkMuted, label = "segFg")
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = fg,
        )
    }
}
