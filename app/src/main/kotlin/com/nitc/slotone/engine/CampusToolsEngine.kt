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
}
