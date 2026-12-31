package com.nitc.slotone.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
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
    val progress = animateFloatAsState(done.toFloat() / total, tween(350), label = "Task completion")
    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp).clip(RoundedCornerShape(18.dp))
        .clickable(onClick = onToggleDone).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(54.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val segments = total.coerceIn(1, 28)
                val sweep = 360f / segments
                val gap = if (segments == 1) 0f else minOf(7f, sweep * .2f)
                val pad = 4.dp.toPx()
                val arc = Size(size.width - 2 * pad, size.height - 2 * pad)
                val stroke = Stroke(6.dp.toPx(), cap = if (segments == 1) StrokeCap.Round else StrokeCap.Butt)
                repeat(segments) { i ->
                    val start = -90f + sweep * i + gap / 2
                    drawArc(c.SurfaceHighlight, start, sweep - gap, false, Offset(pad, pad), arc, style = stroke)
                    val fill = (progress.value * segments - i).coerceIn(0f, 1f)
                    if (fill > 0) drawArc(c.Safe, start, (sweep - gap) * fill, false, Offset(pad, pad), arc, style = stroke)
                }
            }
            Icon(Icons.Rounded.Check, null, Modifier.size(25.dp), tint = if (done > 0) c.Safe else c.InkMuted)
        }
        Column(Modifier.weight(1f)) {
            Text("$done of $total complete", fontWeight = FontWeight.Bold, fontSize = 19.sp)
            Text(when {
                done == total -> "All tasks finished"
                overdue > 0 -> "$overdue overdue"
                total - done == 1 -> "1 task left"
                else -> "${total - done} tasks left"
            }, color = if (overdue > 0) c.Danger else c.InkMuted, fontSize = 14.sp)
        }
        Icon(Icons.Rounded.ChevronRight, "Toggle completed tasks", tint = c.InkMuted)
    }
}

@Composable
internal fun RecentMarks(records: List<AttendanceRecord>) {
    val c = SlotOneColors
    Row(Modifier.padding(start = 18.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        records.forEach { record ->
            val present = record.status == AttendanceStatus.PRESENT
            Icon(if (present) Icons.Rounded.Check else Icons.Rounded.Close,
                "${record.date}, ${record.periodId.startTime}, ${if (present) "present" else "absent"}",
                Modifier.size(18.dp).background(if (present) c.SafeSoft else c.DangerSoft, RoundedCornerShape(5.dp))
                    .padding(2.dp), tint = if (present) c.Safe else c.Danger)
        }
    }
}
