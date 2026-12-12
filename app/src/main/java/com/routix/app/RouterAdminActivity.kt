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

    private fun inspectPageStructure() {
        if (!pageLoaded) return
        // Collects only same-origin paths and methods. No form values, input
        // values, cookies, localStorage, tokens, or page text are read.
        val script = """
            (function() {
              const cleanPath = (value) => {
                try {
                  const u = new URL(value, location.href);
                  return u.origin === location.origin ? u.pathname : null;
                } catch (_) { return null; }
              };
              return JSON.stringify({
                title: document.title,
                host: location.host,
                scripts: Array.from(document.scripts).map(s => cleanPath(s.src)).filter(Boolean),
                forms: Array.from(document.forms).map(f => ({
                  action: cleanPath(f.action), method: (f.method || 'get').toUpperCase()
                })),
                sameOriginResources: performance.getEntriesByType('resource')
                  .map(e => cleanPath(e.name)).filter(Boolean).filter((v, i, a) => a.indexOf(v) === i)
              });
            })();
        """.trimIndent()
        webView.evaluateJavascript(script) { result ->
            val decoded = try {
                org.json.JSONTokener(result).nextValue() as? String ?: result
            } catch (_: Exception) { result }
            status.text = "Read-only page structure captured locally. No credentials or tokens were read."
            Toast.makeText(this, "Page structure inspected", Toast.LENGTH_SHORT).show()
            showInspection(decoded)
        }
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
