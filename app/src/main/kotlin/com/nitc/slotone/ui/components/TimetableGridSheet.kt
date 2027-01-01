package com.nitc.slotone.ui.components

import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.View
import android.view.Window
import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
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
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowInsetsControllerCompat
import com.nitc.slotone.data.NitcSlots
import com.nitc.slotone.model.AcademicDayInfo
import com.nitc.slotone.model.AttendanceStatus
import com.nitc.slotone.model.DayScheduleBundle
import com.nitc.slotone.model.PeriodId
import com.nitc.slotone.model.ResolvedClassSession
import com.nitc.slotone.model.SessionState
import com.nitc.slotone.model.StandardTimetableCell
import com.nitc.slotone.model.WeekdayKey
import com.nitc.slotone.ui.theme.DmSans
import com.nitc.slotone.ui.theme.SlotOneColors
import com.nitc.slotone.ui.theme.palette
import com.nitc.slotone.ui.theme.tone
import java.time.DayOfWeek

private val SheetFrameShape = RoundedCornerShape(6.dp)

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
        shape = SheetFrameShape,
        color = SlotOneColors.Surface,
        border = BorderStroke(0.85.dp, SlotOneColors.HairlineStrong),
        shadowElevation = 0.dp,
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
            showLiveLegend = true,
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
        shape = SheetFrameShape,
        color = SlotOneColors.Surface,
        border = BorderStroke(0.85.dp, SlotOneColors.HairlineStrong),
        shadowElevation = 0.dp,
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
            showLiveLegend = false,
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
    val clock = currentMinute()
    val nowMinutes = clock.hour * 60 + clock.minute
    val hasTodayInWeek = remember(days, todayIso) { days.any { it.date == todayIso } }
    val activePeriod = remember(nowMinutes, hasTodayInWeek) {
        if (!hasTodayInWeek) null
        else NitcSlots.ALL_PERIODS.firstOrNull { nowMinutes in it.startMinutes until it.endMinutes }
    }
    val c = SlotOneColors

    BoxWithConstraints(
        modifier = Modifier.then(if (compact) Modifier.fillMaxSize() else Modifier.fillMaxWidth()),
    ) {
        val availableWidth = maxWidth
        val availableHeight = maxHeight
        val dayColWidth = (availableWidth * 0.115f).coerceIn(36.dp, 62.dp)
        val lunchColWidth = (availableWidth * 0.024f).coerceIn(7.dp, 16.dp)
        val periodColWidth = (availableWidth - dayColWidth - lunchColWidth) / 9f

        val headerHeight = if (compact) 26.dp else 28.dp
        val dividerThickness = 0.75.dp
        val rowCount = days.size.coerceAtLeast(1)
        val rowHeight = if (compact && availableHeight != Dp.Unspecified && availableHeight > 120.dp) {
            computeLandscapeRowHeight(
                availableHeight = availableHeight,
                headerHeight = headerHeight + 1.dp,
                spacerHeight = 0.dp,
                dividerThickness = dividerThickness,
                rowCount = rowCount,
            )
        } else {
            62.dp
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            PeriodHeaderBand(
                dayColWidth = dayColWidth,
                periodColWidth = periodColWidth,
                lunchColWidth = lunchColWidth,
                headerHeight = headerHeight,
                compact = compact,
                activePeriod = activePeriod,
            )

            HorizontalDivider(thickness = 1.dp, color = c.HairlineStrong)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .printedTimetableGrid(
                        dayColWidth = dayColWidth,
                        periodColWidth = periodColWidth,
                        lunchColWidth = lunchColWidth,
                        gridLineColor = c.GridLine,
                        lunchFillColor = c.Canvas,
                        lunchEdgeColor = c.HairlineStrong,
                    ),
            ) {
                days.forEachIndexed { rowIdx, dayBundle ->
                    val isToday = dayBundle.date == todayIso
                    val info = dayBundle.academicDay
                    val hasAnySessions = dayBundle.sessions.isNotEmpty()

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(rowHeight)
                            .background(if (isToday) c.SheetTodayBg.copy(alpha = 0.30f) else Color.Transparent),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val dayDescription = buildString {
                            append(dayBundle.day.fullLabel)
                            if (info.instructionalDayNumber != null) {
                                append(", Day ${info.instructionalDayNumber}")
                            }
                            if (info.isTimetableSwap && info.followsWeekday != null) {
                                append(", follows ${info.followsWeekday.fullLabel} timetable")
                            } else if (!info.hasRegularClasses) {
                                append(", ${info.title}")
                            }
                        }

                        Box(
                            modifier = Modifier
                                .width(dayColWidth)
                                .fillMaxHeight()
                                .drawBehind {
                                    if (isToday) {
                                        drawRect(
                                            color = c.Accent,
                                            topLeft = Offset.Zero,
                                            size = Size(2.5.dp.toPx(), size.height),
                                        )
                                    }
                                }
                                .semantics(mergeDescendants = true) { contentDescription = dayDescription }
                                .clickable { onTapNonInstructionalRow(info) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(1.5.dp),
                            ) {
                                Text(
                                    text = dayBundle.day.shortLabel,
                                    fontSize = if (compact) 11.sp else 10.sp,
                                    fontWeight = if (isToday || info.isTimetableSwap) FontWeight.Bold else FontWeight.SemiBold,
                                    letterSpacing = 0.2.sp,
                                    color = when {
                                        isToday || info.isTimetableSwap -> c.Accent
                                        else -> c.InkPrimary
                                    },
                                    lineHeight = 11.sp,
                                    maxLines = 1,
                                )
                                if (info.isTimetableSwap && info.followsWeekday != null) {
                                    Text(
                                        text = "→${info.followsWeekday.name}",
                                        fontSize = if (compact) 7.5.sp else 7.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = c.Accent,
                                        lineHeight = 8.5.sp,
                                        maxLines = 1,
                                    )
                                } else if (info.instructionalDayNumber != null) {
                                    Text(
                                        text = "D${info.instructionalDayNumber}",
                                        fontSize = 8.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Medium,
                                        color = if (isToday) c.Accent.copy(alpha = 0.85f) else c.InkSubtle,
                                        lineHeight = 9.sp,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }

                        if (!info.hasRegularClasses && !hasAnySessions) {
                            NonInstructionalRowBand(
                                info = info,
                                compact = compact,
                                onClick = { onTapNonInstructionalRow(info) },
                                modifier = Modifier.weight(1f),
                            )
                        } else {
                            val byPeriod = remember(dayBundle.sessions) { dayBundle.sessions.groupBy { it.periodId } }
                            val p7 = byPeriod[PeriodId.P7].orEmpty()
                            val p8 = byPeriod[PeriodId.P8].orEmpty()
                            val p9 = byPeriod[PeriodId.P9].orEmpty()
                            val collapseLab = p7.size == 1 && p7[0].spanPeriods == 3 && p8.isEmpty() && p9.isEmpty()

                            NitcSlots.MORNING_PERIODS.forEach { period ->
                                LiveTileCell(
                                    period = period,
                                    sessions = byPeriod[period].orEmpty(),
                                    cellWidth = periodColWidth,
                                    compact = compact,
                                    isActivePeriod = isToday && activePeriod == period,
                                    onSelectSession = onSelectSession,
                                    onTapEmpty = { onTapEmptyCell(dayBundle.date, period) },
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .width(lunchColWidth)
                                    .fillMaxHeight(),
                            )

                            if (collapseLab) {
                                val labActive = isToday && (activePeriod == PeriodId.P7 || activePeriod == PeriodId.P8 || activePeriod == PeriodId.P9)
                                LiveTileCell(
                                    period = PeriodId.P7,
                                    sessions = p7,
                                    cellWidth = periodColWidth * 3,
                                    compact = compact,
                                    isActivePeriod = labActive,
                                    onSelectSession = onSelectSession,
                                    onTapEmpty = { onTapEmptyCell(dayBundle.date, PeriodId.P7) },
                                )
                                LiveTileCell(
                                    period = PeriodId.P10,
                                    sessions = byPeriod[PeriodId.P10].orEmpty(),
                                    cellWidth = periodColWidth,
                                    compact = compact,
                                    isActivePeriod = isToday && activePeriod == PeriodId.P10,
                                    onSelectSession = onSelectSession,
                                    onTapEmpty = { onTapEmptyCell(dayBundle.date, PeriodId.P10) },
                                )
                            } else {
                                NitcSlots.AFTERNOON_PERIODS.forEach { period ->
                                    LiveTileCell(
                                        period = period,
                                        sessions = byPeriod[period].orEmpty(),
                                        cellWidth = periodColWidth,
                                        compact = compact,
                                        isActivePeriod = isToday && activePeriod == period,
                                        onSelectSession = onSelectSession,
                                        onTapEmpty = { onTapEmptyCell(dayBundle.date, period) },
                                    )
                                }
                            }
                        }
                    }

                    if (rowIdx < days.lastIndex) {
                        HorizontalDivider(thickness = dividerThickness, color = c.GridLine)
                    }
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
    val clock = currentMinute()
    val todayWeekday = remember(clock.dayOfWeek) {
        when (clock.dayOfWeek) {
            DayOfWeek.MONDAY -> WeekdayKey.MON
            DayOfWeek.TUESDAY -> WeekdayKey.TUE
            DayOfWeek.WEDNESDAY -> WeekdayKey.WED
            DayOfWeek.THURSDAY -> WeekdayKey.THU
            DayOfWeek.FRIDAY -> WeekdayKey.FRI
            else -> null
        }
    }
    val nowMinutes = clock.hour * 60 + clock.minute
    val activePeriod = remember(nowMinutes, todayWeekday) {
        if (todayWeekday == null) null
        else NitcSlots.ALL_PERIODS.firstOrNull { nowMinutes in it.startMinutes until it.endMinutes }
    }
    val c = SlotOneColors

    BoxWithConstraints(
        modifier = Modifier.then(if (compact) Modifier.fillMaxSize() else Modifier.fillMaxWidth()),
    ) {
        val availableWidth = maxWidth
        val availableHeight = maxHeight
        val dayColWidth = (availableWidth * 0.115f).coerceIn(36.dp, 62.dp)
        val lunchColWidth = (availableWidth * 0.024f).coerceIn(7.dp, 16.dp)
        val periodColWidth = (availableWidth - dayColWidth - lunchColWidth) / 9f

        val headerHeight = if (compact) 26.dp else 28.dp
        val dividerThickness = 0.75.dp
        val rowHeight = if (compact && availableHeight != Dp.Unspecified && availableHeight > 120.dp) {
            computeLandscapeRowHeight(
                availableHeight = availableHeight,
                headerHeight = headerHeight + 1.dp,
                spacerHeight = 0.dp,
                dividerThickness = dividerThickness,
                rowCount = 5,
            )
        } else {
            62.dp
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            PeriodHeaderBand(
                dayColWidth = dayColWidth,
                periodColWidth = periodColWidth,
                lunchColWidth = lunchColWidth,
                headerHeight = headerHeight,
                compact = compact,
                activePeriod = activePeriod,
            )

            HorizontalDivider(thickness = 1.dp, color = c.HairlineStrong)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .printedTimetableGrid(
                        dayColWidth = dayColWidth,
                        periodColWidth = periodColWidth,
                        lunchColWidth = lunchColWidth,
                        gridLineColor = c.GridLine,
                        lunchFillColor = c.Canvas,
                        lunchEdgeColor = c.HairlineStrong,
                    ),
            ) {
                NitcSlots.WEEKDAYS.forEachIndexed { idx, day ->
                    val isTodayRow = day == todayWeekday
                    val labAtP7 = lookup["${day.name}_${PeriodId.P7.name}"]
                    val has3HrLab = labAtP7 != null && labAtP7.spanPeriods == 3

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(rowHeight)
                            .background(if (isTodayRow) c.SheetTodayBg.copy(alpha = 0.25f) else Color.Transparent),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(dayColWidth)
                                .fillMaxHeight()
                                .drawBehind {
                                    if (isTodayRow) {
                                        drawRect(
                                            color = c.Accent,
                                            topLeft = Offset.Zero,
                                            size = Size(2.5.dp.toPx(), size.height),
                                        )
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = day.shortLabel,
                                fontSize = if (compact) 11.sp else 10.sp,
                                fontWeight = if (isTodayRow) FontWeight.Bold else FontWeight.SemiBold,
                                letterSpacing = 0.2.sp,
                                color = if (isTodayRow) c.Accent else c.InkPrimary,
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
                                isActivePeriod = isTodayRow && activePeriod == period,
                                onEdit = onEditSubject,
                                onAssign = onAssignSlot,
                            )
                        }

                        Box(
                            modifier = Modifier
                                .width(lunchColWidth)
                                .fillMaxHeight(),
                        )

                        if (has3HrLab) {
                            val labActive = isTodayRow && (activePeriod == PeriodId.P7 || activePeriod == PeriodId.P8 || activePeriod == PeriodId.P9)
                            StandardTileCell(
                                day = day,
                                periodId = PeriodId.P7,
                                assigned = labAtP7,
                                showSlotCodes = showSlotCodes,
                                cellWidth = periodColWidth * 3,
                                compact = compact,
                                isActivePeriod = labActive,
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
                                isActivePeriod = isTodayRow && activePeriod == PeriodId.P10,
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
                                    isActivePeriod = isTodayRow && activePeriod == period,
                                    onEdit = onEditSubject,
                                    onAssign = onAssignSlot,
                                )
                            }
                        }
                    }

                    if (idx < NitcSlots.WEEKDAYS.lastIndex) {
                        HorizontalDivider(thickness = dividerThickness, color = c.GridLine)
                    }
                }
            }
        }
    }
}

@Composable
private fun PeriodHeaderBand(
    dayColWidth: Dp,
    periodColWidth: Dp,
    lunchColWidth: Dp,
    headerHeight: Dp,
    compact: Boolean,
    activePeriod: PeriodId?,
) {
    val c = SlotOneColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(headerHeight)
            .background(c.SheetHeaderBg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(dayColWidth)
                .fillMaxHeight()
                .drawBehind {
                    drawLine(
                        color = c.GridLine,
                        start = Offset(size.width, 0f),
                        end = Offset(size.width, size.height),
                        strokeWidth = 0.75.dp.toPx(),
                    )
                },
        )
        NitcSlots.MORNING_PERIODS.forEach { period ->
            PeriodHeaderCell(
                period = period,
                width = periodColWidth,
                compact = compact,
                isActive = period == activePeriod,
            )
        }
        Box(
            modifier = Modifier
                .width(lunchColWidth)
                .fillMaxHeight()
                .background(c.Canvas)
                .drawBehind {
                    val stroke = 0.75.dp.toPx()
                    drawLine(c.HairlineStrong, Offset(0f, 0f), Offset(0f, size.height), stroke)
                    drawLine(c.HairlineStrong, Offset(size.width, 0f), Offset(size.width, size.height), stroke)
                },
        )
        NitcSlots.AFTERNOON_PERIODS.forEach { period ->
            PeriodHeaderCell(
                period = period,
                width = periodColWidth,
                compact = compact,
                isActive = period == activePeriod,
            )
        }
    }
}

/**
 * Single-pass hairline grid drawn behind timetable rows: continuous vertical period rules
 * and a recessed midday break channel separating morning and afternoon periods.
 */
private fun Modifier.printedTimetableGrid(
    dayColWidth: Dp,
    periodColWidth: Dp,
    lunchColWidth: Dp,
    gridLineColor: Color,
    lunchFillColor: Color,
    lunchEdgeColor: Color,
): Modifier = this.drawBehind {
    val dayW = dayColWidth.toPx()
    val periodW = periodColWidth.toPx()
    val lunchW = lunchColWidth.toPx()
    val lineStroke = 0.75.dp.toPx()

    val lunchX = dayW + 5f * periodW
    drawRect(
        color = lunchFillColor,
        topLeft = Offset(lunchX, 0f),
        size = Size(lunchW, size.height),
    )

    drawLine(gridLineColor, Offset(dayW, 0f), Offset(dayW, size.height), lineStroke)

    for (i in 1..4) {
        val x = dayW + i * periodW
        drawLine(gridLineColor, Offset(x, 0f), Offset(x, size.height), lineStroke)
    }

    drawLine(lunchEdgeColor, Offset(lunchX, 0f), Offset(lunchX, size.height), lineStroke)
    drawLine(lunchEdgeColor, Offset(lunchX + lunchW, 0f), Offset(lunchX + lunchW, size.height), lineStroke)

    for (i in 1..3) {
        val x = lunchX + lunchW + i * periodW
        drawLine(gridLineColor, Offset(x, 0f), Offset(x, size.height), lineStroke)
    }
}

@Composable
private fun NonInstructionalRowBand(
    info: AcademicDayInfo,
    compact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tone = info.kind.tone()
    Row(
        modifier = modifier
            .fillMaxHeight()
            .background(tone.bg)
            .drawBehind {
                drawRect(
                    color = tone.dot,
                    topLeft = Offset.Zero,
                    size = Size(2.5.dp.toPx(), size.height),
                )
            }
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = info.title,
            fontSize = if (compact) 12.sp else 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = tone.fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = tone.fg.copy(alpha = 0.65f),
            modifier = Modifier.size(15.dp),
        )
    }
}

@Composable
private fun PeriodHeaderCell(
    period: PeriodId,
    width: Dp,
    compact: Boolean,
    isActive: Boolean,
) {
    val c = SlotOneColors
    Box(
        modifier = Modifier
            .width(width)
            .fillMaxHeight()
            .drawBehind {
                if (isActive) {
                    val h = 2.dp.toPx()
                    drawRect(
                        color = c.Accent,
                        topLeft = Offset(0f, size.height - h),
                        size = Size(size.width, h),
                    )
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val density = LocalDensity.current
        val tight = compact && width < 72.dp
        val rangeTypeSize = if (tight) 8.2.sp else 9.5.sp
        val startTimeTypeSize = if (compact && !tight) 9.5.sp else 9.sp
        val rangeEm = with(density) { rangeTypeSize.toDp() }
        val startTimeEm = with(density) { startTimeTypeSize.toDp() }
        val showRange = compact && (width - 4.dp) >= rangeEm * 6.7f
        val fitsFullStartTime = (width - 6.dp) >= startTimeEm * 3.1f
        val hoursOnly = !showRange && ((!compact && width < 35.dp) || !fitsFullStartTime)
        val displayText = when {
            showRange -> period.shortTime
            hoursOnly -> period.startTime.take(2)
            else -> period.startTime
        }
        val displayFontSize = when {
            showRange -> rangeTypeSize
            hoursOnly -> 10.sp
            else -> startTimeTypeSize
        }
        Text(
            text = displayText,
            modifier = Modifier.clearAndSetSemantics { contentDescription = period.label },
            fontSize = displayFontSize,
            letterSpacing = if (tight && showRange) (-0.3).sp else 0.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
            color = if (isActive) c.Accent else c.InkMuted,
            style = TextStyle(fontFeatureSettings = "tnum"),
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun LiveTileCell(
    period: PeriodId,
    sessions: List<ResolvedClassSession>,
    cellWidth: Dp,
    compact: Boolean,
    isActivePeriod: Boolean,
    onSelectSession: (ResolvedClassSession) -> Unit,
    onTapEmpty: () -> Unit,
) {
    val c = SlotOneColors
    val hPad = if (compact) 2.dp else 1.5.dp
    val vPad = if (compact) 2.dp else 2.5.dp
    val tileRadius = if (compact) 5.dp else 4.dp
    val tileShape = RoundedCornerShape(tileRadius)

    Box(
        modifier = Modifier
            .width(cellWidth)
            .fillMaxHeight()
            .padding(horizontal = hPad, vertical = vPad),
    ) {
        if (sessions.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(tileShape)
                    .then(
                        if (isActivePeriod) {
                            Modifier.border(1.dp, c.Accent.copy(alpha = 0.55f), tileShape)
                        } else {
                            Modifier
                        },
                    )
                    .semantics { contentDescription = "Free period at ${period.startTime}, tap to add extra class" }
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
                    val isWideSpan = session.spanPeriods >= 3
                    val shortLabel = remember(session.subject.name) {
                        NitcSlots.getShortSubjectLabel(session.subject.name)
                    }

                    val tileBg = if (isCanceled) c.DangerSoft else pal.fill
                    val tileBorder = when {
                        isCanceled -> c.DangerBorder
                        isActivePeriod -> c.Accent
                        else -> pal.border
                    }
                    val borderWidth = if (isActivePeriod && !isCanceled) 1.5.dp else 0.75.dp
                    val tileSemanticDesc = buildString {
                        append(session.subject.name)
                        append(", ")
                        append(session.slotCode)
                        if (isCanceled) append(", canceled")
                        else if (isExtra) append(", extra class")
                        if (!isCanceled && session.attendance != null) {
                            append(", ")
                            append(session.attendance.status.name.lowercase().replace('_', ' '))
                        }
                    }

                    val activeAttendance = session.attendance?.takeIf { !isCanceled }
                    val stripeColor = when (activeAttendance?.status) {
                        AttendanceStatus.PRESENT -> c.Safe
                        AttendanceStatus.ABSENT -> c.Danger
                        AttendanceStatus.NOT_TAKEN -> c.InkMuted
                        AttendanceStatus.CANCELED -> c.Danger
                        null -> null
                    }
                    val labelColor = if (isCanceled) c.Danger.copy(alpha = 0.80f) else pal.onFill

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(tileShape)
                            .clipToBounds()
                            .background(tileBg)
                            .drawBehind {
                                if (isWideSpan && !isCanceled) {
                                    drawRect(
                                        color = pal.accent,
                                        topLeft = Offset.Zero,
                                        size = Size(2.5.dp.toPx(), size.height),
                                    )
                                }
                                if (stripeColor != null) {
                                    val h = 2.dp.toPx()
                                    drawRect(
                                        color = stripeColor,
                                        topLeft = Offset(0f, size.height - h),
                                        size = Size(size.width, h),
                                    )
                                }
                            }
                            .then(
                                if (isExtra && !isCanceled) {
                                    Modifier.drawBehind {
                                        val strokePx = (if (isActivePeriod) 1.5.dp else 1.15.dp).toPx()
                                        val half = strokePx / 2f
                                        drawRoundRect(
                                            color = if (isActivePeriod) c.Accent else pal.accent,
                                            topLeft = Offset(half, half),
                                            size = Size(size.width - strokePx, size.height - strokePx),
                                            cornerRadius = CornerRadius(tileRadius.toPx()),
                                            style = Stroke(
                                                width = strokePx,
                                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 3.5f)),
                                            ),
                                        )
                                    }
                                } else if (isActivePeriod || isCanceled || !c.dark) {
                                    Modifier.border(borderWidth, tileBorder, tileShape)
                                } else Modifier,
                            )
                            .semantics(mergeDescendants = true) { contentDescription = tileSemanticDesc }
                            .clickable { onSelectSession(session) },
                    ) {
                        if (isCanceled) {
                            DiagonalHatchOverlay(modifier = Modifier.fillMaxSize())
                        }

                        if (isWideSpan && sessions.size == 1) {
                            Column(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(
                                        start = 6.dp,
                                        end = 4.dp,
                                        bottom = if (stripeColor != null) 2.dp else 0.dp,
                                    ),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(1.dp),
                            ) {
                                BasicText(
                                    text = shortLabel,
                                    style = TextStyle(
                                        fontFamily = DmSans,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = (-0.2).sp,
                                        color = labelColor,
                                        textDecoration = if (isCanceled) TextDecoration.LineThrough else TextDecoration.None,
                                        textAlign = TextAlign.Center,
                                    ),
                                    autoSize = TextAutoSize.StepBased(
                                        minFontSize = 8.5.sp,
                                        maxFontSize = if (compact) 12.sp else 11.sp,
                                        stepSize = 0.5.sp,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${session.slotCode} · 3h",
                                    fontSize = if (compact) 8.5.sp else 8.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Medium,
                                    color = if (isCanceled) labelColor.copy(alpha = 0.7f) else pal.onFill.copy(alpha = 0.75f),
                                    maxLines = 1,
                                    lineHeight = 9.sp,
                                )
                            }
                        } else {
                            BasicText(
                                text = shortLabel,
                                style = TextStyle(
                                    fontFamily = DmSans,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.25).sp,
                                    color = labelColor,
                                    textDecoration = if (isCanceled) TextDecoration.LineThrough else TextDecoration.None,
                                    textAlign = TextAlign.Center,
                                ),
                                autoSize = TextAutoSize.StepBased(
                                    minFontSize = 7.5.sp,
                                    maxFontSize = if (compact) 11.5.sp else 10.sp,
                                    stepSize = 0.5.sp,
                                ),
                                maxLines = if (sessions.size > 1) 1 else 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(
                                        start = 1.5.dp,
                                        end = 1.5.dp,
                                        bottom = if (stripeColor != null) 2.5.dp else 0.dp,
                                    ),
                            )
                        }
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
    isActivePeriod: Boolean,
    onEdit: (StandardTimetableCell) -> Unit,
    onAssign: (slotCode: String) -> Unit,
) {
    val c = SlotOneColors
    val refSlotLabel = NitcSlots.STANDARD_MATRIX_SLOT_LABELS[day]?.get(periodId).orEmpty()
    val primarySlot = refSlotLabel.substringBefore(" / ")
    val hPad = if (compact) 2.dp else 1.5.dp
    val vPad = if (compact) 2.dp else 2.5.dp
    val tileShape = RoundedCornerShape(if (compact) 5.dp else 4.dp)

    Box(
        modifier = Modifier
            .width(cellWidth)
            .fillMaxHeight()
            .padding(horizontal = hPad, vertical = vPad),
    ) {
        if (assigned != null) {
            val pal = assigned.subject.color.palette()
            val shortLabel = remember(assigned.subject.name) {
                NitcSlots.getShortSubjectLabel(assigned.subject.name)
            }
            val isWideSpan = assigned.spanPeriods >= 3

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(tileShape)
                    .clipToBounds()
                    .background(pal.fill)
                    .drawBehind {
                        if (isWideSpan) {
                            drawRect(
                                color = pal.accent,
                                topLeft = Offset.Zero,
                                size = Size(2.5.dp.toPx(), size.height),
                            )
                        }
                    }
                    .border(
                        width = if (isActivePeriod) 1.5.dp else 0.75.dp,
                        color = if (isActivePeriod) c.Accent else pal.border,
                        shape = tileShape,
                    )
                    .semantics(mergeDescendants = true) {
                        contentDescription = "${assigned.subject.name}, slot ${assigned.slotCode}, tap to edit"
                    }
                    .clickable { onEdit(assigned) },
            ) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(start = if (isWideSpan) 6.dp else 1.5.dp, end = if (isWideSpan) 4.dp else 1.5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    BasicText(
                        text = shortLabel,
                        style = TextStyle(
                            fontFamily = DmSans,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.25).sp,
                            color = pal.onFill,
                            textAlign = TextAlign.Center,
                        ),
                        autoSize = TextAutoSize.StepBased(
                            minFontSize = 7.5.sp,
                            maxFontSize = if (compact || isWideSpan) 11.5.sp else 10.sp,
                            stepSize = 0.5.sp,
                        ),
                        maxLines = if (showSlotCodes || isWideSpan) 1 else 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (showSlotCodes || isWideSpan) {
                        Text(
                            text = if (isWideSpan && !showSlotCodes) "${assigned.slotCode} · 3h" else assigned.slotCode,
                            fontSize = if (compact) 8.5.sp else 7.8.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium,
                            color = pal.onFill.copy(alpha = 0.75f),
                            lineHeight = 9.sp,
                            maxLines = 1,
                        )
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(tileShape)
                    .then(
                        if (isActivePeriod) {
                            Modifier.border(1.dp, c.Accent.copy(alpha = 0.55f), tileShape)
                        } else {
                            Modifier
                        },
                    )
                    .semantics { contentDescription = "Slot $primarySlot, unassigned, tap to add course" }
                    .clickable { onAssign(primarySlot) },
                contentAlignment = Alignment.Center,
            ) {
                if (showSlotCodes) {
                    Text(
                        text = primarySlot,
                        fontSize = if (compact) 9.5.sp else 8.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Medium,
                        color = c.InkSubtle,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

internal fun computeLandscapeRowHeight(
    availableHeight: Dp,
    headerHeight: Dp,
    spacerHeight: Dp,
    dividerThickness: Dp,
    rowCount: Int,
): Dp {
    val safeRows = rowCount.coerceAtLeast(1)
    val totalDividers = dividerThickness * (safeRows - 1)
    val exact = (availableHeight - headerHeight - spacerHeight - totalDividers) / safeRows.toFloat()
    return exact.coerceAtMost(78.dp).coerceAtLeast(24.dp)
}

@Composable
private fun LandscapeFullscreenSheetDialog(
    title: String,
    showLiveLegend: Boolean,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    val c = SlotOneColors
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val dialogView = LocalView.current
        val canvasArgb = c.Canvas.toArgb()
        SideEffect {
            val dialogWindow = (dialogView.parent as? DialogWindowProvider)?.window ?: return@SideEffect
            applyDialogSystemBars(dialogWindow, dialogView, canvasArgb, c.dark)
            if (!dialogView.isAttachedToWindow) {
                dialogView.post {
                    if (dialogView.isAttachedToWindow) {
                        applyDialogSystemBars(dialogWindow, dialogView, canvasArgb, c.dark)
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(c.Canvas)
                .systemBarsPadding()
                .displayCutoutPadding(),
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
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = title,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.25).sp,
                            color = c.InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (showLiveLegend) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                MatrixLegendRule("Present", c.Safe)
                                MatrixLegendRule("Absent", c.Danger)
                                MatrixLegendRule("Extra", c.Accent, dashed = true)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onDismiss)
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloseFullscreen,
                            contentDescription = "Close",
                            tint = c.InkSecondary,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "Close",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = c.InkPrimary,
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    shape = SheetFrameShape,
                    color = c.Surface,
                    border = BorderStroke(0.85.dp, c.HairlineStrong),
                    shadowElevation = 0.dp,
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        content()
                    }
                }
            }
        }
    }
}

@Suppress("DEPRECATION")
private fun applyDialogSystemBars(
    dialogWindow: Window,
    dialogView: View,
    backgroundArgb: Int,
    dark: Boolean,
) {
    if ((dialogWindow.decorView.background as? ColorDrawable)?.color != backgroundArgb) {
        dialogWindow.setBackgroundDrawable(ColorDrawable(backgroundArgb))
    }
    val attrs = dialogWindow.attributes
    if ((attrs.flags and WindowManager.LayoutParams.FLAG_DIM_BEHIND) != 0 || attrs.dimAmount != 0f) {
        dialogWindow.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        dialogWindow.setDimAmount(0f)
    }
    if ((attrs.flags and WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS) == 0) {
        dialogWindow.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
    }
    val translucentMask = WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS or
        WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION
    if ((attrs.flags and translucentMask) != 0) {
        dialogWindow.clearFlags(translucentMask)
    }
    if (dialogWindow.statusBarColor != android.graphics.Color.TRANSPARENT) {
        dialogWindow.statusBarColor = android.graphics.Color.TRANSPARENT
    }
    if (dialogWindow.navigationBarColor != android.graphics.Color.TRANSPARENT) {
        dialogWindow.navigationBarColor = android.graphics.Color.TRANSPARENT
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        if (dialogWindow.isStatusBarContrastEnforced) {
            dialogWindow.isStatusBarContrastEnforced = false
        }
        if (dialogWindow.isNavigationBarContrastEnforced) {
            dialogWindow.isNavigationBarContrastEnforced = false
        }
    }
    WindowInsetsControllerCompat(dialogWindow, dialogView).apply {
        isAppearanceLightStatusBars = !dark
        isAppearanceLightNavigationBars = !dark
    }
}

@Composable
private fun MatrixLegendRule(
    label: String,
    color: Color,
    dashed: Boolean = false,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .width(12.dp)
                .height(2.5.dp)
                .drawBehind {
                    val y = size.height / 2f
                    drawLine(
                        color = color,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 2.dp.toPx(),
                        pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(4f, 3f)) else null,
                    )
                },
        )
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = SlotOneColors.InkSecondary,
        )
    }
}
