package com.nitc.slotone.engine

import com.nitc.slotone.data.NitcAcademicCalendar
import com.nitc.slotone.data.NitcSlots
import com.nitc.slotone.model.AcademicCalendarOverride
import com.nitc.slotone.model.AttendanceHealth
import com.nitc.slotone.model.AttendanceRecord
import com.nitc.slotone.model.AttendanceStatus
import com.nitc.slotone.model.AttendanceWhatIfResult
import com.nitc.slotone.model.CalendarGridCell
import com.nitc.slotone.model.DayKey
import com.nitc.slotone.model.DayScheduleBundle
import com.nitc.slotone.model.DaySummaryStats
import com.nitc.slotone.model.ExamScheduleEntry
import com.nitc.slotone.model.ExtraClassOverlapCheck
import com.nitc.slotone.model.FriendProfile
import com.nitc.slotone.model.GroupFreeDayResult
import com.nitc.slotone.model.MatchingExtraTransition
import com.nitc.slotone.model.OverallAttendanceStats
import com.nitc.slotone.model.OverrideType
import com.nitc.slotone.model.PeriodId
import com.nitc.slotone.model.ResolvedClassSession
import com.nitc.slotone.model.ResolvedExamItem
import com.nitc.slotone.model.ScheduleOverride
import com.nitc.slotone.model.SemesterAttendanceProjection
import com.nitc.slotone.model.SessionState
import com.nitc.slotone.model.SlotCategory
import com.nitc.slotone.model.SlotConflict
import com.nitc.slotone.model.StandardTimetableCell
import com.nitc.slotone.model.StudentTask
import com.nitc.slotone.model.Subject
import com.nitc.slotone.model.SubjectAttendanceStats
import com.nitc.slotone.model.SubjectColorId
import com.nitc.slotone.model.TaskPriority
import com.nitc.slotone.model.TripBunkPlanResult
import com.nitc.slotone.model.TripBunkSubjectImpact
import com.nitc.slotone.model.WeekScheduleBundle
import com.nitc.slotone.model.WeekdayKey
import com.nitc.slotone.model.WeeklyLoadInsights
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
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

    /**
     * Builds a fixed 42-cell (6 rows x 7 columns, Mon..Sun) month grid including leading
     * previous-month days and trailing next-month days. Pre-indexes tasks, standard cells,
     * and schedule overrides once so cell rendering is O(1) with zero per-cell scans.
     */
    fun buildMonthGridCells(
        yearMonth: YearMonth,
        tasks: List<StudentTask>,
        subjects: List<Subject>,
        overrides: List<ScheduleOverride>,
        calendarOverrides: List<AcademicCalendarOverride> = emptyList(),
        respectAcademicCalendar: Boolean = true,
        today: LocalDate = LocalDate.now(),
    ): List<CalendarGridCell> {
        val firstOfMonth = yearMonth.atDay(1)
        val leadingDays = (firstOfMonth.dayOfWeek.value - DayOfWeek.MONDAY.value).toLong()
        val gridStart = firstOfMonth.minusDays(leadingDays)

        val tasksByDate = TaskTimes.tasksByDateMap(tasks)
        val subjectIds = subjects.map { it.id }.toSet()
        val standardByDay = buildStandardTimetable(subjects).groupBy { it.day }

        val cancelsByDate = overrides
            .filter { it.type == OverrideType.CANCEL && it.originalDate.isNotBlank() && it.originalPeriodId != null }
            .groupBy { it.originalDate }
        val extrasByDate = overrides
            .filter {
                it.type == OverrideType.EXTRA &&
                    it.newDate.isNotBlank() &&
                    it.newPeriodId != null &&
                    it.subjectId in subjectIds
            }
            .groupBy { it.newDate }

        return List(42) { offset ->
            val date = gridStart.plusDays(offset.toLong())
            val dateIso = date.toString()
            val inCurrentMonth = date.year == yearMonth.year && date.month == yearMonth.month
            val academicDay = NitcAcademicCalendar.resolveDay(
                dateStr = dateIso,
                customOverrides = calendarOverrides,
                respectAcademicCalendar = respectAcademicCalendar,
            )

            val openTasks = tasksByDate[dateIso].orEmpty().filter { !it.completed }
            val hasHigh = openTasks.any { it.priority == TaskPriority.HIGH }
            val hasOverdue = openTasks.isNotEmpty() && date.isBefore(today)

            val dayExtras = extrasByDate[dateIso].orEmpty()
                .map { "${it.subjectId}_${it.newPeriodId!!.name}" }
                .toSet()
            val dayCancels = cancelsByDate[dateIso].orEmpty()
                .map { "${it.subjectId}_${it.originalPeriodId!!.name}" }
                .toSet()

            val effectiveWeekday = if (academicDay.hasRegularClasses) academicDay.followsWeekday else null
            val regularActiveCount = if (effectiveWeekday != null) {
                standardByDay[effectiveWeekday].orEmpty().count { cell ->
                    val key = "${cell.subject.id}_${cell.periodId.name}"
                    isSlotActiveOnDate(cell.subject, cell.slotCode, dateIso) &&
                        key !in dayCancels &&
                        key !in dayExtras
                }
            } else {
                0
            }

            CalendarGridCell(
                dateIso = dateIso,
                dayOfMonth = date.dayOfMonth,
                inCurrentMonth = inCurrentMonth,
                academicDay = academicDay,
                openTaskCount = openTasks.size,
                hasHighPriorityTask = hasHigh,
                hasOverdueTask = hasOverdue,
                classCount = regularActiveCount + dayExtras.size,
            )
        }
    }

    /**
     * Simulates attending [attendNext] and missing [missNext] future classes on top of [current],
     * returning projected attendance percentage, health, bunk/recovery margins, and delta.
     */
    fun simulateAttendanceWhatIf(
        current: SubjectAttendanceStats,
        attendNext: Int,
        missNext: Int,
    ): AttendanceWhatIfResult {
        val addAttend = attendNext.coerceAtLeast(0)
        val addMiss = missNext.coerceAtLeast(0)
        val simPresent = current.present + addAttend
        val simAbsent = current.absent + addMiss
        val simConducted = simPresent + simAbsent
        val target = current.target.coerceIn(1, 100)
        val targetRatio = target / 100.0

        if (simConducted == 0) {
            return AttendanceWhatIfResult(
                simulatedPresent = 0,
                simulatedAbsent = 0,
                simulatedConducted = 0,
                simulatedPercentage = null,
                health = AttendanceHealth.NO_DATA,
                canMiss = 0,
                mustAttend = 0,
                deltaPercentage = 0.0,
            )
        }

        val rawPct = (simPresent.toDouble() / simConducted.toDouble()) * 100.0
        val simPercentage = (rawPct * 10.0).roundToInt() / 10.0
        val canMiss: Int
        val mustAttend: Int
        val health: AttendanceHealth

        if (simPresent.toDouble() / simConducted.toDouble() >= targetRatio) {
            canMiss = maxOf(0, floor(simPresent / targetRatio - simConducted + 1e-9).toInt())
            mustAttend = 0
            health = if (simPercentage < target + 5.0) AttendanceHealth.BORDERLINE else AttendanceHealth.SAFE
        } else {
            canMiss = 0
            mustAttend = if (targetRatio >= 1.0) {
                999
            } else {
                maxOf(1, ceil((targetRatio * simConducted - simPresent) / (1.0 - targetRatio) - 1e-9).toInt())
            }
            health = AttendanceHealth.SHORTAGE
        }

        val basePercentage = current.percentage ?: 0.0
        val deltaPercentage = ((simPercentage - basePercentage) * 10.0).roundToInt() / 10.0

        return AttendanceWhatIfResult(
            simulatedPresent = simPresent,
            simulatedAbsent = simAbsent,
            simulatedConducted = simConducted,
            simulatedPercentage = simPercentage,
            health = health,
            canMiss = canMiss,
            mustAttend = mustAttend,
            deltaPercentage = deltaPercentage,
        )
    }

    private fun sessionDurationMinutes(session: ResolvedClassSession): Int =
        NitcSlots.getCoveredPeriods(session.periodId, session.spanPeriods)
            .sumOf { it.endMinutes - it.startMinutes }

    fun computeDaySummary(
        dateStr: String,
        sessions: List<ResolvedClassSession>,
        tasks: List<StudentTask>,
    ): DaySummaryStats {
        val active = sessions.filter { it.state != SessionState.CANCELED }
        val canceledCount = sessions.size - active.size
        val extraCount = sessions.count { it.state == SessionState.EXTRA }
        val markedCount = active.count {
            it.attendance != null && it.attendance.status != AttendanceStatus.CANCELED
        }
        val openDueToday = tasks.filter { !it.completed && it.dueDate == dateStr }
        return DaySummaryStats(
            date = dateStr,
            totalClasses = sessions.size,
            activeClasses = active.size,
            canceledClasses = canceledCount,
            extraClasses = extraCount,
            markedCount = markedCount,
            openTasksDue = openDueToday.size,
            highPriorityTasksDue = openDueToday.count { it.priority == TaskPriority.HIGH },
            totalClassMinutes = active.sumOf { sessionDurationMinutes(it) },
        )
    }

    fun computeWeeklyLoad(
        mondayIso: String,
        weekSessions: Map<String, List<ResolvedClassSession>>,
        tasks: List<StudentTask>,
    ): WeeklyLoadInsights {
        val weekDates = (0L..6L).map { addDaysIso(mondayIso, it) }.toSet()
        val allSessions = weekSessions.values.flatten()
        val activeSessions = allSessions.filter { it.state != SessionState.CANCELED }

        val labCount = activeSessions.count { session ->
            session.spanPeriods > 1 || NitcSlots.SLOT_MAP[session.slotCode]?.category == SlotCategory.LAB
        }

        var busiestLabel: String? = null
        var busiestCount = 0
        for ((dateIso, dayList) in weekSessions.entries.sortedBy { it.key }) {
            val activeCount = dayList.count { it.state != SessionState.CANCELED }
            if (activeCount > busiestCount) {
                busiestCount = activeCount
                busiestLabel = runCatching { getDayKeyFromDate(dateIso).shortLabel }.getOrNull()
            }
        }

        val tasksDue = tasks.count { !it.completed && it.dueDate != null && it.dueDate in weekDates }

        return WeeklyLoadInsights(
            mondayIso = mondayIso,
            totalActiveSessions = activeSessions.size,
            totalClassMinutes = activeSessions.sumOf { sessionDurationMinutes(it) },
            labSessionCount = labCount,
            busiestDayLabel = busiestLabel,
            busiestDayCount = busiestCount,
            tasksDueThisWeek = tasksDue,
            canceledCount = allSessions.count { it.state == SessionState.CANCELED },
            extraCount = allSessions.count { it.state == SessionState.EXTRA },
        )
    }

    /**
     * Counts remaining active sessions per subject from tomorrow (or start of semester if before Day 1)
     * through the official last instructional day (April 20, 2027), honoring Friday swaps,
     * holidays, custom calendar overrides, effective start dates, and scheduled extra/canceled classes.
     */
    fun computeSemesterProjections(
        subjects: List<Subject>,
        attendanceRecords: List<AttendanceRecord>,
        overrides: List<ScheduleOverride>,
        globalTarget: Int = 80,
        calendarOverrides: List<AcademicCalendarOverride> = emptyList(),
        respectAcademicCalendar: Boolean = true,
        fromDateIso: String = todayIso(),
    ): Map<String, SemesterAttendanceProjection> {
        if (subjects.isEmpty()) return emptyMap()

        val remainingBySubject = mutableMapOf<String, Int>()
        subjects.forEach { remainingBySubject[it.id] = 0 }

        val endDate = LocalDate.parse(NitcAcademicCalendar.LAST_INSTRUCTIONAL_DATE)
        val firstInstr = LocalDate.parse(NitcAcademicCalendar.FIRST_INSTRUCTIONAL_DATE)
        val afterFrom = LocalDate.parse(fromDateIso).plusDays(1)
        var cursor = if (afterFrom.isBefore(firstInstr)) firstInstr else afterFrom

        while (!cursor.isAfter(endDate)) {
            val iso = cursor.toString()
            val sessions = resolveSessionsForDate(
                dateStr = iso,
                subjects = subjects,
                overrides = overrides,
                attendanceRecords = emptyList(),
                calendarOverrides = calendarOverrides,
                respectAcademicCalendar = respectAcademicCalendar,
            )
            for (s in sessions) {
                if (s.state != SessionState.CANCELED) {
                    remainingBySubject[s.subject.id] = (remainingBySubject[s.subject.id] ?: 0) + 1
                }
            }
            cursor = cursor.plusDays(1)
        }

        val overall = computeOverallAttendance(
            subjects = subjects,
            attendanceRecords = attendanceRecords,
            overrides = overrides,
            globalTarget = globalTarget,
            calendarOverrides = calendarOverrides,
            respectAcademicCalendar = respectAcademicCalendar,
        )
        val statsById = overall.perSubject.associateBy { it.subjectId }

        return subjects.associate { subject ->
            val stat = statsById[subject.id] ?: computeSubjectAttendance(
                subject, attendanceRecords, overrides, globalTarget, calendarOverrides, respectAcademicCalendar,
            )
            val remaining = remainingBySubject[subject.id] ?: 0
            val totalFinalConducted = stat.conducted + remaining
            val targetRatio = stat.target.coerceIn(1, 100) / 100.0

            val maxPct = if (totalFinalConducted > 0) {
                (((stat.present + remaining).toDouble() / totalFinalConducted.toDouble()) * 1000.0).roundToInt() / 10.0
            } else {
                null
            }

            // Max misses allowed across the remaining classes while ending >= target
            val minTotalPresentNeeded = ceil(targetRatio * totalFinalConducted - 1e-9).toInt()
            val extraPresentNeeded = (minTotalPresentNeeded - stat.present).coerceAtLeast(0)
            val isRecoverable = if (totalFinalConducted == 0) true else extraPresentNeeded <= remaining
            val safeBunks = if (totalFinalConducted == 0) 0 else (remaining - extraPresentNeeded).coerceAtLeast(0)

            subject.id to SemesterAttendanceProjection(
                subjectId = subject.id,
                remainingClasses = remaining,
                maxPossiblePercentage = maxPct,
                totalSafeBunksRemaining = safeBunks,
                isRecoverable = isRecoverable,
            )
        }
    }

    /**
     * Simulates missing every active class in [startDateIso]..[endDateIso] inclusive,
     * computing exact per-subject attendance impact and whether each course remains recoverable
     * by the end of the semester.
     */
    fun simulateDateRangeBunk(
        startDateIso: String,
        endDateIso: String,
        subjects: List<Subject>,
        attendanceRecords: List<AttendanceRecord>,
        overrides: List<ScheduleOverride>,
        globalTarget: Int = 80,
        calendarOverrides: List<AcademicCalendarOverride> = emptyList(),
        respectAcademicCalendar: Boolean = true,
        todayIso: String = todayIso(),
    ): TripBunkPlanResult {
        val rawStart = LocalDate.parse(startDateIso)
        val rawEnd = LocalDate.parse(endDateIso)
        val start = if (rawEnd.isBefore(rawStart)) rawEnd else rawStart
        val end = if (rawEnd.isBefore(rawStart)) rawStart else rawEnd

        val missedBySubject = mutableMapOf<String, Int>()
        var instructionalDays = 0
        var cursor = start
        var safetyLimit = 0
        while (!cursor.isAfter(end) && safetyLimit < 60) {
            safetyLimit++
            val iso = cursor.toString()
            val dayInfo = NitcAcademicCalendar.resolveDay(iso, calendarOverrides, respectAcademicCalendar)
            if (dayInfo.hasRegularClasses) instructionalDays++

            val sessions = resolveSessionsForDate(
                dateStr = iso,
                subjects = subjects,
                overrides = overrides,
                attendanceRecords = emptyList(),
                calendarOverrides = calendarOverrides,
                respectAcademicCalendar = respectAcademicCalendar,
            )
            for (s in sessions) {
                if (s.state != SessionState.CANCELED) {
                    missedBySubject[s.subject.id] = (missedBySubject[s.subject.id] ?: 0) + 1
                }
            }
            cursor = cursor.plusDays(1)
        }

        val overall = computeOverallAttendance(
            subjects = subjects,
            attendanceRecords = attendanceRecords,
            overrides = overrides,
            globalTarget = globalTarget,
            calendarOverrides = calendarOverrides,
            respectAcademicCalendar = respectAcademicCalendar,
        )
        val statsById = overall.perSubject.associateBy { it.subjectId }
        val afterTripProjections = computeSemesterProjections(
            subjects = subjects,
            attendanceRecords = attendanceRecords,
            overrides = overrides,
            globalTarget = globalTarget,
            calendarOverrides = calendarOverrides,
            respectAcademicCalendar = respectAcademicCalendar,
            fromDateIso = if (end.toString() > todayIso) end.toString() else todayIso,
        )

        val impacts = subjects.mapNotNull { subject ->
            val missed = missedBySubject[subject.id] ?: 0
            if (missed <= 0) return@mapNotNull null
            val current = statsById[subject.id] ?: return@mapNotNull null
            val sim = simulateAttendanceWhatIf(current, attendNext = 0, missNext = missed)
            val remainingAfterTrip = afterTripProjections[subject.id]?.remainingClasses ?: 0
            val finalTotal = sim.simulatedConducted + remainingAfterTrip
            val targetRatio = current.target.coerceIn(1, 100) / 100.0
            val minNeeded = ceil(targetRatio * finalTotal - 1e-9).toInt()
            val recoverable = (sim.simulatedPresent + remainingAfterTrip) >= minNeeded

            TripBunkSubjectImpact(
                subject = subject,
                current = current,
                missedInRange = missed,
                projectedPercentage = sim.simulatedPercentage,
                projectedHealth = sim.health,
                deltaPercentage = sim.deltaPercentage,
                canMissAfterTrip = sim.canMiss,
                mustAttendAfterTrip = sim.mustAttend,
                isRecoverableAfterTrip = recoverable,
            )
        }.sortedWith(
            compareBy<TripBunkSubjectImpact>(
                { if (it.projectedHealth == AttendanceHealth.SHORTAGE) 0 else if (it.projectedHealth == AttendanceHealth.BORDERLINE) 1 else 2 },
                { it.projectedPercentage ?: 100.0 },
            ),
        )

        val newlyInShortage = impacts.count {
            it.projectedHealth == AttendanceHealth.SHORTAGE && it.current.health != AttendanceHealth.SHORTAGE
        }

        return TripBunkPlanResult(
            startDate = start.toString(),
            endDate = end.toString(),
            instructionalDaysInRange = instructionalDays,
            totalClassesMissed = impacts.sumOf { it.missedInRange },
            impactedSubjects = impacts,
            newlyInShortageCount = newlyInShortage,
        )
    }

    /**
     * Finds past active classes (within [lookbackDays] up to today, after end time for today)
     * that have no attendance record yet. Returned most-recent first.
     */
    fun findUnmarkedPastSessions(
        subjects: List<Subject>,
        attendanceRecords: List<AttendanceRecord>,
        overrides: List<ScheduleOverride>,
        calendarOverrides: List<AcademicCalendarOverride> = emptyList(),
        respectAcademicCalendar: Boolean = true,
        todayIso: String = todayIso(),
        nowMinutes: Int = java.time.LocalTime.now().let { it.hour * 60 + it.minute },
        lookbackDays: Int = 21,
    ): List<ResolvedClassSession> {
        if (subjects.isEmpty()) return emptyList()
        val today = LocalDate.parse(todayIso)
        val semStart = LocalDate.parse(NitcAcademicCalendar.FIRST_INSTRUCTIONAL_DATE)
        val earliest = maxOf(semStart, today.minusDays(lookbackDays.toLong()))

        val unmarked = mutableListOf<ResolvedClassSession>()
        var cursor = today
        while (!cursor.isBefore(earliest)) {
            val iso = cursor.toString()
            val sessions = resolveSessionsForDate(
                dateStr = iso,
                subjects = subjects,
                overrides = overrides,
                attendanceRecords = attendanceRecords,
                calendarOverrides = calendarOverrides,
                respectAcademicCalendar = respectAcademicCalendar,
            )
            for (s in sessions.asReversed()) {
                if (s.state == SessionState.CANCELED) continue
                if (s.attendance != null) continue
                if (iso == todayIso) {
                    val endMin = NitcSlots.getCoveredPeriods(s.periodId, s.spanPeriods).last().endMinutes
                    if (endMin > nowMinutes) continue
                }
                unmarked += s
            }
            cursor = cursor.minusDays(1)
        }
        return unmarked
    }

    /**
     * Matches slot-based exam schedule entries against the student's enrolled subjects.
     */
    fun resolveExamsForSubjects(
        examSchedule: List<ExamScheduleEntry>,
        subjects: List<Subject>,
    ): List<ResolvedExamItem> {
        if (examSchedule.isEmpty()) return emptyList()
        return examSchedule
            .sortedWith(compareBy<ExamScheduleEntry>({ it.date }, { it.session.ordinal }, { it.slotCode }))
            .map { entry ->
                val normalized = entry.slotCode.trim().uppercase()
                val match = subjects.firstOrNull { sub ->
                    sub.slots.any { s ->
                        val up = s.trim().uppercase()
                        up == normalized || up.removeSuffix("+") == normalized.removeSuffix("+")
                    }
                }
                ResolvedExamItem(entry = entry, subject = match)
            }
    }

    /**
     * Returns friends who share the given NITC Slot 1 code.
     */
    fun friendsSharingSlot(slotCode: String, friends: List<FriendProfile>): List<FriendProfile> {
        val needle = slotCode.trim().uppercase()
        if (needle.isEmpty() || friends.isEmpty()) return emptyList()
        return friends.filter { friend ->
            val allSlots = friend.schedule?.courses?.flatMap { it.slots }
                ?: friend.courses.flatMap { it.slots }
            allSlots.any { it.trim().uppercase() == needle }
        }
    }

    /**
     * Computes common free periods across a group (you + selected friends) for the week starting [mondayIso].
     */
    fun computeGroupFreeTogether(
        mondayIso: String,
        mySubjects: List<Subject>,
        myOverrides: List<ScheduleOverride>,
        calendarOverrides: List<AcademicCalendarOverride>,
        respectAcademicCalendar: Boolean,
        selectedFriends: List<FriendProfile>,
    ): List<GroupFreeDayResult> {
        val myWeek = resolveWeekSessions(
            mondayIso = mondayIso,
            subjects = mySubjects,
            overrides = myOverrides,
            attendanceRecords = emptyList(),
            calendarOverrides = calendarOverrides,
            respectAcademicCalendar = respectAcademicCalendar,
        )
        val friendWeeks = selectedFriends.map { friend ->
            val fSubjects = com.nitc.slotone.data.FriendQrCodec.toSubjects(friend)
            val fOverrides = friend.schedule?.overrides().orEmpty()
            val fCal = friend.schedule?.calendar().orEmpty()
            val fRespect = friend.schedule?.respectCalendar ?: true
            resolveWeekSessions(
                mondayIso = mondayIso,
                subjects = fSubjects,
                overrides = fOverrides,
                attendanceRecords = emptyList(),
                calendarOverrides = fCal,
                respectAcademicCalendar = fRespect,
            ).days.associateBy { it.date }
        }

        return myWeek.days.map { myDay ->
            val busy = mutableSetOf<PeriodId>()
            myDay.sessions.filter { it.state != SessionState.CANCELED }.forEach { s ->
                busy.addAll(NitcSlots.getCoveredPeriods(s.periodId, s.spanPeriods))
            }
            friendWeeks.forEach { fMap ->
                fMap[myDay.date]?.sessions
                    ?.filter { it.state != SessionState.CANCELED }
                    ?.forEach { s ->
                        busy.addAll(NitcSlots.getCoveredPeriods(s.periodId, s.spanPeriods))
                    }
            }
            val freePeriods = if (!myDay.academicDay.hasRegularClasses) {
                emptyList()
            } else {
                NitcSlots.ALL_PERIODS.filter { it !in busy }
            }
            GroupFreeDayResult(
                date = myDay.date,
                day = myDay.day,
                academicDay = myDay.academicDay,
                freePeriods = freePeriods,
                hasCommonLunch = myDay.academicDay.hasRegularClasses,
            )
        }
    }
}
