package com.nitc.slotone.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.WbSunny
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nitc.slotone.R
import com.nitc.slotone.data.NitcSlots
import com.nitc.slotone.model.SubjectColorId
import com.nitc.slotone.ui.theme.SlotOneColors
import com.nitc.slotone.ui.theme.palette
import com.nitc.slotone.viewmodel.NavTab
import com.nitc.slotone.viewmodel.ToastMessage
import com.nitc.slotone.viewmodel.ToastTone
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Centralized 60/120fps spring and timing specifications for SlotOne.
 */
object SlotOneMotion {
    val Press = spring<Float>(dampingRatio = 0.86f, stiffness = 1100f)
    val Select = spring<Float>(dampingRatio = 0.78f, stiffness = 620f)
    val Travel = spring<Float>(dampingRatio = 0.88f, stiffness = 420f)
    val Settle = spring<Float>(dampingRatio = 1.0f, stiffness = 350f)
    val Bouncy = spring<Float>(dampingRatio = 0.68f, stiffness = 850f)
    val TravelDp = spring<Dp>(dampingRatio = 0.88f, stiffness = 420f)
    val SelectDp = spring<Dp>(dampingRatio = 0.72f, stiffness = 700f)
    const val FastMs = 180
    const val MediumMs = 280
}

/**
 * Zero-recomposition Modifier.Node indication providing tactile spring press scale
 * on PressInteraction without composed{} overhead or scroll gesture conflicts.
 */
data class PressScaleIndication(
    val pressedScale: Float = 0.96f,
) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        PressScaleNode(interactionSource, pressedScale)
}

private class PressScaleNode(
    private val interactionSource: InteractionSource,
    private val pressedScale: Float,
) : Modifier.Node(), DrawModifierNode {
    private val scaleAnim = Animatable(1f)

    override fun onAttach() {
        coroutineScope.launch {
            interactionSource.interactions.collectLatest { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> {
                        scaleAnim.animateTo(pressedScale, SlotOneMotion.Press)
                    }
                    is PressInteraction.Release,
                    is PressInteraction.Cancel,
                    -> {
                        scaleAnim.animateTo(1f, SlotOneMotion.Select)
                    }
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        val currentScale = scaleAnim.value
        if (currentScale == 1f) {
            drawContent()
        } else {
            scale(scaleX = currentScale, scaleY = currentScale) {
                this@draw.drawContent()
            }
        }
    }
}

/**
 * Lightweight 60/120fps tactile click modifier backed by PressScaleIndication (Modifier.Node).
 */
@Composable
fun Modifier.bounceClick(
    enabled: Boolean = true,
    pressedScale: Float = 0.96f,
    haptic: Boolean = false,
    onClick: () -> Unit,
): Modifier {
    val indication = remember(pressedScale) { PressScaleIndication(pressedScale) }
    if (!haptic) {
        return this.clickable(
            interactionSource = null,
            indication = indication,
            enabled = enabled,
            onClick = onClick,
        )
    }
    val feedback = LocalHapticFeedback.current
    return this.clickable(
        interactionSource = null,
        indication = indication,
        enabled = enabled,
    ) {
        feedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onClick()
    }
}

// Crop the adaptive icon's safe zone so the two marks always share one vector.
@Composable
fun BrandMark(size: Dp = 26.dp) {
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.requiredSize(size * (108f / 42f)))
    }
}

@Composable
fun SurfaceCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(18.dp),
    backgroundColor: Color = SlotOneColors.Surface,
    borderColor: Color = SlotOneColors.Hairline,
    elevation: Dp = 0.dp,
    elevated: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = shape,
        color = backgroundColor,
        border = if (borderColor == Color.Transparent) null else BorderStroke(1.dp, borderColor),
        shadowElevation = if (elevated) 2.dp else elevation,
    ) { Column(content = content) }
}

@Composable
fun LivePulseDot(
    color: Color = SlotOneColors.Safe,
    size: Dp = 8.dp,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "livePulse")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "livePulsePhase",
    )

    Canvas(modifier = modifier.size(size * 2.1f)) {
        val coreRadius = (size.toPx() / 2f)
        val haloRadius = coreRadius * (1.35f + 0.65f * progress)
        val haloAlpha = 0.30f - 0.16f * progress
        drawCircle(
            color = color.copy(alpha = haloAlpha),
            radius = haloRadius,
        )
        drawCircle(
            color = color,
            radius = coreRadius,
        )
    }
}

/**
 * Smooth vertical-rolling tabular text for live percentages, countdowns, and numeric badges.
 */
@Composable
fun AnimatedCounterText(
    text: String,
    color: Color = SlotOneColors.InkPrimary,
    fontSize: TextUnit = 16.sp,
    fontWeight: FontWeight = FontWeight.Bold,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    modifier: Modifier = Modifier,
) {
    AnimatedContent(
        targetState = text,
        transitionSpec = {
            (slideInVertically(tween(160)) { it / 2 } + fadeIn(tween(160))) togetherWith
                (slideOutVertically(tween(140)) { -it / 2 } + fadeOut(tween(140))) using
                SizeTransform(clip = false)
        },
        label = "animatedCounterText",
        modifier = modifier,
    ) { value ->
        Text(
            text = value,
            color = color,
            fontSize = fontSize,
            fontWeight = fontWeight,
            fontFamily = fontFamily,
            letterSpacing = letterSpacing,
            style = TextStyle(fontFeatureSettings = "tnum"),
            maxLines = 1,
            softWrap = false,
        )
    }
}

/**
 * Smoothly animated rounded progress bar with optional luminous leading-edge highlight.
 */
@Composable
fun AnimatedProgressBar(
    progress: Float,
    color: Color = SlotOneColors.Accent,
    trackColor: Color = SlotOneColors.SurfaceMuted,
    height: Dp = 6.dp,
    glow: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val clamped = progress.coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = clamped,
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "animatedProgressBar",
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
    ) {
        val radius = CornerRadius(size.height / 2f, size.height / 2f)
        drawRoundRect(
            color = trackColor,
            size = size,
            cornerRadius = radius,
        )
        val fillWidth = (size.width * animatedProgress).coerceIn(0f, size.width)
        if (fillWidth > 0.5f) {
            drawRoundRect(
                color = color,
                size = Size(fillWidth, size.height),
                cornerRadius = radius,
            )
            if (glow && fillWidth >= size.height) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.55f),
                    radius = size.height * 0.34f,
                    center = Offset(fillWidth - size.height * 0.45f, size.height / 2f),
                )
            }
        }
    }
}

/**
 * Signature Instrument — NITC 65-Instructional-Day Semester Arc.
 * Renders 13 crisp 5-day academic week segments using drawWithCache so semester progress
 * is immediately readable at a glance without clutter.
 */
@Composable
fun SemesterArcBar(
    currentDay: Int,
    totalDays: Int = 65,
    activeColor: Color = SlotOneColors.Accent,
    trackColor: Color = SlotOneColors.SurfaceMuted,
    currentColor: Color = SlotOneColors.Safe,
    height: Dp = 6.dp,
    modifier: Modifier = Modifier,
) {
    val safeTotal = totalDays.coerceAtLeast(1)
    val safeCurrent = currentDay.coerceIn(0, safeTotal)
    val animatedDays by animateFloatAsState(
        targetValue = safeCurrent.toFloat(),
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "semesterArcDays",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .drawWithCache {
                val segmentCount = (safeTotal / 5).coerceAtLeast(1)
                val gapPx = 3.dp.toPx()
                val totalGap = gapPx * (segmentCount - 1)
                val segWidth = ((size.width - totalGap) / segmentCount).coerceAtLeast(2f)
                val radius = CornerRadius(size.height / 2f, size.height / 2f)

                onDrawBehind {
                    val daysPerSeg = safeTotal.toFloat() / segmentCount
                    for (i in 0 until segmentCount) {
                        val x = i * (segWidth + gapPx)
                        val segStart = i * daysPerSeg
                        val segEnd = (i + 1) * daysPerSeg
                        val fraction = ((animatedDays - segStart) / daysPerSeg).coerceIn(0f, 1f)

                        drawRoundRect(
                            color = trackColor,
                            topLeft = Offset(x, 0f),
                            size = Size(segWidth, size.height),
                            cornerRadius = radius,
                        )
                        if (fraction > 0f) {
                            val isCurrentSeg = animatedDays > segStart && animatedDays <= segEnd
                            drawRoundRect(
                                color = if (isCurrentSeg && fraction < 1f) currentColor else activeColor,
                                topLeft = Offset(x, 0f),
                                size = Size((segWidth * fraction).coerceAtLeast(size.height * 0.5f).coerceAtMost(segWidth), size.height),
                                cornerRadius = radius,
                            )
                        }
                    }
                }
            },
    )
}

/**
 * Refined drag handle for all ModalBottomSheets across SlotOne.
 */
@Composable
fun SheetDragHandle(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .width(38.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(SlotOneColors.HairlineStrong),
        )
    }
}

/**
 * Unified modal sheet header with optional leading badge, crisp title/subtitle, and framed close pill.
 */
@Composable
fun SheetHeaderBar(
    title: String,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (leading != null) {
                leading()
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.3).sp,
                    color = SlotOneColors.InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        fontSize = 12.sp,
                        color = SlotOneColors.InkMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(SlotOneColors.SurfaceMuted)

                .bounceClick(haptic = true, onClick = onClose),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Close",
                tint = SlotOneColors.InkSecondary,
                modifier = Modifier.size(18.dp),
            )
        }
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
    val border = if (canceled) SlotOneColors.DangerBorder else pal.border

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 44.dp, minHeight = 36.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(bg)
            .border(0.75.dp, border, RoundedCornerShape(11.dp))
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
            .then(if (bg == Color.Transparent && border != Color.Transparent) Modifier.border(1.dp, border, CircleShape) else Modifier)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = fg,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = if (mono) FontFamily.Monospace else com.nitc.slotone.ui.theme.DmSans,
            style = if (mono) TextStyle(fontFeatureSettings = "tnum") else TextStyle.Default,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun DiagonalHatchOverlay(
    color: Color = SlotOneColors.Danger.copy(alpha = 0.14f),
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
    NavTabMeta(NavTab.TODAY, Icons.Outlined.WbSunny, "Today"),
    NavTabMeta(NavTab.CALENDAR, Icons.Outlined.DateRange, "Planner"),
    NavTabMeta(NavTab.TIMETABLE, Icons.Outlined.GridView, "Week"),
    NavTabMeta(NavTab.ATTENDANCE, Icons.Outlined.BarChart, "Stats"),
    NavTabMeta(NavTab.TOOLS, Icons.Outlined.Explore, "Tools"),
)

@Composable
fun BottomNavigation(
    activeTab: NavTab,
    onSelectTab: (NavTab) -> Unit,
    calendarBadgeCount: Int = 0,
    modifier: Modifier = Modifier,
) {
    val c = SlotOneColors
    val dock = RoundedCornerShape(28.dp)
    Column(
        modifier.fillMaxWidth()
            .navigationBarsPadding().padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 6.dp),
    ) {
        Surface(shape = dock, color = c.Surface, border = BorderStroke(1.dp, c.Hairline),
            shadowElevation = if (c.dark) 0.dp else 1.dp) {
            Row(Modifier.fillMaxWidth().padding(5.dp).selectableGroup()
                .selectionTrack(NAV_TABS.indexOfFirst { it.tab == activeTab }, NAV_TABS.size, c.TabFill, 22.dp)) {
                NAV_TABS.forEach { item ->
                    val active = activeTab == item.tab
                    val tint = if (active) c.TabInk else c.InkMuted
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(22.dp))
                            .semantics { selected = active }
                            .clickable(role = Role.Tab) { onSelectTab(item.tab) }
                            .heightIn(min = 56.dp).padding(vertical = 5.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box {
                            Icon(item.icon, null, Modifier.size(23.dp), tint = tint)
                            if (item.tab == NavTab.CALENDAR && calendarBadgeCount > 0) {
                                Text(
                                    if (calendarBadgeCount > 9) "9+" else calendarBadgeCount.toString(),
                                    Modifier.align(Alignment.TopEnd).offset(10.dp, (-4).dp)
                                        .background(c.Danger, CircleShape).padding(horizontal = 4.dp),
                                    color = c.OnDanger, fontSize = 10.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(item.label, color = tint, fontSize = 11.5.sp, lineHeight = 15.sp, maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
                    }
                }
            }
        }
    }
}

// One moving background per control. Read its position during drawing to avoid recomposing pages.
@Composable
private fun Modifier.selectionTrack(index: Int, count: Int, fill: Color, corner: Dp): Modifier {
    if (index !in 0 until count) return this
    val position = animateFloatAsState(index.toFloat(), SlotOneMotion.Travel, label = "Selected tab")
    return drawWithCache {
        val width = size.width / count
        val radius = CornerRadius(corner.toPx())
        val rtl = layoutDirection == LayoutDirection.Rtl
        onDrawBehind {
            val x = if (rtl) count - 1f - position.value else position.value
            drawRoundRect(fill, Offset(x * width, 0f), Size(width, size.height), radius)
        }
    }
}

@Composable
fun SectionTabs(
    items: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = SlotOneColors
    Row(
        modifier.fillMaxWidth().selectableGroup().clip(RoundedCornerShape(17.dp))
            .background(c.SurfaceSubtle).padding(4.dp)
            .selectionTrack(selectedIndex, items.size, if (c.dark) c.TabFill else c.Surface, 13.dp),
    ) {
        items.forEachIndexed { index, label ->
            val active = index == selectedIndex
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(13.dp))
                    .semantics { selected = active }.clickable(role = Role.Tab) { onSelect(index) }
                    .heightIn(min = 40.dp).padding(vertical = 5.dp),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    label, Modifier.padding(horizontal = 4.dp),
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = if (active) c.TabInk else c.InkMuted,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    ),
                    autoSize = TextAutoSize.StepBased(10.sp, 14.sp, 1.sp),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Things-3-inspired tactile circular checkbox with spring pop fill, high-contrast check icon,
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
        animationSpec = tween(SlotOneMotion.FastMs),
        label = "checkboxFill",
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            checked -> SlotOneColors.Safe
            highPriority -> SlotOneColors.Danger
            else -> SlotOneColors.HairlineStrong
        },
        animationSpec = tween(SlotOneMotion.FastMs),
        label = "checkboxBorder",
    )
    val checkScale by animateFloatAsState(
        targetValue = if (checked) 1f else 0.01f,
        animationSpec = SlotOneMotion.Bouncy,
        label = "checkboxScale",
    )

    Box(
        modifier = modifier
            .size(36.dp)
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
                    tint = SlotOneColors.OnSafe,
                    modifier = Modifier
                        .size(14.dp)
                        .scale(checkScale),
                )
            }
        }
    }
}

@Composable
fun EmptyStatePlate(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    ctaLabel: String? = null,
    onCta: (() -> Unit)? = null,
    artwork: Int? = null,
) {
    Column(modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        if (artwork != null) {
            Image(painterResource(artwork), null, Modifier.fillMaxWidth().height(124.dp))
        } else {
            Icon(icon, null, Modifier.size(32.dp), tint = SlotOneColors.Accent)
        }
        Spacer(Modifier.height(12.dp))
        Text(title, fontSize = 21.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(subtitle, fontSize = 14.sp, lineHeight = 21.sp,
            textAlign = TextAlign.Center, color = SlotOneColors.InkMuted)
        if (ctaLabel != null && onCta != null) {
            Spacer(Modifier.height(18.dp))
            Text(ctaLabel, Modifier.clip(CircleShape).background(SlotOneColors.Action)
                .bounceClick(onClick = onCta).padding(horizontal = 22.dp, vertical = 13.dp),
                color = SlotOneColors.OnAction, fontSize = 15.sp, fontWeight = FontWeight.Bold)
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
            (slideInVertically(tween(220)) { it / 3 } + fadeIn(tween(180))) togetherWith
                (slideOutVertically(tween(180)) { it / 4 } + fadeOut(tween(150)))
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
            SurfaceCard(
                modifier = Modifier
                    .padding(horizontal = 18.dp)
                    .fillMaxWidth()
                    .semantics { liveRegion = LiveRegionMode.Polite },
                shape = RoundedCornerShape(20.dp),
                elevated = true,
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(bg),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = message.title,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SlotOneColors.InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = message.body,
                            fontSize = 12.sp,
                            color = SlotOneColors.InkSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = 16.sp,
                        )
                    }
                    if (message.undo != null) {
                        TextButton(onClick = { onDismiss(); message.undo.invoke() }) {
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
