package com.nitc.slotone.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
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
internal fun WeeklyLoadChart(
    insights: WeeklyLoadInsights,
    days: List<DayScheduleBundle>,
    onOpenDay: (String) -> Unit,
) {
    val c = SlotOneColors
    val counts = remember(days) {
        days.map { day -> day.sessions.count { it.state != SessionState.CANCELED } }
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
        insights.busiestDayLabel?.let { "Peak\u00a0$it" },
    ).joinToString(" · ")

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(bottom = 2.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = duration,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontSize = 26.sp,
                        lineHeight = 29.sp,
                        letterSpacing = (-0.9).sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = c.InkPrimary,
                    maxLines = 1,
                )
                Text(
                    text = listOfNotNull("in class", detail.takeIf { it.isNotEmpty() }).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontFeatureSettings = "tnum",
                    ),
                    color = c.InkMuted,
                    maxLines = 2,
                )
            }

            Row(
                modifier = Modifier.weight(if (days.size > 5) 1.45f else 1.15f),
                verticalAlignment = Alignment.Bottom,
            ) {
                val peak = insights.busiestDayCount.coerceAtLeast(1)
                days.forEachIndexed { index, day ->
                    val count = counts[index]
                    val isPeak = insights.busiestDayCount > 0 && count == insights.busiestDayCount
                    val fraction = (count.toFloat() / peak).coerceIn(0f, 1f)
                    val classLabel = if (count == 1) "1 class" else "$count classes"

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(
                                role = Role.Button,
                                onClickLabel = "Open ${day.day.fullLabel}",
                                onClick = { onOpenDay(day.date) },
                            )
                            .semantics { contentDescription = "${day.day.fullLabel}, $classLabel" }
                            .heightIn(min = 56.dp)
                            .padding(vertical = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom,
                    ) {
                        Text(
                            text = if (count > 0) count.toString() else "",
                            modifier = Modifier.clearAndSetSemantics { },
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 10.sp,
                                lineHeight = 12.sp,
                                fontWeight = if (isPeak) FontWeight.SemiBold else FontWeight.Normal,
                                fontFeatureSettings = "tnum",
                            ),
                            color = if (isPeak) c.Accent else c.InkMuted,
                            maxLines = 1,
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Canvas(
                            modifier = Modifier
                                .width(14.dp)
                                .height(30.dp),
                        ) {
                            val baselineY = size.height - 1.dp.toPx()
                            drawLine(
                                color = if (isPeak) c.InkPrimary else c.HairlineStrong,
                                start = Offset(1.dp.toPx(), baselineY),
                                end = Offset(size.width - 1.dp.toPx(), baselineY),
                                strokeWidth = 1.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                            if (count > 0) {
                                val maxBarH = size.height - 4.dp.toPx()
                                val barH = (maxBarH * fraction).coerceAtLeast(3.dp.toPx())
                                val barW = 6.dp.toPx()
                                drawRoundRect(
                                    color = if (isPeak) c.Accent else c.InkPrimary.copy(alpha = 0.28f),
                                    topLeft = Offset((size.width - barW) / 2f, baselineY - 2.dp.toPx() - barH),
                                    size = Size(barW, barH),
                                    cornerRadius = CornerRadius(1.5.dp.toPx()),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = day.day.shortLabel.take(2),
                            modifier = Modifier.clearAndSetSemantics { },
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 10.5.sp,
                                lineHeight = 13.sp,
                                fontWeight = if (isPeak) FontWeight.SemiBold else FontWeight.Normal,
                            ),
                            color = if (isPeak) c.InkPrimary else c.InkMuted,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
        HorizontalDivider(thickness = 0.75.dp, color = c.Hairline)
    }
}
