package com.nitc.slotone.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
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
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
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
import com.nitc.slotone.data.NitcSlots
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

    val recentMarks = remember(attendance) {
        attendance.filter { it.status == AttendanceStatus.PRESENT || it.status == AttendanceStatus.ABSENT }
            .sortedWith(compareBy<AttendanceRecord> { it.date }.thenBy { it.periodId.index })
            .groupBy { it.subjectId }.mapValues { (_, marks) -> marks.takeLast(8) }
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
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (overall.perSubject.isNotEmpty()) item(key = "overview") {
            val c = SlotOneColors
            val heroSignal = when {
                overall.conducted == 0 -> c.Accent
                shortageCount > 0 || (overall.percentage != null && overall.percentage < globalTarget) -> c.Danger
                borderlineCount > 0 -> c.Warning
                else -> c.Safe
            }
            val pctNumber = overall.percentage?.let {
                if (it % 1.0 == 0.0) it.toInt().toString() else it.toString()
            } ?: "—"
            SurfaceCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f).padding(end = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            // Oversized Swiss Editorial Display Percentage
                            Row(verticalAlignment = Alignment.Top) {
                                Text(
                                    text = pctNumber,
                                    fontSize = 54.sp,
                                    lineHeight = 54.sp,
                                    letterSpacing = (-2.6).sp,
                                    fontWeight = FontWeight.Bold,
                                    color = c.InkPrimary,
                                    maxLines = 1,
                                )
                                if (overall.percentage != null) {
                                    Text(
                                        text = "%",
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = heroSignal,
                                        modifier = Modifier.padding(top = 6.dp, start = 2.dp),
                                    )
                                }
                            }
                            Text(
                                text = "${overall.present} / ${overall.conducted} attended · Target $globalTarget%",
                                fontSize = 12.5.sp,
                                fontFamily = FontFamily.Monospace,
                                color = c.InkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = summary,
                                color = if (shortageCount > 0) c.Danger else if (borderlineCount > 0) c.Warning else c.Safe,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            // Tactile stadium-tick breakdown (not a flat SaaS progress bar)
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("$safeCount safe", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.Safe)
                                if (borderlineCount > 0) {
                                    Text("$borderlineCount close", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.Warning)
                                }
                                if (shortageCount > 0) {
                                    Text("$shortageCount low", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.Danger)
                                }
                            }
                        }

                        // 100-Dot Hardware LED Matrix (1 dot = 1%, horizontal target laser line)
                        AttendanceDotMatrix(
                            animatedPercent = { gaugeAnim.value },
                            hasData = overall.percentage != null,
                            targetPercent = globalTarget,
                            litColor = heroSignal,
                        )
                    }

                    // Clean architectural hairline action strip (zero chunky bordered pill buttons)
                    HorizontalDivider(thickness = 0.75.dp, color = c.Hairline)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        if (unmarkedPast.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .bounceClick(haptic = true) { unmarkedSheetOpen = true }
                                    .padding(vertical = 4.dp, horizontal = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(Modifier.size(7.dp).clip(CircleShape).background(c.Warning))
                                Text(
                                    text = "${unmarkedPast.size} unmarked",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = c.Warning,
                                )
                            }
                        } else {
                            Text(
                                text = "All past classes marked",
                                fontSize = 12.5.sp,
                                color = c.InkMuted,
                            )
                        }
                        Text(
                            text = "Trip planner ↗",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = c.Accent,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .bounceClick(haptic = true) { tripPlannerOpen = true }
                                .padding(vertical = 4.dp, horizontal = 4.dp),
                        )
                    }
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
                        marks = recentMarks[stat.subjectId].orEmpty(),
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
 * 270° Calibrated Open-Arc Attendance Dial (135° start, 270° sweep) with outer precision ticks,
 * optional ghost baseline arc, luminous leading-edge orb, and target threshold pin.
 */
@Composable
private fun OpenArcAttendanceGauge(
    percentage: Double?,
    animatedPercent: () -> Float,
    targetPercent: Int,
    arcColor: Color,
    size: Dp,
    strokeWidth: Dp,
    notchOverhang: Dp,
    showBigPercent: Boolean,
    ghostPercent: Float? = null,
    showTicks: Boolean = false,
) {
    val trackColor = SlotOneColors.SurfaceMuted
    val notchColor = SlotOneColors.InkPrimary
    val tickBase = SlotOneColors.HairlineStrong
    val ghostColor = SlotOneColors.InkMuted.copy(alpha = 0.34f)
    val surfaceColor = SlotOneColors.Surface

    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val overhangPx = notchOverhang.toPx()
            val tickAllowance = if (showTicks) 8.dp.toPx() else 2.dp.toPx()
            val pad = strokePx / 2f + overhangPx + tickAllowance
            val arcSize = Size(this.size.width - pad * 2f, this.size.height - pad * 2f)
            val topLeft = Offset(pad, pad)
            val startAngle = 135f
            val totalSweep = 270f
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            val radius = arcSize.width / 2f

            val progress = animatedPercent().coerceIn(0f, 100f)

            // Outer calibrated precision tick ring
            if (showTicks) {
                val steps = 20
                for (i in 0..steps) {
                    val pctStep = i * (100f / steps)
                    val angleDeg = startAngle + (i.toFloat() / steps) * totalSweep
                    val rad = angleDeg * (PI / 180.0)
                    val cosA = cos(rad).toFloat()
                    val sinA = sin(rad).toFloat()
                    val major = i % 5 == 0
                    val rStart = radius + strokePx / 2f + 2.5.dp.toPx()
                    val rEnd = rStart + (if (major) 5.dp else 2.5.dp).toPx()
                    val lit = percentage != null && pctStep <= progress + 0.5f
                    drawLine(
                        color = if (lit) arcColor.copy(alpha = if (major) 0.9f else 0.52f)
                        else tickBase.copy(alpha = if (major) 0.85f else 0.45f),
                        start = Offset(cx + rStart * cosA, cy + rStart * sinA),
                        end = Offset(cx + rEnd * cosA, cy + rEnd * sinA),
                        strokeWidth = (if (major) 1.6.dp else 1.dp).toPx(),
                        cap = StrokeCap.Round,
                    )
                }
            }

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

            if (percentage != null && progress > 0.2f) {
                val sweep = (progress / 100f) * totalSweep
                // Subtle soft under-glow behind active sweep
                drawArc(
                    color = arcColor.copy(alpha = 0.20f),
                    startAngle = startAngle,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx + 5.dp.toPx(), cap = StrokeCap.Round),
                )
                drawArc(
                    brush = Brush.sweepGradient(
                        0.0f to arcColor,
                        0.5f to arcColor.copy(alpha = 0.88f),
                        1.0f to arcColor,
                    ),
                    startAngle = startAngle,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
                // Luminous leading-edge indicator orb
                val tipRad = (startAngle + sweep) * (PI / 180.0)
                val tipOffset = Offset(
                    cx + radius * cos(tipRad).toFloat(),
                    cy + radius * sin(tipRad).toFloat(),
                )
                drawCircle(color = surfaceColor, radius = strokePx * 0.34f, center = tipOffset)
                drawCircle(color = arcColor, radius = strokePx * 0.18f, center = tipOffset)
            }

            // Target threshold notch extending beyond arc
            val targetAngleDeg = startAngle + (targetPercent.coerceIn(0, 100) / 100f) * totalSweep
            val rad = targetAngleDeg * (PI / 180.0)
            val innerR = radius - strokePx / 2f - 2.dp.toPx()
            val outerR = radius + strokePx / 2f + overhangPx
            val cosA = cos(rad).toFloat()
            val sinA = sin(rad).toFloat()
            drawLine(
                color = notchColor,
                start = Offset(cx + innerR * cosA, cy + innerR * sinA),
                end = Offset(cx + outerR * cosA, cy + outerR * sinA),
                strokeWidth = 2.2.dp.toPx(),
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
            if (showBigPercent) {
                BasicText(pctLabel, Modifier.widthIn(max = 82.dp),
                    style = MaterialTheme.typography.headlineMedium.copy(color = SlotOneColors.InkPrimary),
                    autoSize = TextAutoSize.StepBased(14.sp, 26.sp, 1.sp), maxLines = 1)
            } else AnimatedCounterText(
                text = pctLabel,
                color = SlotOneColors.InkPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.8).sp,
            )
            BasicText(
                text = if (showBigPercent) "Target $targetPercent%" else "$targetPercent%",
                modifier = Modifier.widthIn(max = if (showBigPercent) 76.dp else 50.dp),
                style = MaterialTheme.typography.labelMedium.copy(color = SlotOneColors.InkMuted),
                autoSize = TextAutoSize.StepBased(8.sp, if (showBigPercent) 11.5.sp else 8.5.sp, .5.sp),
                maxLines = 1,
            )
        }
    }
}

/**
 * 10×10 Hardware LED Dot Matrix (100 micro-dots = 1% each) filling bottom-to-top,
 * with a razor-sharp horizontal calibration line across the target percentage threshold.
 */
@Composable
private fun AttendanceDotMatrix(
    animatedPercent: () -> Float,
    hasData: Boolean,
    targetPercent: Int,
    litColor: Color,
) {
    val c = SlotOneColors
    Canvas(modifier = Modifier.size(104.dp)) {
        val cols = 10
        val rows = 10
        val pad = 4.dp.toPx()
        val usableW = size.width - pad * 2f
        val usableH = size.height - pad * 2f
        val stepX = usableW / (cols - 1)
        val stepY = usableH / (rows - 1)
        val dotR = 2.8.dp.toPx()
        val litCount = if (hasData) animatedPercent().coerceIn(0f, 100f).toInt() else 0

        for (i in 0 until 100) {
            val rowFromBottom = i / cols
            val col = i % cols
            val cx = pad + col * stepX
            val cy = size.height - pad - rowFromBottom * stepY
            val isLit = i < litCount
            drawCircle(
                color = if (isLit) litColor else c.SurfaceMuted,
                radius = if (isLit) dotR else dotR * 0.78f,
                center = Offset(cx, cy),
            )
        }

        // Calibration threshold line at targetPercent (e.g. 80% = between row 7 & row 8)
        val targetFrac = (targetPercent / 100f).coerceIn(0.05f, 0.95f)
        val targetY = size.height - pad - usableH * targetFrac
        drawLine(
            color = c.InkPrimary.copy(alpha = 0.85f),
            start = Offset(0f, targetY),
            end = Offset(size.width, targetY),
            strokeWidth = 1.4.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

/**
 * Braun / Camera-Lens Vernier Caliper Scale (41 machined ticks across 0..100%).
 * Active ticks rise taller in the subject's health color; a machined downward triangle (▼)
 * and vertical calibration needle mark the exact target threshold.
 */
@Composable
private fun AttendanceCaliperScale(
    percentage: Double?,
    targetPercent: Int,
    maxPossiblePercent: Double?,
    activeColor: Color,
) {
    val c = SlotOneColors
    val fillFrac by animateFloatAsState(
        targetValue = ((percentage ?: 0.0) / 100.0).toFloat().coerceIn(0f, 1f),
        animationSpec = tween(420, easing = FastOutSlowInEasing),
        label = "caliperFill",
    )
    val targetFrac = (targetPercent / 100f).coerceIn(0f, 1f)
    val maxFrac = maxPossiblePercent?.let { (it / 100.0).toFloat().coerceIn(0f, 1f) } ?: 1f

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp),
    ) {
        val ticks = 40
        val topPad = 8.dp.toPx()
        val bottomY = size.height - 2.dp.toPx()
        val fullH = bottomY - topPad
        val stepX = size.width / ticks

        for (i in 0..ticks) {
            val frac = i.toFloat() / ticks
            val x = i * stepX
            val major = i % 10 == 0
            val lit = percentage != null && frac <= fillFrac + 0.004f
            val unreachable = frac > maxFrac + 0.005f

            val h = when {
                lit -> if (major) fullH else fullH * 0.78f
                major -> fullH * 0.62f
                else -> fullH * 0.36f
            }
            val color = when {
                lit -> activeColor
                unreachable -> c.Hairline.copy(alpha = 0.55f)
                major -> c.HairlineStrong
                else -> c.HairlineStrong.copy(alpha = 0.65f)
            }
            val strokeW = when {
                lit -> 2.4.dp.toPx()
                major -> 1.5.dp.toPx()
                else -> 1.1.dp.toPx()
            }
            drawLine(
                color = color,
                start = Offset(x, bottomY - h),
                end = Offset(x, bottomY),
                strokeWidth = strokeW,
                cap = StrokeCap.Round,
            )
        }

        // Machined Target Pointer (inverted triangle ▼ + full-height calibration needle)
        val tx = (size.width * targetFrac).coerceIn(4.dp.toPx(), size.width - 4.dp.toPx())
        val tri = Path().apply {
            moveTo(tx - 4.dp.toPx(), 0f)
            lineTo(tx + 4.dp.toPx(), 0f)
            lineTo(tx, 5.5.dp.toPx())
            close()
        }
        drawPath(tri, color = c.InkPrimary)
        drawLine(
            color = c.InkPrimary,
            start = Offset(tx, 5.dp.toPx()),
            end = Offset(tx, bottomY + 1.dp.toPx()),
            strokeWidth = 1.6.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

/**
 * Tactile notched bunk coupons (for safe margin) or hollow recovery blocks (for shortage).
 */
@Composable
private fun BunkCouponStrip(
    stat: SubjectAttendanceStats,
    healthColor: Color,
) {
    val c = SlotOneColors
    val label = when {
        stat.conducted == 0 -> "No records yet"
        stat.mustAttend > 0 -> "Need +${stat.mustAttend} in a row"
        stat.canMiss > 0 -> "${stat.canMiss} free ${if (stat.canMiss == 1) "bunk" else "bunks"}"
        else -> "On ${stat.target}% edge"
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (stat.canMiss > 0) {
            val stubs = stat.canMiss.coerceAtMost(4)
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                repeat(stubs) {
                    Canvas(Modifier.size(width = 14.dp, height = 10.dp)) {
                        drawRoundRect(
                            color = c.Safe,
                            size = size,
                            cornerRadius = CornerRadius(2.dp.toPx()),
                        )
                        // Punched side notches like a real transit coupon
                        drawCircle(color = c.Surface, radius = 2.dp.toPx(), center = Offset(0f, size.height / 2f))
                        drawCircle(color = c.Surface, radius = 2.dp.toPx(), center = Offset(size.width, size.height / 2f))
                    }
                }
            }
        } else if (stat.mustAttend > 0) {
            val slots = stat.mustAttend.coerceAtMost(5)
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                repeat(slots) {
                    Box(
                        modifier = Modifier
                            .size(width = 9.dp, height = 9.dp)
                            .border(1.4.dp, c.Danger, RoundedCornerShape(2.5.dp)),
                    )
                }
            }
        }
        Text(
            text = label,
            fontSize = 13.sp,
            color = if (stat.conducted == 0) c.InkMuted else healthColor,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SubjectAttendanceCard(
    subject: Subject,
    stat: SubjectAttendanceStats,
    projection: SemesterAttendanceProjection?,
    marks: List<AttendanceRecord>,
    expanded: Boolean,
    attendNext: Int,
    missNext: Int,
    onToggleExpand: () -> Unit,
    onUpdateSim: (attendNext: Int, missNext: Int) -> Unit,
) {
    val c = SlotOneColors
    val pal = subject.color.palette()
    val hColor = healthColor(stat.health)
    val shortLabel = remember(subject.name) { NitcSlots.getShortSubjectLabel(subject.name) }
    val pctText = stat.percentage?.let { "${it.toString().removeSuffix(".0")}%" } ?: "—"

    SurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        borderColor = if (stat.health == AttendanceHealth.SHORTAGE) c.DangerBorder else c.Hairline,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleExpand)
                .padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            // Header: Geometric Course Stamp + Title + Sculptural Oversized Percentage
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(pal.fill)
                        .border(1.dp, pal.border, RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = shortLabel.take(3),
                        fontSize = 10.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = pal.onFill,
                        maxLines = 1,
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Text(
                        text = subject.name,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = c.InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${stat.present}/${stat.conducted} · Target ${stat.target}%",
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        color = c.InkMuted,
                        maxLines = 1,
                    )
                }
                Text(
                    text = pctText,
                    fontSize = 27.sp,
                    lineHeight = 29.sp,
                    letterSpacing = (-1.1).sp,
                    fontWeight = FontWeight.Bold,
                    color = if (stat.conducted == 0) c.InkMuted else hColor,
                )
            }

            // Centerpiece: Precision Vernier Caliper Scale
            AttendanceCaliperScale(
                percentage = stat.percentage,
                targetPercent = stat.target,
                maxPossiblePercent = projection?.maxPossiblePercentage,
                activeColor = if (stat.conducted == 0) pal.accent else hColor,
            )

            // Middle Row: Notched Bunk Coupons / Recovery Slots + Punch-Card History
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    BunkCouponStrip(stat = stat, healthColor = hColor)
                }
                if (marks.isNotEmpty()) {
                    RecentMarks(marks)
                }
            }

            // Minimal Architectural Hairline Footer
            HorizontalDivider(thickness = 0.65.dp, color = c.Hairline)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val projText = when {
                    projection == null || projection.remainingClasses <= 0 -> "Semester complete"
                    !projection.isRecoverable ->
                        "${projection.remainingClasses} left · max ${projection.maxPossiblePercentage?.toString()?.removeSuffix(".0") ?: "—"}% (shortage)"
                    stat.conducted == 0 ->
                        "${projection.remainingClasses} left · ${projection.totalSafeBunksRemaining} sem bunks"
                    else ->
                        "${projection.remainingClasses} left · max ${projection.maxPossiblePercentage?.toString()?.removeSuffix(".0") ?: "—"}% · ${projection.totalSafeBunksRemaining} bunks"
                }
                Text(
                    text = projText,
                    fontSize = 11.5.sp,
                    fontFamily = FontFamily.Monospace,
                    color = if (projection != null && !projection.isRecoverable) c.Danger else c.InkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                )
                val simulating = attendNext + missNext > 0
                Text(
                    text = if (expanded) "Close ↗" else if (simulating) "Simulating ↘" else "What if ↘",
                    color = c.Accent,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                )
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
                animatedPercent = { simGaugeAnim.value },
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
