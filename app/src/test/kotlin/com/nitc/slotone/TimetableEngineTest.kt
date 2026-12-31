package com.nitc.slotone

import com.nitc.slotone.data.AppUpdater
import com.nitc.slotone.data.FriendQrCodec
import com.nitc.slotone.data.NitcAcademicCalendar
import com.nitc.slotone.data.NitcSlots
import com.nitc.slotone.engine.TaskTimes
import com.nitc.slotone.engine.TimetableEngine
import com.nitc.slotone.model.AcademicCalendarOverride
import com.nitc.slotone.model.AcademicDayKind
import com.nitc.slotone.model.AttendanceHealth
import com.nitc.slotone.model.AttendanceRecord
import com.nitc.slotone.model.AttendanceStatus
import com.nitc.slotone.model.DayKey
import com.nitc.slotone.model.ExamKind
import com.nitc.slotone.model.ExamScheduleEntry
import com.nitc.slotone.model.ExamSessionSlot
import com.nitc.slotone.model.FriendCourse
import com.nitc.slotone.model.FriendProfile
import com.nitc.slotone.model.OverrideType
import com.nitc.slotone.model.PeriodId
import com.nitc.slotone.model.ScheduleOverride
import com.nitc.slotone.model.SessionState
import com.nitc.slotone.model.StudentTask
import com.nitc.slotone.model.Subject
import com.nitc.slotone.model.SubjectAttendanceStats
import com.nitc.slotone.model.SubjectColorId
import com.nitc.slotone.model.TaskCategory
import com.nitc.slotone.model.TaskPriority
import com.nitc.slotone.model.WeekdayKey
import com.nitc.slotone.model.WorkspaceSnapshot
import com.nitc.slotone.ui.screens.periodOccupancy
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth

class TimetableEngineTest {

    private val sampleSubjects = listOf(
        Subject(
            id = "sub_os",
            name = "Operating Systems",
            instructor = "Dr. Priya Nair",
            slots = listOf("A1", "A1+"),
            color = SubjectColorId.COBALT,
            targetAttendance = 80,
        ),
        Subject(
            id = "sub_dbms",
            name = "Database Systems",
            instructor = "Dr. Arun Menon",
            slots = listOf("B1"),
            color = SubjectColorId.EMERALD,
            targetAttendance = 80,
        ),
        Subject(
            id = "sub_lab",
            name = "OS & Networks Lab",
            instructor = "Prof. Deepa K",
            slots = listOf("P1"),
            color = SubjectColorId.INDIGO,
            targetAttendance = 80,
        ),
    )

    @Test
    fun shortSubjectLabel_generatesCrispTimetableLabels() {
        assertEquals("VLSI", NitcSlots.getShortSubjectLabel("VLSI"))
        assertEquals("CE LAB", NitcSlots.getShortSubjectLabel("CE LAB"))
        assertEquals("OS", NitcSlots.getShortSubjectLabel("Operating Systems"))
        assertEquals("DBMS", NitcSlots.getShortSubjectLabel("Database Management Systems"))
        assertEquals("OSN LAB", NitcSlots.getShortSubjectLabel("OS & Networks Lab"))
    }

    @Test
    fun nitcSlotSystem1_electivesHaveZeroLabClashes() {
        assertEquals(
            listOf("MON_P1", "TUE_P10", "THU_P1"),
            NitcSlots.SLOT_MAP["F"]!!.cells.map { "${it.day}_${it.periodId}" },
        )
        assertEquals(
            listOf("FRI_P10"),
            NitcSlots.SLOT_MAP["F+"]!!.cells.map { "${it.day}_${it.periodId}" },
        )
        assertEquals(
            listOf("MON_P10", "WED_P1", "THU_P10"),
            NitcSlots.SLOT_MAP["G"]!!.cells.map { "${it.day}_${it.periodId}" },
        )
        assertEquals(
            listOf("TUE_P1", "WED_P10", "FRI_P1"),
            NitcSlots.SLOT_MAP["H"]!!.cells.map { "${it.day}_${it.periodId}" },
        )
    }

    @Test
    fun detectSlotConflicts_catchesCrossSubjectAndSelfOverlaps() {
        val exact = TimetableEngine.detectSlotConflicts(listOf("A1"), sampleSubjects)
        assertEquals(3, exact.size)
        assertEquals("sub_os", exact[0].conflictingSubject.id)
        assertFalse(exact[0].isSelfConflict)

        // G (Mon 17:00) must NOT clash with P1 (Mon 14:00-16:50)
        assertEquals(0, TimetableEngine.detectSlotConflicts(listOf("G"), sampleSubjects).size)

        // PA1 (Mon 15:00) MUST clash with P1 (Mon P7-P9)
        val labOverlap = TimetableEngine.detectSlotConflicts(listOf("PA1"), sampleSubjects)
        assertEquals(1, labOverlap.size)
        assertEquals(PeriodId.P8, labOverlap[0].periodId)

        // Self-edit does not conflict with itself
        assertEquals(0, TimetableEngine.detectSlotConflicts(listOf("A1", "A1+"), sampleSubjects, "sub_os").size)

        // Intra-subject self overlap P1 + PA1 and P1 + PB1
        val selfOverlap = TimetableEngine.detectSlotConflicts(listOf("P1", "PA1"), emptyList())
        assertEquals(1, selfOverlap.size)
        assertTrue(selfOverlap[0].isSelfConflict)
    }

    @Test
    fun partialSchedule_extraToRegularTransition_handlesAllWeeksCleanly() {
        // Use real instructional Wednesdays inside Winter 2026-27:
        // Prev Wed: 2026-12-30, This Wed: 2027-01-06, Next Mon: 2027-01-11, Next Wed: 2027-01-13
        val prevWed = "2026-12-30"
        val thisMon = "2027-01-04"
        val thisWed = "2027-01-06"
        val nextMon = "2027-01-11"
        val nextWed = "2027-01-13"

        assertEquals(nextMon, TimetableEngine.getNextMondayIso(thisWed))

        val partialSubject = Subject(
            id = "sub_partial",
            name = "Compiler Design",
            slots = listOf("A1"),
        )
        val extraA1Plus = ScheduleOverride(
            id = "ov_extra_a1plus",
            type = OverrideType.EXTRA,
            subjectId = "sub_partial",
            newDate = thisWed,
            newPeriodId = PeriodId.P5,
            reason = "First A1+ extra lecture",
        )
        val attendance = listOf(
            AttendanceRecord(
                id = TimetableEngine.buildAttendanceRecordId(thisWed, PeriodId.P5, "sub_partial"),
                subjectId = "sub_partial",
                date = thisWed,
                periodId = PeriodId.P5,
                slotCode = "EXTRA",
                status = AttendanceStatus.PRESENT,
            )
        )

        val transitions = TimetableEngine.findMatchingExtraOverridesForSlots(
            subjectId = "sub_partial",
            newlyAddedSlots = listOf("A1+"),
            overrides = listOf(extraA1Plus),
            referenceDateIso = thisMon,
        )
        assertEquals(1, transitions.size)
        assertEquals(nextMon, transitions[0].recommendedEffectiveFrom)

        val updated = partialSubject.copy(
            slots = listOf("A1", "A1+"),
            slotEffectiveFrom = mapOf("A1+" to transitions[0].recommendedEffectiveFrom),
        )

        // Prev Wed: NO retroactive A1+
        assertEquals(
            0,
            TimetableEngine.resolveSessionsForDate(prevWed, listOf(updated), listOf(extraA1Plus), attendance)
                .count { it.periodId == PeriodId.P5 },
        )
        // This Wed: ONLY 1 Extra Class card with Present attendance preserved
        val thisWedP5 = TimetableEngine.resolveSessionsForDate(thisWed, listOf(updated), listOf(extraA1Plus), attendance)
            .filter { it.periodId == PeriodId.P5 }
        assertEquals(1, thisWedP5.size)
        assertEquals(SessionState.EXTRA, thisWedP5[0].state)
        assertEquals(AttendanceStatus.PRESENT, thisWedP5[0].attendance?.status)

        // Next Wed: Regular A1+ class appears automatically
        val nextWedP5 = TimetableEngine.resolveSessionsForDate(nextWed, listOf(updated), listOf(extraA1Plus), attendance)
            .filter { it.periodId == PeriodId.P5 }
        assertEquals(1, nextWedP5.size)
        assertEquals(SessionState.SCHEDULED, nextWedP5[0].state)
        assertEquals("A1+", nextWedP5[0].slotCode)
    }

    @Test
    fun extraClassOverlap_blocksDuplicate_warnsLab_allowsFreedCancelSlot() {
        val monday = "2027-01-04" // Instructional Day 5

        // Duplicate same-subject blocked
        val dup = TimetableEngine.checkExtraClassOverlap("sub_os", monday, PeriodId.P2, sampleSubjects, emptyList())
        assertTrue(dup.isDuplicateSameSubject)
        assertEquals("A1", dup.canonicalSlotLabel)

        // Lab clash warning on P8 (covered by P1 lab P7..P9)
        val labClash = TimetableEngine.checkExtraClassOverlap("sub_dbms", monday, PeriodId.P8, sampleSubjects, emptyList())
        assertFalse(labClash.isDuplicateSameSubject)
        assertEquals(1, labClash.conflictingSessions.size)
        assertEquals("sub_lab", labClash.conflictingSessions[0].subject.id)

        // Freed by cancel -> 0 conflicts
        val cancelOs = ScheduleOverride(
            id = "ov_cancel_os",
            type = OverrideType.CANCEL,
            subjectId = "sub_os",
            originalDate = monday,
            originalPeriodId = PeriodId.P2,
            originalSlotCode = "A1",
        )
        val freed = TimetableEngine.checkExtraClassOverlap("sub_dbms", monday, PeriodId.P2, sampleSubjects, listOf(cancelOs))
        assertFalse(freed.isDuplicateSameSubject)
        assertEquals(0, freed.conflictingSessions.size)
    }

    @Test
    fun weekSessions_expandForSaturdayAndSundayExtraClasses() {
        val monday = "2027-01-04"
        val overrides = listOf(
            ScheduleOverride(
                id = "ov_sat",
                type = OverrideType.EXTRA,
                subjectId = "sub_os",
                newDate = "2027-01-09",
                newPeriodId = PeriodId.P3,
                reason = "Saturday extra",
            ),
            ScheduleOverride(
                id = "ov_sun",
                type = OverrideType.EXTRA,
                subjectId = "sub_dbms",
                newDate = "2027-01-10",
                newPeriodId = PeriodId.P4,
                reason = "Sunday review",
            ),
        )
        val week = TimetableEngine.resolveWeekSessions(monday, sampleSubjects, overrides, emptyList())
        assertTrue(week.includeSaturday)
        assertTrue(week.includeSunday)
        assertEquals(1, week.days.first { it.day == DayKey.SAT }.sessions.size)
        assertEquals(1, week.days.first { it.day == DayKey.SUN }.sessions.size)
    }

    @Test
    fun nitcAcademicCalendar_exact65InstructionalDaysAndKeyEvents() {
        // Verify exact 65 instructional days from Dec 29, 2026 to Apr 20, 2027
        assertEquals(65, NitcAcademicCalendar.INSTRUCTIONAL_DAY_NUMBERS.size)
        assertEquals(1, NitcAcademicCalendar.INSTRUCTIONAL_DAY_NUMBERS["2026-12-29"])
        assertEquals(4, NitcAcademicCalendar.INSTRUCTIONAL_DAY_NUMBERS["2027-01-01"]) // Jan 1 is instructional!
        assertEquals(9, NitcAcademicCalendar.INSTRUCTIONAL_DAY_NUMBERS["2027-01-08"]) // Add/Drop day
        assertEquals(33, NitcAcademicCalendar.INSTRUCTIONAL_DAY_NUMBERS["2027-02-15"]) // Day before Mid Sem
        assertEquals(34, NitcAcademicCalendar.INSTRUCTIONAL_DAY_NUMBERS["2027-03-01"]) // First day after Mid Sem
        assertEquals(51, NitcAcademicCalendar.INSTRUCTIONAL_DAY_NUMBERS["2027-03-29"]) // #Friday's Timetable
        assertEquals(65, NitcAcademicCalendar.INSTRUCTIONAL_DAY_NUMBERS["2027-04-20"]) // ##Friday's Timetable (Last Day)

        // Verify Holidays & Exams suspend regular classes
        assertEquals(AcademicDayKind.ENROLLMENT, NitcAcademicCalendar.resolveDay("2026-12-28").kind)
        assertFalse(NitcAcademicCalendar.resolveDay("2026-12-28").hasRegularClasses)

        assertEquals(AcademicDayKind.HOLIDAY, NitcAcademicCalendar.resolveDay("2027-01-15").kind) // Pongal
        assertEquals(AcademicDayKind.HOLIDAY, NitcAcademicCalendar.resolveDay("2027-01-26").kind) // Republic Day
        assertEquals(AcademicDayKind.MID_SEM, NitcAcademicCalendar.resolveDay("2027-02-16").kind)
        assertTrue(NitcAcademicCalendar.resolveDay("2027-02-20").isOptionalExam)
        assertEquals(AcademicDayKind.HOLIDAY, NitcAcademicCalendar.resolveDay("2027-03-10").kind) // Eid-Ul-Fitr*
        assertTrue(NitcAcademicCalendar.resolveDay("2027-03-10").isMoonDependent)
        assertEquals(AcademicDayKind.FEST, NitcAcademicCalendar.resolveDay("2027-03-19").kind) // Ragam
        assertEquals(AcademicDayKind.HOLIDAY, NitcAcademicCalendar.resolveDay("2027-03-26").kind) // Good Friday
        assertEquals(AcademicDayKind.HOLIDAY, NitcAcademicCalendar.resolveDay("2027-04-15").kind) // Rama Navami
        assertEquals(AcademicDayKind.HOLIDAY, NitcAcademicCalendar.resolveDay("2027-04-19").kind) // Mahavir Jayanti
        assertEquals(AcademicDayKind.BUFFER, NitcAcademicCalendar.resolveDay("2027-04-21").kind) // Buffer Day
        assertEquals(AcademicDayKind.END_SEM, NitcAcademicCalendar.resolveDay("2027-04-22").kind)
        assertEquals(AcademicDayKind.RESULTS, NitcAcademicCalendar.resolveDay("2027-05-21").kind)
    }

    @Test
    fun timetableSwapDays_mar29AndApr20_followFridaysTimetableAutomatically() {
        // On a normal Monday, OS (A1) is at P2 (09:00), DBMS (B1) is at P3 (10:00), Lab (P1) is at P7.
        // On a FRIDAY, OS (A1) is at P3 (10:00), DBMS (B1) is at P4 (11:00), and there is NO P1 lab!
        val mar29 = "2027-03-29" // Monday with #Friday's Timetable
        val apr20 = "2027-04-20" // Tuesday with ##Friday's Timetable

        val mar29Info = NitcAcademicCalendar.resolveDay(mar29)
        assertTrue(mar29Info.isTimetableSwap)
        assertEquals(WeekdayKey.FRI, mar29Info.followsWeekday)

        val mar29Sessions = TimetableEngine.resolveSessionsForDate(mar29, sampleSubjects, emptyList(), emptyList())
        val osMar29 = mar29Sessions.find { it.subject.id == "sub_os" }
        val dbmsMar29 = mar29Sessions.find { it.subject.id == "sub_dbms" }
        val labMar29 = mar29Sessions.find { it.subject.id == "sub_lab" }

        assertNotNull(osMar29)
        assertEquals(PeriodId.P3, osMar29!!.periodId) // Friday A1 time!
        assertEquals(WeekdayKey.FRI, osMar29.swappedFromDay)
        assertNotNull(dbmsMar29)
        assertEquals(PeriodId.P4, dbmsMar29!!.periodId) // Friday B1 time!
        assertEquals(null, labMar29) // Monday P1 lab does NOT happen on Friday-timetable Monday!

        val apr20Sessions = TimetableEngine.resolveSessionsForDate(apr20, sampleSubjects, emptyList(), emptyList())
        assertEquals(PeriodId.P3, apr20Sessions.find { it.subject.id == "sub_os" }?.periodId)
        assertEquals(PeriodId.P4, apr20Sessions.find { it.subject.id == "sub_dbms" }?.periodId)
    }

    @Test
    fun holidaysAndExams_suspendRegularClasses_butStillAllowExtraClasses_andCustomOverridesWork() {
        val pongal = "2027-01-15"
        assertEquals(0, TimetableEngine.resolveSessionsForDate(pongal, sampleSubjects, emptyList(), emptyList()).size)

        // Extra class on Pongal still renders cleanly
        val extraOnHoliday = ScheduleOverride(
            id = "ov_extra_pongal",
            type = OverrideType.EXTRA,
            subjectId = "sub_os",
            newDate = pongal,
            newPeriodId = PeriodId.P3,
            reason = "Online doubt session",
        )
        val holidaySessions = TimetableEngine.resolveSessionsForDate(pongal, sampleSubjects, listOf(extraOnHoliday), emptyList())
        assertEquals(1, holidaySessions.size)
        assertEquals(SessionState.EXTRA, holidaySessions[0].state)

        // Custom calendar override: shift moon-sighting Eid from Mar 10 to Mar 11 -> Mar 10 becomes Wednesday classes!
        val customOverrides = listOf(
            AcademicCalendarOverride(
                date = "2027-03-10",
                kind = AcademicDayKind.INSTRUCTIONAL,
                title = "Instructional Day (Moon Shift)",
                followsWeekday = WeekdayKey.WED,
            ),
            AcademicCalendarOverride(
                date = "2027-03-11",
                kind = AcademicDayKind.HOLIDAY,
                title = "Eid-Ul-Fitr (Shifted)",
            ),
        )
        val mar10Sessions = TimetableEngine.resolveSessionsForDate(
            "2027-03-10", sampleSubjects, emptyList(), emptyList(), customOverrides,
        )
        assertTrue(mar10Sessions.any { it.subject.id == "sub_os" && it.slotCode == "A1+" }) // Wed P5!
        val mar11Sessions = TimetableEngine.resolveSessionsForDate(
            "2027-03-11", sampleSubjects, emptyList(), emptyList(), customOverrides,
        )
        assertEquals(0, mar11Sessions.size)
    }

    @Test
    fun attendanceMath_excludesNotTakenAndCanceled_andComputesExactMargins() {
        val records = (1..8).map { i ->
            AttendanceRecord(
                id = TimetableEngine.buildAttendanceRecordId("2027-01-0$i", PeriodId.P2, "sub_os"),
                subjectId = "sub_os",
                date = "2027-01-0$i",
                periodId = PeriodId.P2,
                slotCode = "A1",
                status = AttendanceStatus.PRESENT,
            )
        } + listOf(
            AttendanceRecord("r_abs1", "sub_os", "2027-01-11", PeriodId.P2, "A1", AttendanceStatus.ABSENT),
            AttendanceRecord("r_abs2", "sub_os", "2027-01-12", PeriodId.P2, "A1", AttendanceStatus.ABSENT),
            AttendanceRecord("r_nt", "sub_os", "2027-01-13", PeriodId.P2, "A1", AttendanceStatus.NOT_TAKEN),
            AttendanceRecord("r_canc", "sub_os", "2027-01-14", PeriodId.P2, "A1", AttendanceStatus.CANCELED),
        )

        // 8/10 = 80.0% -> borderline, canMiss=0, mustAttend=0
        val stats80 = TimetableEngine.computeSubjectAttendance(sampleSubjects[0], records, emptyList(), 80)
        assertEquals(10, stats80.conducted)
        assertEquals(80.0, stats80.percentage!!, 0.01)
        assertEquals(AttendanceHealth.BORDERLINE, stats80.health)
        assertEquals(0, stats80.canMiss)
        assertEquals(0, stats80.mustAttend)

        // 8/11 = 72.7% -> shortage, mustAttend = 4 (12/15 = 80%)
        val shortageRecords = records + AttendanceRecord("r_abs3", "sub_os", "2027-01-18", PeriodId.P2, "A1", AttendanceStatus.ABSENT)
        val statsShort = TimetableEngine.computeSubjectAttendance(sampleSubjects[0], shortageRecords, emptyList(), 80)
        assertEquals(AttendanceHealth.SHORTAGE, statsShort.health)
        assertEquals(4, statsShort.mustAttend)

        // 10/10 = 100% -> safe, canMiss = 2 (10/12 = 83.3%, 10/13 = 76.9%)
        val safeRecords = (1..10).map { i ->
            AttendanceRecord("safe_$i", "sub_dbms", "2027-01-${i.toString().padStart(2, '0')}", PeriodId.P3, "B1", AttendanceStatus.PRESENT)
        }
        val statsSafe = TimetableEngine.computeSubjectAttendance(sampleSubjects[1], safeRecords, emptyList(), 80)
        assertEquals(AttendanceHealth.SAFE, statsSafe.health)
        assertEquals(2, statsSafe.canMiss)
    }

    @Test
    fun friendQrCodec_roundTripCompressesAndPreservesAllSlots() {
        val qr = FriendQrCodec.encodeMySchedule(
            myId = "uid_kamesh_123",
            displayName = "Kamesh Donadhi",
            note = "CSE S6",
            subjects = sampleSubjects,
        )
        assertTrue(qr.startsWith("slotone://friend/v1?d="))
        assertTrue("Compact QR payload should stay concise (was ${qr.length})", qr.length < 300)

        val decoded = FriendQrCodec.decodeFriendPayload(qr).getOrThrow()
        assertEquals("uid_kamesh_123", decoded.id)
        assertEquals("Kamesh Donadhi", decoded.name)
        assertEquals("CSE S6", decoded.note)
        assertEquals(3, decoded.courses.size)
        assertEquals(listOf("A1", "A1+"), decoded.courses[0].slots)
        assertEquals(SubjectColorId.COBALT, decoded.courses[0].color)

        val subjects = FriendQrCodec.toSubjects(decoded)
        assertEquals(3, subjects.size)
        assertEquals("Operating Systems", subjects[0].name)

        // Rejects invalid / unrelated QR strings cleanly
        assertTrue(FriendQrCodec.decodeFriendPayload("https://example.com").isFailure)
        assertTrue(FriendQrCodec.decodeFriendPayload("").isFailure)
    }

    @Test
    fun appUpdater_semverComparisonHandlesTagsAndEdgeCases() {
        assertTrue(AppUpdater.isNewerVersion("v2.3.0", "2.2.0"))
        assertTrue(AppUpdater.isNewerVersion("2.2.1", "2.2.0"))
        assertTrue(AppUpdater.isNewerVersion("v3.0.0", "2.9.9"))
        assertFalse(AppUpdater.isNewerVersion("v2.2.0", "2.2.0"))
        assertFalse(AppUpdater.isNewerVersion("v2.1.9", "2.2.0"))
        assertFalse(AppUpdater.isNewerVersion("2.2.0-rc1", "2.2.0"))
    }

    @Test
    fun studentTasks_supportOptionalDeadlinesAndCleanSerialization() {
        val dated = StudentTask(
            id = "t1",
            title = "OS Lab Report",
            dueDate = "2027-01-12",
            dueTime = "23:59",
            subjectId = "sub_os",
            category = TaskCategory.LAB,
            priority = TaskPriority.HIGH,
        )
        val undated = StudentTask(
            id = "t2",
            title = "Clean hostel desk",
        )
        val snap = WorkspaceSnapshot(tasks = listOf(dated, undated))
        val encoded = Json.encodeToString(snap)
        val decoded = Json.decodeFromString<WorkspaceSnapshot>(encoded)

        assertEquals(2, decoded.tasks.size)
        assertEquals("2027-01-12", decoded.tasks[0].dueDate)
        assertEquals(TaskPriority.HIGH, decoded.tasks[0].priority)
        assertEquals(null, decoded.tasks[1].dueDate)
        assertEquals(TaskCategory.GENERAL, decoded.tasks[1].category)
    }

    @Test
    fun nitcAcademicCalendar_monthIndexForDateAndOutOfRangeDaysWorkCleanly() {
        assertEquals(0, NitcAcademicCalendar.monthIndexForDate("2026-12-01"))
        assertEquals(0, NitcAcademicCalendar.monthIndexForDate("2026-12-31"))
        assertEquals(3, NitcAcademicCalendar.monthIndexForDate("2027-03-29"))
        assertEquals(7, NitcAcademicCalendar.monthIndexForDate("2027-07-19"))
        assertNull(NitcAcademicCalendar.monthIndexForDate("2026-11-30"))
        assertNull(NitcAcademicCalendar.monthIndexForDate("2027-08-01"))
        assertNull(NitcAcademicCalendar.monthIndexForDate("invalid"))

        // Leading Nov 2026 and trailing Aug 2027 grid dates resolve without throwing
        val nov30 = NitcAcademicCalendar.resolveDay("2026-11-30")
        assertEquals(AcademicDayKind.BREAK, nov30.kind)
        assertFalse(nov30.hasRegularClasses)

        val aug01 = NitcAcademicCalendar.resolveDay("2027-08-01")
        assertEquals(AcademicDayKind.WEEKEND, aug01.kind)
        assertFalse(aug01.hasRegularClasses)

        val aug02 = NitcAcademicCalendar.resolveDay("2027-08-02")
        assertEquals(AcademicDayKind.BREAK, aug02.kind)
        assertFalse(aug02.hasRegularClasses)
    }

    @Test
    fun taskTimes_bucketTasksAndTasksByDateMapPartitionAccurately() {
        val now = LocalDateTime.of(2027, 1, 10, 14, 0)
        val tasks = listOf(
            StudentTask("past", "Past due report", dueDate = "2027-01-08", priority = TaskPriority.HIGH),
            StudentTask("past_today_time", "Morning quiz", dueDate = "2027-01-10", dueTime = "09:00"),
            StudentTask("today_untimed", "Read notes", dueDate = "2027-01-10"),
            StudentTask("today_later", "Submit lab", dueDate = "2027-01-10", dueTime = "18:00", priority = TaskPriority.HIGH),
            StudentTask("upcoming_1", "DBMS project", dueDate = "2027-01-15"),
            StudentTask("anytime_1", "Buy notebook", priority = TaskPriority.NORMAL),
            StudentTask("anytime_hi", "Email advisor", priority = TaskPriority.HIGH),
            StudentTask("done_1", "Finished task", dueDate = "2027-01-08", completed = true, completedAt = "2027-01-09T10:00:00Z"),
        )

        val buckets = TaskTimes.bucketTasks(tasks, now)
        assertEquals(listOf("past", "past_today_time"), buckets.overdue.map { it.id })
        assertEquals(listOf("today_later", "today_untimed"), buckets.today.map { it.id })
        assertEquals(listOf("upcoming_1"), buckets.upcoming.map { it.id })
        assertEquals(listOf("anytime_hi", "anytime_1"), buckets.anytime.map { it.id })
        assertEquals(listOf("done_1"), buckets.completed.map { it.id })

        val byDate = TaskTimes.tasksByDateMap(tasks)
        assertEquals(2, byDate["2027-01-08"]!!.size)
        // Incomplete task sorted before completed task on the same date
        assertEquals("past", byDate["2027-01-08"]!![0].id)
        assertEquals(3, byDate["2027-01-10"]!!.size)
        assertNull(byDate["2027-01-20"])
    }

    @Test
    fun buildMonthGridCells_alwaysReturns42CellsWithAdjacentMonthDatesAndIndicators() {
        // December 2026 starts on Tuesday -> 1 leading day (2026-11-30 Mon), 31 Dec days, 10 trailing Jan 2027 days = 42
        val decTasks = listOf(
            StudentTask("t_lead", "Prep syllabus", dueDate = "2026-11-30", priority = TaskPriority.HIGH),
            StudentTask("t_done", "Already done", dueDate = "2026-12-29", completed = true),
            StudentTask("t_dec29", "Day 1 checklist", dueDate = "2026-12-29", priority = TaskPriority.NORMAL),
            StudentTask("t_trail", "Jan assignment", dueDate = "2027-01-04", priority = TaskPriority.HIGH),
        )
        val cancelOnJan4 = ScheduleOverride(
            id = "ov_c",
            type = OverrideType.CANCEL,
            subjectId = "sub_os",
            originalDate = "2027-01-04",
            originalPeriodId = PeriodId.P2,
            originalSlotCode = "A1",
        )
        val extraOnChristmas = ScheduleOverride(
            id = "ov_x",
            type = OverrideType.EXTRA,
            subjectId = "sub_dbms",
            newDate = "2026-12-25",
            newPeriodId = PeriodId.P3,
        )

        val cells = TimetableEngine.buildMonthGridCells(
            yearMonth = YearMonth.of(2026, 12),
            tasks = decTasks,
            subjects = sampleSubjects,
            overrides = listOf(cancelOnJan4, extraOnChristmas),
            calendarOverrides = emptyList(),
            respectAcademicCalendar = true,
            today = LocalDate.of(2026, 12, 30),
        )

        assertEquals(42, cells.size)
        // First cell is Mon 2026-11-30 (leading prev-month, overdue relative to Dec 30)
        assertEquals("2026-11-30", cells.first().dateIso)
        assertEquals(30, cells.first().dayOfMonth)
        assertFalse(cells.first().inCurrentMonth)
        assertEquals(1, cells.first().openTaskCount)
        assertTrue(cells.first().hasHighPriorityTask)
        assertTrue(cells.first().hasOverdueTask)
        assertEquals(0, cells.first().classCount)

        // Christmas holiday (Dec 25): 0 regular classes, 1 extra class
        val dec25 = cells.first { it.dateIso == "2026-12-25" }
        assertTrue(dec25.inCurrentMonth)
        assertEquals(AcademicDayKind.HOLIDAY, dec25.academicDay.kind)
        assertEquals(1, dec25.classCount)

        // Dec 29 (Tue, Day 1): 1 open task (completed task ignored), overdue relative to Dec 30, 2 regular classes (A1? No Tue has B1, check exact)
        val dec29 = cells.first { it.dateIso == "2026-12-29" }
        assertEquals(1, dec29.openTaskCount)
        assertFalse(dec29.hasHighPriorityTask)
        assertTrue(dec29.hasOverdueTask)
        val expectedDec29Classes = TimetableEngine.resolveSessionsForDate("2026-12-29", sampleSubjects, listOf(cancelOnJan4, extraOnChristmas), emptyList())
            .count { it.state != SessionState.CANCELED }
        assertEquals(expectedDec29Classes, dec29.classCount)

        // Trailing Jan 4 (Mon): inCurrentMonth=false, 1 high-priority non-overdue task, regular classes minus 1 cancel
        val jan4 = cells.first { it.dateIso == "2027-01-04" }
        assertFalse(jan4.inCurrentMonth)
        assertEquals(1, jan4.openTaskCount)
        assertTrue(jan4.hasHighPriorityTask)
        assertFalse(jan4.hasOverdueTask)
        val expectedJan4Classes = TimetableEngine.resolveSessionsForDate("2027-01-04", sampleSubjects, listOf(cancelOnJan4, extraOnChristmas), emptyList())
            .count { it.state != SessionState.CANCELED }
        assertEquals(expectedJan4Classes, jan4.classCount)

        // Also check a month starting on Monday (Feb 2027) still returns 42 cells
        val febCells = TimetableEngine.buildMonthGridCells(
            yearMonth = YearMonth.of(2027, 2),
            tasks = emptyList(),
            subjects = sampleSubjects,
            overrides = emptyList(),
            today = LocalDate.of(2027, 2, 10),
        )
        assertEquals(42, febCells.size)
        assertEquals("2027-02-01", febCells.first().dateIso)
        assertTrue(febCells.first().inCurrentMonth)
        assertEquals("2027-03-14", febCells.last().dateIso)
        assertFalse(febCells.last().inCurrentMonth)
    }

    @Test
    fun simulateAttendanceWhatIf_computesProjectionsMarginsAndClampsNegatives() {
        val current = SubjectAttendanceStats(
            subjectId = "sub_os",
            present = 8,
            absent = 2,
            notTaken = 0,
            canceled = 0,
            conducted = 10,
            percentage = 80.0,
            target = 80,
            health = AttendanceHealth.BORDERLINE,
            canMiss = 0,
            mustAttend = 0,
        )

        // Miss next 1 -> 8/11 = 72.7%, delta = -7.3, shortage, mustAttend = 4
        val miss1 = TimetableEngine.simulateAttendanceWhatIf(current, attendNext = 0, missNext = 1)
        assertEquals(8, miss1.simulatedPresent)
        assertEquals(3, miss1.simulatedAbsent)
        assertEquals(11, miss1.simulatedConducted)
        assertEquals(72.7, miss1.simulatedPercentage!!, 0.01)
        assertEquals(-7.3, miss1.deltaPercentage, 0.01)
        assertEquals(AttendanceHealth.SHORTAGE, miss1.health)
        assertEquals(0, miss1.canMiss)
        assertEquals(4, miss1.mustAttend)

        // Attend next 5 -> 13/15 = 86.7%, delta = +6.7, safe, canMiss = 1
        val attend5 = TimetableEngine.simulateAttendanceWhatIf(current, attendNext = 5, missNext = 0)
        assertEquals(86.7, attend5.simulatedPercentage!!, 0.01)
        assertEquals(6.7, attend5.deltaPercentage, 0.01)
        assertEquals(AttendanceHealth.SAFE, attend5.health)
        assertEquals(1, attend5.canMiss)
        assertEquals(0, attend5.mustAttend)

        // Negative inputs clamped to 0
        val clamped = TimetableEngine.simulateAttendanceWhatIf(current, attendNext = -3, missNext = -2)
        assertEquals(10, clamped.simulatedConducted)
        assertEquals(80.0, clamped.simulatedPercentage!!, 0.01)
        assertEquals(0.0, clamped.deltaPercentage, 0.01)

        // Starting from NO_DATA
        val emptyStats = SubjectAttendanceStats("sub_new", 0, 0, 0, 0, 0, null, 80, AttendanceHealth.NO_DATA, 0, 0)
        val stillEmpty = TimetableEngine.simulateAttendanceWhatIf(emptyStats, 0, 0)
        assertNull(stillEmpty.simulatedPercentage)
        assertEquals(AttendanceHealth.NO_DATA, stillEmpty.health)

        val firstAttend = TimetableEngine.simulateAttendanceWhatIf(emptyStats, 1, 0)
        assertEquals(100.0, firstAttend.simulatedPercentage!!, 0.01)
        assertEquals(100.0, firstAttend.deltaPercentage, 0.01)
        assertEquals(AttendanceHealth.SAFE, firstAttend.health)
    }

    @Test
    fun dayTimelineResolvesLabBlocksAndReusedPeriods() {
        val monday = "2027-01-04"
        val cancel = ScheduleOverride(
            id = "cancel", type = OverrideType.CANCEL, subjectId = "sub_dbms",
            originalDate = monday, originalPeriodId = PeriodId.P3, originalSlotCode = "B1",
        )
        val extra = ScheduleOverride(
            id = "extra", type = OverrideType.EXTRA, subjectId = "sub_os",
            newDate = monday, newPeriodId = PeriodId.P3,
        )
        val sessions = TimetableEngine.resolveSessionsForDate(monday, sampleSubjects, listOf(cancel), emptyList())
        val periods = periodOccupancy(sessions)
        assertEquals(setOf(PeriodId.P2, PeriodId.P7, PeriodId.P8, PeriodId.P9), periods.keys)
        assertEquals(periods[PeriodId.P7], periods[PeriodId.P8])
        assertEquals(periods[PeriodId.P7], periods[PeriodId.P9])
        val reused = TimetableEngine.resolveSessionsForDate(monday, sampleSubjects, listOf(cancel, extra), emptyList())
        assertEquals("extra", periodOccupancy(reused)[PeriodId.P3]?.override?.id)
    }

    @Test
    fun computeDaySummaryAndWeeklyLoad_aggregateSessionsLabsAndTasks() {
        val monday = "2027-01-04" // Mon: A1 (50m), B1 (50m), P1 lab (150m)
        val cancelDbms = ScheduleOverride(
            id = "ov_c_dbms",
            type = OverrideType.CANCEL,
            subjectId = "sub_dbms",
            originalDate = monday,
            originalPeriodId = PeriodId.P3,
            originalSlotCode = "B1",
        )
        val extraTue = ScheduleOverride(
            id = "ov_e_tue",
            type = OverrideType.EXTRA,
            subjectId = "sub_os",
            newDate = "2027-01-05",
            newPeriodId = PeriodId.P4,
        )
        val attMonOs = AttendanceRecord(
            id = TimetableEngine.buildAttendanceRecordId(monday, PeriodId.P2, "sub_os"),
            subjectId = "sub_os",
            date = monday,
            periodId = PeriodId.P2,
            slotCode = "A1",
            status = AttendanceStatus.PRESENT,
        )
        val tasks = listOf(
            StudentTask("t1", "Lab sheet", dueDate = monday, priority = TaskPriority.HIGH),
            StudentTask("t2", "Quiz prep", dueDate = monday, priority = TaskPriority.NORMAL),
            StudentTask("t3", "Done item", dueDate = monday, completed = true),
            StudentTask("t4", "Fri deadline", dueDate = "2027-01-08"),
            StudentTask("t5", "Next week", dueDate = "2027-01-12"),
        )

        val overrides = listOf(cancelDbms, extraTue)
        val monSessions = TimetableEngine.resolveSessionsForDate(monday, sampleSubjects, overrides, listOf(attMonOs))
        val daySummary = TimetableEngine.computeDaySummary(monday, monSessions, tasks)

        assertEquals(monday, daySummary.date)
        assertEquals(3, daySummary.totalClasses)
        assertEquals(2, daySummary.activeClasses)
        assertEquals(1, daySummary.canceledClasses)
        assertEquals(0, daySummary.extraClasses)
        assertEquals(1, daySummary.markedCount)
        assertEquals(2, daySummary.openTasksDue)
        assertEquals(1, daySummary.highPriorityTasksDue)
        assertEquals(200, daySummary.totalClassMinutes) // A1 (50) + P1 lab (150)

        val weekBundle = TimetableEngine.resolveWeekSessions(monday, sampleSubjects, overrides, listOf(attMonOs))
        val weekMap = weekBundle.days.associate { it.date to it.sessions }
        val load = TimetableEngine.computeWeeklyLoad(monday, weekMap, tasks)

        assertEquals(monday, load.mondayIso)
        assertEquals(1, load.labSessionCount)
        assertEquals(1, load.canceledCount)
        assertEquals(1, load.extraCount)
        assertEquals(3, load.tasksDueThisWeek) // t1, t2, t4 (excludes completed t3 & next-week t5)
        assertNotNull(load.busiestDayLabel)
        assertTrue(load.totalActiveSessions >= 6)
        assertTrue(load.totalClassMinutes >= 400)

        val emptyLoad = TimetableEngine.computeWeeklyLoad(monday, emptyMap(), emptyList())
        assertEquals(0, emptyLoad.totalActiveSessions)
        assertNull(emptyLoad.busiestDayLabel)
        assertEquals(0, emptyLoad.busiestDayCount)
    }

    @Test
    fun `semester projections and multi-day trip bunk planner calculate exact impact`() {
        val os = Subject("sub_os", "Operating Systems", slots = listOf("A1"), targetAttendance = 80)
        val dbms = Subject("sub_dbms", "DBMS", slots = listOf("B1"), targetAttendance = 80)
        val subjects = listOf(os, dbms)

        // Start with 8 present, 2 absent in OS (80%), and 10 present in DBMS (100%)
        val records = buildList {
            repeat(8) { i ->
                add(AttendanceRecord("p_os_$i", "sub_os", "2027-01-${(i + 1).toString().padStart(2, '0')}", PeriodId.P2, "A1", AttendanceStatus.PRESENT))
            }
            repeat(2) { i ->
                add(AttendanceRecord("a_os_$i", "sub_os", "2027-01-${(i + 10).toString().padStart(2, '0')}", PeriodId.P2, "A1", AttendanceStatus.ABSENT))
            }
            repeat(10) { i ->
                add(AttendanceRecord("p_db_$i", "sub_dbms", "2027-01-${(i + 1).toString().padStart(2, '0')}", PeriodId.P3, "B1", AttendanceStatus.PRESENT))
            }
        }

        val proj = TimetableEngine.computeSemesterProjections(
            subjects = subjects,
            attendanceRecords = records,
            overrides = emptyList(),
            fromDateIso = "2027-01-11",
        )
        val osProj = proj["sub_os"]!!
        assertTrue(osProj.remainingClasses > 20)
        assertTrue(osProj.isRecoverable)
        assertTrue((osProj.maxPossiblePercentage ?: 0.0) > 85.0)

        // Simulate missing Thu Jan 14 .. Fri Jan 15 (Jan 15 is Pongal Holiday -> only 1 instructional day!)
        val trip = TimetableEngine.simulateDateRangeBunk(
            startDateIso = "2027-01-14",
            endDateIso = "2027-01-15",
            subjects = subjects,
            attendanceRecords = records,
            overrides = emptyList(),
            todayIso = "2027-01-11",
        )
        assertEquals(1, trip.instructionalDaysInRange)
        assertTrue(trip.totalClassesMissed >= 1)
        val osImpact = trip.impactedSubjects.firstOrNull { it.subject.id == "sub_os" }
        if (osImpact != null) {
            assertEquals(AttendanceHealth.SHORTAGE, osImpact.projectedHealth)
            assertTrue(osImpact.isRecoverableAfterTrip)
        }
    }

    @Test
    fun `unmarked past sessions, slot exams, shared slots, and group free work accurately`() {
        val os = Subject("sub_os", "Operating Systems", slots = listOf("A1"))
        val cn = Subject("sub_cn", "Computer Networks", slots = listOf("C1"))
        val subjects = listOf(os, cn)

        val unmarked = TimetableEngine.findUnmarkedPastSessions(
            subjects = subjects,
            attendanceRecords = emptyList(),
            overrides = emptyList(),
            todayIso = "2027-01-06",
            nowMinutes = 18 * 60,
            lookbackDays = 5,
        )
        assertTrue(unmarked.isNotEmpty())

        val exams = listOf(
            ExamScheduleEntry("ex1", "A1", ExamKind.END_SEM, "2027-04-22", ExamSessionSlot.FN, "NLHC 101"),
            ExamScheduleEntry("ex2", "D1", ExamKind.END_SEM, "2027-04-24", ExamSessionSlot.AN),
        )
        val resolved = TimetableEngine.resolveExamsForSubjects(exams, subjects)
        assertEquals(2, resolved.size)
        assertEquals("Operating Systems", resolved[0].subject?.name)
        assertNull(resolved[1].subject)

        val f1 = FriendProfile("f1", "Rahul", courses = listOf(FriendCourse("OS", listOf("A1"))))
        val f2 = FriendProfile("f2", "Aditi", courses = listOf(FriendCourse("Algo", listOf("B1"))))
        assertEquals(listOf(f1), TimetableEngine.friendsSharingSlot("A1", listOf(f1, f2)))

        val groupFree = TimetableEngine.computeGroupFreeTogether(
            mondayIso = "2027-01-04",
            mySubjects = subjects,
            myOverrides = emptyList(),
            calendarOverrides = emptyList(),
            respectAcademicCalendar = true,
            selectedFriends = listOf(f1, f2),
        )
        assertEquals(5, groupFree.size)
        // Monday has A1 (P2), B1 (P3), C1 (P4) busy -> P1, P5, P7..P10 should be free for all 3
        val monFree = groupFree.first().freePeriods
        assertTrue(PeriodId.P1 in monFree)
        assertTrue(PeriodId.P2 !in monFree)
        assertTrue(PeriodId.P3 !in monFree)
        assertTrue(PeriodId.P4 !in monFree)
    }

    @Test
    fun `app updater markdown parser and ics exporter produce clean output`() {
        val notes = """
            ## What's New
            - **Faster updates** with automatic fallback
            - Clean `Slot 1` export
        """.trimIndent()
        val blocks = AppUpdater.parseReleaseNotes(notes)
        assertEquals(1, blocks.size)
        assertEquals("What's New", blocks[0].heading)
        assertEquals(listOf("Faster updates with automatic fallback", "Clean Slot 1 export"), blocks[0].items)
        assertEquals("2.0 MB/s", AppUpdater.formatSpeed(2L * 1024L * 1024L))

        val os = Subject("sub_os", "Operating Systems", slots = listOf("A1"))
        val ics = com.nitc.slotone.data.TimetableExporter.buildSemesterIcsContent(
            subjects = listOf(os),
            overrides = emptyList(),
            calendarOverrides = emptyList(),
            examSchedule = listOf(ExamScheduleEntry("ex1", "A1", ExamKind.END_SEM, "2027-04-22", ExamSessionSlot.FN, "NLHC 101")),
            respectAcademicCalendar = true,
            semesterName = "Winter 2026-27",
        )
        assertTrue(ics.contains("BEGIN:VCALENDAR"))
        assertTrue(ics.contains("END:VCALENDAR"))
        assertTrue(ics.contains("Operating Systems (A1)"))
        assertTrue(ics.contains("End Sem: Operating Systems"))
    }
}
