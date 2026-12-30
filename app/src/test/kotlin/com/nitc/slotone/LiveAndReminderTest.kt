package com.nitc.slotone

import com.nitc.slotone.background.HomeWidgets
import com.nitc.slotone.data.FriendQrCodec
import com.nitc.slotone.engine.TaskTimes
import com.nitc.slotone.engine.TimetableEngine
import com.nitc.slotone.model.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class LiveAndReminderTest {
    private val db = Subject("privateId", "Databases", "Private instructor", listOf("B1"))
    private val day = "2026-12-29"
    private val cancel = ScheduleOverride("cancel", OverrideType.CANCEL, db.id, day, PeriodId.P2, "B1", reason = "Private reason")
    private val extra = ScheduleOverride("extra", OverrideType.EXTRA, db.id, newDate = "2027-01-02", newPeriodId = PeriodId.P7)
    private val task = StudentTask("id", "Private task", dueDate = day, dueTime = "00:05", reminderMinutesBefore = 15)
    private val workspace = WorkspaceSnapshot(
        subjects = listOf(db), overrides = listOf(cancel, extra), tasks = listOf(task),
        calendarOverrides = listOf(AcademicCalendarOverride("2026-12-30", AcademicDayKind.HOLIDAY, "Private title")),
        attendance = listOf(AttendanceRecord("id", db.id, day, PeriodId.P2, "B1", AttendanceStatus.ABSENT, "Private note")),
    )

    @Test fun liveCopyReflectsCancellationExtraAndRestoration() {
        val raw = Json.encodeToString(SharedSchedule.from(workspace))
        assertFalse(raw.contains("private", ignoreCase = true))
        assertFalse(raw.contains("ABSENT"))
        val copy = Json.decodeFromString<SharedSchedule>(raw).validated()
        fun sessions(date: String, changes: List<ScheduleOverride>) = TimetableEngine.resolveSessionsForDate(
            date, copy.subjects(), changes, emptyList(), copy.calendar(), copy.respectCalendar,
        )
        assertEquals(SessionState.CANCELED, sessions(day, copy.overrides()).single().state)
        assertEquals(SessionState.EXTRA, sessions(extra.newDate, copy.overrides()).single().state)
        assertEquals(SessionState.SCHEDULED, sessions(day, emptyList()).single().state)
        assertTrue(sessions("2026-12-30", copy.overrides()).isEmpty())
        assertTrue(sessions(extra.newDate, emptyList()).isEmpty())
    }

    @Test fun liveCopyCarriesStartDatesAndRejectsDanglingChanges() {
        val copy = SharedSchedule.from(workspace.copy(subjects = listOf(db.copy(slotEffectiveFrom = mapOf("B1" to "2027-01-05")))))
        assertEquals("2027-01-05", copy.subjects().single().slotEffectiveFrom["B1"])
        assertThrows(IllegalArgumentException::class.java) { copy.copy(courses = emptyList()).validated() }
    }

    @Test fun legacyAndLiveCodesRemainDistinct() {
        fun roundTrip(key: String?) = FriendQrCodec.decodeFriendPayload(
            FriendQrCodec.encodeMySchedule("id", "Name", "", listOf(db), key),
        )
        assertNull(roundTrip(null).getOrThrow().shareKey)
        assertEquals("a".repeat(32), roundTrip("a".repeat(32)).getOrThrow().shareKey)
        assertTrue(roundTrip("../anything").isFailure)
    }

    @Test fun oldWorkspacesAreSilentAndFollowSystem() {
        val previous = Json.decodeFromString<WorkspaceSnapshot>("""{"version":3,"tasks":[{"id":"1","title":"Report"}]}""")
        assertEquals(ThemeMode.SYSTEM, previous.settings.themeMode)
        assertNull(TaskTimes.reminderAt(previous.tasks.single()))
    }

    @Test fun reminderFollowsLocalTimeAcrossMidnightAndCompletion() {
        val zone = ZoneId.of("Asia/Kolkata")
        val expected = LocalDateTime.parse("2026-12-28T23:50").atZone(zone).toInstant().toEpochMilli()
        assertEquals(expected, TaskTimes.reminderAt(task, zone))
        assertEquals(expected + 900000, TaskTimes.reminderAt(task.copy(reminderMinutesBefore = 0), zone))
        assertNull(TaskTimes.reminderAt(task.copy(completed = true)))
        assertNull(TaskTimes.reminderAt(task.copy(dueTime = "bad time")))
        assertNull(TaskTimes.reminderAt(task.copy(dueDate = null)))
        assertEquals(LocalTime.of(17, 0), TaskTimes.parse("5 pm"))
    }

    @Test fun widgetsExcludeCanceledFinishedAndCompletedItems() {
        val now = LocalDateTime.parse("2026-12-29T09:10")
        assertEquals("No more classes", HomeWidgets.content(workspace, false, now).title)
        assertEquals(db.name, HomeWidgets.content(workspace.copy(overrides = emptyList()), false, now).title)
        assertEquals("No more classes", HomeWidgets.content(workspace.copy(overrides = emptyList()), false, now.plusHours(1)).title)
        assertEquals(task.title, HomeWidgets.content(workspace, true, now).title)
        assertEquals("All clear", HomeWidgets.content(workspace.copy(tasks = listOf(task.copy(completed = true))), true, now).title)
    }

    @Test fun widgetModelsShowOnlyActionableItems() {
        val now = LocalDateTime.parse("2026-12-29T09:10")
        assertNull(HomeWidgets.buildTodayModel(workspace, now).hero)
        val live = HomeWidgets.buildTodayModel(workspace.copy(overrides = emptyList()), now).hero!!
        assertEquals(db.name, live.title)
        assertTrue(live.isLive)
        assertEquals(20, live.progressPercent)
        assertNull(HomeWidgets.buildAttendanceModel(WorkspaceSnapshot()).rawPercentage)
        val done = workspace.copy(tasks = listOf(task.copy(completed = true)))
        assertTrue(HomeWidgets.buildTasksModel(done, now).rows.isEmpty())
        val days = HomeWidgets.buildCalendarModel(done, now).weekDays
        assertEquals(7, days.size)
        assertEquals("2026-12-29", days.single { it.isToday }.dateIso)
        assertTrue(days.none { it.hasTasks })
    }
}
