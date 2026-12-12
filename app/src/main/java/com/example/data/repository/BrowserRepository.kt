package com.example.data.repository

import com.example.data.local.AiChatMessageEntity
import com.example.data.local.BookmarkEntity
import com.example.data.local.BrowserDao
import com.example.data.local.BrowserPreferences
import com.example.data.local.BrowserSettings
import com.example.data.local.DownloadRecordEntity
import com.example.data.local.HistoryEntity
import com.example.data.local.SearchEngine
import com.example.ui.theme.ThemePreference
import kotlinx.coroutines.flow.Flow

class BrowserRepository(
    private val dao: BrowserDao,
    private val preferences: BrowserPreferences
) {
    val bookmarks: Flow<List<BookmarkEntity>> = dao.observeBookmarks()
    val history: Flow<List<HistoryEntity>> = dao.observeHistory()
    val aiMessages: Flow<List<AiChatMessageEntity>> = dao.observeAiMessages()
    val downloads: Flow<List<DownloadRecordEntity>> = dao.observeDownloads()
    val settings: Flow<BrowserSettings> = preferences.settingsFlow

    fun isBookmarked(url: String): Flow<Boolean> = dao.isBookmarked(url)

    suspend fun toggleBookmark(title: String, url: String, currentlyBookmarked: Boolean) {
        if (url.isBlank() || url.startsWith("nova://")) return
        if (currentlyBookmarked) {
            dao.deleteBookmarkByUrl(url)
        } else {
            dao.insertBookmark(
                BookmarkEntity(
                    title = title.ifBlank { url },
                    url = url,
                    category = "Favori"
                )
            )
        }
    }

    suspend fun addBookmark(title: String, url: String, category: String = "Genel") {
        if (url.isBlank()) return
        dao.insertBookmark(BookmarkEntity(title = title.ifBlank { url }, url = url, category = category))
    }

    suspend fun deleteBookmarkById(id: Int) = dao.deleteBookmarkById(id)

    suspend fun recordHistory(title: String, url: String) {
        if (url.isBlank() || url.startsWith("nova://") || url == "about:blank") return
        dao.insertHistory(
            HistoryEntity(
                title = title.ifBlank { url },
                url = url
            )
        )
    }

    suspend fun deleteHistoryById(id: Int) = dao.deleteHistoryById(id)

    suspend fun clearHistory() = dao.clearHistory()

    suspend fun addAiMessage(message: AiChatMessageEntity) = dao.insertAiMessage(message)

    suspend fun clearAiMessages() = dao.clearAiMessages()

    suspend fun recordDownload(fileName: String, url: String, mimeType: String, status: String) {
        dao.insertDownload(
            DownloadRecordEntity(
                fileName = fileName,
                url = url,
                mimeType = mimeType,
                status = status
            )
        )
    }

    suspend fun deleteDownloadById(id: Int) = dao.deleteDownloadById(id)

    suspend fun clearDownloads() = dao.clearDownloads()

    suspend fun setSearchEngine(engine: SearchEngine) = preferences.setSearchEngine(engine)
    suspend fun setTrackerShield(enabled: Boolean) = preferences.setTrackerShield(enabled)
    suspend fun setJavaScriptEnabled(enabled: Boolean) = preferences.setJavaScriptEnabled(enabled)
    suspend fun setDesktopModeDefault(enabled: Boolean) = preferences.setDesktopModeDefault(enabled)
    suspend fun setThemePreference(theme: ThemePreference) = preferences.setThemePreference(theme)
    suspend fun incrementTrackersBlocked(count: Int = 1) = preferences.incrementTrackersBlocked(count)

    suspend fun ensureStarterData() {
        if (dao.getBookmarkCount() == 0) {
            val starterBookmarks = listOf(
                BookmarkEntity(title = "T.C. Millî Eğitim Bakanlığı", url = "https://www.meb.gov.tr", category = "Eğitim"),
                BookmarkEntity(title = "EBA Eğitim Bilişim Ağı", url = "https://www.eba.gov.tr", category = "Eğitim"),
                BookmarkEntity(title = "TÜBİTAK", url = "https://www.tubitak.gov.tr", category = "Bilim"),
                BookmarkEntity(title = "Vikipedi Türkçe", url = "https://tr.wikipedia.org", category = "Bilgi"),
                BookmarkEntity(title = "TDK Sözlük", url = "https://sozluk.gov.tr", category = "Kaynak"),
                BookmarkEntity(title = "GitHub", url = "https://github.com", category = "Yazılım")
            )
            starterBookmarks.forEach { dao.insertBookmark(it) }
        }
    }
}
