package com.nitc.slotone.engine

import com.nitc.slotone.model.BusDataset
import com.nitc.slotone.model.BusTrip
import com.nitc.slotone.model.BusTripStatus
import com.nitc.slotone.model.MealTimeState
import com.nitc.slotone.model.MessDishMatch
import com.nitc.slotone.model.MessFoodFlag
import com.nitc.slotone.model.MessMeal
import com.nitc.slotone.model.MessMenuDataset
import com.nitc.slotone.model.ResolvedBusTrip
import com.nitc.slotone.model.ResolvedMessMeal
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/**
 * Pure deterministic engines for NITC Bus Timings and Mess Menu cycle calculations.
 */
object CampusToolsEngine {

    fun machineUrl(pin: String?): String? {
        if (pin == null || pin.length != 6 || pin.any { it !in '0'..'9' }) return null
        return "https://vendek.in/?qrcode=$pin"
    }

    fun serviceDate(today: LocalDate, hasDepartures: Boolean): LocalDate {
        var day = if (hasDepartures) today else today.plusDays(1)
        while (isWeekend(day)) day = day.plusDays(1)
        return day
    }

    private val STOP_SHORT_LABELS = mapOf(
        "Mega Boys Hostel" to "MBH",
        "East Campus" to "East",
        "Ladies Hostel" to "LH",
        "South Campus" to "South",
        "Architecture" to "Arch",
    )

    private val STOP_ALIASES = mapOf(
        "mbh" to "Mega Boys Hostel",
        "mega boys hostel" to "Mega Boys Hostel",
        "mega boys" to "Mega Boys Hostel",
        "east" to "East Campus",
        "east campus" to "East Campus",
        "lh" to "Ladies Hostel",
        "ladies hostel" to "Ladies Hostel",
        "south" to "South Campus",
        "south campus" to "South Campus",
        "arch" to "Architecture",
        "architecture" to "Architecture",
    )

    fun shortStopLabel(stopName: String): String =
        STOP_SHORT_LABELS[stopName] ?: stopName

    fun normalizeStopName(raw: String, availableStops: List<String> = emptyList()): String? {
        val needle = raw.trim().lowercase(Locale.ENGLISH).replace(Regex("\\s+"), " ")
        STOP_ALIASES[needle]?.let { return it }
        return availableStops.firstOrNull { it.equals(needle, ignoreCase = true) }
    }

    fun parseTimeToMinutes(hhmm: String): Int? {
        val parts = hhmm.trim().split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    fun format12h(hhmm: String): String {
        val mins = parseTimeToMinutes(hhmm) ?: return hhmm
        val h = mins / 60
        val m = mins % 60
        val suffix = if (h >= 12) "PM" else "AM"
        val h12 = when {
            h % 12 == 0 -> 12
            else -> h % 12
        }
        return "$h12:${m.toString().padStart(2, '0')} $suffix"
    }

    fun formatCountdown(minutesFromNow: Int): String = when {
        minutesFromNow < 0 -> "${-minutesFromNow}m ago"
        minutesFromNow == 0 -> "Now"
        minutesFromNow < 60 -> "in ${minutesFromNow}m"
        else -> {
            val h = minutesFromNow / 60
            val m = minutesFromNow % 60
            if (m == 0) "in ${h}h" else "in ${h}h ${m}m"
        }
    }

    fun resolveBusTrips(
        dataset: BusDataset,
        stopName: String,
        nowMinutes: Int,
    ): Pair<List<ResolvedBusTrip>, List<ResolvedBusTrip>> {
        val resolvedStop = normalizeStopName(stopName, dataset.stops) ?: stopName
        val resolved = dataset.trips
            .asSequence()
            .filter { it.from.equals(resolvedStop, ignoreCase = true) }
            .mapNotNull { trip ->
                val departMin = parseTimeToMinutes(trip.resolvedDepart24h) ?: return@mapNotNull null
                val delta = departMin - nowMinutes
                val status = when {
                    delta < 0 -> BusTripStatus.DEPARTED
                    delta <= 5 -> BusTripStatus.BOARDING
                    else -> BusTripStatus.SCHEDULED
                }
                ResolvedBusTrip(
                    trip = trip,
                    departMinutes = departMin,
                    depart12h = trip.departAt12h.ifBlank { format12h(trip.resolvedDepart24h) },
                    minutesFromNow = delta,
                    status = status,
                )
            }
            .sortedBy { it.departMinutes }
            .toList()

        val upcoming = resolved.filter { it.status != BusTripStatus.DEPARTED }
        val earlier = resolved.filter { it.status == BusTripStatus.DEPARTED }
        return upcoming to earlier
    }

    fun isWeekend(date: LocalDate): Boolean =
        date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY

    // -----------------------------------------------------------------------
    // Mess Menu Engine (ISO weekday cycle: Mon=1 .. Sun=7)
    // -----------------------------------------------------------------------

    private val MEAL_WINDOWS = mapOf(
        "breakfast" to (7 * 60 to 9 * 60),
        "lunch" to (11 * 60 + 45 to 14 * 60),
        "snacks" to (16 * 60 to 17 * 60 + 30),
        "dinner" to (19 * 60 to 21 * 60),
    )

    fun cycleDayForDate(date: LocalDate): Int = date.dayOfWeek.value // Mon=1 .. Sun=7

    fun isPureVegMess(dataset: MessMenuDataset, messCode: String): Boolean =
        dataset.pureVegMessCodes.any { it.equals(messCode.trim(), ignoreCase = true) }

    fun cycleDayForMess(dataset: MessMenuDataset, messCode: String, date: LocalDate): Int {
        val isoWeekday = date.dayOfWeek.value // Mon=1 .. Sun=7
        if (isPureVegMess(dataset, messCode)) return isoWeekday
        val rotation = dataset.messRotations.entries
            .firstOrNull { it.key.equals(messCode.trim(), ignoreCase = true) }
            ?.value
        return rotation?.get(isoWeekday.toString())?.coerceIn(1, 7) ?: isoWeekday
    }

    fun cycleLabelForMess(dataset: MessMenuDataset, messCode: String, date: LocalDate): String =
        if (isPureVegMess(dataset, messCode)) {
            "Pure Veg"
        } else {
            "Cycle Day ${cycleDayForMess(dataset, messCode, date)}"
        }

    fun isNonVegDish(dish: String): Boolean =
        NON_VEG_DISH_REGEX.containsMatchIn(dish)

    private val NON_VEG_DISH_REGEX = Regex(
        """\b(chicken|fish|egg|omelette|alfam|mutton|prawn|beef|meat)\b""",
        RegexOption.IGNORE_CASE,
    )

    fun weekdayNameForCycleDay(cycleDay: Int): String {
        val dow = DayOfWeek.of(cycleDay.coerceIn(1, 7))
        return dow.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
    }

    fun resolveMealsForDate(
        dataset: MessMenuDataset,
        date: LocalDate,
        today: LocalDate,
        nowMinutes: Int,
        flags: List<MessFoodFlag> = emptyList(),
        messCode: String = "MBH2-1",
    ): List<ResolvedMessMeal> {
        val pureVeg = isPureVegMess(dataset, messCode)
        val cycleDay = cycleDayForMess(dataset, messCode, date)
        val rawMeals = if (pureVeg && dataset.pureVegCycle.isNotEmpty()) {
            dataset.pureVegCycle[date.dayOfWeek.value.toString()].orEmpty()
        } else {
            dataset.cycle[cycleDay.toString()].orEmpty()
        }
        val isToday = date == today
        val isPastDate = date.isBefore(today)

        var assignedNext = false
        return rawMeals.map { meal ->
            val key = meal.meal.trim().lowercase(Locale.ENGLISH)
            val window = MEAL_WINDOWS[key]
            val state = when {
                isPastDate -> MealTimeState.PAST
                !isToday -> MealTimeState.UPCOMING
                window == null -> MealTimeState.UPCOMING
                nowMinutes in window.first..window.second -> MealTimeState.NOW
                nowMinutes > window.second -> MealTimeState.PAST
                !assignedNext -> {
                    assignedNext = true
                    MealTimeState.NEXT
                }
                else -> MealTimeState.UPCOMING
            }
            val matchingFlags = if (pureVeg) {
                emptyList()
            } else {
                flags.filter {
                    it.cycleDay == cycleDay && it.meal.equals(meal.meal, ignoreCase = true)
                }
            }
            val mergedNotes = (meal.notes + matchingFlags.mapNotNull { it.note?.takeIf { n -> n.isNotBlank() } }).distinct()
            ResolvedMessMeal(
                meal = meal,
                state = state,
                flagged = meal.flagged || matchingFlags.isNotEmpty(),
                notes = mergedNotes,
            )
        }
    }

    fun searchMessDishes(
        dataset: MessMenuDataset,
        query: String,
        messCode: String = "MBH2-1",
    ): List<MessDishMatch> {
        val needle = query.trim().lowercase(Locale.ENGLISH)
        if (needle.length < 2) return emptyList()
        val pureVeg = isPureVegMess(dataset, messCode)
        val rotation = dataset.messRotations.entries
            .firstOrNull { it.key.equals(messCode.trim(), ignoreCase = true) }
            ?.value
        val matches = mutableListOf<MessDishMatch>()
        for (isoWeekday in 1..7) {
            val dayName = weekdayNameForCycleDay(isoWeekday)
            val meals = if (pureVeg && dataset.pureVegCycle.isNotEmpty()) {
                dataset.pureVegCycle[isoWeekday.toString()].orEmpty()
            } else {
                val mappedCycle = rotation?.get(isoWeekday.toString())?.coerceIn(1, 7) ?: isoWeekday
                dataset.cycle[mappedCycle.toString()].orEmpty()
            }
            for (meal in meals) {
                val hits = (meal.items + meal.extras).filter { it.lowercase(Locale.ENGLISH).contains(needle) }
                if (hits.isNotEmpty()) {
                    matches += MessDishMatch(
                        cycleDay = isoWeekday,
                        weekdayName = dayName,
                        mealName = meal.meal,
                        timeWindow = meal.timeWindow,
                        matchedItems = hits,
                    )
                }
            }
        }
        return matches
    }

    fun formatRemainingSeconds(totalSeconds: Long): String {
        val safe = totalSeconds.coerceAtLeast(0L)
        val mins = safe / 60L
        val secs = safe % 60L
        return "${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}"
    }

    // -----------------------------------------------------------------------
    // Mess Dish Favorites & Offline NITC Campus Essentials
    // -----------------------------------------------------------------------

    fun normalizeDishKey(dish: String): String =
        dish.trim().lowercase(Locale.ENGLISH).replace(Regex("\\s+"), " ")

    fun isFavoriteDish(dish: String, favorites: Set<String>): Boolean {
        if (favorites.isEmpty()) return false
        val norm = normalizeDishKey(dish)
        return norm in favorites || favorites.any { fav -> fav.length >= 3 && norm.contains(fav) }
    }

    fun findUpcomingFavoriteMatches(
        dataset: MessMenuDataset,
        favorites: Set<String>,
        messCode: String,
        today: LocalDate,
    ): List<Pair<LocalDate, MessDishMatch>> {
        if (favorites.isEmpty()) return emptyList()
        val pureVeg = isPureVegMess(dataset, messCode)
        val rotation = dataset.messRotations.entries
            .firstOrNull { it.key.equals(messCode.trim(), ignoreCase = true) }
            ?.value

        val results = mutableListOf<Pair<LocalDate, MessDishMatch>>()
        for (offset in 0L..6L) {
            val date = today.plusDays(offset)
            val isoWeekday = date.dayOfWeek.value
            val dayName = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
            val meals = if (pureVeg && dataset.pureVegCycle.isNotEmpty()) {
                dataset.pureVegCycle[isoWeekday.toString()].orEmpty()
            } else {
                val mappedCycle = rotation?.get(isoWeekday.toString())?.coerceIn(1, 7) ?: isoWeekday
                dataset.cycle[mappedCycle.toString()].orEmpty()
            }
            for (meal in meals) {
                val hits = meal.items.filter { isFavoriteDish(it, favorites) }
                if (hits.isNotEmpty()) {
                    results += date to MessDishMatch(
                        cycleDay = isoWeekday,
                        weekdayName = dayName,
                        mealName = meal.meal,
                        timeWindow = meal.timeWindow,
                        matchedItems = hits,
                    )
                }
            }
        }
        return results
    }

    data class CampusFacility(
        val name: String,
        val location: String,
        val hoursLabel: String,
        val openWindowsWeekday: List<IntRange>,
        val openWindowsWeekend: List<IntRange> = openWindowsWeekday,
    ) {
        fun isOpenNow(date: LocalDate, nowMinutes: Int): Boolean {
            val windows = if (isWeekend(date)) openWindowsWeekend else openWindowsWeekday
            return windows.any { nowMinutes in it }
        }
    }

    data class CampusContact(
        val name: String,
        val detail: String,
        val phone: String,
    )

    val NITC_FACILITIES: List<CampusFacility> = listOf(
        CampusFacility(
            name = "Central Library (Nalanda)",
            location = "Academic Complex",
            hoursLabel = "Mon–Sat 08:00 – 00:00 · Sun 09:00 – 21:00",
            openWindowsWeekday = listOf((8 * 60)..(23 * 60 + 59)),
            openWindowsWeekend = listOf((9 * 60)..(21 * 60)),
        ),
        CampusFacility(
            name = "NITC Health Centre",
            location = "Near Main Gate",
            hoursLabel = "Open 24 × 7 (OPD 09:00 – 17:00)",
            openWindowsWeekday = listOf(0..(23 * 60 + 59)),
        ),
        CampusFacility(
            name = "Main Canteen",
            location = "Central Campus",
            hoursLabel = "07:30 – 21:30 daily",
            openWindowsWeekday = listOf((7 * 60 + 30)..(21 * 60 + 30)),
        ),
        CampusFacility(
            name = "Mini Canteen & Bakery",
            location = "Hostel Zone",
            hoursLabel = "08:00 – 22:00 daily",
            openWindowsWeekday = listOf((8 * 60)..(22 * 60)),
        ),
        CampusFacility(
            name = "Rajpath / Nescafé",
            location = "Academic Walkway",
            hoursLabel = "09:00 – 23:00 daily",
            openWindowsWeekday = listOf((9 * 60)..(23 * 60)),
        ),
        CampusFacility(
            name = "Amul Parlour",
            location = "Near Auditorium",
            hoursLabel = "10:00 – 22:00 daily",
            openWindowsWeekday = listOf((10 * 60)..(22 * 60)),
        ),
        CampusFacility(
            name = "Sports Complex & Gym",
            location = "West Campus",
            hoursLabel = "06:00 – 09:00 · 16:00 – 20:30",
            openWindowsWeekday = listOf((6 * 60)..(9 * 60), (16 * 60)..(20 * 60 + 30)),
        ),
        CampusFacility(
            name = "Academic Section",
            location = "Admin Block",
            hoursLabel = "Mon–Fri 09:00 – 17:00",
            openWindowsWeekday = listOf((9 * 60)..(17 * 60)),
            openWindowsWeekend = emptyList(),
        ),
        CampusFacility(
            name = "SBI Branch & Post Office",
            location = "Near Main Gate",
            hoursLabel = "Mon–Fri 10:00 – 16:00",
            openWindowsWeekday = listOf((10 * 60)..(16 * 60)),
            openWindowsWeekend = emptyList(),
        ),
    )

    val NITC_CONTACTS: List<CampusContact> = listOf(
        CampusContact("Health Centre / Ambulance", "24×7 campus medical emergency", "04952286652"),
        CampusContact("Campus Security & Main Gate", "24×7 security control room", "04952286118"),
        CampusContact("Chief Warden / Hostel Office", "Hostel administration & mess", "04952286192"),
        CampusContact("Academic Section", "Registration, grades & certificates", "04952286119"),
        CampusContact("National Ambulance", "Emergency medical helpline", "108"),
    )
}
