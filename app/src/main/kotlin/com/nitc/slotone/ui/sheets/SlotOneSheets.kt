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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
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
import com.nitc.slotone.ui.theme.Appearance
import com.nitc.slotone.ui.theme.LocalAppearance
import com.nitc.slotone.ui.theme.LocalSetAppearance
import com.nitc.slotone.ui.theme.SlotOneColors
import com.nitc.slotone.ui.theme.palette
import com.nitc.slotone.ui.theme.paletteFor
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
private fun SlotOneTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    label: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = SlotOneColors.InkSecondary,
        )
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = {
                Text(placeholder, fontSize = 13.5.sp)
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = SlotOneColors.Surface,
                unfocusedContainerColor = SlotOneColors.SurfaceMuted,
                focusedBorderColor = SlotOneColors.Accent,
                unfocusedBorderColor = Color.Transparent,
                focusedTextColor = SlotOneColors.InkPrimary,
                unfocusedTextColor = SlotOneColors.InkPrimary,
                focusedPlaceholderColor = SlotOneColors.InkSubtle,
                unfocusedPlaceholderColor = SlotOneColors.InkSubtle,
                cursorColor = SlotOneColors.Accent,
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
                Text("Select", fontWeight = FontWeight.Bold, color = SlotOneColors.Accent)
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
                title = session.subject.name,
                subtitle = buildString {
                    append(if (session.state == SessionState.EXTRA) "Extra Class" else "Slot ${session.slotCode}")
                    append(" · $timeRange · ")
                    append(TimetableEngine.formatShortDate(session.date))
                    if (session.subject.instructor.isNotBlank()) {
                        append(" · ${session.subject.instructor}")
                    }
                },
                leading = {
                    Box(
                        modifier = Modifier
                            .width(5.dp)
                            .height(38.dp)
                            .clip(CircleShape)
                            .background(if (session.state == SessionState.CANCELED) SlotOneColors.Danger else palette.accent),
                    )
                },
                onClose = onDismiss,
            )

            // Friends sharing this exact NITC Slot 1 slot
            if (sharedWithFriends.isNotEmpty()) {
                val names = sharedWithFriends.take(3).joinToString(", ") { it.name.substringBefore(" ") }
                val extra = if (sharedWithFriends.size > 3) " +${sharedWithFriends.size - 3}" else ""
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(SlotOneColors.SafeSoft)
                        .border(0.8.dp, SlotOneColors.SafeBorder, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Same slot (${session.slotCode}) as $names$extra",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SlotOneColors.Safe,
                    )
                }
            }

            // Timetable Swap info pill
            if (session.swappedFromDay != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(SlotOneColors.AccentSoft)
                        .border(0.85.dp, SlotOneColors.AccentBorder, RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = null,
                        tint = SlotOneColors.Accent,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Scheduled per NITC Academic Calendar (${session.swappedFromDay.fullLabel}'s Timetable).",
                        fontSize = 11.5.sp,
                        color = SlotOneColors.Accent,
                    )
                }
            }

            // Canceled State Banner
            if (session.state == SessionState.CANCELED) {
                SurfaceCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    backgroundColor = SlotOneColors.DangerSoft,
                    borderColor = SlotOneColors.DangerBorder,
                ) {
                    Column(
                        modifier = Modifier.padding(15.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Class Canceled for this date",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            textDecoration = TextDecoration.LineThrough,
                            color = SlotOneColors.Danger,
                        )
                        Text(
                            text = session.override?.reason?.ifBlank { null }
                                ?: "Excluded from conducted attendance totals. Your Standard Timetable stays unchanged.",
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = SlotOneColors.Danger.copy(alpha = 0.88f),
                        )
                        if (session.override != null) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .bounceClick(haptic = true, onClick = {
                                        onRestoreSession(
                                            session.override.id,
                                            session.subject.name,
                                            session.date,
                                            session.periodId,
                                        )
                                        onDismiss()
                                    }),
                                shape = RoundedCornerShape(14.dp),
                                color = SlotOneColors.AccentButton,
                                tonalElevation = 0.dp,
                            ) {
                                Row(
                                    modifier = Modifier.padding(vertical = 13.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Replay,
                                        contentDescription = null,
                                        tint = SlotOneColors.OnAccent,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Restore Standard Class",
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = SlotOneColors.OnAccent,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Extra Class Banner
            if (session.state == SessionState.EXTRA) {
                SurfaceCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    backgroundColor = SlotOneColors.AccentSoft,
                    borderColor = SlotOneColors.AccentBorder,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = "One-Time Extra Class",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = SlotOneColors.Accent,
                            )
                            if (session.override != null && session.override.reason.isNotBlank()) {
                                Text(
                                    text = session.override.reason,
                                    fontSize = 11.5.sp,
                                    color = SlotOneColors.InkSecondary,
                                )
                            }
                        }
                        if (session.override != null) {
                            Surface(
                                modifier = Modifier.bounceClick(haptic = true, onClick = {
                                    onRemoveOverride(
                                        session.override.id,
                                        "Removed extra ${session.subject.name} session.",
                                    )
                                    onDismiss()
                                }),
                                shape = CircleShape,
                                color = SlotOneColors.Surface,
                                tonalElevation = 0.dp,
                                border = BorderStroke(0.85.dp, SlotOneColors.HairlineStrong),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Remove",
                                        tint = SlotOneColors.Danger,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = "Remove",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = SlotOneColors.Danger,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (!cancelMode && canMarkAttendance) {
                Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "ATTENDANCE STATUS",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            color = SlotOneColors.InkMuted,
                        )
                        if (session.attendance != null) {
                            Text(
                                text = "Clear mark",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SlotOneColors.Accent,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .bounceClick(haptic = true, onClick = {
                                        onClearAttendance(session.instanceId)
                                        onDismiss()
                                    })
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AttendanceActionTile(
                            label = "Present",
                            icon = Icons.Rounded.CheckCircle,
                            active = currentStatus == AttendanceStatus.PRESENT,
                            activeBg = SlotOneColors.SafeButton,
                            activeFg = SlotOneColors.OnSafeButton,
                            idleBg = SlotOneColors.SurfaceMuted,
                            idleFg = SlotOneColors.InkPrimary,
                            idleBorder = SlotOneColors.HairlineStrong,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                onMarkAttendance(session, AttendanceStatus.PRESENT, note)
                                onDismiss()
                            },
                        )
                        AttendanceActionTile(
                            label = "Absent",
                            icon = Icons.Rounded.Cancel,
                            active = currentStatus == AttendanceStatus.ABSENT,
                            activeBg = SlotOneColors.DangerButton,
                            activeFg = SlotOneColors.OnDangerButton,
                            idleBg = SlotOneColors.SurfaceMuted,
                            idleFg = SlotOneColors.InkPrimary,
                            idleBorder = SlotOneColors.HairlineStrong,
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
                            label = "Not Taken",
                            icon = Icons.Rounded.Schedule,
                            active = currentStatus == AttendanceStatus.NOT_TAKEN,
                            activeBg = SlotOneColors.AccentButton,
                            activeFg = SlotOneColors.OnAccent,
                            idleBg = SlotOneColors.SurfaceMuted,
                            idleFg = SlotOneColors.InkPrimary,
                            idleBorder = SlotOneColors.HairlineStrong,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                onMarkAttendance(session, AttendanceStatus.NOT_TAKEN, note)
                                onDismiss()
                            },
                        )
                        AttendanceActionTile(
                            label = "Cancel Class",
                            icon = Icons.Rounded.Block,
                            active = false,
                            activeBg = SlotOneColors.DangerButton,
                            activeFg = SlotOneColors.OnDangerButton,
                            idleBg = SlotOneColors.DangerSoft,
                            idleFg = SlotOneColors.Danger,
                            idleBorder = SlotOneColors.DangerBorder,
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

                    SlotOneTextField(
                        value = note,
                        onValueChange = { note = it.take(160) },
                        label = "Optional Note",
                        placeholder = "e.g., Surprise quiz, medical leave...",
                    )
                }
            } else if (cancelMode) {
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
                        Text(
                            text = "Cancel Class for ${TimetableEngine.formatDayAndTime(session.date, session.periodId)}",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = SlotOneColors.InkPrimary,
                        )
                        Text(
                            text = "Strikes this class off your live timetable for this date only and excludes it from attendance totals.",
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = SlotOneColors.InkSecondary,
                        )
                        SlotOneTextField(
                            value = cancelReason,
                            onValueChange = { cancelReason = it.take(160) },
                            label = "Cancellation Reason (Optional)",
                            placeholder = "e.g., Faculty on leave, Rain holiday...",
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .bounceClick(haptic = true, onClick = { cancelMode = false }),
                                shape = RoundedCornerShape(16.dp),
                                color = SlotOneColors.SurfaceMuted,
                                tonalElevation = 0.dp,
                                border = BorderStroke(0.85.dp, SlotOneColors.HairlineStrong),
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 14.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text("Back", fontWeight = FontWeight.SemiBold, color = SlotOneColors.InkSecondary)
                                }
                            }
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .bounceClick(haptic = true, onClick = {
                                        onCancelSession(session, cancelReason)
                                        onDismiss()
                                    }),
                                shape = RoundedCornerShape(16.dp),
                                color = SlotOneColors.DangerButton,
                                tonalElevation = 0.dp,
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 14.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text("Confirm Cancel", fontWeight = FontWeight.SemiBold, color = SlotOneColors.OnDangerButton)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AttendanceActionTile(
    label: String,
    icon: ImageVector,
    active: Boolean,
    activeBg: Color,
    activeFg: Color,
    idleBg: Color,
    idleFg: Color,
    idleBorder: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val bg by animateColorAsState(if (active) activeBg else idleBg, label = "attTileBg")
    val fg by animateColorAsState(if (active) activeFg else idleFg, label = "attTileFg")
    Surface(
        modifier = modifier.bounceClick(haptic = true, onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = bg,
        tonalElevation = 0.dp,
        border = if (!active) BorderStroke(0.85.dp, idleBorder) else null,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = fg,
                maxLines = 1,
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

            // NITC Slot System 1 Interactive Chip Picker
            SurfaceCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                backgroundColor = SlotOneColors.Surface,
                borderColor = SlotOneColors.Hairline,
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "NITC Slot System 1",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = SlotOneColors.InkPrimary,
                        )
                        StatusPill(
                            text = if (selectedSlots.isNotEmpty()) selectedSlots.joinToString(", ") else "Select slots",
                            bg = SlotOneColors.AccentSoft,
                            fg = SlotOneColors.Accent,
                            border = SlotOneColors.AccentBorder,
                            mono = true,
                        )
                    }

                    SlotGroupSection("Morning lectures", coreSlots, selectedSlots, occupiedByOther, toggleSlot)
                    SlotGroupSection("Electives  ·  08:00 and 17:00", electiveSlots, selectedSlots, occupiedByOther, toggleSlot)
                    SlotGroupSection("Labs  ·  14:00 – 16:50", labSlots, selectedSlots, occupiedByOther, toggleSlot)
                    SlotGroupSection("Short labs  ·  15:00 – 16:50", eveningSlots, selectedSlots, occupiedByOther, toggleSlot)
                }
            }

            // Smart Extra-to-Regular Transition Banner
            if (matchingExtraTransitions.isNotEmpty()) {
                SurfaceCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    backgroundColor = SlotOneColors.AccentSoft,
                    borderColor = SlotOneColors.AccentBorder,
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(Icons.Rounded.Info, null, tint = SlotOneColors.Accent, modifier = Modifier.size(16.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Extra Class Transition Handled Automatically",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = SlotOneColors.Accent,
                            )
                            matchingExtraTransitions.forEach { m ->
                                Text(
                                    text = "Slot ${m.slotCode} already has an Extra Class on ${TimetableEngine.formatShortDate(m.extraOverride.newDate)}. Regular ${m.slotCode} classes start from ${TimetableEngine.formatShortDate(m.recommendedEffectiveFrom)} so there are zero duplicates.",
                                    fontSize = 11.5.sp,
                                    color = SlotOneColors.InkPrimary,
                                    lineHeight = 15.5.sp,
                                )
                            }
                        }
                    }
                }
            }

            // Per-Slot Effective Start Dates (Partial Schedule)
            if (selectedSlots.isNotEmpty()) {
                val expandStartDates = showStartDates ||
                    matchingExtraTransitions.isNotEmpty() ||
                    (editingSubject != null && newlyAddedSlots.isNotEmpty())

                SurfaceCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    backgroundColor = SlotOneColors.Surface,
                    borderColor = SlotOneColors.Hairline,
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Slot Start Dates (Partial Schedule)",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SlotOneColors.InkPrimary,
                            )
                            if (!expandStartDates) {
                                Text(
                                    text = "Set start date",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SlotOneColors.Accent,
                                    modifier = Modifier.clickable { showStartDates = true },
                                )
                            }
                        }

                        if (!expandStartDates) {
                            Text(
                                text = "Selected slots apply to all instructional weeks.",
                                fontSize = 11.5.sp,
                                color = SlotOneColors.InkMuted,
                            )
                        } else {
                            val targets = if (editingSubject != null && newlyAddedSlots.isNotEmpty()) newlyAddedSlots else selectedSlots
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                SmallPresetChip("All weeks") {
                                    slotEffectiveFrom = slotEffectiveFrom - targets.toSet()
                                }
                                SmallPresetChip("From today") {
                                    slotEffectiveFrom = slotEffectiveFrom + targets.associateWith { todayIso }
                                }
                                SmallPresetChip("From next week (${TimetableEngine.formatShortDate(nextMondayIso)})", highlight = true) {
                                    slotEffectiveFrom = slotEffectiveFrom + targets.associateWith { nextMondayIso }
                                }
                            }

                            selectedSlots.forEach { sl ->
                                val dateVal = slotEffectiveFrom[sl].orEmpty()
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(sl, fontSize = 12.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = SlotOneColors.InkPrimary)
                                        Text(
                                            text = if (dateVal.isNotBlank()) "From ${TimetableEngine.formatShortDate(dateVal)}" else "All weeks",
                                            fontSize = 11.5.sp,
                                            color = SlotOneColors.InkSecondary,
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        SmallPresetChip(if (dateVal.isNotBlank()) "Change" else "Pick date") {
                                            datePickerForSlot = sl
                                        }
                                        if (dateVal.isNotBlank()) {
                                            SmallPresetChip("Clear") {
                                                slotEffectiveFrom = slotEffectiveFrom - sl
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Real-time Conflict Warning Banner
            if (conflicts.isNotEmpty()) {
                SurfaceCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    backgroundColor = SlotOneColors.WarningSoft,
                    borderColor = SlotOneColors.WarningBorder,
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(Icons.Rounded.WarningAmber, null, tint = SlotOneColors.Warning, modifier = Modifier.size(17.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "NITC Slot Timing Clash Detected",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = SlotOneColors.Warning,
                            )
                            conflicts.take(3).forEach { c ->
                                val msg = if (c.isSelfConflict) {
                                    "Slot ${c.slotCode} overlaps on ${c.day.shortLabel} ${c.periodId.startTime} with your own slot ${c.conflictingSlotCode}."
                                } else {
                                    "Slot ${c.slotCode} overlaps on ${c.day.shortLabel} ${c.periodId.startTime} with ${c.conflictingSubject.name} (${c.conflictingSlotCode})."
                                }
                                Text(msg, fontSize = 11.5.sp, color = SlotOneColors.Warning)
                            }
                        }
                    }
                }
            }

            // Color Swatch Picker
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text(
                    text = "Course color",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = SlotOneColors.InkMuted,
                )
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
                                    width = if (selected) 2.25.dp else 0.dp,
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
                Text(errorMsg!!, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = SlotOneColors.Danger)
            }

            // Footer Actions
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
                        }),
                    shape = RoundedCornerShape(16.dp),
                    color = SlotOneColors.AccentButton,
                    tonalElevation = 0.dp,
                ) {
                    Box(modifier = Modifier.padding(vertical = 15.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = if (editingSubject != null) "Save Changes" else "Add course",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SlotOneColors.OnAccent,
                        )
                    }
                }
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
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(text = title, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = SlotOneColors.InkMuted)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items.forEach { slot ->
                val active = selectedSlots.contains(slot.code)
                val takenBy = occupiedByOther[slot.code]
                val bg = if (active) SlotOneColors.Action else SlotOneColors.SurfaceMuted
                val fg = when {
                    active -> SlotOneColors.OnAction
                    takenBy != null -> SlotOneColors.InkMuted
                    else -> SlotOneColors.InkPrimary
                }
                Surface(
                    modifier = Modifier.bounceClick(haptic = true) { onToggle(slot.code) },
                    shape = RoundedCornerShape(9.dp),
                    color = bg,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = slot.code,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = fg,
                        )
                        if (takenBy != null && !active) {
                            Text(
                                text = "· $takenBy",
                                fontSize = 10.sp,
                                color = SlotOneColors.InkMuted,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallPresetChip(
    label: String,
    highlight: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier.bounceClick(haptic = true, onClick = onClick),
        shape = CircleShape,
        color = if (highlight) SlotOneColors.AccentSoft else SlotOneColors.SurfaceMuted,
        tonalElevation = 0.dp,
        border = BorderStroke(0.75.dp, if (highlight) SlotOneColors.AccentBorder else SlotOneColors.Hairline),
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (highlight) SlotOneColors.Accent else SlotOneColors.InkSecondary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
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
                title = "Add Extra Class",
                subtitle = "One-time session without changing your Standard Timetable.",
                onClose = onDismiss,
            )

            // Subject Selector Chips
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(
                    text = "SUBJECT",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = SlotOneColors.InkMuted,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    subjects.forEach { s ->
                        val active = s.id == subjectId
                        val pal = s.color.palette()
                        Surface(
                            modifier = Modifier.bounceClick(haptic = true, onClick = { subjectId = s.id }),
                            shape = CircleShape,
                            color = if (active) SlotOneColors.AccentButton else SlotOneColors.SurfaceMuted,
                            tonalElevation = 0.dp,
                            border = if (!active) BorderStroke(0.8.dp, SlotOneColors.Hairline) else null,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(if (active) SlotOneColors.OnAccent else pal.accent),
                                )
                                Text(
                                    text = s.name,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (active) SlotOneColors.OnAccent else SlotOneColors.InkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            // Date Quick Pills + Picker
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "DATE",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = SlotOneColors.InkMuted,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf("Today" to todayIso, "Tomorrow" to tomorrowIso, "Day After" to dayAfterIso).forEach { (label, valIso) ->
                        val active = dateIso == valIso
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .bounceClick(haptic = true, onClick = { dateIso = valIso }),
                            shape = CircleShape,
                            color = if (active) SlotOneColors.AccentButton else SlotOneColors.SurfaceMuted,
                            tonalElevation = 0.dp,
                            border = if (!active) BorderStroke(0.8.dp, SlotOneColors.Hairline) else null,
                        ) {
                            Box(modifier = Modifier.padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (active) SlotOneColors.OnAccent else SlotOneColors.InkSecondary,
                                )
                            }
                        }
                    }
                }
                SurfaceCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    backgroundColor = SlotOneColors.Surface,
                    borderColor = SlotOneColors.Hairline,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .bounceClick(haptic = true, onClick = { showDatePicker = true })
                            .padding(horizontal = 14.dp, vertical = 13.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = TimetableEngine.formatFullDate(dateIso),
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SlotOneColors.InkPrimary,
                        )
                        Icon(Icons.Rounded.CalendarMonth, "Pick date", tint = SlotOneColors.Accent, modifier = Modifier.size(18.dp))
                    }
                }
            }

            // Time Slot Selector
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "TIME SLOT",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        color = SlotOneColors.InkMuted,
                    )
                    val canonicalLabel = overlapCheck?.canonicalSlotLabel
                    if (!canonicalLabel.isNullOrBlank()) {
                        Text(
                            text = "NITC Slot $canonicalLabel",
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = SlotOneColors.Accent,
                        )
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    NitcSlots.ALL_PERIODS.forEach { p ->
                        val active = periodId == p
                        Surface(
                            modifier = Modifier.bounceClick(haptic = true, onClick = { periodId = p }),
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) SlotOneColors.AccentButton else SlotOneColors.SurfaceMuted,
                            tonalElevation = 0.dp,
                            border = if (!active) BorderStroke(0.8.dp, SlotOneColors.Hairline) else null,
                        ) {
                            Text(
                                text = p.shortTime,
                                fontSize = 11.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                                color = if (active) SlotOneColors.OnAccent else SlotOneColors.InkPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }

            // Overlap / Freed Slot Smart Banner
            when {
                overlapCheck?.isDuplicateSameSubject == true -> {
                    SurfaceCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        backgroundColor = SlotOneColors.DangerSoft,
                        borderColor = SlotOneColors.DangerBorder,
                    ) {
                        Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.ErrorOutline, null, tint = SlotOneColors.Danger, modifier = Modifier.size(16.dp))
                            Text(overlapCheck.duplicateReason.orEmpty(), fontSize = 12.sp, color = SlotOneColors.Danger)
                        }
                    }
                }
                overlapCheck != null && overlapCheck.conflictingSessions.isNotEmpty() -> {
                    val clash = overlapCheck.conflictingSessions.first()
                    SurfaceCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        backgroundColor = SlotOneColors.WarningSoft,
                        borderColor = SlotOneColors.WarningBorder,
                    ) {
                        Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.WarningAmber, null, tint = SlotOneColors.Warning, modifier = Modifier.size(16.dp))
                            Text(
                                "Overlaps with ${clash.subject.name} (${NitcSlots.getPeriodTimeRange(clash.periodId, clash.spanPeriods)}). You can still add it if needed.",
                                fontSize = 12.sp,
                                color = SlotOneColors.Warning,
                            )
                        }
                    }
                }
                freedByCancel != null -> {
                    SurfaceCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        backgroundColor = SlotOneColors.SafeSoft,
                        borderColor = SlotOneColors.SafeBorder,
                    ) {
                        Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.CheckCircle, null, tint = SlotOneColors.Safe, modifier = Modifier.size(16.dp))
                            Text(
                                "This slot is open because ${freedByCancel.subject.name} was canceled.",
                                fontSize = 12.sp,
                                color = SlotOneColors.Safe,
                            )
                        }
                    }
                }
            }

            SlotOneTextField(
                value = reason,
                onValueChange = { reason = it.take(160) },
                label = "Note (Optional)",
                placeholder = "e.g., A1+ trial class, pre-midsem revision",
            )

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
                val blocked = subjectId.isBlank() || overlapCheck?.isDuplicateSameSubject == true
                Surface(
                    modifier = Modifier
                        .weight(1.35f)
                        .bounceClick(
                            enabled = !blocked,
                            haptic = true,
                            onClick = {
                                if (onAddExtra(subjectId, dateIso, periodId, reason)) {
                                    onDismiss()
                                }
                            },
                        ),
                    shape = RoundedCornerShape(16.dp),
                    color = if (blocked) SlotOneColors.SurfaceMuted else SlotOneColors.AccentButton,
                    tonalElevation = 0.dp,
                    border = if (blocked) BorderStroke(0.85.dp, SlotOneColors.Hairline) else null,
                ) {
                    Box(modifier = Modifier.padding(vertical = 15.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Add Extra Class",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (blocked) SlotOneColors.InkSubtle else SlotOneColors.OnAccent,
                        )
                    }
                }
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

            AppearancePicker()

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


@Composable
private fun AppearancePicker() {
    val current = LocalAppearance.current
    val change = LocalSetAppearance.current
    val c = SlotOneColors
    // The open sheet has its own window. Its system icons otherwise keep the previous appearance.
    val view = LocalView.current
    LaunchedEffect(view, c.dark) {
        val window = (view.parent as? DialogWindowProvider)?.window ?: return@LaunchedEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !c.dark
            isAppearanceLightNavigationBars = !c.dark
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Appearance", color = c.InkPrimary, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Appearance.entries.forEach { mode ->
                val selected = current == mode
                val shape = RoundedCornerShape(16.dp)
                Column(
                    Modifier.weight(1f).clip(shape)
                        .background(if (selected) c.AccentSoft else c.SurfaceSubtle)
                        .border(if (selected) 1.5.dp else 1.dp, if (selected) c.Accent else c.Hairline, shape)
                        .selectable(selected, role = Role.RadioButton) { change(mode) }.padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))) {
                        // System shows both halves of the same sample week.
                        repeat(2) { side ->
                            val dark = mode == Appearance.Dark || (mode == Appearance.System && side == 1)
                            val preview = paletteFor(dark)
                            Column(Modifier.weight(1f).background(preview.Canvas)
                                .padding(start = if (side == 0) 8.dp else 2.dp,
                                    end = if (side == 0) 2.dp else 8.dp, top = 9.dp, bottom = 9.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Box(Modifier.fillMaxWidth(if (side == 0) .85f else .45f).height(4.dp)
                                    .background(if (side == 0) preview.InkPrimary else preview.InkMuted, CircleShape))
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    repeat(2) { i ->
                                        Box(Modifier.weight(1f).height(15.dp)
                                            .background(if (side == i) preview.DateFill else preview.SurfaceHighlight,
                                                RoundedCornerShape(4.dp)))
                                    }
                                }
                            }
                        }
                    }
                    Text(mode.name, fontSize = 13.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) c.Accent else c.InkSecondary)
                }
            }
        }
    }
}
