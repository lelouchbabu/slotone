package com.nitc.slotone.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FactCheck
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nitc.slotone.engine.TimetableEngine
import com.nitc.slotone.model.AcademicCalendarOverride
import com.nitc.slotone.model.AttendanceHealth
import com.nitc.slotone.model.AttendanceRecord
import com.nitc.slotone.model.AttendanceStatus
import com.nitc.slotone.model.ResolvedClassSession
import com.nitc.slotone.model.ScheduleOverride
import com.nitc.slotone.model.SemesterAttendanceProjection
import com.nitc.slotone.model.Subject
import com.nitc.slotone.model.SubjectAttendanceStats
import com.nitc.slotone.ui.components.AnimatedCounterText
import com.nitc.slotone.ui.components.EmptyStatePlate
import com.nitc.slotone.ui.components.SectionTabs
import com.nitc.slotone.ui.components.StatusPill
import com.nitc.slotone.ui.components.SurfaceCard
import com.nitc.slotone.ui.components.bounceClick
import com.nitc.slotone.ui.sheets.TripBunkPlannerSheet
import com.nitc.slotone.ui.sheets.UnmarkedClassesSheet
import com.nitc.slotone.ui.theme.SlotOneColors
import com.nitc.slotone.ui.theme.palette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private enum class SubjectFilter(val label: String) {
    ALL("All"),
    SHORTAGE("Low"),
    BORDERLINE("Close"),
    SAFE("Safe"),
}

private enum class LogFilter(val label: String) {
    ALL("All"),
    PRESENT("Present"),
    ABSENT("Absent"),
    NOT_TAKEN("Not Taken"),
}

private data class SimulatorCounts(
    val attendNext: Int = 0,
    val missNext: Int = 0,
)

@Composable
fun AttendanceScreen(
    subjects: List<Subject>,
    attendance: List<AttendanceRecord>,
    overrides: List<ScheduleOverride>,
    calendarOverrides: List<AcademicCalendarOverride>,
    respectAcademicCalendar: Boolean,
    globalTarget: Int,
    onClearAttendance: (String) -> Unit,
    onMarkAttendance: (ResolvedClassSession, AttendanceStatus) -> Unit,
    onMarkMultipleAttendance: (List<ResolvedClassSession>, AttendanceStatus) -> Unit,
    onAddCourse: () -> Unit,
) {
    var subjectFilter by remember { mutableStateOf(SubjectFilter.ALL) }
    var expandedSubjectId by remember { mutableStateOf<String?>(null) }
    var simulatorBySubject by remember { mutableStateOf<Map<String, SimulatorCounts>>(emptyMap()) }
    var tripPlannerOpen by remember { mutableStateOf(false) }
    var unmarkedSheetOpen by remember { mutableStateOf(false) }

    var statusFilter by remember { mutableStateOf(LogFilter.ALL) }
    var selectedSubjectId by remember { mutableStateOf("all") }
    var logExpanded by remember { mutableStateOf(false) }
    var logVisibleLimit by remember { mutableIntStateOf(25) }

    val subjectMap = remember(subjects) { subjects.associateBy { it.id } }
    val effectiveSubjectId = if (selectedSubjectId == "all" || subjectMap.containsKey(selectedSubjectId)) {
        selectedSubjectId
    } else {
        "all"
    }

    val overall = remember(subjects, attendance, overrides, globalTarget, calendarOverrides, respectAcademicCalendar) {
        TimetableEngine.computeOverallAttendance(
            subjects = subjects,
            attendanceRecords = attendance,
            overrides = overrides,
            globalTarget = globalTarget,
            calendarOverrides = calendarOverrides,
            respectAcademicCalendar = respectAcademicCalendar,
        )
    }

    val projections = remember(subjects, attendance, overrides, globalTarget, calendarOverrides, respectAcademicCalendar) {
        TimetableEngine.computeSemesterProjections(
            subjects = subjects,
            attendanceRecords = attendance,
            overrides = overrides,
            globalTarget = globalTarget,
            calendarOverrides = calendarOverrides,
            respectAcademicCalendar = respectAcademicCalendar,
        )
    }

    val unmarkedPast = remember(subjects, attendance, overrides, calendarOverrides, respectAcademicCalendar) {
        TimetableEngine.findUnmarkedPastSessions(
            subjects = subjects,
            attendanceRecords = attendance,
            overrides = overrides,
            calendarOverrides = calendarOverrides,
            respectAcademicCalendar = respectAcademicCalendar,
        )
    }

    val safeCount = remember(overall.perSubject) {
        overall.perSubject.count { it.health == AttendanceHealth.SAFE }
    }
    val borderlineCount = remember(overall.perSubject) {
        overall.perSubject.count { it.health == AttendanceHealth.BORDERLINE }
    }
    val shortageCount = remember(overall.perSubject) {
        overall.perSubject.count { it.health == AttendanceHealth.SHORTAGE }
    }

    val filteredSubjects = remember(overall.perSubject, subjectFilter) {
        when (subjectFilter) {
            SubjectFilter.ALL -> overall.perSubject
            SubjectFilter.SHORTAGE -> overall.perSubject.filter { it.health == AttendanceHealth.SHORTAGE }
            SubjectFilter.BORDERLINE -> overall.perSubject.filter { it.health == AttendanceHealth.BORDERLINE }
            SubjectFilter.SAFE -> overall.perSubject.filter { it.health == AttendanceHealth.SAFE }
        }
    }

    val filteredRecords = remember(attendance, statusFilter, effectiveSubjectId) {
        attendance
            .filter { it.status != AttendanceStatus.CANCELED }
            .filter {
                when (statusFilter) {
                    LogFilter.ALL -> true
                    LogFilter.PRESENT -> it.status == AttendanceStatus.PRESENT
                    LogFilter.ABSENT -> it.status == AttendanceStatus.ABSENT
                    LogFilter.NOT_TAKEN -> it.status == AttendanceStatus.NOT_TAKEN
                }
            }
            .filter { effectiveSubjectId == "all" || it.subjectId == effectiveSubjectId }
            .sortedByDescending { it.date }
    }

    val gaugeAnim = remember { Animatable(0f) }
    LaunchedEffect(overall.percentage) {
        val target = (overall.percentage ?: 0.0).toFloat().coerceIn(0f, 100f)
        gaugeAnim.animateTo(
            targetValue = target,
            animationSpec = spring(dampingRatio = 0.84f, stiffness = 480f),
        )
    }

    val summary = when {
        overall.conducted == 0 -> "Mark a class on Today to start tracking."
        shortageCount > 0 -> "$shortageCount below target"
        borderlineCount > 0 -> "$borderlineCount near the limit"
        else -> "All courses on track"
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 124.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (overall.perSubject.isNotEmpty()) item(key = "overview") {
            Column(Modifier.padding(top = 6.dp, bottom = 9.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    val pct = overall.percentage?.let { "${it.toString().removeSuffix(".0")}%" } ?: "—"
                    Text(pct, Modifier.weight(1f, fill = false), fontSize = 54.sp, lineHeight = 60.sp,
                        fontWeight = FontWeight.Bold, letterSpacing = (-2.7).sp)
                    Column(Modifier.weight(1f).padding(start = 16.dp)) {
                        Text("${overall.present} of ${overall.conducted} attended", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Text(summary, color = SlotOneColors.InkMuted, fontSize = 14.sp)
                    }
                }
                val colors = SlotOneColors
                Canvas(Modifier.fillMaxWidth().padding(vertical = 12.dp).height(34.dp)) {
                    val step = size.width / 60f
                    val count = gaugeAnim.value * .6f
                    repeat(60) { i ->
                        val x = step * (i + .5f)
                        val top = if (i % 6 == 0) 0f else size.height * .22f
                        drawLine(if (i + .5f <= count) colors.Accent else colors.HairlineStrong,
                            Offset(x, top), Offset(x, size.height), step * .52f, StrokeCap.Round)
                    }
                    val x = size.width * globalTarget / 100f
                    drawLine(colors.InkPrimary, Offset(x, -4.dp.toPx()), Offset(x, size.height + 5.dp.toPx()),
                        2.dp.toPx(), StrokeCap.Round)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            modifier = Modifier.bounceClick(haptic = true) { tripPlannerOpen = true },
                            shape = CircleShape,
                            color = SlotOneColors.SurfaceMuted,
                            border = BorderStroke(0.8.dp, SlotOneColors.HairlineStrong),
                        ) {
                            Text(
                                text = "Plan a trip",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SlotOneColors.InkPrimary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                        if (unmarkedPast.isNotEmpty()) {
                            Surface(
                                modifier = Modifier.bounceClick(haptic = true) { unmarkedSheetOpen = true },
                                shape = CircleShape,
                                color = SlotOneColors.WarningSoft,
                                border = BorderStroke(0.8.dp, SlotOneColors.WarningBorder),
                            ) {
                                Text(
                                    text = "${unmarkedPast.size} unmarked",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SlotOneColors.Warning,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                    Text("Target $globalTarget%", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
        if (overall.perSubject.isEmpty()) {
            item(key = "att_no_subjects") {
                EmptyStatePlate(
                    icon = Icons.AutoMirrored.Rounded.FactCheck,
                    artwork = if (SlotOneColors.dark) com.nitc.slotone.R.drawable.notebook_dark else com.nitc.slotone.R.drawable.notebook,
                    title = "Plan your attendance",
                    subtitle = "See how many classes you can miss and still meet your $globalTarget% target.",
                    ctaLabel = "Add first course",
                    onCta = onAddCourse,
                )
            }
        } else {
            item(key = "att_subject_filter") {
                SectionTabs(
                    items = listOf("All", "Low  $shortageCount", "Close  $borderlineCount", "Safe  $safeCount"),
                    selectedIndex = subjectFilter.ordinal,
                    onSelect = { subjectFilter = SubjectFilter.entries[it] },
                )
            }

            if (filteredSubjects.isEmpty()) {
                item(key = "att_filtered_empty") {
                    val (title, subtitle) = when (subjectFilter) {
                        SubjectFilter.SHORTAGE -> "No attendance shortages" to "None of your tracked subjects are below their target attendance."
                        SubjectFilter.BORDERLINE -> "No borderline courses" to "Your tracked courses are either comfortably safe or clearly flagged."
                        SubjectFilter.SAFE -> "No safe courses yet" to "Log attendance on Today to see courses meeting your target."
                        SubjectFilter.ALL -> "No courses" to "Add courses in Week to track attendance."
                    }
                    EmptyStatePlate(
                        icon = Icons.Rounded.CheckCircle,
                        title = title,
                        subtitle = subtitle,
                        ctaLabel = "Show All",
                        onCta = { subjectFilter = SubjectFilter.ALL },
                    )
                }
            } else {
                items(filteredSubjects, key = { it.subjectId }) { stat ->
                    val subject = subjectMap[stat.subjectId] ?: return@items
                    val isExpanded = expandedSubjectId == stat.subjectId
                    val simCounts = simulatorBySubject[stat.subjectId] ?: SimulatorCounts()
                    SubjectAttendanceCard(
                        subject = subject,
                        stat = stat,
                        projection = projections[stat.subjectId],
                        expanded = isExpanded,
                        attendNext = simCounts.attendNext,
                        missNext = simCounts.missNext,
                        onToggleExpand = {
                            expandedSubjectId = if (isExpanded) null else stat.subjectId
                        },
                        onUpdateSim = { nextAttend, nextMiss ->
                            simulatorBySubject = simulatorBySubject + (
                                stat.subjectId to SimulatorCounts(
                                    attendNext = nextAttend.coerceIn(0, 50),
                                    missNext = nextMiss.coerceIn(0, 50),
                                )
                            )
                        },
                    )
                }
            }
        }

        if (subjects.isEmpty()) return@LazyColumn
        item(key = "att_log") {
            SurfaceCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .bounceClick(pressedScale = 0.985f, haptic = true, onClick = { logExpanded = !logExpanded })
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(9.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                tint = SlotOneColors.Accent,
                                modifier = Modifier.size(19.dp),
                            )
                            Text(
                                text = "Class history",
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SlotOneColors.InkPrimary,
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            StatusPill(
                                text = "${filteredRecords.size}",
                                bg = SlotOneColors.SurfaceMuted,
                                fg = SlotOneColors.InkSecondary,
                                border = SlotOneColors.Hairline,
                                mono = true,
                            )
                            Icon(
                                imageVector = if (logExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = "Toggle log",
                                tint = SlotOneColors.InkMuted,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = logExpanded,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        Column(modifier = Modifier.padding(bottom = 12.dp)) {
                            HorizontalDivider(thickness = 0.75.dp, color = SlotOneColors.Hairline)
                            Spacer(modifier = Modifier.height(10.dp))

                            if (subjects.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    FilterChipPill("All", effectiveSubjectId == "all") {
                                        selectedSubjectId = "all"
                                        logVisibleLimit = 25
                                    }
                                    subjects.forEach { s ->
                                        FilterChipPill(
                                            label = s.name,
                                            selected = effectiveSubjectId == s.id,
                                            dotColor = s.color.palette().accent,
                                        ) {
                                            selectedSubjectId = s.id
                                            logVisibleLimit = 25
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                LogFilter.entries.forEach { tab ->
                                    FilterChipPill(tab.label, statusFilter == tab) {
                                        statusFilter = tab
                                        logVisibleLimit = 25
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider(thickness = 0.75.dp, color = SlotOneColors.Hairline)

                            if (filteredRecords.isEmpty()) {
                                Box(modifier = Modifier.padding(14.dp)) {
                                    EmptyStatePlate(
                                        icon = Icons.Rounded.History,
                                        title = "No sessions recorded",
                                        subtitle = if (attendance.isEmpty()) {
                                            "Tap Present, Absent, or Not Taken on any class in Today to build your log."
                                        } else {
                                            "No attendance entries match the active filters."
                                        },
                                    )
                                }
                            } else {
                                val displayed = filteredRecords.take(logVisibleLimit)
                                displayed.forEachIndexed { idx, entry ->
                                    val sub = subjectMap[entry.subjectId] ?: return@forEachIndexed
                                    val subPal = sub.color.palette()
                                    val (statusText, statusColor, statusIcon) = when (entry.status) {
                                        AttendanceStatus.PRESENT -> Triple("Present", SlotOneColors.Safe, Icons.Rounded.CheckCircle)
                                        AttendanceStatus.ABSENT -> Triple("Absent", SlotOneColors.Danger, Icons.Rounded.Cancel)
                                        AttendanceStatus.NOT_TAKEN -> Triple("Not Taken", SlotOneColors.InkSecondary, Icons.Rounded.Schedule)
                                        AttendanceStatus.CANCELED -> Triple("Canceled", SlotOneColors.InkMuted, Icons.Rounded.Cancel)
                                    }

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 16.dp, end = 6.dp, top = 11.dp, bottom = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(subPal.accent),
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = sub.name,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = SlotOneColors.InkPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = "${TimetableEngine.formatShortDate(entry.date)} · ${entry.periodId.startTime}",
                                                fontSize = 11.sp,
                                                fontFamily = FontFamily.Monospace,
                                                color = SlotOneColors.InkMuted,
                                            )
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Icon(statusIcon, null, tint = statusColor, modifier = Modifier.size(14.dp))
                                            Text(statusText, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = statusColor)
                                        }
                                        IconButton(onClick = { onClearAttendance(entry.id) }, modifier = Modifier.size(34.dp)) {
                                            Icon(Icons.Rounded.DeleteOutline, "Delete", tint = SlotOneColors.InkMuted, modifier = Modifier.size(17.dp))
                                        }
                                    }
                                    if (idx < displayed.lastIndex) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(horizontal = 16.dp),
                                            thickness = 0.65.dp,
                                            color = SlotOneColors.Hairline,
                                        )
                                    }
                                }

                                if (filteredRecords.size > displayed.size) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 16.dp),
                                        thickness = 0.65.dp,
                                        color = SlotOneColors.Hairline,
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "Showing ${displayed.size} of ${filteredRecords.size}",
                                            fontSize = 11.5.sp,
                                            color = SlotOneColors.InkMuted,
                                        )
                                        Surface(
                                            modifier = Modifier.bounceClick(haptic = true, onClick = { logVisibleLimit += 30 }),
                                            shape = CircleShape,
                                            color = SlotOneColors.AccentSoft,
                                            tonalElevation = 0.dp,
                                            border = BorderStroke(0.75.dp, SlotOneColors.AccentBorder),
                                        ) {
                                            Text(
                                                text = "Show more",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = SlotOneColors.Accent,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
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
    }

    if (tripPlannerOpen) {
        TripBunkPlannerSheet(
            subjects = subjects,
            attendance = attendance,
            overrides = overrides,
            calendarOverrides = calendarOverrides,
            respectAcademicCalendar = respectAcademicCalendar,
            globalTarget = globalTarget,
            onDismiss = { tripPlannerOpen = false },
        )
    }

    if (unmarkedSheetOpen) {
        UnmarkedClassesSheet(
            sessions = unmarkedPast,
            onMarkSingle = onMarkAttendance,
            onMarkAllPresent = { list -> onMarkMultipleAttendance(list, AttendanceStatus.PRESENT) },
            onDismiss = { unmarkedSheetOpen = false },
        )
    }
}

/**
 * 270° Open-Arc Attendance Gauge (135° start, 270° sweep) with optional ghost baseline arc,
 * 2dp target threshold notch extending beyond the arc, and smooth animated tabular readout.
 */
@Composable
private fun OpenArcAttendanceGauge(
    percentage: Double?,
    animatedPercent: Float,
    targetPercent: Int,
    arcColor: Color,
    size: Dp,
    strokeWidth: Dp,
    notchOverhang: Dp,
    showBigPercent: Boolean,
    ghostPercent: Float? = null,
) {
    val trackColor = if (showBigPercent) SlotOneColors.Surface else SlotOneColors.SurfaceMuted
    val notchColor = SlotOneColors.InkPrimary
    val ghostColor = SlotOneColors.InkMuted.copy(alpha = 0.34f)

    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val overhangPx = notchOverhang.toPx()
            val pad = strokePx / 2f + overhangPx + 2.dp.toPx()
            val arcSize = Size(this.size.width - pad * 2f, this.size.height - pad * 2f)
            val topLeft = Offset(pad, pad)
            val startAngle = 135f
            val totalSweep = 270f

            // Track arc
            drawArc(
                color = trackColor,
                startAngle = startAngle,
                sweepAngle = totalSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )

            // Optional baseline ghost arc (during What-If simulation)
            if (ghostPercent != null && ghostPercent > 0f) {
                val ghostSweep = (ghostPercent.coerceIn(0f, 100f) / 100f) * totalSweep
                drawArc(
                    color = ghostColor,
                    startAngle = startAngle,
                    sweepAngle = ghostSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }

            if (percentage != null && animatedPercent > 0.2f) {
                val sweep = (animatedPercent.coerceIn(0f, 100f) / 100f) * totalSweep
                drawArc(
                    brush = Brush.sweepGradient(
                        0.0f to arcColor,
                        0.5f to arcColor.copy(alpha = 0.85f),
                        1.0f to arcColor,
                    ),
                    startAngle = startAngle,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }

            // Target threshold notch (2dp wide extending notchOverhang beyond outer arc edge)
            val targetAngleDeg = startAngle + (targetPercent.coerceIn(0, 100) / 100f) * totalSweep
            val rad = targetAngleDeg * (PI / 180.0)
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            val radius = arcSize.width / 2f
            val innerR = radius - strokePx / 2f - 1.5.dp.toPx()
            val outerR = radius + strokePx / 2f + overhangPx
            val cosA = cos(rad).toFloat()
            val sinA = sin(rad).toFloat()
            drawLine(
                color = notchColor,
                start = Offset(cx + innerR * cosA, cy + innerR * sinA),
                end = Offset(cx + outerR * cosA, cy + outerR * sinA),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(top = if (showBigPercent) 8.dp else 4.dp),
        ) {
            val pctLabel = percentage?.let {
                if (it % 1.0 == 0.0) "${it.toInt()}%" else "${it}%"
            } ?: "—"
            AnimatedCounterText(
                text = pctLabel,
                color = SlotOneColors.InkPrimary,
                fontSize = if (showBigPercent) 26.sp else 18.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.8).sp,
            )
            Text(
                text = if (showBigPercent) "TARGET $targetPercent%" else "$targetPercent%",
                fontSize = if (showBigPercent) 9.5.sp else 8.5.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                color = SlotOneColors.InkMuted,
                letterSpacing = 0.4.sp,
            )
        }
    }
}

@Composable
private fun SubjectAttendanceCard(
    subject: Subject,
    stat: SubjectAttendanceStats,
    projection: SemesterAttendanceProjection?,
    expanded: Boolean,
    attendNext: Int,
    missNext: Int,
    onToggleExpand: () -> Unit,
    onUpdateSim: (attendNext: Int, missNext: Int) -> Unit,
) {
    val pal = subject.color.palette()
    val margin = when {
        stat.conducted == 0 -> "No records"
        stat.mustAttend > 0 -> "Attend next ${stat.mustAttend}"
        stat.canMiss > 0 -> "Can miss ${stat.canMiss}"
        else -> "Attend next class"
    }
    Column(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().clickable(onClick = onToggleExpand).padding(horizontal = 3.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(9.dp).background(pal.accent, CircleShape))
                Text(subject.name, Modifier.weight(1f).padding(horizontal = 9.dp), fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text(stat.percentage?.let { "${it.toString().removeSuffix(".0")}%" } ?: "—", fontSize = 19.sp, fontWeight = FontWeight.Bold)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(start = 18.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(margin, fontSize = 14.sp, color = healthColor(stat.health), fontWeight = FontWeight.Medium)
                    Text("${stat.present}/${stat.conducted} attended  ·  Target ${stat.target}%",
                        fontSize = 13.sp, color = SlotOneColors.InkMuted)
                    if (projection != null && projection.remainingClasses > 0) {
                        val projText = when {
                            !projection.isRecoverable ->
                                "${projection.remainingClasses} left · max ${projection.maxPossiblePercentage?.toString()?.removeSuffix(".0") ?: "—"}% (shortage)"
                            stat.conducted == 0 ->
                                "${projection.remainingClasses} classes left this sem · ${projection.totalSafeBunksRemaining} total bunks"
                            else ->
                                "${projection.remainingClasses} left · max ${projection.maxPossiblePercentage?.toString()?.removeSuffix(".0") ?: "—"}% · ${projection.totalSafeBunksRemaining} sem bunks"
                        }
                        Text(
                            text = projText,
                            fontSize = 12.sp,
                            color = if (!projection.isRecoverable) SlotOneColors.Danger else SlotOneColors.InkSubtle,
                        )
                    }
                }
                Text(if (expanded) "Close" else if (attendNext + missNext > 0) "Simulating" else "What if?",
                    color = SlotOneColors.Accent, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            WhatIfSimulatorTray(
                stat = stat,
                attendNext = attendNext,
                missNext = missNext,
                onUpdateSim = onUpdateSim,
            )
        }
        HorizontalDivider(Modifier.padding(top = 8.dp), color = SlotOneColors.Hairline)
    }
}

@Composable
private fun WhatIfSimulatorTray(
    stat: SubjectAttendanceStats,
    attendNext: Int,
    missNext: Int,
    onUpdateSim: (attendNext: Int, missNext: Int) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val sim = remember(stat, attendNext, missNext) {
        TimetableEngine.simulateAttendanceWhatIf(stat, attendNext, missNext)
    }
    val hasChanges = attendNext > 0 || missNext > 0

    // Fire crisp haptic feedback whenever simulation crosses the target threshold
    val isCurrentlyAboveTarget = (sim.simulatedPercentage ?: 0.0) >= stat.target.toDouble()
    var lastThresholdState by remember(stat.subjectId) { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(isCurrentlyAboveTarget, hasChanges) {
        if (hasChanges && lastThresholdState != null && lastThresholdState != isCurrentlyAboveTarget) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        lastThresholdState = isCurrentlyAboveTarget
    }

    val simGaugeAnim = remember(stat.subjectId) {
        Animatable((stat.percentage ?: 0.0).toFloat().coerceIn(0f, 100f))
    }
    LaunchedEffect(sim.simulatedPercentage) {
        simGaugeAnim.animateTo(
            targetValue = (sim.simulatedPercentage ?: 0.0).toFloat().coerceIn(0f, 100f),
            animationSpec = spring(dampingRatio = 0.84f, stiffness = 480f),
        )
    }

    val simHealthColor = healthColor(sim.health)
    val (simHealthLabel, simHealthBg, simHealthBorder) = when (sim.health) {
        AttendanceHealth.SAFE -> Triple("Safe", SlotOneColors.SafeSoft, SlotOneColors.SafeBorder)
        AttendanceHealth.BORDERLINE -> Triple("Borderline", SlotOneColors.WarningSoft, SlotOneColors.WarningBorder)
        AttendanceHealth.SHORTAGE -> Triple("Shortage", SlotOneColors.DangerSoft, SlotOneColors.DangerBorder)
        AttendanceHealth.NO_DATA -> Triple("No data", SlotOneColors.SurfaceMuted, SlotOneColors.Hairline)
    }

    val verdict = when {
        !hasChanges -> "Adjust Attend or Miss to preview future standing."
        sim.health == AttendanceHealth.SAFE ->
            if (sim.canMiss > 0) "Safe · can miss ${sim.canMiss} more"
            else "Safe · right above ${stat.target}% target"
        sim.health == AttendanceHealth.BORDERLINE ->
            if (sim.canMiss > 0) "Borderline · can miss ${sim.canMiss} more"
            else "On ${stat.target}% edge · attend next"
        sim.health == AttendanceHealth.SHORTAGE ->
            "Drops below ${stat.target}% · need ${sim.mustAttend} in a row"
        else -> "Add simulated classes to see projection."
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SlotOneColors.SurfaceElevated)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        HorizontalDivider(thickness = 0.75.dp, color = SlotOneColors.HairlineStrong.copy(alpha = 0.55f))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "WHAT-IF SIMULATOR",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                color = SlotOneColors.Accent,
            )
            if (hasChanges) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(SlotOneColors.SurfaceMuted)
                        .border(0.75.dp, SlotOneColors.HairlineStrong, CircleShape)
                        .bounceClick(haptic = true, onClick = { onUpdateSim(0, 0) })
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Reset simulator",
                        tint = SlotOneColors.InkSecondary,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = "Reset",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SlotOneColors.InkSecondary,
                    )
                }
            }
        }

        // Dual Tactile Steppers
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SimulatorStepperRow(
                label = "Attend next",
                dotColor = SlotOneColors.Safe,
                value = attendNext,
                onDecrement = { onUpdateSim((attendNext - 1).coerceAtLeast(0), missNext) },
                onIncrement = { onUpdateSim((attendNext + 1).coerceAtMost(50), missNext) },
            )
            SimulatorStepperRow(
                label = "Miss next",
                dotColor = SlotOneColors.Danger,
                value = missNext,
                onDecrement = { onUpdateSim(attendNext, (missNext - 1).coerceAtLeast(0)) },
                onIncrement = { onUpdateSim(attendNext, (missNext + 1).coerceAtMost(50)) },
            )
        }

        // Live Projected Readout Plate with 270° Ghost-Baseline Mini Gauge
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(SlotOneColors.Surface)
                .border(0.85.dp, SlotOneColors.HairlineStrong, RoundedCornerShape(16.dp))
                .padding(13.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OpenArcAttendanceGauge(
                percentage = sim.simulatedPercentage,
                animatedPercent = simGaugeAnim.value,
                targetPercent = stat.target,
                arcColor = simHealthColor,
                size = 86.dp,
                strokeWidth = 7.dp,
                notchOverhang = 3.dp,
                showBigPercent = false,
                ghostPercent = if (hasChanges) stat.percentage?.toFloat() else null,
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusPill(
                        text = simHealthLabel,
                        bg = simHealthBg,
                        fg = simHealthColor,
                        border = simHealthBorder,
                    )
                    if (hasChanges && stat.percentage != null) {
                        val deltaText = when {
                            sim.deltaPercentage > 0.0 -> "+${sim.deltaPercentage}%"
                            sim.deltaPercentage < 0.0 -> "${sim.deltaPercentage}%"
                            else -> "0.0%"
                        }
                        val (dBg, dFg, dBorder) = when {
                            sim.deltaPercentage > 0.0 -> Triple(SlotOneColors.SafeSoft, SlotOneColors.Safe, SlotOneColors.SafeBorder)
                            sim.deltaPercentage < 0.0 -> Triple(SlotOneColors.DangerSoft, SlotOneColors.Danger, SlotOneColors.DangerBorder)
                            else -> Triple(SlotOneColors.SurfaceMuted, SlotOneColors.InkSecondary, SlotOneColors.Hairline)
                        }
                        StatusPill(text = deltaText, bg = dBg, fg = dFg, border = dBorder, mono = true)
                    }
                }

                Text(
                    text = verdict,
                    fontSize = 12.sp,
                    fontWeight = if (hasChanges) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (hasChanges) simHealthColor else SlotOneColors.InkSecondary,
                    lineHeight = 16.sp,
                )

                Text(
                    text = "${sim.simulatedPresent}/${sim.simulatedConducted} classes projected",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = SlotOneColors.InkMuted,
                )
            }
        }
    }
}

@Composable
private fun SimulatorStepperRow(
    label: String,
    dotColor: Color,
    value: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SlotOneColors.SurfaceMuted)
            .border(0.75.dp, SlotOneColors.Hairline, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = SlotOneColors.InkPrimary,
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val canDec = value > 0
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(if (canDec) SlotOneColors.Surface else SlotOneColors.SurfaceSubtle)
                    .border(0.8.dp, if (canDec) SlotOneColors.HairlineStrong else SlotOneColors.Hairline, CircleShape)
                    .bounceClick(enabled = canDec, haptic = true, onClick = onDecrement),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Remove,
                    contentDescription = "Decrease $label",
                    tint = if (canDec) SlotOneColors.InkPrimary else SlotOneColors.InkSubtle,
                    modifier = Modifier.size(16.dp),
                )
            }

            Box(
                modifier = Modifier.width(28.dp),
                contentAlignment = Alignment.Center,
            ) {
                AnimatedCounterText(
                    text = value.toString(),
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = if (value > 0) dotColor else SlotOneColors.InkPrimary,
                )
            }

            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(SlotOneColors.AccentButton)
                    .bounceClick(haptic = true, onClick = onIncrement),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Increase $label",
                    tint = SlotOneColors.OnAccent,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun healthColor(health: AttendanceHealth): Color = when (health) {
    AttendanceHealth.SHORTAGE -> SlotOneColors.Danger
    AttendanceHealth.BORDERLINE -> SlotOneColors.Warning
    AttendanceHealth.SAFE -> SlotOneColors.Safe
    AttendanceHealth.NO_DATA -> SlotOneColors.HairlineStrong
}


@Composable
private fun FilterChipPill(
    label: String,
    selected: Boolean,
    dotColor: Color? = null,
    onClick: () -> Unit,
) {
    val bg by animateColorAsState(
        if (selected) SlotOneColors.AccentSoft else SlotOneColors.SurfaceMuted,
        label = "chipBg",
    )
    val fg by animateColorAsState(
        if (selected) SlotOneColors.Accent else SlotOneColors.InkSecondary,
        label = "chipFg",
    )
    val border by animateColorAsState(
        if (selected) SlotOneColors.AccentBorder else SlotOneColors.Hairline,
        label = "chipBorder",
    )
    Surface(
        modifier = Modifier.bounceClick(haptic = true, onClick = onClick),
        shape = CircleShape,
        color = bg,
        tonalElevation = 0.dp,
        border = BorderStroke(0.8.dp, border),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (dotColor != null) {
                Box(
                    modifier = Modifier
                        .size(6.5.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
            }
            Text(
                text = label,
                fontSize = 11.5.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = fg,
                maxLines = 1,
            )
        }
    }
}
