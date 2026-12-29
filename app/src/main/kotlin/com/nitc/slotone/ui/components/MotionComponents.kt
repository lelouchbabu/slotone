package com.nitc.slotone.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FactCheck
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nitc.slotone.data.NitcSlots
import com.nitc.slotone.model.SubjectColorId
import com.nitc.slotone.ui.theme.SlotOneColors
import com.nitc.slotone.ui.theme.palette
import com.nitc.slotone.viewmodel.NavTab
import com.nitc.slotone.viewmodel.ToastMessage
import com.nitc.slotone.viewmodel.ToastTone

/**
 * Lightweight zero-jank click modifier (replaces heavy per-item spring allocations).
 */
fun Modifier.bounceClick(
    enabled: Boolean = true,
    pressedScale: Float = 0.96f,
    haptic: Boolean = false,
    onClick: () -> Unit,
): Modifier = this.clickable(
    enabled = enabled,
    onClick = onClick,
)

/**
 * Exact 1:1 match of the native Android adaptive app icon (`ic_launcher_foreground.xml`),
 * including the crisp white "1" inside the top-left cobalt Slot 1 tile.
 */
@Composable
fun BrandMark(size: Dp = 26.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val gap = w * 0.10f
        val tileW = (w - gap) / 2f
        val tileH = (h - gap) / 2f
        val r = CornerRadius(w * 0.15f, w * 0.15f)

        // Top-left active Slot 1 tile (Cobalt)
        drawRoundRect(
            color = Color(0xFF2563EB),
            topLeft = Offset(0f, 0f),
            size = Size(tileW, tileH),
            cornerRadius = r,
        )

        // Crisp white "1" inside top-left Slot 1 tile (exact proportions of ic_launcher_foreground)
        val stemW = tileW * 0.18f
        val stemH = tileH * 0.46f
        val stemX = tileW * 0.46f
        val stemY = tileH * 0.27f
        drawRect(
            color = Color.White,
            topLeft = Offset(stemX, stemY),
            size = Size(stemW, stemH),
        )
        val serifPath = Path().apply {
            moveTo(stemX - tileW * 0.12f, stemY + tileH * 0.10f)
            lineTo(stemX + stemW * 0.2f, stemY)
            lineTo(stemX + stemW, stemY)
            lineTo(stemX + stemW, stemY + tileH * 0.15f)
            lineTo(stemX - tileW * 0.12f, stemY + tileH * 0.15f)
            close()
        }
        drawPath(path = serifPath, color = Color.White)

        // Top-right tile (Ink)
        drawRoundRect(
            color = Color(0xFF0F172A),
            topLeft = Offset(tileW + gap, 0f),
            size = Size(tileW, tileH),
            cornerRadius = r,
        )
        // Bottom-left tile (Soft Slate)
        drawRoundRect(
            color = Color(0xFFCBD5E1),
            topLeft = Offset(0f, tileH + gap),
            size = Size(tileW, tileH),
            cornerRadius = r,
        )
        // Bottom-right tile (Ink)
        drawRoundRect(
            color = Color(0xFF0F172A),
            topLeft = Offset(tileW + gap, tileH + gap),
            size = Size(tileW, tileH),
            cornerRadius = r,
        )
    }
}

@Composable
fun SurfaceCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    backgroundColor: Color = SlotOneColors.Surface,
    borderColor: Color = SlotOneColors.Hairline,
    elevation: Dp = 0.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = shape,
        color = backgroundColor,
        border = BorderStroke(0.75.dp, borderColor),
        shadowElevation = elevation,
    ) {
        Column(content = content)
    }
}

@Composable
fun SubjectBadge(
    name: String,
    colorId: SubjectColorId,
    canceled: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val pal = colorId.palette()
    val bg = if (canceled) SlotOneColors.DangerSoft else pal.fill
    val fg = if (canceled) SlotOneColors.Danger else pal.onFill

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 44.dp, minHeight = 36.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = NitcSlots.getShortSubjectLabel(name),
            color = fg,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            letterSpacing = (-0.2).sp,
        )
    }
}

@Composable
fun StatusPill(
    text: String,
    bg: Color,
    fg: Color,
    border: Color = Color.Transparent,
    mono: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(bg)
            .then(
                if (border != Color.Transparent) Modifier.border(0.75.dp, border, CircleShape) else Modifier
            )
            .padding(horizontal = 9.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = fg,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = if (mono) FontFamily.Monospace else FontFamily.SansSerif,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun DiagonalHatchOverlay(
    color: Color = SlotOneColors.Danger.copy(alpha = 0.12f),
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.clipToBounds()) {
        val step = 11.dp.toPx()
        val width = size.width
        val height = size.height
        var x = -height
        while (x < width + height) {
            drawLine(
                color = color,
                start = Offset(x, height),
                end = Offset(x + height, 0f),
                strokeWidth = 1.5.dp.toPx(),
            )
            x += step
        }
    }
}

private data class NavTabMeta(
    val tab: NavTab,
    val icon: ImageVector,
    val label: String,
)

private val NAV_TABS = listOf(
    NavTabMeta(NavTab.TODAY, Icons.Rounded.Today, "Today"),
    NavTabMeta(NavTab.TASKS, Icons.Rounded.TaskAlt, "Tasks"),
    NavTabMeta(NavTab.TIMETABLE, Icons.Rounded.GridView, "Week"),
    NavTabMeta(NavTab.CALENDAR, Icons.Rounded.CalendarMonth, "Calendar"),
    NavTabMeta(NavTab.ATTENDANCE, Icons.AutoMirrored.Rounded.FactCheck, "Stats"),
)

/**
 * Clean, balanced 5-tab floating pill navigation dock with smooth spring indicator.
 */
@Composable
fun FloatingBottomDock(
    activeTab: NavTab,
    onSelectTab: (NavTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeIndex = NAV_TABS.indexOfFirst { it.tab == activeTab }.coerceAtLeast(0)
    val haptic = LocalHapticFeedback.current

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to Color.Transparent,
                        0.36f to SlotOneColors.Canvas.copy(alpha = 0.90f),
                        0.75f to SlotOneColors.Canvas,
                        1.0f to SlotOneColors.Canvas,
                    ),
                ),
            )
            .navigationBarsPadding()
            .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 12.dp),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
                .shadow(
                    elevation = if (SlotOneColors.dark) 0.dp else 10.dp,
                    shape = RoundedCornerShape(25.dp),
                    ambientColor = Color(0xFF0F172A).copy(alpha = 0.08f),
                    spotColor = Color(0xFF0F172A).copy(alpha = 0.12f),
                ),
            shape = RoundedCornerShape(25.dp),
            color = SlotOneColors.Surface,
            border = BorderStroke(0.75.dp, SlotOneColors.Hairline),
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp),
            ) {
                val slotWidth = maxWidth / NAV_TABS.size
                val indicatorOffset by animateDpAsState(
                    targetValue = slotWidth * activeIndex,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMedium,
                    ),
                    label = "dockIndicatorOffset",
                )

                Box(
                    modifier = Modifier
                        .offset(x = indicatorOffset)
                        .width(slotWidth)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(21.dp))
                        .background(if (SlotOneColors.dark) SlotOneColors.SurfaceMuted else SlotOneColors.AccentSoft),
                )

                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NAV_TABS.forEach { item ->
                        val selected = item.tab == activeTab
                        val tint by animateColorAsState(
                            targetValue = when {
                                SlotOneColors.dark && selected -> SlotOneColors.InkPrimary
                                SlotOneColors.dark -> SlotOneColors.InkMuted
                                selected -> SlotOneColors.Accent
                                else -> SlotOneColors.InkSecondary
                            },
                            label = "dockTint",
                        )

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(21.dp))
                                .semantics { this.selected = selected }
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                ) {
                                    if (!selected) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelectTab(item.tab)
                                    }
                                },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = tint,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = item.label,
                                color = tint,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AnimatedToastOverlay(
    toast: ToastMessage?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedContent(
        targetState = toast,
        transitionSpec = {
            (slideInVertically { it / 3 } + fadeIn()) togetherWith
                (slideOutVertically { it / 4 } + fadeOut())
        },
        label = "Confirmation",
        modifier = modifier,
    ) { message ->
        if (message != null) {
            val (icon, tint, bg) = when (message.tone) {
                ToastTone.SUCCESS -> Triple(Icons.Rounded.CheckCircle, SlotOneColors.Safe, SlotOneColors.SafeSoft)
                ToastTone.CANCEL -> Triple(Icons.Rounded.ErrorOutline, SlotOneColors.Danger, SlotOneColors.DangerSoft)
                ToastTone.EXTRA -> Triple(Icons.Rounded.CalendarMonth, SlotOneColors.Accent, SlotOneColors.AccentSoft)
                ToastTone.NEUTRAL -> Triple(Icons.Rounded.DateRange, SlotOneColors.InkSecondary, SlotOneColors.SurfaceMuted)
            }
            Surface(
                modifier = Modifier.padding(horizontal = 18.dp).fillMaxWidth()
                    .semantics { liveRegion = LiveRegionMode.Polite },
                shape = RoundedCornerShape(20.dp),
                color = SlotOneColors.Surface,
                shadowElevation = 8.dp,
                border = BorderStroke(1.dp, SlotOneColors.HairlineStrong),
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(Modifier.size(36.dp).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
                        Icon(icon, null, tint = tint, modifier = Modifier.size(21.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(message.title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                            color = SlotOneColors.InkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(message.body, fontSize = 12.sp, color = SlotOneColors.InkSecondary,
                            maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 16.sp)
                    }
                    if (message.undo != null) {
                        androidx.compose.material3.TextButton(onClick = { onDismiss(); message.undo.invoke() }) {
                            Text("Undo", color = SlotOneColors.Accent, fontWeight = FontWeight.SemiBold)
                        }
                    } else {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, "Dismiss", tint = SlotOneColors.InkSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}
