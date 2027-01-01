package com.nitc.slotone.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nitc.slotone.ui.theme.SlotOneColors

/**
 * Understated transit route rail connecting origin, intermediate stops, and destination.
 */
@Composable
internal fun RouteStopLine(
    stops: List<String>,
    modifier: Modifier = Modifier,
) {
    if (stops.isEmpty()) return
    val c = SlotOneColors
    Column(modifier = modifier.fillMaxWidth()) {
        stops.forEachIndexed { index, stop ->
            val isOrigin = index == 0
            val isDestination = index == stops.lastIndex
            val isEndpoint = isOrigin || isDestination
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        val railX = 5.dp.toPx()
                        val cy = size.height / 2f
                        val railStroke = 1.dp.toPx()
                        val topY = if (isOrigin) cy else 0f
                        val bottomY = if (isDestination) cy else size.height
                        if (stops.size > 1) {
                            drawLine(
                                color = c.HairlineStrong,
                                start = Offset(railX, topY),
                                end = Offset(railX, bottomY),
                                strokeWidth = railStroke,
                            )
                        }
                        when {
                            isOrigin -> {
                                drawCircle(
                                    color = c.Accent,
                                    radius = 3.5.dp.toPx(),
                                    center = Offset(railX, cy),
                                )
                            }
                            isDestination -> {
                                drawCircle(
                                    color = c.InkPrimary,
                                    radius = 3.5.dp.toPx(),
                                    center = Offset(railX, cy),
                                )
                            }
                            else -> {
                                drawCircle(
                                    color = c.Canvas,
                                    radius = 2.5.dp.toPx(),
                                    center = Offset(railX, cy),
                                )
                                drawCircle(
                                    color = c.InkMuted,
                                    radius = 2.5.dp.toPx(),
                                    center = Offset(railX, cy),
                                    style = Stroke(width = 1.1.dp.toPx()),
                                )
                            }
                        }
                    }
                    .padding(start = 20.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stop,
                    fontSize = if (isEndpoint) 14.sp else 13.5.sp,
                    lineHeight = 19.sp,
                    fontWeight = if (isEndpoint) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isEndpoint) c.InkPrimary else c.InkSecondary,
                )
            }
        }
    }
}

/**
 * Standard Indian dietary mark: square border with green dot (veg) or red triangle (non-veg).
 */
@Composable
internal fun VegIndicator(
    nonVeg: Boolean,
    modifier: Modifier = Modifier,
) {
    val color = if (nonVeg) SlotOneColors.Danger else SlotOneColors.Safe
    Canvas(
        modifier = modifier
            .size(11.dp)
            .semantics { contentDescription = if (nonVeg) "Non-vegetarian" else "Vegetarian" }
            .border(1.dp, color, RoundedCornerShape(2.dp))
            .clipToBounds(),
    ) {
        if (nonVeg) {
            drawPath(
                path = Path().apply {
                    moveTo(center.x, size.height * 0.20f)
                    lineTo(size.width * 0.80f, size.height * 0.78f)
                    lineTo(size.width * 0.20f, size.height * 0.78f)
                    close()
                },
                color = color,
            )
        } else {
            drawCircle(color = color, radius = size.width * 0.24f)
        }
    }
}

/**
 * Segmented quantitative availability strip showing free vs occupied units.
 */
@Composable
internal fun MachineAvailabilityBar(
    free: Int,
    total: Int,
    activeColor: Color,
    modifier: Modifier = Modifier,
) {
    val trackColor = SlotOneColors.HairlineStrong.copy(alpha = 0.55f)
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(10.dp)
            .clipToBounds(),
    ) {
        if (total <= 0) return@Canvas
        val gap = 3.dp.toPx()
        val segmentWidth = ((size.width - gap * (total - 1)) / total).coerceAtLeast(2.dp.toPx())
        val radius = CornerRadius(1.5.dp.toPx())
        repeat(total) { index ->
            val left = index * (segmentWidth + gap)
            drawRoundRect(
                color = if (index < free) activeColor else trackColor,
                topLeft = Offset(left, 0f),
                size = Size(segmentWidth, size.height),
                cornerRadius = radius,
            )
        }
    }
}

/**
 * Minimal hairline circular progress ring for active wash/dry cycles.
 */
@Composable
internal fun CycleProgressGauge(
    progress: Float?,
    completed: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
) {
    val c = SlotOneColors
    val arcColor = when {
        completed -> c.Safe
        progress != null -> c.Accent
        else -> c.HairlineStrong
    }
    Canvas(
        modifier = modifier
            .size(size)
            .clipToBounds(),
    ) {
        val stroke = 2.5.dp.toPx()
        val inset = stroke / 2f
        val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
        drawArc(
            color = c.HairlineStrong.copy(alpha = 0.5f),
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = stroke),
        )
        if (progress != null) {
            val sweep = (progress.coerceIn(0f, 1f) * 360f).coerceAtLeast(4f)
            drawArc(
                color = arcColor,
                startAngle = -90f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        } else {
            drawCircle(
                color = c.InkMuted,
                radius = 2.dp.toPx(),
                center = center,
            )
        }
    }
}

/**
 * Hairline proportional meter for stock levels and facility availability ratios.
 */
@Composable
internal fun QuantitativeRatioBar(
    value: Int,
    total: Int,
    fillColor: Color = SlotOneColors.Accent,
    modifier: Modifier = Modifier,
) {
    val trackColor = SlotOneColors.Hairline
    val fraction = if (total > 0) (value.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(3.dp)
            .clipToBounds(),
    ) {
        val radius = CornerRadius(size.height / 2f)
        drawRoundRect(color = trackColor, size = size, cornerRadius = radius)
        val fillWidth = size.width * fraction
        if (fillWidth > 0.5f) {
            drawRoundRect(
                color = fillColor,
                size = Size(fillWidth, size.height),
                cornerRadius = radius,
            )
        }
    }
}
