import http from "node:http";

const PORT = Number(process.env.SIGNIN_PORT || 3847);

const HTML = `<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8" />
<meta name="viewport" content="width=device-width, initial-scale=1" />
<title>SlotOne · Connect Your Phone to OpenBot</title>
<style>
  :root {
    --bg: #F8FAFC; --card: #FFFFFF; --border: #E8EDF4; --ink: #0F172A;
    --muted: #64748B; --cobalt: #2563EB; --ok-bg: #ECFDF5; --ok-ink: #047857;
    --err-bg: #FEF2F2; --err-ink: #B91C1C;
  }
  * { box-sizing: border-box; }
  body {
    margin: 0; min-height: 100vh; display: flex; align-items: center; justify-content: center;
    padding: 24px 16px; background: var(--bg); color: var(--ink);
    font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, Inter, sans-serif;
  }
  .card {
    width: 100%; max-width: 460px; background: var(--card); border: 1px solid var(--border);
    border-radius: 20px; padding: 28px; box-shadow: 0 8px 30px rgba(15, 23, 42, 0.04);
  }
  .brand { display: flex; align-items: center; gap: 12px; margin-bottom: 18px; }
  .logo {
    width: 42px; height: 42px; display: grid; grid-template-columns: 1fr 1fr; gap: 4px;
    background: var(--bg); padding: 5px; border-radius: 12px; border: 1px solid var(--border);
  }
  .logo span { border-radius: 5px; display: flex; align-items: center; justify-content: center; font-weight: 800; font-size: 13px; }
  .logo span:first-child { background: var(--cobalt); color: #FFF; }
  .logo span:nth-child(2) { background: #E0E7FF; }
  .logo span:nth-child(3) { background: #D1FAE5; }
  .logo span:nth-child(4) { background: #FEF3C7; }
  h1 { margin: 0; font-size: 20px; letter-spacing: -0.02em; }
  .sub { color: var(--muted); font-size: 13.5px; margin-top: 2px; }
  p { color: var(--muted); font-size: 14px; line-height: 1.55; margin: 0 0 18px; }
  .btn {
    width: 100%; border: 0; border-radius: 12px; padding: 13px 16px;
    font-size: 15px; font-weight: 600; cursor: pointer; transition: opacity 0.15s;
  }
  .btn-blue { background: var(--cobalt); color: #FFF; }
  .btn-ink { background: var(--ink); color: #FFF; margin-top: 10px; }
  .btn:disabled { opacity: 0.6; cursor: not-allowed; }
  .box {
    display: none; margin-top: 18px; padding: 16px; border-radius: 14px;
    background: var(--ok-bg); color: var(--ok-ink); font-size: 14px;
  }
  .box.show { display: block; }
  .token-preview {
    margin-top: 10px; width: 100%; padding: 10px; border-radius: 10px;
    border: 1px solid #A7F3D0; background: #FFF; color: var(--ink);
    font-family: ui-monospace, monospace; font-size: 12px;
  }
  .err {
    display: none; margin-top: 14px; padding: 12px; border-radius: 12px;
    background: var(--err-bg); color: var(--err-ink); font-size: 13px;
  }
  .err.show { display: block; }
  .step { font-size: 13px; color: var(--muted); margin-top: 12px; }
</style>
</head>
<body>
<div class="card">
  <div class="brand">
    <div class="logo"><span>1</span><span></span><span></span><span></span></div>
    <div>
      <h1>Connect SlotOne to OpenBot</h1>
      <div class="sub">1-Click Live Android Phone Sync</div>
    </div>
  </div>
  <p>
    Sign in with the <strong>same Google account</strong> you use inside the SlotOne Android app.
    Then click <strong>Copy Sync Code</strong> and paste it into the private card in T3 Code.
  </p>
  <button id="googleBtn" class="btn btn-blue">Sign in with Google</button>

  <div id="doneBox" class="box">
    <div id="whoText"><strong>Signed in!</strong></div>
    <input id="tokenInput" class="token-preview" type="password" readonly />
    <button id="copyBtn" class="btn btn-ink">Copy Sync Code</button>
    <div id="copyHint" class="step">Then paste it into the private <strong>SlotOne Sync Code</strong> card in T3 Code.</div>
  </div>

  <div id="errBox" class="err"></div>
</div>

<script type="module">
  import { initializeApp } from "https://www.gstatic.com/firebasejs/11.6.0/firebase-app.js";
  import { getAuth, GoogleAuthProvider, signInWithPopup } from "https://www.gstatic.com/firebasejs/11.6.0/firebase-auth.js";

  const app = initializeApp({
    apiKey: "AIzaSyDQOBYgsY4JdyQN6ZiBxOfNt-aDa1yesZM",
    authDomain: "lively-rune-t4flp.firebaseapp.com",
    projectId: "lively-rune-t4flp",
    storageBucket: "lively-rune-t4flp.firebasestorage.app",
    messagingSenderId: "991698264853",
  });
  const auth = getAuth(app);
  const googleBtn = document.getElementById("googleBtn");
  const doneBox = document.getElementById("doneBox");
  const whoText = document.getElementById("whoText");
  const tokenInput = document.getElementById("tokenInput");
  const copyBtn = document.getElementById("copyBtn");
  const copyHint = document.getElementById("copyHint");
  const errBox = document.getElementById("errBox");

  let latestToken = "";

  googleBtn.addEventListener("click", async () => {
    errBox.classList.remove("show");
    googleBtn.disabled = true;
    googleBtn.textContent = "Opening Google Sign-In...";
    try {
      const provider = new GoogleAuthProvider();
      provider.setCustomParameters({ prompt: "select_account" });
      const res = await signInWithPopup(auth, provider);
      const user = res.user;
      latestToken = user.refreshToken || "";
      if (!latestToken) throw new Error("Google sign-in did not return a refresh token.");
      whoText.innerHTML = "<strong>Signed in as " + (user.email || user.displayName || user.uid) + "</strong>";
      tokenInput.value = latestToken;
      doneBox.classList.add("show");
      googleBtn.textContent = "Switch Google Account";
      try {
        await navigator.clipboard.writeText(latestToken);
        copyBtn.textContent = "Copied! Paste into T3 Code";
        copyHint.textContent = "Already copied to your clipboard — just paste into the SlotOne Sync Code card!";
      } catch {
        copyBtn.textContent = "Copy Sync Code";
      }
    } catch (e) {
      errBox.textContent = e && e.message ? e.message : String(e);
      errBox.classList.add("show");
      googleBtn.textContent = "Try Sign in with Google Again";
    } finally {
      googleBtn.disabled = false;
    }
  });

  copyBtn.addEventListener("click", async () => {
    if (!latestToken) return;
    try {
      await navigator.clipboard.writeText(latestToken);
      copyBtn.textContent = "Copied! Paste into T3 Code";
    } catch {
      tokenInput.type = "text";
      tokenInput.select();
      document.execCommand("copy");
      tokenInput.type = "password";
      copyBtn.textContent = "Copied! Paste into T3 Code";
    }
  });
</script>
</body>
</html>`;

const server = http.createServer((req, res) => {
  if (req.url === "/health") {
    res.writeHead(200, { "Content-Type": "application/json" });
    res.end(JSON.stringify({ ok: true }));
    return;
  }
  res.writeHead(200, { "Content-Type": "text/html; charset=utf-8" });
  res.end(HTML);
});

server.listen(PORT, "127.0.0.1", () => {
  console.log(`SlotOne Google Sign-In helper ready at http://localhost:${PORT}`);
});
