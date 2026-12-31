package com.nitc.slotone.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.layout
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
import java.time.DayOfWeek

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
    SurfaceCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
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

    SurfaceCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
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
            title = "NITC Slot System 1 · Master Matrix",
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

    BoxWithConstraints(
        modifier = Modifier
            .then(if (compact) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
            .padding(horizontal = 6.dp, vertical = if (compact) 4.dp else 6.dp),
    ) {
        val availableWidth = maxWidth
        val availableHeight = maxHeight
        val dayColWidth = (availableWidth * 0.115f).coerceIn(38.dp, 66.dp)
        val lunchColWidth = (availableWidth * 0.032f).coerceIn(10.dp, 24.dp)
        val periodColWidth = (availableWidth - dayColWidth - lunchColWidth) / 9f

        val headerHeight = if (compact) 28.dp else 30.dp
        val spacerHeight = 4.dp
        val dividerThickness = 0.75.dp
        val rowCount = days.size.coerceAtLeast(1)
        val rowHeight = if (compact && availableHeight != Dp.Unspecified && availableHeight > 120.dp) {
            computeLandscapeRowHeight(
                availableHeight = availableHeight,
                headerHeight = headerHeight,
                spacerHeight = spacerHeight,
                dividerThickness = dividerThickness,
                rowCount = rowCount,
            )
        } else {
            58.dp
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            // Crisp Matrix Header Band
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(headerHeight)
                    .clip(RoundedCornerShape(12.dp))
                    .background(SlotOneColors.SheetHeaderBg),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.width(dayColWidth), contentAlignment = Alignment.Center) {
                    Text(
                        text = "DAY",
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp,
                        color = SlotOneColors.InkSubtle,
                    )
                }
                NitcSlots.MORNING_PERIODS.forEach { period ->
                    PeriodHeaderText(
                        period = period,
                        width = periodColWidth,
                        compact = compact,
                        isActive = period == activePeriod,
                    )
                }
                Box(modifier = Modifier.width(lunchColWidth), contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(SlotOneColors.HairlineStrong),
                    )
                }
                NitcSlots.AFTERNOON_PERIODS.forEach { period ->
                    PeriodHeaderText(
                        period = period,
                        width = periodColWidth,
                        compact = compact,
                        isActive = period == activePeriod,
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            days.forEachIndexed { rowIdx, dayBundle ->
                val isToday = dayBundle.date == todayIso
                val info = dayBundle.academicDay
                val hasAnySessions = dayBundle.sessions.isNotEmpty()
                val rowBg = if (isToday) {
                    SlotOneColors.SheetTodayBg.copy(alpha = 0.55f)
                } else {
                    Color.Transparent
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(rowHeight)
                        .clip(RoundedCornerShape(11.dp))
                        .background(rowBg),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Day Label Pill (cobalt accent for Today, never glaring white slab)
                    val dayBg = when {
                        isToday -> SlotOneColors.DateFill
                        info.isTimetableSwap -> SlotOneColors.AccentSoft
                        else -> Color.Transparent
                    }
                    val dayBorder = when {
                        isToday -> Color.Transparent
                        info.isTimetableSwap -> SlotOneColors.AccentBorder
                        else -> Color.Transparent
                    }
                    Box(
                        modifier = Modifier
                            .width(dayColWidth)
                            .fillMaxHeight()
                            .padding(vertical = 3.dp, horizontal = 2.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(dayBg)
                            .then(
                                if (dayBorder != Color.Transparent) {
                                    Modifier.border(0.75.dp, dayBorder, RoundedCornerShape(10.dp))
                                } else {
                                    Modifier
                                },
                            )
                            .bounceClick(pressedScale = 0.94f, haptic = true) { onTapNonInstructionalRow(info) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(1.dp),
                        ) {
                            Text(
                                text = dayBundle.day.shortLabel,
                                fontSize = if (compact) 11.5.sp else 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = when {
                                    isToday -> SlotOneColors.OnDate
                                    info.isTimetableSwap -> SlotOneColors.Accent
                                    else -> SlotOneColors.InkPrimary
                                },
                                lineHeight = 11.sp,
                            )
                            if (info.isTimetableSwap && info.followsWeekday != null) {
                                val swapText = if (info.instructionalDayNumber != null && compact) {
                                    "D${info.instructionalDayNumber}·↪${info.followsWeekday.name}"
                                } else {
                                    "↪${info.followsWeekday.name}"
                                }
                                Text(
                                    text = swapText,
                                    fontSize = if (compact) 7.5.sp else 7.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isToday) SlotOneColors.OnDate.copy(alpha = 0.9f) else SlotOneColors.Accent,
                                    lineHeight = 8.5.sp,
                                    maxLines = 1,
                                )
                            } else if (info.instructionalDayNumber != null) {
                                Text(
                                    text = "D${info.instructionalDayNumber}",
                                    fontSize = 8.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Medium,
                                    color = if (isToday) SlotOneColors.OnDate.copy(alpha = 0.85f) else SlotOneColors.InkMuted,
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
                                .border(0.75.dp, tone.border, RoundedCornerShape(10.dp))
                                .bounceClick(pressedScale = 0.985f) { onTapNonInstructionalRow(info) }
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.5.dp)
                                        .clip(CircleShape)
                                        .background(tone.dot),
                                )
                                Text(
                                    text = info.title,
                                    fontSize = if (compact) 12.sp else 11.5.sp,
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
                            val isActiveCell = isToday && activePeriod == period
                            LiveTileCell(
                                sessions = dayBundle.sessions.filter { it.periodId == period },
                                cellWidth = periodColWidth,
                                compact = compact,
                                isActivePeriod = isActiveCell,
                                isActiveColumn = activePeriod == period,
                                onSelectSession = onSelectSession,
                                onTapEmpty = { onTapEmptyCell(dayBundle.date, period) },
                            )
                        }

                        // Crisp Lunch Divider
                        Box(
                            modifier = Modifier
                                .width(lunchColWidth)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(1.5.dp)
                                    .height(24.dp)
                                    .clip(CircleShape)
                                    .background(SlotOneColors.HairlineStrong.copy(alpha = 0.75f)),
                            )
                        }

                        if (collapseLab) {
                            val labActive = isToday && (activePeriod == PeriodId.P7 || activePeriod == PeriodId.P8 || activePeriod == PeriodId.P9)
                            LiveTileCell(
                                sessions = p7,
                                cellWidth = periodColWidth * 3,
                                compact = compact,
                                isActivePeriod = labActive,
                                isActiveColumn = activePeriod == PeriodId.P7 || activePeriod == PeriodId.P8 || activePeriod == PeriodId.P9,
                                onSelectSession = onSelectSession,
                                onTapEmpty = { onTapEmptyCell(dayBundle.date, PeriodId.P7) },
                            )
                            LiveTileCell(
                                sessions = dayBundle.sessions.filter { it.periodId == PeriodId.P10 },
                                cellWidth = periodColWidth,
                                compact = compact,
                                isActivePeriod = isToday && activePeriod == PeriodId.P10,
                                isActiveColumn = activePeriod == PeriodId.P10,
                                onSelectSession = onSelectSession,
                                onTapEmpty = { onTapEmptyCell(dayBundle.date, PeriodId.P10) },
                            )
                        } else {
                            NitcSlots.AFTERNOON_PERIODS.forEach { period ->
                                val isActiveCell = isToday && activePeriod == period
                                LiveTileCell(
                                    sessions = dayBundle.sessions.filter { it.periodId == period },
                                    cellWidth = periodColWidth,
                                    compact = compact,
                                    isActivePeriod = isActiveCell,
                                    isActiveColumn = activePeriod == period,
                                    onSelectSession = onSelectSession,
                                    onTapEmpty = { onTapEmptyCell(dayBundle.date, period) },
                                )
                            }
                        }
                    }
                }

                if (rowIdx < days.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 4.dp),
                        thickness = 0.75.dp,
                        color = SlotOneColors.GridLine,
                    )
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

    BoxWithConstraints(
        modifier = Modifier
            .then(if (compact) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
            .padding(horizontal = 6.dp, vertical = if (compact) 4.dp else 6.dp),
    ) {
        val availableWidth = maxWidth
        val availableHeight = maxHeight
        val dayColWidth = (availableWidth * 0.115f).coerceIn(38.dp, 66.dp)
        val lunchColWidth = (availableWidth * 0.032f).coerceIn(10.dp, 24.dp)
        val periodColWidth = (availableWidth - dayColWidth - lunchColWidth) / 9f

        val headerHeight = if (compact) 28.dp else 30.dp
        val rowHeight = if (compact && availableHeight != Dp.Unspecified && availableHeight > 120.dp) {
            computeLandscapeRowHeight(
                availableHeight = availableHeight,
                headerHeight = headerHeight,
                spacerHeight = 4.dp,
                dividerThickness = 0.75.dp,
                rowCount = 5,
            )
        } else {
            58.dp
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(headerHeight)
                    .clip(RoundedCornerShape(12.dp))
                    .background(SlotOneColors.SheetHeaderBg),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.width(dayColWidth), contentAlignment = Alignment.Center) {
                    Text(
                        text = "SLOT",
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp,
                        color = SlotOneColors.InkSubtle,
                    )
                }
                NitcSlots.MORNING_PERIODS.forEach {
                    PeriodHeaderText(it, periodColWidth, compact, isActive = it == activePeriod)
                }
                Box(modifier = Modifier.width(lunchColWidth), contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(SlotOneColors.HairlineStrong),
                    )
                }
                NitcSlots.AFTERNOON_PERIODS.forEach {
                    PeriodHeaderText(it, periodColWidth, compact, isActive = it == activePeriod)
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            NitcSlots.WEEKDAYS.forEachIndexed { idx, day ->
                val isTodayRow = day == todayWeekday
                val labAtP7 = lookup["${day.name}_${PeriodId.P7.name}"]
                val has3HrLab = labAtP7 != null && labAtP7.spanPeriods == 3

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(rowHeight)
                        .clip(RoundedCornerShape(11.dp))
                        .background(
                            if (isTodayRow) {
                                SlotOneColors.SheetTodayBg.copy(alpha = 0.45f)
                            } else {
                                Color.Transparent
                            },
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .width(dayColWidth)
                            .fillMaxHeight()
                            .padding(vertical = 3.dp, horizontal = 2.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isTodayRow) SlotOneColors.AccentSoft else Color.Transparent)
                            .then(
                                if (isTodayRow) Modifier.border(0.75.dp, SlotOneColors.AccentBorder, RoundedCornerShape(10.dp))
                                else Modifier,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = day.shortLabel,
                            fontSize = if (compact) 11.5.sp else 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isTodayRow) SlotOneColors.Accent else SlotOneColors.InkPrimary,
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
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(1.5.dp)
                                .height(24.dp)
                                .clip(CircleShape)
                                .background(SlotOneColors.HairlineStrong.copy(alpha = 0.75f)),
                        )
                    }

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
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 4.dp),
                        thickness = 0.75.dp,
                        color = SlotOneColors.GridLine,
                    )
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
    isActive: Boolean = false,
) {
    Column(
        modifier = Modifier.width(width),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        // Use one format across the row. Allow room for the widest monospace
        // label (10:00-10:50) plus a gutter, even with large system text.
        val tight = compact && width < 72.dp
        val typeSize = when {
            !compact -> 9.sp
            tight -> 8.2.sp
            else -> 9.5.sp
        }
        val em = with(LocalDensity.current) { typeSize.toDp() }
        val room = width - 4.dp
        val showRange = compact && room >= em * 6.7f
        val hoursOnly = room < em * 3.1f
        Text(
            text = when {
                hoursOnly -> period.startTime.take(2)
                showRange -> period.shortTime
                else -> period.shortTime.substringBefore("-")
            },
            modifier = Modifier.clearAndSetSemantics { contentDescription = period.label },
            fontSize = if (hoursOnly) 11.sp else typeSize,
            letterSpacing = if (tight && showRange) (-0.3).sp else 0.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
            color = if (isActive) SlotOneColors.Accent else SlotOneColors.InkMuted,
            style = TextStyle(fontFeatureSettings = "tnum"),
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.Center,
        )
        if (isActive) {
            Box(
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(SlotOneColors.Accent),
            )
        }
    }
}

@Composable
private fun LiveTileCell(
    sessions: List<ResolvedClassSession>,
    cellWidth: Dp,
    compact: Boolean,
    isActivePeriod: Boolean,
    isActiveColumn: Boolean,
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
            val emptyBg = when {
                isActivePeriod -> SlotOneColors.AccentSoft.copy(alpha = 0.65f)
                isActiveColumn -> SlotOneColors.SurfaceMuted.copy(alpha = 0.45f)
                SlotOneColors.dark -> SlotOneColors.SurfaceSubtle
                else -> SlotOneColors.Canvas
            }
            val emptyBorder = when {
                isActivePeriod -> SlotOneColors.AccentBorder
                SlotOneColors.dark -> SlotOneColors.GridLine.copy(alpha = 0.72f)
                else -> SlotOneColors.GridLine
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(8.dp))
                    .background(emptyBg)
                    .border(0.7.dp, emptyBorder, RoundedCornerShape(8.dp))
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

                    val tileShape = RoundedCornerShape(9.dp)
                    val tileBg = if (isCanceled) SlotOneColors.DangerSoft else pal.fill
                    val tileBorder = when {
                        isCanceled -> SlotOneColors.DangerBorder
                        isActivePeriod -> SlotOneColors.Accent
                        SlotOneColors.dark -> pal.border
                        else -> Color.Transparent
                    }
                    val borderWidth = if (isActivePeriod && !isCanceled) 1.5.dp else 0.85.dp

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(tileShape)
                            .clipToBounds()
                            .background(tileBg)
                            .then(
                                if (isExtra && !isCanceled) {
                                    Modifier.drawBehind {
                                        drawRoundRect(
                                            color = pal.accent,
                                            cornerRadius = CornerRadius(9.dp.toPx()),
                                            style = Stroke(
                                                width = 1.3.dp.toPx(),
                                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f)),
                                            ),
                                        )
                                    }
                                } else {
                                    Modifier.border(borderWidth, tileBorder, tileShape)
                                },
                            )
                            .clickable { onSelectSession(session) },
                    ) {
                        if (isCanceled) {
                            DiagonalHatchOverlay(modifier = Modifier.fillMaxSize())
                        }

                        // Centered Subject Abbreviation with zero overlap
                        Text(
                            text = shortLabel,
                            fontSize = if (compact) 11.5.sp else 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.25).sp,
                            color = if (isCanceled) SlotOneColors.Danger.copy(alpha = 0.78f) else pal.onFill,
                            textDecoration = if (isCanceled) TextDecoration.LineThrough else TextDecoration.None,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = if (compact) 12.sp else 10.5.sp,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(
                                    start = 2.dp,
                                    end = 2.dp,
                                    bottom = if (!isCanceled && session.attendance != null) 4.dp else 0.dp,
                                ),
                        )

                        // Clean bottom attendance micro-stripe (never obscures text)
                        if (!isCanceled && session.attendance != null) {
                            val stripeColor = when (session.attendance.status) {
                                AttendanceStatus.PRESENT -> SlotOneColors.Safe
                                AttendanceStatus.ABSENT -> SlotOneColors.Danger
                                AttendanceStatus.NOT_TAKEN -> SlotOneColors.InkMuted
                                AttendanceStatus.CANCELED -> SlotOneColors.Danger
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(horizontal = 6.dp, vertical = 2.5.dp)
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .clip(CircleShape)
                                    .background(stripeColor),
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
            val tileShape = RoundedCornerShape(9.dp)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(tileShape)
                    .clipToBounds()
                    .background(pal.fill)
                    .border(
                        width = if (isActivePeriod) 1.5.dp else 0.75.dp,
                        color = when {
                            isActivePeriod -> SlotOneColors.Accent
                            SlotOneColors.dark -> pal.border
                            else -> Color.Transparent
                        },
                        shape = tileShape,
                    )
                    .clickable { onEdit(assigned) },
            ) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = NitcSlots.getShortSubjectLabel(assigned.subject.name),
                        fontSize = if (compact) 11.5.sp else 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.25).sp,
                        color = pal.onFill,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = if (compact) 12.sp else 10.5.sp,
                    )
                    if (showSlotCodes) {
                        Text(
                            text = assigned.slotCode,
                            fontSize = if (compact) 9.sp else 8.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = pal.accent,
                            lineHeight = 9.sp,
                        )
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        when {
                            isActivePeriod -> SlotOneColors.AccentSoft.copy(alpha = 0.5f)
                            SlotOneColors.dark -> SlotOneColors.SurfaceSubtle
                            else -> SlotOneColors.Canvas
                        },
                    )
                    .border(
                        0.7.dp,
                        when {
                            isActivePeriod -> SlotOneColors.AccentBorder
                            SlotOneColors.dark -> SlotOneColors.GridLine.copy(alpha = 0.72f)
                            else -> SlotOneColors.GridLine
                        },
                        RoundedCornerShape(8.dp),
                    )
                    .clickable { onAssign(primarySlot) },
                contentAlignment = Alignment.Center,
            ) {
                if (showSlotCodes) {
                    Text(
                        text = primarySlot,
                        fontSize = if (compact) 9.5.sp else 8.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Medium,
                        color = SlotOneColors.InkMuted,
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
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(SlotOneColors.Canvas)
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
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = title,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.2).sp,
                            color = SlotOneColors.InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (showLiveLegend) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                MatrixLegendDot("Present", SlotOneColors.Safe)
                                MatrixLegendDot("Absent", SlotOneColors.Danger)
                                MatrixLegendDot("Extra", SlotOneColors.Accent)
                            }
                        }
                    }

                    Surface(
                        modifier = Modifier.bounceClick(haptic = true, onClick = onDismiss),
                        shape = CircleShape,
                        color = SlotOneColors.SurfaceElevated,
                        tonalElevation = 0.dp,
                        border = BorderStroke(0.85.dp, SlotOneColors.HairlineStrong),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CloseFullscreen,
                                contentDescription = "Close",
                                tint = SlotOneColors.InkSecondary,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = "Close",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SlotOneColors.InkPrimary,
                            )
                        }
                    }
                }

                SurfaceCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    shape = RoundedCornerShape(18.dp),
                    elevated = true,
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        content()
                    }
                }
            }
        }
    }
}

@Composable
private fun MatrixLegendDot(
    label: String,
    color: Color,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Medium,
            color = SlotOneColors.InkSecondary,
        )
    }
}
