@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.nitc.slotone.ui.sheets

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.nitc.slotone.background.DeviceUpdates
import com.nitc.slotone.engine.TaskTimes
import com.nitc.slotone.engine.TimetableEngine
import com.nitc.slotone.model.StudentTask
import com.nitc.slotone.model.Subject
import com.nitc.slotone.model.TaskCategory
import com.nitc.slotone.model.TaskPriority
import com.nitc.slotone.ui.components.SheetDragHandle
import com.nitc.slotone.ui.components.SheetHeaderBar
import com.nitc.slotone.ui.components.bounceClick
import com.nitc.slotone.ui.components.currentMinute
import com.nitc.slotone.ui.theme.SlotOneColors
import com.nitc.slotone.ui.theme.palette
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private val TIME_DISPLAY_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)

/**
 * Formats a task's due date (and optional time) into a concise human label such as:
 * "Today · 5:00 PM", "Tomorrow", "14 Mar", "Overdue · 12 Mar", or "Anytime".
 */
fun formatTaskDueMeta(task: StudentTask, today: LocalDate = LocalDate.now()): String {
    val dueIso = task.dueDate?.takeIf { it.isNotBlank() } ?: return "Anytime"
    val due = runCatching { LocalDate.parse(dueIso) }.getOrNull() ?: return "Anytime"
    val days = ChronoUnit.DAYS.between(today, due).toInt()
    val dateLabel = when {
        days < 0 && !task.completed -> "Overdue · ${TimetableEngine.formatShortDate(dueIso)}"
        days == 0 -> "Today"
        days == 1 -> "Tomorrow"
        else -> TimetableEngine.formatShortDate(dueIso)
    }
    val timeLabel = formatDueTimeDisplay(task.dueTime)
    return if (timeLabel != null) "$dateLabel · $timeLabel" else dateLabel
}

internal fun formatDueTimeDisplay(rawTime: String?): String? {
    val clean = rawTime?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val parsed = TaskTimes.parse(clean) ?: return clean
    return parsed.format(TIME_DISPLAY_FMT)
}

@Composable
fun TaskEditorSheet(
    editingTask: StudentTask?,
    subjects: List<Subject>,
    defaultDueDateIso: String? = null,
    initialTitle: String = "",
    onDismiss: () -> Unit,
    onSave: (
        id: String?,
        title: String,
        notes: String,
        dueDate: String?,
        dueTime: String?,
        reminderMinutesBefore: Int?,
        subjectId: String?,
        category: TaskCategory,
        priority: TaskPriority,
    ) -> Unit,
    onDelete: ((String) -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val now = currentMinute()
    val todayDate = remember(now.toLocalDate()) { now.toLocalDate() }
    val todayIso = remember(todayDate) { todayDate.toString() }
    val tomorrowIso = remember(todayDate) { todayDate.plusDays(1).toString() }
    val nextWeekIso = remember(todayDate) { todayDate.plusDays(7).toString() }
    val normalizedDefaultDate = defaultDueDateIso?.takeIf { it.isNotBlank() }

    val stateKey = remember(editingTask?.id, normalizedDefaultDate, initialTitle) {
        "${editingTask?.id ?: "new"}_${normalizedDefaultDate.orEmpty()}_$initialTitle"
    }

    var title by remember(stateKey) { mutableStateOf(editingTask?.title ?: initialTitle) }
    var notes by remember(stateKey) { mutableStateOf(editingTask?.notes.orEmpty()) }
    var dueDate by remember(stateKey) {
        mutableStateOf(if (editingTask != null) editingTask.dueDate else normalizedDefaultDate)
    }
    var dueTime by remember(stateKey) { mutableStateOf(editingTask?.dueTime.orEmpty()) }
    var reminder by remember(stateKey) { mutableStateOf(editingTask?.reminderMinutesBefore) }
    var subjectId by remember(stateKey) { mutableStateOf(editingTask?.subjectId) }
    var category by remember(stateKey) { mutableStateOf(editingTask?.category ?: TaskCategory.GENERAL) }
    var priority by remember(stateKey) { mutableStateOf(editingTask?.priority ?: TaskPriority.NORMAL) }
    var datePickerOpen by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    val context = LocalContext.current
    var notificationsAllowed by remember { mutableStateOf(DeviceUpdates.canNotify(context)) }
    var preciseAlarms by remember { mutableStateOf(DeviceUpdates.precise(context)) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notificationsAllowed = DeviceUpdates.canNotify(context)
    }
    LifecycleResumeEffect(context) {
        notificationsAllowed = DeviceUpdates.canNotify(context)
        preciseAlarms = DeviceUpdates.precise(context)
        onPauseOrDispose { }
    }

    val parsedTime = TaskTimes.parse(dueTime)
    val alarmTime = reminder?.let { TaskTimes.deadline(dueDate, dueTime)?.minusMinutes(it.toLong()) }
    val isReminderInPast = alarmTime != null && !alarmTime.isAfter(now) && (
        editingTask == null ||
            editingTask.dueDate != dueDate ||
            editingTask.dueTime != dueTime ||
            editingTask.reminderMinutesBefore != reminder
        )
    val canSave = title.isNotBlank() && !isReminderInPast

    val selectedPresetDate = normalizedDefaultDate?.takeIf {
        it != todayIso && it != tomorrowIso && it != nextWeekIso
    }

    val customPickedDate = dueDate?.takeIf {
        it != todayIso &&
            it != tomorrowIso &&
            it != nextWeekIso &&
            it != selectedPresetDate
    }

    val inputColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = SlotOneColors.Surface,
        unfocusedContainerColor = SlotOneColors.Surface,
        focusedBorderColor = SlotOneColors.InkPrimary,
        unfocusedBorderColor = SlotOneColors.HairlineStrong,
        focusedTextColor = SlotOneColors.InkPrimary,
        unfocusedTextColor = SlotOneColors.InkPrimary,
        focusedPlaceholderColor = SlotOneColors.InkSubtle,
        unfocusedPlaceholderColor = SlotOneColors.InkSubtle,
        cursorColor = SlotOneColors.InkPrimary,
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SlotOneColors.SurfaceElevated,
        scrimColor = SlotOneColors.SheetScrim,
        dragHandle = { SheetDragHandle() },
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SheetHeaderBar(
                title = if (editingTask != null) "Edit task" else "New task",
                onClose = onDismiss,
            )

            // Title input
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                TaskSectionLabel("Title")
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(120) },
                    placeholder = {
                        Text(
                            text = "OS Lab Report, Mid-Sem revision…",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    },
                    textStyle = MaterialTheme.typography.bodyMedium,
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = inputColors,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // Notes input
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                TaskSectionLabel("Notes (optional)")
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(300) },
                    placeholder = {
                        Text(
                            text = "Links, chapters, submission details…",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    },
                    textStyle = MaterialTheme.typography.bodyMedium,
                    maxLines = 3,
                    shape = RoundedCornerShape(10.dp),
                    colors = inputColors,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            HorizontalDivider(thickness = 1.dp, color = SlotOneColors.Hairline)

            // Due date, time & reminder
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TaskSectionLabel("Due date")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    EditorChoiceOption(
                        label = "Today",
                        selected = dueDate == todayIso,
                        onClick = { dueDate = todayIso },
                    )
                    EditorChoiceOption(
                        label = "Tomorrow",
                        selected = dueDate == tomorrowIso,
                        onClick = { dueDate = tomorrowIso },
                    )
                    if (selectedPresetDate != null) {
                        EditorChoiceOption(
                            label = TimetableEngine.formatShortDate(selectedPresetDate),
                            selected = dueDate == selectedPresetDate,
                            onClick = { dueDate = selectedPresetDate },
                        )
                    }
                    EditorChoiceOption(
                        label = "Next week",
                        selected = dueDate == nextWeekIso,
                        onClick = { dueDate = nextWeekIso },
                    )
                    EditorChoiceOption(
                        label = "Anytime",
                        selected = dueDate == null,
                        onClick = {
                            dueDate = null
                            dueTime = ""
                            reminder = null
                        },
                    )
                    EditorChoiceOption(
                        label = if (customPickedDate != null) TimetableEngine.formatShortDate(customPickedDate) else "Pick date",
                        selected = customPickedDate != null,
                        onClick = { datePickerOpen = true },
                    )
                }

                if (dueDate != null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val timeChipText = formatDueTimeDisplay(dueTime) ?: "Set time"
                        EditorChoiceOption(
                            label = timeChipText,
                            selected = dueTime.isNotBlank(),
                            onClick = { showTimePicker = true },
                        )
                        if (dueTime.isNotBlank()) {
                            EditorChoiceOption(
                                label = "Clear time",
                                selected = false,
                                onClick = {
                                    dueTime = ""
                                    reminder = null
                                },
                            )
                        }
                    }

                    if (parsedTime != null && editingTask?.completed != true) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            TaskSectionLabel("Reminder")
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                listOf(
                                    null to "Off",
                                    0 to "At deadline",
                                    15 to "15m early",
                                    60 to "1h early",
                                ).forEach { (mins, label) ->
                                    EditorChoiceOption(
                                        label = label,
                                        selected = reminder == mins,
                                        onClick = {
                                            reminder = mins
                                            if (mins != null && !notificationsAllowed && Build.VERSION.SDK_INT >= 33) {
                                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            }
                                        },
                                    )
                                }
                            }
                            when {
                                isReminderInPast -> TaskWarningStrip(
                                    accentColor = SlotOneColors.Danger,
                                    backgroundColor = SlotOneColors.DangerSoft,
                                    text = "Choose a future deadline or earlier reminder offset.",
                                )
                                reminder != null && !notificationsAllowed -> TaskWarningStrip(
                                    accentColor = SlotOneColors.Danger,
                                    backgroundColor = SlotOneColors.DangerSoft,
                                    text = "Notifications are off. Tap to enable task reminders.",
                                    onClick = {
                                        context.startActivity(
                                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                                        )
                                    },
                                )
                                reminder != null && !preciseAlarms && Build.VERSION.SDK_INT >= 31 -> TaskWarningStrip(
                                    accentColor = SlotOneColors.Accent,
                                    backgroundColor = SlotOneColors.AccentSoft,
                                    text = "Reminders may be delayed. Tap to allow exact alarms.",
                                    onClick = {
                                        val intent = Intent(
                                            Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                            Uri.parse("package:${context.packageName}"),
                                        )
                                        try {
                                            context.startActivity(intent)
                                        } catch (_: ActivityNotFoundException) {
                                            context.startActivity(Intent(Settings.ACTION_SETTINGS))
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 1.dp, color = SlotOneColors.Hairline)

            // Course Link (full legible course names)
            if (subjects.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TaskSectionLabel("Course")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        EditorChoiceOption(
                            label = "None",
                            selected = subjectId == null,
                            onClick = { subjectId = null },
                        )
                        subjects.forEach { sub ->
                            EditorChoiceOption(
                                label = sub.name,
                                selected = subjectId == sub.id,
                                dotColor = sub.color.palette().accent,
                                onClick = { subjectId = sub.id },
                            )
                        }
                    }
                }
            }

            // Category
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TaskSectionLabel("Category")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    TaskCategory.entries.forEach { cat ->
                        EditorChoiceOption(
                            label = cat.label,
                            selected = category == cat,
                            onClick = { category = cat },
                        )
                    }
                }
            }

            // Priority
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TaskSectionLabel("Priority")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    EditorChoiceOption(
                        label = "Normal",
                        selected = priority == TaskPriority.NORMAL,
                        minHeight = 44.dp,
                        modifier = Modifier.weight(1f),
                        onClick = { priority = TaskPriority.NORMAL },
                    )
                    EditorChoiceOption(
                        label = "High priority",
                        selected = priority == TaskPriority.HIGH,
                        selectedBg = SlotOneColors.DangerButton,
                        selectedFg = SlotOneColors.OnDangerButton,
                        minHeight = 44.dp,
                        modifier = Modifier.weight(1f),
                        onClick = { priority = TaskPriority.HIGH },
                    )
                }
            }

            HorizontalDivider(thickness = 1.dp, color = SlotOneColors.Hairline)

            // Footer Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (editingTask != null && onDelete != null) {
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .bounceClick(haptic = true, onClick = { onDelete(editingTask.id) }),
                        shape = RoundedCornerShape(10.dp),
                        color = Color.Transparent,
                        tonalElevation = 0.dp,
                        border = BorderStroke(1.dp, SlotOneColors.DangerBorder),
                    ) {
                        Box(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete task",
                                tint = SlotOneColors.Danger,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .bounceClick(enabled = canSave, haptic = true) {
                            onSave(
                                editingTask?.id,
                                title.trim(),
                                notes.trim(),
                                dueDate,
                                dueTime.takeIf { it.isNotBlank() },
                                reminder,
                                subjectId,
                                category,
                                priority,
                            )
                        },
                    shape = RoundedCornerShape(10.dp),
                    color = if (canSave) SlotOneColors.Action else SlotOneColors.SurfaceMuted,
                    tonalElevation = 0.dp,
                    border = if (!canSave) BorderStroke(1.dp, SlotOneColors.Hairline) else null,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (editingTask != null) "Save changes" else "Add task",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (canSave) SlotOneColors.OnAction else SlotOneColors.InkSubtle,
                        )
                    }
                }
            }
        }
    }

    if (showTimePicker) {
        val initialTime = parsedTime ?: LocalTime.now().plusHours(1).withMinute(0)
        val picker = rememberTimePickerState(initialTime.hour, initialTime.minute, is24Hour = false)
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            containerColor = SlotOneColors.SurfaceElevated,
            title = {
                Text(
                    text = "Deadline time",
                    fontWeight = FontWeight.Bold,
                    color = SlotOneColors.InkPrimary,
                )
            },
            text = {
                TimeInput(
                    state = picker,
                    colors = TimePickerDefaults.colors(
                        containerColor = SlotOneColors.SurfaceElevated,
                        timeSelectorSelectedContainerColor = SlotOneColors.SurfaceMuted,
                        timeSelectorUnselectedContainerColor = SlotOneColors.Surface,
                        timeSelectorSelectedContentColor = SlotOneColors.InkPrimary,
                        timeSelectorUnselectedContentColor = SlotOneColors.InkSecondary,
                        periodSelectorBorderColor = SlotOneColors.HairlineStrong,
                        periodSelectorSelectedContainerColor = SlotOneColors.Action,
                        periodSelectorUnselectedContainerColor = SlotOneColors.Surface,
                        periodSelectorSelectedContentColor = SlotOneColors.OnAction,
                        periodSelectorUnselectedContentColor = SlotOneColors.InkSecondary,
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        dueTime = LocalTime.of(picker.hour, picker.minute).toString()
                        showTimePicker = false
                    },
                ) {
                    Text("Set time", fontWeight = FontWeight.Bold, color = SlotOneColors.InkPrimary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text("Cancel", color = SlotOneColors.InkSecondary)
                }
            },
        )
    }

    if (datePickerOpen) {
        val initialMillis = remember(dueDate, todayIso) {
            runCatching {
                LocalDate.parse(dueDate ?: todayIso)
                    .atStartOfDay(ZoneOffset.UTC)
                    .toInstant()
                    .toEpochMilli()
            }.getOrNull()
        }
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        val pickerColors = DatePickerDefaults.colors(
            containerColor = SlotOneColors.SurfaceElevated,
            titleContentColor = SlotOneColors.InkMuted,
            headlineContentColor = SlotOneColors.InkPrimary,
            weekdayContentColor = SlotOneColors.InkMuted,
            subheadContentColor = SlotOneColors.InkSecondary,
            navigationContentColor = SlotOneColors.InkPrimary,
            yearContentColor = SlotOneColors.InkPrimary,
            currentYearContentColor = SlotOneColors.InkPrimary,
            selectedYearContentColor = SlotOneColors.OnAction,
            selectedYearContainerColor = SlotOneColors.Action,
            dayContentColor = SlotOneColors.InkPrimary,
            disabledDayContentColor = SlotOneColors.InkSubtle,
            selectedDayContentColor = SlotOneColors.OnAction,
            selectedDayContainerColor = SlotOneColors.Action,
            todayContentColor = SlotOneColors.Accent,
            todayDateBorderColor = SlotOneColors.Accent,
        )
        DatePickerDialog(
            onDismissRequest = { datePickerOpen = false },
            colors = pickerColors,
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            dueDate = Instant.ofEpochMilli(millis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                                .toString()
                        }
                        datePickerOpen = false
                    },
                ) {
                    Text("Select", fontWeight = FontWeight.Bold, color = SlotOneColors.InkPrimary)
                }
            },
            dismissButton = {
                TextButton(onClick = { datePickerOpen = false }) {
                    Text("Cancel", color = SlotOneColors.InkSecondary)
                }
            },
        ) {
            DatePicker(state = pickerState, colors = pickerColors)
        }
    }
}

@Composable
private fun TaskSectionLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        color = SlotOneColors.InkMuted,
        modifier = modifier,
    )
}

@Composable
private fun TaskWarningStrip(
    accentColor: Color,
    backgroundColor: Color,
    text: String,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.heightIn(min = 48.dp) else Modifier)
            .clip(RoundedCornerShape(topEnd = 8.dp, bottomEnd = 8.dp))
            .background(backgroundColor)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .height(IntrinsicSize.Min),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .background(accentColor),
        )
        Text(
            text = text,
            fontSize = 12.5.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.Medium,
            color = accentColor,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp, vertical = 9.dp),
        )
    }
}

@Composable
private fun EditorChoiceOption(
    label: String,
    selected: Boolean,
    dotColor: Color? = null,
    selectedBg: Color = SlotOneColors.Action,
    selectedFg: Color = SlotOneColors.OnAction,
    minHeight: Dp = 40.dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val bg by animateColorAsState(
        if (selected) selectedBg else Color.Transparent,
        label = "editorChoiceBg",
    )
    val fg by animateColorAsState(
        if (selected) selectedFg else SlotOneColors.InkPrimary,
        label = "editorChoiceFg",
    )

    Surface(
        modifier = modifier
            .heightIn(min = minHeight)
            .bounceClick(haptic = true, onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        color = bg,
        tonalElevation = 0.dp,
        border = if (!selected) BorderStroke(1.dp, SlotOneColors.HairlineStrong) else null,
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = minHeight)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (dotColor != null) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (selected) selectedFg else dotColor),
                )
                Spacer(modifier = Modifier.width(7.dp))
            }
            Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
