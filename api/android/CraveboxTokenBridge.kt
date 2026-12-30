package com.nitc.slotone

import android.annotation.SuppressLint
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import org.json.JSONObject

/**
 * Drop-in Android WebView helper for capturing Vendekin Firebase tokens used by
 * Cravebox live stock (same technique as RecVerse's WebView bridge).
 *
 * Usage:
 *   1. Add a WebView (or reuse a hidden one) and call `bind(webView)`.
 *   2. Load `https://vendek.in` (or the machine URL) so the web app authenticates and
 *      mints a Firebase ID token + App Check token while calling Firestore.
 *   3. `onTokens(idToken, appCheckToken)` fires whenever a Firestore request is observed.
 *   4. Forward the pair to your API:
 *        POST {API_BASE}/api/cravebox/tokens
 *        Content-Type: application/json
 *        {"idToken":"...","appCheckToken":"..."}
 *      or pass them directly as headers on inventory requests:
 *        Authorization: Bearer <idToken>
 *        X-Firebase-AppCheck: <appCheckToken>
 *
 * Tokens are session-bound (App Check ~30 min, ID token ~1 h). Keep the WebView alive or
 * periodically reload it, and POST fresh tokens when the API returns 401/403.
 *
 * No API keys or secrets are needed in the app: only the public API base URL.
 */
class CraveboxTokenBridge(
    private val onTokens: (idToken: String, appCheckToken: String) -> Unit,
) {
    private var lastPair: String? = null

    @SuppressLint("SetJavaScriptEnabled")
    fun bind(webView: WebView) {
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            userAgentString = userAgentString.replace("; wv", "")
        }
        webView.webViewClient = WebViewClient()
        webView.addJavascriptInterface(Bridge(), "SlotOneTokenBridge")
        webView.evaluateJavascript(INJECT_JS, null)
    }

    /** Call again after page loads; safe to run multiple times. */
    fun inject(webView: WebView) {
        webView.evaluateJavascript(INJECT_JS, null)
    }

    private inner class Bridge {
        @JavascriptInterface
        fun onTokens(idToken: String?, appCheckToken: String?) {
            val bearer = idToken?.removePrefix("Bearer ")?.trim().orEmpty()
            val appCheck = appCheckToken?.trim().orEmpty()
            if (bearer.isEmpty() || appCheck.isEmpty()) return
            val key = "$bearer::$appCheck"
            if (key == lastPair) return
            lastPair = key
            onTokens(bearer, appCheck)
        }
    }

    companion object {
        /**
         * Mirrors RecVerse's instrumentation of fetch/XHR to firestore.googleapis.com.
         * Emits the Authorization and X-Firebase-AppCheck headers as soon as both appear.
         */
        val INJECT_JS: String = """
            (function () {
              if (window.__slotOneTokenBridgeInstalled) return;
              window.__slotOneTokenBridgeInstalled = true;
              function emit(authorization, appCheck) {
                var bearer = (authorization || '').replace(/^Bearer\s+/i, '').trim();
                var ac = (appCheck || '').trim();
                if (!bearer || !ac) return;
                try {
                  if (window.SlotOneTokenBridge && window.SlotOneTokenBridge.onTokens) {
                    window.SlotOneTokenBridge.onTokens(bearer, ac);
                  }
                } catch (e) {}
              }
              var origFetch = window.fetch;
              window.fetch = function (input, init) {
                try {
                  var headers = new Headers((init && init.headers) || (input && input.headers) || {});
                  var auth = headers.get('authorization');
                  var ac = headers.get('x-firebase-appcheck');
                  if (auth && ac) emit(auth, ac);
                } catch (e) {}
                return origFetch.apply(this, arguments);
              };
              var origOpen = XMLHttpRequest.prototype.open;
              var origSet = XMLHttpRequest.prototype.setRequestHeader;
              XMLHttpRequest.prototype.open = function () {
                this.__slotOneAuth = null;
                this.__slotOneAppCheck = null;
                return origOpen.apply(this, arguments);
              };
              XMLHttpRequest.prototype.setRequestHeader = function (name, value) {
                var n = String(name).toLowerCase();
                if (n === 'authorization') this.__slotOneAuth = value;
                if (n === 'x-firebase-appcheck') this.__slotOneAppCheck = value;
                if (this.__slotOneAuth && this.__slotOneAppCheck) emit(this.__slotOneAuth, this.__slotOneAppCheck);
                return origSet.apply(this, arguments);
              };
            })();
        """.trimIndent()

        /** Helper to POST captured tokens to the standalone API. Call off the main thread. */
        fun uploadTokens(apiBaseUrl: String, idToken: String, appCheckToken: String): Int {
            val url = java.net.URL("${apiBaseUrl.trimEnd('/')}/api/cravebox/tokens")
            val conn = url.openConnection() as java.net.HttpURLConnection
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            val body = JSONObject()
                .put("idToken", idToken)
                .put("appCheckToken", appCheckToken)
                .put("source", "android-webview")
                .toString()
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            return try {
                conn.responseCode
            } finally {
                conn.disconnect()
            }
        }
    }
}
