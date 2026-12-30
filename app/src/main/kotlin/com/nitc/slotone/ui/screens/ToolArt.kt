package com.nitc.slotone.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nitc.slotone.ui.theme.SlotOneColors
import com.nitc.slotone.viewmodel.CampusToolTab

internal val CampusToolTab.paper: Color
    get() = when (this) {
        CampusToolTab.BUS -> Color(0xFFE4EFFF)
        CampusToolTab.MESS -> Color(0xFFFFEED6)
        CampusToolTab.LAUNDRY -> Color(0xFFDAF5EF)
        CampusToolTab.CRAVEBOX -> Color(0xFFEDE7FF)
    }

@Composable
internal fun ToolSelector(selected: CampusToolTab, onSelect: (CampusToolTab) -> Unit) {
    Row(
        Modifier.fillMaxWidth().selectableGroup().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        CampusToolTab.entries.forEach { tool ->
            val active = selected == tool
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(18.dp))
                    .background(if (active) tool.paper else Color.Transparent)
                    .selectable(active, role = Role.Tab) { onSelect(tool) }
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ToolArt(tool, Modifier.size(40.dp))
                Text(tool.label, fontSize = 13.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    color = if (active) SlotOneColors.InkPrimary else SlotOneColors.InkSecondary)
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
