package com.routix.app

import android.app.Activity
import android.graphics.Bitmap
import android.os.Bundle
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
    }

    private lateinit var webView: WebView
    private lateinit var status: TextView
    private lateinit var inspectButton: Button
    private var gatewayHost: String = ""
    private var pageLoaded = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
        }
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
        inspectButton = Button(this).apply {
            text = "Inspect page structure (read-only)"
            isEnabled = false
            setOnClickListener { inspectPageStructure() }
        }
        root.addView(heading)
        root.addView(status)
        root.addView(progress, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 6))
        root.addView(inspectButton)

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
                status.text = if (pageLoaded) {
                    "Connected to local router • Login stays inside ROUTIX"
                } else {
                    "Navigation blocked: this page is outside the detected router."
                }
                inspectButton.isEnabled = pageLoaded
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
                status.text = "Inspector error: $message"
                showInspection("""{"error": "$message"}""")
            }
        }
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
