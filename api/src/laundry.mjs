import { cache } from "./cache.mjs";
import { config } from "./config.mjs";
import { fetchJson, HttpError } from "./http.mjs";

const CACHE_KEY = "laundry:status";

function upstreamHeaders() {
  const key = config.recversePublishableKey;
  return {
    apikey: key,
    Authorization: `Bearer ${key}`,
  };
}

function busynessLevel(free, total) {
  if (!total) return "unknown";
  const busyRatio = 1 - free / total;
  if (busyRatio < 0.35) return "low";
  if (busyRatio < 0.65) return "medium";
  if (busyRatio < 0.9) return "high";
  return "full";
}

export function normalizeLaundry(raw) {
  if (!raw || typeof raw !== "object" || !raw.summary || !Array.isArray(raw.machines)) {
    throw new HttpError(502, "UPSTREAM_INVALID", "Laundry upstream returned an unexpected payload.");
  }
  const machines = raw.machines.map((m) => ({
    id: m.id,
    name: m.name,
    kind: m.kind,
    state: m.state,
    location: m.location,
    locationLabel: m.locationLabel,
    remainingMin: m.remainingMin ?? 0,
    doorOpen: Boolean(m.doorOpen),
    model: m.model ?? null,
  }));
  const summary = {
    washersFree: raw.summary.washersFree ?? 0,
    washersTotal: raw.summary.washersTotal ?? 0,
    dryersFree: raw.summary.dryersFree ?? 0,
    dryersTotal: raw.summary.dryersTotal ?? 0,
  };
  return {
    fetchedAt: raw.fetchedAt ?? new Date().toISOString(),
    store: {
      id: raw.store?.id ?? null,
      name: raw.store?.name ?? "Campus laundry",
    },
    summary: {
      ...summary,
      washersBusy: Math.max(0, summary.washersTotal - summary.washersFree),
      dryersBusy: Math.max(0, summary.dryersTotal - summary.dryersFree),
      washersBusyness: busynessLevel(summary.washersFree, summary.washersTotal),
      dryersBusyness: busynessLevel(summary.dryersFree, summary.dryersTotal),
    },
    machines,
    locations: [...new Set(machines.map((m) => m.location))],
  };
}

export async function getLaundryStatus({ kind, state, location, fresh = false } = {}) {
  const key = `${CACHE_KEY}:${kind ?? ""}:${state ?? ""}:${location ?? ""}`;
  const cached = cache.peek(key);
  if (!fresh && cached && !cached.stale) {
    return { ...cached.value, cached: true };
  }

  const baseKey = `${CACHE_KEY}:raw`;
  const baseCached = cache.peek(baseKey);
  let normalized;
  if (!fresh && baseCached && !baseCached.stale) {
    normalized = baseCached.value;
  } else {
    try {
      const raw = await fetchJson(`${config.recverseBaseUrl}/functions/v1/laundry-status`, {
        headers: upstreamHeaders(),
      });
      normalized = normalizeLaundry(raw);
      cache.set(baseKey, normalized, config.cache.laundryMs);
    } catch (err) {
      if (baseCached) {
        normalized = baseCached.value;
        const filtered = filterMachines(normalized, { kind, state, location });
        return { ...filtered, cached: true, stale: true };
      }
      throw err;
    }
  }

  const result = filterMachines(normalized, { kind, state, location });
  cache.set(key, result, config.cache.laundryMs);
  return { ...result, cached: false };
}

function filterMachines(status, { kind, state, location }) {
  let machines = status.machines;
  if (kind) machines = machines.filter((m) => m.kind === kind.toLowerCase());
  if (state) machines = machines.filter((m) => m.state === state.toLowerCase());
  if (location) machines = machines.filter((m) => m.location === location.toLowerCase());
  const { cached, stale, ...clean } = status;
  return { ...clean, machines };
}
