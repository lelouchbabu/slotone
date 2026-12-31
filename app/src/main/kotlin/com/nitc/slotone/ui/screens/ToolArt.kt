package com.nitc.slotone.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.dp
import com.nitc.slotone.ui.theme.SlotOneColors

// A small two-tone print along the lower edge of the departure board.
@Composable
internal fun CampusShuttle() {
    val c = SlotOneColors
    val sky = if (c.dark) c.Surface else c.AccentSoft
    val distant = if (c.dark) Color(0xFF232328) else Color(0xFFD4E6FC)
    val near = if (c.dark) Color(0xFF33333A) else Color(0xFFA6C8F6)
    val ink = if (c.dark) Color(0xFF080809) else Color(0xFF223E72)
    val paint = if (c.dark) Color(0xFFFF6B3D) else Color(0xFF316EE9)
    val glass = if (c.dark) Color(0xFFF4F4F6) else Color(0xFFDBEFFF)
    Canvas(Modifier.fillMaxWidth().aspectRatio(360f / 105f)) {
        scale(size.width / 360f, pivot = Offset.Zero) {
            fun block(x: Float, y: Float, w: Float, h: Float, color: Color, r: Float = 0f) =
                drawRoundRect(color, Offset(x, y), Size(w, h), CornerRadius(r))
            fun dot(x: Float, y: Float, r: Float, color: Color) = drawCircle(color, r, Offset(x, y))
            dot(289f, 29f, 18f, if (c.dark) Color(0xFFFFFFFF) else Color(0xFFFFBD5C))
            if (c.dark) {
                dot(282f, 23f, 15f, sky)
                for (i in 0..11) dot(12f + i * 29f, 8f + i * 17f % 33f, 1f, glass)
            } else {
                block(190f, 19f, 46f, 4f, Color.White, 2f)
                block(216f, 13f, 33f, 4f, Color.White, 2f)
            }
            drawPath(Path().apply {
                moveTo(0f, 44f)
                cubicTo(70f, 2f, 108f, 74f, 188f, 45f)
                cubicTo(250f, 22f, 310f, 67f, 360f, 23f)
                lineTo(360f, 92f)
                lineTo(0f, 92f)
                close()
            }, distant)
            // Repeated concrete sunshades and a central stair tower.
            block(30f, 39f, 123f, 45f, near)
            repeat(3) { floor ->
                val y = 44f + floor * 12
                repeat(16) { block(33f + it * 7.5f, y, 5f, 7f, distant) }
                block(26f, y - 4, 131f, 2f, c.Accent)
            }
            block(66f, 19f, 22f, 65f, near)
            block(63f, 17f, 28f, 4f, c.Accent)
            repeat(3) { block(70f + it * 5.5f, 25f, 3f, 49f, distant) }
            for (i in 0..29) dot(i * 13f, 82f, 11f + (i * 7 % 10), near)
            fun tree(x: Float, y: Float, r: Float) {
                block(x - 1, y, 2f, 88f - y, ink)
                dot(x, y, r, ink)
                dot(x + r * .6f, y + r * .4f, r * .72f, ink)
            }
            tree(8f, 48f, 20f)
            tree(36f, 64f, 12f)
            tree(118f, 61f, 13f)
            tree(330f, 58f, 15f)
            tree(357f, 37f, 24f)
            block(0f, 86f, 360f, 19f, ink)
            repeat(13) { block(it * 30f, 96f, 15f, 1.5f, near) }

            block(167f, 43f, 117f, 39f, paint, 6f)
            block(172f, 47f, 109f, 20f, ink, 3f)
            repeat(8) { block(174f + it * 11f, 49f, 9f, 13f, glass, 1f) }
            block(167f, 68f, 117f, 3f, Color.White)
            block(250f, 47f, 14f, 35f, ink)
            repeat(2) { block(252f + it * 6f, 49f, 4f, 28f, glass, 1f) }
            block(266f, 49f, 15f, 16f, glass, 2f)
            block(279f, 74f, 6f, 4f, Color(0xFFFFDE99), 1f)
            block(166f, 74f, 4f, 5f, Color(0xFFFF7758), 1f)
            for (x in listOf(189f, 239f, 271f)) {
                dot(x, 80f, 8f, ink)
                dot(x, 80f, 4f, near)
                dot(x, 80f, 1.7f, ink)
            }
        }
    }
}

@Composable
internal fun BreakfastSun() {
    val c = SlotOneColors
    Canvas(Modifier.size(62.dp, 44.dp)) {
        val horizon = Offset(center.x, size.height * .7f)
        val radius = size.width * .26f
        val line = 2.dp.toPx()
        val gold = if (c.dark) c.Warning else Color(0xFFFFB449)
        drawArc(gold, 180f, 180f, true, horizon - Offset(radius, radius), Size(radius * 2, radius * 2))
        for (ray in -4..4) {
            rotate(ray * 20f, horizon) {
                drawLine(c.Warning, horizon - Offset(0f, radius * 1.25f),
                    horizon - Offset(0f, radius * if (ray % 2 == 0) 1.68f else 1.5f), line, StrokeCap.Round)
            }
        }
        repeat(3) { index ->
            val y = horizon.y + index * 5.dp.toPx()
            val inset = (3 + index * 9).dp.toPx()
            drawLine(c.Warning, Offset(inset, y), Offset(size.width - inset, y), line, StrokeCap.Round)
        }
    }
}

@Composable
internal fun MealSketch(meal: String) {
    val c = SlotOneColors
    val clay = if (c.dark) Color(0xFFDB9875) else Color(0xFFC85430)
    val cream = Color(0xFFFFE3AF)
    val ink = if (c.dark) Color(0xFF493529) else Color(0xFF793E26)
    Canvas(Modifier.size(56.dp, 53.dp)) {
        scale(size.width / 56, pivot = Offset.Zero) {
            drawOval(ink.copy(alpha = .22f), Offset(4f, 40f), Size(48f, 9f))
            if (meal == "Breakfast" || meal == "Snacks") {
                drawCircle(clay, 8f, Offset(43f, 30f), style = Stroke(4f))
                drawRoundRect(clay, Offset(8f, 17f), Size(34f, 27f), CornerRadius(9f))
                drawOval(cream, Offset(8f, 13f), Size(34f, 12f))
                drawOval(ink, Offset(11f, 16f), Size(28f, 7f))
                drawCircle(cream, 4f, Offset(25f, 33f))
            } else {
                drawArc(clay, 0f, 180f, true, Offset(4f, 4f), Size(48f, 40f))
                drawRoundRect(ink, Offset(17f, 41f), Size(22f, 4f), CornerRadius(2f))
                drawOval(ink, Offset(4f, 17f), Size(48f, 14f))
                drawOval(cream, Offset(7f, 19f), Size(42f, 10f))
                repeat(6) { i ->
                    drawCircle(if (i % 2 == 0) Color(0xFF54855B) else clay,
                        2f, Offset(15f + i * 5, 23f + i % 2 * 2))
                }
                drawArc(cream, 28f, 124f, false, Offset(8f, 8f), Size(40f, 29f), style = Stroke(2f))
            }
            repeat(2) { i ->
                val x = 20f + i * 10
                drawPath(Path().apply {
                    moveTo(x, 11f)
                    cubicTo(x - 5, 7f, x + 4, 6f, x, 2f)
                }, c.Warning, style = Stroke(2f, cap = StrokeCap.Round))
            }
        }
    }
}

@Composable
internal fun LaundryDrum(progress: Float?) {
    val c = SlotOneColors
    Canvas(Modifier.size(58.dp)) {
        scale(size.width / 58, pivot = Offset.Zero) {
            drawRoundRect(c.BufferSoft, Offset(5f, 0f), Size(48f, 58f), CornerRadius(9f))
            drawLine(c.Buffer, Offset(13f, 8f), Offset(23f, 8f), 3f, StrokeCap.Round)
            drawCircle(c.Buffer, 2f, Offset(39f, 8f))
            drawCircle(c.Warning, 2f, Offset(46f, 8f))
            val door = Offset(29f, 33f)
            drawCircle(c.BufferBorder, 19f, door)
            drawCircle(c.Surface, 16f, door)
            drawCircle(c.Buffer, 13f, door)
            rotate((progress ?: 0f) * 360f, door) {
                drawPath(Path().apply {
                    moveTo(16f, 33f)
                    cubicTo(25f, 25f, 33f, 42f, 42f, 33f)
                    cubicTo(42f, 51f, 16f, 51f, 16f, 33f)
                }, c.BufferSoft)
                drawCircle(c.BufferSoft, 2f, Offset(27f, 27f))
                drawCircle(c.Buffer, 2f, Offset(24f, 38f))
            }
            if (progress != null) {
                drawArc(if (progress >= 1f) c.Safe else c.Buffer, -90f, 360f * progress, false,
                    Offset(11f, 15f), Size(36f, 36f), style = Stroke(3.5f, cap = StrokeCap.Round))
            }
        }
    }
}

@Composable
internal fun VendingSketch() {
    val c = SlotOneColors
    val items = listOf(c.Danger, c.Warning, c.Buffer, c.Fest)
    Canvas(Modifier.size(45.dp, 55.dp)) {
        scale(size.width / 45, pivot = Offset.Zero) {
            drawRoundRect(c.TabFill, Offset.Zero, Size(45f, 54f), CornerRadius(6f))
            drawRoundRect(c.Canvas, Offset(4f, 5f), Size(28f, 35f), CornerRadius(3f))
            repeat(9) { i ->
                drawRoundRect(items[i % 4], Offset(7f + i % 3 * 8, 8f + i / 3 * 11), Size(6f, 8f), CornerRadius(1.5f))
            }
            drawCircle(c.Accent, 3f, Offset(38f, 15f))
            drawCircle(c.InkMuted, 2f, Offset(38f, 23f))
            drawRoundRect(c.InkMuted, Offset(7f, 44f), Size(22f, 5f), CornerRadius(2f))
        }
    }
}
