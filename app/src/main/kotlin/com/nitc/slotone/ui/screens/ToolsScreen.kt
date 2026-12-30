package com.nitc.slotone.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.browser.customtabs.CustomTabsIntent
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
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
import com.nitc.slotone.engine.CampusToolsEngine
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

    Column(modifier = Modifier.fillMaxSize()) {
        ToolSelector(state.activeTool, onSelectTool)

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
// 1. BUS TIMINGS (100% Offline-first NITC Campus Shuttle)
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
        contentPadding = PaddingValues(start = 21.dp, end = 21.dp, top = 4.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                stops.forEach { stop ->
                    val selected = stop == activeStop
                    Box(
                        Modifier.weight(1f).clip(CircleShape)
                            .background(if (selected) SlotOneColors.Action else SlotOneColors.SurfaceSubtle)
                            .clickable { onSelectStop(stop) }.padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(CampusToolsEngine.shortStopLabel(stop), fontSize = 13.sp, fontWeight = FontWeight.Bold,
                            color = if (selected) Color.White else SlotOneColors.InkSecondary)
                    }
                }
            }
        }

        item {
            val next = departures.firstOrNull()
            if (next != null) {
                val day = when (serviceDay) {
                    today -> CampusToolsEngine.formatCountdown(next.minutesFromNow)
                    today.plusDays(1) -> "Tomorrow"
                    else -> serviceDay.dayOfWeek.getDisplayName(JavaTextStyle.FULL, Locale.ENGLISH)
                }
                ShuttleTicket(activeStop, next, day)
            } else if (state.assetsLoaded) Text("No weekday service listed for this stop.")
        }
        if (departures.size > 1) {
            item {
                SectionLabelRow(
                    title = if (sameDay) "Later today" else "Later on ${serviceDay.dayOfWeek.getDisplayName(JavaTextStyle.FULL, Locale.ENGLISH)}",
                    trailing = "Weekdays · IST",
                )
            }
            items(departures.size - 1) { index -> BusTripRow(departures[index + 1], false) }
        }

        // Earlier buses (collapsible)
        if (earlier.isNotEmpty() && !CampusToolsEngine.isWeekend(today)) {
            item(key = "bus_earlier_toggle") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showEarlier = !showEarlier }
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (showEarlier) "Hide ${earlier.size} earlier buses" else "Show ${earlier.size} earlier buses",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SlotOneColors.InkSecondary,
                    )
                    Icon(
                        imageVector = if (showEarlier) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        tint = SlotOneColors.InkMuted,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            if (showEarlier) {
                items(earlier) { BusTripRow(it, true) }
            }
        }
    }
}

@Composable
private fun ShuttleTicket(from: String, next: ResolvedBusTrip, day: String) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(CampusToolTab.BUS.paper)) {
        Row(Modifier.padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Next shuttle · $day", color = SlotOneColors.Accent, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(next.depart12h, color = SlotOneColors.InkPrimary, fontSize = 34.sp,
                    letterSpacing = (-1.2).sp, fontWeight = FontWeight.Bold)
                Text("${next.trip.bus} from $from", color = SlotOneColors.InkSecondary, fontSize = 13.sp)
            }
            ToolArt(CampusToolTab.BUS, Modifier.size(80.dp))
        }
        Canvas(Modifier.fillMaxWidth().height(18.dp)) {
            drawLine(SlotOneColors.Accent.copy(alpha = .32f), Offset(0f, center.y), Offset(size.width, center.y),
                1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())))
            drawCircle(SlotOneColors.Canvas, center.y, Offset(0f, center.y))
            drawCircle(SlotOneColors.Canvas, center.y, Offset(size.width, center.y))
        }
        Column(Modifier.padding(start = 20.dp, bottom = 18.dp, end = 14.dp)) {
            Text("To ${next.trip.destination}", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = SlotOneColors.InkPrimary)
            val stops = next.trip.route.dropLastWhile { CampusToolsEngine.shortStopLabel(it) == CampusToolsEngine.shortStopLabel(next.trip.destination) }
            if (stops.isNotEmpty()) Text("Via " + stops.joinToString("  →  "), fontSize = 13.sp,
                lineHeight = 19.sp, color = SlotOneColors.InkSecondary)
        }
    }
}

@Composable
private fun BusTripRow(item: ResolvedBusTrip, muted: Boolean) {
    val ink = if (muted) SlotOneColors.InkMuted else SlotOneColors.InkPrimary
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(item.depart12h, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = ink,
                style = TextStyle(fontFeatureSettings = "tnum"))
            Text(item.trip.destination, fontSize = 15.sp, color = ink, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(item.trip.bus, fontSize = 13.sp, color = SlotOneColors.InkMuted)
        }
        if (item.trip.route.isNotEmpty()) Text(item.trip.route.joinToString("  →  "), fontSize = 12.sp,
            lineHeight = 17.sp, color = SlotOneColors.InkMuted, modifier = Modifier.padding(top = 3.dp))
        HorizontalDivider(Modifier.padding(top = 13.dp), color = SlotOneColors.Hairline)
    }
}

// ===========================================================================
// 2. MESS MENU (7-day NITC cycle + live caterer/flags/alternatives)
// ===========================================================================

@Composable
private fun MessToolsContent(
    state: CampusToolsUiState,
    selectedMessCode: String,
    today: LocalDate,
    nowMinutes: Int,
    onOpenMessPicker: () -> Unit,
) {
    var selectedDate by remember(today) { mutableStateOf(today) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    val weekDays = remember(today) { (0L..6L).map { today.plusDays(it) } }
    val meals = remember(state.messDataset, selectedDate, today, nowMinutes, state.messFlags) {
        CampusToolsEngine.resolveMealsForDate(
            dataset = state.messDataset,
            date = selectedDate,
            today = today,
            nowMinutes = nowMinutes,
            flags = state.messFlags,
        )
    }
    val searchMatches = remember(state.messDataset, searchQuery) {
        if (searchQuery.trim().length >= 2) CampusToolsEngine.searchMessDishes(state.messDataset, searchQuery)
        else emptyList()
    }
    val featured = meals.firstOrNull { it.state == MealTimeState.NOW || it.state == MealTimeState.NEXT }
    val catererName = state.messCaterers[selectedMessCode]?.catererName

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 21.dp, end = 21.dp, top = 4.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Mess selector + search toggle
        item(key = "mess_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .bounceClick(onClick = onOpenMessPicker),
                    shape = CircleShape,
                    color = SlotOneColors.Surface,
                    border = BorderStroke(1.dp, SlotOneColors.Hairline),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Mess $selectedMessCode",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = SlotOneColors.InkPrimary,
                        )
                        if (!catererName.isNullOrBlank()) {
                            Text(
                                text = "· $catererName",
                                fontSize = 13.sp,
                                color = SlotOneColors.InkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Change mess",
                            tint = SlotOneColors.InkMuted,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (searchOpen) SlotOneColors.AccentSoft else SlotOneColors.Surface)
                        .clickable {
                            searchOpen = !searchOpen
                            if (!searchOpen) searchQuery = ""
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (searchOpen) Icons.Rounded.Close else Icons.Outlined.Search,
                        contentDescription = "Search dishes",
                        tint = if (searchOpen) SlotOneColors.Accent else SlotOneColors.InkSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        if (searchOpen) {
            item(key = "mess_search_field") {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Find Biriyani, Masala Dosa, Paneer…") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SlotOneColors.AccentButton,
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
                        text = "No dishes matching “${searchQuery.trim()}” in the 7-day cycle.",
                        fontSize = 14.sp,
                        color = SlotOneColors.InkMuted,
                        modifier = Modifier.padding(vertical = 18.dp),
                    )
                }
            } else {
                items(searchMatches, key = { "${it.cycleDay}_${it.mealName}" }) { match ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedDate = weekDays.first { it.dayOfWeek.value == match.cycleDay }
                                searchOpen = false
                                searchQuery = ""
                            }.padding(vertical = 8.dp),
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
                                text = match.timeWindow,
                                fontSize = 11.5.sp,
                                fontFamily = FontFamily.Monospace,
                                color = SlotOneColors.InkMuted,
                            )
                        }
                        Text(
                            text = match.matchedItems.joinToString(" · "),
                            fontSize = 13.5.sp,
                            color = SlotOneColors.Accent,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    HorizontalDivider(thickness = 0.75.dp, color = SlotOneColors.Hairline)
                }
            }
        } else {
            // 7-day strip with signature hand-drawn circle
            item(key = "mess_day_strip") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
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
                                .weight(1f).padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = dowShort.uppercase(Locale.ENGLISH),
                                fontSize = 10.5.sp,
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
                                    fontSize = 15.sp,
                                    fontWeight = if (active || isToday) FontWeight.Bold else FontWeight.Medium,
                                    color = if (active) SlotOneColors.Accent else SlotOneColors.InkPrimary,
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                )
                            }
                        }
                    }
                }
            }

            if (featured != null) {
                item(key = "featured_${featured.meal.meal}") { MessMealCard(featured, featured = true) }
            }
            items(meals.filterNot { it == featured }, key = { "${selectedDate}_${it.meal.meal}" }) { resolved ->
                MessMealCard(resolved = resolved)
            }

            // Live Alternatives (only shown when Campus API returns active entries)
            if (state.messAlternatives.isNotEmpty()) {
                item(key = "mess_alts_header") {
                    SectionLabelRow(
                        title = "Alternatives nearby",
                        trailing = "${state.messAlternatives.size} active",
                    )
                }
                items(state.messAlternatives, key = { it.id }) { alt ->
                    MessAlternativeRow(alt = alt)
                    HorizontalDivider(thickness = 0.75.dp, color = SlotOneColors.Hairline)
                }
            }
        }
    }
}

@Composable
private fun MessMealCard(resolved: ResolvedMessMeal, featured: Boolean = false) {
    val meal = resolved.meal
    var expanded by rememberSaveable { mutableStateOf(false) }
    val past = resolved.state == MealTimeState.PAST
    val colour = if (past) SlotOneColors.InkMuted else SlotOneColors.InkPrimary
    Column(
        if (featured) Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
            .background(CampusToolTab.MESS.paper).padding(18.dp) else Modifier.fillMaxWidth(),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                if (featured) Text(if (resolved.state == MealTimeState.NOW) "Serving now" else "Up next",
                    fontSize = 13.sp, color = SlotOneColors.Warning, fontWeight = FontWeight.Bold)
                Text(meal.meal, fontSize = if (featured) 26.sp else 18.sp,
                    color = colour, fontWeight = FontWeight.Bold)
                Text(meal.timeWindow.replace(" - ", " – "), fontSize = 12.sp, color = SlotOneColors.InkSecondary)
            }
            if (resolved.flagged) Text("Popular", fontSize = 12.sp, color = SlotOneColors.Warning, fontWeight = FontWeight.Bold)
            if (featured) ToolArt(CampusToolTab.MESS, Modifier.size(70.dp))
        }
        Text(meal.items.joinToString("  ·  "), fontSize = if (featured) 16.sp else 14.sp, lineHeight = 22.sp,
            fontWeight = FontWeight.Medium, color = colour, modifier = Modifier.padding(top = 8.dp))
        if (resolved.notes.isNotEmpty()) Text(resolved.notes.joinToString(" · "), fontSize = 13.sp, color = SlotOneColors.Warning)
        if (meal.extras.isNotEmpty()) {
            Row(Modifier.clickable { expanded = !expanded }.padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(if (expanded) "Hide sides" else "Sides & staples (${meal.extras.size})",
                    fontSize = 13.sp, color = SlotOneColors.InkSecondary, fontWeight = FontWeight.SemiBold)
                Icon(if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    null, tint = SlotOneColors.InkSecondary, modifier = Modifier.size(18.dp))
            }
            if (expanded) Text(meal.extras.joinToString(", "), fontSize = 13.sp, lineHeight = 19.sp, color = SlotOneColors.InkSecondary)
        }
        if (!featured) HorizontalDivider(Modifier.padding(top = 6.dp), color = SlotOneColors.Hairline)
    }
}

@Composable
private fun MessAlternativeRow(alt: MessAlternative) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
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

// ===========================================================================
// 3. LAUNDRY (Live Campus API status + Offline Cycle Timer + LG Lounge shortcut)
// ===========================================================================

@Composable
private fun LaundryToolsContent(
    state: CampusToolsUiState,
    selectedLocation: String,
    onSelectLocation: (String) -> Unit,
    onRefresh: () -> Unit,
    onStartTimer: (String, Int) -> Unit,
    onClearTimer: () -> Unit,
) {
    val context = LocalContext.current
    var kindFilter by remember { mutableStateOf("all") }

    val status = state.laundryStatus
    val locations = remember(status) {
        listOf("all") + (status?.locations.orEmpty().sorted())
    }
    LaunchedEffect(Unit) {
        if (!state.laundryLoading) onRefresh()
    }
    val location = locations.firstOrNull { it.equals(selectedLocation, true) } ?: "all"
    val localMachines = remember(status, location) {
        status?.machines.orEmpty().filter { location == "all" || it.location.equals(location, true) }
            .sortedWith(compareBy<LaundryMachine> { !it.state.equals("available", true) }
                .thenBy { it.remainingMin }.thenBy { it.name })
    }
    val filtered = remember(localMachines, kindFilter) {
        localMachines.filter { kindFilter == "all" || it.kind.equals(kindFilter, true) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 21.dp, end = 21.dp, top = 4.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    locations.forEach { loc ->
                        FilterChipPill(if (loc == "all") "All" else loc.uppercase(Locale.ENGLISH), loc == location) {
                            onSelectLocation(loc)
                        }
                    }
                }
                IconButton(onClick = onRefresh, enabled = !state.laundryLoading) {
                    if (state.laundryLoading) CircularProgressIndicator(Modifier.size(19.dp), strokeWidth = 2.dp)
                    else Icon(Icons.Rounded.Refresh, "Refresh availability", tint = SlotOneColors.InkSecondary)
                }
            }
        }
        item {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(CampusToolTab.LAUNDRY.paper)
                .padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val label = when {
                        status == null && state.laundryLoading -> "Checking machines…"
                        status == null -> "Status unavailable"
                        state.laundryError != null || status.stale -> "Last known availability"
                        else -> "Free machines"
                    }
                    Text(label, Modifier.weight(1f), fontWeight = FontWeight.Bold, color = SlotOneColors.InkPrimary, fontSize = 17.sp)
                    Row(Modifier.clickable { launchLgLaundryLounge(context) }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text("LG Lounge ", color = SlotOneColors.Buffer, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, "Open LG Laundry Lounge", Modifier.size(15.dp), tint = SlotOneColors.Buffer)
                    }
                }
                if (status != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("washer" to "Washers", "dryer" to "Dryers").forEach { (key, label) ->
                            val group = localMachines.filter { it.kind.equals(key, true) }
                            val free = group.count { it.state.equals("available", true) }
                            val counts = when {
                                location != "all" -> free to group.size
                                key == "washer" -> status.summary.washersFree to status.summary.washersTotal
                                else -> status.summary.dryersFree to status.summary.dryersTotal
                            }
                            val active = kindFilter == key
                            Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                                .background(if (active) Color.White else Color.Transparent)
                                .clickable { kindFilter = if (active) "all" else key }.padding(vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.size(84.dp), contentAlignment = Alignment.Center) {
                                    Canvas(Modifier.fillMaxSize().padding(5.dp)) {
                                        val stroke = Stroke(7.dp.toPx(), cap = StrokeCap.Round)
                                        drawArc(Color(0xFFB8DFD8), 130f, 280f, false, style = stroke)
                                        if (counts.second > 0 && counts.first > 0) {
                                            drawArc(if (key == "washer") SlotOneColors.Buffer else SlotOneColors.Accent,
                                                130f, 280f * counts.first / counts.second, false, style = stroke)
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(if (counts.second > 0) counts.first.toString() else "–", fontSize = 26.sp,
                                            color = SlotOneColors.InkPrimary, fontWeight = FontWeight.Bold)
                                        Text("of ${counts.second}", fontSize = 12.sp, color = SlotOneColors.InkSecondary)
                                    }
                                }
                                Text(label, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = SlotOneColors.InkPrimary)
                            }
                        }
                    }
                } else if (!state.laundryLoading) {
                    Text("Refresh to try again. Your cycle timer works offline.", color = SlotOneColors.InkSecondary, fontSize = 14.sp)
                }
            }
        }
        item { LaundryCycleTimerCard(state.laundryTimer, onStartTimer, onClearTimer) }
        if (status != null) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(when (kindFilter) {
                        "washer" -> "Washers"
                        "dryer" -> "Dryers"
                        else -> "All machines"
                    }, Modifier.weight(1f), color = SlotOneColors.InkPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    if (kindFilter != "all") Text("Show all", Modifier.clickable { kindFilter = "all" }.padding(8.dp),
                        color = SlotOneColors.Accent, fontSize = 14.sp)
                }
            }
            if (filtered.isEmpty()) item { Text("No machines here.", color = SlotOneColors.InkMuted) }
            items(filtered) { machine ->
                LaundryMachineRow(machine)
                HorizontalDivider(color = SlotOneColors.Hairline)
            }
        }
    }
}

@Composable
private fun LaundryCycleTimerCard(
    timer: LaundryTimerState?,
    onStart: (String, Int) -> Unit,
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

    SurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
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
                    Icon(Icons.Rounded.Timer, null, tint = SlotOneColors.InkSecondary, modifier = Modifier.size(18.dp))
                    Text(
                        text = "Cycle timer",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = SlotOneColors.InkPrimary,
                    )
                }
                if (timer != null) {
                    Text(
                        text = "Clear",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SlotOneColors.InkMuted,
                        modifier = Modifier.clickable(onClick = onClear),
                    )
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
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Column {
                        Text(
                            text = if (done) "Cycle complete" else CampusToolsEngine.formatRemainingSeconds(remainingMs / 1000L),
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (done) SlotOneColors.Safe else SlotOneColors.InkPrimary,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                        )
                        Text(
                            text = "${timer.label} · ${timer.durationMinutes} min",
                            fontSize = 12.5.sp,
                            color = SlotOneColors.InkMuted,
                        )
                    }
                    if (!done) {
                        LivePulseDot(color = SlotOneColors.Accent, size = 7.dp)
                    }
                }
                AnimatedProgressBar(
                    progress = progress,
                    color = if (done) SlotOneColors.Safe else SlotOneColors.AccentButton,
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(
                        "Quick wash" to 25,
                        "Wash" to 35,
                        "Dry" to 45,
                    ).forEach { (label, mins) ->
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .bounceClick(haptic = true, onClick = { onStart(label, mins) }),
                            shape = RoundedCornerShape(14.dp),
                            color = SlotOneColors.SurfaceSubtle,
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 11.dp, horizontal = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = "${mins}m",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SlotOneColors.InkPrimary,
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                )
                                Text(
                                    text = label,
                                    fontSize = 11.5.sp,
                                    color = SlotOneColors.InkMuted,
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

@Composable
private fun LaundryMachineRow(machine: LaundryMachine) {
    val available = machine.state.equals("available", ignoreCase = true)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 11.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = machine.name,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = SlotOneColors.InkPrimary,
            )
            Text(
                text = listOfNotNull(
                    machine.locationLabel.ifBlank { machine.location.uppercase(Locale.ENGLISH) }.takeIf { it.isNotBlank() },
                    machine.kind.replaceFirstChar { it.uppercase() }.takeIf { it.isNotBlank() },
                ).joinToString(" · "),
                fontSize = 12.sp,
                color = SlotOneColors.InkMuted,
            )
        }
        val (statusText, bg, fg) = when {
            available -> Triple("Free", SlotOneColors.SafeSoft, SlotOneColors.Safe)
            machine.doorOpen -> Triple("Door open", SlotOneColors.WarningSoft, SlotOneColors.Warning)
            machine.remainingMin > 0 -> Triple("${machine.remainingMin}m left", SlotOneColors.AccentSoft, SlotOneColors.Accent)
            else -> Triple(machine.state.replaceFirstChar { it.uppercase() }, SlotOneColors.SurfaceMuted, SlotOneColors.InkSecondary)
        }
        StatusPill(text = statusText, bg = bg, fg = fg, mono = machine.remainingMin > 0)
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
// 4. CRAVEBOX (on-device catalog refresh + official Vendekin checkout)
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
                OutlinedTextField(value = pin, onValueChange = { pin = it.filter { c -> c in '0'..'9' }.take(6) },
                    label = { Text("6 digits on the machine") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            },
            confirmButton = {
                TextButton(enabled = CampusToolsEngine.machineUrl(pin) != null, onClick = {
                    onUpdateMachinePin(machine.id, pin)
                    editing = null
                }) { Text("Save") }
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
        Text(if (state.assetsLoaded) "Machine list unavailable" else "Loading machines…", Modifier.padding(20.dp))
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
            DateTimeFormatter.ofPattern("d MMM yyyy · h:mm a", Locale.ENGLISH)
                .withZone(ZoneId.of("Asia/Kolkata")).format(Instant.parse(it.fetchedAt))
        }
    }
    var pickerOpen by remember { mutableStateOf(false) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable(pin) { mutableStateOf("All") }
    LaunchedEffect(inventory?.categories) {
        if (category !in inventory?.categories.orEmpty()) category = "All"
    }
    val products = remember(inventory, query, category) {
        val needle = query.trim()
        inventory?.items.orEmpty().filter { item ->
            (category == "All" || category == item.category) && item.name.contains(needle, ignoreCase = true)
        }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(CampusToolTab.CRAVEBOX.paper)
            .padding(start = 15.dp, end = 12.dp, top = 10.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    Row(Modifier.clickable { pickerOpen = true }.padding(vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(activeMachine.displayLabel, Modifier.weight(1f, fill = false),
                            fontWeight = FontWeight.Bold, color = SlotOneColors.InkPrimary, fontSize = 22.sp)
                        Icon(Icons.Rounded.KeyboardArrowDown, "Change machine", tint = SlotOneColors.InkPrimary)
                    }
                    DropdownMenu(expanded = pickerOpen, onDismissRequest = { pickerOpen = false }, containerColor = Color.White) {
                        machines.forEach { machine ->
                            DropdownMenuItem(
                                text = {
                                    Text(machine.displayLabel, color = if (machine == activeMachine) SlotOneColors.Fest else SlotOneColors.InkPrimary,
                                        fontWeight = FontWeight.Bold)
                                },
                                trailingIcon = { Text(machine.vpin.orEmpty(), color = SlotOneColors.InkMuted, fontSize = 13.sp) },
                                onClick = {
                                    pickerOpen = false
                                    onSelectMachine(machine.id)
                                },
                            )
                        }
                    }
                }
                Row(Modifier.clip(CircleShape).background(SlotOneColors.Action)
                    .clickable { openMachine(context, activeMachine) }.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("Vendekin  ", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, "Check current stock and buy", Modifier.size(14.dp), tint = Color.White)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.clickable(enabled = pin.isNotEmpty()) {
                    clipboard.setText(AnnotatedString(pin))
                    onCopiedVpin(pin)
                }.padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("V-Pin $pin  ", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = SlotOneColors.InkSecondary)
                    Icon(Icons.Rounded.ContentCopy, "Copy V-Pin", Modifier.size(14.dp), tint = SlotOneColors.InkSecondary)
                }
                Icon(Icons.Rounded.Edit, "Edit machine code", Modifier.clickable { editing = activeMachine }
                    .padding(horizontal = 12.dp, vertical = 8.dp).size(16.dp), tint = SlotOneColors.InkSecondary)
                Spacer(Modifier.weight(1f))
                if (inventory != null) Text("${inventory.inStockCount} products", color = SlotOneColors.Fest,
                    fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                val label = when {
                    captured == null && checking -> "Checking stock…"
                    captured == null -> "No saved stock"
                    state.failedPin == pin -> "Saved · $captured IST"
                    else -> "Updated · $captured IST"
                }
                Column(Modifier.weight(1f)) {
                    Text(label, fontSize = 12.sp, color = SlotOneColors.InkSecondary)
                    if (state.failedPin == pin) {
                        Text("Couldn’t refresh. Retrying in 5 min.", fontSize = 12.sp, color = SlotOneColors.InkSecondary)
                    }
                }
                if (checking) {
                    CircularProgressIndicator(Modifier.padding(8.dp).size(16.dp), strokeWidth = 2.dp, color = SlotOneColors.Fest)
                } else {
                    IconButton(onClick = { refreshRequest++ }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Refresh, "Refresh stock", Modifier.size(18.dp), tint = SlotOneColors.Fest)
                    }
                }
            }
        }
        if (inventory == null) {
            Text(if (state.failedPin == pin) "Check the V-Pin or open Vendekin for current stock." else "Loading stock…",
                Modifier.padding(vertical = 16.dp), color = SlotOneColors.InkSecondary)
            return
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (searching) {
                OutlinedTextField(value = query, onValueChange = { query = it },
                    placeholder = { Text("Find a product") }, singleLine = true,
                    shape = RoundedCornerShape(16.dp), modifier = Modifier.weight(1f))
            } else {
                Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (listOf("All") + inventory.categories).forEach { label ->
                        FilterChipPill(label, category == label) { category = label }
                    }
                }
            }
            IconButton(onClick = {
                searching = !searching
                category = "All"
                query = ""
            }) {
                Icon(if (searching) Icons.Rounded.Close else Icons.Outlined.Search,
                    if (searching) "Close search" else "Search products", tint = SlotOneColors.InkPrimary)
            }
        }
        if (products.isEmpty()) {
            Text("No products match your search.", color = SlotOneColors.InkMuted, fontSize = 14.sp)
        }
        androidx.compose.runtime.key(pin, category, query) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(142.dp),
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 108.dp),
            ) {
                items(products, key = { "${it.id}:${it.name}" }) { product -> ProductTile(product) }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text("Stock refreshes every 5 minutes while you browse. Confirm the V-Pin and availability in Vendekin before paying.",
                        fontSize = 12.sp, lineHeight = 17.sp, color = SlotOneColors.InkMuted)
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
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White).padding(12.dp)) {
        Box(Modifier.fillMaxWidth().height(84.dp), contentAlignment = Alignment.Center) {
            val photo = image
            if (photo != null) Image(photo, null, Modifier.size(80.dp))
            else if (product.thumbnailAsset == null) ToolArt(CampusToolTab.CRAVEBOX, Modifier.size(48.dp))
        }
        Text(product.name, modifier = Modifier.padding(top = 7.dp), fontSize = 14.sp,
            lineHeight = 18.sp, minLines = 2, fontWeight = FontWeight.SemiBold, color = SlotOneColors.InkPrimary)
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            Text(if (product.price % 1.0 == 0.0) "₹${product.price.toInt()}" else "₹${product.price}",
                fontSize = 16.sp, fontWeight = FontWeight.Bold, color = SlotOneColors.InkPrimary)
            val left = product.left ?: 0
            Text(if (left > 0) "$left left" else "Sold out", fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                color = if (left <= 3) SlotOneColors.Warning else SlotOneColors.Buffer)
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
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) SlotOneColors.OnAction else SlotOneColors.InkSecondary,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun SectionLabelRow(
    title: String,
    trailing: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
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
