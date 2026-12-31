package com.nitc.slotone.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nitc.slotone.data.NitcSlots
import com.nitc.slotone.model.AttendanceRecord
import com.nitc.slotone.model.AttendanceStatus
import com.nitc.slotone.model.Subject
import com.nitc.slotone.ui.theme.SlotOneColors
import com.nitc.slotone.ui.theme.palette
import com.nitc.slotone.ui.theme.subjectPaletteFor
import com.nitc.slotone.model.SubjectColorId

@Composable
internal fun CourseNotebook(subject: Subject) {
    val pal = subject.color.palette()
    val page = SlotOneColors.Surface
    val initials = remember(subject.name) { NitcSlots.getShortSubjectLabel(subject.name).take(3) }
    Box(Modifier.size(44.dp, 48.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            scale(size.width / 44f, pivot = Offset.Zero) {
                drawRoundRect(pal.accent, Offset(2f, 3f), Size(40f, 45f), CornerRadius(6f))
                drawRoundRect(page, Offset(4f, 5f), Size(37f, 41f), CornerRadius(5f))
                drawRoundRect(pal.fill, Offset(2f, 0f), Size(40f, 43f), CornerRadius(6f))
                drawLine(pal.border, Offset(10f, 0f), Offset(10f, 43f), 1f)
                repeat(4) { i ->
                    val y = 8f + i * 9
                    drawLine(pal.accent, Offset(0f, y), Offset(6f, y), 2.5f, StrokeCap.Round)
                }
                drawLine(pal.accent, Offset(18f, 32f), Offset(32f, 32f), 2f, StrokeCap.Round)
            }
        }
        Text(initials, Modifier.padding(start = 7.dp, bottom = 7.dp), fontSize = 12.sp,
            fontWeight = FontWeight.Bold, color = pal.onFill, maxLines = 1)
    }
}

@Composable
internal fun SharingArtwork() {
    val c = SlotOneColors
    val violet = subjectPaletteFor(SubjectColorId.INDIGO, c.dark)
    val green = subjectPaletteFor(SubjectColorId.EMERALD, c.dark)
    Canvas(Modifier.size(212.dp, 135.dp)) {
        scale(size.width / 212f, pivot = Offset.Zero) {
            fun phone(x: Float, y: Float, tilt: Float, color: Color, fill: Color) {
                rotate(tilt, Offset(x + 29, y + 51)) {
                    drawRoundRect(color, Offset(x, y), Size(58f, 102f), CornerRadius(11f))
                    drawRoundRect(c.Surface, Offset(x + 3, y + 3), Size(52f, 96f), CornerRadius(9f))
                    drawLine(color, Offset(x + 23, y + 7), Offset(x + 35, y + 7), 3f, StrokeCap.Round)
                    drawCircle(fill, 13f, Offset(x + 29, y + 29))
                    drawCircle(color, 4f, Offset(x + 29, y + 26))
                    drawArc(color, 180f, 180f, true, Offset(x + 21, y + 31), Size(16f, 11f))
                    repeat(12) { i ->
                        drawRoundRect(if (i % 4 == 0 || i == 7) color else fill,
                            Offset(x + 10 + i % 3 * 13, y + 49 + i / 3 * 10), Size(11f, 8f), CornerRadius(2f))
                    }
                }
            }
            phone(18f, 20f, -12f, violet.accent, violet.fill)
            phone(136f, 12f, 12f, green.accent, green.fill)
            repeat(2) { i ->
                rotate(180f * i, Offset(106f, 64f)) {
                    drawLine(c.Accent, Offset(91f, 56f), Offset(120f, 56f), 3f, StrokeCap.Round)
                    for (side in listOf(-1, 1)) {
                        drawLine(c.Accent, Offset(114f, 56f + side * 6), Offset(120f, 56f), 3f, StrokeCap.Round)
                    }
                }
            }
            for (point in listOf(Offset(81f, 16f), Offset(133f, 116f))) {
                repeat(4) { rotate(45f * it, point) {
                    drawLine(c.Warning, point - Offset(0f, 6f), point + Offset(0f, 6f), 1.5f, StrokeCap.Round)
                } }
            }
        }
    }
}

@Composable
internal fun TaskProgress(done: Int, total: Int, overdue: Int, onToggleDone: () -> Unit) {
    val c = SlotOneColors
    val remaining = (total - done).coerceAtLeast(0)
    Column(
        Modifier.fillMaxWidth()
            .padding(horizontal = 18.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(c.Surface)
            .border(1.dp, c.Hairline, RoundedCornerShape(18.dp))
            .clickable(onClick = onToggleDone)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "$done",
                    fontSize = 30.sp,
                    lineHeight = 32.sp,
                    letterSpacing = (-1.2).sp,
                    fontWeight = FontWeight.Bold,
                    color = if (done > 0) c.Safe else c.InkPrimary,
                )
                Text(
                    text = "/ $total",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = c.InkMuted,
                    modifier = Modifier.padding(bottom = 3.dp),
                )
                Text(
                    text = "done",
                    fontSize = 14.sp,
                    color = c.InkMuted,
                    modifier = Modifier.padding(start = 4.dp, bottom = 3.dp),
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = when {
                        done == total && total > 0 -> "All clear"
                        overdue > 0 -> "$overdue overdue"
                        remaining == 1 -> "1 left"
                        else -> "$remaining left"
                    },
                    color = if (overdue > 0) c.Danger else c.InkMuted,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Icon(Icons.Rounded.ChevronRight, "Toggle completed tasks", Modifier.size(18.dp), tint = c.InkMuted)
            }
        }
        // Mechanical punch-track bar: one tactile square cell per task
        Canvas(Modifier.fillMaxWidth().height(10.dp)) {
            val cells = total.coerceIn(1, 20)
            val gap = 3.dp.toPx()
            val cellW = ((size.width - gap * (cells - 1)) / cells).coerceAtLeast(3.dp.toPx())
            val filledCells = if (total <= 20) done else ((done.toFloat() / total) * cells).toInt()
            val overdueCells = if (overdue > 0) (if (total <= 20) overdue else 1).coerceAtMost(cells - filledCells) else 0
            for (i in 0 until cells) {
                val x = i * (cellW + gap)
                val color = when {
                    i < filledCells -> c.Safe
                    i < filledCells + overdueCells -> c.Danger
                    else -> c.SurfaceMuted
                }
                drawRoundRect(
                    color = color,
                    topLeft = Offset(x, 0f),
                    size = Size(cellW, size.height),
                    cornerRadius = CornerRadius(2.5.dp.toPx()),
                )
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
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        // Hardware punch-card cells: solid square = Present, hollow X-framed = Absent
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            records.forEach { record ->
                val present = record.status == AttendanceStatus.PRESENT
                Canvas(Modifier.size(11.dp)) {
                    val r = CornerRadius(2.5.dp.toPx())
                    if (present) {
                        drawRoundRect(color = c.Safe, size = size, cornerRadius = r)
                    } else {
                        drawRoundRect(
                            color = c.Danger,
                            size = size,
                            cornerRadius = r,
                            style = Stroke(width = 1.4.dp.toPx()),
                        )
                        val pad = 3.dp.toPx()
                        drawLine(c.Danger, Offset(pad, pad), Offset(size.width - pad, size.height - pad), 1.3.dp.toPx(), StrokeCap.Round)
                        drawLine(c.Danger, Offset(size.width - pad, pad), Offset(pad, size.height - pad), 1.3.dp.toPx(), StrokeCap.Round)
                    }
                }
            }
        }
        if (streak >= 2) {
            Text(
                text = "${streak}×",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = c.Safe,
            )
        }
    }
}
