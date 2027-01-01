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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nitc.slotone.data.NitcAcademicCalendar
import com.nitc.slotone.ui.theme.SlotOneColors

@Composable
internal fun FreeDay(onAdd: () -> Unit) {
    val c = SlotOneColors
    Column(
        modifier = Modifier.fillMaxWidth(),
    ) {
        HorizontalDivider(thickness = 0.75.dp, color = c.Hairline)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 28.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "No classes scheduled",
                style = MaterialTheme.typography.headlineMedium,
                color = c.InkPrimary,
            )
            Text(
                text = "An open day on your schedule.",
                style = MaterialTheme.typography.bodyMedium,
                color = c.InkMuted,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(
                        role = Role.Button,
                        onClickLabel = "Add extra class",
                        onClick = onAdd,
                    )
                    .heightIn(min = 44.dp)
                    .padding(end = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    tint = c.Accent,
                    modifier = Modifier.size(17.dp),
                )
                Text(
                    text = "Add extra class",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = c.Accent,
                )
            }
        }
        HorizontalDivider(thickness = 0.75.dp, color = c.Hairline)
    }
}

@Composable
internal fun SemesterFlight(day: Int) {
    val total = NitcAcademicCalendar.TOTAL_INSTRUCTIONAL_DAYS
    val clampedDay = day.coerceIn(0, total)
    val progress = (clampedDay.toFloat() / total.coerceAtLeast(1)).coerceIn(0f, 1f)
    val pct = (progress * 100f).toInt()
    val remaining = (total - clampedDay).coerceAtLeast(0)
    val remainingLabel = when (remaining) {
        0 -> "Term complete"
        1 -> "1 day left"
        else -> "$remaining days left"
    }
    val c = SlotOneColors

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp)
            .semantics(mergeDescendants = true) {
                progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f)
                contentDescription = "Instructional day $clampedDay of $total, $pct percent complete, $remainingLabel"
            },
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "Instructional days",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    color = c.InkMuted,
                )
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Day $clampedDay",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFeatureSettings = "tnum",
                        ),
                        color = c.InkPrimary,
                    )
                    Text(
                        text = "of $total",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 15.sp,
                            fontFeatureSettings = "tnum",
                        ),
                        color = c.InkMuted,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.padding(bottom = 3.dp),
            ) {
                Text(
                    text = "$pct%",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = c.Accent,
                )
                Text(
                    text = remainingLabel,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.sp,
                        fontFeatureSettings = "tnum",
                    ),
                    color = c.InkMuted,
                )
            }
        }

        // Precision calibrated scale for instructional days 1–65 (5-day subdivisions)
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(20.dp),
        ) {
            val barY = 6.dp.toPx()
            val inset = 2.dp.toPx()
            val span = (size.width - inset * 2f).coerceAtLeast(0f)
            fun xAt(fraction: Float) = inset + span * fraction.coerceIn(0f, 1f)

            drawLine(
                color = c.SurfaceMuted,
                start = Offset(inset, barY),
                end = Offset(inset + span, barY),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round,
            )
            if (progress > 0f) {
                drawLine(
                    color = c.Accent,
                    start = Offset(inset, barY),
                    end = Offset(xAt(progress), barY),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            val subdivisions = total / 5
            for (step in 0..subdivisions) {
                val frac = (step * 5f / total).coerceIn(0f, 1f)
                val x = xAt(frac)
                val isMajor = step == 0 || step == subdivisions || step == subdivisions / 2
                val tickTop = barY + 5.dp.toPx()
                val tickBottom = tickTop + (if (isMajor) 5.5.dp else 3.dp).toPx()
                drawLine(
                    color = if (isMajor) c.HairlineStrong else c.HairlineStrong.copy(alpha = 0.55f),
                    start = Offset(x, tickTop),
                    end = Offset(x, tickBottom),
                    strokeWidth = (if (isMajor) 1.25.dp else 1.dp).toPx(),
                    cap = StrokeCap.Round,
                )
            }

            val currentX = xAt(progress)
            drawLine(
                color = c.InkPrimary,
                start = Offset(currentX, 1.dp.toPx()),
                end = Offset(currentX, barY + 4.dp.toPx()),
                strokeWidth = 1.75.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Day 1",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 11.sp,
                    fontFeatureSettings = "tnum",
                ),
                color = c.InkMuted,
            )
            Text(
                text = "Day $total",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 11.sp,
                    fontFeatureSettings = "tnum",
                ),
                color = c.InkMuted,
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
        HorizontalDivider(thickness = 0.75.dp, color = c.Hairline)
    }
}
