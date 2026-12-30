package com.nitc.slotone.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DirectionsBus
import androidx.compose.material.icons.outlined.LocalLaundryService
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nitc.slotone.engine.CampusToolsEngine
import com.nitc.slotone.model.BusTripStatus
import com.nitc.slotone.model.CraveboxInventoryResponse
import com.nitc.slotone.model.CraveboxItem
import com.nitc.slotone.model.CraveboxMachine
import com.nitc.slotone.model.LaundryMachine
import com.nitc.slotone.model.LaundryStatusResponse
import com.nitc.slotone.model.LaundryTimerState
import com.nitc.slotone.model.MealTimeState
import com.nitc.slotone.model.MessAlternative
import com.nitc.slotone.model.ResolvedBusTrip
import com.nitc.slotone.model.ResolvedMessMeal
import com.nitc.slotone.ui.components.AnimatedProgressBar
import com.nitc.slotone.ui.components.LivePulseDot
import com.nitc.slotone.ui.components.SectionTabs
import com.nitc.slotone.ui.components.StatusPill
import com.nitc.slotone.ui.components.SurfaceCard
import com.nitc.slotone.ui.components.bounceClick
import com.nitc.slotone.ui.components.circledDate
import com.nitc.slotone.ui.components.currentMinute
import com.nitc.slotone.ui.theme.SlotOneColors
import com.nitc.slotone.viewmodel.CampusToolTab
import com.nitc.slotone.viewmodel.CampusToolsUiState
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale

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
    onRefreshCravebox: (String) -> Unit,
    onStartLaundryTimer: (String, Int) -> Unit,
    onClearLaundryTimer: () -> Unit,
    onOpenVendekin: (CraveboxMachine) -> Unit,
    onCopiedVpin: (String) -> Unit,
) {
    val clock = currentMinute()
    val today = clock.toLocalDate()
    val nowMinutes = clock.hour * 60 + clock.minute

    Column(modifier = Modifier.fillMaxSize()) {
        SectionTabs(
            items = CampusToolTab.entries.map { it.label },
            selectedIndex = state.activeTool.ordinal,
            onSelect = { idx -> onSelectTool(CampusToolTab.entries[idx]) },
            modifier = Modifier.padding(horizontal = 21.dp, vertical = 10.dp),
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
                onClearTimer = onClearLaundryTimer,
            )

            CampusToolTab.CRAVEBOX -> CraveboxToolsContent(
                state = state,
                selectedMachineId = preferredCraveboxId,
                onSelectMachine = onSelectCraveboxMachine,
                onRefresh = { onRefreshCravebox(it) },
                onOpenVendekin = onOpenVendekin,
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
    val isWeekend = remember(today) { CampusToolsEngine.isWeekend(today) }
    var showEarlier by remember(activeStop) { mutableStateOf(false) }

    val nextBus = upcoming.firstOrNull()
    val laterBuses = remember(upcoming) { if (upcoming.size > 1) upcoming.drop(1) else emptyList() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 21.dp, end = 21.dp, top = 4.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Stop picker chips
        item(key = "bus_stops") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                stops.forEach { stop ->
                    val selected = stop == activeStop
                    FilterChipPill(
                        label = CampusToolsEngine.shortStopLabel(stop),
                        selected = selected,
                        onClick = { onSelectStop(stop) },
                    )
                }
            }
        }

        // Next bus editorial hero
        item(key = "bus_hero") {
            NextBusHeroCard(
                stopName = activeStop,
                nextBus = nextBus,
                isWeekend = isWeekend,
                firstMorningBus = earlier.firstOrNull(),
            )
        }

        // Upcoming buses
        if (laterBuses.isNotEmpty()) {
            item(key = "bus_upcoming_header") {
                SectionLabelRow(
                    title = "Upcoming",
                    trailing = "${laterBuses.size} more today",
                )
            }
            items(laterBuses, key = { "up_${it.trip.from}_${it.departMinutes}_${it.trip.bus}" }) { item ->
                BusTripRow(item = item, muted = false)
                HorizontalDivider(thickness = 0.75.dp, color = SlotOneColors.Hairline)
            }
        }

        // Earlier buses (collapsible)
        if (earlier.isNotEmpty()) {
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
                items(earlier, key = { "prev_${it.trip.from}_${it.departMinutes}_${it.trip.bus}" }) { item ->
                    BusTripRow(item = item, muted = true)
                    HorizontalDivider(thickness = 0.75.dp, color = SlotOneColors.Hairline)
                }
            }
        }
    }
}

@Composable
private fun NextBusHeroCard(
    stopName: String,
    nextBus: ResolvedBusTrip?,
    isWeekend: Boolean,
    firstMorningBus: ResolvedBusTrip?,
) {
    SurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        backgroundColor = SlotOneColors.Surface,
        borderColor = SlotOneColors.Hairline,
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "FROM ${stopName.uppercase(Locale.ENGLISH)}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        color = SlotOneColors.InkMuted,
                    )
                    Text(
                        text = if (isWeekend) "Weekday shuttle · Mon–Fri" else "Campus shuttle · weekdays",
                        fontSize = 12.5.sp,
                        color = SlotOneColors.InkSubtle,
                    )
                }
                if (nextBus != null && !isWeekend) {
                    val isBoarding = nextBus.status == BusTripStatus.BOARDING
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (isBoarding) {
                            LivePulseDot(color = SlotOneColors.Safe, size = 7.dp)
                        }
                        StatusPill(
                            text = if (isBoarding) "Boarding" else CampusToolsEngine.formatCountdown(nextBus.minutesFromNow),
                            bg = if (isBoarding) SlotOneColors.SafeSoft else SlotOneColors.AccentSoft,
                            fg = if (isBoarding) SlotOneColors.Safe else SlotOneColors.Accent,
                            mono = true,
                        )
                    }
                }
            }

            if (nextBus != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Column {
                        Text(
                            text = nextBus.depart12h,
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-1.0).sp,
                            color = SlotOneColors.InkPrimary,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                        )
                        Text(
                            text = "${nextBus.trip.bus}  ·  to ${nextBus.trip.destination}",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = SlotOneColors.InkSecondary,
                        )
                    }
                }
                if (nextBus.trip.route.isNotEmpty()) {
                    HorizontalDivider(thickness = 0.75.dp, color = SlotOneColors.Hairline)
                    Text(
                        text = nextBus.trip.route.joinToString("  →  "),
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        color = SlotOneColors.InkMuted,
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "No more buses today",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = SlotOneColors.InkPrimary,
                    )
                    val firstLabel = firstMorningBus?.let {
                        "First shuttle tomorrow at ${it.depart12h} (${it.trip.bus} to ${it.trip.destination})."
                    } ?: "Weekday service resumes tomorrow morning."
                    Text(
                        text = firstLabel,
                        fontSize = 13.5.sp,
                        color = SlotOneColors.InkMuted,
                        lineHeight = 19.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun BusTripRow(
    item: ResolvedBusTrip,
    muted: Boolean,
) {
    val isAc = item.trip.bus.contains("A/C", ignoreCase = true)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = item.depart12h,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.Bold,
            color = if (muted) SlotOneColors.InkSubtle else SlotOneColors.InkPrimary,
            style = TextStyle(fontFeatureSettings = "tnum"),
            modifier = Modifier.width(78.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = item.trip.destination,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (muted) SlotOneColors.InkMuted else SlotOneColors.InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                StatusPill(
                    text = item.trip.bus,
                    bg = when {
                        muted -> SlotOneColors.SurfaceMuted
                        isAc -> SlotOneColors.AccentSoft
                        else -> SlotOneColors.SurfaceSubtle
                    },
                    fg = when {
                        muted -> SlotOneColors.InkSubtle
                        isAc -> SlotOneColors.Accent
                        else -> SlotOneColors.InkSecondary
                    },
                )
            }
            if (item.trip.route.isNotEmpty()) {
                Text(
                    text = item.trip.route.joinToString(" → "),
                    fontSize = 12.sp,
                    color = SlotOneColors.InkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (!muted) {
            Text(
                text = CampusToolsEngine.formatCountdown(item.minutesFromNow),
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                color = if (item.status == BusTripStatus.BOARDING) SlotOneColors.Safe else SlotOneColors.InkMuted,
            )
        }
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
                            .padding(vertical = 8.dp),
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
                                .padding(horizontal = 4.dp, vertical = 4.dp),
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

            // Meals list
            items(meals, key = { "${selectedDate}_${it.meal.meal}" }) { resolved ->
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
private fun MessMealCard(resolved: ResolvedMessMeal) {
    val isNow = resolved.state == MealTimeState.NOW
    val isNext = resolved.state == MealTimeState.NEXT
    val isPast = resolved.state == MealTimeState.PAST

    SurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        backgroundColor = if (isNow) SlotOneColors.Surface else SlotOneColors.Surface,
        borderColor = if (isNow) SlotOneColors.AccentBorder else SlotOneColors.Hairline,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = resolved.meal.meal,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isPast) SlotOneColors.InkMuted else SlotOneColors.InkPrimary,
                    )
                    if (isNow) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            LivePulseDot(color = SlotOneColors.Safe, size = 6.dp)
                            StatusPill(
                                text = "NOW",
                                bg = SlotOneColors.SafeSoft,
                                fg = SlotOneColors.Safe,
                                mono = true,
                            )
                        }
                    } else if (isNext) {
                        StatusPill(
                            text = "NEXT",
                            bg = SlotOneColors.AccentSoft,
                            fg = SlotOneColors.Accent,
                            mono = true,
                        )
                    }
                    if (resolved.flagged) {
                        StatusPill(
                            text = "Popular",
                            bg = SlotOneColors.WarningSoft,
                            fg = SlotOneColors.Warning,
                        )
                    }
                }
                Text(
                    text = resolved.meal.timeWindow,
                    fontSize = 11.5.sp,
                    fontFamily = FontFamily.Monospace,
                    color = SlotOneColors.InkMuted,
                )
            }

            // Main dishes
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                resolved.meal.items.forEach { dish ->
                    Text(
                        text = dish,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (isPast) SlotOneColors.InkMuted else SlotOneColors.InkPrimary,
                        lineHeight = 20.sp,
                    )
                }
            }

            if (resolved.notes.isNotEmpty()) {
                Text(
                    text = resolved.notes.joinToString(" · "),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = SlotOneColors.Warning,
                )
            }

            if (resolved.meal.extras.isNotEmpty()) {
                HorizontalDivider(thickness = 0.75.dp, color = SlotOneColors.Hairline)
                Text(
                    text = "Also: ${resolved.meal.extras.joinToString(", ")}",
                    fontSize = 12.sp,
                    color = SlotOneColors.InkMuted,
                    lineHeight = 17.sp,
                )
            }
        }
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
    val filteredMachines = remember(status, selectedLocation, kindFilter) {
        status?.machines.orEmpty().filter { m ->
            (selectedLocation == "all" || m.location.equals(selectedLocation, ignoreCase = true)) &&
                (kindFilter == "all" || m.kind.equals(kindFilter, ignoreCase = true))
        }.sortedWith(
            compareBy<LaundryMachine> { if (it.state.equals("available", ignoreCase = true)) 0 else 1 }
                .thenBy { it.remainingMin }
                .thenBy { it.name },
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 21.dp, end = 21.dp, top = 4.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Live status summary or connect prompt
        item(key = "laundry_live_card") {
            if (status != null) {
                LaundryLiveSummaryCard(
                    status = status,
                    loading = state.laundryLoading,
                    onRefresh = onRefresh,
                    onOpenLg = { launchLgLaundryLounge(context) },
                )
            } else {
                LaundryOfflineHeroCard(
                    loading = state.laundryLoading,
                    error = state.laundryError,
                    onRefresh = onRefresh,
                    onOpenLg = { launchLgLaundryLounge(context) },
                )
            }
        }

        // Built-in offline cycle timer (always ready!)
        item(key = "laundry_timer") {
            LaundryCycleTimerCard(
                timer = state.laundryTimer,
                onStart = onStartTimer,
                onClear = onClearTimer,
            )
        }

        // Machine list when live data is available
        if (status != null) {
            item(key = "laundry_filters") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (locations.size > 1) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            locations.forEach { loc ->
                                val label = if (loc == "all") "All hostels" else loc.uppercase(Locale.ENGLISH)
                                FilterChipPill(
                                    label = label,
                                    selected = selectedLocation.equals(loc, ignoreCase = true),
                                    onClick = { onSelectLocation(loc) },
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("all" to "All", "washer" to "Washers", "dryer" to "Dryers").forEach { (key, label) ->
                            FilterChipPill(
                                label = label,
                                selected = kindFilter == key,
                                onClick = { kindFilter = key },
                            )
                        }
                    }
                }
            }

            if (filteredMachines.isEmpty()) {
                item(key = "laundry_empty_filter") {
                    Text(
                        text = "No machines match this filter.",
                        fontSize = 13.5.sp,
                        color = SlotOneColors.InkMuted,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            } else {
                items(filteredMachines, key = { it.id.ifBlank { "${it.location}_${it.name}" } }) { machine ->
                    LaundryMachineRow(machine = machine)
                    HorizontalDivider(thickness = 0.75.dp, color = SlotOneColors.Hairline)
                }
            }
        }
    }
}

@Composable
private fun LaundryLiveSummaryCard(
    status: LaundryStatusResponse,
    loading: Boolean,
    onRefresh: () -> Unit,
    onOpenLg: () -> Unit,
) {
    SurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        backgroundColor = SlotOneColors.Surface,
        borderColor = SlotOneColors.Hairline,
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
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
                    LivePulseDot(
                        color = if (status.stale) SlotOneColors.Warning else SlotOneColors.Safe,
                        size = 7.dp,
                    )
                    Text(
                        text = status.store.name,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = SlotOneColors.InkPrimary,
                    )
                    if (status.stale) {
                        StatusPill("Stale", SlotOneColors.WarningSoft, SlotOneColors.Warning)
                    }
                }
                IconButton(onClick = onRefresh, enabled = !loading, modifier = Modifier.size(34.dp)) {
                    if (loading) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = SlotOneColors.InkSecondary, modifier = Modifier.size(19.dp))
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LaundryCounterTile(
                    label = "Washers free",
                    free = status.summary.washersFree,
                    total = status.summary.washersTotal,
                    busyness = status.summary.washersBusyness,
                    modifier = Modifier.weight(1f),
                )
                LaundryCounterTile(
                    label = "Dryers free",
                    free = status.summary.dryersFree,
                    total = status.summary.dryersTotal,
                    busyness = status.summary.dryersBusyness,
                    modifier = Modifier.weight(1f),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(SlotOneColors.SurfaceSubtle)
                    .clickable(onClick = onOpenLg)
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Open LG Laundry Lounge",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SlotOneColors.InkPrimary,
                )
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, tint = SlotOneColors.InkMuted, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun LaundryCounterTile(
    label: String,
    free: Int,
    total: Int,
    busyness: String,
    modifier: Modifier = Modifier,
) {
    val (pillBg, pillFg) = when (busyness.lowercase(Locale.ENGLISH)) {
        "low" -> SlotOneColors.SafeSoft to SlotOneColors.Safe
        "medium" -> SlotOneColors.WarningSoft to SlotOneColors.Warning
        "high", "full" -> SlotOneColors.DangerSoft to SlotOneColors.Danger
        else -> SlotOneColors.SurfaceMuted to SlotOneColors.InkMuted
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(SlotOneColors.Canvas)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = SlotOneColors.InkMuted,
        )
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = free.toString(),
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = SlotOneColors.InkPrimary,
                style = TextStyle(fontFeatureSettings = "tnum"),
            )
            Text(
                text = "/ $total",
                fontSize = 14.sp,
                color = SlotOneColors.InkMuted,
                modifier = Modifier.padding(bottom = 4.dp),
                style = TextStyle(fontFeatureSettings = "tnum"),
            )
        }
        StatusPill(
            text = busyness.replaceFirstChar { it.uppercase() } + " load",
            bg = pillBg,
            fg = pillFg,
        )
    }
}

@Composable
private fun LaundryOfflineHeroCard(
    loading: Boolean,
    error: String?,
    onRefresh: () -> Unit,
    onOpenLg: () -> Unit,
) {
    SurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        backgroundColor = SlotOneColors.Surface,
        borderColor = SlotOneColors.Hairline,
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LocalLaundryService,
                    contentDescription = null,
                    tint = SlotOneColors.Accent,
                    modifier = Modifier.size(22.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Live machine status",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = SlotOneColors.InkPrimary,
                    )
                    Text(
                        text = when {
                            loading -> "Checking campus laundry…"
                            !error.isNullOrBlank() -> error
                            else -> "Tap refresh to check live washer & dryer availability."
                        },
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        color = if (!error.isNullOrBlank()) SlotOneColors.Danger else SlotOneColors.InkMuted,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .bounceClick(onClick = onRefresh),
                    shape = RoundedCornerShape(14.dp),
                    color = SlotOneColors.Action,
                ) {
                    Box(modifier = Modifier.padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = if (loading) "Refreshing…" else "Refresh Live",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SlotOneColors.OnAction,
                        )
                    }
                }
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .bounceClick(onClick = onOpenLg),
                    shape = RoundedCornerShape(14.dp),
                    color = SlotOneColors.SurfaceMuted,
                    border = BorderStroke(0.85.dp, SlotOneColors.HairlineStrong),
                ) {
                    Box(modifier = Modifier.padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = "LG Lounge",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SlotOneColors.InkPrimary,
                        )
                    }
                }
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
// 4. CRAVEBOX (8 NITC machines + live Campus API inventory + Official Vendekin)
// ===========================================================================

@Composable
private fun CraveboxToolsContent(
    state: CampusToolsUiState,
    selectedMachineId: String,
    onSelectMachine: (String) -> Unit,
    onRefresh: (String) -> Unit,
    onOpenVendekin: (CraveboxMachine) -> Unit,
    onCopiedVpin: (String) -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    val machines = state.craveboxMachines
    val activeMachine = remember(machines, selectedMachineId) {
        machines.firstOrNull { it.id.equals(selectedMachineId, ignoreCase = true) }
            ?: machines.firstOrNull()
    }

    var searchQuery by remember(selectedMachineId) { mutableStateOf("") }
    var selectedCategory by remember(selectedMachineId) { mutableStateOf("All") }
    var inStockOnly by remember { mutableStateOf(true) }

    val inventory = activeMachine?.let { state.craveboxInventories[it.id] }
    val loading = activeMachine != null && state.craveboxLoadingMachine == activeMachine.id

    val filteredItems = remember(inventory, searchQuery, selectedCategory, inStockOnly) {
        val q = searchQuery.trim().lowercase(Locale.ENGLISH)
        inventory?.items.orEmpty().filter { item ->
            (!inStockOnly || item.inStock) &&
                (selectedCategory == "All" || item.category.equals(selectedCategory, ignoreCase = true)) &&
                (q.isEmpty() || item.name.lowercase(Locale.ENGLISH).contains(q) || item.category.lowercase(Locale.ENGLISH).contains(q))
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 21.dp, end = 21.dp, top = 4.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Machine chips
        item(key = "cravebox_machines") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                machines.forEach { machine ->
                    FilterChipPill(
                        label = machine.displayLabel,
                        selected = activeMachine?.id == machine.id,
                        onClick = { onSelectMachine(machine.id) },
                    )
                }
            }
        }

        // Selected machine header card
        if (activeMachine != null) {
            item(key = "cravebox_hero_${activeMachine.id}") {
                SurfaceCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    backgroundColor = SlotOneColors.Surface,
                    borderColor = SlotOneColors.Hairline,
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = activeMachine.displayLabel,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SlotOneColors.InkPrimary,
                                )
                                Text(
                                    text = activeMachine.location ?: "NITC Cravebox vending",
                                    fontSize = 13.sp,
                                    color = SlotOneColors.InkMuted,
                                )
                            }
                            IconButton(
                                onClick = { onRefresh(activeMachine.id) },
                                enabled = !loading,
                                modifier = Modifier.size(36.dp),
                            ) {
                                if (loading) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh stock", tint = SlotOneColors.InkSecondary, modifier = Modifier.size(19.dp))
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (!activeMachine.vpin.isNullOrBlank()) {
                                Surface(
                                    modifier = Modifier.bounceClick(haptic = true, onClick = {
                                        clipboard.setText(AnnotatedString(activeMachine.vpin))
                                        onCopiedVpin(activeMachine.vpin)
                                    }),
                                    shape = RoundedCornerShape(12.dp),
                                    color = SlotOneColors.SurfaceSubtle,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = "V-Pin ${activeMachine.vpin}",
                                            fontSize = 12.5.sp,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            color = SlotOneColors.InkPrimary,
                                        )
                                        Icon(Icons.Rounded.ContentCopy, null, tint = SlotOneColors.InkMuted, modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .bounceClick(haptic = true, onClick = { onOpenVendekin(activeMachine) }),
                                shape = RoundedCornerShape(12.dp),
                                color = SlotOneColors.Action,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Open Vendekin",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = SlotOneColors.OnAction,
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, tint = SlotOneColors.OnAction, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Live inventory or clean status explanation
        if (inventory != null) {
            item(key = "cravebox_filters") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search ${inventory.inStockCount} snacks & drinks…") },
                        singleLine = true,
                        shape = RoundedCornerShape(15.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = SlotOneColors.AccentButton,
                            unfocusedBorderColor = SlotOneColors.HairlineStrong,
                            focusedContainerColor = SlotOneColors.Surface,
                            unfocusedContainerColor = SlotOneColors.Surface,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChipPill(
                            label = if (inStockOnly) "In stock (${inventory.inStockCount})" else "All (${inventory.totalItems})",
                            selected = inStockOnly,
                            onClick = { inStockOnly = !inStockOnly },
                        )
                        (listOf("All") + inventory.categories).forEach { cat ->
                            FilterChipPill(
                                label = cat,
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                            )
                        }
                    }
                }
            }

            if (filteredItems.isEmpty()) {
                item(key = "cravebox_no_matches") {
                    Text(
                        text = "No matching items in this machine.",
                        fontSize = 13.5.sp,
                        color = SlotOneColors.InkMuted,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            } else {
                items(filteredItems, key = { "${it.id}_${it.name}_${it.price}" }) { item ->
                    CraveboxItemRow(item = item)
                    HorizontalDivider(thickness = 0.75.dp, color = SlotOneColors.Hairline)
                }
            }
        } else if (activeMachine != null) {
            item(key = "cravebox_status_card") {
                SurfaceCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    backgroundColor = SlotOneColors.Surface,
                    borderColor = SlotOneColors.Hairline,
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val needsSession = state.craveboxErrorCode == null ||
                            state.craveboxErrorCode == "CRAVEBOX_AUTH_REQUIRED"
                        val sessionExpired = state.craveboxErrorCode == "CRAVEBOX_TOKEN_EXPIRED" ||
                            state.craveboxErrorCode == "CRAVEBOX_ACCESS_DENIED"
                        val title = when {
                            loading -> "Loading live inventory…"
                            needsSession -> "Live stock via Vendekin"
                            sessionExpired -> "Open Vendekin to refresh live stock"
                            else -> "Could not load live inventory"
                        }
                        val body = when {
                            loading -> "Fetching items for ${activeMachine.displayLabel}."
                            needsSession ->
                                "Open Vendekin above once with V-Pin ${activeMachine.vpin.orEmpty()} — SlotOne picks up your session automatically for live stock here."
                            sessionExpired ->
                                "Open Vendekin above again with V-Pin ${activeMachine.vpin.orEmpty()} to refresh your session. You can still browse and pay inside Vendekin."
                            else -> state.craveboxErrorMessage ?: "Tap refresh to load live stock for ${activeMachine.displayLabel}."
                        }
                        Text(
                            text = title,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = SlotOneColors.InkPrimary,
                        )
                        Text(
                            text = body,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            color = SlotOneColors.InkMuted,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CraveboxItemRow(item: CraveboxItem) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.name,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (item.inStock) SlotOneColors.InkPrimary else SlotOneColors.InkMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = item.category,
                fontSize = 12.sp,
                color = SlotOneColors.InkMuted,
            )
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            val priceLabel = if (item.price % 1.0 == 0.0) "₹${item.price.toInt()}" else "₹${item.price}"
            Text(
                text = priceLabel,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = SlotOneColors.InkPrimary,
            )
            val (stockLabel, bg, fg) = when {
                !item.inStock || item.left == 0 -> Triple("Out", SlotOneColors.SurfaceMuted, SlotOneColors.InkSubtle)
                item.left != null && item.left <= 3 -> Triple("${item.left} left", SlotOneColors.WarningSoft, SlotOneColors.Warning)
                item.left != null -> Triple("${item.left} left", SlotOneColors.SafeSoft, SlotOneColors.Safe)
                else -> Triple("In stock", SlotOneColors.SafeSoft, SlotOneColors.Safe)
            }
            StatusPill(text = stockLabel, bg = bg, fg = fg, mono = item.left != null)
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
