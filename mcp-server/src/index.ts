#!/usr/bin/env node
import crypto from "node:crypto";
import http from "node:http";
import os from "node:os";
import path from "node:path";
import { StdioServerTransport } from "@modelcontextprotocol/sdk/server/stdio.js";
import { StreamableHTTPServerTransport } from "@modelcontextprotocol/sdk/server/streamableHttp.js";
import { createSlotOneMcpServer } from "./mcpTools.js";
import { WorkspaceStore } from "./workspaceStore.js";
import { renderSetupHtml } from "./authWebPage.js";
import type { ServiceAccountCredentials } from "./firebaseSync.js";

const args = new Set(process.argv.slice(2));
const isStdio = args.has("--stdio") || process.env.SLOTONE_MCP_TRANSPORT === "stdio";
const DATA_DIR =
  process.env.SLOTONE_DATA_DIR?.trim() || path.join(os.homedir(), ".slotone-mcp");
const HOST = process.env.SLOTONE_MCP_HOST?.trim() || "127.0.0.1";
const PORT = Number(process.env.SLOTONE_MCP_PORT || 3847);
const AUTH_TOKEN = process.env.SLOTONE_MCP_TOKEN?.trim() || "";

const store = new WorkspaceStore(DATA_DIR);

function readJsonBody(req: http.IncomingMessage, maxBytes = 1_000_000): Promise<unknown> {
  return new Promise((resolve, reject) => {
    const chunks: Buffer[] = [];
    let total = 0;
    req.on("data", (chunk: Buffer) => {
      total += chunk.length;
      if (total > maxBytes) {
        reject(new Error("Request body too large"));
        req.destroy();
        return;
      }
      chunks.push(chunk);
    });
    req.on("end", () => {
      const raw = Buffer.concat(chunks).toString("utf8").trim();
      if (!raw) return resolve(undefined);
      try {
        resolve(JSON.parse(raw));
      } catch {
        reject(new Error("Invalid JSON body"));
      }
    });
    req.on("error", reject);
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

function sendJson(res: http.ServerResponse, status: number, body: unknown) {
  const payload = JSON.stringify(body);
  res.writeHead(status, {
    "Content-Type": "application/json; charset=utf-8",
    "Content-Length": Buffer.byteLength(payload),
  });
  res.end(payload);
}

async function startStdio() {
  const server = createSlotOneMcpServer(store);
  const transport = new StdioServerTransport();
  await server.connect(transport);
  console.error(`[slotone-mcp] Running in stdio mode (dataDir=${DATA_DIR})`);
}

async function startHttp() {
  // Per-request stateless Streamable HTTP handler (clean, resilient, zero stale sessions across OpenBot restarts)
  const httpServer = http.createServer(async (req, res) => {
    const hostHeader = req.headers.host || `${HOST}:${PORT}`;
    const urlObj = new URL(req.url || "/", `http://${hostHeader}`);

    // CORS headers for OpenBot / web MCP clients
    res.setHeader("Access-Control-Allow-Origin", "*");
    res.setHeader("Access-Control-Allow-Methods", "GET, POST, DELETE, OPTIONS");
    res.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization, Mcp-Session-Id");
    res.setHeader("Access-Control-Expose-Headers", "Mcp-Session-Id");

    if (req.method === "OPTIONS") {
      res.writeHead(204);
      res.end();
      return;
    }

    // 1. Public health check
    if (urlObj.pathname === "/health" && req.method === "GET") {
      sendJson(res, 200, {
        ok: true,
        service: "slotone-mcp",
        version: "1.0.0",
        firebaseConnected: store.firebase.isConfigured(),
      });
      return;
    }

    // 2. Setup UI & auth routes (protected by AUTH_TOKEN when configured)
    if (urlObj.pathname === "/" || urlObj.pathname.startsWith("/setup")) {
      if (!isAuthorized(req, urlObj)) {
        res.writeHead(401, { "Content-Type": "text/plain; charset=utf-8" });
        res.end("Unauthorized. Append ?token=<SLOTONE_MCP_TOKEN> or send Authorization: Bearer <token>.");
        return;
      }

      if ((urlObj.pathname === "/" || urlObj.pathname === "/setup") && req.method === "GET") {
        await store.ensureFresh().catch(() => {});
        const sync = store.getSyncStatus();
        const proto = (req.headers["x-forwarded-proto"] as string) || "http";
        const mcpUrl = `${proto}://${hostHeader}/mcp`;
        const setupTokenQuery = AUTH_TOKEN
          ? `?token=${encodeURIComponent(AUTH_TOKEN)}`
          : "";
        const html = renderSetupHtml({
          status: sync.firebase,
          counts: sync.counts,
          mcpUrl,
          hasBearerToken: Boolean(AUTH_TOKEN),
          setupTokenQuery,
        });
        res.writeHead(200, { "Content-Type": "text/html; charset=utf-8" });
        res.end(html);
        return;
      }

      if (urlObj.pathname === "/setup/auth-token" && req.method === "POST") {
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

      if (urlObj.pathname === "/setup/service-account" && req.method === "POST") {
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

      if (urlObj.pathname === "/setup/sync" && req.method === "POST") {
        try {
          await store.ensureFresh(true);
          sendJson(res, 200, { ok: true, sync: store.getSyncStatus() });
        } catch (e) {
          sendJson(res, 500, { error: (e as Error).message });
        }
        return;
      }

      if (urlObj.pathname === "/setup/disconnect" && req.method === "POST") {
        store.firebase.disconnect();
        sendJson(res, 200, { ok: true });
        return;
      }
    }

    // 3. Streamable HTTP MCP Endpoint at /mcp
    if (urlObj.pathname === "/mcp") {
      if (!isAuthorized(req, urlObj)) {
        sendJson(res, 401, {
          jsonrpc: "2.0",
          error: { code: -32001, message: "Unauthorized: invalid or missing Bearer token." },
          id: null,
        });
        return;
      }

      if (req.method === "POST") {
        try {
          const parsedBody = await readJsonBody(req);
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
          if (!res.headersSent) {
            sendJson(res, 500, {
              jsonrpc: "2.0",
              error: { code: -32603, message: (e as Error).message || "Internal server error" },
              id: null,
            });
          }
        }
        return;
      }

      if (req.method === "GET" || req.method === "DELETE") {
        sendJson(res, 405, {
          jsonrpc: "2.0",
          error: { code: -32000, message: "Method not allowed in stateless HTTP mode." },
          id: null,
        });
        return;
      }
    }

    sendJson(res, 404, { error: "Not found. Use /mcp for MCP requests or /setup for configuration." });
  });

  httpServer.listen(PORT, HOST, () => {
    console.log(`[slotone-mcp] Listening on http://${HOST}:${PORT}`);
    console.log(`[slotone-mcp] MCP endpoint:   http://${HOST}:${PORT}/mcp`);
    console.log(`[slotone-mcp] Setup page:     http://${HOST}:${PORT}/setup`);
    console.log(`[slotone-mcp] Data directory: ${DATA_DIR}`);
    console.log(
      `[slotone-mcp] Firebase sync:  ${store.firebase.isConfigured() ? "CONNECTED" : "LOCAL-ONLY (visit /setup to sign in)"}`,
    );
  });
}

if (isStdio) {
  startStdio().catch((err) => {
    console.error("[slotone-mcp] Fatal stdio error:", err);
    process.exit(1);
  });
} else {
  startHttp().catch((err) => {
    console.error("[slotone-mcp] Fatal HTTP error:", err);
    process.exit(1);
  });
}
