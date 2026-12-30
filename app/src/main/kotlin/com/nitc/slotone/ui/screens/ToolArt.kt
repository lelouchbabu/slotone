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
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.dp
import com.nitc.slotone.ui.theme.SlotOneColors

// A small two-tone print along the lower edge of the departure board.
@Composable
internal fun CampusShuttle() {
    val c = SlotOneColors
    val sky = c.AccentSoft
    val distant = if (c.dark) Color(0xFF253E60) else Color(0xFFD4E6FC)
    val near = if (c.dark) Color(0xFF345478) else Color(0xFFA6C8F6)
    val ink = if (c.dark) Color(0xFF0D1A2E) else Color(0xFF223E72)
    val paint = if (c.dark) Color(0xFF719EFF) else Color(0xFF316EE9)
    val glass = if (c.dark) Color(0xFFFFDE99) else Color(0xFFDBEFFF)
    Canvas(Modifier.fillMaxWidth().aspectRatio(360f / 105f)) {
        scale(size.width / 360f, pivot = Offset.Zero) {
            fun block(x: Float, y: Float, w: Float, h: Float, color: Color, r: Float = 0f) =
                drawRoundRect(color, Offset(x, y), Size(w, h), CornerRadius(r))
            fun dot(x: Float, y: Float, r: Float, color: Color) = drawCircle(color, r, Offset(x, y))
            dot(289f, 29f, 18f, if (c.dark) Color(0xFFFFE9B5) else Color(0xFFFFBD5C))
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
