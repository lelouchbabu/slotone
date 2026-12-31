import { McpServer, ResourceTemplate } from "@modelcontextprotocol/sdk/server/mcp.js";
import {
  getBusStopsInfo,
  getLaundryStatus,
  getMessCodesInfo,
  getMessMenu,
} from "./campusTools.js";
import { ALL_PERIODS } from "./models.js";
import { OFFICIAL_MILESTONES, resolveAcademicDay } from "./nitcCalendar.js";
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
  getMondayOfWeek,
  isValidIsoDate,
  resolveSessionsForDate,
  resolveWeekSessions,
  todayIsoIst,
} from "./timetableEngine.js";
import { WorkspaceStore } from "./workspaceStore.js";

function jsonResource(uri: URL, data: unknown) {
  return {
    contents: [
      {
        uri: uri.href,
        mimeType: "application/json",
        text: JSON.stringify(data, null, 2),
      },
    ],
  };
}

export const STATIC_RESOURCE_COUNT = 12;
export const RESOURCE_TEMPLATE_COUNT = 3;

export function registerSlotOneResources(server: McpServer, store: WorkspaceStore): void {
  server.registerResource(
    "today_briefing",
    "slotone://today",
    {
      title: "Today's SlotOne Briefing (IST)",
      description:
        "Live NITC daily overview: academic calendar status, current/next class, full today schedule, summary stats, and tasks due today or overdue.",
      mimeType: "application/json",
    },
    async (uri) => {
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
      return jsonResource(uri, {
        date: today,
        timezone: "Asia/Kolkata",
        academicDay,
        summary: computeDaySummary(today, sessions, snap.tasks),
        currentClass,
        nextClass,
        sessions: sessions.map(formatSessionSummary),
        dueTodayTasks: buckets.today,
        overdueTasks: buckets.overdue,
      });
    },
  );

  server.registerResource(
    "current_week_schedule",
    "slotone://week",
    {
      title: "Current Week Schedule",
      description:
        "Resolved NITC class schedule for the current week (Mon-Fri, plus Sat/Sun extras if any) with weekly load insights.",
      mimeType: "application/json",
    },
    async (uri) => {
      const snap = await store.ensureFresh();
      const mondayIso = getMondayOfWeek(todayIsoIst());
      const week = resolveWeekSessions(
        mondayIso,
        snap.subjects,
        snap.overrides,
        snap.attendance,
        snap.calendarOverrides,
        snap.settings.respectAcademicCalendar,
      );
      return jsonResource(uri, {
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
    },
  );

  server.registerResource(
    "standard_timetable",
    "slotone://timetable/standard",
    {
      title: "Standard NITC Slot 1 Timetable",
      description: "Recurring Mon-Fri NITC Slot System 1 grid for all enrolled subjects.",
      mimeType: "application/json",
    },
    async (uri) => {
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
      return jsonResource(uri, {
        semesterName: snap.settings.semesterName,
        subjectCount: snap.subjects.length,
        cells,
      });
    },
  );

  server.registerResource(
    "enrolled_subjects",
    "slotone://subjects",
    {
      title: "Enrolled Courses",
      description: "All enrolled NITC courses with their slots, instructors, and attendance stats.",
      mimeType: "application/json",
    },
    async (uri) => {
      const snap = await store.ensureFresh();
      const subjects = snap.subjects.map((s) => ({
        ...s,
        shortLabel: getShortSubjectLabel(s.name),
        attendance: computeSubjectAttendance(
          s,
          snap.attendance,
          snap.overrides,
          snap.settings.targetAttendance,
          snap.calendarOverrides,
          snap.settings.respectAcademicCalendar,
        ),
      }));
      return jsonResource(uri, { count: subjects.length, subjects });
    },
  );

  server.registerResource(
    "attendance_summary",
    "slotone://attendance",
    {
      title: "Attendance Summary & Bunk Margins",
      description: "Overall and per-course attendance stats including canMiss and mustAttend margins.",
      mimeType: "application/json",
    },
    async (uri) => {
      const snap = await store.ensureFresh();
      return jsonResource(
        uri,
        computeOverallAttendance(
          snap.subjects,
          snap.attendance,
          snap.overrides,
          snap.settings.targetAttendance,
          snap.calendarOverrides,
          snap.settings.respectAcademicCalendar,
        ),
      );
    },
  );

  server.registerResource(
    "student_tasks",
    "slotone://tasks",
    {
      title: "Tasks & Deadlines",
      description: "Student tasks bucketed into overdue, today, upcoming, anytime, and completed.",
      mimeType: "application/json",
    },
    async (uri) => {
      const snap = await store.ensureFresh();
      const today = todayIsoIst();
      return jsonResource(uri, { date: today, ...bucketTasks(snap.tasks, today) });
    },
  );

  server.registerResource(
    "nitc_calendar_milestones",
    "slotone://calendar/milestones",
    {
      title: "NITC Winter 2026-27 Academic Calendar Milestones",
      description: "All 20 official NITC Winter Semester 2026-27 milestones plus user custom overrides.",
      mimeType: "application/json",
    },
    async (uri) => {
      const snap = await store.ensureFresh();
      return jsonResource(uri, {
        semesterName: snap.settings.semesterName,
        respectAcademicCalendar: snap.settings.respectAcademicCalendar,
        milestones: OFFICIAL_MILESTONES,
        customOverrides: snap.calendarOverrides,
      });
    },
  );

  server.registerResource(
    "nitc_slot_system_1",
    "slotone://slots",
    {
      title: "NITC Slot System 1 Reference",
      description: "Official 29 NIT Calicut Slot System 1 slot codes, period timings, and 5x9 matrix.",
      mimeType: "application/json",
    },
    async (uri) =>
      jsonResource(uri, {
        periods: ALL_PERIODS,
        slots: SLOT_SYSTEM_1,
        matrix: STANDARD_MATRIX_SLOT_LABELS,
      }),
  );

  server.registerResource(
    "campus_bus_stops",
    "slotone://campus/bus/stops",
    {
      title: "NITC Campus Shuttle Bus Stops",
      description: "Official NITC weekday shuttle departure points, aliases, and daily trip counts.",
      mimeType: "application/json",
    },
    async (uri) => jsonResource(uri, getBusStopsInfo()),
  );

  server.registerResource(
    "campus_mess_today",
    "slotone://campus/mess/today",
    {
      title: "Today's NITC Hostel Mess Menu",
      description:
        "Today's hostel mess menu for the user's preferred mess code with live caterers and food flags.",
      mimeType: "application/json",
    },
    async (uri) => {
      const snap = await store.ensureFresh();
      const menu = await getMessMenu({
        defaultMessCode: snap.settings.preferredMessCode,
      });
      return jsonResource(uri, menu);
    },
  );

  server.registerResource(
    "campus_laundry_live",
    "slotone://campus/laundry",
    {
      title: "Live NITC Campus Laundry Status",
      description: "Real-time washer and dryer availability across NITC hostel laundry rooms.",
      mimeType: "application/json",
    },
    async (uri) => jsonResource(uri, await getLaundryStatus()),
  );

  server.registerResource(
    "sync_status",
    "slotone://sync/status",
    {
      title: "SlotOne Cloud Sync Status",
      description: "Firebase Android sync status, user profile, last pull timestamp, and record counts.",
      mimeType: "application/json",
    },
    async (uri) => jsonResource(uri, store.getSyncStatus()),
  );

  // ────────────────────────── DYNAMIC RESOURCE TEMPLATES ──────────────────────────

  server.registerResource(
    "schedule_by_date",
    new ResourceTemplate("slotone://schedule/{date}", { list: undefined }),
    {
      title: "Schedule for Specific Date",
      description: "Resolved NITC schedule and academic day status for any YYYY-MM-DD date.",
      mimeType: "application/json",
    },
    async (uri, variables) => {
      const date = String(variables.date ?? "");
      if (!isValidIsoDate(date)) {
        throw new Error(`Invalid date "${date}". Use real YYYY-MM-DD date.`);
      }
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
      return jsonResource(uri, {
        date,
        academicDay,
        summary: computeDaySummary(date, sessions, snap.tasks),
        sessions: sessions.map(formatSessionSummary),
      });
    },
  );

  server.registerResource(
    "subject_details",
    new ResourceTemplate("slotone://subject/{subjectId}", {
      list: async () => {
        const snap = await store.ensureFresh();
        return {
          resources: snap.subjects.map((s) => ({
            uri: `slotone://subject/${encodeURIComponent(s.id)}`,
            name: s.name,
            description: `${s.name} (${s.slots.join(", ")})`,
            mimeType: "application/json",
          })),
        };
      },
      complete: {
        subjectId: async (value) => {
          const snap = await store.ensureFresh();
          const q = value.toLowerCase();
          return snap.subjects
            .map((s) => s.id)
            .filter((id) => id.toLowerCase().includes(q));
        },
      },
    }),
    {
      title: "Course Details & Attendance",
      description: "Full course metadata, attendance stats, overrides, and recent attendance log.",
      mimeType: "application/json",
    },
    async (uri, variables) => {
      const snap = await store.ensureFresh();
      const rawId = decodeURIComponent(String(variables.subjectId ?? ""));
      const subject = store.requireSubject(rawId);
      const stats = computeSubjectAttendance(
        subject,
        snap.attendance,
        snap.overrides,
        snap.settings.targetAttendance,
        snap.calendarOverrides,
        snap.settings.respectAcademicCalendar,
      );
      const overrides = snap.overrides.filter((o) => o.subjectId === subject.id);
      const recentAttendance = snap.attendance
        .filter((a) => a.subjectId === subject.id)
        .sort((a, b) => b.date.localeCompare(a.date))
        .slice(0, 20);
      return jsonResource(uri, {
        subject,
        shortLabel: getShortSubjectLabel(subject.name),
        attendance: stats,
        overrides,
        recentAttendance,
      });
    },
  );

  server.registerResource(
    "campus_mess_by_code_and_date",
    new ResourceTemplate("slotone://campus/mess/{messCode}/{date}", {
      list: undefined,
      complete: {
        messCode: (value) => {
          const q = value.toLowerCase();
          return getMessCodesInfo().messCodes.filter((c) => c.toLowerCase().includes(q));
        },
      },
    }),
    {
      title: "NITC Mess Menu by Mess Code & Date",
      description: "Mess menu for a specific NITC mess code (e.g. MBH2-1, E) and YYYY-MM-DD date.",
      mimeType: "application/json",
    },
    async (uri, variables) => {
      const messCode = decodeURIComponent(String(variables.messCode ?? ""));
      const date = decodeURIComponent(String(variables.date ?? ""));
      const menu = await getMessMenu({ messCode, date });
      return jsonResource(uri, menu);
    },
  );
}
