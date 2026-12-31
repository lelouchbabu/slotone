package com.nitc.slotone.ui.screens

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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

    Column(modifier = Modifier.fillMaxSize()) {
        ToolSelector(
            selected = state.activeTool,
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

private val toolPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 20.dp)

@Composable
private fun Rule() = HorizontalDivider(color = SlotOneColors.Hairline)

@Composable
private fun Note(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, fontSize = 13.sp, lineHeight = 18.sp, color = SlotOneColors.InkMuted)
}

@Composable
private fun Heading(text: String) {
    Text(text, Modifier.padding(top = 24.dp, bottom = 8.dp), fontSize = 19.sp,
        fontWeight = FontWeight.Bold, color = SlotOneColors.InkPrimary)
}

@Composable
private fun ToolSelector(selected: CampusToolTab, onSelect: (CampusToolTab) -> Unit) {
    val c = SlotOneColors
    Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
        HorizontalDivider(Modifier.align(Alignment.BottomCenter), color = c.Hairline)
        LazyRow(Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.SpaceBetween) {
            items(CampusToolTab.entries) { tool ->
                val active = selected == tool
                val label = tool.label
                val line = c.Accent
                Box(Modifier.clip(RoundedCornerShape(10.dp))
                    .selectable(active, role = Role.Tab) { onSelect(tool) }
                    .drawBehind {
                        if (active) drawLine(line, Offset(0f, size.height), Offset(size.width, size.height),
                            5.dp.toPx(), StrokeCap.Round)
                    }.padding(horizontal = 7.dp, vertical = 15.dp)) {
                    Text(label, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                        color = if (active) c.Accent else c.InkMuted)
                }
            }
        }
    }
}

@Composable
private fun LocationTitle(label: String, name: String, onClick: () -> Unit) {
    Column(Modifier.clickable(onClick = onClick).padding(vertical = 16.dp)) {
        Note(label)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(name, Modifier.weight(1f, fill = false), fontSize = 23.sp, lineHeight = 28.sp,
                letterSpacing = (-.6).sp, fontWeight = FontWeight.Bold, color = SlotOneColors.InkPrimary)
            Icon(Icons.Rounded.KeyboardArrowDown, "Change selection", tint = SlotOneColors.InkMuted)
        }
    }
}

@Composable
private fun LocationPicker(
    label: String,
    selected: String,
    choices: List<String>,
    onSelect: (String) -> Unit,
    displayName: (String) -> String = { it },
) {
    var open by remember { mutableStateOf(false) }
    Box {
        LocationTitle(label, displayName(selected)) { open = true }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = SlotOneColors.SurfaceElevated) {
            choices.forEach { value ->
                DropdownMenuItem(
                    text = {
                        Text(displayName(value), color = if (value == selected) SlotOneColors.Accent else SlotOneColors.InkPrimary)
                    },
                    onClick = { open = false; onSelect(value) },
                )
            }
        }
    }
}

@Composable
private fun RefreshAction(loading: Boolean, onClick: () -> Unit) {
    IconButton(enabled = !loading, onClick = onClick) {
        if (loading) CircularProgressIndicator(Modifier.size(19.dp), strokeWidth = 2.dp)
        else Icon(Icons.Rounded.Refresh, "Refresh", tint = SlotOneColors.InkSecondary)
    }
}

@Composable
private fun SearchAction(open: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(if (open) Icons.Rounded.Close else Icons.Outlined.Search,
            if (open) "Close search" else "Search", tint = SlotOneColors.InkPrimary)
    }
}

@Composable
private fun SearchField(query: String, hint: String, onQueryChange: (String) -> Unit) {
    OutlinedTextField(
        value = query, onValueChange = onQueryChange, singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        shape = RoundedCornerShape(15.dp),
        placeholder = { Text(hint) },
        leadingIcon = { Icon(Icons.Outlined.Search, null) },
    )
}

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

    LazyColumn(Modifier.fillMaxSize(), contentPadding = toolPadding) {
        item {
            LocationPicker("Boarding at", activeStop, stops, onSelectStop)
            val next = departures.firstOrNull()
            if (next == null) {
                Note(if (state.assetsLoaded) "No weekday service listed for this stop." else "Loading departures…")
            } else {
                val day = when (serviceDay) {
                    today -> "Today"
                    today.plusDays(1) -> "Tomorrow"
                    else -> serviceDay.dayOfWeek.getDisplayName(JavaTextStyle.FULL, Locale.ENGLISH)
                }
                val whenLabel = when {
                    !sameDay -> day
                    next.status == BusTripStatus.BOARDING -> "Boarding now"
                    else -> "Leaves ${CampusToolsEngine.formatCountdown(next.minutesFromNow)}"
                }
                val c = SlotOneColors
                val cardShape = RoundedCornerShape(24.dp)
                Column(
                    Modifier.fillMaxWidth().clip(cardShape).background(if (c.dark) c.Surface else c.AccentSoft)
                        .then(if (c.dark) Modifier.border(1.dp, c.Hairline, cardShape) else Modifier),
                ) {
                    Column(Modifier.padding(start = 20.dp, top = 18.dp, end = 20.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(whenLabel, Modifier.weight(1f), color = c.Accent, fontWeight = FontWeight.Bold)
                            Text(next.trip.bus, color = c.InkSecondary, fontSize = 13.sp)
                        }
                        Row {
                            Text(next.depart12h.substringBefore(" "), Modifier.alignByBaseline(),
                                fontSize = 54.sp, lineHeight = 62.sp, letterSpacing = (-2.6).sp,
                                fontWeight = FontWeight.Bold, color = c.InkPrimary)
                            Text(next.depart12h.substringAfter(" "), Modifier.alignByBaseline().padding(start = 6.dp),
                                fontSize = 18.sp, color = c.InkSecondary, fontWeight = FontWeight.Bold)
                        }
                    }
                    TicketRoute(next)
                    CampusShuttle()
                }
                if (departures.size > 1) {
                    Heading(if (sameDay) "Later today" else "More departures · $day")
                }
            }
        }
        items(departures.drop(1)) { DepartureRow(it, sameDay) }
        if (!CampusToolsEngine.isWeekend(today) && earlier.isNotEmpty()) {
            item {
                TextButton(onClick = { showEarlier = !showEarlier }) {
                    Text("Earlier today (${earlier.size})")
                    Icon(if (showEarlier) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown, null)
                }
            }
            if (showEarlier) items(earlier) { DepartureRow(it, false) }
        }
    }
}

@Composable
private fun TicketRoute(next: ResolvedBusTrip) {
    val trip = next.trip
    val c = SlotOneColors
    var expanded by remember(trip) { mutableStateOf(false) }
    val stops = remember(trip) {
        listOf(trip.from) + trip.route.dropWhile { it.equals(trip.from, ignoreCase = true) }
    }
    Canvas(Modifier.fillMaxWidth().height(20.dp)) {
        val notch = 9.dp.toPx()
        for (x in listOf(0f, size.width)) drawCircle(c.Canvas, notch, Offset(x, center.y))
        val count = (size.width / 10.dp.toPx()).toInt().coerceAtLeast(1)
        val step = (size.width - 4 * notch) / count
        repeat(count) { index ->
            val x = 2 * notch + index * step
            drawLine(c.AccentBorder, Offset(x, center.y), Offset(x + step * .5f, center.y),
                1.4.dp.toPx(), StrokeCap.Round)
        }
    }
    val canExpand = stops.size > 1
    Row(Modifier.fillMaxWidth().clickable(enabled = canExpand,
        onClickLabel = if (expanded) "Hide route" else "Show route") { expanded = !expanded }
        .padding(horizontal = 20.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 6.dp)) {
            Text("To ${trip.destination}", color = c.InkPrimary,
                fontWeight = FontWeight.Bold, fontSize = 18.sp)
            if (!expanded) RouteNote(next)
        }
        if (canExpand) Icon(if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
            null, Modifier.size(24.dp), tint = c.Accent)
    }
    AnimatedVisibility(visible = expanded) {
        Column(Modifier.padding(horizontal = 21.dp, vertical = 4.dp)) {
            stops.forEachIndexed { index, stop ->
                val endpoint = index == 0 || index == stops.lastIndex
                Text(stop, Modifier.fillMaxWidth().drawBehind {
                    val x = 6.dp.toPx()
                    val y = center.y
                    drawLine(c.Accent, Offset(x, if (index == 0) y else 0f),
                        Offset(x, if (index == stops.lastIndex) y else size.height), 2.dp.toPx())
                    drawCircle(c.Accent, (if (endpoint) 5.dp else 4.dp).toPx(), Offset(x, y))
                    if (!endpoint) drawCircle(if (c.dark) c.Surface else c.AccentSoft, 2.dp.toPx(), Offset(x, y))
                }.padding(start = 24.dp, top = 5.dp, bottom = 5.dp),
                    fontSize = 14.sp, color = if (endpoint) c.InkPrimary else c.InkSecondary,
                    fontWeight = if (endpoint) FontWeight.Bold else FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun RouteNote(item: ResolvedBusTrip) {
    val stops = remember(item.trip) {
        val from = CampusToolsEngine.shortStopLabel(item.trip.from)
        val to = CampusToolsEngine.shortStopLabel(item.trip.destination)
        item.trip.route.filterNot {
            val stop = CampusToolsEngine.shortStopLabel(it)
            stop.equals(from, true) || stop.equals(to, true)
        }
    }
    if (stops.isNotEmpty()) Note("Via " + stops.joinToString(" · "))
}

@Composable
private fun DepartureRow(item: ResolvedBusTrip, countdown: Boolean) {
    val c = SlotOneColors
    Column(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(item.depart12h, color = c.InkPrimary, fontWeight = FontWeight.Bold)
            Text(item.trip.destination, Modifier.weight(1f), color = c.InkPrimary, fontWeight = FontWeight.SemiBold)
            if (countdown) Note(CampusToolsEngine.formatCountdown(item.minutesFromNow))
            Note(item.trip.bus)
        }
        RouteNote(item)
    }
    Rule()
}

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

    val c = SlotOneColors
    LazyColumn(Modifier.fillMaxSize(), contentPadding = toolPadding) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    LocationTitle(catererName?.takeIf { it.isNotBlank() } ?: "Dining hall",
                        "Mess $selectedMessCode", onOpenMessPicker)
                }
                SearchAction(searchOpen) {
                    searchOpen = !searchOpen
                    searchQuery = ""
                }
            }
            if (searchOpen) SearchField(searchQuery, "Find a dish this week") { searchQuery = it }
        }
        if (searchOpen && searchQuery.trim().length >= 2) {
            if (searchMatches.isEmpty()) item { Note("No matches on this week’s menu.") }
            items(searchMatches) { match ->
                Column(Modifier.fillMaxWidth().clickable {
                    selectedDate = weekDays.first { it.dayOfWeek.value == match.cycleDay }
                    searchOpen = false
                    searchQuery = ""
                }.padding(vertical = 14.dp)) {
                    Text("${match.weekdayName} · ${match.mealName}", fontWeight = FontWeight.Bold, color = c.InkPrimary)
                    Note(match.timeWindow)
                    Text(match.matchedItems.joinToString(" · "), color = c.InkSecondary)
                }
                Rule()
            }
        } else {
            item {
                Row(Modifier.fillMaxWidth().selectableGroup()) {
                    weekDays.forEach { date ->
                        val active = date == selectedDate
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                            .selectable(active, role = Role.Tab) { selectedDate = date }.padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Note(date.dayOfWeek.getDisplayName(JavaTextStyle.SHORT, Locale.ENGLISH))
                            Box(Modifier.size(38.dp).background(if (active) c.DateFill else Color.Transparent, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                                Text(date.dayOfMonth.toString(), fontWeight = FontWeight.Bold,
                                    color = if (active) c.OnDate else c.InkPrimary)
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
                    val dateLabel = when (selectedDate) {
                        today -> "Today"
                        today.plusDays(1) -> "Tomorrow"
                        else -> selectedDate.format(DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH))
                    }
                    Note("$dateLabel  ·  $cycleLabel", Modifier.weight(1f))
                    if (!isPureVeg) {
                        Row(Modifier.toggleable(vegOnly, role = Role.Checkbox) { vegOnly = it }.padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            VegMark(false)
                            Text(if (vegOnly) "Veg focus ✓" else "Veg focus", Modifier.padding(start = 6.dp),
                                color = if (vegOnly) c.Safe else c.InkSecondary, fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            if (favoriteMatches.isNotEmpty()) item {
                Column(Modifier.padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Note("Starred this week")
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(favoriteMatches.take(6)) { (date, match) ->
                            val dayText = when (date) {
                                today -> "Today"
                                today.plusDays(1) -> "Tomorrow"
                                else -> match.weekdayName
                            }
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(c.WarningSoft)
                                    .border(0.8.dp, c.WarningBorder, RoundedCornerShape(12.dp))
                                    .clickable { selectedDate = date }
                                    .padding(horizontal = 11.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Rounded.Star, null, tint = c.Warning, modifier = Modifier.size(13.dp))
                                Text(
                                    text = "${match.matchedItems.first()} · $dayText ${match.mealName}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = c.InkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
            if (tomorrowBreakfast != null) item {
                val peekShape = RoundedCornerShape(18.dp)
                Row(Modifier.fillMaxWidth().clip(peekShape).background(c.WarningSoft)
                    .then(if (c.dark) Modifier.border(1.dp, c.WarningBorder.copy(alpha = 0.65f), peekShape) else Modifier)
                    .clickable { selectedDate = today.plusDays(1) }.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("Tomorrow’s breakfast  →", fontWeight = FontWeight.Bold, color = c.Warning)
                        Text(tomorrowBreakfast.meal.items.take(2).joinToString(" · "), color = c.InkPrimary)
                    }
                    BreakfastSun()
                }
            }
            if (meals.isEmpty()) item { Note(if (state.assetsLoaded) "No menu for this day." else "Loading menu…") }
            if (featured != null) item {
                MenuCourse(featured, true, isPureVeg, vegOnly, state.favoriteMessDishes, onToggleFavoriteDish)
            }
            items(meals.filterNot { it == featured }) { meal ->
                MenuCourse(meal, false, isPureVeg, vegOnly, state.favoriteMessDishes, onToggleFavoriteDish)
                Rule()
            }
            if (state.messAlternatives.isNotEmpty()) {
                item { Heading("Other options") }
                items(state.messAlternatives, key = { it.id }) { MessAlternativeRow(it) }
            }
        }
    }
}

@Composable
private fun MenuCourse(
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
    val label = when {
        resolved.state == MealTimeState.NOW -> "Serving now"
        featured -> "Up next"
        past -> "Served"
        else -> ""
    }
    val foreground = if (past) c.InkMuted else c.InkPrimary
    val featuredShape = RoundedCornerShape(22.dp)
    val paper = if (featured) Modifier.clip(featuredShape)
        .background(c.WarningSoft)
        .then(if (c.dark) Modifier.border(1.dp, c.WarningBorder.copy(alpha = 0.65f), featuredShape) else Modifier)
        .padding(horizontal = 18.dp) else Modifier
    Column(Modifier.fillMaxWidth().then(paper).padding(vertical = 17.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (featured) MealSketch(meal.meal)
            Column(Modifier.weight(1f)) {
                Text(meal.meal, fontFamily = FontFamily.Serif, fontSize = if (featured) 27.sp else 23.sp,
                    lineHeight = 32.sp, fontWeight = FontWeight.Bold, color = foreground)
                Note(meal.timeWindow.replace(" - ", " – "))
            }
            Column(horizontalAlignment = Alignment.End) {
                if (label.isNotEmpty()) Text(label, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                    color = if (featured) c.Warning else c.InkMuted)
                if (resolved.flagged) Note("Popular")
            }
        }
        Spacer(Modifier.height(10.dp))
        if (featured) {
            Canvas(Modifier.fillMaxWidth().height(8.dp)) {
                val step = 5.dp.toPx()
                repeat((size.width / step).toInt()) { drawCircle(c.WarningBorder, 1.dp.toPx(), Offset(it * step, 1.dp.toPx())) }
            }
        }
        meal.items.forEach { dish ->
            val nonVeg = !pureVeg && CampusToolsEngine.isNonVegDish(dish)
            val muted = vegFocus && nonVeg && !dish.contains("/")
            val starred = CampusToolsEngine.isFavoriteDish(dish, favorites)
            Row(
                Modifier.fillMaxWidth().padding(vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                VegMark(nonVeg)
                Text(
                    dish,
                    modifier = Modifier.weight(1f),
                    color = when {
                        starred -> c.Warning
                        muted -> c.InkMuted
                        else -> foreground
                    },
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                    fontWeight = if (starred || (vegFocus && !muted)) FontWeight.Bold else FontWeight.Medium,
                )
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onToggleFavorite(dish) }
                        .padding(4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (starred) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = if (starred) "Unstar $dish" else "Star $dish",
                        tint = if (starred) c.Warning else c.InkSubtle.copy(alpha = 0.55f),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
        if (meal.extras.isNotEmpty()) {
            Text(if (expanded) "Hide sides  −" else "${meal.extras.size} sides & staples  +",
                Modifier.clickable { expanded = !expanded }.padding(top = 12.dp, bottom = 6.dp),
                fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (featured) c.Warning else c.Accent)
            if (expanded) Note(meal.extras.joinToString(" · "))
        }
    }
}

@Composable
private fun VegMark(nonVeg: Boolean) {
    val color = if (nonVeg) SlotOneColors.Danger else SlotOneColors.Safe
    Canvas(Modifier.size(11.dp).semantics { contentDescription = if (nonVeg) "Non-vegetarian" else "Vegetarian" }
        .border(1.dp, color, RoundedCornerShape(2.dp))) {
        if (nonVeg) {
            drawPath(Path().apply {
                moveTo(center.x, size.height * .18f)
                lineTo(size.width * .8f, size.height * .76f)
                lineTo(size.width * .2f, size.height * .76f)
                close()
            }, color)
        } else drawCircle(color, size.width * .25f)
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
    val soonest = localMachines.filter { !it.available && it.remainingMin > 0 }.minByOrNull { it.remainingMin }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = toolPadding) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    LocationPicker("Laundry room", location, locations, onSelectLocation) {
                        if (it == "all") "All locations" else it
                    }
                }
                RefreshAction(state.laundryLoading, onRefresh)
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Note(when {
                    status == null && state.laundryLoading -> "Checking machines…"
                    status == null -> "Unable to load machines. Tap refresh to retry."
                    status.stale || state.laundryError != null -> "Saved status · ${updatedLabel.orEmpty()}"
                    else -> "Updated ${updatedLabel.orEmpty()}"
                }, Modifier.weight(1f))
                TextButton(onClick = { launchLgLaundryLounge(context) }) {
                    Text("LG Laundry")
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, Modifier.padding(start = 5.dp).size(16.dp))
                }
            }
            if (status != null) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    listOf("washer" to "Washers", "dryer" to "Dryers").forEach { (kind, title) ->
                        val group = localMachines.filter { it.kind.equals(kind, true) }
                        val free = group.count { it.available }
                        val selected = kind == kindFilter
                        val accent = if (kind == "washer") c.Buffer else c.Fest
                        val tint = if (kind == "washer") c.BufferSoft else c.FestSoft
                        val subtleBorder = if (kind == "washer") c.BufferBorder else c.FestBorder
                        val shape = RoundedCornerShape(20.dp)
                        Column(Modifier.weight(1f).clip(shape).background(tint)
                            .then(
                                when {
                                    selected -> Modifier.border(1.5.dp, accent, shape)
                                    c.dark -> Modifier.border(1.dp, subtleBorder.copy(alpha = 0.65f), shape)
                                    else -> Modifier
                                },
                            )
                            .toggleable(selected) { kindFilter = if (it) kind else "all" }.padding(16.dp)) {
                            Text(title, color = accent, fontWeight = FontWeight.Bold)
                            Row {
                                Text("$free", Modifier.alignByBaseline(), color = c.InkPrimary,
                                    fontSize = 42.sp, lineHeight = 52.sp, fontWeight = FontWeight.Bold)
                                Note(" / ${group.size} free", Modifier.alignByBaseline())
                            }
                            Canvas(Modifier.fillMaxWidth().padding(top = 8.dp).height(23.dp)) {
                                if (group.isEmpty()) return@Canvas
                                val step = size.width / group.size
                                repeat(group.size) { i ->
                                    val x = (i + .5f) * step
                                    drawLine(if (i < free) accent else accent.copy(alpha = .23f),
                                        Offset(x, 0f), Offset(x, size.height), minOf(step * .68f, 14.dp.toPx()))
                                }
                            }
                        }
                    }
                }
                if (soonest != null) Note("Next finish · ${soonest.name} in ${soonest.remainingMin} min",
                    Modifier.padding(top = 12.dp))
            }
            LaundryTimer(state.laundryTimer, onStartTimer, onExtendTimer, onClearTimer)
            if (status != null) {
                Heading(when (kindFilter) {
                    "washer" -> "Washers"
                    "dryer" -> "Dryers"
                    else -> "All machines"
                })
                if (filtered.isEmpty()) Note("No machines listed here.")
            }
        }
        items(filtered) { machine ->
            val (label, color) = when {
                machine.available -> "Available" to c.Safe
                machine.doorOpen -> "Door open" to c.Warning
                machine.remainingMin > 0 -> "${machine.remainingMin} min left" to c.Accent
                else -> machine.state.replaceFirstChar { it.uppercase() } to c.InkMuted
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).background(color, CircleShape))
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(machine.name, color = c.InkPrimary, fontWeight = FontWeight.Bold)
                    Note(listOf(machine.locationLabel.ifBlank { machine.location },
                        machine.kind.replaceFirstChar { it.uppercase() }).filter { it.isNotBlank() }.joinToString(" · "))
                }
                Text(label, color = color, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
            Rule()
        }
    }
}

private val LaundryMachine.available get() = state.equals("available", true)

@Composable
private fun LaundryTimer(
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
    val timerShape = RoundedCornerShape(18.dp)
    Column(Modifier.fillMaxWidth().padding(top = 20.dp).clip(timerShape)
        .background(c.Surface)
        .border(1.dp, c.Hairline, timerShape)
        .padding(horizontal = 14.dp, vertical = 10.dp)) {
        val remaining = timer?.let { (it.endEpochMillis - nowMillis).coerceAtLeast(0L) }
        val progress = if (timer == null || remaining == null) null else
            1f - (remaining / (timer.durationMinutes * 60000f).coerceAtLeast(1f)).coerceIn(0f, 1f)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            LaundryDrum(progress)
            Column(Modifier.weight(1f)) {
                if (timer == null || remaining == null) {
                    Text("Laundry timer", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Note("Pick a cycle to start")
                } else {
                    Text(if (remaining == 0L) "Cycle complete" else CampusToolsEngine.formatRemainingSeconds(remaining / 1000L),
                        fontSize = 24.sp, color = c.InkPrimary, fontWeight = FontWeight.Bold)
                    Note("${timer.label} · $finishTimeLabel")
                }
            }
        }
        if (timer == null) {
            Row(Modifier.fillMaxWidth()) {
                listOf("Quick wash" to 25, "Standard" to 35, "Tumble dry" to 45).forEach { (label, mins) ->
                    Column(Modifier.weight(1f).clickable { onStart(label, mins) }.padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$mins min", color = c.Accent, fontWeight = FontWeight.Bold)
                        Note(label)
                    }
                }
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onExtend) { Text("+5 min") }
                TextButton(onClick = onClear) { Text("Clear") }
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

@Composable
private fun CraveboxToolsContent(
    state: CampusToolsUiState,
    selectedMachineId: String,
    onSelectMachine: (String) -> Unit,
    onWatchStock: suspend (CraveboxMachine, Boolean) -> Unit,
    onUpdateMachinePin: (String, String) -> Unit,
    onCopiedVpin: (String) -> Unit,
    onToggleFavoriteDish: (String) -> Unit = {},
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
    LazyColumn(Modifier.fillMaxSize(), contentPadding = toolPadding) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    LocationPicker("Vending machine", activeMachine.id, machines.map { it.id }, onSelectMachine) { id ->
                        machines.first { it.id == id }.displayLabel
                    }
                }
                TextButton(onClick = { openMachine(context, activeMachine) }) {
                    Text("Vendekin")
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, Modifier.padding(start = 5.dp).size(16.dp))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.clickable(enabled = pin.isNotBlank()) {
                    scope.launch {
                        clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("V-Pin", pin)))
                        onCopiedVpin(pin)
                    }
                }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("V-Pin  $pin", color = c.InkSecondary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Icon(Icons.Rounded.ContentCopy, "Copy V-Pin", Modifier.padding(start = 6.dp).size(15.dp), tint = c.InkMuted)
                }
                IconButton(onClick = { editing = activeMachine }) {
                    Icon(Icons.Rounded.Edit, "Edit V-Pin", Modifier.size(17.dp), tint = c.InkMuted)
                }
            }
            Rule()
            Row(Modifier.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                VendingSketch()
                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                    if (inventory != null) {
                        Text("${inventory.inStockCount} in stock", color = c.InkPrimary, fontSize = 21.sp,
                            fontWeight = FontWeight.Bold)
                    }
                    Note(when {
                        checking && captured != null -> "Refreshing · $captured IST"
                        checking -> "Checking stock…"
                        captured == null -> "No saved stock"
                        state.failedPin == pin -> "Saved $captured IST"
                        else -> "Updated $captured IST"
                    })
                }
                RefreshAction(checking) { refreshRequest++ }
                if (inventory != null) SearchAction(searching) { searching = !searching; query = "" }
            }
            if (state.failedPin == pin) Text(
                if (inventory == null) "Check the V-Pin or open Vendekin for current stock."
                else "Refresh failed. Retrying in 5 minutes.",
                color = c.Warning, fontSize = 13.sp,
            )
            if (inventory != null) {
                if (searching) SearchField(query, "Search products") { query = it }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    FilterToggle("In stock", stockOnly) { stockOnly = it }
                    (listOf("All") + inventory.categories).forEach { name ->
                        val active = category == name
                        Text("$name ${categoryCounts[name] ?: 0}",
                            Modifier.selectable(active, role = Role.Tab) { category = name }.padding(vertical = 12.dp),
                            fontWeight = FontWeight.Bold, fontSize = 14.sp,
                            color = if (active) c.Accent else c.InkMuted)
                    }
                }
                Rule()
                if (products.isEmpty()) Note("No matching products.", Modifier.padding(top = 14.dp))
            }
        }
        items(products, key = { "${it.id}:${it.name}" }) { ProductRow(it) }
        if (inventory != null) item {
            Note("Stock refreshes every 5 minutes while browsing. Confirm availability in Vendekin before paying.",
                Modifier.padding(top = 16.dp))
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
    val thumbShape = RoundedCornerShape(14.dp)
    val thumbBg = c.SurfaceElevated
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(64.dp).clip(thumbShape).background(thumbBg)
                .then(if (c.dark) Modifier.border(1.dp, c.Hairline, thumbShape) else Modifier)
                .padding(if (c.dark && image != null) 3.dp else 0.dp),
            contentAlignment = Alignment.Center,
        ) {
            val photo = image
            if (photo != null) Image(photo, null, Modifier.fillMaxSize().alpha(if (soldOut) .55f else if (c.dark) .84f else 1f))
            else Icon(Icons.Rounded.LocalMall, null, tint = c.InkMuted)
        }
        Column(Modifier.weight(1f).padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(product.name, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp,
                color = if (soldOut) c.InkMuted else c.InkPrimary)
            Text(if (soldOut) "Sold out" else "$left left", fontSize = 13.sp, fontWeight = FontWeight.Medium,
                color = when {
                    soldOut -> c.InkMuted
                    left <= 3 -> c.Warning
                    else -> c.Safe
                })
        }
        Text(if (product.price % 1.0 == 0.0) "₹${product.price.toInt()}" else "₹${product.price}",
            fontWeight = FontWeight.Bold, color = if (soldOut) c.InkMuted else c.InkPrimary)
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

@Composable
private fun FilterToggle(label: String, checked: Boolean, change: (Boolean) -> Unit) {
    val c = SlotOneColors
    Row(Modifier.clip(CircleShape).background(if (checked) c.SafeSoft else c.SurfaceMuted)
        .toggleable(checked, role = Role.Switch, onValueChange = change)
        .padding(horizontal = 11.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        Box(Modifier.size(8.dp).background(if (checked) c.Safe else c.InkMuted, CircleShape))
        Text(if (checked) "$label ✓" else label, color = if (checked) c.Safe else c.InkSecondary,
            fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}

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

    LazyColumn(Modifier.fillMaxSize(), contentPadding = toolPadding) {
        item {
            Column(Modifier.padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Note("Offline NITC directory")
                Text(
                    text = "Campus essentials",
                    fontSize = 23.sp,
                    lineHeight = 28.sp,
                    letterSpacing = (-0.6).sp,
                    fontWeight = FontWeight.Bold,
                    color = c.InkPrimary,
                )
                Note("${openPlaces.size} of ${facilities.size} places open now")
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Timings", fontWeight = FontWeight.Bold, fontSize = 19.sp)
                FilterToggle("Open now", openOnly) { openOnly = it }
            }
        }
        items(if (openOnly) openPlaces else facilities) { place ->
            val open = place.isOpenNow(today, nowMinutes)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(place.name, fontWeight = FontWeight.SemiBold, fontSize = 15.5.sp, color = c.InkPrimary)
                    Note("${place.location} · ${place.hoursLabel}")
                }
                Text(
                    text = if (open) "Open" else "Closed",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (open) c.Safe else c.InkMuted,
                )
            }
            Rule()
        }
        item {
            Heading("Emergency & contacts")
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
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(contact.name, fontWeight = FontWeight.SemiBold, fontSize = 15.5.sp, color = c.InkPrimary)
                    Note(contact.detail)
                }
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(c.AccentSoft)
                        .padding(horizontal = 11.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(Icons.Rounded.Phone, null, tint = c.Accent, modifier = Modifier.size(14.dp))
                    Text(
                        text = contact.phone,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = c.Accent,
                    )
                }
            }
            Rule()
        }
    }
}
