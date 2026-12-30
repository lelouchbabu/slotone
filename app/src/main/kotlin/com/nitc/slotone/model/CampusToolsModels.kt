package com.nitc.slotone.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// ---------------------------------------------------------------------------
// Bus Timings (bundled offline + GET /api/bus/*)
// ---------------------------------------------------------------------------

@Serializable
data class BusDataset(
    val source: String = "",
    val dayType: String = "weekday",
    val timezone: String = "Asia/Kolkata",
    val notes: List<String> = emptyList(),
    val stops: List<String> = emptyList(),
    val trips: List<BusTrip> = emptyList(),
)

@Serializable
data class BusTrip(
    val from: String = "",
    val depart: String = "",
    val departAt: String = "",
    val departAt12h: String = "",
    val bus: String = "",
    val destination: String = "",
    val route: List<String> = emptyList(),
) {
    val resolvedDepart24h: String
        get() = depart.ifBlank { departAt }
}

enum class BusTripStatus {
    DEPARTED,
    BOARDING,
    SCHEDULED,
}

data class ResolvedBusTrip(
    val trip: BusTrip,
    val departMinutes: Int,
    val depart12h: String,
    val minutesFromNow: Int,
    val status: BusTripStatus,
)

// ---------------------------------------------------------------------------
// Mess Menu (bundled offline + GET /api/mess/*)
// ---------------------------------------------------------------------------

@Serializable
data class MessMenuDataset(
    val source: String = "",
    val messCodes: List<String> = emptyList(),
    val pureVegMessCodes: List<String> = emptyList(),
    val messRotations: Map<String, Map<String, Int>> = emptyMap(),
    val cycle: Map<String, List<MessMeal>> = emptyMap(),
    val pureVegCycle: Map<String, List<MessMeal>> = emptyMap(),
)

@Serializable
data class MessMeal(
    val meal: String = "",
    val timeWindow: String = "",
    val items: List<String> = emptyList(),
    val extras: List<String> = emptyList(),
    val flagged: Boolean = false,
    val notes: List<String> = emptyList(),
)

@Serializable
data class MessCaterer(
    val messCode: String = "",
    val catererName: String = "",
    val approvedAt: String? = null,
)

@Serializable
data class MessCaterersResponse(
    val messes: List<MessCaterer> = emptyList(),
    val stale: Boolean = false,
)

@Serializable
data class MessFoodFlag(
    val id: String = "",
    val cycleDay: Int = 0,
    val meal: String = "",
    val note: String? = null,
)

@Serializable
data class MessFlagsResponse(
    val flags: List<MessFoodFlag> = emptyList(),
    val stale: Boolean = false,
)

@Serializable
data class MessAlternative(
    val id: String = "",
    val name: String = "",
    val item: String = "",
    val price: Double? = null,
    val imageUrl: String? = null,
    val priority: Int = 0,
    val active: Boolean = false,
    val phone: String? = null,
    val mapLocation: String? = null,
)

@Serializable
data class MessAlternativesResponse(
    val alternatives: List<MessAlternative> = emptyList(),
    val stale: Boolean = false,
)

enum class MealTimeState {
    PAST,
    NOW,
    NEXT,
    UPCOMING,
}

data class ResolvedMessMeal(
    val meal: MessMeal,
    val state: MealTimeState,
    val flagged: Boolean,
    val notes: List<String>,
)

data class MessDishMatch(
    val cycleDay: Int,
    val weekdayName: String,
    val mealName: String,
    val timeWindow: String,
    val matchedItems: List<String>,
)

// ---------------------------------------------------------------------------
// Laundry (GET /api/laundry/status + offline local cycle timer)
// ---------------------------------------------------------------------------

@Serializable
data class LaundryStore(
    val id: String? = null,
    val name: String = "Campus laundry",
)

@Serializable
data class LaundrySummary(
    val washersFree: Int = 0,
    val washersTotal: Int = 0,
    val dryersFree: Int = 0,
    val dryersTotal: Int = 0,
    val washersBusy: Int = 0,
    val dryersBusy: Int = 0,
    val washersBusyness: String = "unknown",
    val dryersBusyness: String = "unknown",
)

@Serializable
data class LaundryMachine(
    val id: String = "",
    val name: String = "",
    val kind: String = "",
    val state: String = "",
    val location: String = "",
    val locationLabel: String = "",
    val remainingMin: Int = 0,
    val doorOpen: Boolean = false,
    val model: String? = null,
)

@Serializable
data class LaundryStatusResponse(
    val fetchedAt: String = "",
    val store: LaundryStore = LaundryStore(),
    val summary: LaundrySummary = LaundrySummary(),
    val machines: List<LaundryMachine> = emptyList(),
    val locations: List<String> = emptyList(),
    val cached: Boolean = false,
    val stale: Boolean = false,
)

@Serializable
data class LaundryTimerState(
    val label: String,
    val durationMinutes: Int,
    val endEpochMillis: Long,
)

// ---------------------------------------------------------------------------
// Cravebox (bundled machines + GET /api/cravebox/*)
// ---------------------------------------------------------------------------

@Serializable
data class CraveboxMachineDataset(
    val source: String = "",
    val machines: List<CraveboxMachine> = emptyList(),
    val vpinNotes: String? = null,
)

@Serializable
data class CraveboxMachine(
    val id: String = "",
    val name: String = "",
    val label: String = "",
    val location: String? = null,
    val vpin: String? = null,
    val hasVpin: Boolean = true,
) {
    val displayLabel: String
        get() = label.ifBlank { name }
}

@Serializable
data class CraveboxMachinesResponse(
    val machines: List<CraveboxMachine> = emptyList(),
)

@Serializable
data class CraveboxItem(
    val id: String = "",
    val name: String = "",
    val category: String = "Uncategorised",
    val price: Double = 0.0,
    val left: Int? = null,
    val inStock: Boolean = true,
    val imageUrl: String? = null,
    val productCode: String? = null,
    val thumbnailAsset: String? = null,
)

@Serializable
data class CraveboxInventoryResponse(
    val machine: CraveboxMachine = CraveboxMachine(),
    val fetchedAt: String = "",
    val totalItems: Int = 0,
    val inStockCount: Int = 0,
    val categories: List<String> = emptyList(),
    val items: List<CraveboxItem> = emptyList(),
    val vendekinName: String? = null,
    val cached: Boolean = false,
    val stale: Boolean = false,
)

// ---------------------------------------------------------------------------
// Shared Campus API responses & errors
// ---------------------------------------------------------------------------

@Serializable
data class CampusHealthResponse(
    val status: String = "",
    val service: String = "",
    val version: String = "",
    val time: String = "",
)

@Serializable
data class CampusApiErrorEnvelope(
    val error: CampusApiErrorBody? = null,
)

@Serializable
data class CampusApiErrorBody(
    val code: String = "",
    val message: String = "",
)
