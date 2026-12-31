package com.nitc.slotone.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nitc.slotone.data.NitcAcademicCalendar
import com.nitc.slotone.ui.theme.SlotOneColors
import kotlin.math.PI
import kotlin.math.sin

@Composable
internal fun FreeDay(onAdd: () -> Unit) {
    val c = SlotOneColors
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(if (c.dark) c.Surface else c.AccentSoft)
            .border(1.dp, if (c.dark) c.Hairline else c.AccentBorder, RoundedCornerShape(22.dp)),
    ) {
        Row(Modifier.fillMaxWidth().padding(start = 17.dp, end = 8.dp, top = 9.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text("No classes scheduled", Modifier.weight(1f), fontSize = 17.sp, fontWeight = FontWeight.Bold)
            TextButton(onClick = onAdd) {
                Icon(Icons.Rounded.Add, null, Modifier.size(17.dp))
                Text("Extra class")
            }
        }
        Hills()
    }
}

@Composable
internal fun SemesterFlight(day: Int) {
    val total = NitcAcademicCalendar.TOTAL_INSTRUCTIONAL_DAYS
    val progress = (day.toFloat() / total).coerceIn(0f, 1f)
    val pct = (progress * 100f).toInt()
    val c = SlotOneColors
    Column(
        Modifier.padding(horizontal = 18.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(23.dp))
            .background(if (c.dark) c.Surface else c.AccentSoft)
            .border(1.dp, if (c.dark) c.Hairline else c.AccentBorder, RoundedCornerShape(23.dp))
            .semantics(mergeDescendants = true) { progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f) },
    ) {
        Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Teaching days", color = c.InkSecondary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("$day of $total", fontSize = 26.sp, lineHeight = 32.sp, letterSpacing = (-.8).sp,
                        fontWeight = FontWeight.Bold)
                    Text(
                        "$pct%",
                        Modifier.clip(RoundedCornerShape(8.dp))
                            .background(c.Surface.copy(alpha = if (c.dark) 0.72f else 0.85f))
                            .border(0.75.dp, c.AccentBorder, RoundedCornerShape(8.dp))
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                        color = c.Accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Text(when (total - day) {
                0 -> "Complete"
                1 -> "1 day left"
                else -> "${total - day} days left"
            }, color = c.Accent, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
        Hills(progress)
    }
}

// One landscape in two states. Teaching days advance the glider, days off hang a hammock.
@Composable
private fun Hills(flight: Float? = null) {
    val c = SlotOneColors
    val far = if (c.dark) Color(0xFF28282D) else Color(0xFFBAD8FA)
    val mid = if (c.dark) Color(0xFF1F1F23) else Color(0xFF7EC8C8)
    val near = if (c.dark) Color(0xFF17171A) else Color(0xFF3B9FA3)
    val ink = if (c.dark) Color(0xFF0A0A0B) else Color(0xFF176175)
    val sun = if (c.dark) Color(0xFFFFFFFF) else Color(0xFFFFBC58)
    Canvas(Modifier.fillMaxWidth().aspectRatio(360f / 106f)) {
        scale(size.width / 360f, pivot = Offset.Zero) {
            val x = if (flight == null) 84f else 281f
            drawCircle(sun.copy(alpha = .12f), 24f, Offset(x, 56f))
            drawCircle(sun, 17f, Offset(x, 56f))
            if (c.dark) {
                drawCircle(c.Surface, 15f, Offset(x - 6, 51f))
                repeat(20) { i ->
                    drawCircle(Color.White.copy(alpha = .45f), .85f, Offset(10f + i * 53 % 340, 5f + i * 29 % 48))
                }
            } else {
                drawLine(Color.White, Offset(33f, 38f), Offset(78f, 38f), 5f, StrokeCap.Round)
                drawLine(Color.White, Offset(46f, 32f), Offset(67f, 32f), 4f, StrokeCap.Round)
                drawLine(Color.White, Offset(286f, 48f), Offset(335f, 48f), 4f, StrokeCap.Round)
            }
            drawPath(Path().apply {
                moveTo(0f, 60f)
                cubicTo(58f, 33f, 92f, 101f, 173f, 62f)
                cubicTo(241f, 28f, 298f, 96f, 360f, 49f)
                lineTo(360f, 106f); lineTo(0f, 106f); close()
            }, far)
            drawPath(Path().apply {
                moveTo(0f, 67f)
                cubicTo(92f, 48f, 126f, 108f, 237f, 71f)
                quadraticTo(308f, 49f, 360f, 74f)
                lineTo(360f, 106f); lineTo(0f, 106f); close()
            }, mid)
            drawPath(Path().apply {
                moveTo(0f, 81f)
                cubicTo(77f, 99f, 96f, 54f, 196f, 80f)
                quadraticTo(281f, 105f, 360f, 69f)
                lineTo(360f, 106f); lineTo(0f, 106f); close()
            }, near)
            repeat(32) { i ->
                val y = 96f + 8f * sin(i * .32f)
                drawCircle(ink, 9f + (i * 7 % 8), Offset(12f * i, y))
            }
            drawLine(ink, Offset(0f, 103f), Offset(360f, 103f), 8f)
            if (flight == null) {
                palm(121f, 31f, -1f, ink)
                palm(239f, 26f, 1f, ink)
                drawPath(Path().apply {
                    moveTo(117f, 41f)
                    quadraticTo(181f, 78f, 244f, 41f)
                    quadraticTo(181f, 111f, 117f, 41f)
                }, if (c.dark) Color(0xFFFF7A4D) else Color(0xFFE16B42))
                drawPath(Path().apply {
                    moveTo(117f, 41f)
                    quadraticTo(181f, 95f, 244f, 41f)
                }, Color.White, style = Stroke(2f))
            } else {
                fun point(t: Float) = Offset(24f + 312f * t, 46f - 20f * sin(PI.toFloat() * t))
                repeat(40) { i ->
                    val t = i / 40f
                    drawLine(if (t < flight) c.Accent else c.InkMuted.copy(alpha = .65f),
                        point(t), point(t + .012f), 1.65f, StrokeCap.Round)
                }
                for (t in listOf(0f, 1f)) {
                    drawCircle(c.InkPrimary, 4f, point(t))
                    drawCircle(c.AccentSoft, 2f, point(t))
                }
                val pos = point(flight)
                translate(pos.x, pos.y) {
                    rotate(-13f, Offset.Zero) {
                        drawPath(Path().apply {
                            moveTo(-18f, -10f); lineTo(19f, 0f); lineTo(-16f, 13f); lineTo(-9f, 1f); close()
                        }, if (c.dark) Color(0xFFFFFFFF) else Color(0xFF6297FC))
                        drawPath(Path().apply {
                            moveTo(-9f, 1f); lineTo(19f, 0f); lineTo(-16f, 13f); close()
                        }, c.AccentButton)
                        drawLine(c.AccentSoft, Offset(-9f, 1f), Offset(18f, 0f), 1.4f)
                    }
                }
            }
        }
    }
}

private fun DrawScope.palm(x: Float, y: Float, lean: Float, ink: Color) {
    drawPath(Path().apply {
        moveTo(x, y)
        quadraticTo(x + 17 * lean, 62f, x + 12 * lean, 96f)
    }, ink, style = Stroke(4f))
    for (side in listOf(-1, 1)) {
        repeat(3) { i ->
            val dx = side * (30f - i * 5)
            drawPath(Path().apply {
                moveTo(x, y)
                quadraticTo(x + dx * .45f, y - 31f + i * 15, x + dx, y - 10f + i * 16)
                quadraticTo(x + dx * .5f, y - 15f + i * 11, x, y)
            }, ink)
        }
    }
}
