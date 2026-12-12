package com.example.browser

import com.example.data.local.SearchEngine
import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

object UrlUtils {
    const val NOVA_HOME_URL = "nova://home"

    private val domainRegex = Regex(
        pattern = "^([a-zA-Z0-9-]+\\.)+[a-zA-Z]{2,}(:\\d+)?(/.*)?$"
    )
    private val ipv4Regex = Regex(
        pattern = "^(\\d{1,3}\\.){3}\\d{1,3}(:\\d+)?(/.*)?$"
    )

    fun resolveInputToUrl(rawInput: String, searchEngine: SearchEngine): String {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty() || trimmed.equals(NOVA_HOME_URL, ignoreCase = true)) {
            return NOVA_HOME_URL
        }
        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("about:", ignoreCase = true)
        ) {
            return trimmed
        }
        if (!trimmed.contains(' ') && (domainRegex.matches(trimmed) || ipv4Regex.matches(trimmed) || trimmed.startsWith("localhost"))) {
            val scheme = if (trimmed.startsWith("localhost") || ipv4Regex.matches(trimmed)) "http://" else "https://"
            return "$scheme$trimmed"
        }
        val encoded = URLEncoder.encode(trimmed, StandardCharsets.UTF_8.name())
        return searchEngine.searchUrlTemplate.replace("%s", encoded)
    }

    fun extractHost(url: String): String {
        if (url == NOVA_HOME_URL) return "nova://home"
        return runCatching { URI(url).host.orEmpty().removePrefix("www.") }
            .getOrDefault(url)
            .ifBlank { url }
    }

    fun isSecureHttps(url: String): Boolean =
        url.startsWith("https://", ignoreCase = true)

    fun isHomeUrl(url: String): Boolean =
        url.isBlank() || url.equals(NOVA_HOME_URL, ignoreCase = true)
}
