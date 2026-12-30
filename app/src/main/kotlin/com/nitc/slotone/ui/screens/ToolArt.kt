package com.nitc.slotone.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import kotlin.math.PI
import kotlin.math.sin
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nitc.slotone.ui.theme.SlotOneColors
import com.nitc.slotone.viewmodel.CampusToolTab

internal val CampusToolTab.paper: Color
    get() = when (this) {
        CampusToolTab.BUS -> Color(0xFFE7F0FF)
        CampusToolTab.MESS -> Color(0xFFFFF3E0)
        CampusToolTab.LAUNDRY -> Color(0xFFE2F7F2)
        CampusToolTab.CRAVEBOX -> Color(0xFFF0EBFF)
    }

internal val CampusToolTab.accent: Color
    get() = when (this) {
        CampusToolTab.BUS -> Color(0xFF2563EB)
        CampusToolTab.MESS -> Color(0xFFD97706)
        CampusToolTab.LAUNDRY -> Color(0xFF0F766E)
        CampusToolTab.CRAVEBOX -> Color(0xFF7C3AED)
    }

internal val CampusToolTab.borderTint: Color
    get() = when (this) {
        CampusToolTab.BUS -> Color(0xFFC2DAFF)
        CampusToolTab.MESS -> Color(0xFFFADBB0)
        CampusToolTab.LAUNDRY -> Color(0xFFB3E6DB)
        CampusToolTab.CRAVEBOX -> Color(0xFFD8CAFF)
    }

@Composable
internal fun ToolSelector(
    selected: CampusToolTab,
    liveHints: Map<CampusToolTab, String>,
    onSelect: (CampusToolTab) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectableGroup()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CampusToolTab.entries.forEach { tool ->
            val active = selected == tool
            val hint = liveHints[tool].orEmpty()
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .selectable(active, role = Role.Tab) { onSelect(tool) },
                shape = RoundedCornerShape(20.dp),
                color = if (active) tool.paper else SlotOneColors.Surface,
                border = BorderStroke(
                    width = if (active) 1.25.dp else 1.dp,
                    color = if (active) tool.borderTint else SlotOneColors.Hairline,
                ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 9.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(contentAlignment = Alignment.TopEnd) {
                        ToolArt(tool, Modifier.size(36.dp))
                        if (active) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(tool.accent),
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = tool.label,
                        fontSize = 12.5.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                        color = if (active) SlotOneColors.InkPrimary else SlotOneColors.InkSecondary,
                        maxLines = 1,
                    )
                    if (hint.isNotEmpty()) {
                        Text(
                            text = hint,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (active) tool.accent else SlotOneColors.InkSubtle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

private val navy = Color(0xFF193460)
private val blue = Color(0xFF3979EA)
private val sky = Color(0xFFC6E6FF)
private val mint = Color(0xFF30B6A2)
private val gold = Color(0xFFFFB536)
private val coral = Color(0xFFFA6954)
private val purple = Color(0xFF885CE3)
private val cream = Color(0xFFFFFBF3)

private fun DrawScope.block(x: Float, y: Float, w: Float, h: Float, r: Float, color: Color) =
    drawRoundRect(color, Offset(x, y), Size(w, h), CornerRadius(r))

// A shared 100-unit drawing grid keeps the small tabs and larger illustrations in sync.
@Composable
internal fun ToolArt(tool: CampusToolTab, modifier: Modifier) {
    Canvas(modifier) {
        scale(size.minDimension / 100f, pivot = Offset.Zero) {
            drawOval(navy.copy(alpha = .11f), Offset(12f, 84f), Size(78f, 8f))
            when (tool) {
                CampusToolTab.BUS -> {
                    block(10f, 17f, 80f, 63f, 14f, blue)
                    block(10f, 51f, 80f, 9f, 0f, gold)
                    block(16f, 24f, 68f, 28f, 7f, navy)
                    block(21f, 28f, 26f, 19f, 3f, sky)
                    block(53f, 28f, 26f, 19f, 3f, sky)
                    block(34f, 12f, 32f, 9f, 4f, navy)
                    for (x in listOf(17f, 67f)) {
                        block(x, 74f, 16f, 14f, 4f, navy)
                        block(x, 63f, 16f, 7f, 3.5f, cream)
                    }
                    block(6f, 34f, 7f, 16f, 3f, blue)
                    block(87f, 34f, 7f, 16f, 3f, blue)
                    block(40f, 68f, 20f, 5f, 2f, navy)
                }
                CampusToolTab.MESS -> {
                    for (x in listOf(32f, 49f, 66f)) {
                        drawLine(coral, Offset(x, 27f), Offset(x + 4f, 14f), 5f, StrokeCap.Round)
                    }
                    drawCircle(gold, 19f, Offset(38f, 52f))
                    drawCircle(mint, 14f, Offset(61f, 48f))
                    drawCircle(coral, 9f, Offset(77f, 52f))
                    drawCircle(cream, 12f, Offset(39f, 52f))
                    block(32f, 76f, 36f, 10f, 4f, navy)
                    drawArc(coral, 0f, 180f, true, Offset(10f, 17f), Size(80f, 66f))
                    block(6f, 47f, 88f, 9f, 4.5f, Color(0xFFCC483B))
                    block(29f, 62f, 42f, 5f, 2.5f, gold)
                }
                CampusToolTab.LAUNDRY -> {
                    block(16f, 11f, 68f, 77f, 11f, mint)
                    block(21f, 16f, 58f, 12f, 5f, cream)
                    block(26f, 20f, 15f, 4f, 2f, navy)
                    drawCircle(coral, 4f, Offset(70f, 22f))
                    val center = Offset(50f, 56f)
                    drawCircle(cream, 24f, center)
                    drawCircle(navy, 19f, center)
                    drawArc(blue, -20f, 180f, true, Offset(31f, 37f), Size(38f, 38f))
                    drawCircle(sky, 5f, Offset(43f, 51f))
                    drawCircle(sky, 2.5f, Offset(54f, 45f))
                    drawCircle(mint, 5f, Offset(85f, 10f))
                    drawCircle(mint, 3f, Offset(92f, 23f))
                }
                CampusToolTab.CRAVEBOX -> {
                    block(19f, 76f, 60f, 13f, 4f, navy)
                    block(14f, 9f, 72f, 75f, 10f, purple)
                    block(19f, 15f, 48f, 50f, 5f, navy)
                    for (i in 0..2) {
                        val x = 23f + 14f * i
                        rotate(if (i == 1) -8f else 6f, Offset(x + 6f, 30f)) {
                            block(x, 21f, 11f, 17f, 2f, if (i == 1) coral else gold)
                            drawCircle(cream, 3f, Offset(x + 5.5f, 29f))
                        }
                        block(x + 3f, 44f, 5f, 6f, 1f, cream)
                        block(x, 48f, 11f, 13f, 3f, if (i == 0) mint else coral)
                        block(x, 52f, 11f, 4f, 0f, cream)
                    }
                    block(20f, 40f, 46f, 2f, 1f, sky)
                    block(71f, 26f, 10f, 14f, 2f, sky)
                    drawCircle(gold, 4f, Offset(76f, 47f))
                    block(26f, 70f, 34f, 8f, 4f, navy)
                }
            }
        }
    }
}

/**
 * Bespoke lightweight Canvas emblems for the four daily NITC mess courses.
 */
@Composable
internal fun MealCourseArt(mealName: String, modifier: Modifier) {
    val kind = mealName.trim().lowercase()
    Canvas(modifier) {
        scale(size.minDimension / 100f, pivot = Offset.Zero) {
            when {
                kind.contains("breakfast") -> {
                    // Warm sunrise + crispy folded dosa / steaming morning cup
                    drawArc(Color(0xFFFFD68A), 180f, 180f, true, Offset(14f, 24f), Size(72f, 72f))
                    drawCircle(gold, 18f, Offset(50f, 48f))
                    for (angle in listOf(-48f, -24f, 0f, 24f, 48f)) {
                        rotate(angle, Offset(50f, 48f)) {
                            drawLine(Color(0xFFF59E0B), Offset(50f, 22f), Offset(50f, 12f), 5f, StrokeCap.Round)
                        }
                    }
                    block(12f, 62f, 76f, 12f, 6f, Color(0xFFD97706))
                    block(20f, 54f, 60f, 10f, 5f, cream)
                    drawCircle(mint, 5f, Offset(34f, 59f))
                    drawCircle(coral, 5f, Offset(50f, 59f))
                    drawCircle(gold, 5f, Offset(66f, 59f))
                }
                kind.contains("lunch") -> {
                    // Banana-leaf inspired thali plate with warm curry bowls
                    drawOval(Color(0xFF15803D).copy(alpha = 0.16f), Offset(8f, 24f), Size(84f, 56f))
                    drawOval(Color(0xFF22A06B), Offset(10f, 26f), Size(80f, 52f))
                    drawLine(Color(0xFF15803D), Offset(14f, 52f), Offset(86f, 52f), 2.5f, StrokeCap.Round)
                    // Rice mound + curry katoris
                    drawCircle(cream, 17f, Offset(40f, 54f))
                    drawCircle(gold, 10f, Offset(68f, 42f))
                    drawCircle(coral, 9f, Offset(66f, 64f))
                    drawCircle(Color(0xFFFFE4B5), 6f, Offset(68f, 42f))
                }
                kind.contains("snack") -> {
                    // Steaming evening chai glass + crisp samosa/bite
                    for (x in listOf(34f, 46f)) {
                        drawLine(coral.copy(alpha = 0.75f), Offset(x, 26f), Offset(x + 3f, 14f), 4.5f, StrokeCap.Round)
                    }
                    block(24f, 34f, 32f, 46f, 8f, Color(0xFFEA580C))
                    block(28f, 38f, 24f, 12f, 4f, Color(0xFFFFEDD5))
                    drawArc(Color(0xFFEA580C), -90f, 180f, false, Offset(48f, 44f), Size(18f, 24f), style = Stroke(5.5f))
                    // Crisp golden triangle snack beside the cup
                    val bite = Path().apply {
                        moveTo(74f, 48f)
                        lineTo(90f, 78f)
                        lineTo(58f, 78f)
                        close()
                    }
                    drawPath(bite, gold)
                    drawCircle(Color(0xFFD97706), 2.8f, Offset(72f, 66f))
                    drawCircle(Color(0xFFD97706), 2.8f, Offset(78f, 72f))
                }
                else -> {
                    // Dinner: calm twilight moon + warm supper bowl
                    drawCircle(Color(0xFF6366F1), 16f, Offset(72f, 26f))
                    drawCircle(Color(0xFFF1EEFF), 13f, Offset(78f, 22f))
                    drawCircle(gold, 3f, Offset(24f, 22f))
                    drawCircle(purple.copy(alpha = 0.6f), 2.5f, Offset(38f, 16f))
                    drawArc(Color(0xFF4F46E5), 0f, 180f, true, Offset(14f, 32f), Size(72f, 52f))
                    block(12f, 52f, 76f, 9f, 4.5f, navy)
                    block(34f, 79f, 32f, 8f, 4f, navy)
                    drawCircle(cream, 10f, Offset(40f, 50f))
                    drawCircle(gold, 9f, Offset(58f, 50f))
                }
            }
        }
    }
}

/**
 * Tactile front-loader porthole window with animated gentle wave (washer) or warm tumble swirl (dryer).
 */
@Composable
internal fun PortholeDrumWindow(
    isWasher: Boolean,
    freeRatio: Float,
    wavePhase: Float,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val clamped = freeRatio.coerceIn(0f, 1f)
    Canvas(modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val outerR = size.minDimension * 0.46f
        val glassR = outerR * 0.78f

        // Outer brushed-porcelain bezel + subtle door latch on the right
        drawCircle(Color.White, outerR, Offset(cx, cy))
        drawCircle(
            color = accent.copy(alpha = 0.22f),
            radius = outerR,
            center = Offset(cx, cy),
            style = Stroke(2.dp.toPx()),
        )
        // Latch handle nub on right bezel
        drawRoundRect(
            color = accent.copy(alpha = 0.55f),
            topLeft = Offset(cx + outerR - 3.5.dp.toPx(), cy - 7.dp.toPx()),
            size = Size(5.dp.toPx(), 14.dp.toPx()),
            cornerRadius = CornerRadius(3.dp.toPx()),
        )

        // Inner circular glass porthole clipped for wave fill
        val glassClip = Path().apply {
            addOval(
                androidx.compose.ui.geometry.Rect(
                    left = cx - glassR,
                    top = cy - glassR,
                    right = cx + glassR,
                    bottom = cy + glassR,
                ),
            )
        }
        drawCircle(
            color = if (isWasher) Color(0xFFF0FDFA) else Color(0xFFEFF6FF),
            radius = glassR,
            center = Offset(cx, cy),
        )
        clipPath(glassClip) {
            val fillLevel = (0.18f + 0.68f * clamped).coerceIn(0.14f, 0.88f)
            val waterTop = cy + glassR - (2f * glassR * fillLevel)
            val amp = 3.2.dp.toPx()
            val wave = Path().apply {
                moveTo(cx - glassR, cy + glassR)
                lineTo(cx - glassR, waterTop)
                val steps = 20
                for (i in 0..steps) {
                    val t = i.toFloat() / steps
                    val x = (cx - glassR) + (2f * glassR * t)
                    val y = waterTop + (sin((t * 2f * PI) + wavePhase) * amp).toFloat()
                    lineTo(x, y)
                }
                lineTo(cx + glassR, cy + glassR)
                close()
            }
            drawPath(wave, accent.copy(alpha = if (isWasher) 0.16f else 0.13f))
            // Second softer offset crest for depth
            val wave2 = Path().apply {
                moveTo(cx - glassR, cy + glassR)
                lineTo(cx - glassR, waterTop + 2.dp.toPx())
                val steps = 20
                for (i in 0..steps) {
                    val t = i.toFloat() / steps
                    val x = (cx - glassR) + (2f * glassR * t)
                    val y = waterTop + 2.dp.toPx() + (sin((t * 2f * PI) - wavePhase + 1.4f) * (amp * 0.7f)).toFloat()
                    lineTo(x, y)
                }
                lineTo(cx + glassR, cy + glassR)
                close()
            }
            drawPath(wave2, accent.copy(alpha = if (isWasher) 0.11f else 0.09f))
        }

        // Availability sweep ring around bezel
        val stroke = Stroke(5.5.dp.toPx(), cap = StrokeCap.Round)
        drawArc(
            color = accent.copy(alpha = 0.16f),
            startAngle = 135f,
            sweepAngle = 270f,
            useCenter = false,
            topLeft = Offset(cx - outerR, cy - outerR),
            size = Size(outerR * 2f, outerR * 2f),
            style = stroke,
        )
        if (clamped > 0.005f) {
            drawArc(
                color = accent,
                startAngle = 135f,
                sweepAngle = 270f * clamped,
                useCenter = false,
                topLeft = Offset(cx - outerR, cy - outerR),
                size = Size(outerR * 2f, outerR * 2f),
                style = stroke,
            )
        }
    }
}

/**
 * Compact static mini front-loader drum icon for each Laundry Machine Bay tile (zero animation overhead).
 */
@Composable
internal fun MiniMachinePorthole(
    available: Boolean,
    doorOpen: Boolean,
    progress: Float,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = size.minDimension * 0.44f
        val ringColor = when {
            available -> Color(0xFF15803D)
            doorOpen -> Color(0xFFB45309)
            else -> Color(0xFF2058D6)
        }
        val fillColor = when {
            available -> Color(0xFFECFDF5)
            doorOpen -> Color(0xFFFFFBEB)
            else -> Color(0xFFEFF6FF)
        }
        drawCircle(fillColor, r, Offset(cx, cy))
        drawCircle(ringColor.copy(alpha = 0.22f), r, Offset(cx, cy), style = Stroke(3.dp.toPx()))
        if (available) {
            drawCircle(ringColor, r, Offset(cx, cy), style = Stroke(2.5.dp.toPx()))
            // Crisp minimal checkmark inside open drum
            val p = Path().apply {
                moveTo(cx - r * 0.34f, cy + r * 0.02f)
                lineTo(cx - r * 0.08f, cy + r * 0.28f)
                lineTo(cx + r * 0.38f, cy - r * 0.24f)
            }
            drawPath(p, ringColor, style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round))
        } else if (doorOpen) {
            // Dashed open door arc
            drawArc(
                color = ringColor,
                startAngle = -60f,
                sweepAngle = 260f,
                useCenter = false,
                topLeft = Offset(cx - r, cy - r),
                size = Size(r * 2f, r * 2f),
                style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round),
            )
            drawCircle(ringColor, 2.5.dp.toPx(), Offset(cx, cy))
        } else {
            // Running wash progress arc + tilted wave line
            drawArc(
                color = ringColor,
                startAngle = -90f,
                sweepAngle = 360f * progress.coerceIn(0.12f, 0.96f),
                useCenter = false,
                topLeft = Offset(cx - r, cy - r),
                size = Size(r * 2f, r * 2f),
                style = Stroke(3.dp.toPx(), cap = StrokeCap.Round),
            )
            drawArc(
                color = ringColor.copy(alpha = 0.35f),
                startAngle = 15f,
                sweepAngle = 150f,
                useCenter = true,
                topLeft = Offset(cx - r * 0.68f, cy - r * 0.68f),
                size = Size(r * 1.36f, r * 1.36f),
            )
        }
    }
}
