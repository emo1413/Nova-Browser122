package com.example.ai

import com.example.browser.UrlUtils
import java.util.Locale
import kotlin.math.pow
import kotlin.math.sqrt

data class PageSnapshot(
    val title: String = "",
    val url: String = UrlUtils.NOVA_HOME_URL,
    val extractedText: String = "",
    val headings: List<String> = emptyList(),
    val linkCount: Int = 0
)

sealed interface AiBrowserAction {
    data class OpenUrl(val url: String) : AiBrowserAction
    data class NewTab(val incognito: Boolean) : AiBrowserAction
    data object BookmarkCurrentPage : AiBrowserAction
    data object ToggleDesktopMode : AiBrowserAction
    data object ToggleTrackerShield : AiBrowserAction
    data object SummarizeCurrentPage : AiBrowserAction
    data object ClearHistory : AiBrowserAction
}

data class AiEngineReply(
    val text: String,
    val action: AiBrowserAction? = null,
    val actionLabel: String? = null
)

/**
 * 100% API-independent, offline Turkish & English local AI engine for Nova Browser.
 * Performs extractive page summarization, page Q&A, math/unit evaluation, coding help,
 * bilingual vocabulary lookup, and natural-language browser control on-device.
 */
object NovaLocalAiEngine {

    private val trLocale = Locale("tr", "TR")

    private val stopWords = setOf(
        "ve", "ile", "bir", "bu", "şu", "o", "da", "de", "mi", "mı", "mu", "mü",
        "için", "gibi", "kadar", "ama", "fakat", "lakin", "ancak", "veya", "ya",
        "ki", "ne", "nasıl", "neden", "niçin", "nerede", "kim", "hangi", "çok",
        "daha", "en", "her", "hiç", "olan", "olarak", "ise", "var", "yok", "ben",
        "sen", "biz", "siz", "onlar", "the", "and", "is", "are", "was", "were",
        "for", "that", "this", "with", "from", "have", "has", "not", "you", "your",
        "can", "will", "about", "into", "more", "tarafından", "sonra", "önce", "üzerine"
    )

    private val knownSites = mapOf(
        "meb" to "https://www.meb.gov.tr",
        "eba" to "https://www.eba.gov.tr",
        "tubitak" to "https://www.tubitak.gov.tr",
        "tübitak" to "https://www.tubitak.gov.tr",
        "vikipedi" to "https://tr.wikipedia.org",
        "wikipedia" to "https://tr.wikipedia.org",
        "tdk" to "https://sozluk.gov.tr",
        "sözlük" to "https://sozluk.gov.tr",
        "github" to "https://github.com",
        "duckduckgo" to "https://duckduckgo.com",
        "yaani" to "https://www.yaani.com",
        "e-devlet" to "https://www.turkiye.gov.tr",
        "edevlet" to "https://www.turkiye.gov.tr",
        "nasa" to "https://www.nasa.gov",
        "stackoverflow" to "https://stackoverflow.com"
    )

    private val dictionary = mapOf(
        "tarayıcı" to "browser",
        "yapay zeka" to "artificial intelligence",
        "gizlilik" to "privacy",
        "güvenlik" to "security",
        "yer imi" to "bookmark",
        "sekme" to "tab",
        "geçmiş" to "history",
        "indir" to "download",
        "geliştirici" to "developer",
        "yazılım" to "software",
        "ağ" to "network",
        "veri" to "data",
        "algoritma" to "algorithm",
        "ekran" to "screen",
        "klavye" to "keyboard",
        "sunucu" to "server",
        "istemci" to "client",
        "veritabanı" to "database",
        "kod" to "code",
        "hata" to "bug / error",
        "browser" to "tarayıcı",
        "privacy" to "gizlilik",
        "security" to "güvenlik",
        "network" to "ağ",
        "algorithm" to "algoritma",
        "database" to "veritabanı",
        "developer" to "geliştirici",
        "software" to "yazılım",
        "artificial intelligence" to "yapay zeka",
        "bookmark" to "yer imi"
    )

    fun processPrompt(prompt: String, currentPage: PageSnapshot?): AiEngineReply {
        val clean = prompt.trim()
        val lower = clean.lowercase(trLocale)

        if (clean.isEmpty()) {
            return AiEngineReply(
                text = "Merhaba! Ben Nova AI. Çevrimdışı ve API'den bağımsız yerel motorumla size nasıl yardımcı olabilirim?"
            )
        }

        // 1. Browser control commands
        detectBrowserCommand(clean, lower, currentPage)?.let { return it }

        // 2. Greeting / identity / developer info
        if (matchesAny(lower, "merhaba", "selam", "naber", "nasılsın", "günaydın", "iyi akşamlar", "hey", "hello", "hi")) {
            return AiEngineReply(
                text = "Merhaba! Ben Nova Browser'ın tamamen cihaz içinde çalışan, harici API gerektirmeyen yapay zeka asistanı Nova AI.\n\n" +
                    "Yapabileceklerim:\n" +
                    "• Açık web sayfasını özetleme ve sayfa hakkında soruları yanıtlama\n" +
                    "• Matematik işlemleri, yüzde ve birim dönüşümleri\n" +
                    "• Yazılım/kodlama (Kotlin, Python, HTML, JS) ve teknik bilgi desteği\n" +
                    "• Sesli komut/yazılı komutla yeni sekme, gizli sekme veya site açma\n" +
                    "• Eğitim, tarih, fen ve İngilizce-Türkçe sözlük yardımı"
            )
        }

        if (matchesAny(lower, "kim geliştirdi", "geliştirici", "yunus emre", "okul", "koçbeyoğlu", "nova browser nedir", "sen kimsin", "hakkında", "yerli ve milli")) {
            return AiEngineReply(
                text = "Nova Browser; Yunus Emre Yıldız tarafından İbrahim Hilmi Koçbeyoğlu Mesleki Ve Teknik Anadolu Lisesi bünyesinde geliştirilen yerli ve milli bir web tarayıcısıdır.\n\n" +
                    "Özellikleri:\n" +
                    "• Google Chrome ve harici bulut API'lerinden tamamen bağımsız çalışma\n" +
                    "• Cihaz içi çevrimdışı Nova AI sohbet ve sayfa analiz motoru\n" +
                    "• Yerleşik İzleyici & Reklam Kalkanı\n" +
                    "• Çoklu sekme, Gizli Sekme, Masaüstü modu, Yer İmleri ve Geçmiş"
            )
        }

        // 3. Page summarization or page Q&A
        if (matchesAny(lower, "özet", "özetle", "sayfa ne anlatıyor", "bu sayfa", "sayfadaki", "başlıklar", "analiz et")) {
            return summarizePage(currentPage, lower)
        }

        // 4. Math & Unit Conversions
        tryEvaluateMathOrUnits(clean, lower)?.let { return AiEngineReply(text = it) }

        // 5. Dictionary / Translation lookup
        tryDictionaryLookup(lower)?.let { return AiEngineReply(text = it) }

        // 6. Coding & Technical Knowledge Base
        tryTechnicalKnowledge(lower)?.let { return AiEngineReply(text = it) }

        // 7. Turkish Education, History & Science Knowledge
        tryGeneralKnowledge(lower)?.let { return AiEngineReply(text = it) }

        // 8. If an actual webpage is open and user asked a content question, search page text!
        if (currentPage != null && !UrlUtils.isHomeUrl(currentPage.url) && currentPage.extractedText.length > 60) {
            val pageAnswer = answerFromPageContent(clean, currentPage)
            if (pageAnswer != null) {
                return AiEngineReply(text = pageAnswer)
            }
        }

        // 9. Helpful contextual fallback
        return AiEngineReply(
            text = "Sorunuzu yerel bilgi tabanımda inceledim (API bağlantısı olmadan çevrimdışı çalışıyorum).\n\n" +
                "Şunları deneyebilirsiniz:\n" +
                "• \"Bu sayfayı özetle\" — açık web sayfasını analiz eder\n" +
                "• \"Hesapla (125 * 4) + 80\" veya \"100 km kaç mil\" — anında hesaplar\n" +
                "• \"Kotlin örneği\" veya \"HTTPS nedir?\" — teknik rehber sunar\n" +
                "• \"Gizli sekme aç\" veya \"Vikipedi aç\" — tarayıcıyı yönetir"
        )
    }

    private fun detectBrowserCommand(raw: String, lower: String, currentPage: PageSnapshot?): AiEngineReply? {
        if (matchesAny(lower, "gizli sekme aç", "gizli mod aç", "yeni gizli")) {
            return AiEngineReply(
                text = "Gizli Sekme açılıyor. Bu sekmede gezinme geçmişiniz kaydedilmeyecek.",
                action = AiBrowserAction.NewTab(incognito = true),
                actionLabel = "Gizli Sekme Açıldı"
            )
        }
        if (matchesAny(lower, "yeni sekme aç", "sekme aç")) {
            return AiEngineReply(
                text = "Yeni bir Nova sekmesi açıldı.",
                action = AiBrowserAction.NewTab(incognito = false),
                actionLabel = "Yeni Sekme"
            )
        }
        if (matchesAny(lower, "yer imlerine ekle", "favorilere ekle", "sayfayı kaydet")) {
            return if (currentPage != null && !UrlUtils.isHomeUrl(currentPage.url)) {
                AiEngineReply(
                    text = "\"${currentPage.title.ifBlank { currentPage.url }}\" yer imlerinize eklendi.",
                    action = AiBrowserAction.BookmarkCurrentPage,
                    actionLabel = "Yer İmine Eklendi"
                )
            } else {
                AiEngineReply(text = "Şu anda başlangıç sayfasındasınız. Bir web sitesi açtığınızda yer imlerine ekleyebilirim.")
            }
        }
        if (matchesAny(lower, "masaüstü modu", "masaüstü sitesi")) {
            return AiEngineReply(
                text = "Aktif sekme için Masaüstü Sitesi görünümü değiştirildi.",
                action = AiBrowserAction.ToggleDesktopMode,
                actionLabel = "Masaüstü Modu"
            )
        }
        if (matchesAny(lower, "kalkan", "reklam engelle", "izleyici engelle")) {
            return AiEngineReply(
                text = "Nova İzleyici ve Reklam Kalkanı durumu güncellendi.",
                action = AiBrowserAction.ToggleTrackerShield,
                actionLabel = "İzleyici Kalkanı"
            )
        }
        if (matchesAny(lower, "geçmişi temizle", "geçmişi sil")) {
            return AiEngineReply(
                text = "Tarama geçmişiniz cihazdan temizlendi.",
                action = AiBrowserAction.ClearHistory,
                actionLabel = "Geçmiş Temizlendi"
            )
        }

        // Open known site or typed URL command: e.g., "eba aç", "github'a git", "meb.gov.tr aç"
        val openTriggers = listOf(" aç", " git", "aç ", "git ")
        if (openTriggers.any { lower.contains(it) }) {
            for ((keyword, url) in knownSites) {
                if (lower.contains(keyword)) {
                    return AiEngineReply(
                        text = "$url adresi Nova Browser'da açılıyor.",
                        action = AiBrowserAction.OpenUrl(url),
                        actionLabel = "Site Açılıyor"
                    )
                }
            }
            val urlToken = raw.split(" ").firstOrNull {
                it.contains('.') && !it.startsWith(".") && !it.endsWith(".")
            }
            if (urlToken != null) {
                val resolved = if (urlToken.startsWith("http")) urlToken else "https://$urlToken"
                return AiEngineReply(
                    text = "$resolved adresi açılıyor.",
                    action = AiBrowserAction.OpenUrl(resolved),
                    actionLabel = "Site Açılıyor"
                )
            }
        }

        return null
    }

    fun summarizePage(currentPage: PageSnapshot?, lowerPrompt: String = ""): AiEngineReply {
        if (currentPage == null || UrlUtils.isHomeUrl(currentPage.url)) {
            return AiEngineReply(
                text = "Şu anda Nova Başlangıç sayfasındasınız. Herhangi bir web sitesini açtığınızda sayfayı yerel olarak analiz edip özetleyebilirim."
            )
        }

        val text = currentPage.extractedText.trim()
        if (text.length < 40) {
            return AiEngineReply(
                text = "Açık sayfa: ${currentPage.title.ifBlank { currentPage.url }}\n" +
                    "Sayfa henüz tam yüklenmedi veya metin içeriği çok kısa. Sayfa yüklendikten sonra tekrar \"Sayfayı özetle\" diyebilirsiniz.",
                action = AiBrowserAction.SummarizeCurrentPage
            )
        }

        val words = tokenize(text)
        val wordCount = words.size
        val readingMinutes = ((wordCount / 180.0).coerceAtLeast(1.0)).toInt()

        val freq = mutableMapOf<String, Int>()
        for (w in words) {
            if (w.length > 2 && w !in stopWords) {
                freq[w] = (freq[w] ?: 0) + 1
            }
        }

        val topKeywords = freq.entries
            .sortedByDescending { it.value }
            .take(5)
            .map { it.key }

        val sentences = text
            .split(Regex("(?<=[.!?])\\s+"))
            .map { it.trim() }
            .filter { it.length in 35..340 }
            .distinct()

        val rankedSentences = sentences.mapIndexed { index, sentence ->
            val tokens = tokenize(sentence)
            val tfScore = tokens.sumOf { freq[it] ?: 0 }.toDouble() / (tokens.size.coerceAtLeast(1))
            val positionBoost = if (index < 3) 1.5 else 1.0
            Triple(index, sentence, tfScore * positionBoost)
        }.sortedByDescending { it.third }
            .take(3)
            .sortedBy { it.first }
            .map { it.second }

        val sb = StringBuilder()
        sb.append("📄 Sayfa Özeti: ${currentPage.title.ifBlank { UrlUtils.extractHost(currentPage.url) }}\n")
        sb.append("⏱️ Yaklaşık $wordCount kelime (~$readingMinutes dk okuma) • ${currentPage.linkCount} bağlantı\n\n")

        if (lowerPrompt.contains("başlık") && currentPage.headings.isNotEmpty()) {
            sb.append("📌 Sayfa Başlıkları:\n")
            currentPage.headings.take(6).forEach { sb.append("• $it\n") }
            sb.append("\n")
        }

        if (rankedSentences.isNotEmpty()) {
            sb.append("✨ Öne Çıkan Noktalar:\n")
            rankedSentences.forEach { sb.append("• $it\n") }
        } else {
            sb.append(text.take(320) + if (text.length > 320) "..." else "")
        }

        if (topKeywords.isNotEmpty()) {
            sb.append("\n🏷️ Anahtar Kavramlar: ${topKeywords.joinToString(", ")}")
        }

        return AiEngineReply(text = sb.toString().trim())
    }

    private fun answerFromPageContent(question: String, page: PageSnapshot): String? {
        val qTokens = tokenize(question).filter { it !in stopWords && it.length > 2 }.toSet()
        if (qTokens.isEmpty()) return null

        val sentences = page.extractedText
            .split(Regex("(?<=[.!?])\\s+"))
            .map { it.trim() }
            .filter { it.length >= 25 }

        val bestMatches = sentences.map { sentence ->
            val sTokens = tokenize(sentence).toSet()
            val overlap = qTokens.intersect(sTokens).size
            sentence to overlap
        }.filter { it.second > 0 }
            .sortedByDescending { it.second }
            .take(3)
            .map { it.first }

        if (bestMatches.isEmpty()) return null

        return buildString {
            append("🔎 Açık sayfadaki (${page.title.ifBlank { UrlUtils.extractHost(page.url) }}) ilgili bölümler:\n\n")
            bestMatches.forEach { append("• $it\n") }
        }.trim()
    }

    private fun tryEvaluateMathOrUnits(raw: String, lower: String): String? {
        // Unit conversion check: e.g., "100 km kaç mil", "25 c kaç f", "5 kg kaç gram"
        val unitRegex = Regex("""(\d+(?:[.,]\d+)?)\s*(km|kilometre|mil|m|metre|cm|kg|gram|g|c|celsius|f|fahrenheit|gb|mb|saat|dakika)\s+(?:kaç|to|=)\s*(km|kilometre|mil|m|metre|cm|kg|gram|g|c|celsius|f|fahrenheit|gb|mb|saat|dakika)""")
        unitRegex.find(lower)?.let { match ->
            val value = match.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return@let
            val from = normalizeUnit(match.groupValues[2])
            val to = normalizeUnit(match.groupValues[3])
            val converted = convertUnit(value, from, to)
            if (converted != null) {
                return "📐 Birim Dönüşümü:\n${formatNum(value)} $from = ${formatNum(converted)} $to"
            }
        }

        // Percentage helper: e.g., "200'ün %15'i", "500 yüzde 20"
        val pctRegex = Regex("""(\d+(?:[.,]\d+)?)\D{0,8}%\s*(\d+(?:[.,]\d+)?)""")
        pctRegex.find(lower)?.let { m ->
            val base = m.groupValues[1].replace(',', '.').toDoubleOrNull()
            val pct = m.groupValues[2].replace(',', '.').toDoubleOrNull()
            if (base != null && pct != null) {
                val res = base * pct / 100.0
                return "🧮 Yüzde Hesabı:\n${formatNum(base)} sayısının %${formatNum(pct)}'i = ${formatNum(res)}"
            }
        }

        // Extract arithmetic expression
        val exprCandidate = raw
            .replace("hesapla", "", ignoreCase = true)
            .replace("kaç eder", "", ignoreCase = true)
            .replace("sonucu", "", ignoreCase = true)
            .replace("=", "")
            .replace(",", ".")
            .replace("x", "*", ignoreCase = true)
            .replace("×", "*")
            .replace("÷", "/")
            .trim()

        if (exprCandidate.any { it.isDigit() } &&
            exprCandidate.any { it in charArrayOf('+', '-', '*', '/', '^') || exprCandidate.contains("sqrt", true) } &&
            exprCandidate.all { it.isDigit() || it in " +-*/.^()%sqrtSQRT" }
        ) {
            return runCatching {
                val result = MathParser(exprCandidate).parse()
                "🧮 Hesaplama Sonucu:\n$exprCandidate = ${formatNum(result)}"
            }.getOrNull()
        }
        return null
    }

    private fun tryDictionaryLookup(lower: String): String? {
        if (matchesAny(lower, "ingilizcesi", "türkçesi", "ne demek", "çevir", "anlamı")) {
            for ((k, v) in dictionary) {
                if (lower.contains(k)) {
                    return "📖 Sözlük:\n\"$k\" → \"$v\""
                }
            }
        }
        return null
    }

    private fun tryTechnicalKnowledge(lower: String): String? {
        return when {
            matchesAny(lower, "kotlin") ->
                "💻 Kotlin Kısa Rehberi:\nKotlin, Android'in resmi modern programlama dilidir. Null güvenliği, Coroutines ve Jetpack Compose ile yüksek performanslı arayüzler sağlar.\n\nÖrnek:\n```kotlin\nval selam: String = \"Merhaba Nova\"\nfun topla(a: Int, b: Int) = a + b\n```"
            matchesAny(lower, "python") ->
                "🐍 Python Kısa Rehberi:\nPython; yapay zeka, veri bilimi ve otomasyonda yaygın kullanılan okunabilir bir dildir.\n\nÖrnek:\n```python\ndef kare_al(sayi):\n    return sayi ** 2\nprint(kare_al(7))  # 49\n```"
            matchesAny(lower, "html", "web sayfası nasıl") ->
                "🌐 HTML5 Temel Yapısı:\n```html\n<!DOCTYPE html>\n<html lang=\"tr\">\n  <head><title>Nova Sayfa</title></head>\n  <body><h1>Merhaba Dünya</h1></body>\n</html>\n```"
            matchesAny(lower, "https", "http nedir", "ssl", "tls") ->
                "🔒 HTTP vs HTTPS:\nHTTP verileri düz metin olarak iletirken, HTTPS bağlantıyı TLS/SSL ile şifreler. Nova Browser adres çubuğundaki kilit simgesi bağlantının şifreli olduğunu gösterir."
            matchesAny(lower, "dns nedir", "ip adresi") ->
                "🌐 DNS ve IP:\nDNS (Alan Adı Sistemi), 'meb.gov.tr' gibi okunabilir adresleri cihazların iletişim kurduğu sayısal IP adreslerine çevirir."
            matchesAny(lower, "api nedir", "apilerden bağımsız") ->
                "⚙️ API ve Bağımsızlık:\nAPI, uygulamaların harici sunucularla konuşmasını sağlayan arayüzdür. Nova AI tamamen cihaz içinde çalıştığı için harici AI API'lerine, anahtarlara veya bulut sunuculara ihtiyaç duymaz."
            matchesAny(lower, "algoritma") ->
                "🧠 Algoritma Nedir?\nBir problemi çözmek veya belirli bir görevi tamamlamak için izlenen sonlu, adım adım mantıksal talimatlar dizisidir."
            else -> null
        }
    }

    private fun tryGeneralKnowledge(lower: String): String? {
        return when {
            matchesAny(lower, "cumhuriyet", "atatürk", "29 ekim") ->
                "🇹🇷 Türkiye Cumhuriyeti, 29 Ekim 1923 tarihinde Gazi Mustafa Kemal Atatürk önderliğinde ilan edilmiştir. Başkenti Ankara'dır."
            matchesAny(lower, "istiklal marşı", "mehmet akif") ->
                "🇹🇷 İstiklal Marşı, Mehmet Âkif Ersoy tarafından yazılmış ve 12 Mart 1921'de TBMM tarafından millî marş olarak kabul edilmiştir."
            matchesAny(lower, "ohm kanunu", "ohm yasası") ->
                "⚡ Ohm Kanunu: V = I × R\nBurada V gerilim (Volt), I akım (Amper) ve R dirençtir (Ohm)."
            matchesAny(lower, "pisagor") ->
                "📐 Pisagor Teoremi: Dik bir üçgende a² + b² = c² (c hipotenüstür)."
            matchesAny(lower, "türkiye'nin başkenti", "başkent") ->
                "🇹🇷 Türkiye Cumhuriyeti'nin başkenti Ankara'dır (13 Ekim 1923)."
            matchesAny(lower, "suyun formülü", "h2o") ->
                "💧 Suyun kimyasal formülü H₂O'dur; iki hidrojen ve bir oksijen atomundan oluşur."
            matchesAny(lower, "ders çalışma", "verimli çalışma", "pomodoro") ->
                "📚 Verimli Çalışma İpucu (Pomodoro Tekniği):\n1. 25 dakika kesintisiz odaklanın.\n2. 5 dakika kısa mola verin.\n3. 4 tur sonunda 15-20 dakika uzun mola yapın."
            else -> null
        }
    }

    private fun tokenize(text: String): List<String> =
        text.lowercase(trLocale)
            .split(Regex("[^a-zçğıöşü0-9]+"))
            .filter { it.isNotBlank() }

    private fun matchesAny(text: String, vararg needles: String): Boolean =
        needles.any { text.contains(it) }

    private fun normalizeUnit(u: String): String = when (u) {
        "kilometre" -> "km"
        "metre" -> "m"
        "gram" -> "g"
        "celsius" -> "c"
        "fahrenheit" -> "f"
        else -> u
    }

    private fun convertUnit(v: Double, from: String, to: String): Double? = when (from to to) {
        "km" to "mil" -> v * 0.621371
        "mil" to "km" -> v * 1.60934
        "km" to "m" -> v * 1000.0
        "m" to "km" -> v / 1000.0
        "m" to "cm" -> v * 100.0
        "cm" to "m" -> v / 100.0
        "kg" to "g" -> v * 1000.0
        "g" to "kg" -> v / 1000.0
        "c" to "f" -> (v * 9.0 / 5.0) + 32.0
        "f" to "c" -> (v - 32.0) * 5.0 / 9.0
        "gb" to "mb" -> v * 1024.0
        "mb" to "gb" -> v / 1024.0
        "saat" to "dakika" -> v * 60.0
        "dakika" to "saat" -> v / 60.0
        else -> null
    }

    private fun formatNum(value: Double): String {
        val rounded = value.toLong()
        return if (value == rounded.toDouble()) {
            rounded.toString()
        } else {
            String.format(Locale.US, "%.4f", value).trimEnd('0').trimEnd('.')
        }
    }

    private class MathParser(private val input: String) {
        private var pos = -1
        private var ch = 0

        private fun nextChar() {
            ch = if (++pos < input.length) input[pos].code else -1
        }

        private fun eat(charToEat: Int): Boolean {
            while (ch == ' '.code) nextChar()
            if (ch == charToEat) {
                nextChar()
                return true
            }
            return false
        }

        fun parse(): Double {
            nextChar()
            val x = parseExpression()
            if (pos < input.length) throw IllegalArgumentException("Unexpected char")
            return x
        }

        private fun parseExpression(): Double {
            var x = parseTerm()
            while (true) {
                x = when {
                    eat('+'.code) -> x + parseTerm()
                    eat('-'.code) -> x - parseTerm()
                    else -> return x
                }
            }
        }

        private fun parseTerm(): Double {
            var x = parseFactor()
            while (true) {
                x = when {
                    eat('*'.code) -> x * parseFactor()
                    eat('/'.code) -> x / parseFactor()
                    else -> return x
                }
            }
        }

        private fun parseFactor(): Double {
            if (eat('+'.code)) return parseFactor()
            if (eat('-'.code)) return -parseFactor()

            var x: Double
            val startPos = pos
            if (eat('('.code)) {
                x = parseExpression()
                eat(')'.code)
            } else if (ch in '0'.code..'9'.code || ch == '.'.code) {
                while (ch in '0'.code..'9'.code || ch == '.'.code) nextChar()
                x = input.substring(startPos, pos).toDouble()
            } else if (ch in 'a'.code..'z'.code || ch in 'A'.code..'Z'.code) {
                while (ch in 'a'.code..'z'.code || ch in 'A'.code..'Z'.code) nextChar()
                val func = input.substring(startPos, pos).lowercase()
                x = parseFactor()
                x = when (func) {
                    "sqrt" -> sqrt(x)
                    else -> throw IllegalArgumentException("Unknown function: $func")
                }
            } else {
                throw IllegalArgumentException("Unexpected char")
            }

            if (eat('^'.code)) x = x.pow(parseFactor())
            return x
        }
    }
}
