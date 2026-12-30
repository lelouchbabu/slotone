import { config } from "./config.mjs";

export class HttpError extends Error {
  constructor(status, code, message, details) {
    super(message);
    this.status = status;
    this.code = code;
    this.details = details;
  }
}

export function sendJson(res, status, body, extraHeaders = {}) {
  const payload = JSON.stringify(body);
  res.writeHead(status, {
    "Content-Type": "application/json; charset=utf-8",
    "Content-Length": Buffer.byteLength(payload),
    "Cache-Control": "no-store",
    "Access-Control-Allow-Origin": "*",
    "Access-Control-Allow-Headers": "Content-Type, Authorization, X-Firebase-AppCheck",
    "Access-Control-Allow-Methods": "GET, POST, DELETE, OPTIONS",
    "X-Content-Type-Options": "nosniff",
    ...extraHeaders,
  });
  res.end(payload);
}

export function sendError(res, err) {
  if (err instanceof HttpError) {
    sendJson(res, err.status, {
      error: {
        code: err.code,
        message: err.message,
        ...(err.details === undefined ? {} : { details: err.details }),
      },
    });
    return;
  }
  console.error("[api] unhandled error:", err);
  sendJson(res, 500, {
    error: {
      code: "INTERNAL_ERROR",
      message: "Unexpected server error.",
    },
  });
}

export function methodNotAllowed(res, allowed) {
  res.setHeader("Allow", allowed.join(", "));
  sendJson(res, 405, {
    error: { code: "METHOD_NOT_ALLOWED", message: `Allowed methods: ${allowed.join(", ")}` },
  });
}

export async function readJsonBody(req, limitBytes = 64 * 1024) {
  const chunks = [];
  let total = 0;
  for await (const chunk of req) {
    total += chunk.length;
    if (total > limitBytes) {
      throw new HttpError(413, "PAYLOAD_TOO_LARGE", "Request body is too large.");
    }
    chunks.push(chunk);
  }
  if (total === 0) return {};
  const text = Buffer.concat(chunks).toString("utf8").trim();
  if (!text) return {};
  try {
    const parsed = JSON.parse(text);
    if (parsed === null || typeof parsed !== "object" || Array.isArray(parsed)) {
      throw new Error("body must be a JSON object");
    }
    return parsed;
  } catch (err) {
    throw new HttpError(400, "INVALID_JSON", "Request body must be a valid JSON object.", err.message);
  }
}

export function queryOne(url, name) {
  const values = url.searchParams.getAll(name);
  return values.length ? values[0] : null;
}

export function queryBool(url, name, fallback = false) {
  const raw = queryOne(url, name);
  if (raw === null) return fallback;
  return ["1", "true", "yes", "on"].includes(raw.toLowerCase());
}

export function queryInt(url, name, fallback, { min = 0, max = Number.MAX_SAFE_INTEGER } = {}) {
  const raw = queryOne(url, name);
  if (raw === null) return fallback;
  const parsed = Number.parseInt(raw, 10);
  if (!Number.isFinite(parsed)) return fallback;
  return Math.min(max, Math.max(min, parsed));
}

export function withTimeout(signal, timeoutMs) {
  if (typeof AbortSignal !== "undefined" && typeof AbortSignal.timeout === "function") {
    const timeoutSignal = AbortSignal.timeout(timeoutMs);
    if (!signal) return timeoutSignal;
    if (typeof AbortSignal.any === "function") return AbortSignal.any([signal, timeoutSignal]);
    return timeoutSignal;
  }
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(new Error("timeout")), Math.max(1, timeoutMs));
  if (signal) {
    if (signal.aborted) controller.abort(signal.reason);
    else signal.addEventListener("abort", () => controller.abort(signal.reason), { once: true });
  }
  return controller.signal;
}

/**
 * Fetch upstream JSON with timeout and a clear HttpError on failure.
 */
export async function fetchJson(url, { headers = {}, timeoutMs = config.upstreamTimeoutMs, signal } = {}) {
  let response;
  try {
    response = await fetch(url, {
      headers: {
        Accept: "application/json",
        "User-Agent": "SlotOneCampusAPI/1.0 (+https://github.com/lelouchbabu/slotone)",
        ...headers,
      },
      signal: withTimeout(signal, timeoutMs),
    });
  } catch (err) {
    throw new HttpError(502, "UPSTREAM_UNREACHABLE", "Upstream service could not be reached.", err?.message);
  }
  const text = await response.text();
  let data = null;
  if (text) {
    try {
      data = JSON.parse(text);
    } catch {
      data = null;
    }
  }
  if (!response.ok) {
    throw new HttpError(502, "UPSTREAM_ERROR", `Upstream returned HTTP ${response.status}.`, {
      status: response.status,
      body: text.slice(0, 400),
    });
  }
  return data;
}
