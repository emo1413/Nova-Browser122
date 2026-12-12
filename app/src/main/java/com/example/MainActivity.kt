package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.browser.UrlUtils
import com.example.ui.components.NovaWebViewContainer
import com.example.ui.screens.AiChatOverlay
import com.example.ui.screens.BookmarksOverlay
import com.example.ui.screens.DownloadsOverlay
import com.example.ui.screens.HistoryOverlay
import com.example.ui.screens.NovaBottomNavigationBar
import com.example.ui.screens.NovaHomeScreen
import com.example.ui.screens.NovaTopOmniboxBar
import com.example.ui.screens.SettingsAndAboutOverlay
import com.example.ui.screens.TabSwitcherOverlay
import com.example.ui.theme.NovaBrowserTheme
import com.example.ui.viewmodel.BrowserOverlay
import com.example.ui.viewmodel.BrowserViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NovaBrowserApp()
        }
    }
}

@Composable
fun NovaBrowserApp(viewModel: BrowserViewModel = viewModel()) {
    val context = LocalContext.current
    val tabs by viewModel.tabs.collectAsStateWithLifecycle()
    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val aiMessages by viewModel.aiMessages.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val isBookmarked by viewModel.isCurrentPageBookmarked.collectAsStateWithLifecycle()
    val overlay by viewModel.overlay.collectAsStateWithLifecycle()
    val findVisible by viewModel.findInPageVisible.collectAsStateWithLifecycle()
    val findQuery by viewModel.findQuery.collectAsStateWithLifecycle()
    val findMatchInfo by viewModel.findMatchInfo.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    var omniboxFocusTrigger by remember { mutableIntStateOf(0) }
    var showSecurityDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearStatusBanner()
    }

    val isHome = UrlUtils.isHomeUrl(activeTab.url)

    BackHandler(enabled = findVisible || !isHome) {
        when {
            findVisible -> viewModel.toggleFindInPage(false)
            !isHome -> viewModel.goBack()
        }
    }

    NovaBrowserTheme(
        themePreference = settings.themePreference,
        isIncognito = activeTab.isIncognito
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    NovaTopOmniboxBar(
                        activeTab = activeTab,
                        tabCount = tabs.size,
                        settings = settings,
                        isBookmarked = isBookmarked,
                        omniboxFocusTrigger = omniboxFocusTrigger,
                        findInPageVisible = findVisible,
                        findQuery = findQuery,
                        findMatchInfo = findMatchInfo,
                        onNavigateInput = viewModel::navigateInput,
                        onToggleBookmark = viewModel::toggleCurrentBookmark,
                        onOpenTabs = { viewModel.openOverlay(BrowserOverlay.TABS) },
                        onNewTab = { inc -> viewModel.createNewTab(incognito = inc) },
                        onOpenOverlay = viewModel::openOverlay,
                        onToggleDesktopMode = viewModel::toggleDesktopMode,
                        onToggleTrackerShield = { viewModel.setTrackerShield(!settings.trackerShieldEnabled) },
                        onToggleFindInPage = viewModel::toggleFindInPage,
                        onUpdateFindQuery = viewModel::updateFindQuery,
                        onFindNext = viewModel::findNext,
                        onSharePage = {
                            if (!isHome) {
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, activeTab.title)
                                    putExtra(Intent.EXTRA_TEXT, activeTab.url)
                                }
                                context.startActivity(Intent.createChooser(intent, "Bağlantıyı Paylaş"))
                            }
                        },
                        onShowSecurityInfo = { showSecurityDialog = true }
                    )
                },
                bottomBar = {
                    NovaBottomNavigationBar(
                        activeTab = activeTab,
                        onBack = viewModel::goBack,
                        onForward = viewModel::goForward,
                        onOpenAi = { viewModel.openOverlay(BrowserOverlay.AI_CHAT) },
                        onReloadOrStop = viewModel::reloadOrStop,
                        onHome = viewModel::goHome
                    )
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    NovaWebViewContainer(
                        activeTab = activeTab,
                        settings = settings,
                        commands = viewModel.commands,
                        onPageStarted = viewModel::onPageStarted,
                        onProgressChanged = viewModel::onProgressChanged,
                        onTitleReceived = viewModel::onTitleReceived,
                        onPageFinished = viewModel::onPageFinished,
                        onTrackerBlocked = viewModel::onTrackerBlocked,
                        onPageSnapshotCaptured = viewModel::onPageSnapshotCaptured,
                        onFindResult = viewModel::onFindResult,
                        onDownloadStarted = viewModel::recordDownload
                    )
                    if (isHome) {
                        NovaHomeScreen(
                            isIncognito = activeTab.isIncognito,
                            settings = settings,
                            bookmarks = bookmarks,
                            onOpenUrl = { url -> viewModel.loadUrlInTab(activeTab.id, url) },
                            onFocusSearch = { omniboxFocusTrigger++ },
                            onOpenAiWithPrompt = { prefill ->
                                viewModel.openOverlay(BrowserOverlay.AI_CHAT)
                                if (!prefill.isNullOrBlank()) {
                                    viewModel.sendAiMessage(prefill)
                                }
                            },
                            onOpenAbout = { viewModel.openOverlay(BrowserOverlay.SETTINGS_ABOUT) }
                        )
                    }
                }
            }

            // Full-screen Chrome-style Overlays
            AnimatedVisibility(
                visible = overlay == BrowserOverlay.TABS,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                TabSwitcherOverlay(
                    tabs = tabs,
                    activeTabId = activeTab.id,
                    onSelectTab = viewModel::selectTab,
                    onCloseTab = viewModel::closeTab,
                    onNewTab = { inc -> viewModel.createNewTab(incognito = inc) },
                    onCloseAllTabs = viewModel::closeAllTabs,
                    onDismiss = viewModel::closeOverlay
                )
            }

            AnimatedVisibility(
                visible = overlay == BrowserOverlay.AI_CHAT,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                AiChatOverlay(
                    messages = aiMessages,
                    activeTab = activeTab,
                    onSendMessage = viewModel::sendAiMessage,
                    onClearChat = viewModel::clearAiChat,
                    onDismiss = viewModel::closeOverlay
                )
            }

            AnimatedVisibility(
                visible = overlay == BrowserOverlay.BOOKMARKS,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                BookmarksOverlay(
                    bookmarks = bookmarks,
                    onOpenUrl = { url -> viewModel.loadUrlInTab(activeTab.id, url) },
                    onDeleteBookmark = viewModel::deleteBookmark,
                    onDismiss = viewModel::closeOverlay
                )
            }

            AnimatedVisibility(
                visible = overlay == BrowserOverlay.HISTORY,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                HistoryOverlay(
                    history = history,
                    onOpenUrl = { url -> viewModel.loadUrlInTab(activeTab.id, url) },
                    onDeleteHistory = viewModel::deleteHistoryItem,
                    onClearAll = viewModel::clearHistory,
                    onDismiss = viewModel::closeOverlay
                )
            }

            AnimatedVisibility(
                visible = overlay == BrowserOverlay.DOWNLOADS,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                DownloadsOverlay(
                    downloads = downloads,
                    onDeleteDownload = viewModel::deleteDownload,
                    onClearAll = viewModel::clearDownloads,
                    onDismiss = viewModel::closeOverlay
                )
            }

            AnimatedVisibility(
                visible = overlay == BrowserOverlay.SETTINGS_ABOUT,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                SettingsAndAboutOverlay(
                    settings = settings,
                    onSelectSearchEngine = viewModel::setSearchEngine,
                    onSelectTheme = viewModel::setThemePreference,
                    onToggleTrackerShield = viewModel::setTrackerShield,
                    onToggleJavaScript = viewModel::setJavaScriptEnabled,
                    onToggleDesktopDefault = viewModel::setDesktopModeDefault,
                    onClearAllData = viewModel::clearAllBrowsingData,
                    onDismiss = viewModel::closeOverlay
                )
            }

            // Security & Privacy Info Dialog
            if (showSecurityDialog) {
                AlertDialog(
                    onDismissRequest = { showSecurityDialog = false },
                    title = {
                        Text(
                            when {
                                activeTab.isIncognito -> "Gizli Sekme Koruması"
                                isHome -> "Nova Güvenlik Merkezi"
                                UrlUtils.isSecureHttps(activeTab.url) -> "Güvenli HTTPS Bağlantısı"
                                else -> "Şifresiz HTTP Bağlantısı"
                            }
                        )
                    },
                    text = {
                        Column {
                            Text(
                                text = when {
                                    isHome -> "Nova Başlangıç Sayfası tamamen yereldir ve hiçbir harici API bağlantısı kurmaz."
                                    UrlUtils.isSecureHttps(activeTab.url) -> "Bu site ile aranızdaki bağlantı şifrelenmektedir."
                                    else -> "Bu site şifresiz bağlantı kullanıyor. Hassas bilgilerinizi paylaşmayın."
                                }
                            )
                            Text(
                                text = "\nBu sayfada engellenen izleyici: ${activeTab.blockedTrackersOnPage}\nToplam engellenen: ${settings.totalTrackersBlocked}"
                            )
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showSecurityDialog = false }) {
                            Text("Tamam")
                        }
                    }
                )
            }
        }
    }
}
