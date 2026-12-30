package com.nitc.slotone.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nitc.slotone.data.LinkStatus
import com.nitc.slotone.data.NitcAcademicCalendar
import com.nitc.slotone.engine.TaskTimes
import com.nitc.slotone.model.AcademicDayInfo
import com.nitc.slotone.model.FriendProfile
import com.nitc.slotone.model.PeriodId
import com.nitc.slotone.model.ResolvedClassSession
import com.nitc.slotone.model.Subject
import com.nitc.slotone.ui.components.AnimatedToastOverlay
import com.nitc.slotone.ui.components.BottomNavigation
import com.nitc.slotone.ui.components.BrandMark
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
    plannerAction: String? = null,
    onPlannerActionHandled: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showTasks by remember { mutableStateOf(false) }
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
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().height(56.dp).padding(start = 20.dp, end = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(Modifier.weight(1f).bounceClick { viewModel.selectTab(NavTab.TODAY) },
                    verticalAlignment = Alignment.CenterVertically) {
                    BrandMark(24.dp)
                    Text("SlotOne", Modifier.padding(start = 9.dp), fontSize = 19.sp,
                        fontWeight = FontWeight.Bold, letterSpacing = (-0.7).sp, maxLines = 1)
                }
                if (uiState.availableUpdate != null && !uiState.updateBannerDismissed) {
                    IconButton(onClick = { updateSheetOpen = true }) {
                        Icon(Icons.Rounded.SystemUpdate, "Update available", tint = SlotOneColors.Accent)
                    }
                }
                IconButton(onClick = { myQrSheetOpen = true }) {
                    Icon(Icons.Rounded.QrCode2, "Share or scan QR", Modifier.size(23.dp))
                }
                IconButton(onClick = { settingsSheetOpen = true }) {
                    Icon(Icons.Rounded.Tune, "Settings", Modifier.size(22.dp))
                }
                val user = uiState.cloudUser
                if (user == null) {
                    TextButton(onClick = triggerGoogleSignIn, enabled = !uiState.authPending) {
                        Text(if (uiState.authPending) "Signing in" else "Sign in", fontWeight = FontWeight.Bold)
                    }
                } else {
                    IconButton(onClick = { settingsSheetOpen = true }) {
                        Box(Modifier.size(34.dp).background(SlotOneColors.AccentSoft, CircleShape),
                            contentAlignment = Alignment.Center) {
                            Text(user.displayName.take(1).uppercase(), color = SlotOneColors.Accent,
                                fontWeight = FontWeight.Bold)
                            val syncColor = when (uiState.syncStatus) {
                                CloudSyncStatus.SAVED -> SlotOneColors.Safe
                                CloudSyncStatus.SYNCING -> SlotOneColors.Accent
                                CloudSyncStatus.ERROR -> SlotOneColors.Danger
                                CloudSyncStatus.LOCAL -> SlotOneColors.InkMuted
                            }
                            Box(Modifier.align(Alignment.BottomEnd).size(9.dp).background(syncColor, CircleShape)
                                .border(1.dp, SlotOneColors.Canvas, CircleShape))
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
                        onOpenTasksTab = { showTasks = true; viewModel.selectTab(NavTab.CALENDAR) },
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
                        plannerAction = plannerAction ?: if (showTasks) com.nitc.slotone.MainActivity.OPEN_TASKS else null,
                        onPlannerActionHandled = { showTasks = false; onPlannerActionHandled() },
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
                        onAddCourse = { openAddSubject(null) },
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
        BottomNavigation(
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
