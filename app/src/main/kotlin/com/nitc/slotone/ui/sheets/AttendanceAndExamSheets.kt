@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.nitc.slotone.ui.sheets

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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nitc.slotone.data.NitcAcademicCalendar
import com.nitc.slotone.engine.TimetableEngine
import com.nitc.slotone.model.AcademicCalendarOverride
import com.nitc.slotone.model.AcademicDayKind
import com.nitc.slotone.model.AttendanceHealth
import com.nitc.slotone.model.AttendanceRecord
import com.nitc.slotone.model.AttendanceStatus
import com.nitc.slotone.model.ExamKind
import com.nitc.slotone.model.ExamScheduleEntry
import com.nitc.slotone.model.ExamSessionSlot
import com.nitc.slotone.model.ResolvedClassSession
import com.nitc.slotone.model.ScheduleOverride
import com.nitc.slotone.model.Subject
import com.nitc.slotone.ui.components.SectionTabs
import com.nitc.slotone.ui.components.SheetDragHandle
import com.nitc.slotone.ui.components.SheetHeaderBar
import com.nitc.slotone.ui.components.StatusPill
import com.nitc.slotone.ui.components.SurfaceCard
import com.nitc.slotone.ui.components.bounceClick
import com.nitc.slotone.ui.theme.SlotOneColors
import com.nitc.slotone.ui.theme.palette
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

// ---------------------------------------------------------------------------
// 1. Multi-Day / Long-Weekend Bunk Planner Sheet
// ---------------------------------------------------------------------------
@Composable
fun TripBunkPlannerSheet(
    subjects: List<Subject>,
    attendance: List<AttendanceRecord>,
    overrides: List<ScheduleOverride>,
    calendarOverrides: List<AcademicCalendarOverride>,
    respectAcademicCalendar: Boolean,
    globalTarget: Int,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val today = remember { LocalDate.now() }
    val todayIso = today.toString()

    // Default range: next upcoming 2-day weekday span
    val defaultStart = remember(today) {
        val tmrw = today.plusDays(1)
        when (tmrw.dayOfWeek) {
            DayOfWeek.SATURDAY -> tmrw.plusDays(2)
            DayOfWeek.SUNDAY -> tmrw.plusDays(1)
            else -> tmrw
        }
    }
    val defaultEnd = remember(defaultStart) {
        val next = defaultStart.plusDays(1)
        if (next.dayOfWeek == DayOfWeek.SATURDAY) defaultStart else next
    }

    var startDateIso by remember { mutableStateOf(defaultStart.toString()) }
    var endDateIso by remember { mutableStateOf(defaultEnd.toString()) }
    var pickingStart by remember { mutableStateOf(false) }
    var pickingEnd by remember { mutableStateOf(false) }

    // Find next upcoming holiday/fest bridge suggestion
    val nextBridgeRange = remember(todayIso, calendarOverrides) {
        val upcomingHoliday = NitcAcademicCalendar.findUpcomingHighlights(todayIso, calendarOverrides, limit = 8)
            .firstOrNull { it.kind == AcademicDayKind.HOLIDAY || it.kind == AcademicDayKind.FEST }
        upcomingHoliday?.let { hl ->
            val d = LocalDate.parse(hl.date)
            when (d.dayOfWeek) {
                DayOfWeek.THURSDAY -> d.plusDays(1).toString() to d.plusDays(1).toString() // Bridge Fri
                DayOfWeek.TUESDAY -> d.minusDays(1).toString() to d.minusDays(1).toString() // Bridge Mon
                DayOfWeek.FRIDAY -> d.minusDays(1).toString() to d.minusDays(1).toString() // Bridge Thu
                DayOfWeek.MONDAY -> d.plusDays(1).toString() to d.plusDays(1).toString() // Bridge Tue
                else -> d.minusDays(1).toString() to d.plusDays(1).toString()
            }
        }
    }

    val plan = remember(
        startDateIso,
        endDateIso,
        subjects,
        attendance,
        overrides,
        globalTarget,
        calendarOverrides,
        respectAcademicCalendar,
        todayIso,
    ) {
        TimetableEngine.simulateDateRangeBunk(
            startDateIso = startDateIso,
            endDateIso = endDateIso,
            subjects = subjects,
            attendanceRecords = attendance,
            overrides = overrides,
            globalTarget = globalTarget,
            calendarOverrides = calendarOverrides,
            respectAcademicCalendar = respectAcademicCalendar,
            todayIso = todayIso,
        )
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
            verticalArrangement = Arrangement.spacedBy(15.dp),
        ) {
            SheetHeaderBar(
                title = "Trip & leave planner",
                subtitle = "Preview attendance impact across every course",
                onClose = onDismiss,
            )

            // Quick Presets
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val tmrw = today.plusDays(1).toString()
                PresetPill("Tomorrow", startDateIso == tmrw && endDateIso == tmrw) {
                    startDateIso = tmrw
                    endDateIso = tmrw
                }
                val thuFri = remember(today) {
                    var cursor = today.plusDays(1)
                    while (cursor.dayOfWeek != DayOfWeek.THURSDAY) cursor = cursor.plusDays(1)
                    cursor.toString() to cursor.plusDays(1).toString()
                }
                PresetPill(
                    "Thu – Fri",
                    startDateIso == thuFri.first && endDateIso == thuFri.second,
                ) {
                    startDateIso = thuFri.first
                    endDateIso = thuFri.second
                }
                val fullWeek = remember(today) {
                    val nextMon = LocalDate.parse(TimetableEngine.getNextMondayIso(todayIso))
                    nextMon.toString() to nextMon.plusDays(4).toString()
                }
                PresetPill(
                    "Next week",
                    startDateIso == fullWeek.first && endDateIso == fullWeek.second,
                ) {
                    startDateIso = fullWeek.first
                    endDateIso = fullWeek.second
                }
                if (nextBridgeRange != null) {
                    PresetPill(
                        "Holiday bridge",
                        startDateIso == nextBridgeRange.first && endDateIso == nextBridgeRange.second,
                    ) {
                        startDateIso = nextBridgeRange.first
                        endDateIso = nextBridgeRange.second
                    }
                }
            }

            // Date Range Selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DateRangeBox(
                    label = "From",
                    dateIso = plan.startDate,
                    modifier = Modifier.weight(1f),
                    onClick = { pickingStart = true },
                )
                DateRangeBox(
                    label = "To",
                    dateIso = plan.endDate,
                    modifier = Modifier.weight(1f),
                    onClick = { pickingEnd = true },
                )
            }

            // Summary Verdict
            val summaryToneColor = when {
                plan.totalClassesMissed == 0 -> SlotOneColors.Safe
                plan.newlyInShortageCount > 0 -> SlotOneColors.Danger
                plan.impactedSubjects.any { it.projectedHealth == AttendanceHealth.SHORTAGE } -> SlotOneColors.Danger
                plan.impactedSubjects.any { it.projectedHealth == AttendanceHealth.BORDERLINE } -> SlotOneColors.Warning
                else -> SlotOneColors.Safe
            }
            val summaryBg = when (summaryToneColor) {
                SlotOneColors.Danger -> SlotOneColors.DangerSoft
                SlotOneColors.Warning -> SlotOneColors.WarningSoft
                else -> SlotOneColors.SafeSoft
            }
            val summaryBorder = when (summaryToneColor) {
                SlotOneColors.Danger -> SlotOneColors.DangerBorder
                SlotOneColors.Warning -> SlotOneColors.WarningBorder
                else -> SlotOneColors.SafeBorder
            }

            SurfaceCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                backgroundColor = summaryBg,
                borderColor = summaryBorder,
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = when {
                            plan.totalClassesMissed == 0 -> "Zero classes missed in this window"
                            plan.newlyInShortageCount > 0 ->
                                "${plan.newlyInShortageCount} ${if (plan.newlyInShortageCount == 1) "course drops" else "courses drop"} below target"
                            plan.impactedSubjects.any { it.projectedHealth == AttendanceHealth.SHORTAGE } ->
                                "Extends existing attendance shortage"
                            else -> "All courses stay above target"
                        },
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = summaryToneColor,
                    )
                    Text(
                        text = "${plan.instructionalDaysInRange} instructional ${if (plan.instructionalDaysInRange == 1) "day" else "days"} · ${plan.totalClassesMissed} scheduled ${if (plan.totalClassesMissed == 1) "class" else "classes"}",
                        fontSize = 12.5.sp,
                        color = SlotOneColors.InkSecondary,
                    )
                }
            }

            // Per-subject breakdown
            if (plan.impactedSubjects.isNotEmpty()) {
                SurfaceCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    backgroundColor = SlotOneColors.Surface,
                    borderColor = SlotOneColors.HairlineStrong,
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                        plan.impactedSubjects.forEachIndexed { idx, item ->
                            val pal = item.subject.color.palette()
                            val afterColor = when (item.projectedHealth) {
                                AttendanceHealth.SAFE -> SlotOneColors.Safe
                                AttendanceHealth.BORDERLINE -> SlotOneColors.Warning
                                AttendanceHealth.SHORTAGE -> SlotOneColors.Danger
                                AttendanceHealth.NO_DATA -> SlotOneColors.InkMuted
                            }
                            val beforeStr = item.current.percentage?.let { "${it.toString().removeSuffix(".0")}%" } ?: "—"
                            val afterStr = item.projectedPercentage?.let { "${it.toString().removeSuffix(".0")}%" } ?: "—"

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(pal.accent),
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = item.subject.name,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = SlotOneColors.InkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val note = when {
                                        !item.isRecoverableAfterTrip -> "Cannot reach ${item.current.target}% by Day 65"
                                        item.projectedHealth == AttendanceHealth.SHORTAGE ->
                                            "Need ${item.mustAttendAfterTrip} in a row after"
                                        item.canMissAfterTrip > 0 ->
                                            "Still ${item.canMissAfterTrip} safe ${if (item.canMissAfterTrip == 1) "bunk" else "bunks"} left"
                                        else -> "Right at ${item.current.target}% limit"
                                    }
                                    Text(
                                        text = "−${item.missedInRange} ${if (item.missedInRange == 1) "class" else "classes"} · $note",
                                        fontSize = 12.sp,
                                        color = if (!item.isRecoverableAfterTrip) SlotOneColors.Danger else SlotOneColors.InkMuted,
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "$beforeStr → $afterStr",
                                        fontSize = 13.5.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = afterColor,
                                    )
                                }
                            }
                            if (idx < plan.impactedSubjects.lastIndex) {
                                HorizontalDivider(thickness = 0.65.dp, color = SlotOneColors.Hairline)
                            }
                        }
                    }
                }
            }
        }
    }

    if (pickingStart) {
        SheetDatePickerDialog(
            initialDateIso = startDateIso,
            onDismiss = { pickingStart = false },
            onSelect = { picked ->
                startDateIso = picked
                if (picked > endDateIso) endDateIso = picked
            },
        )
    }
    if (pickingEnd) {
        SheetDatePickerDialog(
            initialDateIso = endDateIso,
            onDismiss = { pickingEnd = false },
            onSelect = { picked ->
                endDateIso = picked
                if (picked < startDateIso) startDateIso = picked
            },
        )
    }
}

@Composable
private fun PresetPill(label: String, active: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.bounceClick(haptic = true, onClick = onClick),
        shape = CircleShape,
        color = if (active) SlotOneColors.Action else SlotOneColors.SurfaceMuted,
        tonalElevation = 0.dp,
        border = if (!active) BorderStroke(0.8.dp, SlotOneColors.HairlineStrong) else null,
    ) {
        Text(
            text = label,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (active) SlotOneColors.OnAction else SlotOneColors.InkPrimary,
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
        )
    }
}

@Composable
private fun DateRangeBox(
    label: String,
    dateIso: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    SurfaceCard(
        modifier = modifier.bounceClick(haptic = true, onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        backgroundColor = SlotOneColors.Surface,
        borderColor = SlotOneColors.HairlineStrong,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Rounded.CalendarMonth, null, tint = SlotOneColors.Accent, modifier = Modifier.size(17.dp))
            Column {
                Text(label, fontSize = 11.sp, color = SlotOneColors.InkMuted)
                Text(
                    text = TimetableEngine.formatShortDate(dateIso),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = SlotOneColors.InkPrimary,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 2. Unmarked Past Classes Quick-Mark Sheet
// ---------------------------------------------------------------------------
@Composable
fun UnmarkedClassesSheet(
    sessions: List<ResolvedClassSession>,
    onMarkSingle: (ResolvedClassSession, AttendanceStatus) -> Unit,
    onMarkAllPresent: (List<ResolvedClassSession>) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
            SheetHeaderBar(
                title = "Unmarked classes",
                subtitle = "${sessions.size} recent ${if (sessions.size == 1) "session" else "sessions"} with no mark yet",
                onClose = onDismiss,
            )

            if (sessions.isEmpty()) {
                Text(
                    text = "All recent classes are marked.",
                    fontSize = 14.sp,
                    color = SlotOneColors.InkMuted,
                )
            } else {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .bounceClick(haptic = true, onClick = {
                            onMarkAllPresent(sessions)
                            onDismiss()
                        }),
                    shape = RoundedCornerShape(16.dp),
                    color = SlotOneColors.SafeButton,
                    tonalElevation = 0.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 13.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Check, null, tint = SlotOneColors.OnSafeButton, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = "Mark all ${sessions.size} Present",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SlotOneColors.OnSafeButton,
                        )
                    }
                }

                SurfaceCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    backgroundColor = SlotOneColors.Surface,
                    borderColor = SlotOneColors.HairlineStrong,
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
                        sessions.take(25).forEachIndexed { idx, s ->
                            val pal = s.subject.color.palette()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(9.dp),
                            ) {
                                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(pal.accent))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = s.subject.name,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = SlotOneColors.InkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${TimetableEngine.formatShortDate(s.date)} · ${s.periodId.startTime} · ${s.slotCode}",
                                        fontSize = 11.5.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = SlotOneColors.InkMuted,
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    TinyMarkButton(
                                        icon = Icons.Rounded.Check,
                                        contentDescription = "Present",
                                        fg = SlotOneColors.Safe,
                                        bg = SlotOneColors.SafeSoft,
                                        onClick = { onMarkSingle(s, AttendanceStatus.PRESENT) },
                                    )
                                    TinyMarkButton(
                                        icon = Icons.Rounded.Close,
                                        contentDescription = "Absent",
                                        fg = SlotOneColors.Danger,
                                        bg = SlotOneColors.DangerSoft,
                                        onClick = { onMarkSingle(s, AttendanceStatus.ABSENT) },
                                    )
                                    TinyMarkButton(
                                        icon = Icons.Rounded.Schedule,
                                        contentDescription = "Not taken",
                                        fg = SlotOneColors.InkSecondary,
                                        bg = SlotOneColors.SurfaceMuted,
                                        onClick = { onMarkSingle(s, AttendanceStatus.NOT_TAKEN) },
                                    )
                                }
                            }
                            if (idx < minOf(sessions.lastIndex, 24)) {
                                HorizontalDivider(thickness = 0.65.dp, color = SlotOneColors.Hairline)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TinyMarkButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    fg: Color,
    bg: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(bg)
            .bounceClick(haptic = true, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, tint = fg, modifier = Modifier.size(16.dp))
    }
}

// ---------------------------------------------------------------------------
// 3. NITC Slot-Based Exam Schedule Sheet
// ---------------------------------------------------------------------------
@Composable
fun ExamScheduleSheet(
    subjects: List<Subject>,
    examSchedule: List<ExamScheduleEntry>,
    onSaveExam: (id: String?, slotCode: String, kind: ExamKind, date: String, session: ExamSessionSlot, venue: String) -> Unit,
    onDeleteExam: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val today = remember { LocalDate.now() }
    var activeKind by remember { mutableStateOf(ExamKind.END_SEM) }

    val enrolledSlots = remember(subjects) {
        subjects.flatMap { it.slots }.map { it.trim().uppercase() }.distinct()
    }
    val allSlotChoices = remember(enrolledSlots) {
        (enrolledSlots + listOf("A1", "B1", "C1", "D1", "E1", "F", "G", "H")).distinct()
    }

    var selectedSlot by remember(allSlotChoices) { mutableStateOf(allSlotChoices.firstOrNull() ?: "A1") }
    var examDateIso by remember(activeKind) {
        mutableStateOf(if (activeKind == ExamKind.MID_SEM) "2027-02-16" else "2027-04-22")
    }
    var session by remember { mutableStateOf(ExamSessionSlot.FN) }
    var venue by remember { mutableStateOf("") }
    var datePickerOpen by remember { mutableStateOf(false) }

    val resolvedExams = remember(examSchedule, subjects, activeKind) {
        TimetableEngine.resolveExamsForSubjects(
            examSchedule.filter { it.kind == activeKind },
            subjects,
        )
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
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(15.dp),
        ) {
            SheetHeaderBar(
                title = "Slot exam timetable",
                subtitle = "Map NITC Slot 1 letters to your exam dates",
                onClose = onDismiss,
            )

            SectionTabs(
                items = ExamKind.entries.map { it.label },
                selectedIndex = activeKind.ordinal,
                onSelect = { activeKind = ExamKind.entries[it] },
            )

            // Existing Mapped Exams
            if (resolvedExams.isNotEmpty()) {
                SurfaceCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    backgroundColor = SlotOneColors.Surface,
                    borderColor = SlotOneColors.HairlineStrong,
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                        resolvedExams.forEachIndexed { idx, item ->
                            val pal = item.subject?.color?.palette()
                            val days = ChronoUnit.DAYS.between(today, LocalDate.parse(item.entry.date))
                            val countdown = when {
                                days < 0L -> "Done"
                                days == 0L -> "Today"
                                days == 1L -> "Tomorrow"
                                else -> "In ${days}d"
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(pal?.fill ?: SlotOneColors.ExamSoft)
                                        .border(0.8.dp, pal?.border ?: SlotOneColors.ExamBorder, RoundedCornerShape(9.dp))
                                        .padding(horizontal = 9.dp, vertical = 6.dp),
                                ) {
                                    Text(
                                        text = item.entry.slotCode,
                                        fontSize = 12.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = pal?.onFill ?: SlotOneColors.Exam,
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.subject?.name ?: "Slot ${item.entry.slotCode} Exam",
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = SlotOneColors.InkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val meta = listOfNotNull(
                                        TimetableEngine.formatShortDate(item.entry.date),
                                        "${item.entry.session.label} (${item.entry.session.timeRange})",
                                        item.entry.venue.takeIf { it.isNotBlank() },
                                    ).joinToString(" · ")
                                    Text(meta, fontSize = 12.sp, color = SlotOneColors.InkMuted)
                                }
                                StatusPill(
                                    text = countdown,
                                    bg = if (days in 0L..7L) SlotOneColors.ExamSoft else SlotOneColors.SurfaceMuted,
                                    fg = if (days in 0L..7L) SlotOneColors.Exam else SlotOneColors.InkSecondary,
                                    border = if (days in 0L..7L) SlotOneColors.ExamBorder else SlotOneColors.Hairline,
                                    mono = true,
                                )
                                IconButton(
                                    onClick = { onDeleteExam(item.entry.id) },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, "Remove", tint = SlotOneColors.InkMuted, modifier = Modifier.size(17.dp))
                                }
                            }
                            if (idx < resolvedExams.lastIndex) {
                                HorizontalDivider(thickness = 0.65.dp, color = SlotOneColors.Hairline)
                            }
                        }
                    }
                }
            }

            // Add / Update Slot Mapping Card
            SurfaceCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                backgroundColor = SlotOneColors.Surface,
                borderColor = SlotOneColors.HairlineStrong,
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Map a slot to ${activeKind.label}",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = SlotOneColors.InkPrimary,
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        allSlotChoices.forEach { code ->
                            val active = selectedSlot == code
                            val enrolled = code in enrolledSlots
                            Surface(
                                modifier = Modifier.bounceClick(haptic = true) { selectedSlot = code },
                                shape = RoundedCornerShape(9.dp),
                                color = if (active) SlotOneColors.Action else SlotOneColors.SurfaceMuted,
                                border = if (!active && enrolled) BorderStroke(0.8.dp, SlotOneColors.AccentBorder) else null,
                            ) {
                                Text(
                                    text = code,
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = if (active) SlotOneColors.OnAction else SlotOneColors.InkPrimary,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        DateRangeBox(
                            label = "Exam date",
                            dateIso = examDateIso,
                            modifier = Modifier.weight(1.2f),
                            onClick = { datePickerOpen = true },
                        )
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            ExamSessionSlot.entries.forEach { sl ->
                                val active = session == sl
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .bounceClick(haptic = true) { session = sl },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (active) SlotOneColors.AccentButton else SlotOneColors.SurfaceMuted,
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        Text(
                                            text = sl.label,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (active) SlotOneColors.OnAccent else SlotOneColors.InkPrimary,
                                        )
                                        Text(
                                            text = sl.timeRange.substringBefore(" "),
                                            fontSize = 10.5.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = if (active) SlotOneColors.OnAccent.copy(alpha = 0.85f) else SlotOneColors.InkMuted,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = venue,
                        onValueChange = { venue = it.take(60) },
                        placeholder = { Text("Hall / seat (optional, e.g. NLHC 102)", fontSize = 13.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = SlotOneColors.SurfaceElevated,
                            unfocusedContainerColor = SlotOneColors.SurfaceMuted,
                            focusedBorderColor = SlotOneColors.Accent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedTextColor = SlotOneColors.InkPrimary,
                            unfocusedTextColor = SlotOneColors.InkPrimary,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .bounceClick(haptic = true) {
                                onSaveExam(null, selectedSlot, activeKind, examDateIso, session, venue)
                                venue = ""
                            },
                        shape = RoundedCornerShape(14.dp),
                        color = SlotOneColors.AccentButton,
                        tonalElevation = 0.dp,
                    ) {
                        Box(modifier = Modifier.padding(vertical = 13.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = "Save Slot $selectedSlot Exam",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SlotOneColors.OnAccent,
                            )
                        }
                    }
                }
            }
        }
    }

    if (datePickerOpen) {
        SheetDatePickerDialog(
            initialDateIso = examDateIso,
            onDismiss = { datePickerOpen = false },
            onSelect = { examDateIso = it },
        )
    }
}

@Composable
private fun SheetDatePickerDialog(
    initialDateIso: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
) {
    val initialMillis = remember(initialDateIso) {
        runCatching {
            LocalDate.parse(initialDateIso).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }.getOrNull()
    }
    val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
    val pickerColors = DatePickerDefaults.colors(
        containerColor = SlotOneColors.SurfaceElevated,
        titleContentColor = SlotOneColors.InkMuted,
        headlineContentColor = SlotOneColors.InkPrimary,
        weekdayContentColor = SlotOneColors.InkMuted,
        subheadContentColor = SlotOneColors.InkSecondary,
        navigationContentColor = SlotOneColors.InkPrimary,
        yearContentColor = SlotOneColors.InkPrimary,
        currentYearContentColor = SlotOneColors.Accent,
        selectedYearContentColor = SlotOneColors.OnAccent,
        selectedYearContainerColor = SlotOneColors.AccentButton,
        dayContentColor = SlotOneColors.InkPrimary,
        disabledDayContentColor = SlotOneColors.InkSubtle,
        selectedDayContentColor = SlotOneColors.OnAccent,
        selectedDayContainerColor = SlotOneColors.AccentButton,
        todayContentColor = SlotOneColors.Accent,
        todayDateBorderColor = SlotOneColors.Accent,
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        colors = pickerColors,
        confirmButton = {
            TextButton(onClick = {
                pickerState.selectedDateMillis?.let { millis ->
                    val iso = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toString()
                    onSelect(iso)
                }
                onDismiss()
            }) { Text("Select", fontWeight = FontWeight.Bold, color = SlotOneColors.Accent) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = SlotOneColors.InkSecondary) }
        },
    ) {
        DatePicker(state = pickerState, colors = pickerColors)
    }
}
