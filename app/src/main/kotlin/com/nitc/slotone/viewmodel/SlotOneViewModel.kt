package com.nitc.slotone.viewmodel

import com.nitc.slotone.data.LiveTimetables
import com.nitc.slotone.data.LinkStatus
import com.nitc.slotone.data.SharingState
import com.nitc.slotone.model.FriendCourse
import kotlinx.coroutines.channels.Channel
import android.app.Activity
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.nitc.slotone.BuildConfig
import com.nitc.slotone.data.AppReleaseInfo
import com.nitc.slotone.data.AppUpdater
import com.nitc.slotone.data.FirebaseCloudSync
import com.nitc.slotone.data.FriendQrCodec
import com.nitc.slotone.data.SignInCancelledException
import com.nitc.slotone.data.WorkspaceRepository
import com.nitc.slotone.engine.TimetableEngine
import com.nitc.slotone.model.AcademicCalendarOverride
import com.nitc.slotone.model.AcademicDayKind
import com.nitc.slotone.model.AttendanceRecord
import com.nitc.slotone.model.AttendanceStatus
import com.nitc.slotone.model.FriendProfile
import com.nitc.slotone.model.OverrideType
import com.nitc.slotone.model.PeriodId
import com.nitc.slotone.model.ResolvedClassSession
import com.nitc.slotone.model.ScheduleOverride
import com.nitc.slotone.model.SessionState
import com.nitc.slotone.model.StudentTask
import com.nitc.slotone.model.Subject
import com.nitc.slotone.model.SubjectColorId
import com.nitc.slotone.model.TaskCategory
import com.nitc.slotone.model.TaskPriority
import com.nitc.slotone.model.UserSettings
import com.nitc.slotone.model.WeekdayKey
import com.nitc.slotone.model.WorkspaceSnapshot
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.time.Instant
import java.util.UUID

enum class NavTab(val label: String) {
    TODAY("Today"),
    CALENDAR("Calendar"),
    TIMETABLE("Week"),
    ATTENDANCE("Stats"),
    TOOLS("Tools"),
}

enum class ToastTone {
    NEUTRAL,
    SUCCESS,
    CANCEL,
    EXTRA,
}

enum class CloudSyncStatus {
    LOCAL,
    SYNCING,
    SAVED,
    ERROR,
}

data class CloudUserProfile(
    val uid: String,
    val displayName: String,
    val email: String,
)

data class ToastMessage(
    val id: String,
    val title: String,
    val body: String,
    val tone: ToastTone = ToastTone.NEUTRAL,
    val undo: (() -> Unit)? = null,
)

data class SlotOneUiState(
    val loaded: Boolean = false,
    val sharing: SharingState = SharingState(),
    val linkStatuses: Map<String, LinkStatus> = emptyMap(),
    val scheduleReady: Boolean = false,
    val activeTab: NavTab = NavTab.TODAY,
    val selectedDate: String = TimetableEngine.todayIso(),
    val mondayIso: String = TimetableEngine.getMondayOfWeek(TimetableEngine.todayIso()),
    val settings: UserSettings = UserSettings(),
    val subjects: List<Subject> = emptyList(),
    val overrides: List<ScheduleOverride> = emptyList(),
    val attendance: List<AttendanceRecord> = emptyList(),
    val calendarOverrides: List<AcademicCalendarOverride> = emptyList(),
    val friends: List<FriendProfile> = emptyList(),
    val tasks: List<StudentTask> = emptyList(),
    val cloudUser: CloudUserProfile? = null,
    val authPending: Boolean = false,
    val syncStatus: CloudSyncStatus = CloudSyncStatus.LOCAL,
    val cloudError: String? = null,
    val availableUpdate: AppReleaseInfo? = null,
    val checkingUpdate: Boolean = false,
    val updateDownloadProgress: Float? = null,
    val downloadedApk: File? = null,
    val updateError: String? = null,
    val updateBannerDismissed: Boolean = false,
    val toast: ToastMessage? = null,
)

class SlotOneViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val repository = WorkspaceRepository(appContext)

    private val _uiState = MutableStateFlow(SlotOneUiState())
    val uiState: StateFlow<SlotOneUiState> = _uiState.asStateFlow()

    private var toastDismissJob: Job? = null
    private var cloudUnsubscribe: (() -> Unit)? = null
    private var authListener: FirebaseAuth.AuthStateListener? = null

    private val saves = Channel<WorkspaceSnapshot>(Channel.CONFLATED)
    private var subjectsReady = false
    private var overridesReady = false
    private val live by lazy {
        LiveTimetables(appContext, { sharing -> _uiState.update { it.copy(sharing = sharing) } }) { key, status, schedule, updated ->
            _uiState.update { state ->
                state.copy(
                    linkStatuses = state.linkStatuses + (key to status),
                    friends = if (schedule == null) state.friends else state.friends.map { friend ->
                        if (friend.shareKey != key) friend else friend.copy(
                            schedule = schedule,
                            courses = schedule.courses.map { FriendCourse(it.name, it.slots, it.color) },
                            updatedAt = updated ?: friend.updatedAt,
                        )
                    },
                )
            }
            if (schedule != null) persistCurrent()
        }
    }

    fun toggleSharing() {
        if (!_uiState.value.scheduleReady && _uiState.value.sharing.key == null) return
        live.toggle(currentSnapshot()) { persistCurrent() }
    }

    init {
        FirebaseCloudSync.ensureInitialized(appContext)

        viewModelScope.launch {
            val loaded = runCatching { repository.load() }.getOrElse {
                _uiState.update { state -> state.copy(loaded = true) }
                showToast("Unable to read your workspace", "Your file is preserved. Restart before making changes.", ToastTone.CANCEL)
                return@launch
            }
            _uiState.update { state ->
                state.copy(
                    loaded = true,
                    settings = loaded.settings,
                    subjects = loaded.subjects,
                    overrides = loaded.overrides,
                    attendance = loaded.attendance,
                    calendarOverrides = loaded.calendarOverrides,
                    friends = loaded.friends,
                    tasks = loaded.tasks,
                )
            }
            launch {
                var previous = loaded
                for (snapshot in saves) {
                    runCatching { repository.save(snapshot) }
                        .onFailure { showToast("Changes not saved", "Check your device storage.", ToastTone.CANCEL) }
                        .onSuccess {
                            if (snapshot.tasks != previous.tasks || snapshot.settings != previous.settings ||
                                snapshot.attendance != previous.attendance || snapshot.subjects != previous.subjects || snapshot.overrides != previous.overrides ||
                                snapshot.calendarOverrides != previous.calendarOverrides
                            ) refreshDevice()
                            previous = snapshot
                        }
                }
            }
            // A launcher check-off can arrive while this activity is in the background.
            launch {
                com.nitc.slotone.background.TasksWidget.completions.collect { (id, completedAt) ->
                    _uiState.update { state ->
                        state.copy(tasks = state.tasks.map { task ->
                            if (task.id == id) task.copy(completed = true, completedAt = completedAt) else task
                        })
                    }
                }
            }
            attachFirebaseAuthListener()
            checkForUpdates(silent = true)
        }
    }

    private suspend fun refreshDevice() = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        com.nitc.slotone.background.DeviceUpdates.refresh(appContext)
    }

    fun refreshReminders() {
        viewModelScope.launch { refreshDevice() }
    }

    private fun attachFirebaseAuthListener() {
        val auth = FirebaseCloudSync.auth(appContext)
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            val user = firebaseAuth.currentUser
            cloudUnsubscribe?.invoke()
            cloudUnsubscribe = null
            subjectsReady = false
            overridesReady = false
            _uiState.update { it.copy(scheduleReady = false, linkStatuses = emptyMap()) }
            live.connect(user?.uid)

            if (user == null) {
                _uiState.update {
                    it.copy(
                        cloudUser = null,
                        syncStatus = CloudSyncStatus.LOCAL,
                        cloudError = null,
                    )
                }
            } else {
                val profile = CloudUserProfile(
                    uid = user.uid,
                    displayName = user.displayName ?: "NITC Student",
                    email = user.email.orEmpty(),
                )
                _uiState.update {
                    it.copy(
                        cloudUser = profile,
                        syncStatus = CloudSyncStatus.SYNCING,
                        cloudError = null,
                    )
                }
                subscribeCloud(user.uid)
                live.follow(_uiState.value.friends)
            }
        }
        authListener = listener
        auth.addAuthStateListener(listener)
    }

    private fun subscribeCloud(uid: String) {
        cloudUnsubscribe?.invoke()
        cloudUnsubscribe = FirebaseCloudSync.subscribeWorkspace(
            context = appContext,
            uid = uid,
            callbacks = FirebaseCloudSync.WorkspaceCallbacks(
                onSettings = { target, semName ->
                    _uiState.update { state ->
                        state.copy(
                            settings = state.settings.copy(
                                targetAttendance = target,
                                notificationsEnabled = false,
                                semesterName = semName,
                            ),
                            syncStatus = CloudSyncStatus.SAVED,
                            cloudError = null,
                        )
                    }
                    persistCurrent()
                },
                onSubjects = { list, fromServer ->
                    subjectsReady = subjectsReady || fromServer
                    _uiState.update { it.copy(subjects = list, scheduleReady = subjectsReady && overridesReady, syncStatus = CloudSyncStatus.SAVED, cloudError = null) }
                    persistCurrent()
                },
                onOverrides = { list, fromServer ->
                    overridesReady = overridesReady || fromServer
                    _uiState.update { it.copy(overrides = list, scheduleReady = subjectsReady && overridesReady, syncStatus = CloudSyncStatus.SAVED, cloudError = null) }
                    persistCurrent()
                },
                onAttendance = { list ->
                    _uiState.update { it.copy(attendance = list, syncStatus = CloudSyncStatus.SAVED, cloudError = null) }
                    persistCurrent()
                },
                onError = { err ->
                    _uiState.update { it.copy(syncStatus = CloudSyncStatus.ERROR, cloudError = err) }
                },
            ),
        )
    }

    override fun onCleared() {
        cloudUnsubscribe?.invoke()
        live.connect(null)
        authListener?.let { FirebaseCloudSync.auth(appContext).removeAuthStateListener(it) }
        super.onCleared()
    }

    fun signInWithGoogle(activity: Activity) {
        viewModelScope.launch {
            _uiState.update { it.copy(authPending = true, cloudError = null) }
            val result = FirebaseCloudSync.signInWithGoogle(activity)
            result.fold(
                onSuccess = { user ->
                    _uiState.update { it.copy(authPending = false, cloudError = null) }
                    showToast(
                        title = "Signed In · ${user.displayName?.substringBefore(" ") ?: "Google"}",
                        body = "Syncing your SlotOne timetable & attendance from Firebase.",
                        tone = ToastTone.SUCCESS,
                    )
                },
                onFailure = { err ->
                    _uiState.update { it.copy(authPending = false) }
                    if (err !is SignInCancelledException) {
                        val msg = err.message ?: "Google Sign-In failed."
                        _uiState.update { it.copy(cloudError = msg) }
                        showToast("Google Sign-In Issue", msg, ToastTone.CANCEL)
                    }
                },
            )
        }
    }

    fun signOut() {
        FirebaseCloudSync.signOut(appContext)
        showToast("Signed Out", "Switched to local on-device storage.", ToastTone.NEUTRAL)
    }

    private fun runCloudWrite(block: suspend (uid: String) -> Unit) {
        val uid = _uiState.value.cloudUser?.uid ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(syncStatus = CloudSyncStatus.SYNCING, cloudError = null) }
            runCatching { block(uid) }
                .onSuccess {
                    _uiState.update { it.copy(syncStatus = CloudSyncStatus.SAVED) }
                }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(
                            syncStatus = CloudSyncStatus.ERROR,
                            cloudError = e.message ?: "Cloud save failed",
                        )
                    }
                }
        }
    }

    private fun currentSnapshot(): WorkspaceSnapshot {
        val current = _uiState.value
        return WorkspaceSnapshot(
            version = 3,
            settings = current.settings,
            subjects = current.subjects,
            overrides = current.overrides,
            attendance = current.attendance,
            calendarOverrides = current.calendarOverrides,
            friends = current.friends,
            tasks = current.tasks,
        )
    }

    private fun persistCurrent() {
        val snapshot = currentSnapshot()
        saves.trySend(snapshot)
        if (_uiState.value.scheduleReady) live.publish(snapshot)
    }

    fun selectTab(tab: NavTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun jumpToDate(dateIso: String, switchToToday: Boolean = false) {
        _uiState.update {
            it.copy(
                selectedDate = dateIso,
                mondayIso = TimetableEngine.getMondayOfWeek(dateIso),
                activeTab = if (switchToToday) NavTab.TODAY else it.activeTab,
            )
        }
    }

    fun shiftWeek(deltaWeeks: Long) {
        val nextMon = TimetableEngine.addDaysIso(_uiState.value.mondayIso, deltaWeeks * 7L)
        _uiState.update {
            it.copy(
                mondayIso = nextMon,
                selectedDate = nextMon,
            )
        }
    }

    fun selectDateInCurrentWeek(dateIso: String) {
        _uiState.update { it.copy(selectedDate = dateIso) }
    }

    fun showToast(title: String, body: String, tone: ToastTone = ToastTone.NEUTRAL, undo: (() -> Unit)? = null) {
        toastDismissJob?.cancel()
        val msg = ToastMessage(
            id = "toast_${System.currentTimeMillis()}",
            title = title,
            body = body,
            tone = tone,
            undo = undo,
        )
        _uiState.update { it.copy(toast = msg) }
        toastDismissJob = viewModelScope.launch {
            delay(if (undo != null) 5000 else if (body.length > 65) 4500 else 2600)
            _uiState.update { if (it.toast?.id == msg.id) it.copy(toast = null) else it }
        }
    }

    fun dismissToast() {
        toastDismissJob?.cancel()
        _uiState.update { it.copy(toast = null) }
    }

    fun updateSettings(transform: (UserSettings) -> UserSettings) {
        val previous = _uiState.value.settings
        val next = transform(previous)
        _uiState.update { it.copy(settings = next) }
        persistCurrent()
        if (next.targetAttendance != previous.targetAttendance || next.semesterName != previous.semesterName) {
            runCloudWrite { uid -> FirebaseCloudSync.saveSettings(appContext, uid, next) }
        }
    }

    fun saveSubject(
        id: String?,
        name: String,
        instructor: String,
        slots: List<String>,
        slotEffectiveFrom: Map<String, String>,
        color: SubjectColorId,
        targetAttendance: Int,
    ) {
        val isNew = id.isNullOrBlank()
        val resolvedId = id?.takeIf { it.isNotBlank() }
            ?: "sub_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}"

        val cleanedEff = slotEffectiveFrom.filter { (slot, date) ->
            slots.contains(slot) && date.isNotBlank()
        }

        val fullSubject = Subject(
            id = resolvedId,
            name = name.trim().take(80),
            instructor = instructor.trim().take(80),
            slots = slots,
            slotEffectiveFrom = cleanedEff,
            color = color,
            targetAttendance = targetAttendance.coerceIn(1, 100),
            createdAt = Instant.now().toString(),
        )

        val todayIso = TimetableEngine.todayIso()
        var orphanedIds: List<String> = emptyList()

        _uiState.update { state ->
            val nextSubjects = if (isNew) {
                state.subjects + fullSubject
            } else {
                state.subjects.map { if (it.id == resolvedId) fullSubject else it }
            }

            val orphans = if (isNew) {
                emptyList()
            } else {
                state.overrides.filter { ov ->
                    ov.type == OverrideType.CANCEL &&
                        ov.subjectId == resolvedId &&
                        ov.originalDate >= todayIso &&
                        !TimetableEngine.isCancelOverrideApplicable(
                            ov = ov,
                            subjects = listOf(fullSubject),
                            calendarOverrides = state.calendarOverrides,
                            respectAcademicCalendar = state.settings.respectAcademicCalendar,
                        )
                }
            }
            orphanedIds = orphans.map { it.id }
            val orphanSet = orphanedIds.toSet()

            state.copy(
                subjects = nextSubjects,
                overrides = state.overrides.filterNot { it.id in orphanSet },
            )
        }
        persistCurrent()
        runCloudWrite { uid ->
            FirebaseCloudSync.upsertSubject(appContext, uid, fullSubject, isNew = isNew)
            orphanedIds.forEach { ovId ->
                runCatching { FirebaseCloudSync.deleteOverride(appContext, uid, ovId) }
            }
        }

        showToast(
            title = if (isNew) "Added ${fullSubject.name}" else "Updated ${fullSubject.name}",
            body = if (cleanedEff.isNotEmpty()) {
                "Slots ${fullSubject.slots.joinToString(", ")} saved with custom start dates."
            } else {
                "Mapped to NITC Slot ${fullSubject.slots.joinToString(", ")}."
            },
            tone = ToastTone.SUCCESS,
        )
    }

    fun deleteSubject(subjectId: String) {
        val current = _uiState.value
        val target = current.subjects.find { it.id == subjectId }
        val relatedOverrides = current.overrides.filter { it.subjectId == subjectId }
        val relatedAttendance = current.attendance.filter { it.subjectId == subjectId }

        _uiState.update { state ->
            state.copy(
                subjects = state.subjects.filterNot { it.id == subjectId },
                overrides = state.overrides.filterNot { it.subjectId == subjectId },
                attendance = state.attendance.filterNot { it.subjectId == subjectId },
            )
        }
        persistCurrent()
        runCloudWrite { uid ->
            FirebaseCloudSync.deleteSubject(appContext, uid, subjectId)
            relatedOverrides.forEach { runCatching { FirebaseCloudSync.deleteOverride(appContext, uid, it.id) } }
            relatedAttendance.forEach { runCatching { FirebaseCloudSync.deleteAttendance(appContext, uid, it.id) } }
        }
        if (target != null) {
            showToast(
                title = "Subject Removed",
                body = "${target.name} removed from your Standard Timetable.",
                tone = ToastTone.NEUTRAL,
            )
        }
    }

    fun cancelSession(session: ResolvedClassSession, reason: String = "") {
        val cleanReason = reason.trim()
        val override = ScheduleOverride(
            id = "ov_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}",
            type = OverrideType.CANCEL,
            subjectId = session.subject.id,
            originalDate = session.date,
            originalPeriodId = session.periodId,
            originalSlotCode = session.slotCode,
            reason = cleanReason,
            createdAt = Instant.now().toString(),
        )

        var removedOverrideIds: List<String> = emptyList()
        var removedAttendanceId: String? = null

        _uiState.update { state ->
            val existingCancels = state.overrides.filter { ov ->
                ov.type == OverrideType.CANCEL &&
                    ov.subjectId == session.subject.id &&
                    ov.originalDate == session.date &&
                    ov.originalPeriodId == session.periodId
            }
            removedOverrideIds = existingCancels.map { it.id }
            val existingAtt = state.attendance.find { it.id == session.instanceId && it.status != AttendanceStatus.CANCELED }
            removedAttendanceId = existingAtt?.id

            state.copy(
                overrides = state.overrides.filterNot { it.id in removedOverrideIds } + override,
                attendance = state.attendance.filterNot { it.id == removedAttendanceId },
            )
        }

        runCloudWrite { uid ->
            removedOverrideIds.forEach { runCatching { FirebaseCloudSync.deleteOverride(appContext, uid, it) } }
            removedAttendanceId?.let { runCatching { FirebaseCloudSync.deleteAttendance(appContext, uid, it) } }
            FirebaseCloudSync.createOverride(appContext, uid, override)
        }

        persistCurrent()
        val whenLabel = TimetableEngine.formatDayAndTime(session.date, session.periodId)
        val suffix = if (cleanReason.isNotEmpty()) " — $cleanReason" else ""
        showToast(
            title = "Class Canceled · ${session.subject.name}",
            body = "Slot ${session.slotCode} on $whenLabel marked canceled$suffix.",
            tone = ToastTone.CANCEL,
        )
    }

    fun restoreSession(overrideId: String, subjectName: String, dateStr: String, periodId: PeriodId) {
        var clearedAttId: String? = null
        _uiState.update { state ->
            val targetOv = state.overrides.find { it.id == overrideId }
            val nextOverrides = state.overrides.filterNot { it.id == overrideId }
            val nextAttendance = if (targetOv != null) {
                val recId = TimetableEngine.buildAttendanceRecordId(dateStr, periodId, targetOv.subjectId)
                if (state.attendance.any { it.id == recId && it.status == AttendanceStatus.CANCELED }) {
                    clearedAttId = recId
                }
                state.attendance.filterNot { it.id == recId && it.status == AttendanceStatus.CANCELED }
            } else {
                state.attendance
            }
            state.copy(overrides = nextOverrides, attendance = nextAttendance)
        }

        runCloudWrite { uid ->
            FirebaseCloudSync.deleteOverride(appContext, uid, overrideId)
            clearedAttId?.let { runCatching { FirebaseCloudSync.deleteAttendance(appContext, uid, it) } }
        }

        persistCurrent()
        val whenLabel = TimetableEngine.formatDayAndTime(dateStr, periodId)
        showToast(
            title = "Class Restored · $subjectName",
            body = "$subjectName on $whenLabel is back on your timetable.",
            tone = ToastTone.SUCCESS,
        )
    }

    fun addExtraClass(
        subjectId: String,
        newDate: String,
        newPeriodId: PeriodId,
        reason: String,
    ): Boolean {
        val state = _uiState.value
        val subject = state.subjects.find { it.id == subjectId } ?: return false

        val overlap = TimetableEngine.checkExtraClassOverlap(
            subjectId = subjectId,
            dateStr = newDate,
            periodId = newPeriodId,
            subjects = state.subjects,
            overrides = state.overrides,
            calendarOverrides = state.calendarOverrides,
            respectAcademicCalendar = state.settings.respectAcademicCalendar,
        )
        if (overlap.isDuplicateSameSubject) {
            showToast(
                title = "Already Scheduled",
                body = overlap.duplicateReason ?: "${subject.name} is already scheduled in this slot.",
                tone = ToastTone.NEUTRAL,
            )
            return false
        }

        val cleanReason = reason.trim()
        val override = ScheduleOverride(
            id = "ov_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}",
            type = OverrideType.EXTRA,
            subjectId = subjectId,
            newDate = newDate,
            newPeriodId = newPeriodId,
            reason = cleanReason,
            createdAt = Instant.now().toString(),
        )

        _uiState.update { it.copy(overrides = it.overrides + override) }
        runCloudWrite { uid -> FirebaseCloudSync.createOverride(appContext, uid, override) }

        persistCurrent()
        val whenLabel = TimetableEngine.formatDayAndTime(newDate, newPeriodId)
        val suffix = if (cleanReason.isNotEmpty()) " — $cleanReason" else ""
        showToast(
            title = "Extra Class Added · ${subject.name}",
            body = "Scheduled on $whenLabel$suffix.",
            tone = ToastTone.EXTRA,
        )
        return true
    }

    fun removeOverrideById(overrideId: String, label: String? = null) {
        var orphanAttendanceId: String? = null
        _uiState.update { state ->
            val targetOv = state.overrides.find { it.id == overrideId }
            val nextOverrides = state.overrides.filterNot { it.id == overrideId }
            var nextAttendance = state.attendance

            if (targetOv != null && targetOv.type == OverrideType.EXTRA &&
                targetOv.newDate.isNotBlank() && targetOv.newPeriodId != null
            ) {
                val subject = state.subjects.find { it.id == targetOv.subjectId }
                val hasRegularSlotThere = subject != null && TimetableEngine.hasStandardSessionAt(
                    subject = subject,
                    dateStr = targetOv.newDate,
                    periodId = targetOv.newPeriodId,
                    calendarOverrides = state.calendarOverrides,
                    respectAcademicCalendar = state.settings.respectAcademicCalendar,
                )
                if (!hasRegularSlotThere) {
                    val recId = TimetableEngine.buildAttendanceRecordId(
                        targetOv.newDate,
                        targetOv.newPeriodId,
                        targetOv.subjectId,
                    )
                    if (nextAttendance.any { it.id == recId }) {
                        orphanAttendanceId = recId
                        nextAttendance = nextAttendance.filterNot { it.id == recId }
                    }
                }
            }

            state.copy(overrides = nextOverrides, attendance = nextAttendance)
        }
        persistCurrent()
        runCloudWrite { uid ->
            FirebaseCloudSync.deleteOverride(appContext, uid, overrideId)
            orphanAttendanceId?.let { runCatching { FirebaseCloudSync.deleteAttendance(appContext, uid, it) } }
        }
        showToast("Schedule Updated", label ?: "Removed extra class.", ToastTone.NEUTRAL)
    }

    fun markAttendance(session: ResolvedClassSession, status: AttendanceStatus, note: String = "") {
        if (status == AttendanceStatus.CANCELED) {
            if (session.state == SessionState.SCHEDULED) {
                cancelSession(session, note.ifBlank { "Marked canceled via attendance" })
                return
            }
            if (session.state == SessionState.EXTRA && session.override != null) {
                removeOverrideById(
                    session.override.id,
                    "${session.subject.name} extra class canceled and removed.",
                )
                return
            }
        }

        val previous = _uiState.value.attendance.find { it.id == session.instanceId }
        val record = AttendanceRecord(
            id = session.instanceId,
            subjectId = session.subject.id,
            date = session.date,
            periodId = session.periodId,
            slotCode = session.slotCode,
            status = status,
            note = note.trim(),
            updatedAt = Instant.now().toString(),
        )

        val liftedOverrideId = if (session.state == SessionState.CANCELED) session.override?.id else null

        _uiState.update { state ->
            val nextOverrides = if (liftedOverrideId != null) {
                state.overrides.filterNot { it.id == liftedOverrideId }
            } else {
                state.overrides
            }
            val exists = state.attendance.any { it.id == record.id }
            val nextAttendance = if (exists) {
                state.attendance.map { if (it.id == record.id) record else it }
            } else {
                state.attendance + record
            }
            state.copy(overrides = nextOverrides, attendance = nextAttendance)
        }
        persistCurrent()
        runCloudWrite { uid ->
            liftedOverrideId?.let { runCatching { FirebaseCloudSync.deleteOverride(appContext, uid, it) } }
            FirebaseCloudSync.upsertAttendance(appContext, uid, record)
        }

        val statusLabel = when (status) {
            AttendanceStatus.PRESENT -> "Present"
            AttendanceStatus.ABSENT -> "Absent"
            AttendanceStatus.NOT_TAKEN -> "Not Taken"
            AttendanceStatus.CANCELED -> "Canceled"
        }
        val tone = when (status) {
            AttendanceStatus.PRESENT -> ToastTone.SUCCESS
            AttendanceStatus.ABSENT -> ToastTone.CANCEL
            else -> ToastTone.NEUTRAL
        }
        showToast(
            title = "Marked ${statusLabel.lowercase()}",
            body = "${session.subject.name} · ${session.periodId.startTime}",
            tone = tone,
            undo = if (liftedOverrideId != null) null else ({
                if (previous == null) clearAttendance(record.id)
                else {
                    _uiState.update { state ->
                        state.copy(attendance = state.attendance.map { if (it.id == record.id) previous else it })
                    }
                    persistCurrent()
                    runCloudWrite { uid -> FirebaseCloudSync.upsertAttendance(appContext, uid, previous) }
                }
            }),
        )
    }

    fun clearAttendance(instanceId: String) {
        _uiState.update { state ->
            state.copy(attendance = state.attendance.filterNot { it.id == instanceId })
        }
        persistCurrent()
        runCloudWrite { uid -> FirebaseCloudSync.deleteAttendance(appContext, uid, instanceId) }
        showToast("Attendance Cleared", "Session reset to unmarked.", ToastTone.NEUTRAL)
    }

    fun saveCalendarOverride(
        date: String,
        kind: AcademicDayKind,
        title: String,
        followsWeekday: WeekdayKey? = null,
        note: String = "",
    ) {
        val override = AcademicCalendarOverride(
            date = date,
            kind = kind,
            title = title.trim().ifBlank { kind.label },
            followsWeekday = if (kind == AcademicDayKind.INSTRUCTIONAL) followsWeekday else null,
            note = note.trim(),
        )
        _uiState.update { state ->
            val filtered = state.calendarOverrides.filterNot { it.date == date }
            state.copy(calendarOverrides = filtered + override)
        }
        persistCurrent()
        showToast(
            title = "Calendar Updated · ${TimetableEngine.formatShortDate(date)}",
            body = if (followsWeekday != null && kind == AcademicDayKind.INSTRUCTIONAL) {
                "${override.title} — Follows ${followsWeekday.fullLabel}'s Timetable."
            } else {
                "${override.title} applied."
            },
            tone = ToastTone.EXTRA,
        )
    }

    fun removeCalendarOverride(date: String) {
        _uiState.update { state ->
            state.copy(calendarOverrides = state.calendarOverrides.filterNot { it.date == date })
        }
        persistCurrent()
        showToast(
            title = "Calendar Restored",
            body = "${TimetableEngine.formatShortDate(date)} reverted to official NITC calendar.",
            tone = ToastTone.NEUTRAL,
        )
    }

    // -----------------------------------------------------------------------
    // Tasks & Deadlines (Supports both Dated Deadlines and Undated Anytime Tasks)
    // -----------------------------------------------------------------------

    fun quickAddTask(
        title: String,
        dueDate: String? = null,
        subjectId: String? = null,
        category: TaskCategory = TaskCategory.GENERAL,
        priority: TaskPriority = TaskPriority.NORMAL,
    ) {
        val clean = title.trim().take(120)
        if (clean.isEmpty()) return
        val cleanedDate = dueDate?.takeIf { it.isNotBlank() }
        val task = StudentTask(
            id = "task_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}",
            title = clean,
            dueDate = cleanedDate,
            subjectId = subjectId?.takeIf { it.isNotBlank() },
            category = category,
            priority = priority,
            createdAt = Instant.now().toString(),
        )
        _uiState.update { state -> state.copy(tasks = listOf(task) + state.tasks) }
        persistCurrent()
        val body = if (cleanedDate != null) {
            "$clean · ${TimetableEngine.formatShortDate(cleanedDate)}"
        } else {
            clean
        }
        showToast("Task added", body, ToastTone.SUCCESS) { deleteTask(task.id) }
    }

    fun rescheduleTask(taskId: String, newDueDate: String?) {
        val existing = _uiState.value.tasks.find { it.id == taskId } ?: return
        val cleanedDate = newDueDate?.takeIf { it.isNotBlank() }
        if (existing.dueDate == cleanedDate) return
        val previousDate = existing.dueDate
        val previousTime = existing.dueTime
        val previousReminder = existing.reminderMinutesBefore
        _uiState.update { state ->
            state.copy(
                tasks = state.tasks.map { t ->
                    if (t.id == taskId) {
                        t.copy(
                            dueDate = cleanedDate,
                            dueTime = if (cleanedDate == null) null else t.dueTime,
                            reminderMinutesBefore = if (cleanedDate == null) null else t.reminderMinutesBefore,
                        )
                    } else {
                        t
                    }
                },
            )
        }
        persistCurrent()
        val destinationLabel = cleanedDate?.let { TimetableEngine.formatShortDate(it) } ?: "Anytime"
        showToast(
            title = "Moved to $destinationLabel",
            body = existing.title,
            tone = ToastTone.EXTRA,
        ) {
            _uiState.update { state ->
                state.copy(
                    tasks = state.tasks.map { t ->
                        if (t.id == taskId) {
                            t.copy(
                                dueDate = previousDate,
                                dueTime = previousTime,
                                reminderMinutesBefore = previousReminder,
                            )
                        } else {
                            t
                        }
                    },
                )
            }
            persistCurrent()
        }
    }

    fun saveTask(
        id: String?,
        title: String,
        notes: String,
        dueDate: String?,
        dueTime: String?,
        subjectId: String?,
        category: TaskCategory,
        priority: TaskPriority,
        reminderMinutesBefore: Int?,
    ) {
        val cleanTitle = title.trim().take(120)
        if (cleanTitle.isEmpty()) return
        val isNew = id.isNullOrBlank()
        val resolvedId = id?.takeIf { it.isNotBlank() }
            ?: "task_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}"
        val existing = _uiState.value.tasks.find { it.id == resolvedId }
        val updated = StudentTask(
            id = resolvedId,
            title = cleanTitle,
            notes = notes.trim().take(300),
            dueDate = dueDate?.takeIf { it.isNotBlank() },
            dueTime = dueTime?.takeIf { it.isNotBlank() },
            subjectId = subjectId?.takeIf { it.isNotBlank() },
            category = category,
            priority = priority,
            reminderMinutesBefore = reminderMinutesBefore,
            completed = existing?.completed ?: false,
            completedAt = existing?.completedAt,
            createdAt = existing?.createdAt?.ifBlank { null } ?: Instant.now().toString(),
        )
        _uiState.update { state ->
            val next = if (isNew) {
                listOf(updated) + state.tasks
            } else {
                state.tasks.map { if (it.id == resolvedId) updated else it }
            }
            state.copy(tasks = next)
        }
        persistCurrent()
        showToast(
            title = if (isNew) "Task added" else "Changes saved",
            body = updated.title,
            undo = if (isNew) ({ deleteTask(updated.id) }) else null,
            tone = ToastTone.SUCCESS,
        )
    }

    fun toggleTaskCompleted(taskId: String) {
        val nowIso = Instant.now().toString()
        _uiState.update { state ->
            state.copy(
                tasks = state.tasks.map { t ->
                    if (t.id == taskId) {
                        val nextDone = !t.completed
                        t.copy(completed = nextDone, completedAt = if (nextDone) nowIso else null)
                    } else {
                        t
                    }
                },
            )
        }
        persistCurrent()
        val updated = _uiState.value.tasks.find { it.id == taskId } ?: return
        if (updated.completed) showToast("Task completed", updated.title, ToastTone.SUCCESS) {
            if (_uiState.value.tasks.any { it.id == taskId && it.completed }) toggleTaskCompleted(taskId)
        }
    }

    fun deleteTask(taskId: String) {
        _uiState.update { state ->
            state.copy(tasks = state.tasks.filterNot { it.id == taskId })
        }
        persistCurrent()
    }

    fun clearCompletedTasks() {
        val count = _uiState.value.tasks.count { it.completed }
        if (count == 0) return
        _uiState.update { state ->
            state.copy(tasks = state.tasks.filterNot { it.completed })
        }
        persistCurrent()
        showToast("Cleared Completed", "Removed $count finished task${if (count == 1) "" else "s"}.", ToastTone.NEUTRAL)
    }

    fun clearAllSubjectsAndData() {
        val current = _uiState.value
        val subjectIds = current.subjects.map { it.id }
        val overrideIds = current.overrides.map { it.id }
        val attendanceIds = current.attendance.map { it.id }
        _uiState.update { state ->
            state.copy(
                subjects = emptyList(),
                overrides = emptyList(),
                attendance = emptyList(),
                calendarOverrides = emptyList(),
                tasks = emptyList(),
            )
        }
        persistCurrent()
        runCloudWrite { uid ->
            overrideIds.forEach { runCatching { FirebaseCloudSync.deleteOverride(appContext, uid, it) } }
            attendanceIds.forEach { runCatching { FirebaseCloudSync.deleteAttendance(appContext, uid, it) } }
            subjectIds.forEach { runCatching { FirebaseCloudSync.deleteSubject(appContext, uid, it) } }
        }
        showToast(
            title = "Workspace Cleared",
            body = "Ready to start fresh.",
            tone = ToastTone.NEUTRAL,
        )
    }

    // -----------------------------------------------------------------------
    // Friends & QR Code Sharing
    // -----------------------------------------------------------------------

    fun buildMyQrPayload(customName: String, note: String): String {
        val state = _uiState.value
        val fallbackName = state.cloudUser?.displayName?.ifBlank { null } ?: "NITC Student"
        val myId = state.cloudUser?.uid?.take(16)
            ?: "nitc_${(customName.ifBlank { fallbackName }).lowercase().filter(Char::isLetterOrDigit).take(10)}"
        return FriendQrCodec.encodeMySchedule(
            myId = myId,
            displayName = customName.ifBlank { fallbackName },
            note = note,
            subjects = state.subjects,
            shareKey = state.sharing.key,
        )
    }

    fun addOrUpdateFriendFromQr(rawQr: String): FriendProfile? {
        val decoded = FriendQrCodec.decodeFriendPayload(rawQr)
        return decoded.fold(
            onSuccess = { profile ->
                val isUpdate = _uiState.value.friends.any { it.id == profile.id }
                _uiState.update { state ->
                    val nextFriends = if (isUpdate) {
                        state.friends.map { old ->
                            when {
                                old.id != profile.id -> old
                                old.shareKey != null && old.shareKey == profile.shareKey && old.schedule != null ->
                                    old.copy(name = profile.name, note = profile.note)
                                else -> profile.copy(addedAt = old.addedAt)
                            }
                        }
                    } else {
                        listOf(profile) + state.friends
                    }
                    state.copy(friends = nextFriends)
                }
                live.follow(_uiState.value.friends, refreshKey = profile.shareKey)
                persistCurrent()
                showToast(
                    title = if (isUpdate) "Updated ${profile.name}" else "Added ${profile.name}",
                    body = "${profile.courses.size} courses saved to Friends.",
                    tone = ToastTone.SUCCESS,
                )
                profile
            },
            onFailure = { err ->
                showToast(
                    title = "Invalid QR Code",
                    body = err.message ?: "Scan a valid SlotOne timetable QR code.",
                    tone = ToastTone.CANCEL,
                )
                null
            },
        )
    }

    fun deleteFriend(friendId: String) {
        val target = _uiState.value.friends.find { it.id == friendId }
        _uiState.update { state ->
            state.copy(friends = state.friends.filterNot { it.id == friendId })
        }
        persistCurrent()
        live.follow(_uiState.value.friends)
        if (target != null) {
            showToast(
                title = "Removed ${target.name}",
                body = "Deleted from your Friends list.",
                tone = ToastTone.NEUTRAL,
            )
        }
    }

    // -----------------------------------------------------------------------
    // GitHub Releases In-App Auto-Updater
    // -----------------------------------------------------------------------

    fun checkForUpdates(silent: Boolean = false) {
        if (_uiState.value.checkingUpdate) return
        viewModelScope.launch {
            _uiState.update { it.copy(checkingUpdate = true, updateError = null) }
            val result = AppUpdater.checkForUpdate(BuildConfig.VERSION_NAME)
            result.fold(
                onSuccess = { release ->
                    _uiState.update {
                        it.copy(
                            checkingUpdate = false,
                            availableUpdate = release,
                            updateBannerDismissed = if (release != null && !silent) false else it.updateBannerDismissed,
                        )
                    }
                    if (!silent) {
                        if (release != null) {
                            showToast(
                                title = "Update Available · v${release.versionName}",
                                body = "Tap to download and install the latest SlotOne.",
                                tone = ToastTone.EXTRA,
                            )
                        } else {
                            showToast(
                                title = "You're up to date",
                                body = "SlotOne v${BuildConfig.VERSION_NAME} is the latest release.",
                                tone = ToastTone.SUCCESS,
                            )
                        }
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            checkingUpdate = false,
                            updateError = if (silent) null else (err.message ?: "Could not reach GitHub releases."),
                        )
                    }
                    if (!silent) {
                        showToast(
                            title = "Update Check Failed",
                            body = err.message ?: "Check your internet connection and try again.",
                            tone = ToastTone.CANCEL,
                        )
                    }
                },
            )
        }
    }

    fun downloadAndInstallUpdate(activity: Activity) {
        val release = _uiState.value.availableUpdate ?: return
        val existingApk = _uiState.value.downloadedApk
        if (existingApk != null && existingApk.exists()) {
            val launched = AppUpdater.launchApkInstaller(activity, existingApk)
            if (!launched) {
                showToast(
                    title = "Allow App Installs",
                    body = "Enable 'Allow from this source', then tap Install again.",
                    tone = ToastTone.EXTRA,
                )
            }
            return
        }

        if (_uiState.value.updateDownloadProgress != null) return
        viewModelScope.launch {
            _uiState.update { it.copy(updateDownloadProgress = 0.01f, updateError = null) }
            val result = AppUpdater.downloadApk(
                context = appContext,
                release = release,
                onProgress = { progress ->
                    _uiState.update { it.copy(updateDownloadProgress = progress) }
                },
            )
            result.fold(
                onSuccess = { apkFile ->
                    _uiState.update {
                        it.copy(
                            updateDownloadProgress = null,
                            downloadedApk = apkFile,
                            updateError = null,
                        )
                    }
                    val launched = AppUpdater.launchApkInstaller(activity, apkFile)
                    if (!launched) {
                        showToast(
                            title = "Allow App Installs",
                            body = "Enable 'Allow from this source', then tap Install.",
                            tone = ToastTone.EXTRA,
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            updateDownloadProgress = null,
                            updateError = err.message ?: "APK download failed.",
                        )
                    }
                    showToast(
                        title = "Download Failed",
                        body = err.message ?: "Could not download SlotOne update.",
                        tone = ToastTone.CANCEL,
                    )
                },
            )
        }
    }

    fun dismissUpdateBanner() {
        _uiState.update { it.copy(updateBannerDismissed = true) }
    }
}
