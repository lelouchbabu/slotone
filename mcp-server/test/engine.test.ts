import test from "node:test";
import assert from "node:assert/strict";
import fs from "node:fs";
import os from "node:os";
import path from "node:path";
import { spawn } from "node:child_process";

import {
  SLOT_MAP,
  getShortSubjectLabel,
} from "../src/nitcSlots.js";
import {
  INSTRUCTIONAL_DAY_NUMBERS,
  resolveAcademicDay,
} from "../src/nitcCalendar.js";
import {
  buildAttendanceRecordId,
  checkExtraClassOverlap,
  computeDaySummary,
  computeSubjectAttendance,
  computeWeeklyLoad,
  detectSlotConflicts,
  findMatchingExtraOverridesForSlots,
  getNextMondayIso,
  isValidIsoDate,
  resolveSessionsForDate,
  resolveWeekSessions,
} from "../src/timetableEngine.js";
import {
  cycleDayForMess,
  getBusStopsInfo,
  getCraveboxStock,
  getNextBuses,
  isPureVegMess,
  listCraveboxMachines,
  searchMessDishes,
} from "../src/campusTools.js";
import { decodeFriendPayload, encodeMySchedule } from "../src/friendQrCodec.js";
import { SLOTONE_TOOL_COUNT } from "../src/mcpTools.js";
import { SERVER_VERSION } from "../src/version.js";
import type { AttendanceRecord, ScheduleOverride, Subject } from "../src/models.js";

const sampleSubjects: Subject[] = [
  {
    id: "sub_os",
    name: "Operating Systems",
    instructor: "Dr. Priya Nair",
    slots: ["A1", "A1+"],
    slotEffectiveFrom: {},
    color: "COBALT",
    targetAttendance: 80,
    createdAt: "",
  },
  {
    id: "sub_dbms",
    name: "Database Systems",
    instructor: "Dr. Arun Menon",
    slots: ["B1"],
    slotEffectiveFrom: {},
    color: "EMERALD",
    targetAttendance: 80,
    createdAt: "",
  },
  {
    id: "sub_lab",
    name: "OS & Networks Lab",
    instructor: "Prof. Deepa K",
    slots: ["P1"],
    slotEffectiveFrom: {},
    color: "INDIGO",
    targetAttendance: 80,
    createdAt: "",
  },
];

test("shortSubjectLabel matches Android SlotOne", () => {
  assert.equal(getShortSubjectLabel("VLSI"), "VLSI");
  assert.equal(getShortSubjectLabel("CE LAB"), "CE LAB");
  assert.equal(getShortSubjectLabel("Operating Systems"), "OS");
  assert.equal(getShortSubjectLabel("Database Management Systems"), "DBMS");
  assert.equal(getShortSubjectLabel("OS & Networks Lab"), "OSN LAB");
});

test("NITC Slot System 1 electives have zero lab clashes", () => {
  assert.deepEqual(
    SLOT_MAP["F"].cells.map((c) => `${c.day}_${c.periodId}`),
    ["MON_P1", "TUE_P10", "THU_P1"],
  );
  assert.deepEqual(
    SLOT_MAP["G"].cells.map((c) => `${c.day}_${c.periodId}`),
    ["MON_P10", "WED_P1", "THU_P10"],
  );
  assert.equal(detectSlotConflicts(["G"], sampleSubjects).length, 0);
  const labClash = detectSlotConflicts(["PA1"], sampleSubjects);
  assert.equal(labClash.length, 1);
  assert.equal(labClash[0].periodId, "P8");
  const selfClash = detectSlotConflicts(["P1", "PA1"], []);
  assert.equal(selfClash.length, 1);
  assert.equal(selfClash[0].isSelfConflict, true);
});

test("Extra-to-Regular week transition handles all weeks cleanly", () => {
  const prevWed = "2026-12-30";
  const thisMon = "2027-01-04";
  const thisWed = "2027-01-06";
  const nextMon = "2027-01-11";
  const nextWed = "2027-01-13";
  assert.equal(getNextMondayIso(thisWed), nextMon);

  const partial: Subject = {
    id: "sub_partial",
    name: "Compiler Design",
    instructor: "",
    slots: ["A1"],
    slotEffectiveFrom: {},
    color: "COBALT",
    targetAttendance: 80,
    createdAt: "",
  };
  const extra: ScheduleOverride = {
    id: "ov_extra",
    type: "EXTRA",
    subjectId: "sub_partial",
    originalDate: "",
    originalPeriodId: null,
    originalSlotCode: "",
    newDate: thisWed,
    newPeriodId: "P5",
    reason: "First A1+ extra lecture",
    createdAt: "",
  };
  const transitions = findMatchingExtraOverridesForSlots(
    "sub_partial",
    ["A1+"],
    [extra],
    thisMon,
  );
  assert.equal(transitions.length, 1);
  assert.equal(transitions[0].recommendedEffectiveFrom, nextMon);

  const updated: Subject = {
    ...partial,
    slots: ["A1", "A1+"],
    slotEffectiveFrom: { "A1+": nextMon },
  };

  assert.equal(
    resolveSessionsForDate(prevWed, [updated], [extra], []).filter((s) => s.periodId === "P5")
      .length,
    0,
  );
  const wedNow = resolveSessionsForDate(thisWed, [updated], [extra], []).filter(
    (s) => s.periodId === "P5",
  );
  assert.equal(wedNow.length, 1);
  assert.equal(wedNow[0].state, "EXTRA");

  const wedNext = resolveSessionsForDate(nextWed, [updated], [extra], []).filter(
    (s) => s.periodId === "P5",
  );
  assert.equal(wedNext.length, 1);
  assert.equal(wedNext[0].state, "SCHEDULED");
  assert.equal(wedNext[0].slotCode, "A1+");
});

test("NITC Winter 2026-27 Academic Calendar has exact 65 days and Friday TT swaps", () => {
  assert.equal(Object.keys(INSTRUCTIONAL_DAY_NUMBERS).length, 65);
  assert.equal(INSTRUCTIONAL_DAY_NUMBERS["2026-12-29"], 1);
  assert.equal(INSTRUCTIONAL_DAY_NUMBERS["2027-01-01"], 4);
  assert.equal(INSTRUCTIONAL_DAY_NUMBERS["2027-03-29"], 51);
  assert.equal(INSTRUCTIONAL_DAY_NUMBERS["2027-04-20"], 65);

  assert.equal(resolveAcademicDay("2027-01-15").kind, "HOLIDAY");
  assert.equal(resolveAcademicDay("2027-02-16").kind, "MID_SEM");
  assert.equal(resolveAcademicDay("2027-03-19").kind, "FEST");
  assert.equal(resolveAcademicDay("2027-04-21").kind, "BUFFER");

  // Mar 29 (Mon) follows Friday's TT -> OS at P3 (10:00), DBMS at P4 (11:00), NO Monday P1 lab
  const mar29 = resolveSessionsForDate("2027-03-29", sampleSubjects, [], []);
  assert.equal(mar29.find((s) => s.subject.id === "sub_os")?.periodId, "P3");
  assert.equal(mar29.find((s) => s.subject.id === "sub_dbms")?.periodId, "P4");
  assert.equal(mar29.find((s) => s.subject.id === "sub_lab"), undefined);

  // Extra class on Pongal still renders, weekend expands
  const week = resolveWeekSessions(
    "2027-01-04",
    sampleSubjects,
    [
      {
        id: "ov_sat",
        type: "EXTRA",
        subjectId: "sub_os",
        originalDate: "",
        originalPeriodId: null,
        originalSlotCode: "",
        newDate: "2027-01-09",
        newPeriodId: "P3",
        reason: "Saturday extra",
        createdAt: "",
      },
    ],
    [],
  );
  assert.equal(week.includeSaturday, true);
  assert.equal(week.includeSunday, false);

  // Extra class overlap check
  const dup = checkExtraClassOverlap("sub_os", "2027-01-04", "P2", sampleSubjects, []);
  assert.equal(dup.isDuplicateSameSubject, true);
});

test("Attendance math matches exact canMiss and mustAttend margins", () => {
  const baseRecords: AttendanceRecord[] = [
    ...Array.from({ length: 8 }, (_, i) => ({
      id: buildAttendanceRecordId(`2027-01-0${i + 1}`, "P2", "sub_os"),
      subjectId: "sub_os",
      date: `2027-01-0${i + 1}`,
      periodId: "P2" as const,
      slotCode: "A1",
      status: "PRESENT" as const,
      note: "",
      updatedAt: "",
    })),
    { id: "a1", subjectId: "sub_os", date: "2027-01-11", periodId: "P2", slotCode: "A1", status: "ABSENT", note: "", updatedAt: "" },
    { id: "a2", subjectId: "sub_os", date: "2027-01-12", periodId: "P2", slotCode: "A1", status: "ABSENT", note: "", updatedAt: "" },
    { id: "nt", subjectId: "sub_os", date: "2027-01-13", periodId: "P2", slotCode: "A1", status: "NOT_TAKEN", note: "", updatedAt: "" },
    { id: "cn", subjectId: "sub_os", date: "2027-01-14", periodId: "P2", slotCode: "A1", status: "CANCELED", note: "", updatedAt: "" },
  ];

  const stats80 = computeSubjectAttendance(sampleSubjects[0], baseRecords, [], 80);
  assert.equal(stats80.conducted, 10);
  assert.equal(stats80.percentage, 80);
  assert.equal(stats80.health, "BORDERLINE");
  assert.equal(stats80.canMiss, 0);
  assert.equal(stats80.mustAttend, 0);

  const statsShort = computeSubjectAttendance(
    sampleSubjects[0],
    [
      ...baseRecords,
      { id: "a3", subjectId: "sub_os", date: "2027-01-18", periodId: "P2", slotCode: "A1", status: "ABSENT", note: "", updatedAt: "" },
    ],
    [],
    80,
  );
  assert.equal(statsShort.health, "SHORTAGE");
  assert.equal(statsShort.mustAttend, 4);
});

test("Friend QR codec round-trips identically to Android", () => {
  const qr = encodeMySchedule({
    myId: "uid_kamesh_123",
    displayName: "Kamesh",
    note: "CSE S6",
    subjects: sampleSubjects,
  });
  assert.ok(qr.startsWith("slotone://friend/v1?d="));
  const decoded = decodeFriendPayload(qr);
  assert.equal(decoded.id, "uid_kamesh_123");
  assert.equal(decoded.name, "Kamesh");
  assert.equal(decoded.courses.length, 3);
  assert.deepEqual(decoded.courses[0].slots, ["A1", "A1+"]);
  assert.equal(decoded.courses[0].color, "COBALT");
});

test("Strict ISO date validation rejects impossible dates", () => {
  assert.equal(isValidIsoDate("2027-03-29"), true);
  assert.equal(isValidIsoDate("2028-02-29"), true);
  assert.equal(isValidIsoDate("2027-02-29"), false);
  assert.equal(isValidIsoDate("2027-02-30"), false);
  assert.equal(isValidIsoDate("2027-13-01"), false);
  assert.equal(isValidIsoDate("2027-04-31"), false);
});

test("Day summary and weekly load insights match expected totals", () => {
  const week = resolveWeekSessions("2027-01-04", sampleSubjects, [], []);
  const monSummary = computeDaySummary("2027-01-04", week.days[0].sessions, []);
  assert.equal(monSummary.activeClasses, 3); // OS (A1), DBMS (B1), Lab (P1)
  assert.equal(monSummary.totalClassMinutes, 50 + 50 + 170);

  const load = computeWeeklyLoad(week, []);
  assert.equal(load.labSessionCount, 1);
  assert.ok(load.totalActiveSessions >= 7);
  assert.ok(load.totalClassHours > 6);
});

test("NITC Campus Tools: Bus, per-mess rotations, Pure Veg, and Cravebox", () => {
  const stops = getBusStopsInfo();
  assert.ok(stops.stops.includes("Mega Boys Hostel"));
  assert.ok(stops.tripCountsByStop["Mega Boys Hostel"] > 20);

  // Weekday next bus from alias "MBH"
  const weekdayBus = getNextBuses({ from: "MBH", date: "2027-01-04", at: "07:25", limit: 3 });
  assert.equal(weekdayBus.isWeekend, false);
  assert.equal(weekdayBus.from, "Mega Boys Hostel");
  assert.equal(weekdayBus.next?.departAt, "07:30");

  // Weekend rolls service date forward to Monday
  const satBus = getNextBuses({ from: "East", date: "2027-01-09", at: "08:00" });
  assert.equal(satBus.isWeekend, true);
  assert.equal(satBus.next, null);
  assert.equal(satBus.nextServiceDate, "2027-01-11");

  // Mess rotations differ per mess & Pure Veg messes are detected
  assert.equal(cycleDayForMess("A", "2027-01-04"), 1); // Monday -> Cycle 1
  assert.equal(cycleDayForMess("MBH2-1", "2027-01-04"), 6); // Monday -> Cycle 6
  assert.equal(isPureVegMess("E"), true);
  assert.equal(isPureVegMess("MBH2-3"), true);
  assert.equal(isPureVegMess("MBH2-1"), false);

  const dosaHits = searchMessDishes({ query: "Dosa", messCode: "MBH2-1" });
  assert.ok(dosaHits.matchCount > 0);

  // Cravebox machines & stock
  const machines = listCraveboxMachines();
  assert.equal(machines.count, 8);
  const mbh2Stock = getCraveboxStock({ machine: "mbh2" });
  assert.ok("items" in mbh2Stock && Array.isArray(mbh2Stock.items) && mbh2Stock.items.length > 0);
  const snackSearch = getCraveboxStock({ machine: "all", query: "cake", maxPrice: 50 });
  assert.ok(
    "machinesMatched" in snackSearch &&
      typeof snackSearch.machinesMatched === "number" &&
      snackSearch.machinesMatched > 0,
  );
});

test("End-to-end Streamable HTTP MCP server v2 enforces auth, resources, prompts, tools & concurrency", async () => {
  const tmpDir = fs.mkdtempSync(path.join(os.tmpdir(), "slotone-mcp-test-"));
  const port = 13847 + Math.floor(Math.random() * 1000);
  const token = "test-secret-token-123";
  const entry = path.resolve("dist/src/index.js");

  const proc = spawn(process.execPath, [entry], {
    env: {
      ...process.env,
      SLOTONE_DATA_DIR: tmpDir,
      SLOTONE_MCP_HOST: "127.0.0.1",
      SLOTONE_MCP_PORT: String(port),
      SLOTONE_MCP_TOKEN: token,
    },
    stdio: ["ignore", "pipe", "pipe"],
  });

  try {
    // Wait for /health
    let healthBody: Record<string, unknown> | null = null;
    for (let i = 0; i < 40; i++) {
      try {
        const res = await fetch(`http://127.0.0.1:${port}/health`);
        if (res.ok) {
          healthBody = (await res.json()) as Record<string, unknown>;
          break;
        }
      } catch {
        // retry
      }
      await new Promise((r) => setTimeout(r, 100));
    }
    assert.ok(healthBody, "MCP HTTP server failed to start");
    assert.equal(healthBody.version, SERVER_VERSION);
    assert.equal((healthBody.capabilities as { tools: number }).tools, SLOTONE_TOOL_COUNT);

    // HEAD /health must return 200
    const headRes = await fetch(`http://127.0.0.1:${port}/health`, { method: "HEAD" });
    assert.equal(headRes.status, 200);

    // Unauthorized request must be rejected with 401
    const unauthRes = await fetch(`http://127.0.0.1:${port}/mcp`, {
      method: "POST",
      headers: { "Content-Type": "application/json", Accept: "application/json, text/event-stream" },
      body: JSON.stringify({ jsonrpc: "2.0", id: 1, method: "tools/list", params: {} }),
    });
    assert.equal(unauthRes.status, 401);

    // Invalid JSON must return 400 JSON-RPC -32700
    const badJsonRes = await fetch(`http://127.0.0.1:${port}/mcp`, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        Accept: "application/json, text/event-stream",
        Authorization: `Bearer ${token}`,
      },
      body: "{not-json",
    });
    assert.equal(badJsonRes.status, 400);
    const badJsonBody = (await badJsonRes.json()) as { error: { code: number } };
    assert.equal(badJsonBody.error.code, -32700);

    // GET /mcp must return 405 with Allow header
    const getMcpRes = await fetch(`http://127.0.0.1:${port}/mcp`, {
      method: "GET",
      headers: { Authorization: `Bearer ${token}` },
    });
    assert.equal(getMcpRes.status, 405);
    assert.equal(getMcpRes.headers.get("allow"), "POST, OPTIONS");

    async function callMcp(id: number, method: string, params: Record<string, unknown>) {
      const res = await fetch(`http://127.0.0.1:${port}/mcp`, {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          Accept: "application/json, text/event-stream",
          Authorization: `Bearer ${token}`,
        },
        body: JSON.stringify({ jsonrpc: "2.0", id, method, params }),
      });
      assert.equal(res.status, 200, `Expected 200 for ${method}, got ${res.status}`);
      const ctype = res.headers.get("content-type") || "";
      const text = await res.text();
      if (ctype.includes("text/event-stream")) {
        const dataLine = text
          .split("\n")
          .find((l) => l.startsWith("data: "));
        assert.ok(dataLine, `No SSE data line in response: ${text}`);
        return JSON.parse(dataLine.slice(6));
      }
      return JSON.parse(text);
    }

    // Initialize handshake: instructions + capabilities
    const initResp = await callMcp(1, "initialize", {
      protocolVersion: "2025-03-26",
      capabilities: {},
      clientInfo: { name: "slotone-test", version: "1.0.0" },
    });
    assert.equal(initResp.result.serverInfo.version, SERVER_VERSION);
    assert.ok(typeof initResp.result.instructions === "string" && initResp.result.instructions.includes("NITC"));

    // JSON-RPC notifications (e.g. notifications/initialized) must be accepted cleanly (202)
    const notifRes = await fetch(`http://127.0.0.1:${port}/mcp`, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        Accept: "application/json, text/event-stream",
        Authorization: `Bearer ${token}`,
      },
      body: JSON.stringify({ jsonrpc: "2.0", method: "notifications/initialized", params: {} }),
    });
    assert.equal(notifRes.status, 202);

    // List tools + check count & annotations
    const listResp = await callMcp(2, "tools/list", {});
    const tools = listResp.result.tools as Array<{
      name: string;
      title?: string;
      annotations?: { readOnlyHint?: boolean; destructiveHint?: boolean };
    }>;
    assert.equal(tools.length, SLOTONE_TOOL_COUNT);
    const todayTool = tools.find((t) => t.name === "get_today_overview");
    assert.equal(todayTool?.annotations?.readOnlyHint, true);
    const delTool = tools.find((t) => t.name === "delete_subject");
    assert.equal(delTool?.annotations?.destructiveHint, true);
    assert.ok(tools.some((t) => t.name === "get_next_bus"));
    assert.ok(tools.some((t) => t.name === "get_mess_menu"));
    assert.ok(tools.some((t) => t.name === "get_laundry_status"));
    assert.ok(tools.some((t) => t.name === "get_cravebox_stock"));
    assert.ok(tools.some((t) => t.name === "mark_day_attendance"));

    // List resources, resource templates, and prompts
    const resList = await callMcp(3, "resources/list", {});
    assert.ok((resList.result.resources as unknown[]).length >= 12);
    const tplList = await callMcp(4, "resources/templates/list", {});
    assert.equal((tplList.result.resourceTemplates as unknown[]).length, 3);
    const promptList = await callMcp(5, "prompts/list", {});
    assert.equal((promptList.result.prompts as unknown[]).length, 5);

    const promptGet = await callMcp(6, "prompts/get", {
      name: "daily-briefing",
      arguments: { includeCampus: "yes" },
    });
    assert.ok(promptGet.result.messages[0].content.text.includes("get_today_overview"));

    // Add courses
    const addResp = await callMcp(7, "tools/call", {
      name: "add_subject",
      arguments: { name: "Operating Systems", slots: ["A1", "A1+"], instructor: "Dr. Priya" },
    });
    const added = JSON.parse(addResp.result.content[0].text);
    assert.equal(added.saved, true);
    assert.equal(added.subject.name, "Operating Systems");

    await callMcp(8, "tools/call", {
      name: "add_subject",
      arguments: { name: "Operating Research", slots: ["B1"] },
    });

    // Ambiguous partial name must return helpful disambiguation error
    const ambigResp = await callMcp(9, "tools/call", {
      name: "get_attendance_summary",
      arguments: { subjectIdOrName: "Operating" },
    });
    assert.equal(ambigResp.result.isError, true);
    assert.ok(ambigResp.result.content[0].text.includes("Ambiguous"));

    // Check Friday-TT swap day schedule (2027-03-29) via tool AND resource template
    const swapResp = await callMcp(10, "tools/call", {
      name: "get_day_schedule",
      arguments: { date: "2027-03-29" },
    });
    const swapData = JSON.parse(swapResp.result.content[0].text);
    assert.equal(swapData.academicDay.isTimetableSwap, true);
    assert.equal(swapData.sessions[0].periodId, "P3");
    assert.equal(swapData.summary.activeClasses, 2);

    const resRead = await callMcp(11, "resources/read", {
      uri: "slotone://schedule/2027-03-29",
    });
    const resSwap = JSON.parse(resRead.result.contents[0].text);
    assert.equal(resSwap.academicDay.isTimetableSwap, true);

    // Auto-resolved periodId on mark_attendance (no periodId passed!)
    const autoMark = await callMcp(12, "tools/call", {
      name: "mark_attendance",
      arguments: { subjectIdOrName: "Operating Systems", date: "2027-01-04", status: "PRESENT" },
    });
    const autoMarked = JSON.parse(autoMark.result.content[0].text);
    assert.equal(autoMarked.saved, true);
    assert.equal(autoMarked.record.periodId, "P2");

    // Batch mark_day_attendance on Thursday 2027-01-07 (OS at P3, OR at P4) with excludeSubjects
    const dayMark = await callMcp(13, "tools/call", {
      name: "mark_day_attendance",
      arguments: {
        date: "2027-01-07",
        status: "PRESENT",
        excludeSubjects: ["Operating Research"],
      },
    });
    const dayMarked = JSON.parse(dayMark.result.content[0].text);
    assert.equal(dayMarked.markedCount, 1);
    assert.equal(dayMarked.records[0].subjectName, "Operating Systems");
    assert.equal(dayMarked.records[0].periodId, "P4");

    // Concurrent parallel writes must not race or corrupt workspace file
    const parallelWrites = await Promise.all(
      ["2027-01-11", "2027-01-12", "2027-01-13", "2027-01-14"].map((d, idx) =>
        callMcp(20 + idx, "tools/call", {
          name: "mark_attendance",
          arguments: { subjectIdOrName: "Operating Systems", date: d, periodId: "P2", status: "PRESENT" },
        }),
      ),
    );
    for (const r of parallelWrites) {
      assert.equal(JSON.parse(r.result.content[0].text).saved, true);
    }
    const attResp = await callMcp(30, "tools/call", {
      name: "get_attendance_summary",
      arguments: { subjectIdOrName: "Operating Systems" },
    });
    const att = JSON.parse(attResp.result.content[0].text);
    assert.equal(att.present, 6);
    assert.equal(att.percentage, 100);

    // Campus tool calls over MCP
    const busResp = await callMcp(31, "tools/call", {
      name: "get_next_bus",
      arguments: { from: "MBH", date: "2027-01-04", at: "08:00", limit: 2 },
    });
    const busData = JSON.parse(busResp.result.content[0].text);
    assert.equal(busData.upcoming.length, 2);

    const craveResp = await callMcp(32, "tools/call", {
      name: "get_cravebox_stock",
      arguments: { machine: "mbh2", query: "cake" },
    });
    const craveData = JSON.parse(craveResp.result.content[0].text);
    assert.ok(craveData.returnedCount > 0);

    // Add task & check upcoming deadlines
    await callMcp(33, "tools/call", {
      name: "add_task",
      arguments: { title: "Submit OS Assignment", dueDate: "2027-01-12", category: "ASSIGNMENT", priority: "HIGH" },
    });
    const tasksResp = await callMcp(34, "tools/call", {
      name: "list_tasks",
      arguments: { filter: "pending" },
    });
    const tasks = JSON.parse(tasksResp.result.content[0].text);
    assert.equal(tasks.count, 1);
    assert.equal(tasks.tasks[0].title, "Submit OS Assignment");
  } finally {
    proc.kill();
    fs.rmSync(tmpDir, { recursive: true, force: true });
  }
});
