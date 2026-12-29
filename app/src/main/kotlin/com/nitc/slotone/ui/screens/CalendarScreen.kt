package com.nitc.slotone.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nitc.slotone.data.NitcAcademicCalendar
import com.nitc.slotone.engine.TimetableEngine
import com.nitc.slotone.model.AcademicCalendarOverride
import com.nitc.slotone.model.AcademicDayInfo
import com.nitc.slotone.model.AcademicDayKind
import com.nitc.slotone.model.AttendanceRecord
import com.nitc.slotone.model.ScheduleOverride
import com.nitc.slotone.model.StudentTask
import com.nitc.slotone.model.Subject
import com.nitc.slotone.ui.components.StatusPill
import com.nitc.slotone.ui.components.SurfaceCard
import com.nitc.slotone.ui.components.bounceClick
import com.nitc.slotone.ui.theme.SlotOneColors
import com.nitc.slotone.ui.theme.tone
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/**
 * Serene, borderless Apple-Calendar inspired NITC Winter 2026–27 Academic Calendar
 * with smooth HorizontalPager swipeable monthly cards synced with the 8-month scrubber.
 */
@Composable
fun CalendarScreen(
    subjects: List<Subject>,
    overrides: List<ScheduleOverride>,
    attendance: List<AttendanceRecord>,
    calendarOverrides: List<AcademicCalendarOverride>,
    tasks: List<StudentTask>,
    respectAcademicCalendar: Boolean,
    onJumpToDate: (String) -> Unit,
    onEditCalendarDay: (AcademicDayInfo) -> Unit,
) {
    val clock = com.nitc.slotone.ui.components.currentMinute()
    val todayIso = clock.toLocalDate().toString()
    val todayDate = remember(todayIso) { LocalDate.parse(todayIso) }
    val scope = rememberCoroutineScope()

    val initialMonthIdx = remember(todayDate) {
        val idx = NitcAcademicCalendar.CALENDAR_MONTHS.indexOf(YearMonth.from(todayDate))
        if (idx >= 0) idx else 0
    }

    val monthPagerState = rememberPagerState(
        initialPage = initialMonthIdx,
        pageCount = { NitcAcademicCalendar.CALENDAR_MONTHS.size },
    )

    var selectedDateIso by remember {
        mutableStateOf(
            if (todayIso in "2026-12-01".."2027-07-31") todayIso else NitcAcademicCalendar.FIRST_INSTRUCTIONAL_DATE
        )
    }
    var milestonesExpanded by remember { mutableStateOf(false) }

    val monthIdx = monthPagerState.currentPage
    val currentMonth = NitcAcademicCalendar.CALENDAR_MONTHS[monthIdx]
    androidx.compose.runtime.LaunchedEffect(monthPagerState.settledPage) {
        val month = NitcAcademicCalendar.CALENDAR_MONTHS[monthPagerState.settledPage]
        val selected = LocalDate.parse(selectedDateIso)
        if (YearMonth.from(selected) != month) {
            selectedDateIso = if (YearMonth.from(todayDate) == month) todayIso
                else month.atDay(selected.dayOfMonth.coerceAtMost(month.lengthOfMonth())).toString()
        }
    }
    val selectedDayInfo = remember(selectedDateIso, calendarOverrides, respectAcademicCalendar) {
        NitcAcademicCalendar.resolveDay(selectedDateIso, calendarOverrides, respectAcademicCalendar)
    }
    val selectedDaySessions = remember(selectedDateIso, subjects, overrides, attendance, calendarOverrides, respectAcademicCalendar) {
        TimetableEngine.resolveSessionsForDate(
            dateStr = selectedDateIso,
            subjects = subjects,
            overrides = overrides,
            attendanceRecords = attendance,
            calendarOverrides = calendarOverrides,
            respectAcademicCalendar = respectAcademicCalendar,
        )
    }

    val selectedDayTasks = remember(selectedDateIso, tasks) {
        tasks.filter { !it.completed && it.dueDate == selectedDateIso }
    }

    val jumpToDateLocal = { targetIso: String ->
        selectedDateIso = targetIso
        val idx = NitcAcademicCalendar.CALENDAR_MONTHS.indexOf(YearMonth.from(LocalDate.parse(targetIso)))
        if (idx >= 0) {
            scope.launch { monthPagerState.animateScrollToPage(idx) }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 14.dp, bottom = 106.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // 1. Clean Editorial Month Header
        item(key = "cal_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "WINTER SEMESTER 2026–27",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.7.sp,
                        color = SlotOneColors.InkMuted,
                    )
                    Text(
                        text = "${currentMonth.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)} ${currentMonth.year}",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.6).sp,
                        color = SlotOneColors.InkPrimary,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .bounceClick(
                                enabled = monthIdx > 0,
                                onClick = { scope.launch { monthPagerState.animateScrollToPage(monthIdx - 1) } },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.ChevronLeft,
                            "Previous month",
                            tint = if (monthIdx > 0) SlotOneColors.InkPrimary else SlotOneColors.InkMuted.copy(alpha = 0.3f),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .bounceClick(
                                enabled = monthIdx < NitcAcademicCalendar.CALENDAR_MONTHS.lastIndex,
                                onClick = { scope.launch { monthPagerState.animateScrollToPage(monthIdx + 1) } },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.ChevronRight,
                            "Next month",
                            tint = if (monthIdx < NitcAcademicCalendar.CALENDAR_MONTHS.lastIndex) {
                                SlotOneColors.InkPrimary
                            } else {
                                SlotOneColors.InkMuted.copy(alpha = 0.3f)
                            },
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }

        // 2. Minimal 8-Month Scrubber
        item(key = "month_pills") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                NitcAcademicCalendar.CALENDAR_MONTHS.forEachIndexed { idx, ym ->
                    val active = idx == monthIdx
                    val bg by animateColorAsState(
                        if (active) SlotOneColors.Action else Color.Transparent,
                        label = "mBg",
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(bg)
                            .clickable { scope.launch { monthPagerState.animateScrollToPage(idx) } }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = ym.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH),
                            fontSize = 10.5.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            color = if (active) SlotOneColors.OnAction else SlotOneColors.InkMuted,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        // 3. Swipeable Borderless Month Cards (HorizontalPager!)
        item(key = "cal_grid_pager") {
            HorizontalPager(
                state = monthPagerState,
                contentPadding = PaddingValues(horizontal = 18.dp),
                pageSpacing = 20.dp,
                beyondViewportPageCount = 0,
                modifier = Modifier.fillMaxWidth(),
            ) { page ->
                val ym = NitcAcademicCalendar.CALENDAR_MONTHS[page]
                val monthDays = remember(ym, calendarOverrides, respectAcademicCalendar) {
                    (1..ym.lengthOfMonth()).map { dayNum ->
                        val iso = ym.atDay(dayNum).toString()
                        dayNum to NitcAcademicCalendar.resolveDay(iso, calendarOverrides, respectAcademicCalendar)
                    }
                }
                SurfaceCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            listOf("M", "T", "W", "T", "F", "S", "S").forEachIndexed { idx, label ->
                                Text(
                                    text = label,
                                    modifier = Modifier.weight(1f),
                                    textAlign = TextAlign.Center,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (idx >= 5) SlotOneColors.InkMuted.copy(alpha = 0.65f) else SlotOneColors.InkMuted,
                                )
                            }
                        }

                        val firstDay = ym.atDay(1)
                        val leadingBlanks = firstDay.dayOfWeek.value - 1
                        val totalDays = ym.lengthOfMonth()
                        val weeks = ((leadingBlanks + totalDays + 6) / 7)

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (w in 0 until weeks) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    for (d in 0 until 7) {
                                        val dayNum = w * 7 + d - leadingBlanks + 1
                                        if (dayNum !in 1..totalDays) {
                                            Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                                        } else {
                                            val (_, info) = monthDays[dayNum - 1]
                                            val iso = info.date
                                            BorderlessDayCell(
                                                dayNumber = dayNum,
                                                info = info,
                                                isSelected = iso == selectedDateIso,
                                                isToday = iso == todayIso,
                                                onClick = { selectedDateIso = iso },
                                                modifier = Modifier.weight(1f).aspectRatio(1f),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(2.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            LegendDot("Holiday", SlotOneColors.Danger)
                            LegendDot("Exam", SlotOneColors.Exam)
                            LegendDot("Fri TT", SlotOneColors.Accent)
                            LegendDot("Ragam", SlotOneColors.Fest)
                        }
                    }
                }
            }
        }

        // 4. Clean Selected Date Detail Card
        item(key = "selected_day") {
            AnimatedContent(
                targetState = selectedDayInfo,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "selectedDayInfoAnim",
                modifier = Modifier.padding(horizontal = 18.dp),
            ) { info ->
                val tone = info.kind.tone(isSwap = info.isTimetableSwap)
                SurfaceCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = TimetableEngine.formatFullDate(info.date),
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = SlotOneColors.InkMuted,
                                )
                                Text(
                                    text = info.title,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SlotOneColors.InkPrimary,
                                )
                                if (info.subtitle.isNotBlank()) {
                                    Text(
                                        text = info.subtitle,
                                        fontSize = 12.sp,
                                        color = SlotOneColors.InkSecondary,
                                    )
                                }
                                if (selectedDayTasks.isNotEmpty()) {
                                    Text(
                                        text = "Tasks due: ${selectedDayTasks.joinToString(", ") { it.title }}",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = SlotOneColors.Accent,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            StatusPill(
                                text = when {
                                    info.isTimetableSwap && info.followsWeekday != null -> "${info.followsWeekday.name} TT"
                                    info.instructionalDayNumber != null -> "Day ${info.instructionalDayNumber}"
                                    else -> info.kind.label
                                },
                                bg = tone.bg,
                                fg = tone.fg,
                                mono = true,
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .bounceClick(onClick = { onJumpToDate(info.date) }),
                                shape = RoundedCornerShape(14.dp),
                                color = SlotOneColors.Action,
                            ) {
                                Row(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = if (selectedDaySessions.isNotEmpty()) {
                                            "View Classes (${selectedDaySessions.size})"
                                        } else {
                                            "Open Day"
                                        },
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = SlotOneColors.OnAction,
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = SlotOneColors.OnAction, modifier = Modifier.size(14.dp))
                                }
                            }

                            Surface(
                                modifier = Modifier.bounceClick(onClick = { onEditCalendarDay(info) }),
                                shape = RoundedCornerShape(14.dp),
                                color = SlotOneColors.SurfaceMuted,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(Icons.Rounded.EditCalendar, "Edit day", tint = SlotOneColors.InkPrimary, modifier = Modifier.size(15.dp))
                                    Text(if (info.isCustomOverride) "Edited" else "Edit", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = SlotOneColors.InkPrimary)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. Collapsible Official Key Dates
        item(key = "milestones") {
            SurfaceCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                shape = RoundedCornerShape(20.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { milestonesExpanded = !milestonesExpanded }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Key Semester Dates", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = SlotOneColors.InkPrimary)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("${NitcAcademicCalendar.OFFICIAL_MILESTONES.size}", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = SlotOneColors.InkMuted)
                        Icon(
                            imageVector = if (milestonesExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = "Toggle key dates",
                            tint = SlotOneColors.InkMuted,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                AnimatedVisibility(visible = milestonesExpanded) {
                    Column {
                        HorizontalDivider(thickness = 0.6.dp, color = SlotOneColors.Hairline)
                        NitcAcademicCalendar.OFFICIAL_MILESTONES.forEachIndexed { idx, m ->
                            val tone = m.category.tone(isSwap = m.title.contains("Friday's"))
                            val dateRangeLabel = if (m.endDate != null) {
                                "${TimetableEngine.formatShortDate(m.startDate)} – ${TimetableEngine.formatShortDate(m.endDate)}"
                            } else {
                                TimetableEngine.formatShortDate(m.startDate)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        jumpToDateLocal(m.startDate)
                                        milestonesExpanded = false
                                    }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(tone.dot))
                                Text(
                                    text = m.title,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = SlotOneColors.InkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = dateRangeLabel,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold,
                                    color = tone.fg,
                                )
                            }
                            if (idx < NitcAcademicCalendar.OFFICIAL_MILESTONES.lastIndex) {
                                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp, color = SlotOneColors.Hairline)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BorderlessDayCell(
    dayNumber: Int,
    info: AcademicDayInfo,
    isSelected: Boolean,
    isToday: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isSpecial = info.isTimetableSwap ||
        (info.kind != AcademicDayKind.INSTRUCTIONAL &&
            info.kind != AcademicDayKind.WEEKEND &&
            info.kind != AcademicDayKind.BREAK)
    val tone = info.kind.tone(isSwap = info.isTimetableSwap)

    val bg = when {
        isSelected -> SlotOneColors.Action
        isSpecial -> tone.bg
        else -> Color.Transparent
    }
    val textColor = when {
        isSelected -> SlotOneColors.OnAction
        isSpecial -> tone.fg
        isToday -> SlotOneColors.Accent
        info.kind == AcademicDayKind.WEEKEND || info.kind == AcademicDayKind.BREAK -> SlotOneColors.InkMuted.copy(alpha = 0.7f)
        else -> SlotOneColors.InkPrimary
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .then(
                if (isToday && !isSelected) Modifier.border(1.2.dp, SlotOneColors.Accent, RoundedCornerShape(12.dp))
                else Modifier
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = dayNumber.toString(),
                fontSize = 12.5.sp,
                fontWeight = if (isSelected || isToday || isSpecial) FontWeight.Bold else FontWeight.Medium,
                color = textColor,
                lineHeight = 14.sp,
            )
            if (info.isTimetableSwap) {
                Text(
                    text = "FRI",
                    fontSize = 6.5.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isSelected) SlotOneColors.OnAction.copy(alpha = .8f) else SlotOneColors.Accent,
                    lineHeight = 7.sp,
                )
            } else if (isSpecial) {
                Box(
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(3.5.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) SlotOneColors.OnAction else tone.dot),
                )
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(color))
        Text(text = label, fontSize = 10.5.sp, color = SlotOneColors.InkMuted)
    }
}
