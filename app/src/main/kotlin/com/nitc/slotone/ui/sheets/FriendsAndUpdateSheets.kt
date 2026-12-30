@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.nitc.slotone.ui.sheets

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nitc.slotone.BuildConfig
import com.nitc.slotone.data.AppReleaseInfo
import com.nitc.slotone.data.AppUpdater
import com.nitc.slotone.data.FriendQrCodec
import com.nitc.slotone.data.LinkStatus
import com.nitc.slotone.data.NitcSlots
import com.nitc.slotone.data.SharingState
import com.nitc.slotone.engine.TimetableEngine
import com.nitc.slotone.model.AcademicCalendarOverride
import com.nitc.slotone.model.DayScheduleBundle
import com.nitc.slotone.model.FriendProfile
import com.nitc.slotone.model.PeriodId
import com.nitc.slotone.model.ResolvedClassSession
import com.nitc.slotone.model.ScheduleOverride
import com.nitc.slotone.model.SessionState
import com.nitc.slotone.model.Subject
import com.nitc.slotone.ui.components.AnimatedProgressBar
import com.nitc.slotone.ui.components.LiveTimetableSheetCard
import com.nitc.slotone.ui.components.MinimalQrCode
import com.nitc.slotone.ui.components.SectionTabs
import com.nitc.slotone.ui.components.SheetDragHandle
import com.nitc.slotone.ui.components.SheetHeaderBar
import com.nitc.slotone.ui.components.StatusPill
import com.nitc.slotone.ui.components.SurfaceCard
import com.nitc.slotone.ui.components.bounceClick
import com.nitc.slotone.ui.components.currentMinute
import com.nitc.slotone.ui.theme.SlotOneColors
import com.nitc.slotone.ui.theme.palette
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalTime

/**
 * Computes a friend's live current-moment campus status based on NITC Slot 1 & Academic Calendar.
 */
data class LivePersonStatus(
    val isInClass: Boolean,
    val label: String,
    val detail: String,
)

fun computeLivePersonStatus(
    subjects: List<Subject>,
    overrides: List<ScheduleOverride>,
    calendarOverrides: List<AcademicCalendarOverride>,
    respectAcademicCalendar: Boolean,
    todayIso: String = TimetableEngine.todayIso(),
    nowMinutes: Int = LocalTime.now().let { it.hour * 60 + it.minute },
): LivePersonStatus {
    val sessions = TimetableEngine.resolveSessionsForDate(
        dateStr = todayIso,
        subjects = subjects,
        overrides = overrides,
        attendanceRecords = emptyList(),
        calendarOverrides = calendarOverrides,
        respectAcademicCalendar = respectAcademicCalendar,
    ).filter { it.state != SessionState.CANCELED }

    val ongoing = sessions.firstOrNull { s ->
        val start = s.periodId.startMinutes
        val end = NitcSlots.getCoveredPeriods(s.periodId, s.spanPeriods).last().endMinutes
        nowMinutes in start until end
    }
    if (ongoing != null) {
        val end = NitcSlots.getCoveredPeriods(ongoing.periodId, ongoing.spanPeriods).last()
        return LivePersonStatus(
            isInClass = true,
            label = "In ${NitcSlots.getShortSubjectLabel(ongoing.subject.name)}",
            detail = "Until ${end.endTime}",
        )
    }

    val next = sessions.firstOrNull { it.periodId.startMinutes > nowMinutes }
    return if (next != null) {
        val mins = next.periodId.startMinutes - nowMinutes
        val timeText = if (mins < 60) "in ${mins}m" else "at ${next.periodId.startTime}"
        LivePersonStatus(
            isInClass = false,
            label = "Free now",
            detail = "${NitcSlots.getShortSubjectLabel(next.subject.name)} $timeText",
        )
    } else {
        LivePersonStatus(
            isInClass = false,
            label = "Free today",
            detail = if (sessions.isEmpty()) "No classes" else "Done for today",
        )
    }
}

// ---------------------------------------------------------------------------
// 1. My Timetable QR Share Sheet
// ---------------------------------------------------------------------------
@Composable
fun MyQrShareSheet(
    defaultDisplayName: String,
    sharing: SharingState,
    signedIn: Boolean,
    ready: Boolean,
    onToggleSharing: () -> Unit,
    subjects: List<Subject>,
    buildPayload: (displayName: String, note: String) -> String,
    onCopiedToast: () -> Unit,
    onOpenScanner: () -> Unit,
    onOpenAddCourse: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    var displayName by remember(defaultDisplayName) { mutableStateOf(defaultDisplayName.ifBlank { "NITC Student" }) }
    var note by remember { mutableStateOf("") }

    val payload = remember(displayName, note, subjects, sharing.key, signedIn) {
        buildPayload(displayName, note)
    }

    val inputColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = SlotOneColors.Surface,
        unfocusedContainerColor = SlotOneColors.SurfaceMuted,
        focusedBorderColor = SlotOneColors.Accent,
        unfocusedBorderColor = SlotOneColors.HairlineStrong,
        focusedTextColor = SlotOneColors.InkPrimary,
        unfocusedTextColor = SlotOneColors.InkPrimary,
        focusedLabelColor = SlotOneColors.Accent,
        unfocusedLabelColor = SlotOneColors.InkSecondary,
        focusedPlaceholderColor = SlotOneColors.InkSubtle,
        unfocusedPlaceholderColor = SlotOneColors.InkSubtle,
        cursorColor = SlotOneColors.Accent,
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SlotOneColors.SurfaceElevated,
        scrimColor = SlotOneColors.SheetScrim,
        dragHandle = { SheetDragHandle() },
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SheetHeaderBar(
                title = "Share My Timetable",
                subtitle = if (sharing.key == null) {
                    "Offline copy · scan again to refresh"
                } else {
                    "Live link · share only with people you trust"
                },
                onClose = onDismiss,
            )

            if (subjects.isNotEmpty() || sharing.key != null) {
                val active = sharing.key != null
                var confirmStop by remember(active) { mutableStateOf(false) }
                SurfaceCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    backgroundColor = SlotOneColors.Surface,
                    borderColor = SlotOneColors.HairlineStrong,
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (active) "Live sharing active" else "Live timetable sync",
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SlotOneColors.InkPrimary,
                            )
                            StatusPill(
                                text = if (active) "Live" else "Offline",
                                bg = if (active) SlotOneColors.SafeSoft else SlotOneColors.SurfaceMuted,
                                fg = if (active) SlotOneColors.Safe else SlotOneColors.InkSecondary,
                                border = if (active) SlotOneColors.SafeBorder else SlotOneColors.Hairline,
                            )
                        }
                        Text(
                            text = when {
                                !signedIn -> "Both people need to sign in for live updates. You can still share an offline copy."
                                confirmStop -> "This disables the link for everyone. Saved copies stay on their devices."
                                else -> "Anyone signed in with this code sees courses, cancellations, extra classes, and day swaps. Tasks, notes, and attendance stay private."
                            },
                            color = SlotOneColors.InkSecondary,
                            fontSize = 12.5.sp,
                            lineHeight = 17.5.sp,
                        )
                        sharing.error?.let {
                            Text(it, color = SlotOneColors.Danger, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                        }
                        if (signedIn) {
                            TextButton(
                                enabled = !sharing.busy && (active || ready),
                                onClick = {
                                    if (active && !confirmStop) confirmStop = true
                                    else onToggleSharing()
                                },
                            ) {
                                Text(
                                    text = when {
                                        sharing.busy -> "Connecting…"
                                        confirmStop -> "Confirm stop sharing"
                                        active -> "Stop sharing"
                                        ready -> "Enable live sharing"
                                        else -> "Waiting for cloud sync…"
                                    },
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (active) SlotOneColors.Danger else SlotOneColors.Accent,
                                )
                            }
                        }
                    }
                }
            }

            if (subjects.isEmpty()) {
                SurfaceCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    backgroundColor = SlotOneColors.Surface,
                    borderColor = SlotOneColors.HairlineStrong,
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Text(
                            text = "Add at least one NITC course first to generate your personal QR code.",
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            color = SlotOneColors.InkSecondary,
                            textAlign = TextAlign.Center,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .bounceClick(haptic = true, onClick = {
                                        onDismiss()
                                        onOpenAddCourse()
                                    }),
                                shape = RoundedCornerShape(14.dp),
                                color = SlotOneColors.SurfaceMuted,
                                tonalElevation = 0.dp,
                                border = BorderStroke(0.85.dp, SlotOneColors.HairlineStrong),
                            ) {
                                Box(modifier = Modifier.padding(vertical = 13.dp), contentAlignment = Alignment.Center) {
                                    Text("Add Course", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = SlotOneColors.InkPrimary)
                                }
                            }
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .bounceClick(haptic = true, onClick = {
                                        onDismiss()
                                        onOpenScanner()
                                    }),
                                shape = RoundedCornerShape(14.dp),
                                color = SlotOneColors.AccentButton,
                                tonalElevation = 0.dp,
                            ) {
                                Row(
                                    modifier = Modifier.padding(vertical = 13.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Rounded.QrCodeScanner, null, tint = SlotOneColors.OnAccent, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Scan Friend", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = SlotOneColors.OnAccent)
                                }
                            }
                        }
                    }
                }
            } else {
                // Scannable black-on-white QR cleanly seated inside a framed dark-safe plinth
                MinimalQrCode(
                    payload = payload,
                    modifier = Modifier.size(252.dp),
                )

                Text(
                    text = "${subjects.size} courses · ${subjects.flatMap { it.slots }.distinct().joinToString(" · ")}",
                    fontSize = 11.5.sp,
                    fontFamily = FontFamily.Monospace,
                    color = SlotOneColors.InkMuted,
                    textAlign = TextAlign.Center,
                )

                // Editable Label Fields
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it.take(36) },
                        label = { Text("Your Name", fontSize = 11.5.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = inputColors,
                        modifier = Modifier.weight(1.2f),
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it.take(24) },
                        label = { Text("Branch / Batch", fontSize = 11.5.sp) },
                        placeholder = { Text("CSE S6", fontSize = 12.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = inputColors,
                        modifier = Modifier.weight(1f),
                    )
                }

                // Copy Code & Share Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .bounceClick(haptic = true, onClick = {
                                clipboard.setText(AnnotatedString(payload))
                                onCopiedToast()
                            }),
                        shape = RoundedCornerShape(15.dp),
                        color = SlotOneColors.SurfaceMuted,
                        tonalElevation = 0.dp,
                        border = BorderStroke(0.85.dp, SlotOneColors.HairlineStrong),
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 13.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.ContentCopy, null, tint = SlotOneColors.InkPrimary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy Code", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = SlotOneColors.InkPrimary)
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .bounceClick(haptic = true, onClick = {
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(
                                        Intent.EXTRA_TEXT,
                                        "Add my NITC SlotOne timetable! Copy this code and tap Paste in Scan QR:\n\n$payload",
                                    )
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Share SlotOne Timetable"))
                            }),
                        shape = RoundedCornerShape(15.dp),
                        color = SlotOneColors.AccentButton,
                        tonalElevation = 0.dp,
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 13.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Share, null, tint = SlotOneColors.OnAccent, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = SlotOneColors.OnAccent)
                        }
                    }
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .bounceClick(haptic = true, onClick = {
                            onDismiss()
                            onOpenScanner()
                        }),
                    shape = RoundedCornerShape(15.dp),
                    color = SlotOneColors.AccentSoft,
                    tonalElevation = 0.dp,
                    border = BorderStroke(0.85.dp, SlotOneColors.AccentBorder),
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 13.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.QrCodeScanner, null, tint = SlotOneColors.Accent, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(7.dp))
                        Text("Scan a Friend's QR Instead", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = SlotOneColors.Accent)
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 2. Friend Timetable & "Free Together" Comparison Sheet (with Swipeable Weeks)
// ---------------------------------------------------------------------------
private enum class FriendDetailTab {
    SCHEDULE,
    FREE_TOGETHER,
}

private const val FRIEND_WEEK_PAGER_CENTER = 500

@Composable
fun FriendTimetableSheet(
    friend: FriendProfile,
    linkStatus: LinkStatus,
    mySubjects: List<Subject>,
    myOverrides: List<ScheduleOverride>,
    calendarOverrides: List<AcademicCalendarOverride>,
    respectAcademicCalendar: Boolean,
    initialMondayIso: String,
    onDeleteFriend: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val clock = currentMinute()
    val todayIso = clock.toLocalDate().toString()
    val friendSubjects = remember(friend) { FriendQrCodec.toSubjects(friend) }
    val changes = remember(friend.schedule) { friend.schedule?.overrides().orEmpty() }
    val days = remember(friend.schedule) { friend.schedule?.calendar().orEmpty() }
    val respect = friend.schedule?.respectCalendar ?: true
    val liveStatus = remember(friend, clock) {
        computeLivePersonStatus(friendSubjects, changes, days, respect, todayIso)
    }

    var detailTab by remember { mutableStateOf(FriendDetailTab.SCHEDULE) }
    var confirmDelete by remember { mutableStateOf(false) }
    var fullscreenOpen by remember { mutableStateOf(false) }
    var previewSession by remember { mutableStateOf<ResolvedClassSession?>(null) }

    val pagerState = rememberPagerState(
        initialPage = FRIEND_WEEK_PAGER_CENTER,
        pageCount = { FRIEND_WEEK_PAGER_CENTER * 2 + 1 },
    )
    val scope = rememberCoroutineScope()

    val currentWeekOffset = (pagerState.currentPage - FRIEND_WEEK_PAGER_CENTER).toLong()
    val currentMondayIso = remember(initialMondayIso, currentWeekOffset) {
        TimetableEngine.addDaysIso(initialMondayIso, currentWeekOffset * 7L)
    }
    val currentEndIso = remember(currentMondayIso, changes) {
        val sunday = TimetableEngine.addDaysIso(currentMondayIso, 6L)
        val saturday = TimetableEngine.addDaysIso(currentMondayIso, 5L)
        when {
            changes.any { it.newDate == sunday } -> sunday
            changes.any { it.newDate == saturday } -> saturday
            else -> TimetableEngine.addDaysIso(currentMondayIso, 4L)
        }
    }
    val weekChanges = remember(currentMondayIso, changes) {
        changes.filter { it.newDate.ifBlank { it.originalDate } in currentMondayIso..currentEndIso }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SlotOneColors.SurfaceElevated,
        scrimColor = SlotOneColors.SheetScrim,
        dragHandle = { SheetDragHandle() },
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Unified Header with Friend Avatar Badge
            val statusTint = if (liveStatus.isInClass) SlotOneColors.Accent else SlotOneColors.Safe
            val statusBg = if (liveStatus.isInClass) SlotOneColors.AccentSoft else SlotOneColors.SafeSoft
            val statusBorder = if (liveStatus.isInClass) SlotOneColors.AccentBorder else SlotOneColors.SafeBorder

            SheetHeaderBar(
                title = friend.name,
                subtitle = if (friend.note.isNotBlank()) "${friend.note} · ${liveStatus.detail}" else liveStatus.detail,
                leading = {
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
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = statusTint,
                        )
                    }
                },
                onClose = onDismiss,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusPill(
                    text = liveStatus.label,
                    bg = statusBg,
                    fg = statusTint,
                    border = statusBorder,
                )
                Text(
                    text = when (linkStatus) {
                        LinkStatus.SNAPSHOT -> "Offline copy"
                        LinkStatus.LIVE -> "Live · updates automatically"
                        else -> "${linkStatus.label} · last saved timetable"
                    },
                    fontSize = 12.sp,
                    color = if (linkStatus == LinkStatus.LIVE) SlotOneColors.Safe else SlotOneColors.InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Shared Spring-Gliding Segmented Switch: Timetable | Free Together
            SectionTabs(
                items = listOf("Timetable", "Free Together"),
                selectedIndex = detailTab.ordinal,
                onSelect = { idx ->
                    detailTab = FriendDetailTab.entries[idx]
                    previewSession = null
                },
            )

            // Week Navigation Header + Wired Fullscreen Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "${TimetableEngine.formatShortDate(currentMondayIso)} – ${TimetableEngine.formatShortDate(currentEndIso)}",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        color = SlotOneColors.InkPrimary,
                    )
                    Text(
                        text = if (weekChanges.isEmpty()) "Swipe weeks to compare" else
                            "${weekChanges.count { it.originalDate.isNotEmpty() }} canceled · ${weekChanges.count { it.newDate.isNotEmpty() }} extra",
                        fontSize = 11.sp,
                        color = SlotOneColors.InkMuted,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (pagerState.currentPage != FRIEND_WEEK_PAGER_CENTER) {
                        Text(
                            text = "This week",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SlotOneColors.Accent,
                            modifier = Modifier
                                .clip(CircleShape)
                                .bounceClick(haptic = true, onClick = {
                                    scope.launch { pagerState.animateScrollToPage(FRIEND_WEEK_PAGER_CENTER) }
                                })
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = SlotOneColors.Surface,
                        tonalElevation = 0.dp,
                        border = BorderStroke(0.8.dp, SlotOneColors.HairlineStrong),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .bounceClick(haptic = true, onClick = {
                                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                                    }),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.ChevronLeft, "Previous week", tint = SlotOneColors.InkSecondary, modifier = Modifier.size(18.dp))
                            }
                            Box(
                                modifier = Modifier
                                    .width(0.8.dp)
                                    .height(14.dp)
                                    .background(SlotOneColors.Hairline),
                            )
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .bounceClick(haptic = true, onClick = {
                                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                                    }),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.ChevronRight, "Next week", tint = SlotOneColors.InkSecondary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    if (detailTab == FriendDetailTab.SCHEDULE) {
                        Surface(
                            modifier = Modifier
                                .size(32.dp)
                                .bounceClick(haptic = true, onClick = { fullscreenOpen = true }),
                            shape = CircleShape,
                            color = SlotOneColors.Surface,
                            tonalElevation = 0.dp,
                            border = BorderStroke(0.8.dp, SlotOneColors.HairlineStrong),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.OpenInFull,
                                    contentDescription = "Landscape view",
                                    tint = SlotOneColors.InkSecondary,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Optional Read-Only Selected Friend Class Preview Banner
            AnimatedVisibility(
                visible = previewSession != null && detailTab == FriendDetailTab.SCHEDULE,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                previewSession?.let { s ->
                    val pal = s.subject.color.palette()
                    SurfaceCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        backgroundColor = SlotOneColors.Surface,
                        borderColor = pal.border,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 13.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.5.dp)
                                    .height(28.dp)
                                    .clip(CircleShape)
                                    .background(pal.accent),
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(
                                    text = s.subject.name,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SlotOneColors.InkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "Slot ${s.slotCode} · ${NitcSlots.getPeriodTimeRange(s.periodId, s.spanPeriods)}",
                                    fontSize = 11.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = SlotOneColors.InkMuted,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(SlotOneColors.SurfaceMuted)
                                    .bounceClick(onClick = { previewSession = null }),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.Close, "Dismiss", tint = SlotOneColors.InkSecondary, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }

            // Swipeable Weekly Cards (zero nested AnimatedContent inside HorizontalPager)
            HorizontalPager(
                state = pagerState,
                pageSpacing = 12.dp,
                beyondViewportPageCount = 0,
                modifier = Modifier.fillMaxWidth(),
            ) { page ->
                val pageOffset = (page - FRIEND_WEEK_PAGER_CENTER).toLong()
                val pageMondayIso = remember(initialMondayIso, pageOffset) {
                    TimetableEngine.addDaysIso(initialMondayIso, pageOffset * 7L)
                }
                val friendWeek = remember(pageMondayIso, friend) {
                    TimetableEngine.resolveWeekSessions(
                        mondayIso = pageMondayIso,
                        subjects = friendSubjects,
                        overrides = changes,
                        attendanceRecords = emptyList(),
                        calendarOverrides = days,
                        respectAcademicCalendar = respect,
                    )
                }

                if (detailTab == FriendDetailTab.SCHEDULE) {
                    LiveTimetableSheetCard(
                        days = friendWeek.days,
                        todayIso = todayIso,
                        fullscreenTitle = "${friend.name} · ${TimetableEngine.formatShortDate(pageMondayIso)}",
                        fullscreenOpen = fullscreenOpen && page == pagerState.currentPage,
                        onDismissFullscreen = { fullscreenOpen = false },
                        onSelectSession = { session -> previewSession = session },
                        onTapEmptyCell = { _, _ -> previewSession = null },
                        onTapNonInstructionalRow = { previewSession = null },
                    )
                } else {
                    val myWeek = remember(pageMondayIso, mySubjects, myOverrides, calendarOverrides, respectAcademicCalendar) {
                        TimetableEngine.resolveWeekSessions(
                            mondayIso = pageMondayIso,
                            subjects = mySubjects,
                            overrides = myOverrides,
                            attendanceRecords = emptyList(),
                            calendarOverrides = calendarOverrides,
                            respectAcademicCalendar = respectAcademicCalendar,
                        )
                    }
                    FreeTogetherComparisonCard(
                        friendName = friend.name,
                        myWeekDays = myWeek.days,
                        friendWeekDays = friendWeek.days,
                    )
                }
            }

            // Friend's Enrolled Courses List
            if (friend.courses.isNotEmpty()) {
                SurfaceCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    backgroundColor = SlotOneColors.Surface,
                    borderColor = SlotOneColors.HairlineStrong,
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Text(
                            text = "${friend.name.substringBefore(" ")}'s Courses (${friend.courses.size})",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = SlotOneColors.InkPrimary,
                        )
                        friend.courses.forEachIndexed { idx, course ->
                            val pal = course.color.palette()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(9.dp),
                            ) {
                                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(pal.accent))
                                Text(
                                    text = course.name,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = SlotOneColors.InkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = course.slots.joinToString(" · "),
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = SlotOneColors.InkMuted,
                                )
                            }
                            if (idx < friend.courses.lastIndex) {
                                HorizontalDivider(thickness = 0.65.dp, color = SlotOneColors.Hairline)
                            }
                        }
                    }
                }
            }

            // Remove Friend Control
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .bounceClick(haptic = true, onClick = {
                        if (!confirmDelete) {
                            confirmDelete = true
                        } else {
                            onDeleteFriend(friend.id)
                            onDismiss()
                        }
                    }),
                shape = RoundedCornerShape(15.dp),
                color = if (confirmDelete) SlotOneColors.DangerButton else SlotOneColors.DangerSoft,
                tonalElevation = 0.dp,
                border = BorderStroke(0.85.dp, if (confirmDelete) Color.Transparent else SlotOneColors.DangerBorder),
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 13.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        null,
                        tint = if (confirmDelete) SlotOneColors.OnDangerButton else SlotOneColors.Danger,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (confirmDelete) "Tap again to remove ${friend.name}" else "Remove Friend",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (confirmDelete) SlotOneColors.OnDangerButton else SlotOneColors.Danger,
                    )
                }
            }
        }
    }
}

@Composable
private fun FreeTogetherComparisonCard(
    friendName: String,
    myWeekDays: List<DayScheduleBundle>,
    friendWeekDays: List<DayScheduleBundle>,
) {
    val comparisons = remember(myWeekDays, friendWeekDays) {
        val byDate = friendWeekDays.associateBy { it.date }
        myWeekDays.mapNotNull { mine ->
            val theirs = byDate[mine.date] ?: return@mapNotNull null
            val myBusy = mutableMapOf<PeriodId, String>()
            mine.sessions.filter { it.state != SessionState.CANCELED }.forEach { s ->
                NitcSlots.getCoveredPeriods(s.periodId, s.spanPeriods).forEach { p ->
                    myBusy[p] = s.slotCode
                }
            }
            val theirBusy = mutableMapOf<PeriodId, String>()
            theirs.sessions.filter { it.state != SessionState.CANCELED }.forEach { s ->
                NitcSlots.getCoveredPeriods(s.periodId, s.spanPeriods).forEach { p ->
                    theirBusy[p] = s.slotCode
                }
            }
            val freePeriods = if (!mine.academicDay.hasRegularClasses) {
                emptyList()
            } else {
                NitcSlots.ALL_PERIODS.filter { p -> p !in myBusy && p !in theirBusy }
            }
            val sharedSlots = if (!mine.academicDay.hasRegularClasses) {
                emptyList()
            } else {
                NitcSlots.ALL_PERIODS.filter { p ->
                    val a = myBusy[p]
                    val b = theirBusy[p]
                    a != null && b != null && a == b
                }
            }
            Triple(mine, freePeriods, sharedSlots)
        }
    }

    val totalFree = comparisons.sumOf { it.second.size }
    val totalShared = comparisons.sumOf { it.third.size }

    SurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        backgroundColor = SlotOneColors.Surface,
        borderColor = SlotOneColors.HairlineStrong,
    ) {
        Column(modifier = Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "You & ${friendName.substringBefore(" ")}",
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = SlotOneColors.InkPrimary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusPill(
                        text = "$totalFree free hrs",
                        bg = SlotOneColors.SafeSoft,
                        fg = SlotOneColors.Safe,
                        border = SlotOneColors.SafeBorder,
                        mono = true,
                    )
                    if (totalShared > 0) {
                        StatusPill(
                            text = "$totalShared same",
                            bg = SlotOneColors.AccentSoft,
                            fg = SlotOneColors.Accent,
                            border = SlotOneColors.AccentBorder,
                            mono = true,
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 0.75.dp, color = SlotOneColors.Hairline)

            comparisons.forEachIndexed { idx, (dayBundle, freePeriods, sharedPeriods) ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${dayBundle.day.shortLabel} · ${TimetableEngine.formatShortDate(dayBundle.date)}",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SlotOneColors.InkPrimary,
                        )
                        if (!dayBundle.academicDay.hasRegularClasses) {
                            StatusPill(
                                text = dayBundle.academicDay.title,
                                bg = SlotOneColors.SafeSoft,
                                fg = SlotOneColors.Safe,
                                border = SlotOneColors.SafeBorder,
                            )
                        } else {
                            Text(
                                text = "${freePeriods.size} free",
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                color = SlotOneColors.InkMuted,
                            )
                        }
                    }

                    if (dayBundle.academicDay.hasRegularClasses) {
                        if (freePeriods.isEmpty() && sharedPeriods.isEmpty()) {
                            Text("Busy on different slots", fontSize = 11.5.sp, color = SlotOneColors.InkMuted)
                        } else {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                freePeriods.forEach { p ->
                                    StatusPill(
                                        text = p.startTime,
                                        bg = SlotOneColors.SafeSoft,
                                        fg = SlotOneColors.Safe,
                                        border = SlotOneColors.SafeBorder,
                                        mono = true,
                                    )
                                }
                                sharedPeriods.forEach { p ->
                                    StatusPill(
                                        text = "${p.startTime} Same",
                                        bg = SlotOneColors.AccentSoft,
                                        fg = SlotOneColors.Accent,
                                        border = SlotOneColors.AccentBorder,
                                        mono = true,
                                    )
                                }
                            }
                        }
                    }
                }
                if (idx < comparisons.lastIndex) {
                    HorizontalDivider(thickness = 0.65.dp, color = SlotOneColors.Hairline)
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 3. In-App Easy Auto-Updater Sheet (GitHub Releases)
// ---------------------------------------------------------------------------
@Composable
fun AppUpdateSheet(
    release: AppReleaseInfo,
    downloadProgress: Float?,
    downloadedApk: File?,
    errorMessage: String?,
    onDownloadOrInstall: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val animatedProgress by animateFloatAsState(
        targetValue = (downloadProgress ?: 0f).coerceIn(0f, 1f),
        label = "apkProgress",
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SlotOneColors.SurfaceElevated,
        scrimColor = SlotOneColors.SheetScrim,
        dragHandle = { SheetDragHandle() },
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SheetHeaderBar(
                title = "SlotOne Update Ready",
                subtitle = buildString {
                    append("v${BuildConfig.VERSION_NAME} → v${release.versionName}")
                    val size = AppUpdater.formatFileSize(release.apkSizeBytes)
                    if (size.isNotBlank()) append(" · $size")
                },
                leading = {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(SlotOneColors.AccentSoft)
                            .border(0.85.dp, SlotOneColors.AccentBorder, RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.SystemUpdate, null, tint = SlotOneColors.Accent, modifier = Modifier.size(21.dp))
                    }
                },
                onClose = onDismiss,
            )

            // Release Notes Card
            SurfaceCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                backgroundColor = SlotOneColors.Surface,
                borderColor = SlotOneColors.HairlineStrong,
            ) {
                Column(modifier = Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = release.releaseTitle,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = SlotOneColors.InkPrimary,
                    )
                    Text(
                        text = release.releaseNotes,
                        fontSize = 12.5.sp,
                        color = SlotOneColors.InkSecondary,
                        lineHeight = 18.5.sp,
                    )
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                SurfaceCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    backgroundColor = SlotOneColors.DangerSoft,
                    borderColor = SlotOneColors.DangerBorder,
                ) {
                    Text(
                        text = errorMessage,
                        fontSize = 12.sp,
                        color = SlotOneColors.Danger,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            if (downloadProgress != null) {
                SurfaceCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    backgroundColor = SlotOneColors.Surface,
                    borderColor = SlotOneColors.HairlineStrong,
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(9.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Downloading ${release.apkFileName}...",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = SlotOneColors.InkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                            )
                            Text(
                                text = "${(animatedProgress * 100).toInt()}%",
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = SlotOneColors.Accent,
                            )
                        }
                        AnimatedProgressBar(
                            progress = animatedProgress,
                            color = SlotOneColors.AccentButton,
                            trackColor = SlotOneColors.SurfaceMuted,
                            height = 7.dp,
                            glow = true,
                        )
                    }
                }
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .bounceClick(
                        enabled = downloadProgress == null,
                        haptic = true,
                        onClick = onDownloadOrInstall,
                    ),
                shape = RoundedCornerShape(16.dp),
                color = if (downloadProgress != null) SlotOneColors.SurfaceMuted else SlotOneColors.AccentButton,
                tonalElevation = 0.dp,
                border = if (downloadProgress != null) BorderStroke(0.85.dp, SlotOneColors.Hairline) else null,
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 15.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (downloadedApk != null) Icons.Rounded.InstallMobile else Icons.Rounded.Download,
                        contentDescription = null,
                        tint = if (downloadProgress != null) SlotOneColors.InkMuted else SlotOneColors.OnAccent,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when {
                            downloadProgress != null -> "Downloading Update..."
                            downloadedApk != null -> "Install v${release.versionName}"
                            else -> "Download & Install v${release.versionName}"
                        },
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (downloadProgress != null) SlotOneColors.InkMuted else SlotOneColors.OnAccent,
                    )
                }
            }
        }
    }
}
