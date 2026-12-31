import { McpServer } from "@modelcontextprotocol/sdk/server/mcp.js";
import type { ToolAnnotations } from "@modelcontextprotocol/sdk/types.js";
import { z } from "zod";
import {
  getBusStopsInfo,
  getBusTimings,
  getCraveboxStock,
  getLaundryStatus,
  getMessAlternatives,
  getMessCaterers,
  getMessCodesInfo,
  getMessFlags,
  getMessMenu,
  getNextBuses,
  listCraveboxMachines,
  searchMessDishes,
} from "./campusTools.js";
import { encodeMySchedule } from "./friendQrCodec.js";
import {
  PROMPT_COUNT,
  registerSlotOnePrompts,
} from "./mcpPrompts.js";
import {
  RESOURCE_TEMPLATE_COUNT,
  STATIC_RESOURCE_COUNT,
  registerSlotOneResources,
} from "./mcpResources.js";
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
  addDaysIso,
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
  bucketTasks,
  buildStandardTimetable,
  computeDaySummary,
  computeOverallAttendance,
  computeSubjectAttendance,
  computeWeeklyLoad,
  currentMinutesIst,
  findLiveAndNextClass,
  formatSessionSummary,
  friendToCalendarOverrides,
  friendToOverrides,
  friendToSubjects,
  getBusyPeriodsForDate,
  getMondayOfWeek,
  isValidIsoDate,
  resolveSessionsForDate,
  resolveWeekSessions,
  todayIsoIst,
} from "./timetableEngine.js";
import { SERVER_NAME, SERVER_VERSION } from "./version.js";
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
const ISO_DATE = z
  .string()
  .regex(/^\d{4}-\d{2}-\d{2}$/, "Expected YYYY-MM-DD date")
  .refine(isValidIsoDate, "Expected a valid calendar date (YYYY-MM-DD)");

const READ_LOCAL: ToolAnnotations = {
  readOnlyHint: true,
  destructiveHint: false,
  idempotentHint: true,
  openWorldHint: false,
};

const READ_LIVE: ToolAnnotations = {
  readOnlyHint: true,
  destructiveHint: false,
  idempotentHint: true,
  openWorldHint: true,
};

const WRITE_CREATE: ToolAnnotations = {
  readOnlyHint: false,
  destructiveHint: false,
  idempotentHint: false,
  openWorldHint: false,
};

const WRITE_IDEMPOTENT: ToolAnnotations = {
  readOnlyHint: false,
  destructiveHint: false,
  idempotentHint: true,
  openWorldHint: false,
};

const WRITE_DESTRUCTIVE: ToolAnnotations = {
  readOnlyHint: false,
  destructiveHint: true,
  idempotentHint: true,
  openWorldHint: false,
};

const SERVER_INSTRUCTIONS = [
  "SlotOne MCP Server manages a student's NIT Calicut (NITC) academic and campus life in Asia/Kolkata (IST).",
  "- Schedule uses NITC Slot System 1 (P1-P5: 08:00-12:50, Lunch: 12:50-14:00, P7-P10: 14:00-17:50) and the official Winter 2026-27 Academic Calendar (65 instructional days, holidays, Mid/End-Sem, Ragam '27, and automatic Friday-timetable swaps on 2027-03-29 and 2027-04-20).",
  "- Subjects, class cancellations/extras, attendance records, and core settings sync live with the SlotOne Android app via Firebase Firestore when connected.",
  "- Tasks, friends, custom calendar overrides, and campus preferences are stored persistently on this server.",
  "- Campus tools provide NITC shuttle bus timings (weekday), hostel mess menus (all 17 mess codes with per-mess rotations, Pure Veg cycles, and live flags/caterers), live campus laundry washer/dryer availability, and Cravebox hostel vending stock.",
  "- Tip: For quick daily queries call `get_today_overview`. For marking an entire day's attendance in one step, use `mark_day_attendance`. `periodId` is optional on single-class attendance/cancel/restore operations when the subject only meets once that day.",
].join("\n");

export const SLOTONE_TOOL_COUNT = 46;

export const SLOTONE_CAPABILITIES = {
  tools: SLOTONE_TOOL_COUNT,
  resources: STATIC_RESOURCE_COUNT,
  resourceTemplates: RESOURCE_TEMPLATE_COUNT,
  prompts: PROMPT_COUNT,
} as const;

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
  const server = new McpServer(
    {
      name: SERVER_NAME,
      version: SERVER_VERSION,
    },
    {
      instructions: SERVER_INSTRUCTIONS,
    },
  );

  // ────────────────────────── SCHEDULE & TODAY ──────────────────────────

  server.registerTool(
    "get_today_overview",
    {
      title: "Today's Overview",
      description:
        "Get today's full NITC SlotOne briefing (Asia/Kolkata IST): academic day status, summary stats, happening-now / up-next class, all classes today with attendance state, and tasks due today or overdue.",
      inputSchema: {},
      annotations: READ_LOCAL,
    },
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
        const buckets = bucketTasks(snap.tasks, today);

        return jsonResult({
          date: today,
          timezone: "Asia/Kolkata",
          academicDay,
          summary: computeDaySummary(today, sessions, snap.tasks),
          currentClass,
          nextClass,
          sessions: sessions.map(formatSessionSummary),
          dueTodayTasks: buckets.today,
          overdueTasks: buckets.overdue,
          firebaseConnected: store.firebase.isConfigured(),
        });
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  server.registerTool(
    "get_day_schedule",
    {
      title: "Day Schedule",
      description:
        "Get the resolved NITC class schedule and summary stats for any date (YYYY-MM-DD), honoring holidays, exams, Ragam, Friday-timetable swaps, canceled classes, and extra classes.",
      inputSchema: {
        date: ISO_DATE.describe("Target date in YYYY-MM-DD format"),
      },
      annotations: READ_LOCAL,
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
          summary: computeDaySummary(date, sessions, snap.tasks),
          sessions: sessions.map(formatSessionSummary),
        });
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  server.registerTool(
    "get_week_schedule",
    {
      title: "Week Schedule & Load Insights",
      description:
        "Get the full week timetable (Mon-Fri, plus Sat/Sun if extra classes are scheduled) containing the given date (defaults to current week), including weekly load insights (hours, labs, busiest day, tasks due).",
      inputSchema: {
        dateInWeek: ISO_DATE.optional().describe(
          "Any date (YYYY-MM-DD) inside the desired week. Defaults to today.",
        ),
      },
      annotations: READ_LOCAL,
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
          loadInsights: computeWeeklyLoad(week, snap.tasks),
          days: week.days.map((d) => ({
            day: d.day,
            date: d.date,
            academicDay: d.academicDay,
            summary: computeDaySummary(d.date, d.sessions, snap.tasks),
            sessions: d.sessions.map(formatSessionSummary),
          })),
        });
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  server.registerTool(
    "get_standard_timetable",
    {
      title: "Standard NITC Slot 1 Timetable",
      description:
        "Get the student's recurring NITC Slot System 1 weekly grid (Mon-Fri, P1-P10) based on enrolled subjects.",
      inputSchema: {},
      annotations: READ_LOCAL,
    },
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

  server.registerTool(
    "list_nitc_slots",
    {
      title: "List NITC Slot System 1 Codes",
      description:
        "List all 29 official NIT Calicut Slot System 1 slot codes (A1-E1, A1+-F+, F/G/H, P1-T1, PA1-TB1), their periods, timings, and the standard 5x9 slot matrix.",
      inputSchema: {
        category: z
          .enum(["CORE", "PLUS", "ELECTIVE", "LAB", "EVENING"])
          .optional()
          .describe("Optional filter by slot category."),
      },
      annotations: READ_LOCAL,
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

  server.registerTool(
    "list_subjects",
    {
      title: "List Enrolled Courses",
      description:
        "List all enrolled courses with their NITC slots, instructor, target attendance, and current attendance stats.",
      inputSchema: {},
      annotations: READ_LOCAL,
    },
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

  server.registerTool(
    "add_subject",
    {
      title: "Add Course",
      description:
        "Enroll a new course mapped to official NITC Slot System 1 slots (e.g. ['A1', 'A1+'] or ['P1']). Detects cross-subject & self slot clashes and syncs live to SlotOne Android.",
      inputSchema: {
        name: z.string().min(1).max(80).describe("Course name (e.g. 'Operating Systems')"),
        slots: z.array(z.string()).min(1).max(8).describe("NITC Slot 1 codes (e.g. ['A1', 'A1+'])"),
        instructor: z.string().max(80).optional().describe("Faculty/instructor name"),
        color: COLOR_ENUM.optional().describe(
          "Tile color (COBALT, INDIGO, EMERALD, ORANGE, AMBER, ROSE, TEAL, SLATE)",
        ),
        targetAttendance: z
          .number()
          .int()
          .min(1)
          .max(100)
          .optional()
          .describe("Target attendance % (default 80)"),
        slotEffectiveFrom: z
          .record(z.string(), ISO_DATE)
          .optional()
          .describe("Optional map of slotCode -> YYYY-MM-DD start date"),
        allowConflicts: z
          .boolean()
          .optional()
          .describe("Set true to save even if a slot conflict exists"),
      },
      annotations: WRITE_CREATE,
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

  server.registerTool(
    "update_subject",
    {
      title: "Update Course",
      description:
        "Update an existing course's name, instructor, slots, per-slot effective dates, color, or attendance target. Automatically handles Extra-to-Regular week transitions and syncs live to Android.",
      inputSchema: {
        subjectIdOrName: z.string().min(1).describe("Subject ID or name"),
        name: z.string().min(1).max(80).optional(),
        slots: z.array(z.string()).min(1).max(8).optional(),
        instructor: z.string().max(80).optional(),
        color: COLOR_ENUM.optional(),
        targetAttendance: z.number().int().min(1).max(100).optional(),
        slotEffectiveFrom: z.record(z.string(), ISO_DATE).optional(),
        allowConflicts: z.boolean().optional(),
      },
      annotations: WRITE_IDEMPOTENT,
    },
    async (args) => {
      try {
        await store.ensureFresh();
        const existing = store.requireSubject(args.subjectIdOrName);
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

  server.registerTool(
    "delete_subject",
    {
      title: "Delete Course",
      description:
        "Delete a course and its associated overrides and attendance records atomically (syncs live to Android).",
      inputSchema: {
        subjectIdOrName: z.string().min(1).describe("Subject ID or name"),
      },
      annotations: WRITE_DESTRUCTIVE,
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

  server.registerTool(
    "cancel_class",
    {
      title: "Cancel Class",
      description:
        "Mark a regular scheduled class as canceled on a specific date (and optional periodId, auto-detected if the course only meets once that day). Syncs live to Android.",
      inputSchema: {
        subjectIdOrName: z.string().min(1).describe("Subject ID or name"),
        date: ISO_DATE.optional().describe("Date of class (YYYY-MM-DD). Defaults to today."),
        periodId: PERIOD_ENUM.optional().describe(
          "Optional Period ID (P1..P5, P7..P10). Auto-detected when the course has a single scheduled class on that date.",
        ),
        reason: z.string().max(160).optional().describe("Optional reason (e.g. 'Prof on leave')"),
      },
      annotations: WRITE_IDEMPOTENT,
    },
    async (args) => {
      try {
        return jsonResult(
          await store.cancelClass({
            subjectIdOrName: args.subjectIdOrName,
            date: args.date ?? todayIsoIst(),
            periodId: args.periodId as PeriodId | undefined,
            reason: args.reason,
          }),
        );
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  server.registerTool(
    "restore_class",
    {
      title: "Restore Canceled Class",
      description:
        "Restore a previously canceled class back onto the timetable (syncs live to Android).",
      inputSchema: {
        overrideId: z
          .string()
          .optional()
          .describe("Cancel override ID (from get_day_schedule or list_overrides)"),
        subjectIdOrName: z.string().optional().describe("Subject ID or name (if overrideId omitted)"),
        date: ISO_DATE.optional().describe("Date of canceled class (if overrideId omitted)"),
        periodId: PERIOD_ENUM.optional().describe(
          "Period of canceled class (optional if unambiguous)",
        ),
      },
      annotations: WRITE_IDEMPOTENT,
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

  server.registerTool(
    "add_extra_class",
    {
      title: "Schedule Extra Class",
      description:
        "Schedule an extra class for a course on any date and period (including weekends or holidays). Checks for duplicate classes and 3-hour lab overlaps; syncs live to Android.",
      inputSchema: {
        subjectIdOrName: z.string().min(1).describe("Subject ID or name"),
        date: ISO_DATE.describe("Date (YYYY-MM-DD)"),
        periodId: PERIOD_ENUM.describe("Period ID (P1..P5, P7..P10)"),
        reason: z.string().max(160).optional().describe("Optional note/reason"),
        allowOverlap: z
          .boolean()
          .optional()
          .describe("Set true to schedule despite overlapping another subject"),
      },
      annotations: WRITE_CREATE,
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

  server.registerTool(
    "delete_extra_class",
    {
      title: "Delete Extra Class",
      description: "Delete a scheduled extra class by its override ID (syncs live to Android).",
      inputSchema: {
        overrideId: z.string().min(1).describe("Extra class override ID"),
      },
      annotations: WRITE_DESTRUCTIVE,
    },
    async ({ overrideId }) => {
      try {
        return jsonResult(await store.deleteExtraClass(overrideId));
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  server.registerTool(
    "list_overrides",
    {
      title: "List Schedule Overrides",
      description:
        "List canceled classes and extra classes, optionally filtered by type, subject, or upcoming dates.",
      inputSchema: {
        type: z.enum(["CANCEL", "EXTRA"]).optional(),
        subjectIdOrName: z.string().optional(),
        upcomingOnly: z.boolean().optional(),
      },
      annotations: READ_LOCAL,
    },
    async ({ type, subjectIdOrName, upcomingOnly }) => {
      try {
        const snap = await store.ensureFresh();
        const sub = subjectIdOrName ? store.requireSubject(subjectIdOrName) : undefined;
        const today = todayIsoIst();
        const subjectMap = new Map(snap.subjects.map((s) => [s.id, s.name]));

        const list = snap.overrides
          .filter((o) => !type || o.type === type)
          .filter((o) => !sub || o.subjectId === sub.id)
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

  server.registerTool(
    "get_attendance_summary",
    {
      title: "Attendance Summary & Margins",
      description:
        "Get overall and per-subject attendance percentages, conducted/present/absent/not_taken/canceled counts, health status (SAFE/BORDERLINE/SHORTAGE/NO_DATA), exact safe bunk margin (canMiss), and recovery streak (mustAttend).",
      inputSchema: {
        subjectIdOrName: z
          .string()
          .optional()
          .describe("Optional subject ID or name to inspect a single course"),
      },
      annotations: READ_LOCAL,
    },
    async ({ subjectIdOrName }) => {
      try {
        const snap = await store.ensureFresh();
        if (subjectIdOrName) {
          const sub = store.requireSubject(subjectIdOrName);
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

  server.registerTool(
    "mark_attendance",
    {
      title: "Mark Class Attendance",
      description:
        "Mark attendance (PRESENT, ABSENT, NOT_TAKEN, or CANCELED) for a class on a given date (defaults to today). periodId is optional when the course only meets once that day. Syncs live to SlotOne Android.",
      inputSchema: {
        subjectIdOrName: z.string().min(1).describe("Subject ID or name"),
        date: ISO_DATE.optional().describe("Date (YYYY-MM-DD). Defaults to today."),
        periodId: PERIOD_ENUM.optional().describe(
          "Optional Period ID (P1..P5, P7..P10). Auto-detected if the course only meets once on that date.",
        ),
        status: ATTENDANCE_STATUS_ENUM.describe("PRESENT, ABSENT, NOT_TAKEN, or CANCELED"),
        note: z.string().max(160).optional().describe("Optional short note"),
      },
      annotations: WRITE_IDEMPOTENT,
    },
    async (args) => {
      try {
        return jsonResult(
          await store.markAttendance({
            subjectIdOrName: args.subjectIdOrName,
            date: args.date ?? todayIsoIst(),
            periodId: args.periodId as PeriodId | undefined,
            status: args.status as AttendanceStatus,
            note: args.note,
          }),
        );
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  server.registerTool(
    "mark_day_attendance",
    {
      title: "Mark Full Day Attendance",
      description:
        "Batch-mark all active (non-canceled) classes on a date with one status (e.g. 'I attended all classes today' or 'Mark today present except Wireless Communication') in a single atomic sync to Android.",
      inputSchema: {
        date: ISO_DATE.optional().describe("Target date (YYYY-MM-DD). Defaults to today."),
        status: ATTENDANCE_STATUS_ENUM.describe("PRESENT, ABSENT, NOT_TAKEN, or CANCELED"),
        excludeSubjects: z
          .array(z.string().min(1))
          .optional()
          .describe("Optional subject names or IDs to skip"),
        onlyUnmarked: z
          .boolean()
          .optional()
          .default(false)
          .describe("Set true to only mark classes that do not have an attendance record yet"),
        note: z.string().max(160).optional().describe("Optional shared note"),
      },
      annotations: WRITE_IDEMPOTENT,
    },
    async (args) => {
      try {
        return jsonResult(
          await store.markDayAttendance({
            date: args.date ?? todayIsoIst(),
            status: args.status as AttendanceStatus,
            excludeSubjects: args.excludeSubjects,
            onlyUnmarked: args.onlyUnmarked,
            note: args.note,
          }),
        );
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  server.registerTool(
    "clear_attendance",
    {
      title: "Clear Attendance Record",
      description:
        "Clear/remove an attendance record by recordId or (subject + date + optional period). Syncs live to Android.",
      inputSchema: {
        recordId: z.string().optional(),
        subjectIdOrName: z.string().optional(),
        date: ISO_DATE.optional(),
        periodId: PERIOD_ENUM.optional(),
      },
      annotations: WRITE_DESTRUCTIVE,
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

  server.registerTool(
    "get_attendance_log",
    {
      title: "Attendance History Log",
      description: "View attendance history filtered by subject, status, or date range.",
      inputSchema: {
        subjectIdOrName: z.string().optional(),
        status: ATTENDANCE_STATUS_ENUM.optional(),
        fromDate: ISO_DATE.optional(),
        toDate: ISO_DATE.optional(),
        limit: z.number().int().min(1).max(200).optional(),
      },
      annotations: READ_LOCAL,
    },
    async ({ subjectIdOrName, status, fromDate, toDate, limit }) => {
      try {
        const snap = await store.ensureFresh();
        const sub = subjectIdOrName ? store.requireSubject(subjectIdOrName) : undefined;
        const subjectMap = new Map(snap.subjects.map((s) => [s.id, s.name]));

        const records = snap.attendance
          .filter((r) => !sub || r.subjectId === sub.id)
          .filter((r) => !status || r.status === status)
          .filter((r) => !fromDate || r.date >= fromDate)
          .filter((r) => !toDate || r.date <= toDate)
          .sort(
            (a, b) =>
              b.date.localeCompare(a.date) ||
              PERIOD_MAP[b.periodId].index - PERIOD_MAP[a.periodId].index,
          )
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

  server.registerTool(
    "simulate_attendance",
    {
      title: "What-If Attendance Simulator",
      description:
        "What-if bunk calculator: see how missing or attending upcoming classes affects a subject's attendance percentage, health, and safe margin.",
      inputSchema: {
        subjectIdOrName: z.string().min(1).describe("Subject ID or name"),
        addPresent: z.number().int().min(0).max(100).optional().default(0),
        addAbsent: z.number().int().min(0).max(100).optional().default(0),
      },
      annotations: READ_LOCAL,
    },
    async ({ subjectIdOrName, addPresent, addAbsent }) => {
      try {
        const snap = await store.ensureFresh();
        const sub = store.requireSubject(subjectIdOrName);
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
        let afterHealth: "SAFE" | "BORDERLINE" | "SHORTAGE" | "NO_DATA" = "NO_DATA";
        if (newConducted > 0 && newPercentage !== null) {
          if (newPresent / newConducted >= targetRatio) {
            canMiss = Math.max(0, Math.floor(newPresent / targetRatio - newConducted + 1e-9));
            afterHealth = newPercentage < current.target + 5 ? "BORDERLINE" : "SAFE";
          } else {
            mustAttend =
              targetRatio >= 1
                ? 999
                : Math.max(
                    1,
                    Math.ceil((targetRatio * newConducted - newPresent) / (1 - targetRatio) - 1e-9),
                  );
            afterHealth = "SHORTAGE";
          }
        }
        const deltaPercentage =
          newPercentage !== null && current.percentage !== null
            ? Math.round((newPercentage - current.percentage) * 10) / 10
            : 0;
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
            deltaPercentage,
            health: afterHealth,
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

  server.registerTool(
    "get_academic_calendar",
    {
      title: "NITC Academic Calendar",
      description:
        "Query the official NITC Winter Semester 2026–27 Academic Calendar: check any date (instructional day 1..65, holidays, Mid/End-Sem, Ragam, Friday-TT swaps), upcoming events, or all 20 official milestones.",
      inputSchema: {
        date: ISO_DATE.optional().describe("Specific YYYY-MM-DD date to inspect"),
        upcomingFrom: ISO_DATE.optional().describe(
          "List upcoming highlights starting from this date (default today)",
        ),
        upcomingLimit: z.number().int().min(1).max(30).optional().default(8),
        includeAllMilestones: z.boolean().optional().default(false),
      },
      annotations: READ_LOCAL,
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

  server.registerTool(
    "set_calendar_override",
    {
      title: "Set Calendar Override",
      description:
        "Override a date on the NITC Academic Calendar (e.g., sudden rain holiday, moon-sighting holiday shift, or custom weekday timetable swap).",
      inputSchema: {
        date: ISO_DATE.describe("Date (YYYY-MM-DD)"),
        kind: ACADEMIC_KIND_ENUM.describe(
          "HOLIDAY, INSTRUCTIONAL, MID_SEM, END_SEM, FEST, BUFFER, etc.",
        ),
        title: z
          .string()
          .min(1)
          .max(80)
          .describe("Event title (e.g. 'Rain Holiday' or 'Follows Friday TT')"),
        followsWeekday: WEEKDAY_ENUM.optional().describe(
          "For INSTRUCTIONAL overrides, which weekday's slots to follow",
        ),
        note: z.string().max(160).optional(),
      },
      annotations: WRITE_IDEMPOTENT,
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

  server.registerTool(
    "remove_calendar_override",
    {
      title: "Revert Calendar Override",
      description:
        "Revert a custom calendar override back to the official NITC Winter 2026–27 calendar.",
      inputSchema: {
        date: ISO_DATE.describe("Date (YYYY-MM-DD) to revert"),
      },
      annotations: WRITE_DESTRUCTIVE,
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

  server.registerTool(
    "list_tasks",
    {
      title: "List Tasks & Deadlines",
      description:
        "List student tasks & deadlines grouped or filtered by status (all, pending, overdue, today, upcoming, anytime, completed), course, or category.",
      inputSchema: {
        filter: z
          .enum(["all", "pending", "overdue", "today", "upcoming", "anytime", "completed"])
          .optional()
          .default("pending"),
        subjectIdOrName: z.string().optional(),
        category: TASK_CATEGORY_ENUM.optional(),
      },
      annotations: READ_LOCAL,
    },
    async ({ filter, subjectIdOrName, category }) => {
      try {
        const snap = await store.ensureFresh();
        const today = todayIsoIst();
        const sub = subjectIdOrName ? store.requireSubject(subjectIdOrName) : undefined;
        const subjectMap = new Map(snap.subjects.map((s) => [s.id, s.name]));

        const filtered = snap.tasks
          .filter((t) => !sub || t.subjectId === sub.id)
          .filter((t) => !category || t.category === category)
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

  server.registerTool(
    "get_upcoming_deadlines",
    {
      title: "Upcoming Deadlines & Milestones",
      description:
        "Unified timeline of overdue/upcoming student tasks combined with upcoming NITC Academic Calendar holidays, swaps, exams, and milestones within the next N days (default 14).",
      inputSchema: {
        daysAhead: z.number().int().min(1).max(120).optional().default(14),
      },
      annotations: READ_LOCAL,
    },
    async ({ daysAhead }) => {
      try {
        const snap = await store.ensureFresh();
        const today = todayIsoIst();
        const horizon = addDaysIso(today, daysAhead);
        const subjectMap = new Map(snap.subjects.map((s) => [s.id, s.name]));

        const buckets = bucketTasks(snap.tasks, today);
        const decorate = (t: (typeof snap.tasks)[number]) => ({
          ...t,
          subjectName: t.subjectId ? subjectMap.get(t.subjectId) ?? null : null,
        });

        const upcomingTasks = [...buckets.today, ...buckets.upcoming]
          .filter((t) => t.dueDate !== null && t.dueDate <= horizon)
          .map(decorate);
        const calendarEvents = findUpcomingHighlights(today, snap.calendarOverrides, 30).filter(
          (d) => d.date <= horizon,
        );

        return jsonResult({
          today,
          horizon,
          daysAhead,
          overdueTasks: buckets.overdue.map(decorate),
          upcomingTasks,
          anytimeOpenCount: buckets.anytime.length,
          calendarEvents,
        });
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  server.registerTool(
    "add_task",
    {
      title: "Add Task",
      description:
        "Add a new task or deadline (with optional dueDate, dueTime, reminderMinutesBefore, course tag, category, and priority).",
      inputSchema: {
        title: z.string().min(1).max(160),
        notes: z.string().max(600).optional(),
        dueDate: ISO_DATE.optional().describe("Optional due date YYYY-MM-DD (omit for Anytime task)"),
        dueTime: z.string().regex(/^\d{2}:\d{2}$/, "Expected HH:MM 24h time").optional(),
        reminderMinutesBefore: z.number().int().min(0).max(10080).optional(),
        subjectIdOrName: z.string().optional().describe("Optional course to tag"),
        category: TASK_CATEGORY_ENUM.optional().default("GENERAL"),
        priority: TASK_PRIORITY_ENUM.optional().default("NORMAL"),
      },
      annotations: WRITE_CREATE,
    },
    async (args) => {
      try {
        await store.ensureFresh();
        const task = store.addTask({
          title: args.title,
          notes: args.notes,
          dueDate: args.dueDate ?? null,
          dueTime: args.dueTime ?? null,
          reminderMinutesBefore: args.reminderMinutesBefore ?? null,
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

  server.registerTool(
    "update_task",
    {
      title: "Update Task",
      description:
        "Edit a task's title, notes, due date/time, reminder, course, category, priority, or completion state (accepts taskId or unambiguous title).",
      inputSchema: {
        taskId: z.string().min(1).describe("Task ID or unambiguous task title"),
        title: z.string().min(1).max(160).optional(),
        notes: z.string().max(600).optional(),
        dueDate: ISO_DATE.nullable().optional(),
        dueTime: z.string().regex(/^\d{2}:\d{2}$/).nullable().optional(),
        reminderMinutesBefore: z.number().int().min(0).max(10080).nullable().optional(),
        subjectIdOrName: z.string().nullable().optional(),
        category: TASK_CATEGORY_ENUM.optional(),
        priority: TASK_PRIORITY_ENUM.optional(),
        completed: z.boolean().optional(),
      },
      annotations: WRITE_IDEMPOTENT,
    },
    async (args) => {
      try {
        await store.ensureFresh();
        const task = store.updateTask(args.taskId, {
          title: args.title,
          notes: args.notes,
          dueDate: args.dueDate,
          dueTime: args.dueTime,
          reminderMinutesBefore: args.reminderMinutesBefore,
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

  server.registerTool(
    "delete_task",
    {
      title: "Delete Task",
      description: "Delete a task by its ID or unambiguous title.",
      inputSchema: {
        taskId: z.string().min(1).describe("Task ID or unambiguous task title"),
      },
      annotations: WRITE_DESTRUCTIVE,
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

  server.registerTool(
    "list_friends",
    {
      title: "List Friends & Live Status",
      description:
        "List saved friends, refresh any live shared timetables from Firebase, and show who is currently In Class vs Free Now (IST).",
      inputSchema: {},
      annotations: READ_LOCAL,
    },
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

  server.registerTool(
    "get_friend_schedule",
    {
      title: "Get Friend's Schedule",
      description:
        "View a saved friend's resolved NITC timetable for a specific date (or full week when scope='week'). Automatically refreshes live-linked friends from Firebase.",
      inputSchema: {
        friendIdOrName: z.string().min(1).describe("Friend ID or name"),
        date: ISO_DATE.optional().describe("Target YYYY-MM-DD date (defaults to today)"),
        scope: z.enum(["day", "week"]).optional().default("day"),
      },
      annotations: READ_LOCAL,
    },
    async ({ friendIdOrName, date, scope }) => {
      try {
        await store.ensureFresh();
        await store.refreshLiveFriends();
        const friend = store.requireFriend(friendIdOrName);
        const targetDate = date ?? todayIsoIst();
        const fSubjects = friendToSubjects(friend);
        const fOverrides = friendToOverrides(friend);
        const fCalendar = friendToCalendarOverrides(friend);
        const respectCal = friend.schedule?.respectCalendar ?? true;

        if (scope === "week") {
          const week = resolveWeekSessions(
            getMondayOfWeek(targetDate),
            fSubjects,
            fOverrides,
            [],
            fCalendar,
            respectCal,
          );
          return jsonResult({
            friend: { id: friend.id, name: friend.name, note: friend.note, isLiveLinked: Boolean(friend.shareKey) },
            mondayIso: week.mondayIso,
            days: week.days.map((d) => ({
              day: d.day,
              date: d.date,
              academicDay: d.academicDay,
              sessions: d.sessions.map(formatSessionSummary),
            })),
          });
        }

        const academicDay = resolveAcademicDay(targetDate, fCalendar, respectCal);
        const sessions = resolveSessionsForDate(
          targetDate,
          fSubjects,
          fOverrides,
          [],
          fCalendar,
          respectCal,
        );
        return jsonResult({
          friend: { id: friend.id, name: friend.name, note: friend.note, isLiveLinked: Boolean(friend.shareKey) },
          date: targetDate,
          academicDay,
          sessions: sessions.map(formatSessionSummary),
        });
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  server.registerTool(
    "add_friend_from_qr",
    {
      title: "Add Friend From QR Link",
      description:
        "Import a friend's NITC timetable from their SlotOne share link (slotone://friend/v1?d=...).",
      inputSchema: {
        qrLink: z.string().min(1).describe("SlotOne friend QR payload (slotone://friend/v1?d=...)"),
      },
      annotations: WRITE_CREATE,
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

  server.registerTool(
    "remove_friend",
    {
      title: "Remove Friend",
      description: "Remove a friend by ID or name.",
      inputSchema: {
        friendIdOrName: z.string().min(1),
      },
      annotations: WRITE_DESTRUCTIVE,
    },
    async ({ friendIdOrName }) => {
      try {
        return jsonResult({ removed: true, friend: store.removeFriend(friendIdOrName) });
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  server.registerTool(
    "find_free_together",
    {
      title: "Find Free Together",
      description:
        "Find common free periods between you and one or more friends on any date (defaults to today).",
      inputSchema: {
        friendIdOrName: z.string().optional().describe("Single friend ID or name"),
        friends: z
          .array(z.string().min(1))
          .min(1)
          .max(10)
          .optional()
          .describe("Multiple friend IDs or names to check simultaneously"),
        date: ISO_DATE.optional().describe("Date (YYYY-MM-DD). Defaults to today."),
      },
      annotations: READ_LOCAL,
    },
    async ({ friendIdOrName, friends: friendList, date }) => {
      try {
        const snap = await store.ensureFresh();
        await store.refreshLiveFriends();
        const targetDate = date ?? todayIsoIst();

        const queries = [
          ...(friendIdOrName ? [friendIdOrName] : []),
          ...(friendList ?? []),
        ];
        if (queries.length === 0) {
          throw new Error("Provide friendIdOrName or friends[].");
        }
        const resolvedFriends = queries.map((q) => store.requireFriend(q));

        const mySessions = resolveSessionsForDate(
          targetDate,
          snap.subjects,
          snap.overrides,
          snap.attendance,
          snap.calendarOverrides,
          snap.settings.respectAcademicCalendar,
        );
        const combinedBusy = new Set(getBusyPeriodsForDate(mySessions));

        const friendDetails = resolvedFriends.map((friend) => {
          const sessions = resolveSessionsForDate(
            targetDate,
            friendToSubjects(friend),
            friendToOverrides(friend),
            [],
            friendToCalendarOverrides(friend),
            friend.schedule?.respectCalendar ?? true,
          );
          for (const p of getBusyPeriodsForDate(sessions)) combinedBusy.add(p);
          return {
            name: friend.name,
            classes: sessions.filter((s) => s.state !== "CANCELED").map(formatSessionSummary),
          };
        });

        const freeTogether = ALL_PERIODS.filter((p) => !combinedBusy.has(p.id)).map((p) => ({
          periodId: p.id,
          time: p.label,
        }));

        return jsonResult({
          date: targetDate,
          friendName: resolvedFriends.length === 1 ? resolvedFriends[0].name : undefined,
          friendNames: resolvedFriends.map((f) => f.name),
          freeTogether,
          myClasses: mySessions.filter((s) => s.state !== "CANCELED").map(formatSessionSummary),
          ...(resolvedFriends.length === 1
            ? { friendClasses: friendDetails[0].classes }
            : { friends: friendDetails }),
        });
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  server.registerTool(
    "export_my_qr",
    {
      title: "Export My Schedule QR Link",
      description:
        "Generate a compact SlotOne share link (slotone://friend/v1?d=...) for your current courses that friends can scan or paste in SlotOne Android.",
      inputSchema: {
        displayName: z.string().min(1).max(40).describe("Your display name"),
        note: z.string().max(40).optional().describe("Optional branch/batch tag (e.g. 'CSE S6')"),
      },
      annotations: READ_LOCAL,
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

  // ────────────────────────── NITC CAMPUS TOOLS ──────────────────────────

  server.registerTool(
    "get_bus_stops",
    {
      title: "NITC Shuttle Bus Stops",
      description:
        "List all official NIT Calicut campus shuttle departure points, shorthand aliases (MBH, East, LH, South, Arch), and weekday trip counts.",
      inputSchema: {},
      annotations: READ_LOCAL,
    },
    async () => {
      try {
        return jsonResult(getBusStopsInfo());
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  server.registerTool(
    "get_next_bus",
    {
      title: "Next NITC Shuttle Bus",
      description:
        "Get the next upcoming NITC campus shuttle departures from a stop (defaults to the user's preferred stop and current IST time). Handles weekends automatically.",
      inputSchema: {
        from: z
          .string()
          .optional()
          .describe("Departure stop or alias (MBH, East, LH, South, Arch, or full name)"),
        at: z
          .string()
          .optional()
          .describe("Optional reference time in IST (HH:MM or h:mm AM/PM). Defaults to current IST time."),
        date: ISO_DATE.optional().describe("Optional YYYY-MM-DD date. Defaults to today."),
        limit: z.number().int().min(1).max(20).optional().default(5),
      },
      annotations: READ_LOCAL,
    },
    async ({ from, at, date, limit }) => {
      try {
        const snap = await store.ensureFresh();
        return jsonResult(
          getNextBuses({
            from,
            defaultStop: snap.settings.preferredBusStop,
            at,
            date,
            limit,
          }),
        );
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  server.registerTool(
    "get_bus_timings",
    {
      title: "NITC Shuttle Bus Timetable",
      description:
        "Query the full weekday NITC campus shuttle timetable, optionally filtered by departure stop and earliest departure time.",
      inputSchema: {
        from: z
          .string()
          .optional()
          .describe("Departure stop or alias (MBH, East, LH, South, Arch)"),
        after: z
          .string()
          .optional()
          .describe("Optional earliest departure time (HH:MM or h:mm AM/PM)"),
        limit: z.number().int().min(1).max(250).optional(),
      },
      annotations: READ_LOCAL,
    },
    async ({ from, after, limit }) => {
      try {
        return jsonResult(getBusTimings({ from, after, limit }));
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  server.registerTool(
    "get_mess_menu",
    {
      title: "NITC Hostel Mess Menu",
      description:
        "Get the official NITC hostel mess menu for a mess code (e.g. MBH2-1, A, E Pure Veg, LH1, PG1) and date (defaults to today IST). Honors per-mess 7-day cycle rotations, Pure Veg schedules, and live food flags/caterers.",
      inputSchema: {
        messCode: z
          .string()
          .optional()
          .describe("NITC mess code (e.g. MBH2-1, MBH1-2, E, A, LH1). Defaults to preferred mess."),
        date: ISO_DATE.optional().describe("Date YYYY-MM-DD (defaults to today IST)"),
        allDays: z
          .boolean()
          .optional()
          .default(false)
          .describe("Set true to return all 7 days of the week for this mess"),
      },
      annotations: READ_LIVE,
    },
    async ({ messCode, date, allDays }) => {
      try {
        const snap = await store.ensureFresh();
        return jsonResult(
          await getMessMenu({
            messCode,
            defaultMessCode: snap.settings.preferredMessCode,
            date,
            allDays,
          }),
        );
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  server.registerTool(
    "search_mess_menu",
    {
      title: "Search NITC Mess Dishes",
      description:
        "Search when a dish (e.g. 'biryani', 'dosa', 'chicken', 'paneer', 'gulab jamun') is served across the 7-day menu cycle for a specific NITC mess.",
      inputSchema: {
        query: z.string().min(2).max(60).describe("Dish keyword to search for"),
        messCode: z
          .string()
          .optional()
          .describe("NITC mess code (defaults to preferred mess)"),
      },
      annotations: READ_LOCAL,
    },
    async ({ query, messCode }) => {
      try {
        const snap = await store.ensureFresh();
        return jsonResult(
          searchMessDishes({
            query,
            messCode,
            defaultMessCode: snap.settings.preferredMessCode,
          }),
        );
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  server.registerTool(
    "get_mess_info",
    {
      title: "NITC Mess Caterers, Flags & Alternatives",
      description:
        "Get NITC hostel mess metadata: all 17 mess codes (including Pure Veg messes), live caterer assignments, active food quality flags, and campus food alternatives.",
      inputSchema: {
        section: z
          .enum(["all", "codes", "caterers", "flags", "alternatives"])
          .optional()
          .default("all"),
        includeInactiveAlternatives: z.boolean().optional().default(false),
      },
      annotations: READ_LIVE,
    },
    async ({ section, includeInactiveAlternatives }) => {
      try {
        const out: Record<string, unknown> = {};
        if (section === "all" || section === "codes") {
          out.codes = getMessCodesInfo();
        }
        if (section === "all" || section === "caterers") {
          out.caterers = await getMessCaterers().catch((e) => ({ error: (e as Error).message }));
        }
        if (section === "all" || section === "flags") {
          out.flags = await getMessFlags().catch((e) => ({ error: (e as Error).message }));
        }
        if (section === "all" || section === "alternatives") {
          out.alternatives = await getMessAlternatives(includeInactiveAlternatives).catch((e) => ({
            error: (e as Error).message,
          }));
        }
        return jsonResult(out);
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  server.registerTool(
    "get_laundry_status",
    {
      title: "Live NITC Campus Laundry",
      description:
        "Check real-time NITC hostel washer and dryer availability, busyness level, remaining cycle minutes, and filter by machine kind, state, or hostel location.",
      inputSchema: {
        kind: z.enum(["washer", "dryer", "all"]).optional(),
        state: z
          .string()
          .optional()
          .describe("Optional machine state filter (e.g. 'available', 'running')"),
        location: z
          .string()
          .optional()
          .describe("Optional hostel location filter (e.g. 'mbh', 'lh', 'all')"),
        fresh: z
          .boolean()
          .optional()
          .default(false)
          .describe("Bypass 15s cache and query upstream live"),
      },
      annotations: READ_LIVE,
    },
    async ({ kind, state, location, fresh }) => {
      try {
        const snap = await store.ensureFresh();
        return jsonResult(
          await getLaundryStatus({
            kind,
            state,
            location: location ?? snap.settings.preferredLaundryLocation,
            fresh,
          }),
        );
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  server.registerTool(
    "get_cravebox_stock",
    {
      title: "Cravebox Vending Stock",
      description:
        "List NITC hostel Cravebox vending machines, browse snacks/drinks & prices in a specific machine (e.g. mbh2, mbh1, lh, a-hostel), or search for a snack across all 8 hostel machines.",
      inputSchema: {
        listMachinesOnly: z
          .boolean()
          .optional()
          .default(false)
          .describe("Set true to list all 8 Cravebox vending machines and their V-Pins"),
        machine: z
          .string()
          .optional()
          .describe("Machine ID, name, V-Pin, or 'all' to search across every hostel"),
        query: z.string().max(60).optional().describe("Optional snack/drink search query"),
        category: z.string().max(40).optional().describe("Optional category filter (e.g. Snacks, Drinks)"),
        inStockOnly: z.boolean().optional().default(true),
        maxPrice: z.number().positive().optional().describe("Optional max price in INR"),
      },
      annotations: READ_LOCAL,
    },
    async ({ listMachinesOnly, machine, query, category, inStockOnly, maxPrice }) => {
      try {
        if (listMachinesOnly) {
          return jsonResult(listCraveboxMachines());
        }
        const snap = await store.ensureFresh();
        return jsonResult(
          getCraveboxStock({
            machine,
            defaultMachineId: snap.settings.preferredCraveboxId,
            query,
            category,
            inStockOnly,
            maxPrice,
          }),
        );
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  // ────────────────────────── SETTINGS, BACKUP & SYNC ──────────────────────────

  server.registerTool(
    "get_settings",
    {
      title: "Get Settings",
      description:
        "Get current SlotOne workspace settings (target attendance %, semester name, academic calendar mode, and preferred bus stop/mess/Cravebox/laundry location).",
      inputSchema: {},
      annotations: READ_LOCAL,
    },
    async () => {
      try {
        const snap = await store.ensureFresh();
        return jsonResult(snap.settings);
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  server.registerTool(
    "update_settings",
    {
      title: "Update Settings",
      description:
        "Update target attendance percentage, semester name, academic calendar mode, or preferred NITC bus stop, mess code, Cravebox machine, and laundry location.",
      inputSchema: {
        targetAttendance: z.number().int().min(1).max(100).optional(),
        semesterName: z.string().min(1).max(60).optional(),
        respectAcademicCalendar: z.boolean().optional(),
        preferredBusStop: z.string().min(1).max(60).optional(),
        preferredMessCode: z.string().min(1).max(24).optional(),
        preferredCraveboxId: z.string().min(1).max(32).optional(),
        preferredLaundryLocation: z.string().min(1).max(32).optional(),
      },
      annotations: WRITE_IDEMPOTENT,
    },
    async (args) => {
      try {
        return jsonResult(await store.updateSettings(args));
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  server.registerTool(
    "get_sync_status",
    {
      title: "Cloud Sync & Server Status",
      description:
        "Check whether SlotOne MCP is connected to your live Firebase account (syncing with your Android phone), inspect record counts, and optionally force an immediate cloud refresh.",
      inputSchema: {
        forceSync: z.boolean().optional().default(false),
      },
      annotations: READ_LOCAL,
    },
    async ({ forceSync }) => {
      try {
        if (forceSync) await store.ensureFresh(true);
        return jsonResult({
          server: { name: SERVER_NAME, version: SERVER_VERSION },
          capabilities: SLOTONE_CAPABILITIES,
          ...store.getSyncStatus(),
        });
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  server.registerTool(
    "export_workspace_backup",
    {
      title: "Export Workspace Backup",
      description:
        "Export a complete SlotOne workspace JSON snapshot (settings, courses, overrides, attendance, calendar overrides, tasks, friends) for backup or transfer.",
      inputSchema: {},
      annotations: READ_LOCAL,
    },
    async () => {
      try {
        await store.ensureFresh();
        return jsonResult({
          exportedAt: new Date().toISOString(),
          version: SERVER_VERSION,
          workspace: store.exportBackup(),
        });
      } catch (e) {
        return errorResult(e);
      }
    },
  );

  // Register MCP Resources & Prompts
  registerSlotOneResources(server, store);
  registerSlotOnePrompts(server, store);

  return server;
}
