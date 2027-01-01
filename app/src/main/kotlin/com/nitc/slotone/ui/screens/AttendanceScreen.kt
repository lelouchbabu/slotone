package com.nitc.slotone.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import com.nitc.slotone.ui.components.SectionTabs
import com.nitc.slotone.ui.components.bounceClick
import com.nitc.slotone.ui.sheets.TripBunkPlannerSheet
import com.nitc.slotone.ui.sheets.UnmarkedClassesSheet
import com.nitc.slotone.ui.theme.SlotOneColors
import com.nitc.slotone.ui.theme.palette
import kotlin.math.roundToInt

private enum class SubjectFilter {
    ALL,
    SHORTAGE,
    BORDERLINE,
    SAFE,
}

private enum class LogFilter(val label: String) {
    ALL("All"),
    PRESENT("Present"),
    ABSENT("Absent"),
    NOT_TAKEN("Not taken"),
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
    val noDataCount = remember(overall.perSubject) {
        overall.perSubject.count { it.health == AttendanceHealth.NO_DATA }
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
        attendance
            .filter { it.status == AttendanceStatus.PRESENT || it.status == AttendanceStatus.ABSENT }
            .sortedWith(compareBy<AttendanceRecord> { it.date }.thenBy { it.periodId.index })
            .groupBy { it.subjectId }
            .mapValues { (_, marks) -> marks.takeLast(8) }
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

    val overallFraction by animateFloatAsState(
        targetValue = ((overall.percentage ?: 0.0) / 100.0).toFloat().coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "overallAttendanceTrack",
    )

    val standingLine = when {
        overall.conducted == 0 -> "Mark a class on Today to begin tracking."
        shortageCount == 1 -> "1 course below target"
        shortageCount > 1 -> "$shortageCount courses below target"
        borderlineCount == 1 -> "1 course close to its target"
        borderlineCount > 1 -> "$borderlineCount courses close to their targets"
        noDataCount > 0 -> "All marked courses above target"
        else -> "Every course is above target"
    }

    val standingColor = when {
        overall.conducted == 0 -> SlotOneColors.InkMuted
        shortageCount > 0 -> SlotOneColors.Danger
        borderlineCount > 0 -> SlotOneColors.Warning
        else -> SlotOneColors.Safe
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
    ) {
        item(key = "att_heading") {
            Text(
                text = "Attendance",
                style = MaterialTheme.typography.headlineLarge,
                color = SlotOneColors.InkPrimary,
            )
            Spacer(modifier = Modifier.height(18.dp))
        }

        if (overall.perSubject.isEmpty()) {
            item(key = "att_no_subjects") {
                HorizontalDivider(thickness = 0.75.dp, color = SlotOneColors.Hairline)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "No courses tracked yet",
                        style = MaterialTheme.typography.headlineMedium,
                        color = SlotOneColors.InkPrimary,
                    )
                    Text(
                        text = "Add your courses to track standing against your $globalTarget% target and plan safe absences.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlotOneColors.InkSecondary,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(role = Role.Button, onClick = onAddCourse)
                            .heightIn(min = 44.dp)
                            .padding(end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = SlotOneColors.Accent,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Add first course",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = SlotOneColors.Accent,
                        )
                    }
                }
                HorizontalDivider(thickness = 0.75.dp, color = SlotOneColors.Hairline)
            }
            return@LazyColumn
        }

        item(key = "att_overview") {
            val c = SlotOneColors
            val isBelowTarget = overall.percentage != null && overall.percentage < globalTarget
            val trackColor = when {
                overall.conducted == 0 -> c.HairlineStrong
                isBelowTarget -> c.Danger
                borderlineCount > 0 -> c.Warning
                else -> c.Accent
            }
            val pctLabel = formatPercent(overall.percentage)

            Column(
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {
                            contentDescription =
                                "Overall attendance $pctLabel, ${overall.present} of ${overall.conducted} attended, target $globalTarget percent. $standingLine"
                        },
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    BasicText(
                        text = pctLabel,
                        modifier = Modifier.widthIn(max = 152.dp),
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = 50.sp,
                            lineHeight = 52.sp,
                            letterSpacing = (-2.0).sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                            color = when {
                                overall.conducted == 0 -> c.InkMuted
                                isBelowTarget -> c.Danger
                                else -> c.InkPrimary
                            },
                        ),
                        autoSize = TextAutoSize.StepBased(34.sp, 50.sp, 1.sp),
                        maxLines = 1,
                    )

                    Text(
                        text = "${overall.present} of ${overall.conducted} attended",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFeatureSettings = "tnum",
                        ),
                        color = c.InkPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(bottom = 6.dp),
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                LedgerTargetTrack(
                    fillFraction = overallFraction,
                    targetPercent = globalTarget,
                    activeColor = trackColor,
                    showTargetLabel = true,
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = standingLine,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = if (shortageCount > 0 || borderlineCount > 0) FontWeight.Medium else FontWeight.Normal,
                    ),
                    color = standingColor,
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (unmarkedPast.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(
                                    role = Role.Button,
                                    onClickLabel = "Review unmarked classes",
                                    onClick = { unmarkedSheetOpen = true },
                                )
                                .heightIn(min = 44.dp)
                                .padding(end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(c.Warning),
                            )
                            Text(
                                text = "${unmarkedPast.size} unmarked",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = c.Warning,
                            )
                        }
                    } else {
                        Text(
                            text = "All past classes marked",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                            color = c.InkMuted,
                            modifier = Modifier.padding(vertical = 10.dp),
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(
                                role = Role.Button,
                                onClickLabel = "Open trip planner",
                                onClick = { tripPlannerOpen = true },
                            )
                            .heightIn(min = 44.dp)
                            .padding(start = 8.dp),
                        contentAlignment = Alignment.CenterEnd,
                    ) {
                        Text(
                            text = "Trip planner ↗",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = c.Accent,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                HorizontalDivider(thickness = 0.75.dp, color = c.Hairline)
                Spacer(modifier = Modifier.height(16.dp))
            }
        }

        item(key = "att_subject_filter") {
            SectionTabs(
                items = listOf("All", "Low $shortageCount", "Close $borderlineCount", "Safe $safeCount"),
                selectedIndex = subjectFilter.ordinal,
                onSelect = { subjectFilter = SubjectFilter.entries[it] },
            )
            Spacer(modifier = Modifier.height(6.dp))
        }

        if (filteredSubjects.isEmpty()) {
            item(key = "att_filtered_empty") {
                val (title, subtitle) = when (subjectFilter) {
                    SubjectFilter.SHORTAGE -> "No shortages" to "None of your courses are currently below target."
                    SubjectFilter.BORDERLINE -> "No courses on the margin" to "Your tracked courses are either comfortably safe or flagged below target."
                    SubjectFilter.SAFE -> "No courses in safe standing yet" to "Record attendance on Today to track courses meeting your target."
                    SubjectFilter.ALL -> "No courses" to "Add courses in Week to track attendance."
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = SlotOneColors.InkPrimary,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlotOneColors.InkMuted,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Show all courses",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.5.sp),
                        color = SlotOneColors.Accent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(role = Role.Button) { subjectFilter = SubjectFilter.ALL }
                            .padding(vertical = 10.dp),
                    )
                }
            }
        } else {
            itemsIndexed(filteredSubjects, key = { _, stat -> stat.subjectId }) { index, stat ->
                val subject = subjectMap[stat.subjectId] ?: return@itemsIndexed
                val isExpanded = expandedSubjectId == stat.subjectId
                val simCounts = simulatorBySubject[stat.subjectId] ?: SimulatorCounts()
                SubjectLedgerRow(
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
                if (index < filteredSubjects.lastIndex) {
                    HorizontalDivider(thickness = 0.75.dp, color = SlotOneColors.Hairline)
                }
            }
        }

        if (subjects.isEmpty()) return@LazyColumn

        item(key = "att_log") {
            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(thickness = 1.dp, color = SlotOneColors.HairlineStrong.copy(alpha = 0.55f))
            AttendanceLogSection(
                subjects = subjects,
                subjectMap = subjectMap,
                attendanceEmpty = attendance.isEmpty(),
                filteredRecords = filteredRecords,
                effectiveSubjectId = effectiveSubjectId,
                statusFilter = statusFilter,
                expanded = logExpanded,
                visibleLimit = logVisibleLimit,
                onToggleExpanded = { logExpanded = !logExpanded },
                onSelectSubject = { id ->
                    selectedSubjectId = id
                    logVisibleLimit = 25
                },
                onSelectStatus = { filter ->
                    statusFilter = filter
                    logVisibleLimit = 25
                },
                onShowMore = { logVisibleLimit += 30 },
                onClearAttendance = onClearAttendance,
            )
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

@Composable
private fun LedgerTargetTrack(
    fillFraction: Float,
    targetPercent: Int,
    activeColor: Color,
    maxPossibleFraction: Float? = null,
    ghostFraction: Float? = null,
    showTargetLabel: Boolean = false,
) {
    val c = SlotOneColors
    val clampedFill = fillFraction.coerceIn(0f, 1f)
    val targetFrac = (targetPercent / 100f).coerceIn(0f, 1f)
    val maxFrac = maxPossibleFraction?.coerceIn(0f, 1f)
    val ghostFrac = ghostFraction?.coerceIn(0f, 1f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                progressBarRangeInfo = ProgressBarRangeInfo(clampedFill, 0f..1f)
            },
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp),
        ) {
            val thickness = 3.5.dp.toPx()
            val inset = thickness / 2f
            val span = (size.width - thickness).coerceAtLeast(0f)
            fun xAt(fraction: Float) = inset + span * fraction

            drawLine(
                color = c.SurfaceMuted,
                start = Offset(inset, center.y),
                end = Offset(inset + span, center.y),
                strokeWidth = thickness,
                cap = StrokeCap.Round,
            )
            if (maxFrac != null && maxFrac > 0f && maxFrac < 0.995f) {
                drawLine(
                    color = c.HairlineStrong.copy(alpha = 0.42f),
                    start = Offset(inset, center.y),
                    end = Offset(xAt(maxFrac), center.y),
                    strokeWidth = thickness,
                    cap = StrokeCap.Round,
                )
            }
            if (clampedFill > 0.004f) {
                drawLine(
                    color = activeColor,
                    start = Offset(inset, center.y),
                    end = Offset(xAt(clampedFill), center.y),
                    strokeWidth = thickness,
                    cap = StrokeCap.Round,
                )
            }
            if (ghostFrac != null) {
                val gx = xAt(ghostFrac)
                drawLine(
                    color = c.InkMuted.copy(alpha = 0.65f),
                    start = Offset(gx, 3.dp.toPx()),
                    end = Offset(gx, size.height - 3.dp.toPx()),
                    strokeWidth = 1.25.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
            val tx = xAt(targetFrac)
            drawLine(
                color = c.InkPrimary,
                start = Offset(tx, 1.5.dp.toPx()),
                end = Offset(tx, size.height - 1.5.dp.toPx()),
                strokeWidth = 1.75.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }

        if (showTargetLabel) {
            TargetMarkerLabel(
                text = "Target $targetPercent%",
                fraction = targetFrac,
            )
        }
    }
}

@Composable
private fun TargetMarkerLabel(
    text: String,
    fraction: Float,
    modifier: Modifier = Modifier,
) {
    Layout(
        modifier = modifier.fillMaxWidth(),
        content = {
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = "tnum",
                ),
                color = SlotOneColors.InkMuted,
                maxLines = 1,
                softWrap = false,
            )
        },
    ) { measurables, constraints ->
        val placeable = measurables.first().measure(constraints.copy(minWidth = 0))
        val totalWidth = constraints.maxWidth
        val centerX = (totalWidth * fraction.coerceIn(0f, 1f)).roundToInt()
        val x = (centerX - placeable.width / 2).coerceIn(0, (totalWidth - placeable.width).coerceAtLeast(0))
        layout(totalWidth, placeable.height) {
            placeable.placeRelative(x, 0)
        }
    }
}

@Composable
private fun SubjectLedgerRow(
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
    val pctText = formatPercent(stat.percentage)
    val rateColor = when (stat.health) {
        AttendanceHealth.SHORTAGE -> c.Danger
        AttendanceHealth.BORDERLINE -> c.Warning
        AttendanceHealth.SAFE -> c.InkPrimary
        AttendanceHealth.NO_DATA -> c.InkMuted
    }
    val remaining = projection?.remainingClasses ?: 0
    val isHundredUnrecoverable = stat.target >= 100 && stat.absent > 0
    val isUnrecoverable = isHundredUnrecoverable || (projection != null && !projection.isRecoverable)
    val canMissNow = stat.canMiss.coerceAtMost(remaining)

    val guidanceText = when {
        stat.conducted == 0 -> "No classes marked yet"
        remaining <= 0 -> when {
            isHundredUnrecoverable -> "Cannot reach 100% target"
            stat.health == AttendanceHealth.SHORTAGE -> "Below ${stat.target}% target"
            else -> "Meets ${stat.target}% target"
        }
        isUnrecoverable -> {
            val best = projection?.maxPossiblePercentage
            if (best != null) "Best possible ${formatPercent(best)} this term"
            else "Cannot reach ${stat.target}% target"
        }
        stat.mustAttend == 1 -> "Attend the next class to reach ${stat.target}%"
        stat.mustAttend > 1 -> "Attend next ${stat.mustAttend} classes in a row"
        canMissNow > 0 -> "Can miss ${formatCount(canMissNow, "class", "classes")} now"
        else -> "Attend the next class"
    }
    val guidanceColor = when {
        stat.conducted == 0 -> c.InkMuted
        remaining <= 0 -> if (stat.health == AttendanceHealth.SHORTAGE) c.Danger else c.Safe
        isUnrecoverable || stat.mustAttend > 0 -> c.Danger
        canMissNow > 0 -> c.Safe
        stat.health == AttendanceHealth.BORDERLINE -> c.Warning
        else -> c.InkSecondary
    }
    val projectionNote = when {
        remaining <= 0 -> "No more classes scheduled"
        isUnrecoverable ->
            "${formatCount(remaining, "class", "classes")} left · ${stat.target}% unreachable"
        else -> {
            val termMisses = projection?.totalSafeBunksRemaining ?: 0
            "${formatCount(remaining, "class", "classes")} left · ${formatCount(termMisses, "miss", "misses")} by term end"
        }
    }
    val projectionNoteColor = if (remaining > 0 && isUnrecoverable) c.Danger else c.InkMuted
    val simulating = attendNext + missNext > 0

    Column(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    onClickLabel = if (expanded) "Close simulator for ${subject.name}" else "Simulate attendance for ${subject.name}",
                    onClick = onToggleExpand,
                )
                .padding(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .padding(top = 7.dp)
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(pal.accent),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = subject.name,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 16.sp,
                                lineHeight = 21.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = c.InkPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${stat.present} / ${stat.conducted} · Target ${stat.target}%",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 12.5.sp,
                                fontFeatureSettings = "tnum",
                            ),
                            color = c.InkMuted,
                            maxLines = 1,
                        )
                    }
                }

                Text(
                    text = pctText,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontSize = 23.sp,
                        lineHeight = 26.sp,
                        letterSpacing = (-0.8).sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = rateColor,
                    maxLines = 1,
                )
            }

            LedgerTargetTrack(
                fillFraction = ((stat.percentage ?: 0.0) / 100.0).toFloat(),
                targetPercent = stat.target,
                activeColor = if (stat.conducted == 0) pal.accent else hColor,
                maxPossibleFraction = projection?.maxPossiblePercentage?.let { (it / 100.0).toFloat() },
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = guidanceText,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.5.sp,
                        fontWeight = if (stat.conducted == 0) FontWeight.Normal else FontWeight.Medium,
                        fontFeatureSettings = "tnum",
                    ),
                    color = guidanceColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp),
                )
                if (marks.isNotEmpty()) {
                    RecentMarks(marks)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = projectionNote,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.sp,
                        fontFeatureSettings = "tnum",
                    ),
                    color = projectionNoteColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp),
                )
                Text(
                    text = when {
                        expanded -> "Done"
                        simulating -> "Simulating"
                        else -> "What if"
                    },
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = c.Accent,
                )
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            WhatIfSimulatorDrawer(
                stat = stat,
                attendNext = attendNext,
                missNext = missNext,
                onUpdateSim = onUpdateSim,
            )
        }
    }
}

@Composable
private fun WhatIfSimulatorDrawer(
    stat: SubjectAttendanceStats,
    attendNext: Int,
    missNext: Int,
    onUpdateSim: (attendNext: Int, missNext: Int) -> Unit,
) {
    val c = SlotOneColors
    val haptic = LocalHapticFeedback.current
    val sim = remember(stat, attendNext, missNext) {
        TimetableEngine.simulateAttendanceWhatIf(stat, attendNext, missNext)
    }
    val hasChanges = attendNext > 0 || missNext > 0

    val isCurrentlyAboveTarget = (sim.simulatedPercentage ?: 0.0) >= stat.target.toDouble()
    var lastThresholdState by remember(stat.subjectId) { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(isCurrentlyAboveTarget, hasChanges) {
        if (hasChanges && lastThresholdState != null && lastThresholdState != isCurrentlyAboveTarget) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        lastThresholdState = isCurrentlyAboveTarget
    }

    val simColor = healthColor(sim.health)
    val verdict = when {
        !hasChanges -> "Adjust attend or miss counts to project future standing."
        sim.health == AttendanceHealth.SAFE ->
            if (sim.canMiss > 0) "Safe · can miss ${formatCount(sim.canMiss, "more class", "more classes")}"
            else "Safe · attend the next class"
        sim.health == AttendanceHealth.BORDERLINE ->
            if (sim.canMiss > 0) "Close · can miss ${formatCount(sim.canMiss, "more class", "more classes")}"
            else "Close · attend the next class"
        sim.health == AttendanceHealth.SHORTAGE -> when {
            stat.target >= 100 -> "Below 100% · cannot reach 100% again"
            sim.mustAttend == 1 -> "Below ${stat.target}% · attend the next class"
            else -> "Below ${stat.target}% · need ${formatCount(sim.mustAttend, "class", "classes")} in a row"
        }
        else -> "Add simulated classes to see projection."
    }

    val ruleColor = c.Accent
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 16.dp)
            .drawBehind {
                drawLine(
                    color = ruleColor,
                    start = Offset(1.dp.toPx(), 2.dp.toPx()),
                    end = Offset(1.dp.toPx(), size.height - 2.dp.toPx()),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
            .padding(start = 14.dp, top = 4.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "What-if projection",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = c.InkSecondary,
            )
            if (hasChanges) {
                Text(
                    text = "Reset",
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.5.sp),
                    color = c.Accent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(role = Role.Button) { onUpdateSim(0, 0) }
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                )
            }
        }

        SimulatorStepperRow(
            label = "Attend next",
            accent = c.Safe,
            value = attendNext,
            onDecrement = { onUpdateSim((attendNext - 1).coerceAtLeast(0), missNext) },
            onIncrement = { onUpdateSim((attendNext + 1).coerceAtMost(50), missNext) },
        )

        SimulatorStepperRow(
            label = "Miss next",
            accent = c.Danger,
            value = missNext,
            onDecrement = { onUpdateSim(attendNext, (missNext - 1).coerceAtLeast(0)) },
            onIncrement = { onUpdateSim(attendNext, (missNext + 1).coerceAtMost(50)) },
        )

        HorizontalDivider(thickness = 0.75.dp, color = c.Hairline)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = formatPercent(sim.simulatedPercentage),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontSize = 24.sp,
                        lineHeight = 27.sp,
                        letterSpacing = (-0.8).sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = if (sim.simulatedConducted == 0) c.InkMuted else simColor,
                )
                if (hasChanges && stat.percentage != null) {
                    val deltaText = when {
                        sim.deltaPercentage > 0.0 -> "+${sim.deltaPercentage}%"
                        sim.deltaPercentage < 0.0 -> "${sim.deltaPercentage}%"
                        else -> "0.0%"
                    }
                    val deltaColor = when {
                        sim.deltaPercentage > 0.0 -> c.Safe
                        sim.deltaPercentage < 0.0 -> c.Danger
                        else -> c.InkMuted
                    }
                    Text(
                        text = deltaText,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 13.sp,
                            fontFeatureSettings = "tnum",
                        ),
                        color = deltaColor,
                        modifier = Modifier.padding(bottom = 2.dp),
                    )
                }
            }
            Text(
                text = "${sim.simulatedPresent} / ${sim.simulatedConducted} projected",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 12.sp,
                    fontFeatureSettings = "tnum",
                ),
                color = c.InkMuted,
                modifier = Modifier.padding(bottom = 2.dp),
            )
        }

        LedgerTargetTrack(
            fillFraction = ((sim.simulatedPercentage ?: 0.0) / 100.0).toFloat(),
            targetPercent = stat.target,
            activeColor = if (sim.simulatedConducted == 0) c.HairlineStrong else simColor,
            ghostFraction = if (hasChanges) stat.percentage?.let { (it / 100.0).toFloat() } else null,
        )

        Text(
            text = verdict,
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 13.sp,
                fontWeight = if (hasChanges) FontWeight.Medium else FontWeight.Normal,
                fontFeatureSettings = "tnum",
            ),
            color = if (hasChanges) simColor else c.InkSecondary,
        )
    }
}

@Composable
private fun SimulatorStepperRow(
    label: String,
    accent: Color,
    value: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
) {
    val c = SlotOneColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = c.InkPrimary,
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val canDec = value > 0
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .border(
                        width = 1.dp,
                        color = if (canDec) c.HairlineStrong else c.Hairline,
                        shape = CircleShape,
                    )
                    .bounceClick(enabled = canDec, haptic = true, onClick = onDecrement),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Remove,
                    contentDescription = "Decrease $label",
                    tint = if (canDec) c.InkPrimary else c.InkSubtle,
                    modifier = Modifier.size(16.dp),
                )
            }

            Box(
                modifier = Modifier.width(28.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = value.toString(),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = if (value > 0) accent else c.InkPrimary,
                    maxLines = 1,
                )
            }

            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .border(1.dp, c.Accent, CircleShape)
                    .bounceClick(haptic = true, onClick = onIncrement),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Increase $label",
                    tint = c.Accent,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun AttendanceLogSection(
    subjects: List<Subject>,
    subjectMap: Map<String, Subject>,
    attendanceEmpty: Boolean,
    filteredRecords: List<AttendanceRecord>,
    effectiveSubjectId: String,
    statusFilter: LogFilter,
    expanded: Boolean,
    visibleLimit: Int,
    onToggleExpanded: () -> Unit,
    onSelectSubject: (String) -> Unit,
    onSelectStatus: (LogFilter) -> Unit,
    onShowMore: () -> Unit,
    onClearAttendance: (String) -> Unit,
) {
    val c = SlotOneColors
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    role = Role.Button,
                    onClickLabel = if (expanded) "Collapse class history" else "Expand class history",
                    onClick = onToggleExpanded,
                )
                .heightIn(min = 54.dp)
                .padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Class history",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = c.InkPrimary,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "${filteredRecords.size}",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = "tnum",
                    ),
                    color = c.InkMuted,
                )
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse log" else "Expand log",
                    tint = c.InkMuted,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
            ) {
                if (subjects.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        LedgerTextFilter(
                            label = "All courses",
                            selected = effectiveSubjectId == "all",
                            onClick = { onSelectSubject("all") },
                        )
                        subjects.forEach { s ->
                            LedgerTextFilter(
                                label = s.name,
                                selected = effectiveSubjectId == s.id,
                                dotColor = s.color.palette().accent,
                                onClick = { onSelectSubject(s.id) },
                            )
                        }
                    }
                    HorizontalDivider(thickness = 0.75.dp, color = c.Hairline)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    LogFilter.entries.forEach { tab ->
                        LedgerTextFilter(
                            label = tab.label,
                            selected = statusFilter == tab,
                            onClick = { onSelectStatus(tab) },
                        )
                    }
                }
                HorizontalDivider(thickness = 0.75.dp, color = c.Hairline)

                if (filteredRecords.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 22.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "No sessions recorded",
                            style = MaterialTheme.typography.titleSmall,
                            color = c.InkPrimary,
                        )
                        Text(
                            text = if (attendanceEmpty) {
                                "Mark Present, Absent, or Not Taken on Today to populate your ledger."
                            } else {
                                "No attendance entries match the selected filters."
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                            color = c.InkMuted,
                        )
                    }
                } else {
                    val displayed = filteredRecords.take(visibleLimit)
                    displayed.forEachIndexed { idx, entry ->
                        val sub = subjectMap[entry.subjectId] ?: return@forEachIndexed
                        val subPal = sub.color.palette()
                        val (statusText, statusColor) = when (entry.status) {
                            AttendanceStatus.PRESENT -> "Present" to c.Safe
                            AttendanceStatus.ABSENT -> "Absent" to c.Danger
                            AttendanceStatus.NOT_TAKEN -> "Not taken" to c.InkSecondary
                            AttendanceStatus.CANCELED -> "Canceled" to c.InkMuted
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
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(subPal.accent),
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(1.dp),
                            ) {
                                Text(
                                    text = sub.name,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = c.InkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${TimetableEngine.formatShortDate(entry.date)} · ${entry.periodId.startTime}",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 12.sp,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = c.InkMuted,
                                )
                            }
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = statusColor,
                            )
                            IconButton(
                                onClick = { onClearAttendance(entry.id) },
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete entry",
                                    tint = c.InkMuted,
                                    modifier = Modifier.size(17.dp),
                                )
                            }
                        }

                        if (idx < displayed.lastIndex) {
                            HorizontalDivider(thickness = 0.65.dp, color = c.Hairline)
                        }
                    }

                    if (filteredRecords.size > displayed.size) {
                        HorizontalDivider(thickness = 0.65.dp, color = c.Hairline)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Showing ${displayed.size} of ${filteredRecords.size}",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 12.sp,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = c.InkMuted,
                            )
                            Text(
                                text = "Show more",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                color = c.Accent,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(role = Role.Button, onClick = onShowMore)
                                    .padding(horizontal = 6.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LedgerTextFilter(
    label: String,
    selected: Boolean,
    dotColor: Color? = null,
    onClick: () -> Unit,
) {
    val c = SlotOneColors
    val underlineColor = c.Accent
    Row(
        modifier = Modifier
            .semantics { this.selected = selected }
            .clickable(role = Role.Tab, onClick = onClick)
            .drawBehind {
                if (selected) {
                    val stroke = 2.dp.toPx()
                    drawLine(
                        color = underlineColor,
                        start = Offset(0f, size.height - stroke / 2f),
                        end = Offset(size.width, size.height - stroke / 2f),
                        strokeWidth = stroke,
                    )
                }
            }
            .heightIn(min = 40.dp)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (dotColor != null) {
            Box(
                modifier = Modifier
                    .size(5.5.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = if (selected) c.InkPrimary else c.InkMuted,
            maxLines = 1,
        )
    }
}

@Composable
private fun healthColor(health: AttendanceHealth): Color = when (health) {
    AttendanceHealth.SHORTAGE -> SlotOneColors.Danger
    AttendanceHealth.BORDERLINE -> SlotOneColors.Warning
    AttendanceHealth.SAFE -> SlotOneColors.Safe
    AttendanceHealth.NO_DATA -> SlotOneColors.HairlineStrong
}

private fun formatPercent(value: Double?): String = value?.let {
    if (it % 1.0 == 0.0) "${it.toInt()}%" else "$it%"
} ?: "—"

private fun formatCount(count: Int, singular: String, plural: String): String =
    "$count ${if (count == 1) singular else plural}"
