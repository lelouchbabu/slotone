package com.nitc.slotone.engine

import com.nitc.slotone.model.CraveboxInventoryResponse
import com.nitc.slotone.model.CraveboxItem
import com.nitc.slotone.model.CraveboxMachine
import java.time.Instant

/** Read just the public product rows. Never replace a working menu with a partial page. */
internal object CraveboxStock {
    const val INTERVAL_MS = 5 * 60_000L
    private val heading = Regex("""^(\d+) Products?$""", RegexOption.IGNORE_CASE)
    private val quantity = Regex("""^(\d+) in stock$""", RegexOption.IGNORE_CASE)
    private val amount = Regex("""^₹\s*(\d+(?:\.\d{1,2})?)$""")
    private val volume = Regex("""^\d+\s*ml$""", RegexOption.IGNORE_CASE)
    private val priceSuffix = Regex("""(?:\s*\(\s*(?:rs\.?\s*)?|\s+|-)(\d+)\)?$""", RegexOption.IGNORE_CASE)
    private val currencySuffix = Regex("""\s*[(~-]Rs\.?$""", RegexOption.IGNORE_CASE)
    private val drinks = Regex("tropicana|milk(?! chocolate)|juice|water|gatorade|cream\\s?bell|geks|alpha 8|sunfeast|milma|mogu|boba|smoodh|ocean|poko|cavins|jersey|fizz|boost|frooti|nimbooz|slice \\d", RegexOption.IGNORE_CASE)
    private val essentials = Regex("marker|gum 50ml|stay\\s?free|whisper|comfy|bella|amrutanjan|menstrual|listerine|fogg", RegexOption.IGNORE_CASE)

    fun parse(
        machine: CraveboxMachine,
        text: String,
        catalog: Map<String, CraveboxItem>,
        now: Instant = Instant.now(),
    ): CraveboxInventoryResponse? {
        if (CampusToolsEngine.machineUrl(machine.vpin) == null || text.length > 65_536) return null
        val rows = text.lineSequence().map { it.trim() }.filter { it.isNotBlank() }.toList()
        val count = heading.matchEntire(rows.firstOrNull() ?: return null)?.groupValues?.get(1)?.toIntOrNull()
            ?: return null
        if (count !in 1..500) return null
        val items = mutableListOf<CraveboxItem>()
        for (i in 2 until rows.lastIndex) {
            val left = quantity.matchEntire(rows[i])?.groupValues?.get(1)?.toIntOrNull() ?: continue
            val price = amount.matchEntire(rows[i + 1])?.groupValues?.get(1)?.toDoubleOrNull() ?: return null
            if (!price.isFinite() || price <= 0) return null
            val raw = if (volume.matches(rows[i - 1]) && rows[i - 2] != "+") {
                rows[i - 2] + " " + rows[i - 1]
            } else rows[i - 1]
            val name = priceSuffix.replace(raw) {
                if (it.groupValues[1].toDoubleOrNull() == price) "" else it.value
            }.replace(currencySuffix, "").trim()
            if (name.length !in 1..140 || name == "+" || name == "Add") return null
            val known = catalog[name.lowercase()]
            val category = known?.category ?: when {
                essentials.containsMatchIn(name) -> "Essentials"
                drinks.containsMatchIn(name) -> "Drinks"
                else -> "Snacks"
            }
            items += CraveboxItem(
                id = i.toString(), name = name, category = category, left = left, price = price,
                inStock = left > 0, thumbnailAsset = known?.thumbnailAsset,
            )
        }
        if (items.size != count) return null
        return CraveboxInventoryResponse(
            machine = machine, fetchedAt = now.toString(), totalItems = count,
            inStockCount = items.count { it.inStock }, items = items,
            categories = items.map { it.category }.distinct().sorted(),
        )
    }

    fun nextCheckMs(lastSuccess: String?, now: Instant = Instant.now()): Long {
        val captured = lastSuccess?.let { runCatching { Instant.parse(it) }.getOrNull() } ?: return 0
        val elapsed = now.toEpochMilli() - captured.toEpochMilli()
        return if (elapsed in 0 until INTERVAL_MS) INTERVAL_MS - elapsed else 0
    }
}
