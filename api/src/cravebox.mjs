import crypto from "node:crypto";
import fs from "node:fs";
import path from "node:path";
import { cache } from "./cache.mjs";
import { config, DATA_DIR } from "./config.mjs";
import { fetchJson, HttpError } from "./http.mjs";

const machinesData = JSON.parse(fs.readFileSync(path.join(DATA_DIR, "cravebox-machines.json"), "utf8"));

export const CRAVEBOX_MACHINES = machinesData.machines;
export const CRAVEBOX_META = {
  source: machinesData.source,
  vpinNotes: machinesData.vpinNotes ?? null,
};

function ensureTokenDir() {
  fs.mkdirSync(path.dirname(config.tokenFile), { recursive: true });
}

function readStoredTokens() {
  try {
    const text = fs.readFileSync(config.tokenFile, "utf8");
    const parsed = JSON.parse(text);
    if (!parsed || typeof parsed !== "object") return {};
    return parsed;
  } catch {
    return {};
  }
}

function writeStoredTokens(tokens) {
  ensureTokenDir();
  const tmp = `${config.tokenFile}.${process.pid}.tmp`;
  fs.writeFileSync(tmp, JSON.stringify(tokens, null, 2), { encoding: "utf8", mode: 0o600 });
  fs.renameSync(tmp, config.tokenFile);
}

function stripBearer(value) {
  if (!value) return "";
  const text = String(value).trim();
  return text.toLowerCase().startsWith("bearer ") ? text.slice(7).trim() : text;
}

function looksLikeJwt(value) {
  return typeof value === "string" && value.split(".").length === 3 && value.length > 40;
}

export function tokenStatus() {
  const stored = readStoredTokens();
  const idToken = stored.idToken ?? "";
  const appCheckToken = stored.appCheckToken ?? "";
  return {
    configured: Boolean(idToken && appCheckToken),
    hasIdToken: Boolean(idToken),
    hasAppCheckToken: Boolean(appCheckToken),
    hasRefreshToken: Boolean(stored.refreshToken),
    updatedAt: stored.updatedAt ?? null,
    idTokenExpiresAt: stored.idTokenExpiresAt ?? null,
    appCheckExpiresAt: stored.appCheckExpiresAt ?? null,
    source: stored.source ?? null,
    tokenFile: config.tokenFile,
  };
}

export function saveTokens(input, source = "manual") {
  const authorization = input.authorization ?? input.Authorization ?? input.bearer;
  const idToken = stripBearer(input.idToken ?? input.id_token ?? authorization ?? "");
  const appCheckToken = stripBearer(
    input.appCheckToken ?? input.app_check_token ?? input.appcheck ?? input["x-firebase-appcheck"] ?? "",
  );
  const refreshToken = stripBearer(input.refreshToken ?? input.refresh_token ?? "");
  if (!idToken || !appCheckToken) {
    throw new HttpError(
      400,
      "INVALID_TOKENS",
      "Both a Firebase ID token (idToken / Authorization: Bearer ...) and an App Check token (appCheckToken / X-Firebase-AppCheck) are required.",
    );
  }
  if (!looksLikeJwt(idToken)) {
    throw new HttpError(400, "INVALID_ID_TOKEN", "idToken does not look like a Firebase ID token (JWT).");
  }
  const previous = readStoredTokens();
  const now = new Date().toISOString();
  const stored = {
    idToken,
    appCheckToken,
    refreshToken: refreshToken || previous.refreshToken || null,
    updatedAt: now,
    idTokenExpiresAt: input.idTokenExpiresAt ?? jwtExpiryIso(idToken),
    appCheckExpiresAt: input.appCheckExpiresAt ?? jwtExpiryIso(appCheckToken),
    source,
  };
  writeStoredTokens(stored);
  cache.clear();
  return tokenStatus();
}

export function clearTokens() {
  try {
    fs.unlinkSync(config.tokenFile);
  } catch {
    // already absent
  }
  cache.clear();
  return tokenStatus();
}

function jwtExpiryIso(token) {
  try {
    const payload = JSON.parse(Buffer.from(token.split(".")[1], "base64url").toString("utf8"));
    if (typeof payload.exp === "number") return new Date(payload.exp * 1000).toISOString();
  } catch {
    // ignore malformed token payload; Firestore will reject it
  }
  return null;
}

function tokenFingerprint(token) {
  return crypto.createHash("sha256").update(String(token)).digest("hex").slice(0, 12);
}

async function maybeRefreshIdToken(tokens) {
  if (!tokens.refreshToken) return tokens;
  const expiresAt = tokens.idTokenExpiresAt ? Date.parse(tokens.idTokenExpiresAt) : 0;
  if (expiresAt && expiresAt - Date.now() > 60_000) return tokens;
  try {
    const body = new URLSearchParams({
      grant_type: "refresh_token",
      refresh_token: tokens.refreshToken,
    });
    const response = await fetch(
      `https://securetoken.googleapis.com/v1/token?key=${encodeURIComponent(config.vendekin.webApiKey)}`,
      {
        method: "POST",
        headers: { "Content-Type": "application/x-www-form-urlencoded" },
        body,
        signal: AbortSignal.timeout(config.upstreamTimeoutMs),
      },
    );
    if (!response.ok) return tokens;
    const data = await response.json();
    if (!data.id_token) return tokens;
    const refreshed = {
      ...tokens,
      idToken: data.id_token,
      refreshToken: data.refresh_token || tokens.refreshToken,
      idTokenExpiresAt: new Date(Date.now() + Number(data.expires_in ?? 3600) * 1000).toISOString(),
      updatedAt: new Date().toISOString(),
    };
    writeStoredTokens(refreshed);
    return refreshed;
  } catch {
    return tokens;
  }
}

function resolveTokens(headerOverrides = {}) {
  const stored = readStoredTokens();
  const idToken = stripBearer(headerOverrides.authorization ?? "") || stored.idToken || "";
  const appCheckToken = stripBearer(headerOverrides.appCheck ?? "") || stored.appCheckToken || "";
  if (!idToken || !appCheckToken) {
    throw new HttpError(
      503,
      "CRAVEBOX_AUTH_REQUIRED",
      "Cravebox live stock needs Vendekin Firebase tokens. Capture them from a vendek.in WebView (or a manual browser session) and POST them to /api/cravebox/tokens, or pass Authorization + X-Firebase-AppCheck headers per request.",
    );
  }
  return { idToken, appCheckToken, refreshToken: stored.refreshToken ?? null, stored };
}

/* -------------------------------------------------------------------------- */
/* Firestore REST decoding                                                     */
/* -------------------------------------------------------------------------- */

export function decodeFirestoreValue(value) {
  if (!value || typeof value !== "object") return null;
  if ("stringValue" in value) return value.stringValue;
  if ("integerValue" in value) return Number(value.integerValue);
  if ("doubleValue" in value) return Number(value.doubleValue);
  if ("booleanValue" in value) return Boolean(value.booleanValue);
  if ("nullValue" in value) return null;
  if ("timestampValue" in value) return value.timestampValue;
  if ("referenceValue" in value) return value.referenceValue;
  if ("bytesValue" in value) return value.bytesValue;
  if ("geoPointValue" in value) return value.geoPointValue;
  if ("arrayValue" in value) return (value.arrayValue.values ?? []).map(decodeFirestoreValue);
  if ("mapValue" in value) return decodeFirestoreFields(value.mapValue.fields ?? {});
  return null;
}

export function decodeFirestoreFields(fields) {
  const out = {};
  for (const [key, value] of Object.entries(fields ?? {})) out[key] = decodeFirestoreValue(value);
  return out;
}

function decodeDocument(doc) {
  const nameParts = String(doc.name ?? "").split("/");
  return {
    id: nameParts[nameParts.length - 1] ?? null,
    fields: decodeFirestoreFields(doc.fields),
    updateTime: doc.updateTime ?? null,
    createTime: doc.createTime ?? null,
  };
}

const FIELD_ALIASES = {
  name: ["name", "productName", "product_name", "itemName", "item_name", "title", "product", "displayName", "display_name"],
  category: [
    "category",
    "categoryName",
    "category_name",
    "productCategory",
    "product_category",
    "subCategory",
    "sub_category",
    "type",
  ],
  price: [
    "price",
    "sellingPrice",
    "selling_price",
    "salePrice",
    "sale_price",
    "productPrice",
    "product_price",
    "unitPrice",
    "unit_price",
    "mrp",
    "MRP",
    "amount",
    "cost",
    "rate",
  ],
  left: [
    "left",
    "stock",
    "stockLeft",
    "stock_left",
    "quantity",
    "qty",
    "availableStock",
    "available_stock",
    "availableQuantity",
    "available_quantity",
    "remainingStock",
    "remaining_stock",
    "remaining",
    "currentStock",
    "current_stock",
    "count",
    "unitsLeft",
    "units_left",
  ],
  imageUrl: ["imageUrl", "image_url", "image", "img", "photo", "productImage", "product_image", "thumbnail"],
  productCode: ["productCode", "product_code", "sku", "code", "productId", "product_id"],
};

function pickField(obj, aliases, depth = 0) {
  if (!obj || typeof obj !== "object" || depth > 2) return undefined;
  for (const alias of aliases) {
    if (obj[alias] !== undefined && obj[alias] !== null && obj[alias] !== "") return obj[alias];
  }
  for (const nestedKey of ["product", "productDetails", "product_details", "item", "details"]) {
    const nested = obj[nestedKey];
    if (nested && typeof nested === "object" && !Array.isArray(nested)) {
      const found = pickField(nested, aliases, depth + 1);
      if (found !== undefined) return found;
    }
  }
  return undefined;
}

function toNumber(value) {
  if (typeof value === "number" && Number.isFinite(value)) return value;
  if (typeof value === "string") {
    const cleaned = value.replace(/[^\d.-]/g, "");
    const parsed = Number(cleaned);
    return Number.isFinite(parsed) ? parsed : null;
  }
  return null;
}

function toPrice(value) {
  const num = toNumber(value);
  if (num === null) return null;
  return Math.round(num * 100) / 100;
}

function mapProduct(doc) {
  const fields = doc.fields;
  const name = pickField(fields, FIELD_ALIASES.name);
  const price = toPrice(pickField(fields, FIELD_ALIASES.price));
  const left = toNumber(pickField(fields, FIELD_ALIASES.left));
  if (typeof name !== "string" || !name.trim()) return null;
  const category = pickField(fields, FIELD_ALIASES.category);
  const imageUrl = pickField(fields, FIELD_ALIASES.imageUrl);
  const productCode = pickField(fields, FIELD_ALIASES.productCode);
  const clippedLeft = left === null ? null : Math.max(0, Math.round(left));
  return {
    id: doc.id,
    name: name.trim(),
    category: typeof category === "string" && category.trim() ? category.trim() : "Uncategorised",
    price: price ?? 0,
    left: clippedLeft,
    inStock: clippedLeft === null ? true : clippedLeft > 0,
    imageUrl: typeof imageUrl === "string" && imageUrl ? imageUrl : null,
    productCode: productCode ?? null,
  };
}

function mergeProducts(products) {
  const byKey = new Map();
  for (const product of products) {
    const key = `${product.name.toLowerCase()}::${product.price}`;
    const existing = byKey.get(key);
    if (!existing) {
      byKey.set(key, { ...product });
      continue;
    }
    const leftSum = (existing.left ?? 0) + (product.left ?? 0);
    existing.left = existing.left === null && product.left === null ? null : leftSum;
    existing.inStock = existing.left === null ? true : existing.left > 0;
    if (!existing.category || existing.category === "Uncategorised") existing.category = product.category;
    if (!existing.imageUrl) existing.imageUrl = product.imageUrl;
    existing.id = `${existing.id},${product.id}`;
  }
  return [...byKey.values()];
}

function firestoreHeaders(tokens) {
  return {
    Authorization: `Bearer ${tokens.idToken}`,
    "X-Firebase-AppCheck": tokens.appCheckToken,
  };
}

async function firestoreGet(pathName, tokens, { pageSize } = {}) {
  const params = new URLSearchParams({ key: config.vendekin.webApiKey });
  if (pageSize) params.set("pageSize", String(pageSize));
  const url = `${config.vendekin.firestoreBase}/${pathName}?${params.toString()}`;
  try {
    return await fetchJson(url, { headers: firestoreHeaders(tokens) });
  } catch (err) {
    if (err instanceof HttpError && err.status === 502 && err.details?.status === 401) {
      throw new HttpError(
        401,
        "CRAVEBOX_TOKEN_EXPIRED",
        "Vendekin rejected the stored Firebase/App Check tokens. Re-capture tokens from vendek.in.",
        { upstream: err.details?.body ?? null },
      );
    }
    if (err instanceof HttpError && err.status === 502 && err.details?.status === 403) {
      throw new HttpError(
        403,
        "CRAVEBOX_ACCESS_DENIED",
        "Vendekin Firestore denied the request. Tokens may be expired, throttled, or minted for a different vending machine.",
        { upstream: err.details?.body ?? null },
      );
    }
    throw err;
  }
}

async function fetchMachineDocuments(vpin, tokens, { fresh = false } = {}) {
  const cacheKey = `cravebox:${vpin}:${tokenFingerprint(tokens.idToken)}:${tokenFingerprint(tokens.appCheckToken)}`;
  const cached = cache.peek(cacheKey);
  if (!fresh && cached && !cached.stale) return { data: cached.value, cached: true, stale: false };

  try {
    const [parentDoc, coils, compartments] = await Promise.all([
      firestoreGet(`qrcodes/${encodeURIComponent(vpin)}`, tokens).catch((err) => {
        if (err instanceof HttpError && (err.code === "CRAVEBOX_TOKEN_EXPIRED" || err.code === "CRAVEBOX_ACCESS_DENIED")) throw err;
        return null;
      }),
      firestoreGet(`qrcodes/${encodeURIComponent(vpin)}/coils`, tokens, { pageSize: 300 }).catch((err) => {
        if (err instanceof HttpError && (err.code === "CRAVEBOX_TOKEN_EXPIRED" || err.code === "CRAVEBOX_ACCESS_DENIED")) throw err;
        return null;
      }),
      firestoreGet(`qrcodes/${encodeURIComponent(vpin)}/compartments`, tokens, { pageSize: 300 }).catch((err) => {
        if (err instanceof HttpError && (err.code === "CRAVEBOX_TOKEN_EXPIRED" || err.code === "CRAVEBOX_ACCESS_DENIED")) throw err;
        return null;
      }),
    ]);

    const coilDocs = (coils?.documents ?? []).map(decodeDocument);
    const compartmentDocs = (compartments?.documents ?? []).map(decodeDocument);
    const parent = parentDoc?.fields ? decodeDocument(parentDoc) : null;

    let products = coilDocs.map(mapProduct).filter(Boolean);
    if (products.length === 0) products = compartmentDocs.map(mapProduct).filter(Boolean);
    products = mergeProducts(products);
    products.sort((a, b) => a.category.localeCompare(b.category) || b.left - a.left || a.name.localeCompare(b.name));

    const data = {
      fetchedAt: new Date().toISOString(),
      machine: {
        vpin,
        name: parent?.fields?.name ?? parent?.fields?.machineName ?? parent?.fields?.machine_name ?? null,
        location: parent?.fields?.location ?? parent?.fields?.address ?? null,
      },
      totalItems: products.length,
      items: products,
      categories: [...new Set(products.map((p) => p.category))].sort(),
      diagnostics: {
        parentFields: parent ? Object.keys(parent.fields) : [],
        coilFields: coilDocs[0] ? Object.keys(coilDocs[0].fields) : [],
        compartmentFields: compartmentDocs[0] ? Object.keys(compartmentDocs[0].fields) : [],
        coilCount: coilDocs.length,
        compartmentCount: compartmentDocs.length,
      },
    };
    cache.set(cacheKey, data, config.cache.craveboxMs);
    return { data, cached: false, stale: false };
  } catch (err) {
    if (cached) return { data: cached.value, cached: true, stale: true };
    throw err;
  }
}

export function listMachines() {
  return {
    machines: CRAVEBOX_MACHINES.map(({ id, name, label, location, vpin }) => ({
      id,
      name,
      label: label ?? name,
      location: location ?? null,
      hasVpin: Boolean(vpin),
    })),
    meta: CRAVEBOX_META,
  };
}

function findMachine(id) {
  const needle = String(id ?? "").trim().toLowerCase();
  const machine = CRAVEBOX_MACHINES.find(
    (m) => m.id.toLowerCase() === needle || m.name.toLowerCase() === needle || m.vpin === needle,
  );
  if (!machine) {
    throw new HttpError(404, "UNKNOWN_MACHINE", `Unknown Cravebox machine: ${id}`, {
      machines: CRAVEBOX_MACHINES.map((m) => m.id),
    });
  }
  if (!machine.vpin) {
    throw new HttpError(
      503,
      "CRAVEBOX_VPIN_MISSING",
      `No Vendekin V-Pin is configured for ${machine.name} yet. Update api/data/cravebox-machines.json.`,
    );
  }
  return machine;
}

export async function getInventory(machineId, { fresh = false, headerTokens, inStockOnly = false } = {}) {
  const machine = findMachine(machineId);
  let tokens = resolveTokens(headerTokens ?? {});
  tokens = await maybeRefreshIdToken(tokens);
  const { data, cached, stale } = await fetchMachineDocuments(machine.vpin, tokens, { fresh });
  const items = inStockOnly ? data.items.filter((item) => item.inStock) : data.items;
  return {
    machine: { id: machine.id, name: machine.name, label: machine.label ?? machine.name, location: machine.location ?? null, vpin: machine.vpin },
    fetchedAt: data.fetchedAt,
    totalItems: items.length,
    inStockCount: data.items.filter((item) => item.inStock).length,
    categories: [...new Set(items.map((item) => item.category))].sort(),
    items,
    ...data.machine?.name ? { vendekinName: data.machine.name } : {},
    diagnostics: data.diagnostics,
    cached,
    stale,
  };
}
