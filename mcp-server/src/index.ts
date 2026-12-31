#!/usr/bin/env node
import crypto from "node:crypto";
import http from "node:http";
import os from "node:os";
import path from "node:path";
import { StdioServerTransport } from "@modelcontextprotocol/sdk/server/stdio.js";
import { StreamableHTTPServerTransport } from "@modelcontextprotocol/sdk/server/streamableHttp.js";
import { renderSetupHtml } from "./authWebPage.js";
import type { ServiceAccountCredentials } from "./firebaseSync.js";
import { SLOTONE_CAPABILITIES, createSlotOneMcpServer } from "./mcpTools.js";
import { SERVER_NAME, SERVER_VERSION } from "./version.js";
import { WorkspaceStore } from "./workspaceStore.js";

const args = new Set(process.argv.slice(2));
const isStdio = args.has("--stdio") || process.env.SLOTONE_MCP_TRANSPORT === "stdio";
const DATA_DIR =
  process.env.SLOTONE_DATA_DIR?.trim() || path.join(os.homedir(), ".slotone-mcp");
const HOST = process.env.SLOTONE_MCP_HOST?.trim() || "127.0.0.1";
const PORT = Number(process.env.SLOTONE_MCP_PORT || 3847);
const AUTH_TOKEN = process.env.SLOTONE_MCP_TOKEN?.trim() || "";
const STARTED_AT_MS = Date.now();

const metrics = {
  requests: 0,
  mcpCalls: 0,
  mcpErrors: 0,
};

const store = new WorkspaceStore(DATA_DIR);

class BodyReadError extends Error {
  constructor(
    public readonly statusCode: number,
    public readonly rpcCode: number,
    message: string,
  ) {
    super(message);
  }
}

function readJsonBody(req: http.IncomingMessage, maxBytes = 1_000_000): Promise<unknown> {
  return new Promise((resolve, reject) => {
    const chunks: Buffer[] = [];
    let total = 0;
    let settled = false;
    req.on("data", (chunk: Buffer) => {
      if (settled) return;
      total += chunk.length;
      if (total > maxBytes) {
        settled = true;
        reject(new BodyReadError(413, -32600, "Request body too large"));
        req.destroy();
        return;
      }
      chunks.push(chunk);
    });
    req.on("end", () => {
      if (settled) return;
      settled = true;
      const raw = Buffer.concat(chunks).toString("utf8").trim();
      if (!raw) return resolve(undefined);
      try {
        resolve(JSON.parse(raw));
      } catch {
        reject(new BodyReadError(400, -32700, "Parse error: invalid JSON body"));
      }
    });
    req.on("error", (err) => {
      if (settled) return;
      settled = true;
      reject(err);
    });
  });
}

function constantTimeEq(a: string, b: string): boolean {
  const bufA = Buffer.from(a);
  const bufB = Buffer.from(b);
  if (bufA.length !== bufB.length) return false;
  return crypto.timingSafeEqual(bufA, bufB);
}

function isAuthorized(req: http.IncomingMessage, urlObj: URL): boolean {
  if (!AUTH_TOKEN) return true;
  const authHeader = req.headers.authorization || "";
  if (authHeader.toLowerCase().startsWith("bearer ")) {
    const candidate = authHeader.slice(7).trim();
    if (constantTimeEq(candidate, AUTH_TOKEN)) return true;
  }
  const queryToken = urlObj.searchParams.get("token")?.trim();
  if (queryToken && constantTimeEq(queryToken, AUTH_TOKEN)) return true;
  return false;
}

function sendJson(
  res: http.ServerResponse,
  status: number,
  body: unknown,
  extraHeaders: Record<string, string> = {},
) {
  const payload = JSON.stringify(body);
  res.writeHead(status, {
    "Content-Type": "application/json; charset=utf-8",
    "Content-Length": Buffer.byteLength(payload),
    "X-Content-Type-Options": "nosniff",
    "Cache-Control": "no-store",
    ...extraHeaders,
  });
  res.end(payload);
}

function describeMcpPayload(body: unknown): string {
  if (!body || typeof body !== "object") return "unknown";
  if (Array.isArray(body)) return `batch(${body.length})`;
  const rec = body as { method?: unknown; params?: { name?: unknown; uri?: unknown } };
  const method = typeof rec.method === "string" ? rec.method : "unknown";
  if (method === "tools/call" && typeof rec.params?.name === "string") {
    return `${method}:${rec.params.name}`;
  }
  if (method === "resources/read" && typeof rec.params?.uri === "string") {
    return `${method}:${rec.params.uri}`;
  }
  if (method === "prompts/get" && typeof rec.params?.name === "string") {
    return `${method}:${rec.params.name}`;
  }
  return method;
}

function sanitizeHostHeader(raw: string | undefined): string {
  const candidate = (raw ?? "").trim();
  if (/^[a-zA-Z0-9._:-]{1,128}$/.test(candidate)) return candidate;
  return `${HOST}:${PORT}`;
}

async function startStdio() {
  const server = createSlotOneMcpServer(store);
  const transport = new StdioServerTransport();
  await server.connect(transport);
  console.error(
    `[${SERVER_NAME}] v${SERVER_VERSION} running in stdio mode (dataDir=${DATA_DIR}, tools=${SLOTONE_CAPABILITIES.tools}, resources=${SLOTONE_CAPABILITIES.resources}, prompts=${SLOTONE_CAPABILITIES.prompts})`,
  );
}

async function startHttp() {
  // Per-request stateless Streamable HTTP handler (resilient across OpenBot restarts with zero stale sessions)
  const httpServer = http.createServer(async (req, res) => {
    const startMs = Date.now();
    metrics.requests++;
    const safeHost = sanitizeHostHeader(req.headers.host);
    const urlObj = new URL(req.url || "/", `http://${safeHost}`);
    const pathname = urlObj.pathname;
    let mcpDetail = "";

    res.on("finish", () => {
      if (pathname === "/health") return;
      const ms = Date.now() - startMs;
      const suffix = mcpDetail ? ` rpc=${mcpDetail}` : "";
      console.log(
        `[${SERVER_NAME}] ${req.method} ${pathname}${suffix} -> ${res.statusCode} (${ms}ms)`,
      );
    });

    // CORS headers per MCP Streamable HTTP specification
    res.setHeader("Access-Control-Allow-Origin", "*");
    res.setHeader("Access-Control-Allow-Methods", "GET, POST, DELETE, HEAD, OPTIONS");
    res.setHeader(
      "Access-Control-Allow-Headers",
      "Content-Type, Authorization, Mcp-Session-Id, MCP-Protocol-Version, Last-Event-ID",
    );
    res.setHeader("Access-Control-Expose-Headers", "Mcp-Session-Id, MCP-Protocol-Version");
    res.setHeader("X-Content-Type-Options", "nosniff");

    if (req.method === "OPTIONS") {
      res.writeHead(204);
      res.end();
      return;
    }

    // 1. Public health check (GET & HEAD, zero secrets)
    if (pathname === "/health" && (req.method === "GET" || req.method === "HEAD")) {
      const sync = store.getSyncStatus();
      const body = {
        ok: true,
        service: SERVER_NAME,
        version: SERVER_VERSION,
        uptimeSec: Math.floor((Date.now() - STARTED_AT_MS) / 1000),
        firebaseConnected: store.firebase.isConfigured(),
        capabilities: SLOTONE_CAPABILITIES,
        counts: sync.counts,
        lastPullAt: sync.lastPullAt,
        lastPullError: sync.lastPullError,
        metrics: { ...metrics },
      };
      if (req.method === "HEAD") {
        res.writeHead(200, { "Content-Type": "application/json; charset=utf-8" });
        res.end();
        return;
      }
      sendJson(res, 200, body);
      return;
    }

    // 2. Setup UI & auth routes (protected by AUTH_TOKEN when configured)
    if (pathname === "/" || pathname.startsWith("/setup")) {
      if (!isAuthorized(req, urlObj)) {
        res.writeHead(401, {
          "Content-Type": "text/plain; charset=utf-8",
          "Cache-Control": "no-store",
        });
        res.end(
          "Unauthorized. Append ?token=<SLOTONE_MCP_TOKEN> or send Authorization: Bearer <token>.",
        );
        return;
      }

      if ((pathname === "/" || pathname === "/setup") && req.method === "GET") {
        await store.ensureFresh().catch(() => {});
        const sync = store.getSyncStatus();
        const proto = req.headers["x-forwarded-proto"] === "https" ? "https" : "http";
        const mcpUrl = `${proto}://${safeHost}/mcp`;
        const setupTokenQuery = AUTH_TOKEN ? `?token=${encodeURIComponent(AUTH_TOKEN)}` : "";
        const html = renderSetupHtml({
          version: SERVER_VERSION,
          capabilities: SLOTONE_CAPABILITIES,
          status: sync.firebase,
          counts: sync.counts,
          mcpUrl,
          hasBearerToken: Boolean(AUTH_TOKEN),
          setupTokenQuery,
        });
        res.writeHead(200, {
          "Content-Type": "text/html; charset=utf-8",
          "Cache-Control": "no-store",
          "X-Frame-Options": "DENY",
        });
        res.end(html);
        return;
      }

      if (pathname === "/setup/auth-token" && req.method === "POST") {
        try {
          const body = (await readJsonBody(req)) as {
            refreshToken?: string;
            uid?: string;
            email?: string;
            displayName?: string;
          };
          if (!body?.refreshToken) {
            sendJson(res, 400, { error: "refreshToken is required" });
            return;
          }
          const profile = await store.firebase.configureWithRefreshToken({
            refreshToken: body.refreshToken,
            uid: body.uid,
            email: body.email,
            displayName: body.displayName,
          });
          await store.ensureFresh(true);
          sendJson(res, 200, { ok: true, profile, sync: store.getSyncStatus() });
        } catch (e) {
          sendJson(res, 400, { error: (e as Error).message });
        }
        return;
      }

      if (pathname === "/setup/service-account" && req.method === "POST") {
        try {
          const body = (await readJsonBody(req)) as {
            serviceAccount?: ServiceAccountCredentials;
            uid?: string;
          };
          if (!body?.serviceAccount) {
            sendJson(res, 400, { error: "serviceAccount JSON is required" });
            return;
          }
          const profile = await store.firebase.configureWithServiceAccount(
            body.serviceAccount,
            body.uid,
          );
          await store.ensureFresh(true);
          sendJson(res, 200, { ok: true, profile, sync: store.getSyncStatus() });
        } catch (e) {
          sendJson(res, 400, { error: (e as Error).message });
        }
        return;
      }

      if (pathname === "/setup/sync" && req.method === "POST") {
        try {
          await store.ensureFresh(true);
          sendJson(res, 200, { ok: true, sync: store.getSyncStatus() });
        } catch (e) {
          sendJson(res, 500, { error: (e as Error).message });
        }
        return;
      }

      if (pathname === "/setup/disconnect" && req.method === "POST") {
        store.firebase.disconnect();
        sendJson(res, 200, { ok: true });
        return;
      }
    }

    // 3. Streamable HTTP MCP Endpoint at /mcp
    if (pathname === "/mcp") {
      if (!isAuthorized(req, urlObj)) {
        sendJson(res, 401, {
          jsonrpc: "2.0",
          error: { code: -32001, message: "Unauthorized: invalid or missing Bearer token." },
          id: null,
        });
        return;
      }

      if (req.method === "POST") {
        metrics.mcpCalls++;
        try {
          const parsedBody = await readJsonBody(req);
          mcpDetail = describeMcpPayload(parsedBody);
          const server = createSlotOneMcpServer(store);
          const transport = new StreamableHTTPServerTransport({
            sessionIdGenerator: undefined,
          });
          res.on("close", () => {
            transport.close().catch(() => {});
            server.close().catch(() => {});
          });
          await server.connect(transport);
          await transport.handleRequest(req, res, parsedBody);
        } catch (e) {
          metrics.mcpErrors++;
          if (!res.headersSent) {
            if (e instanceof BodyReadError) {
              sendJson(res, e.statusCode, {
                jsonrpc: "2.0",
                error: { code: e.rpcCode, message: e.message },
                id: null,
              });
            } else {
              sendJson(res, 500, {
                jsonrpc: "2.0",
                error: { code: -32603, message: (e as Error).message || "Internal server error" },
                id: null,
              });
            }
          }
        }
        return;
      }

      if (req.method === "GET" || req.method === "DELETE") {
        sendJson(
          res,
          405,
          {
            jsonrpc: "2.0",
            error: { code: -32000, message: "Method not allowed in stateless Streamable HTTP mode." },
            id: null,
          },
          { Allow: "POST, OPTIONS" },
        );
        return;
      }
    }

    sendJson(res, 404, {
      error: "Not found. Use /mcp for MCP requests, /health for status, or /setup for configuration.",
    });
  });

  httpServer.requestTimeout = 30_000;
  httpServer.headersTimeout = 15_000;
  httpServer.keepAliveTimeout = 65_000;

  let shuttingDown = false;
  const shutdown = (signal: string) => {
    if (shuttingDown) return;
    shuttingDown = true;
    console.log(`[${SERVER_NAME}] Received ${signal}, shutting down gracefully...`);
    httpServer.close(() => {
      console.log(`[${SERVER_NAME}] HTTP server closed cleanly.`);
      process.exit(0);
    });
    setTimeout(() => {
      console.error(`[${SERVER_NAME}] Force exiting after shutdown timeout.`);
      process.exit(1);
    }, 5_000).unref();
  };

  process.on("SIGTERM", () => shutdown("SIGTERM"));
  process.on("SIGINT", () => shutdown("SIGINT"));
  process.on("unhandledRejection", (reason) => {
    console.error(`[${SERVER_NAME}] Unhandled rejection:`, reason);
  });

  httpServer.listen(PORT, HOST, () => {
    console.log(`[${SERVER_NAME}] v${SERVER_VERSION} listening on http://${HOST}:${PORT}`);
    console.log(`[${SERVER_NAME}] MCP endpoint:   http://${HOST}:${PORT}/mcp`);
    console.log(`[${SERVER_NAME}] Health check:   http://${HOST}:${PORT}/health`);
    console.log(`[${SERVER_NAME}] Setup page:     http://${HOST}:${PORT}/setup`);
    console.log(`[${SERVER_NAME}] Data directory: ${DATA_DIR}`);
    console.log(
      `[${SERVER_NAME}] Capabilities:   ${SLOTONE_CAPABILITIES.tools} tools, ${SLOTONE_CAPABILITIES.resources} resources (+${SLOTONE_CAPABILITIES.resourceTemplates} templates), ${SLOTONE_CAPABILITIES.prompts} prompts`,
    );
    console.log(
      `[${SERVER_NAME}] Firebase sync:  ${store.firebase.isConfigured() ? "CONNECTED" : "LOCAL-ONLY (visit /setup to sign in)"}`,
    );
  });
}

if (isStdio) {
  startStdio().catch((err) => {
    console.error(`[${SERVER_NAME}] Fatal stdio error:`, err);
    process.exit(1);
  });
} else {
  startHttp().catch((err) => {
    console.error(`[${SERVER_NAME}] Fatal HTTP error:`, err);
    process.exit(1);
  });
}
