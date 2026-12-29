package com.nitc.slotone.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nitc.slotone.data.NitcSlots
import com.nitc.slotone.model.AcademicDayInfo
import com.nitc.slotone.model.AttendanceStatus
import com.nitc.slotone.model.DayScheduleBundle
import com.nitc.slotone.model.PeriodId
import com.nitc.slotone.model.ResolvedClassSession
import com.nitc.slotone.model.SessionState
import com.nitc.slotone.model.StandardTimetableCell
import com.nitc.slotone.model.WeekdayKey
import com.nitc.slotone.ui.theme.SlotOneColors
import com.nitc.slotone.ui.theme.palette
import com.nitc.slotone.ui.theme.tone

@Composable
fun LiveTimetableSheetCard(
    days: List<DayScheduleBundle>,
    todayIso: String,
    fullscreenTitle: String,
    fullscreenOpen: Boolean,
    onDismissFullscreen: () -> Unit,
    onSelectSession: (ResolvedClassSession) -> Unit,
    onTapEmptyCell: (dateIso: String, periodId: PeriodId) -> Unit,
    onTapNonInstructionalRow: (AcademicDayInfo) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = SlotOneColors.Surface,
        border = BorderStroke(0.75.dp, SlotOneColors.Hairline),
    ) {
        LiveSheetMatrix(
            days = days,
            todayIso = todayIso,
            compact = false,
            onSelectSession = onSelectSession,
            onTapEmptyCell = onTapEmptyCell,
            onTapNonInstructionalRow = onTapNonInstructionalRow,
        )
    }

    if (fullscreenOpen) {
        LandscapeFullscreenSheetDialog(
            title = fullscreenTitle,
            onDismiss = onDismissFullscreen,
        ) {
            LiveSheetMatrix(
                days = days,
                todayIso = todayIso,
                compact = true,
                onSelectSession = {
                    onDismissFullscreen()
                    onSelectSession(it)
                },
                onTapEmptyCell = { d, p ->
                    onDismissFullscreen()
                    onTapEmptyCell(d, p)
                },
                onTapNonInstructionalRow = {
                    onDismissFullscreen()
                    onTapNonInstructionalRow(it)
                },
            )
        }
    }
}

@Composable
fun StandardTimetableSheetCard(
    cells: List<StandardTimetableCell>,
    showSlotCodes: Boolean,
    fullscreenOpen: Boolean,
    onDismissFullscreen: () -> Unit,
    onEditSubject: (StandardTimetableCell) -> Unit,
    onAssignSlot: (slotCode: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val lookup = remember(cells) {
        cells.associateBy { "${it.day.name}_${it.periodId.name}" }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = SlotOneColors.Surface,
        border = BorderStroke(0.75.dp, SlotOneColors.Hairline),
    ) {
        StandardSheetMatrix(
            lookup = lookup,
            showSlotCodes = showSlotCodes,
            compact = false,
            onEditSubject = onEditSubject,
            onAssignSlot = onAssignSlot,
        )
    }

    if (fullscreenOpen) {
        LandscapeFullscreenSheetDialog(
            title = "NITC Slot System 1",
            onDismiss = onDismissFullscreen,
        ) {
            StandardSheetMatrix(
                lookup = lookup,
                showSlotCodes = showSlotCodes,
                compact = true,
                onEditSubject = {
                    onDismissFullscreen()
                    onEditSubject(it)
                },
                onAssignSlot = {
                    onDismissFullscreen()
                    onAssignSlot(it)
                },
            )
        }
    }
}

@Composable
private fun LiveSheetMatrix(
    days: List<DayScheduleBundle>,
    todayIso: String,
    compact: Boolean,
    onSelectSession: (ResolvedClassSession) -> Unit,
    onTapEmptyCell: (dateIso: String, periodId: PeriodId) -> Unit,
    onTapNonInstructionalRow: (AcademicDayInfo) -> Unit,
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(6.dp),
    ) {
        val availableWidth = maxWidth
        val availableHeight = maxHeight
        val dayColWidth = (availableWidth * 0.105f).coerceIn(36.dp, 62.dp)
        val lunchColWidth = (availableWidth * 0.032f).coerceIn(10.dp, 26.dp)
        val periodColWidth = ((availableWidth - dayColWidth - lunchColWidth) / 9f).coerceAtLeast(26.dp)

        val headerHeight = if (compact) 30.dp else 28.dp
        val rowCount = days.size.coerceAtLeast(1)
        val rowHeight = if (compact && availableHeight != Dp.Unspecified && availableHeight > 220.dp) {
            ((availableHeight - headerHeight) / rowCount.toFloat()).coerceIn(50.dp, 74.dp)
        } else {
            54.dp
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            // Clean minimal time header row
            Row(modifier = Modifier.height(headerHeight), verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.width(dayColWidth), contentAlignment = Alignment.Center) {
                    Text(
                        text = "",
                        fontSize = 9.sp,
                        color = SlotOneColors.InkMuted,
                    )
                }
                NitcSlots.MORNING_PERIODS.forEach { period ->
                    PeriodHeaderText(period, periodColWidth, compact)
                }
                Box(modifier = Modifier.width(lunchColWidth), contentAlignment = Alignment.Center) {
                    Text(
                        text = "·",
                        fontSize = 11.sp,
                        color = SlotOneColors.InkMuted,
                    )
                }
                NitcSlots.AFTERNOON_PERIODS.forEach { period ->
                    PeriodHeaderText(period, periodColWidth, compact)
                }
            }

            HorizontalDivider(thickness = 0.6.dp, color = SlotOneColors.Hairline)

            days.forEachIndexed { rowIdx, dayBundle ->
                val isToday = dayBundle.date == todayIso
                val info = dayBundle.academicDay
                val hasAnySessions = dayBundle.sessions.isNotEmpty()

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(rowHeight),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Minimal Day Label Cell
                    Box(
                        modifier = Modifier
                            .width(dayColWidth)
                            .fillMaxHeight()
                            .padding(vertical = 3.dp, horizontal = 2.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                when {
                                    isToday -> SlotOneColors.Action
                                    info.isTimetableSwap -> SlotOneColors.AccentSoft
                                    else -> Color.Transparent
                                }
                            )
                            .clickable { onTapNonInstructionalRow(info) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = dayBundle.day.shortLabel,
                                fontSize = if (compact) 11.sp else 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = when {
                                    isToday -> SlotOneColors.OnAction
                                    info.isTimetableSwap -> SlotOneColors.Accent
                                    else -> SlotOneColors.InkPrimary
                                },
                                lineHeight = 11.sp,
                            )
                            if (info.isTimetableSwap && info.followsWeekday != null) {
                                Text(
                                    text = info.followsWeekday.name,
                                    fontSize = 7.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isToday) SlotOneColors.OnAction.copy(alpha = .8f) else SlotOneColors.Accent,
                                    lineHeight = 8.sp,
                                )
                            } else if (info.instructionalDayNumber != null) {
                                Text(
                                    text = "D${info.instructionalDayNumber}",
                                    fontSize = 7.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = if (isToday) SlotOneColors.OnAction.copy(alpha = .7f) else SlotOneColors.InkMuted,
                                    lineHeight = 9.sp,
                                )
                            }
                        }
                    }

                    // Row Content
                    if (!info.hasRegularClasses && !hasAnySessions) {
                        val tone = info.kind.tone()
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(horizontal = 3.dp, vertical = 4.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(tone.bg)
                                .clickable { onTapNonInstructionalRow(info) }
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(tone.dot))
                                Text(
                                    text = info.title,
                                    fontSize = if (compact) 12.sp else 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = tone.fg,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    } else {
                        val p7 = dayBundle.sessions.filter { it.periodId == PeriodId.P7 }
                        val p8 = dayBundle.sessions.filter { it.periodId == PeriodId.P8 }
                        val p9 = dayBundle.sessions.filter { it.periodId == PeriodId.P9 }
                        val collapseLab = p7.size == 1 && p7[0].spanPeriods == 3 && p8.isEmpty() && p9.isEmpty()

                        NitcSlots.MORNING_PERIODS.forEach { period ->
                            LiveTileCell(
                                sessions = dayBundle.sessions.filter { it.periodId == period },
                                cellWidth = periodColWidth,
                                compact = compact,
                                onSelectSession = onSelectSession,
                                onTapEmpty = { onTapEmptyCell(dayBundle.date, period) },
                            )
                        }

                        // Subtle Lunch Spacer
                        Box(
                            modifier = Modifier
                                .width(lunchColWidth)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(18.dp)
                                    .background(SlotOneColors.Hairline),
                            )
                        }

                        if (collapseLab) {
                            LiveTileCell(
                                sessions = p7,
                                cellWidth = periodColWidth * 3,
                                compact = compact,
                                onSelectSession = onSelectSession,
                                onTapEmpty = { onTapEmptyCell(dayBundle.date, PeriodId.P7) },
                            )
                            LiveTileCell(
                                sessions = dayBundle.sessions.filter { it.periodId == PeriodId.P10 },
                                cellWidth = periodColWidth,
                                compact = compact,
                                onSelectSession = onSelectSession,
                                onTapEmpty = { onTapEmptyCell(dayBundle.date, PeriodId.P10) },
                            )
                        } else {
                            NitcSlots.AFTERNOON_PERIODS.forEach { period ->
                                LiveTileCell(
                                    sessions = dayBundle.sessions.filter { it.periodId == period },
                                    cellWidth = periodColWidth,
                                    compact = compact,
                                    onSelectSession = onSelectSession,
                                    onTapEmpty = { onTapEmptyCell(dayBundle.date, period) },
                                )
                            }
                        }
                    }
                }

                if (rowIdx < days.lastIndex) {
                    HorizontalDivider(thickness = 0.5.dp, color = SlotOneColors.Hairline.copy(alpha = 0.7f))
                }
            }
        }
    }
}

@Composable
private fun StandardSheetMatrix(
    lookup: Map<String, StandardTimetableCell>,
    showSlotCodes: Boolean,
    compact: Boolean,
    onEditSubject: (StandardTimetableCell) -> Unit,
    onAssignSlot: (slotCode: String) -> Unit,
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(6.dp),
    ) {
        val availableWidth = maxWidth
        val availableHeight = maxHeight
        val dayColWidth = (availableWidth * 0.105f).coerceIn(36.dp, 62.dp)
        val lunchColWidth = (availableWidth * 0.032f).coerceIn(10.dp, 26.dp)
        val periodColWidth = ((availableWidth - dayColWidth - lunchColWidth) / 9f).coerceAtLeast(26.dp)

        val headerHeight = if (compact) 30.dp else 28.dp
        val rowHeight = if (compact && availableHeight != Dp.Unspecified && availableHeight > 220.dp) {
            ((availableHeight - headerHeight) / 5f).coerceIn(50.dp, 74.dp)
        } else {
            54.dp
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.height(headerHeight), verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.width(dayColWidth))
                NitcSlots.MORNING_PERIODS.forEach { PeriodHeaderText(it, periodColWidth, compact) }
                Box(modifier = Modifier.width(lunchColWidth), contentAlignment = Alignment.Center) {
                    Text("·", fontSize = 11.sp, color = SlotOneColors.InkMuted)
                }
                NitcSlots.AFTERNOON_PERIODS.forEach { PeriodHeaderText(it, periodColWidth, compact) }
            }

            HorizontalDivider(thickness = 0.6.dp, color = SlotOneColors.Hairline)

            NitcSlots.WEEKDAYS.forEachIndexed { idx, day ->
                val labAtP7 = lookup["${day.name}_${PeriodId.P7.name}"]
                val has3HrLab = labAtP7 != null && labAtP7.spanPeriods == 3

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(rowHeight),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(modifier = Modifier.width(dayColWidth), contentAlignment = Alignment.Center) {
                        Text(
                            text = day.shortLabel,
                            fontSize = if (compact) 11.sp else 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = SlotOneColors.InkPrimary,
                        )
                    }

                    NitcSlots.MORNING_PERIODS.forEach { period ->
                        StandardTileCell(
                            day = day,
                            periodId = period,
                            assigned = lookup["${day.name}_${period.name}"],
                            showSlotCodes = showSlotCodes,
                            cellWidth = periodColWidth,
                            compact = compact,
                            onEdit = onEditSubject,
                            onAssign = onAssignSlot,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .width(lunchColWidth)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(18.dp)
                                .background(SlotOneColors.Hairline),
                        )
                    }

                    if (has3HrLab) {
                        StandardTileCell(
                            day = day,
                            periodId = PeriodId.P7,
                            assigned = labAtP7,
                            showSlotCodes = showSlotCodes,
                            cellWidth = periodColWidth * 3,
                            compact = compact,
                            onEdit = onEditSubject,
                            onAssign = onAssignSlot,
                        )
                        StandardTileCell(
                            day = day,
                            periodId = PeriodId.P10,
                            assigned = lookup["${day.name}_${PeriodId.P10.name}"],
                            showSlotCodes = showSlotCodes,
                            cellWidth = periodColWidth,
                            compact = compact,
                            onEdit = onEditSubject,
                            onAssign = onAssignSlot,
                        )
                    } else {
                        NitcSlots.AFTERNOON_PERIODS.forEach { period ->
                            StandardTileCell(
                                day = day,
                                periodId = period,
                                assigned = lookup["${day.name}_${period.name}"],
                                showSlotCodes = showSlotCodes,
                                cellWidth = periodColWidth,
                                compact = compact,
                                onEdit = onEditSubject,
                                onAssign = onAssignSlot,
                            )
                        }
                    }
                }

                if (idx < NitcSlots.WEEKDAYS.lastIndex) {
                    HorizontalDivider(thickness = 0.5.dp, color = SlotOneColors.Hairline.copy(alpha = 0.7f))
                }
            }
        }
    }
}

@Composable
private fun PeriodHeaderText(
    period: PeriodId,
    width: Dp,
    compact: Boolean,
) {
    Box(
        modifier = Modifier.width(width),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (compact) period.shortTime else period.shortTime.substringBefore("-"),
            fontSize = if (compact) 10.sp else 9.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Medium,
            color = SlotOneColors.InkMuted,
            maxLines = 1,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun LiveTileCell(
    sessions: List<ResolvedClassSession>,
    cellWidth: Dp,
    compact: Boolean,
    onSelectSession: (ResolvedClassSession) -> Unit,
    onTapEmpty: () -> Unit,
) {
    Box(
        modifier = Modifier
            .width(cellWidth)
            .fillMaxHeight()
            .padding(2.dp),
    ) {
        if (sessions.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(8.dp))
                    .background(SlotOneColors.SurfaceSubtle.copy(alpha = 0.65f))
                    .clickable(onClick = onTapEmpty),
            )
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                sessions.forEach { session ->
                    val pal = session.subject.color.palette()
                    val isCanceled = session.state == SessionState.CANCELED
                    val isExtra = session.state == SessionState.EXTRA
                    val shortLabel = NitcSlots.getShortSubjectLabel(session.subject.name)

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .clipToBounds()
                            .background(if (isCanceled) SlotOneColors.DangerSoft else pal.fill)
                            .then(
                                if (isExtra && !isCanceled) {
                                    Modifier.drawBehind {
                                        drawRoundRect(
                                            color = pal.accent,
                                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(9.dp.toPx()),
                                            style = Stroke(
                                                width = 1.2.dp.toPx(),
                                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 4f)),
                                            ),
                                        )
                                    }
                                } else {
                                    Modifier
                                }
                            )
                            .clickable { onSelectSession(session) }
                            .padding(horizontal = 2.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isCanceled) {
                            DiagonalHatchOverlay(modifier = Modifier.fillMaxSize())
                        }

                        // Subtle accent top dot or attendance indicator
                        if (!isCanceled && session.attendance != null) {
                            val (dotBg, dotIcon) = when (session.attendance.status) {
                                AttendanceStatus.PRESENT -> SlotOneColors.Safe to Icons.Rounded.Check
                                AttendanceStatus.ABSENT -> SlotOneColors.Danger to Icons.Rounded.Close
                                AttendanceStatus.NOT_TAKEN -> SlotOneColors.InkMuted to Icons.Rounded.Remove
                                AttendanceStatus.CANCELED -> SlotOneColors.Danger to Icons.Rounded.Close
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(2.dp)
                                    .size(if (compact) 11.dp else 9.dp)
                                    .clip(CircleShape)
                                    .background(dotBg),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = dotIcon,
                                    contentDescription = null,
                                    tint = SlotOneColors.OnAction,
                                    modifier = Modifier.size(if (compact) 7.5.dp else 6.5.dp),
                                )
                            }
                        }

                        Text(
                            text = shortLabel,
                            fontSize = if (compact) 11.sp else 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isCanceled) SlotOneColors.Danger.copy(alpha = 0.65f) else pal.onFill,
                            textDecoration = if (isCanceled) TextDecoration.LineThrough else TextDecoration.None,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = if (compact) 12.sp else 10.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StandardTileCell(
    day: WeekdayKey,
    periodId: PeriodId,
    assigned: StandardTimetableCell?,
    showSlotCodes: Boolean,
    cellWidth: Dp,
    compact: Boolean,
    onEdit: (StandardTimetableCell) -> Unit,
    onAssign: (slotCode: String) -> Unit,
) {
    val refSlotLabel = NitcSlots.STANDARD_MATRIX_SLOT_LABELS[day]?.get(periodId).orEmpty()
    val primarySlot = refSlotLabel.substringBefore(" / ")

    Box(
        modifier = Modifier
            .width(cellWidth)
            .fillMaxHeight()
            .padding(2.dp),
    ) {
        if (assigned != null) {
            val pal = assigned.subject.color.palette()
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(9.dp))
                    .background(pal.fill)
                    .clickable { onEdit(assigned) }
                    .padding(horizontal = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = NitcSlots.getShortSubjectLabel(assigned.subject.name),
                        fontSize = if (compact) 11.sp else 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = pal.onFill,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = if (compact) 12.sp else 10.sp,
                    )
                    if (showSlotCodes) {
                        Text(
                            text = assigned.slotCode,
                            fontSize = if (compact) 9.sp else 8.sp,
                            fontFamily = FontFamily.Monospace,
                            color = pal.accent,
                            lineHeight = 8.sp,
                        )
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(8.dp))
                    .background(SlotOneColors.SurfaceSubtle.copy(alpha = 0.65f))
                    .clickable { onAssign(primarySlot) },
                contentAlignment = Alignment.Center,
            ) {
                if (showSlotCodes) {
                    Text(
                        text = primarySlot,
                        fontSize = if (compact) 9.5.sp else 8.5.sp,
                        fontFamily = FontFamily.Monospace,
                        color = SlotOneColors.InkMuted,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun LandscapeFullscreenSheetDialog(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(SlotOneColors.Canvas),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .layout { measurable, constraints ->
                        val swapped = constraints.copy(
                            minWidth = constraints.minHeight,
                            maxWidth = constraints.maxHeight,
                            minHeight = constraints.minWidth,
                            maxHeight = constraints.maxWidth,
                        )
                        val placeable = measurable.measure(swapped)
                        layout(placeable.height, placeable.width) {
                            placeable.place(
                                x = (placeable.height - placeable.width) / 2,
                                y = (placeable.width - placeable.height) / 2,
                            )
                        }
                    }
                    .rotate(90f)
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = title,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = SlotOneColors.InkPrimary,
                    )
                    Surface(
                        modifier = Modifier.bounceClick(onClick = onDismiss),
                        shape = CircleShape,
                        color = SlotOneColors.Surface,
                        border = BorderStroke(0.75.dp, SlotOneColors.Hairline),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.CloseFullscreen, "Close", tint = SlotOneColors.InkSecondary, modifier = Modifier.size(14.dp))
                            Text("Close", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = SlotOneColors.InkPrimary)
                        }
                    }
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    shape = RoundedCornerShape(18.dp),
                    color = SlotOneColors.Surface,
                    border = BorderStroke(0.75.dp, SlotOneColors.Hairline),
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        content()
                    }
                }
            }
        }
    }
}
