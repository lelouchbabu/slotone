import {
  ALL_PERIODS,
  AcademicCalendarOverride,
  AttendanceHealth,
  AttendanceRecord,
  DAY_LABELS,
  DayKey,
  DayScheduleBundle,
  DaySummaryStats,
  ExtraClassOverlapCheck,
  FriendProfile,
  MatchingExtraTransition,
  OverallAttendanceStats,
  PERIOD_MAP,
  PeriodId,
  ResolvedClassSession,
  ScheduleOverride,
  SlotConflict,
  StandardTimetableCell,
  StudentTask,
  Subject,
  SubjectAttendanceStats,
  TaskBuckets,
  WeekScheduleBundle,
  WeekdayKey,
  WeeklyLoadInsights,
  toWeekdayOrNull,
} from "./models.js";
import {
  addDaysIso,
  dayKeyFromDateStr,
  parseUtcDate,
  resolveAcademicDay,
} from "./nitcCalendar.js";
import {
  SLOT_MAP,
  STANDARD_MATRIX_SLOT_LABELS,
  WEEKDAYS,
  getCoveredPeriods,
  getPeriodTimeRange,
} from "./nitcSlots.js";

const DATE_ISO_REGEX = /^\d{4}-\d{2}-\d{2}$/;
const IST_TIMEZONE = "Asia/Kolkata";

export function isValidIsoDate(dateStr: string): boolean {
  if (!DATE_ISO_REGEX.test(dateStr)) return false;
  const [y, m, d] = dateStr.split("-").map(Number);
  if (m < 1 || m > 12 || d < 1 || d > 31) return false;
  const dt = new Date(Date.UTC(y, m - 1, d));
  return (
    dt.getUTCFullYear() === y &&
    dt.getUTCMonth() === m - 1 &&
    dt.getUTCDate() === d
  );
}

export function todayIsoIst(now: Date = new Date()): string {
  const parts = new Intl.DateTimeFormat("en-CA", {
    timeZone: IST_TIMEZONE,
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
  }).formatToParts(now);
  const year = parts.find((p) => p.type === "year")?.value ?? "2027";
  const month = parts.find((p) => p.type === "month")?.value ?? "01";
  const day = parts.find((p) => p.type === "day")?.value ?? "01";
  return `${year}-${month}-${day}`;
}

export function currentMinutesIst(now: Date = new Date()): number {
  const parts = new Intl.DateTimeFormat("en-GB", {
    timeZone: IST_TIMEZONE,
    hour: "2-digit",
    minute: "2-digit",
    hour12: false,
  }).formatToParts(now);
  const hour = Number(parts.find((p) => p.type === "hour")?.value ?? "0");
  const minute = Number(parts.find((p) => p.type === "minute")?.value ?? "0");
  return hour * 60 + minute;
}

export function getMondayOfWeek(dateStr: string): string {
  const dt = parseUtcDate(dateStr);
  const dow = dt.getUTCDay(); // 0=Sun..6=Sat
  const diffToMon = dow === 0 ? -6 : 1 - dow;
  return addDaysIso(dateStr, diffToMon);
}

export function getNextMondayIso(dateStr: string): string {
  return addDaysIso(getMondayOfWeek(dateStr), 7);
}

export function buildAttendanceRecordId(
  date: string,
  periodId: PeriodId,
  subjectId: string,
): string {
  const safeSub = subjectId.replace(/[^a-zA-Z0-9_-]/g, "");
  return `${date}_${periodId}_${safeSub}`;
}

export function isSlotActiveOnDate(
  subject: Subject,
  slotCode: string,
  dateStr: string,
): boolean {
  const eff = subject.slotEffectiveFrom?.[slotCode];
  if (!eff || !DATE_ISO_REGEX.test(eff)) return true;
  return dateStr >= eff;
}

export function detectSlotConflicts(
  candidateSlots: string[],
  existingSubjects: Subject[],
  editingSubjectId?: string | null,
): SlotConflict[] {
  const conflicts: SlotConflict[] = [];
  const otherSubjects = existingSubjects.filter((s) => s.id !== editingSubjectId);

  const occupied = new Map<string, { subject: Subject; slotCode: string }>();
  for (const subject of otherSubjects) {
    for (const slotCode of subject.slots) {
      const def = SLOT_MAP[slotCode];
      if (!def) continue;
      for (const cell of def.cells) {
        for (const pId of getCoveredPeriods(cell.periodId, cell.spanPeriods)) {
          occupied.set(`${cell.day}_${pId}`, { subject, slotCode });
        }
      }
    }
  }

  const seen = new Set<string>();
  const selfOccupied = new Map<string, string>();
  const selfSubject = existingSubjects.find((s) => s.id === editingSubjectId);

  for (const slotCode of candidateSlots) {
    const def = SLOT_MAP[slotCode];
    if (!def) continue;
    for (const cell of def.cells) {
      for (const pId of getCoveredPeriods(cell.periodId, cell.spanPeriods)) {
        const key = `${cell.day}_${pId}`;
        const hit = occupied.get(key);
        if (hit) {
          const dedupeKey = `ext_${slotCode}_${key}_${hit.subject.id}`;
          if (!seen.has(dedupeKey)) {
            seen.add(dedupeKey);
            conflicts.push({
              slotCode,
              day: cell.day,
              periodId: pId,
              conflictingSubjectId: hit.subject.id,
              conflictingSubjectName: hit.subject.name,
              conflictingSlotCode: hit.slotCode,
              isSelfConflict: false,
            });
          }
        }

        const selfHit = selfOccupied.get(key);
        if (selfHit && selfHit !== slotCode) {
          const pairKey = [selfHit, slotCode].sort().join("_");
          const dedupeKey = `self_${pairKey}_${key}`;
          if (!seen.has(dedupeKey)) {
            seen.add(dedupeKey);
            conflicts.push({
              slotCode,
              day: cell.day,
              periodId: pId,
              conflictingSubjectId: selfSubject?.id ?? editingSubjectId ?? "__draft__",
              conflictingSubjectName: selfSubject?.name ?? "This subject",
              conflictingSlotCode: selfHit,
              isSelfConflict: true,
            });
          }
        } else {
          selfOccupied.set(key, slotCode);
        }
      }
    }
  }

  return conflicts;
}

export function findMatchingExtraOverridesForSlots(
  subjectId: string,
  newlyAddedSlots: string[],
  overrides: ScheduleOverride[],
  referenceDateIso: string,
  calendarOverrides: AcademicCalendarOverride[] = [],
  respectAcademicCalendar = true,
): MatchingExtraTransition[] {
  if (!subjectId || newlyAddedSlots.length === 0) return [];

  const subjectExtras = overrides.filter(
    (ov) => ov.type === "EXTRA" && ov.subjectId === subjectId && ov.newDate && ov.newPeriodId,
  );
  if (subjectExtras.length === 0) return [];

  const results: MatchingExtraTransition[] = [];
  const nextMondayFromToday = getNextMondayIso(referenceDateIso);

  for (const slotCode of newlyAddedSlots) {
    const def = SLOT_MAP[slotCode];
    if (!def) continue;
    const slotCellKeys = new Set<string>();
    for (const cell of def.cells) {
      for (const pId of getCoveredPeriods(cell.periodId, cell.spanPeriods)) {
        slotCellKeys.add(`${cell.day}_${pId}`);
      }
    }

    const matching = subjectExtras
      .filter((ov) => {
        const dayInfo = resolveAcademicDay(ov.newDate, calendarOverrides, respectAcademicCalendar);
        const effDay = dayInfo.followsWeekday ?? toWeekdayOrNull(dayKeyFromDateStr(ov.newDate));
        return effDay !== null && ov.newPeriodId !== null && slotCellKeys.has(`${effDay}_${ov.newPeriodId}`);
      })
      .sort((a, b) => b.newDate.localeCompare(a.newDate));

    if (matching.length > 0) {
      const latestExtra = matching[0];
      const weekAfterExtraMonday = getNextMondayIso(latestExtra.newDate);
      const recommendedEffectiveFrom =
        weekAfterExtraMonday > nextMondayFromToday ? weekAfterExtraMonday : nextMondayFromToday;
      results.push({
        slotCode,
        extraOverride: latestExtra,
        recommendedEffectiveFrom,
      });
    }
  }

  return results;
}

export function buildStandardTimetable(subjects: Subject[]): StandardTimetableCell[] {
  const cells: StandardTimetableCell[] = [];
  for (const subject of subjects) {
    for (const slotCode of subject.slots) {
      const def = SLOT_MAP[slotCode];
      if (!def) continue;
      const eff = subject.slotEffectiveFrom?.[slotCode];
      const effectiveFrom = eff && DATE_ISO_REGEX.test(eff) ? eff : null;
      for (const cell of def.cells) {
        cells.push({
          day: cell.day,
          periodId: cell.periodId,
          spanPeriods: cell.spanPeriods,
          slotCode,
          subject,
          effectiveFrom,
        });
      }
    }
  }
  return cells.sort((a, b) => {
    const dayDiff = WEEKDAYS.indexOf(a.day) - WEEKDAYS.indexOf(b.day);
    if (dayDiff !== 0) return dayDiff;
    return PERIOD_MAP[a.periodId].index - PERIOD_MAP[b.periodId].index;
  });
}

export function isCancelOverrideApplicable(
  ov: ScheduleOverride,
  subjects: Subject[],
  calendarOverrides: AcademicCalendarOverride[] = [],
  respectAcademicCalendar = true,
): boolean {
  if (ov.type !== "CANCEL" || !ov.originalDate || !ov.originalPeriodId) return false;
  const subject = subjects.find((s) => s.id === ov.subjectId);
  if (!subject) return false;

  const academicDay = resolveAcademicDay(ov.originalDate, calendarOverrides, respectAcademicCalendar);
  const effectiveWeekday = academicDay.hasRegularClasses ? academicDay.followsWeekday : null;
  if (!effectiveWeekday) return false;

  for (const slotCode of subject.slots) {
    if (!isSlotActiveOnDate(subject, slotCode, ov.originalDate)) continue;
    const def = SLOT_MAP[slotCode];
    if (!def) continue;
    for (const cell of def.cells) {
      if (cell.day === effectiveWeekday && cell.periodId === ov.originalPeriodId) {
        return true;
      }
    }
  }
  return false;
}

export function resolveSessionsForDate(
  dateStr: string,
  subjects: Subject[],
  overrides: ScheduleOverride[],
  attendanceRecords: AttendanceRecord[],
  calendarOverrides: AcademicCalendarOverride[] = [],
  respectAcademicCalendar = true,
): ResolvedClassSession[] {
  const academicDay = resolveAcademicDay(dateStr, calendarOverrides, respectAcademicCalendar);
  const dayKey = academicDay.dayKey;
  const subjectMap = new Map(subjects.map((s) => [s.id, s]));
  const attendanceMap = new Map(attendanceRecords.map((r) => [r.id, r]));

  const sessions: ResolvedClassSession[] = [];

  const extraOverridesToday = overrides.filter(
    (ov) => ov.type === "EXTRA" && ov.newDate === dateStr && ov.newPeriodId !== null,
  );
  const extraBySubPeriod = new Map<string, ScheduleOverride>();
  for (const ov of extraOverridesToday) {
    extraBySubPeriod.set(`${ov.subjectId}_${ov.newPeriodId}`, ov);
  }

  // 1. Regular classes on instructional days (respecting timetable swaps)
  const effectiveWeekday = academicDay.hasRegularClasses ? academicDay.followsWeekday : null;
  if (effectiveWeekday) {
    const swappedFromDay = academicDay.isTimetableSwap ? effectiveWeekday : null;
    const standardCells = buildStandardTimetable(subjects).filter(
      (c) => c.day === effectiveWeekday && isSlotActiveOnDate(c.subject, c.slotCode, dateStr),
    );
    for (const cell of standardCells) {
      const instanceId = buildAttendanceRecordId(dateStr, cell.periodId, cell.subject.id);
      const matchingCancel =
        overrides.find(
          (ov) =>
            ov.type === "CANCEL" &&
            ov.subjectId === cell.subject.id &&
            ov.originalDate === dateStr &&
            ov.originalPeriodId === cell.periodId,
        ) ?? null;

      const duplicateExtra = extraBySubPeriod.get(`${cell.subject.id}_${cell.periodId}`);
      if (duplicateExtra && !matchingCancel) {
        continue;
      }

      sessions.push({
        instanceId,
        subject: cell.subject,
        date: dateStr,
        day: dayKey,
        periodId: cell.periodId,
        spanPeriods: cell.spanPeriods,
        slotCode: cell.slotCode,
        state: matchingCancel ? "CANCELED" : "SCHEDULED",
        override: matchingCancel,
        attendance: attendanceMap.get(instanceId) ?? null,
        swappedFromDay,
      });
    }
  }

  // 2. Extra classes (even on holidays/weekends)
  const seenExtraKeys = new Set<string>();
  for (const ov of extraOverridesToday) {
    const subject = subjectMap.get(ov.subjectId);
    const targetPeriodId = ov.newPeriodId;
    if (!subject || !targetPeriodId) continue;

    const extraKey = `${subject.id}_${targetPeriodId}`;
    if (seenExtraKeys.has(extraKey)) continue;
    seenExtraKeys.add(extraKey);

    const instanceId = buildAttendanceRecordId(dateStr, targetPeriodId, subject.id);
    sessions.push({
      instanceId,
      subject,
      date: dateStr,
      day: dayKey,
      periodId: targetPeriodId,
      spanPeriods: 1,
      slotCode: "EXTRA",
      state: "EXTRA",
      override: ov,
      attendance: attendanceMap.get(instanceId) ?? null,
      swappedFromDay: null,
    });
  }

  return sessions.sort((a, b) => {
    const pDiff = PERIOD_MAP[a.periodId].index - PERIOD_MAP[b.periodId].index;
    if (pDiff !== 0) return pDiff;
    return (a.state === "CANCELED" ? 1 : 0) - (b.state === "CANCELED" ? 1 : 0);
  });
}

export function resolveWeekSessions(
  mondayIso: string,
  subjects: Subject[],
  overrides: ScheduleOverride[],
  attendanceRecords: AttendanceRecord[],
  calendarOverrides: AcademicCalendarOverride[] = [],
  respectAcademicCalendar = true,
): WeekScheduleBundle {
  const mon = getMondayOfWeek(mondayIso);
  const satDate = addDaysIso(mon, 5);
  const sunDate = addDaysIso(mon, 6);
  const includeSaturday = overrides.some((ov) => ov.type === "EXTRA" && ov.newDate === satDate);
  const includeSunday = overrides.some((ov) => ov.type === "EXTRA" && ov.newDate === sunDate);

  const datePairs: Array<[DayKey, string]> = [
    ["MON", mon],
    ["TUE", addDaysIso(mon, 1)],
    ["WED", addDaysIso(mon, 2)],
    ["THU", addDaysIso(mon, 3)],
    ["FRI", addDaysIso(mon, 4)],
  ];
  if (includeSaturday) datePairs.push(["SAT", satDate]);
  if (includeSunday) datePairs.push(["SUN", sunDate]);

  const days: DayScheduleBundle[] = datePairs.map(([day, date]) => ({
    day,
    date,
    academicDay: resolveAcademicDay(date, calendarOverrides, respectAcademicCalendar),
    sessions: resolveSessionsForDate(
      date,
      subjects,
      overrides,
      attendanceRecords,
      calendarOverrides,
      respectAcademicCalendar,
    ),
  }));

  return {
    mondayIso: mon,
    includeSaturday,
    includeSunday,
    days,
  };
}

export function checkExtraClassOverlap(
  subjectId: string,
  dateStr: string,
  periodId: PeriodId,
  subjects: Subject[],
  overrides: ScheduleOverride[],
  calendarOverrides: AcademicCalendarOverride[] = [],
  respectAcademicCalendar = true,
): ExtraClassOverlapCheck {
  const academicDay = resolveAcademicDay(dateStr, calendarOverrides, respectAcademicCalendar);
  const effectiveWeekday = academicDay.followsWeekday ?? toWeekdayOrNull(academicDay.dayKey);
  const canonicalSlotLabel = effectiveWeekday
    ? STANDARD_MATRIX_SLOT_LABELS[effectiveWeekday]?.[periodId] ?? ""
    : "";

  const activeSessions = resolveSessionsForDate(
    dateStr,
    subjects,
    overrides,
    [],
    calendarOverrides,
    respectAcademicCalendar,
  ).filter((s) => s.state !== "CANCELED");

  let isDuplicateSameSubject = false;
  let duplicateReason: string | null = null;
  const conflictingSessions: ResolvedClassSession[] = [];

  for (const s of activeSessions) {
    const covered = getCoveredPeriods(s.periodId, s.spanPeriods);
    if (!covered.includes(periodId)) continue;

    if (s.subject.id === subjectId) {
      isDuplicateSameSubject = true;
      duplicateReason =
        s.state === "EXTRA"
          ? `${s.subject.name} already has an Extra Class at this date and time.`
          : `${s.subject.name} already has a regular class (Slot ${s.slotCode}) at this date and time.`;
    } else {
      conflictingSessions.push(s);
    }
  }

  return {
    isDuplicateSameSubject,
    duplicateReason,
    conflictingSessions,
    canonicalSlotLabel,
  };
}

export function computeSubjectAttendance(
  subject: Subject,
  attendanceRecords: AttendanceRecord[],
  overrides: ScheduleOverride[],
  globalTarget = 80,
  calendarOverrides: AcademicCalendarOverride[] = [],
  respectAcademicCalendar = true,
): SubjectAttendanceStats {
  const target =
    subject.targetAttendance >= 1 && subject.targetAttendance <= 100
      ? subject.targetAttendance
      : globalTarget;
  const targetRatio = target / 100;
  const subRecords = attendanceRecords.filter((r) => r.subjectId === subject.id);

  let present = 0;
  let absent = 0;
  let notTaken = 0;
  let canceledFromRecords = 0;
  const canceledKeys = new Set<string>();

  for (const r of subRecords) {
    switch (r.status) {
      case "PRESENT":
        present++;
        break;
      case "ABSENT":
        absent++;
        break;
      case "NOT_TAKEN":
        notTaken++;
        break;
      case "CANCELED":
        canceledFromRecords++;
        canceledKeys.add(`${r.date}_${r.periodId}`);
        break;
    }
  }

  let canceledFromOverrides = 0;
  for (const ov of overrides) {
    if (
      ov.type === "CANCEL" &&
      ov.subjectId === subject.id &&
      ov.originalPeriodId &&
      isCancelOverrideApplicable(ov, [subject], calendarOverrides, respectAcademicCalendar)
    ) {
      const key = `${ov.originalDate}_${ov.originalPeriodId}`;
      if (!canceledKeys.has(key)) {
        canceledKeys.add(key);
        canceledFromOverrides++;
      }
    }
  }

  const canceled = canceledFromRecords + canceledFromOverrides;
  const conducted = present + absent;

  if (conducted === 0) {
    return {
      subjectId: subject.id,
      subjectName: subject.name,
      present,
      absent,
      notTaken,
      canceled,
      conducted: 0,
      percentage: null,
      target,
      health: "NO_DATA",
      canMiss: 0,
      mustAttend: 0,
    };
  }

  const rawPct = (present / conducted) * 100;
  const percentage = Math.round(rawPct * 10) / 10;
  let canMiss = 0;
  let mustAttend = 0;
  let health: AttendanceHealth;

  if (present / conducted >= targetRatio) {
    canMiss = Math.max(0, Math.floor(present / targetRatio - conducted + 1e-9));
    mustAttend = 0;
    health = percentage < target + 5 ? "BORDERLINE" : "SAFE";
  } else {
    canMiss = 0;
    mustAttend =
      targetRatio >= 1
        ? 999
        : Math.max(1, Math.ceil((targetRatio * conducted - present) / (1 - targetRatio) - 1e-9));
    health = "SHORTAGE";
  }

  return {
    subjectId: subject.id,
    subjectName: subject.name,
    present,
    absent,
    notTaken,
    canceled,
    conducted,
    percentage,
    target,
    health,
    canMiss,
    mustAttend,
  };
}

export function computeOverallAttendance(
  subjects: Subject[],
  attendanceRecords: AttendanceRecord[],
  overrides: ScheduleOverride[],
  globalTarget = 80,
  calendarOverrides: AcademicCalendarOverride[] = [],
  respectAcademicCalendar = true,
): OverallAttendanceStats {
  const perSubject = subjects.map((s) =>
    computeSubjectAttendance(
      s,
      attendanceRecords,
      overrides,
      globalTarget,
      calendarOverrides,
      respectAcademicCalendar,
    ),
  );
  const present = perSubject.reduce((acc, s) => acc + s.present, 0);
  const absent = perSubject.reduce((acc, s) => acc + s.absent, 0);
  const notTaken = perSubject.reduce((acc, s) => acc + s.notTaken, 0);
  const canceled = perSubject.reduce((acc, s) => acc + s.canceled, 0);
  const conducted = present + absent;
  const percentage = conducted > 0 ? Math.round((present / conducted) * 1000) / 10 : null;
  const shortageCount = perSubject.filter((s) => s.health === "SHORTAGE").length;

  return {
    present,
    absent,
    notTaken,
    canceled,
    conducted,
    percentage,
    shortageCount,
    perSubject,
  };
}

export function friendToSubjects(friend: FriendProfile): Subject[] {
  if (friend.schedule) {
    return friend.schedule.courses.map((c, idx) => ({
      id: `shared_${idx}`,
      name: c.name,
      instructor: "",
      slots: c.slots,
      slotEffectiveFrom: c.starts ?? {},
      color: c.color,
      targetAttendance: 80,
      createdAt: "",
    }));
  }
  return friend.courses.map((c, idx) => ({
    id: `fr_${friend.id}_${idx}`,
    name: c.name,
    instructor: "",
    slots: c.slots,
    slotEffectiveFrom: {},
    color: c.color,
    targetAttendance: 80,
    createdAt: "",
  }));
}

export function friendToOverrides(friend: FriendProfile): ScheduleOverride[] {
  if (!friend.schedule) return [];
  return friend.schedule.changes.map((c, idx) => ({
    id: `shared_change_${idx}`,
    type: c.type,
    subjectId: `shared_${c.course}`,
    originalDate: c.type === "CANCEL" ? c.date : "",
    originalPeriodId: c.type === "CANCEL" ? c.period : null,
    originalSlotCode: c.type === "CANCEL" ? c.slot : "",
    newDate: c.type === "EXTRA" ? c.date : "",
    newPeriodId: c.type === "EXTRA" ? c.period : null,
    reason: "",
    createdAt: "",
  }));
}

export function friendToCalendarOverrides(friend: FriendProfile): AcademicCalendarOverride[] {
  if (!friend.schedule) return [];
  return friend.schedule.days.map((d) => ({
    date: d.date,
    kind: d.kind,
    title: d.kind,
    followsWeekday: d.follows,
    note: "",
  }));
}

export function getBusyPeriodsForDate(sessions: ResolvedClassSession[]): Set<PeriodId> {
  const busy = new Set<PeriodId>();
  for (const s of sessions) {
    if (s.state === "CANCELED") continue;
    for (const p of getCoveredPeriods(s.periodId, s.spanPeriods)) {
      busy.add(p);
    }
  }
  return busy;
}

export function formatSessionSummary(s: ResolvedClassSession) {
  return {
    instanceId: s.instanceId,
    subjectId: s.subject.id,
    subjectName: s.subject.name,
    instructor: s.subject.instructor || undefined,
    date: s.date,
    day: DAY_LABELS[s.day].fullLabel,
    periodId: s.periodId,
    spanPeriods: s.spanPeriods,
    time: getPeriodTimeRange(s.periodId, s.spanPeriods),
    slotCode: s.slotCode,
    state: s.state,
    attendanceStatus: s.attendance?.status ?? null,
    attendanceNote: s.attendance?.note || undefined,
    overrideId: s.override?.id ?? null,
    overrideReason: s.override?.reason || undefined,
    swappedFromDay: s.swappedFromDay,
  };
}

export function findLiveAndNextClass(
  sessions: ResolvedClassSession[],
  nowMinutes: number,
): {
  currentClass: ReturnType<typeof formatSessionSummary> | null;
  nextClass: ReturnType<typeof formatSessionSummary> | null;
} {
  const active = sessions.filter((s) => s.state !== "CANCELED");
  let currentClass: ResolvedClassSession | null = null;
  let nextClass: ResolvedClassSession | null = null;

  for (const s of active) {
    const startMeta = PERIOD_MAP[s.periodId];
    const endIdx = Math.min(startMeta.index + s.spanPeriods - 1, ALL_PERIODS.length - 1);
    const endMeta = ALL_PERIODS[endIdx];
    if (nowMinutes >= startMeta.startMinutes && nowMinutes < endMeta.endMinutes) {
      currentClass = s;
    } else if (nowMinutes < startMeta.startMinutes && !nextClass) {
      nextClass = s;
    }
  }

  return {
    currentClass: currentClass ? formatSessionSummary(currentClass) : null,
    nextClass: nextClass ? formatSessionSummary(nextClass) : null,
  };
}

export function sessionDurationMinutes(session: ResolvedClassSession): number {
  const startMeta = PERIOD_MAP[session.periodId];
  const endIdx = Math.min(startMeta.index + session.spanPeriods - 1, ALL_PERIODS.length - 1);
  const endMeta = ALL_PERIODS[endIdx];
  return Math.max(50, endMeta.endMinutes - startMeta.startMinutes);
}

export function computeDaySummary(
  dateStr: string,
  sessions: ResolvedClassSession[],
  tasks: StudentTask[],
): DaySummaryStats {
  const active = sessions.filter((s) => s.state !== "CANCELED");
  const canceledClasses = sessions.length - active.length;
  const extraClasses = sessions.filter((s) => s.state === "EXTRA").length;
  const markedCount = active.filter(
    (s) => s.attendance !== null && s.attendance.status !== "CANCELED",
  ).length;
  const openDueToday = tasks.filter((t) => !t.completed && t.dueDate === dateStr);
  return {
    date: dateStr,
    totalClasses: sessions.length,
    activeClasses: active.length,
    canceledClasses,
    extraClasses,
    markedCount,
    openTasksDue: openDueToday.length,
    highPriorityTasksDue: openDueToday.filter((t) => t.priority === "HIGH").length,
    totalClassMinutes: active.reduce((sum, s) => sum + sessionDurationMinutes(s), 0),
  };
}

export function computeWeeklyLoad(
  week: WeekScheduleBundle,
  tasks: StudentTask[],
): WeeklyLoadInsights {
  const weekDates = new Set(Array.from({ length: 7 }, (_, i) => addDaysIso(week.mondayIso, i)));
  const allSessions = week.days.flatMap((d) => d.sessions);
  const activeSessions = allSessions.filter((s) => s.state !== "CANCELED");

  const labSessionCount = activeSessions.filter(
    (s) => s.spanPeriods > 1 || SLOT_MAP[s.slotCode]?.category === "LAB",
  ).length;

  let busiestDayLabel: string | null = null;
  let busiestDayCount = 0;
  for (const d of week.days) {
    const count = d.sessions.filter((s) => s.state !== "CANCELED").length;
    if (count > busiestDayCount) {
      busiestDayCount = count;
      busiestDayLabel = DAY_LABELS[d.day].fullLabel;
    }
  }

  const totalClassMinutes = activeSessions.reduce((sum, s) => sum + sessionDurationMinutes(s), 0);
  const tasksDueThisWeek = tasks.filter(
    (t) => !t.completed && t.dueDate !== null && weekDates.has(t.dueDate),
  ).length;

  return {
    mondayIso: week.mondayIso,
    totalActiveSessions: activeSessions.length,
    totalClassMinutes,
    totalClassHours: Math.round((totalClassMinutes / 60) * 10) / 10,
    labSessionCount,
    busiestDayLabel,
    busiestDayCount,
    tasksDueThisWeek,
    canceledCount: allSessions.filter((s) => s.state === "CANCELED").length,
    extraCount: allSessions.filter((s) => s.state === "EXTRA").length,
  };
}

export function bucketTasks(tasks: StudentTask[], todayIso: string): TaskBuckets {
  const overdue: StudentTask[] = [];
  const today: StudentTask[] = [];
  const upcoming: StudentTask[] = [];
  const anytime: StudentTask[] = [];
  const completed: StudentTask[] = [];

  for (const t of tasks) {
    if (t.completed) {
      completed.push(t);
    } else if (!t.dueDate) {
      anytime.push(t);
    } else if (t.dueDate < todayIso) {
      overdue.push(t);
    } else if (t.dueDate === todayIso) {
      today.push(t);
    } else {
      upcoming.push(t);
    }
  }
  const byDue = (a: StudentTask, b: StudentTask) =>
    (a.dueDate ?? "").localeCompare(b.dueDate ?? "") ||
    (a.dueTime ?? "99:99").localeCompare(b.dueTime ?? "99:99");
  overdue.sort(byDue);
  today.sort(byDue);
  upcoming.sort(byDue);

  return { overdue, today, upcoming, anytime, completed };
}
