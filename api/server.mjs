import http from "node:http";
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { config, ROOT_DIR, DATA_DIR } from "./src/config.mjs";
import {
  HttpError,
  methodNotAllowed,
  queryBool,
  queryInt,
  queryOne,
  readJsonBody,
  sendError,
  sendJson,
} from "./src/http.mjs";
import {
  BUS_STOPS,
  BUS_TRIPS,
  currentIstMinutes,
  formatMinutes,
  getStops,
  getTimings,
} from "./src/bus.mjs";
import {
  MESS_CODES,
  MESS_CYCLE,
  MESS_EXTRAS,
  MESS_SOURCE,
  getMenu,
  loadAlternatives,
  loadCaterers,
  loadFlags,
  loadRatings,
} from "./src/mess.mjs";
import { getLaundryStatus } from "./src/laundry.mjs";
import {
  CRAVEBOX_MACHINES,
  CRAVEBOX_META,
  clearTokens,
  getInventory,
  listMachines,
  saveTokens,
  tokenStatus,
} from "./src/cravebox.mjs";

const SERVICE_STARTED_AT = Date.now();

function parseLimit(url, fallback = null, max = 500) {
  const raw = queryOne(url, "limit");
  if (raw === null) return fallback;
  const parsed = Number.parseInt(raw, 10);
  if (!Number.isFinite(parsed) || parsed < 1) {
    throw new HttpError(400, "INVALID_LIMIT", "limit must be a positive integer.");
  }
  return Math.min(parsed, max);
}

function requestTokensFromHeaders(req) {
  const authorization = req.headers.authorization ?? req.headers.Authorization ?? "";
  const appCheck =
    req.headers["x-firebase-appcheck"] ??
    req.headers["X-Firebase-AppCheck"] ??
    req.headers["x-firebase-app-check"] ??
    "";
  if (!authorization && !appCheck) return null;
  return { authorization, appCheck };
}

function apiIndex() {
  return {
    service: config.serviceName,
    version: config.version,
    docs: {
      openapi: "/openapi.yaml",
      readme: "See api/README.md in the repository.",
    },
    endpoints: {
      health: "GET /health",
      bus: {
        stops: "GET /api/bus/stops",
        timings: "GET /api/bus/timings?from=MBH&after=17:00&limit=10",
        next: "GET /api/bus/next?from=MBH&at=17:00&limit=3",
      },
      mess: {
        menu: "GET /api/mess/menu?date=2026-12-30&mess=MBH2-1  (or ?all=true)",
        caterers: "GET /api/mess/caterers",
        alternatives: "GET /api/mess/alternatives?includeInactive=true",
        flags: "GET /api/mess/flags",
        ratings: "GET /api/mess/ratings?messCode=MBH2-1&cycleDay=3",
      },
      laundry: {
        status: "GET /api/laundry/status?kind=washer&state=available&location=mbh&fresh=true",
      },
      cravebox: {
        machines: "GET /api/cravebox/machines",
        status: "GET /api/cravebox/status",
        tokens: "POST /api/cravebox/tokens  |  DELETE /api/cravebox/tokens",
        inventory: "GET /api/cravebox/machines/mbh2/inventory?fresh=true&inStock=true",
      },
    },
  };
}

export async function route(req, res, url) {
  const { pathname } = url;
  const method = req.method ?? "GET";

  if (method === "OPTIONS") {
    res.writeHead(204, {
      "Access-Control-Allow-Origin": "*",
      "Access-Control-Allow-Headers": "Content-Type, Authorization, X-Firebase-AppCheck",
      "Access-Control-Allow-Methods": "GET, POST, DELETE, OPTIONS",
      "Access-Control-Max-Age": "86400",
    });
    res.end();
    return;
  }

  if (pathname === "/" || pathname === "/api") {
    if (method !== "GET") return methodNotAllowed(res, ["GET"]);
    return sendJson(res, 200, apiIndex());
  }

  if (pathname === "/health") {
    if (method !== "GET") return methodNotAllowed(res, ["GET"]);
    return sendJson(res, 200, {
      status: "ok",
      service: config.serviceName,
      version: config.version,
      time: new Date().toISOString(),
      uptimeSeconds: Math.round((Date.now() - SERVICE_STARTED_AT) / 1000),
      upstreams: {
        recverseSupabase: config.recverseBaseUrl,
        recverseLaundry: `${config.recverseBaseUrl}/functions/v1/laundry-status`,
        vendekinFirestore: config.vendekin.firestoreBase,
      },
      datasets: {
        busTrips: BUS_TRIPS.length,
        busStops: BUS_STOPS.length,
        messCycleDays: Object.keys(MESS_CYCLE).length,
        craveboxMachines: CRAVEBOX_MACHINES.length,
      },
    });
  }

  if (pathname === "/openapi.yaml") {
    if (method !== "GET") return methodNotAllowed(res, ["GET"]);
    const spec = fs.readFileSync(path.join(ROOT_DIR, "openapi.yaml"), "utf8");
    res.writeHead(200, {
      "Content-Type": "application/yaml; charset=utf-8",
      "Content-Length": Buffer.byteLength(spec),
      "Access-Control-Allow-Origin": "*",
    });
    res.end(spec);
    return;
  }

  /* ------------------------------ Bus ------------------------------ */

  if (pathname === "/api/bus/stops") {
    if (method !== "GET") return methodNotAllowed(res, ["GET"]);
    return sendJson(res, 200, { ...getStops(), tripCounts: countTripsByStop(), totalTrips: BUS_TRIPS.length });
  }

  if (pathname === "/api/bus/timings") {
    if (method !== "GET") return methodNotAllowed(res, ["GET"]);
    const from = queryOne(url, "from");
    const afterParam = queryOne(url, "after") ?? queryOne(url, "at");
    const limit = parseLimit(url, null);
    const result = getTimings({ from, after: afterParam, limit });
    return sendJson(res, 200, { ...result, after: afterParam ?? null });
  }

  if (pathname === "/api/bus/next") {
    if (method !== "GET") return methodNotAllowed(res, ["GET"]);
    const from = queryOne(url, "from");
    const atParam = queryOne(url, "at") ?? queryOne(url, "after");
    const at = atParam ?? formatMinutes(currentIstMinutes());
    const limit = parseLimit(url, 5);
    const result = getTimings({ from, after: at, limit });
    return sendJson(res, 200, {
      ...result,
      at,
      next: result.trips[0] ?? null,
    });
  }

  /* ------------------------------ Mess ------------------------------ */

  if (pathname === "/api/mess/menu") {
    if (method !== "GET") return methodNotAllowed(res, ["GET"]);
    const date = queryOne(url, "date");
    const messCode = queryOne(url, "mess") ?? queryOne(url, "messCode");
    const all = queryBool(url, "all");
    const result = await getMenu({ date, messCode, all });
    return sendJson(res, 200, result);
  }

  if (pathname === "/api/mess/caterers") {
    if (method !== "GET") return methodNotAllowed(res, ["GET"]);
    return sendJson(res, 200, await loadCaterers());
  }

  if (pathname === "/api/mess/alternatives") {
    if (method !== "GET") return methodNotAllowed(res, ["GET"]);
    return sendJson(res, 200, await loadAlternatives({ includeInactive: queryBool(url, "includeInactive") }));
  }

  if (pathname === "/api/mess/flags") {
    if (method !== "GET") return methodNotAllowed(res, ["GET"]);
    return sendJson(res, 200, await loadFlags());
  }

  if (pathname === "/api/mess/ratings") {
    if (method !== "GET") return methodNotAllowed(res, ["GET"]);
    const messCode = queryOne(url, "mess") ?? queryOne(url, "messCode");
    const cycleDay = queryOne(url, "cycleDay");
    return sendJson(res, 200, await loadRatings({ messCode, cycleDay }));
  }

  if (pathname === "/api/mess/meta") {
    if (method !== "GET") return methodNotAllowed(res, ["GET"]);
    return sendJson(res, 200, {
      source: MESS_SOURCE,
      messCodes: MESS_CODES,
      cycleDays: Object.keys(MESS_CYCLE).map(Number),
      extras: MESS_EXTRAS,
    });
  }

  /* ------------------------------ Laundry ------------------------------ */

  if (pathname === "/api/laundry/status") {
    if (method !== "GET") return methodNotAllowed(res, ["GET"]);
    const result = await getLaundryStatus({
      kind: queryOne(url, "kind") ?? undefined,
      state: queryOne(url, "state") ?? undefined,
      location: queryOne(url, "location") ?? undefined,
      fresh: queryBool(url, "fresh"),
    });
    return sendJson(res, 200, result);
  }

  /* ------------------------------ Cravebox ------------------------------ */

  if (pathname === "/api/cravebox/machines") {
    if (method !== "GET") return methodNotAllowed(res, ["GET"]);
    return sendJson(res, 200, listMachines());
  }

  if (pathname === "/api/cravebox/status") {
    if (method !== "GET") return methodNotAllowed(res, ["GET"]);
    return sendJson(res, 200, {
      tokens: tokenStatus(),
      machines: CRAVEBOX_MACHINES.length,
      vpinNotes: CRAVEBOX_META.vpinNotes,
      meta: CRAVEBOX_META,
    });
  }

  if (pathname === "/api/cravebox/tokens") {
    if (method === "POST") {
      const body = await readJsonBody(req);
      const headerTokens = requestTokensFromHeaders(req) ?? {};
      const status = saveTokens(
        {
          ...headerTokens,
          ...body,
          authorization: body.authorization ?? headerTokens.authorization,
          appCheckToken: body.appCheckToken ?? headerTokens.appCheck,
        },
        body.source ?? "api",
      );
      return sendJson(res, 200, { tokens: status });
    }
    if (method === "DELETE") {
      return sendJson(res, 200, { tokens: clearTokens() });
    }
    return methodNotAllowed(res, ["POST", "DELETE"]);
  }

  const inventoryMatch = pathname.match(/^\/api\/cravebox\/machines\/([^/]+)\/inventory$/);
  if (inventoryMatch) {
    if (method !== "GET") return methodNotAllowed(res, ["GET"]);
    const machineId = decodeURIComponent(inventoryMatch[1]);
    const result = await getInventory(machineId, {
      fresh: queryBool(url, "fresh"),
      inStockOnly: queryBool(url, "inStock") || queryBool(url, "inStockOnly"),
      headerTokens: requestTokensFromHeaders(req),
    });
    return sendJson(res, 200, result);
  }

  if (pathname === "/api/cravebox/inventory") {
    if (method !== "GET") return methodNotAllowed(res, ["GET"]);
    const machineId = queryOne(url, "machine");
    if (!machineId) {
      throw new HttpError(400, "MISSING_MACHINE", "Provide ?machine=<id>. See GET /api/cravebox/machines.");
    }
    const result = await getInventory(machineId, {
      fresh: queryBool(url, "fresh"),
      inStockOnly: queryBool(url, "inStock") || queryBool(url, "inStockOnly"),
      headerTokens: requestTokensFromHeaders(req),
    });
    return sendJson(res, 200, result);
  }

  throw new HttpError(404, "NOT_FOUND", `No route for ${method} ${pathname}. See GET /api for the endpoint index.`);
}

function countTripsByStop() {
  const counts = {};
  for (const trip of BUS_TRIPS) counts[trip.from] = (counts[trip.from] ?? 0) + 1;
  return counts;
}

export function createAppServer() {
  return http.createServer(async (req, res) => {
    let url;
    try {
      url = new URL(req.url ?? "/", `http://${req.headers.host || "localhost"}`);
    } catch {
      return sendJson(res, 400, { error: { code: "BAD_REQUEST", message: "Malformed request URL." } });
    }
    try {
      await route(req, res, url);
    } catch (err) {
      if (res.headersSent) {
        res.end();
        return;
      }
      if (!(err instanceof HttpError)) {
        console.error("[api] request error", req.method, req.url, err);
      }
      sendError(res, err);
    }
  });
}

const isMain = process.argv[1] && path.resolve(process.argv[1]) === fileURLToPath(import.meta.url);

if (isMain) {
  const server = createAppServer();
  server.listen(config.port, config.host, () => {
    console.log(`[api] ${config.serviceName} v${config.version} listening on http://${config.host}:${config.port}`);
    console.log(`[api] index: http://localhost:${config.port}/api  |  health: http://localhost:${config.port}/health`);
  });
  const shutdown = () => {
    server.close(() => process.exit(0));
    setTimeout(() => process.exit(0), 2000).unref();
  };
  process.on("SIGINT", shutdown);
  process.on("SIGTERM", shutdown);
}
