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
  computeSubjectAttendance,
  detectSlotConflicts,
  findMatchingExtraOverridesForSlots,
  getNextMondayIso,
  resolveSessionsForDate,
  resolveWeekSessions,
} from "../src/timetableEngine.js";
import { decodeFriendPayload, encodeMySchedule } from "../src/friendQrCodec.js";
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

test("End-to-end Streamable HTTP MCP server enforces auth and executes SlotOne tools", async () => {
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
    let healthy = false;
    for (let i = 0; i < 40; i++) {
      try {
        const res = await fetch(`http://127.0.0.1:${port}/health`);
        if (res.ok) {
          healthy = true;
          break;
        }
      } catch {
        // retry
      }
      await new Promise((r) => setTimeout(r, 100));
    }
    assert.equal(healthy, true, "MCP HTTP server failed to start");

    // Unauthorized request must be rejected with 401
    const unauthRes = await fetch(`http://127.0.0.1:${port}/mcp`, {
      method: "POST",
      headers: { "Content-Type": "application/json", Accept: "application/json, text/event-stream" },
      body: JSON.stringify({ jsonrpc: "2.0", id: 1, method: "tools/list", params: {} }),
    });
    assert.equal(unauthRes.status, 401);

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

    // List tools
    const listResp = await callMcp(1, "tools/list", {});
    const toolNames = (listResp.result.tools as Array<{ name: string }>).map((t) => t.name);
    assert.ok(toolNames.includes("get_today_overview"));
    assert.ok(toolNames.includes("add_subject"));
    assert.ok(toolNames.includes("mark_attendance"));
    assert.ok(toolNames.includes("find_free_together"));
    assert.ok(toolNames.length >= 24, `Expected >=24 tools, got ${toolNames.length}`);

    // Add a course
    const addResp = await callMcp(2, "tools/call", {
      name: "add_subject",
      arguments: { name: "Operating Systems", slots: ["A1", "A1+"], instructor: "Dr. Priya" },
    });
    const added = JSON.parse(addResp.result.content[0].text);
    assert.equal(added.saved, true);
    assert.equal(added.subject.name, "Operating Systems");

    // Check Friday-TT swap day schedule (2027-03-29)
    const swapResp = await callMcp(3, "tools/call", {
      name: "get_day_schedule",
      arguments: { date: "2027-03-29" },
    });
    const swapData = JSON.parse(swapResp.result.content[0].text);
    assert.equal(swapData.academicDay.isTimetableSwap, true);
    assert.equal(swapData.sessions[0].periodId, "P3");

    // Mark attendance & check summary
    await callMcp(4, "tools/call", {
      name: "mark_attendance",
      arguments: { subjectIdOrName: "Operating Systems", date: "2027-01-04", periodId: "P2", status: "PRESENT" },
    });
    const attResp = await callMcp(5, "tools/call", {
      name: "get_attendance_summary",
      arguments: {},
    });
    const att = JSON.parse(attResp.result.content[0].text);
    assert.equal(att.present, 1);
    assert.equal(att.percentage, 100);

    // Add task & list
    await callMcp(6, "tools/call", {
      name: "add_task",
      arguments: { title: "Submit OS Assignment", dueDate: "2027-01-12", category: "ASSIGNMENT", priority: "HIGH" },
    });
    const tasksResp = await callMcp(7, "tools/call", {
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
