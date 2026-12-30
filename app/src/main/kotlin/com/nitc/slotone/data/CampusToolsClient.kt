package com.nitc.slotone.data

import android.content.Context
import com.nitc.slotone.model.BusDataset
import com.nitc.slotone.model.CampusApiErrorEnvelope
import com.nitc.slotone.model.CampusHealthResponse
import com.nitc.slotone.model.CraveboxInventoryResponse
import com.nitc.slotone.model.CraveboxItem
import com.nitc.slotone.model.CraveboxMachineDataset
import com.nitc.slotone.model.CraveboxMachinesResponse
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
import java.time.Instant
import kotlin.math.roundToInt

class CampusApiException(
    val statusCode: Int,
    val errorCode: String,
    override val message: String,
) : Exception(message)

/**
 * Loads bundled offline NITC campus datasets (Bus, Mess, Cravebox machines) and fetches live
 * campus data directly from the public RecVerse / Vendekin backends with zero user setup.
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
        json.decodeFromString<CraveboxMachineDataset>(raw)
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

    fun hasCraveboxTokens(): Boolean =
        !prefs.getString(KEY_CRAVEBOX_ID_TOKEN, null).isNullOrBlank() &&
            !prefs.getString(KEY_CRAVEBOX_APPCHECK_TOKEN, null).isNullOrBlank()

    fun saveCraveboxTokens(idToken: String, appCheckToken: String) {
        val bearer = stripBearer(idToken)
        val appCheck = stripBearer(appCheckToken)
        if (bearer.isBlank() || appCheck.isBlank()) return
        prefs.edit()
            .putString(KEY_CRAVEBOX_ID_TOKEN, bearer)
            .putString(KEY_CRAVEBOX_APPCHECK_TOKEN, appCheck)
            .putLong(KEY_CRAVEBOX_TOKENS_SAVED_AT, System.currentTimeMillis())
            .apply()
    }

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

    suspend fun fetchCraveboxMachines(baseUrl: String): Result<CraveboxMachinesResponse> =
        if (normalizeBaseUrl(baseUrl) != null) {
            getJson(baseUrl, "/api/cravebox/machines")
        } else {
            runCatching { CraveboxMachinesResponse(loadBundledCraveboxMachines().machines) }
        }

    suspend fun fetchCraveboxInventory(
        baseUrl: String,
        machineId: String,
        fresh: Boolean = false,
    ): Result<CraveboxInventoryResponse> {
        if (normalizeBaseUrl(baseUrl) != null) {
            val encoded = URLEncoder.encode(machineId, "UTF-8")
            val path = if (fresh) {
                "/api/cravebox/machines/$encoded/inventory?fresh=true"
            } else {
                "/api/cravebox/machines/$encoded/inventory"
            }
            return getJson(baseUrl, path)
        }
        return directFetchCraveboxInventory(machineId)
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
    // Direct Vendekin Firestore calls (tokens captured from the official WebView)
    // -----------------------------------------------------------------------

    private suspend fun directFetchCraveboxInventory(machineId: String): Result<CraveboxInventoryResponse> =
        withContext(Dispatchers.IO) {
            runCatching {
                val machine = loadBundledCraveboxMachines().machines
                    .firstOrNull { it.id.equals(machineId, ignoreCase = true) }
                    ?: throw CampusApiException(404, "UNKNOWN_MACHINE", "Unknown Cravebox machine: $machineId")
                val vpin = machine.vpin?.takeIf { it.isNotBlank() }
                    ?: throw CampusApiException(
                        503,
                        "CRAVEBOX_VPIN_MISSING",
                        "No Vendekin V-Pin is configured for ${machine.name} yet.",
                    )
                val idToken = prefs.getString(KEY_CRAVEBOX_ID_TOKEN, null).orEmpty()
                val appCheckToken = prefs.getString(KEY_CRAVEBOX_APPCHECK_TOKEN, null).orEmpty()
                if (idToken.isBlank() || appCheckToken.isBlank()) {
                    throw CampusApiException(
                        503,
                        "CRAVEBOX_AUTH_REQUIRED",
                        "Open Vendekin once to load live Cravebox stock.",
                    )
                }

                val headers = mapOf(
                    "Authorization" to "Bearer $idToken",
                    "X-Firebase-AppCheck" to appCheckToken,
                )
                val base = "$FIRESTORE_BASE_URL/qrcodes/${URLEncoder.encode(vpin, "UTF-8")}"
                val keyParam = "key=${encodeQuery(VENDEKIN_WEB_API_KEY)}"

                val parent = try {
                    requestJson("$base?$keyParam", headers)
                } catch (err: CampusApiException) {
                    if (err.statusCode == 401 || err.statusCode == 403) throw mapFirestoreAuthError(err)
                    null
                }
                var firstError: Throwable? = null
                val coils = try {
                    requestJson("$base/coils?$keyParam&pageSize=300", headers)
                } catch (err: CampusApiException) {
                    if (err.statusCode == 401 || err.statusCode == 403) throw mapFirestoreAuthError(err)
                    firstError = err
                    null
                }
                val compartments = try {
                    requestJson("$base/compartments?$keyParam&pageSize=300", headers)
                } catch (err: CampusApiException) {
                    if (err.statusCode == 401 || err.statusCode == 403) throw mapFirestoreAuthError(err)
                    if (firstError == null) firstError = err
                    null
                }
                if (parent == null && coils == null && compartments == null) {
                    throw firstError ?: CampusApiException(502, "UPSTREAM_ERROR", "Could not reach Vendekin.")
                }

                val coilDocs = firestoreDocuments(coils)
                val compartmentDocs = firestoreDocuments(compartments)
                var products = coilDocs.mapNotNull(::mapCraveboxProduct)
                if (products.isEmpty()) products = compartmentDocs.mapNotNull(::mapCraveboxProduct)
                products = mergeCraveboxProducts(products)
                    .sortedWith(
                        compareBy<CraveboxItem> { it.category.lowercase() }
                            .thenByDescending { it.left ?: 0 }
                            .thenBy { it.name.lowercase() },
                    )

                val parentFields = ((parent as? JsonObject)?.get("fields") as? JsonObject)
                    ?.let(::decodeFirestoreFields)
                    .orEmpty()
                val vendekinName = (parentFields["name"]
                    ?: parentFields["machineName"]
                    ?: parentFields["machine_name"]) as? String

                CraveboxInventoryResponse(
                    machine = machine,
                    fetchedAt = Instant.now().toString(),
                    totalItems = products.size,
                    inStockCount = products.count { it.inStock },
                    categories = products.map { it.category }.distinct().sorted(),
                    items = products,
                    vendekinName = vendekinName,
                    cached = false,
                    stale = false,
                )
            }
        }

    private fun mapFirestoreAuthError(err: CampusApiException): CampusApiException = when (err.statusCode) {
        401 -> CampusApiException(
            401,
            "CRAVEBOX_TOKEN_EXPIRED",
            "Vendekin session expired. Open Vendekin again to refresh live stock access.",
        )
        else -> CampusApiException(
            403,
            "CRAVEBOX_ACCESS_DENIED",
            "Vendekin denied live stock access. Open Vendekin again to refresh.",
        )
    }

    private fun firestoreDocuments(element: JsonElement?): List<JsonObject> {
        val obj = element as? JsonObject ?: return emptyList()
        val docs = obj["documents"] as? JsonArray ?: return emptyList()
        return docs.mapNotNull { it as? JsonObject }
    }

    private fun decodeFirestoreValue(element: JsonElement?): Any? {
        if (element == null || element is JsonNull) return null
        val obj = element as? JsonObject ?: return null
        (obj["stringValue"] as? JsonPrimitive)?.let { return it.content }
        (obj["integerValue"] as? JsonPrimitive)?.let { return it.content.toLongOrNull()?.toDouble() ?: it.doubleOrNull }
        (obj["doubleValue"] as? JsonPrimitive)?.let { return it.doubleOrNull }
        (obj["booleanValue"] as? JsonPrimitive)?.let { return it.booleanOrNull }
        if (obj.containsKey("nullValue")) return null
        (obj["timestampValue"] as? JsonPrimitive)?.let { return it.content }
        (obj["referenceValue"] as? JsonPrimitive)?.let { return it.content }
        (obj["bytesValue"] as? JsonPrimitive)?.let { return it.content }
        obj["arrayValue"]?.let { array ->
            val values = ((array as? JsonObject)?.get("values") as? JsonArray).orEmpty()
            return values.map(::decodeFirestoreValue)
        }
        obj["mapValue"]?.let { map ->
            val fields = (map as? JsonObject)?.get("fields") as? JsonObject
            return fields?.let(::decodeFirestoreFields).orEmpty()
        }
        return null
    }

    private fun decodeFirestoreFields(fields: JsonObject): Map<String, Any?> {
        val out = LinkedHashMap<String, Any?>()
        for ((key, value) in fields) out[key] = decodeFirestoreValue(value)
        return out
    }

    private fun pickField(obj: Map<String, Any?>, aliases: List<String>, depth: Int = 0): Any? {
        if (depth > 2) return null
        for (alias in aliases) {
            val value = obj[alias]
            if (value != null && value != "") return value
        }
        for (nestedKey in NESTED_PRODUCT_KEYS) {
            @Suppress("UNCHECKED_CAST")
            val nested = obj[nestedKey] as? Map<String, Any?> ?: continue
            val found = pickField(nested, aliases, depth + 1)
            if (found != null) return found
        }
        return null
    }

    private fun toNumber(value: Any?): Double? = when (value) {
        is Number -> value.toDouble().takeIf { it.isFinite() }
        is String -> value.replace(Regex("[^0-9.\\-]"), "").toDoubleOrNull()?.takeIf { it.isFinite() }
        else -> null
    }

    private fun toPrice(value: Any?): Double? =
        toNumber(value)?.let { (it * 100.0).roundToInt() / 100.0 }

    private fun mapCraveboxProduct(doc: JsonObject): CraveboxItem? {
        val fields = (doc["fields"] as? JsonObject)?.let(::decodeFirestoreFields) ?: return null
        val name = pickField(fields, NAME_ALIASES)
        if (name !is String || name.isBlank()) return null
        val price = toPrice(pickField(fields, PRICE_ALIASES)) ?: 0.0
        val leftValue = toNumber(pickField(fields, LEFT_ALIASES))
        val clippedLeft = leftValue?.coerceAtLeast(0.0)?.roundToInt()
        val category = (pickField(fields, CATEGORY_ALIASES) as? String)?.trim().orEmpty()
        val imageUrl = (pickField(fields, IMAGE_ALIASES) as? String)?.takeIf { it.isNotBlank() }
        val productCode = pickField(fields, CODE_ALIASES)?.toString()?.takeIf { it.isNotBlank() }
        val docName = doc.stringOrNull("name").orEmpty()
        val docId = docName.substringAfterLast('/').ifBlank { docName }
        return CraveboxItem(
            id = docId,
            name = name.trim(),
            category = category.ifBlank { "Uncategorised" },
            price = price,
            left = clippedLeft,
            inStock = clippedLeft?.let { it > 0 } ?: true,
            imageUrl = imageUrl,
            productCode = productCode,
        )
    }

    private fun mergeCraveboxProducts(products: List<CraveboxItem>): List<CraveboxItem> {
        val byKey = LinkedHashMap<String, CraveboxItem>()
        for (product in products) {
            val key = "${product.name.lowercase()}::${product.price}"
            val existing = byKey[key]
            if (existing == null) {
                byKey[key] = product
                continue
            }
            val left = if (existing.left == null && product.left == null) {
                null
            } else {
                (existing.left ?: 0) + (product.left ?: 0)
            }
            byKey[key] = existing.copy(
                id = "${existing.id},${product.id}",
                left = left,
                inStock = left?.let { it > 0 } ?: true,
                category = if (existing.category == "Uncategorised") product.category else existing.category,
                imageUrl = existing.imageUrl ?: product.imageUrl,
            )
        }
        return byKey.values.toList()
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
        private const val KEY_LAUNDRY_TIMER = "laundry_timer_v1"
        private const val KEY_CRAVEBOX_ID_TOKEN = "cravebox_id_token"
        private const val KEY_CRAVEBOX_APPCHECK_TOKEN = "cravebox_appcheck_token"
        private const val KEY_CRAVEBOX_TOKENS_SAVED_AT = "cravebox_tokens_saved_at"

        const val RECVERSE_BASE_URL = "https://recverse.ibinujaleel.dev"
        const val RECVERSE_PUBLISHABLE_KEY = "sb_publishable_ECrMAbJDhekxUc5nKa_OiQ_jhYNRptU"
        const val VENDEKIN_WEB_API_KEY = "AIzaSyBWIWqX7awHz04K28K91e9mp2jTN3IDzzU"
        private const val FIRESTORE_BASE_URL =
            "https://firestore.googleapis.com/v1/projects/vendekinproduction/databases/(default)/documents"

        private val NAME_ALIASES = listOf(
            "name", "productName", "product_name", "itemName", "item_name", "title",
            "product", "displayName", "display_name",
        )
        private val CATEGORY_ALIASES = listOf(
            "category", "categoryName", "category_name", "productCategory", "product_category",
            "subCategory", "sub_category", "type",
        )
        private val PRICE_ALIASES = listOf(
            "price", "sellingPrice", "selling_price", "salePrice", "sale_price",
            "productPrice", "product_price", "unitPrice", "unit_price", "mrp", "MRP",
            "amount", "cost", "rate",
        )
        private val LEFT_ALIASES = listOf(
            "left", "stock", "stockLeft", "stock_left", "quantity", "qty",
            "availableStock", "available_stock", "availableQuantity", "available_quantity",
            "remainingStock", "remaining_stock", "remaining", "currentStock", "current_stock",
            "count", "unitsLeft", "units_left",
        )
        private val IMAGE_ALIASES = listOf(
            "imageUrl", "image_url", "image", "img", "photo", "productImage",
            "product_image", "thumbnail",
        )
        private val CODE_ALIASES = listOf(
            "productCode", "product_code", "sku", "code", "productId", "product_id",
        )
        private val NESTED_PRODUCT_KEYS = listOf(
            "product", "productDetails", "product_details", "item", "details",
        )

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
                cached = false,
                stale = false,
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

        private fun stripBearer(value: String): String {
            val trimmed = value.trim()
            return if (trimmed.startsWith("Bearer ", ignoreCase = true)) {
                trimmed.substring(7).trim()
            } else {
                trimmed
            }
        }
    }
}
