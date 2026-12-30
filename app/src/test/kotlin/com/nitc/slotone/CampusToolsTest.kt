package com.nitc.slotone

import com.nitc.slotone.data.CampusToolsRepository
import com.nitc.slotone.engine.CampusToolsEngine
import com.nitc.slotone.engine.CraveboxStock
import com.nitc.slotone.model.CraveboxMachine
import com.nitc.slotone.model.CraveboxItem
import java.time.Instant
import com.nitc.slotone.model.BusDataset
import com.nitc.slotone.model.BusTripStatus
import com.nitc.slotone.model.CraveboxInventoryResponse
import com.nitc.slotone.model.CraveboxMachineDataset
import com.nitc.slotone.model.LaundryStatusResponse
import com.nitc.slotone.model.MealTimeState
import com.nitc.slotone.model.MessFoodFlag
import com.nitc.slotone.model.MessMenuDataset
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

class CampusToolsTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private fun readAsset(name: String) = assetFile(name).readText()

    private fun assetFile(name: String): File {
        val candidates = listOf(
            File("src/main/assets/campus/$name"),
            File("app/src/main/assets/campus/$name"),
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("Asset $name not found in ${candidates.map { it.absolutePath }}")
        return file
    }

    @Test
    fun bundledBusDataset_parsesAll215TripsAndResolvesUpcoming() {
        val dataset = json.decodeFromString<BusDataset>(readAsset("bus.json"))
        assertEquals(5, dataset.stops.size)
        assertEquals(215, dataset.trips.size)

        // At 07:38 AM from MBH, 07:40 Bus 1 is BOARDING (<= 5 min), 07:20 & 07:30 are earlier
        val (upcoming, earlier) = CampusToolsEngine.resolveBusTrips(
            dataset = dataset,
            stopName = "MBH",
            nowMinutes = 7 * 60 + 38,
        )
        assertTrue(upcoming.isNotEmpty())
        assertEquals(2, earlier.size)
        assertEquals("07:40", upcoming.first().trip.resolvedDepart24h)
        assertEquals(BusTripStatus.BOARDING, upcoming.first().status)
        assertEquals(2, upcoming.first().minutesFromNow)
        assertEquals("in 2m", CampusToolsEngine.formatCountdown(upcoming.first().minutesFromNow))
    }

    @Test
    fun bundledMessDataset_parsesAll7DaysAndResolvesLiveMealState() {
        val dataset = json.decodeFromString<MessMenuDataset>(readAsset("mess-menu.json"))
        assertEquals(17, dataset.messCodes.size)
        assertEquals(7, dataset.cycle.size)
        assertEquals(7, dataset.pureVegCycle.size)
        for (day in 1..7) {
            assertEquals(4, dataset.cycle[day.toString()]?.size)
            assertEquals(4, dataset.pureVegCycle[day.toString()]?.size)
        }

        // Wednesday 2026-12-30: MBH2-1 maps Wed -> Cycle Day 1 (Masala Dosa, Chicken Curry)
        val wed = LocalDate.of(2026, 12, 30)
        assertEquals(3, CampusToolsEngine.cycleDayForDate(wed))
        assertEquals(1, CampusToolsEngine.cycleDayForMess(dataset, "MBH2-1", wed))
        assertEquals("Cycle Day 1", CampusToolsEngine.cycleLabelForMess(dataset, "MBH2-1", wed))
        val meals = CampusToolsEngine.resolveMealsForDate(
            dataset = dataset,
            date = wed,
            today = wed,
            nowMinutes = 19 * 60 + 30,
            flags = listOf(MessFoodFlag(id = "f1", cycleDay = 1, meal = "Dinner", note = "Special menu")),
            messCode = "MBH2-1",
        )
        assertEquals(MealTimeState.PAST, meals[0].state)
        assertEquals(MealTimeState.PAST, meals[1].state)
        assertEquals(MealTimeState.PAST, meals[2].state)
        assertEquals(MealTimeState.NOW, meals[3].state)
        assertTrue(meals[3].flagged)
        assertEquals(listOf("Special menu"), meals[3].notes)
        assertTrue(meals[0].meal.items.first().contains("Masala Dosa"))

        // At 10:00 AM -> Breakfast is PAST, Lunch is NEXT, Snacks & Dinner are UPCOMING
        val morningMeals = CampusToolsEngine.resolveMealsForDate(
            dataset = dataset,
            date = wed,
            today = wed,
            nowMinutes = 10 * 60,
            messCode = "MBH2-1",
        )
        assertEquals(MealTimeState.PAST, morningMeals[0].state)
        assertEquals(MealTimeState.NEXT, morningMeals[1].state)
        assertEquals(MealTimeState.UPCOMING, morningMeals[2].state)
        assertEquals(MealTimeState.UPCOMING, morningMeals[3].state)

        // Switching to a different mess changes the menu for the same date (fixes old-mess cache bug)
        assertEquals(3, CampusToolsEngine.cycleDayForMess(dataset, "A", wed))
        assertEquals(5, CampusToolsEngine.cycleDayForMess(dataset, "B", wed))
        val messAMeals = CampusToolsEngine.resolveMealsForDate(dataset, wed, wed, 10 * 60, messCode = "A")
        val messBMeals = CampusToolsEngine.resolveMealsForDate(dataset, wed, wed, 10 * 60, messCode = "B")
        assertTrue(messAMeals[0].meal.items.first().contains("Rava Dosa"))
        assertTrue(messBMeals[0].meal.items.first().contains("Paav Bhaji"))
        assertFalse(messAMeals[0].meal.items == meals[0].meal.items)

        // Pure Veg messes (E and MBH2-3) serve the dedicated Pure Veg schedule with zero non-veg dishes
        assertTrue(CampusToolsEngine.isPureVegMess(dataset, "E"))
        assertTrue(CampusToolsEngine.isPureVegMess(dataset, "MBH2-3"))
        assertEquals("Pure Veg", CampusToolsEngine.cycleLabelForMess(dataset, "E", wed))
        val vegMeals = CampusToolsEngine.resolveMealsForDate(dataset, wed, wed, 10 * 60, messCode = "E")
        assertTrue(vegMeals[0].meal.items.first().contains("Oothappam"))
        assertTrue(vegMeals.flatMap { it.meal.items }.none { CampusToolsEngine.isNonVegDish(it) })

        // Dish search is scoped to the selected mess's rotation
        val biriyaniMbh2 = CampusToolsEngine.searchMessDishes(dataset, "biriyani", messCode = "MBH2-1")
        val biriyaniA = CampusToolsEngine.searchMessDishes(dataset, "biriyani", messCode = "A")
        assertTrue(biriyaniMbh2.isNotEmpty())
        assertTrue(biriyaniA.isNotEmpty())
        assertFalse(biriyaniMbh2.map { it.weekdayName } == biriyaniA.map { it.weekdayName })
    }

    @Test
    fun bundledCraveboxMachines_parsesAll8MachinesWithVpins() {
        val dataset = json.decodeFromString<CraveboxMachineDataset>(readAsset("cravebox-machines.json"))
        assertEquals(8, dataset.machines.size)
        val mbh2 = dataset.machines.first { it.id == "mbh2" }
        assertEquals("MBH2", mbh2.displayLabel)
        assertEquals("124020", mbh2.vpin)
        assertTrue(dataset.machines.all { !it.vpin.isNullOrBlank() })
    }

    @Test
    fun machineLinksAreDistinctAndRestrictedToSixAsciiDigits() {
        val machines = json.decodeFromString<CraveboxMachineDataset>(readAsset("cravebox-machines.json")).machines
        val urls = machines.map { CampusToolsEngine.machineUrl(it.vpin) }
        assertFalse(urls.contains(null))
        assertEquals(8, urls.distinct().size)
        assertEquals("https://vendek.in/?qrcode=124020", urls.first())
        assertEquals("https://vendek.in/?qrcode=001234", CampusToolsEngine.machineUrl("001234"))
        listOf(null, "", "１２３４５６", "12345", "124020&x", "1234567").forEach {
            assertNull(CampusToolsEngine.machineUrl(it))
        }
    }

    @Test
    fun weekdayServiceSkipsWeekendsAndRollsOverAfterLastBus() {
        val friday = LocalDate.of(2027, 1, 1)
        assertEquals(friday, CampusToolsEngine.serviceDate(friday, true))
        assertEquals(friday.plusDays(3), CampusToolsEngine.serviceDate(friday, false))
        assertEquals(friday.plusDays(3), CampusToolsEngine.serviceDate(friday.plusDays(1), true))
        assertEquals(friday.plusDays(3), CampusToolsEngine.serviceDate(friday.plusDays(2), false))
        assertEquals(friday.plusDays(4), CampusToolsEngine.serviceDate(friday.plusDays(3), false))
    }

    @Test
    fun offlineStock_matchesEveryPinAndBundledPhoto() {
        val machines = json.decodeFromString<CraveboxMachineDataset>(readAsset("cravebox-machines.json")).machines
        val stock = json.decodeFromString<Map<String, CraveboxInventoryResponse>>(readAsset("cravebox-stock.json"))
        assertEquals(machines.mapNotNull { it.vpin }.toSet(), stock.keys)
        for (machine in machines) {
            val inventory = stock.getValue(machine.vpin!!)
            assertEquals(machine, inventory.machine)
            java.time.Instant.parse(inventory.fetchedAt)
            assertTrue(inventory.items.isNotEmpty())
            assertEquals(inventory.items.size, inventory.totalItems)
            assertEquals(inventory.totalItems, inventory.items.distinctBy { it.id }.size)
            assertEquals(inventory.inStockCount, inventory.items.count { it.inStock })
            inventory.items.forEach { item ->
                assertTrue(item.name.isNotBlank() && item.price > 0 && item.category in inventory.categories)
                assertEquals(item.inStock, (item.left ?: -1) > 0)
                item.thumbnailAsset?.let { name ->
                    assertTrue(Regex("[a-f0-9]{16}[.]png").matches(name))
                    assertTrue(assetFile("products/$name").length() > 0)
                }
            }
        }
    }

    private val machine = CraveboxMachine(id = "mbh2", vpin = "124020")
    private val menu = """
        2 Products
        You can select upto 3 products
        Milma Mango Fruit drink
        200 ml
        6 in stock
        ₹ 20.00
        Add
        +
        Galaxy Smooth Milk Chocolate 100
        0 in stock
        ₹ 100.00
        Add
        +
        Connection Failed.
        Retry
    """.trimIndent()

    @Test
    fun storefrontReadsCurrentQuantitiesAndReusesLocalPictures() {
        val catalog = mapOf("milma mango fruit drink 200 ml" to CraveboxItem(name = "Milma Mango Fruit drink 200 ml",
            category = "Drinks", thumbnailAsset = "fruit.png", left = 19))
        val result = CraveboxStock.parse(machine, menu, catalog)!!
        assertEquals("124020", result.machine.vpin)
        assertEquals(1, result.inStockCount)
        assertEquals(6, result.items.first().left)
        assertEquals("fruit.png", result.items.first().thumbnailAsset)
        assertEquals("Galaxy Smooth Milk Chocolate", result.items.last().name)
        assertEquals("Snacks", result.items.last().category)
        assertFalse(result.items.last().inStock)
    }

    @Test
    fun rejectIncompleteOrInvalidCatalogs() {
        for (invalid in listOf("Select a Machine", "", menu.replace("2 Products", "3 Products"),
            menu.replace("6 in stock", "Unknown"), menu.replace("₹ 20.00", "Loading"), menu.take(100))) {
            assertNull(CraveboxStock.parse(machine, invalid, emptyMap()))
        }
        assertNull(CraveboxStock.parse(machine.copy(vpin = "abc"), menu, emptyMap()))
    }

    @Test
    fun refreshChecksOnlyWhenDueAndHandlesClockChanges() {
        val now = Instant.parse("2026-12-30T14:00:00Z")
        assertEquals(0L, CraveboxStock.nextCheckMs(null, now))
        assertEquals(0L, CraveboxStock.nextCheckMs("invalid", now))
        assertEquals(0L, CraveboxStock.nextCheckMs(now.plusSeconds(3).toString(), now))
        assertEquals(0L, CraveboxStock.nextCheckMs(now.minusSeconds(300).toString(), now))
        assertEquals(1_000L, CraveboxStock.nextCheckMs(now.minusSeconds(299).toString(), now))
        assertEquals(300_000L, CraveboxStock.nextCheckMs(now.toString(), now))
    }

    @Test
    fun campusApiResponses_deserializeLaundryAndCraveboxContracts() {
        val laundryJson = """
            {
              "fetchedAt": "2026-12-30T12:25:36.500Z",
              "store": { "id": "store1", "name": "Campus laundry" },
              "summary": {
                "washersFree": 22, "washersTotal": 28,
                "dryersFree": 5, "dryersTotal": 6,
                "washersBusy": 6, "dryersBusy": 1,
                "washersBusyness": "low", "dryersBusyness": "low"
              },
              "machines": [
                {
                  "id": "m1", "name": "Washer 1", "kind": "washer",
                  "state": "available", "location": "mbh", "locationLabel": "MBH",
                  "remainingMin": 0, "doorOpen": false, "model": "R_1329"
                }
              ],
              "locations": ["mbh"],
              "cached": false,
              "stale": false
            }
        """.trimIndent()
        val laundry = json.decodeFromString<LaundryStatusResponse>(laundryJson)
        assertEquals(22, laundry.summary.washersFree)
        assertEquals("low", laundry.summary.washersBusyness)
        assertEquals(1, laundry.machines.size)

        val craveboxJson = """
            {
              "machine": { "id": "mbh2", "name": "MBH2", "label": "MBH2", "location": "Mega Boys Hostel 2", "vpin": "124020" },
              "fetchedAt": "2026-12-30T12:30:00.000Z",
              "totalItems": 1,
              "inStockCount": 1,
              "categories": ["Chocolate"],
              "items": [
                {
                  "id": "c1", "name": "Snickers Berry Whip 75", "category": "Chocolate",
                  "price": 75, "left": 10, "inStock": true, "imageUrl": null, "productCode": "SNK75"
                }
              ],
              "cached": false,
              "stale": false
            }
        """.trimIndent()
        val inv = json.decodeFromString<CraveboxInventoryResponse>(craveboxJson)
        assertEquals("mbh2", inv.machine.id)
        assertEquals(1, inv.items.size)
        assertEquals(75.0, inv.items.first().price, 0.01)
        assertEquals(10, inv.items.first().left)
    }

    @Test
    fun laundryDirectNormalization_computesBusynessAndLocations() {
        val rawJson = """
            {
              "fetchedAt": "2026-12-30T12:13:33.940Z",
              "store": { "id": "store1", "name": "Campus laundry" },
              "summary": { "washersFree": 18, "washersTotal": 28, "dryersFree": 5, "dryersTotal": 6 },
              "machines": [
                { "id": "m1", "name": "Washer 1", "kind": "washer", "state": "available", "location": "mbh", "locationLabel": "MBH", "remainingMin": 0, "doorOpen": false },
                { "id": "m2", "name": "Washer 2", "kind": "washer", "state": "busy", "location": "lh", "locationLabel": "LH", "remainingMin": 12, "doorOpen": false }
              ]
            }
        """.trimIndent()
        val raw = json.decodeFromString<LaundryStatusResponse>(rawJson)
        assertEquals("unknown", raw.summary.washersBusyness)

        val normalized = CampusToolsRepository.normalizeLaundry(raw)
        assertEquals(10, normalized.summary.washersBusy)
        assertEquals("medium", normalized.summary.washersBusyness)
        assertEquals(1, normalized.summary.dryersBusy)
        assertEquals("low", normalized.summary.dryersBusyness)
        assertEquals(listOf("mbh", "lh"), normalized.locations)
        assertEquals("unknown", CampusToolsRepository.busynessLevel(0, 0))
        assertEquals("low", CampusToolsRepository.busynessLevel(9, 10))
        assertEquals("medium", CampusToolsRepository.busynessLevel(6, 10))
        assertEquals("high", CampusToolsRepository.busynessLevel(2, 10))
        assertEquals("full", CampusToolsRepository.busynessLevel(0, 10))
    }

    @Test
    fun baseUrlNormalization_handlesSchemesAndBlankValues() {
        assertNull(CampusToolsRepository.normalizeBaseUrl(""))
        assertNull(CampusToolsRepository.normalizeBaseUrl("   "))
        assertEquals("http://10.0.2.2:8787", CampusToolsRepository.normalizeBaseUrl("10.0.2.2:8787/"))
        assertEquals("https://api.example.com", CampusToolsRepository.normalizeBaseUrl("https://api.example.com///"))
        assertNotNull(CampusToolsRepository.normalizeBaseUrl("http://192.168.1.10:8787"))
        assertFalse(CampusToolsEngine.formatRemainingSeconds(95).isBlank())
        assertEquals("01:35", CampusToolsEngine.formatRemainingSeconds(95))
    }
}
