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
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.ErrorOutline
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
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
import com.nitc.slotone.ui.theme.Newsreader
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
    val resolvedBorder = when {
        borderColor != Color.Transparent -> borderColor
        elevated -> SlotOneColors.HairlineStrong
        else -> Color.Transparent
    }
    Surface(
        modifier = modifier,
        shape = shape,
        color = backgroundColor,
        border = if (resolvedBorder == Color.Transparent) null else BorderStroke(1.dp, resolvedBorder),
        shadowElevation = elevation,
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

private val NAV_TABS = listOf(
    NavTab.TODAY to "Today",
    NavTab.CALENDAR to "Planner",
    NavTab.TIMETABLE to "Week",
    NavTab.ATTENDANCE to "Stats",
    NavTab.TOOLS to "Tools",
)

@Composable
private fun DockIcon(tab: NavTab, active: Boolean, tint: Color, dayOfMonth: Int) {
    val strokeWidth = if (active) 1.85f else 1.65f
    Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(22.dp)) {
            scale(size.width / 24f, pivot = Offset.Zero) {
                val pen = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
                fun line(x: Float, y: Float, x2: Float, y2: Float) =
                    drawLine(tint, Offset(x, y), Offset(x2, y2), strokeWidth, StrokeCap.Round)
                when (tab) {
                    NavTab.TODAY -> {
                        drawCircle(tint, 4.6f, Offset(12f, 12f), style = pen)
                        repeat(8) { i ->
                            rotate(i * 45f, Offset(12f, 12f)) {
                                line(12f, 2.2f, 12f, 4.4f)
                            }
                        }
                    }
                    NavTab.CALENDAR -> {
                        drawRoundRect(tint, Offset(3.2f, 4.2f), Size(17.6f, 16.6f), CornerRadius(3.5f), style = pen)
                        line(3.6f, 8.6f, 20.4f, 8.6f)
                        line(8f, 2.2f, 8f, 5.4f)
                        line(16f, 2.2f, 16f, 5.4f)
                    }
                    NavTab.TIMETABLE -> repeat(4) { i ->
                        val origin = Offset(3.4f + (i % 2) * 10.2f, 3.4f + (i / 2) * 10.2f)
                        drawRoundRect(tint, origin, Size(7f, 7f), CornerRadius(1.8f), style = pen)
                    }
                    NavTab.ATTENDANCE -> repeat(3) { i ->
                        val height = 6.2f + i * 4.8f
                        val origin = Offset(3.6f + i * 6.4f, 20.2f - height)
                        drawRoundRect(tint, origin, Size(4f, height), CornerRadius(1.4f), style = pen)
                    }
                    NavTab.TOOLS -> {
                        drawCircle(tint, 9f, Offset(12f, 12f), style = pen)
                        val needle = Path().apply {
                            moveTo(16.2f, 7.8f)
                            lineTo(13.6f, 13.6f)
                            lineTo(7.8f, 16.2f)
                            lineTo(10.4f, 10.4f)
                            close()
                        }
                        drawPath(needle, tint, style = pen)
                    }
                }
            }
        }
        if (tab == NavTab.CALENDAR) {
            // The day numeral stays optically locked to the calendar icon outline.
            val typeSize = with(LocalDensity.current) { 9.dp.toSp() }
            Text(
                text = dayOfMonth.toString(),
                modifier = Modifier.offset(y = 2.5.dp),
                color = tint,
                fontSize = typeSize,
                lineHeight = typeSize,
                fontWeight = FontWeight.Bold,
                style = TextStyle(fontFeatureSettings = "tnum"),
            )
        }
    }
}

@Composable
fun BottomNavigation(
    activeTab: NavTab,
    dayOfMonth: Int,
    onSelectTab: (NavTab) -> Unit,
    calendarBadgeCount: Int = 0,
    modifier: Modifier = Modifier,
) {
    val c = SlotOneColors
    val activeIndex = NAV_TABS.indexOfFirst { it.first == activeTab }
    val slide = animateFloatAsState(
        targetValue = activeIndex.coerceAtLeast(0).toFloat(),
        animationSpec = SlotOneMotion.Travel,
        label = "BottomNavigationMark",
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(c.Surface)
            .drawWithCache {
                val hairlinePx = 1.dp.toPx()
                val markHeightPx = 2.dp.toPx()
                val count = NAV_TABS.size
                val rtl = layoutDirection == LayoutDirection.Rtl
                onDrawWithContent {
                    drawContent()
                    drawLine(
                        color = c.Hairline,
                        start = Offset(0f, hairlinePx / 2f),
                        end = Offset(size.width, hairlinePx / 2f),
                        strokeWidth = hairlinePx,
                    )
                    if (activeIndex in 0 until count) {
                        val segmentWidth = size.width / count
                        val markWidth = (segmentWidth * 0.48f).coerceAtMost(36.dp.toPx())
                        val pos = if (rtl) count - 1f - slide.value else slide.value
                        val markLeft = pos * segmentWidth + (segmentWidth - markWidth) / 2f
                        drawRect(
                            color = c.Accent,
                            topLeft = Offset(markLeft, 0f),
                            size = Size(markWidth, markHeightPx),
                        )
                    }
                }
            }
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup(),
        ) {
            NAV_TABS.forEach { (tab, label) ->
                val active = activeTab == tab
                val tint = if (active) c.Accent else c.InkMuted
                val hasDueBadge = tab == NavTab.CALENDAR && calendarBadgeCount > 0
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .semantics(mergeDescendants = true) {
                            selected = active
                            if (hasDueBadge) {
                                contentDescription = "$label, $calendarBadgeCount due"
                            }
                        }
                        .clickable(role = Role.Tab) { onSelectTab(tab) }
                        .heightIn(min = 56.dp)
                        .padding(top = 8.dp, bottom = 6.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        DockIcon(tab, active, tint, dayOfMonth)
                        if (hasDueBadge) {
                            Text(
                                text = if (calendarBadgeCount > 9) "9+" else calendarBadgeCount.toString(),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 10.dp, y = (-5).dp)
                                    .background(c.DangerSoft, CircleShape)
                                    .border(0.75.dp, c.DangerBorder, CircleShape)
                                    .padding(horizontal = 4.dp, vertical = 0.5.dp),
                                color = c.Danger,
                                fontSize = 9.5.sp,
                                lineHeight = 12.sp,
                                fontWeight = FontWeight.Bold,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = label,
                        color = tint,
                        fontSize = 12.sp,
                        lineHeight = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    )
                }
            }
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
    val count = items.size
    val slide = animateFloatAsState(
        targetValue = selectedIndex.coerceIn(0, (count - 1).coerceAtLeast(0)).toFloat(),
        animationSpec = SlotOneMotion.Travel,
        label = "SectionTabUnderline",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .selectableGroup()
            .drawWithCache {
                val hairlinePx = 1.dp.toPx()
                val underlinePx = 2.dp.toPx()
                val rtl = layoutDirection == LayoutDirection.Rtl
                onDrawBehind {
                    drawLine(
                        color = c.Hairline,
                        start = Offset(0f, size.height - hairlinePx / 2f),
                        end = Offset(size.width, size.height - hairlinePx / 2f),
                        strokeWidth = hairlinePx,
                    )
                    if (count > 0 && selectedIndex in 0 until count) {
                        val segmentWidth = size.width / count
                        val pos = if (rtl) count - 1f - slide.value else slide.value
                        drawRect(
                            color = c.Accent,
                            topLeft = Offset(pos * segmentWidth, size.height - hairlinePx - underlinePx),
                            size = Size(segmentWidth, underlinePx),
                        )
                    }
                }
            },
    ) {
        items.forEachIndexed { index, label ->
            val active = index == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .semantics { selected = active }
                    .clickable(role = Role.Tab) { onSelect(index) }
                    .heightIn(min = 46.dp)
                    .padding(horizontal = 4.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = if (active) c.InkPrimary else c.InkMuted,
                        fontSize = 14.sp,
                        lineHeight = 18.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    ),
                    autoSize = TextAutoSize.StepBased(11.sp, 14.sp, 1.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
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

@Suppress("UNUSED_PARAMETER")
@Composable
fun EmptyStatePlate(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    ctaLabel: String? = null,
    onCta: (() -> Unit)? = null,
    artwork: Int? = null,
    illustration: (@Composable () -> Unit)? = null,
) {
    val c = SlotOneColors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = title,
            fontFamily = Newsreader,
            fontWeight = FontWeight.Medium,
            fontSize = 24.sp,
            lineHeight = 30.sp,
            letterSpacing = (-0.4).sp,
            color = c.InkPrimary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            lineHeight = 21.sp,
            color = c.InkMuted,
            textAlign = TextAlign.Center,
        )
        if (ctaLabel != null && onCta != null) {
            Spacer(Modifier.height(20.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(c.Action)
                    .clickable(role = Role.Button, onClick = onCta)
                    .heightIn(min = 44.dp)
                    .padding(horizontal = 20.dp, vertical = 11.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = ctaLabel,
                    color = c.OnAction,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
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
                    .padding(horizontal = 20.dp)
                    .fillMaxWidth()
                    .semantics { liveRegion = LiveRegionMode.Polite },
                shape = RoundedCornerShape(12.dp),
                borderColor = SlotOneColors.HairlineStrong,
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
