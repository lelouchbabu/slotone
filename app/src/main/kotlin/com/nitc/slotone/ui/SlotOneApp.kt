package com.nitc.slotone.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nitc.slotone.data.LinkStatus
import com.nitc.slotone.data.NitcAcademicCalendar
import com.nitc.slotone.data.TimetableExporter
import com.nitc.slotone.engine.CampusToolsEngine
import com.nitc.slotone.engine.TaskTimes
import com.nitc.slotone.engine.TimetableEngine
import com.nitc.slotone.model.AcademicDayInfo
import com.nitc.slotone.model.AttendanceStatus
import com.nitc.slotone.model.FriendProfile
import com.nitc.slotone.model.PeriodId
import com.nitc.slotone.model.ResolvedClassSession
import com.nitc.slotone.model.Subject
import com.nitc.slotone.ui.components.AnimatedToastOverlay
import com.nitc.slotone.ui.components.BottomNavigation
import com.nitc.slotone.ui.components.LiveQrScannerDialog
import com.nitc.slotone.ui.components.currentMinute
import com.nitc.slotone.ui.screens.AttendanceScreen
import com.nitc.slotone.ui.screens.CalendarScreen
import com.nitc.slotone.ui.screens.TimetableScreen
import com.nitc.slotone.ui.screens.TodayScreen
import com.nitc.slotone.ui.screens.ToolsScreen
import com.nitc.slotone.ui.sheets.AppUpdateSheet
import com.nitc.slotone.ui.sheets.CalendarDayOverrideSheet
import com.nitc.slotone.ui.sheets.ClassActionSheet
import com.nitc.slotone.ui.sheets.ExportTimetableSheet
import com.nitc.slotone.ui.sheets.ExtraClassSheet
import com.nitc.slotone.ui.sheets.FriendTimetableSheet
import com.nitc.slotone.ui.sheets.GroupFreeTogetherSheet
import com.nitc.slotone.ui.sheets.MessPickerSheet
import com.nitc.slotone.ui.sheets.MyQrShareSheet
import com.nitc.slotone.ui.sheets.SettingsSheet
import com.nitc.slotone.ui.sheets.SubjectEditorSheet
import com.nitc.slotone.ui.theme.SlotOneColors
import com.nitc.slotone.viewmodel.CampusToolTab
import com.nitc.slotone.viewmodel.CampusToolsViewModel
import com.nitc.slotone.viewmodel.NavTab
import com.nitc.slotone.viewmodel.SlotOneViewModel
import com.nitc.slotone.viewmodel.ToastTone
import java.time.ZoneId
import kotlinx.coroutines.launch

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
    val toolsViewModel: CampusToolsViewModel = viewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val toolsState by toolsViewModel.state.collectAsStateWithLifecycle()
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

    var profileOpen by remember { mutableStateOf(false) }
    var settingsSheetOpen by remember { mutableStateOf(false) }
    var editingCalendarDay by remember { mutableStateOf<AcademicDayInfo?>(null) }

    // Friends QR, Tools & Auto-Updater UI State
    var qrScannerOpen by remember { mutableStateOf(false) }
    var myQrSheetOpen by remember { mutableStateOf(false) }
    var selectedFriend by remember { mutableStateOf<FriendProfile?>(null) }
    var groupFreeSheetOpen by remember { mutableStateOf(false) }
    var exportImageSheetOpen by remember { mutableStateOf(false) }
    var updateSheetOpen by remember { mutableStateOf(false) }
    var messPickerOpen by remember { mutableStateOf(false) }
    val appScope = rememberCoroutineScope()

    // Compute subtle Today schedule-aware Campus hints (Bus + Mess lunch)
    val nowLocal = currentMinute()
    val istClock = remember(nowLocal) {
        nowLocal.atZone(ZoneId.systemDefault()).withZoneSameInstant(ZoneId.of("Asia/Kolkata"))
    }
    val todayBusHint = remember(toolsState.busDataset, toolsState.selectedBusStop, istClock) {
        val todayIst = istClock.toLocalDate()
        if (CampusToolsEngine.isWeekend(todayIst)) null
        else {
            val nowMin = istClock.hour * 60 + istClock.minute
            val nextTrip = CampusToolsEngine.resolveBusTrips(toolsState.busDataset, toolsState.selectedBusStop, nowMin)
                .first.firstOrNull()
            if (nextTrip != null && nextTrip.minutesFromNow in 0..90) {
                val stopShort = CampusToolsEngine.shortStopLabel(nextTrip.trip.from)
                "Next bus · ${nextTrip.depart12h} from $stopShort (${CampusToolsEngine.formatCountdown(nextTrip.minutesFromNow)})"
            } else {
                null
            }
        }
    }
    val todayLunchHint = remember(toolsState.messDataset, toolsState.selectedMessCode, istClock) {
        val todayIst = istClock.toLocalDate()
        val nowMin = istClock.hour * 60 + istClock.minute
        val lunch = CampusToolsEngine.resolveMealsForDate(
            dataset = toolsState.messDataset,
            date = todayIst,
            today = todayIst,
            nowMinutes = nowMin,
            messCode = toolsState.selectedMessCode,
        ).firstOrNull { it.meal.meal.equals("Lunch", ignoreCase = true) }
        lunch?.meal?.items?.take(2)?.takeIf { it.isNotEmpty() }?.let { items ->
            "${toolsState.selectedMessCode} · ${items.joinToString(", ")}"
        }
    }

    LaunchedEffect(uiState.loaded, uiState.settings.campusApiBaseUrl) {
        if (uiState.loaded) {
            toolsViewModel.syncLegacyPreferences(
                busStop = uiState.settings.preferredBusStop,
                messCode = uiState.settings.preferredMessCode,
                craveboxId = uiState.settings.preferredCraveboxId,
                laundryLocation = uiState.settings.preferredLaundryLocation,
            )
            toolsViewModel.onApiBaseUrlChanged(
                baseUrl = uiState.settings.campusApiBaseUrl,
            )
        }
    }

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
            PageHeader(
                tab = uiState.activeTab,
                selectedDate = uiState.selectedDate,
                user = uiState.cloudUser,
                updateVersion = uiState.availableUpdate?.takeIf { !uiState.updateBannerDismissed }?.versionName,
                onOpenUpdate = { updateSheetOpen = true },
                onProfile = { profileOpen = true },
                onSettings = { settingsSheetOpen = true },
                onToday = { viewModel.jumpToDate(nowLocal.toLocalDate().toString(), switchToToday = false) },
                onEditDay = {
                    editingCalendarDay = NitcAcademicCalendar.resolveDay(
                        uiState.selectedDate, uiState.calendarOverrides, uiState.settings.respectAcademicCalendar,
                    )
                },
            )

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
                        onOpenExtraClass = { dateIso, period ->
                            extraDefaultDate = dateIso
                            extraDefaultPeriodId = period
                            extraSheetOpen = true
                        },
                        onOpenAddSubject = { openAddSubject(null) },
                        onOpenAcademicDayDetail = { editingCalendarDay = it },
                        onToggleTask = viewModel::toggleTaskCompleted,
                        onOpenTasksTab = { showTasks = true; viewModel.selectTab(NavTab.CALENDAR) },
                        onMarkAllPresent = { list -> viewModel.markMultipleAttendance(list, AttendanceStatus.PRESENT) },
                        busHint = todayBusHint,
                        lunchHint = todayLunchHint,
                        onOpenBusTool = {
                            toolsViewModel.selectTool(CampusToolTab.BUS)
                            viewModel.selectTab(NavTab.TOOLS)
                        },
                        onOpenMessTool = {
                            toolsViewModel.selectTool(CampusToolTab.MESS)
                            viewModel.selectTab(NavTab.TOOLS)
                        },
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
                        onOpenDay = { viewModel.jumpToDate(it, switchToToday = true) },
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
                        onOpenGroupFree = { groupFreeSheetOpen = true },
                        onOpenExportImage = { exportImageSheetOpen = true },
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
                        examSchedule = uiState.examSchedule,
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
                        onSaveExam = viewModel::saveExamEntry,
                        onDeleteExam = viewModel::deleteExamEntry,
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
                        onMarkAttendance = { s, status -> viewModel.markAttendance(s, status) },
                        onMarkMultipleAttendance = viewModel::markMultipleAttendance,
                        onAddCourse = { openAddSubject(null) },
                    )

                    NavTab.TOOLS -> ToolsScreen(
                        state = toolsState,
                        preferredBusStop = toolsState.selectedBusStop,
                        preferredMessCode = toolsState.selectedMessCode,
                        preferredCraveboxId = toolsState.selectedCraveboxId,
                        preferredLaundryLocation = toolsState.selectedLaundryLocation,
                        onSelectTool = toolsViewModel::selectTool,
                        onSelectBusStop = toolsViewModel::selectBusStop,
                        onOpenMessPicker = { messPickerOpen = true },
                        onSelectCraveboxMachine = toolsViewModel::selectCraveboxMachine,
                        onSelectLaundryLocation = toolsViewModel::selectLaundryLocation,
                        onRefreshLaundry = {
                            toolsViewModel.refreshLaundry(uiState.settings.campusApiBaseUrl, fresh = true)
                        },
                        onStartLaundryTimer = { label, mins ->
                            toolsViewModel.startLaundryTimer(label, mins)
                            viewModel.showToast("Timer started", "$label · ${mins}m countdown active.", ToastTone.SUCCESS)
                        },
                        onExtendLaundryTimer = { toolsViewModel.extendLaundryTimer(5) },
                        onClearLaundryTimer = toolsViewModel::clearLaundryTimer,
                        onWatchStock = toolsViewModel::watchStock,
                        onUpdateMachinePin = toolsViewModel::updateMachinePin,
                        onCopiedVpin = { vpin ->
                            viewModel.showToast("V-Pin Copied", "Machine code $vpin copied to clipboard.", ToastTone.SUCCESS)
                        },
                        onToggleFavoriteDish = toolsViewModel::toggleFavoriteDish,
                    )
                }
            }
            val calendarBadgeCount = remember(uiState.tasks, nowLocal) {
                val buckets = TaskTimes.bucketTasks(uiState.tasks)
                buckets.overdue.size + buckets.today.size
            }
            BottomNavigation(
                dayOfMonth = nowLocal.dayOfMonth,
                activeTab = uiState.activeTab,
                onSelectTab = viewModel::selectTab,
                calendarBadgeCount = calendarBadgeCount,
            )
        }

        AnimatedToastOverlay(
            toast = uiState.toast,
            onDismiss = viewModel::dismissToast,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 72.dp),
        )
    }

    selectedSession?.let { session ->
        val sharedFriends = remember(session.slotCode, uiState.friends) {
            TimetableEngine.friendsSharingSlot(session.slotCode, uiState.friends)
        }
        ClassActionSheet(
            session = session,
            sharedWithFriends = sharedFriends,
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
            onCancelDownload = viewModel::cancelUpdateDownload,
            onDismiss = { updateSheetOpen = false },
        )
    }

    if (groupFreeSheetOpen && uiState.friends.size >= 2) {
        GroupFreeTogetherSheet(
            friends = uiState.friends,
            mySubjects = uiState.subjects,
            myOverrides = uiState.overrides,
            calendarOverrides = uiState.calendarOverrides,
            respectAcademicCalendar = uiState.settings.respectAcademicCalendar,
            initialMondayIso = TimetableEngine.getMondayOfWeek(TimetableEngine.todayIso()),
            onDismiss = { groupFreeSheetOpen = false },
        )
    }

    if (exportImageSheetOpen && uiState.subjects.isNotEmpty()) {
        ExportTimetableSheet(
            subjects = uiState.subjects,
            semesterName = uiState.settings.semesterName,
            onSavedToGallery = {
                viewModel.showToast("Saved to Gallery", "Timetable PNG saved to Pictures/SlotOne.", ToastTone.SUCCESS)
            },
            onError = { msg ->
                viewModel.showToast("Export Failed", msg, ToastTone.CANCEL)
            },
            onDismiss = { exportImageSheetOpen = false },
        )
    }

    if (profileOpen) {
        ProfileSheet(
            user = uiState.cloudUser,
            pending = uiState.authPending,
            syncStatus = uiState.syncStatus,
            error = uiState.cloudError,
            update = uiState.availableUpdate?.versionName,
            onSignIn = triggerGoogleSignIn,
            onSignOut = viewModel::signOut,
            onShare = { profileOpen = false; myQrSheetOpen = true },
            onScan = { profileOpen = false; qrScannerOpen = true },
            onSettings = { profileOpen = false; settingsSheetOpen = true },
            onUpdate = { profileOpen = false; updateSheetOpen = true },
            onDismiss = { profileOpen = false },
        )
    }

    if (settingsSheetOpen) {
        SettingsSheet(
            settings = uiState.settings,
            availableUpdate = uiState.availableUpdate,
            checkingUpdate = uiState.checkingUpdate,
            archivedSemesters = uiState.archivedSemesters,
            hasSubjects = uiState.subjects.isNotEmpty(),
            onCheckForUpdates = { viewModel.checkForUpdates(silent = false) },
            onOpenUpdateSheet = {
                settingsSheetOpen = false
                updateSheetOpen = true
            },
            onExportIcs = {
                appScope.launch {
                    TimetableExporter.writeSemesterIcsFile(
                        context = context,
                        subjects = uiState.subjects,
                        overrides = uiState.overrides,
                        calendarOverrides = uiState.calendarOverrides,
                        examSchedule = uiState.examSchedule,
                        respectAcademicCalendar = uiState.settings.respectAcademicCalendar,
                        semesterName = uiState.settings.semesterName,
                    ).fold(
                        onSuccess = { file ->
                            TimetableExporter.shareFile(context, file, "text/calendar", "Export NITC Timetable (.ics)")
                        },
                        onFailure = { err ->
                            viewModel.showToast("Export Failed", err.message ?: "Could not export .ics file.", ToastTone.CANCEL)
                        },
                    )
                }
            },
            onArchiveSemester = viewModel::archiveAndStartNewSemester,
            onDeleteArchive = viewModel::deleteSemesterArchive,
            onDismiss = { settingsSheetOpen = false },
            onUpdateSettings = viewModel::updateSettings,
            onClearAllData = viewModel::clearAllSubjectsAndData,
        )
    }

    if (messPickerOpen) {
        MessPickerSheet(
            dataset = toolsState.messDataset,
            selectedCode = toolsState.selectedMessCode,
            caterers = toolsState.messCaterers,
            onSelect = { code ->
                toolsViewModel.selectMessCode(code)
            },
            onDismiss = { messPickerOpen = false },
        )
    }
}
