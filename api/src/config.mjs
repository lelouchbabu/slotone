import path from "node:path";
import { fileURLToPath } from "node:url";

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..");

function env(name, fallback) {
  const value = process.env[name];
  return value === undefined || value === "" ? fallback : value;
}

function envInt(name, fallback) {
  const parsed = Number.parseInt(env(name, ""), 10);
  return Number.isFinite(parsed) ? parsed : fallback;
}

export const ROOT_DIR = ROOT;
export const DATA_DIR = path.join(ROOT, "data");

export const config = {
  host: env("HOST", "0.0.0.0"),
  port: envInt("PORT", 8787),
  serviceName: "slotone-campus-api",
  version: "1.0.0",

  // Public, publishable upstream configuration (safe to ship; no private secrets).
  recverseBaseUrl: env("RECVERSE_BASE_URL", "https://recverse.ibinujaleel.dev").replace(/\/+$/, ""),
  recversePublishableKey: env(
    "RECVERSE_PUBLISHABLE_KEY",
    "sb_publishable_ECrMAbJDhekxUc5nKa_OiQ_jhYNRptU",
  ),

  vendekin: {
    projectId: env("VENDEKIN_PROJECT_ID", "vendekinproduction"),
    webApiKey: env("VENDEKIN_WEB_API_KEY", "AIzaSyBWIWqX7awHz04K28K91e9mp2jTN3IDzzU"),
    firestoreBase: env(
      "VENDEKIN_FIRESTORE_BASE",
      "https://firestore.googleapis.com/v1/projects/vendekinproduction/databases/(default)/documents",
    ).replace(/\/+$/, ""),
  },

  tokenFile: env("CRAVEBOX_TOKEN_FILE", path.join(ROOT, ".data", "cravebox-tokens.json")),

  cache: {
    laundryMs: envInt("CACHE_LAUNDRY_MS", 15_000),
    messMs: envInt("CACHE_MESS_MS", 5 * 60_000),
    craveboxMs: envInt("CACHE_CRAVEBOX_MS", 20_000),
  },

  upstreamTimeoutMs: envInt("UPSTREAM_TIMEOUT_MS", 12_000),
};
