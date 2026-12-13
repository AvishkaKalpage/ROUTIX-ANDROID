package com.routix.app

import android.app.Activity
import android.graphics.Bitmap
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebChromeClient
import android.webkit.JavascriptInterface
import android.webkit.WebStorage
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import android.net.Uri
import java.io.ByteArrayInputStream

/**
 * Router login is displayed in an app-owned WebView so its session can later
 * be inspected without exporting credentials or cookies. Navigation and
 * subresource requests are restricted to the detected private gateway host.
 */
class RouterAdminActivity : Activity() {
    companion object {
        const val EXTRA_GATEWAY_URL = "com.routix.app.ROUTER_GATEWAY_URL"
        const val EXTRA_CONNECTED_DEVICES_JSON = "com.routix.app.CONNECTED_DEVICES_JSON"
        const val EXTRA_ROUTER_SIGNAL_JSON = "com.routix.app.ROUTER_SIGNAL_JSON"
    }

    private lateinit var status: TextView
    private lateinit var inspectButton: Button
    private lateinit var devicesButton: Button
    private lateinit var signalButton: Button
    private lateinit var sendSignalButton: Button
    private lateinit var liveDashboardButton: Button
    private lateinit var nativeDashboardButton: Button
    private lateinit var liveSignalText: TextView
    private lateinit var rootLayout: LinearLayout
    private lateinit var webView: WebView
    private val signalRefreshHandler = Handler(Looper.getMainLooper())
    private var autoRefreshActive = false
    private var openNativeDashboardWhenLiveReady = false
    private var latestSignalJson: String? = null
    private var gatewayHost: String = ""
    private var pageLoaded = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        RouterSignalStore.setLiveActive(false)
        val startUrl = intent.getStringExtra(EXTRA_GATEWAY_URL)
        val parsed = startUrl?.let(Uri::parse)
        val host = parsed?.host
        if (parsed == null || parsed.scheme != "http" || host.isNullOrBlank() ||
            routerAdminUrl(host) != startUrl
        ) {
            finish()
            return
        }
        gatewayHost = host

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16, 16, 16, 8)
            setBackgroundColor(android.graphics.Color.rgb(9, 13, 20))
            setOnApplyWindowInsetsListener { view, insets ->
                view.setPadding(16, 16 + insets.systemWindowInsetTop, 16, 8 + insets.systemWindowInsetBottom)
                insets
            }
        }
        rootLayout = root
        val heading = TextView(this).apply {
            text = "ROUTIX  /  ROUTER LOGIN"
            textSize = 17f
            setTextColor(android.graphics.Color.WHITE)
            setPadding(0, 4, 0, 10)
        }
        status = TextView(this).apply {
            text = "Connecting to the local router…"
            textSize = 12f
            setTextColor(android.graphics.Color.LTGRAY)
            setPadding(0, 0, 0, 8)
        }
        val progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
        devicesButton = Button(this).apply {
            text = "Load devices into dashboard"
            isEnabled = false
            setOnClickListener { readVisibleConnectedDevices() }
        }
        signalButton = Button(this).apply {
            text = "Start live signal refresh"
            isEnabled = false
            setOnClickListener { toggleSignalAutoRefresh() }
        }
        sendSignalButton = Button(this).apply {
            text = "Open live dashboard"
            isEnabled = false
            setOnClickListener { sendLatestSignalToDashboard() }
        }
        liveDashboardButton = Button(this).apply {
            text = "Back to router page"
            setOnClickListener { showRouterPage() }
        }
        nativeDashboardButton = Button(this).apply {
            text = "Open Home Dashboard (Live)"
            isEnabled = false
            visibility = android.view.View.GONE
            setOnClickListener {
                val dashboardIntent = android.content.Intent(this@RouterAdminActivity, MainActivity::class.java).apply {
                    addFlags(android.content.Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
                }
                startActivity(dashboardIntent)
            }
        }
        liveSignalText = TextView(this).apply {
            text = "Waiting for live router signal…"
            textSize = 16f
            setTextColor(android.graphics.Color.WHITE)
            setPadding(16, 24, 16, 24)
        }
        inspectButton = Button(this).apply {
            text = "Inspect page structure (read-only)"
            isEnabled = false
            setOnClickListener { inspectPageStructure() }
        }
        inspectButton.visibility = if (applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0) android.view.View.VISIBLE else android.view.View.GONE
        root.addView(heading)
        root.addView(status)
        root.addView(progress, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 6))
        root.addView(devicesButton)
        root.addView(signalButton)
        root.addView(sendSignalButton)
        root.addView(nativeDashboardButton)
        root.addView(inspectButton)
        root.addView(liveSignalText, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(liveDashboardButton)
        liveSignalText.visibility = android.view.View.GONE
        liveDashboardButton.visibility = android.view.View.GONE

        webView = WebView(this)
        webView.settings.javaScriptEnabled = true
        webView.settings.domStorageEnabled = true
        webView.settings.allowFileAccess = false
        webView.settings.allowContentAccess = false
        webView.settings.javaScriptCanOpenWindowsAutomatically = false
        webView.settings.setSupportMultipleWindows(false)
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, false)
        webView.webChromeClient = WebChromeClient()
        webView.addJavascriptInterface(InspectionBridge(), "RoutixBridge")
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                return !isAllowedRouterUrl(request.url)
            }

            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                return if (isAllowedRouterUrl(request.url)) null else blockedResponse()
            }

            override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                pageLoaded = false
                inspectButton.isEnabled = false
                status.text = "Loading local router page…"
            }

            override fun onPageFinished(view: WebView, url: String) {
                pageLoaded = isAllowedRouterUrl(Uri.parse(url))
                if (pageLoaded && applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0) installRequestMonitor()
                status.text = if (pageLoaded) {
                    "Connected to local router • Login stays inside ROUTIX"
                } else {
                    "Navigation blocked: this page is outside the detected router."
                }
                inspectButton.isEnabled = pageLoaded && applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0
                devicesButton.isEnabled = pageLoaded
                signalButton.isEnabled = pageLoaded
            }

            override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: android.net.http.SslError) {
                handler.cancel()
                status.text = "Secure connection certificate error. Connection was stopped."
            }
        }
        root.addView(webView, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(root)
        webView.loadUrl(startUrl)
    }

    private fun isAllowedRouterUrl(uri: Uri): Boolean {
        val schemeOk = uri.scheme == "http" || uri.scheme == "https"
        return schemeOk && uri.host.equals(gatewayHost, ignoreCase = true) && uri.userInfo == null
    }

    private fun blockedResponse() = WebResourceResponse(
        "text/plain",
        "utf-8",
        403,
        "Blocked by ROUTIX: router-local content only",
        mapOf("Cache-Control" to "no-store"),
        ByteArrayInputStream(ByteArray(0))
    )

    private inner class InspectionBridge {
        @JavascriptInterface
        fun onInspectionResult(data: String) {
            runOnUiThread {
                inspectButton.isEnabled = pageLoaded
                status.text = "Read-only route scan complete."
                Toast.makeText(this@RouterAdminActivity, "Router routes inspected", Toast.LENGTH_SHORT).show()
                showInspection(data)
            }
        }

        @JavascriptInterface
        fun onInspectionError(message: String) {
            runOnUiThread {
                inspectButton.isEnabled = pageLoaded
                devicesButton.isEnabled = pageLoaded
                status.text = "Inspector error: $message"
                showInspection("""{"error": "$message"}""")
            }
        }

        @JavascriptInterface
        fun onRouterSignalResult(data: String) {
            runOnUiThread {
                val safePayload = try {
                    org.json.JSONArray(data).let { array ->
                        if (array.length() > 16) "[]" else array.toString()
                    }
                } catch (_: Exception) { "[]" }
                latestSignalJson = safePayload.takeIf { it != "[]" }
                if (latestSignalJson != null) RouterSignalStore.update(latestSignalJson!!)
                sendSignalButton.isEnabled = latestSignalJson != null
                nativeDashboardButton.isEnabled = latestSignalJson != null
                if (latestSignalJson != null) nativeDashboardButton.visibility = android.view.View.VISIBLE
                signalButton.isEnabled = pageLoaded
                if (latestSignalJson != null && liveSignalText.visibility == android.view.View.VISIBLE) {
                    liveSignalText.text = parseRouterSignalForLiveView(latestSignalJson!!)
                }
                if (latestSignalJson != null && openNativeDashboardWhenLiveReady) {
                    openNativeDashboardWhenLiveReady = false
                    val dashboardIntent = android.content.Intent(this@RouterAdminActivity, MainActivity::class.java).apply {
                        addFlags(android.content.Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
                    }
                    startActivity(dashboardIntent)
                }
                status.text = if (latestSignalJson != null) {
                    "Live signal updated • latest values ready to send."
                } else {
                    "No signal labels found on this page. Open the router's Home / Network Status page."
                }
            }
        }

        @JavascriptInterface
        fun onConnectedDevicesResult(data: String) {
            runOnUiThread {
                val safePayload = try {
                    org.json.JSONArray(data).let { array ->
                        if (array.length() > 64) "[]" else array.toString()
                    }
                } catch (_: Exception) { "[]" }
                setResult(
                    Activity.RESULT_OK,
                    android.content.Intent().putExtra(EXTRA_CONNECTED_DEVICES_JSON, safePayload)
                )
                status.text = "Connected devices sent to ROUTIX dashboard."
                finish()
            }
        }
    }

    private fun toggleSignalAutoRefresh() {
        if (autoRefreshActive) {
            autoRefreshActive = false
            RouterSignalStore.setLiveActive(false)
            signalRefreshHandler.removeCallbacks(signalRefreshRunnable)
            signalButton.text = "Start live signal refresh"
            status.text = "Live signal refresh paused."
            return
        }
        if (!pageLoaded) return
        autoRefreshActive = true
        RouterSignalStore.setLiveActive(true)
        openNativeDashboardWhenLiveReady = false
        signalButton.text = "Stop live signal refresh"
        status.text = "Live signal started • Home Dashboard is opening."
        readVisibleRouterSignal()
        signalRefreshHandler.postDelayed(signalRefreshRunnable, 5000L)
        // Return to the existing native dashboard immediately. The authenticated
        // router WebView stays underneath and continues pushing readings to its state.
        val dashboardIntent = android.content.Intent(this, MainActivity::class.java).apply {
            addFlags(android.content.Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
        }
        startActivity(dashboardIntent)
    }

    private val signalRefreshRunnable = object : Runnable {
        override fun run() {
            if (!autoRefreshActive || !pageLoaded || isFinishing) return
            readVisibleRouterSignal()
            signalRefreshHandler.postDelayed(this, 5000L)
        }
    }

    // Keep the authenticated router WebView alive behind this live view so the
    // five-second reader can continue updating the values on screen.
    private fun sendLatestSignalToDashboard() {
        if (latestSignalJson == null) return
        webView.visibility = android.view.View.INVISIBLE
        devicesButton.visibility = android.view.View.GONE
        signalButton.visibility = android.view.View.GONE
        sendSignalButton.visibility = android.view.View.GONE
        nativeDashboardButton.visibility = android.view.View.GONE
        inspectButton.visibility = android.view.View.GONE
        status.visibility = android.view.View.GONE
        liveSignalText.visibility = android.view.View.VISIBLE
        liveDashboardButton.visibility = android.view.View.VISIBLE
        liveSignalText.text = parseRouterSignalForLiveView(latestSignalJson!!)
        status.text = "Live dashboard active. Router values refresh every 5 seconds."
        // Keep the router page and polling loop alive; do not finish this Activity.
    }

    private fun showRouterPage() {
        webView.visibility = android.view.View.VISIBLE
        devicesButton.visibility = android.view.View.VISIBLE
        signalButton.visibility = android.view.View.VISIBLE
        sendSignalButton.visibility = android.view.View.VISIBLE
        nativeDashboardButton.visibility = if (latestSignalJson != null) android.view.View.VISIBLE else android.view.View.GONE
        inspectButton.visibility = android.view.View.VISIBLE
        status.visibility = android.view.View.VISIBLE
        liveSignalText.visibility = android.view.View.GONE
        liveDashboardButton.visibility = android.view.View.GONE
    }

    private fun parseRouterSignalForLiveView(payload: String): String {
        return try {
            val array = org.json.JSONArray(payload)
            (0 until minOf(array.length(), 16)).map { array.optString(it) }
                .filter { it.isNotBlank() }.joinToString("\\n\\n")
                .ifBlank { "No signal values detected. Return to the router page and select Home / Network Status." }
        } catch (_: Exception) { "Signal data unavailable." }
    }

    // Reads only visible status labels/text from the current router page.
    // It never reads form values, cookies, storage, headers, or credentials.
    private fun readVisibleRouterSignal() {
        if (!pageLoaded) return
        signalButton.isEnabled = false
        status.text = "Reading visible router signal status…"
        val script = """
            (function() {
              try {
                const visible = el => !!(el && el.getClientRects().length &&
                  getComputedStyle(el).display !== 'none' &&
                  getComputedStyle(el).visibility !== 'hidden');
                const bodyText = (document.body && document.body.innerText) || '';
                const lines = bodyText.split(/\n+/).map(x => x.trim()).filter(Boolean);
                const pattern = /signal|rssi|rsrp|rsrq|sinr|rscp|ecio|network\s*type|network\s*mode|cell\s*id|pci|earfcn|band|4g|lte|3g|2g|operator|frequency/i;
                const matches = [];
                for (let i = 0; i < lines.length; i++) {
                  if (pattern.test(lines[i])) {
                    matches.push(lines[i].slice(0, 180));
                    if (i + 1 < lines.length && lines[i + 1].length < 100) matches.push(lines[i + 1].slice(0, 120));
                  }
                }
                const tableRows = Array.from(document.querySelectorAll('table tr,[role=\"row\"]'))
                  .filter(visible).slice(0, 80).map(row =>
                    Array.from(row.querySelectorAll('th,td,[role=\"gridcell\"],[role=\"columnheader\"]'))
                      .map(cell => (cell.innerText || cell.textContent || '').trim())
                      .filter(Boolean).join(': ')
                  ).filter(line => pattern.test(line));
                const result = Array.from(new Set(matches.concat(tableRows))).slice(0, 16);
                window.RoutixBridge.onRouterSignalResult(JSON.stringify(result));
              } catch (_) {
                window.RoutixBridge.onRouterSignalResult('[]');
              }
            })();
        """.trimIndent()
        webView.evaluateJavascript(script, null)
    }

    private fun installRequestMonitor() {
        // Same-origin request metadata only; never record headers, cookies,
        // response bodies, passwords, CSRF values, or authentication tokens.
        val monitor = """
            (function() {
              if (window.__routixMonitorInstalled) return;
              window.__routixMonitorInstalled = true;
              window.__routixCapturedRequests = [];
              const safeKeys = new Set(['cmd', 'goformId', 'isTest', 'page', 'limit', 'offset']);
              const secretKey = /pass|pwd|cookie|token|csrf|auth|session|key|secret/i;
              function record(method, url, body) {
                try {
                  const u = new URL(url, location.href);
                  if (u.origin !== location.origin || window.__routixCapturedRequests.length >= 100) return;
                  const item = {method: String(method || 'GET').toUpperCase(), path: u.pathname, fields: [], hints: {}};
                  // Router firmware sends many read-only commands as GET query parameters.
                  // Capture only an explicit allowlist; never store arbitrary query values.
                  for (const [k, v] of u.searchParams.entries()) {
                    if (safeKeys.has(k) && !secretKey.test(k)) {
                      item.fields.push(k);
                      if (k === 'cmd' || k === 'goformId') item.hints[k] = String(v).slice(0, 100);
                    }
                  }
                  let params = new URLSearchParams();
                  if (typeof body === 'string') {
                    try {
                      const parsed = JSON.parse(body);
                      if (parsed && typeof parsed === 'object') {
                        Object.keys(parsed).forEach(k => {
                          if (safeKeys.has(k) && !secretKey.test(k)) {
                            item.fields.push(k);
                            if (k === 'cmd' || k === 'goformId') item.hints[k] = String(parsed[k]).slice(0, 100);
                          }
                        });
                      }
                    } catch (_) { params = new URLSearchParams(body); }
                  } else if (body instanceof URLSearchParams) {
                    params = body;
                  } else if (body instanceof FormData) {
                    for (const [k] of body.entries()) {
                      if (safeKeys.has(k) && !secretKey.test(k)) item.fields.push(k);
                    }
                  }
                  for (const [k, v] of params.entries()) {
                    if (safeKeys.has(k) && !secretKey.test(k)) {
                      item.fields.push(k);
                      if (k === 'cmd' || k === 'goformId') item.hints[k] = String(v).slice(0, 100);
                    }
                  }
                  item.fields = Array.from(new Set(item.fields)).slice(0, 20);
                  window.__routixCapturedRequests.push(item);
                } catch (_) {}
              }
              const originalFetch = window.fetch;
              if (originalFetch) {
                window.fetch = function(input, init) {
                  const url = input && input.url ? input.url : input;
                  record((init && init.method) || (input && input.method) || 'GET', url, init && init.body);
                  return originalFetch.apply(this, arguments);
                };
              }
              const originalOpen = XMLHttpRequest.prototype.open;
              const originalSend = XMLHttpRequest.prototype.send;
              XMLHttpRequest.prototype.open = function(method, url) {
                this.__routixMethod = method;
                this.__routixUrl = url;
                return originalOpen.apply(this, arguments);
              };
              XMLHttpRequest.prototype.send = function(body) {
                record(this.__routixMethod, this.__routixUrl, body);
                return originalSend.apply(this, arguments);
              };
            })();
        """.trimIndent()
        webView.evaluateJavascript(monitor, null)
    }


    // Reads only the already-rendered Connected Devices table from the
    // authenticated router WebView. No credentials or session data are read.
    private fun readVisibleConnectedDevices() {
        if (!pageLoaded) return
        devicesButton.isEnabled = false
        status.text = "Reading visible connected-device list…"
        val script = """
            (function() {
              try {
                const visible = el => !!(el && el.getClientRects().length &&
                  getComputedStyle(el).display !== 'none' &&
                  getComputedStyle(el).visibility !== 'hidden');
                const tables = Array.from(document.querySelectorAll('table')).filter(visible);
                const devices = [];
                for (const table of tables) {
                  const rows = Array.from(table.querySelectorAll('tr')).filter(visible);
                  if (!rows.length) continue;
                  const headers = Array.from(rows[0].querySelectorAll('th,td'))
                    .map(c => (c.innerText || c.textContent || '').trim().toLowerCase());
                  const hostIndex = headers.findIndex(x => x.includes('host name'));
                  const ipIndex = headers.findIndex(x => x.includes('ip address'));
                  const macIndex = headers.findIndex(x => x.includes('mac address'));
                  const ssidIndex = headers.findIndex(x => x === 'ssid');
                  if (hostIndex < 0 || ipIndex < 0 || macIndex < 0) continue;
                  for (const row of rows.slice(1)) {
                    const cells = Array.from(row.querySelectorAll('td,th'))
                      .map(c => (c.innerText || c.textContent || '').trim());
                    const host = cells[hostIndex] || 'Unknown device';
                    const ip = cells[ipIndex] || '';
                    const mac = cells[macIndex] || '';
                    const ssid = ssidIndex >= 0 ? (cells[ssidIndex] || '') : '';
                    if (ip || mac || (host && host !== 'No data')) devices.push({host, ip, mac, ssid});
                  }
                }
                window.RoutixBridge.onConnectedDevicesResult(JSON.stringify(devices.slice(0, 64)));
              } catch (e) {
                window.RoutixBridge.onConnectedDevicesResult('[]');
              }
            })();
        """.trimIndent()
        webView.evaluateJavascript(script, null)
    }

    private fun inspectPageStructure() {
        if (!pageLoaded) return
        // The WebView evaluateJavascript callback does not await Promises.
        // Return async results through a narrow bridge; never collect credentials.
        val script = """
            (async function() {
              try {
                const cleanPath = (value) => {
                  try {
                    const u = new URL(value, location.href);
                    return u.origin === location.origin ? u.pathname : null;
                  } catch (_) { return null; }
                };
                const scriptUrls = Array.from(document.scripts)
                  .map(s => s.src ? cleanPath(s.src) : null).filter(Boolean);
                const inlineScripts = Array.from(document.scripts)
                  .filter(s => !s.src).map(s => ({path: '<inline>', text: s.textContent || ''}));
                const sources = inlineScripts.slice();
                const fetchResults = [];
                // Fetch scripts concurrently with a per-request timeout so a stalled
                // router resource cannot leave the inspector stuck forever.
                let nextScript = 0;
                const workerCount = Math.min(12, scriptUrls.length);
                const workers = Array.from({length: workerCount}, async () => {
                  while (nextScript < scriptUrls.length) {
                    const path = scriptUrls[nextScript++];
                    const controller = new AbortController();
                    const timeoutId = setTimeout(() => controller.abort(), 5000);
                    try {
                      const response = await fetch(path, {
                        credentials: 'same-origin',
                        cache: 'no-store',
                        signal: controller.signal
                      });
                      fetchResults.push({path, status: response.status, ok: response.ok});
                      if (response.ok) sources.push({path, text: await response.text()});
                    } catch (error) {
                      fetchResults.push({path, error: String(error).slice(0, 160)});
                    } finally {
                      clearTimeout(timeoutId);
                    }
                  }
                });
                await Promise.all(workers);
                const candidates = new Set();
                const apiCallSites = [];
                const routePattern = /["'`]((?:\/|\.\/)(?:[A-Za-z0-9_.-]+\/)*[A-Za-z0-9_.-]*(?:api|goform|cgi|reqproc|action|ajax|device|client|wifi|wlan|status|login)[A-Za-z0-9_.\/-]*)["'`]/ig;
                for (const item of sources) {
                  const source = item.text || '';
                  let match;
                  while ((match = routePattern.exec(source)) !== null) {
                    const path = cleanPath(match[1]);
                    if (path && path.length < 180) candidates.add(path);
                  }
                  const callPattern = /(?:reqproc\/proc_(?:get|post)|proc_(?:get|post))/ig;
                  while ((match = callPattern.exec(source)) !== null && apiCallSites.length < 40) {
                    const start = Math.max(0, match.index - 260);
                    const end = Math.min(source.length, match.index + 420);
                    const context = source.slice(start, end);
                    const keyBlocks = [];
                    const objectPattern = /(?:data|params|postData|requestData)\s*:\s*\{([^}]{0,1200})\}/ig;
                    let objectMatch;
                    while ((objectMatch = objectPattern.exec(context)) !== null) {
                      const keys = Array.from(objectMatch[1].matchAll(/([A-Za-z_$][\w$]*)\s*:/g)).map(x => x[1]);
                      if (keys.length) keyBlocks.push(keys.slice(0, 30));
                    }
                    const functionMatch = source.slice(Math.max(0, start - 500), start).match(/(?:function\s+([\w$]+)|([\w$]+)\s*[:=]\s*function)\s*\(/);
                    const commandHints = Array.from(context.matchAll(/(?:cmd|goformId)\s*[:=]\s*(['"])([^'"]{1,100})\1/ig))
                      .map(x => ({field: /goformId/i.test(x[0]) ? 'goformId' : 'cmd', value: x[2]}));
                    apiCallSites.push({
                      source: item.path,
                      endpoint: match[0].toLowerCase().includes('proc_post') ? '/reqproc/proc_post' : '/reqproc/proc_get',
                      functionName: functionMatch ? (functionMatch[1] || functionMatch[2]) : null,
                      requestObjectKeys: keyBlocks,
                      commandHints
                    });
                  }
                }
                // Capture only rendered, visible page content. Never read input values,
                // cookies, storage, authorization headers, or password fields.
                const isVisible = (el) => !!(el && el.getClientRects().length &&
                  getComputedStyle(el).visibility !== 'hidden' &&
                  getComputedStyle(el).display !== 'none');
                const visibleTables = Array.from(document.querySelectorAll('table,[role="grid"],.table'))
                  .filter(isVisible).slice(0, 12).map((table, tableIndex) => ({
                    tableIndex,
                    rows: Array.from(table.querySelectorAll('tr,[role="row"]')).filter(isVisible)
                      .slice(0, 35).map(row => Array.from(row.querySelectorAll('th,td,[role="gridcell"],[role="columnheader"]'))
                        .slice(0, 10).map(cell => (cell.innerText || cell.textContent || '').trim().replace(/\\s+/g, ' ').slice(0, 180)))
                  }));
                const visibleText = (document.body && document.body.innerText ? document.body.innerText : '')
                  .split('\\n').map(line => line.trim()).filter(Boolean).slice(0, 100).join('\\n').slice(0, 6000);
                const output = {
                  title: document.title,
                  currentPath: location.pathname,
                  host: location.host,
                  scriptCount: scriptUrls.length,
                  scripts: scriptUrls,
                  scriptFetch: fetchResults,
                  inlineScriptCount: inlineScripts.length,
                  forms: Array.from(document.forms).map(f => ({
                    action: cleanPath(f.action), method: (f.method || 'get').toUpperCase()
                  })),
                  visibleTables,
                  visibleText,
                  capturedRequests: (window.__routixCapturedRequests || []).slice(-100),
                  sameOriginResources: performance.getEntriesByType('resource')
                    .map(e => cleanPath(e.name)).filter(Boolean).filter((v, i, a) => a.indexOf(v) === i),
                  possibleApiRoutes: Array.from(candidates).slice(0, 100),
                  apiCallSites
                };
                window.RoutixBridge.onInspectionResult(JSON.stringify(output));
              } catch (error) {
                window.RoutixBridge.onInspectionError(String(error).slice(0, 200));
              }
            })();
        """.trimIndent()
        status.text = "Inspecting router page scripts…"
        inspectButton.isEnabled = false
        webView.evaluateJavascript(script, null)
    }

    private fun showInspection(data: String) {
        val dialog = android.app.AlertDialog.Builder(this)
            .setTitle("Router page structure")
            .setMessage(data)
            .setPositiveButton("Close", null)
            .create()
        dialog.show()
    }

    override fun onDestroy() {
        autoRefreshActive = false
        RouterSignalStore.setLiveActive(false)
        signalRefreshHandler.removeCallbacksAndMessages(null)
        if (::webView.isInitialized) {
            webView.stopLoading()
            webView.loadUrl("about:blank")
            webView.destroy()
        }
        // Remove this app's WebView session when the router screen is closed.
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
        WebStorage.getInstance().deleteAllData()
        super.onDestroy()
    }
}
