import {
  AcademicCalendarOverride,
  AcademicDayInfo,
  AcademicDayKind,
  AcademicMilestone,
  DAY_LABELS,
  DayKey,
  WeekdayKey,
  toWeekdayOrNull,
} from "./models.js";

export const SEMESTER_TITLE = "Winter Semester 2026–27";
export const FIRST_INSTRUCTIONAL_DATE = "2026-12-29";
export const LAST_INSTRUCTIONAL_DATE = "2027-04-20";
export const TOTAL_INSTRUCTIONAL_DAYS = 65;

interface FixedEvent {
  kind: AcademicDayKind;
  title: string;
  subtitle?: string;
  isMoonDependent?: boolean;
  isOptionalExam?: boolean;
}

const FIXED_EVENTS: Record<string, FixedEvent> = {
  // December 2026
  "2026-12-25": { kind: "HOLIDAY", title: "Christmas Day", subtitle: "Institute Holiday" },
  "2026-12-28": {
    kind: "ENROLLMENT",
    title: "Enrollment Day",
    subtitle: "Mandatory Physical Reporting · Winter 2026–27",
  },

  // January 2027
  "2027-01-15": { kind: "HOLIDAY", title: "Pongal", subtitle: "Institute Holiday" },
  "2027-01-26": { kind: "HOLIDAY", title: "Republic Day", subtitle: "National Holiday" },

  // February 2027 — Mid Semester Examinations (Feb 16–26)
  "2027-02-16": { kind: "MID_SEM", title: "Mid Sem Exam", subtitle: "Mid-Semester Examinations" },
  "2027-02-17": { kind: "MID_SEM", title: "Mid Sem Exam", subtitle: "Mid-Semester Examinations" },
  "2027-02-18": { kind: "MID_SEM", title: "Mid Sem Exam", subtitle: "Mid-Semester Examinations" },
  "2027-02-19": { kind: "MID_SEM", title: "Mid Sem Exam", subtitle: "Mid-Semester Examinations" },
  "2027-02-20": {
    kind: "MID_SEM",
    title: "Mid Sem (Optional)",
    subtitle: "Optional Saturday Examination Slot",
    isOptionalExam: true,
  },
  "2027-02-22": { kind: "MID_SEM", title: "Mid Sem Exam", subtitle: "Mid-Semester Examinations" },
  "2027-02-23": { kind: "MID_SEM", title: "Mid Sem Exam", subtitle: "Mid-Semester Examinations" },
  "2027-02-24": { kind: "MID_SEM", title: "Mid Sem Exam", subtitle: "Mid-Semester Examinations" },
  "2027-02-25": { kind: "MID_SEM", title: "Mid Sem Exam", subtitle: "Mid-Semester Examinations" },
  "2027-02-26": { kind: "MID_SEM", title: "Mid Sem Exam", subtitle: "Final Day of Mid-Sem Exams" },

  // March 2027
  "2027-03-10": {
    kind: "HOLIDAY",
    title: "Eid-Ul-Fitr* (Ramzan)",
    subtitle: "Holiday · Depends on sighting of moon",
    isMoonDependent: true,
  },
  "2027-03-19": { kind: "FEST", title: "Ragam '27", subtitle: "NITC Annual Cultural Fest · Day 1" },
  "2027-03-20": { kind: "FEST", title: "Ragam '27", subtitle: "NITC Annual Cultural Fest · Day 2" },
  "2027-03-21": { kind: "FEST", title: "Ragam '27", subtitle: "NITC Annual Cultural Fest · Day 3" },
  "2027-03-26": { kind: "HOLIDAY", title: "Good Friday", subtitle: "Institute Holiday" },

  // April 2027
  "2027-04-15": { kind: "HOLIDAY", title: "Rama Navami", subtitle: "Institute Holiday" },
  "2027-04-19": { kind: "HOLIDAY", title: "Mahavir Jayanti", subtitle: "Institute Holiday" },
  "2027-04-21": { kind: "BUFFER", title: "Buffer Day", subtitle: "Pre-Exam Preparation Day · No Classes" },
  "2027-04-22": { kind: "END_SEM", title: "End Sem Exam", subtitle: "End-Semester Examinations" },
  "2027-04-23": { kind: "END_SEM", title: "End Sem Exam", subtitle: "End-Semester Examinations" },
  "2027-04-24": {
    kind: "END_SEM",
    title: "End Sem (Optional)",
    subtitle: "Optional Saturday Examination Slot",
    isOptionalExam: true,
  },
  "2027-04-26": { kind: "END_SEM", title: "End Sem Exam", subtitle: "End-Semester Examinations" },
  "2027-04-27": { kind: "END_SEM", title: "End Sem Exam", subtitle: "End-Semester Examinations" },
  "2027-04-28": { kind: "END_SEM", title: "End Sem Exam", subtitle: "End-Semester Examinations" },
  "2027-04-29": { kind: "END_SEM", title: "End Sem Exam", subtitle: "End-Semester Examinations" },
  "2027-04-30": { kind: "END_SEM", title: "End Sem Exam", subtitle: "End-Semester Examinations" },

  // May 2027
  "2027-05-03": { kind: "END_SEM", title: "End Sem Exam", subtitle: "End-Semester Examinations" },
  "2027-05-04": { kind: "END_SEM", title: "End Sem Exam", subtitle: "End-Semester Examinations" },
  "2027-05-05": { kind: "END_SEM", title: "End Sem Exam", subtitle: "Final Day of End-Sem Exams" },
  "2027-05-10": {
    kind: "MILESTONE",
    title: "M.Tech/M.Plan Thesis Starts",
    subtitle: "Starting date for IVth Sem thesis submission",
  },
  "2027-05-17": {
    kind: "HOLIDAY",
    title: "Idu'l Zuha* (Bakrid)",
    subtitle: "Holiday · Depends on sighting of moon",
    isMoonDependent: true,
  },
  "2027-05-20": { kind: "HOLIDAY", title: "Buddha Purnima", subtitle: "Institute Holiday" },
  "2027-05-21": { kind: "RESULTS", title: "Result Declaration", subtitle: "Winter 2026–27 Results Published" },

  // June & July 2027
  "2027-06-08": {
    kind: "MILESTONE",
    title: "Thesis Submission Deadline",
    subtitle: "Last date for IVth Sem M.Tech/M.Plan Thesis Submission",
  },
  "2027-06-11": {
    kind: "RESULTS",
    title: "M.Tech/M.Plan Results",
    subtitle: "IVth Semester M.Tech/M.Plan Result Declaration",
  },
  "2027-06-15": {
    kind: "HOLIDAY",
    title: "Muharram*",
    subtitle: "Holiday · Depends on sighting of moon",
    isMoonDependent: true,
  },
  "2027-06-18": {
    kind: "RESULTS",
    title: "REX Result Declaration",
    subtitle: "UG 2022 & Prior Admissions",
  },
  "2027-07-13": {
    kind: "RESULTS",
    title: "REX/SAY Results",
    subtitle: "Annual REX/SAY Examination Result Declaration",
  },
  "2027-07-19": {
    kind: "ENROLLMENT",
    title: "Monsoon 2027 Enrollment",
    subtitle: "Mandatory Physical Reporting for Monsoon 2027",
  },
};

export const OFFICIAL_TIMETABLE_SWAPS: Record<string, WeekdayKey> = {
  "2027-03-29": "FRI",
  "2027-04-20": "FRI",
};

const INSTRUCTIONAL_MILESTONE_NOTES: Record<string, string> = {
  "2026-12-29": "First Instructional Day of Winter 2026–27",
  "2027-01-08": "Last Date for Add/Drop & Late Registration",
  "2027-03-29": "# Follows Friday's Timetable",
  "2027-04-20": "## Last Instructional Day · Follows Friday's Timetable",
};

export function parseUtcDate(dateStr: string): Date {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(dateStr)) {
    throw new Error(`Invalid ISO date "${dateStr}". Expected YYYY-MM-DD.`);
  }
  const [y, m, d] = dateStr.split("-").map(Number);
  const dt = new Date(Date.UTC(y, m - 1, d));
  if (
    dt.getUTCFullYear() !== y ||
    dt.getUTCMonth() !== m - 1 ||
    dt.getUTCDate() !== d
  ) {
    throw new Error(`Invalid calendar date "${dateStr}".`);
  }
  return dt;
}

export function formatUtcDate(dt: Date): string {
  const y = dt.getUTCFullYear();
  const m = String(dt.getUTCMonth() + 1).padStart(2, "0");
  const d = String(dt.getUTCDate()).padStart(2, "0");
  return `${y}-${m}-${d}`;
}

export function addDaysIso(dateStr: string, deltaDays: number): string {
  const dt = parseUtcDate(dateStr);
  dt.setUTCDate(dt.getUTCDate() + deltaDays);
  return formatUtcDate(dt);
}

export function dayKeyFromDateStr(dateStr: string): DayKey {
  const dow = parseUtcDate(dateStr).getUTCDay(); // 0=Sun..6=Sat
  const map: DayKey[] = ["SUN", "MON", "TUE", "WED", "THU", "FRI", "SAT"];
  return map[dow];
}

function buildInstructionalDayNumbers(): Record<string, number> {
  const map: Record<string, number> = {};
  let cursor = FIRST_INSTRUCTIONAL_DATE;
  let count = 0;
  while (cursor <= LAST_INSTRUCTIONAL_DATE) {
    const dayKey = dayKeyFromDateStr(cursor);
    const isWeekday = dayKey !== "SAT" && dayKey !== "SUN";
    if (isWeekday && !FIXED_EVENTS[cursor]) {
      count += 1;
      map[cursor] = count;
    }
    cursor = addDaysIso(cursor, 1);
  }
  return map;
}

export const INSTRUCTIONAL_DAY_NUMBERS: Record<string, number> = buildInstructionalDayNumbers();

export const OFFICIAL_MILESTONES: AcademicMilestone[] = [
  { number: 1, title: "Winter 2026–27 Registration & Fee Payment", startDate: "2026-12-10", endDate: "2026-12-26", category: "MILESTONE", detail: "Online without fine" },
  { number: 2, title: "Winter 2026–27 Enrollment Day", startDate: "2026-12-28", endDate: null, category: "ENROLLMENT", detail: "Mandatory Physical Reporting" },
  { number: 3, title: "First Instructional Day", startDate: "2026-12-29", endDate: null, category: "INSTRUCTIONAL", detail: "Instructional Day 1" },
  { number: 4, title: "Add/Drop & Late Registration Deadline", startDate: "2027-01-08", endDate: null, category: "MILESTONE", detail: "Instructional Day 9" },
  { number: 5, title: "Pongal Holiday", startDate: "2027-01-15", endDate: null, category: "HOLIDAY", detail: "No classes" },
  { number: 6, title: "Republic Day Holiday", startDate: "2027-01-26", endDate: null, category: "HOLIDAY", detail: "No classes" },
  { number: 7, title: "Mid-Semester Examinations", startDate: "2027-02-16", endDate: "2027-02-26", category: "MID_SEM", detail: "Sat Feb 20 optional slot" },
  { number: 8, title: "Eid-Ul-Fitr* (Ramzan)", startDate: "2027-03-10", endDate: null, category: "HOLIDAY", detail: "Depends on sighting of moon" },
  { number: 9, title: "Ragam '27 Cultural Fest", startDate: "2027-03-19", endDate: "2027-03-21", category: "FEST", detail: "3-day annual institute fest" },
  { number: 10, title: "Good Friday", startDate: "2027-03-26", endDate: null, category: "HOLIDAY", detail: "No classes" },
  { number: 11, title: "# Friday's Timetable on Monday", startDate: "2027-03-29", endDate: null, category: "INSTRUCTIONAL", detail: "Day 51 follows Friday slots" },
  { number: 12, title: "Rama Navami", startDate: "2027-04-15", endDate: null, category: "HOLIDAY", detail: "No classes" },
  { number: 13, title: "Mahavir Jayanti", startDate: "2027-04-19", endDate: null, category: "HOLIDAY", detail: "No classes" },
  { number: 14, title: "## Last Instructional Day (Friday's TT)", startDate: "2027-04-20", endDate: null, category: "INSTRUCTIONAL", detail: "Day 65 follows Friday slots" },
  { number: 15, title: "Buffer Day", startDate: "2027-04-21", endDate: null, category: "BUFFER", detail: "Study gap before End Sem" },
  { number: 16, title: "End-Semester Examinations", startDate: "2027-04-22", endDate: "2027-05-05", category: "END_SEM", detail: "Sat Apr 24 optional slot" },
  { number: 17, title: "Winter 2026–27 Result Declaration", startDate: "2027-05-21", endDate: null, category: "RESULTS", detail: "Official semester results" },
  { number: 18, title: "REX Examination (UG 2022 & Prior)", startDate: "2027-06-01", endDate: "2027-06-10", category: "END_SEM", detail: "Results on Jun 18" },
  { number: 19, title: "Annual REX/SAY Examinations", startDate: "2027-06-23", endDate: "2027-07-07", category: "END_SEM", detail: "Applicable for all UG · Results Jul 13" },
  { number: 20, title: "Monsoon 2027 Registration", startDate: "2027-07-01", endDate: "2027-07-16", category: "MILESTONE", detail: "Enrollment on Jul 19, 2027" },
];

function makeDayInfo(
  base: Omit<AcademicDayInfo, "isTimetableSwap">,
): AcademicDayInfo {
  const naturalWeekday = toWeekdayOrNull(base.dayKey);
  return {
    ...base,
    isTimetableSwap:
      base.hasRegularClasses &&
      base.followsWeekday !== null &&
      base.followsWeekday !== naturalWeekday,
  };
}

export function resolveAcademicDay(
  dateStr: string,
  customOverrides: AcademicCalendarOverride[] = [],
  respectAcademicCalendar = true,
): AcademicDayInfo {
  const dayKey = dayKeyFromDateStr(dateStr);
  const naturalWeekday = toWeekdayOrNull(dayKey);

  // 1. Custom user override always wins when Academic Calendar mode is enabled
  const custom = customOverrides.find((o) => o.date === dateStr);
  if (respectAcademicCalendar && custom) {
    const isInstructional = custom.kind === "INSTRUCTIONAL";
    const effWeekday = isInstructional ? custom.followsWeekday ?? naturalWeekday : null;
    const subtitle =
      custom.note.trim() ||
      (effWeekday && effWeekday !== naturalWeekday
        ? `Follows ${DAY_LABELS[effWeekday].fullLabel}'s Timetable`
        : "Custom calendar update");
    return makeDayInfo({
      date: dateStr,
      dayKey,
      kind: custom.kind,
      title: custom.title,
      subtitle,
      instructionalDayNumber: INSTRUCTIONAL_DAY_NUMBERS[dateStr] ?? null,
      followsWeekday: effWeekday,
      isMoonDependent: false,
      isOptionalExam: false,
      hasRegularClasses: isInstructional && effWeekday !== null,
      isCustomOverride: true,
      milestoneNote: null,
    });
  }

  // 2. Plain Mon-Fri mode if Academic Calendar disabled
  if (!respectAcademicCalendar) {
    if (naturalWeekday) {
      return makeDayInfo({
        date: dateStr,
        dayKey,
        kind: "INSTRUCTIONAL",
        title: `${DAY_LABELS[dayKey].fullLabel} Classes`,
        subtitle: "",
        instructionalDayNumber: null,
        followsWeekday: naturalWeekday,
        isMoonDependent: false,
        isOptionalExam: false,
        hasRegularClasses: true,
        isCustomOverride: false,
        milestoneNote: null,
      });
    }
    return makeDayInfo({
      date: dateStr,
      dayKey,
      kind: "WEEKEND",
      title: DAY_LABELS[dayKey].fullLabel,
      subtitle: "Weekend",
      instructionalDayNumber: null,
      followsWeekday: null,
      isMoonDependent: false,
      isOptionalExam: false,
      hasRegularClasses: false,
      isCustomOverride: false,
      milestoneNote: null,
    });
  }

  // 3. Official Fixed Events
  const ev = FIXED_EVENTS[dateStr];
  if (ev) {
    return makeDayInfo({
      date: dateStr,
      dayKey,
      kind: ev.kind,
      title: ev.title,
      subtitle: ev.subtitle ?? "",
      instructionalDayNumber: null,
      followsWeekday: null,
      isMoonDependent: Boolean(ev.isMoonDependent),
      isOptionalExam: Boolean(ev.isOptionalExam),
      hasRegularClasses: false,
      isCustomOverride: false,
      milestoneNote: null,
    });
  }

  // 4. REX & Annual REX/SAY exam windows
  if (dateStr >= "2027-06-01" && dateStr <= "2027-06-10" && dayKey !== "SUN") {
    return makeDayInfo({
      date: dateStr,
      dayKey,
      kind: "END_SEM",
      title: "REX Examination",
      subtitle: "UG 2022 & Prior Admissions",
      instructionalDayNumber: null,
      followsWeekday: null,
      isMoonDependent: false,
      isOptionalExam: false,
      hasRegularClasses: false,
      isCustomOverride: false,
      milestoneNote: null,
    });
  }
  if (dateStr >= "2027-06-23" && dateStr <= "2027-07-07" && dayKey !== "SUN") {
    return makeDayInfo({
      date: dateStr,
      dayKey,
      kind: "END_SEM",
      title: "Annual REX / SAY Exam",
      subtitle: "Applicable for all UG students",
      instructionalDayNumber: null,
      followsWeekday: null,
      isMoonDependent: false,
      isOptionalExam: false,
      hasRegularClasses: false,
      isCustomOverride: false,
      milestoneNote: null,
    });
  }

  // 5. Weekends
  if (!naturalWeekday) {
    return makeDayInfo({
      date: dateStr,
      dayKey,
      kind: "WEEKEND",
      title: DAY_LABELS[dayKey].fullLabel,
      subtitle: "No regular classes",
      instructionalDayNumber: null,
      followsWeekday: null,
      isMoonDependent: false,
      isOptionalExam: false,
      hasRegularClasses: false,
      isCustomOverride: false,
      milestoneNote: null,
    });
  }

  // 6. Official Instructional Days (Dec 29, 2026 – Apr 20, 2027)
  const dayNumber = INSTRUCTIONAL_DAY_NUMBERS[dateStr] ?? null;
  if (dayNumber !== null) {
    const swapWeekday = OFFICIAL_TIMETABLE_SWAPS[dateStr] ?? null;
    const effectiveWeekday = swapWeekday ?? naturalWeekday;
    const milestoneNote = INSTRUCTIONAL_MILESTONE_NOTES[dateStr] ?? null;
    let title: string;
    if (swapWeekday) {
      title = `Day ${dayNumber} · ${DAY_LABELS[swapWeekday].fullLabel}'s TT`;
    } else if (dateStr === FIRST_INSTRUCTIONAL_DATE) {
      title = "Day 1 · Classes Begin";
    } else if (dateStr === "2027-01-08") {
      title = "Day 9 · Add/Drop Deadline";
    } else {
      title = `Instructional Day ${dayNumber}`;
    }

    const subtitle = swapWeekday
      ? `Follows ${DAY_LABELS[swapWeekday].fullLabel}'s NITC Slot 1 timetable`
      : milestoneNote ?? `${DAY_LABELS[effectiveWeekday].fullLabel} Slot 1 schedule`;

    return makeDayInfo({
      date: dateStr,
      dayKey,
      kind: "INSTRUCTIONAL",
      title,
      subtitle,
      instructionalDayNumber: dayNumber,
      followsWeekday: effectiveWeekday,
      isMoonDependent: false,
      isOptionalExam: false,
      hasRegularClasses: true,
      isCustomOverride: false,
      milestoneNote,
    });
  }

  // 7. Pre/Post semester break
  let breakSubtitle: string;
  if (dateStr >= "2026-12-10" && dateStr <= "2026-12-26") {
    breakSubtitle = "Winter 2026–27 Online Registration Window";
  } else if (dateStr >= "2027-07-01" && dateStr <= "2027-07-16") {
    breakSubtitle = "Monsoon 2027 Online Registration Window";
  } else if (dateStr < FIRST_INSTRUCTIONAL_DATE) {
    breakSubtitle = "Before Winter 2026–27 classes start";
  } else {
    breakSubtitle = "Semester Vacation · Winter 2026–27 concluded";
  }

  return makeDayInfo({
    date: dateStr,
    dayKey,
    kind: "BREAK",
    title: dateStr < FIRST_INSTRUCTIONAL_DATE ? "Winter Break" : "Summer Vacation",
    subtitle: breakSubtitle,
    instructionalDayNumber: null,
    followsWeekday: null,
    isMoonDependent: false,
    isOptionalExam: false,
    hasRegularClasses: false,
    isCustomOverride: false,
    milestoneNote: null,
  });
}

export function findUpcomingHighlights(
  fromDateStr: string,
  customOverrides: AcademicCalendarOverride[] = [],
  limit = 6,
): AcademicDayInfo[] {
  const result: AcademicDayInfo[] = [];
  let cursor = fromDateStr;
  const horizon = "2027-07-25";
  let lastEventKey = "";

  while (cursor <= horizon && result.length < limit) {
    const info = resolveAcademicDay(cursor, customOverrides, true);
    const isNotable =
      info.isTimetableSwap ||
      info.kind === "HOLIDAY" ||
      info.kind === "MID_SEM" ||
      info.kind === "END_SEM" ||
      info.kind === "FEST" ||
      info.kind === "BUFFER" ||
      info.kind === "RESULTS" ||
      info.kind === "ENROLLMENT" ||
      info.milestoneNote !== null;

    if (isNotable) {
      const eventKey = `${info.kind}_${info.title}`;
      const isRepeatRange =
        (info.kind === "MID_SEM" || info.kind === "END_SEM" || info.kind === "FEST") &&
        eventKey === lastEventKey;
      if (!isRepeatRange) {
        result.push(info);
        lastEventKey = eventKey;
      }
    } else {
      lastEventKey = "";
    }
    cursor = addDaysIso(cursor, 1);
  }
  return result;
}
