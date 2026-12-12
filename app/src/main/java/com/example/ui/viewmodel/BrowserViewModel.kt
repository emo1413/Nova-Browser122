package com.example.ui.viewmodel

import android.app.Application
import android.webkit.CookieManager
import android.webkit.WebStorage
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiBrowserAction
import com.example.ai.NovaLocalAiEngine
import com.example.ai.PageSnapshot
import com.example.browser.UrlUtils
import com.example.data.local.AiChatMessageEntity
import com.example.data.local.BookmarkEntity
import com.example.data.local.BrowserPreferences
import com.example.data.local.BrowserSettings
import com.example.data.local.DownloadRecordEntity
import com.example.data.local.HistoryEntity
import com.example.data.local.NovaDatabase
import com.example.data.local.SearchEngine
import com.example.data.repository.BrowserRepository
import com.example.ui.theme.ThemePreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class BrowserTab(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "Yeni Sekme",
    val url: String = UrlUtils.NOVA_HOME_URL,
    val isIncognito: Boolean = false,
    val isDesktopMode: Boolean = false,
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val blockedTrackersOnPage: Int = 0,
    val pageSnapshot: PageSnapshot? = null
)

enum class BrowserOverlay {
    NONE,
    TABS,
    AI_CHAT,
    BOOKMARKS,
    HISTORY,
    DOWNLOADS,
    SETTINGS_ABOUT
}

sealed interface WebViewCommand {
    val tabId: String

    data class LoadUrl(override val tabId: String, val url: String) : WebViewCommand
    data class GoBack(override val tabId: String) : WebViewCommand
    data class GoForward(override val tabId: String) : WebViewCommand
    data class Reload(override val tabId: String) : WebViewCommand
    data class StopLoading(override val tabId: String) : WebViewCommand
    data class FindInPage(override val tabId: String, val query: String) : WebViewCommand
    data class FindNext(override val tabId: String, val forward: Boolean) : WebViewCommand
    data class ClearFind(override val tabId: String) : WebViewCommand
    data class ExtractSnapshot(override val tabId: String) : WebViewCommand
    data class DestroyTab(override val tabId: String) : WebViewCommand
}

class BrowserViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: BrowserRepository

    init {
        val db = NovaDatabase.getInstance(application)
        val prefs = BrowserPreferences(application)
        repository = BrowserRepository(db.browserDao(), prefs)
        viewModelScope.launch {
            repository.ensureStarterData()
        }
    }

    private val _tabs = MutableStateFlow(listOf(BrowserTab()))
    val tabs: StateFlow<List<BrowserTab>> = _tabs.asStateFlow()

    private val _activeTabId = MutableStateFlow(_tabs.value.first().id)
    val activeTabId: StateFlow<String> = _activeTabId.asStateFlow()

    val activeTab: StateFlow<BrowserTab> = combine(_tabs, _activeTabId) { tabList, id ->
        tabList.firstOrNull { it.id == id } ?: tabList.first()
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = _tabs.value.first()
    )

    val settings: StateFlow<BrowserSettings> = repository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = BrowserSettings()
    )

    val bookmarks: StateFlow<List<BookmarkEntity>> = repository.bookmarks.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val history: StateFlow<List<HistoryEntity>> = repository.history.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val aiMessages: StateFlow<List<AiChatMessageEntity>> = repository.aiMessages.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val downloads: StateFlow<List<DownloadRecordEntity>> = repository.downloads.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val isCurrentPageBookmarked: StateFlow<Boolean> = combine(activeTab, bookmarks) { tab, list ->
        !UrlUtils.isHomeUrl(tab.url) && list.any { it.url == tab.url }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = false
    )

    private val _overlay = MutableStateFlow(BrowserOverlay.NONE)
    val overlay: StateFlow<BrowserOverlay> = _overlay.asStateFlow()

    private val _findInPageVisible = MutableStateFlow(false)
    val findInPageVisible: StateFlow<Boolean> = _findInPageVisible.asStateFlow()

    private val _findQuery = MutableStateFlow("")
    val findQuery: StateFlow<String> = _findQuery.asStateFlow()

    private val _findMatchInfo = MutableStateFlow("")
    val findMatchInfo: StateFlow<String> = _findMatchInfo.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _commands = MutableSharedFlow<WebViewCommand>(extraBufferCapacity = 32)
    val commands: SharedFlow<WebViewCommand> = _commands.asSharedFlow()

    fun openOverlay(target: BrowserOverlay) {
        _overlay.value = target
        if (target == BrowserOverlay.AI_CHAT) {
            val tab = activeTab.value
            if (!UrlUtils.isHomeUrl(tab.url)) {
                _commands.tryEmit(WebViewCommand.ExtractSnapshot(tab.id))
            }
        }
    }

    fun closeOverlay() {
        _overlay.value = BrowserOverlay.NONE
    }

    fun navigateInput(rawInput: String) {
        val current = activeTab.value
        val resolved = UrlUtils.resolveInputToUrl(rawInput, settings.value.searchEngine)
        loadUrlInTab(current.id, resolved)
    }

    fun loadUrlInTab(tabId: String, url: String) {
        updateTab(tabId) {
            it.copy(
                url = url,
                title = if (UrlUtils.isHomeUrl(url)) {
                    if (it.isIncognito) "Gizli Sekme" else "Yeni Sekme"
                } else {
                    UrlUtils.extractHost(url)
                },
                blockedTrackersOnPage = 0,
                isLoading = !UrlUtils.isHomeUrl(url),
                progress = if (UrlUtils.isHomeUrl(url)) 0 else 10
            )
        }
        if (!UrlUtils.isHomeUrl(url)) {
            _commands.tryEmit(WebViewCommand.LoadUrl(tabId, url))
        }
    }

    fun goHome() {
        val tab = activeTab.value
        updateTab(tab.id) {
            it.copy(
                url = UrlUtils.NOVA_HOME_URL,
                title = if (it.isIncognito) "Gizli Sekme" else "Yeni Sekme",
                isLoading = false,
                progress = 0,
                blockedTrackersOnPage = 0,
                pageSnapshot = null
            )
        }
    }

    fun goBack() {
        val tab = activeTab.value
        if (!UrlUtils.isHomeUrl(tab.url) && tab.canGoBack) {
            _commands.tryEmit(WebViewCommand.GoBack(tab.id))
        } else if (!UrlUtils.isHomeUrl(tab.url)) {
            goHome()
        }
    }

    fun goForward() {
        val tab = activeTab.value
        if (!UrlUtils.isHomeUrl(tab.url) && tab.canGoForward) {
            _commands.tryEmit(WebViewCommand.GoForward(tab.id))
        }
    }

    fun reloadOrStop() {
        val tab = activeTab.value
        if (UrlUtils.isHomeUrl(tab.url)) return
        if (tab.isLoading) {
            _commands.tryEmit(WebViewCommand.StopLoading(tab.id))
        } else {
            _commands.tryEmit(WebViewCommand.Reload(tab.id))
        }
    }

    fun createNewTab(incognito: Boolean = false, initialUrl: String = UrlUtils.NOVA_HOME_URL) {
        val newTab = BrowserTab(
            title = if (incognito) "Gizli Sekme" else "Yeni Sekme",
            url = initialUrl,
            isIncognito = incognito,
            isDesktopMode = settings.value.desktopModeDefault
        )
        _tabs.update { it + newTab }
        _activeTabId.value = newTab.id
        _overlay.value = BrowserOverlay.NONE
        if (!UrlUtils.isHomeUrl(initialUrl)) {
            _commands.tryEmit(WebViewCommand.LoadUrl(newTab.id, initialUrl))
        }
    }

    fun selectTab(tabId: String) {
        if (_tabs.value.any { it.id == tabId }) {
            _activeTabId.value = tabId
            _overlay.value = BrowserOverlay.NONE
        }
    }

    fun closeTab(tabId: String) {
        val currentList = _tabs.value
        _commands.tryEmit(WebViewCommand.DestroyTab(tabId))
        if (currentList.size <= 1) {
            val fresh = BrowserTab(isDesktopMode = settings.value.desktopModeDefault)
            _tabs.value = listOf(fresh)
            _activeTabId.value = fresh.id
            return
        }
        val index = currentList.indexOfFirst { it.id == tabId }
        val updated = currentList.filterNot { it.id == tabId }
        _tabs.value = updated
        if (_activeTabId.value == tabId) {
            val nextIdx = (index - 1).coerceIn(0, updated.lastIndex)
            _activeTabId.value = updated[nextIdx].id
        }
    }

    fun closeAllTabs() {
        _tabs.value.forEach { _commands.tryEmit(WebViewCommand.DestroyTab(it.id)) }
        val fresh = BrowserTab(isDesktopMode = settings.value.desktopModeDefault)
        _tabs.value = listOf(fresh)
        _activeTabId.value = fresh.id
        _overlay.value = BrowserOverlay.NONE
    }

    fun toggleDesktopMode() {
        val tab = activeTab.value
        val next = !tab.isDesktopMode
        updateTab(tab.id) { it.copy(isDesktopMode = next) }
        if (!UrlUtils.isHomeUrl(tab.url)) {
            _commands.tryEmit(WebViewCommand.Reload(tab.id))
        }
        showStatus(if (next) "Masaüstü sitesi etkinleştirildi" else "Mobil görünüme dönüldü")
    }

    fun toggleCurrentBookmark() {
        val tab = activeTab.value
        if (UrlUtils.isHomeUrl(tab.url)) {
            showStatus("Başlangıç sayfası yer imlerine eklenemez")
            return
        }
        val alreadySaved = isCurrentPageBookmarked.value
        viewModelScope.launch {
            repository.toggleBookmark(tab.title, tab.url, alreadySaved)
            showStatus(if (alreadySaved) "Yer imlerinden kaldırıldı" else "Yer imlerine eklendi")
        }
    }

    fun deleteBookmark(id: Int) {
        viewModelScope.launch { repository.deleteBookmarkById(id) }
    }

    fun deleteHistoryItem(id: Int) {
        viewModelScope.launch { repository.deleteHistoryById(id) }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
            showStatus("Tarama geçmişi temizlendi")
        }
    }

    fun clearAllBrowsingData() {
        viewModelScope.launch {
            repository.clearHistory()
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
            WebStorage.getInstance().deleteAllData()
            showStatus("Geçmiş, çerezler ve site verileri temizlendi")
        }
    }

    fun recordDownload(fileName: String, url: String, mimeType: String, status: String) {
        viewModelScope.launch {
            repository.recordDownload(fileName, url, mimeType, status)
            showStatus("$fileName: $status")
        }
    }

    fun deleteDownload(id: Int) {
        viewModelScope.launch { repository.deleteDownloadById(id) }
    }

    fun clearDownloads() {
        viewModelScope.launch { repository.clearDownloads() }
    }

    fun toggleFindInPage(show: Boolean) {
        _findInPageVisible.value = show
        if (!show) {
            _findQuery.value = ""
            _findMatchInfo.value = ""
            _commands.tryEmit(WebViewCommand.ClearFind(activeTab.value.id))
        }
    }

    fun updateFindQuery(query: String) {
        _findQuery.value = query
        if (query.isBlank()) {
            _findMatchInfo.value = ""
            _commands.tryEmit(WebViewCommand.ClearFind(activeTab.value.id))
        } else {
            _commands.tryEmit(WebViewCommand.FindInPage(activeTab.value.id, query))
        }
    }

    fun findNext(forward: Boolean) {
        _commands.tryEmit(WebViewCommand.FindNext(activeTab.value.id, forward))
    }

    fun onFindResult(activeIndex: Int, totalMatches: Int) {
        _findMatchInfo.value = if (totalMatches > 0) "${activeIndex + 1}/$totalMatches" else "0/0"
    }

    // WebView callbacks
    fun onPageStarted(tabId: String, url: String) {
        updateTab(tabId) {
            it.copy(
                url = url,
                isLoading = true,
                progress = 15,
                blockedTrackersOnPage = 0
            )
        }
    }

    fun onProgressChanged(tabId: String, progress: Int, canGoBack: Boolean, canGoForward: Boolean) {
        updateTab(tabId) {
            it.copy(
                progress = progress,
                isLoading = progress < 100,
                canGoBack = canGoBack,
                canGoForward = canGoForward
            )
        }
    }

    fun onTitleReceived(tabId: String, title: String) {
        if (title.isBlank()) return
        updateTab(tabId) { it.copy(title = title) }
    }

    fun onPageFinished(tabId: String, url: String, title: String?, canGoBack: Boolean, canGoForward: Boolean) {
        val resolvedTitle = title?.takeIf { it.isNotBlank() } ?: UrlUtils.extractHost(url)
        updateTab(tabId) {
            it.copy(
                url = url,
                title = resolvedTitle,
                isLoading = false,
                progress = 100,
                canGoBack = canGoBack,
                canGoForward = canGoForward
            )
        }
        val tab = _tabs.value.firstOrNull { it.id == tabId }
        if (tab != null && !tab.isIncognito && !UrlUtils.isHomeUrl(url)) {
            viewModelScope.launch {
                repository.recordHistory(resolvedTitle, url)
            }
        }
        _commands.tryEmit(WebViewCommand.ExtractSnapshot(tabId))
    }

    fun onTrackerBlocked(tabId: String) {
        updateTab(tabId) { it.copy(blockedTrackersOnPage = it.blockedTrackersOnPage + 1) }
        viewModelScope.launch {
            repository.incrementTrackersBlocked(1)
        }
    }

    fun onPageSnapshotCaptured(tabId: String, snapshot: PageSnapshot) {
        updateTab(tabId) { it.copy(pageSnapshot = snapshot) }
    }

    // Settings mutations
    fun setSearchEngine(engine: SearchEngine) {
        viewModelScope.launch { repository.setSearchEngine(engine) }
    }

    fun setTrackerShield(enabled: Boolean) {
        viewModelScope.launch {
            repository.setTrackerShield(enabled)
            showStatus(if (enabled) "İzleyici Kalkanı aktif" else "İzleyici Kalkanı devre dışı")
        }
    }

    fun setJavaScriptEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setJavaScriptEnabled(enabled)
            val tab = activeTab.value
            if (!UrlUtils.isHomeUrl(tab.url)) {
                _commands.tryEmit(WebViewCommand.Reload(tab.id))
            }
        }
    }

    fun setDesktopModeDefault(enabled: Boolean) {
        viewModelScope.launch { repository.setDesktopModeDefault(enabled) }
    }

    fun setThemePreference(theme: ThemePreference) {
        viewModelScope.launch { repository.setThemePreference(theme) }
    }

    // Offline Nova AI Chat
    fun sendAiMessage(prompt: String) {
        val clean = prompt.trim()
        if (clean.isEmpty()) return
        val tab = activeTab.value
        val snapshot = tab.pageSnapshot ?: PageSnapshot(title = tab.title, url = tab.url)

        viewModelScope.launch {
            repository.addAiMessage(
                AiChatMessageEntity(
                    isUser = true,
                    text = clean,
                    pageContextTitle = tab.title,
                    pageContextUrl = tab.url
                )
            )

            val reply = withContext(Dispatchers.Default) {
                NovaLocalAiEngine.processPrompt(clean, snapshot)
            }

            executeAiAction(reply.action)

            repository.addAiMessage(
                AiChatMessageEntity(
                    isUser = false,
                    text = reply.text,
                    pageContextTitle = tab.title,
                    pageContextUrl = tab.url,
                    actionLabel = reply.actionLabel
                )
            )
        }
    }

    fun clearAiChat() {
        viewModelScope.launch { repository.clearAiMessages() }
    }

    private fun executeAiAction(action: AiBrowserAction?) {
        when (action) {
            is AiBrowserAction.OpenUrl -> {
                loadUrlInTab(activeTab.value.id, action.url)
                _overlay.value = BrowserOverlay.NONE
            }
            is AiBrowserAction.NewTab -> {
                createNewTab(incognito = action.incognito)
            }
            AiBrowserAction.BookmarkCurrentPage -> {
                val tab = activeTab.value
                if (!UrlUtils.isHomeUrl(tab.url) && !isCurrentPageBookmarked.value) {
                    viewModelScope.launch {
                        repository.addBookmark(tab.title, tab.url, "Nova AI")
                    }
                }
            }
            AiBrowserAction.ToggleDesktopMode -> toggleDesktopMode()
            AiBrowserAction.ToggleTrackerShield -> setTrackerShield(!settings.value.trackerShieldEnabled)
            AiBrowserAction.ClearHistory -> clearHistory()
            AiBrowserAction.SummarizeCurrentPage -> {
                _commands.tryEmit(WebViewCommand.ExtractSnapshot(activeTab.value.id))
            }
            null -> Unit
        }
    }

    fun showStatus(message: String) {
        _statusBanner.value = message
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    private fun updateTab(tabId: String, transform: (BrowserTab) -> BrowserTab) {
        _tabs.update { list ->
            list.map { if (it.id == tabId) transform(it) else it }
        }
    }
}
