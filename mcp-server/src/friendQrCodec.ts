import crypto from "node:crypto";
import zlib from "node:zlib";
import {
  FriendCourse,
  FriendProfile,
  SUBJECT_COLOR_VALUES,
  Subject,
  SubjectColorId,
} from "./models.js";
import { SLOT_MAP } from "./nitcSlots.js";

export const SHARE_KEY_REGEX = /^[a-f0-9]{32}$/;
const PREFIX = "slotone://friend/v1?d=";

interface CompactCourse {
  n: string;
  s: string[];
  c?: number;
}

interface CompactFriendPayload {
  i: string;
  u: string;
  t?: string;
  k: CompactCourse[];
  live?: string | null;
}

export function encodeMySchedule(params: {
  myId?: string;
  displayName: string;
  note?: string;
  subjects: Subject[];
  shareKey?: string | null;
}): string {
  const safeId = (params.myId?.trim() || `usr_${crypto.randomUUID().slice(0, 8)}`).slice(0, 32);
  const safeName = (params.displayName.trim() || "NITC Friend").slice(0, 40);
  const safeNote = (params.note ?? "").trim().slice(0, 40);

  const compact: CompactFriendPayload = {
    i: safeId,
    u: safeName,
    k: params.subjects.slice(0, 12).map((sub) => {
      const colorOrdinal = Math.max(0, SUBJECT_COLOR_VALUES.indexOf(sub.color));
      const item: CompactCourse = {
        n: sub.name.trim().slice(0, 48),
        s: sub.slots.filter((sl) => Boolean(SLOT_MAP[sl])).slice(0, 8),
      };
      if (colorOrdinal !== 0) item.c = colorOrdinal;
      return item;
    }),
  };
  if (safeNote) compact.t = safeNote;
  if (params.shareKey && SHARE_KEY_REGEX.test(params.shareKey)) {
    compact.live = params.shareKey;
  }

  const rawBytes = Buffer.from(JSON.stringify(compact), "utf8");
  const compressed = zlib.deflateRawSync(rawBytes, { level: zlib.constants.Z_BEST_COMPRESSION });
  const b64url = compressed.toString("base64url");
  return PREFIX + b64url;
}

export function decodeFriendPayload(rawInput: string): FriendProfile {
  const trimmed = rawInput.trim();
  if (!trimmed) {
    throw new Error("Empty QR code.");
  }

  let encodedPart: string;
  if (trimmed.toLowerCase().startsWith(PREFIX)) {
    encodedPart = trimmed.slice(PREFIX.length);
  } else if (trimmed.includes("?d=")) {
    encodedPart = trimmed.split("?d=")[1].split("&")[0];
  } else {
    throw new Error("Not a valid SlotOne friend QR code.");
  }

  if (encodedPart.length > 4096) {
    throw new Error("Share code is too long.");
  }

  const compressed = Buffer.from(encodedPart, "base64url");
  const inflated = zlib.inflateRawSync(compressed, { maxOutputLength: 32768 });
  const payload = JSON.parse(inflated.toString("utf8")) as CompactFriendPayload;

  if (!payload || typeof payload !== "object" || !Array.isArray(payload.k)) {
    throw new Error("Malformed SlotOne friend payload.");
  }
  if (payload.live != null && !SHARE_KEY_REGEX.test(payload.live)) {
    throw new Error("Invalid sharing key.");
  }

  const cleanName = (payload.u ?? "").trim().slice(0, 50) || "Friend";
  const courses: FriendCourse[] = [];
  for (const c of payload.k) {
    if (!c || typeof c.n !== "string" || !Array.isArray(c.s)) continue;
    const validSlots = Array.from(new Set(c.s.filter((sl) => Boolean(SLOT_MAP[sl]))));
    if (!c.n.trim() || validSlots.length === 0) continue;
    const colorIdx = typeof c.c === "number" ? c.c : 0;
    const color: SubjectColorId = SUBJECT_COLOR_VALUES[colorIdx] ?? "COBALT";
    courses.push({
      name: c.n.trim().slice(0, 80),
      slots: validSlots,
      color,
    });
  }

  const nowIso = new Date().toISOString();
  return {
    id: (payload.i ?? "").trim().slice(0, 40) || `fr_${crypto.randomUUID().slice(0, 8)}`,
    name: cleanName,
    note: (payload.t ?? "").trim().slice(0, 60),
    courses,
    shareKey: payload.live ?? null,
    schedule: null,
    addedAt: nowIso,
    updatedAt: nowIso,
  };
}
