package com.nitc.slotone.data

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import com.nitc.slotone.engine.CampusToolsEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlin.coroutines.resume

/** Short-lived reader for one public Vendekin storefront. No native JS interface or checkout. */
internal object CraveboxStorefront {
    @SuppressLint("SetJavaScriptEnabled")
    suspend fun menu(context: Context, pin: String): String? = withContext(Dispatchers.Main.immediate) {
        val url = CampusToolsEngine.machineUrl(pin) ?: return@withContext null
        val hasBle = context.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)
        val reader = WebView(context.applicationContext)
        var failed = false
        var rendererGone = false
        try {
            reader.settings.apply {
                allowContentAccess = false
                allowFileAccess = false
                javaScriptEnabled = true
                domStorageEnabled = true
                setSupportMultipleWindows(false)
                blockNetworkImage = true
            }
            reader.webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                    request.isForMainFrame && request.url.toString() != url

                override fun onPageStarted(view: WebView, target: String?, favicon: android.graphics.Bitmap?) {
                    if (target == url) view.evaluateJavascript(devicePolicy(hasBle), null)
                }

                override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                    if (request.isForMainFrame) failed = true
                }

                override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                    rendererGone = true
                    failed = true
                    return true
                }
            }
            reader.loadUrl(url)
            val script = readMenu(pin)
            withTimeoutOrNull(40_000) {
                var result: String? = null
                while (!failed && result == null) {
                    delay(750)
                    if (failed || reader.url != url) continue
                    val response = suspendCancellableCoroutine<String?> { continuation ->
                        reader.evaluateJavascript(script) { if (continuation.isActive) continuation.resume(it) }
                    }
                    if (response.isNullOrBlank() || response == "null") continue
                    result = Json.decodeFromString<String>(response)
                }
                result?.takeIf { it.isNotEmpty() }
            }
        } finally {
            if (!rendererGone) reader.stopLoading()
            reader.destroy()
        }
    }

    // WebView lacks the browser Bluetooth API. Report Android's actual BLE capability
    // but never scan, pair, or expose devices to a stock lookup.
    private fun devicePolicy(hasBle: Boolean) = """
        if (location.origin === 'https://vendek.in' && !navigator.bluetooth) {
            const hardware = new EventTarget();
            hardware.getAvailability = async () => $hasBle;
            hardware.getDevices = async () => [];
            hardware.requestDevice = async () => {
                throw new DOMException('Pairing unavailable in catalog mode', 'NotAllowedError');
            };
            Object.defineProperty(navigator, 'bluetooth', { value: hardware });
        }
    """.trimIndent()

    // Only move through the public welcome and machine selection screens. Require
    // both the URL and the six displayed digits to agree before reading any rows.
    private fun readMenu(pin: String) = """
        (() => {
            if (location.href !== 'https://vendek.in/?qrcode=$pin' || !document.body) return null;
            const text = document.body.innerText;
            if (window.slotOneSelected === '$pin') {
                if (/^\d+ Products?\s/i.test(text)) return text.slice(0, 65536);
                if (text.includes('Use the app for this machine')) return '';
                return null;
            }
            const buttons = [...document.querySelectorAll('button')];
            const welcome = buttons.find(b => b.innerText === 'GET STARTED');
            if (welcome && text.includes('Quick & Easy Ordering')) {
                welcome.click();
                return null;
            }
            const next = buttons.find(b => b.innerText === 'Proceed' && !b.disabled);
            if (next && text.includes('Select a Machine') &&
                text.split('Proceed')[0].replace(/\s/g, '').endsWith('$pin')) {
                window.slotOneSelected = '$pin';
                next.click();
            }
            return null;
        })()
    """.trimIndent()
}
