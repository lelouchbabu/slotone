package com.nitc.slotone.data

import com.nitc.slotone.model.AcademicCalendarOverride
import com.nitc.slotone.model.AcademicDayInfo
import com.nitc.slotone.model.AcademicDayKind
import com.nitc.slotone.model.AcademicMilestone
import com.nitc.slotone.model.DayKey
import com.nitc.slotone.model.WeekdayKey
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

/**
 * Official National Institute of Technology Calicut (NITC)
 * Academic Calendar for Winter Semester 2026–27 (All UG, PG and PhD students).
 *
 * Verified date-by-date against the official NITC Winter 2026–27 Academic Calendar:
 * - 65 Instructional Days from Dec 29, 2026 (Day 1) to Apr 20, 2027 (Day 65)
 * - Timetable Swaps:
 *     #  2027-03-29 (Mon) -> Day 51 with Friday's Timetable
 *     ## 2027-04-20 (Tue) -> Day 65 with Friday's Timetable (Last Instructional Day)
 * - Holidays, Mid-Sem Exams, End-Sem Exams, Ragam '27, Buffer Day, Results & REX/SAY schedules.
 */
object NitcAcademicCalendar {

    const val SEMESTER_TITLE = "Winter Semester 2026–27"
    const val FIRST_INSTRUCTIONAL_DATE = "2026-12-29"
    const val LAST_INSTRUCTIONAL_DATE = "2027-04-20"
    const val TOTAL_INSTRUCTIONAL_DAYS = 65

    val CALENDAR_MONTHS: List<YearMonth> = listOf(
        YearMonth.of(2026, 12),
        YearMonth.of(2027, 1),
        YearMonth.of(2027, 2),
        YearMonth.of(2027, 3),
        YearMonth.of(2027, 4),
        YearMonth.of(2027, 5),
        YearMonth.of(2027, 6),
        YearMonth.of(2027, 7),
    )

    private data class FixedEvent(
        val kind: AcademicDayKind,
        val title: String,
        val subtitle: String = "",
        val isMoonDependent: Boolean = false,
        val isOptionalExam: Boolean = false,
    )

    private val FIXED_EVENTS: Map<String, FixedEvent> = mapOf(
        // December 2026
        "2026-12-25" to FixedEvent(AcademicDayKind.HOLIDAY, "Christmas Day", "Institute Holiday"),
        "2026-12-28" to FixedEvent(
            AcademicDayKind.ENROLLMENT,
            "Enrollment Day",
            "Mandatory Physical Reporting · Winter 2026–27",
        ),

        // January 2027
        "2027-01-15" to FixedEvent(AcademicDayKind.HOLIDAY, "Pongal", "Institute Holiday"),
        "2027-01-26" to FixedEvent(AcademicDayKind.HOLIDAY, "Republic Day", "National Holiday"),

        // February 2027 — Mid Semester Examinations (Feb 16–26)
        "2027-02-16" to FixedEvent(AcademicDayKind.MID_SEM, "Mid Sem Exam", "Mid-Semester Examinations"),
        "2027-02-17" to FixedEvent(AcademicDayKind.MID_SEM, "Mid Sem Exam", "Mid-Semester Examinations"),
        "2027-02-18" to FixedEvent(AcademicDayKind.MID_SEM, "Mid Sem Exam", "Mid-Semester Examinations"),
        "2027-02-19" to FixedEvent(AcademicDayKind.MID_SEM, "Mid Sem Exam", "Mid-Semester Examinations"),
        "2027-02-20" to FixedEvent(
            AcademicDayKind.MID_SEM,
            "Mid Sem (Optional)",
            "Optional Saturday Examination Slot",
            isOptionalExam = true,
        ),
        "2027-02-22" to FixedEvent(AcademicDayKind.MID_SEM, "Mid Sem Exam", "Mid-Semester Examinations"),
        "2027-02-23" to FixedEvent(AcademicDayKind.MID_SEM, "Mid Sem Exam", "Mid-Semester Examinations"),
        "2027-02-24" to FixedEvent(AcademicDayKind.MID_SEM, "Mid Sem Exam", "Mid-Semester Examinations"),
        "2027-02-25" to FixedEvent(AcademicDayKind.MID_SEM, "Mid Sem Exam", "Mid-Semester Examinations"),
        "2027-02-26" to FixedEvent(AcademicDayKind.MID_SEM, "Mid Sem Exam", "Final Day of Mid-Sem Exams"),

        // March 2027
        "2027-03-10" to FixedEvent(
            AcademicDayKind.HOLIDAY,
            "Eid-Ul-Fitr* (Ramzan)",
            "Holiday · Depends on sighting of moon",
            isMoonDependent = true,
        ),
        "2027-03-19" to FixedEvent(AcademicDayKind.FEST, "Ragam '27", "NITC Annual Cultural Fest · Day 1"),
        "2027-03-20" to FixedEvent(AcademicDayKind.FEST, "Ragam '27", "NITC Annual Cultural Fest · Day 2"),
        "2027-03-21" to FixedEvent(AcademicDayKind.FEST, "Ragam '27", "NITC Annual Cultural Fest · Day 3"),
        "2027-03-26" to FixedEvent(AcademicDayKind.HOLIDAY, "Good Friday", "Institute Holiday"),

        // April 2027
        "2027-04-15" to FixedEvent(AcademicDayKind.HOLIDAY, "Rama Navami", "Institute Holiday"),
        "2027-04-19" to FixedEvent(AcademicDayKind.HOLIDAY, "Mahavir Jayanti", "Institute Holiday"),
        "2027-04-21" to FixedEvent(AcademicDayKind.BUFFER, "Buffer Day", "Pre-Exam Preparation Day · No Classes"),
        "2027-04-22" to FixedEvent(AcademicDayKind.END_SEM, "End Sem Exam", "End-Semester Examinations"),
        "2027-04-23" to FixedEvent(AcademicDayKind.END_SEM, "End Sem Exam", "End-Semester Examinations"),
        "2027-04-24" to FixedEvent(
            AcademicDayKind.END_SEM,
            "End Sem (Optional)",
            "Optional Saturday Examination Slot",
            isOptionalExam = true,
        ),
        "2027-04-26" to FixedEvent(AcademicDayKind.END_SEM, "End Sem Exam", "End-Semester Examinations"),
        "2027-04-27" to FixedEvent(AcademicDayKind.END_SEM, "End Sem Exam", "End-Semester Examinations"),
        "2027-04-28" to FixedEvent(AcademicDayKind.END_SEM, "End Sem Exam", "End-Semester Examinations"),
        "2027-04-29" to FixedEvent(AcademicDayKind.END_SEM, "End Sem Exam", "End-Semester Examinations"),
        "2027-04-30" to FixedEvent(AcademicDayKind.END_SEM, "End Sem Exam", "End-Semester Examinations"),

        // May 2027
        "2027-05-03" to FixedEvent(AcademicDayKind.END_SEM, "End Sem Exam", "End-Semester Examinations"),
        "2027-05-04" to FixedEvent(AcademicDayKind.END_SEM, "End Sem Exam", "End-Semester Examinations"),
        "2027-05-05" to FixedEvent(AcademicDayKind.END_SEM, "End Sem Exam", "Final Day of End-Sem Exams"),
        "2027-05-10" to FixedEvent(
            AcademicDayKind.MILESTONE,
            "M.Tech/M.Plan Thesis Starts",
            "Starting date for IVth Sem thesis submission",
        ),
        "2027-05-17" to FixedEvent(
            AcademicDayKind.HOLIDAY,
            "Idu'l Zuha* (Bakrid)",
            "Holiday · Depends on sighting of moon",
            isMoonDependent = true,
        ),
        "2027-05-20" to FixedEvent(AcademicDayKind.HOLIDAY, "Buddha Purnima", "Institute Holiday"),
        "2027-05-21" to FixedEvent(AcademicDayKind.RESULTS, "Result Declaration", "Winter 2026–27 Results Published"),

        // June & July 2027
        "2027-06-08" to FixedEvent(
            AcademicDayKind.MILESTONE,
            "Thesis Submission Deadline",
            "Last date for IVth Sem M.Tech/M.Plan Thesis Submission",
        ),
        "2027-06-11" to FixedEvent(
            AcademicDayKind.RESULTS,
            "M.Tech/M.Plan Results",
            "IVth Semester M.Tech/M.Plan Result Declaration",
        ),
        "2027-06-15" to FixedEvent(
            AcademicDayKind.HOLIDAY,
            "Muharram*",
            "Holiday · Depends on sighting of moon",
            isMoonDependent = true,
        ),
        "2027-06-18" to FixedEvent(
            AcademicDayKind.RESULTS,
            "REX Result Declaration",
            "UG 2022 & Prior Admissions",
        ),
        "2027-07-13" to FixedEvent(
            AcademicDayKind.RESULTS,
            "REX/SAY Results",
            "Annual REX/SAY Examination Result Declaration",
        ),
        "2027-07-19" to FixedEvent(
            AcademicDayKind.ENROLLMENT,
            "Monsoon 2027 Enrollment",
            "Mandatory Physical Reporting for Monsoon 2027",
        ),
    )

    /**
     * Official Timetable Day-Order Overrides (Swaps):
     * - Mon, Mar 29, 2027 (#) -> Follows Friday's Timetable
     * - Tue, Apr 20, 2027 (##) -> Follows Friday's Timetable (Last Instructional Day)
     */
    val OFFICIAL_TIMETABLE_SWAPS: Map<String, WeekdayKey> = mapOf(
        "2027-03-29" to WeekdayKey.FRI,
        "2027-04-20" to WeekdayKey.FRI,
    )

    /**
     * Instructional days that also carry an important administrative note.
     */
    private val INSTRUCTIONAL_MILESTONE_NOTES: Map<String, String> = mapOf(
        "2026-12-29" to "First Instructional Day of Winter 2026–27",
        "2027-01-08" to "Last Date for Add/Drop & Late Registration",
        "2027-03-29" to "# Follows Friday's Timetable",
        "2027-04-20" to "## Last Instructional Day · Follows Friday's Timetable",
    )

    /**
     * Precomputed map from YYYY-MM-DD -> Instructional Day number (1..65).
     */
    val INSTRUCTIONAL_DAY_NUMBERS: Map<String, Int> by lazy {
        val map = LinkedHashMap<String, Int>(TOTAL_INSTRUCTIONAL_DAYS)
        var cursor = LocalDate.parse(FIRST_INSTRUCTIONAL_DATE)
        val end = LocalDate.parse(LAST_INSTRUCTIONAL_DATE)
        var count = 0
        while (!cursor.isAfter(end)) {
            val iso = cursor.toString()
            val dow = cursor.dayOfWeek
            val isWeekday = dow != DayOfWeek.SATURDAY && dow != DayOfWeek.SUNDAY
            if (isWeekday && !FIXED_EVENTS.containsKey(iso)) {
                count++
                map[iso] = count
            }
            cursor = cursor.plusDays(1)
        }
        map
    }

    /**
     * All 19 official NITC Winter Semester 2026–27 milestones from the calendar footnotes.
     */
    val OFFICIAL_MILESTONES: List<AcademicMilestone> = listOf(
        AcademicMilestone(1, "Winter 2026–27 Registration & Fee Payment", "2026-12-10", "2026-12-26", AcademicDayKind.MILESTONE, "Online without fine"),
        AcademicMilestone(2, "Winter 2026–27 Enrollment Day", "2026-12-28", null, AcademicDayKind.ENROLLMENT, "Mandatory Physical Reporting"),
        AcademicMilestone(3, "First Instructional Day", "2026-12-29", null, AcademicDayKind.INSTRUCTIONAL, "Instructional Day 1"),
        AcademicMilestone(4, "Add/Drop & Late Registration Deadline", "2027-01-08", null, AcademicDayKind.MILESTONE, "Instructional Day 9"),
        AcademicMilestone(5, "Pongal Holiday", "2027-01-15", null, AcademicDayKind.HOLIDAY, "No classes"),
        AcademicMilestone(6, "Republic Day Holiday", "2027-01-26", null, AcademicDayKind.HOLIDAY, "No classes"),
        AcademicMilestone(7, "Mid-Semester Examinations", "2027-02-16", "2027-02-26", AcademicDayKind.MID_SEM, "Sat Feb 20 optional slot"),
        AcademicMilestone(8, "Eid-Ul-Fitr* (Ramzan)", "2027-03-10", null, AcademicDayKind.HOLIDAY, "Depends on sighting of moon"),
        AcademicMilestone(9, "Ragam '27 Cultural Fest", "2027-03-19", "2027-03-21", AcademicDayKind.FEST, "3-day annual institute fest"),
        AcademicMilestone(10, "Good Friday", "2027-03-26", null, AcademicDayKind.HOLIDAY, "No classes"),
        AcademicMilestone(11, "# Friday's Timetable on Monday", "2027-03-29", null, AcademicDayKind.INSTRUCTIONAL, "Day 51 follows Friday slots"),
        AcademicMilestone(12, "Rama Navami", "2027-04-15", null, AcademicDayKind.HOLIDAY, "No classes"),
        AcademicMilestone(13, "Mahavir Jayanti", "2027-04-19", null, AcademicDayKind.HOLIDAY, "No classes"),
        AcademicMilestone(14, "## Last Instructional Day (Friday's TT)", "2027-04-20", null, AcademicDayKind.INSTRUCTIONAL, "Day 65 follows Friday slots"),
        AcademicMilestone(15, "Buffer Day", "2027-04-21", null, AcademicDayKind.BUFFER, "Study gap before End Sem"),
        AcademicMilestone(16, "End-Semester Examinations", "2027-04-22", "2027-05-05", AcademicDayKind.END_SEM, "Sat Apr 24 optional slot"),
        AcademicMilestone(17, "Winter 2026–27 Result Declaration", "2027-05-21", null, AcademicDayKind.RESULTS, "Official semester results"),
        AcademicMilestone(18, "REX Examination (UG 2022 & Prior)", "2027-06-01", "2027-06-10", AcademicDayKind.END_SEM, "Results on Jun 18"),
        AcademicMilestone(19, "Annual REX/SAY Examinations", "2027-06-23", "2027-07-07", AcademicDayKind.END_SEM, "Applicable for all UG · Results Jul 13"),
        AcademicMilestone(20, "Monsoon 2027 Registration", "2027-07-01", "2027-07-16", AcademicDayKind.MILESTONE, "Enrollment on Jul 19, 2027"),
    )

    fun dayKeyFromLocalDate(date: LocalDate): DayKey = when (date.dayOfWeek) {
        DayOfWeek.MONDAY -> DayKey.MON
        DayOfWeek.TUESDAY -> DayKey.TUE
        DayOfWeek.WEDNESDAY -> DayKey.WED
        DayOfWeek.THURSDAY -> DayKey.THU
        DayOfWeek.FRIDAY -> DayKey.FRI
        DayOfWeek.SATURDAY -> DayKey.SAT
        DayOfWeek.SUNDAY -> DayKey.SUN
    }

    /**
     * Returns the 0-based index into [CALENDAR_MONTHS] if [dateIso] falls inside the
     * Winter 2026–27 calendar range (Dec 2026 .. Jul 2027), or null otherwise.
     */
    fun monthIndexForDate(dateIso: String): Int? {
        val date = runCatching { LocalDate.parse(dateIso) }.getOrNull() ?: return null
        val idx = CALENDAR_MONTHS.indexOf(YearMonth.from(date))
        return if (idx >= 0) idx else null
    }

    /**
     * Resolve complete NITC Academic Calendar metadata for any YYYY-MM-DD date,
     * honoring custom user overrides (e.g., moon-sighting shifts or sudden rain holidays).
     */
    fun resolveDay(
        dateStr: String,
        customOverrides: List<AcademicCalendarOverride> = emptyList(),
        respectAcademicCalendar: Boolean = true,
    ): AcademicDayInfo {
        val localDate = LocalDate.parse(dateStr)
        val dayKey = dayKeyFromLocalDate(localDate)
        val naturalWeekday = dayKey.toWeekdayOrNull()

        // 1. Custom user override always wins when Academic Calendar mode is enabled
        val custom = customOverrides.find { it.date == dateStr }
        if (respectAcademicCalendar && custom != null) {
            val isInstructional = custom.kind == AcademicDayKind.INSTRUCTIONAL
            val effWeekday = if (isInstructional) {
                custom.followsWeekday ?: naturalWeekday
            } else {
                null
            }
            return AcademicDayInfo(
                date = dateStr,
                dayKey = dayKey,
                kind = custom.kind,
                title = custom.title,
                subtitle = custom.note.ifBlank {
                    if (effWeekday != null && effWeekday != naturalWeekday) {
                        "Follows ${effWeekday.fullLabel}'s Timetable"
                    } else {
                        "Custom calendar update"
                    }
                },
                instructionalDayNumber = INSTRUCTIONAL_DAY_NUMBERS[dateStr],
                followsWeekday = effWeekday,
                hasRegularClasses = isInstructional && effWeekday != null,
                isCustomOverride = true,
            )
        }

        // 2. If user disabled Academic Calendar mode in settings, fall back to plain Mon–Fri
        if (!respectAcademicCalendar) {
            return if (naturalWeekday != null) {
                AcademicDayInfo(
                    date = dateStr,
                    dayKey = dayKey,
                    kind = AcademicDayKind.INSTRUCTIONAL,
                    title = "${dayKey.fullLabel} Classes",
                    followsWeekday = naturalWeekday,
                    hasRegularClasses = true,
                )
            } else {
                AcademicDayInfo(
                    date = dateStr,
                    dayKey = dayKey,
                    kind = AcademicDayKind.WEEKEND,
                    title = dayKey.fullLabel,
                    subtitle = "Weekend",
                    hasRegularClasses = false,
                )
            }
        }

        // 3. Official Fixed Events (Holidays, Mid Sem, End Sem, Ragam, Buffer, Enrollment, Results)
        FIXED_EVENTS[dateStr]?.let { ev ->
            return AcademicDayInfo(
                date = dateStr,
                dayKey = dayKey,
                kind = ev.kind,
                title = ev.title,
                subtitle = ev.subtitle,
                isMoonDependent = ev.isMoonDependent,
                isOptionalExam = ev.isOptionalExam,
                hasRegularClasses = false,
            )
        }

        // 4. REX & Annual REX/SAY exam windows in June–July 2027 (non-Sunday weekdays/Sat)
        if (dateStr in "2027-06-01".."2027-06-10" && dayKey != DayKey.SUN) {
            return AcademicDayInfo(
                date = dateStr,
                dayKey = dayKey,
                kind = AcademicDayKind.END_SEM,
                title = "REX Examination",
                subtitle = "UG 2022 & Prior Admissions",
                hasRegularClasses = false,
            )
        }
        if (dateStr in "2027-06-23".."2027-07-07" && dayKey != DayKey.SUN) {
            return AcademicDayInfo(
                date = dateStr,
                dayKey = dayKey,
                kind = AcademicDayKind.END_SEM,
                title = "Annual REX / SAY Exam",
                subtitle = "Applicable for all UG students",
                hasRegularClasses = false,
            )
        }

        // 5. Weekends (Sat/Sun without fixed events)
        if (naturalWeekday == null) {
            return AcademicDayInfo(
                date = dateStr,
                dayKey = dayKey,
                kind = AcademicDayKind.WEEKEND,
                title = dayKey.fullLabel,
                subtitle = "No regular classes",
                hasRegularClasses = false,
            )
        }

        // 6. Official Instructional Days (Dec 29, 2026 – Apr 20, 2027)
        val dayNumber = INSTRUCTIONAL_DAY_NUMBERS[dateStr]
        if (dayNumber != null) {
            val swapWeekday = OFFICIAL_TIMETABLE_SWAPS[dateStr]
            val effectiveWeekday = swapWeekday ?: naturalWeekday
            val milestoneNote = INSTRUCTIONAL_MILESTONE_NOTES[dateStr]
            val title = when {
                swapWeekday != null -> "Day $dayNumber · ${swapWeekday.fullLabel}'s TT"
                dateStr == FIRST_INSTRUCTIONAL_DATE -> "Day 1 · Classes Begin"
                dateStr == "2027-01-08" -> "Day 9 · Add/Drop Deadline"
                else -> "Instructional Day $dayNumber"
            }
            val subtitle = when {
                swapWeekday != null -> "Follows ${swapWeekday.fullLabel}'s NITC Slot 1 timetable"
                milestoneNote != null -> milestoneNote
                else -> "${effectiveWeekday.fullLabel} Slot 1 schedule"
            }
            return AcademicDayInfo(
                date = dateStr,
                dayKey = dayKey,
                kind = AcademicDayKind.INSTRUCTIONAL,
                title = title,
                subtitle = subtitle,
                instructionalDayNumber = dayNumber,
                followsWeekday = effectiveWeekday,
                hasRegularClasses = true,
                milestoneNote = milestoneNote,
            )
        }

        // 7. Pre-semester registration / Post-semester break outside Dec 29 – Apr 20
        val breakSubtitle = when {
            dateStr in "2026-12-10".."2026-12-26" -> "Winter 2026–27 Online Registration Window"
            dateStr in "2027-07-01".."2027-07-16" -> "Monsoon 2027 Online Registration Window"
            dateStr < FIRST_INSTRUCTIONAL_DATE -> "Before Winter 2026–27 classes start"
            else -> "Semester Vacation · Winter 2026–27 concluded"
        }
        return AcademicDayInfo(
            date = dateStr,
            dayKey = dayKey,
            kind = AcademicDayKind.BREAK,
            title = if (dateStr < FIRST_INSTRUCTIONAL_DATE) "Winter Break" else "Summer Vacation",
            subtitle = breakSubtitle,
            hasRegularClasses = false,
        )
    }

    /**
     * Find the next upcoming non-regular notable event (Holiday, Exam, Ragam, Swap Day, or Results)
     * on or after [fromDateStr].
     */
    fun findUpcomingHighlights(
        fromDateStr: String,
        customOverrides: List<AcademicCalendarOverride> = emptyList(),
        limit: Int = 6,
    ): List<AcademicDayInfo> {
        val result = mutableListOf<AcademicDayInfo>()
        var cursor = LocalDate.parse(fromDateStr)
        val horizon = LocalDate.of(2027, 7, 25)
        var lastEventKey = ""
        while (!cursor.isAfter(horizon) && result.size < limit) {
            val info = resolveDay(cursor.toString(), customOverrides, respectAcademicCalendar = true)
            val isNotable = info.isTimetableSwap ||
                info.kind == AcademicDayKind.HOLIDAY ||
                info.kind == AcademicDayKind.MID_SEM ||
                info.kind == AcademicDayKind.END_SEM ||
                info.kind == AcademicDayKind.FEST ||
                info.kind == AcademicDayKind.BUFFER ||
                info.kind == AcademicDayKind.RESULTS ||
                info.kind == AcademicDayKind.ENROLLMENT ||
                info.milestoneNote != null

            if (isNotable) {
                // Collapse consecutive identical exam/fest days (e.g., Mid Sem Feb 16..26) into one summary entry
                val eventKey = "${info.kind}_${info.title}"
                val isRepeatRange = (info.kind == AcademicDayKind.MID_SEM ||
                    info.kind == AcademicDayKind.END_SEM ||
                    info.kind == AcademicDayKind.FEST) && eventKey == lastEventKey
                if (!isRepeatRange) {
                    result += info
                    lastEventKey = eventKey
                }
            } else {
                lastEventKey = ""
            }
            cursor = cursor.plusDays(1)
        }
        return result
    }
}
