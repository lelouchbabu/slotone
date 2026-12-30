import test from "node:test";
import assert from "node:assert/strict";
import fs from "node:fs";
import os from "node:os";
import path from "node:path";

const tempDir = fs.mkdtempSync(path.join(os.tmpdir(), "slotone-api-test-"));
const tokenFile = path.join(tempDir, "cravebox-tokens.json");
process.env.CRAVEBOX_TOKEN_FILE = tokenFile;

const { BUS_STOPS, BUS_TRIPS, getStops, getTimings, normalizeStopName, parseTimeParam, serializeTrip } = await import(
  "../src/bus.mjs"
);
const { MESS_CYCLE, cycleDayForDate, getMenu, parseDateParam, weekdayNameForDate } = await import("../src/mess.mjs");
const { normalizeLaundry, getLaundryStatus } = await import("../src/laundry.mjs");
const { cache } = await import("../src/cache.mjs");
const {
  CRAVEBOX_MACHINES,
  decodeFirestoreFields,
  getInventory,
  listMachines,
  clearTokens,
  saveTokens,
  tokenStatus,
} = await import("../src/cravebox.mjs");
const { createAppServer } = await import("../server.mjs");
const { HttpError } = await import("../src/http.mjs");

const realFetch = globalThis.fetch;

function jsonResponse(body, status = 200) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  });
}

const laundryFixture = {
  fetchedAt: "2026-12-30T12:13:33.940Z",
  store: { id: "store-1", name: "Campus laundry" },
  summary: { washersFree: 18, washersTotal: 28, dryersFree: 5, dryersTotal: 6 },
  machines: [
    {
      id: "m1",
      name: "Dryer 1",
      kind: "dryer",
      state: "available",
      location: "mbh",
      locationLabel: "MBH",
      remainingMin: 0,
      doorOpen: false,
      model: "R_1329___T",
    },
    {
      id: "m2",
      name: "Washer 1",
      kind: "washer",
      state: "running",
      location: "lh",
      locationLabel: "LH",
      remainingMin: 12,
      doorOpen: false,
      model: "W_1",
    },
  ],
};

const flagsFixture = [
  { id: "f1", cycle_day: 3, meal: "Dinner", note: "Special" },
  { id: "f2", cycle_day: 2, meal: "Dinner", note: null },
];

const caterersFixture = [
  { mess_code: "MBH2-1", caterer_name: "Shaji Caters", approved_at: "2026-10-20T21:17:04.712975+00:00" },
  { mess_code: "A", caterer_name: "VTEES Caters", approved_at: "2026-10-20T21:17:04.712975+00:00" },
];

function firestorePayload(docPath) {
  if (docPath.endsWith("/coils")) {
    return {
      documents: [
        {
          name: `projects/vendekinproduction/databases/(default)/documents/${docPath}/c1`,
          fields: {
            name: { stringValue: "Snickers Berry Whip 75" },
            category: { stringValue: "Chocolate" },
            price: { doubleValue: 75 },
            left: { integerValue: "10" },
          },
        },
        {
          name: `projects/vendekinproduction/databases/(default)/documents/${docPath}/c2`,
          fields: {
            product_name: { stringValue: "Geks Orange Juice 30" },
            type: { stringValue: "Snacks & Cold Drinks" },
            selling_price: { stringValue: "30" },
            stock: { integerValue: "6" },
          },
        },
        {
          name: `projects/vendekinproduction/databases/(default)/documents/${docPath}/c3`,
          fields: {
            productName: { stringValue: "Snickers Berry Whip 75" },
            category: { stringValue: "Chocolate" },
            price: { doubleValue: 75 },
            qty: { integerValue: "2" },
          },
        },
      ],
    };
  }
  if (docPath.endsWith("/compartments")) {
    return { documents: [] };
  }
  return {
    name: `projects/vendekinproduction/databases/(default)/documents/${docPath}`,
    fields: {
      name: { stringValue: "MBH2 Machine" },
      location: { stringValue: "MBH2" },
    },
  };
}

function installMockFetch() {
  globalThis.fetch = async (input, init = {}) => {
    const url = String(input);
    if (url.startsWith("http://127.0.0.1")) return realFetch(input, init);
    if (url.includes("/rest/v1/mess_food_flags")) return jsonResponse(flagsFixture);
    if (url.includes("/rest/v1/mess_caterers")) return jsonResponse(caterersFixture);
    if (url.includes("/rest/v1/mess_alternatives")) return jsonResponse([]);
    if (url.includes("/rest/v1/mess_ratings")) return jsonResponse([]);
    if (url.includes("/functions/v1/laundry-status")) return jsonResponse(laundryFixture);
    if (url.includes("firestore.googleapis.com")) {
      const docPath = decodeURIComponent(url.split("/documents/")[1].split("?")[0]);
      return jsonResponse(firestorePayload(docPath));
    }
    return jsonResponse({});
  };
}

test.after(() => {
  globalThis.fetch = realFetch;
  cache.clear();
  fs.rmSync(tempDir, { recursive: true, force: true });
});

test("bus dataset and schedule helpers", async (t) => {
  await t.test("dataset has 5 stops and 215 weekday trips", () => {
    assert.deepEqual(BUS_STOPS, [
      "Mega Boys Hostel",
      "East Campus",
      "Ladies Hostel",
      "South Campus",
      "Architecture",
    ]);
    assert.equal(BUS_TRIPS.length, 215);
    const stops = getStops();
    assert.equal(stops.dayType, "weekday");
    assert.equal(stops.aliases.MBH, "Mega Boys Hostel");
  });

  await t.test("aliases and time parsing", () => {
    assert.equal(normalizeStopName("mbh"), "Mega Boys Hostel");
    assert.equal(normalizeStopName("Arch"), "Architecture");
    assert.equal(normalizeStopName("unknown"), null);
    assert.equal(parseTimeParam("17:00"), 17 * 60);
    assert.equal(parseTimeParam("5:50 PM"), 17 * 60 + 50);
    assert.equal(parseTimeParam("12:00 AM"), 0);
  });

  await t.test("timings filter by stop/time and reject unknown stop", () => {
    const res = getTimings({ from: "MBH", after: "17:00", limit: 3 });
    assert.equal(res.from, "Mega Boys Hostel");
    assert.equal(res.count, 3);
    assert.ok(res.trips.every((tr) => tr.departAt >= "17:00"));
    assert.ok(res.trips.every((tr) => tr.minutesFromNow >= 0));
    assert.equal(res.trips[0].stopsText.includes("->"), true);
    assert.throws(() => getTimings({ from: "Nowhere" }), (err) => err instanceof HttpError && err.status === 404);
  });

  await t.test("serializeTrip marks boarding within 5 minutes", () => {
    const trip = BUS_TRIPS.find((tr) => tr.depart === "17:50");
    assert.equal(serializeTrip(trip, 17 * 60 + 47).status, "boarding");
    assert.equal(serializeTrip(trip, 17 * 60 + 50).status, "departed");
  });
});

test("mess dataset and live menu composition", async (t) => {
  await t.test("7-day x 4-meal cycle with extras", () => {
    assert.equal(Object.keys(MESS_CYCLE).length, 7);
    for (let day = 1; day <= 7; day++) {
      const meals = MESS_CYCLE[String(day)];
      assert.equal(meals.length, 4);
      assert.deepEqual(
        meals.map((m) => m.meal),
        ["Breakfast", "Lunch", "Snacks", "Dinner"],
      );
      assert.ok(meals.every((m) => Array.isArray(m.items) && m.items.length > 0));
      assert.ok(meals.every((m) => Array.isArray(m.extras)));
    }
  });

  await t.test("cycle day and weekday calculation", () => {
    assert.equal(cycleDayForDate("2026-12-30"), 3);
    assert.equal(weekdayNameForDate("2026-12-30"), "Wednesday");
    assert.equal(cycleDayForDate("2026-12-28"), 1);
    assert.equal(cycleDayForDate("2027-01-03"), 7);
    assert.throws(() => parseDateParam("30-12-2026"), (err) => err instanceof HttpError && err.status === 400);
  });

  await t.test("menu joins live flags and caterer", async () => {
    installMockFetch();
    cache.clear();
    const menu = await getMenu({ date: "2026-12-30", messCode: "MBH2-1" });
    assert.equal(menu.cycleDay, 3);
    assert.equal(menu.mess.catererName, "Shaji Caters");
    const dinner = menu.meals.find((m) => m.meal === "Dinner");
    assert.equal(dinner.flagged, true);
    assert.deepEqual(dinner.notes, ["Special"]);
    const breakfast = menu.meals.find((m) => m.meal === "Breakfast");
    assert.equal(breakfast.flagged, false);
    assert.ok(breakfast.extras.length > 0);

    const all = await getMenu({ all: true });
    assert.equal(all.cycleDays.length, 7);
    assert.equal(all.cycleDays[2].meals.find((m) => m.meal === "Dinner").flagged, true);
    globalThis.fetch = realFetch;
  });
});

test("laundry normalization, filters, and stale fallback", async (t) => {
  await t.test("normalizeLaundry derives busyness and counts", () => {
    const normalized = normalizeLaundry(laundryFixture);
    assert.equal(normalized.summary.washersBusy, 10);
    assert.equal(normalized.summary.dryersBusy, 1);
    assert.equal(normalized.summary.washersBusyness, "medium");
    assert.equal(normalized.summary.dryersBusyness, "low");
    assert.deepEqual(normalized.locations, ["mbh", "lh"]);
  });

  await t.test("status proxy applies filters and serves stale cache on failure", async () => {
    cache.clear();
    installMockFetch();
    const washer = await getLaundryStatus({ kind: "washer", fresh: true });
    assert.equal(washer.machines.length, 1);
    assert.equal(washer.machines[0].id, "m2");
    assert.equal(washer.cached, false);

    globalThis.fetch = async () => {
      throw new Error("network down");
    };
    const stale = await getLaundryStatus({ kind: "dryer", fresh: true });
    assert.equal(stale.stale, true);
    assert.equal(stale.machines.length, 1);
    assert.equal(stale.machines[0].id, "m1");
    globalThis.fetch = realFetch;
  });
});

test("cravebox tokens, decoding, and inventory", async (t) => {
  await t.test("machine list exposes all 8 machines with VPINs", () => {
    const list = listMachines();
    assert.equal(list.machines.length, 8);
    assert.equal(list.machines.filter((m) => m.hasVpin).length, 8);
    assert.deepEqual(
      CRAVEBOX_MACHINES.map((m) => m.id),
      ["mbh2", "mbh1", "a-hostel", "b-hostel", "c-hostel", "mlh", "lh", "lh-stationery"],
    );
  });

  await t.test("firestore value decoding supports nested maps/arrays", () => {
    const decoded = decodeFirestoreFields({
      name: { stringValue: "Snickers" },
      price: { doubleValue: 75 },
      left: { integerValue: "10" },
      nested: { mapValue: { fields: { x: { booleanValue: true } } } },
      tags: { arrayValue: { values: [{ stringValue: "a" }, { stringValue: "b" }] } },
    });
    assert.deepEqual(decoded, {
      name: "Snickers",
      price: 75,
      left: 10,
      nested: { x: true },
      tags: ["a", "b"],
    });
  });

  await t.test("token lifecycle and auth requirement", async () => {
    clearTokens();
    assert.equal(tokenStatus().configured, false);
    await assert.rejects(
      () => getInventory("mbh2"),
      (err) => err instanceof HttpError && err.status === 503 && err.code === "CRAVEBOX_AUTH_REQUIRED",
    );
    assert.throws(
      () => saveTokens({ idToken: "not-a-jwt", appCheckToken: "x" }),
      (err) => err instanceof HttpError && err.code === "INVALID_ID_TOKEN",
    );
    const header = Buffer.from(JSON.stringify({ alg: "none", typ: "JWT" })).toString("base64url");
    const payload = Buffer.from(JSON.stringify({ exp: Math.floor(Date.now() / 1000) + 3600 })).toString("base64url");
    const jwt = `${header}.${payload}.sig`;
    const status = saveTokens({ idToken: jwt, appCheckToken: "appcheck-token" });
    assert.equal(status.configured, true);
    assert.equal(status.hasAppCheckToken, true);
    assert.ok(fs.existsSync(tokenFile));
  });

  await t.test("live inventory maps aliases and merges duplicate products", async () => {
    cache.clear();
    installMockFetch();
    const inv = await getInventory("mbh2", { fresh: true });
    assert.equal(inv.machine.id, "mbh2");
    assert.equal(inv.machine.vpin, "124071");
    assert.equal(inv.totalItems, 2);
    assert.equal(inv.inStockCount, 2);
    const snickers = inv.items.find((i) => i.name === "Snickers Berry Whip 75");
    assert.equal(snickers.price, 75);
    assert.equal(snickers.left, 12);
    assert.equal(snickers.category, "Chocolate");
    const juice = inv.items.find((i) => i.name === "Geks Orange Juice 30");
    assert.equal(juice.price, 30);
    assert.equal(juice.left, 6);
    assert.equal(juice.category, "Snacks & Cold Drinks");
    const filtered = await getInventory("mbh2", { inStockOnly: true });
    assert.equal(filtered.totalItems, 2);
    assert.equal(clearTokens().configured, false);
    globalThis.fetch = realFetch;
  });
});

test("HTTP server integration", async (t) => {
  installMockFetch();
  cache.clear();
  const server = createAppServer();
  await new Promise((resolve) => server.listen(0, "127.0.0.1", resolve));
  const { port } = server.address();
  const base = `http://127.0.0.1:${port}`;
  t.after(() => new Promise((resolve) => server.close(resolve)));

  await t.test("health and index", async () => {
    const health = await fetch(`${base}/health`);
    assert.equal(health.status, 200);
    const body = await health.json();
    assert.equal(body.status, "ok");
    assert.equal(body.datasets.busTrips, 215);
    assert.equal(body.datasets.messCycleDays, 7);
    assert.equal(body.datasets.craveboxMachines, 8);
    const index = await fetch(`${base}/api`);
    assert.equal(index.status, 200);
    const cors = await fetch(`${base}/api/bus/stops`, { method: "OPTIONS" });
    assert.equal(cors.status, 204);
    assert.equal(cors.headers.get("access-control-allow-origin"), "*");
  });

  await t.test("bus and mess endpoints", async () => {
    const stops = await fetch(`${base}/api/bus/stops`);
    assert.equal(stops.status, 200);
    assert.equal((await stops.json()).totalTrips, 215);

    const next = await fetch(`${base}/api/bus/next?from=MBH&at=07:00&limit=2`);
    assert.equal(next.status, 200);
    const nextBody = await next.json();
    assert.equal(nextBody.count, 2);
    assert.equal(nextBody.next.departAt, "07:20");

    const menu = await fetch(`${base}/api/mess/menu?date=2026-12-30&mess=MBH2-1`);
    assert.equal(menu.status, 200);
    const menuBody = await menu.json();
    assert.equal(menuBody.cycleDay, 3);
    assert.equal(menuBody.mess.catererName, "Shaji Caters");

    const badDate = await fetch(`${base}/api/mess/menu?date=bad`);
    assert.equal(badDate.status, 400);
    const badRoute = await fetch(`${base}/api/nope`);
    assert.equal(badRoute.status, 404);
  });

  await t.test("laundry and cravebox endpoints with tokens", async () => {
    const laundry = await fetch(`${base}/api/laundry/status?location=lh&fresh=true`);
    assert.equal(laundry.status, 200);
    assert.equal((await laundry.json()).machines.length, 1);

    const machines = await fetch(`${base}/api/cravebox/machines`);
    assert.equal(machines.status, 200);
    assert.equal((await machines.json()).machines.length, 8);

    clearTokens();
    const unauth = await fetch(`${base}/api/cravebox/machines/mbh2/inventory`);
    assert.equal(unauth.status, 503);
    assert.equal((await unauth.json()).error.code, "CRAVEBOX_AUTH_REQUIRED");

    const header = Buffer.from(JSON.stringify({ alg: "none", typ: "JWT" })).toString("base64url");
    const payload = Buffer.from(JSON.stringify({ exp: Math.floor(Date.now() / 1000) + 3600 })).toString("base64url");
    const jwt = `${header}.${payload}.sig`;
    const save = await fetch(`${base}/api/cravebox/tokens`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ idToken: jwt, appCheckToken: "appcheck-token" }),
    });
    assert.equal(save.status, 200);
    assert.equal((await save.json()).tokens.configured, true);

    const inv = await fetch(`${base}/api/cravebox/machines/mbh2/inventory?fresh=true`);
    assert.equal(inv.status, 200);
    const invBody = await inv.json();
    assert.equal(invBody.totalItems, 2);

    const del = await fetch(`${base}/api/cravebox/tokens`, { method: "DELETE" });
    assert.equal(del.status, 200);
    assert.equal((await del.json()).tokens.configured, false);
  });
});
