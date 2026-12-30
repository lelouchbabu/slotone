import { McpServer } from "@modelcontextprotocol/sdk/server/mcp.js";
import { z } from "zod";
import {
  ALL_PERIODS,
  AcademicDayKind,
  AttendanceStatus,
  PERIOD_MAP,
  PeriodId,
  SubjectColorId,
  TaskCategory,
  TaskPriority,
  WeekdayKey,
} from "./models.js";
import {
  OFFICIAL_MILESTONES,
  findUpcomingHighlights,
  resolveAcademicDay,
} from "./nitcCalendar.js";
import {
  SLOT_SYSTEM_1,
  STANDARD_MATRIX_SLOT_LABELS,
  getPeriodTimeRange,
  getShortSubjectLabel,
} from "./nitcSlots.js";
import {
  buildStandardTimetable,
  computeOverallAttendance,
  computeSubjectAttendance,
  currentMinutesIst,
  findLiveAndNextClass,
  formatSessionSummary,
  friendToCalendarOverrides,
  friendToOverrides,
  friendToSubjects,
  getBusyPeriodsForDate,
  getMondayOfWeek,
  resolveSessionsForDate,
  resolveWeekSessions,
  todayIsoIst,
} from "./timetableEngine.js";
import { encodeMySchedule } from "./friendQrCodec.js";
import { WorkspaceStore } from "./workspaceStore.js";

const PERIOD_ENUM = z.enum(["P1", "P2", "P3", "P4", "P5", "P7", "P8", "P9", "P10"]);
const WEEKDAY_ENUM = z.enum(["MON", "TUE", "WED", "THU", "FRI"]);
const COLOR_ENUM = z.enum([
  "INDIGO",
  "COBALT",
  "ORANGE",
  "AMBER",
  "ROSE",
  "EMERALD",
  "TEAL",
  "SLATE",
]);
const ATTENDANCE_STATUS_ENUM = z.enum(["PRESENT", "ABSENT", "NOT_TAKEN", "CANCELED"]);
const ACADEMIC_KIND_ENUM = z.enum([
  "INSTRUCTIONAL",
  "HOLIDAY",
  "MID_SEM",
  "END_SEM",
  "FEST",
  "BUFFER",
  "ENROLLMENT",
  "RESULTS",
  "MILESTONE",
  "BREAK",
  "WEEKEND",
]);
const TASK_CATEGORY_ENUM = z.enum(["GENERAL", "ASSIGNMENT", "LAB", "EXAM", "PROJECT"]);
const TASK_PRIORITY_ENUM = z.enum(["NORMAL", "HIGH"]);
const ISO_DATE = z.string().regex(/^\d{4}-\d{2}-\d{2}$/, "Expected YYYY-MM-DD date");

function jsonResult(data: unknown) {
  return {
    content: [{ type: "text" as const, text: JSON.stringify(data, null, 2) }],
  };
}

function errorResult(err: unknown) {
  const message = err instanceof Error ? err.message : String(err);
  return {
    isError: true,
    content: [{ type: "text" as const, text: JSON.stringify({ error: message }, null, 2) }],
  };
}

export function createSlotOneMcpServer(store: WorkspaceStore): McpServer {
  const server = new McpServer({
    name: "slotone-mcp",
    version: "1.0.0",
  });

  // ────────────────────────── SCHEDULE & TODAY ──────────────────────────

  server.tool(
    "get_today_overview",
    "Get today's full NITC SlotOne briefing (Asia/Kolkata IST): academic day status, happening-now / up-next class, all classes today with attendance state, and tasks due today or overdue.",
    {},
    async () => {
      try {
        const snap = await store.ensureFresh();
        const today = todayIsoIst();
        const nowMin = currentMinutesIst();
        const academicDay = resolveAcademicDay(
          today,
          snap.calendarOverrides,
          snap.settings.respectAcademicCalendar,
        );
        const sessions = resolveSessionsForDate(
          today,
          snap.subjects,
          snap.overrides,
          snap.attendance,
          snap.calendarOverrides,
          snap.settings.respectAcademicCalendar,
        );
        const { currentClass, nextClass } = findLiveAndNextClass(sessions, nowMin);
        const pendingTasks = snap.tasks.filter((t) => !t.completed);
        const overdueTasks = pendingTasks.filter((t) => t.dueDate && t.dueDate < today);
        const dueTodayTasks = pendingTasks.filter((t) => t.dueDate === today);

        return jsonResult({
          date: today,
          timezone: "Asia/Kolkata",
          academicDay,
          currentClass,
          nextClass,
          sessions: sessions.map(formatSessionSummary),
          dueTodayTasks,
          overdueTasks,
          firebaseConnected: store.firebase.isConfigured(),
        });
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  server.tool(
    "get_day_schedule",
    "Get the resolved NITC class schedule for any date (YYYY-MM-DD), honoring holidays, exams, Ragam, Friday-timetable swaps, canceled classes, and extra classes.",
    {
      date: ISO_DATE.describe("Target date in YYYY-MM-DD format"),
    },
    async ({ date }) => {
      try {
        const snap = await store.ensureFresh();
        const academicDay = resolveAcademicDay(
          date,
          snap.calendarOverrides,
          snap.settings.respectAcademicCalendar,
        );
        const sessions = resolveSessionsForDate(
          date,
          snap.subjects,
          snap.overrides,
          snap.attendance,
          snap.calendarOverrides,
          snap.settings.respectAcademicCalendar,
        );
        return jsonResult({
          date,
          academicDay,
          sessions: sessions.map(formatSessionSummary),
        });
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  server.tool(
    "get_week_schedule",
    "Get the full week timetable (Mon-Fri, plus Sat/Sun if extra classes are scheduled) containing the given date (defaults to current week).",
    {
      dateInWeek: ISO_DATE.optional().describe("Any date (YYYY-MM-DD) inside the desired week. Defaults to today."),
    },
    async ({ dateInWeek }) => {
      try {
        const snap = await store.ensureFresh();
        const mondayIso = getMondayOfWeek(dateInWeek ?? todayIsoIst());
        const week = resolveWeekSessions(
          mondayIso,
          snap.subjects,
          snap.overrides,
          snap.attendance,
          snap.calendarOverrides,
          snap.settings.respectAcademicCalendar,
        );
        return jsonResult({
          mondayIso: week.mondayIso,
          includeSaturday: week.includeSaturday,
          includeSunday: week.includeSunday,
          days: week.days.map((d) => ({
            day: d.day,
            date: d.date,
            academicDay: d.academicDay,
            sessions: d.sessions.map(formatSessionSummary),
          })),
        });
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  server.tool(
    "get_standard_timetable",
    "Get the student's recurring NITC Slot System 1 weekly grid (Mon-Fri, P1-P10) based on enrolled subjects.",
    {},
    async () => {
      try {
        const snap = await store.ensureFresh();
        const cells = buildStandardTimetable(snap.subjects).map((c) => ({
          day: c.day,
          periodId: c.periodId,
          spanPeriods: c.spanPeriods,
          time: getPeriodTimeRange(c.periodId, c.spanPeriods),
          slotCode: c.slotCode,
          subjectId: c.subject.id,
          subjectName: c.subject.name,
          shortLabel: getShortSubjectLabel(c.subject.name),
          effectiveFrom: c.effectiveFrom,
        }));
        return jsonResult({
          semesterName: snap.settings.semesterName,
          subjectCount: snap.subjects.length,
          cells,
        });
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  server.tool(
    "list_nitc_slots",
    "List all 29 official NIT Calicut Slot System 1 slot codes (A1-E1, A1+-F+, F/G/H, P1-T1, PA1-TB1), their periods, timings, and the standard 5x9 slot matrix.",
    {
      category: z
        .enum(["CORE", "PLUS", "ELECTIVE", "LAB", "EVENING"])
        .optional()
        .describe("Optional filter by slot category."),
    },
    async ({ category }) => {
      const slots = category
        ? SLOT_SYSTEM_1.filter((s) => s.category === category)
        : SLOT_SYSTEM_1;
      return jsonResult({
        periods: ALL_PERIODS,
        slots,
        matrix: STANDARD_MATRIX_SLOT_LABELS,
      });
    },
  );

  // ────────────────────────── COURSES / SUBJECTS ──────────────────────────

  server.tool(
    "list_subjects",
    "List all enrolled courses with their NITC slots, instructor, target attendance, and current attendance stats.",
    {},
    async () => {
      try {
        const snap = await store.ensureFresh();
        const items = snap.subjects.map((s) => {
          const stats = computeSubjectAttendance(
            s,
            snap.attendance,
            snap.overrides,
            snap.settings.targetAttendance,
            snap.calendarOverrides,
            snap.settings.respectAcademicCalendar,
          );
          return {
            ...s,
            shortLabel: getShortSubjectLabel(s.name),
            attendance: stats,
          };
        });
        return jsonResult({ count: items.length, subjects: items });
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  server.tool(
    "add_subject",
    "Enroll a new course mapped to official NITC Slot System 1 slots (e.g. ['A1', 'A1+'] or ['P1']). Detects cross-subject & self slot clashes and syncs live to SlotOne Android.",
    {
      name: z.string().min(1).max(80).describe("Course name (e.g. 'Operating Systems')"),
      slots: z.array(z.string()).min(1).max(8).describe("NITC Slot 1 codes (e.g. ['A1', 'A1+'])"),
      instructor: z.string().max(80).optional().describe("Faculty/instructor name"),
      color: COLOR_ENUM.optional().describe("Tile color (COBALT, INDIGO, EMERALD, ORANGE, AMBER, ROSE, TEAL, SLATE)"),
      targetAttendance: z.number().int().min(1).max(100).optional().describe("Target attendance % (default 80)"),
      slotEffectiveFrom: z
        .record(z.string(), ISO_DATE)
        .optional()
        .describe("Optional map of slotCode -> YYYY-MM-DD start date"),
      allowConflicts: z.boolean().optional().describe("Set true to save even if a slot conflict exists"),
    },
    async (args) => {
      try {
        const res = await store.addOrUpdateSubject({
          name: args.name,
          slots: args.slots,
          instructor: args.instructor,
          color: args.color as SubjectColorId | undefined,
          targetAttendance: args.targetAttendance,
          slotEffectiveFrom: args.slotEffectiveFrom,
          allowConflicts: args.allowConflicts,
        });
        return jsonResult(res);
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  server.tool(
    "update_subject",
    "Update an existing course's name, instructor, slots, per-slot effective dates, color, or attendance target. Automatically handles Extra-to-Regular week transitions and syncs live to Android.",
    {
      subjectIdOrName: z.string().min(1).describe("Subject ID or name"),
      name: z.string().min(1).max(80).optional(),
      slots: z.array(z.string()).min(1).max(8).optional(),
      instructor: z.string().max(80).optional(),
      color: COLOR_ENUM.optional(),
      targetAttendance: z.number().int().min(1).max(100).optional(),
      slotEffectiveFrom: z.record(z.string(), ISO_DATE).optional(),
      allowConflicts: z.boolean().optional(),
    },
    async (args) => {
      try {
        await store.ensureFresh();
        const existing = store.findSubject(args.subjectIdOrName);
        if (!existing) throw new Error(`Subject not found: ${args.subjectIdOrName}`);
        const res = await store.addOrUpdateSubject({
          id: existing.id,
          name: args.name ?? existing.name,
          slots: args.slots ?? existing.slots,
          instructor: args.instructor ?? existing.instructor,
          color: (args.color as SubjectColorId | undefined) ?? existing.color,
          targetAttendance: args.targetAttendance ?? existing.targetAttendance,
          slotEffectiveFrom: args.slotEffectiveFrom ?? existing.slotEffectiveFrom,
          allowConflicts: args.allowConflicts,
        });
        return jsonResult(res);
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  server.tool(
    "delete_subject",
    "Delete a course and its associated overrides and attendance records (syncs live to Android).",
    {
      subjectIdOrName: z.string().min(1).describe("Subject ID or name"),
    },
    async ({ subjectIdOrName }) => {
      try {
        return jsonResult(await store.deleteSubject(subjectIdOrName));
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  // ────────────────────────── CLASS OVERRIDES ──────────────────────────

  server.tool(
    "cancel_class",
    "Mark a regular scheduled class as canceled on a specific date and period (syncs live to Android).",
    {
      subjectIdOrName: z.string().min(1).describe("Subject ID or name"),
      date: ISO_DATE.describe("Date of class (YYYY-MM-DD)"),
      periodId: PERIOD_ENUM.describe("Period ID (P1=08:00, P2=09:00, P3=10:00, P4=11:00, P5=12:00, P7=14:00, P8=15:00, P9=16:00, P10=17:00)"),
      reason: z.string().max(160).optional().describe("Optional reason (e.g. 'Prof on leave')"),
    },
    async (args) => {
      try {
        return jsonResult(
          await store.cancelClass({
            subjectIdOrName: args.subjectIdOrName,
            date: args.date,
            periodId: args.periodId as PeriodId,
            reason: args.reason,
          }),
        );
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  server.tool(
    "restore_class",
    "Restore a previously canceled class back onto the timetable (syncs live to Android).",
    {
      overrideId: z.string().optional().describe("Cancel override ID (from get_day_schedule or list_overrides)"),
      subjectIdOrName: z.string().optional().describe("Subject ID or name (if overrideId omitted)"),
      date: ISO_DATE.optional().describe("Date of canceled class (if overrideId omitted)"),
      periodId: PERIOD_ENUM.optional().describe("Period of canceled class (if overrideId omitted)"),
    },
    async (args) => {
      try {
        return jsonResult(
          await store.restoreClass({
            overrideId: args.overrideId,
            subjectIdOrName: args.subjectIdOrName,
            date: args.date,
            periodId: args.periodId as PeriodId | undefined,
          }),
        );
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  server.tool(
    "add_extra_class",
    "Schedule an extra class for a course on any date and period (including weekends or holidays). Checks for duplicate classes and 3-hour lab overlaps; syncs live to Android.",
    {
      subjectIdOrName: z.string().min(1).describe("Subject ID or name"),
      date: ISO_DATE.describe("Date (YYYY-MM-DD)"),
      periodId: PERIOD_ENUM.describe("Period ID (P1..P5, P7..P10)"),
      reason: z.string().max(160).optional().describe("Optional note/reason"),
      allowOverlap: z.boolean().optional().describe("Set true to schedule despite overlapping another subject"),
    },
    async (args) => {
      try {
        return jsonResult(
          await store.addExtraClass({
            subjectIdOrName: args.subjectIdOrName,
            date: args.date,
            periodId: args.periodId as PeriodId,
            reason: args.reason,
            allowOverlap: args.allowOverlap,
          }),
        );
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  server.tool(
    "delete_extra_class",
    "Delete a scheduled extra class by its override ID (syncs live to Android).",
    {
      overrideId: z.string().min(1).describe("Extra class override ID"),
    },
    async ({ overrideId }) => {
      try {
        return jsonResult(await store.deleteExtraClass(overrideId));
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  server.tool(
    "list_overrides",
    "List canceled classes and extra classes, optionally filtered by type, subject, or upcoming dates.",
    {
      type: z.enum(["CANCEL", "EXTRA"]).optional(),
      subjectIdOrName: z.string().optional(),
      upcomingOnly: z.boolean().optional(),
    },
    async ({ type, subjectIdOrName, upcomingOnly }) => {
      try {
        const snap = await store.ensureFresh();
        const sub = subjectIdOrName ? store.findSubject(subjectIdOrName) : undefined;
        const today = todayIsoIst();
        const subjectMap = new Map(snap.subjects.map((s) => [s.id, s.name]));

        const list = snap.overrides
          .filter((o) => (!type || o.type === type))
          .filter((o) => (!sub || o.subjectId === sub.id))
          .filter((o) => {
            if (!upcomingOnly) return true;
            const d = o.type === "CANCEL" ? o.originalDate : o.newDate;
            return d >= today;
          })
          .map((o) => ({
            ...o,
            subjectName: subjectMap.get(o.subjectId) ?? o.subjectId,
          }));
        return jsonResult({ count: list.length, overrides: list });
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  // ────────────────────────── ATTENDANCE ──────────────────────────

  server.tool(
    "get_attendance_summary",
    "Get overall and per-subject attendance percentages, conducted/present/absent/not_taken/canceled counts, health status (SAFE/BORDERLINE/SHORTAGE/NO_DATA), exact safe bunk margin (canMiss), and recovery streak (mustAttend).",
    {
      subjectIdOrName: z.string().optional().describe("Optional subject ID or name to inspect a single course"),
    },
    async ({ subjectIdOrName }) => {
      try {
        const snap = await store.ensureFresh();
        if (subjectIdOrName) {
          const sub = store.findSubject(subjectIdOrName);
          if (!sub) throw new Error(`Subject not found: ${subjectIdOrName}`);
          return jsonResult(
            computeSubjectAttendance(
              sub,
              snap.attendance,
              snap.overrides,
              snap.settings.targetAttendance,
              snap.calendarOverrides,
              snap.settings.respectAcademicCalendar,
            ),
          );
        }
        return jsonResult(
          computeOverallAttendance(
            snap.subjects,
            snap.attendance,
            snap.overrides,
            snap.settings.targetAttendance,
            snap.calendarOverrides,
            snap.settings.respectAcademicCalendar,
          ),
        );
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  server.tool(
    "mark_attendance",
    "Mark attendance (PRESENT, ABSENT, NOT_TAKEN, or CANCELED) for a class on a given date and period. Syncs live to SlotOne Android.",
    {
      subjectIdOrName: z.string().min(1).describe("Subject ID or name"),
      date: ISO_DATE.optional().describe("Date (YYYY-MM-DD). Defaults to today."),
      periodId: PERIOD_ENUM.describe("Period ID (P1..P5, P7..P10)"),
      status: ATTENDANCE_STATUS_ENUM.describe("PRESENT, ABSENT, NOT_TAKEN, or CANCELED"),
      note: z.string().max(160).optional().describe("Optional short note"),
    },
    async (args) => {
      try {
        return jsonResult(
          await store.markAttendance({
            subjectIdOrName: args.subjectIdOrName,
            date: args.date ?? todayIsoIst(),
            periodId: args.periodId as PeriodId,
            status: args.status as AttendanceStatus,
            note: args.note,
          }),
        );
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  server.tool(
    "clear_attendance",
    "Clear/remove an attendance record by recordId or (subject + date + period). Syncs live to Android.",
    {
      recordId: z.string().optional(),
      subjectIdOrName: z.string().optional(),
      date: ISO_DATE.optional(),
      periodId: PERIOD_ENUM.optional(),
    },
    async (args) => {
      try {
        return jsonResult(
          await store.clearAttendance({
            recordId: args.recordId,
            subjectIdOrName: args.subjectIdOrName,
            date: args.date,
            periodId: args.periodId as PeriodId | undefined,
          }),
        );
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  server.tool(
    "get_attendance_log",
    "View attendance history filtered by subject, status, or date range.",
    {
      subjectIdOrName: z.string().optional(),
      status: ATTENDANCE_STATUS_ENUM.optional(),
      fromDate: ISO_DATE.optional(),
      toDate: ISO_DATE.optional(),
      limit: z.number().int().min(1).max(200).optional(),
    },
    async ({ subjectIdOrName, status, fromDate, toDate, limit }) => {
      try {
        const snap = await store.ensureFresh();
        const sub = subjectIdOrName ? store.findSubject(subjectIdOrName) : undefined;
        const subjectMap = new Map(snap.subjects.map((s) => [s.id, s.name]));

        const records = snap.attendance
          .filter((r) => (!sub || r.subjectId === sub.id))
          .filter((r) => (!status || r.status === status))
          .filter((r) => (!fromDate || r.date >= fromDate))
          .filter((r) => (!toDate || r.date <= toDate))
          .sort((a, b) => b.date.localeCompare(a.date) || PERIOD_MAP[b.periodId].index - PERIOD_MAP[a.periodId].index)
          .slice(0, limit ?? 50)
          .map((r) => ({
            ...r,
            subjectName: subjectMap.get(r.subjectId) ?? r.subjectId,
            time: PERIOD_MAP[r.periodId].label,
          }));

        return jsonResult({ count: records.length, records });
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  server.tool(
    "simulate_attendance",
    "What-if bunk calculator: see how missing or attending upcoming classes affects a subject's attendance percentage and safe margin.",
    {
      subjectIdOrName: z.string().min(1).describe("Subject ID or name"),
      addPresent: z.number().int().min(0).max(100).optional().default(0),
      addAbsent: z.number().int().min(0).max(100).optional().default(0),
    },
    async ({ subjectIdOrName, addPresent, addAbsent }) => {
      try {
        const snap = await store.ensureFresh();
        const sub = store.findSubject(subjectIdOrName);
        if (!sub) throw new Error(`Subject not found: ${subjectIdOrName}`);
        const current = computeSubjectAttendance(
          sub,
          snap.attendance,
          snap.overrides,
          snap.settings.targetAttendance,
          snap.calendarOverrides,
          snap.settings.respectAcademicCalendar,
        );
        const newPresent = current.present + addPresent;
        const newAbsent = current.absent + addAbsent;
        const newConducted = newPresent + newAbsent;
        const targetRatio = current.target / 100;
        const newPercentage =
          newConducted > 0 ? Math.round((newPresent / newConducted) * 1000) / 10 : null;
        let canMiss = 0;
        let mustAttend = 0;
        if (newConducted > 0) {
          if (newPresent / newConducted >= targetRatio) {
            canMiss = Math.max(0, Math.floor(newPresent / targetRatio - newConducted + 1e-9));
          } else {
            mustAttend =
              targetRatio >= 1
                ? 999
                : Math.max(
                    1,
                    Math.ceil((targetRatio * newConducted - newPresent) / (1 - targetRatio) - 1e-9),
                  );
          }
        }
        return jsonResult({
          subjectName: sub.name,
          target: current.target,
          before: {
            present: current.present,
            absent: current.absent,
            conducted: current.conducted,
            percentage: current.percentage,
            health: current.health,
            canMiss: current.canMiss,
            mustAttend: current.mustAttend,
          },
          simulation: { addPresent, addAbsent },
          after: {
            present: newPresent,
            absent: newAbsent,
            conducted: newConducted,
            percentage: newPercentage,
            meetsTarget: newPercentage !== null ? newPercentage >= current.target : true,
            canMiss,
            mustAttend,
          },
        });
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  // ────────────────────────── ACADEMIC CALENDAR ──────────────────────────

  server.tool(
    "get_academic_calendar",
    "Query the official NITC Winter Semester 2026–27 Academic Calendar: check any date (instructional day 1..65, holidays, Mid/End-Sem, Ragam, Friday-TT swaps), upcoming events, or all 20 official milestones.",
    {
      date: ISO_DATE.optional().describe("Specific YYYY-MM-DD date to inspect"),
      upcomingFrom: ISO_DATE.optional().describe("List upcoming highlights starting from this date (default today)"),
      upcomingLimit: z.number().int().min(1).max(30).optional().default(8),
      includeAllMilestones: z.boolean().optional().default(false),
    },
    async ({ date, upcomingFrom, upcomingLimit, includeAllMilestones }) => {
      try {
        const snap = await store.ensureFresh();
        const refDate = date ?? upcomingFrom ?? todayIsoIst();
        return jsonResult({
          respectAcademicCalendar: snap.settings.respectAcademicCalendar,
          dayInfo: resolveAcademicDay(
            refDate,
            snap.calendarOverrides,
            snap.settings.respectAcademicCalendar,
          ),
          upcomingHighlights: findUpcomingHighlights(
            upcomingFrom ?? todayIsoIst(),
            snap.calendarOverrides,
            upcomingLimit,
          ),
          customOverrides: snap.calendarOverrides,
          ...(includeAllMilestones ? { officialMilestones: OFFICIAL_MILESTONES } : {}),
        });
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  server.tool(
    "set_calendar_override",
    "Override a date on the NITC Academic Calendar (e.g., sudden rain holiday, moon-sighting holiday shift, or custom weekday timetable swap).",
    {
      date: ISO_DATE.describe("Date (YYYY-MM-DD)"),
      kind: ACADEMIC_KIND_ENUM.describe("HOLIDAY, INSTRUCTIONAL, MID_SEM, END_SEM, FEST, BUFFER, etc."),
      title: z.string().min(1).max(80).describe("Event title (e.g. 'Rain Holiday' or 'Follows Friday TT')"),
      followsWeekday: WEEKDAY_ENUM.optional().describe("For INSTRUCTIONAL overrides, which weekday's slots to follow"),
      note: z.string().max(160).optional(),
    },
    async (args) => {
      try {
        const saved = store.setCalendarOverride({
          date: args.date,
          kind: args.kind as AcademicDayKind,
          title: args.title,
          followsWeekday: (args.followsWeekday as WeekdayKey | undefined) ?? null,
          note: args.note,
        });
        return jsonResult({ saved: true, override: saved });
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  server.tool(
    "remove_calendar_override",
    "Revert a custom calendar override back to the official NITC Winter 2026–27 calendar.",
    {
      date: ISO_DATE.describe("Date (YYYY-MM-DD) to revert"),
    },
    async ({ date }) => {
      try {
        return jsonResult(store.removeCalendarOverride(date));
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  // ────────────────────────── TASKS & DEADLINES ──────────────────────────

  server.tool(
    "list_tasks",
    "List student tasks & deadlines grouped or filtered by status (all, pending, overdue, today, upcoming, anytime, completed), course, or category.",
    {
      filter: z
        .enum(["all", "pending", "overdue", "today", "upcoming", "anytime", "completed"])
        .optional()
        .default("pending"),
      subjectIdOrName: z.string().optional(),
      category: TASK_CATEGORY_ENUM.optional(),
    },
    async ({ filter, subjectIdOrName, category }) => {
      try {
        const snap = await store.ensureFresh();
        const today = todayIsoIst();
        const sub = subjectIdOrName ? store.findSubject(subjectIdOrName) : undefined;
        const subjectMap = new Map(snap.subjects.map((s) => [s.id, s.name]));

        const filtered = snap.tasks
          .filter((t) => (!sub || t.subjectId === sub.id))
          .filter((t) => (!category || t.category === category))
          .filter((t) => {
            switch (filter) {
              case "all": return true;
              case "pending": return !t.completed;
              case "completed": return t.completed;
              case "overdue": return !t.completed && Boolean(t.dueDate && t.dueDate < today);
              case "today": return !t.completed && t.dueDate === today;
              case "upcoming": return !t.completed && Boolean(t.dueDate && t.dueDate >= today);
              case "anytime": return !t.completed && !t.dueDate;
            }
          })
          .map((t) => ({
            ...t,
            subjectName: t.subjectId ? subjectMap.get(t.subjectId) ?? null : null,
          }));

        return jsonResult({ today, filter, count: filtered.length, tasks: filtered });
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  server.tool(
    "add_task",
    "Add a new task or deadline (with optional dueDate, dueTime, course tag, category, and priority).",
    {
      title: z.string().min(1).max(160),
      notes: z.string().max(600).optional(),
      dueDate: ISO_DATE.optional().describe("Optional due date YYYY-MM-DD (omit for Anytime task)"),
      dueTime: z.string().regex(/^\d{2}:\d{2}$/, "Expected HH:MM 24h time").optional(),
      subjectIdOrName: z.string().optional().describe("Optional course to tag"),
      category: TASK_CATEGORY_ENUM.optional().default("GENERAL"),
      priority: TASK_PRIORITY_ENUM.optional().default("NORMAL"),
    },
    async (args) => {
      try {
        await store.ensureFresh();
        const task = store.addTask({
          title: args.title,
          notes: args.notes,
          dueDate: args.dueDate ?? null,
          dueTime: args.dueTime ?? null,
          subjectIdOrName: args.subjectIdOrName ?? null,
          category: args.category as TaskCategory,
          priority: args.priority as TaskPriority,
        });
        return jsonResult({ added: true, task });
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  server.tool(
    "update_task",
    "Edit a task's title, notes, due date/time, course, category, priority, or completion state.",
    {
      taskId: z.string().min(1),
      title: z.string().min(1).max(160).optional(),
      notes: z.string().max(600).optional(),
      dueDate: ISO_DATE.nullable().optional(),
      dueTime: z.string().regex(/^\d{2}:\d{2}$/).nullable().optional(),
      subjectIdOrName: z.string().nullable().optional(),
      category: TASK_CATEGORY_ENUM.optional(),
      priority: TASK_PRIORITY_ENUM.optional(),
      completed: z.boolean().optional(),
    },
    async (args) => {
      try {
        await store.ensureFresh();
        const task = store.updateTask(args.taskId, {
          title: args.title,
          notes: args.notes,
          dueDate: args.dueDate,
          dueTime: args.dueTime,
          subjectIdOrName: args.subjectIdOrName,
          category: args.category as TaskCategory | undefined,
          priority: args.priority as TaskPriority | undefined,
          completed: args.completed,
        });
        return jsonResult({ updated: true, task });
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  server.tool(
    "delete_task",
    "Delete a task by its ID.",
    {
      taskId: z.string().min(1),
    },
    async ({ taskId }) => {
      try {
        return jsonResult({ deleted: true, task: store.deleteTask(taskId) });
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  // ────────────────────────── FRIENDS & QR ──────────────────────────

  server.tool(
    "list_friends",
    "List saved friends, refresh any live shared timetables from Firebase, and show who is currently In Class vs Free Now (IST).",
    {},
    async () => {
      try {
        await store.ensureFresh();
        await store.refreshLiveFriends();
        const snap = store.getCachedSnapshot();
        const today = todayIsoIst();
        const nowMin = currentMinutesIst();

        const friends = snap.friends.map((f) => {
          const fSessions = resolveSessionsForDate(
            today,
            friendToSubjects(f),
            friendToOverrides(f),
            [],
            friendToCalendarOverrides(f),
            f.schedule?.respectCalendar ?? true,
          );
          const { currentClass, nextClass } = findLiveAndNextClass(fSessions, nowMin);
          return {
            id: f.id,
            name: f.name,
            note: f.note,
            isLiveLinked: Boolean(f.shareKey),
            courseCount: f.courses.length,
            statusNow: currentClass ? "IN_CLASS" : "FREE_NOW",
            currentClass,
            nextClass,
            courses: f.courses,
          };
        });
        return jsonResult({ count: friends.length, friends });
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  server.tool(
    "add_friend_from_qr",
    "Import a friend's NITC timetable from their SlotOne share link (slotone://friend/v1?d=...).",
    {
      qrLink: z.string().min(1).describe("SlotOne friend QR payload (slotone://friend/v1?d=...)"),
    },
    async ({ qrLink }) => {
      try {
        const friend = await store.addFriendFromQr(qrLink);
        return jsonResult({ added: true, friend });
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  server.tool(
    "remove_friend",
    "Remove a friend by ID or name.",
    {
      friendIdOrName: z.string().min(1),
    },
    async ({ friendIdOrName }) => {
      try {
        return jsonResult({ removed: true, friend: store.removeFriend(friendIdOrName) });
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  server.tool(
    "find_free_together",
    "Find common free periods between you and a friend on any date (defaults to today).",
    {
      friendIdOrName: z.string().min(1).describe("Friend ID or name"),
      date: ISO_DATE.optional().describe("Date (YYYY-MM-DD). Defaults to today."),
    },
    async ({ friendIdOrName, date }) => {
      try {
        const snap = await store.ensureFresh();
        await store.refreshLiveFriends();
        const targetDate = date ?? todayIsoIst();
        const q = friendIdOrName.trim().toLowerCase();
        const friend = snap.friends.find(
          (f) => f.id === friendIdOrName.trim() || f.name.toLowerCase() === q || f.name.toLowerCase().includes(q),
        );
        if (!friend) throw new Error(`Friend not found: ${friendIdOrName}`);

        const mySessions = resolveSessionsForDate(
          targetDate,
          snap.subjects,
          snap.overrides,
          snap.attendance,
          snap.calendarOverrides,
          snap.settings.respectAcademicCalendar,
        );
        const friendSessions = resolveSessionsForDate(
          targetDate,
          friendToSubjects(friend),
          friendToOverrides(friend),
          [],
          friendToCalendarOverrides(friend),
          friend.schedule?.respectCalendar ?? true,
        );

        const myBusy = getBusyPeriodsForDate(mySessions);
        const friendBusy = getBusyPeriodsForDate(friendSessions);
        const freeTogether = ALL_PERIODS.filter(
          (p) => !myBusy.has(p.id) && !friendBusy.has(p.id),
        ).map((p) => ({ periodId: p.id, time: p.label }));

        return jsonResult({
          date: targetDate,
          friendName: friend.name,
          freeTogether,
          myClasses: mySessions.filter((s) => s.state !== "CANCELED").map(formatSessionSummary),
          friendClasses: friendSessions.filter((s) => s.state !== "CANCELED").map(formatSessionSummary),
        });
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  server.tool(
    "export_my_qr",
    "Generate a compact SlotOne share link (slotone://friend/v1?d=...) for your current courses that friends can scan or paste in SlotOne Android.",
    {
      displayName: z.string().min(1).max(40).describe("Your display name"),
      note: z.string().max(40).optional().describe("Optional branch/batch tag (e.g. 'CSE S6')"),
    },
    async ({ displayName, note }) => {
      try {
        const snap = await store.ensureFresh();
        const qrLink = encodeMySchedule({
          myId: store.firebase.getStatus().uid ?? undefined,
          displayName,
          note,
          subjects: snap.subjects,
        });
        return jsonResult({ qrLink, courseCount: snap.subjects.length });
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  // ────────────────────────── SETTINGS & SYNC ──────────────────────────

  server.tool(
    "get_settings",
    "Get current SlotOne workspace settings (target attendance %, semester name, academic calendar mode).",
    {},
    async () => {
      try {
        const snap = await store.ensureFresh();
        return jsonResult(snap.settings);
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  server.tool(
    "update_settings",
    "Update target attendance percentage, semester name, or whether the NITC Academic Calendar is active.",
    {
      targetAttendance: z.number().int().min(1).max(100).optional(),
      semesterName: z.string().min(1).max(60).optional(),
      respectAcademicCalendar: z.boolean().optional(),
    },
    async (args) => {
      try {
        return jsonResult(await store.updateSettings(args));
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  server.tool(
    "get_sync_status",
    "Check whether SlotOne MCP is connected to your live Firebase account (syncing with your Android phone) and optionally force an immediate cloud refresh.",
    {
      forceSync: z.boolean().optional().default(false),
    },
    async ({ forceSync }) => {
      try {
        if (forceSync) await store.ensureFresh(true);
        return jsonResult(store.getSyncStatus());
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  return server;
}
