package com.nitc.slotone.ui.screens

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LocalMall
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle as ComposeTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.nitc.slotone.engine.CampusToolsEngine
import com.nitc.slotone.model.BusTripStatus
import com.nitc.slotone.model.CraveboxItem
import com.nitc.slotone.model.CraveboxMachine
import com.nitc.slotone.model.LaundryMachine
import com.nitc.slotone.model.LaundryTimerState
import com.nitc.slotone.model.MealTimeState
import com.nitc.slotone.model.MessAlternative
import com.nitc.slotone.model.ResolvedBusTrip
import com.nitc.slotone.model.ResolvedMessMeal
import com.nitc.slotone.ui.components.currentMinute
import com.nitc.slotone.ui.theme.SlotOneColors
import com.nitc.slotone.viewmodel.CampusToolTab
import com.nitc.slotone.viewmodel.CampusToolsUiState
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ToolsScreen(
    state: CampusToolsUiState,
    preferredBusStop: String,
    preferredMessCode: String,
    preferredCraveboxId: String,
    preferredLaundryLocation: String,
    onSelectTool: (CampusToolTab) -> Unit,
    onSelectBusStop: (String) -> Unit,
    onOpenMessPicker: () -> Unit,
    onSelectCraveboxMachine: (String) -> Unit,
    onSelectLaundryLocation: (String) -> Unit,
    onRefreshLaundry: () -> Unit,
    onStartLaundryTimer: (String, Int) -> Unit,
    onExtendLaundryTimer: () -> Unit,
    onClearLaundryTimer: () -> Unit,
    onWatchStock: suspend (CraveboxMachine, Boolean) -> Unit,
    onUpdateMachinePin: (String, String) -> Unit,
    onCopiedVpin: (String) -> Unit,
    onToggleFavoriteDish: (String) -> Unit = {},
) {
    val localTime = currentMinute()
    val clock = remember(localTime) {
        localTime.atZone(ZoneId.systemDefault()).withZoneSameInstant(ZoneId.of("Asia/Kolkata"))
    }
    val today = clock.toLocalDate()
    val nowMinutes = clock.hour * 60 + clock.minute

    val toolTabs = remember { CampusToolTab.entries }
    val toolLabels = remember(toolTabs) { toolTabs.map { it.label } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SlotOneColors.Canvas),
    ) {
        ToolSectionTabs(
            items = toolLabels,
            selectedIndex = toolTabs.indexOf(state.activeTool).coerceAtLeast(0),
            onSelect = { idx -> toolTabs.getOrNull(idx)?.let(onSelectTool) },
        )

        when (state.activeTool) {
            CampusToolTab.BUS -> BusToolsContent(
                state = state,
                selectedStop = preferredBusStop,
                today = today,
                nowMinutes = nowMinutes,
                onSelectStop = onSelectBusStop,
            )

            CampusToolTab.MESS -> MessToolsContent(
                state = state,
                selectedMessCode = preferredMessCode,
                today = today,
                nowMinutes = nowMinutes,
                onOpenMessPicker = onOpenMessPicker,
                onToggleFavoriteDish = onToggleFavoriteDish,
            )

            CampusToolTab.LAUNDRY -> LaundryToolsContent(
                state = state,
                selectedLocation = preferredLaundryLocation,
                onSelectLocation = onSelectLaundryLocation,
                onRefresh = onRefreshLaundry,
                onStartTimer = onStartLaundryTimer,
                onExtendTimer = onExtendLaundryTimer,
                onClearTimer = onClearLaundryTimer,
            )

            CampusToolTab.CRAVEBOX -> CraveboxToolsContent(
                state = state,
                selectedMachineId = preferredCraveboxId,
                onSelectMachine = onSelectCraveboxMachine,
                onWatchStock = onWatchStock,
                onUpdateMachinePin = onUpdateMachinePin,
                onCopiedVpin = onCopiedVpin,
            )

            CampusToolTab.CAMPUS -> CampusEssentialsContent(
                today = today,
                nowMinutes = nowMinutes,
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Editorial Handbook Primitives
// ---------------------------------------------------------------------------

private val toolPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp)

private val ToolTabArrangement = object : Arrangement.Horizontal {
    override val spacing: Dp = 16.dp

    override fun Density.arrange(
        totalSize: Int,
        sizes: IntArray,
        layoutDirection: LayoutDirection,
        outPositions: IntArray,
    ) {
        if (sizes.isEmpty()) return
        val minGapPx = spacing.roundToPx()
        val contentWidth = sizes.sum()
        val gap = if (sizes.size > 1) {
            ((totalSize - contentWidth) / (sizes.size - 1)).coerceAtLeast(minGapPx)
        } else {
            0
        }
        if (layoutDirection == LayoutDirection.Ltr) {
            var x = 0
            sizes.forEachIndexed { index, size ->
                outPositions[index] = if (index == sizes.lastIndex && sizes.size > 1 && totalSize >= contentWidth + minGapPx * (sizes.size - 1)) {
                    totalSize - size
                } else {
                    x
                }
                x += size + gap
            }
        } else {
            val totalUsed = contentWidth + gap * (sizes.size - 1).coerceAtLeast(0)
            var x = maxOf(totalSize, totalUsed)
            sizes.forEachIndexed { index, size ->
                x -= size
                outPositions[index] = if (index == sizes.lastIndex && sizes.size > 1 && totalSize >= totalUsed) {
                    0
                } else {
                    x
                }
                x -= gap
            }
        }
    }
}

@Composable
private fun ToolSectionTabs(
    items: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = SlotOneColors
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val innerMinWidth = (maxWidth - 40.dp).coerceAtLeast(0.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .widthIn(min = innerMinWidth)
                .drawBehind {
                    val hairlinePx = 1.dp.toPx()
                    drawLine(
                        color = c.Hairline,
                        start = Offset(0f, size.height - hairlinePx / 2f),
                        end = Offset(size.width, size.height - hairlinePx / 2f),
                        strokeWidth = hairlinePx,
                    )
                }
                .selectableGroup(),
            horizontalArrangement = ToolTabArrangement,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { index, label ->
                val active = index == selectedIndex
                Box(
                    modifier = Modifier
                        .semantics { selected = active }
                        .clickable(role = Role.Tab) { onSelect(index) }
                        .heightIn(min = 46.dp)
                        .drawBehind {
                            if (active) {
                                val hairlinePx = 1.dp.toPx()
                                val underlinePx = 2.dp.toPx()
                                drawRect(
                                    color = c.Accent,
                                    topLeft = Offset(0f, size.height - hairlinePx - underlinePx),
                                    size = Size(size.width, underlinePx),
                                )
                            }
                        }
                        .padding(horizontal = 2.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        ),
                        color = if (active) c.InkPrimary else c.InkMuted,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun Rule(modifier: Modifier = Modifier) {
    HorizontalDivider(modifier = modifier, thickness = 1.dp, color = SlotOneColors.Hairline)
}

@Composable
private fun Kicker(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = SlotOneColors.InkMuted,
) {
    Text(
        text = text.uppercase(Locale.ENGLISH),
        modifier = modifier,
        style = MaterialTheme.typography.labelMedium.copy(
            fontSize = 11.sp,
            lineHeight = 14.sp,
            letterSpacing = 0.9.sp,
            fontWeight = FontWeight.SemiBold,
            fontFeatureSettings = "tnum",
        ),
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun Note(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = SlotOneColors.InkMuted,
    maxLines: Int = Int.MAX_VALUE,
) {
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.bodySmall.copy(
            fontSize = 13.sp,
            lineHeight = 18.sp,
            fontFeatureSettings = "tnum",
        ),
        color = color,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun SectionHeader(
    label: String,
    trailing: String? = null,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth().padding(top = 24.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Kicker(label)
            if (!trailing.isNullOrBlank()) {
                Text(
                    text = trailing,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 11.5.sp,
                        fontFeatureSettings = "tnum",
                    ),
                    color = SlotOneColors.InkMuted,
                )
            }
        }
        Rule()
    }
}

@Composable
private fun EditorialTitleHeader(
    kicker: String,
    title: String,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val c = SlotOneColors
    val baseStyle = MaterialTheme.typography.headlineLarge
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val chevronReservePx = if (onClick != null) with(density) { (22.dp + 4.dp).roundToPx() } else 0

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 18.dp, bottom = 14.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .then(
                    if (onClick != null) {
                        Modifier.clickable(role = Role.Button, onClick = onClick)
                    } else {
                        Modifier
                    },
                ),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Kicker(kicker)
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val textMaxWidthPx = (constraints.maxWidth - chevronReservePx).coerceAtLeast(0)
                val fittedStyle = remember(title, textMaxWidthPx, baseStyle, textMeasurer) {
                    fitDisplayTitleStyle(
                        title = title,
                        maxWidthPx = textMaxWidthPx,
                        baseStyle = baseStyle,
                        textMeasurer = textMeasurer,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = title,
                        modifier = Modifier.weight(1f, fill = false),
                        style = fittedStyle,
                        color = c.InkPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (onClick != null) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Change selection",
                            tint = c.InkMuted,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
        if (trailing != null) {
            trailing()
        }
    }
}

private fun fitDisplayTitleStyle(
    title: String,
    maxWidthPx: Int,
    baseStyle: ComposeTextStyle,
    textMeasurer: TextMeasurer,
): ComposeTextStyle {
    if (title.isEmpty() || maxWidthPx <= 0) return baseStyle
    val baseSp = baseStyle.fontSize.value
    if (baseSp <= 30f) return baseStyle
    val lineRatio = if (baseStyle.lineHeight.isSp) baseStyle.lineHeight.value / baseSp else 1.125f
    val letterRatio = if (baseStyle.letterSpacing.isSp) baseStyle.letterSpacing.value / baseSp else -0.02f
    val candidates = listOf(baseSp, 38f, 36f, 34f, 32f, 30f)
        .filter { it <= baseSp }
        .distinct()
    val chosenSp = candidates.firstOrNull { sizeSp ->
        val style = baseStyle.copy(
            fontSize = sizeSp.sp,
            lineHeight = (sizeSp * lineRatio).sp,
            letterSpacing = (sizeSp * letterRatio).sp,
        )
        textMeasurer.measure(
            text = title,
            style = style,
            maxLines = 1,
            softWrap = false,
        ).size.width <= maxWidthPx
    } ?: 30f
    return if (chosenSp == baseSp) {
        baseStyle
    } else {
        baseStyle.copy(
            fontSize = chosenSp.sp,
            lineHeight = (chosenSp * lineRatio).sp,
            letterSpacing = (chosenSp * letterRatio).sp,
        )
    }
}

@Composable
private fun EditorialDropdownHeader(
    kicker: String,
    selected: String,
    choices: List<String>,
    onSelect: (String) -> Unit,
    displayName: (String) -> String = { it },
    trailing: (@Composable () -> Unit)? = null,
) {
    var open by remember { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxWidth()) {
        EditorialTitleHeader(
            kicker = kicker,
            title = displayName(selected),
            onClick = { open = true },
            trailing = trailing,
        )
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            containerColor = SlotOneColors.SurfaceElevated,
        ) {
            choices.forEach { value ->
                val isSelected = value == selected
                DropdownMenuItem(
                    text = {
                        Text(
                            text = displayName(value),
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isSelected) SlotOneColors.Accent else SlotOneColors.InkPrimary,
                        )
                    },
                    onClick = {
                        open = false
                        onSelect(value)
                    },
                )
            }
        }
    }
}

@Composable
private fun RefreshAction(loading: Boolean, onClick: () -> Unit) {
    IconButton(enabled = !loading, onClick = onClick) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = SlotOneColors.Accent,
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = "Refresh",
                tint = SlotOneColors.InkSecondary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun SearchAction(open: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(
            imageVector = if (open) Icons.Rounded.Close else Icons.Outlined.Search,
            contentDescription = if (open) "Close search" else "Search",
            tint = if (open) SlotOneColors.Accent else SlotOneColors.InkPrimary,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun ExternalLinkAction(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = SlotOneColors.Accent,
        )
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
            contentDescription = null,
            tint = SlotOneColors.Accent,
            modifier = Modifier.size(14.dp),
        )
    }
}

@Composable
private fun InlineSearchField(
    query: String,
    hint: String,
    onQueryChange: (String) -> Unit,
) {
    val c = SlotOneColors
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
        shape = RoundedCornerShape(8.dp),
        placeholder = { Text(hint, color = c.InkMuted) },
        leadingIcon = { Icon(Icons.Outlined.Search, null, tint = c.InkMuted, modifier = Modifier.size(18.dp)) },
        trailingIcon = if (query.isNotEmpty()) {
            {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Rounded.Close, "Clear", tint = c.InkMuted, modifier = Modifier.size(16.dp))
                }
            }
        } else {
            null
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = c.Surface,
            unfocusedContainerColor = c.Surface,
            focusedBorderColor = c.Accent,
            unfocusedBorderColor = c.HairlineStrong,
            focusedTextColor = c.InkPrimary,
            unfocusedTextColor = c.InkPrimary,
        ),
    )
}

@Composable
private fun InlineFilterToggle(
    label: String,
    checked: Boolean,
    activeColor: Color = SlotOneColors.Accent,
    onCheckedChange: (Boolean) -> Unit,
    leading: (@Composable () -> Unit)? = null,
) {
    val c = SlotOneColors
    Row(
        modifier = Modifier
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onCheckedChange)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (leading != null) {
            leading()
        } else {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(if (checked) activeColor else c.HairlineStrong, CircleShape),
            )
        }
        Text(
            text = if (checked && leading != null) "$label ✓" else label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (checked) FontWeight.Bold else FontWeight.Medium,
            ),
            color = if (checked) activeColor else c.InkSecondary,
        )
    }
}

// ---------------------------------------------------------------------------
// 1. Bus — Printed Departure Board
// ---------------------------------------------------------------------------

@Composable
private fun BusToolsContent(
    state: CampusToolsUiState,
    selectedStop: String,
    today: LocalDate,
    nowMinutes: Int,
    onSelectStop: (String) -> Unit,
) {
    val stops = state.busDataset.stops
    val activeStop = remember(stops, selectedStop) {
        stops.firstOrNull { it.equals(selectedStop, ignoreCase = true) }
            ?: stops.firstOrNull()
            ?: "Mega Boys Hostel"
    }
    val (upcoming, earlier) = remember(state.busDataset, activeStop, nowMinutes) {
        CampusToolsEngine.resolveBusTrips(state.busDataset, activeStop, nowMinutes)
    }
    val serviceDay = CampusToolsEngine.serviceDate(today, upcoming.isNotEmpty())
    val sameDay = serviceDay == today
    val departures = remember(upcoming, earlier, sameDay) {
        if (sameDay) upcoming else earlier + upcoming
    }
    var showEarlier by remember(activeStop, today) { mutableStateOf(false) }
    val routeMeasurer = rememberTextMeasurer(cacheSize = 32)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = toolPadding,
    ) {
        item {
            EditorialDropdownHeader(
                kicker = "Boarding",
                selected = activeStop,
                choices = stops,
                onSelect = onSelectStop,
            )
            Rule()

            val next = departures.firstOrNull()
            if (next == null) {
                Note(
                    text = if (state.assetsLoaded) {
                        "No weekday service listed for this stop."
                    } else {
                        "Loading departures…"
                    },
                    modifier = Modifier.padding(top = 18.dp),
                )
            } else {
                val dayLabel = when (serviceDay) {
                    today -> "Today"
                    today.plusDays(1) -> "Tomorrow"
                    else -> serviceDay.dayOfWeek.getDisplayName(JavaTextStyle.FULL, Locale.ENGLISH)
                }
                NextDepartureBoard(
                    next = next,
                    sameDay = sameDay,
                    serviceDayLabel = dayLabel,
                    textMeasurer = routeMeasurer,
                )

                if (departures.size > 1) {
                    SectionHeader(
                        label = if (sameDay) "Later today" else "More departures · $dayLabel",
                        trailing = "${departures.size - 1} trips",
                    )
                }
            }
        }

        items(departures.drop(1)) { trip ->
            DepartureBoardRow(
                item = trip,
                showCountdown = sameDay,
                muted = false,
                textMeasurer = routeMeasurer,
            )
        }

        if (!CampusToolsEngine.isWeekend(today) && earlier.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showEarlier = !showEarlier }
                        .padding(top = 18.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Kicker("Earlier today · ${earlier.size}")
                    Icon(
                        imageVector = if (showEarlier) {
                            Icons.Rounded.KeyboardArrowUp
                        } else {
                            Icons.Rounded.KeyboardArrowDown
                        },
                        contentDescription = if (showEarlier) "Hide earlier" else "Show earlier",
                        tint = SlotOneColors.InkMuted,
                        modifier = Modifier.size(18.dp),
                    )
                }
                if (showEarlier) Rule()
            }
            if (showEarlier) {
                items(earlier) { trip ->
                    DepartureBoardRow(
                        item = trip,
                        showCountdown = false,
                        muted = true,
                        textMeasurer = routeMeasurer,
                    )
                }
            }
        }
    }
}

@Composable
private fun NextDepartureBoard(
    next: ResolvedBusTrip,
    sameDay: Boolean,
    serviceDayLabel: String,
    textMeasurer: TextMeasurer,
) {
    val c = SlotOneColors
    val trip = next.trip
    val timePart = next.depart12h.substringBefore(" ")
    val meridiem = next.depart12h.substringAfter(" ", "")
    val statusText = when {
        !sameDay -> serviceDayLabel
        next.status == BusTripStatus.BOARDING -> "Boarding now"
        else -> CampusToolsEngine.formatCountdown(next.minutesFromNow)
    }
    val stops = remember(trip) {
        val tail = trip.route.dropWhile { it.equals(trip.from, ignoreCase = true) }
        val combined = listOf(trip.from) + tail
        if (trip.destination.isNotBlank() && combined.none { it.equals(trip.destination, ignoreCase = true) }) {
            combined + trip.destination
        } else {
            combined
        }
    }
    var routeExpanded by remember(trip) { mutableStateOf(true) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 20.dp, bottom = 6.dp),
    ) {
        Kicker(
            text = if (sameDay) "Next departure" else "Next service · $serviceDayLabel",
            color = if (next.status == BusTripStatus.BOARDING && sameDay) c.Accent else c.InkMuted,
        )
        Spacer(Modifier.height(6.dp))

        // Oversized tabular departure time aligned to countdown and bus
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = timePart,
                    modifier = Modifier.alignByBaseline(),
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 56.sp,
                        lineHeight = 58.sp,
                        letterSpacing = (-2.4).sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = c.InkPrimary,
                    maxLines = 1,
                    softWrap = false,
                )
                if (meridiem.isNotEmpty()) {
                    Text(
                        text = meridiem,
                        modifier = Modifier
                            .alignByBaseline()
                            .padding(start = 5.dp),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = c.InkSecondary,
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(bottom = 6.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = c.Accent,
                    textAlign = TextAlign.End,
                )
                Text(
                    text = trip.bus,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = "tnum",
                    ),
                    color = c.InkSecondary,
                    textAlign = TextAlign.End,
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        Rule()

        // Single route and stops with understated route line
        val canToggle = stops.size > 2
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    enabled = canToggle,
                    onClickLabel = if (routeExpanded) "Collapse route" else "Expand route",
                ) { routeExpanded = !routeExpanded }
                .padding(top = 12.dp, bottom = if (routeExpanded) 6.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "To ${trip.destination}",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = c.InkPrimary,
            )
            if (canToggle) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Note("${stops.size} stops")
                    Icon(
                        imageVector = if (routeExpanded) {
                            Icons.Rounded.KeyboardArrowUp
                        } else {
                            Icons.Rounded.KeyboardArrowDown
                        },
                        contentDescription = null,
                        tint = c.InkMuted,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        AnimatedVisibility(visible = routeExpanded) {
            RouteStopLine(
                stops = stops,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }
        if (!routeExpanded) {
            ViaStopsLine(
                item = next,
                textMeasurer = textMeasurer,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }
    }
}

@Composable
private fun ViaStopsLine(
    item: ResolvedBusTrip,
    textMeasurer: TextMeasurer = rememberTextMeasurer(),
    modifier: Modifier = Modifier,
) {
    val intermediate = remember(item.trip) {
        val from = CampusToolsEngine.shortStopLabel(item.trip.from)
        val to = CampusToolsEngine.shortStopLabel(item.trip.destination)
        item.trip.route.filterNot {
            val stop = CampusToolsEngine.shortStopLabel(it)
            stop.equals(from, true) || stop.equals(to, true)
        }
    }
    if (intermediate.isEmpty()) return

    val noteStyle = MaterialTheme.typography.bodySmall.copy(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontFeatureSettings = "tnum",
    )
    val fullAccessibleText = remember(intermediate) {
        "Via " + intermediate.joinToString(", ")
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val maxWidthPx = constraints.maxWidth
        val displayText = remember(intermediate, maxWidthPx, noteStyle, textMeasurer) {
            fitViaStopsText(
                stops = intermediate,
                maxWidthPx = maxWidthPx,
                style = noteStyle,
                textMeasurer = textMeasurer,
            )
        }
        Text(
            text = displayText,
            modifier = Modifier.semantics { contentDescription = fullAccessibleText },
            style = noteStyle,
            color = SlotOneColors.InkMuted,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun fitViaStopsText(
    stops: List<String>,
    maxWidthPx: Int,
    style: ComposeTextStyle,
    textMeasurer: TextMeasurer,
): String {
    if (stops.isEmpty()) return ""
    val full = "Via " + stops.joinToString(" · ")
    if (maxWidthPx <= 0) return full

    fun fits(candidate: String): Boolean =
        textMeasurer.measure(
            text = candidate,
            style = style,
            maxLines = 1,
            softWrap = false,
        ).size.width <= maxWidthPx

    if (fits(full)) return full

    for (shownCount in (stops.size - 1) downTo 1) {
        val hidden = stops.size - shownCount
        val suffix = if (hidden == 1) "+1 stop" else "+$hidden stops"
        val candidate = "Via " + stops.take(shownCount).joinToString(" · ") + " · " + suffix
        if (fits(candidate)) return candidate
    }

    return if (stops.size == 1) full else "${stops.size} stops"
}

@Composable
private fun DepartureBoardRow(
    item: ResolvedBusTrip,
    showCountdown: Boolean,
    muted: Boolean,
    textMeasurer: TextMeasurer,
) {
    val c = SlotOneColors
    val primaryInk = if (muted) c.InkMuted else c.InkPrimary
    val countdownColor = if (item.minutesFromNow <= 30) c.Accent else c.InkSecondary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 13.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = item.depart12h,
            modifier = Modifier.widthIn(min = 76.dp),
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 14.5.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
            ),
            color = primaryInk,
            maxLines = 1,
            softWrap = false,
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = item.trip.destination,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 14.5.sp,
                    lineHeight = 20.sp,
                    fontWeight = if (muted) FontWeight.Medium else FontWeight.SemiBold,
                ),
                color = primaryInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            ViaStopsLine(item = item, textMeasurer = textMeasurer)
        }
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (showCountdown) {
                Text(
                    text = CampusToolsEngine.formatCountdown(item.minutesFromNow),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = countdownColor,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            Text(
                text = item.trip.bus,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 12.sp,
                    fontFeatureSettings = "tnum",
                ),
                color = c.InkMuted,
                textAlign = TextAlign.End,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
    Rule()
}

// ---------------------------------------------------------------------------
// 2. Mess — Editorial Dining Hall Menu
// ---------------------------------------------------------------------------

@Composable
private fun MessToolsContent(
    state: CampusToolsUiState,
    selectedMessCode: String,
    today: LocalDate,
    nowMinutes: Int,
    onOpenMessPicker: () -> Unit,
    onToggleFavoriteDish: (String) -> Unit,
) {
    var selectedDate by remember(today) { mutableStateOf(today) }
    var searchOpen by remember(selectedMessCode) { mutableStateOf(false) }
    var searchQuery by remember(selectedMessCode) { mutableStateOf("") }
    var vegOnly by remember(selectedMessCode) { mutableStateOf(false) }

    val weekDays = remember(today) { (0L..6L).map { today.plusDays(it) } }
    val favoriteMatches = remember(state.messDataset, state.favoriteMessDishes, selectedMessCode, today) {
        CampusToolsEngine.findUpcomingFavoriteMatches(
            dataset = state.messDataset,
            favorites = state.favoriteMessDishes,
            messCode = selectedMessCode,
            today = today,
        )
    }
    val isPureVeg = remember(state.messDataset, selectedMessCode) {
        CampusToolsEngine.isPureVegMess(state.messDataset, selectedMessCode)
    }
    val cycleLabel = remember(state.messDataset, selectedMessCode, selectedDate) {
        CampusToolsEngine.cycleLabelForMess(state.messDataset, selectedMessCode, selectedDate)
    }
    val meals = remember(state.messDataset, selectedMessCode, selectedDate, today, nowMinutes, state.messFlags) {
        CampusToolsEngine.resolveMealsForDate(
            dataset = state.messDataset,
            date = selectedDate,
            today = today,
            nowMinutes = nowMinutes,
            flags = state.messFlags,
            messCode = selectedMessCode,
        )
    }
    val allDoneToday = selectedDate == today && meals.isNotEmpty() && meals.all { it.state == MealTimeState.PAST }
    val tomorrowBreakfast = remember(state.messDataset, selectedMessCode, today, allDoneToday) {
        if (!allDoneToday) {
            null
        } else {
            CampusToolsEngine.resolveMealsForDate(
                dataset = state.messDataset,
                date = today.plusDays(1),
                today = today,
                nowMinutes = nowMinutes,
                messCode = selectedMessCode,
            ).firstOrNull()
        }
    }
    val searchMatches = remember(state.messDataset, selectedMessCode, searchQuery) {
        if (searchQuery.trim().length >= 2) {
            CampusToolsEngine.searchMessDishes(state.messDataset, searchQuery, selectedMessCode)
        } else {
            emptyList()
        }
    }
    val featured = meals.firstOrNull { it.state == MealTimeState.NOW || it.state == MealTimeState.NEXT }
    val catererName = state.messCaterers[selectedMessCode]?.catererName
    val c = SlotOneColors

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = toolPadding,
    ) {
        item {
            EditorialTitleHeader(
                kicker = catererName?.takeIf { it.isNotBlank() } ?: "Dining hall",
                title = "Mess $selectedMessCode",
                onClick = onOpenMessPicker,
                trailing = {
                    SearchAction(searchOpen) {
                        searchOpen = !searchOpen
                        searchQuery = ""
                    }
                },
            )
            if (searchOpen) {
                InlineSearchField(searchQuery, "Find a dish this week") { searchQuery = it }
            }
            Rule()
        }

        if (searchOpen && searchQuery.trim().length >= 2) {
            if (searchMatches.isEmpty()) {
                item {
                    Note("No matches on this week’s menu.", Modifier.padding(top = 18.dp))
                }
            }
            items(searchMatches) { match ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            selectedDate = weekDays.first { it.dayOfWeek.value == match.cycleDay }
                            searchOpen = false
                            searchQuery = ""
                        }
                        .padding(vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${match.weekdayName} · ${match.mealName}",
                            style = MaterialTheme.typography.titleMedium,
                            color = c.InkPrimary,
                        )
                        Note(match.timeWindow.replace(" - ", " – "))
                    }
                    Text(
                        text = match.matchedItems.joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.InkSecondary,
                    )
                }
                Rule()
            }
        } else {
            item {
                // Flat 7-day editorial date strip with cobalt underline
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectableGroup()
                        .padding(top = 10.dp),
                ) {
                    weekDays.forEach { date ->
                        val active = date == selectedDate
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .selectable(selected = active, role = Role.Tab) { selectedDate = date }
                                .padding(top = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = date.dayOfWeek.getDisplayName(JavaTextStyle.SHORT, Locale.ENGLISH),
                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                                color = if (active) c.Accent else c.InkMuted,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = date.dayOfMonth.toString(),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 16.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = if (active) c.Accent else c.InkPrimary,
                            )
                            Spacer(Modifier.height(8.dp))
                            Box(
                                modifier = Modifier
                                    .width(22.dp)
                                    .height(2.dp)
                                    .background(if (active) c.Accent else Color.Transparent),
                            )
                        }
                    }
                }
                Rule()

                // Date cycle metadata & Veg focus filter
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    val dateLabel = when (selectedDate) {
                        today -> "Today"
                        today.plusDays(1) -> "Tomorrow"
                        else -> selectedDate.format(DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH))
                    }
                    Note("$dateLabel · $cycleLabel")
                    if (!isPureVeg) {
                        InlineFilterToggle(
                            label = "Veg focus",
                            checked = vegOnly,
                            activeColor = c.Safe,
                            onCheckedChange = { vegOnly = it },
                            leading = { VegIndicator(nonVeg = false) },
                        )
                    }
                }
                Rule()
            }

            if (favoriteMatches.isNotEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Kicker("Starred this week")
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(favoriteMatches.take(6)) { (date, match) ->
                                val dayText = when (date) {
                                    today -> "Today"
                                    today.plusDays(1) -> "Tomorrow"
                                    else -> match.weekdayName
                                }
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(c.Surface)
                                        .border(1.dp, c.HairlineStrong, RoundedCornerShape(6.dp))
                                        .clickable { selectedDate = date }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Star,
                                        contentDescription = null,
                                        tint = c.Accent,
                                        modifier = Modifier.size(12.dp),
                                    )
                                    Text(
                                        text = "${match.matchedItems.first()} · $dayText ${match.mealName}",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.Medium,
                                        ),
                                        color = c.InkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                    Rule()
                }
            }

            if (tomorrowBreakfast != null) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedDate = today.plusDays(1) }
                            .padding(vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Kicker("Tomorrow · Breakfast", color = c.Accent)
                            Text(
                                text = tomorrowBreakfast.meal.items.take(2).joinToString(" · "),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = c.InkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = "View →",
                            style = MaterialTheme.typography.labelLarge,
                            color = c.Accent,
                        )
                    }
                    Rule()
                }
            }

            if (meals.isEmpty()) {
                item {
                    Note(
                        text = if (state.assetsLoaded) "No menu for this day." else "Loading menu…",
                        modifier = Modifier.padding(top = 18.dp),
                    )
                }
            }

            if (featured != null) {
                item {
                    MenuCourseSection(
                        resolved = featured,
                        featured = true,
                        pureVeg = isPureVeg,
                        vegFocus = vegOnly,
                        favorites = state.favoriteMessDishes,
                        onToggleFavorite = onToggleFavoriteDish,
                    )
                    Rule()
                }
            }

            items(meals.filterNot { it == featured }) { meal ->
                MenuCourseSection(
                    resolved = meal,
                    featured = false,
                    pureVeg = isPureVeg,
                    vegFocus = vegOnly,
                    favorites = state.favoriteMessDishes,
                    onToggleFavorite = onToggleFavoriteDish,
                )
                Rule()
            }

            if (state.messAlternatives.isNotEmpty()) {
                item {
                    SectionHeader(
                        label = "Other options",
                        trailing = "${state.messAlternatives.size}",
                    )
                }
                items(state.messAlternatives, key = { it.id }) { alt ->
                    MessAlternativeRow(alt)
                }
            }
        }
    }
}

@Composable
private fun MenuCourseSection(
    resolved: ResolvedMessMeal,
    featured: Boolean,
    pureVeg: Boolean,
    vegFocus: Boolean,
    favorites: Set<String>,
    onToggleFavorite: (String) -> Unit,
) {
    val c = SlotOneColors
    val meal = resolved.meal
    var expanded by remember(meal) { mutableStateOf(false) }
    val past = resolved.state == MealTimeState.PAST
    val statusLabel = when {
        resolved.state == MealTimeState.NOW -> "Serving now"
        featured -> "Up next"
        past -> "Served"
        else -> ""
    }
    val foreground = if (past) c.InkMuted else c.InkPrimary
    val mealStyle = if (featured) {
        MaterialTheme.typography.headlineMedium
    } else {
        MaterialTheme.typography.headlineMedium.copy(fontSize = 23.sp, lineHeight = 28.sp)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 18.dp)
            .then(
                if (featured) {
                    Modifier
                        .drawBehind {
                            drawRect(
                                color = c.Accent,
                                topLeft = Offset.Zero,
                                size = Size(2.5.dp.toPx(), size.height),
                            )
                        }
                        .padding(start = 14.dp)
                } else {
                    Modifier
                },
            ),
    ) {
        if (statusLabel.isNotEmpty() || resolved.flagged) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (statusLabel.isNotEmpty()) {
                    Kicker(
                        text = statusLabel,
                        color = if (featured) c.Accent else c.InkMuted,
                    )
                } else {
                    Spacer(Modifier.width(1.dp))
                }
                if (resolved.flagged) {
                    Kicker("Popular", color = c.Warning)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = meal.meal,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp),
                style = mealStyle,
                color = foreground,
            )
            Note(
                text = meal.timeWindow.replace(" - ", " – "),
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }

        Spacer(Modifier.height(10.dp))

        meal.items.forEach { dish ->
            val nonVeg = !pureVeg && CampusToolsEngine.isNonVegDish(dish)
            val muted = vegFocus && nonVeg && !dish.contains("/")
            val starred = CampusToolsEngine.isFavoriteDish(dish, favorites)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                VegIndicator(nonVeg)
                Text(
                    text = dish,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 15.sp,
                        lineHeight = 21.sp,
                        fontWeight = if (starred || (vegFocus && !muted)) FontWeight.SemiBold else FontWeight.Normal,
                    ),
                    color = when {
                        starred -> c.Accent
                        muted -> c.InkMuted
                        else -> foreground
                    },
                )
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onToggleFavorite(dish) }
                        .padding(5.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (starred) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = if (starred) "Unstar $dish" else "Star $dish",
                        tint = if (starred) c.Accent else c.HairlineStrong,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        if (resolved.notes.isNotEmpty()) {
            Note(
                text = resolved.notes.joinToString(" · "),
                modifier = Modifier.padding(top = 6.dp),
                color = c.InkSecondary,
            )
        }

        if (meal.extras.isNotEmpty()) {
            Text(
                text = if (expanded) "Hide sides  −" else "${meal.extras.size} sides & staples  +",
                modifier = Modifier
                    .clickable { expanded = !expanded }
                    .padding(top = 10.dp, bottom = 4.dp),
                style = MaterialTheme.typography.labelLarge,
                color = c.Accent,
            )
            if (expanded) {
                Note(
                    text = meal.extras.joinToString(" · "),
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun MessAlternativeRow(alt: MessAlternative) {
    val c = SlotOneColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 13.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = alt.name,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                color = c.InkPrimary,
            )
            if (alt.item.isNotBlank()) {
                Note(
                    text = alt.item.replace("\n", " · "),
                    maxLines = 2,
                )
            }
        }
        if (alt.price != null) {
            Text(
                text = "₹${alt.price.toInt()}",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                ),
                color = c.InkPrimary,
            )
        }
    }
    Rule()
}

// ---------------------------------------------------------------------------
// 3. Laundry — Machine Ledger & Cycle Timer
// ---------------------------------------------------------------------------

@Composable
private fun LaundryToolsContent(
    state: CampusToolsUiState,
    selectedLocation: String,
    onSelectLocation: (String) -> Unit,
    onRefresh: () -> Unit,
    onStartTimer: (String, Int) -> Unit,
    onExtendTimer: () -> Unit,
    onClearTimer: () -> Unit,
) {
    val context = LocalContext.current
    var kindFilter by remember { mutableStateOf("all") }

    val status = state.laundryStatus
    val locations = remember(status, selectedLocation) {
        val loaded = status?.locations.orEmpty().sorted()
        buildList {
            add("all")
            addAll(loaded)
            if (!selectedLocation.equals("all", true) &&
                loaded.none { it.equals(selectedLocation, true) }
            ) {
                add(selectedLocation)
            }
        }
    }
    LaunchedEffect(Unit) {
        if (state.laundryStatus == null && !state.laundryLoading) onRefresh()
    }
    val location = locations.firstOrNull { it.equals(selectedLocation, true) } ?: "all"
    val localMachines = remember(status, location) {
        status?.machines.orEmpty()
            .filter { location == "all" || it.location.equals(location, true) }
            .sortedWith(
                compareBy<LaundryMachine> { !it.state.equals("available", true) }
                    .thenBy { !it.doorOpen }
                    .thenBy { it.remainingMin }
                    .thenBy { it.name },
            )
    }
    val filtered = remember(localMachines, kindFilter) {
        localMachines.filter { kindFilter == "all" || it.kind.equals(kindFilter, true) }
    }
    val updatedLabel = remember(status?.fetchedAt) {
        status?.fetchedAt?.takeIf { it.isNotBlank() }?.let { raw ->
            runCatching {
                DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
                    .withZone(ZoneId.of("Asia/Kolkata"))
                    .format(Instant.parse(raw))
            }.getOrNull()
        }
    }
    val c = SlotOneColors
    val soonest = localMachines
        .filter { !it.available && it.remainingMin > 0 }
        .minByOrNull { it.remainingMin }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = toolPadding,
    ) {
        item {
            EditorialDropdownHeader(
                kicker = "Laundry room",
                selected = location,
                choices = locations,
                onSelect = onSelectLocation,
                displayName = { if (it == "all") "All locations" else it },
                trailing = { RefreshAction(state.laundryLoading, onRefresh) },
            )
            Rule()

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Note(
                    text = when {
                        status == null && state.laundryLoading -> "Checking machines…"
                        status == null -> "Unable to load machines. Tap refresh to retry."
                        status.stale || state.laundryError != null -> "Saved status · ${updatedLabel.orEmpty()}"
                        else -> "Updated ${updatedLabel.orEmpty()}"
                    },
                    modifier = Modifier.weight(1f),
                )
                ExternalLinkAction("LG Laundry") { launchLgLaundryLounge(context) }
            }
            Rule()

            if (status != null) {
                // Two-column quantitative availability ledger on paper
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                ) {
                    val groups = listOf("washer" to "Washers", "dryer" to "Dryers")
                    groups.forEachIndexed { idx, (kind, title) ->
                        val group = localMachines.filter { it.kind.equals(kind, true) }
                        val free = group.count { it.available }
                        val selected = kind == kindFilter
                        val barColor = if (selected) c.Accent else c.Safe

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .toggleable(selected) { kindFilter = if (it) kind else "all" }
                                .padding(
                                    start = if (idx == 0) 0.dp else 16.dp,
                                    end = if (idx == 0) 16.dp else 0.dp,
                                    top = 16.dp,
                                    bottom = 16.dp,
                                ),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Kicker(
                                    text = title,
                                    color = if (selected) c.Accent else c.InkMuted,
                                )
                                if (selected) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .background(c.Accent, CircleShape),
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = "$free",
                                    modifier = Modifier.alignByBaseline(),
                                    style = MaterialTheme.typography.displayMedium.copy(
                                        fontSize = 44.sp,
                                        lineHeight = 48.sp,
                                        letterSpacing = (-2.0).sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = if (selected) c.Accent else c.InkPrimary,
                                )
                                Note(
                                    text = " / ${group.size} free",
                                    modifier = Modifier.alignByBaseline(),
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            MachineAvailabilityBar(
                                free = free,
                                total = group.size,
                                activeColor = barColor,
                            )
                        }

                        if (idx == 0) {
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .fillMaxHeight()
                                    .background(c.Hairline),
                            )
                        }
                    }
                }
                Rule()

                if (soonest != null) {
                    Note(
                        text = "Next finish · ${soonest.name} in ${soonest.remainingMin} min",
                        modifier = Modifier.padding(top = 10.dp, bottom = 10.dp),
                        color = c.InkSecondary,
                    )
                    Rule()
                }
            }

            LaundryTimerSection(
                timer = state.laundryTimer,
                onStart = onStartTimer,
                onExtend = onExtendTimer,
                onClear = onClearTimer,
            )

            if (status != null) {
                SectionHeader(
                    label = when (kindFilter) {
                        "washer" -> "Washers"
                        "dryer" -> "Dryers"
                        else -> "All machines"
                    },
                    trailing = "${filtered.size}",
                )
                if (filtered.isEmpty()) {
                    Note("No machines listed here.", Modifier.padding(top = 14.dp))
                }
            }
        }

        items(filtered) { machine ->
            val (label, color) = when {
                machine.available -> "Available" to c.Safe
                machine.doorOpen -> "Door open" to c.Warning
                machine.remainingMin > 0 -> "${machine.remainingMin} min left" to c.Accent
                else -> machine.state.replaceFirstChar { it.uppercase() } to c.InkMuted
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .background(color, CircleShape),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = machine.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                        color = c.InkPrimary,
                    )
                    Note(
                        listOf(
                            machine.locationLabel.ifBlank { machine.location },
                            machine.kind.replaceFirstChar { it.uppercase() },
                        ).filter { it.isNotBlank() }.joinToString(" · "),
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 13.5.sp,
                        fontFeatureSettings = "tnum",
                    ),
                    color = color,
                )
            }
            Rule()
        }
    }
}

private val LaundryMachine.available get() = state.equals("available", true)

@Composable
private fun LaundryTimerSection(
    timer: LaundryTimerState?,
    onStart: (String, Int) -> Unit,
    onExtend: () -> Unit,
    onClear: () -> Unit,
) {
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(timer) {
        while (timer != null) {
            nowMillis = System.currentTimeMillis()
            if (nowMillis >= timer.endEpochMillis) break
            delay(1_000L)
        }
    }

    val finishTimeLabel = remember(timer?.endEpochMillis) {
        timer?.let {
            DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
                .withZone(ZoneId.of("Asia/Kolkata"))
                .format(Instant.ofEpochMilli(it.endEpochMillis))
        }
    }

    val c = SlotOneColors
    val remaining = timer?.let { (it.endEpochMillis - nowMillis).coerceAtLeast(0L) }
    val progress = if (timer == null || remaining == null) {
        null
    } else {
        1f - (remaining / (timer.durationMinutes * 60_000f).coerceAtLeast(1f)).coerceIn(0f, 1f)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 18.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            CycleProgressGauge(
                progress = progress,
                completed = remaining == 0L,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (timer == null || remaining == null) {
                    Kicker("Cycle timer")
                    Text(
                        text = "Pick a preset to start",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.InkSecondary,
                    )
                } else {
                    Text(
                        text = if (remaining == 0L) {
                            "Cycle complete"
                        } else {
                            CampusToolsEngine.formatRemainingSeconds(remaining / 1000L)
                        },
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontSize = if (remaining == 0L) 21.sp else 30.sp,
                            lineHeight = if (remaining == 0L) 26.sp else 34.sp,
                            letterSpacing = if (remaining == 0L) (-0.4).sp else (-1.0).sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = if (remaining == 0L) c.Safe else c.InkPrimary,
                    )
                    Note("${timer.label} · ends $finishTimeLabel")
                }
            }
            if (timer != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "+5m",
                        modifier = Modifier
                            .clickable(role = Role.Button, onClick = onExtend)
                            .padding(vertical = 8.dp),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = c.Accent,
                    )
                    Text(
                        text = "Clear",
                        modifier = Modifier
                            .clickable(role = Role.Button, onClick = onClear)
                            .padding(vertical = 8.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = c.InkMuted,
                    )
                }
            }
        }

        if (timer == null) {
            Rule()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
            ) {
                val presets = listOf("Quick wash" to 25, "Standard" to 35, "Tumble dry" to 45)
                presets.forEachIndexed { idx, (label, mins) ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onStart(label, mins) }
                            .padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "$mins min",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                            ),
                            color = c.Accent,
                        )
                        Note(label)
                    }
                    if (idx < presets.lastIndex) {
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .fillMaxHeight()
                                .background(c.Hairline),
                        )
                    }
                }
            }
        }
        Rule()
    }
}

private fun launchLgLaundryLounge(context: Context) {
    val launchIntent = context.packageManager.getLaunchIntentForPackage("com.lge.laundrymanager")
    if (launchIntent != null) {
        context.startActivity(launchIntent)
        return
    }
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=com.lge.laundrymanager")),
        )
    }
}

// ---------------------------------------------------------------------------
// 4. Cravebox — Vending Machine Stock Ledger
// ---------------------------------------------------------------------------

@Composable
private fun CraveboxToolsContent(
    state: CampusToolsUiState,
    selectedMachineId: String,
    onSelectMachine: (String) -> Unit,
    onWatchStock: suspend (CraveboxMachine, Boolean) -> Unit,
    onUpdateMachinePin: (String, String) -> Unit,
    onCopiedVpin: (String) -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf<CraveboxMachine?>(null) }

    editing?.let { machine ->
        var pin by remember(machine.id) { mutableStateOf(machine.vpin.orEmpty()) }
        AlertDialog(
            onDismissRequest = { editing = null },
            containerColor = SlotOneColors.SurfaceElevated,
            title = { Text("${machine.displayLabel} V-Pin", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = pin,
                    onValueChange = { pin = it.filter { ch -> ch in '0'..'9' }.take(6) },
                    label = { Text("6 digits on the machine") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = CampusToolsEngine.machineUrl(pin) != null,
                    onClick = {
                        onUpdateMachinePin(machine.id, pin)
                        editing = null
                    },
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancel") } },
        )
    }

    val machines = state.craveboxMachines
    val activeMachine = remember(machines, selectedMachineId) {
        machines.firstOrNull { it.id.equals(selectedMachineId, ignoreCase = true) }
            ?: machines.firstOrNull()
    }

    if (activeMachine == null) {
        Note(
            text = if (state.assetsLoaded) "Machine list unavailable." else "Loading machines…",
            modifier = Modifier.padding(20.dp),
        )
        return
    }

    val pin = activeMachine.vpin.orEmpty()
    val inventory = state.craveboxInventories[pin]
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var refreshRequest by remember(pin) { mutableIntStateOf(0) }
    val checking = state.checkingPin == pin

    LaunchedEffect(lifecycle, activeMachine, state.stockLoaded, refreshRequest) {
        if (!state.stockLoaded) return@LaunchedEffect
        var force = refreshRequest > 0
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val refreshNow = force
            force = false
            onWatchStock(activeMachine, refreshNow)
        }
    }

    val captured = remember(inventory?.fetchedAt) {
        inventory?.let {
            runCatching {
                DateTimeFormatter.ofPattern("d MMM · h:mm a", Locale.ENGLISH)
                    .withZone(ZoneId.of("Asia/Kolkata"))
                    .format(Instant.parse(it.fetchedAt))
            }.getOrNull()
        }
    }
    var searching by rememberSaveable(pin) { mutableStateOf(false) }
    var query by rememberSaveable(pin) { mutableStateOf("") }
    var category by rememberSaveable(pin) { mutableStateOf("All") }

    LaunchedEffect(inventory?.categories) {
        if (category !in inventory?.categories.orEmpty()) category = "All"
    }

    var stockOnly by rememberSaveable(pin) { mutableStateOf(false) }
    val stockItems = remember(inventory, stockOnly) {
        val all = inventory?.items.orEmpty()
        if (stockOnly) all.filter { (it.left ?: 0) > 0 } else all
    }
    val categoryCounts = remember(stockItems) {
        val grouped = stockItems.groupingBy { it.category }.eachCount()
        mapOf("All" to stockItems.size) + grouped
    }
    val products = remember(stockItems, query, category) {
        val needle = query.trim()
        stockItems.filter { item ->
            (category == "All" || category == item.category) &&
                item.name.contains(needle, ignoreCase = true)
        }
    }

    val c = SlotOneColors
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = toolPadding,
    ) {
        item {
            EditorialDropdownHeader(
                kicker = "Vending machine",
                selected = activeMachine.id,
                choices = machines.map { it.id },
                onSelect = onSelectMachine,
                displayName = { id -> machines.firstOrNull { it.id == id }?.displayLabel ?: id },
                trailing = { ExternalLinkAction("Vendekin") { openMachine(context, activeMachine) } },
            )
            Rule()

            // V-Pin copy / edit row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier
                        .clickable(enabled = pin.isNotBlank()) {
                            scope.launch {
                                clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("V-Pin", pin)))
                                onCopiedVpin(pin)
                            }
                        }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Kicker("V-Pin")
                    Text(
                        text = pin.ifBlank { "Not set" },
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = c.InkPrimary,
                    )
                    if (pin.isNotBlank()) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Copy V-Pin",
                            tint = c.InkMuted,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
                IconButton(onClick = { editing = activeMachine }) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Edit V-Pin",
                        tint = c.InkMuted,
                        modifier = Modifier.size(17.dp),
                    )
                }
            }
            Rule()

            // Quantitative stock summary strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (inventory != null) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = "${inventory.inStockCount}",
                                modifier = Modifier.alignByBaseline(),
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontSize = 36.sp,
                                    lineHeight = 40.sp,
                                    letterSpacing = (-1.4).sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = c.InkPrimary,
                            )
                            Note(
                                text = " / ${inventory.items.size} in stock",
                                modifier = Modifier.alignByBaseline(),
                            )
                        }
                        QuantitativeRatioBar(
                            value = inventory.inStockCount,
                            total = inventory.items.size,
                            fillColor = c.Safe,
                            modifier = Modifier.padding(top = 4.dp, bottom = 2.dp, end = 16.dp),
                        )
                    }
                    Note(
                        text = when {
                            checking && captured != null -> "Refreshing · $captured IST"
                            checking -> "Checking stock…"
                            captured == null -> "No saved stock"
                            state.failedPin == pin -> "Saved $captured IST"
                            else -> "Updated $captured IST"
                        },
                    )
                }
                RefreshAction(checking) { refreshRequest++ }
                if (inventory != null) {
                    SearchAction(searching) {
                        searching = !searching
                        query = ""
                    }
                }
            }

            if (state.failedPin == pin) {
                Text(
                    text = if (inventory == null) {
                        "Check the V-Pin or open Vendekin for current stock."
                    } else {
                        "Refresh failed. Retrying in 5 minutes."
                    },
                    modifier = Modifier.padding(bottom = 10.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.Warning,
                )
            }

            if (inventory != null) {
                if (searching) {
                    InlineSearchField(query, "Search products") { query = it }
                }
                Rule()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .selectableGroup(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    InlineFilterToggle(
                        label = "In stock",
                        checked = stockOnly,
                        activeColor = c.Safe,
                        onCheckedChange = { stockOnly = it },
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(14.dp)
                            .background(c.HairlineStrong),
                    )
                    (listOf("All") + inventory.categories).forEach { name ->
                        val active = category == name
                        Column(
                            modifier = Modifier
                                .selectable(selected = active, role = Role.Tab) { category = name }
                                .padding(top = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "$name ${categoryCounts[name] ?: 0}",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = 13.5.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = if (active) c.Accent else c.InkMuted,
                            )
                            Spacer(Modifier.height(8.dp))
                            Box(
                                modifier = Modifier
                                    .width(24.dp)
                                    .height(2.dp)
                                    .background(if (active) c.Accent else Color.Transparent),
                            )
                        }
                    }
                }
                Rule()
                if (products.isEmpty()) {
                    Note("No matching products.", Modifier.padding(top = 14.dp))
                }
            }
        }

        items(products, key = { "${it.id}:${it.name}" }) { item ->
            ProductRow(item)
        }

        if (inventory != null) {
            item {
                Note(
                    text = "Stock refreshes every 5 minutes while browsing. Confirm availability in Vendekin before paying.",
                    modifier = Modifier.padding(top = 16.dp),
                )
            }
        }
    }
}

@Composable
private fun ProductRow(product: CraveboxItem) {
    val assets = LocalContext.current.assets
    val image by produceState<ImageBitmap?>(null, product.thumbnailAsset) {
        val filename = product.thumbnailAsset ?: return@produceState
        value = withContext(Dispatchers.IO) {
            runCatching {
                assets.open("campus/products/$filename").use { BitmapFactory.decodeStream(it)?.asImageBitmap() }
            }.getOrNull()
        }
    }
    val left = product.left ?: 0
    val soldOut = left <= 0
    val c = SlotOneColors
    val thumbShape = RoundedCornerShape(8.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(thumbShape)
                .background(c.Surface)
                .border(1.dp, c.Hairline, thumbShape),
            contentAlignment = Alignment.Center,
        ) {
            val photo = image
            if (photo != null) {
                Image(
                    bitmap = photo,
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(if (soldOut) 0.45f else 1f),
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.LocalMall,
                    contentDescription = null,
                    tint = c.InkMuted,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = product.name,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 15.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = if (soldOut) c.InkMuted else c.InkPrimary,
            )
            Text(
                text = if (soldOut) "Sold out" else "$left left",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                ),
                color = when {
                    soldOut -> c.InkMuted
                    left <= 3 -> c.Warning
                    else -> c.Safe
                },
            )
        }
        Text(
            text = if (product.price % 1.0 == 0.0) "₹${product.price.toInt()}" else "₹${product.price}",
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
            ),
            color = if (soldOut) c.InkMuted else c.InkPrimary,
        )
    }
    Rule()
}

// Vendekin requires Web Bluetooth for vending. WebView cannot provide it.
private fun openMachine(context: Context, machine: CraveboxMachine) {
    val url = CampusToolsEngine.machineUrl(machine.vpin)
    if (url == null) {
        Toast.makeText(context, "Enter the six-digit V-Pin on this machine.", Toast.LENGTH_LONG).show()
        return
    }
    val tab = CustomTabsIntent.Builder().setShowTitle(true).build()
    val uri = Uri.parse(url)
    tab.intent.setPackage("com.android.chrome")
    try {
        tab.launchUrl(context, uri)
    } catch (_: android.content.ActivityNotFoundException) {
        tab.intent.setPackage(null)
        try {
            tab.launchUrl(context, uri)
        } catch (_: android.content.ActivityNotFoundException) {
            Toast.makeText(context, "Install Chrome to open Vendekin.", Toast.LENGTH_LONG).show()
        }
    }
}

// ---------------------------------------------------------------------------
// 5. Campus — Offline NITC Directory & Timings
// ---------------------------------------------------------------------------

@Composable
private fun CampusEssentialsContent(
    today: LocalDate,
    nowMinutes: Int,
) {
    val context = LocalContext.current
    val c = SlotOneColors
    val facilities = remember { CampusToolsEngine.NITC_FACILITIES }
    val contacts = remember { CampusToolsEngine.NITC_CONTACTS }
    val openPlaces = remember(today, nowMinutes) { facilities.filter { it.isOpenNow(today, nowMinutes) } }
    var openOnly by rememberSaveable { mutableStateOf(false) }
    val displayedFacilities = if (openOnly) openPlaces else facilities

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = toolPadding,
    ) {
        item {
            EditorialTitleHeader(
                kicker = "Offline NITC directory",
                title = "Campus essentials",
            )
            Rule()

            // Quantitative open-now summary
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = "${openPlaces.size}",
                            modifier = Modifier.alignByBaseline(),
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontSize = 36.sp,
                                lineHeight = 40.sp,
                                letterSpacing = (-1.4).sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                            ),
                            color = c.InkPrimary,
                        )
                        Note(
                            text = " of ${facilities.size} open now",
                            modifier = Modifier.alignByBaseline(),
                        )
                    }
                    InlineFilterToggle(
                        label = "Open now",
                        checked = openOnly,
                        activeColor = c.Safe,
                        onCheckedChange = { openOnly = it },
                    )
                }
                QuantitativeRatioBar(
                    value = openPlaces.size,
                    total = facilities.size,
                    fillColor = c.Safe,
                )
            }

            SectionHeader(
                label = "Timings",
                trailing = "${displayedFacilities.size}",
                modifier = Modifier.padding(top = 4.dp),
            )
            if (displayedFacilities.isEmpty()) {
                Note("No listed facilities open right now.", Modifier.padding(top = 14.dp))
            }
        }

        items(displayedFacilities) { place ->
            val open = place.isOpenNow(today, nowMinutes)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 13.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = place.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                        color = c.InkPrimary,
                    )
                    Note("${place.location} · ${place.hoursLabel}")
                }
                Text(
                    text = if (open) "Open" else "Closed",
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                    color = if (open) c.Safe else c.InkMuted,
                )
            }
            Rule()
        }

        item {
            SectionHeader(
                label = "Emergency & contacts",
                trailing = "${contacts.size}",
            )
        }

        items(contacts) { contact ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        val dial = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${contact.phone}"))
                        runCatching { context.startActivity(dial) }
                    }
                    .padding(vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = contact.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                        color = c.InkPrimary,
                    )
                    Note(contact.detail)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Phone,
                        contentDescription = "Dial ${contact.name}",
                        tint = c.Accent,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = contact.phone,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = c.Accent,
                    )
                }
            }
            Rule()
        }
    }
}
