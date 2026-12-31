import { FIREBASE_CONFIG } from "./firebaseSync.js";

/**
 * Gallery-Light (#F8FAFC / #FFFFFF / #2563EB) zero-knowledge setup dashboard served at /setup.
 * Lets the user link their SlotOne Android Google account in 1 click (or paste credentials)
 * and see the exact OpenBot MCP connector URL & token.
 */
export function renderSetupHtml(params: {
  version: string;
  capabilities: {
    tools: number;
    resources: number;
    resourceTemplates: number;
    prompts: number;
  };
  status: {
    connected: boolean;
    mode: string | null;
    uid: string | null;
    email: string | null;
    displayName: string | null;
    lastError: string | null;
  };
  counts: {
    subjects: number;
    overrides: number;
    attendance: number;
    tasks: number;
    friends: number;
  };
  mcpUrl: string;
  hasBearerToken: boolean;
  setupTokenQuery: string;
}): string {
  const esc = (s: string) =>
    s
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;");

  const authBadge = params.status.connected
    ? `<span class="pill pill-ok">Connected · Live Android Sync</span>`
    : `<span class="pill pill-warn">Local Mode · Sign in to sync phone</span>`;

  const userSummary = params.status.connected
    ? `<div class="meta">Signed in as <strong>${esc(
        params.status.email || params.status.displayName || params.status.uid || "Firebase User",
      )}</strong> (${esc(params.status.mode || "")})</div>`
    : `<div class="meta">Sign in with the same Google account you use in the SlotOne Android app so OpenBot stays synced in real time.</div>`;

  return `<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8" />
<meta name="viewport" content="width=device-width, initial-scale=1" />
<title>SlotOne MCP · Connect to OpenBot</title>
<style>
  :root {
    --bg: #F8FAFC;
    --card: #FFFFFF;
    --border: #E8EDF4;
    --ink: #0F172A;
    --muted: #64748B;
    --cobalt: #2563EB;
    --ok-bg: #ECFDF5;
    --ok-ink: #047857;
    --warn-bg: #FEF3C7;
    --warn-ink: #B45309;
    --err-bg: #FEF2F2;
    --err-ink: #B91C1C;
  }
  * { box-sizing: border-box; }
  body {
    margin: 0;
    padding: 24px 16px 48px;
    background: var(--bg);
    color: var(--ink);
    font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, Inter, sans-serif;
    line-height: 1.5;
  }
  .wrap { max-width: 680px; margin: 0 auto; display: flex; flex-direction: column; gap: 16px; }
  .header { display: flex; align-items: center; gap: 12px; }
  .logo {
    width: 40px; height: 40px; display: grid; grid-template-columns: 1fr 1fr; gap: 4px;
    background: var(--card); padding: 5px; border-radius: 12px; border: 1px solid var(--border);
  }
  .logo span { border-radius: 5px; background: #DBEAFE; display: flex; align-items: center; justify-content: center; font-weight: 800; font-size: 13px; }
  .logo span:first-child { background: var(--cobalt); color: #FFF; }
  .logo span:nth-child(2) { background: #E0E7FF; }
  .logo span:nth-child(3) { background: #D1FAE5; }
  .logo span:nth-child(4) { background: #FEF3C7; }
  h1 { margin: 0; font-size: 20px; font-weight: 700; letter-spacing: -0.02em; }
  .sub { color: var(--muted); font-size: 13px; margin-top: 2px; }
  .card {
    background: var(--card); border: 1px solid var(--border); border-radius: 16px; padding: 20px;
  }
  .row { display: flex; justify-content: space-between; align-items: center; gap: 12px; flex-wrap: wrap; }
  .pill {
    display: inline-flex; align-items: center; gap: 6px; padding: 4px 10px;
    border-radius: 999px; font-size: 12px; font-weight: 600;
  }
  .pill-ok { background: var(--ok-bg); color: var(--ok-ink); }
  .pill-warn { background: var(--warn-bg); color: var(--warn-ink); }
  .meta { color: var(--muted); font-size: 14px; margin-top: 10px; }
  .stats { display: grid; grid-template-columns: repeat(auto-fit, minmax(110px, 1fr)); gap: 10px; margin-top: 14px; }
  .stat { background: var(--bg); border: 1px solid var(--border); border-radius: 12px; padding: 10px 12px; }
  .stat .num { font-size: 20px; font-weight: 700; }
  .stat .lbl { font-size: 12px; color: var(--muted); }
  .btn {
    appearance: none; border: 0; border-radius: 10px; padding: 10px 16px;
    font-size: 14px; font-weight: 600; cursor: pointer; display: inline-flex; align-items: center; gap: 8px;
  }
  .btn-primary { background: var(--ink); color: #FFF; }
  .btn-blue { background: var(--cobalt); color: #FFF; }
  .btn-ghost { background: var(--bg); color: var(--ink); border: 1px solid var(--border); }
  .btn:disabled { opacity: 0.6; cursor: not-allowed; }
  .actions { display: flex; gap: 10px; flex-wrap: wrap; margin-top: 14px; }
  code, pre {
    font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
    background: var(--bg); border: 1px solid var(--border); border-radius: 10px;
  }
  code { padding: 2px 6px; font-size: 13px; }
  pre { padding: 12px; overflow-x: auto; font-size: 12.5px; margin: 10px 0 0; }
  label { display: block; font-size: 13px; font-weight: 600; margin-top: 12px; margin-bottom: 4px; }
  input, textarea {
    width: 100%; border: 1px solid var(--border); border-radius: 10px; padding: 9px 11px;
    font-size: 13px; font-family: inherit; background: #FFF; color: var(--ink);
  }
  textarea { font-family: ui-monospace, monospace; min-height: 84px; resize: vertical; }
  .msg { margin-top: 12px; padding: 10px 12px; border-radius: 10px; font-size: 13px; display: none; }
  .msg.ok { display: block; background: var(--ok-bg); color: var(--ok-ink); }
  .msg.err { display: block; background: var(--err-bg); color: var(--err-ink); }
  details { margin-top: 14px; }
  summary { cursor: pointer; font-size: 13px; color: var(--muted); font-weight: 600; }
</style>
</head>
<body>
<div class="wrap">
  <div class="header">
    <div class="logo"><span>1</span><span></span><span></span><span></span></div>
    <div>
      <h1>SlotOne MCP Server <span class="pill pill-ok" style="margin-left:6px;vertical-align:middle">v${esc(params.version)}</span></h1>
      <div class="sub">NITC Slot System 1 · Campus Tools · ${params.capabilities.tools} Tools · ${params.capabilities.resources + params.capabilities.resourceTemplates} Resources · ${params.capabilities.prompts} Prompts</div>
    </div>
  </div>

  <div class="card">
    <div class="row">
      <strong>Phone Cloud Sync (Firebase)</strong>
      ${authBadge}
    </div>
    ${userSummary}
    ${params.status.lastError ? `<div class="msg err" style="display:block">${esc(params.status.lastError)}</div>` : ""}
    <div class="stats">
      <div class="stat"><div class="num">${params.counts.subjects}</div><div class="lbl">Courses</div></div>
      <div class="stat"><div class="num">${params.counts.attendance}</div><div class="lbl">Attendance</div></div>
      <div class="stat"><div class="num">${params.counts.overrides}</div><div class="lbl">Overrides</div></div>
      <div class="stat"><div class="num">${params.counts.tasks}</div><div class="lbl">Tasks</div></div>
      <div class="stat"><div class="num">${params.counts.friends}</div><div class="lbl">Friends</div></div>
    </div>
    <div class="actions">
      <button id="googleBtn" class="btn btn-blue">Sign in with Google</button>
      ${params.status.connected ? `<button id="syncBtn" class="btn btn-ghost">Sync Now</button><button id="disconnectBtn" class="btn btn-ghost">Disconnect</button>` : ""}
    </div>
    <div id="statusMsg" class="msg"></div>

    <details>
      <summary>Advanced: Paste Service Account JSON or Firebase Refresh Token</summary>
      <label for="saJson">Firebase Service Account JSON (optional)</label>
      <textarea id="saJson" placeholder='{"type":"service_account","client_email":"...","private_key":"-----BEGIN PRIVATE KEY-----..."}'></textarea>
      <label for="saUid">SlotOne User UID (optional — auto-detected if single user)</label>
      <input id="saUid" placeholder="Leave blank to auto-detect" />
      <div class="actions">
        <button id="saveSaBtn" class="btn btn-primary">Save Service Account</button>
      </div>
    </details>
  </div>

  <div class="card">
    <div class="row">
      <strong>OpenBot MCP Endpoint</strong>
      <span class="pill pill-ok">Streamable HTTP · /mcp</span>
    </div>
    <div class="meta">
      In OpenBot, add this URL under <strong>Plugins / Connectors → Custom MCP</strong>${params.hasBearerToken ? " with your configured Bearer token" : ""}:
    </div>
    <pre>${esc(params.mcpUrl)}</pre>
  </div>
</div>

<script type="module">
  import { initializeApp } from "https://www.gstatic.com/firebasejs/11.6.0/firebase-app.js";
  import { getAuth, GoogleAuthProvider, signInWithPopup } from "https://www.gstatic.com/firebasejs/11.6.0/firebase-auth.js";

  const setupQuery = ${JSON.stringify(params.setupTokenQuery)};
  const msgEl = document.getElementById("statusMsg");
  function showMsg(text, ok) {
    msgEl.textContent = text;
    msgEl.className = "msg " + (ok ? "ok" : "err");
  }

  const firebaseApp = initializeApp({
    apiKey: ${JSON.stringify(FIREBASE_CONFIG.apiKey)},
    authDomain: ${JSON.stringify(FIREBASE_CONFIG.authDomain)},
    projectId: ${JSON.stringify(FIREBASE_CONFIG.projectId)},
    storageBucket: ${JSON.stringify(FIREBASE_CONFIG.storageBucket)},
    messagingSenderId: ${JSON.stringify(FIREBASE_CONFIG.messagingSenderId)},
  });
  const auth = getAuth(firebaseApp);

  document.getElementById("googleBtn")?.addEventListener("click", async () => {
    try {
      const provider = new GoogleAuthProvider();
      const result = await signInWithPopup(auth, provider);
      const user = result.user;
      const res = await fetch("/setup/auth-token" + setupQuery, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          refreshToken: user.refreshToken,
          uid: user.uid,
          email: user.email || "",
          displayName: user.displayName || "",
        }),
      });
      const data = await res.json();
      if (!res.ok) throw new Error(data.error || "Failed saving token");
      showMsg("Connected! Syncing your SlotOne data now...", true);
      setTimeout(() => location.reload(), 900);
    } catch (err) {
      showMsg(
        (err && err.message ? err.message : String(err)) +
        " — If opened over a public IP/domain not authorized in Firebase Console, open via localhost SSH tunnel or paste a Service Account JSON below.",
        false
      );
    }
  });

  document.getElementById("syncBtn")?.addEventListener("click", async () => {
    const res = await fetch("/setup/sync" + setupQuery, { method: "POST" });
    const data = await res.json();
    if (!res.ok) showMsg(data.error || "Sync failed", false);
    else {
      showMsg("Synced successfully!", true);
      setTimeout(() => location.reload(), 600);
    }
  });

  document.getElementById("disconnectBtn")?.addEventListener("click", async () => {
    await fetch("/setup/disconnect" + setupQuery, { method: "POST" });
    location.reload();
  });

  document.getElementById("saveSaBtn")?.addEventListener("click", async () => {
    try {
      const raw = document.getElementById("saJson").value.trim();
      const uid = document.getElementById("saUid").value.trim();
      const serviceAccount = JSON.parse(raw);
      const res = await fetch("/setup/service-account" + setupQuery, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ serviceAccount, uid }),
      });
      const data = await res.json();
      if (!res.ok) throw new Error(data.error || "Failed saving service account");
      showMsg("Service account connected! Syncing...", true);
      setTimeout(() => location.reload(), 800);
    } catch (err) {
      showMsg(err && err.message ? err.message : String(err), false);
    }
  });
</script>
</body>
</html>`;
}
