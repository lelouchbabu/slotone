import fs from "node:fs";
import path from "node:path";
import { DATA_DIR } from "./config.mjs";
import { HttpError } from "./http.mjs";

const busData = JSON.parse(fs.readFileSync(path.join(DATA_DIR, "bus.json"), "utf8"));

export const BUS_STOPS = busData.stops;
export const BUS_TRIPS = busData.trips;
export const BUS_DAY_TYPE = busData.dayType ?? "weekday";
export const BUS_SOURCE = busData.source;

function toMinutes(hhmm) {
  const [h, m] = hhmm.split(":").map(Number);
  return h * 60 + m;
}

function pad2(n) {
  return String(n).padStart(2, "0");
}

export function formatMinutes(totalMinutes) {
  const normalized = ((totalMinutes % 1440) + 1440) % 1440;
  return `${pad2(Math.floor(normalized / 60))}:${pad2(normalized % 60)}`;
}

export function format12h(hhmm) {
  const [h, m] = hhmm.split(":").map(Number);
  const suffix = h >= 12 ? "PM" : "AM";
  const hour12 = h % 12 === 0 ? 12 : h % 12;
  return `${hour12}:${pad2(m)} ${suffix}`;
}

export function currentIstMinutes(now = new Date()) {
  const parts = new Intl.DateTimeFormat("en-GB", {
    timeZone: "Asia/Kolkata",
    hour: "2-digit",
    minute: "2-digit",
    hourCycle: "h23",
  }).formatToParts(now);
  const hour = Number(parts.find((p) => p.type === "hour")?.value ?? 0);
  const minute = Number(parts.find((p) => p.type === "minute")?.value ?? 0);
  return hour * 60 + minute;
}

export function currentIstDate(now = new Date()) {
  const parts = new Intl.DateTimeFormat("en-CA", {
    timeZone: "Asia/Kolkata",
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
    weekday: "short",
  }).formatToParts(now);
  const get = (type) => parts.find((p) => p.type === type)?.value;
  return {
    date: `${get("year")}-${get("month")}-${get("day")}`,
    weekday: get("weekday"),
    isWeekend: get("weekday") === "Sat" || get("weekday") === "Sun",
  };
}

/**
 * Parse an `at` / `after` query value.
 * Accepts "HH:MM", "H:MM AM/PM", or a full ISO-8601 timestamp (converted to IST).
 */
export function parseTimeParam(raw) {
  if (!raw) return null;
  const value = raw.trim();
  const hhmm = value.match(/^(\d{1,2}):(\d{2})$/);
  if (hhmm) {
    const h = Number(hhmm[1]);
    const m = Number(hhmm[2]);
    if (h > 23 || m > 59) throw new HttpError(400, "INVALID_TIME", `Invalid time: ${raw}`);
    return h * 60 + m;
  }
  const ampm = value.match(/^(\d{1,2}):(\d{2})\s*([AaPp][Mm])$/);
  if (ampm) {
    let h = Number(ampm[1]);
    const m = Number(ampm[2]);
    if (h < 1 || h > 12 || m > 59) throw new HttpError(400, "INVALID_TIME", `Invalid time: ${raw}`);
    const isPm = ampm[3].toLowerCase() === "pm";
    if (isPm && h !== 12) h += 12;
    if (!isPm && h === 12) h = 0;
    return h * 60 + m;
  }
  const parsed = new Date(value);
  if (!Number.isNaN(parsed.getTime())) return currentIstMinutes(parsed);
  throw new HttpError(400, "INVALID_TIME", `Invalid time: ${raw}. Use HH:MM, h:mm AM/PM, or ISO-8601.`);
}

export function normalizeStopName(input) {
  if (!input) return null;
  const needle = input.trim().toLowerCase().replace(/\s+/g, " ");
  const aliases = {
    mbh: "Mega Boys Hostel",
    "mega boys hostel": "Mega Boys Hostel",
    "mega boys": "Mega Boys Hostel",
    east: "East Campus",
    "east campus": "East Campus",
    lh: "Ladies Hostel",
    "ladies hostel": "Ladies Hostel",
    south: "South Campus",
    "south campus": "South Campus",
    arch: "Architecture",
    architecture: "Architecture",
  };
  if (aliases[needle]) return aliases[needle];
  return BUS_STOPS.find((stop) => stop.toLowerCase() === needle) ?? null;
}

export function serializeTrip(trip, atMinutes = null) {
  const departMinutes = toMinutes(trip.depart);
  const minutesFromNow = atMinutes === null ? null : departMinutes - atMinutes;
  return {
    from: trip.from,
    departAt: trip.depart,
    departAt12h: format12h(trip.depart),
    bus: trip.bus,
    destination: trip.destination,
    route: trip.route,
    stopsText: trip.route.join(" -> "),
    ...(minutesFromNow === null
      ? {}
      : {
          minutesFromNow,
          status: minutesFromNow <= 0 ? "departed" : minutesFromNow <= 5 ? "boarding" : "scheduled",
        }),
  };
}

export function getTimings({ from, after, limit } = {}) {
  const stop = from ? normalizeStopName(from) : null;
  if (from && !stop) {
    throw new HttpError(404, "UNKNOWN_STOP", `Unknown departure point: ${from}`, { stops: BUS_STOPS });
  }
  const atMinutes = after === null || after === undefined ? null : parseTimeParam(after);
  let trips = BUS_TRIPS.filter((trip) => !stop || trip.from === stop);

  if (atMinutes !== null) {
    trips = trips
      .filter((trip) => toMinutes(trip.depart) >= atMinutes)
      .sort((a, b) => toMinutes(a.depart) - toMinutes(b.depart));
  }
  if (limit !== undefined && limit !== null) trips = trips.slice(0, limit);

  return {
    dayType: BUS_DAY_TYPE,
    timezone: "Asia/Kolkata",
    from: stop,
    stops: BUS_STOPS,
    count: trips.length,
    trips: trips.map((trip) => serializeTrip(trip, atMinutes)),
    source: BUS_SOURCE,
  };
}

export function getStops() {
  return {
    dayType: BUS_DAY_TYPE,
    stops: BUS_STOPS,
    aliases: {
      MBH: "Mega Boys Hostel",
      "East": "East Campus",
      LH: "Ladies Hostel",
      "South": "South Campus",
      Arch: "Architecture",
    },
    source: BUS_SOURCE,
  };
}
