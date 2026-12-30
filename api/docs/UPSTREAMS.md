# Upstream reverse-engineering notes (2026-12-30)

This document records every upstream endpoint, key, table and quirk the API depends on,
so the implementation can be maintained if RecVerse/Vendekin change.

## 1. RecVerse Supabase (mess + laundry)

- Base URL: `https://recverse.ibinujaleel.dev`
- Publishable key (public-safe): `sb_publishable_ECrMAbJDhekxUc5nKa_OiQ_jhYNRptU`
- REST root: `/rest/v1/` with headers `apikey: <key>` and `Authorization: Bearer <key>`.
- Edge Functions root: `/functions/v1/`.

### Tables used by the API

| Table | Endpoint | Notes |
| --- | --- | --- |
| `mess_caterers` | `GET /api/mess/caterers` | 17 rows: `mess_code`, `caterer_name`, `approved_at` (e.g. `MBH2-1` → Shaji Caters). |
| `mess_alternatives` | `GET /api/mess/alternatives` | 1 inactive row at capture time (Broast Restaurant, ₹180, `is_active=false`). Default endpoint hides inactive unless `includeInactive=true`. |
| `mess_food_flags` | `GET /api/mess/flags` | 5 rows at capture: cycle_day 2/3/4 Dinner, 6 Lunch, 7 Dinner; `note` null. Drives `flagged` on menu meals. |
| `mess_ratings` | `GET /api/mess/ratings` | Empty array at capture. Query supports `mess_code`, `cycle_day`, `limit=200`. |

All subcollection/table queries must send the publishable key; these tables are readable
with it.

### Laundry Edge Function

- `GET https://recverse.ibinujaleel.dev/functions/v1/laundry-status` (same headers).
  Unauthenticated call returned HTTP 200 on 2026-12-30.
- Raw payload shape:
  ```json
  {
    "fetchedAt": "2026-12-30T12:13:33.940Z",
    "store": { "id": "a84b9e62362842ee9b30ff2ad5728d44", "name": "Campus laundry" },
    "summary": { "washersFree": 18, "washersTotal": 28, "dryersFree": 5, "dryersTotal": 6 },
    "machines": [
      { "id": "...", "name": "Dryer 1", "kind": "dryer", "state": "available",
        "location": "mbh", "locationLabel": "MBH", "remainingMin": 0,
        "doorOpen": false, "model": "R_1329___T" }
    ]
  }
  ```
- Locations seen: `mbh`, `mba`, `lh`, `a`, `b`, `c`. State e.g. `available`.
- RecVerse only deployed this one function; other app features use Supabase REST or
  local/other services.

## 2. Bus schedule (static snapshot)

- Source: RecVerse Buses tab (`com.nitc.recverse`), expanded via "Show N earlier buses"
  for each departure point on 2026-12-30.
- 215 trips across 5 departure points: Mega Boys Hostel 54, East Campus 81,
  Ladies Hostel 46, South Campus 16, Architecture 18.
- Stored sorted in `data/bus.json` with 24h `depart`, `departAt12h`, `bus` (e.g. `Bus 1`,
  `Bus 2`, `Bus 4`, `A/C Bus`), `destination`, `route[]`.
- RecVerse labels the screen "Campus shuttle · weekdays" (`dayType: "weekday"`).
- Timezone for all times: `Asia/Kolkata` (IST).
- Aliases supported: `MBH`, `East`, `LH`, `South`, `Arch`, plus full names.

## 3. Mess menu (static snapshot)

- Source: RecVerse Mess screen for `Mess MBH2-1` (header also shows caterer "Run by Shaji
  Caters", rating 4.0 (161)). Day chips: Tue 29, Wed 30, Thu 31, Fri 1, Sat 2, Sun 3, Mon 4
  (2026-12-29 → 2027-01-04).
- Cycle day = ISO weekday: Mon=1, Tue=2, Wed=3, Thu=4, Fri=5, Sat=6, Sun=7. Confirmed
  by Wed 2026-12-30 displaying cycle day 3 and the "NOW" flag on Dinner.
- Each day has 4 meals: Breakfast (7:00–9:00 AM), Lunch (11:45 AM–2:00 PM), Snacks
  (4:00–5:30 PM), Dinner (7:00–9:00 PM).
- Each card has main `items` plus an "Also: ..." line stored as `extras` (tea/coffee/milk/
  cornflakes/seasonal fruit/bread & jam/butter-cheese/sprouts for breakfast; rice/sambar/
  buttermilk/pickle/roti/dal/pappad/fryums/salad or curd variants for meals; tea/coffee/
  milk/lime juice for snacks).
- Snacks main item is "Snacks (Daily Rotation)" every day.

## 4. Vendekin / Cravebox

### Public web config

Found in vendek.in frontend assets:

- Base site: `https://vendek.in`
- Firebase project: `vendekinproduction`
- Web API key: `AIzaSyBWIWqX7awHz04K28K91e9mp2jTN3IDzzU`
- Web App ID: `1:263802963567:web:8bcda656b6a3510e49af9a`
- Repo of token flow:
  - `shadowProfileV2-DQi8g1jR.js` → `initiateShadowProfileV2(vpin)` calls Cloud Function
    `clientSession` (`asia-northeast1-vendekinproduction.cloudfunctions.net/clientSession`)
    and exchanges the returned `customToken` via `signInWithCustomToken`.
  - `qrcode-Kw5Z2-9u.js` → shows V-Pin flow.
  - Callable proxy `https://vk-callable-proxy-prod-india.vencerberus.workers.dev`
    returned 404 for `clientSession`.
  - `clientSession` rejected unsigned direct calls with 401 (App Check enforced).
  - App Check reCAPTCHA v3 site key: `6LcMZR0UAAAAALgPMcgHwga7gY5p8QMg1Hj-bmUv`

### Firestore access

RecVerse reads live stock directly from Firestore REST:

- Base: `https://firestore.googleapis.com/v1/projects/vendekinproduction/databases/(default)/documents`
- Required headers:
  - `Authorization: Bearer <Firebase ID token>`
  - `X-Firebase-AppCheck: <App Check token>`
- Documents:
  - `qrcodes/{vpin}` (machine metadata)
  - `qrcodes/{vpin}/coils` (primary stock list; RecVerse strings contain `coils` and
    `left`/`quantity`/`item`)
  - `qrcodes/{vpin}/compartments` (fallback stock list if `coils` yields no products)
- Query param `key=<webApiKey>` is included like the JS SDK does.
- Product mapping is tolerant: `name`/`productName`/`itemName`/`title`/…,
  `price`/`sellingPrice`/`salePrice`/`mrp`/`amount`/…, `left`/`stock`/`quantity`/…,
  `category`/`type`/…, nested `product`/`details` objects. Duplicate name+price rows are
  merged and their `left` counts summed. The response's `diagnostics` object exposes the
  raw parent/coil/compartment field keys and counts so aliases can be tuned if Vendekin
  changes schema.
- Machine list and V-Pin codes (recovered from RecVerse `libapp.so` numeric literals in
  the same order as the app's 8 machine chips):

| id | label | V-Pin |
| --- | --- | --- |
| `mbh2` | MBH2 | `124071` |
| `mbh1` | MBH1 | `124005` |
| `a-hostel` | A Hostel | `124003` |
| `b-hostel` | B Hostel | `124028` |
| `c-hostel` | C Hostel | `124039` |
| `mlh` | MLH | `124011` |
| `lh` | LH | `124020` |
| `lh-stationery` | LH (Stationery) | `124082` |

The RecVerse app on device displayed live cached stock for MBH2 (30 items, price range
₹30–150) and C Hostel (32 items, ₹20–99), confirming both machines exist. Verify other
machines against their physical V-Pin stickers if Vendekin rejects them.

### Token capture

RecVerse captures the two tokens from its embedded `vendek.in` WebView by injecting JS
that instruments `fetch`/XHR to `firestore.googleapis.com` and forwards the headers to
Flutter (`window.flutter_inappwebview.callHandler('tokens', bearer, appcheck)`), then
stores them in shared preferences under `cravebox_tokens` (along with
`cravebox_machines`, `cravebox_inventory_*`, `cravebox_last_machine`).

The equivalent injected script for a standard Android `WebView` (or `window.ReactNativeWebView` / JS bridge):

```js
(function () {
  function emit(authorization, appCheck) {
    var bearer = (authorization || '').replace(/^Bearer\s+/i, '');
    if (!bearer || !appCheck) return;
    if (window.SlotOneTokenBridge && window.SlotOneTokenBridge.onTokens) {
      window.SlotOneTokenBridge.onTokens(bearer, appCheck);
    }
  }
  var origFetch = window.fetch;
  window.fetch = function (input, init) {
    try {
      var headers = new Headers((init && init.headers) || (input && input.headers) || {});
      var auth = headers.get('authorization') || headers.get('Authorization');
      var ac = headers.get('x-firebase-appcheck') || headers.get('X-Firebase-AppCheck');
      if (auth && ac) emit(auth, ac);
    } catch (e) {}
    return origFetch.apply(this, arguments);
  };
  var origOpen = XMLHttpRequest.prototype.open;
  var origSet = XMLHttpRequest.prototype.setRequestHeader;
  XMLHttpRequest.prototype.open = function () {
    this.__auth = null; this.__appcheck = null;
    return origOpen.apply(this, arguments);
  };
  XMLHttpRequest.prototype.setRequestHeader = function (name, value) {
    var n = String(name).toLowerCase();
    if (n === 'authorization') this.__auth = value;
    if (n === 'x-firebase-appcheck') this.__appcheck = value;
    if (this.__auth && this.__appcheck) emit(this.__auth, this.__appcheck);
    return origSet.apply(this, arguments);
  };
})();
```

Because the WebView runs on the device and passes Google reCAPTCHA/App Check, this is
the reliable way to mint fresh tokens. Desktop headless/headful Chrome attempts hit
reCAPTCHA/App Check throttling (`403 App attestation failed`, `appcheck/initial-throttle`).

Once tokens are captured, send them to the API:

```powershell
# From the Android app (example body)
curl.exe -X POST http://<api-host>:8787/api/cravebox/tokens `
  -H "Content-Type: application/json" `
  -d "{\"idToken\":\"<bearer>\",\"appCheckToken\":\"<appcheck>\"}"

# Or per request without storing
curl.exe http://<api-host>:8787/api/cravebox/machines/mbh2/inventory `
  -H "Authorization: Bearer <bearer>" `
  -H "X-Firebase-AppCheck: <appcheck>"
```

Optional `refreshToken` (from Firebase auth `refresh_token`) enables automatic ID-token
refresh via `https://securetoken.googleapis.com/v1/token?key=<webApiKey>` once the ID
token is near expiry. App Check tokens normally last ~30 minutes and must be recaptured
from the WebView.

`tools/capture-vendekin-tokens.mjs` is an optional puppeteer-core helper that opens
vendek.in in desktop Chrome, injects the same instrumentation and prints tokens; use it
only when desktop reCAPTCHA succeeds. For production, prefer the Android WebView bridge
in [`android/CraveboxTokenBridge.kt`](../android/CraveboxTokenBridge.kt).

### RecVerse UI notes

- Cravebox screen machine chips: MBH2, MBH1, A Hostel, B Hostel, C Hostel, MLH, LH,
  LH (Stationery). Default selected machine was MBH2.
- Stock cards show `name`, `category`, `₹price`, `N left`; e.g. "Snickers Berry Whip 75"
  (Chocolate, ₹75, 10 left), "The Drill Bite - Coffee Cocoa (60)" (Snacks & Cold Drinks,
  ₹60, 7 left), "Geks Orange Juice 30" (₹30, 6 left).
- Admob/other keys are not required for the API.

## 5. Security notes

- RecVerse publishable key and Vendekin web API key are public web/mobile config keys.
- No private service-account keys or passwords are stored in this repository.
- Stored Cravebox tokens live only in `api/.data/cravebox-tokens.json` (gitignored) with
  file mode 0600.
- If you deploy this API, put it behind HTTPS; consider protecting `/api/cravebox/tokens`
  with your own auth if the deployment is public.
