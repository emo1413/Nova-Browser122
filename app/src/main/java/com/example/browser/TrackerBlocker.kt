package com.example.browser

import android.webkit.WebResourceResponse
import java.io.ByteArrayInputStream
import java.net.URI

object TrackerBlocker {
    private val blockedHosts = setOf(
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "google-analytics.com",
        "googletagmanager.com",
        "adservice.google.com",
        "pagead2.googlesyndication.com",
        "connect.facebook.net",
        "pixel.facebook.com",
        "an.facebook.com",
        "scorecardresearch.com",
        "taboola.com",
        "outbrain.com",
        "criteo.com",
        "criteo.net",
        "hotjar.com",
        "mixpanel.com",
        "appsflyer.com",
        "adnxs.com",
        "pubmatic.com",
        "rubiconproject.com",
        "quantserve.com",
        "mc.yandex.ru",
        "advertising.com",
        "adsrvr.org",
        "demdex.net",
        "omtrdc.net",
        "chartbeat.com",
        "newrelic.com",
        "branch.io",
        "adjust.com",
        "moatads.com",
        "amazon-adsystem.com",
        "media.net",
        "openx.net",
        "casalemedia.com",
        "smartadserver.com",
        "yieldmo.com",
        "zemanta.com"
    )

    fun shouldBlock(requestUrl: String, pageHost: String): Boolean {
        val host = runCatching { URI(requestUrl).host?.lowercase() }.getOrNull() ?: return false
        if (host == pageHost.lowercase()) return false
        return blockedHosts.any { blocked ->
            host == blocked || host.endsWith(".$blocked")
        }
    }

    fun emptyBlockedResponse(): WebResourceResponse =
        WebResourceResponse(
            "text/plain",
            "utf-8",
            ByteArrayInputStream(ByteArray(0))
        )
}
