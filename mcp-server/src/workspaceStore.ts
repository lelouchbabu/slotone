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
  isValidIsoDate,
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
  private pullInFlight: Promise<WorkspaceSnapshot> | null = null;
  private writeQueue: Promise<unknown> = Promise.resolve();

  constructor(dataDir: string) {
    this.dataDir = path.resolve(dataDir);
    fs.mkdirSync(this.dataDir, { recursive: true, mode: 0o700 });
    this.workspaceFile = path.join(this.dataDir, "slotone_workspace_v3.json");
    this.firebase = new FirebaseCloudClient(this.dataDir);
    this.snapshot = this.loadLocal();
  }

  private withWriteLock<T>(fn: () => Promise<T> | T): Promise<T> {
    const run = this.writeQueue.then(() => fn());
    this.writeQueue = run.then(
      () => undefined,
      () => undefined,
    );
    return run;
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
    const tmp = `${this.workspaceFile}.${process.pid}.${crypto.randomBytes(4).toString("hex")}.tmp`;
    fs.writeFileSync(tmp, JSON.stringify(this.snapshot, null, 2), {
      encoding: "utf8",
      mode: 0o600,
    });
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
    if (this.pullInFlight) {
      return this.pullInFlight;
    }
    this.pullInFlight = (async () => {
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
      } finally {
        this.pullInFlight = null;
      }
      return this.snapshot;
    })();
    return this.pullInFlight;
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

  public requireSubject(subjectIdOrName: string): Subject {
    const q = subjectIdOrName.trim();
    if (!q) throw new Error("Subject ID or name is required.");
    const exactId = this.snapshot.subjects.find((s) => s.id === q);
    if (exactId) return exactId;
    const lower = q.toLowerCase();
    const exactName = this.snapshot.subjects.find((s) => s.name.toLowerCase() === lower);
    if (exactName) return exactName;
    const partial = this.snapshot.subjects.filter((s) => s.name.toLowerCase().includes(lower));
    if (partial.length === 1) return partial[0];
    if (partial.length > 1) {
      const choices = partial.map((s) => `"${s.name}" (${s.id})`).join(", ");
      throw new Error(`Ambiguous subject "${q}". Matching courses: ${choices}. Specify the exact name or ID.`);
    }
    const available = this.snapshot.subjects.map((s) => s.name).join(", ") || "(none enrolled)";
    throw new Error(`Subject not found: "${q}". Enrolled courses: ${available}.`);
  }

  public requireFriend(friendIdOrName: string): FriendProfile {
    const q = friendIdOrName.trim();
    if (!q) throw new Error("Friend ID or name is required.");
    const exactId = this.snapshot.friends.find((f) => f.id === q);
    if (exactId) return exactId;
    const lower = q.toLowerCase();
    const exactName = this.snapshot.friends.find((f) => f.name.toLowerCase() === lower);
    if (exactName) return exactName;
    const partial = this.snapshot.friends.filter((f) => f.name.toLowerCase().includes(lower));
    if (partial.length === 1) return partial[0];
    if (partial.length > 1) {
      const choices = partial.map((f) => `"${f.name}" (${f.id})`).join(", ");
      throw new Error(`Ambiguous friend "${q}". Matches: ${choices}.`);
    }
    const available = this.snapshot.friends.map((f) => f.name).join(", ") || "(none saved)";
    throw new Error(`Friend not found: "${q}". Saved friends: ${available}.`);
  }

  public requireTask(taskIdOrTitle: string): StudentTask {
    const q = taskIdOrTitle.trim();
    if (!q) throw new Error("Task ID or title is required.");
    const exactId = this.snapshot.tasks.find((t) => t.id === q);
    if (exactId) return exactId;
    const lower = q.toLowerCase();
    const exactTitle = this.snapshot.tasks.find((t) => t.title.toLowerCase() === lower);
    if (exactTitle) return exactTitle;
    const partial = this.snapshot.tasks.filter((t) => t.title.toLowerCase().includes(lower));
    if (partial.length === 1) return partial[0];
    if (partial.length > 1) {
      const choices = partial.map((t) => `"${t.title}" (${t.id})`).join(", ");
      throw new Error(`Ambiguous task "${q}". Matches: ${choices}. Specify the taskId.`);
    }
    throw new Error(`Task not found: "${q}".`);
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
    return this.withWriteLock(async () => {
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
      if (cleanSlots.includes(k) && v && isValidIsoDate(v)) {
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
    });
  }

  public async deleteSubject(subjectIdOrName: string) {
    return this.withWriteLock(async () => {
    await this.ensureFresh();
    const target = this.requireSubject(subjectIdOrName);

    const relatedOverrides = this.snapshot.overrides.filter((o) => o.subjectId === target.id);
    const relatedAttendance = this.snapshot.attendance.filter((a) => a.subjectId === target.id);

    this.snapshot.subjects = this.snapshot.subjects.filter((s) => s.id !== target.id);
    this.snapshot.overrides = this.snapshot.overrides.filter((o) => o.subjectId !== target.id);
    this.snapshot.attendance = this.snapshot.attendance.filter((a) => a.subjectId !== target.id);
    this.saveLocal();

    let syncedToCloud = false;
    if (this.firebase.isConfigured()) {
      await this.firebase.deleteSubjectCascade(
        target.id,
        relatedOverrides.map((o) => o.id),
        relatedAttendance.map((a) => a.id),
      );
      syncedToCloud = true;
    }

    return {
      deleted: true,
      subject: target,
      removedOverrides: relatedOverrides.length,
      removedAttendanceRecords: relatedAttendance.length,
      syncedToCloud,
    };
    });
  }

  public async cancelClass(params: {
    subjectIdOrName: string;
    date: string;
    periodId?: PeriodId;
    reason?: string;
  }) {
    return this.withWriteLock(async () => {
    await this.ensureFresh();
    const subject = this.requireSubject(params.subjectIdOrName);

    const daySessions = resolveSessionsForDate(
      params.date,
      this.snapshot.subjects,
      this.snapshot.overrides,
      this.snapshot.attendance,
      this.snapshot.calendarOverrides,
      this.snapshot.settings.respectAcademicCalendar,
    );
    const candidates = daySessions.filter(
      (s) =>
        s.subject.id === subject.id &&
        s.state === "SCHEDULED" &&
        (!params.periodId || s.periodId === params.periodId),
    );
    if (candidates.length === 0) {
      throw new Error(
        `No scheduled regular class found for ${subject.name} on ${params.date}${params.periodId ? ` at ${params.periodId}` : ""}.`,
      );
    }
    if (candidates.length > 1) {
      const periods = candidates.map((c) => c.periodId).join(", ");
      throw new Error(
        `${subject.name} has multiple scheduled classes on ${params.date} (${periods}). Specify periodId.`,
      );
    }
    const match = candidates[0];
    const resolvedPeriodId = match.periodId;

    const existingCancels = this.snapshot.overrides.filter(
      (ov) =>
        ov.type === "CANCEL" &&
        ov.subjectId === subject.id &&
        ov.originalDate === params.date &&
        ov.originalPeriodId === resolvedPeriodId,
    );
    const removedAtt = this.snapshot.attendance.find(
      (a) => a.id === match.instanceId && a.status !== "CANCELED",
    );

    const override: ScheduleOverride = {
      id: `ov_${Date.now()}_${crypto.randomUUID().slice(0, 4)}`,
      type: "CANCEL",
      subjectId: subject.id,
      originalDate: params.date,
      originalPeriodId: resolvedPeriodId,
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
    });
  }

  public async restoreClass(params: {
    overrideId?: string;
    subjectIdOrName?: string;
    date?: string;
    periodId?: PeriodId;
  }) {
    return this.withWriteLock(async () => {
    await this.ensureFresh();
    let target: ScheduleOverride | undefined;
    if (params.overrideId) {
      target = this.snapshot.overrides.find(
        (o) => o.id === params.overrideId && o.type === "CANCEL",
      );
    } else if (params.subjectIdOrName && params.date) {
      const sub = this.requireSubject(params.subjectIdOrName);
      const matches = this.snapshot.overrides.filter(
        (o) =>
          o.type === "CANCEL" &&
          o.subjectId === sub.id &&
          o.originalDate === params.date &&
          (!params.periodId || o.originalPeriodId === params.periodId),
      );
      if (matches.length > 1) {
        const periods = matches.map((m) => m.originalPeriodId).join(", ");
        throw new Error(
          `Multiple canceled classes for ${sub.name} on ${params.date} (${periods}). Specify periodId or overrideId.`,
        );
      }
      target = matches[0];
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
    });
  }

  public async addExtraClass(params: {
    subjectIdOrName: string;
    date: string;
    periodId: PeriodId;
    reason?: string;
    allowOverlap?: boolean;
  }) {
    return this.withWriteLock(async () => {
    await this.ensureFresh();
    const subject = this.requireSubject(params.subjectIdOrName);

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
    });
  }

  public async deleteExtraClass(overrideId: string) {
    return this.withWriteLock(async () => {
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
    });
  }

  public async markAttendance(params: {
    subjectIdOrName: string;
    date: string;
    periodId?: PeriodId;
    status: AttendanceStatus;
    slotCode?: string;
    note?: string;
  }) {
    return this.withWriteLock(async () => {
    await this.ensureFresh();
    const subject = this.requireSubject(params.subjectIdOrName);

    const sessions = resolveSessionsForDate(
      params.date,
      this.snapshot.subjects,
      this.snapshot.overrides,
      this.snapshot.attendance,
      this.snapshot.calendarOverrides,
      this.snapshot.settings.respectAcademicCalendar,
    );

    let resolvedPeriodId = params.periodId;
    let matchedSession = resolvedPeriodId
      ? sessions.find((s) => s.subject.id === subject.id && s.periodId === resolvedPeriodId)
      : undefined;

    if (!resolvedPeriodId) {
      const activeForSub = sessions.filter(
        (s) => s.subject.id === subject.id && s.state !== "CANCELED",
      );
      if (activeForSub.length === 1) {
        matchedSession = activeForSub[0];
        resolvedPeriodId = matchedSession.periodId;
      } else if (activeForSub.length > 1) {
        const periods = activeForSub.map((s) => s.periodId).join(", ");
        throw new Error(
          `${subject.name} has multiple classes on ${params.date} (${periods}). Specify periodId.`,
        );
      } else {
        throw new Error(
          `No scheduled or extra class found for ${subject.name} on ${params.date}. Pass periodId explicitly if marking an ad-hoc record.`,
        );
      }
    }

    const slotCode =
      params.slotCode?.trim() ||
      matchedSession?.slotCode ||
      subject.slots[0] ||
      "SLOT";

    const record: AttendanceRecord = {
      id: buildAttendanceRecordId(params.date, resolvedPeriodId, subject.id),
      subjectId: subject.id,
      date: params.date,
      periodId: resolvedPeriodId,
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
    });
  }

  public async markDayAttendance(params: {
    date: string;
    status: AttendanceStatus;
    excludeSubjects?: string[];
    onlyUnmarked?: boolean;
    note?: string;
  }) {
    return this.withWriteLock(async () => {
      await this.ensureFresh();
      const sessions = resolveSessionsForDate(
        params.date,
        this.snapshot.subjects,
        this.snapshot.overrides,
        this.snapshot.attendance,
        this.snapshot.calendarOverrides,
        this.snapshot.settings.respectAcademicCalendar,
      );
      const excludeIds = new Set<string>();
      for (const ex of params.excludeSubjects ?? []) {
        const sub = this.requireSubject(ex);
        excludeIds.add(sub.id);
      }

      const targets = sessions.filter((s) => {
        if (s.state === "CANCELED") return false;
        if (excludeIds.has(s.subject.id)) return false;
        if (params.onlyUnmarked && s.attendance !== null) return false;
        return true;
      });

      const nowIso = new Date().toISOString();
      const written: AttendanceRecord[] = [];
      for (const s of targets) {
        const record: AttendanceRecord = {
          id: buildAttendanceRecordId(params.date, s.periodId, s.subject.id),
          subjectId: s.subject.id,
          date: params.date,
          periodId: s.periodId,
          slotCode: (s.slotCode || s.subject.slots[0] || "SLOT").slice(0, 16),
          status: params.status,
          note: (params.note ?? "").trim().slice(0, 160),
          updatedAt: nowIso,
        };
        const idx = this.snapshot.attendance.findIndex((a) => a.id === record.id);
        if (idx >= 0) this.snapshot.attendance[idx] = record;
        else this.snapshot.attendance.push(record);
        written.push(record);
      }

      if (written.length > 0) {
        this.saveLocal();
      }

      let syncedToCloud = false;
      if (written.length > 0 && this.firebase.isConfigured()) {
        await this.firebase.upsertAttendanceBatch(written);
        syncedToCloud = true;
      }

      const subjectNames = new Map(this.snapshot.subjects.map((s) => [s.id, s.name]));
      return {
        date: params.date,
        status: params.status,
        markedCount: written.length,
        records: written.map((r) => ({
          ...r,
          subjectName: subjectNames.get(r.subjectId) ?? r.subjectId,
        })),
        syncedToCloud,
      };
    });
  }

  public async clearAttendance(params: {
    recordId?: string;
    subjectIdOrName?: string;
    date?: string;
    periodId?: PeriodId;
  }) {
    return this.withWriteLock(async () => {
    await this.ensureFresh();
    let recId = params.recordId?.trim();
    if (!recId && params.subjectIdOrName && params.date) {
      const sub = this.requireSubject(params.subjectIdOrName);
      if (params.periodId) {
        recId = buildAttendanceRecordId(params.date, params.periodId, sub.id);
      } else {
        const matches = this.snapshot.attendance.filter(
          (a) => a.subjectId === sub.id && a.date === params.date,
        );
        if (matches.length === 1) {
          recId = matches[0].id;
        } else if (matches.length > 1) {
          const periods = matches.map((m) => m.periodId).join(", ");
          throw new Error(
            `Multiple attendance records for ${sub.name} on ${params.date} (${periods}). Specify periodId or recordId.`,
          );
        }
      }
    }
    if (!recId) throw new Error("Provide recordId, or subjectIdOrName + date (+ optional periodId).");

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
    });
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
    reminderMinutesBefore?: number | null;
    subjectIdOrName?: string | null;
    category?: TaskCategory;
    priority?: TaskPriority;
  }): StudentTask {
    const sub = params.subjectIdOrName ? this.requireSubject(params.subjectIdOrName) : undefined;
    const task: StudentTask = {
      id: `task_${Date.now()}_${crypto.randomUUID().slice(0, 4)}`,
      title: params.title.trim().slice(0, 160),
      notes: (params.notes ?? "").trim().slice(0, 600),
      dueDate: params.dueDate?.trim() || null,
      dueTime: params.dueDate && params.dueTime?.trim() ? params.dueTime.trim() : null,
      reminderMinutesBefore:
        params.dueDate && params.reminderMinutesBefore != null
          ? Math.max(0, Math.min(10080, Math.round(params.reminderMinutesBefore)))
          : null,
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
    taskIdOrTitle: string,
    patch: {
      title?: string;
      notes?: string;
      dueDate?: string | null;
      dueTime?: string | null;
      reminderMinutesBefore?: number | null;
      subjectIdOrName?: string | null;
      category?: TaskCategory;
      priority?: TaskPriority;
      completed?: boolean;
    },
  ): StudentTask {
    const existing = this.requireTask(taskIdOrTitle);
    const idx = this.snapshot.tasks.findIndex((t) => t.id === existing.id);
    const cur = this.snapshot.tasks[idx];
    let nextSubjectId = cur.subjectId;
    if (patch.subjectIdOrName !== undefined) {
      nextSubjectId = patch.subjectIdOrName
        ? this.requireSubject(patch.subjectIdOrName).id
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
      reminderMinutesBefore:
        nextDueDate === null
          ? null
          : patch.reminderMinutesBefore !== undefined
            ? patch.reminderMinutesBefore
            : cur.reminderMinutesBefore,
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

  public deleteTask(taskIdOrTitle: string) {
    const existing = this.requireTask(taskIdOrTitle);
    this.snapshot.tasks = this.snapshot.tasks.filter((t) => t.id !== existing.id);
    this.saveLocal();
    return existing;
  }

  public async addFriendFromQr(rawQr: string): Promise<FriendProfile> {
    return this.withWriteLock(async () => {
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
    });
  }

  public removeFriend(friendIdOrName: string) {
    const target = this.requireFriend(friendIdOrName);
    this.snapshot.friends = this.snapshot.friends.filter((f) => f.id !== target.id);
    this.saveLocal();
    return target;
  }

  public async updateSettings(patch: Partial<UserSettings>) {
    return this.withWriteLock(async () => {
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
      preferredBusStop:
        patch.preferredBusStop !== undefined
          ? patch.preferredBusStop.trim().slice(0, 60)
          : prev.preferredBusStop,
      preferredMessCode:
        patch.preferredMessCode !== undefined
          ? patch.preferredMessCode.trim().slice(0, 24)
          : prev.preferredMessCode,
      preferredCraveboxId:
        patch.preferredCraveboxId !== undefined
          ? patch.preferredCraveboxId.trim().slice(0, 32)
          : prev.preferredCraveboxId,
      preferredLaundryLocation:
        patch.preferredLaundryLocation !== undefined
          ? patch.preferredLaundryLocation.trim().slice(0, 32)
          : prev.preferredLaundryLocation,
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
    });
  }

  public exportBackup(): WorkspaceSnapshot {
    return structuredClone(this.snapshot);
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
