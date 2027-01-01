@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.nitc.slotone.ui.sheets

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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nitc.slotone.BuildConfig
import com.nitc.slotone.data.AppReleaseInfo
import com.nitc.slotone.data.NitcSlots
import com.nitc.slotone.engine.TimetableEngine
import com.nitc.slotone.model.AcademicCalendarOverride
import com.nitc.slotone.model.AcademicDayInfo
import com.nitc.slotone.model.AcademicDayKind
import com.nitc.slotone.model.AttendanceStatus
import com.nitc.slotone.model.FriendProfile
import com.nitc.slotone.model.NitcSlotDefinition
import com.nitc.slotone.model.PeriodId
import com.nitc.slotone.model.ResolvedClassSession
import com.nitc.slotone.model.ScheduleOverride
import com.nitc.slotone.model.SemesterArchive
import com.nitc.slotone.model.SessionState
import com.nitc.slotone.model.SlotCategory
import com.nitc.slotone.model.Subject
import com.nitc.slotone.model.SubjectColorId
import com.nitc.slotone.model.UserSettings
import com.nitc.slotone.model.WeekdayKey
import com.nitc.slotone.ui.components.SheetDragHandle
import com.nitc.slotone.ui.components.SheetHeaderBar
import com.nitc.slotone.ui.components.StatusPill
import com.nitc.slotone.ui.components.SurfaceCard
import com.nitc.slotone.ui.components.bounceClick
import com.nitc.slotone.ui.theme.SlotOneColors
import com.nitc.slotone.ui.theme.palette
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
private fun SheetSectionLabel(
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
private fun SheetHairline(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier,
        thickness = 1.dp,
        color = SlotOneColors.Hairline,
    )
}

@Composable
private fun EditorialNotice(
    accentColor: Color,
    backgroundColor: Color = Color.Transparent,
    title: String? = null,
    titleDecoration: TextDecoration = TextDecoration.None,
    body: String? = null,
    lines: List<String> = emptyList(),
    bodyColor: Color = SlotOneColors.InkSecondary,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topEnd = 8.dp, bottomEnd = 8.dp))
            .background(backgroundColor)
            .height(IntrinsicSize.Min),
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .background(accentColor),
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            if (!title.isNullOrBlank()) {
                Text(
                    text = title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    textDecoration = titleDecoration,
                    color = accentColor,
                )
            }
            if (!body.isNullOrBlank()) {
                Text(
                    text = body,
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                    color = bodyColor,
                )
            }
            lines.forEach { line ->
                Text(
                    text = line,
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                    color = bodyColor,
                )
            }
        }
    }
}

@Composable
private fun SheetPrimaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = SlotOneColors.Action,
    contentColor: Color = SlotOneColors.OnAction,
) {
    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .bounceClick(enabled = enabled, haptic = true, onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (enabled) containerColor else SlotOneColors.SurfaceMuted,
        tonalElevation = 0.dp,
        border = if (!enabled) BorderStroke(1.dp, SlotOneColors.Hairline) else null,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) contentColor else SlotOneColors.InkSubtle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SheetSecondaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentColor: Color = SlotOneColors.InkPrimary,
    borderColor: Color = SlotOneColors.HairlineStrong,
) {
    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .bounceClick(haptic = true, onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = Color.Transparent,
        tonalElevation = 0.dp,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun EditorialChoiceTile(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    dotColor: Color? = null,
    mono: Boolean = false,
    secondaryText: String? = null,
    selectedBg: Color = SlotOneColors.Action,
    selectedFg: Color = SlotOneColors.OnAction,
    minHeight: Dp = 40.dp,
) {
    val bg by animateColorAsState(
        if (selected) selectedBg else Color.Transparent,
        label = "choiceBg",
    )
    val fg by animateColorAsState(
        if (selected) selectedFg else SlotOneColors.InkPrimary,
        label = "choiceFg",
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
                fontSize = if (mono) 12.5.sp else 13.sp,
                fontFamily = if (mono) FontFamily.Monospace else null,
                fontWeight = if (selected || mono) FontWeight.SemiBold else FontWeight.Medium,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!secondaryText.isNullOrBlank() && !selected) {
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "· $secondaryText",
                    fontSize = 11.sp,
                    color = SlotOneColors.InkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun SlotOneTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    label: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = SlotOneColors.InkMuted,
        )
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = {
                Text(placeholder, style = MaterialTheme.typography.bodyMedium)
            },
            textStyle = MaterialTheme.typography.bodyMedium,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            shape = RoundedCornerShape(10.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = SlotOneColors.Surface,
                unfocusedContainerColor = SlotOneColors.Surface,
                focusedBorderColor = SlotOneColors.InkPrimary,
                unfocusedBorderColor = SlotOneColors.HairlineStrong,
                focusedTextColor = SlotOneColors.InkPrimary,
                unfocusedTextColor = SlotOneColors.InkPrimary,
                focusedPlaceholderColor = SlotOneColors.InkSubtle,
                unfocusedPlaceholderColor = SlotOneColors.InkSubtle,
                cursorColor = SlotOneColors.InkPrimary,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun IsoDatePickerDialog(
    initialDateIso: String,
    onDismiss: () -> Unit,
    onSelectDateIso: (String) -> Unit,
) {
    val initialMillis = remember(initialDateIso) {
        runCatching {
            LocalDate.parse(initialDateIso).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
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
        onDismissRequest = onDismiss,
        colors = pickerColors,
        confirmButton = {
            TextButton(
                onClick = {
                    val millis = pickerState.selectedDateMillis
                    if (millis != null) {
                        val date = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        onSelectDateIso(date.toString())
                    }
                    onDismiss()
                },
            ) {
                Text("Select", fontWeight = FontWeight.Bold, color = SlotOneColors.InkPrimary)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = SlotOneColors.InkSecondary)
            }
        },
    ) {
        DatePicker(state = pickerState, colors = pickerColors)
    }
}

// ---------------------------------------------------------------------------
// 1. Class Action Sheet (Attendance Marking + Cancel + Restore + Extra Remove)
// ---------------------------------------------------------------------------
@Composable
fun ClassActionSheet(
    session: ResolvedClassSession,
    sharedWithFriends: List<FriendProfile> = emptyList(),
    onDismiss: () -> Unit,
    onMarkAttendance: (ResolvedClassSession, AttendanceStatus, String) -> Unit,
    onClearAttendance: (String) -> Unit,
    onCancelSession: (ResolvedClassSession, String) -> Unit,
    onRestoreSession: (String, String, String, PeriodId) -> Unit,
    onRemoveOverride: (String, String?) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var cancelMode by remember(session.instanceId) { mutableStateOf(false) }
    var note by remember(session.instanceId) { mutableStateOf(session.attendance?.note.orEmpty()) }
    var cancelReason by remember(session.instanceId) { mutableStateOf(session.override?.reason.orEmpty()) }

    val palette = session.subject.color.palette()
    val timeRange = NitcSlots.getPeriodTimeRange(session.periodId, session.spanPeriods)
    val currentStatus = if (session.state == SessionState.CANCELED) {
        AttendanceStatus.CANCELED
    } else {
        session.attendance?.status
    }
    val canMarkAttendance = session.state == SessionState.SCHEDULED || session.state == SessionState.EXTRA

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
                title = session.subject.name,
                subtitle = buildString {
                    append(if (session.state == SessionState.EXTRA) "Extra class" else "Slot ${session.slotCode}")
                    append(" · $timeRange · ")
                    append(TimetableEngine.formatShortDate(session.date))
                    if (session.subject.instructor.isNotBlank()) {
                        append(" · ${session.subject.instructor}")
                    }
                },
                leading = {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(34.dp)
                            .clip(CircleShape)
                            .background(if (session.state == SessionState.CANCELED) SlotOneColors.Danger else palette.accent),
                    )
                },
                onClose = onDismiss,
            )

            if (session.swappedFromDay != null || sharedWithFriends.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (session.swappedFromDay != null) {
                        Text(
                            text = "Follows ${session.swappedFromDay.fullLabel}'s timetable",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = SlotOneColors.Accent,
                        )
                    }
                    if (sharedWithFriends.isNotEmpty()) {
                        val names = sharedWithFriends.take(3).joinToString(", ") { it.name.substringBefore(" ") }
                        val extra = if (sharedWithFriends.size > 3) " +${sharedWithFriends.size - 3}" else ""
                        Text(
                            text = "Slot ${session.slotCode} with $names$extra",
                            fontSize = 12.5.sp,
                            color = SlotOneColors.InkSecondary,
                        )
                    }
                }
            }

            SheetHairline()

            if (session.state == SessionState.CANCELED) {
                EditorialNotice(
                    accentColor = SlotOneColors.Danger,
                    backgroundColor = SlotOneColors.DangerSoft,
                    title = "Class canceled",
                    titleDecoration = TextDecoration.LineThrough,
                    body = session.override?.reason?.ifBlank { null } ?: "Excluded from attendance.",
                    bodyColor = SlotOneColors.Danger.copy(alpha = 0.88f),
                )
                if (session.override != null) {
                    SheetPrimaryButton(
                        label = "Restore class",
                        onClick = {
                            onRestoreSession(
                                session.override.id,
                                session.subject.name,
                                session.date,
                                session.periodId,
                            )
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else if (!cancelMode && canMarkAttendance) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SheetSectionLabel("Attendance")
                        if (session.attendance != null) {
                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .bounceClick(haptic = true, onClick = {
                                        onClearAttendance(session.instanceId)
                                        onDismiss()
                                    })
                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                                contentAlignment = Alignment.CenterEnd,
                            ) {
                                Text(
                                    text = "Clear mark",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SlotOneColors.InkSecondary,
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AttendanceActionTile(
                            label = "Present",
                            active = currentStatus == AttendanceStatus.PRESENT,
                            activeBg = SlotOneColors.SafeButton,
                            activeFg = SlotOneColors.OnSafeButton,
                            idleFg = SlotOneColors.InkPrimary,
                            idleBorder = SlotOneColors.HairlineStrong,
                            indicatorColor = SlotOneColors.Safe,
                            minHeight = 52.dp,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                onMarkAttendance(session, AttendanceStatus.PRESENT, note)
                                onDismiss()
                            },
                        )
                        AttendanceActionTile(
                            label = "Absent",
                            active = currentStatus == AttendanceStatus.ABSENT,
                            activeBg = SlotOneColors.DangerButton,
                            activeFg = SlotOneColors.OnDangerButton,
                            idleFg = SlotOneColors.InkPrimary,
                            idleBorder = SlotOneColors.HairlineStrong,
                            indicatorColor = SlotOneColors.Danger,
                            minHeight = 52.dp,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                onMarkAttendance(session, AttendanceStatus.ABSENT, note)
                                onDismiss()
                            },
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AttendanceActionTile(
                            label = "Not taken",
                            active = currentStatus == AttendanceStatus.NOT_TAKEN,
                            activeBg = SlotOneColors.Action,
                            activeFg = SlotOneColors.OnAction,
                            idleFg = SlotOneColors.InkSecondary,
                            idleBorder = SlotOneColors.HairlineStrong,
                            minHeight = 48.dp,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                onMarkAttendance(session, AttendanceStatus.NOT_TAKEN, note)
                                onDismiss()
                            },
                        )
                        AttendanceActionTile(
                            label = "Cancel class",
                            active = false,
                            activeBg = SlotOneColors.DangerButton,
                            activeFg = SlotOneColors.OnDangerButton,
                            idleFg = SlotOneColors.Danger,
                            idleBorder = SlotOneColors.DangerBorder,
                            minHeight = 48.dp,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                if (session.state == SessionState.SCHEDULED) {
                                    cancelMode = true
                                } else {
                                    onMarkAttendance(session, AttendanceStatus.CANCELED, note)
                                    onDismiss()
                                }
                            },
                        )
                    }
                }

                SlotOneTextField(
                    value = note,
                    onValueChange = { note = it.take(160) },
                    label = "Note (optional)",
                    placeholder = "Quiz, medical leave…",
                )

                if (session.state == SessionState.EXTRA && session.override != null) {
                    SheetHairline()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "Extra class",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SlotOneColors.InkPrimary,
                            )
                            if (session.override.reason.isNotBlank()) {
                                Text(
                                    text = session.override.reason,
                                    fontSize = 12.sp,
                                    color = SlotOneColors.InkMuted,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .border(1.dp, SlotOneColors.DangerBorder, RoundedCornerShape(8.dp))
                                .bounceClick(haptic = true, onClick = {
                                    onRemoveOverride(
                                        session.override.id,
                                        "Removed extra ${session.subject.name} session.",
                                    )
                                    onDismiss()
                                })
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Remove",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SlotOneColors.Danger,
                            )
                        }
                    }
                }
            } else if (cancelMode) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "Cancel for ${TimetableEngine.formatDayAndTime(session.date, session.periodId)}",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SlotOneColors.InkPrimary,
                        )
                        Text(
                            text = "Excluded from attendance for this date only.",
                            fontSize = 12.5.sp,
                            color = SlotOneColors.InkMuted,
                        )
                    }
                    SlotOneTextField(
                        value = cancelReason,
                        onValueChange = { cancelReason = it.take(160) },
                        label = "Reason (optional)",
                        placeholder = "Faculty on leave, holiday…",
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SheetSecondaryButton(
                            label = "Back",
                            onClick = { cancelMode = false },
                            modifier = Modifier.weight(1f),
                        )
                        SheetPrimaryButton(
                            label = "Confirm cancel",
                            onClick = {
                                onCancelSession(session, cancelReason)
                                onDismiss()
                            },
                            containerColor = SlotOneColors.DangerButton,
                            contentColor = SlotOneColors.OnDangerButton,
                            modifier = Modifier.weight(1.25f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AttendanceActionTile(
    label: String,
    active: Boolean,
    activeBg: Color,
    activeFg: Color,
    idleFg: Color,
    idleBorder: Color,
    indicatorColor: Color? = null,
    minHeight: Dp = 48.dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val bg by animateColorAsState(if (active) activeBg else Color.Transparent, label = "attTileBg")
    val fg by animateColorAsState(if (active) activeFg else idleFg, label = "attTileFg")
    Surface(
        modifier = modifier
            .heightIn(min = minHeight)
            .bounceClick(haptic = true, onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = bg,
        tonalElevation = 0.dp,
        border = if (!active) BorderStroke(1.dp, idleBorder) else null,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = minHeight)
                .padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (indicatorColor != null) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (active) activeFg else indicatorColor),
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = label,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// ---------------------------------------------------------------------------
// 2. Subject Editor Sheet (NITC Slot 1 Picker + Conflict Detection + Smart Start Dates)
// ---------------------------------------------------------------------------
@Composable
fun SubjectEditorSheet(
    editingSubject: Subject?,
    preselectedSlot: String?,
    existingSubjects: List<Subject>,
    overrides: List<ScheduleOverride>,
    calendarOverrides: List<AcademicCalendarOverride>,
    respectAcademicCalendar: Boolean,
    defaultTargetAttendance: Int,
    onDismiss: () -> Unit,
    onSave: (
        id: String?,
        name: String,
        instructor: String,
        slots: List<String>,
        slotEffectiveFrom: Map<String, String>,
        color: SubjectColorId,
        targetAttendance: Int,
    ) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val todayIso = remember { TimetableEngine.todayIso() }
    val nextMondayIso = remember(todayIso) { TimetableEngine.getNextMondayIso(todayIso) }

    var name by remember(editingSubject?.id) { mutableStateOf(editingSubject?.name.orEmpty()) }
    var instructor by remember(editingSubject?.id) { mutableStateOf(editingSubject?.instructor.orEmpty()) }
    var selectedSlots by remember(editingSubject?.id, preselectedSlot) {
        mutableStateOf(
            editingSubject?.slots ?: listOfNotNull(preselectedSlot),
        )
    }
    var slotEffectiveFrom by remember(editingSubject?.id) {
        mutableStateOf(editingSubject?.slotEffectiveFrom.orEmpty())
    }
    var showStartDates by remember(editingSubject?.id) {
        mutableStateOf(!editingSubject?.slotEffectiveFrom.isNullOrEmpty())
    }
    var color by remember(editingSubject?.id) {
        mutableStateOf(
            editingSubject?.color ?: NitcSlots.COLOR_OPTIONS[existingSubjects.size % NitcSlots.COLOR_OPTIONS.size],
        )
    }
    var targetText by remember(editingSubject?.id) {
        mutableStateOf((editingSubject?.targetAttendance ?: defaultTargetAttendance).toString())
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var datePickerForSlot by remember { mutableStateOf<String?>(null) }

    val originalSlotSet = remember(editingSubject) { editingSubject?.slots?.toSet().orEmpty() }
    val newlyAddedSlots = remember(selectedSlots, originalSlotSet) {
        selectedSlots.filter { it !in originalSlotSet }
    }

    val matchingExtraTransitions = remember(editingSubject, newlyAddedSlots, overrides, todayIso) {
        if (editingSubject == null) emptyList()
        else TimetableEngine.findMatchingExtraOverridesForSlots(
            subjectId = editingSubject.id,
            newlyAddedSlots = newlyAddedSlots,
            overrides = overrides,
            referenceDateIso = todayIso,
            calendarOverrides = calendarOverrides,
            respectAcademicCalendar = respectAcademicCalendar,
        )
    }

    val conflicts = remember(selectedSlots, existingSubjects, editingSubject?.id) {
        TimetableEngine.detectSlotConflicts(selectedSlots, existingSubjects, editingSubject?.id)
    }

    val occupiedByOther = remember(existingSubjects, editingSubject?.id) {
        buildMap<String, String> {
            existingSubjects.filter { it.id != editingSubject?.id }.forEach { s ->
                val short = NitcSlots.getShortSubjectLabel(s.name)
                s.slots.forEach { sl -> put(sl, short) }
            }
        }
    }

    val toggleSlot: (String) -> Unit = { code ->
        errorMsg = null
        if (selectedSlots.contains(code)) {
            selectedSlots = selectedSlots - code
            slotEffectiveFrom = slotEffectiveFrom - code
        } else if (selectedSlots.size < 8) {
            if (editingSubject != null && code !in originalSlotSet) {
                val matches = TimetableEngine.findMatchingExtraOverridesForSlots(
                    subjectId = editingSubject.id,
                    newlyAddedSlots = listOf(code),
                    overrides = overrides,
                    referenceDateIso = todayIso,
                    calendarOverrides = calendarOverrides,
                    respectAcademicCalendar = respectAcademicCalendar,
                )
                if (matches.isNotEmpty()) {
                    slotEffectiveFrom = slotEffectiveFrom + (code to matches.first().recommendedEffectiveFrom)
                    showStartDates = true
                }
            }
            selectedSlots = selectedSlots + code
        }
    }

    val coreSlots = remember {
        NitcSlots.SLOT_SYSTEM_1.filter { it.category == SlotCategory.CORE || (it.category == SlotCategory.PLUS && it.code != "F+") }
    }
    val electiveSlots = remember {
        NitcSlots.SLOT_SYSTEM_1.filter { it.category == SlotCategory.ELECTIVE || it.code == "F+" }
    }
    val labSlots = remember { NitcSlots.SLOT_SYSTEM_1.filter { it.category == SlotCategory.LAB } }
    val eveningSlots = remember { NitcSlots.SLOT_SYSTEM_1.filter { it.category == SlotCategory.EVENING } }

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
                title = if (editingSubject != null) "Edit course" else "Add course",
                onClose = onDismiss,
            )

            SlotOneTextField(
                value = name,
                onValueChange = { name = it.take(80); errorMsg = null },
                label = "Course name",
                placeholder = "Operating Systems",
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SlotOneTextField(
                    value = instructor,
                    onValueChange = { instructor = it.take(80) },
                    label = "Instructor or room",
                    placeholder = "Dr. Kavitha · ELHC 202",
                    modifier = Modifier.weight(1.4f),
                )
                SlotOneTextField(
                    value = targetText,
                    onValueChange = { targetText = it.filter { c -> c.isDigit() }.take(3) },
                    label = "Target %",
                    placeholder = "80",
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.weight(0.75f),
                )
            }

            SheetHairline()

            // NITC Slot System 1 Picker
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "NITC Slot System 1",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SlotOneColors.InkPrimary,
                    )
                    Text(
                        text = if (selectedSlots.isNotEmpty()) selectedSlots.joinToString(", ") else "Select slots",
                        fontSize = 12.sp,
                        fontFamily = if (selectedSlots.isNotEmpty()) FontFamily.Monospace else null,
                        fontWeight = FontWeight.Medium,
                        color = if (selectedSlots.isNotEmpty()) SlotOneColors.InkPrimary else SlotOneColors.InkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                SlotGroupSection("Morning", coreSlots, selectedSlots, occupiedByOther, toggleSlot)
                SlotGroupSection("Electives · 08:00 & 17:00", electiveSlots, selectedSlots, occupiedByOther, toggleSlot)
                SlotGroupSection("Labs · 14:00–16:50", labSlots, selectedSlots, occupiedByOther, toggleSlot)
                SlotGroupSection("Short labs · 15:00–16:50", eveningSlots, selectedSlots, occupiedByOther, toggleSlot)
            }

            // Smart Extra-to-Regular Transition Notice
            if (matchingExtraTransitions.isNotEmpty()) {
                EditorialNotice(
                    accentColor = SlotOneColors.Accent,
                    backgroundColor = SlotOneColors.AccentSoft,
                    title = "Extra class transition",
                    lines = matchingExtraTransitions.map { m ->
                        "Slot ${m.slotCode} has an extra class on ${TimetableEngine.formatShortDate(m.extraOverride.newDate)}. Regular classes start ${TimetableEngine.formatShortDate(m.recommendedEffectiveFrom)}."
                    },
                    bodyColor = SlotOneColors.InkPrimary,
                )
            }

            // Real-time Conflict Warning
            if (conflicts.isNotEmpty()) {
                EditorialNotice(
                    accentColor = SlotOneColors.Warning,
                    backgroundColor = SlotOneColors.WarningSoft,
                    title = "Slot timing clash",
                    lines = conflicts.take(3).map { c ->
                        if (c.isSelfConflict) {
                            "Slot ${c.slotCode} overlaps on ${c.day.shortLabel} ${c.periodId.startTime} with your own slot ${c.conflictingSlotCode}."
                        } else {
                            "Slot ${c.slotCode} overlaps on ${c.day.shortLabel} ${c.periodId.startTime} with ${c.conflictingSubject.name} (${c.conflictingSlotCode})."
                        }
                    },
                    bodyColor = SlotOneColors.Warning,
                )
            }

            // Per-Slot Effective Start Dates
            if (selectedSlots.isNotEmpty()) {
                val expandStartDates = showStartDates ||
                    matchingExtraTransitions.isNotEmpty() ||
                    (editingSubject != null && newlyAddedSlots.isNotEmpty())

                SheetHairline()

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = "Slot start dates",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SlotOneColors.InkPrimary,
                            )
                            if (!expandStartDates) {
                                Text(
                                    text = "All instructional weeks",
                                    fontSize = 12.sp,
                                    color = SlotOneColors.InkMuted,
                                )
                            }
                        }
                        if (!expandStartDates) {
                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { showStartDates = true }
                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                                contentAlignment = Alignment.CenterEnd,
                            ) {
                                Text(
                                    text = "Customize",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SlotOneColors.InkPrimary,
                                )
                            }
                        }
                    }

                    if (expandStartDates) {
                        val targets = if (editingSubject != null && newlyAddedSlots.isNotEmpty()) newlyAddedSlots else selectedSlots
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SmallPresetAction("All weeks") {
                                slotEffectiveFrom = slotEffectiveFrom - targets.toSet()
                            }
                            SmallPresetAction("From today") {
                                slotEffectiveFrom = slotEffectiveFrom + targets.associateWith { todayIso }
                            }
                            SmallPresetAction("Next week (${TimetableEngine.formatShortDate(nextMondayIso)})", emphasized = true) {
                                slotEffectiveFrom = slotEffectiveFrom + targets.associateWith { nextMondayIso }
                            }
                        }

                        selectedSlots.forEach { sl ->
                            val dateVal = slotEffectiveFrom[sl].orEmpty()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 40.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = sl,
                                        fontSize = 12.5.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = SlotOneColors.InkPrimary,
                                    )
                                    Text(
                                        text = if (dateVal.isNotBlank()) "From ${TimetableEngine.formatShortDate(dateVal)}" else "All weeks",
                                        fontSize = 12.5.sp,
                                        color = SlotOneColors.InkSecondary,
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    SmallPresetAction(if (dateVal.isNotBlank()) "Change" else "Pick date") {
                                        datePickerForSlot = sl
                                    }
                                    if (dateVal.isNotBlank()) {
                                        SmallPresetAction("Clear") {
                                            slotEffectiveFrom = slotEffectiveFrom - sl
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            SheetHairline()

            // Color Swatch Picker
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SheetSectionLabel("Color")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    NitcSlots.COLOR_OPTIONS.forEach { option ->
                        val pal = option.palette()
                        val selected = color == option
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .border(
                                    width = if (selected) 2.dp else 0.dp,
                                    color = if (selected) SlotOneColors.InkPrimary else Color.Transparent,
                                    shape = CircleShape,
                                )
                                .padding(if (selected) 3.dp else 0.dp)
                                .clip(CircleShape)
                                .background(pal.accent)
                                .bounceClick(haptic = true, onClick = { color = option }),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) {
                                Icon(
                                    Icons.Rounded.Check,
                                    option.displayName,
                                    tint = SlotOneColors.OnAction,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }

            if (errorMsg != null) {
                Text(
                    text = errorMsg!!,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = SlotOneColors.Danger,
                )
            }

            // Footer Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SheetSecondaryButton(
                    label = "Cancel",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                SheetPrimaryButton(
                    label = if (editingSubject != null) "Save changes" else "Add course",
                    onClick = {
                        val cleanName = name.trim()
                        when {
                            cleanName.isEmpty() -> errorMsg = "Enter a subject name."
                            selectedSlots.isEmpty() -> errorMsg = "Select at least one NITC Slot 1 code."
                            conflicts.isNotEmpty() -> errorMsg = "Resolve the NITC slot clash before saving."
                            else -> {
                                val target = targetText.toIntOrNull()?.coerceIn(1, 100) ?: defaultTargetAttendance
                                onSave(editingSubject?.id, cleanName, instructor, selectedSlots, slotEffectiveFrom, color, target)
                                onDismiss()
                            }
                        }
                    },
                    modifier = Modifier.weight(1.35f),
                )
            }
        }
    }

    if (datePickerForSlot != null) {
        val targetSlot = datePickerForSlot!!
        IsoDatePickerDialog(
            initialDateIso = slotEffectiveFrom[targetSlot] ?: nextMondayIso,
            onDismiss = { datePickerForSlot = null },
            onSelectDateIso = { picked ->
                slotEffectiveFrom = slotEffectiveFrom + (targetSlot to picked)
            },
        )
    }
}

@Composable
private fun SlotGroupSection(
    title: String,
    items: List<NitcSlotDefinition>,
    selectedSlots: List<String>,
    occupiedByOther: Map<String, String>,
    onToggle: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        SheetSectionLabel(title)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items.forEach { slot ->
                val active = selectedSlots.contains(slot.code)
                val takenBy = occupiedByOther[slot.code]
                EditorialChoiceTile(
                    label = slot.code,
                    selected = active,
                    mono = true,
                    secondaryText = takenBy,
                    onClick = { onToggle(slot.code) },
                )
            }
        }
    }
}

@Composable
private fun SmallPresetAction(
    label: String,
    emphasized: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .heightIn(min = 34.dp)
            .bounceClick(haptic = true, onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        color = if (emphasized) SlotOneColors.SurfaceMuted else Color.Transparent,
        tonalElevation = 0.dp,
        border = BorderStroke(1.dp, if (emphasized) SlotOneColors.HairlineStrong else SlotOneColors.Hairline),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                fontSize = 11.5.sp,
                fontWeight = if (emphasized) FontWeight.SemiBold else FontWeight.Medium,
                color = if (emphasized) SlotOneColors.InkPrimary else SlotOneColors.InkSecondary,
            )
        }
    }
}

// ---------------------------------------------------------------------------
// 3. Extra Class Modal Sheet
// ---------------------------------------------------------------------------
@Composable
fun ExtraClassSheet(
    subjects: List<Subject>,
    overrides: List<ScheduleOverride>,
    calendarOverrides: List<AcademicCalendarOverride>,
    respectAcademicCalendar: Boolean,
    defaultDate: String?,
    defaultPeriodId: PeriodId?,
    onDismiss: () -> Unit,
    onAddExtra: (subjectId: String, dateIso: String, periodId: PeriodId, reason: String) -> Boolean,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val todayIso = remember { TimetableEngine.todayIso() }
    val tomorrowIso = remember(todayIso) { TimetableEngine.addDaysIso(todayIso, 1) }
    val dayAfterIso = remember(todayIso) { TimetableEngine.addDaysIso(todayIso, 2) }

    var subjectId by remember(subjects) { mutableStateOf(subjects.firstOrNull()?.id.orEmpty()) }
    var dateIso by remember(defaultDate) { mutableStateOf(defaultDate ?: tomorrowIso) }
    var periodId by remember(defaultPeriodId) { mutableStateOf(defaultPeriodId ?: PeriodId.P9) }
    var reason by remember { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }

    val overlapCheck = remember(subjectId, dateIso, periodId, subjects, overrides, calendarOverrides, respectAcademicCalendar) {
        if (subjectId.isBlank()) null
        else TimetableEngine.checkExtraClassOverlap(
            subjectId = subjectId,
            dateStr = dateIso,
            periodId = periodId,
            subjects = subjects,
            overrides = overrides,
            calendarOverrides = calendarOverrides,
            respectAcademicCalendar = respectAcademicCalendar,
        )
    }

    val freedByCancel = remember(dateIso, periodId, subjects, overrides, calendarOverrides, respectAcademicCalendar) {
        TimetableEngine.resolveSessionsForDate(
            dateStr = dateIso,
            subjects = subjects,
            overrides = overrides,
            attendanceRecords = emptyList(),
            calendarOverrides = calendarOverrides,
            respectAcademicCalendar = respectAcademicCalendar,
        ).find { it.periodId == periodId && it.state == SessionState.CANCELED }
    }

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
                title = "Add extra class",
                onClose = onDismiss,
            )

            // Course Selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SheetSectionLabel("Course")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    subjects.forEach { s ->
                        EditorialChoiceTile(
                            label = s.name,
                            selected = s.id == subjectId,
                            dotColor = s.color.palette().accent,
                            onClick = { subjectId = s.id },
                        )
                    }
                }
            }

            SheetHairline()

            // Date Quick Choices + Date Picker Row
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SheetSectionLabel("Date")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("Today" to todayIso, "Tomorrow" to tomorrowIso, "Day after" to dayAfterIso).forEach { (label, valIso) ->
                        EditorialChoiceTile(
                            label = label,
                            selected = dateIso == valIso,
                            minHeight = 42.dp,
                            modifier = Modifier.weight(1f),
                            onClick = { dateIso = valIso },
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.dp, SlotOneColors.HairlineStrong, RoundedCornerShape(10.dp))
                        .bounceClick(haptic = true, onClick = { showDatePicker = true })
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = TimetableEngine.formatFullDate(dateIso),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = SlotOneColors.InkPrimary,
                    )
                    Text(
                        text = "Pick date",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SlotOneColors.InkSecondary,
                    )
                }
            }

            SheetHairline()

            // Time Slot Selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SheetSectionLabel("Time slot")
                    val canonicalLabel = overlapCheck?.canonicalSlotLabel
                    if (!canonicalLabel.isNullOrBlank()) {
                        Text(
                            text = "Slot $canonicalLabel",
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium,
                            color = SlotOneColors.InkSecondary,
                        )
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    NitcSlots.ALL_PERIODS.forEach { p ->
                        EditorialChoiceTile(
                            label = p.shortTime,
                            selected = periodId == p,
                            mono = true,
                            onClick = { periodId = p },
                        )
                    }
                }
            }

            // Real Overlap / Freed Slot Warnings
            when {
                overlapCheck?.isDuplicateSameSubject == true -> {
                    EditorialNotice(
                        accentColor = SlotOneColors.Danger,
                        backgroundColor = SlotOneColors.DangerSoft,
                        body = overlapCheck.duplicateReason.orEmpty(),
                        bodyColor = SlotOneColors.Danger,
                    )
                }
                overlapCheck != null && overlapCheck.conflictingSessions.isNotEmpty() -> {
                    val clash = overlapCheck.conflictingSessions.first()
                    EditorialNotice(
                        accentColor = SlotOneColors.Warning,
                        backgroundColor = SlotOneColors.WarningSoft,
                        body = "Overlaps with ${clash.subject.name} (${NitcSlots.getPeriodTimeRange(clash.periodId, clash.spanPeriods)}). You can still add it.",
                        bodyColor = SlotOneColors.Warning,
                    )
                }
                freedByCancel != null -> {
                    EditorialNotice(
                        accentColor = SlotOneColors.Safe,
                        backgroundColor = SlotOneColors.SafeSoft,
                        body = "Open slot — ${freedByCancel.subject.name} was canceled.",
                        bodyColor = SlotOneColors.Safe,
                    )
                }
            }

            SlotOneTextField(
                value = reason,
                onValueChange = { reason = it.take(160) },
                label = "Note (optional)",
                placeholder = "Trial class, pre-midsem revision…",
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SheetSecondaryButton(
                    label = "Cancel",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                val blocked = subjectId.isBlank() || overlapCheck?.isDuplicateSameSubject == true
                SheetPrimaryButton(
                    label = "Add extra class",
                    enabled = !blocked,
                    onClick = {
                        if (onAddExtra(subjectId, dateIso, periodId, reason)) {
                            onDismiss()
                        }
                    },
                    modifier = Modifier.weight(1.35f),
                )
            }
        }
    }

    if (showDatePicker) {
        IsoDatePickerDialog(
            initialDateIso = dateIso,
            onDismiss = { showDatePicker = false },
            onSelectDateIso = { dateIso = it },
        )
    }
}

// ---------------------------------------------------------------------------
// 4. Academic Calendar Day Override Sheet (Moon-sighting shifts, rain holidays, custom swaps)
// ---------------------------------------------------------------------------
@Composable
fun CalendarDayOverrideSheet(
    dayInfo: AcademicDayInfo,
    onDismiss: () -> Unit,
    onSaveOverride: (date: String, kind: AcademicDayKind, title: String, followsWeekday: WeekdayKey?, note: String) -> Unit,
    onRemoveOverride: (date: String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var kind by remember(dayInfo.date) { mutableStateOf(dayInfo.kind) }
    var title by remember(dayInfo.date) { mutableStateOf(dayInfo.title) }
    var followsWeekday by remember(dayInfo.date) {
        mutableStateOf(dayInfo.followsWeekday ?: dayInfo.dayKey.toWeekdayOrNull() ?: WeekdayKey.FRI)
    }
    var note by remember(dayInfo.date) { mutableStateOf(dayInfo.subtitle) }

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
            verticalArrangement = Arrangement.spacedBy(15.dp),
        ) {
            SheetHeaderBar(
                title = "Customize ${TimetableEngine.formatShortDate(dayInfo.date)}",
                subtitle = "Adjust moon-sighting holidays, rain holidays, or weekday timetable swaps.",
                onClose = onDismiss,
            )

            // Quick Mode Chips inside crisp Surface Card
            SurfaceCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                backgroundColor = SlotOneColors.Surface,
                borderColor = SlotOneColors.Hairline,
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text(
                            text = "DAY TYPE",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            color = SlotOneColors.InkMuted,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf(
                                AcademicDayKind.INSTRUCTIONAL to "Classes / Swap TT",
                                AcademicDayKind.HOLIDAY to "Holiday",
                                AcademicDayKind.MID_SEM to "Mid Sem Exam",
                                AcademicDayKind.END_SEM to "End Sem Exam",
                                AcademicDayKind.BUFFER to "Buffer Day",
                            ).forEach { (k, lbl) ->
                                val active = kind == k
                                Surface(
                                    modifier = Modifier.bounceClick(haptic = true, onClick = {
                                        kind = k
                                        if (k == AcademicDayKind.HOLIDAY) title = "Institute Holiday"
                                        if (k == AcademicDayKind.INSTRUCTIONAL) title = "${followsWeekday.fullLabel}'s Timetable"
                                    }),
                                    shape = CircleShape,
                                    color = if (active) SlotOneColors.AccentButton else SlotOneColors.SurfaceMuted,
                                    tonalElevation = 0.dp,
                                    border = if (!active) BorderStroke(0.8.dp, SlotOneColors.Hairline) else null,
                                ) {
                                    Text(
                                        text = lbl,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (active) SlotOneColors.OnAccent else SlotOneColors.InkPrimary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    )
                                }
                            }
                        }
                    }

                    if (kind == AcademicDayKind.INSTRUCTIONAL) {
                        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text(
                                text = "FOLLOW WEEKDAY TIMETABLE",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                                color = SlotOneColors.InkMuted,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                WeekdayKey.entries.forEach { wk ->
                                    val active = followsWeekday == wk
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .bounceClick(haptic = true, onClick = {
                                                followsWeekday = wk
                                                title = if (wk != dayInfo.dayKey.toWeekdayOrNull()) {
                                                    "${wk.fullLabel}'s Timetable"
                                                } else {
                                                    "Instructional Day"
                                                }
                                            }),
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (active) SlotOneColors.AccentButton else SlotOneColors.SurfaceMuted,
                                        tonalElevation = 0.dp,
                                        border = if (!active) BorderStroke(0.8.dp, SlotOneColors.Hairline) else null,
                                    ) {
                                        Box(modifier = Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                                            Text(
                                                text = wk.name,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (active) SlotOneColors.OnAccent else SlotOneColors.InkPrimary,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            SlotOneTextField(
                value = title,
                onValueChange = { title = it.take(60) },
                label = "Label",
                placeholder = "e.g., Rain Holiday, Friday's Timetable",
            )

            SlotOneTextField(
                value = note,
                onValueChange = { note = it.take(120) },
                label = "Subtitle / Note (Optional)",
                placeholder = "e.g., Official circular update",
            )

            if (dayInfo.isCustomOverride) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .bounceClick(haptic = true, onClick = {
                            onRemoveOverride(dayInfo.date)
                            onDismiss()
                        }),
                    shape = RoundedCornerShape(14.dp),
                    color = SlotOneColors.DangerSoft,
                    tonalElevation = 0.dp,
                    border = BorderStroke(0.85.dp, SlotOneColors.DangerBorder),
                ) {
                    Box(modifier = Modifier.padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Revert to Official NITC Winter 2026–27 Calendar",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SlotOneColors.Danger,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .bounceClick(onClick = onDismiss),
                    shape = RoundedCornerShape(16.dp),
                    color = SlotOneColors.SurfaceMuted,
                    tonalElevation = 0.dp,
                    border = BorderStroke(0.85.dp, SlotOneColors.HairlineStrong),
                ) {
                    Box(modifier = Modifier.padding(vertical = 15.dp), contentAlignment = Alignment.Center) {
                        Text("Cancel", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SlotOneColors.InkSecondary)
                    }
                }
                Surface(
                    modifier = Modifier
                        .weight(1.35f)
                        .bounceClick(haptic = true, onClick = {
                            onSaveOverride(
                                dayInfo.date,
                                kind,
                                title,
                                if (kind == AcademicDayKind.INSTRUCTIONAL) followsWeekday else null,
                                note,
                            )
                            onDismiss()
                        }),
                    shape = RoundedCornerShape(16.dp),
                    color = SlotOneColors.AccentButton,
                    tonalElevation = 0.dp,
                ) {
                    Box(modifier = Modifier.padding(vertical = 15.dp), contentAlignment = Alignment.Center) {
                        Text("Save Calendar Day", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SlotOneColors.OnAccent)
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Settings
// ---------------------------------------------------------------------------
@Composable
fun SettingsSheet(
    settings: UserSettings,
    availableUpdate: AppReleaseInfo?,
    checkingUpdate: Boolean,
    archivedSemesters: List<SemesterArchive> = emptyList(),
    hasSubjects: Boolean = false,
    onCheckForUpdates: () -> Unit,
    onOpenUpdateSheet: () -> Unit,
    onExportIcs: () -> Unit = {},
    onArchiveSemester: (String) -> Unit = {},
    onDeleteArchive: (String) -> Unit = {},
    onDismiss: () -> Unit,
    onUpdateSettings: ((UserSettings) -> UserSettings) -> Unit,
    onClearAllData: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var confirmClear by remember { mutableStateOf(false) }
    var archivePromptOpen by remember { mutableStateOf(false) }
    var nextSemesterTitle by remember { mutableStateOf("Monsoon Semester 2027–28 · NITC") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SlotOneColors.Surface,
        scrimColor = SlotOneColors.SheetScrim,
        dragHandle = { SheetDragHandle() },
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        val cardSurface = if (SlotOneColors.dark) SlotOneColors.SurfaceElevated else SlotOneColors.Surface
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SheetHeaderBar(
                title = "Settings",
                subtitle = settings.semesterName,
                onClose = onDismiss,
            )

            // Academic Calendar + Target Attendance
            SurfaceCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                backgroundColor = cardSurface,
                borderColor = SlotOneColors.Hairline,
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "NITC Winter 2026–27 Calendar",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SlotOneColors.InkPrimary,
                            )
                            Text(
                                text = "Auto-apply holidays, exams, Ragam & Friday-timetable swaps.",
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp,
                                color = SlotOneColors.InkSecondary,
                            )
                        }
                        Switch(
                            checked = settings.respectAcademicCalendar,
                            onCheckedChange = { checked ->
                                onUpdateSettings { it.copy(respectAcademicCalendar = checked) }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = SlotOneColors.OnAccent,
                                checkedTrackColor = SlotOneColors.AccentButton,
                                checkedBorderColor = Color.Transparent,
                                uncheckedThumbColor = SlotOneColors.InkSecondary,
                                uncheckedTrackColor = SlotOneColors.SurfaceMuted,
                                uncheckedBorderColor = SlotOneColors.HairlineStrong,
                            ),
                        )
                    }

                    HorizontalDivider(thickness = 0.75.dp, color = SlotOneColors.Hairline)

                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Target Attendance",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SlotOneColors.InkPrimary,
                            )
                            StatusPill(
                                text = "${settings.targetAttendance}%",
                                bg = SlotOneColors.AccentSoft,
                                fg = SlotOneColors.Accent,
                                border = SlotOneColors.AccentBorder,
                                mono = true,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(75, 80, 85, 90).forEach { pct ->
                                val active = settings.targetAttendance == pct
                                val pillBg by animateColorAsState(
                                    if (active) SlotOneColors.AccentButton else SlotOneColors.SurfaceMuted,
                                    label = "targetPctBg_$pct",
                                )
                                val pillFg by animateColorAsState(
                                    if (active) SlotOneColors.OnAccent else SlotOneColors.InkPrimary,
                                    label = "targetPctFg_$pct",
                                )
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .bounceClick(
                                            haptic = true,
                                            onClick = { onUpdateSettings { it.copy(targetAttendance = pct) } },
                                        ),
                                    shape = RoundedCornerShape(13.dp),
                                    color = pillBg,
                                    tonalElevation = 0.dp,
                                    border = if (!active) BorderStroke(0.8.dp, SlotOneColors.Hairline) else null,
                                ) {
                                    Box(modifier = Modifier.padding(vertical = 11.dp), contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "$pct%",
                                            fontSize = 13.sp,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            color = pillFg,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // In-App Auto-Updater (GitHub Releases)
            SurfaceCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                backgroundColor = cardSurface,
                borderColor = SlotOneColors.Hairline,
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("App Updates", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SlotOneColors.InkPrimary)
                            Text(
                                text = "Installed v${BuildConfig.VERSION_NAME}",
                                fontSize = 11.5.sp,
                                fontFamily = FontFamily.Monospace,
                                color = SlotOneColors.InkMuted,
                            )
                        }
                        if (availableUpdate != null) {
                            StatusPill(
                                text = "v${availableUpdate.versionName} Ready",
                                bg = SlotOneColors.AccentSoft,
                                fg = SlotOneColors.Accent,
                                border = SlotOneColors.AccentBorder,
                                mono = true,
                            )
                        }
                    }

                    if (availableUpdate != null) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .bounceClick(haptic = true, onClick = onOpenUpdateSheet),
                            shape = RoundedCornerShape(14.dp),
                            color = SlotOneColors.AccentButton,
                            tonalElevation = 0.dp,
                        ) {
                            Box(modifier = Modifier.padding(vertical = 13.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    text = "Download & Install v${availableUpdate.versionName}",
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SlotOneColors.OnAccent,
                                )
                            }
                        }
                    } else {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .bounceClick(enabled = !checkingUpdate, haptic = true, onClick = onCheckForUpdates),
                            shape = RoundedCornerShape(14.dp),
                            color = SlotOneColors.SurfaceMuted,
                            tonalElevation = 0.dp,
                            border = BorderStroke(0.85.dp, SlotOneColors.HairlineStrong),
                        ) {
                            Box(modifier = Modifier.padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    text = if (checkingUpdate) "Checking for updates..." else "Check for Updates",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SlotOneColors.InkPrimary,
                                )
                            }
                        }
                    }
                }
            }

            // Semester Archive & Calendar Export (.ics)
            SurfaceCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                backgroundColor = cardSurface,
                borderColor = SlotOneColors.Hairline,
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Semester & Export",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SlotOneColors.InkPrimary,
                    )
                    if (hasSubjects) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .bounceClick(haptic = true, onClick = onExportIcs),
                            shape = RoundedCornerShape(14.dp),
                            color = SlotOneColors.SurfaceMuted,
                            border = BorderStroke(0.85.dp, SlotOneColors.HairlineStrong),
                        ) {
                            Box(modifier = Modifier.padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    text = "Export schedule (.ics) to Calendar",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SlotOneColors.InkPrimary,
                                )
                            }
                        }

                        if (!archivePromptOpen) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .bounceClick(haptic = true) { archivePromptOpen = true },
                                shape = RoundedCornerShape(14.dp),
                                color = SlotOneColors.AccentSoft,
                                border = BorderStroke(0.85.dp, SlotOneColors.AccentBorder),
                            ) {
                                Box(modifier = Modifier.padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "Archive & start next semester",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = SlotOneColors.Accent,
                                    )
                                }
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SlotOneTextField(
                                    value = nextSemesterTitle,
                                    onValueChange = { nextSemesterTitle = it.take(60) },
                                    label = "New semester label",
                                    placeholder = "Monsoon Semester 2027–28 · NITC",
                                )
                                Text(
                                    text = "Saves your current attendance summary locally, clears courses for a fresh slate, and keeps friends & preferences.",
                                    fontSize = 11.5.sp,
                                    color = SlotOneColors.InkMuted,
                                    lineHeight = 16.sp,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .bounceClick { archivePromptOpen = false },
                                        shape = RoundedCornerShape(12.dp),
                                        color = SlotOneColors.SurfaceMuted,
                                    ) {
                                        Box(modifier = Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                                            Text("Cancel", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = SlotOneColors.InkSecondary)
                                        }
                                    }
                                    Surface(
                                        modifier = Modifier
                                            .weight(1.4f)
                                            .bounceClick(haptic = true) {
                                                onArchiveSemester(nextSemesterTitle)
                                                archivePromptOpen = false
                                                onDismiss()
                                            },
                                        shape = RoundedCornerShape(12.dp),
                                        color = SlotOneColors.AccentButton,
                                    ) {
                                        Box(modifier = Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                                            Text("Archive & rollover", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = SlotOneColors.OnAccent)
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Text(
                            text = "Add courses to export your schedule as .ics or archive a completed semester.",
                            fontSize = 12.sp,
                            color = SlotOneColors.InkMuted,
                        )
                    }

                    if (archivedSemesters.isNotEmpty()) {
                        HorizontalDivider(thickness = 0.75.dp, color = SlotOneColors.Hairline)
                        Text(
                            text = "Archived semesters (${archivedSemesters.size})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SlotOneColors.InkSecondary,
                        )
                        archivedSemesters.forEach { arch ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = arch.semesterName,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = SlotOneColors.InkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val pct = arch.overallPercentage?.let { "${it.toString().removeSuffix(".0")}%" } ?: "—"
                                    Text(
                                        text = "${arch.subjects.size} courses · $pct overall (${arch.totalPresent}/${arch.totalConducted})",
                                        fontSize = 11.5.sp,
                                        color = SlotOneColors.InkMuted,
                                    )
                                }
                                TextButton(onClick = { onDeleteArchive(arch.id) }) {
                                    Text("Delete", fontSize = 12.sp, color = SlotOneColors.Danger)
                                }
                            }
                        }
                    }
                }
            }

            // Workspace Data Controls
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .bounceClick(haptic = true, onClick = {
                        if (!confirmClear) {
                            confirmClear = true
                        } else {
                            onClearAllData()
                            onDismiss()
                        }
                    }),
                shape = RoundedCornerShape(16.dp),
                color = if (confirmClear) SlotOneColors.DangerButton else SlotOneColors.DangerSoft,
                tonalElevation = 0.dp,
                border = BorderStroke(0.85.dp, if (confirmClear) Color.Transparent else SlotOneColors.DangerBorder),
            ) {
                Box(modifier = Modifier.padding(vertical = 13.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = if (confirmClear) "Tap again to clear all courses & tasks" else "Clear All Data",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (confirmClear) SlotOneColors.OnDangerButton else SlotOneColors.Danger,
                    )
                }
            }
        }
    }
}
