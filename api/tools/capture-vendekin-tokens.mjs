#!/usr/bin/env node
/**
 * Optional desktop helper to capture Vendekin Firebase ID token + App Check token
 * from vendek.in in Chrome using puppeteer-core.
 *
 *   npm i -D puppeteer-core        # optional; not required by the API server
 *   node tools/capture-vendekin-tokens.mjs [--url https://vendek.in] [--post http://localhost:8787]
 *
 * IMPORTANT: Desktop Chrome can hit reCAPTCHA/App Check throttling
 * ("App attestation failed" / appcheck/initial-throttle). If tokens do not appear,
 * use the Android WebView bridge in android/CraveboxTokenBridge.kt instead and
 * POST the captured tokens to /api/cravebox/tokens.
 */
import process from "node:process";

const args = process.argv.slice(2);
function arg(name, fallback) {
  const idx = args.indexOf(name);
  return idx >= 0 && args[idx + 1] ? args[idx + 1] : fallback;
}

const startUrl = arg("--url", "https://vendek.in");
const postUrl = arg("--post", process.env.API_BASE_URL ?? "");
const chromePath = arg(
  "--chrome",
  process.env.CHROME_PATH ?? "C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe",
);
const headless = !args.includes("--headed");

let puppeteer;
try {
  puppeteer = (await import("puppeteer-core")).default;
} catch {
  console.error("puppeteer-core is not installed. Run: npm i -D puppeteer-core");
  process.exit(1);
}

const injectScript = `(() => {
  if (window.__slotOneTokenCaptureInstalled) return;
  window.__slotOneTokenCaptureInstalled = true;
  let last = "";
  function emit(authorization, appCheck) {
    const bearer = (authorization || "").replace(/^Bearer\\s+/i, "").trim();
    const ac = (appCheck || "").trim();
    if (!bearer || !ac) return;
    const key = bearer + "::" + ac;
    if (key === last) return;
    last = key;
    window.__slotOneTokens = { idToken: bearer, appCheckToken: ac };
  }
  const origFetch = window.fetch;
  window.fetch = function (input, init) {
    try {
      const headers = new Headers((init && init.headers) || (input && input.headers) || {});
      const auth = headers.get("authorization");
      const ac = headers.get("x-firebase-appcheck");
      if (auth && ac) emit(auth, ac);
    } catch (e) {}
    return origFetch.apply(this, arguments);
  };
  const origOpen = XMLHttpRequest.prototype.open;
  const origSet = XMLHttpRequest.prototype.setRequestHeader;
  XMLHttpRequest.prototype.open = function () { this.__auth = null; this.__appcheck = null; return origOpen.apply(this, arguments); };
  XMLHttpRequest.prototype.setRequestHeader = function (name, value) {
    const n = String(name).toLowerCase();
    if (n === "authorization") this.__auth = value;
    if (n === "x-firebase-appcheck") this.__appcheck = value;
    if (this.__auth && this.__appcheck) emit(this.__auth, this.__appcheck);
    return origSet.apply(this, arguments);
  };
})();`;

const browser = await puppeteer.launch({
  executablePath: chromePath,
  headless,
  userDataDir: arg("--profile", undefined),
  args: ["--no-sandbox", "--disable-blink-features=AutomationControlled"],
  defaultViewport: { width: 430, height: 900 },
});

try {
  const page = await browser.newPage();
  await page.evaluateOnNewDocument(injectScript);
  page.on("console", (msg) => {
    const text = msg.text();
    if (/error|failed|throttle/i.test(text)) console.error("[page]", text.slice(0, 200));
  });
  await page.goto(startUrl, { waitUntil: "domcontentloaded", timeout: 60_000 });
  console.log(`Opened ${startUrl}. Complete login / machine selection in the browser window...`);

  const deadline = Date.now() + Number(arg("--timeout", "180")) * 1000;
  let tokens = null;
  while (Date.now() < deadline) {
    tokens = await page.evaluate(() => window.__slotOneTokens ?? null);
    if (tokens) break;
    await new Promise((r) => setTimeout(r, 1000));
  }
  if (!tokens) {
    console.error("No Firestore Authorization + X-Firebase-AppCheck headers observed before timeout.");
    console.error("Tip: open a machine (V-Pin 124071) and wait for stock to load, or use the Android WebView bridge.");
    process.exitCode = 2;
  } else {
    console.log("Captured tokens. idToken length:", tokens.idToken.length, "appCheck length:", tokens.appCheckToken.length);
    if (postUrl) {
      const res = await fetch(`${postUrl.replace(/\/+$/, "")}/api/cravebox/tokens`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ ...tokens, source: "puppeteer-capture" }),
      });
      console.log("POST /api/cravebox/tokens ->", res.status, await res.text());
    } else {
      console.log(JSON.stringify(tokens, null, 2));
    }
  }
} finally {
  await browser.close();
}
