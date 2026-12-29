package com.nitc.slotone.model

import com.nitc.slotone.data.NitcSlots
import kotlinx.serialization.Serializable
import java.time.LocalDate

// The wire format deliberately cannot express attendance, instructors, tasks or private notes.
@Serializable
data class SharedSchedule(
    val courses: List<Course>,
    val changes: List<Change>,
    val days: List<Day>,
    val respectCalendar: Boolean,
) {
    @Serializable
    data class Course(
        val name: String,
        val slots: List<String>,
        val color: SubjectColorId,
        val starts: Map<String, String>,
    )

    @Serializable
    data class Change(
        val course: Int,
        val type: OverrideType,
        val date: String,
        val period: PeriodId,
        val slot: String,
    )

    @Serializable
    data class Day(val date: String, val kind: AcademicDayKind, val follows: WeekdayKey?)

    fun validated(): SharedSchedule = apply {
        require(courses.size <= 100 && changes.size <= 2000 && days.size <= 730)
        courses.forEach { course ->
            require(course.name.isNotBlank() && course.name.length <= 100)
            require(course.slots.size <= NitcSlots.SLOT_MAP.size && course.slots.all { it in NitcSlots.SLOT_MAP })
            require(course.starts.keys.all { it in course.slots })
            course.starts.values.forEach { LocalDate.parse(it) }
        }
        changes.forEach {
            require(it.course in courses.indices && it.slot.length <= 24)
            LocalDate.parse(it.date)
        }
        days.forEach { LocalDate.parse(it.date) }
    }

    fun subjects() = courses.mapIndexed { index, c ->
        Subject("shared_$index", c.name, slots = c.slots, color = c.color, slotEffectiveFrom = c.starts)
    }

    fun overrides() = changes.mapIndexed { index, c ->
        val base = ScheduleOverride("shared_change_$index", c.type, "shared_${c.course}")
        when (c.type) {
            OverrideType.CANCEL -> base.copy(originalDate = c.date, originalPeriodId = c.period, originalSlotCode = c.slot)
            OverrideType.EXTRA -> base.copy(newDate = c.date, newPeriodId = c.period)
        }
    }

    fun calendar() = days.map { AcademicCalendarOverride(it.date, it.kind, it.kind.label, it.follows) }

    companion object {
        fun from(snapshot: WorkspaceSnapshot): SharedSchedule {
            val indices = snapshot.subjects.mapIndexed { i, s -> s.id to i }.toMap()
            return SharedSchedule(
                courses = snapshot.subjects.map { Course(it.name, it.slots, it.color, it.slotEffectiveFrom) },
                changes = snapshot.overrides.mapNotNull { change ->
                    val index = indices[change.subjectId] ?: return@mapNotNull null
                    val cancel = change.type == OverrideType.CANCEL
                    val period = if (cancel) change.originalPeriodId else change.newPeriodId
                    Change(index, change.type, if (cancel) change.originalDate else change.newDate,
                        period ?: return@mapNotNull null, if (cancel) change.originalSlotCode else "")
                },
                days = snapshot.calendarOverrides.map { Day(it.date, it.kind, it.followsWeekday) },
                respectCalendar = snapshot.settings.respectAcademicCalendar,
            )
        }
    }
}
