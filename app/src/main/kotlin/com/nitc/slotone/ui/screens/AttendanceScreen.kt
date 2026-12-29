package com.nitc.slotone.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Schedule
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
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
import com.nitc.slotone.ui.components.SurfaceCard
import com.nitc.slotone.ui.theme.SlotOneColors
import com.nitc.slotone.ui.theme.palette

private enum class LogFilter(val label: String) {
    ALL("All"),
    PRESENT("Present"),
    ABSENT("Absent"),
    NOT_TAKEN("Not Taken"),
}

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
        else -> SlotOneColors.Accent
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 106.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // 1. Editorial Open Attendance Header
        item(key = "att_editorial_hero") {
            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                    .background(if (SlotOneColors.dark) SlotOneColors.Surface else SlotOneColors.AccentSoft).padding(18.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "ATTENDANCE · TARGET $globalTarget%",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.7.sp,
                        color = SlotOneColors.InkMuted,
                    )
                    Text(
                        text = overall.percentage?.let { "${it}%" } ?: "—",
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-1.2).sp,
                        color = SlotOneColors.InkPrimary,
                    )
                    Text(
                        text = if (overall.conducted == 0) {
                            "Mark classes on Today to start tracking"
                        } else {
                            "${overall.present} of ${overall.conducted} attended" +
                                if (overall.shortageCount > 0) " · ${overall.shortageCount} below target" else " · All on track"
                        },
                        fontSize = 12.5.sp,
                        color = if (overall.shortageCount > 0) SlotOneColors.Danger else SlotOneColors.InkSecondary,
                    )
                }

                Box(modifier = Modifier.size(68.dp), contentAlignment = Alignment.Center) {
                    val track = if (SlotOneColors.dark) SlotOneColors.SurfaceMuted else SlotOneColors.AccentBorder
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val stroke = 6.dp.toPx()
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
                }
            }
        }

        // 2. Clean Per-Subject Progress List
        if (overall.perSubject.isNotEmpty()) {
            item(key = "att_subjects") {
                SurfaceCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                ) {
                    overall.perSubject.forEachIndexed { idx, stat ->
                        val sub = subjectMap[stat.subjectId] ?: return@forEachIndexed
                        val pal = sub.color.palette()
                        val animBar by animateFloatAsState(
                            targetValue = ((stat.percentage ?: 0.0) / 100.0).toFloat().coerceIn(0f, 1f),
                            animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
                            label = "bar_${sub.id}",
                        )
                        val barColor = when (stat.health) {
                            AttendanceHealth.SHORTAGE -> SlotOneColors.Danger
                            AttendanceHealth.BORDERLINE -> SlotOneColors.Warning
                            AttendanceHealth.SAFE -> SlotOneColors.Safe
                            AttendanceHealth.NO_DATA -> SlotOneColors.HairlineStrong
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(pal.accent),
                                )
                                Text(
                                    text = sub.name,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SlotOneColors.InkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = stat.percentage?.let { "${it}%" } ?: "—",
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SlotOneColors.InkPrimary,
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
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

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                val insight = when (stat.health) {
                                    AttendanceHealth.SHORTAGE -> "Attend next ${stat.mustAttend} to reach ${stat.target}%"
                                    AttendanceHealth.SAFE -> if (stat.canMiss > 0) "Can miss ${stat.canMiss} safely" else "Above ${stat.target}%"
                                    AttendanceHealth.BORDERLINE -> if (stat.canMiss > 0) "Can miss ${stat.canMiss}" else "On target · Don't miss next"
                                    AttendanceHealth.NO_DATA -> "No classes logged yet"
                                }
                                val insightColor = when (stat.health) {
                                    AttendanceHealth.SHORTAGE -> SlotOneColors.Danger
                                    AttendanceHealth.SAFE -> SlotOneColors.Safe
                                    AttendanceHealth.BORDERLINE -> SlotOneColors.Warning
                                    AttendanceHealth.NO_DATA -> SlotOneColors.InkMuted
                                }
                                Text(text = insight, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = insightColor)
                                Text(
                                    text = "${stat.present}/${stat.conducted}",
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = SlotOneColors.InkMuted,
                                )
                            }
                        }

                        if (idx < overall.perSubject.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                thickness = 0.6.dp,
                                color = SlotOneColors.Hairline,
                            )
                        }
                    }
                }
            }
        }

        // 3. Collapsible Session Log
        item(key = "att_log") {
            SurfaceCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { logExpanded = !logExpanded }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Session Log", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = SlotOneColors.InkPrimary)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("${filteredRecords.size}", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = SlotOneColors.InkMuted)
                            Icon(
                                imageVector = if (logExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = "Toggle log",
                                tint = SlotOneColors.InkMuted,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    AnimatedVisibility(visible = logExpanded) {
                        Column(modifier = Modifier.padding(bottom = 10.dp)) {
                            HorizontalDivider(thickness = 0.6.dp, color = SlotOneColors.Hairline)
                            Spacer(modifier = Modifier.height(10.dp))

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
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 22.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text("No entries yet.", fontSize = 12.sp, color = SlotOneColors.InkMuted)
                                }
                            } else {
                                filteredRecords.take(40).forEachIndexed { idx, entry ->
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
                                            .padding(start = 16.dp, end = 6.dp, top = 9.dp, bottom = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(sub.name, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = SlotOneColors.InkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                text = "${TimetableEngine.formatShortDate(entry.date)} · ${entry.periodId.startTime}",
                                                fontSize = 11.sp,
                                                fontFamily = FontFamily.Monospace,
                                                color = SlotOneColors.InkMuted,
                                            )
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Icon(statusIcon, null, tint = statusColor, modifier = Modifier.size(14.dp))
                                            Text(statusText, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = statusColor)
                                        }
                                        IconButton(onClick = { onClearAttendance(entry.id) }, modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Rounded.DeleteOutline, "Delete", tint = SlotOneColors.InkMuted, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                    if (idx < filteredRecords.take(40).lastIndex) {
                                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp, color = SlotOneColors.Hairline)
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
        modifier = Modifier.clickable(onClick = onClick),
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
