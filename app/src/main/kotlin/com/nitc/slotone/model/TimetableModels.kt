package com.nitc.slotone.model

import kotlinx.serialization.Serializable

@Serializable
enum class WeekdayKey(val shortLabel: String, val fullLabel: String) {
    MON("Mon", "Monday"),
    TUE("Tue", "Tuesday"),
    WED("Wed", "Wednesday"),
    THU("Thu", "Thursday"),
    FRI("Fri", "Friday"),
}

@Serializable
enum class DayKey(val shortLabel: String, val fullLabel: String) {
    MON("Mon", "Monday"),
    TUE("Tue", "Tuesday"),
    WED("Wed", "Wednesday"),
    THU("Thu", "Thursday"),
    FRI("Fri", "Friday"),
    SAT("Sat", "Saturday"),
    SUN("Sun", "Sunday");

    fun toWeekdayOrNull(): WeekdayKey? = when (this) {
        MON -> WeekdayKey.MON
        TUE -> WeekdayKey.TUE
        WED -> WeekdayKey.WED
        THU -> WeekdayKey.THU
        FRI -> WeekdayKey.FRI
        SAT, SUN -> null
    }
}

@Serializable
enum class PeriodId(
    val index: Int,
    val label: String,
    val startTime: String,
    val endTime: String,
    val shortTime: String,
    val startMinutes: Int,
    val endMinutes: Int,
    val isAfternoon: Boolean,
) {
    P1(0, "08:00 – 08:50", "08:00", "08:50", "8:00-8:50", 8 * 60, 8 * 60 + 50, false),
    P2(1, "09:00 – 09:50", "09:00", "09:50", "9:00-9:50", 9 * 60, 9 * 60 + 50, false),
    P3(2, "10:00 – 10:50", "10:00", "10:50", "10:00-10:50", 10 * 60, 10 * 60 + 50, false),
    P4(3, "11:00 – 11:50", "11:00", "11:50", "11:00-11:50", 11 * 60, 11 * 60 + 50, false),
    P5(4, "12:00 – 12:50", "12:00", "12:50", "12:00-12:50", 12 * 60, 12 * 60 + 50, false),
    P7(5, "14:00 – 14:50", "14:00", "14:50", "2:00-2:50", 14 * 60, 14 * 60 + 50, true),
    P8(6, "15:00 – 15:50", "15:00", "15:50", "3:00-3:50", 15 * 60, 15 * 60 + 50, true),
    P9(7, "16:00 – 16:50", "16:00", "16:50", "4:00-4:50", 16 * 60, 16 * 60 + 50, true),
    P10(8, "17:00 – 17:50", "17:00", "17:50", "5:00-5:50", 17 * 60, 17 * 60 + 50, true);
}

@Serializable
enum class AttendanceStatus {
    PRESENT,
    ABSENT,
    NOT_TAKEN,
    CANCELED,
}

@Serializable
enum class OverrideType {
    CANCEL,
    EXTRA,
}

@Serializable
enum class SubjectColorId(val displayName: String) {
    INDIGO("Violet"),
    COBALT("Cyan"),
    ORANGE("Orange"),
    AMBER("Yellow"),
    ROSE("Magenta"),
    EMERALD("Green"),
    TEAL("Mint"),
    SLATE("Silver"),
}

@Serializable
enum class SlotCategory {
    CORE,
    PLUS,
    ELECTIVE,
    LAB,
    EVENING,
}

data class NitcSlotCell(
    val day: WeekdayKey,
    val periodId: PeriodId,
    val spanPeriods: Int = 1,
)

data class NitcSlotDefinition(
    val code: String,
    val category: SlotCategory,
    val description: String,
    val baseSlot: String? = null,
    val cells: List<NitcSlotCell>,
)

@Serializable
data class Subject(
    val id: String,
    val name: String,
    val instructor: String = "",
    val slots: List<String>,
    val slotEffectiveFrom: Map<String, String> = emptyMap(),
    val color: SubjectColorId = SubjectColorId.COBALT,
    val targetAttendance: Int = 80,
    val createdAt: String = "",
)

@Serializable
data class ScheduleOverride(
    val id: String,
    val type: OverrideType,
    val subjectId: String,
    val originalDate: String = "",
    val originalPeriodId: PeriodId? = null,
    val originalSlotCode: String = "",
    val newDate: String = "",
    val newPeriodId: PeriodId? = null,
    val reason: String = "",
    val createdAt: String = "",
)

@Serializable
data class AttendanceRecord(
    val id: String,
    val subjectId: String,
    val date: String,
    val periodId: PeriodId,
    val slotCode: String,
    val status: AttendanceStatus,
    val note: String = "",
    val updatedAt: String = "",
)

@Serializable
enum class NotificationChangeType {
    CANCEL,
    RESTORE,
    EXTRA,
    CALENDAR,
    INFO,
}

@Serializable
data class ScheduleNotification(
    val id: String,
    val title: String,
    val body: String,
    val changeType: NotificationChangeType,
    val read: Boolean = false,
    val createdAt: String = "",
)

@Serializable
enum class AcademicDayKind(val label: String) {
    INSTRUCTIONAL("Instructional Day"),
    HOLIDAY("Holiday"),
    MID_SEM("Mid Sem Exam"),
    END_SEM("End Sem Exam"),
    FEST("Ragam '27"),
    BUFFER("Buffer Day"),
    ENROLLMENT("Enrollment Day"),
    RESULTS("Results"),
    MILESTONE("Academic Event"),
    BREAK("Semester Break"),
    WEEKEND("Weekend"),
}

@Serializable
data class AcademicCalendarOverride(
    val date: String, // YYYY-MM-DD
    val kind: AcademicDayKind,
    val title: String,
    val followsWeekday: WeekdayKey? = null,
    val note: String = "",
)

data class AcademicDayInfo(
    val date: String,
    val dayKey: DayKey,
    val kind: AcademicDayKind,
    val title: String,
    val subtitle: String = "",
    val instructionalDayNumber: Int? = null,
    val followsWeekday: WeekdayKey? = null,
    val isMoonDependent: Boolean = false,
    val isOptionalExam: Boolean = false,
    val hasRegularClasses: Boolean = false,
    val isCustomOverride: Boolean = false,
    val milestoneNote: String? = null,
) {
    val isTimetableSwap: Boolean
        get() = hasRegularClasses && followsWeekday != null && followsWeekday != dayKey.toWeekdayOrNull()
}

data class AcademicMilestone(
    val number: Int,
    val title: String,
    val startDate: String,
    val endDate: String? = null,
    val category: AcademicDayKind,
    val detail: String = "",
)

@Serializable
enum class ThemeMode(val label: String) { SYSTEM("System"), LIGHT("Light"), DARK("Dark") }

@Serializable
data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val targetAttendance: Int = 80,
    val notificationsEnabled: Boolean = false,
    val respectAcademicCalendar: Boolean = true,
    val semesterName: String = "Winter Semester 2026–27 · NITC",
    val campusApiBaseUrl: String = "",
    val preferredBusStop: String = "Mega Boys Hostel",
    val preferredMessCode: String = "MBH2-1",
    val preferredCraveboxId: String = "mbh2",
    val preferredLaundryLocation: String = "all",
)

@Serializable
data class FriendCourse(
    val name: String,
    val slots: List<String>,
    val color: SubjectColorId = SubjectColorId.COBALT,
)

@Serializable
data class FriendProfile(
    val id: String,
    val name: String,
    val note: String = "",
    val courses: List<FriendCourse> = emptyList(),
    val shareKey: String? = null,
    val schedule: SharedSchedule? = null,
    val addedAt: String = "",
    val updatedAt: String = "",
)

@Serializable
enum class TaskCategory(val label: String) {
    GENERAL("General"),
    ASSIGNMENT("Assignment"),
    LAB("Lab"),
    EXAM("Exam"),
    PROJECT("Project"),
}

@Serializable
enum class TaskPriority {
    NORMAL,
    HIGH,
}

@Serializable
data class StudentTask(
    val id: String,
    val title: String,
    val notes: String = "",
    val dueDate: String? = null,
    val dueTime: String? = null,
    val reminderMinutesBefore: Int? = null,
    val subjectId: String? = null,
    val category: TaskCategory = TaskCategory.GENERAL,
    val priority: TaskPriority = TaskPriority.NORMAL,
    val completed: Boolean = false,
    val completedAt: String? = null,
    val createdAt: String = "",
)

@Serializable
enum class ExamKind(val label: String) {
    MID_SEM("Mid Sem"),
    END_SEM("End Sem"),
}

@Serializable
enum class ExamSessionSlot(val label: String, val timeRange: String) {
    FN("FN", "09:30 – 11:30"),
    AN("AN", "14:00 – 16:00"),
}

@Serializable
data class ExamScheduleEntry(
    val id: String,
    val slotCode: String,
    val kind: ExamKind = ExamKind.END_SEM,
    val date: String,
    val session: ExamSessionSlot = ExamSessionSlot.FN,
    val venue: String = "",
)

@Serializable
data class ArchivedSubjectStat(
    val name: String,
    val slots: List<String>,
    val present: Int,
    val conducted: Int,
    val percentage: Double?,
    val target: Int,
)

@Serializable
data class SemesterArchive(
    val id: String,
    val semesterName: String,
    val archivedAt: String,
    val overallPercentage: Double?,
    val totalPresent: Int,
    val totalConducted: Int,
    val subjects: List<ArchivedSubjectStat> = emptyList(),
)

@Serializable
data class WorkspaceSnapshot(
    val version: Int = 3,
    val settings: UserSettings = UserSettings(),
    val subjects: List<Subject> = emptyList(),
    val overrides: List<ScheduleOverride> = emptyList(),
    val attendance: List<AttendanceRecord> = emptyList(),
    val notifications: List<ScheduleNotification> = emptyList(),
    val calendarOverrides: List<AcademicCalendarOverride> = emptyList(),
    val friends: List<FriendProfile> = emptyList(),
    val tasks: List<StudentTask> = emptyList(),
    val examSchedule: List<ExamScheduleEntry> = emptyList(),
    val archivedSemesters: List<SemesterArchive> = emptyList(),
)

enum class SessionState {
    SCHEDULED,
    CANCELED,
    EXTRA,
}

data class ResolvedClassSession(
    val instanceId: String,
    val subject: Subject,
    val date: String,
    val day: DayKey,
    val periodId: PeriodId,
    val spanPeriods: Int,
    val slotCode: String,
    val state: SessionState,
    val override: ScheduleOverride? = null,
    val attendance: AttendanceRecord? = null,
    val swappedFromDay: WeekdayKey? = null,
)

enum class AttendanceHealth {
    SAFE,
    BORDERLINE,
    SHORTAGE,
    NO_DATA,
}

data class SubjectAttendanceStats(
    val subjectId: String,
    val present: Int,
    val absent: Int,
    val notTaken: Int,
    val canceled: Int,
    val conducted: Int,
    val percentage: Double?,
    val target: Int,
    val health: AttendanceHealth,
    val canMiss: Int,
    val mustAttend: Int,
)

data class OverallAttendanceStats(
    val present: Int,
    val absent: Int,
    val notTaken: Int,
    val canceled: Int,
    val conducted: Int,
    val percentage: Double?,
    val shortageCount: Int,
    val perSubject: List<SubjectAttendanceStats>,
)

data class SlotConflict(
    val slotCode: String,
    val day: WeekdayKey,
    val periodId: PeriodId,
    val conflictingSubject: Subject,
    val conflictingSlotCode: String,
    val isSelfConflict: Boolean = false,
)

data class MatchingExtraTransition(
    val slotCode: String,
    val extraOverride: ScheduleOverride,
    val recommendedEffectiveFrom: String,
)

data class ExtraClassOverlapCheck(
    val isDuplicateSameSubject: Boolean,
    val duplicateReason: String? = null,
    val conflictingSessions: List<ResolvedClassSession> = emptyList(),
    val canonicalSlotLabel: String = "",
)

data class StandardTimetableCell(
    val day: WeekdayKey,
    val periodId: PeriodId,
    val spanPeriods: Int,
    val slotCode: String,
    val subject: Subject,
    val effectiveFrom: String? = null,
)

data class DayScheduleBundle(
    val day: DayKey,
    val date: String,
    val academicDay: AcademicDayInfo,
    val sessions: List<ResolvedClassSession>,
)

data class WeekScheduleBundle(
    val mondayIso: String,
    val includeSaturday: Boolean,
    val includeSunday: Boolean,
    val days: List<DayScheduleBundle>,
)

data class TaskBuckets(
    val overdue: List<StudentTask>,
    val today: List<StudentTask>,
    val upcoming: List<StudentTask>,
    val anytime: List<StudentTask>,
    val completed: List<StudentTask>,
)

data class CalendarGridCell(
    val dateIso: String,
    val dayOfMonth: Int,
    val inCurrentMonth: Boolean,
    val academicDay: AcademicDayInfo,
    val openTaskCount: Int,
    val hasHighPriorityTask: Boolean,
    val hasOverdueTask: Boolean,
    val classCount: Int,
)

data class AttendanceWhatIfResult(
    val simulatedPresent: Int,
    val simulatedAbsent: Int,
    val simulatedConducted: Int,
    val simulatedPercentage: Double?,
    val health: AttendanceHealth,
    val canMiss: Int,
    val mustAttend: Int,
    val deltaPercentage: Double,
)

data class DaySummaryStats(
    val date: String,
    val totalClasses: Int,
    val activeClasses: Int,
    val canceledClasses: Int,
    val extraClasses: Int,
    val markedCount: Int,
    val openTasksDue: Int,
    val highPriorityTasksDue: Int,
    val totalClassMinutes: Int,
)

data class WeeklyLoadInsights(
    val mondayIso: String,
    val totalActiveSessions: Int,
    val totalClassMinutes: Int,
    val labSessionCount: Int,
    val busiestDayLabel: String?,
    val busiestDayCount: Int,
    val tasksDueThisWeek: Int,
    val canceledCount: Int,
    val extraCount: Int,
)

data class SemesterAttendanceProjection(
    val subjectId: String,
    val remainingClasses: Int,
    val maxPossiblePercentage: Double?,
    val totalSafeBunksRemaining: Int,
    val isRecoverable: Boolean,
)

data class TripBunkSubjectImpact(
    val subject: Subject,
    val current: SubjectAttendanceStats,
    val missedInRange: Int,
    val projectedPercentage: Double?,
    val projectedHealth: AttendanceHealth,
    val deltaPercentage: Double,
    val canMissAfterTrip: Int,
    val mustAttendAfterTrip: Int,
    val isRecoverableAfterTrip: Boolean,
)

data class TripBunkPlanResult(
    val startDate: String,
    val endDate: String,
    val instructionalDaysInRange: Int,
    val totalClassesMissed: Int,
    val impactedSubjects: List<TripBunkSubjectImpact>,
    val newlyInShortageCount: Int,
)

data class ResolvedExamItem(
    val entry: ExamScheduleEntry,
    val subject: Subject?,
)

data class GroupFreeDayResult(
    val date: String,
    val day: DayKey,
    val academicDay: AcademicDayInfo,
    val freePeriods: List<PeriodId>,
    val hasCommonLunch: Boolean,
)
