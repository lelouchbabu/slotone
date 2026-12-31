import { McpServer } from "@modelcontextprotocol/sdk/server/mcp.js";
import { z } from "zod";
import { WorkspaceStore } from "./workspaceStore.js";

export const PROMPT_COUNT = 5;

export function registerSlotOnePrompts(server: McpServer, store: WorkspaceStore): void {
  server.registerPrompt(
    "daily-briefing",
    {
      title: "NITC Daily Briefing",
      description:
        "Complete morning/now briefing covering today's classes, academic day status, attendance alerts, due tasks, next shuttle bus, and next hostel mess meal.",
      argsSchema: {
        includeCampus: z
          .enum(["yes", "no"])
          .optional()
          .describe("Include shuttle bus and hostel mess menu (default: yes)"),
      },
    },
    async ({ includeCampus }) => {
      const settings = store.getCachedSnapshot().settings;
      const withCampus = includeCampus !== "no";
      const text = [
        "Give me a concise, scannable SlotOne daily briefing for today (Asia/Kolkata IST):",
        "1. Call `get_today_overview` to see today's academic day status (holiday/swap/instructional day), current/next class, full class schedule, and tasks due today or overdue.",
        "2. Call `get_attendance_summary` and flag any courses in SHORTAGE or BORDERLINE.",
        ...(withCampus
          ? [
              `3. Call \`get_next_bus\` (default stop: ${settings.preferredBusStop}) and \`get_mess_menu\` (default mess: ${settings.preferredMessCode}) so I know my next bus and next meal.`,
            ]
          : []),
        "Format clearly with times in 12h format, highlight any timetable swap or canceled/extra class, and end with 1-2 actionable suggestions.",
      ].join("\n");

      return {
        messages: [{ role: "user", content: { type: "text", text } }],
      };
    },
  );

  server.registerPrompt(
    "bunk-planner",
    {
      title: "Smart Attendance & Bunk Advisor",
      description:
        "Analyze whether it is safe to skip a specific class or take a day off without dropping below the target attendance percentage.",
      argsSchema: {
        subject: z
          .string()
          .optional()
          .describe("Specific course name or ID to analyze (leave blank to check all courses)"),
        date: z
          .string()
          .optional()
          .describe("Optional YYYY-MM-DD date you are considering skipping"),
      },
    },
    async ({ subject, date }) => {
      const parts = [
        "Help me plan my attendance safely using SlotOne:",
        subject
          ? `- Focus on course: "${subject}". Call \`get_attendance_summary\` and \`simulate_attendance\` (testing missing 1, 2, and 3 classes).`
          : "- Call `get_attendance_summary` for all courses and rank them by safe bunk margin (`canMiss`) vs recovery needed (`mustAttend`).",
        date
          ? `- Also call \`get_day_schedule\` for ${date} and simulate skipping every active class on that date so I can see the exact before/after % for each affected course.`
          : "- Highlight any courses where skipping even 1 class would drop below target.",
        "Give a clear Safe / Risky / Do Not Skip verdict with exact numbers.",
      ];
      return {
        messages: [{ role: "user", content: { type: "text", text: parts.join("\n") } }],
      };
    },
  );

  server.registerPrompt(
    "weekly-planner",
    {
      title: "Weekly Schedule & Workload Planner",
      description:
        "Review the upcoming week's classes, labs, holidays/Friday-TT swaps, and task deadlines.",
      argsSchema: {
        dateInWeek: z
          .string()
          .optional()
          .describe("Any YYYY-MM-DD date inside the target week (defaults to current week)"),
      },
    },
    async ({ dateInWeek }) => {
      const text = [
        `Build a crisp weekly plan for the NITC week ${dateInWeek ? `containing ${dateInWeek}` : "(current week)"}:`,
        `1. Call \`get_week_schedule\`${dateInWeek ? ` with dateInWeek="${dateInWeek}"` : ""}.`,
        "2. Call `get_upcoming_deadlines` (next 14 days) to pull tasks and NITC academic calendar milestones/exams.",
        "3. Summarize: total class hours, lab days, busiest day, any holidays or Friday-timetable swaps, and recommended study blocks around open slots.",
      ].join("\n");
      return {
        messages: [{ role: "user", content: { type: "text", text } }],
      };
    },
  );

  server.registerPrompt(
    "hangout-finder",
    {
      title: "Find Free Time With Friends",
      description:
        "Find overlapping free periods with one or more friends on a date and suggest mess/Cravebox/bus timing.",
      argsSchema: {
        friends: z
          .string()
          .describe("Comma-separated friend names (e.g. 'Arjun, Meera')"),
        date: z
          .string()
          .optional()
          .describe("Target date YYYY-MM-DD (defaults to today)"),
      },
    },
    async ({ friends, date }) => {
      const text = [
        `Find the best time to meet with ${friends}${date ? ` on ${date}` : " today"}:`,
        `1. Call \`find_free_together\` for friends [${friends}]${date ? ` on date="${date}"` : ""}.`,
        "2. Group consecutive free periods into clean time windows (including the 12:50-14:00 lunch break if both sides are free around it).",
        "3. Optionally check `get_mess_menu` for the closest meal window.",
      ].join("\n");
      return {
        messages: [{ role: "user", content: { type: "text", text } }],
      };
    },
  );

  server.registerPrompt(
    "campus-check",
    {
      title: "NITC Campus Quick Check",
      description:
        "Instant check of next NITC shuttle bus, current/next hostel mess meal, live laundry machines, and Cravebox snacks.",
      argsSchema: {
        busStop: z.string().optional().describe("Shuttle stop (e.g. MBH, East, LH, South, Arch)"),
        messCode: z.string().optional().describe("Mess code (e.g. MBH2-1, E)"),
        craveboxQuery: z.string().optional().describe("Optional snack/drink to search in Cravebox"),
      },
    },
    async ({ busStop, messCode, craveboxQuery }) => {
      const settings = store.getCachedSnapshot().settings;
      const lines = [
        "Run a fast NITC campus life check right now (IST):",
        `- Call \`get_next_bus\` from "${busStop || settings.preferredBusStop}".`,
        `- Call \`get_mess_menu\` for mess "${messCode || settings.preferredMessCode}".`,
        `- Call \`get_laundry_status\` (location: "${settings.preferredLaundryLocation}").`,
      ];
      if (craveboxQuery) {
        lines.push(`- Call \`get_cravebox_stock\` searching for "${craveboxQuery}".`);
      }
      lines.push("Present the results in a super compact bullet summary.");
      return {
        messages: [{ role: "user", content: { type: "text", text: lines.join("\n") } }],
      };
    },
  );
}
