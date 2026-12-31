import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { addDaysIso, dayKeyFromDateStr } from "./nitcCalendar.js";
import { currentMinutesIst, isValidIsoDate, todayIsoIst } from "./timetableEngine.js";

const RECVERSE_BASE_URL =
  process.env.RECVERSE_BASE_URL?.trim().replace(/\/+$/, "") ||
  "https://recverse.ibinujaleel.dev";
const RECVERSE_PUBLISHABLE_KEY =
  process.env.RECVERSE_PUBLISHABLE_KEY?.trim() ||
  "sb_publishable_ECrMAbJDhekxUc5nKa_OiQ_jhYNRptU";

const LAUNDRY_TTL_MS = 15_000;
const MESS_TTL_MS = 5 * 60_000;
const UPSTREAM_TIMEOUT_MS = 10_000;

interface CacheEntry<T> {
  value: T;
  expiresAt: number;
}

class TtlCache {
  private readonly entries = new Map<string, CacheEntry<unknown>>();

  peek<T>(key: string): { value: T; stale: boolean } | null {
    const hit = this.entries.get(key);
    if (!hit) return null;
    return { value: hit.value as T, stale: Date.now() >= hit.expiresAt };
  }

  set<T>(key: string, value: T, ttlMs: number): void {
    this.entries.set(key, { value, expiresAt: Date.now() + ttlMs });
  }
}

const cache = new TtlCache();

// ────────────────────────── DATASET DISCOVERY ──────────────────────────

function resolveCampusDataDir(): string | null {
  const fromEnv = process.env.SLOTONE_CAMPUS_DATA_DIR?.trim();
  const here = path.dirname(fileURLToPath(import.meta.url));
  const candidates = [
    fromEnv,
    // Running from dist/src/campusTools.js -> repo root is ../../../
    path.resolve(here, "../../../app/src/main/assets/campus"),
    // Running from src/campusTools.ts -> repo root is ../../
    path.resolve(here, "../../app/src/main/assets/campus"),
    // Fallback to repo api/data
    path.resolve(here, "../../../api/data"),
    path.resolve(here, "../../api/data"),
  ].filter((p): p is string => Boolean(p));

  for (const dir of candidates) {
    if (fs.existsSync(path.join(dir, "bus.json")) || fs.existsSync(path.join(dir, "mess-menu.json"))) {
      return dir;
    }
  }
  return null;
}

const CAMPUS_DATA_DIR = resolveCampusDataDir();

function loadJsonFile<T>(filename: string, fallback: T): T {
  if (!CAMPUS_DATA_DIR) return fallback;
  const full = path.join(CAMPUS_DATA_DIR, filename);
  if (!fs.existsSync(full)) return fallback;
  try {
    return JSON.parse(fs.readFileSync(full, "utf8")) as T;
  } catch {
    return fallback;
  }
}

// ────────────────────────── TYPES ──────────────────────────

export interface BusTripRaw {
  from: string;
  depart?: string;
  departAt?: string;
  departAt12h?: string;
  bus: string;
  destination: string;
  route: string[];
}

export interface BusDataset {
  source: string;
  dayType: string;
  timezone: string;
  notes: string[];
  stops: string[];
  trips: BusTripRaw[];
}

export interface MessMealRaw {
  meal: string;
  timeWindow: string;
  items: string[];
  extras?: string[];
  flagged?: boolean;
  notes?: string[];
}

export interface MessMenuDataset {
  source: string;
  messCodes: string[];
  pureVegMessCodes?: string[];
  messRotations?: Record<string, Record<string, number>>;
  cycle: Record<string, MessMealRaw[]>;
  pureVegCycle?: Record<string, MessMealRaw[]>;
}

export interface CraveboxMachine {
  id: string;
  name: string;
  label?: string;
  location?: string;
  vpin?: string;
}

export interface CraveboxMachineDataset {
  source: string;
  machines: CraveboxMachine[];
  vpinNotes?: string;
}

export interface CraveboxItem {
  id: string;
  name: string;
  category: string;
  price: number;
  left: number | null;
  inStock: boolean;
  thumbnailAsset?: string;
}

export interface CraveboxStockSnapshot {
  machine: CraveboxMachine;
  fetchedAt: string;
  totalItems: number;
  inStockCount: number;
  categories: string[];
  items: CraveboxItem[];
}

export interface LaundryMachine {
  id: string;
  name: string;
  kind: string;
  state: string;
  location: string;
  locationLabel: string;
  remainingMin: number;
  doorOpen: boolean;
  model: string | null;
}

export interface LaundryStatus {
  fetchedAt: string;
  store: { id: string | null; name: string };
  summary: {
    washersFree: number;
    washersTotal: number;
    dryersFree: number;
    dryersTotal: number;
    washersBusy: number;
    dryersBusy: number;
    washersBusyness: string;
    dryersBusyness: string;
  };
  machines: LaundryMachine[];
  locations: string[];
  cached: boolean;
  stale: boolean;
}

// Lazy-loaded immutable datasets
let busDatasetCache: BusDataset | null = null;
let messDatasetCache: MessMenuDataset | null = null;
let craveboxMachinesCache: CraveboxMachineDataset | null = null;
let craveboxStockCache: Record<string, CraveboxStockSnapshot> | null = null;

function getBusDataset(): BusDataset {
  if (!busDatasetCache) {
    busDatasetCache = loadJsonFile<BusDataset>("bus.json", {
      source: "unavailable",
      dayType: "weekday",
      timezone: "Asia/Kolkata",
      notes: [],
      stops: [],
      trips: [],
    });
  }
  return busDatasetCache;
}

function getMessDataset(): MessMenuDataset {
  if (!messDatasetCache) {
    messDatasetCache = loadJsonFile<MessMenuDataset>("mess-menu.json", {
      source: "unavailable",
      messCodes: [],
      pureVegMessCodes: [],
      messRotations: {},
      cycle: {},
      pureVegCycle: {},
    });
  }
  return messDatasetCache;
}

function getCraveboxMachinesDataset(): CraveboxMachineDataset {
  if (!craveboxMachinesCache) {
    craveboxMachinesCache = loadJsonFile<CraveboxMachineDataset>("cravebox-machines.json", {
      source: "unavailable",
      machines: [],
    });
  }
  return craveboxMachinesCache;
}

function getCraveboxStockDataset(): Record<string, CraveboxStockSnapshot> {
  if (!craveboxStockCache) {
    craveboxStockCache = loadJsonFile<Record<string, CraveboxStockSnapshot>>(
      "cravebox-stock.json",
      {},
    );
  }
  return craveboxStockCache;
}

// ────────────────────────── BUS TIMINGS ENGINE ──────────────────────────

const STOP_ALIASES: Record<string, string> = {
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

export function normalizeBusStop(input?: string | null): string | null {
  if (!input) return null;
  const needle = input.trim().toLowerCase().replace(/\s+/g, " ");
  if (STOP_ALIASES[needle]) return STOP_ALIASES[needle];
  const dataset = getBusDataset();
  return dataset.stops.find((s) => s.toLowerCase() === needle) ?? null;
}

function parseHhmmToMinutes(hhmm: string): number | null {
  const m = hhmm.trim().match(/^(\d{1,2}):(\d{2})$/);
  if (!m) return null;
  const h = Number(m[1]);
  const min = Number(m[2]);
  if (h < 0 || h > 23 || min < 0 || min > 59) return null;
  return h * 60 + min;
}

export function parseTimeQueryToMinutes(raw: string): number {
  const val = raw.trim();
  const hhmm = parseHhmmToMinutes(val);
  if (hhmm !== null) return hhmm;

  const ampm = val.match(/^(\d{1,2}):(\d{2})\s*([AaPp][Mm])$/);
  if (ampm) {
    let h = Number(ampm[1]);
    const min = Number(ampm[2]);
    if (h < 1 || h > 12 || min > 59) {
      throw new Error(`Invalid time "${raw}". Use HH:MM (24h) or h:mm AM/PM.`);
    }
    const isPm = ampm[3].toLowerCase() === "pm";
    if (isPm && h !== 12) h += 12;
    if (!isPm && h === 12) h = 0;
    return h * 60 + min;
  }

  throw new Error(`Invalid time "${raw}". Use HH:MM (e.g. "17:30") or h:mm AM/PM (e.g. "5:30 PM").`);
}

function format12h(hhmm: string): string {
  const mins = parseHhmmToMinutes(hhmm);
  if (mins === null) return hhmm;
  const h = Math.floor(mins / 60);
  const m = mins % 60;
  const suffix = h >= 12 ? "PM" : "AM";
  const h12 = h % 12 === 0 ? 12 : h % 12;
  return `${h12}:${String(m).padStart(2, "0")} ${suffix}`;
}

function formatCountdown(deltaMin: number): string {
  if (deltaMin < 0) return `${-deltaMin}m ago`;
  if (deltaMin === 0) return "Now";
  if (deltaMin < 60) return `in ${deltaMin}m`;
  const h = Math.floor(deltaMin / 60);
  const m = deltaMin % 60;
  return m === 0 ? `in ${h}h` : `in ${h}h ${m}m`;
}

export function getBusStopsInfo() {
  const dataset = getBusDataset();
  const counts: Record<string, number> = {};
  for (const s of dataset.stops) counts[s] = 0;
  for (const t of dataset.trips) counts[t.from] = (counts[t.from] ?? 0) + 1;
  return {
    dayType: dataset.dayType,
    timezone: dataset.timezone,
    stops: dataset.stops,
    tripCountsByStop: counts,
    aliases: {
      MBH: "Mega Boys Hostel",
      East: "East Campus",
      LH: "Ladies Hostel",
      South: "South Campus",
      Arch: "Architecture",
    },
    notes: dataset.notes,
    source: dataset.source,
  };
}

export function getBusTimings(params: {
  from?: string;
  after?: string;
  limit?: number;
} = {}) {
  const dataset = getBusDataset();
  const stop = params.from ? normalizeBusStop(params.from) : null;
  if (params.from && !stop) {
    throw new Error(
      `Unknown NITC bus stop "${params.from}". Valid stops: ${dataset.stops.join(", ")} (or aliases: MBH, East, LH, South, Arch).`,
    );
  }
  const afterMin = params.after ? parseTimeQueryToMinutes(params.after) : null;

  let trips = dataset.trips
    .filter((t) => !stop || t.from === stop)
    .map((t) => {
      const depart24 = t.depart || t.departAt || "";
      const departMin = parseHhmmToMinutes(depart24) ?? 0;
      return { raw: t, depart24, departMin };
    });

  if (afterMin !== null) {
    trips = trips
      .filter((x) => x.departMin >= afterMin)
      .sort((a, b) => a.departMin - b.departMin);
  }
  if (params.limit !== undefined) {
    trips = trips.slice(0, Math.max(1, params.limit));
  }

  return {
    dayType: dataset.dayType,
    timezone: "Asia/Kolkata",
    from: stop,
    count: trips.length,
    trips: trips.map(({ raw, depart24, departMin }) => {
      const delta = afterMin !== null ? departMin - afterMin : null;
      return {
        from: raw.from,
        departAt: depart24,
        departAt12h: raw.departAt12h || format12h(depart24),
        bus: raw.bus,
        destination: raw.destination,
        route: raw.route,
        stopsText: raw.route.join(" -> "),
        ...(delta !== null
          ? {
              minutesFromRef: delta,
              countdown: formatCountdown(delta),
              status: delta < 0 ? "departed" : delta <= 5 ? "boarding" : "scheduled",
            }
          : {}),
      };
    }),
    source: dataset.source,
  };
}

export function getNextBuses(params: {
  from?: string;
  defaultStop?: string;
  at?: string;
  date?: string;
  limit?: number;
} = {}) {
  const dataset = getBusDataset();
  const requestedStop = params.from?.trim() || params.defaultStop || "Mega Boys Hostel";
  const stop = normalizeBusStop(requestedStop);
  if (!stop) {
    throw new Error(
      `Unknown NITC bus stop "${requestedStop}". Valid stops: ${dataset.stops.join(", ")}.`,
    );
  }

  const today = params.date ?? todayIsoIst();
  if (!isValidIsoDate(today)) throw new Error(`Invalid date: ${today}`);
  const dayKey = dayKeyFromDateStr(today);
  const isWeekend = dayKey === "SAT" || dayKey === "SUN";
  const refMin = params.at ? parseTimeQueryToMinutes(params.at) : currentMinutesIst();
  const limit = Math.min(20, Math.max(1, params.limit ?? 5));

  const stopTrips = dataset.trips
    .filter((t) => t.from === stop)
    .map((t) => {
      const depart24 = t.depart || t.departAt || "";
      const departMin = parseHhmmToMinutes(depart24) ?? 0;
      return { raw: t, depart24, departMin };
    })
    .sort((a, b) => a.departMin - b.departMin);

  const upcomingRaw = isWeekend ? [] : stopTrips.filter((x) => x.departMin >= refMin);
  const upcoming = upcomingRaw.slice(0, limit).map(({ raw, depart24, departMin }) => {
    const delta = departMin - refMin;
    return {
      from: raw.from,
      departAt: depart24,
      departAt12h: raw.departAt12h || format12h(depart24),
      bus: raw.bus,
      destination: raw.destination,
      route: raw.route,
      stopsText: raw.route.join(" -> "),
      minutesFromNow: delta,
      countdown: formatCountdown(delta),
      status: delta <= 5 ? "boarding" : "scheduled",
    };
  });

  // Compute next weekday service date if weekend or no remaining buses today
  let nextServiceDate = today;
  if (isWeekend || upcoming.length === 0) {
    nextServiceDate = addDaysIso(today, 1);
    while (dayKeyFromDateStr(nextServiceDate) === "SAT" || dayKeyFromDateStr(nextServiceDate) === "SUN") {
      nextServiceDate = addDaysIso(nextServiceDate, 1);
    }
  }

  return {
    date: today,
    day: dayKey,
    isWeekend,
    from: stop,
    referenceTimeIst: `${String(Math.floor(refMin / 60)).padStart(2, "0")}:${String(refMin % 60).padStart(2, "0")}`,
    next: upcoming[0] ?? null,
    upcomingCount: upcomingRaw.length,
    upcoming,
    nextServiceDate,
    firstBusNextServiceDay:
      upcoming.length === 0 && stopTrips[0]
        ? {
            departAt: stopTrips[0].depart24,
            departAt12h: stopTrips[0].raw.departAt12h || format12h(stopTrips[0].depart24),
            bus: stopTrips[0].raw.bus,
            destination: stopTrips[0].raw.destination,
          }
        : null,
    note: isWeekend
      ? "NITC campus shuttles run on weekdays only. Showing next weekday service date."
      : upcoming.length === 0
        ? "No more buses remaining today from this stop."
        : null,
  };
}

// ────────────────────────── RECVERSE LIVE HELPERS ──────────────────────────

function recverseHeaders(): Record<string, string> {
  return {
    Accept: "application/json",
    apikey: RECVERSE_PUBLISHABLE_KEY,
    Authorization: `Bearer ${RECVERSE_PUBLISHABLE_KEY}`,
  };
}

async function fetchJsonWithTimeout<T>(url: string, headers: Record<string, string>): Promise<T> {
  const res = await fetch(url, {
    headers,
    signal: AbortSignal.timeout(UPSTREAM_TIMEOUT_MS),
  });
  if (!res.ok) {
    const txt = await res.text().catch(() => "");
    throw new Error(`Upstream HTTP ${res.status}: ${txt.slice(0, 180)}`);
  }
  return (await res.json()) as T;
}

async function fetchRecverseTable<T>(
  table: string,
  query: string,
  order: string,
  ttlMs = MESS_TTL_MS,
): Promise<{ data: T[]; stale: boolean }> {
  const key = `recverse:${table}:${query}:${order}`;
  const cached = cache.peek<T[]>(key);
  if (cached && !cached.stale) {
    return { data: cached.value, stale: false };
  }
  const params = new URLSearchParams(query);
  if (order) params.set("order", order);
  const url = `${RECVERSE_BASE_URL}/rest/v1/${table}?${params.toString()}`;
  try {
    const data = await fetchJsonWithTimeout<T[]>(url, recverseHeaders());
    if (!Array.isArray(data)) throw new Error(`Expected array from ${table}`);
    cache.set(key, data, ttlMs);
    return { data, stale: false };
  } catch (err) {
    if (cached) return { data: cached.value, stale: true };
    throw err;
  }
}

// ────────────────────────── MESS MENU ENGINE ──────────────────────────

const MEAL_WINDOWS: Record<string, [number, number]> = {
  breakfast: [7 * 60, 9 * 60],
  lunch: [11 * 60 + 45, 14 * 60],
  snacks: [16 * 60, 17 * 60 + 30],
  dinner: [19 * 60, 21 * 60],
};

const ISO_WEEKDAY_NAMES = [
  "",
  "Monday",
  "Tuesday",
  "Wednesday",
  "Thursday",
  "Friday",
  "Saturday",
  "Sunday",
];

function isoWeekdayForDate(dateStr: string): number {
  const [y, m, d] = dateStr.split("-").map(Number);
  const dow = new Date(Date.UTC(y, m - 1, d)).getUTCDay(); // 0=Sun..6=Sat
  return dow === 0 ? 7 : dow;
}

export function normalizeMessCode(raw?: string | null): string | null {
  if (!raw) return null;
  const trimmed = raw.trim();
  const dataset = getMessDataset();
  return (
    dataset.messCodes.find((c) => c.toLowerCase() === trimmed.toLowerCase()) ??
    null
  );
}

export function isPureVegMess(messCode: string): boolean {
  const dataset = getMessDataset();
  return (dataset.pureVegMessCodes ?? []).some(
    (c) => c.toLowerCase() === messCode.trim().toLowerCase(),
  );
}

export function cycleDayForMess(messCode: string, dateStr: string): number {
  const dataset = getMessDataset();
  const isoWeekday = isoWeekdayForDate(dateStr);
  if (isPureVegMess(messCode)) return isoWeekday;
  const rotEntry = Object.entries(dataset.messRotations ?? {}).find(
    ([k]) => k.toLowerCase() === messCode.trim().toLowerCase(),
  );
  const mapped = rotEntry?.[1]?.[String(isoWeekday)];
  return mapped && mapped >= 1 && mapped <= 7 ? mapped : isoWeekday;
}

interface RawMessFlag {
  id: string;
  cycle_day: number;
  meal: string;
  note?: string | null;
}

interface RawMessCaterer {
  mess_code: string;
  caterer_name: string;
  approved_at?: string | null;
}

interface RawMessAlternative {
  id: string;
  name: string;
  item: string;
  price?: number | null;
  image_url?: string | null;
  priority?: number;
  is_active?: boolean;
  phone?: string | null;
  map_location?: string | null;
}

export async function getMessCaterers() {
  const { data, stale } = await fetchRecverseTable<RawMessCaterer>(
    "mess_caterers",
    "select=mess_code,caterer_name,approved_at",
    "mess_code.asc",
  );
  return {
    messes: data.map((r) => ({
      messCode: r.mess_code,
      catererName: r.caterer_name,
      approvedAt: r.approved_at ?? null,
    })),
    stale,
  };
}

export async function getMessFlags() {
  const { data, stale } = await fetchRecverseTable<RawMessFlag>(
    "mess_food_flags",
    "select=id,cycle_day,meal,note",
    "cycle_day.asc",
  );
  return {
    flags: data.map((r) => ({
      id: r.id,
      cycleDay: Number(r.cycle_day),
      meal: r.meal,
      note: r.note ?? null,
    })),
    stale,
  };
}

export async function getMessAlternatives(includeInactive = false) {
  const { data, stale } = await fetchRecverseTable<RawMessAlternative>(
    "mess_alternatives",
    "select=id,name,item,price,image_url,priority,is_active,phone,map_location",
    "priority.desc",
  );
  const rows = includeInactive ? data : data.filter((r) => Boolean(r.is_active));
  return {
    alternatives: rows.map((r) => ({
      id: r.id,
      name: r.name,
      item: r.item,
      price: r.price ?? null,
      priority: r.priority ?? 0,
      active: Boolean(r.is_active),
      phone: r.phone ?? null,
      mapLocation: r.map_location ?? null,
    })),
    stale,
  };
}

export async function getMessMenu(params: {
  date?: string;
  messCode?: string;
  defaultMessCode?: string;
  allDays?: boolean;
} = {}) {
  const dataset = getMessDataset();
  const rawMess = params.messCode?.trim() || params.defaultMessCode || "MBH2-1";
  const resolvedMess = normalizeMessCode(rawMess);
  if (!resolvedMess) {
    throw new Error(
      `Unknown NITC mess code "${rawMess}". Valid codes: ${dataset.messCodes.join(", ")}.`,
    );
  }
  const pureVeg = isPureVegMess(resolvedMess);

  let flags: Array<{ id: string; cycleDay: number; meal: string; note: string | null }> = [];
  let flagsStale = false;
  try {
    const res = await getMessFlags();
    flags = res.flags;
    flagsStale = res.stale;
  } catch {
    // Graceful offline degradation
  }

  let caterer: { messCode: string; catererName: string; approvedAt: string | null } | null = null;
  try {
    const res = await getMessCaterers();
    caterer =
      res.messes.find((m) => m.messCode.toLowerCase() === resolvedMess.toLowerCase()) ?? null;
  } catch {
    // Optional live caterer enrichment
  }

  const mapMealsForCycleDay = (
    isoWeekday: number,
    effectiveCycleDay: number,
    dateContext?: { isToday: boolean; isPast: boolean; nowMin: number },
  ) => {
    const rawMeals =
      pureVeg && dataset.pureVegCycle && Object.keys(dataset.pureVegCycle).length > 0
        ? dataset.pureVegCycle[String(isoWeekday)] ?? []
        : dataset.cycle[String(effectiveCycleDay)] ?? [];

    let assignedNext = false;
    return rawMeals.map((meal) => {
      let state: "PAST" | "NOW" | "NEXT" | "UPCOMING" = "UPCOMING";
      if (dateContext) {
        const win = MEAL_WINDOWS[meal.meal.trim().toLowerCase()];
        if (dateContext.isPast) {
          state = "PAST";
        } else if (!dateContext.isToday || !win) {
          state = "UPCOMING";
        } else if (dateContext.nowMin >= win[0] && dateContext.nowMin <= win[1]) {
          state = "NOW";
        } else if (dateContext.nowMin > win[1]) {
          state = "PAST";
        } else if (!assignedNext) {
          assignedNext = true;
          state = "NEXT";
        }
      }
      const matchedFlags = pureVeg
        ? []
        : flags.filter(
            (f) =>
              f.cycleDay === effectiveCycleDay &&
              f.meal.toLowerCase() === meal.meal.toLowerCase(),
          );
      const notes = Array.from(
        new Set([
          ...(meal.notes ?? []),
          ...matchedFlags.map((f) => f.note).filter((n): n is string => Boolean(n && n.trim())),
        ]),
      );
      return {
        meal: meal.meal,
        timeWindow: meal.timeWindow,
        state,
        items: meal.items,
        extras: meal.extras ?? [],
        flagged: Boolean(meal.flagged) || matchedFlags.length > 0,
        notes,
      };
    });
  };

  if (params.allDays) {
    const rotation = dataset.messRotations?.[resolvedMess];
    const week = [];
    for (let iso = 1; iso <= 7; iso++) {
      const effCycle = pureVeg ? iso : rotation?.[String(iso)] ?? iso;
      week.push({
        isoWeekday: iso,
        weekday: ISO_WEEKDAY_NAMES[iso],
        cycleDay: effCycle,
        meals: mapMealsForCycleDay(iso, effCycle),
      });
    }
    return {
      messCode: resolvedMess,
      isPureVeg: pureVeg,
      caterer,
      week,
      flagsStale,
      source: dataset.source,
    };
  }

  const today = todayIsoIst();
  const targetDate = params.date ?? today;
  if (!isValidIsoDate(targetDate)) {
    throw new Error(`Invalid date: ${targetDate}. Expected real YYYY-MM-DD date.`);
  }
  const isoWeekday = isoWeekdayForDate(targetDate);
  const effCycleDay = cycleDayForMess(resolvedMess, targetDate);
  const meals = mapMealsForCycleDay(isoWeekday, effCycleDay, {
    isToday: targetDate === today,
    isPast: targetDate < today,
    nowMin: currentMinutesIst(),
  });

  return {
    date: targetDate,
    weekday: ISO_WEEKDAY_NAMES[isoWeekday],
    messCode: resolvedMess,
    isPureVeg: pureVeg,
    cycleLabel: pureVeg ? "Pure Veg" : `Cycle Day ${effCycleDay}`,
    cycleDay: effCycleDay,
    caterer,
    currentMeal: meals.find((m) => m.state === "NOW") ?? null,
    nextMeal: meals.find((m) => m.state === "NEXT") ?? null,
    meals,
    flagsStale,
    source: dataset.source,
  };
}

export function searchMessDishes(params: {
  query: string;
  messCode?: string;
  defaultMessCode?: string;
}) {
  const dataset = getMessDataset();
  const needle = params.query.trim().toLowerCase();
  if (needle.length < 2) {
    throw new Error("Search query must be at least 2 characters.");
  }
  const rawMess = params.messCode?.trim() || params.defaultMessCode || "MBH2-1";
  const resolvedMess = normalizeMessCode(rawMess);
  if (!resolvedMess) {
    throw new Error(
      `Unknown NITC mess code "${rawMess}". Valid codes: ${dataset.messCodes.join(", ")}.`,
    );
  }
  const pureVeg = isPureVegMess(resolvedMess);
  const rotation = dataset.messRotations?.[resolvedMess];

  const matches = [];
  for (let iso = 1; iso <= 7; iso++) {
    const effCycle = pureVeg ? iso : rotation?.[String(iso)] ?? iso;
    const meals =
      pureVeg && dataset.pureVegCycle && Object.keys(dataset.pureVegCycle).length > 0
        ? dataset.pureVegCycle[String(iso)] ?? []
        : dataset.cycle[String(effCycle)] ?? [];
    for (const meal of meals) {
      const hits = [...meal.items, ...(meal.extras ?? [])].filter((item) =>
        item.toLowerCase().includes(needle),
      );
      if (hits.length > 0) {
        matches.push({
          weekday: ISO_WEEKDAY_NAMES[iso],
          isoWeekday: iso,
          cycleDay: effCycle,
          meal: meal.meal,
          timeWindow: meal.timeWindow,
          matchedItems: hits,
        });
      }
    }
  }

  return {
    query: params.query.trim(),
    messCode: resolvedMess,
    isPureVeg: pureVeg,
    matchCount: matches.length,
    matches,
  };
}

export function getMessCodesInfo() {
  const dataset = getMessDataset();
  return {
    messCodes: dataset.messCodes,
    pureVegMessCodes: dataset.pureVegMessCodes ?? [],
    source: dataset.source,
  };
}

// ────────────────────────── LIVE LAUNDRY CLIENT ──────────────────────────

function busynessLevel(free: number, total: number): string {
  if (total <= 0) return "unknown";
  const ratio = 1 - free / total;
  if (ratio < 0.35) return "low";
  if (ratio < 0.65) return "medium";
  if (ratio < 0.9) return "high";
  return "full";
}

interface RawLaundryPayload {
  fetchedAt?: string;
  store?: { id?: string | null; name?: string };
  summary?: {
    washersFree?: number;
    washersTotal?: number;
    dryersFree?: number;
    dryersTotal?: number;
  };
  machines?: Array<{
    id?: string;
    name?: string;
    kind?: string;
    state?: string;
    location?: string;
    locationLabel?: string;
    remainingMin?: number;
    doorOpen?: boolean;
    model?: string | null;
  }>;
}

export async function getLaundryStatus(params: {
  kind?: string;
  state?: string;
  location?: string;
  fresh?: boolean;
} = {}): Promise<LaundryStatus> {
  const baseKey = "laundry:raw";
  const cachedBase = cache.peek<Omit<LaundryStatus, "cached" | "stale">>(baseKey);

  let base: Omit<LaundryStatus, "cached" | "stale">;
  let cachedFlag = false;
  let staleFlag = false;

  if (!params.fresh && cachedBase && !cachedBase.stale) {
    base = cachedBase.value;
    cachedFlag = true;
  } else {
    try {
      const headers = recverseHeaders();
      if (params.fresh) {
        headers["Cache-Control"] = "no-cache";
      }
      const raw = await fetchJsonWithTimeout<RawLaundryPayload>(
        `${RECVERSE_BASE_URL}/functions/v1/laundry-status`,
        headers,
      );
      if (!raw || !raw.summary || !Array.isArray(raw.machines)) {
        throw new Error("Laundry upstream returned an unexpected payload.");
      }
      const machines: LaundryMachine[] = raw.machines.map((m) => ({
        id: m.id ?? "",
        name: m.name ?? "",
        kind: (m.kind ?? "").toLowerCase(),
        state: (m.state ?? "").toLowerCase(),
        location: (m.location ?? "").toLowerCase(),
        locationLabel: m.locationLabel ?? m.location ?? "",
        remainingMin: Number(m.remainingMin ?? 0),
        doorOpen: Boolean(m.doorOpen),
        model: m.model ?? null,
      }));
      const washersFree = Number(raw.summary.washersFree ?? 0);
      const washersTotal = Number(raw.summary.washersTotal ?? 0);
      const dryersFree = Number(raw.summary.dryersFree ?? 0);
      const dryersTotal = Number(raw.summary.dryersTotal ?? 0);
      base = {
        fetchedAt: raw.fetchedAt ?? new Date().toISOString(),
        store: {
          id: raw.store?.id ?? null,
          name: raw.store?.name?.trim() || "NITC Campus Laundry",
        },
        summary: {
          washersFree,
          washersTotal,
          dryersFree,
          dryersTotal,
          washersBusy: Math.max(0, washersTotal - washersFree),
          dryersBusy: Math.max(0, dryersTotal - dryersFree),
          washersBusyness: busynessLevel(washersFree, washersTotal),
          dryersBusyness: busynessLevel(dryersFree, dryersTotal),
        },
        machines,
        locations: Array.from(new Set(machines.map((m) => m.location).filter(Boolean))),
      };
      cache.set(baseKey, base, LAUNDRY_TTL_MS);
    } catch (err) {
      if (cachedBase) {
        base = cachedBase.value;
        cachedFlag = true;
        staleFlag = true;
      } else {
        throw err;
      }
    }
  }

  let machines = base.machines;
  const kindFilter = params.kind?.trim().toLowerCase();
  const stateFilter = params.state?.trim().toLowerCase();
  const locFilter = params.location?.trim().toLowerCase();
  if (kindFilter && kindFilter !== "all") {
    machines = machines.filter((m) => m.kind === kindFilter);
  }
  if (stateFilter && stateFilter !== "all") {
    machines = machines.filter((m) => m.state === stateFilter);
  }
  if (locFilter && locFilter !== "all") {
    machines = machines.filter(
      (m) =>
        m.location === locFilter ||
        m.location.includes(locFilter) ||
        m.locationLabel.toLowerCase().includes(locFilter),
    );
  }

  return {
    ...base,
    machines,
    cached: cachedFlag,
    stale: staleFlag,
  };
}

// ────────────────────────── CRAVEBOX VENDING ENGINE ──────────────────────────

function resolveCraveboxMachine(query: string): CraveboxMachine | undefined {
  const q = query.trim().toLowerCase();
  const { machines } = getCraveboxMachinesDataset();
  return (
    machines.find((m) => m.id.toLowerCase() === q) ??
    machines.find((m) => m.vpin === q) ??
    machines.find((m) => m.name.toLowerCase() === q) ??
    machines.find((m) => (m.location ?? "").toLowerCase() === q) ??
    machines.find(
      (m) =>
        m.name.toLowerCase().includes(q) ||
        (m.location ?? "").toLowerCase().includes(q),
    )
  );
}

export function listCraveboxMachines() {
  const dataset = getCraveboxMachinesDataset();
  const stockMap = getCraveboxStockDataset();
  return {
    source: dataset.source,
    vpinNotes: dataset.vpinNotes ?? null,
    count: dataset.machines.length,
    machines: dataset.machines.map((m) => {
      const snap = m.vpin ? stockMap[m.vpin] : undefined;
      return {
        ...m,
        hasBundledStock: Boolean(snap),
        inStockCount: snap?.inStockCount ?? null,
        totalItems: snap?.totalItems ?? null,
        lastSnapshotAt: snap?.fetchedAt ?? null,
      };
    }),
  };
}

export function getCraveboxStock(params: {
  machine?: string;
  defaultMachineId?: string;
  category?: string;
  inStockOnly?: boolean;
  query?: string;
  maxPrice?: number;
} = {}) {
  const machinesData = getCraveboxMachinesDataset();
  const stockMap = getCraveboxStockDataset();

  // Search across all machines if query is provided and machine is "all" or omitted with search intent
  const machineArg = params.machine?.trim();
  if (machineArg?.toLowerCase() === "all" || (!machineArg && params.query)) {
    const needle = (params.query ?? "").trim().toLowerCase();
    const catNeedle = params.category?.trim().toLowerCase();
    const results = [];
    for (const m of machinesData.machines) {
      const snap = m.vpin ? stockMap[m.vpin] : undefined;
      if (!snap) continue;
      const items = snap.items.filter((item) => {
        if (params.inStockOnly && !item.inStock) return false;
        if (params.maxPrice !== undefined && item.price > params.maxPrice) return false;
        if (catNeedle && item.category.toLowerCase() !== catNeedle) return false;
        if (needle && !item.name.toLowerCase().includes(needle)) return false;
        return true;
      });
      if (items.length > 0) {
        results.push({
          machine: m,
          snapshotAt: snap.fetchedAt,
          matchCount: items.length,
          items: items.map(({ thumbnailAsset: _t, ...rest }) => rest),
        });
      }
    }
    return {
      scope: "all_machines",
      query: params.query ?? null,
      category: params.category ?? null,
      machinesMatched: results.length,
      results,
      note: "Stock comes from the latest bundled Vendekin storefront snapshot.",
    };
  }

  const targetQuery = machineArg || params.defaultMachineId || "mbh2";
  const machine = resolveCraveboxMachine(targetQuery);
  if (!machine) {
    const valid = machinesData.machines.map((m) => `${m.id} (${m.name})`).join(", ");
    throw new Error(`Unknown Cravebox machine "${targetQuery}". Available: ${valid}`);
  }
  const snap = machine.vpin ? stockMap[machine.vpin] : undefined;
  if (!snap) {
    return {
      machine,
      available: false,
      message: "No stock snapshot is currently cached for this machine.",
    };
  }

  const needle = (params.query ?? "").trim().toLowerCase();
  const catNeedle = params.category?.trim().toLowerCase();
  const items = snap.items
    .filter((item) => {
      if (params.inStockOnly && !item.inStock) return false;
      if (params.maxPrice !== undefined && item.price > params.maxPrice) return false;
      if (catNeedle && item.category.toLowerCase() !== catNeedle) return false;
      if (needle && !item.name.toLowerCase().includes(needle)) return false;
      return true;
    })
    .map(({ thumbnailAsset: _t, ...rest }) => rest);

  return {
    machine,
    snapshotAt: snap.fetchedAt,
    categories: snap.categories,
    totalItemsInMachine: snap.totalItems,
    inStockCountInMachine: snap.inStockCount,
    returnedCount: items.length,
    items,
    note: "Stock reflects the latest bundled Vendekin storefront snapshot.",
  };
}
