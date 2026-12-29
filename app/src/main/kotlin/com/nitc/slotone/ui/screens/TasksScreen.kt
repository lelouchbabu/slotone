@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.nitc.slotone.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nitc.slotone.data.NitcSlots
import com.nitc.slotone.engine.TimetableEngine
import com.nitc.slotone.engine.TaskTimes
import com.nitc.slotone.background.DeviceUpdates
import android.os.Build
import android.provider.Settings
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import java.time.LocalTime
import com.nitc.slotone.model.StudentTask
import com.nitc.slotone.model.Subject
import com.nitc.slotone.model.TaskCategory
import com.nitc.slotone.model.TaskPriority
import com.nitc.slotone.ui.components.StatusPill
import com.nitc.slotone.ui.components.SurfaceCard
import com.nitc.slotone.ui.theme.SlotOneColors
import com.nitc.slotone.ui.theme.palette
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

private enum class TaskFilter(val label: String) {
    ALL("All"),
    DEADLINES("Deadlines"),
    ANYTIME("Anytime"),
    DONE("Done"),
}

/**
 * Minimal, Things-3 inspired Tasks & Deadlines hub.
 * Supports both dated deadlines (with NITC course links & countdowns)
 * and instant undated "Anytime" tasks with 1-second quick add.
 */
@Composable
fun TasksScreen(
    tasks: List<StudentTask>,
    subjects: List<Subject>,
    onQuickAddTask: (String) -> Unit,
    onSaveTask: (
        id: String?,
        title: String,
        notes: String,
        dueDate: String?,
        dueTime: String?,
        subjectId: String?,
        category: TaskCategory,
        priority: TaskPriority,
        reminderMinutesBefore: Int?,
    ) -> Unit,
    onToggleTask: (String) -> Unit,
    onDeleteTask: (String) -> Unit,
    onClearCompleted: () -> Unit,
) {
    val clock = com.nitc.slotone.ui.components.currentMinute()
    val todayIso = clock.toLocalDate().toString()
    val todayDate = remember(todayIso) { LocalDate.parse(todayIso) }
    val subjectById = remember(subjects) { subjects.associateBy { it.id } }

    var quickTitle by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(TaskFilter.ALL) }
    var completedExpanded by remember { mutableStateOf(false) }

    var editorOpen by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<StudentTask?>(null) }

    val openTasks = remember(tasks) { tasks.filter { !it.completed } }
    val completedTasks = remember(tasks) {
        tasks.filter { it.completed }.sortedByDescending { it.completedAt ?: it.createdAt }
    }

    val overdueTasks = remember(openTasks, clock) {
        openTasks
            .filter { TaskTimes.deadline(it.dueDate, it.dueTime)?.isBefore(clock) == true }
            .sortedWith(compareBy<StudentTask> { TaskTimes.deadline(it.dueDate, it.dueTime) }.thenByDescending { it.priority == TaskPriority.HIGH })
    }
    val upcomingDated = remember(openTasks, clock) {
        openTasks
            .filter { TaskTimes.deadline(it.dueDate, it.dueTime)?.isBefore(clock) == false }
            .sortedWith(compareBy<StudentTask> { TaskTimes.deadline(it.dueDate, it.dueTime) }.thenByDescending { it.priority == TaskPriority.HIGH })
    }
    val anytimeTasks = remember(openTasks) {
        openTasks
            .filter { it.dueDate == null }
            .sortedWith(compareByDescending<StudentTask> { it.priority == TaskPriority.HIGH }.thenByDescending { it.createdAt })
    }

    val submitQuickAdd = {
        if (quickTitle.isNotBlank()) {
            onQuickAddTask(quickTitle)
            quickTitle = ""
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 106.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // 1. Editorial Header
        item(key = "tasks_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (openTasks.isEmpty()) {
                            "ALL CLEAR"
                        } else {
                            "${openTasks.size} OPEN" + if (overdueTasks.isNotEmpty()) " · ${overdueTasks.size} OVERDUE" else ""
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.7.sp,
                        color = if (overdueTasks.isNotEmpty()) SlotOneColors.Danger else SlotOneColors.InkMuted,
                    )
                    Text(
                        text = "Tasks",
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.8).sp,
                        color = SlotOneColors.InkPrimary,
                    )
                }

                Surface(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable {
                            editingTask = null
                            editorOpen = true
                        },
                    shape = CircleShape,
                    color = SlotOneColors.Action,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Add, "New detailed task", tint = SlotOneColors.OnAction, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }

        // 2. Instant 1-Second Quick-Add Bar (No Deadline Required!)
        item(key = "quick_add") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = SlotOneColors.Surface,
                border = BorderStroke(0.75.dp, SlotOneColors.Hairline),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = SlotOneColors.InkMuted,
                        modifier = Modifier.size(18.dp),
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        if (quickTitle.isEmpty()) {
                            Text(
                                text = "Add a quick task…",
                                fontSize = 13.5.sp,
                                color = SlotOneColors.InkMuted,
                            )
                        }
                        BasicTextField(
                            value = quickTitle,
                            onValueChange = { quickTitle = it.take(120) },
                            singleLine = true,
                            textStyle = TextStyle(
                                fontSize = 13.5.sp,
                                color = SlotOneColors.InkPrimary,
                                fontWeight = FontWeight.Medium,
                            ),
                            cursorBrush = SolidColor(SlotOneColors.Accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { submitQuickAdd() }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                        )
                    }
                    if (quickTitle.isNotBlank()) {
                        Surface(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { submitQuickAdd() },
                            shape = CircleShape,
                            color = SlotOneColors.Action,
                        ) {
                            Text(
                                text = "Add",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SlotOneColors.OnAction,
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                            )
                        }
                    } else {
                        Surface(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    editingTask = null
                                    editorOpen = true
                                },
                            shape = CircleShape,
                            color = SlotOneColors.SurfaceMuted,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Rounded.CalendarToday, null, tint = SlotOneColors.InkSecondary, modifier = Modifier.size(12.dp))
                                Text("Deadline", fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = SlotOneColors.InkSecondary)
                            }
                        }
                    }
                }
            }
        }

        // 3. Minimal Filter Pills
        item(key = "filter_row") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                TaskFilter.entries.forEach { f ->
                    val count = when (f) {
                        TaskFilter.ALL -> openTasks.size
                        TaskFilter.DEADLINES -> overdueTasks.size + upcomingDated.size
                        TaskFilter.ANYTIME -> anytimeTasks.size
                        TaskFilter.DONE -> completedTasks.size
                    }
                    val active = filter == f
                    val bg by animateColorAsState(if (active) SlotOneColors.Action else SlotOneColors.Surface, label = "tfBg")
                    val fg by animateColorAsState(if (active) SlotOneColors.OnAction else SlotOneColors.InkSecondary, label = "tfFg")
                    Surface(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { filter = f },
                        shape = CircleShape,
                        color = bg,
                        border = BorderStroke(0.75.dp, if (active) SlotOneColors.Action else SlotOneColors.Hairline),
                    ) {
                        Text(
                            text = if (count > 0) "${f.label} · $count" else f.label,
                            fontSize = 12.5.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            color = fg,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                }
            }
        }

        // 4. Smart Grouped Task Sections
        val showOverdue = (filter == TaskFilter.ALL || filter == TaskFilter.DEADLINES) && overdueTasks.isNotEmpty()
        val showUpcoming = (filter == TaskFilter.ALL || filter == TaskFilter.DEADLINES) && upcomingDated.isNotEmpty()
        val showAnytime = (filter == TaskFilter.ALL || filter == TaskFilter.ANYTIME) && anytimeTasks.isNotEmpty()
        val showDoneOnly = filter == TaskFilter.DONE

        if (showOverdue) {
            item(key = "sec_overdue") {
                TaskSectionCard(
                    title = "Overdue",
                    titleColor = SlotOneColors.Danger,
                    tasks = overdueTasks,
                    todayDate = todayDate,
                    subjectById = subjectById,
                    onToggle = onToggleTask,
                    onTapTask = {
                        editingTask = it
                        editorOpen = true
                    },
                )
            }
        }

        if (showUpcoming) {
            item(key = "sec_upcoming") {
                TaskSectionCard(
                    title = "Upcoming",
                    titleColor = SlotOneColors.InkPrimary,
                    tasks = upcomingDated,
                    todayDate = todayDate,
                    subjectById = subjectById,
                    onToggle = onToggleTask,
                    onTapTask = {
                        editingTask = it
                        editorOpen = true
                    },
                )
            }
        }

        if (showAnytime) {
            item(key = "sec_anytime") {
                TaskSectionCard(
                    title = "Anytime",
                    titleColor = SlotOneColors.InkPrimary,
                    tasks = anytimeTasks,
                    todayDate = todayDate,
                    subjectById = subjectById,
                    onToggle = onToggleTask,
                    onTapTask = {
                        editingTask = it
                        editorOpen = true
                    },
                )
            }
        }

        // Empty State when current filter has 0 tasks
        val currentFilterEmpty = when (filter) {
            TaskFilter.ALL -> openTasks.isEmpty()
            TaskFilter.DEADLINES -> overdueTasks.isEmpty() && upcomingDated.isEmpty()
            TaskFilter.ANYTIME -> anytimeTasks.isEmpty()
            TaskFilter.DONE -> completedTasks.isEmpty()
        }
        if (currentFilterEmpty) {
            item(key = "empty_tasks") {
                SurfaceCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(SlotOneColors.SurfaceMuted),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.TaskAlt, null, tint = SlotOneColors.InkMuted, modifier = Modifier.size(22.dp))
                        }
                        Text(
                            text = when (filter) {
                                TaskFilter.DONE -> "No completed tasks yet"
                                TaskFilter.DEADLINES -> "No upcoming deadlines"
                                TaskFilter.ANYTIME -> "No anytime tasks"
                                TaskFilter.ALL -> "Nothing on your plate"
                            },
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = SlotOneColors.InkPrimary,
                        )
                        Text(
                            text = "Add a quick task or tap + to set a deadline and reminder.",
                            fontSize = 12.5.sp,
                            color = SlotOneColors.InkSecondary,
                            lineHeight = 18.sp,
                        )
                    }
                }
            }
        }

        // Completed Section (always collapsible on ALL, expanded on DONE)
        if (completedTasks.isNotEmpty() && (filter == TaskFilter.ALL || showDoneOnly)) {
            item(key = "sec_completed") {
                val expanded = showDoneOnly || completedExpanded
                SurfaceCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { if (!showDoneOnly) completedExpanded = !completedExpanded }
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "Completed (${completedTasks.size})",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SlotOneColors.InkSecondary,
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "Clear",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SlotOneColors.Danger,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { onClearCompleted() }
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                            if (!showDoneOnly) {
                                Icon(
                                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = "Toggle completed",
                                    tint = SlotOneColors.InkMuted,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = expanded) {
                        Column {
                            HorizontalDivider(thickness = 0.6.dp, color = SlotOneColors.Hairline)
                            completedTasks.forEachIndexed { idx, task ->
                                TaskItemRow(
                                    task = task,
                                    todayDate = todayDate,
                                    subject = task.subjectId?.let { subjectById[it] },
                                    onToggle = { onToggleTask(task.id) },
                                    onClick = {
                                        editingTask = task
                                        editorOpen = true
                                    },
                                )
                                if (idx < completedTasks.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 16.dp),
                                        thickness = 0.5.dp,
                                        color = SlotOneColors.Hairline,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (editorOpen) {
        TaskEditorSheet(
            editingTask = editingTask,
            subjects = subjects,
            todayDate = todayDate,
            onDismiss = { editorOpen = false },
            onSave = { id, title, notes, dueDate, dueTime, subjectId, category, priority, reminder ->
                onSaveTask(id, title, notes, dueDate, dueTime, subjectId, category, priority, reminder)
                editorOpen = false
            },
            onDelete = { id ->
                onDeleteTask(id)
                editorOpen = false
            },
        )
    }
}

@Composable
private fun TaskSectionCard(
    title: String,
    titleColor: Color,
    tasks: List<StudentTask>,
    todayDate: LocalDate,
    subjectById: Map<String, Subject>,
    onToggle: (String) -> Unit,
    onTapTask: (StudentTask) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            color = titleColor,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
        SurfaceCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
            tasks.forEachIndexed { idx, task ->
                TaskItemRow(
                    task = task,
                    todayDate = todayDate,
                    subject = task.subjectId?.let { subjectById[it] },
                    onToggle = { onToggle(task.id) },
                    onClick = { onTapTask(task) },
                )
                if (idx < tasks.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        thickness = 0.5.dp,
                        color = SlotOneColors.Hairline,
                    )
                }
            }
        }
    }
}

@Composable
private fun TaskItemRow(
    task: StudentTask,
    todayDate: LocalDate,
    subject: Subject?,
    onToggle: () -> Unit,
    onClick: () -> Unit,
) {
    val dueMeta = formatTaskDueMeta(task.dueDate, todayDate)
    val pal = subject?.color?.palette()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Minimal 1-Tap Check Circle
        Box(
            modifier = Modifier
                .padding(top = 1.dp)
                .size(22.dp)
                .clip(CircleShape)
                .background(if (task.completed) SlotOneColors.SafeButton else Color.Transparent)
                .border(
                    width = 1.6.dp,
                    color = when {
                        task.completed -> SlotOneColors.Safe
                        task.priority == TaskPriority.HIGH -> SlotOneColors.Warning
                        else -> SlotOneColors.HairlineStrong
                    },
                    shape = CircleShape,
                )
                .clickable(onClick = onToggle),
            contentAlignment = Alignment.Center,
        ) {
            if (task.completed) {
                Icon(Icons.Rounded.Check, "Done", tint = Color.White, modifier = Modifier.size(14.dp))
            }
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = task.title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (task.completed) SlotOneColors.InkMuted else SlotOneColors.InkPrimary,
                    textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (!task.completed && task.priority == TaskPriority.HIGH) {
                    Icon(
                        imageVector = Icons.Rounded.Flag,
                        contentDescription = "Important",
                        tint = SlotOneColors.Warning,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }

            if (task.notes.isNotBlank()) {
                Text(
                    text = task.notes,
                    fontSize = 12.sp,
                    color = SlotOneColors.InkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            val hasMeta = dueMeta != null || subject != null || task.category != TaskCategory.GENERAL
            if (hasMeta) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (dueMeta != null) {
                        val label = if (!task.dueTime.isNullOrBlank()) "${dueMeta.label} · ${task.dueTime}" else dueMeta.label
                        StatusPill(
                            text = label,
                            bg = if (task.completed) SlotOneColors.SurfaceMuted else dueMeta.bg,
                            fg = if (task.completed) SlotOneColors.InkMuted else dueMeta.fg,
                            mono = true,
                        )
                    }
                    if (task.reminderMinutesBefore != null && !task.completed) {
                        StatusPill(if (task.reminderMinutesBefore == 0) "At deadline" else "${task.reminderMinutesBefore}m before",
                            SlotOneColors.AccentSoft, SlotOneColors.Accent)
                    }
                    if (subject != null && pal != null) {
                        StatusPill(
                            text = NitcSlots.getShortSubjectLabel(subject.name),
                            bg = pal.fill,
                            fg = pal.onFill,
                        )
                    }
                    if (task.category != TaskCategory.GENERAL) {
                        StatusPill(
                            text = task.category.label,
                            bg = SlotOneColors.SurfaceMuted,
                            fg = SlotOneColors.InkSecondary,
                        )
                    }
                }
            }
        }
    }
}

data class TaskDueDisplay(
    val label: String,
    val bg: Color,
    val fg: Color,
)

@Composable
fun formatTaskDueMeta(dueDateIso: String?, todayDate: LocalDate): TaskDueDisplay? {
    if (dueDateIso.isNullOrBlank()) return null
    val due = runCatching { LocalDate.parse(dueDateIso) }.getOrNull() ?: return null
    val days = ChronoUnit.DAYS.between(todayDate, due).toInt()
    return when {
        days < -1 -> TaskDueDisplay("${-days}d overdue", SlotOneColors.DangerSoft, SlotOneColors.Danger)
        days == -1 -> TaskDueDisplay("Yesterday", SlotOneColors.DangerSoft, SlotOneColors.Danger)
        days == 0 -> TaskDueDisplay("Today", SlotOneColors.AccentSoft, SlotOneColors.Accent)
        days == 1 -> TaskDueDisplay("Tomorrow", SlotOneColors.WarningSoft, SlotOneColors.Warning)
        days in 2..6 -> TaskDueDisplay("In ${days}d", SlotOneColors.SurfaceMuted, SlotOneColors.InkSecondary)
        else -> TaskDueDisplay(TimetableEngine.formatShortDate(dueDateIso), SlotOneColors.SurfaceMuted, SlotOneColors.InkSecondary)
    }
}

@Composable
private fun TaskEditorSheet(
    editingTask: StudentTask?,
    subjects: List<Subject>,
    todayDate: LocalDate,
    onDismiss: () -> Unit,
    onSave: (
        id: String?,
        title: String,
        notes: String,
        dueDate: String?,
        dueTime: String?,
        subjectId: String?,
        category: TaskCategory,
        priority: TaskPriority,
        reminderMinutesBefore: Int?,
    ) -> Unit,
    onDelete: (String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember(editingTask?.id) { mutableStateOf(editingTask?.title.orEmpty()) }
    var notes by remember(editingTask?.id) { mutableStateOf(editingTask?.notes.orEmpty()) }
    var dueDate by remember(editingTask?.id) { mutableStateOf(editingTask?.dueDate) }
    var dueTime by remember(editingTask?.id) { mutableStateOf(editingTask?.dueTime.orEmpty()) }
    var subjectId by remember(editingTask?.id) { mutableStateOf(editingTask?.subjectId) }
    var category by remember(editingTask?.id) { mutableStateOf(editingTask?.category ?: TaskCategory.GENERAL) }
    var priority by remember(editingTask?.id) { mutableStateOf(editingTask?.priority ?: TaskPriority.NORMAL) }
    var datePickerOpen by remember { mutableStateOf(false) }
    var reminder by remember { mutableStateOf(editingTask?.reminderMinutesBefore) }
    val context = LocalContext.current
    var notifications by remember { mutableStateOf(DeviceUpdates.canNotify(context)) }
    var precise by remember { mutableStateOf(DeviceUpdates.precise(context)) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notifications = DeviceUpdates.canNotify(context)
    }
    LifecycleResumeEffect(context) {
        notifications = DeviceUpdates.canNotify(context)
        precise = DeviceUpdates.precise(context)
        onPauseOrDispose { }
    }
    var showTime by remember { mutableStateOf(false) }
    val time = TaskTimes.parse(dueTime)
    val now = com.nitc.slotone.ui.components.currentMinute()
    val alarm = reminder?.let { TaskTimes.deadline(dueDate, dueTime)?.minusMinutes(it.toLong()) }
    val past = alarm != null && !alarm.isAfter(now) &&
        (editingTask?.dueDate != dueDate || editingTask?.dueTime != dueTime || editingTask.reminderMinutesBefore != reminder)
    val valid = title.isNotBlank() && !past
    if (showTime) {
        val initial = time ?: LocalTime.now().plusHours(1)
        val picker = androidx.compose.material3.rememberTimePickerState(initial.hour, initial.minute, true)
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showTime = false },
            title = { Text("Deadline time") },
            text = { androidx.compose.material3.TimeInput(state = picker) },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    dueTime = LocalTime.of(picker.hour, picker.minute).toString()
                    showTime = false
                }) { Text("Set time") }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showTime = false }) { Text("Cancel") }
            },
        )
    }

    val todayIso = todayDate.toString()
    val tomorrowIso = todayDate.plusDays(1).toString()
    val nextWeekIso = todayDate.plusDays(7).toString()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SlotOneColors.Surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(15.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (editingTask != null) "Edit Task" else "New Task",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = SlotOneColors.InkPrimary,
                )
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(SlotOneColors.SurfaceMuted)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Close, "Close", tint = SlotOneColors.InkSecondary, modifier = Modifier.size(18.dp))
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(120) },
                label = { Text("What needs to get done?", fontSize = 12.sp) },
                placeholder = { Text("e.g. OS Lab Report, Prepare Mid-Sem...", fontSize = 13.sp, color = SlotOneColors.InkMuted) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = SlotOneColors.Surface,
                    unfocusedContainerColor = SlotOneColors.SurfaceMuted,
                    focusedBorderColor = SlotOneColors.Accent,
                    unfocusedBorderColor = SlotOneColors.Hairline,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it.take(300) },
                label = { Text("Notes (optional)", fontSize = 12.sp) },
                placeholder = { Text("Links, chapters, submission details...", fontSize = 13.sp, color = SlotOneColors.InkMuted) },
                maxLines = 3,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = SlotOneColors.Surface,
                    unfocusedContainerColor = SlotOneColors.SurfaceMuted,
                    focusedBorderColor = SlotOneColors.Accent,
                    unfocusedBorderColor = SlotOneColors.Hairline,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            // Optional Deadline Picker Row
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Deadline (Optional)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = SlotOneColors.InkSecondary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    ChoiceChipPill("No deadline", dueDate == null) { dueDate = null; dueTime = ""; reminder = null }
                    ChoiceChipPill("Today", dueDate == todayIso) { dueDate = todayIso }
                    ChoiceChipPill("Tomorrow", dueDate == tomorrowIso) { dueDate = tomorrowIso }
                    ChoiceChipPill("Next week", dueDate == nextWeekIso) { dueDate = nextWeekIso }
                    val isCustomDate = dueDate != null && dueDate != todayIso && dueDate != tomorrowIso && dueDate != nextWeekIso
                    ChoiceChipPill(
                        label = if (isCustomDate) TimetableEngine.formatShortDate(dueDate!!) else "Pick date",
                        selected = isCustomDate,
                    ) { datePickerOpen = true }
                }

                if (dueDate != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChoiceChipPill(if (dueTime.isBlank()) "Set time" else dueTime, dueTime.isNotBlank()) {
                            showTime = true
                        }
                        if (dueTime.isNotBlank()) {
                            ChoiceChipPill("Clear time", false) { dueTime = ""; reminder = null }
                        }
                    }
                    if (time != null && editingTask?.completed != true) {
                        Text("Remind me", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = SlotOneColors.InkSecondary)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(null to "Off", 0 to "At deadline", 15 to "15 min early", 60 to "1 hour early").forEach { (mins, label) ->
                                ChoiceChipPill(label, reminder == mins) {
                                    reminder = mins
                                    if (mins != null && !notifications && Build.VERSION.SDK_INT >= 33) {
                                        permission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                }
                            }
                        }
                        when {
                            past -> Text("Choose a future reminder time.", color = SlotOneColors.Danger, fontSize = 13.sp)
                            reminder != null && !notifications -> Text(
                                "Notifications are off. Tap to allow task reminders.", color = SlotOneColors.Danger, fontSize = 13.sp,
                                modifier = Modifier.clickable {
                                    context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                                }.padding(vertical = 6.dp),
                            )
                            reminder != null && !precise && Build.VERSION.SDK_INT >= 31 -> Text(
                                "Reminders may be delayed. Tap to allow precise alarms.", color = SlotOneColors.Accent, fontSize = 13.sp,
                                modifier = Modifier.clickable {
                                    val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                        android.net.Uri.parse("package:${context.packageName}"))
                                    try {
                                        context.startActivity(intent)
                                    } catch (_: android.content.ActivityNotFoundException) {
                                        context.startActivity(Intent(Settings.ACTION_SETTINGS))
                                    }
                                }.padding(vertical = 6.dp),
                            )
                        }
                    }
                }
            }

            // Optional Course Link
            if (subjects.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Course (Optional)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = SlotOneColors.InkSecondary)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        ChoiceChipPill("None", subjectId == null) { subjectId = null }
                        subjects.forEach { sub ->
                            ChoiceChipPill(
                                label = NitcSlots.getShortSubjectLabel(sub.name),
                                selected = subjectId == sub.id,
                                dotColor = sub.color.palette().accent,
                            ) { subjectId = sub.id }
                        }
                    }
                }
            }

            // Category & Priority
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Category", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = SlotOneColors.InkSecondary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    TaskCategory.entries.forEach { cat ->
                        ChoiceChipPill(cat.label, category == cat) { category = cat }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ChoiceChipPill(
                    label = "Normal priority",
                    selected = priority == TaskPriority.NORMAL,
                    modifier = Modifier.weight(1f),
                ) { priority = TaskPriority.NORMAL }
                ChoiceChipPill(
                    label = "Important",
                    selected = priority == TaskPriority.HIGH,
                    dotColor = SlotOneColors.Warning,
                    modifier = Modifier.weight(1f),
                ) { priority = TaskPriority.HIGH }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (editingTask != null) {
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(15.dp))
                            .clickable { onDelete(editingTask.id) },
                        shape = RoundedCornerShape(15.dp),
                        color = SlotOneColors.DangerSoft,
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, "Delete task", tint = SlotOneColors.Danger, modifier = Modifier.size(19.dp))
                        }
                    }
                }

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(15.dp))
                        .clickable(enabled = valid) {
                            onSave(
                                editingTask?.id,
                                title,
                                notes,
                                dueDate,
                                dueTime.takeIf { it.isNotBlank() },
                                subjectId,
                                category,
                                priority,
                                reminder,
                            )
                        },
                    shape = RoundedCornerShape(15.dp),
                    color = if (valid) SlotOneColors.Action else SlotOneColors.SurfaceMuted,
                ) {
                    Box(modifier = Modifier.padding(vertical = 13.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = if (editingTask != null) "Save Task" else "Add Task",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (valid) SlotOneColors.OnAction else SlotOneColors.InkMuted,
                        )
                    }
                }
            }
        }
    }

    if (datePickerOpen) {
        val initialMillis = remember(dueDate) {
            runCatching {
                LocalDate.parse(dueDate ?: todayIso).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            }.getOrNull()
        }
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { datePickerOpen = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            dueDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toString()
                        }
                        datePickerOpen = false
                    },
                ) {
                    Text("Select", fontWeight = FontWeight.Bold, color = SlotOneColors.Accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { datePickerOpen = false }) {
                    Text("Cancel", color = SlotOneColors.InkSecondary)
                }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
private fun ChoiceChipPill(
    label: String,
    selected: Boolean,
    dotColor: Color? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = if (selected) SlotOneColors.Selection else SlotOneColors.SurfaceMuted,
        border = if (selected && SlotOneColors.dark) BorderStroke(1.dp, SlotOneColors.InkMuted) else null,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (dotColor != null) {
                Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(dotColor))
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) Color.White else SlotOneColors.InkSecondary,
                maxLines = 1,
            )
        }
    }
}
