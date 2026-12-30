package com.nitc.slotone.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nitc.slotone.engine.TimetableEngine
import com.nitc.slotone.model.AcademicCalendarOverride
import com.nitc.slotone.model.AttendanceHealth
import com.nitc.slotone.model.AttendanceRecord
import com.nitc.slotone.model.AttendanceStatus
import com.nitc.slotone.model.ScheduleOverride
import com.nitc.slotone.model.Subject
import com.nitc.slotone.model.SubjectAttendanceStats
import com.nitc.slotone.ui.components.EmptyStatePlate
import com.nitc.slotone.ui.components.SectionEyebrow
import com.nitc.slotone.ui.components.SegmentedPillBar
import com.nitc.slotone.ui.components.StatusPill
import com.nitc.slotone.ui.components.SurfaceCard
import com.nitc.slotone.ui.components.bounceClick
import com.nitc.slotone.ui.theme.SlotOneColors
import com.nitc.slotone.ui.theme.palette

private enum class SubjectFilter(val label: String) {
    ALL("All"),
    BELOW_TARGET("Below Target"),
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
) {
    var subjectFilter by remember { mutableStateOf(SubjectFilter.ALL) }
    var expandedSubjectId by remember { mutableStateOf<String?>(null) }
    var simulatorBySubject by remember { mutableStateOf<Map<String, SimulatorCounts>>(emptyMap()) }

    var statusFilter by remember { mutableStateOf(LogFilter.ALL) }
    var selectedSubjectId by remember { mutableStateOf("all") }
    var logExpanded by remember { mutableStateOf(false) }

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
            SubjectFilter.BELOW_TARGET -> overall.perSubject.filter { it.health == AttendanceHealth.SHORTAGE }
            SubjectFilter.SAFE -> overall.perSubject.filter {
                it.health == AttendanceHealth.SAFE || it.health == AttendanceHealth.BORDERLINE
            }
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

    val animatedRingPct by animateFloatAsState(
        targetValue = (overall.percentage ?: 0.0).toFloat().coerceIn(0f, 100f),
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "overallRingPct",
    )
    val ringColor = when {
        overall.percentage == null -> SlotOneColors.HairlineStrong
        overall.percentage < globalTarget -> SlotOneColors.Danger
        overall.percentage < globalTarget + 5.0 -> SlotOneColors.Warning
        else -> SlotOneColors.Safe
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. Upgraded Hero Summary Card
        item(key = "att_editorial_hero") {
            SurfaceCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                backgroundColor = SlotOneColors.Surface,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = "ATTENDANCE · TARGET $globalTarget%",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                                color = SlotOneColors.InkMuted,
                            )
                            Text(
                                text = overall.percentage?.let { "${it}%" } ?: "—",
                                fontSize = 38.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-1.4).sp,
                                color = SlotOneColors.InkPrimary,
                            )
                            Text(
                                text = if (overall.conducted == 0) {
                                    "Mark classes on Today to start tracking"
                                } else {
                                    "${overall.present} of ${overall.conducted} conducted attended"
                                },
                                fontSize = 12.5.sp,
                                color = SlotOneColors.InkSecondary,
                            )
                        }

                        // Crisp Animated Circular Attendance Ring
                        Box(
                            modifier = Modifier.size(76.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            val track = SlotOneColors.SurfaceMuted
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val stroke = 7.dp.toPx()
                                val inset = stroke / 2f
                                val sz = Size(size.width - stroke, size.height - stroke)
                                drawArc(
                                    color = track,
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    topLeft = Offset(inset, inset),
                                    size = sz,
                                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                                )
                                if (overall.percentage != null) {
                                    drawArc(
                                        color = ringColor,
                                        startAngle = -90f,
                                        sweepAngle = (animatedRingPct / 100f) * 360f,
                                        useCenter = false,
                                        topLeft = Offset(inset, inset),
                                        size = sz,
                                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = if (overall.conducted > 0) "${overall.conducted}" else "0",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    color = SlotOneColors.InkPrimary,
                                )
                                Text(
                                    text = if (overall.conducted == 1) "class" else "classes",
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = SlotOneColors.InkMuted,
                                )
                            }
                        }
                    }

                    // 3 Compact Semantic Status Count Pills when subjects exist
                    if (overall.perSubject.isNotEmpty()) {
                        HorizontalDivider(thickness = 0.6.dp, color = SlotOneColors.Hairline)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            HeroStatusCountPill(
                                count = safeCount,
                                label = "Safe",
                                dotColor = SlotOneColors.Safe,
                                bg = SlotOneColors.SafeSoft,
                                fg = SlotOneColors.Safe,
                                border = SlotOneColors.SafeBorder,
                                modifier = Modifier.weight(1f),
                                onClick = { subjectFilter = SubjectFilter.SAFE },
                            )
                            HeroStatusCountPill(
                                count = borderlineCount,
                                label = "Borderline",
                                dotColor = SlotOneColors.Warning,
                                bg = SlotOneColors.WarningSoft,
                                fg = SlotOneColors.Warning,
                                border = SlotOneColors.WarningBorder,
                                modifier = Modifier.weight(1f),
                                onClick = { subjectFilter = SubjectFilter.SAFE },
                            )
                            HeroStatusCountPill(
                                count = shortageCount,
                                label = "Shortage",
                                dotColor = SlotOneColors.Danger,
                                bg = SlotOneColors.DangerSoft,
                                fg = SlotOneColors.Danger,
                                border = SlotOneColors.DangerBorder,
                                modifier = Modifier.weight(1f),
                                onClick = { subjectFilter = SubjectFilter.BELOW_TARGET },
                            )
                        }
                    }
                }
            }
        }

        // 2. Subjects Section & Filter Bar
        if (overall.perSubject.isEmpty()) {
            item(key = "att_no_subjects") {
                EmptyStatePlate(
                    icon = Icons.AutoMirrored.Rounded.FactCheck,
                    title = "No courses tracked yet",
                    subtitle = "Add your NITC Slot 1 courses in Week to track attendance margins and run What-If simulations.",
                )
            }
        } else {
            item(key = "att_subject_filter") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionEyebrow(
                        kicker = "COURSES · TAP TO SIMULATE",
                        title = "Subject Breakdown",
                        trailing = {
                            StatusPill(
                                text = "${filteredSubjects.size}/${overall.perSubject.size}",
                                bg = SlotOneColors.SurfaceMuted,
                                fg = SlotOneColors.InkSecondary,
                                mono = true,
                            )
                        },
                    )
                    SegmentedPillBar(
                        items = SubjectFilter.entries.map { it.label },
                        selectedIndex = subjectFilter.ordinal,
                        onSelect = { idx -> subjectFilter = SubjectFilter.entries[idx] },
                    )
                }
            }

            if (filteredSubjects.isEmpty()) {
                item(key = "att_filtered_empty") {
                    val (title, subtitle) = when (subjectFilter) {
                        SubjectFilter.BELOW_TARGET -> "All courses on target" to "None of your tracked subjects are below their target attendance."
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

        // 3. Collapsible Session Log
        item(key = "att_log") {
            SurfaceCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .bounceClick(haptic = true, onClick = { logExpanded = !logExpanded })
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                tint = SlotOneColors.InkSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Session Log",
                                fontSize = 14.sp,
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
                            HorizontalDivider(thickness = 0.6.dp, color = SlotOneColors.Hairline)
                            Spacer(modifier = Modifier.height(10.dp))

                            if (subjects.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    FilterChipPill("All", effectiveSubjectId == "all") { selectedSubjectId = "all" }
                                    subjects.forEach { s ->
                                        FilterChipPill(s.name, effectiveSubjectId == s.id) { selectedSubjectId = s.id }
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
                                    FilterChipPill(tab.label, statusFilter == tab, darkStyle = false) { statusFilter = tab }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider(thickness = 0.6.dp, color = SlotOneColors.Hairline)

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
                                val displayed = filteredRecords.take(40)
                                displayed.forEachIndexed { idx, entry ->
                                    val sub = subjectMap[entry.subjectId] ?: return@forEachIndexed
                                    val (statusText, statusColor, statusIcon) = when (entry.status) {
                                        AttendanceStatus.PRESENT -> Triple("Present", SlotOneColors.Safe, Icons.Rounded.CheckCircle)
                                        AttendanceStatus.ABSENT -> Triple("Absent", SlotOneColors.Danger, Icons.Rounded.Cancel)
                                        AttendanceStatus.NOT_TAKEN -> Triple("Not Taken", SlotOneColors.InkSecondary, Icons.Rounded.Schedule)
                                        AttendanceStatus.CANCELED -> Triple("Canceled", SlotOneColors.InkMuted, Icons.Rounded.Cancel)
                                    }

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = sub.name,
                                                fontSize = 13.sp,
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
                                        IconButton(onClick = { onClearAttendance(entry.id) }, modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Rounded.DeleteOutline, "Delete", tint = SlotOneColors.InkMuted, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                    if (idx < displayed.lastIndex) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(horizontal = 16.dp),
                                            thickness = 0.5.dp,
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
}

@Composable
private fun HeroStatusCountPill(
    count: Int,
    label: String,
    dotColor: Color,
    bg: Color,
    fg: Color,
    border: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(0.75.dp, border, RoundedCornerShape(12.dp))
            .bounceClick(haptic = true, onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(dotColor),
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = "$count $label",
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SubjectAttendanceCard(
    subject: Subject,
    stat: SubjectAttendanceStats,
    expanded: Boolean,
    attendNext: Int,
    missNext: Int,
    onToggleExpand: () -> Unit,
    onUpdateSim: (attendNext: Int, missNext: Int) -> Unit,
) {
    val pal = subject.color.palette()
    val animBar by animateFloatAsState(
        targetValue = ((stat.percentage ?: 0.0) / 100.0).toFloat().coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "bar_${subject.id}",
    )
    val barColor = healthColor(stat.health)

    val (marginLabel, marginBg, marginFg, marginBorder) = when (stat.health) {
        AttendanceHealth.SHORTAGE -> Quad(
            "Need ${stat.mustAttend}",
            SlotOneColors.DangerSoft,
            SlotOneColors.Danger,
            SlotOneColors.DangerBorder,
        )
        AttendanceHealth.SAFE -> Quad(
            if (stat.canMiss > 0) "Can miss ${stat.canMiss}" else "On target",
            SlotOneColors.SafeSoft,
            SlotOneColors.Safe,
            SlotOneColors.SafeBorder,
        )
        AttendanceHealth.BORDERLINE -> Quad(
            if (stat.canMiss > 0) "Can miss ${stat.canMiss}" else "Hold line",
            SlotOneColors.WarningSoft,
            SlotOneColors.Warning,
            SlotOneColors.WarningBorder,
        )
        AttendanceHealth.NO_DATA -> Quad(
            "No logs",
            SlotOneColors.SurfaceMuted,
            SlotOneColors.InkMuted,
            Color.Transparent,
        )
    }

    val hasActiveSim = attendNext > 0 || missNext > 0

    SurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        borderColor = if (expanded) SlotOneColors.AccentBorder else SlotOneColors.Hairline,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Main Subject Summary (tappable to expand What-If Simulator)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .bounceClick(haptic = true, onClick = onToggleExpand)
                    .padding(horizontal = 16.dp, vertical = 15.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(11.dp),
                ) {
                    // Crisp Subject Color Bar
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(38.dp)
                            .clip(CircleShape)
                            .background(pal.accent),
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = subject.name,
                            fontSize = 14.5.sp,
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
                                text = "${stat.present}/${stat.conducted}",
                                fontSize = 11.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                                color = SlotOneColors.InkSecondary,
                            )
                            Text("·", fontSize = 11.sp, color = SlotOneColors.InkMuted)
                            Text(
                                text = "Target ${stat.target}%",
                                fontSize = 11.5.sp,
                                color = SlotOneColors.InkMuted,
                            )
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = stat.percentage?.let { "${it}%" } ?: "—",
                            fontSize = 16.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = SlotOneColors.InkPrimary,
                        )
                        StatusPill(
                            text = marginLabel,
                            bg = marginBg,
                            fg = marginFg,
                            border = marginBorder,
                        )
                    }
                }

                // Smooth Progress Bar with Target Marker
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(SlotOneColors.SurfaceMuted),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(animBar)
                                .clip(CircleShape)
                                .background(barColor),
                        )
                    }
                    val marker = SlotOneColors.InkPrimary.copy(alpha = 0.55f)
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val x = size.width * (stat.target / 100f).coerceIn(0f, 1f)
                        drawLine(
                            color = marker,
                            start = Offset(x, 0f),
                            end = Offset(x, size.height),
                            strokeWidth = 1.6.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }
                }

                // Footer Row: Insight + Sleek "Simulate" Expand Pill
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val insight = when (stat.health) {
                        AttendanceHealth.SHORTAGE -> "Attend next ${stat.mustAttend} to reach ${stat.target}%"
                        AttendanceHealth.SAFE -> if (stat.canMiss > 0) "Safe · ${stat.canMiss} bunk margin" else "Above ${stat.target}% target"
                        AttendanceHealth.BORDERLINE -> if (stat.canMiss > 0) "Borderline · ${stat.canMiss} margin" else "On target · don't miss next"
                        AttendanceHealth.NO_DATA -> "No classes logged yet"
                    }
                    Text(
                        text = insight,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = barColor.takeIf { stat.health != AttendanceHealth.NO_DATA } ?: SlotOneColors.InkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                    )

                    val simPillBg by animateColorAsState(
                        if (expanded || hasActiveSim) SlotOneColors.AccentSoft else SlotOneColors.SurfaceMuted,
                        label = "simPillBg",
                    )
                    val simPillFg by animateColorAsState(
                        if (expanded || hasActiveSim) SlotOneColors.Accent else SlotOneColors.InkSecondary,
                        label = "simPillFg",
                    )
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(simPillBg)
                            .border(
                                width = if (expanded || hasActiveSim) 0.75.dp else 0.dp,
                                color = if (expanded || hasActiveSim) SlotOneColors.AccentBorder else Color.Transparent,
                                shape = CircleShape,
                            )
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = simPillFg,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = if (hasActiveSim && !expanded) "Simulating" else "Simulate",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = simPillFg,
                        )
                        Icon(
                            imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (expanded) "Collapse simulator" else "Expand simulator",
                            tint = simPillFg,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            }

            // Expandable Inline "What-If" Attendance Simulator Tray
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
        }
    }
}

@Composable
private fun WhatIfSimulatorTray(
    stat: SubjectAttendanceStats,
    attendNext: Int,
    missNext: Int,
    onUpdateSim: (attendNext: Int, missNext: Int) -> Unit,
) {
    val sim = remember(stat, attendNext, missNext) {
        TimetableEngine.simulateAttendanceWhatIf(stat, attendNext, missNext)
    }
    val hasChanges = attendNext > 0 || missNext > 0

    val currentRatio = ((stat.percentage ?: 0.0) / 100.0).toFloat().coerceIn(0f, 1f)
    val projectedRatio by animateFloatAsState(
        targetValue = ((sim.simulatedPercentage ?: 0.0) / 100.0).toFloat().coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "simProjectedBar",
    )

    val simHealthColor = healthColor(sim.health)
    val (simHealthLabel, simHealthBg, simHealthBorder) = when (sim.health) {
        AttendanceHealth.SAFE -> Triple("Safe", SlotOneColors.SafeSoft, SlotOneColors.SafeBorder)
        AttendanceHealth.BORDERLINE -> Triple("Borderline", SlotOneColors.WarningSoft, SlotOneColors.WarningBorder)
        AttendanceHealth.SHORTAGE -> Triple("Shortage", SlotOneColors.DangerSoft, SlotOneColors.DangerBorder)
        AttendanceHealth.NO_DATA -> Triple("No data", SlotOneColors.SurfaceMuted, SlotOneColors.Hairline)
    }

    val verdict = when {
        !hasChanges -> "Tap + on Attend or Miss to project your future standing."
        sim.health == AttendanceHealth.SAFE ->
            if (sim.canMiss > 0) "Still safe · can miss ${sim.canMiss} more"
            else "Safe · right above ${stat.target}% target"
        sim.health == AttendanceHealth.BORDERLINE ->
            if (sim.canMiss > 0) "Borderline · can miss ${sim.canMiss} more"
            else "On ${stat.target}% edge · don't miss next"
        sim.health == AttendanceHealth.SHORTAGE ->
            if (stat.health != AttendanceHealth.SHORTAGE && stat.percentage != null) {
                "Drops below ${stat.target}% · need ${sim.mustAttend} consecutive"
            } else {
                "Below ${stat.target}% · need ${sim.mustAttend} consecutive"
            }
        else -> "Add simulated classes to see projection."
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SlotOneColors.SurfaceSubtle)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        HorizontalDivider(thickness = 0.6.dp, color = SlotOneColors.Hairline)

        // Simulator Header + Quick Reset Pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "WHAT-IF SIMULATOR",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                color = SlotOneColors.Accent,
            )
            if (hasChanges) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(SlotOneColors.Surface)
                        .border(0.75.dp, SlotOneColors.Hairline, CircleShape)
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

        // Live Projected Readout Plate
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(SlotOneColors.Surface)
                .border(0.75.dp, SlotOneColors.Hairline, RoundedCornerShape(16.dp))
                .padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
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
                    val baseStr = stat.percentage?.let { "${it}%" } ?: "—"
                    val projStr = sim.simulatedPercentage?.let { "${it}%" } ?: "—"
                    Text(
                        text = "$baseStr → $projStr",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = SlotOneColors.InkPrimary,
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
                            else -> Triple(SlotOneColors.SurfaceMuted, SlotOneColors.InkSecondary, Color.Transparent)
                        }
                        StatusPill(text = deltaText, bg = dBg, fg = dFg, border = dBorder, mono = true)
                    }
                }
                StatusPill(
                    text = simHealthLabel,
                    bg = simHealthBg,
                    fg = simHealthColor,
                    border = simHealthBorder,
                )
            }

            // Dual / Layered Progress Bar Comparing Current vs Projected %
            val trackColor = SlotOneColors.SurfaceMuted
            val currentGhostColor = SlotOneColors.InkSecondary.copy(alpha = 0.30f)
            val lossGhostColor = SlotOneColors.Danger.copy(alpha = 0.25f)
            val gainHighlightColor = SlotOneColors.Safe
            val targetMarkerColor = SlotOneColors.InkPrimary.copy(alpha = 0.6f)
            val targetFraction = (stat.target / 100f).coerceIn(0f, 1f)

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .clipToBounds(),
            ) {
                val barHeight = 6.dp.toPx()
                val topY = (size.height - barHeight) / 2f
                val corner = CornerRadius(barHeight / 2f, barHeight / 2f)

                // Track
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(0f, topY),
                    size = Size(size.width, barHeight),
                    cornerRadius = corner,
                )

                if (projectedRatio >= currentRatio) {
                    // Projected gain layer behind/extended
                    if (projectedRatio > 0f) {
                        drawRoundRect(
                            color = if (hasChanges) gainHighlightColor else simHealthColor,
                            topLeft = Offset(0f, topY),
                            size = Size(size.width * projectedRatio, barHeight),
                            cornerRadius = corner,
                        )
                    }
                    // Original baseline layer
                    if (currentRatio > 0f && hasChanges) {
                        drawRoundRect(
                            color = simHealthColor.copy(alpha = 0.55f),
                            topLeft = Offset(0f, topY),
                            size = Size(size.width * currentRatio, barHeight),
                            cornerRadius = corner,
                        )
                    }
                } else {
                    // Original higher baseline ghost showing lost ground
                    if (currentRatio > 0f) {
                        drawRoundRect(
                            color = lossGhostColor,
                            topLeft = Offset(0f, topY),
                            size = Size(size.width * currentRatio, barHeight),
                            cornerRadius = corner,
                        )
                    }
                    // Lower projected bar
                    if (projectedRatio > 0f) {
                        drawRoundRect(
                            color = simHealthColor,
                            topLeft = Offset(0f, topY),
                            size = Size(size.width * projectedRatio, barHeight),
                            cornerRadius = corner,
                        )
                    }
                }

                // Current position reference tick when simulating
                if (hasChanges && stat.percentage != null) {
                    val curX = size.width * currentRatio
                    drawLine(
                        color = currentGhostColor,
                        start = Offset(curX, topY - 1.dp.toPx()),
                        end = Offset(curX, topY + barHeight + 1.dp.toPx()),
                        strokeWidth = 1.5.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }

                // Target marker line
                val targetX = size.width * targetFraction
                drawLine(
                    color = targetMarkerColor,
                    start = Offset(targetX, 0f),
                    end = Offset(targetX, size.height),
                    strokeWidth = 1.6.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            // Actionable Verdict + Projected Ratio Count
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = verdict,
                    fontSize = 12.sp,
                    fontWeight = if (hasChanges) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (hasChanges) simHealthColor else SlotOneColors.InkSecondary,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                )
                Text(
                    text = "${sim.simulatedPresent}/${sim.simulatedConducted}",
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
            .background(SlotOneColors.Surface)
            .border(0.75.dp, SlotOneColors.Hairline, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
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
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(if (canDec) SlotOneColors.SurfaceMuted else SlotOneColors.SurfaceSubtle)
                    .border(0.75.dp, SlotOneColors.Hairline, CircleShape)
                    .bounceClick(enabled = canDec, haptic = true, onClick = onDecrement),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Remove,
                    contentDescription = "Decrease $label",
                    tint = if (canDec) SlotOneColors.InkPrimary else SlotOneColors.InkMuted.copy(alpha = 0.45f),
                    modifier = Modifier.size(16.dp),
                )
            }

            Text(
                text = value.toString(),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = if (value > 0) dotColor else SlotOneColors.InkPrimary,
                modifier = Modifier.width(24.dp),
                textAlign = TextAlign.Center,
            )

            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(SlotOneColors.Action)
                    .bounceClick(haptic = true, onClick = onIncrement),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Increase $label",
                    tint = SlotOneColors.OnAction,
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

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
private fun FilterChipPill(
    label: String,
    selected: Boolean,
    darkStyle: Boolean = true,
    onClick: () -> Unit,
) {
    val bg by animateColorAsState(
        when {
            selected && darkStyle -> SlotOneColors.Action
            selected && !darkStyle -> SlotOneColors.AccentSoft
            else -> SlotOneColors.SurfaceMuted
        },
        label = "chipBg",
    )
    val fg by animateColorAsState(
        when {
            selected && darkStyle -> SlotOneColors.OnAction
            selected && !darkStyle -> SlotOneColors.Accent
            else -> SlotOneColors.InkSecondary
        },
        label = "chipFg",
    )
    Surface(
        modifier = Modifier.bounceClick(haptic = true, onClick = onClick),
        shape = CircleShape,
        color = bg,
        border = if (selected && !darkStyle) BorderStroke(0.75.dp, SlotOneColors.AccentBorder) else null,
    ) {
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = fg,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
        )
    }
}
