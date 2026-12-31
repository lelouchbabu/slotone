package com.nitc.slotone.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.nitc.slotone.engine.CraveboxStock
import com.nitc.slotone.model.CraveboxMachine
import com.nitc.slotone.engine.CampusToolsEngine
import com.nitc.slotone.model.BusDataset
import com.nitc.slotone.model.CampusApiErrorEnvelope
import com.nitc.slotone.model.CampusHealthResponse
import com.nitc.slotone.model.CraveboxInventoryResponse
import com.nitc.slotone.model.CraveboxMachineDataset
import com.nitc.slotone.model.LaundryStatusResponse
import com.nitc.slotone.model.LaundryStore
import com.nitc.slotone.model.LaundryTimerState
import com.nitc.slotone.model.MessAlternative
import com.nitc.slotone.model.MessAlternativesResponse
import com.nitc.slotone.model.MessCaterer
import com.nitc.slotone.model.MessCaterersResponse
import com.nitc.slotone.model.MessFlagsResponse
import com.nitc.slotone.model.MessFoodFlag
import com.nitc.slotone.model.MessMenuDataset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class CampusApiException(
    val statusCode: Int,
    val errorCode: String,
    override val message: String,
) : Exception(message)

data class CampusToolPreferences(
    val activeTool: String = "BUS",
    val busStop: String = DEFAULT_BUS_STOP,
    val messCode: String = DEFAULT_MESS_CODE,
    val craveboxId: String = DEFAULT_CRAVEBOX_ID,
    val laundryLocation: String = DEFAULT_LAUNDRY_LOCATION,
) {
    companion object {
        const val DEFAULT_BUS_STOP = "Mega Boys Hostel"
        const val DEFAULT_MESS_CODE = "MBH2-1"
        const val DEFAULT_CRAVEBOX_ID = "mbh2"
        const val DEFAULT_LAUNDRY_LOCATION = "all"
    }
}

/**
 * Loads bundled offline NITC campus datasets (Bus, Mess, Cravebox machines) and fetches live
 * campus data directly from the RecVerse services with zero user setup.
 *
 * A previously configured `slotone-campus-api` server still works as an optional override when
 * [normalizeBaseUrl] returns a non-blank URL.
 */
class CampusToolsRepository(private val appContext: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val prefs by lazy {
        appContext.getSharedPreferences("slotone_campus_tools", Context.MODE_PRIVATE)
    }

    suspend fun loadBundledBusDataset(): BusDataset = withContext(Dispatchers.IO) {
        val raw = appContext.assets.open("campus/bus.json").bufferedReader().use { it.readText() }
        json.decodeFromString<BusDataset>(raw)
    }

    suspend fun loadBundledMessDataset(): MessMenuDataset = withContext(Dispatchers.IO) {
        val raw = appContext.assets.open("campus/mess-menu.json").bufferedReader().use { it.readText() }
        json.decodeFromString<MessMenuDataset>(raw)
    }

    suspend fun loadBundledCraveboxMachines(): CraveboxMachineDataset = withContext(Dispatchers.IO) {
        val raw = appContext.assets.open("campus/cravebox-machines.json").bufferedReader().use { it.readText() }
        val data = json.decodeFromString<CraveboxMachineDataset>(raw)
        data.copy(machines = data.machines.map { machine ->
            val pin = prefs.getString("machine_pin_${machine.id}", null)
            if (CampusToolsEngine.machineUrl(pin) != null) machine.copy(vpin = pin) else machine
        })
    }

    fun loadLaundryTimer(): LaundryTimerState? {
        val raw = prefs.getString(KEY_LAUNDRY_TIMER, null) ?: return null
        return runCatching { json.decodeFromString<LaundryTimerState>(raw) }.getOrNull()
    }

    fun saveLaundryTimer(timer: LaundryTimerState?) {
        prefs.edit().apply {
            if (timer == null) remove(KEY_LAUNDRY_TIMER)
            else putString(KEY_LAUNDRY_TIMER, json.encodeToString(timer))
        }.apply()
    }

    fun saveMachinePin(id: String, pin: String) {
        prefs.edit().putString("machine_pin_$id", pin).apply()
    }

    fun loadPreferences(): CampusToolPreferences = CampusToolPreferences(
        activeTool = prefs.getString(KEY_PREF_TOOL, "BUS") ?: "BUS",
        busStop = prefs.getString(KEY_PREF_BUS_STOP, CampusToolPreferences.DEFAULT_BUS_STOP)
            ?: CampusToolPreferences.DEFAULT_BUS_STOP,
        messCode = prefs.getString(KEY_PREF_MESS_CODE, CampusToolPreferences.DEFAULT_MESS_CODE)
            ?: CampusToolPreferences.DEFAULT_MESS_CODE,
        craveboxId = prefs.getString(KEY_PREF_CRAVEBOX_ID, CampusToolPreferences.DEFAULT_CRAVEBOX_ID)
            ?: CampusToolPreferences.DEFAULT_CRAVEBOX_ID,
        laundryLocation = prefs.getString(KEY_PREF_LAUNDRY_LOC, CampusToolPreferences.DEFAULT_LAUNDRY_LOCATION)
            ?: CampusToolPreferences.DEFAULT_LAUNDRY_LOCATION,
    )

    fun saveActiveTool(toolName: String) {
        prefs.edit().putString(KEY_PREF_TOOL, toolName).apply()
    }

    fun saveBusStop(stop: String) {
        prefs.edit().putString(KEY_PREF_BUS_STOP, stop).apply()
    }

    fun saveMessCode(code: String) {
        prefs.edit().putString(KEY_PREF_MESS_CODE, code).apply()
    }

    fun saveCraveboxId(machineId: String) {
        prefs.edit().putString(KEY_PREF_CRAVEBOX_ID, machineId).apply()
    }

    fun saveLaundryLocation(location: String) {
        prefs.edit().putString(KEY_PREF_LAUNDRY_LOC, location).apply()
    }

    fun loadFavoriteMessDishes(): Set<String> =
        prefs.getStringSet(KEY_FAVORITE_DISHES, emptySet())?.toSet().orEmpty()

    fun saveFavoriteMessDishes(dishes: Set<String>) {
        prefs.edit().putStringSet(KEY_FAVORITE_DISHES, dishes).apply()
    }

    fun migratePreferencesIfUnset(
        busStop: String,
        messCode: String,
        craveboxId: String,
        laundryLocation: String,
    ): CampusToolPreferences {
        val editor = prefs.edit()
        var changed = false
        if (!prefs.contains(KEY_PREF_BUS_STOP) && busStop.isNotBlank()) {
            editor.putString(KEY_PREF_BUS_STOP, busStop)
            changed = true
        }
        if (!prefs.contains(KEY_PREF_MESS_CODE) && messCode.isNotBlank()) {
            editor.putString(KEY_PREF_MESS_CODE, messCode)
            changed = true
        }
        if (!prefs.contains(KEY_PREF_CRAVEBOX_ID) && craveboxId.isNotBlank()) {
            editor.putString(KEY_PREF_CRAVEBOX_ID, craveboxId)
            changed = true
        }
        if (!prefs.contains(KEY_PREF_LAUNDRY_LOC) && laundryLocation.isNotBlank()) {
            editor.putString(KEY_PREF_LAUNDRY_LOC, laundryLocation)
            changed = true
        }
        if (changed) editor.apply()
        return loadPreferences()
    }

    // Upgrade from 2.8.0 without retaining any old storefront credentials.
    fun clearCraveboxTokens() {
        prefs.edit()
            .remove(KEY_CRAVEBOX_ID_TOKEN)
            .remove(KEY_CRAVEBOX_APPCHECK_TOKEN)
            .remove(KEY_CRAVEBOX_TOKENS_SAVED_AT)
            .apply()
    }

    suspend fun checkHealth(baseUrl: String): Result<CampusHealthResponse> =
        getJson(baseUrl, "/health")

    suspend fun fetchMessCaterers(baseUrl: String): Result<MessCaterersResponse> =
        if (normalizeBaseUrl(baseUrl) != null) {
            getJson(baseUrl, "/api/mess/caterers")
        } else {
            directFetchMessCaterers()
        }

    suspend fun fetchMessFlags(baseUrl: String): Result<MessFlagsResponse> =
        if (normalizeBaseUrl(baseUrl) != null) {
            getJson(baseUrl, "/api/mess/flags")
        } else {
            directFetchMessFlags()
        }

    suspend fun fetchMessAlternatives(baseUrl: String): Result<MessAlternativesResponse> =
        if (normalizeBaseUrl(baseUrl) != null) {
            getJson(baseUrl, "/api/mess/alternatives")
        } else {
            directFetchMessAlternatives()
        }

    suspend fun fetchLaundryStatus(baseUrl: String, fresh: Boolean = false): Result<LaundryStatusResponse> =
        if (normalizeBaseUrl(baseUrl) != null) {
            val path = if (fresh) "/api/laundry/status?fresh=true" else "/api/laundry/status"
            getJson(baseUrl, path)
        } else {
            directFetchLaundryStatus(fresh)
        }

    private val bundledStock by lazy {
        val raw = appContext.assets.open("campus/cravebox-stock.json").bufferedReader().use { it.readText() }
        json.decodeFromString<Map<String, CraveboxInventoryResponse>>(raw)
            .filter { (pin, stock) -> stock.machine.vpin == pin && CampusToolsEngine.machineUrl(pin) != null }
    }

    private val productCatalog by lazy {
        bundledStock.values.flatMap { it.items }.sortedBy { it.thumbnailAsset != null }.associateBy { it.name.lowercase() }
    }

    suspend fun loadStockSnapshots(): Map<String, CraveboxInventoryResponse> = withContext(Dispatchers.IO) {
        val saved = runCatching {
            json.decodeFromString<Map<String, CraveboxInventoryResponse>>(prefs.getString(STOCK_CACHE, null) ?: "{}")
        }.getOrDefault(emptyMap())
        val result = bundledStock.toMutableMap()
        for ((pin, stock) in saved) {
            val time = runCatching { java.time.Instant.parse(stock.fetchedAt) }.getOrNull() ?: continue
            if (stock.machine.vpin != pin || CampusToolsEngine.machineUrl(pin) == null ||
                time.isAfter(java.time.Instant.now().plusSeconds(300)) || stock.items.isEmpty() ||
                stock.items.size != stock.totalItems || stock.items.distinctBy { it.id }.size != stock.totalItems
            ) continue
            val bundled = result[pin]
            if (bundled != null && !time.isAfter(java.time.Instant.parse(bundled.fetchedAt))) continue
            result[pin] = stock.copy(items = stock.items.map {
                it.copy(thumbnailAsset = productCatalog[it.name.lowercase()]?.thumbnailAsset)
            })
        }
        result
    }

    suspend fun refreshStock(machine: CraveboxMachine): CraveboxInventoryResponse? {
        val pin = machine.vpin ?: return null
        val network = appContext.getSystemService(ConnectivityManager::class.java)
        if (network.getNetworkCapabilities(network.activeNetwork)
                ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) != true) return null
        val menu = CraveboxStorefront.menu(appContext, pin) ?: return null
        return withContext(Dispatchers.Default) { CraveboxStock.parse(machine, menu, productCatalog) }
    }

    suspend fun cacheStock(stock: Map<String, CraveboxInventoryResponse>) = withContext(Dispatchers.IO) {
        val updated = stock.values.filter { it != bundledStock[it.machine.vpin] }
            .sortedByDescending { it.fetchedAt }.take(16).associateBy { it.machine.vpin.orEmpty() }
        prefs.edit().putString(STOCK_CACHE, json.encodeToString(updated)).apply()
    }

    // -----------------------------------------------------------------------
    // Direct RecVerse upstream calls (public publishable key)
    // -----------------------------------------------------------------------

    private fun recverseHeaders(): Map<String, String> = mapOf(
        "apikey" to RECVERSE_PUBLISHABLE_KEY,
        "Authorization" to "Bearer $RECVERSE_PUBLISHABLE_KEY",
    )

    private suspend fun directFetchMessCaterers(): Result<MessCaterersResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val query = "select=${encodeQuery("mess_code,caterer_name,approved_at")}&order=mess_code.asc"
            val rows = requestJson("$RECVERSE_BASE_URL/rest/v1/mess_caterers?$query", recverseHeaders()).jsonArrayOrEmpty()
            MessCaterersResponse(
                messes = rows.mapNotNull { row ->
                    val obj = row as? JsonObject ?: return@mapNotNull null
                    val code = obj.stringOrNull("mess_code") ?: return@mapNotNull null
                    MessCaterer(
                        messCode = code,
                        catererName = obj.stringOrNull("caterer_name").orEmpty(),
                        approvedAt = obj.stringOrNull("approved_at"),
                    )
                },
            )
        }
    }

    private suspend fun directFetchMessFlags(): Result<MessFlagsResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val query = "select=${encodeQuery("id,cycle_day,meal,note")}&order=cycle_day.asc"
            val rows = requestJson("$RECVERSE_BASE_URL/rest/v1/mess_food_flags?$query", recverseHeaders()).jsonArrayOrEmpty()
            MessFlagsResponse(
                flags = rows.mapNotNull { row ->
                    val obj = row as? JsonObject ?: return@mapNotNull null
                    MessFoodFlag(
                        id = obj.stringOrNull("id").orEmpty(),
                        cycleDay = obj.intOrNull("cycle_day") ?: 0,
                        meal = obj.stringOrNull("meal").orEmpty(),
                        note = obj.stringOrNull("note"),
                    )
                },
            )
        }
    }

    private suspend fun directFetchMessAlternatives(): Result<MessAlternativesResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val select = "id,name,item,price,image_url,priority,is_active,created_at,updated_at,phone,map_location"
            val query = "select=${encodeQuery(select)}&order=priority.desc"
            val rows = requestJson("$RECVERSE_BASE_URL/rest/v1/mess_alternatives?$query", recverseHeaders()).jsonArrayOrEmpty()
            MessAlternativesResponse(
                alternatives = rows.mapNotNull { row ->
                    val obj = row as? JsonObject ?: return@mapNotNull null
                    MessAlternative(
                        id = obj.stringOrNull("id").orEmpty(),
                        name = obj.stringOrNull("name").orEmpty(),
                        item = obj.stringOrNull("item").orEmpty(),
                        price = obj.doubleOrNull("price"),
                        imageUrl = obj.stringOrNull("image_url"),
                        priority = obj.intOrNull("priority") ?: 0,
                        active = obj.booleanOrNull("is_active") ?: false,
                        phone = obj.stringOrNull("phone"),
                        mapLocation = obj.stringOrNull("map_location"),
                    )
                },
            )
        }
    }

    private suspend fun directFetchLaundryStatus(fresh: Boolean): Result<LaundryStatusResponse> =
        withContext(Dispatchers.IO) {
            runCatching {
                val headers = recverseHeaders().toMutableMap()
                if (fresh) {
                    headers["Cache-Control"] = "no-cache"
                    headers["Pragma"] = "no-cache"
                }
                val body = requestText("$RECVERSE_BASE_URL/functions/v1/laundry-status", headers)
                val raw = json.decodeFromString<LaundryStatusResponse>(body)
                if (raw.summary.washersTotal == 0 && raw.summary.dryersTotal == 0 && raw.machines.isEmpty()) {
                    throw CampusApiException(502, "UPSTREAM_INVALID", "Laundry upstream returned an unexpected payload.")
                }
                normalizeLaundry(raw)
            }
        }

    // -----------------------------------------------------------------------
    // HTTP helpers
    // -----------------------------------------------------------------------

    private suspend fun requestJson(url: String, headers: Map<String, String> = emptyMap()): JsonElement =
        json.parseToJsonElement(requestText(url, headers))

    private suspend fun requestText(url: String, headers: Map<String, String> = emptyMap()): String =
        withContext(Dispatchers.IO) {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6_000
                readTimeout = 10_000
                setRequestProperty("Accept", "application/json")
                headers.forEach { (key, value) -> setRequestProperty(key, value) }
            }
            try {
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (code !in 200..299) {
                    val parsedErr = runCatching { json.decodeFromString<CampusApiErrorEnvelope>(body) }
                        .getOrNull()?.error
                    val genericMessage = runCatching {
                        ((json.parseToJsonElement(body) as? JsonObject)?.get("message") as? JsonPrimitive)?.content
                    }.getOrNull()
                    val errorMessage = parsedErr?.message?.ifBlank { null }
                        ?: genericMessage?.ifBlank { null }
                        ?: "Server returned HTTP $code"
                    throw CampusApiException(
                        statusCode = code,
                        errorCode = parsedErr?.code?.ifBlank { "HTTP_$code" } ?: "HTTP_$code",
                        message = errorMessage,
                    )
                }
                body
            } finally {
                conn.disconnect()
            }
        }

    private suspend inline fun <reified T> getJson(baseUrl: String, path: String): Result<T> =
        runCatching {
            val normalizedBase = normalizeBaseUrl(baseUrl)
                ?: throw CampusApiException(0, "NO_API_URL", "Campus API URL is not configured.")
            val body = requestText("$normalizedBase$path")
            json.decodeFromString<T>(body)
        }

    private fun encodeQuery(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun JsonElement.jsonArrayOrEmpty(): List<JsonElement> = (this as? JsonArray).orEmpty()

    private fun JsonObject.stringOrNull(key: String): String? {
        val value = this[key] as? JsonPrimitive ?: return null
        if (value is JsonNull) return null
        return value.content
    }

    private fun JsonObject.intOrNull(key: String): Int? =
        (this[key] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.intOrNull

    private fun JsonObject.doubleOrNull(key: String): Double? =
        (this[key] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.doubleOrNull

    private fun JsonObject.booleanOrNull(key: String): Boolean? =
        (this[key] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.booleanOrNull

    companion object {
        private const val STOCK_CACHE = "cravebox_stock_v1"
        private const val KEY_LAUNDRY_TIMER = "laundry_timer_v1"
        private const val KEY_PREF_TOOL = "pref_active_tool_v1"
        private const val KEY_PREF_BUS_STOP = "pref_bus_stop_v1"
        private const val KEY_PREF_MESS_CODE = "pref_mess_code_v1"
        private const val KEY_PREF_CRAVEBOX_ID = "pref_cravebox_id_v1"
        private const val KEY_PREF_LAUNDRY_LOC = "pref_laundry_location_v1"
        private const val KEY_FAVORITE_DISHES = "favorite_mess_dishes_v1"
        private const val KEY_CRAVEBOX_ID_TOKEN = "cravebox_id_token"
        private const val KEY_CRAVEBOX_APPCHECK_TOKEN = "cravebox_appcheck_token"
        private const val KEY_CRAVEBOX_TOKENS_SAVED_AT = "cravebox_tokens_saved_at"

        const val RECVERSE_BASE_URL = "https://recverse.ibinujaleel.dev"
        const val RECVERSE_PUBLISHABLE_KEY = "sb_publishable_ECrMAbJDhekxUc5nKa_OiQ_jhYNRptU"
        fun normalizeLaundry(raw: LaundryStatusResponse): LaundryStatusResponse {
            val summary = raw.summary
            val washersBusy = (summary.washersTotal - summary.washersFree).coerceAtLeast(0)
            val dryersBusy = (summary.dryersTotal - summary.dryersFree).coerceAtLeast(0)
            val locations = raw.machines
                .map { it.location }
                .filter { it.isNotBlank() }
                .distinct()
            return raw.copy(
                store = if (raw.store.name.isBlank()) LaundryStore(name = "Campus laundry") else raw.store,
                summary = summary.copy(
                    washersBusy = washersBusy,
                    dryersBusy = dryersBusy,
                    washersBusyness = busynessLevel(summary.washersFree, summary.washersTotal),
                    dryersBusyness = busynessLevel(summary.dryersFree, summary.dryersTotal),
                ),
                locations = locations,
            )
        }

        fun busynessLevel(free: Int, total: Int): String {
            if (total <= 0) return "unknown"
            val busyRatio = 1.0 - free.toDouble() / total.toDouble()
            return when {
                busyRatio < 0.35 -> "low"
                busyRatio < 0.65 -> "medium"
                busyRatio < 0.9 -> "high"
                else -> "full"
            }
        }

        fun normalizeBaseUrl(raw: String): String? {
            val trimmed = raw.trim().trimEnd('/')
            if (trimmed.isEmpty()) return null
            val withScheme = if (trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true)
            ) {
                trimmed
            } else {
                "http://$trimmed"
            }
            return runCatching {
                val parsed = URL(withScheme)
                if (parsed.host.isNullOrBlank()) null else withScheme
            }.getOrNull()
        }
    }
}
