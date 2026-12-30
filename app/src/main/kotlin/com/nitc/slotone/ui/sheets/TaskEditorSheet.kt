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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.nitc.slotone.background.DeviceUpdates
import com.nitc.slotone.data.NitcSlots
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
        unfocusedContainerColor = SlotOneColors.SurfaceMuted,
        focusedBorderColor = SlotOneColors.Accent,
        unfocusedBorderColor = Color.Transparent,
        focusedTextColor = SlotOneColors.InkPrimary,
        unfocusedTextColor = SlotOneColors.InkPrimary,
        focusedLabelColor = SlotOneColors.Accent,
        unfocusedLabelColor = SlotOneColors.InkSecondary,
        focusedPlaceholderColor = SlotOneColors.InkSubtle,
        unfocusedPlaceholderColor = SlotOneColors.InkSubtle,
        cursorColor = SlotOneColors.Accent,
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SlotOneColors.SurfaceElevated,
        scrimColor = SlotOneColors.SheetScrim,
        dragHandle = { SheetDragHandle() },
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
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SheetHeaderBar(
                title = if (editingTask != null) "Edit task" else "New task",
                onClose = onDismiss,
            )

            // Title input
            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(120) },
                label = { Text("What needs to get done?", fontSize = 12.sp) },
                placeholder = {
                    Text(
                        text = "e.g. OS Lab Report, Prepare Mid-Sem…",
                        fontSize = 13.sp,
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = inputColors,
                modifier = Modifier.fillMaxWidth(),
            )

            // Notes input
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it.take(300) },
                label = { Text("Notes (optional)", fontSize = 12.sp) },
                placeholder = {
                    Text(
                        text = "Links, chapters, submission details…",
                        fontSize = 13.sp,
                    )
                },
                maxLines = 3,
                shape = RoundedCornerShape(14.dp),
                colors = inputColors,
                modifier = Modifier.fillMaxWidth(),
            )

            // Schedule & Deadline section
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text(
                    text = "Due date",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = SlotOneColors.InkMuted,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    EditorChoicePill(
                        label = "Today",
                        selected = dueDate == todayIso,
                        onClick = { dueDate = todayIso },
                    )
                    EditorChoicePill(
                        label = "Tomorrow",
                        selected = dueDate == tomorrowIso,
                        onClick = { dueDate = tomorrowIso },
                    )
                    if (selectedPresetDate != null) {
                        EditorChoicePill(
                            label = TimetableEngine.formatShortDate(selectedPresetDate),
                            selected = dueDate == selectedPresetDate,
                            leadingIcon = Icons.Rounded.CalendarToday,
                            onClick = { dueDate = selectedPresetDate },
                        )
                    }
                    EditorChoicePill(
                        label = "Next Week",
                        selected = dueDate == nextWeekIso,
                        onClick = { dueDate = nextWeekIso },
                    )
                    EditorChoicePill(
                        label = "Anytime",
                        selected = dueDate == null,
                        onClick = {
                            dueDate = null
                            dueTime = ""
                            reminder = null
                        },
                    )
                    EditorChoicePill(
                        label = if (customPickedDate != null) TimetableEngine.formatShortDate(customPickedDate) else "Pick Date",
                        selected = customPickedDate != null,
                        leadingIcon = Icons.Rounded.CalendarToday,
                        onClick = { datePickerOpen = true },
                    )
                }

                // Optional Time & Reminder controls when dated
                if (dueDate != null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val timeChipText = formatDueTimeDisplay(dueTime) ?: "Set Time"
                        EditorChoicePill(
                            label = timeChipText,
                            selected = dueTime.isNotBlank(),
                            leadingIcon = Icons.Rounded.Schedule,
                            onClick = { showTimePicker = true },
                        )
                        if (dueTime.isNotBlank()) {
                            EditorChoicePill(
                                label = "Clear Time",
                                selected = false,
                                onClick = {
                                    dueTime = ""
                                    reminder = null
                                },
                            )
                        }
                    }

                    if (parsedTime != null && editingTask?.completed != true) {
                        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsActive,
                                    contentDescription = null,
                                    tint = SlotOneColors.Accent,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "Reminder",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp,
                                    color = SlotOneColors.InkMuted,
                                )
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                verticalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                listOf(
                                    null to "Off",
                                    0 to "At deadline",
                                    15 to "15m early",
                                    60 to "1h early",
                                ).forEach { (mins, label) ->
                                    EditorChoicePill(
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
                                isReminderInPast -> Text(
                                    text = "Choose a future deadline or earlier reminder offset.",
                                    color = SlotOneColors.Danger,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                                reminder != null && !notificationsAllowed -> Text(
                                    text = "Notifications are off. Tap to enable task reminders.",
                                    color = SlotOneColors.Danger,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            context.startActivity(
                                                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                                            )
                                        }
                                        .padding(vertical = 4.dp),
                                )
                                reminder != null && !preciseAlarms && Build.VERSION.SDK_INT >= 31 -> Text(
                                    text = "Reminders may be delayed. Tap to allow exact alarms.",
                                    color = SlotOneColors.Accent,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            val intent = Intent(
                                                Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                                Uri.parse("package:${context.packageName}"),
                                            )
                                            try {
                                                context.startActivity(intent)
                                            } catch (_: ActivityNotFoundException) {
                                                context.startActivity(Intent(Settings.ACTION_SETTINGS))
                                            }
                                        }
                                        .padding(vertical = 4.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Optional Course Link
            if (subjects.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Course",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        color = SlotOneColors.InkMuted,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        EditorChoicePill(
                            label = "None",
                            selected = subjectId == null,
                            onClick = { subjectId = null },
                        )
                        subjects.forEach { sub ->
                            EditorChoicePill(
                                label = NitcSlots.getShortSubjectLabel(sub.name),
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
                Text(
                    text = "Category",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = SlotOneColors.InkMuted,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    TaskCategory.entries.forEach { cat ->
                        EditorChoicePill(
                            label = cat.label,
                            selected = category == cat,
                            onClick = { category = cat },
                        )
                    }
                }
            }

            // Priority
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                EditorChoicePill(
                    label = "Normal",
                    selected = priority == TaskPriority.NORMAL,
                    modifier = Modifier.weight(1f),
                    onClick = { priority = TaskPriority.NORMAL },
                )
                EditorChoicePill(
                    label = "High Priority",
                    selected = priority == TaskPriority.HIGH,
                    leadingIcon = Icons.Rounded.Flag,
                    iconTint = if (priority == TaskPriority.HIGH) SlotOneColors.OnDangerButton else SlotOneColors.Warning,
                    selectedBg = SlotOneColors.DangerButton,
                    selectedFg = SlotOneColors.OnDangerButton,
                    modifier = Modifier.weight(1f),
                    onClick = { priority = TaskPriority.HIGH },
                )
            }

            // Footer Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (editingTask != null && onDelete != null) {
                    Surface(
                        modifier = Modifier.bounceClick(haptic = true, onClick = { onDelete(editingTask.id) }),
                        shape = RoundedCornerShape(16.dp),
                        color = SlotOneColors.DangerSoft,
                        tonalElevation = 0.dp,
                        border = BorderStroke(0.85.dp, SlotOneColors.DangerBorder),
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 17.dp, vertical = 15.dp),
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
                    shape = RoundedCornerShape(16.dp),
                    color = if (canSave) SlotOneColors.AccentButton else SlotOneColors.SurfaceMuted,
                    tonalElevation = 0.dp,
                    border = if (!canSave) BorderStroke(0.85.dp, SlotOneColors.Hairline) else null,
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 15.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (editingTask != null) "Save changes" else "Add task",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (canSave) SlotOneColors.OnAccent else SlotOneColors.InkSubtle,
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
                    text = "Deadline Time",
                    fontWeight = FontWeight.Bold,
                    color = SlotOneColors.InkPrimary,
                )
            },
            text = {
                TimeInput(
                    state = picker,
                    colors = TimePickerDefaults.colors(
                        containerColor = SlotOneColors.SurfaceElevated,
                        timeSelectorSelectedContainerColor = SlotOneColors.AccentSoft,
                        timeSelectorUnselectedContainerColor = SlotOneColors.SurfaceMuted,
                        timeSelectorSelectedContentColor = SlotOneColors.Accent,
                        timeSelectorUnselectedContentColor = SlotOneColors.InkPrimary,
                        periodSelectorBorderColor = SlotOneColors.HairlineStrong,
                        periodSelectorSelectedContainerColor = SlotOneColors.AccentButton,
                        periodSelectorUnselectedContainerColor = SlotOneColors.SurfaceMuted,
                        periodSelectorSelectedContentColor = SlotOneColors.OnAccent,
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
                    Text("Set Time", fontWeight = FontWeight.Bold, color = SlotOneColors.Accent)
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
            currentYearContentColor = SlotOneColors.Accent,
            selectedYearContentColor = SlotOneColors.OnAccent,
            selectedYearContainerColor = SlotOneColors.AccentButton,
            dayContentColor = SlotOneColors.InkPrimary,
            disabledDayContentColor = SlotOneColors.InkSubtle,
            selectedDayContentColor = SlotOneColors.OnAccent,
            selectedDayContainerColor = SlotOneColors.AccentButton,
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
                    Text("Select", fontWeight = FontWeight.Bold, color = SlotOneColors.Accent)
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
private fun EditorChoicePill(
    label: String,
    selected: Boolean,
    dotColor: Color? = null,
    leadingIcon: ImageVector? = null,
    iconTint: Color? = null,
    selectedBg: Color = SlotOneColors.Action,
    selectedFg: Color = SlotOneColors.OnAction,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val bg by animateColorAsState(
        if (selected) selectedBg else SlotOneColors.SurfaceMuted,
        label = "editorChoiceBg",
    )
    val fg by animateColorAsState(
        if (selected) selectedFg else SlotOneColors.InkSecondary,
        label = "editorChoiceFg",
    )

    Surface(
        modifier = modifier.bounceClick(haptic = true, onClick = onClick),
        shape = RoundedCornerShape(11.dp),
        color = bg,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (dotColor != null) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
                Spacer(modifier = Modifier.width(6.dp))
            } else if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = iconTint ?: fg,
                    modifier = Modifier.size(13.5.dp),
                )
                Spacer(modifier = Modifier.width(5.dp))
            }
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = fg,
                maxLines = 1,
            )
        }
    }
}
