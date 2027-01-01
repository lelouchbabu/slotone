package com.nitc.slotone.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nitc.slotone.model.AttendanceRecord
import com.nitc.slotone.model.AttendanceStatus
import com.nitc.slotone.ui.theme.SlotOneColors

@Composable
internal fun TaskProgress(
    done: Int,
    total: Int,
    showingDone: Boolean = false,
    onToggleDone: () -> Unit,
) {
    val c = SlotOneColors
    val remaining = (total - done).coerceAtLeast(0)
    val progress = (done.toFloat() / total.coerceAtLeast(1)).coerceIn(0f, 1f)
    val hasProgress = done > 0 && total > 0
    val trackColor = if (remaining == 0 && total > 0) c.Safe else c.Accent

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Tasks",
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineMedium,
                color = c.InkPrimary,
            )
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(
                        role = Role.Button,
                        onClickLabel = if (showingDone) "Show all tasks" else "Show completed tasks",
                        onClick = onToggleDone,
                    )
                    .heightIn(min = 40.dp)
                    .padding(start = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "$done of $total done",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = "tnum",
                    ),
                    color = if (showingDone) c.Accent else c.InkSecondary,
                    maxLines = 1,
                )
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = if (showingDone) c.Accent else c.InkMuted,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        if (hasProgress) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .semantics {
                        progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f)
                        contentDescription = "$done of $total tasks completed"
                    },
            ) {
                val radius = CornerRadius(size.height / 2f, size.height / 2f)
                drawRoundRect(
                    color = c.SurfaceMuted,
                    size = size,
                    cornerRadius = radius,
                )
                val fillWidth = (size.width * progress).coerceIn(0f, size.width)
                if (fillWidth > 0.5f) {
                    drawRoundRect(
                        color = trackColor,
                        size = Size(fillWidth, size.height),
                        cornerRadius = radius,
                    )
                }
            }
        }
    }
}

@Composable
internal fun RecentMarks(records: List<AttendanceRecord>) {
    val c = SlotOneColors
    val streak = remember(records) {
        var count = 0
        for (i in records.lastIndex downTo 0) {
            if (records[i].status == AttendanceStatus.PRESENT) count++ else break
        }
        count
    }
    val presentCount = remember(records) { records.count { it.status == AttendanceStatus.PRESENT } }
    val absentCount = records.size - presentCount

    Row(
        modifier = Modifier.semantics(mergeDescendants = true) {
            contentDescription = "Recent marks: $presentCount present, $absentCount absent"
        },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            records.forEach { record ->
                val present = record.status == AttendanceStatus.PRESENT
                Canvas(Modifier.size(6.dp)) {
                    val radius = size.minDimension / 2f
                    if (present) {
                        drawCircle(color = c.Safe, radius = radius)
                    } else {
                        drawCircle(
                            color = c.Danger,
                            radius = radius - 0.75.dp.toPx(),
                            style = Stroke(width = 1.4.dp.toPx()),
                        )
                    }
                }
            }
        }
        if (streak >= 3) {
            Text(
                text = "${streak}×",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = "tnum",
                ),
                color = c.InkMuted,
            )
        }
    }
}
