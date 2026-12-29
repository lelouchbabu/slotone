package com.nitc.slotone.engine

import com.nitc.slotone.model.StudentTask
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object TaskTimes {
    private val formats = listOf("H:mm", "h:mm a", "h a", "ha", "h:mma").map {
        DateTimeFormatter.ofPattern(it, Locale.US)
    }

    fun parse(value: String?): LocalTime? {
        val text = value?.trim()?.uppercase(Locale.US) ?: return null
        return formats.firstNotNullOfOrNull { runCatching { LocalTime.parse(text, it) }.getOrNull() }
    }

    fun deadline(date: String?, time: String?): LocalDateTime? {
        val day = date?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return null
        return day.atTime(parse(time) ?: LocalTime.MAX)
    }

    fun reminderAt(task: StudentTask, zone: ZoneId = ZoneId.systemDefault()): Long? {
        val before = task.reminderMinutesBefore ?: return null
        if (task.completed || before < 0 || parse(task.dueTime) == null) return null
        return deadline(task.dueDate, task.dueTime)?.atZone(zone)?.minusMinutes(before.toLong())
            ?.toInstant()?.toEpochMilli()
    }
}
