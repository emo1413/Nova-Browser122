package com.example.ui.components

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ai.PageSnapshot
import com.example.browser.TrackerBlocker
import com.example.browser.UrlUtils
import com.example.data.local.BrowserSettings
import com.example.ui.viewmodel.BrowserTab
import com.example.ui.viewmodel.WebViewCommand
import kotlinx.coroutines.flow.SharedFlow
import org.json.JSONObject

private const val MOBILE_UA =
    "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) NovaBrowser/1.0 Mobile Safari/537.36"
private const val DESKTOP_UA =
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) NovaBrowser/1.0 Safari/537.36"

private const val EXTRACT_SNAPSHOT_JS = """
(function() {
  try {
    var title = document.title || '';
    var bodyText = document.body ? (document.body.innerText || '') : '';
    var headings = Array.from(document.querySelectorAll('h1, h2, h3'))
      .map(function(el) { return (el.innerText || '').trim(); })
      .filter(function(t) { return t.length > 0; })
      .slice(0, 10);
    var links = document.querySelectorAll('a').length;
    return JSON.stringify({
      title: title,
      text: bodyText.replace(/\s+/g, ' ').trim().slice(0, 8000),
      headings: headings,
      links: links
    });
  } catch (e) {
    return JSON.stringify({ title: '', text: '', headings: [], links: 0 });
  }
})();
"""

@Composable
fun NovaWebViewContainer(
    activeTab: BrowserTab,
    settings: BrowserSettings,
    commands: SharedFlow<WebViewCommand>,
    onPageStarted: (String, String) -> Unit,
    onProgressChanged: (String, Int, Boolean, Boolean) -> Unit,
    onTitleReceived: (String, String) -> Unit,
    onPageFinished: (String, String, String?, Boolean, Boolean) -> Unit,
    onTrackerBlocked: (String) -> Unit,
    onPageSnapshotCaptured: (String, PageSnapshot) -> Unit,
    onFindResult: (Int, Int) -> Unit,
    onDownloadStarted: (String, String, String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val webViews = remember { mutableStateMapOf<String, WebView>() }
    val latestSettings by rememberUpdatedState(settings)
    val latestActiveTab by rememberUpdatedState(activeTab)

    LaunchedEffect(commands) {
        commands.collect { cmd ->
            when (cmd) {
                is WebViewCommand.DestroyTab -> {
                    webViews.remove(cmd.tabId)?.apply {
                        stopLoading()
                        destroy()
                    }
                }
                is WebViewCommand.LoadUrl -> {
                    val wv = webViews[cmd.tabId]
                    if (wv != null && wv.url != cmd.url) {
                        wv.loadUrl(cmd.url)
                    }
                }
                is WebViewCommand.GoBack -> {
                    webViews[cmd.tabId]?.let { if (it.canGoBack()) it.goBack() }
                }
                is WebViewCommand.GoForward -> {
                    webViews[cmd.tabId]?.let { if (it.canGoForward()) it.goForward() }
                }
                is WebViewCommand.Reload -> {
                    webViews[cmd.tabId]?.let { wv ->
                        applyWebSettings(wv, latestActiveTab, latestSettings)
                        wv.reload()
                    }
                }
                is WebViewCommand.StopLoading -> {
                    webViews[cmd.tabId]?.stopLoading()
                }
                is WebViewCommand.FindInPage -> {
                    webViews[cmd.tabId]?.findAllAsync(cmd.query)
                }
                is WebViewCommand.FindNext -> {
                    webViews[cmd.tabId]?.findNext(cmd.forward)
                }
                is WebViewCommand.ClearFind -> {
                    webViews[cmd.tabId]?.clearMatches()
                }
                is WebViewCommand.ExtractSnapshot -> {
                    webViews[cmd.tabId]?.let { wv ->
                        extractSnapshotFromWebView(wv, cmd.tabId, onPageSnapshotCaptured)
                    }
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webViews.values.forEach { wv ->
                wv.stopLoading()
                wv.destroy()
            }
            webViews.clear()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        val tabId = activeTab.id
        if (!UrlUtils.isHomeUrl(activeTab.url)) {
            androidx.compose.runtime.key(tabId) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        webViews.getOrPut(tabId) {
                            createConfiguredWebView(
                                context = ctx,
                                tab = activeTab,
                                settingsProvider = { latestSettings },
                                tabProvider = { latestActiveTab },
                                onPageStarted = onPageStarted,
                                onProgressChanged = onProgressChanged,
                                onTitleReceived = onTitleReceived,
                                onPageFinished = onPageFinished,
                                onTrackerBlocked = onTrackerBlocked,
                                onPageSnapshotCaptured = onPageSnapshotCaptured,
                                onFindResult = onFindResult,
                                onDownloadStarted = onDownloadStarted
                            )
                        }.also { wv ->
                            (wv.parent as? ViewGroup)?.removeView(wv)
                        }
                    },
                    update = { wv ->
                        applyWebSettings(wv, activeTab, settings)
                    }
                )
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun createConfiguredWebView(
    context: Context,
    tab: BrowserTab,
    settingsProvider: () -> BrowserSettings,
    tabProvider: () -> BrowserTab,
    onPageStarted: (String, String) -> Unit,
    onProgressChanged: (String, Int, Boolean, Boolean) -> Unit,
    onTitleReceived: (String, String) -> Unit,
    onPageFinished: (String, String, String?, Boolean, Boolean) -> Unit,
    onTrackerBlocked: (String) -> Unit,
    onPageSnapshotCaptured: (String, PageSnapshot) -> Unit,
    onFindResult: (Int, Int) -> Unit,
    onDownloadStarted: (String, String, String, String) -> Unit
): WebView {
    val tabId = tab.id
    return WebView(context).apply {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        applyWebSettings(this, tab, settingsProvider())

        setFindListener { activeMatchOrdinal, numberOfMatches, _ ->
            onFindResult(activeMatchOrdinal, numberOfMatches)
        }

        setDownloadListener { url, userAgent, contentDisposition, mimetype, _ ->
            val fileName = URLUtil.guessFileName(url, contentDisposition, mimetype)
            runCatching {
                val request = DownloadManager.Request(Uri.parse(url)).apply {
                    setMimeType(mimetype)
                    addRequestHeader("User-Agent", userAgent)
                    setTitle(fileName)
                    setDescription("Nova Browser ile indiriliyor")
                    setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                }
                val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                dm.enqueue(request)
                onDownloadStarted(fileName, url, mimetype ?: "application/octet-stream", "İndirme Başlatıldı")
            }.onFailure {
                onDownloadStarted(fileName, url, mimetype ?: "application/octet-stream", "İndirme Başarısız")
            }
        }

        webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                onProgressChanged(
                    tabId,
                    newProgress,
                    view?.canGoBack() ?: false,
                    view?.canGoForward() ?: false
                )
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                if (!title.isNullOrBlank()) {
                    onTitleReceived(tabId, title)
                }
            }
        }

        webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?
            ): WebResourceResponse? {
                val reqUrl = request?.url?.toString() ?: return null
                if (settingsProvider().trackerShieldEnabled &&
                    TrackerBlocker.shouldBlock(reqUrl, UrlUtils.extractHost(tabProvider().url))
                ) {
                    onTrackerBlocked(tabId)
                    return TrackerBlocker.emptyBlockedResponse()
                }
                return super.shouldInterceptRequest(view, request)
            }

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val uri = request?.url ?: return false
                val scheme = uri.scheme?.lowercase() ?: return false
                if (scheme == "http" || scheme == "https" || scheme == "about") {
                    return false
                }
                runCatching {
                    val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                }
                return true
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                if (!url.isNullOrBlank()) {
                    onPageStarted(tabId, url)
                }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                if (!url.isNullOrBlank() && view != null) {
                    onPageFinished(
                        tabId,
                        url,
                        view.title,
                        view.canGoBack(),
                        view.canGoForward()
                    )
                    extractSnapshotFromWebView(view, tabId, onPageSnapshotCaptured)
                }
            }
        }

        if (!UrlUtils.isHomeUrl(tab.url)) {
            loadUrl(tab.url)
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun applyWebSettings(
    webView: WebView,
    tab: BrowserTab,
    settings: BrowserSettings
) {
    CookieManager.getInstance().setAcceptCookie(!tab.isIncognito)
    webView.settings.apply {
        javaScriptEnabled = settings.javaScriptEnabled
        domStorageEnabled = !tab.isIncognito
        databaseEnabled = !tab.isIncognito
        allowFileAccess = false
        allowContentAccess = false
        builtInZoomControls = true
        displayZoomControls = false
        useWideViewPort = true
        loadWithOverviewMode = true
        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        userAgentString = if (tab.isDesktopMode) DESKTOP_UA else MOBILE_UA
    }
}

private fun extractSnapshotFromWebView(
    webView: WebView,
    tabId: String,
    onCaptured: (String, PageSnapshot) -> Unit
) {
    val currentUrl = webView.url ?: return
    val currentTitle = webView.title.orEmpty()
    webView.evaluateJavascript(EXTRACT_SNAPSHOT_JS) { rawJson ->
        runCatching {
            val cleaned = rawJson
                ?.removeSurrounding("\"")
                ?.replace("\\\"", "\"")
                ?.replace("\\\\", "\\")
                ?.replace("\\n", "\n")
                ?: return@runCatching
            val obj = JSONObject(cleaned)
            val headingsArr = obj.optJSONArray("headings")
            val headings = buildList {
                if (headingsArr != null) {
                    for (i in 0 until headingsArr.length()) {
                        add(headingsArr.optString(i))
                    }
                }
            }
            onCaptured(
                tabId,
                PageSnapshot(
                    title = obj.optString("title").ifBlank { currentTitle },
                    url = currentUrl,
                    extractedText = obj.optString("text"),
                    headings = headings,
                    linkCount = obj.optInt("links", 0)
                )
            )
        }
    }
}
