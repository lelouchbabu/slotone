import fs from "node:fs";
import path from "node:path";
import { cache } from "./cache.mjs";
import { config, DATA_DIR } from "./config.mjs";
import { fetchJson, HttpError } from "./http.mjs";

const menuData = JSON.parse(fs.readFileSync(path.join(DATA_DIR, "mess-menu.json"), "utf8"));

export const MESS_CYCLE = menuData.cycle;
export const MESS_EXTRAS = menuData.extras ?? [];
export const MESS_CODES = menuData.messCodes ?? [];
export const MESS_SOURCE = menuData.source;

const WEEKDAY_NAMES = ["Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"];

function supabaseHeaders() {
  const key = config.recversePublishableKey;
  return {
    apikey: key,
    Authorization: `Bearer ${key}`,
  };
}

async function supabaseTable(table, { query = "select=*", cacheKey, ttlMs = config.cache.messMs, order } = {}) {
  const key = cacheKey ?? `${table}:${query}:${order ?? ""}`;
  const cached = cache.peek(key);
  if (cached && !cached.stale) return { data: cached.value, stale: false };

  const params = new URLSearchParams(query);
  if (order) params.set("order", order);
  const url = `${config.recverseBaseUrl}/rest/v1/${table}?${params.toString()}`;
  try {
    const data = await fetchJson(url, { headers: supabaseHeaders() });
    if (!Array.isArray(data)) throw new Error("expected an array");
    cache.set(key, data, ttlMs);
    return { data, stale: false };
  } catch (err) {
    if (cached) return { data: cached.value, stale: true };
    throw err;
  }
}

export function parseDateParam(raw) {
  if (!raw) {
    const now = new Date();
    const parts = new Intl.DateTimeFormat("en-CA", {
      timeZone: "Asia/Kolkata",
      year: "numeric",
      month: "2-digit",
      day: "2-digit",
    }).formatToParts(now);
    const get = (type) => parts.find((p) => p.type === type)?.value;
    return `${get("year")}-${get("month")}-${get("day")}`;
  }
  if (!/^\d{4}-\d{2}-\d{2}$/.test(raw)) {
    throw new HttpError(400, "INVALID_DATE", "date must be formatted as YYYY-MM-DD.");
  }
  const date = new Date(`${raw}T12:00:00+05:30`);
  if (Number.isNaN(date.getTime())) throw new HttpError(400, "INVALID_DATE", "date is not a real calendar date.");
  return raw;
}

export function cycleDayForDate(dateStr) {
  // NITC mess cycle uses ISO weekday: Monday = 1 ... Sunday = 7.
  const [y, m, d] = dateStr.split("-").map(Number);
  const day = new Date(Date.UTC(y, m - 1, d)).getUTCDay(); // 0 = Sunday
  return day === 0 ? 7 : day;
}

export function weekdayNameForDate(dateStr) {
  const [y, m, d] = dateStr.split("-").map(Number);
  return WEEKDAY_NAMES[new Date(Date.UTC(y, m - 1, d)).getUTCDay()];
}

async function fetchFlags() {
  const { data, stale } = await supabaseTable("mess_food_flags", {
    query: "select=id,cycle_day,meal,note",
    order: "cycle_day.asc",
    ttlMs: config.cache.messMs,
  });
  return { flags: data, stale };
}

function mealsForDay(cycleDay, flags) {
  const dayMenu = MESS_CYCLE[String(cycleDay)] ?? [];
  return dayMenu.map((meal) => {
    const matched = flags.filter((f) => Number(f.cycle_day) === cycleDay && String(f.meal).toLowerCase() === meal.meal.toLowerCase());
    return {
      meal: meal.meal,
      timeWindow: meal.timeWindow,
      items: meal.items,
      extras: meal.extras ?? [],
      flagged: matched.length > 0,
      notes: matched.map((f) => f.note).filter(Boolean),
    };
  });
}

export async function getMenu({ date, messCode, all = false } = {}) {
  let flags = [];
  let flagsStale = false;
  try {
    const loaded = await fetchFlags();
    flags = loaded.flags;
    flagsStale = loaded.stale;
  } catch {
    // Menu remains usable even if Supabase flags are temporarily unreachable.
  }

  let caterer = null;
  if (messCode) {
    try {
      const loaded = await loadCaterers();
      caterer = loaded.messes.find((m) => m.messCode.toLowerCase() === messCode.toLowerCase()) ?? null;
    } catch {
      caterer = null;
    }
  }

  if (all) {
    const days = [];
    for (let cycleDay = 1; cycleDay <= 7; cycleDay++) {
      days.push({ cycleDay, meals: mealsForDay(cycleDay, flags) });
    }
    return {
      cycleDays: days,
      extras: MESS_EXTRAS,
      flagsStale,
      source: MESS_SOURCE,
    };
  }

  const resolvedDate = parseDateParam(date);
  const cycleDay = cycleDayForDate(resolvedDate);
  return {
    date: resolvedDate,
    weekday: weekdayNameForDate(resolvedDate),
    cycleDay,
    messCode: messCode ?? null,
    mess: caterer,
    meals: mealsForDay(cycleDay, flags),
    extras: MESS_EXTRAS,
    flagsStale,
    source: MESS_SOURCE,
  };
}

export async function loadCaterers() {
  const { data, stale } = await supabaseTable("mess_caterers", {
    query: "select=mess_code,caterer_name,approved_at",
    order: "mess_code.asc",
  });
  return {
    messes: data.map((row) => ({
      messCode: row.mess_code,
      catererName: row.caterer_name,
      approvedAt: row.approved_at,
    })),
    stale,
  };
}

export async function loadAlternatives({ includeInactive = false } = {}) {
  const { data, stale } = await supabaseTable("mess_alternatives", {
    query: "select=id,name,item,price,image_url,priority,is_active,created_at,updated_at,phone,map_location",
    order: "priority.desc",
  });
  const filtered = includeInactive ? data : data.filter((row) => row.is_active);
  return {
    alternatives: filtered.map((row) => ({
      id: row.id,
      name: row.name,
      item: row.item,
      price: row.price,
      imageUrl: row.image_url,
      priority: row.priority,
      active: row.is_active,
      createdAt: row.created_at,
      updatedAt: row.updated_at,
      phone: row.phone,
      mapLocation: row.map_location,
    })),
    stale,
  };
}

export async function loadFlags() {
  const { flags, stale } = await fetchFlags();
  return {
    flags: flags.map((row) => ({
      id: row.id,
      cycleDay: row.cycle_day,
      meal: row.meal,
      note: row.note,
    })),
    stale,
  };
}

export async function loadRatings({ messCode, cycleDay } = {}) {
  const filters = ["select=*", "limit=200"];
  if (messCode) filters.push(`mess_code=eq.${encodeURIComponent(messCode)}`);
  if (cycleDay) filters.push(`cycle_day=eq.${Number(cycleDay)}`);
  const { data, stale } = await supabaseTable("mess_ratings", {
    query: filters.join("&"),
    order: "created_at.desc",
    ttlMs: 60_000,
  });
  return { ratings: data, stale };
}
