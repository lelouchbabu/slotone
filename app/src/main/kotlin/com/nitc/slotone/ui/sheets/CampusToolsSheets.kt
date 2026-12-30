package com.nitc.slotone.ui.sheets

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nitc.slotone.data.CampusToolsRepository
import com.nitc.slotone.model.CampusHealthResponse
import com.nitc.slotone.model.CraveboxMachine
import com.nitc.slotone.model.MessCaterer
import com.nitc.slotone.ui.components.SheetDragHandle
import com.nitc.slotone.ui.components.SheetHeaderBar
import com.nitc.slotone.ui.components.StatusPill
import com.nitc.slotone.ui.components.SurfaceCard
import com.nitc.slotone.ui.components.bounceClick
import com.nitc.slotone.ui.theme.SlotOneColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessPickerSheet(
    messCodes: List<String>,
    selectedCode: String,
    caterers: Map<String, MessCaterer>,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sortedCodes = remember(messCodes) { messCodes.sorted() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SlotOneColors.SurfaceElevated,
        scrimColor = SlotOneColors.SheetScrim,
        dragHandle = { SheetDragHandle() },
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 18.dp),
        ) {
            SheetHeaderBar(
                title = "Select mess",
                subtitle = "${sortedCodes.size} NITC hostel messes",
                onClose = onDismiss,
            )
            Spacer(Modifier.height(10.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.62f),
            ) {
                items(sortedCodes, key = { it }) { code ->
                    val selected = code.equals(selectedCode, ignoreCase = true)
                    val caterer = caterers[code]?.catererName
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelect(code)
                                onDismiss()
                            }
                            .padding(vertical = 13.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Mess $code",
                                fontSize = 15.5.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) SlotOneColors.Accent else SlotOneColors.InkPrimary,
                            )
                            if (!caterer.isNullOrBlank()) {
                                Text(
                                    text = caterer,
                                    fontSize = 12.5.sp,
                                    color = SlotOneColors.InkMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Selected",
                                tint = SlotOneColors.Accent,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    HorizontalDivider(thickness = 0.75.dp, color = SlotOneColors.Hairline)
                }
            }
        }
    }
}

/**
 * Official Vendekin WebView dialog.
 * Loads https://vendek.in/ and passively observes the page's own Firestore request headers so
 * Cravebox live stock works automatically after the first Vendekin visit.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun OfficialVendekinDialog(
    machine: CraveboxMachine,
    onCopiedVpin: (String) -> Unit,
    onTokensCaptured: (String, String) -> Unit = { _, _ -> },
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var loading by remember { mutableStateOf(true) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(SlotOneColors.Surface)
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = SlotOneColors.InkPrimary)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Vendekin Â· ${machine.displayLabel}",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = SlotOneColors.InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "vendek.in",
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Monospace,
                        color = SlotOneColors.InkMuted,
                    )
                }
                if (!machine.vpin.isNullOrBlank()) {
                    Surface(
                        modifier = Modifier.bounceClick(haptic = true, onClick = {
                            clipboard.setText(AnnotatedString(machine.vpin))
                            onCopiedVpin(machine.vpin)
                        }),
                        shape = CircleShape,
                        color = SlotOneColors.AccentSoft,
                        border = BorderStroke(0.8.dp, SlotOneColors.AccentBorder),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Text(
                                text = machine.vpin,
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = SlotOneColors.Accent,
                            )
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Copy V-Pin",
                                tint = SlotOneColors.Accent,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }
                }
                IconButton(onClick = { webViewRef?.reload() }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Reload", tint = SlotOneColors.InkSecondary)
                }
                IconButton(onClick = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://vendek.in/")))
                    }
                }) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Open in browser", tint = SlotOneColors.InkSecondary)
                }
            }

            if (loading) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().height(2.dp),
                    color = SlotOneColors.AccentButton,
                    trackColor = SlotOneColors.SurfaceMuted,
                )
            } else {
                HorizontalDivider(color = SlotOneColors.Hairline)
            }

            AndroidView(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.databaseEnabled = true
                        settings.userAgentString = settings.userAgentString.replace("; wv", "")
                        settings.loadWithOverviewMode = true
                        settings.useWideViewPort = true
                        addJavascriptInterface(VendekinTokenBridge(onTokensCaptured), "SlotOneTokenBridge")
                        val docStartSupported = runCatching {
                            WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)
                        }.getOrDefault(false)
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ): Boolean {
                                val uri = request?.url ?: return false
                                val scheme = uri.scheme?.lowercase().orEmpty()
                                if (scheme == "http" || scheme == "https") return false
                                // Allow UPI / payment intents to hand off cleanly to installed apps
                                runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                                return true
                            }

                            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                                super.onPageStarted(view, url, favicon)
                                loading = true
                                if (!docStartSupported) view?.evaluateJavascript(TOKEN_BRIDGE_JS, null)
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                loading = false
                                // Idempotent re-injection for pages loaded before document-start hooks.
                                view?.evaluateJavascript(TOKEN_BRIDGE_JS, null)
                            }
                        }
                        if (docStartSupported) {
                            runCatching {
                                WebViewCompat.addDocumentStartJavaScript(this, TOKEN_BRIDGE_JS, setOf("*"))
                            }
                        }
                        loadUrl("https://vendek.in/")
                        webViewRef = this
                    }
                },
                onRelease = { view ->
                    view.stopLoading()
                    view.destroy()
                },
            )
        }
    }
}

private class VendekinTokenBridge(
    private val onTokens: (String, String) -> Unit,
) {
    private var lastPair: String? = null

    @JavascriptInterface
    fun onTokens(idToken: String?, appCheckToken: String?) {
        val raw = idToken?.trim().orEmpty()
        val bearer = if (raw.startsWith("Bearer ", ignoreCase = true)) raw.substring(7).trim() else raw
        val appCheck = appCheckToken?.trim().orEmpty()
        if (bearer.isEmpty() || appCheck.isEmpty()) return
        val pair = "$bearer::$appCheck"
        if (pair == lastPair) return
        lastPair = pair
        onTokens(bearer, appCheck)
    }
}

private val TOKEN_BRIDGE_JS: String = """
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
