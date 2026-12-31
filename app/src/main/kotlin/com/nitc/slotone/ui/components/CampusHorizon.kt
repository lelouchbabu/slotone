package com.nitc.slotone.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import com.nitc.slotone.ui.theme.SlotOneColors

/** A small panorama beside the weekday. Its foreground blends into the page. */
@Composable
internal fun CampusHorizon(modifier: Modifier = Modifier) {
    val c = SlotOneColors
    val sky = if (c.dark) Color(0xFF141416) else Color(0xFFCEE6FF)
    val far = if (c.dark) Color(0xFF26262B) else Color(0xFFABCDF6)
    val hill = if (c.dark) Color(0xFF1A1A1E) else Color(0xFF81ADE7)
    val wall = if (c.dark) Color(0xFF222226) else Color(0xFF598ACC)
    val shade = if (c.dark) Color(0xFF0A0A0C) else Color(0xFF2E5D9F)
    val trim = if (c.dark) Color(0xFF7A7A84) else Color(0xFFE7F3FF)
    val sun = if (c.dark) Color(0xFFFFFFFF) else Color(0xFFFFB74D)
    val windowGlow = if (c.dark) Color(0xFFFF7A4D) else shade
    Canvas(modifier) {
        val unit = minOf(size.width / 220f, size.height / 96f)
        translate(size.width - unit * 220f, size.height - unit * 96f) {
            scale(unit, pivot = Offset.Zero) {
                fun block(x: Float, y: Float, w: Float, h: Float, color: Color) =
                    drawRect(color, Offset(x, y), Size(w, h))
                drawRect(Brush.verticalGradient(listOf(c.Canvas, sky, sky), endY = 88f), size = Size(220f, 96f))
                val light = Offset(77f, 32f)
                drawCircle(sun.copy(alpha = .08f), 24f, light)
                drawCircle(sun.copy(alpha = .14f), 18f, light)
                drawCircle(sun, 13f, light)
                if (c.dark) {
                    drawCircle(Color(0xFF131315), 11.8f, Offset(72f, 28f))
                    repeat(16) { i ->
                        val point = Offset(30f + i * 43 % 138, 9f + i * 23 % 36)
                        if ((point - light).getDistance() > 20f) drawCircle(trim.copy(alpha = .75f), if (i % 4 == 0) 1.15f else .65f, point)
                    }
                } else {
                    drawLine(Color.White, Offset(115f, 31f), Offset(145f, 31f), 3.5f, StrokeCap.Round)
                    drawLine(Color.White, Offset(133f, 26f), Offset(155f, 26f), 2.5f, StrokeCap.Round)
                }
                drawPath(Path().apply {
                    moveTo(0f, 72f)
                    cubicTo(36f, 74f, 55f, 39f, 93f, 53f)
                    cubicTo(130f, 66f, 155f, 19f, 220f, 47f)
                    lineTo(220f, 96f); lineTo(0f, 96f); close()
                }, far)
                drawPath(Path().apply {
                    moveTo(0f, 77f)
                    cubicTo(52f, 82f, 59f, 46f, 112f, 62f)
                    cubicTo(152f, 73f, 177f, 48f, 220f, 59f)
                    lineTo(220f, 96f); lineTo(0f, 96f); close()
                }, hill)
                // Long horizontal sunshades, with a projecting stairwell.
                block(71f, 57f, 99f, 30f, wall)
                repeat(3) { floor ->
                    val y = 57f + floor * 9
                    block(68f, y, 105f, 1.5f, trim.copy(alpha = if (c.dark) .55f else 1f))
                    repeat(14) { bay ->
                        val lit = c.dark && (bay * 5 + floor * 3) % 7 < 2
                        block(73f + bay * 7, y + 2, 4.8f, 5f, if (lit) windowGlow else shade)
                    }
                }
                block(102f, 41f, 21f, 44f, wall)
                block(100f, 40f, 25f, 2f, trim)
                repeat(4) { block(105f + it * 4.3f, 45f, 2f, 32f, shade) }
                fun palm(x: Float, y: Float, height: Float) {
                    drawLine(shade, Offset(x, y), Offset(x - 3, y + height), 2.2f, StrokeCap.Round)
                    for (side in listOf(-1, 1)) {
                        repeat(3) { i ->
                            val dx = side * (15f - i * 3)
                            drawPath(Path().apply {
                                moveTo(x, y)
                                quadraticTo(x + dx * .6f, y - 17f + 8 * i, x + dx, y - 6f + 8 * i)
                                quadraticTo(x + dx * .55f, y - 9f + 6 * i, x, y)
                            }, shade)
                        }
                    }
                }
                palm(58f, 59f, 28f)
                palm(141f, 51f, 37f)
                repeat(22) { i -> drawCircle(shade, 6f + i * 7 % 6, Offset(37f + i * 9, 84f)) }
                drawRect(Brush.verticalGradient(listOf(Color.Transparent, c.Canvas), 72f, 94f), size = Size(220f, 96f))
                drawRect(Brush.horizontalGradient(listOf(c.Canvas, Color.Transparent), endX = 67f), size = Size(220f, 96f))
            }
        }
    }
}
