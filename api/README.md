# SlotOne Campus API

Standalone, zero-dependency Node.js (ESM) HTTP API that normalizes the NITC campus
services used by RecVerse and SlotOne:

| Service | Endpoints | Data source |
| --- | --- | --- |
| Bus timings | `GET /api/bus/stops`, `GET /api/bus/timings`, `GET /api/bus/next` | Weekday NITC shuttle schedule captured from RecVerse (`data/bus.json`, 215 trips across 5 departure points) |
| Mess | `GET /api/mess/menu`, `/api/mess/meta`, `/api/mess/caterers`, `/api/mess/alternatives`, `/api/mess/flags`, `/api/mess/ratings` | 7-day menu cycle captured from RecVerse (`data/mess-menu.json`) + live RecVerse Supabase tables |
| Laundry | `GET /api/laundry/status` | Live proxy of RecVerse `functions/v1/laundry-status` with TTL cache + stale fallback |
| Cravebox | `GET /api/cravebox/machines`, `/api/cravebox/status`, `POST/DELETE /api/cravebox/tokens`, `GET /api/cravebox/machines/{id}/inventory`, `/api/cravebox/inventory?machine=` | Vendekin Firestore REST (`qrcodes/{vpin}` + `coils`/`compartments`) using Firebase ID token + App Check token |

Full contract: [`openapi.yaml`](./openapi.yaml) (also served at `GET /openapi.yaml`).
Upstream reverse-engineering notes: [`docs/UPSTREAMS.md`](./docs/UPSTREAMS.md).

## Quick start

Requirements: Node.js >= 18.17 (developed/tested on Node 24). No `npm install` needed.

```powershell
cd C:\Users\kames\Documents\SlotOne\api
node server.mjs
# -> http://localhost:8787
```

```powershell
npm test          # node:test suite (mocked upstreams, no network needed)
npm run check     # dataset + module self-check
```

Environment variables (all optional; defaults work out of the box):

| Variable | Default | Notes |
| --- | --- | --- |
| `HOST` | `0.0.0.0` | Bind address |
| `PORT` | `8787` | HTTP port |
| `RECVERSE_BASE_URL` | `https://recverse.ibinujaleel.dev` | Supabase + Edge Functions base |
| `RECVERSE_PUBLISHABLE_KEY` | RecVerse publishable key | Public-safe publishable key |
| `VENDEKIN_PROJECT_ID` | `vendekinproduction` | Firebase project |
| `VENDEKIN_WEB_API_KEY` | Vendekin web Firebase API key | Public web config key |
| `CRAVEBOX_TOKEN_FILE` | `api/.data/cravebox-tokens.json` | Gitignored local token store |
| `CACHE_LAUNDRY_MS` | `15000` | Laundry live cache TTL |
| `CACHE_MESS_MS` | `300000` | Mess Supabase cache TTL |
| `CACHE_CRAVEBOX_MS` | `20000` | Cravebox Firestore cache TTL |
| `UPSTREAM_TIMEOUT_MS` | `12000` | Per-request upstream timeout |

See [`.env.example`](./.env.example). `server.mjs` reads `process.env` only; load env
vars with your process manager or shell.

## Endpoint summary

All responses are JSON with CORS enabled (`Access-Control-Allow-Origin: *`). Errors use
`{ "error": { "code", "message", "details?" } }`.

### Bus

- `GET /api/bus/stops` — departure points, aliases, trip counts.
- `GET /api/bus/timings?from=MBH&after=17:00&limit=10` — full weekday timetable, optionally
  filtered by departure point (`from`, accepts `MBH`, `East`, `LH`, `South`, `Arch` or full
  names) and time (`after` / `at`: `HH:MM`, `h:mm AM/PM`, or ISO-8601 converted to IST).
- `GET /api/bus/next?from=MBH&at=17:00&limit=3` — upcoming trips; `at` defaults to current
  IST time, `limit` defaults to 5, `next` is the first trip or `null`.

Trip fields: `from`, `departAt` (24h), `departAt12h`, `bus`, `destination`, `route[]`,
`stopsText`, and when `after`/`at` is provided: `minutesFromNow`, `status`
(`departed` / `boarding` / `scheduled`).

### Mess

- `GET /api/mess/menu?date=2026-12-30&mess=MBH2-1` — menu for an IST date (default today).
  Cycle day = ISO weekday (`Mon=1` … `Sun=7`). Includes live `flagged`/`notes` from
  `mess_food_flags` and the live caterer when `mess` is provided.
- `GET /api/mess/menu?all=true` — all 7 cycle days.
- `GET /api/mess/meta` — static dataset metadata (`messCodes`, cycle days, source).
- `GET /api/mess/caterers` — live mess→caterer map (17 messes).
- `GET /api/mess/alternatives?includeInactive=true` — live alternative food options.
- `GET /api/mess/flags` — live food flags.
- `GET /api/mess/ratings?messCode=MBH2-1&cycleDay=3` — live ratings table.

Each meal: `{ meal, timeWindow, items[], extras[], flagged, notes[] }`, where
`extras` is the card's "Also: …" line (tea/coffee/rice/sambar/etc.).

### Laundry

- `GET /api/laundry/status?kind=washer&state=available&location=mbh&fresh=true` — live
  normalized laundry status with filters optional. Adds `washersBusy`, `dryersBusy`,
  `washersBusyness`, `dryersBusyness` (`low|medium|high|full|unknown`), `locations[]`,
  plus `cached`/`stale` flags. Serves last-known-good on upstream failure.

### Cravebox

- `GET /api/cravebox/machines` — 8 machines: `mbh2`, `mbh1`, `a-hostel`, `b-hostel`,
  `c-hostel`, `mlh`, `lh`, `lh-stationery` (each has a V-Pin; ids/names/V-Pins accepted
  by the inventory endpoints).
- `GET /api/cravebox/status` — whether stored tokens exist and when they expire.
- `POST /api/cravebox/tokens` — store tokens. JSON body:
  `{ "idToken": "...", "appCheckToken": "...", "refreshToken": "..." }` or send
  `Authorization: Bearer <idToken>` + `X-Firebase-AppCheck: <appCheckToken>` headers.
  Tokens are written to the gitignored `.data/cravebox-tokens.json`.
- `DELETE /api/cravebox/tokens` — clear stored tokens and cache.
- `GET /api/cravebox/machines/mbh2/inventory?fresh=true&inStock=true` (or
  `/api/cravebox/inventory?machine=mbh2`) — live vending stock:
  `{ machine, fetchedAt, totalItems, inStockCount, categories[], items[], diagnostics, cached, stale }`
  where each item is `{ id, name, category, price, left, inStock, imageUrl, productCode }`.

Because Vendekin tokens are session-bound (Firebase ID token ~1 hour, App Check token
~30 minutes), Cravebox inventory returns **503 `CRAVEBOX_AUTH_REQUIRED`** until tokens
are supplied. When tokens expire it returns **401 `CRAVEBOX_TOKEN_EXPIRED`** or
**403 `CRAVEBOX_ACCESS_DENIED`**. Capture fresh tokens using the Android WebView token
bridge in [`android/CraveboxTokenBridge.kt`](./android/CraveboxTokenBridge.kt) and POST
them to the API, or pass them per request. See
[`docs/UPSTREAMS.md`](./docs/UPSTREAMS.md#token-capture).

## Caching

In-process TTL cache (`src/cache.mjs`) with stale-on-error fallback:

- Laundry: 15 s (`?fresh=true` bypasses).
- Mess Supabase tables: 5 min (ratings 60 s); stale data is served if Supabase fails.
- Cravebox Firestore: 20 s per V-Pin + token fingerprint (`?fresh=true` bypasses).

## Project layout

```
api/
├── server.mjs                 # HTTP router + CORS/error handling (exported createAppServer)
├── openapi.yaml               # OpenAPI 3.1 contract
├── src/
│   ├── config.mjs             # env + upstream constants + cache TTLs
│   ├── cache.mjs              # TTL cache with stale peek
│   ├── http.mjs               # fetchJson, errors, query/body helpers
│   ├── bus.mjs                # bus schedule engine (IST time, aliases, next)
│   ├── mess.mjs               # mess menu + Supabase live loaders
│   ├── laundry.mjs            # laundry proxy + normalization
│   └── cravebox.mjs           # Vendekin token store + Firestore REST decoder
├── data/
│   ├── bus.json               # 215 weekday trips
│   ├── mess-menu.json         # 7-day × 4-meal menu cycle
│   └── cravebox-machines.json # 8 machines + V-Pins
├── scripts/self-check.mjs     # dataset + module integrity checks
├── tests/api.test.mjs         # node:test integration tests (mocked upstreams)
├── tools/capture-vendekin-tokens.mjs  # optional puppeteer-core helper
├── android/CraveboxTokenBridge.kt     # WebView token capture snippet for SlotOne/RecVerse-style app
└── docs/UPSTREAMS.md          # upstream keys, tables, Vendekin token flow, caveats
```

## Integration notes for SlotOne / Neon

- Base URL is configurable (local `http://10.0.2.2:8787` on Android emulator, or your
  deployed HTTPS origin). No upstream secrets live in the client.
- Bus and `GET /api/mess/menu` work offline of RecVerse auth (menu still fetches live
  flags/caterer when available and degrades gracefully). Laundry is public/live.
- Cravebox needs a token bridge in the Android app: load `https://vendek.in` (or the
  machine URL) in a WebView, inject the token-capture script from `docs/UPSTREAMS.md`,
  forward `(bearer, appcheck)` to `POST /api/cravebox/tokens` (or attach headers directly
  to inventory requests). RecVerse uses the same approach and caches
  `cravebox_tokens`/`cravebox_machines`/`cravebox_inventory_*` locally.
- Do not add Firebase config/secrets to the SlotOne client for Cravebox; proxying through
  this API keeps tokens server-side and lets the API share one cached snapshot.

## Notes / limits

- Bus schedule is weekday-only (`dayType: "weekday"`), matching RecVerse.
- Mess menu items are common across messes (RecVerse shows one menu + per-mess caterer,
  flags, alternatives, ratings).
- Cravebox `left`/`price`/`name` field mapping is tolerant (aliases + nested product
  objects). If Vendekin changes schema, check `diagnostics` in the inventory response to
  see raw field keys.
