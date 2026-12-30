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
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GridView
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
import androidx.compose.ui.draw.scale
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
 * Lightweight zero-jank click modifier with optional crisp haptic tap
 * (avoids per-item `composed { animateFloatAsState }` overhead).
 */
@Composable
fun Modifier.bounceClick(
    enabled: Boolean = true,
    pressedScale: Float = 0.96f,
    haptic: Boolean = false,
    onClick: () -> Unit,
): Modifier {
    if (!haptic) {
        return this.clickable(enabled = enabled, onClick = onClick)
    }
    val feedback = LocalHapticFeedback.current
    return this.clickable(enabled = enabled) {
        feedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onClick()
    }
}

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
    elevation: Dp = if (SlotOneColors.dark) 0.dp else 1.5.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shadowMod = if (elevation > 0.dp && !SlotOneColors.dark) {
        Modifier.shadow(
            elevation = elevation,
            shape = shape,
            ambientColor = SlotOneColors.CardShadow.copy(alpha = 0.06f),
            spotColor = SlotOneColors.CardShadow.copy(alpha = 0.10f),
        )
    } else {
        Modifier
    }
    Surface(
        modifier = modifier.then(shadowMod),
        shape = shape,
        color = backgroundColor,
        border = BorderStroke(0.75.dp, borderColor),
        shadowElevation = 0.dp,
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
    NavTabMeta(NavTab.CALENDAR, Icons.Rounded.CalendarMonth, "Calendar"),
    NavTabMeta(NavTab.TIMETABLE, Icons.Rounded.GridView, "Week"),
    NavTabMeta(NavTab.ATTENDANCE, Icons.AutoMirrored.Rounded.FactCheck, "Stats"),
)

/**
 * Spacious 4-tab floating pill navigation dock with smooth spring-sliding indicator
 * and optional badge count on the unified Calendar tab.
 */
@Composable
fun FloatingBottomDock(
    activeTab: NavTab,
    onSelectTab: (NavTab) -> Unit,
    calendarBadgeCount: Int = 0,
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
            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 12.dp),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
                .shadow(
                    elevation = if (SlotOneColors.dark) 0.dp else 10.dp,
                    shape = RoundedCornerShape(25.dp),
                    ambientColor = SlotOneColors.CardShadow.copy(alpha = 0.08f),
                    spotColor = SlotOneColors.CardShadow.copy(alpha = 0.12f),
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
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = null,
                                    tint = tint,
                                    modifier = Modifier.size(22.dp),
                                )
                                if (item.tab == NavTab.CALENDAR && calendarBadgeCount > 0) {
                                    val badgeText = if (calendarBadgeCount > 9) "9+" else calendarBadgeCount.toString()
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .offset(x = 8.dp, y = (-4).dp)
                                            .defaultMinSize(minWidth = 15.dp, minHeight = 15.dp)
                                            .clip(CircleShape)
                                            .background(SlotOneColors.Danger)
                                            .border(1.25.dp, SlotOneColors.Surface, CircleShape)
                                            .padding(horizontal = 3.5.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = badgeText,
                                            color = Color.White,
                                            fontSize = 8.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            lineHeight = 10.sp,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = item.label,
                                color = tint,
                                fontSize = 11.5.sp,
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

/**
 * Smooth spring-gliding segmented pill control inside a muted track with haptic feedback.
 */
@Composable
fun SegmentedPillBar(
    items: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    val safeIndex = selectedIndex.coerceIn(0, items.lastIndex)
    val haptic = LocalHapticFeedback.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(SlotOneColors.SurfaceMuted)
            .border(0.75.dp, SlotOneColors.Hairline, RoundedCornerShape(15.dp))
            .padding(3.dp),
    ) {
        val segmentWidth = maxWidth / items.size
        val pillOffset by animateDpAsState(
            targetValue = segmentWidth * safeIndex,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMedium,
            ),
            label = "segmentedPillOffset",
        )

        Box(
            modifier = Modifier
                .offset(x = pillOffset)
                .width(segmentWidth)
                .fillMaxHeight()
                .then(
                    if (!SlotOneColors.dark) {
                        Modifier.shadow(
                            elevation = 2.dp,
                            shape = RoundedCornerShape(12.dp),
                            ambientColor = SlotOneColors.CardShadow.copy(alpha = 0.08f),
                            spotColor = SlotOneColors.CardShadow.copy(alpha = 0.12f),
                        )
                    } else {
                        Modifier
                    }
                )
                .clip(RoundedCornerShape(12.dp))
                .background(if (SlotOneColors.dark) SlotOneColors.Selection else SlotOneColors.Surface),
        )

        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { index, label ->
                val isSelected = index == safeIndex
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) SlotOneColors.InkPrimary else SlotOneColors.InkMuted,
                    label = "segmentedLabelColor",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(12.dp))
                        .semantics { this.selected = isSelected }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            if (!isSelected) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(index)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        color = textColor,
                        fontSize = 12.5.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Things-3-inspired tactile circular checkbox with spring pop fill, crisp check icon,
 * and subtle haptic confirmation.
 */
@Composable
fun TactileCheckbox(
    checked: Boolean,
    highPriority: Boolean = false,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val fill by animateColorAsState(
        targetValue = when {
            checked -> SlotOneColors.Safe
            highPriority -> SlotOneColors.DangerSoft
            else -> Color.Transparent
        },
        label = "checkboxFill",
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            checked -> SlotOneColors.Safe
            highPriority -> SlotOneColors.Danger
            else -> SlotOneColors.HairlineStrong
        },
        label = "checkboxBorder",
    )
    val checkScale by animateFloatAsState(
        targetValue = if (checked) 1f else 0.01f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "checkboxScale",
    )

    Box(
        modifier = modifier
            .size(32.dp)
            .clip(CircleShape)
            .clickable(
                role = Role.Checkbox,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onToggle()
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(fill)
                .border(if (checked) 0.dp else 1.75.dp, borderColor, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Completed",
                    tint = Color.White,
                    modifier = Modifier
                        .size(14.dp)
                        .scale(checkScale),
                )
            }
        }
    }
}

/**
 * Editorial section eyebrow header with uppercase tracked kicker, crisp title, and optional trailing action.
 */
@Composable
fun SectionEyebrow(
    kicker: String,
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = kicker.uppercase(),
                color = SlotOneColors.InkMuted,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = title,
                color = SlotOneColors.InkPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.3).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(12.dp))
            trailing()
        }
    }
}

/**
 * Calm gallery-light empty state card with soft circular icon badge, title, subtitle, and optional CTA pill.
 */
@Composable
fun EmptyStatePlate(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    ctaLabel: String? = null,
    onCta: (() -> Unit)? = null,
) {
    SurfaceCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(SlotOneColors.AccentSoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = SlotOneColors.Accent,
                    modifier = Modifier.size(23.dp),
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                color = SlotOneColors.InkPrimary,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                letterSpacing = (-0.2).sp,
            )
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = subtitle,
                color = SlotOneColors.InkSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                textAlign = TextAlign.Center,
            )
            if (!ctaLabel.isNullOrBlank() && onCta != null) {
                Spacer(modifier = Modifier.height(16.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(SlotOneColors.Action)
                        .bounceClick(haptic = true, onClick = onCta)
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = ctaLabel,
                        color = SlotOneColors.OnAction,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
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
