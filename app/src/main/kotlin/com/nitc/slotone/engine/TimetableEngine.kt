package com.nitc.slotone.engine

import com.nitc.slotone.data.NitcAcademicCalendar
import com.nitc.slotone.data.NitcSlots
import com.nitc.slotone.model.AcademicCalendarOverride
import com.nitc.slotone.model.AttendanceHealth
import com.nitc.slotone.model.AttendanceRecord
import com.nitc.slotone.model.AttendanceStatus
import com.nitc.slotone.model.DayKey
import com.nitc.slotone.model.DayScheduleBundle
import com.nitc.slotone.model.ExtraClassOverlapCheck
import com.nitc.slotone.model.MatchingExtraTransition
import com.nitc.slotone.model.OverallAttendanceStats
import com.nitc.slotone.model.OverrideType
import com.nitc.slotone.model.PeriodId
import com.nitc.slotone.model.ResolvedClassSession
import com.nitc.slotone.model.ScheduleOverride
import com.nitc.slotone.model.SessionState
import com.nitc.slotone.model.SlotConflict
import com.nitc.slotone.model.StandardTimetableCell
import com.nitc.slotone.model.Subject
import com.nitc.slotone.model.SubjectAttendanceStats
import com.nitc.slotone.model.SubjectColorId
import com.nitc.slotone.model.WeekScheduleBundle
import com.nitc.slotone.model.WeekdayKey
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Pure, deterministic Timetable & Attendance Engine for NITC Slot System 1 + Academic Calendar.
 * Preserves every edge case from SlotOne and adds full NITC Winter 2026–27 Academic Calendar support
 * (holidays, Mid/End-Sem exam blocks, Ragam fest, Buffer Day, and Friday-timetable swap days).
 */
object TimetableEngine {

    private val DATE_ISO_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")
    private val SHORT_DATE_FMT = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
    private val FULL_DATE_FMT = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.ENGLISH)

    fun todayIso(): String = LocalDate.now().toString()

    fun addDaysIso(dateStr: String, deltaDays: Long): String =
        LocalDate.parse(dateStr).plusDays(deltaDays).toString()

    fun getMondayOfWeek(dateStr: String): String =
        LocalDate.parse(dateStr).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toString()

    fun getNextMondayIso(dateStr: String): String =
        addDaysIso(getMondayOfWeek(dateStr), 7)

    fun getDayKeyFromDate(dateStr: String): DayKey =
        NitcAcademicCalendar.dayKeyFromLocalDate(LocalDate.parse(dateStr))

    fun formatShortDate(dateStr: String): String =
        runCatching { LocalDate.parse(dateStr).format(SHORT_DATE_FMT) }.getOrDefault(dateStr)

    fun formatFullDate(dateStr: String): String =
        runCatching { LocalDate.parse(dateStr).format(FULL_DATE_FMT) }.getOrDefault(dateStr)

    fun formatDayAndTime(dateStr: String, periodId: PeriodId?): String {
        val dayLabel = getDayKeyFromDate(dateStr).shortLabel
        val shortDate = formatShortDate(dateStr)
        return if (periodId != null) {
            "$dayLabel, $shortDate · ${periodId.startTime}"
        } else {
            "$dayLabel, $shortDate"
        }
    }

    fun buildAttendanceRecordId(date: String, periodId: PeriodId, subjectId: String): String {
        val safeSub = subjectId.replace(Regex("[^a-zA-Z0-9_-]"), "")
        return "${date}_${periodId.name}_$safeSub"
    }

    /**
     * Check if a specific slot on a subject is active on [dateStr], honoring per-slot
     * `slotEffectiveFrom` start dates.
     */
    fun isSlotActiveOnDate(subject: Subject, slotCode: String, dateStr: String): Boolean {
        val effectiveFrom = subject.slotEffectiveFrom[slotCode]
        if (effectiveFrom.isNullOrBlank() || !DATE_ISO_REGEX.matches(effectiveFrom)) {
            return true
        }
        return dateStr >= effectiveFrom
    }

    /**
     * Detect NITC Slot System 1 collisions BOTH:
     * 1) Against other enrolled subjects (exact slot match OR overlapping time blocks like P1 vs PA1), AND
     * 2) Within the SAME subject's selected slots (e.g., selecting both P1 and PA1 on the same course).
     */
    fun detectSlotConflicts(
        candidateSlots: List<String>,
        existingSubjects: List<Subject>,
        editingSubjectId: String? = null,
    ): List<SlotConflict> {
        val conflicts = mutableListOf<SlotConflict>()
        val otherSubjects = existingSubjects.filter { it.id != editingSubjectId }

        val occupied = mutableMapOf<String, Pair<Subject, String>>()
        for (subject in otherSubjects) {
            for (slotCode in subject.slots) {
                val def = NitcSlots.SLOT_MAP[slotCode] ?: continue
                for (cell in def.cells) {
                    for (pId in NitcSlots.getCoveredPeriods(cell.periodId, cell.spanPeriods)) {
                        occupied["${cell.day.name}_${pId.name}"] = subject to slotCode
                    }
                }
            }
        }

        val seen = mutableSetOf<String>()
        val selfOccupied = mutableMapOf<String, String>()
        val placeholderSelfSubject = existingSubjects.find { it.id == editingSubjectId } ?: Subject(
            id = editingSubjectId ?: "__draft__",
            name = "This subject",
            slots = candidateSlots,
            color = SubjectColorId.COBALT,
            targetAttendance = 80,
        )

        for (slotCode in candidateSlots) {
            val def = NitcSlots.SLOT_MAP[slotCode] ?: continue
            for (cell in def.cells) {
                for (pId in NitcSlots.getCoveredPeriods(cell.periodId, cell.spanPeriods)) {
                    val key = "${cell.day.name}_${pId.name}"

                    occupied[key]?.let { (hitSubject, hitSlot) ->
                        val dedupeKey = "ext_${slotCode}_${key}_${hitSubject.id}"
                        if (seen.add(dedupeKey)) {
                            conflicts += SlotConflict(
                                slotCode = slotCode,
                                day = cell.day,
                                periodId = pId,
                                conflictingSubject = hitSubject,
                                conflictingSlotCode = hitSlot,
                                isSelfConflict = false,
                            )
                        }
                    }

                    val selfHitSlot = selfOccupied[key]
                    if (selfHitSlot != null && selfHitSlot != slotCode) {
                        val pairKey = listOf(selfHitSlot, slotCode).sorted().joinToString("_")
                        val dedupeKey = "self_${pairKey}_$key"
                        if (seen.add(dedupeKey)) {
                            conflicts += SlotConflict(
                                slotCode = slotCode,
                                day = cell.day,
                                periodId = pId,
                                conflictingSubject = placeholderSelfSubject,
                                conflictingSlotCode = selfHitSlot,
                                isSelfConflict = true,
                            )
                        }
                    } else {
                        selfOccupied[key] = slotCode
                    }
                }
            }
        }

        return conflicts
    }

    /**
     * When a student adds new NITC slot(s) to an existing subject (e.g., registering A1+ from next week),
     * detect if any Extra Class overrides for this same subject already exist on the exact (day, period)
     * covered by the new slot(s). Recommends Monday of the week after the latest matching Extra Class.
     */
    fun findMatchingExtraOverridesForSlots(
        subjectId: String,
        newlyAddedSlots: List<String>,
        overrides: List<ScheduleOverride>,
        referenceDateIso: String,
        calendarOverrides: List<AcademicCalendarOverride> = emptyList(),
        respectAcademicCalendar: Boolean = true,
    ): List<MatchingExtraTransition> {
        if (subjectId.isBlank() || newlyAddedSlots.isEmpty()) return emptyList()

        val subjectExtras = overrides.filter {
            it.type == OverrideType.EXTRA &&
                it.subjectId == subjectId &&
                it.newDate.isNotBlank() &&
                it.newPeriodId != null
        }
        if (subjectExtras.isEmpty()) return emptyList()

        val results = mutableListOf<MatchingExtraTransition>()
        val nextMondayFromToday = getNextMondayIso(referenceDateIso)

        for (slotCode in newlyAddedSlots) {
            val def = NitcSlots.SLOT_MAP[slotCode] ?: continue
            val slotCellKeys = mutableSetOf<String>()
            for (cell in def.cells) {
                for (pId in NitcSlots.getCoveredPeriods(cell.periodId, cell.spanPeriods)) {
                    slotCellKeys += "${cell.day.name}_${pId.name}"
                }
            }

            val matching = subjectExtras
                .filter { ov ->
                    val dayInfo = NitcAcademicCalendar.resolveDay(
                        ov.newDate,
                        calendarOverrides,
                        respectAcademicCalendar,
                    )
                    val effDay = dayInfo.followsWeekday ?: getDayKeyFromDate(ov.newDate).toWeekdayOrNull()
                    effDay != null && slotCellKeys.contains("${effDay.name}_${ov.newPeriodId!!.name}")
                }
                .sortedByDescending { it.newDate }

            if (matching.isNotEmpty()) {
                val latestExtra = matching.first()
                val weekAfterExtraMonday = getNextMondayIso(latestExtra.newDate)
                val recommended = if (weekAfterExtraMonday > nextMondayFromToday) {
                    weekAfterExtraMonday
                } else {
                    nextMondayFromToday
                }
                results += MatchingExtraTransition(
                    slotCode = slotCode,
                    extraOverride = latestExtra,
                    recommendedEffectiveFrom = recommended,
                )
            }
        }

        return results
    }

    /**
     * Build the Standard Timetable cells from subjects and their NITC Slot System 1 slots.
     */
    fun buildStandardTimetable(subjects: List<Subject>): List<StandardTimetableCell> {
        val cells = mutableListOf<StandardTimetableCell>()
        for (subject in subjects) {
            for (slotCode in subject.slots) {
                val def = NitcSlots.SLOT_MAP[slotCode] ?: continue
                val eff = subject.slotEffectiveFrom[slotCode]?.takeIf { DATE_ISO_REGEX.matches(it) }
                for (cell in def.cells) {
                    cells += StandardTimetableCell(
                        day = cell.day,
                        periodId = cell.periodId,
                        spanPeriods = cell.spanPeriods,
                        slotCode = slotCode,
                        subject = subject,
                        effectiveFrom = eff,
                    )
                }
            }
        }
        return cells.sortedWith(
            compareBy<StandardTimetableCell> { it.day.ordinal }.thenBy { it.periodId.index }
        )
    }

    /**
     * Check whether a cancel override still matches an active standard timetable session on that date,
     * honoring Academic Calendar holidays/exams AND timetable day-order swaps (e.g., #Friday's Timetable).
     */
    fun isCancelOverrideApplicable(
        ov: ScheduleOverride,
        subjects: List<Subject>,
        calendarOverrides: List<AcademicCalendarOverride> = emptyList(),
        respectAcademicCalendar: Boolean = true,
    ): Boolean {
        if (ov.type != OverrideType.CANCEL || ov.originalDate.isBlank() || ov.originalPeriodId == null) {
            return false
        }
        val subject = subjects.find { it.id == ov.subjectId } ?: return false
        val academicDay = NitcAcademicCalendar.resolveDay(
            ov.originalDate,
            calendarOverrides,
            respectAcademicCalendar,
        )
        val effectiveWeekday = if (academicDay.hasRegularClasses) academicDay.followsWeekday else null
        if (effectiveWeekday == null) return false

        for (slotCode in subject.slots) {
            if (!isSlotActiveOnDate(subject, slotCode, ov.originalDate)) continue
            val def = NitcSlots.SLOT_MAP[slotCode] ?: continue
            for (cell in def.cells) {
                if (cell.day == effectiveWeekday && cell.periodId == ov.originalPeriodId) {
                    return true
                }
            }
        }
        return false
    }

    fun hasStandardSessionAt(
        subject: Subject,
        dateStr: String,
        periodId: PeriodId,
        calendarOverrides: List<AcademicCalendarOverride> = emptyList(),
        respectAcademicCalendar: Boolean = true,
    ): Boolean {
        val academicDay = NitcAcademicCalendar.resolveDay(
            dateStr,
            calendarOverrides,
            respectAcademicCalendar,
        )
        val effectiveWeekday = if (academicDay.hasRegularClasses) academicDay.followsWeekday else null
        if (effectiveWeekday == null) return false

        for (slotCode in subject.slots) {
            if (!isSlotActiveOnDate(subject, slotCode, dateStr)) continue
            val def = NitcSlots.SLOT_MAP[slotCode] ?: continue
            for (cell in def.cells) {
                if (cell.day == effectiveWeekday && cell.periodId == periodId) {
                    return true
                }
            }
        }
        return false
    }

    /**
     * Build the LIVE Main Timetable for a specific calendar date (YYYY-MM-DD), merging:
     * - NITC Academic Calendar (holidays/exams/Ragam/Buffer suspend regular classes; swap days use Friday's TT!)
     * - Active Standard Timetable slots (respecting per-slot `slotEffectiveFrom`)
     * - Schedule Overrides (`CANCEL`, `EXTRA` — extra classes work even on holidays/weekends!)
     * - Attendance Records & deduplication against same-subject extra overrides
     */
    fun resolveSessionsForDate(
        dateStr: String,
        subjects: List<Subject>,
        overrides: List<ScheduleOverride>,
        attendanceRecords: List<AttendanceRecord>,
        calendarOverrides: List<AcademicCalendarOverride> = emptyList(),
        respectAcademicCalendar: Boolean = true,
    ): List<ResolvedClassSession> {
        val academicDay = NitcAcademicCalendar.resolveDay(
            dateStr,
            calendarOverrides,
            respectAcademicCalendar,
        )
        val dayKey = academicDay.dayKey
        val subjectMap = subjects.associateBy { it.id }
        val attendanceMap = attendanceRecords.associateBy { it.id }

        val sessions = mutableListOf<ResolvedClassSession>()

        // Pre-index extra overrides targeting dateStr for deduplication against standard slots
        val extraOverridesToday = overrides.filter {
            it.type == OverrideType.EXTRA && it.newDate == dateStr && it.newPeriodId != null
        }
        val extraBySubPeriod = mutableMapOf<String, ScheduleOverride>()
        for (ov in extraOverridesToday) {
            extraBySubPeriod["${ov.subjectId}_${ov.newPeriodId!!.name}"] = ov
        }

        // 1. Add regular classes ONLY when Academic Calendar says it is an Instructional Day,
        //    using `academicDay.followsWeekday` (handles #Friday's Timetable on Mar 29 & Apr 20!)
        val effectiveWeekday = if (academicDay.hasRegularClasses) academicDay.followsWeekday else null
        if (effectiveWeekday != null) {
            val swappedFrom = if (academicDay.isTimetableSwap) effectiveWeekday else null
            val standardCells = buildStandardTimetable(subjects).filter {
                it.day == effectiveWeekday && isSlotActiveOnDate(it.subject, it.slotCode, dateStr)
            }
            for (cell in standardCells) {
                val instanceId = buildAttendanceRecordId(dateStr, cell.periodId, cell.subject.id)
                val matchingCancel = overrides.find { ov ->
                    ov.type == OverrideType.CANCEL &&
                        ov.subjectId == cell.subject.id &&
                        ov.originalDate == dateStr &&
                        ov.originalPeriodId == cell.periodId
                }

                // Deduplicate against same-subject Extra Class if not canceled
                val duplicateExtra = extraBySubPeriod["${cell.subject.id}_${cell.periodId.name}"]
                if (duplicateExtra != null && matchingCancel == null) {
                    continue
                }

                sessions += ResolvedClassSession(
                    instanceId = instanceId,
                    subject = cell.subject,
                    date = dateStr,
                    day = dayKey,
                    periodId = cell.periodId,
                    spanPeriods = cell.spanPeriods,
                    slotCode = cell.slotCode,
                    state = if (matchingCancel != null) SessionState.CANCELED else SessionState.SCHEDULED,
                    override = matchingCancel,
                    attendance = attendanceMap[instanceId],
                    swappedFromDay = swappedFrom,
                )
            }
        }

        // 2. Add Extra Class sessions targeting dateStr (even on holidays, weekends, or buffer days!)
        val seenExtraKeys = mutableSetOf<String>()
        for (ov in extraOverridesToday) {
            val subject = subjectMap[ov.subjectId] ?: continue
            val targetPeriodId = ov.newPeriodId ?: continue
            val extraKey = "${subject.id}_${targetPeriodId.name}"
            if (!seenExtraKeys.add(extraKey)) continue

            val instanceId = buildAttendanceRecordId(dateStr, targetPeriodId, subject.id)
            sessions += ResolvedClassSession(
                instanceId = instanceId,
                subject = subject,
                date = dateStr,
                day = dayKey,
                periodId = targetPeriodId,
                spanPeriods = 1,
                slotCode = "EXTRA",
                state = SessionState.EXTRA,
                override = ov,
                attendance = attendanceMap[instanceId],
            )
        }

        return sessions.sortedWith(
            compareBy<ResolvedClassSession> { it.periodId.index }
                .thenBy { if (it.state == SessionState.CANCELED) 1 else 0 }
        )
    }

    /**
     * Resolve an entire week (Mon–Fri, plus Sat and/or Sun whenever an extra class targets that day).
     */
    fun resolveWeekSessions(
        mondayIso: String,
        subjects: List<Subject>,
        overrides: List<ScheduleOverride>,
        attendanceRecords: List<AttendanceRecord>,
        calendarOverrides: List<AcademicCalendarOverride> = emptyList(),
        respectAcademicCalendar: Boolean = true,
    ): WeekScheduleBundle {
        val satDate = addDaysIso(mondayIso, 5)
        val sunDate = addDaysIso(mondayIso, 6)
        val hasSatOverride = overrides.any { it.type == OverrideType.EXTRA && it.newDate == satDate }
        val hasSunOverride = overrides.any { it.type == OverrideType.EXTRA && it.newDate == sunDate }

        val datePairs = mutableListOf<Pair<DayKey, String>>().apply {
            add(DayKey.MON to mondayIso)
            add(DayKey.TUE to addDaysIso(mondayIso, 1))
            add(DayKey.WED to addDaysIso(mondayIso, 2))
            add(DayKey.THU to addDaysIso(mondayIso, 3))
            add(DayKey.FRI to addDaysIso(mondayIso, 4))
            if (hasSatOverride) add(DayKey.SAT to satDate)
            if (hasSunOverride) add(DayKey.SUN to sunDate)
        }

        val days = datePairs.map { (day, date) ->
            val academicDay = NitcAcademicCalendar.resolveDay(
                date,
                calendarOverrides,
                respectAcademicCalendar,
            )
            DayScheduleBundle(
                day = day,
                date = date,
                academicDay = academicDay,
                sessions = resolveSessionsForDate(
                    dateStr = date,
                    subjects = subjects,
                    overrides = overrides,
                    attendanceRecords = attendanceRecords,
                    calendarOverrides = calendarOverrides,
                    respectAcademicCalendar = respectAcademicCalendar,
                ),
            )
        }

        return WeekScheduleBundle(
            mondayIso = mondayIso,
            includeSaturday = hasSatOverride,
            includeSunday = hasSunOverride,
            days = days,
        )
    }

    /**
     * Inspect whether adding an Extra Class at (subjectId, dateStr, periodId) duplicates an
     * existing active class for the same subject or overlaps another active class (including 3-hr labs).
     * Explicitly allows scheduling into a period freed by a canceled class!
     */
    fun checkExtraClassOverlap(
        subjectId: String,
        dateStr: String,
        periodId: PeriodId,
        subjects: List<Subject>,
        overrides: List<ScheduleOverride>,
        calendarOverrides: List<AcademicCalendarOverride> = emptyList(),
        respectAcademicCalendar: Boolean = true,
    ): ExtraClassOverlapCheck {
        val academicDay = NitcAcademicCalendar.resolveDay(
            dateStr,
            calendarOverrides,
            respectAcademicCalendar,
        )
        val effectiveWeekday = academicDay.followsWeekday ?: academicDay.dayKey.toWeekdayOrNull()
        val canonicalSlotLabel = effectiveWeekday?.let {
            NitcSlots.STANDARD_MATRIX_SLOT_LABELS[it]?.get(periodId)
        }.orEmpty()

        val daySessions = resolveSessionsForDate(
            dateStr = dateStr,
            subjects = subjects,
            overrides = overrides,
            attendanceRecords = emptyList(),
            calendarOverrides = calendarOverrides,
            respectAcademicCalendar = respectAcademicCalendar,
        )
        val activeSessions = daySessions.filter { it.state != SessionState.CANCELED }

        var isDuplicateSameSubject = false
        var duplicateReason: String? = null
        val conflicting = mutableListOf<ResolvedClassSession>()

        for (s in activeSessions) {
            val covered = NitcSlots.getCoveredPeriods(s.periodId, s.spanPeriods)
            if (!covered.contains(periodId)) continue

            if (s.subject.id == subjectId) {
                isDuplicateSameSubject = true
                duplicateReason = if (s.state == SessionState.EXTRA) {
                    "${s.subject.name} already has an Extra Class at this date and time."
                } else {
                    "${s.subject.name} already has a regular class (Slot ${s.slotCode}) at this date and time."
                }
            } else {
                conflicting += s
            }
        }

        return ExtraClassOverlapCheck(
            isDuplicateSameSubject = isDuplicateSameSubject,
            duplicateReason = duplicateReason,
            conflictingSessions = conflicting,
            canonicalSlotLabel = canonicalSlotLabel,
        )
    }

    /**
     * Mathematically exact attendance stats for a subject:
     * - Excludes `NOT_TAKEN` and `CANCELED` from `conducted`
     * - Ignores orphaned cancel overrides whose standard slot no longer applies on that date
     * - Exact safe bunk margin (`canMiss`) and recovery streak (`mustAttend`)
     */
    fun computeSubjectAttendance(
        subject: Subject,
        attendanceRecords: List<AttendanceRecord>,
        overrides: List<ScheduleOverride>,
        globalTarget: Int = 80,
        calendarOverrides: List<AcademicCalendarOverride> = emptyList(),
        respectAcademicCalendar: Boolean = true,
    ): SubjectAttendanceStats {
        val target = if (subject.targetAttendance in 1..100) subject.targetAttendance else globalTarget
        val targetRatio = target / 100.0
        val subRecords = attendanceRecords.filter { it.subjectId == subject.id }

        var present = 0
        var absent = 0
        var notTaken = 0
        var canceledFromRecords = 0
        val canceledKeys = mutableSetOf<String>()

        for (r in subRecords) {
            when (r.status) {
                AttendanceStatus.PRESENT -> present++
                AttendanceStatus.ABSENT -> absent++
                AttendanceStatus.NOT_TAKEN -> notTaken++
                AttendanceStatus.CANCELED -> {
                    canceledFromRecords++
                    canceledKeys += "${r.date}_${r.periodId.name}"
                }
            }
        }

        var canceledFromOverrides = 0
        for (ov in overrides) {
            if (ov.type == OverrideType.CANCEL &&
                ov.subjectId == subject.id &&
                isCancelOverrideApplicable(ov, listOf(subject), calendarOverrides, respectAcademicCalendar)
            ) {
                val key = "${ov.originalDate}_${ov.originalPeriodId!!.name}"
                if (canceledKeys.add(key)) {
                    canceledFromOverrides++
                }
            }
        }

        val canceled = canceledFromRecords + canceledFromOverrides
        val conducted = present + absent

        if (conducted == 0) {
            return SubjectAttendanceStats(
                subjectId = subject.id,
                present = present,
                absent = absent,
                notTaken = notTaken,
                canceled = canceled,
                conducted = 0,
                percentage = null,
                target = target,
                health = AttendanceHealth.NO_DATA,
                canMiss = 0,
                mustAttend = 0,
            )
        }

        val rawPct = (present.toDouble() / conducted.toDouble()) * 100.0
        val percentage = (rawPct * 10.0).roundToInt() / 10.0
        val canMiss: Int
        val mustAttend: Int
        val health: AttendanceHealth

        if (present.toDouble() / conducted.toDouble() >= targetRatio) {
            canMiss = maxOf(0, floor(present / targetRatio - conducted + 1e-9).toInt())
            mustAttend = 0
            health = if (percentage < target + 5.0) AttendanceHealth.BORDERLINE else AttendanceHealth.SAFE
        } else {
            canMiss = 0
            mustAttend = if (targetRatio >= 1.0) {
                999
            } else {
                maxOf(1, ceil((targetRatio * conducted - present) / (1.0 - targetRatio) - 1e-9).toInt())
            }
            health = AttendanceHealth.SHORTAGE
        }

        return SubjectAttendanceStats(
            subjectId = subject.id,
            present = present,
            absent = absent,
            notTaken = notTaken,
            canceled = canceled,
            conducted = conducted,
            percentage = percentage,
            target = target,
            health = health,
            canMiss = canMiss,
            mustAttend = mustAttend,
        )
    }

    fun computeOverallAttendance(
        subjects: List<Subject>,
        attendanceRecords: List<AttendanceRecord>,
        overrides: List<ScheduleOverride>,
        globalTarget: Int = 80,
        calendarOverrides: List<AcademicCalendarOverride> = emptyList(),
        respectAcademicCalendar: Boolean = true,
    ): OverallAttendanceStats {
        val perSubject = subjects.map {
            computeSubjectAttendance(
                subject = it,
                attendanceRecords = attendanceRecords,
                overrides = overrides,
                globalTarget = globalTarget,
                calendarOverrides = calendarOverrides,
                respectAcademicCalendar = respectAcademicCalendar,
            )
        }

        val present = perSubject.sumOf { it.present }
        val absent = perSubject.sumOf { it.absent }
        val notTaken = perSubject.sumOf { it.notTaken }
        val canceled = perSubject.sumOf { it.canceled }
        val conducted = present + absent
        val percentage = if (conducted > 0) {
            (((present.toDouble() / conducted.toDouble()) * 100.0) * 10.0).roundToInt() / 10.0
        } else {
            null
        }
        val shortageCount = perSubject.count { it.health == AttendanceHealth.SHORTAGE }

        return OverallAttendanceStats(
            present = present,
            absent = absent,
            notTaken = notTaken,
            canceled = canceled,
            conducted = conducted,
            percentage = percentage,
            shortageCount = shortageCount,
            perSubject = perSubject,
        )
    }
}
