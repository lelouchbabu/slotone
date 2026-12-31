import crypto from "node:crypto";
import fs from "node:fs";
import path from "node:path";
import {
  AttendanceRecord,
  AttendanceStatus,
  OverrideType,
  PeriodId,
  ScheduleOverride,
  SharedSchedule,
  Subject,
  SubjectColorId,
  UserSettings,
} from "./models.js";

/**
 * Direct REST client for SlotOne's Firebase Cloud Firestore database:
 *   Project ID:  lively-rune-t4flp
 *   Database ID: ai-studio-d5039ba3-7002-4a26-8193-f65a49d3fd05
 *
 * Supports two zero-native-dependency authentication modes:
 *   1. User OAuth Refresh Token (Firebase Auth ID token via securetoken.googleapis.com)
 *      — honors every deployed firestore.rules constraint (ownerId filters, hasOnly keys, serverTimestamp).
 *   2. Service Account JSON (RS256 JWT via node:crypto -> OAuth2 access token)
 *      — full Firestore access, even able to auto-discover the single user UID if not specified.
 */
export const FIREBASE_CONFIG = {
  projectId: "lively-rune-t4flp",
  databaseId: "ai-studio-d5039ba3-7002-4a26-8193-f65a49d3fd05",
  apiKey: "AIzaSyDQOBYgsY4JdyQN6ZiBxOfNt-aDa1yesZM",
  oauthWebClientId: "991698264853-2md8dct95h9f2u107r8iffhgsn3n1tjq.apps.googleusercontent.com",
  authDomain: "lively-rune-t4flp.firebaseapp.com",
  storageBucket: "lively-rune-t4flp.firebasestorage.app",
  messagingSenderId: "991698264853",
} as const;

const DOC_ROOT_PATH = `projects/${FIREBASE_CONFIG.projectId}/databases/${FIREBASE_CONFIG.databaseId}/documents`;
const FIRESTORE_BASE = `https://firestore.googleapis.com/v1/${DOC_ROOT_PATH}`;
const FIRESTORE_COMMIT = `https://firestore.googleapis.com/v1/${DOC_ROOT_PATH}:commit`;
const FIREBASE_TIMEOUT_MS = 15_000;

function fetchFirebase(url: string, init: RequestInit = {}): Promise<Response> {
  return fetch(url, {
    ...init,
    signal: init.signal ?? AbortSignal.timeout(FIREBASE_TIMEOUT_MS),
  });
}

export interface ServiceAccountCredentials {
  client_email: string;
  private_key: string;
  token_uri?: string;
  project_id?: string;
}

export interface StoredAuthConfig {
  mode: "refresh_token" | "service_account";
  uid?: string;
  email?: string;
  displayName?: string;
  refreshToken?: string;
  serviceAccount?: ServiceAccountCredentials;
  updatedAt: string;
}

type FirestoreValue =
  | { stringValue: string }
  | { integerValue: string }
  | { doubleValue: number }
  | { booleanValue: boolean }
  | { timestampValue: string }
  | { nullValue: null }
  | { arrayValue: { values?: FirestoreValue[] } }
  | { mapValue: { fields?: Record<string, FirestoreValue> } };

interface FirestoreDocument {
  name: string;
  fields?: Record<string, FirestoreValue>;
}

function readString(fields: Record<string, FirestoreValue> | undefined, key: string): string {
  const v = fields?.[key];
  if (!v) return "";
  if ("stringValue" in v) return v.stringValue;
  if ("timestampValue" in v) return v.timestampValue;
  return "";
}

function readNumber(fields: Record<string, FirestoreValue> | undefined, key: string, fallback: number): number {
  const v = fields?.[key];
  if (!v) return fallback;
  if ("integerValue" in v) return Number(v.integerValue);
  if ("doubleValue" in v) return v.doubleValue;
  return fallback;
}

function readStringArray(fields: Record<string, FirestoreValue> | undefined, key: string): string[] {
  const v = fields?.[key];
  if (!v || !("arrayValue" in v) || !v.arrayValue.values) return [];
  return v.arrayValue.values
    .map((item) => ("stringValue" in item ? item.stringValue : null))
    .filter((s): s is string => s !== null);
}

function readStringMap(fields: Record<string, FirestoreValue> | undefined, key: string): Record<string, string> {
  const v = fields?.[key];
  if (!v || !("mapValue" in v) || !v.mapValue.fields) return {};
  const out: Record<string, string> = {};
  for (const [k, val] of Object.entries(v.mapValue.fields)) {
    if ("stringValue" in val) out[k] = val.stringValue;
  }
  return out;
}

function parseColor(raw: string): SubjectColorId {
  switch (raw.toLowerCase()) {
    case "cobalt": return "COBALT";
    case "orange": return "ORANGE";
    case "amber": return "AMBER";
    case "rose": return "ROSE";
    case "emerald": return "EMERALD";
    case "indigo": return "INDIGO";
    case "teal": return "TEAL";
    case "slate": return "SLATE";
    default: return "COBALT";
  }
}

const VALID_PERIODS = new Set<string>(["P1", "P2", "P3", "P4", "P5", "P7", "P8", "P9", "P10"]);
function parsePeriod(raw: string): PeriodId | null {
  const up = raw.trim().toUpperCase();
  return VALID_PERIODS.has(up) ? (up as PeriodId) : null;
}

function parseAttendanceStatus(raw: string): AttendanceStatus | null {
  switch (raw.toLowerCase()) {
    case "present": return "PRESENT";
    case "absent": return "ABSENT";
    case "not_taken": return "NOT_TAKEN";
    case "canceled": return "CANCELED";
    default: return null;
  }
}

function docIdFromName(name: string): string {
  const parts = name.split("/");
  return parts[parts.length - 1] ?? "";
}

function toStringValue(s: string): FirestoreValue {
  return { stringValue: s };
}

function toIntValue(n: number): FirestoreValue {
  return { integerValue: String(Math.round(n)) };
}

function toBoolValue(b: boolean): FirestoreValue {
  return { booleanValue: b };
}

function toStringArrayValue(items: string[]): FirestoreValue {
  return { arrayValue: { values: items.map(toStringValue) } };
}

function toStringMapValue(obj: Record<string, string>): FirestoreValue {
  const fields: Record<string, FirestoreValue> = {};
  for (const [k, v] of Object.entries(obj)) {
    fields[k] = toStringValue(v);
  }
  return { mapValue: { fields } };
}

export interface FirebasePullResult {
  settings: { targetAttendance: number; semesterName: string } | null;
  subjects: Subject[];
  overrides: ScheduleOverride[];
  attendance: AttendanceRecord[];
}

export class FirebaseCloudClient {
  private authFilePath: string;
  private config: StoredAuthConfig | null = null;
  private cachedToken: { token: string; expiresAtMs: number } | null = null;
  private lastError: string | null = null;

  constructor(dataDir: string) {
    this.authFilePath = path.join(dataDir, "slotone_firebase_auth.json");
    this.loadAuthConfig();
  }

  public getAuthFilePath(): string {
    return this.authFilePath;
  }

  public loadAuthConfig(): void {
    // 1. Check environment variables first
    const envRefresh = process.env.SLOTONE_FIREBASE_REFRESH_TOKEN?.trim();
    const envUid = process.env.SLOTONE_UID?.trim();
    const envSaJson = process.env.FIREBASE_SERVICE_ACCOUNT_JSON?.trim();
    const envSaPath = process.env.GOOGLE_APPLICATION_CREDENTIALS?.trim();

    if (envSaJson) {
      try {
        const sa = JSON.parse(envSaJson) as ServiceAccountCredentials;
        if (sa.client_email && sa.private_key) {
          this.config = {
            mode: "service_account",
            uid: envUid || undefined,
            serviceAccount: sa,
            updatedAt: new Date().toISOString(),
          };
          return;
        }
      } catch (e) {
        this.lastError = `Invalid FIREBASE_SERVICE_ACCOUNT_JSON: ${(e as Error).message}`;
      }
    }

    if (envSaPath && fs.existsSync(envSaPath)) {
      try {
        const sa = JSON.parse(fs.readFileSync(envSaPath, "utf8")) as ServiceAccountCredentials;
        if (sa.client_email && sa.private_key) {
          this.config = {
            mode: "service_account",
            uid: envUid || undefined,
            serviceAccount: sa,
            updatedAt: new Date().toISOString(),
          };
          return;
        }
      } catch (e) {
        this.lastError = `Invalid GOOGLE_APPLICATION_CREDENTIALS file: ${(e as Error).message}`;
      }
    }

    if (envRefresh) {
      this.config = {
        mode: "refresh_token",
        uid: envUid || undefined,
        refreshToken: envRefresh,
        updatedAt: new Date().toISOString(),
      };
      return;
    }

    // 2. Fallback to saved local auth config
    if (fs.existsSync(this.authFilePath)) {
      try {
        const parsed = JSON.parse(fs.readFileSync(this.authFilePath, "utf8")) as StoredAuthConfig;
        if (parsed && (parsed.refreshToken || parsed.serviceAccount)) {
          this.config = parsed;
          return;
        }
      } catch (e) {
        this.lastError = `Failed reading saved Firebase auth: ${(e as Error).message}`;
      }
    }
    this.config = null;
  }

  public isConfigured(): boolean {
    return this.config !== null;
  }

  public getStatus() {
    return {
      connected: this.config !== null,
      mode: this.config?.mode ?? null,
      uid: this.config?.uid ?? null,
      email: this.config?.email ?? null,
      displayName: this.config?.displayName ?? null,
      projectId: FIREBASE_CONFIG.projectId,
      databaseId: FIREBASE_CONFIG.databaseId,
      lastError: this.lastError,
    };
  }

  public async configureWithRefreshToken(params: {
    refreshToken: string;
    uid?: string;
    email?: string;
    displayName?: string;
  }): Promise<{ uid: string; email: string; displayName: string }> {
    const cleanToken = params.refreshToken.trim();
    if (!cleanToken) throw new Error("refreshToken is required");

    // Exchange immediately to verify validity & resolve UID + email
    const tokenRes = await fetchFirebase(
      `https://securetoken.googleapis.com/v1/token?key=${FIREBASE_CONFIG.apiKey}`,
      {
        method: "POST",
        headers: { "Content-Type": "application/x-www-form-urlencoded" },
        body: new URLSearchParams({
          grant_type: "refresh_token",
          refresh_token: cleanToken,
        }),
      },
    );
    const tokenData = (await tokenRes.json()) as {
      id_token?: string;
      user_id?: string;
      expires_in?: string;
      error?: { message?: string };
    };
    if (!tokenRes.ok || !tokenData.id_token || !tokenData.user_id) {
      throw new Error(
        `Firebase refresh token rejected: ${tokenData.error?.message ?? tokenRes.statusText}`,
      );
    }

    let email = params.email ?? "";
    let displayName = params.displayName ?? "";
    try {
      const lookupRes = await fetchFirebase(
        `https://identitytoolkit.googleapis.com/v1/accounts:lookup?key=${FIREBASE_CONFIG.apiKey}`,
        {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({ idToken: tokenData.id_token }),
        },
      );
      if (lookupRes.ok) {
        const lookup = (await lookupRes.json()) as {
          users?: Array<{ email?: string; displayName?: string }>;
        };
        const u = lookup.users?.[0];
        if (u?.email) email = u.email;
        if (u?.displayName) displayName = u.displayName;
      }
    } catch {
      // Optional profile lookup
    }

    const uid = tokenData.user_id;
    this.config = {
      mode: "refresh_token",
      uid,
      email,
      displayName,
      refreshToken: cleanToken,
      updatedAt: new Date().toISOString(),
    };
    this.cachedToken = {
      token: tokenData.id_token,
      expiresAtMs: Date.now() + Math.max(60, Number(tokenData.expires_in ?? 3600) - 300) * 1000,
    };
    this.lastError = null;
    this.saveAuthConfig();
    return { uid, email, displayName };
  }

  public async configureWithServiceAccount(
    sa: ServiceAccountCredentials,
    uid?: string,
  ): Promise<{ uid: string; email: string }> {
    if (!sa.client_email || !sa.private_key) {
      throw new Error("Service account JSON must contain client_email and private_key.");
    }
    this.config = {
      mode: "service_account",
      uid: uid?.trim() || undefined,
      email: sa.client_email,
      serviceAccount: sa,
      updatedAt: new Date().toISOString(),
    };
    this.cachedToken = null;

    // Verify token & auto-discover UID if omitted
    const resolvedUid = await this.ensureUid();
    this.config.uid = resolvedUid;
    this.lastError = null;
    this.saveAuthConfig();
    return { uid: resolvedUid, email: sa.client_email };
  }

  public disconnect(): void {
    this.config = null;
    this.cachedToken = null;
    this.lastError = null;
    if (fs.existsSync(this.authFilePath)) {
      fs.unlinkSync(this.authFilePath);
    }
  }

  private saveAuthConfig(): void {
    if (!this.config) return;
    const dir = path.dirname(this.authFilePath);
    fs.mkdirSync(dir, { recursive: true });
    const tmp = `${this.authFilePath}.${process.pid}.${crypto.randomBytes(4).toString("hex")}.tmp`;
    fs.writeFileSync(tmp, JSON.stringify(this.config, null, 2), { mode: 0o600 });
    fs.renameSync(tmp, this.authFilePath);
  }

  private async getAccessToken(forceRefresh = false): Promise<string> {
    if (!this.config) {
      throw new Error("Firebase is not connected. Sign in first via /setup or configure credentials.");
    }
    if (!forceRefresh && this.cachedToken && Date.now() < this.cachedToken.expiresAtMs) {
      return this.cachedToken.token;
    }

    if (this.config.mode === "refresh_token") {
      if (!this.config.refreshToken) throw new Error("Missing refreshToken in auth config.");
      const res = await fetchFirebase(
        `https://securetoken.googleapis.com/v1/token?key=${FIREBASE_CONFIG.apiKey}`,
        {
          method: "POST",
          headers: { "Content-Type": "application/x-www-form-urlencoded" },
          body: new URLSearchParams({
            grant_type: "refresh_token",
            refresh_token: this.config.refreshToken,
          }),
        },
      );
      const data = (await res.json()) as {
        id_token?: string;
        user_id?: string;
        expires_in?: string;
        error?: { message?: string };
      };
      if (!res.ok || !data.id_token) {
        const msg = `Firebase token refresh failed: ${data.error?.message ?? res.statusText}`;
        this.lastError = msg;
        throw new Error(msg);
      }
      if (!this.config.uid && data.user_id) {
        this.config.uid = data.user_id;
        this.saveAuthConfig();
      }
      this.cachedToken = {
        token: data.id_token,
        expiresAtMs: Date.now() + Math.max(60, Number(data.expires_in ?? 3600) - 300) * 1000,
      };
      this.lastError = null;
      return data.id_token;
    }

    // Service Account RS256 JWT assertion
    const sa = this.config.serviceAccount;
    if (!sa) throw new Error("Missing serviceAccount in auth config.");
    const tokenUri = sa.token_uri || "https://oauth2.googleapis.com/token";
    const nowSec = Math.floor(Date.now() / 1000);
    const header = Buffer.from(JSON.stringify({ alg: "RS256", typ: "JWT" })).toString("base64url");
    const claimSet = Buffer.from(
      JSON.stringify({
        iss: sa.client_email,
        scope: "https://www.googleapis.com/auth/datastore",
        aud: tokenUri,
        iat: nowSec,
        exp: nowSec + 3600,
      }),
    ).toString("base64url");
    const unsigned = `${header}.${claimSet}`;
    const signer = crypto.createSign("RSA-SHA256");
    signer.update(unsigned);
    signer.end();
    const sig = signer.sign(sa.private_key).toString("base64url");
    const assertion = `${unsigned}.${sig}`;

    const res = await fetchFirebase(tokenUri, {
      method: "POST",
      headers: { "Content-Type": "application/x-www-form-urlencoded" },
      body: new URLSearchParams({
        grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
        assertion,
      }),
    });
    const data = (await res.json()) as {
      access_token?: string;
      expires_in?: number;
      error_description?: string;
    };
    if (!res.ok || !data.access_token) {
      const msg = `Service account auth failed: ${data.error_description ?? res.statusText}`;
      this.lastError = msg;
      throw new Error(msg);
    }
    this.cachedToken = {
      token: data.access_token,
      expiresAtMs: Date.now() + Math.max(60, (data.expires_in ?? 3600) - 300) * 1000,
    };
    this.lastError = null;
    return data.access_token;
  }

  private async ensureUid(): Promise<string> {
    if (this.config?.uid) return this.config.uid;
    const token = await this.getAccessToken();
    if (this.config?.uid) return this.config.uid;

    // For service accounts, list users collection to auto-select if there is 1 user
    if (this.config?.mode === "service_account") {
      const res = await fetchFirebase(`${FIRESTORE_BASE}/users?pageSize=10`, {
        headers: { Authorization: `Bearer ${token}` },
      });
      if (res.ok) {
        const body = (await res.json()) as { documents?: FirestoreDocument[] };
        const docs = body.documents ?? [];
        if (docs.length === 1) {
          const discovered = docIdFromName(docs[0].name);
          this.config.uid = discovered;
          this.saveAuthConfig();
          return discovered;
        }
        if (docs.length > 1) {
          const ids = docs.map((d) => docIdFromName(d.name)).join(", ");
          throw new Error(`Multiple SlotOne users found (${ids}). Set SLOTONE_UID to pick yours.`);
        }
      }
    }
    throw new Error("Could not determine SlotOne UID. Sign in with Google or set SLOTONE_UID.");
  }

  private async authorizedFetch(url: string, init: RequestInit = {}): Promise<Response> {
    let token = await this.getAccessToken(false);
    const buildHeaders = (t: string): Record<string, string> => {
      const base = (init.headers as Record<string, string> | undefined) ?? {};
      return { ...base, Authorization: `Bearer ${t}` };
    };
    let res = await fetchFirebase(url, { ...init, headers: buildHeaders(token) });
    if (res.status === 401) {
      // Token may have just expired or been revoked; refresh once and retry.
      this.cachedToken = null;
      token = await this.getAccessToken(true);
      res = await fetchFirebase(url, { ...init, headers: buildHeaders(token) });
    }
    return res;
  }

  private async queryOwnedCollection(
    uid: string,
    collectionId: string,
  ): Promise<FirestoreDocument[]> {
    const url = `${FIRESTORE_BASE}/users/${encodeURIComponent(uid)}:runQuery`;
    const res = await this.authorizedFetch(url, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        structuredQuery: {
          from: [{ collectionId }],
          where: {
            fieldFilter: {
              field: { fieldPath: "ownerId" },
              op: "EQUAL",
              value: { stringValue: uid },
            },
          },
        },
      }),
    });
    if (!res.ok) {
      const text = await res.text();
      throw new Error(`Firestore query ${collectionId} failed (${res.status}): ${text.slice(0, 300)}`);
    }
    const rows = (await res.json()) as Array<{ document?: FirestoreDocument }>;
    return rows.map((r) => r.document).filter((d): d is FirestoreDocument => Boolean(d));
  }

  public async pullWorkspace(): Promise<FirebasePullResult> {
    const uid = await this.ensureUid();

    // Fetch user settings doc + 3 subcollections in parallel
    const [settingsRes, subjectDocs, overrideDocs, attendanceDocs] = await Promise.all([
      this.authorizedFetch(`${FIRESTORE_BASE}/users/${encodeURIComponent(uid)}`),
      this.queryOwnedCollection(uid, "subjects"),
      this.queryOwnedCollection(uid, "overrides"),
      this.queryOwnedCollection(uid, "attendance"),
    ]);

    let settings: { targetAttendance: number; semesterName: string } | null = null;
    if (settingsRes.ok) {
      const doc = (await settingsRes.json()) as FirestoreDocument;
      if (doc.fields) {
        const target = Math.max(1, Math.min(100, readNumber(doc.fields, "targetAttendance", 80)));
        const semesterName = readString(doc.fields, "semesterName") || "Winter Semester 2026–27 · NITC";
        settings = { targetAttendance: target, semesterName };
      }
    } else if (settingsRes.status !== 404) {
      const txt = await settingsRes.text();
      throw new Error(`Firestore settings fetch failed (${settingsRes.status}): ${txt.slice(0, 200)}`);
    }

    const subjects: Subject[] = subjectDocs
      .map((doc) => {
        const f = doc.fields;
        const name = readString(f, "name");
        if (!name) return null;
        return {
          id: docIdFromName(doc.name),
          name,
          instructor: readString(f, "instructor"),
          slots: readStringArray(f, "slots"),
          slotEffectiveFrom: readStringMap(f, "slotEffectiveFrom"),
          color: parseColor(readString(f, "color")),
          targetAttendance: Math.max(1, Math.min(100, readNumber(f, "targetAttendance", 80))),
          createdAt: readString(f, "createdAt"),
        } satisfies Subject;
      })
      .filter((s): s is Subject => s !== null)
      .sort((a, b) => a.createdAt.localeCompare(b.createdAt));

    const overrides: ScheduleOverride[] = overrideDocs
      .map((doc) => {
        const f = doc.fields;
        const typeRaw = readString(f, "type").toLowerCase();
        const type: OverrideType | null =
          typeRaw === "cancel" ? "CANCEL" : typeRaw === "extra" ? "EXTRA" : null;
        const subjectId = readString(f, "subjectId");
        if (!type || !subjectId) return null;
        return {
          id: docIdFromName(doc.name),
          type,
          subjectId,
          originalDate: readString(f, "originalDate"),
          originalPeriodId: parsePeriod(readString(f, "originalPeriodId")),
          originalSlotCode: readString(f, "originalSlotCode"),
          newDate: readString(f, "newDate"),
          newPeriodId: parsePeriod(readString(f, "newPeriodId")),
          reason: readString(f, "reason"),
          createdAt: readString(f, "createdAt"),
        } satisfies ScheduleOverride;
      })
      .filter((o): o is ScheduleOverride => o !== null);

    const attendance: AttendanceRecord[] = attendanceDocs
      .map((doc) => {
        const f = doc.fields;
        const subjectId = readString(f, "subjectId");
        const date = readString(f, "date");
        const periodId = parsePeriod(readString(f, "periodId"));
        const status = parseAttendanceStatus(readString(f, "status"));
        if (!subjectId || !date || !periodId || !status) return null;
        return {
          id: docIdFromName(doc.name),
          subjectId,
          date,
          periodId,
          slotCode: readString(f, "slotCode"),
          status,
          note: readString(f, "note"),
          updatedAt: readString(f, "updatedAt"),
        } satisfies AttendanceRecord;
      })
      .filter((a): a is AttendanceRecord => a !== null);

    this.lastError = null;
    return { settings, subjects, overrides, attendance };
  }

  private async commitWrites(writes: unknown[]): Promise<void> {
    if (writes.length === 0) return;
    // Firestore commit supports up to 500 writes per batch; chunk safely at 400.
    for (let i = 0; i < writes.length; i += 400) {
      const chunk = writes.slice(i, i + 400);
      const res = await this.authorizedFetch(FIRESTORE_COMMIT, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ writes: chunk }),
      });
      if (!res.ok) {
        const txt = await res.text();
        const msg = `Firestore commit failed (${res.status}): ${txt.slice(0, 350)}`;
        this.lastError = msg;
        throw new Error(msg);
      }
    }
    this.lastError = null;
  }

  public async saveSettings(settings: UserSettings): Promise<void> {
    const uid = await this.ensureUid();
    const docName = `${DOC_ROOT_PATH}/users/${uid}`;
    // Exact hasOnly keys required by deployed firestore.rules
    await this.commitWrites([
      {
        update: {
          name: docName,
          fields: {
            uid: toStringValue(uid),
            targetAttendance: toIntValue(Math.max(1, Math.min(100, settings.targetAttendance))),
            notificationsEnabled: toBoolValue(false),
            theme: toStringValue("light"),
            semesterName: toStringValue(settings.semesterName.slice(0, 60)),
          },
        },
        updateTransforms: [{ fieldPath: "updatedAt", setToServerValue: "REQUEST_TIME" }],
      },
    ]);
  }

  public async upsertSubject(subject: Subject, isNew: boolean): Promise<void> {
    const uid = await this.ensureUid();
    const docName = `${DOC_ROOT_PATH}/users/${uid}/subjects/${subject.id}`;
    const hasEff = Object.keys(subject.slotEffectiveFrom).length > 0;

    if (isNew) {
      const fields: Record<string, FirestoreValue> = {
        id: toStringValue(subject.id.slice(0, 64)),
        ownerId: toStringValue(uid),
        code: toStringValue(""),
        name: toStringValue(subject.name.slice(0, 80)),
        instructor: toStringValue(subject.instructor.slice(0, 80)),
        room: toStringValue(""),
        slots: toStringArrayValue(subject.slots.slice(0, 8)),
        color: toStringValue(subject.color.toLowerCase()),
        targetAttendance: toIntValue(Math.max(1, Math.min(100, subject.targetAttendance))),
      };
      if (hasEff) {
        fields.slotEffectiveFrom = toStringMapValue(subject.slotEffectiveFrom);
      }
      await this.commitWrites([
        {
          update: { name: docName, fields },
          updateTransforms: [
            { fieldPath: "createdAt", setToServerValue: "REQUEST_TIME" },
            { fieldPath: "updatedAt", setToServerValue: "REQUEST_TIME" },
          ],
        },
      ]);
    } else {
      const fields: Record<string, FirestoreValue> = {
        code: toStringValue(""),
        name: toStringValue(subject.name.slice(0, 80)),
        instructor: toStringValue(subject.instructor.slice(0, 80)),
        room: toStringValue(""),
        slots: toStringArrayValue(subject.slots.slice(0, 8)),
        color: toStringValue(subject.color.toLowerCase()),
        targetAttendance: toIntValue(Math.max(1, Math.min(100, subject.targetAttendance))),
      };
      const fieldPaths = [
        "code",
        "name",
        "instructor",
        "room",
        "slots",
        "color",
        "targetAttendance",
        "slotEffectiveFrom",
      ];
      if (hasEff) {
        fields.slotEffectiveFrom = toStringMapValue(subject.slotEffectiveFrom);
      }
      // When slotEffectiveFrom is in updateMask but omitted from fields, Firestore deletes the field cleanly!
      await this.commitWrites([
        {
          update: { name: docName, fields },
          updateMask: { fieldPaths },
          updateTransforms: [{ fieldPath: "updatedAt", setToServerValue: "REQUEST_TIME" }],
        },
      ]);
    }
  }

  public async deleteSubjectCascade(
    subjectId: string,
    overrideIds: string[],
    attendanceIds: string[],
  ): Promise<void> {
    const uid = await this.ensureUid();
    const writes: unknown[] = [
      { delete: `${DOC_ROOT_PATH}/users/${uid}/subjects/${subjectId}` },
      ...overrideIds.map((id) => ({
        delete: `${DOC_ROOT_PATH}/users/${uid}/overrides/${id}`,
      })),
      ...attendanceIds.map((id) => ({
        delete: `${DOC_ROOT_PATH}/users/${uid}/attendance/${id}`,
      })),
    ];
    await this.commitWrites(writes);
  }

  public async deleteSubject(subjectId: string): Promise<void> {
    const uid = await this.ensureUid();
    await this.commitWrites([
      { delete: `${DOC_ROOT_PATH}/users/${uid}/subjects/${subjectId}` },
    ]);
  }

  public async createOverride(ov: ScheduleOverride): Promise<void> {
    const uid = await this.ensureUid();
    const docName = `${DOC_ROOT_PATH}/users/${uid}/overrides/${ov.id}`;
    await this.commitWrites([
      {
        update: {
          name: docName,
          fields: {
            id: toStringValue(ov.id.slice(0, 64)),
            ownerId: toStringValue(uid),
            type: toStringValue(ov.type.toLowerCase()),
            subjectId: toStringValue(ov.subjectId.slice(0, 64)),
            originalDate: toStringValue(ov.originalDate),
            originalPeriodId: toStringValue(ov.originalPeriodId ?? ""),
            originalSlotCode: toStringValue(ov.originalSlotCode.slice(0, 16)),
            newDate: toStringValue(ov.newDate),
            newPeriodId: toStringValue(ov.newPeriodId ?? ""),
            newRoom: toStringValue(""),
            reason: toStringValue(ov.reason.slice(0, 160)),
          },
        },
        updateTransforms: [
          { fieldPath: "createdAt", setToServerValue: "REQUEST_TIME" },
          { fieldPath: "updatedAt", setToServerValue: "REQUEST_TIME" },
        ],
      },
    ]);
  }

  public async deleteOverride(overrideId: string): Promise<void> {
    const uid = await this.ensureUid();
    await this.commitWrites([
      { delete: `${DOC_ROOT_PATH}/users/${uid}/overrides/${overrideId}` },
    ]);
  }

  private buildAttendanceWrite(uid: string, record: AttendanceRecord) {
    const docName = `${DOC_ROOT_PATH}/users/${uid}/attendance/${record.id}`;
    const statusWire =
      record.status === "PRESENT"
        ? "present"
        : record.status === "ABSENT"
          ? "absent"
          : record.status === "NOT_TAKEN"
            ? "not_taken"
            : "canceled";
    return {
      update: {
        name: docName,
        fields: {
          id: toStringValue(record.id.slice(0, 96)),
          ownerId: toStringValue(uid),
          subjectId: toStringValue(record.subjectId.slice(0, 64)),
          date: toStringValue(record.date),
          periodId: toStringValue(record.periodId),
          slotCode: toStringValue((record.slotCode || "SLOT").slice(0, 16)),
          status: toStringValue(statusWire),
          note: toStringValue(record.note.slice(0, 160)),
        },
      },
      updateTransforms: [{ fieldPath: "updatedAt", setToServerValue: "REQUEST_TIME" }],
    };
  }

  public async upsertAttendance(record: AttendanceRecord): Promise<void> {
    const uid = await this.ensureUid();
    await this.commitWrites([this.buildAttendanceWrite(uid, record)]);
  }

  public async upsertAttendanceBatch(records: AttendanceRecord[]): Promise<void> {
    if (records.length === 0) return;
    const uid = await this.ensureUid();
    await this.commitWrites(records.map((r) => this.buildAttendanceWrite(uid, r)));
  }

  public async deleteAttendance(recordId: string): Promise<void> {
    const uid = await this.ensureUid();
    await this.commitWrites([
      { delete: `${DOC_ROOT_PATH}/users/${uid}/attendance/${recordId}` },
    ]);
  }

  public async fetchLiveFriendShare(
    shareKey: string,
  ): Promise<{ schedule: SharedSchedule | null; updatedAt: string | null; stopped: boolean }> {
    const res = await this.authorizedFetch(
      `${FIRESTORE_BASE}/slotOneShares/${encodeURIComponent(shareKey)}`,
    );
    if (res.status === 404) {
      return { schedule: null, updatedAt: null, stopped: true };
    }
    if (!res.ok) {
      throw new Error(`Failed reading friend share (${res.status})`);
    }
    const doc = (await res.json()) as FirestoreDocument;
    const raw = readString(doc.fields, "schedule");
    const updatedAt = readString(doc.fields, "updatedAt") || null;
    if (!raw) {
      return { schedule: null, updatedAt, stopped: true };
    }
    const parsed = JSON.parse(raw) as SharedSchedule;
    return { schedule: parsed, updatedAt, stopped: false };
  }
}
