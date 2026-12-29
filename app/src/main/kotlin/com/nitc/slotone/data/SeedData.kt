package com.nitc.slotone.data

import com.nitc.slotone.engine.TimetableEngine
import com.nitc.slotone.model.AttendanceRecord
import com.nitc.slotone.model.AttendanceStatus
import com.nitc.slotone.model.NotificationChangeType
import com.nitc.slotone.model.OverrideType
import com.nitc.slotone.model.PeriodId
import com.nitc.slotone.model.ScheduleNotification
import com.nitc.slotone.model.ScheduleOverride
import com.nitc.slotone.model.Subject
import com.nitc.slotone.model.SubjectColorId
import com.nitc.slotone.model.UserSettings
import com.nitc.slotone.model.WorkspaceSnapshot
import java.time.Instant
import java.time.LocalDate

object SeedData {

    fun createInitialWorkspace(referenceDate: LocalDate = LocalDate.now()): WorkspaceSnapshot {
        // Anchor sample overrides on the current week if it's inside Winter 2026-27,
        // otherwise anchor on the first full instructional week (Jan 4, 2027)
        val refIso = referenceDate.toString()
        val anchorIso = if (refIso in NitcAcademicCalendar.FIRST_INSTRUCTIONAL_DATE..NitcAcademicCalendar.LAST_INSTRUCTIONAL_DATE) {
            refIso
        } else {
            "2027-01-05"
        }
        val mondayIso = TimetableEngine.getMondayOfWeek(anchorIso)
        val tueIso = TimetableEngine.addDaysIso(mondayIso, 1)
        val thuIso = TimetableEngine.addDaysIso(mondayIso, 3)

        // Ensure sample overrides land on actual instructional days
        val cancelDate = if (NitcAcademicCalendar.resolveDay(tueIso).hasRegularClasses) {
            tueIso
        } else {
            "2027-01-05"
        }
        val extraDate = if (NitcAcademicCalendar.resolveDay(thuIso).hasRegularClasses) {
            thuIso
        } else {
            "2027-01-07"
        }

        val nowIso = Instant.now().toString()

        val subjects = listOf(
            Subject(
                id = "sub_cs3001",
                name = "Operating Systems",
                instructor = "Dr. Priya Nair",
                slots = listOf("A1", "A1+"),
                color = SubjectColorId.COBALT,
                targetAttendance = 80,
                createdAt = nowIso,
            ),
            Subject(
                id = "sub_cs3002",
                name = "Database Management Systems",
                instructor = "Dr. Arun Menon",
                slots = listOf("B1"),
                color = SubjectColorId.ORANGE,
                targetAttendance = 80,
                createdAt = nowIso,
            ),
            Subject(
                id = "sub_cs3003",
                name = "Computer Networks",
                instructor = "Dr. Rajeshwari S",
                slots = listOf("C1", "C1+"),
                color = SubjectColorId.AMBER,
                targetAttendance = 80,
                createdAt = nowIso,
            ),
            Subject(
                id = "sub_cs3004",
                name = "Software Engineering",
                instructor = "Prof. Vivek Krishnan",
                slots = listOf("D1"),
                color = SubjectColorId.ROSE,
                targetAttendance = 80,
                createdAt = nowIso,
            ),
            Subject(
                id = "sub_ma3001",
                name = "Linear Algebra & Optimization",
                instructor = "Dr. Meera Jose",
                slots = listOf("F"),
                color = SubjectColorId.INDIGO,
                targetAttendance = 80,
                createdAt = nowIso,
            ),
            Subject(
                id = "sub_cs3091",
                name = "OS & Networks Lab",
                instructor = "Prof. Deepa K",
                slots = listOf("P1"),
                color = SubjectColorId.EMERALD,
                targetAttendance = 80,
                createdAt = nowIso,
            ),
        )

        val overrides = listOf(
            ScheduleOverride(
                id = "ov_seed_cancel_tue",
                type = OverrideType.CANCEL,
                subjectId = "sub_cs3002",
                originalDate = cancelDate,
                originalPeriodId = PeriodId.P2,
                originalSlotCode = "B1",
                reason = "Faculty attending IEEE workshop",
                createdAt = nowIso,
            ),
            ScheduleOverride(
                id = "ov_seed_extra_thu",
                type = OverrideType.EXTRA,
                subjectId = "sub_cs3004",
                newDate = extraDate,
                newPeriodId = PeriodId.P9,
                reason = "Course orientation & lab setup",
                createdAt = nowIso,
            ),
        )

        fun makeRec(
            date: String,
            periodId: PeriodId,
            subjectId: String,
            slotCode: String,
            status: AttendanceStatus,
            note: String = "",
        ) = AttendanceRecord(
            id = TimetableEngine.buildAttendanceRecordId(date, periodId, subjectId),
            subjectId = subjectId,
            date = date,
            periodId = periodId,
            slotCode = slotCode,
            status = status,
            note = note,
            updatedAt = nowIso,
        )

        val attendance = listOf(
            // Operating Systems (7/8 = 87.5% Safe)
            makeRec("2026-12-30", PeriodId.P5, "sub_cs3001", "A1+", AttendanceStatus.PRESENT),
            makeRec("2026-12-31", PeriodId.P4, "sub_cs3001", "A1", AttendanceStatus.PRESENT),
            makeRec("2027-01-01", PeriodId.P3, "sub_cs3001", "A1", AttendanceStatus.PRESENT),
            makeRec("2027-01-04", PeriodId.P2, "sub_cs3001", "A1", AttendanceStatus.ABSENT, "Medical rest"),
            makeRec("2027-01-06", PeriodId.P5, "sub_cs3001", "A1+", AttendanceStatus.PRESENT),
            makeRec("2027-01-07", PeriodId.P4, "sub_cs3001", "A1", AttendanceStatus.PRESENT),
            makeRec("2027-01-08", PeriodId.P3, "sub_cs3001", "A1", AttendanceStatus.PRESENT),
            makeRec("2027-01-11", PeriodId.P2, "sub_cs3001", "A1", AttendanceStatus.PRESENT),

            // DBMS (4/6 = 66.7% Shortage -> Attend next 4)
            makeRec("2026-12-29", PeriodId.P2, "sub_cs3002", "B1", AttendanceStatus.PRESENT),
            makeRec("2027-01-01", PeriodId.P4, "sub_cs3002", "B1", AttendanceStatus.ABSENT),
            makeRec("2027-01-04", PeriodId.P3, "sub_cs3002", "B1", AttendanceStatus.PRESENT),
            makeRec("2027-01-05", PeriodId.P2, "sub_cs3002", "B1", AttendanceStatus.ABSENT),
            makeRec("2027-01-08", PeriodId.P4, "sub_cs3002", "B1", AttendanceStatus.PRESENT),
            makeRec("2027-01-11", PeriodId.P3, "sub_cs3002", "B1", AttendanceStatus.PRESENT),

            // Computer Networks (6/7 = 85.7% + 1 Not Taken)
            makeRec("2026-12-29", PeriodId.P3, "sub_cs3003", "C1", AttendanceStatus.PRESENT),
            makeRec("2026-12-30", PeriodId.P2, "sub_cs3003", "C1", AttendanceStatus.PRESENT),
            makeRec("2027-01-01", PeriodId.P5, "sub_cs3003", "C1+", AttendanceStatus.NOT_TAKEN, "Syllabus intro"),
            makeRec("2027-01-04", PeriodId.P4, "sub_cs3003", "C1", AttendanceStatus.PRESENT),
            makeRec("2027-01-05", PeriodId.P3, "sub_cs3003", "C1", AttendanceStatus.ABSENT),
            makeRec("2027-01-06", PeriodId.P2, "sub_cs3003", "C1", AttendanceStatus.PRESENT),
            makeRec("2027-01-08", PeriodId.P5, "sub_cs3003", "C1+", AttendanceStatus.PRESENT),
            makeRec("2027-01-11", PeriodId.P4, "sub_cs3003", "C1", AttendanceStatus.PRESENT),

            // Software Engineering (5/6 = 83.3% Borderline)
            makeRec("2026-12-29", PeriodId.P4, "sub_cs3004", "D1", AttendanceStatus.PRESENT),
            makeRec("2026-12-30", PeriodId.P3, "sub_cs3004", "D1", AttendanceStatus.PRESENT),
            makeRec("2026-12-31", PeriodId.P2, "sub_cs3004", "D1", AttendanceStatus.PRESENT),
            makeRec("2027-01-05", PeriodId.P4, "sub_cs3004", "D1", AttendanceStatus.PRESENT),
            makeRec("2027-01-06", PeriodId.P3, "sub_cs3004", "D1", AttendanceStatus.ABSENT),
            makeRec("2027-01-07", PeriodId.P2, "sub_cs3004", "D1", AttendanceStatus.PRESENT),

            // Linear Algebra (5/6 = 83.3% Borderline)
            makeRec("2026-12-29", PeriodId.P10, "sub_ma3001", "F", AttendanceStatus.PRESENT),
            makeRec("2026-12-31", PeriodId.P1, "sub_ma3001", "F", AttendanceStatus.PRESENT),
            makeRec("2027-01-04", PeriodId.P1, "sub_ma3001", "F", AttendanceStatus.ABSENT),
            makeRec("2027-01-05", PeriodId.P10, "sub_ma3001", "F", AttendanceStatus.PRESENT),
            makeRec("2027-01-07", PeriodId.P1, "sub_ma3001", "F", AttendanceStatus.PRESENT),
            makeRec("2027-01-11", PeriodId.P1, "sub_ma3001", "F", AttendanceStatus.PRESENT),

            // OS & Networks Lab (2/2 = 100% Safe)
            makeRec("2027-01-04", PeriodId.P7, "sub_cs3091", "P1", AttendanceStatus.PRESENT),
            makeRec("2027-01-11", PeriodId.P7, "sub_cs3091", "P1", AttendanceStatus.PRESENT),
        )

        val notifications = listOf(
            ScheduleNotification(
                id = "notif_seed_cal",
                title = "Winter 2026–27 Calendar Active",
                body = "65 instructional days, NITC holidays, Mid/End-Sem windows & Friday-timetable swaps (Mar 29 & Apr 20) loaded.",
                changeType = NotificationChangeType.CALENDAR,
                read = false,
                createdAt = nowIso,
            ),
            ScheduleNotification(
                id = "notif_seed_1",
                title = "Class Canceled · Database Management Systems",
                body = "Slot B1 on ${TimetableEngine.formatDayAndTime(cancelDate, PeriodId.P2)} canceled — Faculty attending IEEE workshop.",
                changeType = NotificationChangeType.CANCEL,
                read = false,
                createdAt = nowIso,
            ),
            ScheduleNotification(
                id = "notif_seed_2",
                title = "Extra Class · Software Engineering",
                body = "Added on ${TimetableEngine.formatDayAndTime(extraDate, PeriodId.P9)} — Course orientation & lab setup.",
                changeType = NotificationChangeType.EXTRA,
                read = false,
                createdAt = nowIso,
            ),
        )

        return WorkspaceSnapshot(
            version = 2,
            settings = UserSettings(),
            subjects = subjects,
            overrides = overrides,
            attendance = attendance,
            notifications = notifications,
            calendarOverrides = emptyList(),
        )
    }
}
