package com.nitc.slotone.ui

import android.app.Activity
import com.nitc.slotone.data.LinkStatus
import com.nitc.slotone.data.NitcAcademicCalendar
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nitc.slotone.engine.TaskTimes
import com.nitc.slotone.model.AcademicDayInfo
import com.nitc.slotone.model.FriendProfile
import com.nitc.slotone.model.PeriodId
import com.nitc.slotone.model.ResolvedClassSession
import com.nitc.slotone.model.Subject
import com.nitc.slotone.ui.components.AnimatedToastOverlay
import com.nitc.slotone.ui.components.BrandMark
import com.nitc.slotone.ui.components.FloatingBottomDock
import com.nitc.slotone.ui.components.LiveQrScannerDialog
import com.nitc.slotone.ui.components.bounceClick
import com.nitc.slotone.ui.screens.AttendanceScreen
import com.nitc.slotone.ui.screens.CalendarScreen
import com.nitc.slotone.ui.screens.TimetableScreen
import com.nitc.slotone.ui.screens.TodayScreen
import com.nitc.slotone.ui.sheets.AppUpdateSheet
import com.nitc.slotone.ui.sheets.CalendarDayOverrideSheet
import com.nitc.slotone.ui.sheets.ClassActionSheet
import com.nitc.slotone.ui.sheets.ExtraClassSheet
import com.nitc.slotone.ui.sheets.FriendTimetableSheet
import com.nitc.slotone.ui.sheets.MyQrShareSheet
import com.nitc.slotone.ui.sheets.SettingsSheet
import com.nitc.slotone.ui.sheets.SubjectEditorSheet
import com.nitc.slotone.ui.theme.SlotOneColors
import com.nitc.slotone.viewmodel.CloudSyncStatus
import com.nitc.slotone.viewmodel.NavTab
import com.nitc.slotone.viewmodel.SlotOneViewModel
import com.nitc.slotone.viewmodel.ToastTone

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun SlotOneApp(
    viewModel: SlotOneViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }

    var selectedSession by remember { mutableStateOf<ResolvedClassSession?>(null) }
    var subjectSheetOpen by remember { mutableStateOf(false) }
    var editingSubject by remember { mutableStateOf<Subject?>(null) }
    var preselectedSlot by remember { mutableStateOf<String?>(null) }

    var extraSheetOpen by remember { mutableStateOf(false) }
    var extraDefaultDate by remember { mutableStateOf<String?>(null) }
    var extraDefaultPeriodId by remember { mutableStateOf<PeriodId?>(null) }

    var settingsSheetOpen by remember { mutableStateOf(false) }
    var editingCalendarDay by remember { mutableStateOf<AcademicDayInfo?>(null) }

    // Friends QR & Auto-Updater UI State
    var qrScannerOpen by remember { mutableStateOf(false) }
    var myQrSheetOpen by remember { mutableStateOf(false) }
    var selectedFriend by remember { mutableStateOf<FriendProfile?>(null) }
    var updateSheetOpen by remember { mutableStateOf(false) }

    val triggerGoogleSignIn: () -> Unit = {
        if (activity != null) {
            viewModel.signInWithGoogle(activity)
        }
    }

    LaunchedEffect(uiState.subjects, selectedSession) {
        if (selectedSession != null && uiState.subjects.none { it.id == selectedSession!!.subject.id }) {
            selectedSession = null
        }
    }

    val friendLink: (FriendProfile) -> LinkStatus = { friend ->
        when {
            friend.shareKey == null -> LinkStatus.SNAPSHOT
            uiState.cloudUser == null -> LinkStatus.SIGN_IN
            else -> uiState.linkStatuses[friend.shareKey] ?: LinkStatus.CONNECTING
        }
    }

    val openAddSubject: (String?) -> Unit = { slotCode ->
        editingSubject = null
        preselectedSlot = slotCode
        subjectSheetOpen = true
    }

    val openEditSubject: (Subject) -> Unit = { subject ->
        editingSubject = subject
        preselectedSlot = null
        subjectSheetOpen = true
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SlotOneColors.Canvas),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Whisper-Clean Frameless Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .height(56.dp)
                    .padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.bounceClick(onClick = { viewModel.selectTab(NavTab.TODAY) }),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    Box(Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                        .background(if (SlotOneColors.dark) Color.White else Color.Transparent)
                        .padding(if (SlotOneColors.dark) 3.dp else 0.dp)) {
                        BrandMark(size = if (SlotOneColors.dark) 22.dp else 26.dp)
                    }
                    Text(
                        text = "SlotOne",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = SlotOneColors.InkPrimary,
                        letterSpacing = (-0.4).sp,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    // Subtle 1-Tap Update Available Pill (only when a newer GitHub release exists)
                    val update = uiState.availableUpdate
                    if (update != null && !uiState.updateBannerDismissed) {
                        Surface(
                            modifier = Modifier.bounceClick(onClick = { updateSheetOpen = true }),
                            shape = CircleShape,
                            color = SlotOneColors.AccentSoft,
                            border = BorderStroke(0.75.dp, SlotOneColors.AccentBorder),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Rounded.SystemUpdate, null, tint = SlotOneColors.Accent, modifier = Modifier.size(13.dp))
                                Text(
                                    text = "v${update.versionName}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SlotOneColors.Accent,
                                )
                            }
                        }
                    }

                    // 1-Tap My QR Share & Friend Scan Hub
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .bounceClick(onClick = { myQrSheetOpen = true }),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QrCode2,
                            contentDescription = "Share or scan QR",
                            tint = SlotOneColors.InkSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    // Clean Account Avatar / Sign-in Pill
                    val user = uiState.cloudUser
                    if (user != null) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .bounceClick(onClick = { settingsSheetOpen = true }),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(SlotOneColors.Action),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = (user.displayName.firstOrNull() ?: 'U').uppercase(),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SlotOneColors.OnAction,
                                )
                            }
                            val dotColor = when (uiState.syncStatus) {
                                CloudSyncStatus.SAVED -> SlotOneColors.Safe
                                CloudSyncStatus.SYNCING -> SlotOneColors.Accent
                                CloudSyncStatus.ERROR -> SlotOneColors.Danger
                                CloudSyncStatus.LOCAL -> SlotOneColors.InkMuted
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(SlotOneColors.Canvas)
                                    .padding(1.5.dp)
                                    .clip(CircleShape)
                                    .background(dotColor),
                            )
                        }
                    } else {
                        Surface(
                            modifier = Modifier.bounceClick(
                                enabled = !uiState.authPending,
                                onClick = triggerGoogleSignIn,
                            ),
                            shape = CircleShape,
                            color = SlotOneColors.Surface,
                            border = BorderStroke(0.75.dp, SlotOneColors.Hairline),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                if (uiState.authPending) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(13.dp),
                                        strokeWidth = 2.dp,
                                        color = SlotOneColors.Accent,
                                    )
                                } else {
                                    Icon(Icons.Rounded.AccountCircle, null, tint = SlotOneColors.Accent, modifier = Modifier.size(15.dp))
                                }
                                Text(
                                    text = if (uiState.authPending) "Signing in" else "Sign in",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SlotOneColors.InkPrimary,
                                )
                            }
                        }
                    }

                    // Minimal Settings Icon (zero notifications bloat)
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .bounceClick(onClick = { settingsSheetOpen = true }),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Settings",
                            tint = SlotOneColors.InkSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                        if (uiState.availableUpdate != null) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 6.dp, end = 6.dp)
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(SlotOneColors.Accent),
                            )
                        }
                    }
                }
            }

            // Instant Zero-Lag Tab Switch (no double-composition AnimatedContent)
            Box(modifier = Modifier.weight(1f)) {
                when (uiState.activeTab) {
                    NavTab.TODAY -> TodayScreen(
                        subjects = uiState.subjects,
                        overrides = uiState.overrides,
                        attendance = uiState.attendance,
                        calendarOverrides = uiState.calendarOverrides,
                        tasks = uiState.tasks,
                        respectAcademicCalendar = uiState.settings.respectAcademicCalendar,
                        selectedDate = uiState.selectedDate,
                        mondayIso = uiState.mondayIso,
                        onShiftWeek = viewModel::shiftWeek,
                        onJumpToDate = { viewModel.jumpToDate(it, switchToToday = false) },
                        onSelectDateInWeek = viewModel::selectDateInCurrentWeek,
                        onSelectSession = { selectedSession = it },
                        onQuickMarkAttendance = { session, status -> viewModel.markAttendance(session, status) },
                        onRestoreSession = viewModel::restoreSession,
                        onOpenExtraClass = { dateIso ->
                            extraDefaultDate = dateIso
                            extraDefaultPeriodId = null
                            extraSheetOpen = true
                        },
                        onOpenAddSubject = { openAddSubject(null) },
                        onOpenAcademicDayDetail = { editingCalendarDay = it },
                        onToggleTask = viewModel::toggleTaskCompleted,
                        onOpenTasksTab = { viewModel.selectTab(NavTab.CALENDAR) },
                    )

                    NavTab.TIMETABLE -> TimetableScreen(
                        subjects = uiState.subjects,
                        overrides = uiState.overrides,
                        attendance = uiState.attendance,
                        calendarOverrides = uiState.calendarOverrides,
                        friends = uiState.friends,
                        friendLink = friendLink,
                        respectAcademicCalendar = uiState.settings.respectAcademicCalendar,
                        mondayIso = uiState.mondayIso,
                        onShiftWeek = viewModel::shiftWeek,
                        onJumpToDate = { viewModel.jumpToDate(it, switchToToday = false) },
                        onSelectSession = { selectedSession = it },
                        onOpenExtraClass = { dateIso, periodId ->
                            extraDefaultDate = dateIso
                            extraDefaultPeriodId = periodId
                            extraSheetOpen = true
                        },
                        onOpenAddSubject = openAddSubject,
                        onEditSubject = openEditSubject,
                        onDeleteSubject = viewModel::deleteSubject,
                        onOpenAcademicDayDetail = { editingCalendarDay = it },
                        onOpenScanFriendQr = { qrScannerOpen = true },
                        onOpenMyQr = { myQrSheetOpen = true },
                        onSelectFriend = { selectedFriend = it },
                        tasks = uiState.tasks,
                    )

                    NavTab.CALENDAR -> CalendarScreen(
                        subjects = uiState.subjects,
                        overrides = uiState.overrides,
                        attendance = uiState.attendance,
                        calendarOverrides = uiState.calendarOverrides,
                        tasks = uiState.tasks,
                        respectAcademicCalendar = uiState.settings.respectAcademicCalendar,
                        onJumpToDate = { dateIso -> viewModel.jumpToDate(dateIso, switchToToday = true) },
                        onEditCalendarDay = { dateIso ->
                            editingCalendarDay = NitcAcademicCalendar.resolveDay(
                                dateStr = dateIso,
                                customOverrides = uiState.calendarOverrides,
                                respectAcademicCalendar = uiState.settings.respectAcademicCalendar,
                            )
                        },
                        onSelectSession = { selectedSession = it },
                        onQuickAddTask = { title, dueDate ->
                            viewModel.quickAddTask(title = title, dueDate = dueDate)
                        },
                        onSaveTask = { id, title, notes, dueDate, dueTime, reminderMinutesBefore, subjectId, category, priority ->
                            viewModel.saveTask(
                                id = id,
                                title = title,
                                notes = notes,
                                dueDate = dueDate,
                                dueTime = dueTime,
                                subjectId = subjectId,
                                category = category,
                                priority = priority,
                                reminderMinutesBefore = reminderMinutesBefore,
                            )
                        },
                        onToggleTask = viewModel::toggleTaskCompleted,
                        onRescheduleTask = viewModel::rescheduleTask,
                        onDeleteTask = viewModel::deleteTask,
                        onClearCompleted = viewModel::clearCompletedTasks,
                    )

                    NavTab.ATTENDANCE -> AttendanceScreen(
                        subjects = uiState.subjects,
                        attendance = uiState.attendance,
                        overrides = uiState.overrides,
                        calendarOverrides = uiState.calendarOverrides,
                        respectAcademicCalendar = uiState.settings.respectAcademicCalendar,
                        globalTarget = uiState.settings.targetAttendance,
                        onClearAttendance = viewModel::clearAttendance,
                    )
                }
            }
        }

        AnimatedToastOverlay(
            toast = uiState.toast,
            onDismiss = viewModel::dismissToast,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 90.dp),
        )

        val calendarBadgeCount = remember(uiState.tasks) {
            val buckets = TaskTimes.bucketTasks(uiState.tasks)
            buckets.overdue.size + buckets.today.size
        }
        FloatingBottomDock(
            activeTab = uiState.activeTab,
            onSelectTab = viewModel::selectTab,
            calendarBadgeCount = calendarBadgeCount,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }

    selectedSession?.let { session ->
        ClassActionSheet(
            session = session,
            onDismiss = { selectedSession = null },
            onMarkAttendance = viewModel::markAttendance,
            onClearAttendance = viewModel::clearAttendance,
            onCancelSession = viewModel::cancelSession,
            onRestoreSession = viewModel::restoreSession,
            onRemoveOverride = viewModel::removeOverrideById,
        )
    }

    if (subjectSheetOpen) {
        SubjectEditorSheet(
            editingSubject = editingSubject,
            preselectedSlot = preselectedSlot,
            existingSubjects = uiState.subjects,
            overrides = uiState.overrides,
            calendarOverrides = uiState.calendarOverrides,
            respectAcademicCalendar = uiState.settings.respectAcademicCalendar,
            defaultTargetAttendance = uiState.settings.targetAttendance,
            onDismiss = { subjectSheetOpen = false },
            onSave = viewModel::saveSubject,
        )
    }

    if (extraSheetOpen) {
        ExtraClassSheet(
            subjects = uiState.subjects,
            overrides = uiState.overrides,
            calendarOverrides = uiState.calendarOverrides,
            respectAcademicCalendar = uiState.settings.respectAcademicCalendar,
            defaultDate = extraDefaultDate,
            defaultPeriodId = extraDefaultPeriodId,
            onDismiss = { extraSheetOpen = false },
            onAddExtra = viewModel::addExtraClass,
        )
    }

    editingCalendarDay?.let { dayInfo ->
        CalendarDayOverrideSheet(
            dayInfo = dayInfo,
            onDismiss = { editingCalendarDay = null },
            onSaveOverride = viewModel::saveCalendarOverride,
            onRemoveOverride = viewModel::removeCalendarOverride,
        )
    }

    if (qrScannerOpen) {
        LiveQrScannerDialog(
            onScanned = { rawQr ->
                qrScannerOpen = false
                val added = viewModel.addOrUpdateFriendFromQr(rawQr)
                if (added != null) {
                    selectedFriend = added
                }
            },
            onDismiss = { qrScannerOpen = false },
        )
    }

    if (myQrSheetOpen) {
        MyQrShareSheet(
            defaultDisplayName = uiState.cloudUser?.displayName ?: "NITC Student",
            subjects = uiState.subjects,
            buildPayload = viewModel::buildMyQrPayload,
            sharing = uiState.sharing,
            signedIn = uiState.cloudUser != null,
            ready = uiState.scheduleReady,
            onToggleSharing = viewModel::toggleSharing,
            onCopiedToast = {
                viewModel.showToast("Share Code Copied", "Friends can paste this in Scan QR.", ToastTone.SUCCESS)
            },
            onOpenScanner = { qrScannerOpen = true },
            onOpenAddCourse = { openAddSubject(null) },
            onDismiss = { myQrSheetOpen = false },
        )
    }

    uiState.friends.firstOrNull { it.id == selectedFriend?.id }?.let { friend ->
        FriendTimetableSheet(
            friend = friend,
            linkStatus = friendLink(friend),
            mySubjects = uiState.subjects,
            myOverrides = uiState.overrides,
            calendarOverrides = uiState.calendarOverrides,
            respectAcademicCalendar = uiState.settings.respectAcademicCalendar,
            initialMondayIso = com.nitc.slotone.engine.TimetableEngine.getMondayOfWeek(com.nitc.slotone.engine.TimetableEngine.todayIso()),
            onDeleteFriend = viewModel::deleteFriend,
            onDismiss = { selectedFriend = null },
        )
    }

    if (updateSheetOpen && uiState.availableUpdate != null) {
        AppUpdateSheet(
            release = uiState.availableUpdate!!,
            downloadProgress = uiState.updateDownloadProgress,
            downloadedApk = uiState.downloadedApk,
            errorMessage = uiState.updateError,
            onDownloadOrInstall = {
                if (activity != null) {
                    viewModel.downloadAndInstallUpdate(activity)
                }
            },
            onDismiss = { updateSheetOpen = false },
        )
    }

    if (settingsSheetOpen) {
        SettingsSheet(
            settings = uiState.settings,
            cloudUser = uiState.cloudUser,
            authPending = uiState.authPending,
            syncStatus = uiState.syncStatus,
            cloudError = uiState.cloudError,
            availableUpdate = uiState.availableUpdate,
            checkingUpdate = uiState.checkingUpdate,
            onSignIn = triggerGoogleSignIn,
            onSignOut = viewModel::signOut,
            onCheckForUpdates = { viewModel.checkForUpdates(silent = false) },
            onOpenUpdateSheet = {
                settingsSheetOpen = false
                updateSheetOpen = true
            },
            onDismiss = { settingsSheetOpen = false },
            onUpdateSettings = viewModel::updateSettings,
            onClearAllData = viewModel::clearAllSubjectsAndData,
        )
    }
}
