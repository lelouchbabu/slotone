import crypto from "node:crypto";
import fs from "node:fs";
import path from "node:path";
import {
  AcademicCalendarOverride,
  AcademicDayKind,
  AttendanceRecord,
  AttendanceStatus,
  FriendProfile,
  PeriodId,
  ScheduleOverride,
  StudentTask,
  Subject,
  SubjectColorId,
  TaskCategory,
  TaskPriority,
  UserSettings,
  WeekdayKey,
  WorkspaceSnapshot,
  defaultSettings,
  emptyWorkspace,
} from "./models.js";
import { FirebaseCloudClient } from "./firebaseSync.js";
import { SLOT_MAP } from "./nitcSlots.js";
import {
  buildAttendanceRecordId,
  checkExtraClassOverlap,
  detectSlotConflicts,
  findMatchingExtraOverridesForSlots,
  isCancelOverrideApplicable,
  resolveSessionsForDate,
  todayIsoIst,
} from "./timetableEngine.js";
import { decodeFriendPayload, SHARE_KEY_REGEX } from "./friendQrCodec.js";

const PULL_TTL_MS = 10_000;

export class WorkspaceStore {
  public readonly dataDir: string;
  public readonly workspaceFile: string;
  public readonly firebase: FirebaseCloudClient;

  private snapshot: WorkspaceSnapshot;
  private lastPullMs = 0;
  private lastPullError: string | null = null;

  constructor(dataDir: string) {
    this.dataDir = path.resolve(dataDir);
    fs.mkdirSync(this.dataDir, { recursive: true });
    this.workspaceFile = path.join(this.dataDir, "slotone_workspace_v3.json");
    this.firebase = new FirebaseCloudClient(this.dataDir);
    this.snapshot = this.loadLocal();
  }

  private loadLocal(): WorkspaceSnapshot {
    if (!fs.existsSync(this.workspaceFile)) {
      return emptyWorkspace();
    }
    try {
      const raw = JSON.parse(fs.readFileSync(this.workspaceFile, "utf8")) as Partial<WorkspaceSnapshot>;
      return {
        version: 3,
        settings: { ...defaultSettings(), ...(raw.settings ?? {}) },
        subjects: Array.isArray(raw.subjects) ? raw.subjects : [],
        overrides: Array.isArray(raw.overrides) ? raw.overrides : [],
        attendance: Array.isArray(raw.attendance) ? raw.attendance : [],
        notifications: Array.isArray(raw.notifications) ? raw.notifications : [],
        calendarOverrides: Array.isArray(raw.calendarOverrides) ? raw.calendarOverrides : [],
        friends: Array.isArray(raw.friends) ? raw.friends : [],
        tasks: Array.isArray(raw.tasks) ? raw.tasks : [],
      };
    } catch {
      return emptyWorkspace();
    }
  }

  private saveLocal(): void {
    const tmp = `${this.workspaceFile}.tmp`;
    fs.writeFileSync(tmp, JSON.stringify(this.snapshot, null, 2), "utf8");
    fs.renameSync(tmp, this.workspaceFile);
  }

  public getCachedSnapshot(): WorkspaceSnapshot {
    return this.snapshot;
  }

  public async ensureFresh(force = false): Promise<WorkspaceSnapshot> {
    if (!this.firebase.isConfigured()) {
      return this.snapshot;
    }
    if (!force && Date.now() - this.lastPullMs < PULL_TTL_MS) {
      return this.snapshot;
    }
    try {
      const remote = await this.firebase.pullWorkspace();
      if (remote.settings) {
        this.snapshot.settings = {
          ...this.snapshot.settings,
          targetAttendance: remote.settings.targetAttendance,
          semesterName: remote.settings.semesterName,
          notificationsEnabled: false,
        };
      }
      this.snapshot.subjects = remote.subjects;
      this.snapshot.overrides = remote.overrides;
      this.snapshot.attendance = remote.attendance;
      this.lastPullMs = Date.now();
      this.lastPullError = null;
      this.saveLocal();
    } catch (e) {
      this.lastPullError = (e as Error).message;
    }
    return this.snapshot;
  }

  public async refreshLiveFriends(): Promise<void> {
    if (!this.firebase.isConfigured()) return;
    let changed = false;
    for (let i = 0; i < this.snapshot.friends.length; i++) {
      const f = this.snapshot.friends[i];
      if (!f.shareKey || !SHARE_KEY_REGEX.test(f.shareKey)) continue;
      try {
        const res = await this.firebase.fetchLiveFriendShare(f.shareKey);
        if (res.schedule) {
          this.snapshot.friends[i] = {
            ...f,
            schedule: res.schedule,
            courses: res.schedule.courses.map((c) => ({
              name: c.name,
              slots: c.slots,
              color: c.color,
            })),
            updatedAt: res.updatedAt ?? f.updatedAt,
          };
          changed = true;
        }
      } catch {
        // Keep last cached copy
      }
    }
    if (changed) this.saveLocal();
  }

  public getSyncStatus() {
    return {
      firebase: this.firebase.getStatus(),
      lastPullAt: this.lastPullMs ? new Date(this.lastPullMs).toISOString() : null,
      lastPullError: this.lastPullError,
      localWorkspaceFile: this.workspaceFile,
      counts: {
        subjects: this.snapshot.subjects.length,
        overrides: this.snapshot.overrides.length,
        attendance: this.snapshot.attendance.length,
        tasks: this.snapshot.tasks.length,
        friends: this.snapshot.friends.length,
        calendarOverrides: this.snapshot.calendarOverrides.length,
      },
      note: this.firebase.isConfigured()
        ? "Subjects, overrides, attendance, and settings sync live with SlotOne Android via Firebase. Tasks, friends, and custom calendar overrides are stored locally on this server."
        : "Running in local-only mode. Connect Firebase at /setup to sync live with your SlotOne Android app.",
    };
  }

  public findSubject(subjectIdOrName: string): Subject | undefined {
    const q = subjectIdOrName.trim();
    if (!q) return undefined;
    const exactId = this.snapshot.subjects.find((s) => s.id === q);
    if (exactId) return exactId;
    const lower = q.toLowerCase();
    const exactName = this.snapshot.subjects.find((s) => s.name.toLowerCase() === lower);
    if (exactName) return exactName;
    const partial = this.snapshot.subjects.filter((s) => s.name.toLowerCase().includes(lower));
    return partial.length === 1 ? partial[0] : undefined;
  }

  public async addOrUpdateSubject(params: {
    id?: string;
    name: string;
    instructor?: string;
    slots: string[];
    slotEffectiveFrom?: Record<string, string>;
    color?: SubjectColorId;
    targetAttendance?: number;
    allowConflicts?: boolean;
  }) {
    await this.ensureFresh();
    const isNew = !params.id;
    const existing = params.id ? this.snapshot.subjects.find((s) => s.id === params.id) : undefined;
    if (!isNew && !existing) {
      throw new Error(`Subject not found: ${params.id}`);
    }

    const cleanSlots = Array.from(new Set(params.slots.map((s) => s.trim().toUpperCase())));
    if (cleanSlots.length === 0) {
      throw new Error("At least one NITC Slot 1 code is required (e.g. A1, B1, P1).");
    }
    const invalidSlots = cleanSlots.filter((s) => !SLOT_MAP[s]);
    if (invalidSlots.length > 0) {
      throw new Error(
        `Invalid NITC Slot 1 code(s): ${invalidSlots.join(", ")}. Use list_nitc_slots to see valid codes.`,
      );
    }

    const conflicts = detectSlotConflicts(cleanSlots, this.snapshot.subjects, existing?.id);
    if (conflicts.length > 0 && !params.allowConflicts) {
      return {
        saved: false,
        conflicts,
        message: "Slot conflict detected. Resolve conflicts or pass allowConflicts=true to save anyway.",
      };
    }

    const resolvedId =
      existing?.id ?? `sub_${Date.now()}_${crypto.randomUUID().slice(0, 4)}`;

    const newlyAddedSlots = existing
      ? cleanSlots.filter((s) => !existing.slots.includes(s))
      : [];
    const transitions = existing
      ? findMatchingExtraOverridesForSlots(
          existing.id,
          newlyAddedSlots,
          this.snapshot.overrides,
          todayIsoIst(),
          this.snapshot.calendarOverrides,
          this.snapshot.settings.respectAcademicCalendar,
        )
      : [];

    const effInput: Record<string, string> = {
      ...(existing?.slotEffectiveFrom ?? {}),
      ...(params.slotEffectiveFrom ?? {}),
    };
    for (const t of transitions) {
      if (!effInput[t.slotCode]) {
        effInput[t.slotCode] = t.recommendedEffectiveFrom;
      }
    }
    const cleanedEff: Record<string, string> = {};
    for (const [k, v] of Object.entries(effInput)) {
      if (cleanSlots.includes(k) && v && /^\d{4}-\d{2}-\d{2}$/.test(v)) {
        cleanedEff[k] = v;
      }
    }

    const fullSubject: Subject = {
      id: resolvedId,
      name: params.name.trim().slice(0, 80),
      instructor: (params.instructor ?? existing?.instructor ?? "").trim().slice(0, 80),
      slots: cleanSlots,
      slotEffectiveFrom: cleanedEff,
      color: params.color ?? existing?.color ?? "COBALT",
      targetAttendance: Math.max(
        1,
        Math.min(100, params.targetAttendance ?? existing?.targetAttendance ?? this.snapshot.settings.targetAttendance),
      ),
      createdAt: existing?.createdAt || new Date().toISOString(),
    };

    const today = todayIsoIst();
    const orphanedOverrideIds: string[] = [];
    if (!isNew) {
      for (const ov of this.snapshot.overrides) {
        if (
          ov.type === "CANCEL" &&
          ov.subjectId === resolvedId &&
          ov.originalDate >= today &&
          !isCancelOverrideApplicable(
            ov,
            [fullSubject],
            this.snapshot.calendarOverrides,
            this.snapshot.settings.respectAcademicCalendar,
          )
        ) {
          orphanedOverrideIds.push(ov.id);
        }
      }
    }

    if (isNew) {
      this.snapshot.subjects.push(fullSubject);
    } else {
      this.snapshot.subjects = this.snapshot.subjects.map((s) =>
        s.id === resolvedId ? fullSubject : s,
      );
      if (orphanedOverrideIds.length > 0) {
        const orphanSet = new Set(orphanedOverrideIds);
        this.snapshot.overrides = this.snapshot.overrides.filter((o) => !orphanSet.has(o.id));
      }
    }
    this.saveLocal();

    let syncedToCloud = false;
    if (this.firebase.isConfigured()) {
      await this.firebase.upsertSubject(fullSubject, isNew);
      for (const ovId of orphanedOverrideIds) {
        await this.firebase.deleteOverride(ovId).catch(() => {});
      }
      syncedToCloud = true;
    }

    return {
      saved: true,
      isNew,
      subject: fullSubject,
      extraToRegularTransitionsApplied: transitions,
      orphanedCancelsRemoved: orphanedOverrideIds.length,
      syncedToCloud,
    };
  }

  public async deleteSubject(subjectIdOrName: string) {
    await this.ensureFresh();
    const target = this.findSubject(subjectIdOrName);
    if (!target) throw new Error(`Subject not found: ${subjectIdOrName}`);

    const relatedOverrides = this.snapshot.overrides.filter((o) => o.subjectId === target.id);
    const relatedAttendance = this.snapshot.attendance.filter((a) => a.subjectId === target.id);

    this.snapshot.subjects = this.snapshot.subjects.filter((s) => s.id !== target.id);
    this.snapshot.overrides = this.snapshot.overrides.filter((o) => o.subjectId !== target.id);
    this.snapshot.attendance = this.snapshot.attendance.filter((a) => a.subjectId !== target.id);
    this.saveLocal();

    let syncedToCloud = false;
    if (this.firebase.isConfigured()) {
      await this.firebase.deleteSubject(target.id);
      for (const ov of relatedOverrides) {
        await this.firebase.deleteOverride(ov.id).catch(() => {});
      }
      for (const att of relatedAttendance) {
        await this.firebase.deleteAttendance(att.id).catch(() => {});
      }
      syncedToCloud = true;
    }

    return {
      deleted: true,
      subject: target,
      removedOverrides: relatedOverrides.length,
      removedAttendanceRecords: relatedAttendance.length,
      syncedToCloud,
    };
  }

  public async cancelClass(params: {
    subjectIdOrName: string;
    date: string;
    periodId: PeriodId;
    reason?: string;
  }) {
    await this.ensureFresh();
    const subject = this.findSubject(params.subjectIdOrName);
    if (!subject) throw new Error(`Subject not found: ${params.subjectIdOrName}`);

    const daySessions = resolveSessionsForDate(
      params.date,
      this.snapshot.subjects,
      this.snapshot.overrides,
      this.snapshot.attendance,
      this.snapshot.calendarOverrides,
      this.snapshot.settings.respectAcademicCalendar,
    );
    const match = daySessions.find(
      (s) => s.subject.id === subject.id && s.periodId === params.periodId && s.state === "SCHEDULED",
    );
    if (!match) {
      throw new Error(
        `No scheduled regular class found for ${subject.name} on ${params.date} at ${params.periodId}.`,
      );
    }

    const existingCancels = this.snapshot.overrides.filter(
      (ov) =>
        ov.type === "CANCEL" &&
        ov.subjectId === subject.id &&
        ov.originalDate === params.date &&
        ov.originalPeriodId === params.periodId,
    );
    const removedAtt = this.snapshot.attendance.find(
      (a) => a.id === match.instanceId && a.status !== "CANCELED",
    );

    const override: ScheduleOverride = {
      id: `ov_${Date.now()}_${crypto.randomUUID().slice(0, 4)}`,
      type: "CANCEL",
      subjectId: subject.id,
      originalDate: params.date,
      originalPeriodId: params.periodId,
      originalSlotCode: match.slotCode,
      newDate: "",
      newPeriodId: null,
      reason: (params.reason ?? "").trim().slice(0, 160),
      createdAt: new Date().toISOString(),
    };

    const removeSet = new Set(existingCancels.map((o) => o.id));
    this.snapshot.overrides = this.snapshot.overrides.filter((o) => !removeSet.has(o.id));
    this.snapshot.overrides.push(override);
    if (removedAtt) {
      this.snapshot.attendance = this.snapshot.attendance.filter((a) => a.id !== removedAtt.id);
    }
    this.saveLocal();

    let syncedToCloud = false;
    if (this.firebase.isConfigured()) {
      for (const old of existingCancels) {
        await this.firebase.deleteOverride(old.id).catch(() => {});
      }
      if (removedAtt) {
        await this.firebase.deleteAttendance(removedAtt.id).catch(() => {});
      }
      await this.firebase.createOverride(override);
      syncedToCloud = true;
    }

    return { canceled: true, override, syncedToCloud };
  }

  public async restoreClass(params: {
    overrideId?: string;
    subjectIdOrName?: string;
    date?: string;
    periodId?: PeriodId;
  }) {
    await this.ensureFresh();
    let target: ScheduleOverride | undefined;
    if (params.overrideId) {
      target = this.snapshot.overrides.find(
        (o) => o.id === params.overrideId && o.type === "CANCEL",
      );
    } else if (params.subjectIdOrName && params.date && params.periodId) {
      const sub = this.findSubject(params.subjectIdOrName);
      if (sub) {
        target = this.snapshot.overrides.find(
          (o) =>
            o.type === "CANCEL" &&
            o.subjectId === sub.id &&
            o.originalDate === params.date &&
            o.originalPeriodId === params.periodId,
        );
      }
    }
    if (!target) throw new Error("Matching cancel override not found.");

    this.snapshot.overrides = this.snapshot.overrides.filter((o) => o.id !== target!.id);
    let clearedAttId: string | null = null;
    if (target.originalDate && target.originalPeriodId) {
      const recId = buildAttendanceRecordId(
        target.originalDate,
        target.originalPeriodId,
        target.subjectId,
      );
      if (this.snapshot.attendance.some((a) => a.id === recId && a.status === "CANCELED")) {
        clearedAttId = recId;
        this.snapshot.attendance = this.snapshot.attendance.filter(
          (a) => !(a.id === recId && a.status === "CANCELED"),
        );
      }
    }
    this.saveLocal();

    let syncedToCloud = false;
    if (this.firebase.isConfigured()) {
      await this.firebase.deleteOverride(target.id);
      if (clearedAttId) {
        await this.firebase.deleteAttendance(clearedAttId).catch(() => {});
      }
      syncedToCloud = true;
    }

    return { restored: true, removedOverride: target, syncedToCloud };
  }

  public async addExtraClass(params: {
    subjectIdOrName: string;
    date: string;
    periodId: PeriodId;
    reason?: string;
    allowOverlap?: boolean;
  }) {
    await this.ensureFresh();
    const subject = this.findSubject(params.subjectIdOrName);
    if (!subject) throw new Error(`Subject not found: ${params.subjectIdOrName}`);

    const overlap = checkExtraClassOverlap(
      subject.id,
      params.date,
      params.periodId,
      this.snapshot.subjects,
      this.snapshot.overrides,
      this.snapshot.calendarOverrides,
      this.snapshot.settings.respectAcademicCalendar,
    );
    if (overlap.isDuplicateSameSubject) {
      return {
        added: false,
        reason: overlap.duplicateReason,
        canonicalSlotLabel: overlap.canonicalSlotLabel,
      };
    }
    if (overlap.conflictingSessions.length > 0 && !params.allowOverlap) {
      return {
        added: false,
        conflicts: overlap.conflictingSessions.map((s) => ({
          subjectName: s.subject.name,
          periodId: s.periodId,
          spanPeriods: s.spanPeriods,
          slotCode: s.slotCode,
        })),
        message: "Overlaps another active class. Pass allowOverlap=true to schedule anyway.",
      };
    }

    const override: ScheduleOverride = {
      id: `ov_${Date.now()}_${crypto.randomUUID().slice(0, 4)}`,
      type: "EXTRA",
      subjectId: subject.id,
      originalDate: "",
      originalPeriodId: null,
      originalSlotCode: "",
      newDate: params.date,
      newPeriodId: params.periodId,
      reason: (params.reason ?? "").trim().slice(0, 160),
      createdAt: new Date().toISOString(),
    };
    this.snapshot.overrides.push(override);
    this.saveLocal();

    let syncedToCloud = false;
    if (this.firebase.isConfigured()) {
      await this.firebase.createOverride(override);
      syncedToCloud = true;
    }

    return {
      added: true,
      override,
      canonicalSlotLabel: overlap.canonicalSlotLabel,
      syncedToCloud,
    };
  }

  public async deleteExtraClass(overrideId: string) {
    await this.ensureFresh();
    const target = this.snapshot.overrides.find(
      (o) => o.id === overrideId && o.type === "EXTRA",
    );
    if (!target) throw new Error(`Extra class override not found: ${overrideId}`);

    this.snapshot.overrides = this.snapshot.overrides.filter((o) => o.id !== target.id);
    let clearedAttId: string | null = null;
    if (target.newDate && target.newPeriodId) {
      const recId = buildAttendanceRecordId(target.newDate, target.newPeriodId, target.subjectId);
      if (this.snapshot.attendance.some((a) => a.id === recId)) {
        clearedAttId = recId;
        this.snapshot.attendance = this.snapshot.attendance.filter((a) => a.id !== recId);
      }
    }
    this.saveLocal();

    let syncedToCloud = false;
    if (this.firebase.isConfigured()) {
      await this.firebase.deleteOverride(target.id);
      if (clearedAttId) {
        await this.firebase.deleteAttendance(clearedAttId).catch(() => {});
      }
      syncedToCloud = true;
    }

    return { deleted: true, removedOverride: target, syncedToCloud };
  }

  public async markAttendance(params: {
    subjectIdOrName: string;
    date: string;
    periodId: PeriodId;
    status: AttendanceStatus;
    slotCode?: string;
    note?: string;
  }) {
    await this.ensureFresh();
    const subject = this.findSubject(params.subjectIdOrName);
    if (!subject) throw new Error(`Subject not found: ${params.subjectIdOrName}`);

    // Auto-detect slotCode from resolved session if omitted
    let slotCode = params.slotCode?.trim() || "";
    if (!slotCode) {
      const sessions = resolveSessionsForDate(
        params.date,
        this.snapshot.subjects,
        this.snapshot.overrides,
        this.snapshot.attendance,
        this.snapshot.calendarOverrides,
        this.snapshot.settings.respectAcademicCalendar,
      );
      const found = sessions.find(
        (s) => s.subject.id === subject.id && s.periodId === params.periodId,
      );
      slotCode = found?.slotCode || subject.slots[0] || "SLOT";
    }

    const record: AttendanceRecord = {
      id: buildAttendanceRecordId(params.date, params.periodId, subject.id),
      subjectId: subject.id,
      date: params.date,
      periodId: params.periodId,
      slotCode: slotCode.slice(0, 16),
      status: params.status,
      note: (params.note ?? "").trim().slice(0, 160),
      updatedAt: new Date().toISOString(),
    };

    const idx = this.snapshot.attendance.findIndex((a) => a.id === record.id);
    if (idx >= 0) {
      this.snapshot.attendance[idx] = record;
    } else {
      this.snapshot.attendance.push(record);
    }
    this.saveLocal();

    let syncedToCloud = false;
    if (this.firebase.isConfigured()) {
      await this.firebase.upsertAttendance(record);
      syncedToCloud = true;
    }

    return { saved: true, record, subjectName: subject.name, syncedToCloud };
  }

  public async clearAttendance(params: {
    recordId?: string;
    subjectIdOrName?: string;
    date?: string;
    periodId?: PeriodId;
  }) {
    await this.ensureFresh();
    let recId = params.recordId?.trim();
    if (!recId && params.subjectIdOrName && params.date && params.periodId) {
      const sub = this.findSubject(params.subjectIdOrName);
      if (!sub) throw new Error(`Subject not found: ${params.subjectIdOrName}`);
      recId = buildAttendanceRecordId(params.date, params.periodId, sub.id);
    }
    if (!recId) throw new Error("Provide recordId, or subjectIdOrName + date + periodId.");

    const existing = this.snapshot.attendance.find((a) => a.id === recId);
    if (!existing) throw new Error(`Attendance record not found: ${recId}`);

    this.snapshot.attendance = this.snapshot.attendance.filter((a) => a.id !== recId);
    this.saveLocal();

    let syncedToCloud = false;
    if (this.firebase.isConfigured()) {
      await this.firebase.deleteAttendance(recId);
      syncedToCloud = true;
    }

    return { deleted: true, removedRecord: existing, syncedToCloud };
  }

  public setCalendarOverride(params: {
    date: string;
    kind: AcademicDayKind;
    title: string;
    followsWeekday?: WeekdayKey | null;
    note?: string;
  }) {
    const entry: AcademicCalendarOverride = {
      date: params.date,
      kind: params.kind,
      title: params.title.trim().slice(0, 80),
      followsWeekday: params.kind === "INSTRUCTIONAL" ? params.followsWeekday ?? null : null,
      note: (params.note ?? "").trim().slice(0, 160),
    };
    this.snapshot.calendarOverrides = this.snapshot.calendarOverrides.filter(
      (c) => c.date !== params.date,
    );
    this.snapshot.calendarOverrides.push(entry);
    this.saveLocal();
    return entry;
  }

  public removeCalendarOverride(date: string) {
    const before = this.snapshot.calendarOverrides.length;
    this.snapshot.calendarOverrides = this.snapshot.calendarOverrides.filter((c) => c.date !== date);
    this.saveLocal();
    return { removed: this.snapshot.calendarOverrides.length < before, date };
  }

  public addTask(params: {
    title: string;
    notes?: string;
    dueDate?: string | null;
    dueTime?: string | null;
    subjectIdOrName?: string | null;
    category?: TaskCategory;
    priority?: TaskPriority;
  }): StudentTask {
    const sub = params.subjectIdOrName ? this.findSubject(params.subjectIdOrName) : undefined;
    const task: StudentTask = {
      id: `task_${Date.now()}_${crypto.randomUUID().slice(0, 4)}`,
      title: params.title.trim().slice(0, 160),
      notes: (params.notes ?? "").trim().slice(0, 600),
      dueDate: params.dueDate?.trim() || null,
      dueTime: params.dueDate && params.dueTime?.trim() ? params.dueTime.trim() : null,
      reminderMinutesBefore: null,
      subjectId: sub?.id ?? null,
      category: params.category ?? "GENERAL",
      priority: params.priority ?? "NORMAL",
      completed: false,
      completedAt: null,
      createdAt: new Date().toISOString(),
    };
    this.snapshot.tasks.push(task);
    this.saveLocal();
    return task;
  }

  public updateTask(
    taskId: string,
    patch: {
      title?: string;
      notes?: string;
      dueDate?: string | null;
      dueTime?: string | null;
      subjectIdOrName?: string | null;
      category?: TaskCategory;
      priority?: TaskPriority;
      completed?: boolean;
    },
  ): StudentTask {
    const idx = this.snapshot.tasks.findIndex((t) => t.id === taskId);
    if (idx < 0) throw new Error(`Task not found: ${taskId}`);
    const cur = this.snapshot.tasks[idx];
    let nextSubjectId = cur.subjectId;
    if (patch.subjectIdOrName !== undefined) {
      nextSubjectId = patch.subjectIdOrName
        ? this.findSubject(patch.subjectIdOrName)?.id ?? null
        : null;
    }
    const nextDueDate = patch.dueDate !== undefined ? patch.dueDate : cur.dueDate;
    const nextCompleted = patch.completed !== undefined ? patch.completed : cur.completed;
    const updated: StudentTask = {
      ...cur,
      title: patch.title !== undefined ? patch.title.trim().slice(0, 160) : cur.title,
      notes: patch.notes !== undefined ? patch.notes.trim().slice(0, 600) : cur.notes,
      dueDate: nextDueDate,
      dueTime:
        nextDueDate === null
          ? null
          : patch.dueTime !== undefined
            ? patch.dueTime
            : cur.dueTime,
      subjectId: nextSubjectId,
      category: patch.category ?? cur.category,
      priority: patch.priority ?? cur.priority,
      completed: nextCompleted,
      completedAt:
        nextCompleted === cur.completed
          ? cur.completedAt
          : nextCompleted
            ? new Date().toISOString()
            : null,
    };
    this.snapshot.tasks[idx] = updated;
    this.saveLocal();
    return updated;
  }

  public deleteTask(taskId: string) {
    const existing = this.snapshot.tasks.find((t) => t.id === taskId);
    if (!existing) throw new Error(`Task not found: ${taskId}`);
    this.snapshot.tasks = this.snapshot.tasks.filter((t) => t.id !== taskId);
    this.saveLocal();
    return existing;
  }

  public async addFriendFromQr(rawQr: string): Promise<FriendProfile> {
    const decoded = decodeFriendPayload(rawQr);
    if (decoded.shareKey && this.firebase.isConfigured()) {
      try {
        const live = await this.firebase.fetchLiveFriendShare(decoded.shareKey);
        if (live.schedule) {
          decoded.schedule = live.schedule;
          decoded.courses = live.schedule.courses.map((c) => ({
            name: c.name,
            slots: c.slots,
            color: c.color,
          }));
          if (live.updatedAt) decoded.updatedAt = live.updatedAt;
        }
      } catch {
        // Keep offline snapshot
      }
    }
    this.snapshot.friends = this.snapshot.friends.filter((f) => f.id !== decoded.id);
    this.snapshot.friends.push(decoded);
    this.saveLocal();
    return decoded;
  }

  public removeFriend(friendIdOrName: string) {
    const q = friendIdOrName.trim().toLowerCase();
    const target = this.snapshot.friends.find(
      (f) => f.id === friendIdOrName.trim() || f.name.toLowerCase() === q,
    );
    if (!target) throw new Error(`Friend not found: ${friendIdOrName}`);
    this.snapshot.friends = this.snapshot.friends.filter((f) => f.id !== target.id);
    this.saveLocal();
    return target;
  }

  public async updateSettings(patch: Partial<UserSettings>) {
    await this.ensureFresh();
    const prev = this.snapshot.settings;
    const next: UserSettings = {
      ...prev,
      targetAttendance:
        patch.targetAttendance !== undefined
          ? Math.max(1, Math.min(100, Math.round(patch.targetAttendance)))
          : prev.targetAttendance,
      semesterName:
        patch.semesterName !== undefined
          ? patch.semesterName.trim().slice(0, 60)
          : prev.semesterName,
      respectAcademicCalendar:
        patch.respectAcademicCalendar !== undefined
          ? patch.respectAcademicCalendar
          : prev.respectAcademicCalendar,
      notificationsEnabled: false,
    };
    this.snapshot.settings = next;
    this.saveLocal();

    let syncedToCloud = false;
    if (
      this.firebase.isConfigured() &&
      (next.targetAttendance !== prev.targetAttendance || next.semesterName !== prev.semesterName)
    ) {
      await this.firebase.saveSettings(next);
      syncedToCloud = true;
    }
    return { settings: next, syncedToCloud };
  }

  public importBackup(rawJson: string) {
    const parsed = JSON.parse(rawJson) as Partial<WorkspaceSnapshot>;
    if (!parsed || typeof parsed !== "object") {
      throw new Error("Invalid workspace JSON.");
    }
    this.snapshot = {
      version: 3,
      settings: { ...defaultSettings(), ...(parsed.settings ?? {}) },
      subjects: Array.isArray(parsed.subjects) ? parsed.subjects : [],
      overrides: Array.isArray(parsed.overrides) ? parsed.overrides : [],
      attendance: Array.isArray(parsed.attendance) ? parsed.attendance : [],
      notifications: [],
      calendarOverrides: Array.isArray(parsed.calendarOverrides) ? parsed.calendarOverrides : [],
      friends: Array.isArray(parsed.friends) ? parsed.friends : [],
      tasks: Array.isArray(parsed.tasks) ? parsed.tasks : [],
    };
    this.saveLocal();
    return this.getSyncStatus();
  }
}
