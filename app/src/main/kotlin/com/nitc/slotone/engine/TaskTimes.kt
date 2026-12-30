package com.nitc.slotone.engine

import com.nitc.slotone.model.StudentTask
import com.nitc.slotone.model.TaskBuckets
import com.nitc.slotone.model.TaskPriority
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

    /**
     * Pre-indexes dated tasks by their YYYY-MM-DD [StudentTask.dueDate] so calendar cells
     * and daily strips never scan the full task list per cell.
     */
    fun tasksByDateMap(tasks: List<StudentTask>): Map<String, List<StudentTask>> {
        if (tasks.isEmpty()) return emptyMap()
        val grouped = LinkedHashMap<String, MutableList<StudentTask>>()
        for (task in tasks) {
            val date = task.dueDate?.takeIf { it.isNotBlank() } ?: continue
            grouped.getOrPut(date) { mutableListOf() }.add(task)
        }
        val comparator = compareBy<StudentTask>(
            { it.completed },
            { if (it.priority == TaskPriority.HIGH) 0 else 1 },
            { parse(it.dueTime) ?: LocalTime.MAX },
        ).thenByDescending { it.createdAt }
        grouped.values.forEach { it.sortWith(comparator) }
        return grouped
    }

    /**
     * Partitions tasks into Overdue, Today, Upcoming, Anytime (undated), and Completed buckets
     * relative to [now].
     */
    fun bucketTasks(
        tasks: List<StudentTask>,
        now: LocalDateTime = LocalDateTime.now(),
    ): TaskBuckets {
        val today = now.toLocalDate()
        val overdue = mutableListOf<StudentTask>()
        val dueToday = mutableListOf<StudentTask>()
        val upcoming = mutableListOf<StudentTask>()
        val anytime = mutableListOf<StudentTask>()
        val completed = mutableListOf<StudentTask>()

        for (task in tasks) {
            if (task.completed) {
                completed += task
                continue
            }
            val dueDay = task.dueDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            if (dueDay == null) {
                anytime += task
                continue
            }
            val dl = deadline(task.dueDate, task.dueTime)
            when {
                dueDay.isBefore(today) -> overdue += task
                dueDay.isEqual(today) -> {
                    if (dl != null && dl.isBefore(now)) {
                        overdue += task
                    } else {
                        dueToday += task
                    }
                }
                else -> upcoming += task
            }
        }

        val dueOrder = compareBy<StudentTask>(
            { deadline(it.dueDate, it.dueTime) ?: LocalDateTime.MAX },
            { if (it.priority == TaskPriority.HIGH) 0 else 1 },
        ).thenByDescending { it.createdAt }

        val todayOrder = compareBy<StudentTask>(
            { if (it.priority == TaskPriority.HIGH) 0 else 1 },
            { parse(it.dueTime) ?: LocalTime.MAX },
        ).thenByDescending { it.createdAt }

        val anytimeOrder = compareBy<StudentTask>(
            { if (it.priority == TaskPriority.HIGH) 0 else 1 },
        ).thenByDescending { it.createdAt }

        val completedOrder = compareByDescending<StudentTask> {
            it.completedAt?.ifBlank { null } ?: it.createdAt
        }

        overdue.sortWith(dueOrder)
        dueToday.sortWith(todayOrder)
        upcoming.sortWith(dueOrder)
        anytime.sortWith(anytimeOrder)
        completed.sortWith(completedOrder)

        return TaskBuckets(
            overdue = overdue,
            today = dueToday,
            upcoming = upcoming,
            anytime = anytime,
            completed = completed,
        )
    }
}
