package com.nitc.slotone.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nitc.slotone.data.NitcSlots
import com.nitc.slotone.model.AttendanceStatus
import com.nitc.slotone.model.DayScheduleBundle
import com.nitc.slotone.model.PeriodId
import com.nitc.slotone.model.ResolvedClassSession
import com.nitc.slotone.model.SessionState
import com.nitc.slotone.model.WeeklyLoadInsights
import com.nitc.slotone.ui.components.SurfaceCard
import com.nitc.slotone.ui.theme.SlotOneColors
import com.nitc.slotone.ui.theme.palette

// The same class may occupy several periods. Canceled slots are available again.
internal fun periodOccupancy(sessions: List<ResolvedClassSession>): Map<PeriodId, ResolvedClassSession> =
    buildMap {
        for (session in sessions) {
            if (session.state == SessionState.CANCELED) continue
            for (period in NitcSlots.getCoveredPeriods(session.periodId, session.spanPeriods)) {
                putIfAbsent(period, session)
            }
        }
    }

/**
 * Open Architectural Swiss Rail Timeline:
 * Sits directly on the canvas (no redundant card box). Occupied slots rise as sharp color beams
 * stamped with course initials; free slots show clean calibrated rail notches.
 */
@Composable
internal fun DayTimeline(
    sessions: List<ResolvedClassSession>,
    nowMinutes: Int?,
    onOpenClass: (ResolvedClassSession) -> Unit,
    onFreePeriod: (PeriodId) -> Unit,
) {
    val occupied = remember(sessions) { periodOccupancy(sessions) }
    val c = SlotOneColors
    Row(
        Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        for (period in NitcSlots.ALL_PERIODS) {
            if (period == PeriodId.P7) {
                // Lunch break rail separator (minimal architectural colon)
                Column(
                    Modifier.width(16.dp).height(46.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(Modifier.size(3.dp).clip(CircleShape).background(c.HairlineStrong))
                    Box(Modifier.padding(top = 4.dp).size(3.dp).clip(CircleShape).background(c.HairlineStrong))
                }
            }
            val session = occupied[period]
            val pal = session?.subject?.color?.palette()
            val live = nowMinutes != null && nowMinutes in period.startMinutes until period.endMinutes
            val hour = period.startTime.take(2)
            val label = session?.subject?.name ?: "Free"
            val shortCode = session?.let { NitcSlots.getShortSubjectLabel(it.subject.name).take(2) }
            val statusColor = when (session?.attendance?.status) {
                AttendanceStatus.PRESENT -> c.Safe
                AttendanceStatus.ABSENT -> c.Danger
                else -> null
            }

            Column(
                Modifier.weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClickLabel = if (session == null) "Add extra class" else "Open class") {
                        if (session == null) onFreePeriod(period) else onOpenClass(session)
                    }
                    .semantics { contentDescription = "${period.startTime}, $label" }
                    .padding(horizontal = 1.5.dp, vertical = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                // Architectural Beam or Free Calibration Tick
                Box(
                    modifier = Modifier.fillMaxWidth().height(26.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (pal != null && shortCode != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(22.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(pal.fill)
                                .border(1.dp, if (live) c.Accent else pal.border, RoundedCornerShape(5.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = shortCode,
                                modifier = Modifier.clearAndSetSemantics { },
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = pal.onFill,
                                maxLines = 1,
                            )
                            if (statusColor != null) {
                                Box(
                                    Modifier.align(Alignment.TopEnd)
                                        .padding(2.dp)
                                        .size(4.5.dp)
                                        .clip(CircleShape)
                                        .background(statusColor),
                                )
                            }
                        }
                    } else {
                        Canvas(Modifier.fillMaxWidth().height(22.dp)) {
                            val y = size.height - 4.dp.toPx()
                            drawLine(
                                color = c.HairlineStrong.copy(alpha = 0.7f),
                                start = Offset(2.dp.toPx(), y),
                                end = Offset(size.width - 2.dp.toPx(), y),
                                strokeWidth = 1.5.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                            // Center ruler tick
                            drawLine(
                                color = c.HairlineStrong,
                                start = Offset(center.x, y - 4.dp.toPx()),
                                end = Offset(center.x, y),
                                strokeWidth = 1.2.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                        }
                    }

                    // Signal Vermilion live playhead needle with top diamond
                    if (live) {
                        Canvas(Modifier.fillMaxWidth().height(26.dp)) {
                            val fraction = ((nowMinutes - period.startMinutes).toFloat() /
                                (period.endMinutes - period.startMinutes)).coerceIn(0f, 1f)
                            val x = 2.dp.toPx() + (size.width - 4.dp.toPx()) * fraction
                            drawLine(
                                color = c.Accent,
                                start = Offset(x, 3.dp.toPx()),
                                end = Offset(x, size.height),
                                strokeWidth = 1.8.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                            val d = 3.dp.toPx()
                            drawPath(
                                Path().apply {
                                    moveTo(x, 0f)
                                    lineTo(x + d, d)
                                    lineTo(x, d * 2f)
                                    lineTo(x - d, d)
                                    close()
                                },
                                color = c.Accent,
                            )
                        }
                    }
                }

                Text(
                    text = hour,
                    modifier = Modifier.clearAndSetSemantics { },
                    fontSize = 10.5.sp,
                    fontFamily = FontFamily.Monospace,
                    lineHeight = 13.sp,
                    color = when {
                        live -> c.Accent
                        pal != null -> c.InkPrimary
                        else -> c.InkSubtle
                    },
                    fontWeight = if (live || pal != null) FontWeight.Bold else FontWeight.Normal,
                )
            }
        }
    }
}

/**
 * Braun Equalizer Load Meter: oversized typographic hours readout paired with crisp
 * acoustic-style segmented columns per day (no SaaS micro-eyebrows or pill badge clutter).
 */
@Composable
internal fun WeeklyLoadChart(
    insights: WeeklyLoadInsights,
    days: List<DayScheduleBundle>,
    onOpenDay: (String) -> Unit,
) {
    val c = SlotOneColors
    val loads = remember(days) {
        days.map { day -> day.sessions.filter { it.state != SessionState.CANCELED } }
    }
    val minutes = insights.totalClassMinutes
    val duration = listOfNotNull(
        "${minutes / 60}h".takeIf { minutes >= 60 || minutes == 0 },
        "${minutes % 60}m".takeIf { minutes % 60 != 0 },
    ).joinToString(" ")
    val detail = listOfNotNull(
        when (val labs = insights.labSessionCount) {
            0 -> null
            1 -> "1 lab"
            else -> "$labs labs"
        },
        "${insights.tasksDueThisWeek} due".takeIf { insights.tasksDueThisWeek > 0 },
        insights.busiestDayLabel?.let { "Peak $it" },
    ).joinToString(" · ")

    SurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = duration,
                        color = c.InkPrimary,
                        fontSize = 30.sp,
                        lineHeight = 32.sp,
                        letterSpacing = (-1.2).sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "in class",
                        color = c.InkMuted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
                if (detail.isNotEmpty()) {
                    Text(
                        text = detail,
                        color = c.InkMuted,
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Monospace,
                        lineHeight = 16.sp,
                    )
                }
            }
            Row(Modifier.weight(if (days.size > 5) 1.55f else 1.25f)) {
                val peak = insights.busiestDayCount.coerceAtLeast(1)
                days.forEachIndexed { index, day ->
                    val sessions = loads[index]
                    val colors = sessions.map { it.subject.color.palette().accent }
                    val isPeak = insights.busiestDayCount > 0 && sessions.size == insights.busiestDayCount
                    Column(
                        Modifier.weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClickLabel = "Open day") { onOpenDay(day.date) }
                            .semantics { contentDescription = "${day.date}, ${sessions.size} classes" }
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Canvas(Modifier.width(18.dp).height(44.dp)) {
                            // Subtle architectural baseline
                            drawLine(
                                color = if (isPeak) c.InkPrimary else c.HairlineStrong,
                                start = Offset(1.dp.toPx(), size.height - 1.dp.toPx()),
                                end = Offset(size.width - 1.dp.toPx(), size.height - 1.dp.toPx()),
                                strokeWidth = (if (isPeak) 2.dp else 1.dp).toPx(),
                                cap = StrokeCap.Round,
                            )
                            if (colors.isNotEmpty()) {
                                val usableH = size.height - 5.dp.toPx()
                                val step = usableH / peak
                                val blockH = minOf(7.dp.toPx(), step * 0.72f)
                                colors.forEachIndexed { i, color ->
                                    val top = size.height - 5.dp.toPx() - step * i - blockH
                                    drawRoundRect(
                                        color = color,
                                        topLeft = Offset(1.dp.toPx(), top),
                                        size = Size(size.width - 2.dp.toPx(), blockH),
                                        cornerRadius = CornerRadius(2.dp.toPx()),
                                    )
                                }
                            }
                        }
                        Text(
                            text = day.day.shortLabel.take(2),
                            modifier = Modifier.clearAndSetSemantics { },
                            color = if (isPeak) c.InkPrimary else c.InkSubtle,
                            fontSize = 10.5.sp,
                            fontFamily = FontFamily.Monospace,
                            lineHeight = 13.sp,
                            fontWeight = if (isPeak) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
