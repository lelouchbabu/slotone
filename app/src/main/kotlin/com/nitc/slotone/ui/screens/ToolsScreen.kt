package com.nitc.slotone.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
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
import com.nitc.slotone.ui.components.AnimatedProgressBar
import com.nitc.slotone.ui.components.LivePulseDot
import com.nitc.slotone.ui.components.StatusPill
import com.nitc.slotone.ui.components.SurfaceCard
import com.nitc.slotone.ui.components.bounceClick
import com.nitc.slotone.ui.components.circledDate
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
) {
    val localTime = currentMinute()
    val clock = remember(localTime) {
        localTime.atZone(ZoneId.systemDefault()).withZoneSameInstant(ZoneId.of("Asia/Kolkata"))
    }
    val today = clock.toLocalDate()
    val nowMinutes = clock.hour * 60 + clock.minute

    // Live micro-hints for the 4 tool cards so the switcher feels alive at a glance
    val liveHints = remember(
        state.busDataset,
        state.messDataset,
        state.laundryStatus,
        state.craveboxMachines,
        state.craveboxInventories,
        preferredBusStop,
        preferredMessCode,
        preferredLaundryLocation,
        preferredCraveboxId,
        today,
        nowMinutes,
    ) {
        val busHint = run {
            val (up, _) = CampusToolsEngine.resolveBusTrips(state.busDataset, preferredBusStop, nowMinutes)
            val svc = CampusToolsEngine.serviceDate(today, up.isNotEmpty())
            val next = up.firstOrNull()
            when {
                svc == today && next != null -> CampusToolsEngine.formatCountdown(next.minutesFromNow)
                else -> CampusToolsEngine.shortStopLabel(preferredBusStop)
            }
        }
        val messHint = run {
            val meals = CampusToolsEngine.resolveMealsForDate(
                dataset = state.messDataset,
                date = today,
                today = today,
                nowMinutes = nowMinutes,
                messCode = preferredMessCode,
            )
            val current = meals.firstOrNull { it.state == MealTimeState.NOW || it.state == MealTimeState.NEXT }
            current?.meal?.meal ?: preferredMessCode
        }
        val laundryHint = run {
            val status = state.laundryStatus
            if (status != null) {
                val filtered = status.machines.filter {
                    preferredLaundryLocation.equals("all", true) || it.location.equals(preferredLaundryLocation, true)
                }
                val free = if (preferredLaundryLocation.equals("all", true)) {
                    status.summary.washersFree + status.summary.dryersFree
                } else {
                    filtered.count { it.state.equals("available", true) }
                }
                "$free free"
            } else if (!preferredLaundryLocation.equals("all", true)) {
                preferredLaundryLocation.uppercase(Locale.ENGLISH)
            } else {
                "Live"
            }
        }
        val craveHint = run {
            val active = state.craveboxMachines.firstOrNull { it.id.equals(preferredCraveboxId, true) }
                ?: state.craveboxMachines.firstOrNull()
            val inv = active?.vpin?.let { state.craveboxInventories[it] }
            when {
                inv != null -> "${inv.inStockCount} items"
                active != null -> active.displayLabel
                else -> "Live"
            }
        }
        mapOf(
            CampusToolTab.BUS to busHint,
            CampusToolTab.MESS to messHint,
            CampusToolTab.LAUNDRY to laundryHint,
            CampusToolTab.CRAVEBOX to craveHint,
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ToolSelector(
            selected = state.activeTool,
            liveHints = liveHints,
            onSelect = onSelectTool,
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
        }
    }
}

// ===========================================================================
// 1. BUS TIMINGS — Transit Boarding Pass + Metro Route Line
// ===========================================================================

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

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Boarding point selector (saved automatically)
        item(key = "bus_stop_selector") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Place,
                            contentDescription = null,
                            tint = CampusToolTab.BUS.accent,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "Boarding from $activeStop",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SlotOneColors.InkSecondary,
                        )
                    }
                    Text(
                        text = "${departures.size} trips",
                        fontSize = 11.5.sp,
                        color = SlotOneColors.InkSubtle,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    stops.forEach { stop ->
                        val selected = stop == activeStop
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .bounceClick(haptic = true, onClick = { onSelectStop(stop) }),
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) SlotOneColors.Action else SlotOneColors.Surface,
                            border = if (selected) null else BorderStroke(1.dp, SlotOneColors.Hairline),
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = CampusToolsEngine.shortStopLabel(stop),
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) Color.White else SlotOneColors.InkSecondary,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Boarding Pass Hero Ticket
        item(key = "bus_hero_ticket") {
            val next = departures.firstOrNull()
            if (next != null) {
                val badge = when (serviceDay) {
                    today -> CampusToolsEngine.formatCountdown(next.minutesFromNow)
                    today.plusDays(1) -> "Tomorrow"
                    else -> serviceDay.dayOfWeek.getDisplayName(JavaTextStyle.FULL, Locale.ENGLISH)
                }
                ShuttleBoardingPass(
                    from = activeStop,
                    next = next,
                    countdownLabel = badge,
                    isToday = sameDay,
                )
            } else if (state.assetsLoaded) {
                Text(
                    text = "No weekday service listed for this stop.",
                    color = SlotOneColors.InkMuted,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
        }

        if (departures.size > 1) {
            item(key = "bus_upcoming_header") {
                SectionLabelRow(
                    title = if (sameDay) "Upcoming departures" else "${serviceDay.dayOfWeek.getDisplayName(JavaTextStyle.FULL, Locale.ENGLISH)} schedule",
                    trailing = "Weekdays · IST",
                )
            }
            items(departures.drop(1), key = { "${it.trip.from}_${it.trip.resolvedDepart24h}_${it.trip.bus}_${it.trip.destination}" }) { trip ->
                BusDepartureCard(item = trip, showDelta = sameDay, muted = false)
            }
        }

        // Earlier buses (collapsible)
        if (earlier.isNotEmpty() && !CampusToolsEngine.isWeekend(today)) {
            item(key = "bus_earlier_toggle") {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { showEarlier = !showEarlier },
                    shape = RoundedCornerShape(14.dp),
                    color = SlotOneColors.SurfaceSubtle,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (showEarlier) "Hide ${earlier.size} earlier shuttles" else "Show ${earlier.size} earlier shuttles",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SlotOneColors.InkSecondary,
                        )
                        Icon(
                            imageVector = if (showEarlier) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = SlotOneColors.InkMuted,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            }
            if (showEarlier) {
                items(earlier, key = { "earlier_${it.trip.from}_${it.trip.resolvedDepart24h}_${it.trip.bus}" }) { trip ->
                    BusDepartureCard(item = trip, showDelta = false, muted = true)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShuttleBoardingPass(
    from: String,
    next: ResolvedBusTrip,
    countdownLabel: String,
    isToday: Boolean,
) {
    val isAc = next.trip.bus.contains("A/C", ignoreCase = true)
    val boardingSoon = isToday && next.status == BusTripStatus.BOARDING
    val routeNodes = remember(from, next.trip) {
        val intermediate = next.trip.route
            .filterNot { CampusToolsEngine.shortStopLabel(it).equals(CampusToolsEngine.shortStopLabel(from), true) }
            .filterNot { CampusToolsEngine.shortStopLabel(it).equals(CampusToolsEngine.shortStopLabel(next.trip.destination), true) }
        listOf(CampusToolsEngine.shortStopLabel(from)) + intermediate + listOf(next.trip.destination)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = CampusToolTab.BUS.paper,
        border = BorderStroke(1.dp, CampusToolTab.BUS.borderTint),
    ) {
        Column {
            // Top boarding stub
            Column(
                modifier = Modifier.padding(start = 18.dp, end = 16.dp, top = 16.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (isToday) {
                            LivePulseDot(
                                color = if (boardingSoon) SlotOneColors.Safe else CampusToolTab.BUS.accent,
                                size = 6.dp,
                            )
                        }
                        Text(
                            text = if (boardingSoon) "BOARDING · $countdownLabel" else "NEXT SHUTTLE · $countdownLabel",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.4.sp,
                            color = if (boardingSoon) SlotOneColors.Safe else CampusToolTab.BUS.accent,
                        )
                    }
                    StatusPill(
                        text = next.trip.bus,
                        bg = if (isAc) SlotOneColors.Buffer else SlotOneColors.Action,
                        fg = Color.White,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = next.depart12h,
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-1.2).sp,
                            color = SlotOneColors.InkPrimary,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                        )
                        Text(
                            text = "Departs $from",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = SlotOneColors.InkSecondary,
                        )
                    }
                    ToolArt(CampusToolTab.BUS, Modifier.size(72.dp))
                }

                // Live proximity bar when departure is within 30 min
                if (isToday && next.minutesFromNow in 0..30) {
                    val proximity = 1f - (next.minutesFromNow.toFloat() / 30f)
                    AnimatedProgressBar(
                        progress = proximity.coerceIn(0.08f, 1f),
                        color = if (boardingSoon) SlotOneColors.Safe else CampusToolTab.BUS.accent,
                        trackColor = Color.White.copy(alpha = 0.75f),
                        height = 5.dp,
                        glow = true,
                    )
                }
            }

            // Perforated ticket tear line with side notches
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(20.dp),
            ) {
                drawLine(
                    color = CampusToolTab.BUS.accent.copy(alpha = 0.28f),
                    start = Offset(14.dp.toPx(), center.y),
                    end = Offset(size.width - 14.dp.toPx(), center.y),
                    strokeWidth = 1.25.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx())),
                )
                drawCircle(SlotOneColors.Canvas, 9.dp.toPx(), Offset(0f, center.y))
                drawCircle(SlotOneColors.Canvas, 9.dp.toPx(), Offset(size.width, center.y))
            }

            // Destination + visual metro-node route strip
            Column(
                modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "To ${next.trip.destination}",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = SlotOneColors.InkPrimary,
                    )
                    Text(
                        text = "${routeNodes.size} stops",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SlotOneColors.InkMuted,
                    )
                }

                // Visual metro track across route nodes
                MetroRouteStrip(nodes = routeNodes)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MetroRouteStrip(nodes: List<String>) {
    val count = nodes.size.coerceAtLeast(2)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp),
        ) {
            val y = center.y
            val startX = 7.dp.toPx()
            val endX = size.width - 7.dp.toPx()
            drawLine(
                color = CampusToolTab.BUS.accent.copy(alpha = 0.35f),
                start = Offset(startX, y),
                end = Offset(endX, y),
                strokeWidth = 2.5.dp.toPx(),
                cap = StrokeCap.Round,
            )
            val step = if (count > 1) (endX - startX) / (count - 1) else 0f
            for (i in 0 until count) {
                val x = startX + step * i
                when (i) {
                    0 -> {
                        drawCircle(Color.White, 5.5.dp.toPx(), Offset(x, y))
                        drawCircle(
                            CampusToolTab.BUS.accent,
                            5.5.dp.toPx(),
                            Offset(x, y),
                            style = Stroke(2.2.dp.toPx()),
                        )
                    }
                    count - 1 -> {
                        drawCircle(SlotOneColors.Action, 5.5.dp.toPx(), Offset(x, y))
                        drawCircle(Color.White, 2.dp.toPx(), Offset(x, y))
                    }
                    else -> {
                        drawCircle(Color.White, 3.8.dp.toPx(), Offset(x, y))
                        drawCircle(
                            CampusToolTab.BUS.accent.copy(alpha = 0.7f),
                            3.8.dp.toPx(),
                            Offset(x, y),
                            style = Stroke(1.6.dp.toPx()),
                        )
                    }
                }
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            nodes.forEachIndexed { idx, stop ->
                val isEndpoint = idx == 0 || idx == nodes.lastIndex
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isEndpoint) Color.White else Color.White.copy(alpha = 0.62f))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = stop,
                        fontSize = 11.5.sp,
                        fontWeight = if (isEndpoint) FontWeight.Bold else FontWeight.Medium,
                        color = if (isEndpoint) SlotOneColors.InkPrimary else SlotOneColors.InkSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun BusDepartureCard(item: ResolvedBusTrip, showDelta: Boolean, muted: Boolean) {
    val isAc = item.trip.bus.contains("A/C", ignoreCase = true)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (muted) 0.65f else 1f),
        shape = RoundedCornerShape(18.dp),
        color = SlotOneColors.Surface,
        border = BorderStroke(1.dp, SlotOneColors.Hairline),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.width(74.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = item.depart12h,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (muted) SlotOneColors.InkMuted else SlotOneColors.InkPrimary,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
                if (showDelta && item.minutesFromNow >= 0) {
                    Text(
                        text = CampusToolsEngine.formatCountdown(item.minutesFromNow),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CampusToolTab.BUS.accent,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height(34.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            muted -> SlotOneColors.HairlineStrong
                            isAc -> SlotOneColors.Buffer
                            else -> CampusToolTab.BUS.accent.copy(alpha = 0.45f)
                        },
                    ),
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = item.trip.destination,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (muted) SlotOneColors.InkMuted else SlotOneColors.InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (item.trip.route.isNotEmpty()) {
                    Text(
                        text = item.trip.route.joinToString(" · "),
                        fontSize = 11.5.sp,
                        color = SlotOneColors.InkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            StatusPill(
                text = item.trip.bus,
                bg = when {
                    muted -> SlotOneColors.SurfaceMuted
                    isAc -> SlotOneColors.BufferSoft
                    else -> SlotOneColors.SurfaceSubtle
                },
                fg = when {
                    muted -> SlotOneColors.InkMuted
                    isAc -> SlotOneColors.Buffer
                    else -> SlotOneColors.InkSecondary
                },
            )
        }
    }
}

// ===========================================================================
// 2. MESS MENU — Printed Dining-Hall Menu Board + Per-Course Art + Veg Filter
// ===========================================================================

private data class CoursePalette(
    val tint: Color,
    val border: Color,
    val accent: Color,
    val badgeBg: Color,
)

private fun coursePalette(mealName: String): CoursePalette = when {
    mealName.contains("breakfast", ignoreCase = true) -> CoursePalette(
        tint = Color(0xFFFFF6E5),
        border = Color(0xFFF6D7A3),
        accent = Color(0xFFB45309),
        badgeBg = Color(0xFFFFE9C4),
    )
    mealName.contains("lunch", ignoreCase = true) -> CoursePalette(
        tint = Color(0xFFECF9F1),
        border = Color(0xFFBAE6CB),
        accent = Color(0xFF15803D),
        badgeBg = Color(0xFFD5F3E0),
    )
    mealName.contains("snack", ignoreCase = true) -> CoursePalette(
        tint = Color(0xFFFFF1EB),
        border = Color(0xFFFACBB8),
        accent = Color(0xFFC2410C),
        badgeBg = Color(0xFFFFDFD1),
    )
    else -> CoursePalette(
        tint = Color(0xFFF1EEFF),
        border = Color(0xFFD4CAFF),
        accent = Color(0xFF4F46E5),
        badgeBg = Color(0xFFE3DCFF),
    )
}

@Composable
private fun MessToolsContent(
    state: CampusToolsUiState,
    selectedMessCode: String,
    today: LocalDate,
    nowMinutes: Int,
    onOpenMessPicker: () -> Unit,
) {
    var selectedDate by remember(today) { mutableStateOf(today) }
    var searchOpen by remember(selectedMessCode) { mutableStateOf(false) }
    var searchQuery by remember(selectedMessCode) { mutableStateOf("") }
    var vegOnly by remember(selectedMessCode) { mutableStateOf(false) }

    val weekDays = remember(today) { (0L..6L).map { today.plusDays(it) } }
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
        if (!allDoneToday) null
        else CampusToolsEngine.resolveMealsForDate(
            dataset = state.messDataset,
            date = today.plusDays(1),
            today = today,
            nowMinutes = nowMinutes,
            messCode = selectedMessCode,
        ).firstOrNull()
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

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Dining Hall Crest Banner (remembered automatically)
        item(key = "mess_header_$selectedMessCode") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .bounceClick(haptic = true, onClick = onOpenMessPicker),
                    shape = RoundedCornerShape(20.dp),
                    color = if (isPureVeg) Color(0xFFECF9F1) else Color(0xFFFFF8ED),
                    border = BorderStroke(
                        1.dp,
                        if (isPureVeg) Color(0xFFBAE6CB) else Color(0xFFF6D7A3),
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(11.dp),
                    ) {
                        // Stamped Hostel Dining Crest
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(if (isPureVeg) SlotOneColors.Safe else SlotOneColors.Action),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = selectedMessCode.take(4),
                                fontSize = if (selectedMessCode.length > 3) 10.5.sp else 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "Mess $selectedMessCode",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SlotOneColors.InkPrimary,
                                )
                                StatusPill(
                                    text = cycleLabel,
                                    bg = Color.White.copy(alpha = 0.9f),
                                    fg = if (isPureVeg) SlotOneColors.Safe else SlotOneColors.Warning,
                                )
                            }
                            Text(
                                text = catererName?.takeIf { it.isNotBlank() }
                                    ?: if (isPureVeg) "Pure Veg Dining Hall" else "NITC Hostel Mess",
                                fontSize = 12.sp,
                                color = SlotOneColors.InkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Change mess",
                            tint = SlotOneColors.InkSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .size(52.dp)
                        .bounceClick(onClick = {
                            searchOpen = !searchOpen
                            if (!searchOpen) searchQuery = ""
                        }),
                    shape = RoundedCornerShape(18.dp),
                    color = if (searchOpen) SlotOneColors.Action else SlotOneColors.Surface,
                    border = if (searchOpen) null else BorderStroke(1.dp, SlotOneColors.Hairline),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (searchOpen) Icons.Rounded.Close else Icons.Outlined.Search,
                            contentDescription = "Search dishes",
                            tint = if (searchOpen) Color.White else SlotOneColors.InkSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }

        if (searchOpen) {
            item(key = "mess_search_field") {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search Mess $selectedMessCode dishes…") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CampusToolTab.MESS.accent,
                        unfocusedBorderColor = SlotOneColors.HairlineStrong,
                        focusedContainerColor = SlotOneColors.Surface,
                        unfocusedContainerColor = SlotOneColors.Surface,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        if (searchOpen && searchQuery.trim().length >= 2) {
            if (searchMatches.isEmpty()) {
                item(key = "mess_search_empty") {
                    Text(
                        text = "No dishes matching “${searchQuery.trim()}” in Mess $selectedMessCode.",
                        fontSize = 14.sp,
                        color = SlotOneColors.InkMuted,
                        modifier = Modifier.padding(vertical = 18.dp),
                    )
                }
            } else {
                items(searchMatches, key = { "${selectedMessCode}_${it.cycleDay}_${it.mealName}" }) { match ->
                    val pal = coursePalette(match.mealName)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable {
                                selectedDate = weekDays.first { it.dayOfWeek.value == match.cycleDay }
                                searchOpen = false
                                searchQuery = ""
                            },
                        shape = RoundedCornerShape(18.dp),
                        color = SlotOneColors.Surface,
                        border = BorderStroke(1.dp, SlotOneColors.Hairline),
                    ) {
                        Row(
                            modifier = Modifier.padding(13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(pal.tint),
                                contentAlignment = Alignment.Center,
                            ) {
                                MealCourseArt(match.mealName, Modifier.size(30.dp))
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "${match.weekdayName} · ${match.mealName}",
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SlotOneColors.InkPrimary,
                                    )
                                    Text(
                                        text = match.timeWindow.replace(" - ", " – "),
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = SlotOneColors.InkMuted,
                                    )
                                }
                                Text(
                                    text = match.matchedItems.joinToString(" · "),
                                    fontSize = 13.sp,
                                    color = pal.accent,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }
        } else {
            // 7-day strip with hand-drawn date ring
            item(key = "mess_day_strip") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = SlotOneColors.Surface,
                    border = BorderStroke(1.dp, SlotOneColors.Hairline),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        weekDays.forEach { day ->
                            val active = day == selectedDate
                            val isToday = day == today
                            val dowShort = day.dayOfWeek.getDisplayName(JavaTextStyle.SHORT, Locale.ENGLISH).take(3)
                            Column(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { selectedDate = day }
                                    .weight(1f)
                                    .padding(vertical = 3.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Text(
                                    text = dowShort.uppercase(Locale.ENGLISH),
                                    fontSize = 10.sp,
                                    fontWeight = if (active || isToday) FontWeight.Bold else FontWeight.Medium,
                                    color = if (active) SlotOneColors.Accent else SlotOneColors.InkMuted,
                                )
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .circledDate(active),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = day.dayOfMonth.toString(),
                                        fontSize = 14.5.sp,
                                        fontWeight = if (active || isToday) FontWeight.Bold else FontWeight.Medium,
                                        color = if (active) SlotOneColors.Accent else SlotOneColors.InkPrimary,
                                        style = TextStyle(fontFeatureSettings = "tnum"),
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(4.dp)
                                        .clip(CircleShape)
                                        .background(if (isToday) CampusToolTab.MESS.accent else Color.Transparent),
                                )
                            }
                        }
                    }
                }
            }

            // Day headline + Veg-only filter toggle (for mixed messes)
            item(key = "mess_day_meta_${selectedMessCode}_$selectedDate") {
                val dayHeading = when (selectedDate) {
                    today -> "Today · ${selectedDate.dayOfWeek.getDisplayName(JavaTextStyle.FULL, Locale.ENGLISH)}"
                    today.plusDays(1) -> "Tomorrow · ${selectedDate.dayOfWeek.getDisplayName(JavaTextStyle.FULL, Locale.ENGLISH)}"
                    else -> selectedDate.dayOfWeek.getDisplayName(JavaTextStyle.FULL, Locale.ENGLISH)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = dayHeading,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = SlotOneColors.InkSecondary,
                    )
                    if (!isPureVeg) {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (vegOnly) SlotOneColors.SafeSoft else SlotOneColors.Surface)
                                .border(
                                    1.dp,
                                    if (vegOnly) SlotOneColors.SafeBorder else SlotOneColors.Hairline,
                                    CircleShape,
                                )
                                .clickable { vegOnly = !vegOnly }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            FssaiVegBadge(nonVeg = false)
                            Text(
                                text = "Veg focus",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (vegOnly) SlotOneColors.Safe else SlotOneColors.InkSecondary,
                            )
                        }
                    }
                }
            }

            // After 9 PM when today's kitchen is closed, show a cheerful Tomorrow Breakfast peek card
            if (tomorrowBreakfast != null) {
                item(key = "mess_tomorrow_peek_$selectedMessCode") {
                    TomorrowBreakfastPeekCard(
                        breakfast = tomorrowBreakfast,
                        onJumpTomorrow = { selectedDate = today.plusDays(1) },
                    )
                }
            }

            // Featured "Serving now" or "Up next" printed editorial card
            if (featured != null) {
                item(key = "featured_${selectedMessCode}_${selectedDate}_${featured.meal.meal}") {
                    MessPrintedCourseCard(
                        resolved = featured,
                        messCode = selectedMessCode,
                        selectedDate = selectedDate,
                        pureVeg = isPureVeg,
                        vegFocus = vegOnly,
                        featured = true,
                    )
                }
            }

            // All other courses of the day as bespoke course-tinted menu cards
            items(
                items = meals.filterNot { it == featured },
                key = { "${selectedMessCode}_${selectedDate}_${it.meal.meal}" },
            ) { resolved ->
                MessPrintedCourseCard(
                    resolved = resolved,
                    messCode = selectedMessCode,
                    selectedDate = selectedDate,
                    pureVeg = isPureVeg,
                    vegFocus = vegOnly,
                    featured = false,
                )
            }

            // Live Alternatives (only shown when active entries exist)
            if (state.messAlternatives.isNotEmpty()) {
                item(key = "mess_alts_header") {
                    SectionLabelRow(
                        title = "Alternatives nearby",
                        trailing = "${state.messAlternatives.size} active",
                    )
                }
                items(state.messAlternatives, key = { it.id }) { alt ->
                    MessAlternativeRow(alt = alt)
                }
            }
        }
    }
}

@Composable
private fun TomorrowBreakfastPeekCard(
    breakfast: ResolvedMessMeal,
    onJumpTomorrow: () -> Unit,
) {
    val pal = coursePalette("breakfast")
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .bounceClick(haptic = true, onClick = onJumpTomorrow),
        shape = RoundedCornerShape(22.dp),
        color = pal.tint,
        border = BorderStroke(1.dp, pal.border),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 15.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MealCourseArt("breakfast", Modifier.size(46.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "NEXT UP · TOMORROW 7:00 AM",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp,
                    color = pal.accent,
                )
                Text(
                    text = breakfast.meal.items.take(2).joinToString(" · "),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = SlotOneColors.InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Tap to view tomorrow’s full menu",
                    fontSize = 12.sp,
                    color = SlotOneColors.InkSecondary,
                )
            }
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.85f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = "View tomorrow",
                    tint = pal.accent,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MessPrintedCourseCard(
    resolved: ResolvedMessMeal,
    messCode: String,
    selectedDate: LocalDate,
    pureVeg: Boolean,
    vegFocus: Boolean,
    featured: Boolean,
) {
    val meal = resolved.meal
    val pal = coursePalette(meal.meal)
    var expanded by remember(messCode, selectedDate, meal.meal) { mutableStateOf(false) }
    val past = resolved.state == MealTimeState.PAST
    val servingNow = resolved.state == MealTimeState.NOW

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (past && !featured) 0.86f else 1f),
        shape = RoundedCornerShape(if (featured) 24.dp else 21.dp),
        color = if (featured) pal.tint else SlotOneColors.Surface,
        border = BorderStroke(1.dp, if (featured) pal.border else SlotOneColors.Hairline),
    ) {
        Column {
            // Course-tinted printed header band with bespoke Canvas emblem
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (featured) Color.Transparent else pal.tint.copy(alpha = 0.72f))
                    .padding(
                        horizontal = if (featured) 16.dp else 14.dp,
                        vertical = if (featured) 14.dp else 11.dp,
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(if (featured) 50.dp else 40.dp)
                        .clip(RoundedCornerShape(if (featured) 15.dp else 12.dp))
                        .background(Color.White.copy(alpha = 0.88f)),
                    contentAlignment = Alignment.Center,
                ) {
                    MealCourseArt(meal.meal, Modifier.size(if (featured) 38.dp else 30.dp))
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (servingNow) {
                            LivePulseDot(color = pal.accent, size = 5.5.dp)
                        }
                        Text(
                            text = meal.meal,
                            fontSize = if (featured) 21.sp else 16.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = SlotOneColors.InkPrimary,
                        )
                    }
                    Text(
                        text = meal.timeWindow.replace(" - ", " – "),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = SlotOneColors.InkSecondary,
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (featured) {
                        StatusPill(
                            text = if (servingNow) "Serving now" else "Up next",
                            bg = pal.accent,
                            fg = Color.White,
                        )
                    } else if (past) {
                        StatusPill(
                            text = "Served",
                            bg = Color.White.copy(alpha = 0.82f),
                            fg = SlotOneColors.InkMuted,
                        )
                    }
                    if (resolved.flagged) {
                        StatusPill(
                            text = "Popular",
                            bg = Color.White.copy(alpha = 0.9f),
                            fg = pal.accent,
                        )
                    }
                }
            }

            // Printed menu dish list with Hero dish spotlight + subtle dotted rule
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = if (featured) 14.dp else 14.dp,
                        end = if (featured) 14.dp else 14.dp,
                        top = if (featured) 2.dp else 11.dp,
                        bottom = 13.dp,
                    )
                    .then(
                        if (featured) {
                            Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White.copy(alpha = 0.88f))
                                .padding(horizontal = 13.dp, vertical = 12.dp)
                        } else {
                            Modifier
                        },
                    ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                meal.items.forEachIndexed { idx, dish ->
                    val nonVeg = !pureVeg && CampusToolsEngine.isNonVegDish(dish)
                    val dimmedByVeg = vegFocus && nonVeg && !dish.contains("/")
                    val isHeroDish = idx == 0 && meal.items.size > 1

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .alpha(if (dimmedByVeg) 0.36f else 1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                    ) {
                        FssaiVegBadge(nonVeg = nonVeg)
                        Text(
                            text = dish,
                            fontSize = if (isHeroDish) 15.5.sp else 14.sp,
                            lineHeight = 20.sp,
                            fontWeight = if (isHeroDish) FontWeight.Bold else FontWeight.Medium,
                            color = if (isHeroDish) SlotOneColors.InkPrimary else SlotOneColors.InkSecondary,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    if (isHeroDish && meal.items.size > 1) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp),
                        ) {
                            drawLine(
                                color = pal.border.copy(alpha = 0.7f),
                                start = Offset(0f, 0f),
                                end = Offset(size.width, 0f),
                                strokeWidth = 1.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx())),
                            )
                        }
                    }
                }

                if (resolved.notes.isNotEmpty()) {
                    Text(
                        text = resolved.notes.joinToString(" · "),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = pal.accent,
                    )
                }

                if (meal.extras.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { expanded = !expanded }
                            .padding(top = 2.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = if (expanded) "Hide sides & staples" else "Also served · ${meal.extras.size} staples",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = pal.accent,
                        )
                        Icon(
                            imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = pal.accent,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    if (expanded) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            meal.extras.forEach { extra ->
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(pal.tint.copy(alpha = 0.85f))
                                        .padding(horizontal = 9.dp, vertical = 4.dp),
                                ) {
                                    Text(
                                        text = extra,
                                        fontSize = 11.5.sp,
                                        color = SlotOneColors.InkSecondary,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Authentic Indian FSSAI-style square Veg (green) / Non-Veg (coral) indicator mark.
 */
@Composable
private fun FssaiVegBadge(nonVeg: Boolean) {
    val color = if (nonVeg) Color(0xFFDC2626) else Color(0xFF15803D)
    Box(
        modifier = Modifier
            .size(13.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(color.copy(alpha = 0.08f))
            .border(1.1.dp, color.copy(alpha = 0.72f), RoundedCornerShape(3.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(5.5.dp)
                .clip(CircleShape)
                .background(color),
        )
    }
}

@Composable
private fun MessAlternativeRow(alt: MessAlternative) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = SlotOneColors.Surface,
        border = BorderStroke(1.dp, SlotOneColors.Hairline),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
            ) {
                Text(
                    text = alt.name,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SlotOneColors.InkPrimary,
                )
                if (alt.item.isNotBlank()) {
                    Text(
                        text = alt.item.replace("\n", " · "),
                        fontSize = 12.5.sp,
                        color = SlotOneColors.InkMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (alt.price != null) {
                Text(
                    text = "₹${alt.price.toInt()}",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = SlotOneColors.InkPrimary,
                )
            }
        }
    }
}

// ===========================================================================
// 3. LAUNDRY — Animated Front-Loader Porthole Studio + Machine Bay Wall
// ===========================================================================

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

    // Single gentle water-wave phase shared by the two hero front-loader portholes
    val waveTransition = rememberInfiniteTransition(label = "laundryWave")
    val wavePhase by waveTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * kotlin.math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "laundryWavePhase",
    )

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
    val machineRows = remember(filtered) { filtered.chunked(2) }
    val updatedLabel = remember(status?.fetchedAt) {
        status?.fetchedAt?.takeIf { it.isNotBlank() }?.let { raw ->
            runCatching {
                DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
                    .withZone(ZoneId.of("Asia/Kolkata"))
                    .format(Instant.parse(raw))
            }.getOrNull()
        }
    }
    val roomPulseText = remember(localMachines, status) {
        if (status == null) return@remember null
        val freeWashers = localMachines.count { it.kind.equals("washer", true) && it.state.equals("available", true) }
        val freeDryers = localMachines.count { it.kind.equals("dryer", true) && it.state.equals("available", true) }
        val doorOpenCount = localMachines.count { !it.state.equals("available", true) && it.doorOpen }
        val soonest = localMachines
            .filter { !it.state.equals("available", true) && it.remainingMin > 0 }
            .minByOrNull { it.remainingMin }
        when {
            freeWashers > 0 && freeDryers > 0 -> "$freeWashers washers & $freeDryers dryers open now — no wait"
            freeWashers > 0 -> "$freeWashers washer${if (freeWashers == 1) "" else "s"} ready to load"
            freeDryers > 0 && soonest != null -> "Next washer free in ${soonest.remainingMin}m · ${soonest.name}"
            soonest != null -> "Next machine free in ${soonest.remainingMin}m · ${soonest.name}"
            doorOpenCount > 0 -> "$doorOpenCount finished machine${if (doorOpenCount == 1) "" else "s"} waiting to unload"
            else -> "All machines currently in use"
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Hostel location chips (saved automatically)
        item(key = "laundry_locations") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    locations.forEach { loc ->
                        val freeInLoc = remember(status, loc) {
                            if (status == null) null
                            else if (loc == "all") status.summary.washersFree + status.summary.dryersFree
                            else status.machines.count {
                                it.location.equals(loc, true) && it.state.equals("available", true)
                            }
                        }
                        val label = buildString {
                            append(if (loc == "all") "All" else loc.uppercase(Locale.ENGLISH))
                            if (freeInLoc != null) append(" · $freeInLoc")
                        }
                        FilterChipPill(
                            label = label,
                            selected = loc.equals(location, true),
                            onClick = { onSelectLocation(loc) },
                        )
                    }
                }
                Spacer(Modifier.width(4.dp))
                Surface(
                    modifier = Modifier
                        .size(38.dp)
                        .bounceClick(enabled = !state.laundryLoading, onClick = onRefresh),
                    shape = CircleShape,
                    color = SlotOneColors.Surface,
                    border = BorderStroke(1.dp, SlotOneColors.Hairline),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (state.laundryLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = CampusToolTab.LAUNDRY.accent,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh availability",
                                tint = SlotOneColors.InkSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }

        // Animated Front-Loader Porthole Studio Card
        item(key = "laundry_drums") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(26.dp),
                color = CampusToolTab.LAUNDRY.paper,
                border = BorderStroke(1.dp, CampusToolTab.LAUNDRY.borderTint),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (status != null && state.laundryError == null && !status.stale) {
                                    LivePulseDot(color = SlotOneColors.Buffer, size = 6.dp)
                                }
                                Text(
                                    text = when {
                                        status == null && state.laundryLoading -> "Checking laundry room…"
                                        status == null -> "Availability offline"
                                        location != "all" -> "${location.uppercase(Locale.ENGLISH)} laundry room"
                                        else -> "Campus laundry room"
                                    },
                                    fontWeight = FontWeight.Bold,
                                    color = SlotOneColors.InkPrimary,
                                    fontSize = 17.sp,
                                )
                            }
                            if (updatedLabel != null) {
                                Text(
                                    text = if (state.laundryError != null || status?.stale == true) {
                                        "Last updated $updatedLabel IST"
                                    } else {
                                        "Live · $updatedLabel IST"
                                    },
                                    fontSize = 11.5.sp,
                                    color = SlotOneColors.InkSecondary,
                                )
                            }
                        }

                        Surface(
                            modifier = Modifier.bounceClick(onClick = { launchLgLaundryLounge(context) }),
                            shape = CircleShape,
                            color = SlotOneColors.Action,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Text(
                                    text = "LG Lounge",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = "Open LG Laundry Lounge",
                                    modifier = Modifier.size(13.dp),
                                    tint = Color.White,
                                )
                            }
                        }
                    }

                    if (status != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            listOf("washer" to "Washers", "dryer" to "Dryers").forEach { (key, label) ->
                                val group = localMachines.filter { it.kind.equals(key, true) }
                                val free = group.count { it.state.equals("available", true) }
                                val counts = when {
                                    location != "all" -> free to group.size
                                    key == "washer" -> status.summary.washersFree to status.summary.washersTotal
                                    else -> status.summary.dryersFree to status.summary.dryersTotal
                                }
                                val active = kindFilter == key
                                DrumPortholeCard(
                                    label = label,
                                    isWasher = key == "washer",
                                    free = counts.first,
                                    total = counts.second,
                                    wavePhase = wavePhase,
                                    accent = if (key == "washer") SlotOneColors.Buffer else SlotOneColors.Accent,
                                    selected = active,
                                    onClick = { kindFilter = if (active) "all" else key },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }

                        // Room pulse / live wait estimator pill
                        if (!roomPulseText.isNullOrBlank()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(Color.White.copy(alpha = 0.78f))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(SlotOneColors.Safe),
                                )
                                Text(
                                    text = roomPulseText,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SlotOneColors.InkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    } else if (!state.laundryLoading) {
                        Text(
                            text = "Tap refresh to check live machines. Your wash & dry cycle timer works offline.",
                            color = SlotOneColors.InkSecondary,
                            fontSize = 13.5.sp,
                        )
                    }
                }
            }
        }

        // Wash Program Dial & Offline Cycle Timer
        item(key = "laundry_timer") {
            LaundryCycleTimerCard(
                timer = state.laundryTimer,
                onStart = onStartTimer,
                onExtend = onExtendTimer,
                onClear = onClearTimer,
            )
        }

        // 2-column Front-Loader Machine Bay Wall
        if (status != null) {
            item(key = "laundry_bay_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = when (kindFilter) {
                            "washer" -> "Washer bays (${filtered.size})"
                            "dryer" -> "Dryer bays (${filtered.size})"
                            else -> "Machine bay wall (${filtered.size})"
                        },
                        color = SlotOneColors.InkPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    if (kindFilter != "all") {
                        Text(
                            text = "Show all",
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { kindFilter = "all" }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            color = SlotOneColors.Accent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
            if (filtered.isEmpty()) {
                item(key = "laundry_empty") {
                    Text(
                        text = "No machines listed for this filter.",
                        color = SlotOneColors.InkMuted,
                        fontSize = 13.5.sp,
                    )
                }
            } else {
                items(machineRows, key = { row -> row.joinToString("_") { it.id.ifBlank { it.name } } }) { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        pair.forEach { machine ->
                            LaundryBayTile(
                                machine = machine,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DrumPortholeCard(
    label: String,
    isWasher: Boolean,
    free: Int,
    total: Int,
    wavePhase: Float,
    accent: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ratio = if (total > 0) free.toFloat() / total.toFloat() else 0f
    val animatedRatio by animateFloatAsState(
        targetValue = ratio.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "drumPortholeRatio",
    )
    val moodLabel = when {
        total <= 0 -> "No units"
        free == 0 -> "All busy"
        ratio >= 0.65f -> "Quiet"
        ratio >= 0.35f -> "Moderate"
        else -> "Busy"
    }

    Surface(
        modifier = modifier.bounceClick(haptic = true, onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = if (selected) Color.White else Color.White.copy(alpha = 0.78f),
        border = BorderStroke(
            width = if (selected) 1.6.dp else 1.dp,
            color = if (selected) accent else Color.White,
        ),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(
                modifier = Modifier.size(94.dp),
                contentAlignment = Alignment.Center,
            ) {
                PortholeDrumWindow(
                    isWasher = isWasher,
                    freeRatio = animatedRatio,
                    wavePhase = wavePhase,
                    accent = accent,
                    modifier = Modifier.fillMaxSize(),
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (total > 0) free.toString() else "–",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = SlotOneColors.InkPrimary,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                    )
                    Text(
                        text = "of $total",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = SlotOneColors.InkSecondary,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                    )
                }
            }
            Text(
                text = label,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold,
                color = SlotOneColors.InkPrimary,
            )
            StatusPill(
                text = if (selected) "Filtered · $moodLabel" else moodLabel,
                bg = accent.copy(alpha = 0.10f),
                fg = if (free == 0 && total > 0) SlotOneColors.Warning else accent,
            )
        }
    }
}

@Composable
private fun LaundryBayTile(
    machine: LaundryMachine,
    modifier: Modifier = Modifier,
) {
    val available = machine.state.equals("available", ignoreCase = true)
    val running = !available && machine.remainingMin > 0
    val approxDone = if (running) (1f - (machine.remainingMin.coerceAtMost(45) / 45f)).coerceIn(0.12f, 0.96f) else 0f
    val borderColor = when {
        available -> SlotOneColors.SafeBorder
        machine.doorOpen -> SlotOneColors.WarningBorder
        else -> SlotOneColors.Hairline
    }
    val topBarColor = when {
        available -> Color(0xFFF2FCF6)
        machine.doorOpen -> Color(0xFFFFFBF0)
        else -> SlotOneColors.SurfaceSubtle
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = SlotOneColors.Surface,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column {
            // Mini front-loader control strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(topBarColor)
                    .padding(horizontal = 11.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = machine.name,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = SlotOneColors.InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = machine.location.uppercase(Locale.ENGLISH).ifBlank {
                        machine.locationLabel.take(3).uppercase(Locale.ENGLISH)
                    },
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = SlotOneColors.InkMuted,
                )
            }

            // Physical mini porthole + status column
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 11.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MiniMachinePorthole(
                    available = available,
                    doorOpen = machine.doorOpen,
                    progress = approxDone,
                    modifier = Modifier.size(38.dp),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    val (statusText, bg, fg) = when {
                        available -> Triple("Free", SlotOneColors.SafeSoft, SlotOneColors.Safe)
                        machine.doorOpen -> Triple("Door open", SlotOneColors.WarningSoft, SlotOneColors.Warning)
                        running -> Triple("${machine.remainingMin}m left", SlotOneColors.AccentSoft, SlotOneColors.Accent)
                        else -> Triple(
                            machine.state.replaceFirstChar { it.uppercase() },
                            SlotOneColors.SurfaceMuted,
                            SlotOneColors.InkSecondary,
                        )
                    }
                    StatusPill(text = statusText, bg = bg, fg = fg, mono = running)
                    Text(
                        text = when {
                            available -> "Ready to load"
                            machine.doorOpen -> "Unload bay"
                            running -> "In cycle"
                            else -> machine.kind.replaceFirstChar { it.uppercase() }
                        },
                        fontSize = 11.sp,
                        color = SlotOneColors.InkMuted,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun LaundryCycleTimerCard(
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

    SurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        backgroundColor = SlotOneColors.Surface,
        borderColor = SlotOneColors.Hairline,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Icon(Icons.Rounded.Timer, null, tint = CampusToolTab.LAUNDRY.accent, modifier = Modifier.size(18.dp))
                    Text(
                        text = "Wash & dry timer",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = SlotOneColors.InkPrimary,
                    )
                }
                if (timer != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(SlotOneColors.SurfaceSubtle)
                                .clickable(onClick = onExtend)
                                .padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Icon(Icons.Rounded.Add, null, tint = SlotOneColors.InkPrimary, modifier = Modifier.size(13.dp))
                            Text(
                                text = "5m",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = SlotOneColors.InkPrimary,
                            )
                        }
                        Text(
                            text = "Clear",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SlotOneColors.InkMuted,
                            modifier = Modifier.clickable(onClick = onClear),
                        )
                    }
                }
            }

            if (timer != null) {
                val remainingMs = (timer.endEpochMillis - nowMillis).coerceAtLeast(0L)
                val totalMs = (timer.durationMinutes * 60_000L).coerceAtLeast(1L)
                val progress = 1f - (remainingMs.toFloat() / totalMs.toFloat())
                val done = remainingMs <= 0L

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        MiniMachinePorthole(
                            available = done,
                            doorOpen = false,
                            progress = progress,
                            modifier = Modifier.size(44.dp),
                        )
                        Column {
                            Text(
                                text = if (done) "Cycle complete" else CampusToolsEngine.formatRemainingSeconds(remainingMs / 1000L),
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (done) SlotOneColors.Safe else SlotOneColors.InkPrimary,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                            )
                            Text(
                                text = buildString {
                                    append("${timer.label} · ${timer.durationMinutes}m")
                                    if (!done && finishTimeLabel != null) append(" · Done at $finishTimeLabel")
                                },
                                fontSize = 12.sp,
                                color = SlotOneColors.InkMuted,
                            )
                        }
                    }
                    if (!done) {
                        LivePulseDot(color = CampusToolTab.LAUNDRY.accent, size = 7.dp)
                    }
                }
                AnimatedProgressBar(
                    progress = progress,
                    color = if (done) SlotOneColors.Safe else CampusToolTab.LAUNDRY.accent,
                    height = 6.dp,
                    glow = !done,
                )
            } else {
                // Sculpted wash-program preset tiles
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(
                        Triple("Quick wash", 25, Color(0xFFEFF6FF) to Color(0xFF2058D6)),
                        Triple("Standard", 35, Color(0xFFE6F8F3) to Color(0xFF0F766E)),
                        Triple("Tumble dry", 45, Color(0xFFFFF6E5) to Color(0xFFB45309)),
                    ).forEach { (label, mins, palette) ->
                        val (bg, fg) = palette
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .bounceClick(haptic = true, onClick = { onStart(label, mins) }),
                            shape = RoundedCornerShape(16.dp),
                            color = bg,
                            border = BorderStroke(1.dp, fg.copy(alpha = 0.18f)),
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Text(
                                    text = "${mins}m",
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = fg,
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                )
                                Text(
                                    text = label,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SlotOneColors.InkSecondary,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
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

// ===========================================================================
// 4. CRAVEBOX — Vending Showcase + Live On-Device Auto-Refresh
// ===========================================================================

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
    val clipboard = LocalClipboardManager.current
    var editing by remember { mutableStateOf<CraveboxMachine?>(null) }

    editing?.let { machine ->
        var pin by remember(machine.id) { mutableStateOf(machine.vpin.orEmpty()) }
        AlertDialog(
            onDismissRequest = { editing = null },
            containerColor = Color.White,
            title = { Text("${machine.displayLabel} V-Pin", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = pin,
                    onValueChange = { pin = it.filter { c -> c in '0'..'9' }.take(6) },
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
        Text(
            text = if (state.assetsLoaded) "Machine list unavailable" else "Loading machines…",
            modifier = Modifier.padding(20.dp),
            color = SlotOneColors.InkMuted,
        )
        return
    }

    val pin = activeMachine.vpin.orEmpty()
    val inventory = state.craveboxInventories[pin]
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var refreshRequest by remember(pin) { mutableStateOf(0) }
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
            DateTimeFormatter.ofPattern("d MMM · h:mm a", Locale.ENGLISH)
                .withZone(ZoneId.of("Asia/Kolkata"))
                .format(Instant.parse(it.fetchedAt))
        }
    }
    var pickerOpen by remember { mutableStateOf(false) }
    var searching by rememberSaveable(pin) { mutableStateOf(false) }
    var query by rememberSaveable(pin) { mutableStateOf("") }
    var category by rememberSaveable(pin) { mutableStateOf("All") }

    LaunchedEffect(inventory?.categories) {
        if (category !in inventory?.categories.orEmpty()) category = "All"
    }

    val categoryCounts = remember(inventory) {
        val items = inventory?.items.orEmpty()
        val grouped = items.groupingBy { it.category }.eachCount()
        mapOf("All" to items.size) + grouped
    }
    val products = remember(inventory, query, category) {
        val needle = query.trim()
        inventory?.items.orEmpty().filter { item ->
            (category == "All" || category == item.category) &&
                item.name.contains(needle, ignoreCase = true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp),
    ) {
        // Vending Machine Showcase Card (selected machine remembered automatically)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            shape = RoundedCornerShape(22.dp),
            color = CampusToolTab.CRAVEBOX.paper,
            border = BorderStroke(1.dp, CampusToolTab.CRAVEBOX.borderTint),
        ) {
            Column(
                modifier = Modifier.padding(start = 15.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { pickerOpen = true }
                                .padding(vertical = 4.dp, horizontal = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = activeMachine.displayLabel,
                                modifier = Modifier.weight(1f, fill = false),
                                fontWeight = FontWeight.Bold,
                                color = SlotOneColors.InkPrimary,
                                fontSize = 21.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Change machine",
                                tint = SlotOneColors.InkPrimary,
                            )
                        }
                        DropdownMenu(
                            expanded = pickerOpen,
                            onDismissRequest = { pickerOpen = false },
                            containerColor = Color.White,
                        ) {
                            machines.forEach { machine ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = machine.displayLabel,
                                            color = if (machine == activeMachine) SlotOneColors.Fest else SlotOneColors.InkPrimary,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    },
                                    trailingIcon = {
                                        Text(
                                            text = machine.vpin.orEmpty(),
                                            color = SlotOneColors.InkMuted,
                                            fontSize = 12.5.sp,
                                            fontFamily = FontFamily.Monospace,
                                        )
                                    },
                                    onClick = {
                                        pickerOpen = false
                                        onSelectMachine(machine.id)
                                    },
                                )
                            }
                        }
                    }

                    Surface(
                        modifier = Modifier.bounceClick(onClick = { openMachine(context, activeMachine) }),
                        shape = CircleShape,
                        color = SlotOneColors.Action,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Text(
                                text = "Vendekin",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = "Open Vendekin",
                                modifier = Modifier.size(13.dp),
                                tint = Color.White,
                            )
                        }
                    }
                }

                // V-Pin pill + stock count
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.78f))
                            .clickable(enabled = pin.isNotEmpty()) {
                                clipboard.setText(AnnotatedString(pin))
                                onCopiedVpin(pin)
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Text(
                            text = "V-Pin $pin",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = SlotOneColors.InkPrimary,
                        )
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Copy V-Pin",
                            modifier = Modifier.size(13.dp),
                            tint = SlotOneColors.InkSecondary,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.78f))
                            .clickable { editing = activeMachine },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit machine code",
                            modifier = Modifier.size(14.dp),
                            tint = SlotOneColors.InkSecondary,
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    if (inventory != null) {
                        StatusPill(
                            text = "${inventory.inStockCount} in stock",
                            bg = Color.White.copy(alpha = 0.85f),
                            fg = SlotOneColors.Fest,
                        )
                    }
                }

                // Live refresh status bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val isLive = captured != null && state.failedPin != pin
                    val statusLine = when {
                        captured == null && checking -> "Checking live stock…"
                        captured == null -> "No saved stock yet"
                        checking -> "Refreshing · $captured IST"
                        state.failedPin == pin -> "Saved · $captured IST"
                        else -> "Updated · $captured IST"
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            if (isLive && !checking) {
                                LivePulseDot(color = SlotOneColors.Fest, size = 5.5.dp)
                            }
                            Text(
                                text = statusLine,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = SlotOneColors.InkSecondary,
                            )
                        }
                        if (state.failedPin == pin) {
                            Text(
                                text = "Couldn’t refresh. Retrying in 5 min.",
                                fontSize = 11.5.sp,
                                color = SlotOneColors.Warning,
                            )
                        }
                    }

                    if (checking) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .padding(6.dp)
                                .size(16.dp),
                            strokeWidth = 2.dp,
                            color = SlotOneColors.Fest,
                        )
                    } else {
                        Surface(
                            modifier = Modifier
                                .size(30.dp)
                                .bounceClick(onClick = { refreshRequest++ }),
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.82f),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Refresh stock",
                                    modifier = Modifier.size(16.dp),
                                    tint = SlotOneColors.Fest,
                                )
                            }
                        }
                    }
                }
            }
        }

        if (inventory == null) {
            Text(
                text = if (state.failedPin == pin) {
                    "Check the V-Pin or open Vendekin for current stock."
                } else {
                    "Loading stock…"
                },
                modifier = Modifier.padding(vertical = 16.dp),
                color = SlotOneColors.InkSecondary,
            )
            return
        }

        // Category pills + Search toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (searching) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Find a snack or drink…") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SlotOneColors.Fest,
                        unfocusedBorderColor = SlotOneColors.HairlineStrong,
                        focusedContainerColor = SlotOneColors.Surface,
                        unfocusedContainerColor = SlotOneColors.Surface,
                    ),
                    modifier = Modifier.weight(1f),
                )
            } else {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    (listOf("All") + inventory.categories).forEach { label ->
                        val count = categoryCounts[label] ?: 0
                        FilterChipPill(
                            label = if (count > 0) "$label · $count" else label,
                            selected = category == label,
                            onClick = { category = label },
                        )
                    }
                }
            }
            Surface(
                modifier = Modifier
                    .size(38.dp)
                    .bounceClick(onClick = {
                        searching = !searching
                        category = "All"
                        query = ""
                    }),
                shape = CircleShape,
                color = if (searching) SlotOneColors.Action else SlotOneColors.Surface,
                border = if (searching) null else BorderStroke(1.dp, SlotOneColors.Hairline),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (searching) Icons.Rounded.Close else Icons.Outlined.Search,
                        contentDescription = if (searching) "Close search" else "Search products",
                        tint = if (searching) Color.White else SlotOneColors.InkPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        if (products.isEmpty()) {
            Text(
                text = "No products match your search.",
                color = SlotOneColors.InkMuted,
                fontSize = 14.sp,
                modifier = Modifier.padding(vertical = 12.dp),
            )
        }

        androidx.compose.runtime.key(pin, category, query) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(142.dp),
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 108.dp),
            ) {
                items(products, key = { "${it.id}:${it.name}" }) { product ->
                    ProductTile(product)
                }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        text = "Refreshes automatically every 5 min while browsing. Confirm availability in Vendekin before paying.",
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        color = SlotOneColors.InkMuted,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ProductTile(product: CraveboxItem) {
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

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (soldOut) 0.58f else 1f),
        shape = RoundedCornerShape(20.dp),
        color = SlotOneColors.Surface,
        border = BorderStroke(1.dp, SlotOneColors.Hairline),
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(90.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFFF8F7FC)),
                contentAlignment = Alignment.Center,
            ) {
                val photo = image
                if (photo != null) {
                    Image(photo, null, Modifier.size(78.dp))
                } else if (product.thumbnailAsset == null) {
                    ToolArt(CampusToolTab.CRAVEBOX, Modifier.size(46.dp))
                }
            }
            Text(
                text = product.name,
                modifier = Modifier.padding(top = 8.dp, start = 2.dp, end = 2.dp),
                fontSize = 13.5.sp,
                lineHeight = 17.5.sp,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                fontWeight = FontWeight.SemiBold,
                color = SlotOneColors.InkPrimary,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, start = 2.dp, end = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (product.price % 1.0 == 0.0) "₹${product.price.toInt()}" else "₹${product.price}",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = SlotOneColors.InkPrimary,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
                val (badgeText, badgeBg, badgeFg) = when {
                    soldOut -> Triple("Sold out", SlotOneColors.SurfaceMuted, SlotOneColors.InkMuted)
                    left <= 3 -> Triple("$left left", SlotOneColors.WarningSoft, SlotOneColors.Warning)
                    else -> Triple("$left left", SlotOneColors.BufferSoft, SlotOneColors.Buffer)
                }
                StatusPill(text = badgeText, bg = badgeBg, fg = badgeFg)
            }
        }
    }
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

// ===========================================================================
// Shared minimal controls
// ===========================================================================

@Composable
private fun FilterChipPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier.bounceClick(onClick = onClick),
        shape = CircleShape,
        color = if (selected) SlotOneColors.Action else SlotOneColors.Surface,
        border = if (selected) null else BorderStroke(1.dp, SlotOneColors.Hairline),
    ) {
        Text(
            text = label,
            fontSize = 12.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) SlotOneColors.OnAction else SlotOneColors.InkSecondary,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
        )
    }
}

@Composable
private fun SectionLabelRow(
    title: String,
    trailing: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = SlotOneColors.InkSecondary,
        )
        Text(
            text = trailing,
            fontSize = 12.sp,
            color = SlotOneColors.InkMuted,
        )
    }
}
