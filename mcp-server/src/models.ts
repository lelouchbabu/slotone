export type WeekdayKey = "MON" | "TUE" | "WED" | "THU" | "FRI";
export type DayKey = WeekdayKey | "SAT" | "SUN";

export const DAY_LABELS: Record<DayKey, { shortLabel: string; fullLabel: string }> = {
  MON: { shortLabel: "Mon", fullLabel: "Monday" },
  TUE: { shortLabel: "Tue", fullLabel: "Tuesday" },
  WED: { shortLabel: "Wed", fullLabel: "Wednesday" },
  THU: { shortLabel: "Thu", fullLabel: "Thursday" },
  FRI: { shortLabel: "Fri", fullLabel: "Friday" },
  SAT: { shortLabel: "Sat", fullLabel: "Saturday" },
  SUN: { shortLabel: "Sun", fullLabel: "Sunday" },
};

export function toWeekdayOrNull(day: DayKey): WeekdayKey | null {
  return day === "SAT" || day === "SUN" ? null : day;
}

export type PeriodId = "P1" | "P2" | "P3" | "P4" | "P5" | "P7" | "P8" | "P9" | "P10";

export interface PeriodMeta {
  id: PeriodId;
  index: number;
  label: string;
  startTime: string;
  endTime: string;
  shortTime: string;
  startMinutes: number;
  endMinutes: number;
  isAfternoon: boolean;
}

export const ALL_PERIODS: PeriodMeta[] = [
  { id: "P1", index: 0, label: "08:00 – 08:50", startTime: "08:00", endTime: "08:50", shortTime: "8:00-8:50", startMinutes: 8 * 60, endMinutes: 8 * 60 + 50, isAfternoon: false },
  { id: "P2", index: 1, label: "09:00 – 09:50", startTime: "09:00", endTime: "09:50", shortTime: "9:00-9:50", startMinutes: 9 * 60, endMinutes: 9 * 60 + 50, isAfternoon: false },
  { id: "P3", index: 2, label: "10:00 – 10:50", startTime: "10:00", endTime: "10:50", shortTime: "10:00-10:50", startMinutes: 10 * 60, endMinutes: 10 * 60 + 50, isAfternoon: false },
  { id: "P4", index: 3, label: "11:00 – 11:50", startTime: "11:00", endTime: "11:50", shortTime: "11:00-11:50", startMinutes: 11 * 60, endMinutes: 11 * 60 + 50, isAfternoon: false },
  { id: "P5", index: 4, label: "12:00 – 12:50", startTime: "12:00", endTime: "12:50", shortTime: "12:00-12:50", startMinutes: 12 * 60, endMinutes: 12 * 60 + 50, isAfternoon: false },
  { id: "P7", index: 5, label: "14:00 – 14:50", startTime: "14:00", endTime: "14:50", shortTime: "2:00-2:50", startMinutes: 14 * 60, endMinutes: 14 * 60 + 50, isAfternoon: true },
  { id: "P8", index: 6, label: "15:00 – 15:50", startTime: "15:00", endTime: "15:50", shortTime: "3:00-3:50", startMinutes: 15 * 60, endMinutes: 15 * 60 + 50, isAfternoon: true },
  { id: "P9", index: 7, label: "16:00 – 16:50", startTime: "16:00", endTime: "16:50", shortTime: "4:00-4:50", startMinutes: 16 * 60, endMinutes: 16 * 60 + 50, isAfternoon: true },
  { id: "P10", index: 8, label: "17:00 – 17:50", startTime: "17:00", endTime: "17:50", shortTime: "5:00-5:50", startMinutes: 17 * 60, endMinutes: 17 * 60 + 50, isAfternoon: true },
];

export const PERIOD_MAP: Record<PeriodId, PeriodMeta> = Object.fromEntries(
  ALL_PERIODS.map((p) => [p.id, p]),
) as Record<PeriodId, PeriodMeta>;

export type AttendanceStatus = "PRESENT" | "ABSENT" | "NOT_TAKEN" | "CANCELED";
export type OverrideType = "CANCEL" | "EXTRA";
export type SubjectColorId =
  | "INDIGO"
  | "COBALT"
  | "ORANGE"
  | "AMBER"
  | "ROSE"
  | "EMERALD"
  | "TEAL"
  | "SLATE";

export const SUBJECT_COLOR_VALUES: SubjectColorId[] = [
  "INDIGO",
  "COBALT",
  "ORANGE",
  "AMBER",
  "ROSE",
  "EMERALD",
  "TEAL",
  "SLATE",
];

export type SlotCategory = "CORE" | "PLUS" | "ELECTIVE" | "LAB" | "EVENING";

export interface NitcSlotCell {
  day: WeekdayKey;
  periodId: PeriodId;
  spanPeriods: number;
}

export interface NitcSlotDefinition {
  code: string;
  category: SlotCategory;
  description: string;
  baseSlot?: string;
  cells: NitcSlotCell[];
}

export interface Subject {
  id: string;
  name: string;
  instructor: string;
  slots: string[];
  slotEffectiveFrom: Record<string, string>;
  color: SubjectColorId;
  targetAttendance: number;
  createdAt: string;
}

export interface ScheduleOverride {
  id: string;
  type: OverrideType;
  subjectId: string;
  originalDate: string;
  originalPeriodId: PeriodId | null;
  originalSlotCode: string;
  newDate: string;
  newPeriodId: PeriodId | null;
  reason: string;
  createdAt: string;
}

export interface AttendanceRecord {
  id: string;
  subjectId: string;
  date: string;
  periodId: PeriodId;
  slotCode: string;
  status: AttendanceStatus;
  note: string;
  updatedAt: string;
}

export type AcademicDayKind =
  | "INSTRUCTIONAL"
  | "HOLIDAY"
  | "MID_SEM"
  | "END_SEM"
  | "FEST"
  | "BUFFER"
  | "ENROLLMENT"
  | "RESULTS"
  | "MILESTONE"
  | "BREAK"
  | "WEEKEND";

export const ACADEMIC_DAY_KIND_LABELS: Record<AcademicDayKind, string> = {
  INSTRUCTIONAL: "Instructional Day",
  HOLIDAY: "Holiday",
  MID_SEM: "Mid Sem Exam",
  END_SEM: "End Sem Exam",
  FEST: "Ragam '27",
  BUFFER: "Buffer Day",
  ENROLLMENT: "Enrollment Day",
  RESULTS: "Results",
  MILESTONE: "Academic Event",
  BREAK: "Semester Break",
  WEEKEND: "Weekend",
};

export interface AcademicCalendarOverride {
  date: string;
  kind: AcademicDayKind;
  title: string;
  followsWeekday: WeekdayKey | null;
  note: string;
}

export interface AcademicDayInfo {
  date: string;
  dayKey: DayKey;
  kind: AcademicDayKind;
  title: string;
  subtitle: string;
  instructionalDayNumber: number | null;
  followsWeekday: WeekdayKey | null;
  isMoonDependent: boolean;
  isOptionalExam: boolean;
  hasRegularClasses: boolean;
  isCustomOverride: boolean;
  milestoneNote: string | null;
  isTimetableSwap: boolean;
}

export interface AcademicMilestone {
  number: number;
  title: string;
  startDate: string;
  endDate: string | null;
  category: AcademicDayKind;
  detail: string;
}

export type ThemeMode = "SYSTEM" | "LIGHT" | "DARK";

export interface UserSettings {
  themeMode: ThemeMode;
  targetAttendance: number;
  notificationsEnabled: boolean;
  respectAcademicCalendar: boolean;
  semesterName: string;
  preferredBusStop: string;
  preferredMessCode: string;
  preferredCraveboxId: string;
  preferredLaundryLocation: string;
}

export interface SharedScheduleCourse {
  name: string;
  slots: string[];
  color: SubjectColorId;
  starts: Record<string, string>;
}

export interface SharedScheduleChange {
  course: number;
  type: OverrideType;
  date: string;
  period: PeriodId;
  slot: string;
}

export interface SharedScheduleDay {
  date: string;
  kind: AcademicDayKind;
  follows: WeekdayKey | null;
}

export interface SharedSchedule {
  courses: SharedScheduleCourse[];
  changes: SharedScheduleChange[];
  days: SharedScheduleDay[];
  respectCalendar: boolean;
}

export interface FriendCourse {
  name: string;
  slots: string[];
  color: SubjectColorId;
}

export interface FriendProfile {
  id: string;
  name: string;
  note: string;
  courses: FriendCourse[];
  shareKey: string | null;
  schedule: SharedSchedule | null;
  addedAt: string;
  updatedAt: string;
}

export type TaskCategory = "GENERAL" | "ASSIGNMENT" | "LAB" | "EXAM" | "PROJECT";
export type TaskPriority = "NORMAL" | "HIGH";

export interface StudentTask {
  id: string;
  title: string;
  notes: string;
  dueDate: string | null;
  dueTime: string | null;
  reminderMinutesBefore: number | null;
  subjectId: string | null;
  category: TaskCategory;
  priority: TaskPriority;
  completed: boolean;
  completedAt: string | null;
  createdAt: string;
}

export interface WorkspaceSnapshot {
  version: number;
  settings: UserSettings;
  subjects: Subject[];
  overrides: ScheduleOverride[];
  attendance: AttendanceRecord[];
  notifications: unknown[];
  calendarOverrides: AcademicCalendarOverride[];
  friends: FriendProfile[];
  tasks: StudentTask[];
}

export type SessionState = "SCHEDULED" | "CANCELED" | "EXTRA";

export interface ResolvedClassSession {
  instanceId: string;
  subject: Subject;
  date: string;
  day: DayKey;
  periodId: PeriodId;
  spanPeriods: number;
  slotCode: string;
  state: SessionState;
  override: ScheduleOverride | null;
  attendance: AttendanceRecord | null;
  swappedFromDay: WeekdayKey | null;
}

export type AttendanceHealth = "SAFE" | "BORDERLINE" | "SHORTAGE" | "NO_DATA";

export interface SubjectAttendanceStats {
  subjectId: string;
  subjectName: string;
  present: number;
  absent: number;
  notTaken: number;
  canceled: number;
  conducted: number;
  percentage: number | null;
  target: number;
  health: AttendanceHealth;
  canMiss: number;
  mustAttend: number;
}

export interface OverallAttendanceStats {
  present: number;
  absent: number;
  notTaken: number;
  canceled: number;
  conducted: number;
  percentage: number | null;
  shortageCount: number;
  perSubject: SubjectAttendanceStats[];
}

export interface SlotConflict {
  slotCode: string;
  day: WeekdayKey;
  periodId: PeriodId;
  conflictingSubjectId: string;
  conflictingSubjectName: string;
  conflictingSlotCode: string;
  isSelfConflict: boolean;
}

export interface MatchingExtraTransition {
  slotCode: string;
  extraOverride: ScheduleOverride;
  recommendedEffectiveFrom: string;
}

export interface ExtraClassOverlapCheck {
  isDuplicateSameSubject: boolean;
  duplicateReason: string | null;
  conflictingSessions: ResolvedClassSession[];
  canonicalSlotLabel: string;
}

export interface StandardTimetableCell {
  day: WeekdayKey;
  periodId: PeriodId;
  spanPeriods: number;
  slotCode: string;
  subject: Subject;
  effectiveFrom: string | null;
}

export interface DayScheduleBundle {
  day: DayKey;
  date: string;
  academicDay: AcademicDayInfo;
  sessions: ResolvedClassSession[];
}

export interface WeekScheduleBundle {
  mondayIso: string;
  includeSaturday: boolean;
  includeSunday: boolean;
  days: DayScheduleBundle[];
}

export interface DaySummaryStats {
  date: string;
  totalClasses: number;
  activeClasses: number;
  canceledClasses: number;
  extraClasses: number;
  markedCount: number;
  openTasksDue: number;
  highPriorityTasksDue: number;
  totalClassMinutes: number;
}

export interface WeeklyLoadInsights {
  mondayIso: string;
  totalActiveSessions: number;
  totalClassMinutes: number;
  totalClassHours: number;
  labSessionCount: number;
  busiestDayLabel: string | null;
  busiestDayCount: number;
  tasksDueThisWeek: number;
  canceledCount: number;
  extraCount: number;
}

export interface TaskBuckets {
  overdue: StudentTask[];
  today: StudentTask[];
  upcoming: StudentTask[];
  anytime: StudentTask[];
  completed: StudentTask[];
}

export function defaultSettings(): UserSettings {
  return {
    themeMode: "LIGHT",
    targetAttendance: 80,
    notificationsEnabled: false,
    respectAcademicCalendar: true,
    semesterName: "Winter Semester 2026–27 · NITC",
    preferredBusStop: "Mega Boys Hostel",
    preferredMessCode: "MBH2-1",
    preferredCraveboxId: "mbh2",
    preferredLaundryLocation: "all",
  };
}

export function emptyWorkspace(): WorkspaceSnapshot {
  return {
    version: 3,
    settings: defaultSettings(),
    subjects: [],
    overrides: [],
    attendance: [],
    notifications: [],
    calendarOverrides: [],
    friends: [],
    tasks: [],
  };
}
