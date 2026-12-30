#!/usr/bin/env node
/**
 * Fast offline integrity check for the API:
 * - loads every source module (catches syntax/import errors)
 * - validates the bundled datasets
 * - confirms key route handlers are exported
 */
import assert from "node:assert/strict";
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..");

function readJson(rel) {
  return JSON.parse(fs.readFileSync(path.join(root, rel), "utf8"));
}

const bus = readJson("data/bus.json");
const mess = readJson("data/mess-menu.json");
const cravebox = readJson("data/cravebox-machines.json");

assert.equal(bus.dayType, "weekday");
assert.equal(bus.stops.length, 5, "bus stops");
assert.equal(bus.trips.length, 215, "bus trips");
for (const stop of bus.stops) {
  assert.ok(bus.trips.some((t) => t.from === stop), `trips exist for ${stop}`);
}
for (const trip of bus.trips) {
  assert.match(trip.depart, /^([01]\d|2[0-3]):[0-5]\d$/, `valid 24h time ${trip.depart}`);
  assert.ok(trip.destination && trip.bus, "trip has destination and bus");
  assert.ok(Array.isArray(trip.route) && trip.route.length > 0, "trip has route");
}

assert.deepEqual(Object.keys(mess.cycle).sort(), ["1", "2", "3", "4", "5", "6", "7"]);
for (const [day, meals] of Object.entries(mess.cycle)) {
  assert.equal(meals.length, 4, `day ${day} has 4 meals`);
  for (const meal of meals) {
    assert.ok(meal.meal && meal.timeWindow, `day ${day} meal metadata`);
    assert.ok(Array.isArray(meal.items) && meal.items.length > 0, `day ${day} ${meal.meal} items`);
    assert.ok(Array.isArray(meal.extras), `day ${day} ${meal.meal} extras`);
  }
}
assert.ok(mess.messCodes.includes("MBH2-1"), "mess codes include MBH2-1");

assert.equal(cravebox.machines.length, 8, "cravebox machines");
assert.equal(new Set(cravebox.machines.map((m) => m.id)).size, 8, "unique machine ids");
assert.equal(new Set(cravebox.machines.map((m) => m.vpin)).size, 8, "unique vpins");
for (const machine of cravebox.machines) {
  assert.match(machine.vpin, /^\d{6}$/, `vpin format for ${machine.id}`);
}

const modules = [
  "src/config.mjs",
  "src/cache.mjs",
  "src/http.mjs",
  "src/bus.mjs",
  "src/mess.mjs",
  "src/laundry.mjs",
  "src/cravebox.mjs",
  "server.mjs",
];
for (const rel of modules) {
  await import(`file://${path.join(root, rel).replace(/\\/g, "/")}`);
}

const serverModule = await import(`file://${path.join(root, "server.mjs").replace(/\\/g, "/")}`);
assert.equal(typeof serverModule.createAppServer, "function");

const requiredFiles = ["openapi.yaml", "README.md", "docs/UPSTREAMS.md", "tests/api.test.mjs"];
for (const rel of requiredFiles) {
  assert.ok(fs.existsSync(path.join(root, rel)), `missing ${rel}`);
}

console.log(
  `self-check OK: ${bus.trips.length} bus trips, ${Object.keys(mess.cycle).length} mess cycle days (${mess.messCodes.length} mess codes), ${cravebox.machines.length} Cravebox machines`,
);
