package com.nitc.slotone.data

import com.nitc.slotone.model.NitcSlotCell
import com.nitc.slotone.model.NitcSlotDefinition
import com.nitc.slotone.model.PeriodId
import com.nitc.slotone.model.SlotCategory
import com.nitc.slotone.model.SubjectColorId
import com.nitc.slotone.model.WeekdayKey

object NitcSlots {

    val WEEKDAYS: List<WeekdayKey> = listOf(
        WeekdayKey.MON,
        WeekdayKey.TUE,
        WeekdayKey.WED,
        WeekdayKey.THU,
        WeekdayKey.FRI,
    )

    val ALL_PERIODS: List<PeriodId> = PeriodId.entries
    val MORNING_PERIODS: List<PeriodId> = PeriodId.entries.filter { !it.isAfternoon }
    val AFTERNOON_PERIODS: List<PeriodId> = PeriodId.entries.filter { it.isAfternoon }

    val COLOR_OPTIONS: List<SubjectColorId> = listOf(
        SubjectColorId.INDIGO,
        SubjectColorId.COBALT,
        SubjectColorId.ORANGE,
        SubjectColorId.AMBER,
        SubjectColorId.ROSE,
        SubjectColorId.EMERALD,
        SubjectColorId.TEAL,
        SubjectColorId.SLATE,
    )

    private val STOP_WORDS = setOf("and", "of", "for", "the", "to", "in", "with", "&", "-", "–")

    /**
     * Derive a crisp, timetable-ready short label (e.g. "Operating Systems" -> "OS",
     * "OS & Networks Lab" -> "OSN LAB", "VLSI" -> "VLSI").
     */
    fun getShortSubjectLabel(name: String): String {
        val clean = name.trim().replace(Regex("\\s+"), " ")
        if (clean.isEmpty()) return "SUB"
        if (clean.length <= 8) return clean

        val words = clean.split(" ").filter { it.isNotEmpty() && !STOP_WORDS.contains(it.lowercase()) }
        if (words.isEmpty()) return clean.take(6).uppercase()

        val lastWord = words.last()
        val isLab = lastWord.equals("lab", ignoreCase = true) ||
            lastWord.equals("laboratory", ignoreCase = true)

        if (isLab && words.size > 1) {
            val prefixWords = words.dropLast(1)
            val prefix = if (prefixWords.size == 1 && prefixWords[0].length <= 4) {
                prefixWords[0].uppercase()
            } else {
                prefixWords.joinToString("") { w ->
                    if (w.length <= 3 && w == w.uppercase()) w else w.first().uppercase()
                }.take(4)
            }
            return "$prefix LAB"
        }

        if (words.size == 1) {
            return words[0].take(7)
        }

        return words.joinToString("") { w ->
            when {
                w.equals("database", ignoreCase = true) -> "DB"
                w.length <= 3 && w == w.uppercase() -> w
                else -> w.first().uppercase()
            }
        }.take(5)
    }

    fun getPeriodTimeRange(periodId: PeriodId, spanPeriods: Int = 1): String {
        if (spanPeriods <= 1) return periodId.label
        val endIdx = (periodId.index + spanPeriods - 1).coerceAtMost(ALL_PERIODS.lastIndex)
        val end = ALL_PERIODS[endIdx]
        return "${periodId.startTime} – ${end.endTime}"
    }

    fun getCoveredPeriods(periodId: PeriodId, spanPeriods: Int = 1): List<PeriodId> {
        val result = mutableListOf<PeriodId>()
        for (i in 0 until spanPeriods) {
            val idx = periodId.index + i
            if (idx in ALL_PERIODS.indices) {
                result += ALL_PERIODS[idx]
            }
        }
        return result
    }

    /**
     * Official NIT Calicut (NITC) Institute Slot System 1 (Morning Lectures / Afternoon Labs)
     */
    val SLOT_SYSTEM_1: List<NitcSlotDefinition> = listOf(
        // Core Morning Theory & 4th-Credit (+)
        NitcSlotDefinition(
            code = "A1",
            category = SlotCategory.CORE,
            description = "Mon 09:00 · Thu 11:00 · Fri 10:00",
            cells = listOf(
                NitcSlotCell(WeekdayKey.MON, PeriodId.P2),
                NitcSlotCell(WeekdayKey.THU, PeriodId.P4),
                NitcSlotCell(WeekdayKey.FRI, PeriodId.P3),
            ),
        ),
        NitcSlotDefinition(
            code = "A1+",
            category = SlotCategory.PLUS,
            baseSlot = "A1",
            description = "Wed 12:00 (A1 Tutorial / 4th Credit)",
            cells = listOf(NitcSlotCell(WeekdayKey.WED, PeriodId.P5)),
        ),
        NitcSlotDefinition(
            code = "B1",
            category = SlotCategory.CORE,
            description = "Mon 10:00 · Tue 09:00 · Fri 11:00",
            cells = listOf(
                NitcSlotCell(WeekdayKey.MON, PeriodId.P3),
                NitcSlotCell(WeekdayKey.TUE, PeriodId.P2),
                NitcSlotCell(WeekdayKey.FRI, PeriodId.P4),
            ),
        ),
        NitcSlotDefinition(
            code = "B1+",
            category = SlotCategory.PLUS,
            baseSlot = "B1",
            description = "Thu 12:00 (B1 Tutorial / 4th Credit)",
            cells = listOf(NitcSlotCell(WeekdayKey.THU, PeriodId.P5)),
        ),
        NitcSlotDefinition(
            code = "C1",
            category = SlotCategory.CORE,
            description = "Mon 11:00 · Tue 10:00 · Wed 09:00",
            cells = listOf(
                NitcSlotCell(WeekdayKey.MON, PeriodId.P4),
                NitcSlotCell(WeekdayKey.TUE, PeriodId.P3),
                NitcSlotCell(WeekdayKey.WED, PeriodId.P2),
            ),
        ),
        NitcSlotDefinition(
            code = "C1+",
            category = SlotCategory.PLUS,
            baseSlot = "C1",
            description = "Fri 12:00 (C1 Tutorial / 4th Credit)",
            cells = listOf(NitcSlotCell(WeekdayKey.FRI, PeriodId.P5)),
        ),
        NitcSlotDefinition(
            code = "D1",
            category = SlotCategory.CORE,
            description = "Tue 11:00 · Wed 10:00 · Thu 09:00",
            cells = listOf(
                NitcSlotCell(WeekdayKey.TUE, PeriodId.P4),
                NitcSlotCell(WeekdayKey.WED, PeriodId.P3),
                NitcSlotCell(WeekdayKey.THU, PeriodId.P2),
            ),
        ),
        NitcSlotDefinition(
            code = "D1+",
            category = SlotCategory.PLUS,
            baseSlot = "D1",
            description = "Mon 12:00 (D1 Tutorial / 4th Credit)",
            cells = listOf(NitcSlotCell(WeekdayKey.MON, PeriodId.P5)),
        ),
        NitcSlotDefinition(
            code = "E1",
            category = SlotCategory.CORE,
            description = "Wed 11:00 · Thu 10:00 · Fri 09:00",
            cells = listOf(
                NitcSlotCell(WeekdayKey.WED, PeriodId.P4),
                NitcSlotCell(WeekdayKey.THU, PeriodId.P3),
                NitcSlotCell(WeekdayKey.FRI, PeriodId.P2),
            ),
        ),
        NitcSlotDefinition(
            code = "E1+",
            category = SlotCategory.PLUS,
            baseSlot = "E1",
            description = "Tue 12:00 (E1 Tutorial / 4th Credit)",
            cells = listOf(NitcSlotCell(WeekdayKey.TUE, PeriodId.P5)),
        ),

        // Early / Late-Bird & Open Elective Slots (08:00 & 17:00)
        NitcSlotDefinition(
            code = "F",
            category = SlotCategory.ELECTIVE,
            description = "Mon 08:00 · Tue 17:00 · Thu 08:00",
            cells = listOf(
                NitcSlotCell(WeekdayKey.MON, PeriodId.P1),
                NitcSlotCell(WeekdayKey.TUE, PeriodId.P10),
                NitcSlotCell(WeekdayKey.THU, PeriodId.P1),
            ),
        ),
        NitcSlotDefinition(
            code = "F+",
            category = SlotCategory.PLUS,
            baseSlot = "F",
            description = "Fri 17:00 (F Tutorial / 4th Credit)",
            cells = listOf(NitcSlotCell(WeekdayKey.FRI, PeriodId.P10)),
        ),
        NitcSlotDefinition(
            code = "G",
            category = SlotCategory.ELECTIVE,
            description = "Mon 17:00 · Wed 08:00 · Thu 17:00",
            cells = listOf(
                NitcSlotCell(WeekdayKey.MON, PeriodId.P10),
                NitcSlotCell(WeekdayKey.WED, PeriodId.P1),
                NitcSlotCell(WeekdayKey.THU, PeriodId.P10),
            ),
        ),
        NitcSlotDefinition(
            code = "H",
            category = SlotCategory.ELECTIVE,
            description = "Tue 08:00 · Wed 17:00 · Fri 08:00",
            cells = listOf(
                NitcSlotCell(WeekdayKey.TUE, PeriodId.P1),
                NitcSlotCell(WeekdayKey.WED, PeriodId.P10),
                NitcSlotCell(WeekdayKey.FRI, PeriodId.P1),
            ),
        ),

        // Afternoon 3-Hour Lab Blocks (14:00 – 16:50)
        NitcSlotDefinition(
            code = "P1",
            category = SlotCategory.LAB,
            description = "Mon 14:00 – 16:50 (3-hr Lab)",
            cells = listOf(NitcSlotCell(WeekdayKey.MON, PeriodId.P7, spanPeriods = 3)),
        ),
        NitcSlotDefinition(
            code = "Q1",
            category = SlotCategory.LAB,
            description = "Tue 14:00 – 16:50 (3-hr Lab)",
            cells = listOf(NitcSlotCell(WeekdayKey.TUE, PeriodId.P7, spanPeriods = 3)),
        ),
        NitcSlotDefinition(
            code = "R1",
            category = SlotCategory.LAB,
            description = "Wed 14:00 – 16:50 (3-hr Lab)",
            cells = listOf(NitcSlotCell(WeekdayKey.WED, PeriodId.P7, spanPeriods = 3)),
        ),
        NitcSlotDefinition(
            code = "S1",
            category = SlotCategory.LAB,
            description = "Thu 14:00 – 16:50 (3-hr Lab)",
            cells = listOf(NitcSlotCell(WeekdayKey.THU, PeriodId.P7, spanPeriods = 3)),
        ),
        NitcSlotDefinition(
            code = "T1",
            category = SlotCategory.LAB,
            description = "Fri 14:00 – 16:50 (3-hr Lab)",
            cells = listOf(NitcSlotCell(WeekdayKey.FRI, PeriodId.P7, spanPeriods = 3)),
        ),

        // Afternoon Sub-Slots (15:00 – 16:50)
        NitcSlotDefinition("PA1", SlotCategory.EVENING, "Mon 15:00", cells = listOf(NitcSlotCell(WeekdayKey.MON, PeriodId.P8))),
        NitcSlotDefinition("PB1", SlotCategory.EVENING, "Mon 16:00", cells = listOf(NitcSlotCell(WeekdayKey.MON, PeriodId.P9))),
        NitcSlotDefinition("QA1", SlotCategory.EVENING, "Tue 15:00", cells = listOf(NitcSlotCell(WeekdayKey.TUE, PeriodId.P8))),
        NitcSlotDefinition("QB1", SlotCategory.EVENING, "Tue 16:00", cells = listOf(NitcSlotCell(WeekdayKey.TUE, PeriodId.P9))),
        NitcSlotDefinition("RA1", SlotCategory.EVENING, "Wed 15:00", cells = listOf(NitcSlotCell(WeekdayKey.WED, PeriodId.P8))),
        NitcSlotDefinition("RB1", SlotCategory.EVENING, "Wed 16:00", cells = listOf(NitcSlotCell(WeekdayKey.WED, PeriodId.P9))),
        NitcSlotDefinition("SA1", SlotCategory.EVENING, "Thu 15:00", cells = listOf(NitcSlotCell(WeekdayKey.THU, PeriodId.P8))),
        NitcSlotDefinition("SB1", SlotCategory.EVENING, "Thu 16:00", cells = listOf(NitcSlotCell(WeekdayKey.THU, PeriodId.P9))),
        NitcSlotDefinition("TA1", SlotCategory.EVENING, "Fri 15:00", cells = listOf(NitcSlotCell(WeekdayKey.FRI, PeriodId.P8))),
        NitcSlotDefinition("TB1", SlotCategory.EVENING, "Fri 16:00", cells = listOf(NitcSlotCell(WeekdayKey.FRI, PeriodId.P9))),
    )

    val SLOT_MAP: Map<String, NitcSlotDefinition> = SLOT_SYSTEM_1.associateBy { it.code }

    val STANDARD_MATRIX_SLOT_LABELS: Map<WeekdayKey, Map<PeriodId, String>> = mapOf(
        WeekdayKey.MON to mapOf(
            PeriodId.P1 to "F", PeriodId.P2 to "A1", PeriodId.P3 to "B1", PeriodId.P4 to "C1", PeriodId.P5 to "D1+",
            PeriodId.P7 to "P1", PeriodId.P8 to "P1 / PA1", PeriodId.P9 to "P1 / PB1", PeriodId.P10 to "G",
        ),
        WeekdayKey.TUE to mapOf(
            PeriodId.P1 to "H", PeriodId.P2 to "B1", PeriodId.P3 to "C1", PeriodId.P4 to "D1", PeriodId.P5 to "E1+",
            PeriodId.P7 to "Q1", PeriodId.P8 to "Q1 / QA1", PeriodId.P9 to "Q1 / QB1", PeriodId.P10 to "F",
        ),
        WeekdayKey.WED to mapOf(
            PeriodId.P1 to "G", PeriodId.P2 to "C1", PeriodId.P3 to "D1", PeriodId.P4 to "E1", PeriodId.P5 to "A1+",
            PeriodId.P7 to "R1", PeriodId.P8 to "R1 / RA1", PeriodId.P9 to "R1 / RB1", PeriodId.P10 to "H",
        ),
        WeekdayKey.THU to mapOf(
            PeriodId.P1 to "F", PeriodId.P2 to "D1", PeriodId.P3 to "E1", PeriodId.P4 to "A1", PeriodId.P5 to "B1+",
            PeriodId.P7 to "S1", PeriodId.P8 to "S1 / SA1", PeriodId.P9 to "S1 / SB1", PeriodId.P10 to "G",
        ),
        WeekdayKey.FRI to mapOf(
            PeriodId.P1 to "H", PeriodId.P2 to "E1", PeriodId.P3 to "A1", PeriodId.P4 to "B1", PeriodId.P5 to "C1+",
            PeriodId.P7 to "T1", PeriodId.P8 to "T1 / TA1", PeriodId.P9 to "T1 / TB1", PeriodId.P10 to "F+",
        ),
    )
}
