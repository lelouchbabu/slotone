package com.nitc.slotone.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nitc.slotone.data.NitcSlots
import com.nitc.slotone.model.DayScheduleBundle
import com.nitc.slotone.model.PeriodId
import com.nitc.slotone.model.ResolvedClassSession
import com.nitc.slotone.model.SessionState
import com.nitc.slotone.model.WeeklyLoadInsights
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

@Composable
internal fun DayTimeline(
    sessions: List<ResolvedClassSession>,
    nowMinutes: Int?,
    onOpenClass: (ResolvedClassSession) -> Unit,
    onFreePeriod: (PeriodId) -> Unit,
) {
    val occupied = remember(sessions) { periodOccupancy(sessions) }
    val c = SlotOneColors
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        for (period in NitcSlots.ALL_PERIODS) {
            if (period == PeriodId.P7) {
                Icon(Icons.Rounded.Restaurant, "Lunch break", Modifier.width(24.dp).size(15.dp), tint = c.InkMuted)
            }
            val session = occupied[period]
            val pal = session?.subject?.color?.palette()
            val live = nowMinutes != null && nowMinutes in period.startMinutes until period.endMinutes
            val hour = period.startTime.take(2)
            val label = session?.subject?.name ?: "Free"
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                    .clickable(onClickLabel = if (session == null) "Add extra class" else "Open class") {
                        if (session == null) onFreePeriod(period) else onOpenClass(session)
                    }
                    .semantics { contentDescription = "${period.startTime}, $label" }
                    .height(48.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically),
            ) {
                Text(hour, Modifier.clearAndSetSemantics { }, fontSize = 12.sp, lineHeight = 16.sp,
                    color = if (live) c.Accent else if (pal != null) c.InkPrimary else c.InkMuted,
                    fontWeight = if (pal != null) FontWeight.Bold else FontWeight.Medium)
                val color = pal?.accent ?: c.HairlineStrong
                Canvas(Modifier.fillMaxWidth().height(9.dp)) {
                    val inset = 2.dp.toPx()
                    val width = (if (pal == null) 2.dp else 6.dp).toPx()
                    val start = Offset(inset + width / 2, center.y)
                    val end = Offset(size.width - start.x, center.y)
                    drawLine(color, start, end, width, StrokeCap.Round)
                    if (live) {
                        val fraction = (nowMinutes - period.startMinutes).toFloat() / (period.endMinutes - period.startMinutes)
                        val marker = Offset(start.x + (end.x - start.x) * fraction, center.y)
                        drawCircle(c.Canvas, 6.dp.toPx(), marker)
                        drawCircle(c.InkPrimary, 4.dp.toPx(), marker)
                    }
                }
            }
        }
    }
}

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
    ).joinToString("  ·  ")
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 4.dp)) {
            Text("$duration in class", color = c.InkPrimary, fontSize = 16.sp,
                fontWeight = FontWeight.Bold, lineHeight = 20.sp)
            if (detail.isNotEmpty()) {
                Text(detail, color = c.InkMuted, fontSize = 13.sp, lineHeight = 18.sp)
            }
            insights.busiestDayLabel?.let {
                Text("Busiest $it (${insights.busiestDayCount})", color = c.InkMuted, fontSize = 12.sp, lineHeight = 17.sp)
            }
        }
        Row(Modifier.weight(if (days.size > 5) 1.65f else 1.25f)) {
            days.forEachIndexed { index, day ->
                val sessions = loads[index]
                val colors = sessions.map { it.subject.color.palette().accent }
                val peak = insights.busiestDayCount
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                        .clickable(onClickLabel = "Open day") { onOpenDay(day.date) }
                        .semantics { contentDescription = "${day.date}, ${sessions.size} classes" }
                        .padding(vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Canvas(Modifier.width(17.dp).height(40.dp)) {
                        if (colors.isEmpty()) {
                            drawLine(c.HairlineStrong, Offset(0f, size.height - 1.dp.toPx()),
                                Offset(size.width, size.height - 1.dp.toPx()), 2.dp.toPx(), StrokeCap.Round)
                        } else {
                            val step = size.height / peak
                            val stroke = minOf(7.dp.toPx(), step * .76f)
                            colors.forEachIndexed { i, color ->
                                val y = size.height - step * i - stroke / 2
                                drawLine(color, Offset(stroke / 2, y), Offset(size.width - stroke / 2, y),
                                    stroke, StrokeCap.Round)
                            }
                        }
                    }
                    Text(day.day.shortLabel, Modifier.clearAndSetSemantics { },
                        color = if (peak > 0 && sessions.size == peak) c.InkPrimary else c.InkMuted,
                        fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                }
            }
        }
    }
}
