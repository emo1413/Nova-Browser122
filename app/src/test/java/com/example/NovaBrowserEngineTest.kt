package com.example

import com.example.ai.AiBrowserAction
import com.example.ai.NovaLocalAiEngine
import com.example.ai.PageSnapshot
import com.example.browser.TrackerBlocker
import com.example.browser.UrlUtils
import com.example.data.local.SearchEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NovaBrowserEngineTest {

    @Test
    fun `url utils resolves domains and search queries accurately`() {
        assertEquals(
            "https://meb.gov.tr",
            UrlUtils.resolveInputToUrl("meb.gov.tr", SearchEngine.DUCKDUCKGO)
        )
        assertEquals(
            "https://duckduckgo.com/?q=nova+browser",
            UrlUtils.resolveInputToUrl("nova browser", SearchEngine.DUCKDUCKGO)
        )
        assertEquals(
            "https://www.yaani.com/search?q=t%C3%BCrkiye",
            UrlUtils.resolveInputToUrl("türkiye", SearchEngine.YAANI)
        )
    }

    @Test
    fun `tracker blocker blocks third party trackers while allowing first party`() {
        assertTrue(TrackerBlocker.shouldBlock("https://www.google-analytics.com/analytics.js", "meb.gov.tr"))
        assertTrue(TrackerBlocker.shouldBlock("https://doubleclick.net/pixel", "wikipedia.org"))
        assertFalse(TrackerBlocker.shouldBlock("https://tr.wikipedia.org/wiki/Ankara", "tr.wikipedia.org"))
    }

    @Test
    fun `offline nova ai computes math and executes browser commands`() {
        val mathReply = NovaLocalAiEngine.processPrompt("Hesapla (25 * 4) + 20", null)
        assertTrue(mathReply.text.contains("120"))

        val incognitoReply = NovaLocalAiEngine.processPrompt("Gizli sekme aç", null)
        assertEquals(AiBrowserAction.NewTab(incognito = true), incognitoReply.action)

        val devReply = NovaLocalAiEngine.processPrompt("Nova Browser'ı kim geliştirdi?", null)
        assertTrue(devReply.text.contains("Yunus Emre Yıldız"))
        assertTrue(devReply.text.contains("İbrahim Hilmi Koçbeyoğlu"))
    }

    @Test
    fun `offline nova ai summarizes open page content`() {
        val snapshot = PageSnapshot(
            title = "Ankara - Vikipedi",
            url = "https://tr.wikipedia.org/wiki/Ankara",
            extractedText = "Ankara Türkiye'nin başkenti ve en kalabalık ikinci ilidir. " +
                "13 Ekim 1923 tarihinde Türkiye Büyük Millet Meclisi tarafından başkent ilan edilmiştir. " +
                "Şehir İç Anadolu Bölgesi'nde yer alır ve önemli üniversitelere ev sahipliği yapar.",
            headings = listOf("Tarihçe", "Coğrafya"),
            linkCount = 42
        )
        val summary = NovaLocalAiEngine.processPrompt("Bu sayfayı özetle", snapshot)
        assertTrue(summary.text.contains("Ankara - Vikipedi"))
        assertTrue(summary.text.contains("42 bağlantı"))
    }
}
