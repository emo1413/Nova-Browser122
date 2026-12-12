package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.browser.UrlUtils
import com.example.data.local.BrowserSettings
import com.example.ui.theme.NovaAmber
import com.example.ui.theme.NovaEmerald
import com.example.ui.viewmodel.BrowserOverlay
import com.example.ui.viewmodel.BrowserTab

@Composable
fun NovaTopOmniboxBar(
    activeTab: BrowserTab,
    tabCount: Int,
    settings: BrowserSettings,
    isBookmarked: Boolean,
    omniboxFocusTrigger: Int,
    findInPageVisible: Boolean,
    findQuery: String,
    findMatchInfo: String,
    onNavigateInput: (String) -> Unit,
    onToggleBookmark: () -> Unit,
    onOpenTabs: () -> Unit,
    onNewTab: (Boolean) -> Unit,
    onOpenOverlay: (BrowserOverlay) -> Unit,
    onToggleDesktopMode: () -> Unit,
    onToggleTrackerShield: () -> Unit,
    onToggleFindInPage: (Boolean) -> Unit,
    onUpdateFindQuery: (String) -> Unit,
    onFindNext: (Boolean) -> Unit,
    onSharePage: () -> Unit,
    onShowSecurityInfo: () -> Unit
) {
    val isHome = UrlUtils.isHomeUrl(activeTab.url)
    var isFocused by remember { mutableStateOf(false) }
    var textValue by remember { mutableStateOf(if (isHome) "" else activeTab.url) }
    var menuExpanded by remember { mutableStateOf(false) }

    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current

    LaunchedEffect(activeTab.id, activeTab.url, isFocused) {
        if (!isFocused) {
            textValue = if (UrlUtils.isHomeUrl(activeTab.url)) "" else activeTab.url
        }
    }

    LaunchedEffect(omniboxFocusTrigger) {
        if (omniboxFocusTrigger > 0) {
            textValue = if (isHome) "" else activeTab.url
            focusRequester.requestFocus()
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Omnibox Pill
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp),
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(
                        1.dp,
                        if (isFocused) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Security / Incognito / Shield Badge
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable(onClick = onShowSecurityInfo),
                            contentAlignment = Alignment.Center
                        ) {
                            val (icon, tint) = when {
                                activeTab.isIncognito -> Icons.Rounded.VisibilityOff to MaterialTheme.colorScheme.primary
                                isHome -> Icons.Rounded.Shield to if (settings.trackerShieldEnabled) NovaEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                                UrlUtils.isSecureHttps(activeTab.url) -> Icons.Rounded.Lock to NovaEmerald
                                else -> Icons.Rounded.LockOpen to NovaAmber
                            }
                            Icon(
                                imageVector = icon,
                                contentDescription = "Bağlantı ve gizlilik bilgisi",
                                tint = tint,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(4.dp))

                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            val displayPlaceholder = if (isHome) {
                                "Adres yaz veya ${settings.searchEngine.displayName} ile ara"
                            } else {
                                UrlUtils.extractHost(activeTab.url)
                            }

                            BasicTextField(
                                value = if (isFocused) textValue else if (isHome) "" else UrlUtils.extractHost(activeTab.url),
                                onValueChange = { textValue = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.secondary),
                                keyboardOptions = KeyboardOptions(
                                    imeAction = ImeAction.Go,
                                    keyboardType = KeyboardType.Uri
                                ),
                                keyboardActions = KeyboardActions(
                                    onGo = {
                                        onNavigateInput(textValue)
                                        focusManager.clearFocus()
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("omnibox_input")
                                    .focusRequester(focusRequester)
                                    .onFocusChanged { state ->
                                        isFocused = state.isFocused
                                        if (state.isFocused) {
                                            textValue = if (isHome) "" else activeTab.url
                                        }
                                    }
                            )

                            if ((isFocused && textValue.isEmpty()) || (!isFocused && isHome)) {
                                Text(
                                    text = displayPlaceholder,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (isFocused && textValue.isNotEmpty()) {
                            IconButton(
                                onClick = { textValue = "" },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Temizle",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else if (!isHome) {
                            IconButton(
                                onClick = onToggleBookmark,
                                modifier = Modifier
                                    .size(34.dp)
                                    .testTag("bookmark_toggle_button")
                            ) {
                                Icon(
                                    imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                    contentDescription = "Yer imi",
                                    tint = if (isBookmarked) NovaAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                // Tab Switcher Badge [ N ]
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("tab_switcher_button")
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenTabs)
                        .padding(6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .border(
                                width = 2.dp,
                                color = if (activeTab.isIncognito) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                shape = RoundedCornerShape(7.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (tabCount > 99) "99+" else tabCount.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Chrome-Style Overflow Menu
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.testTag("overflow_menu_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Tarayıcı Menüsü"
                        )
                    }

                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Yeni Sekme") },
                            leadingIcon = { Icon(Icons.Rounded.Add, null) },
                            onClick = {
                                menuExpanded = false
                                onNewTab(false)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Yeni Gizli Sekme") },
                            leadingIcon = { Icon(Icons.Rounded.VisibilityOff, null) },
                            onClick = {
                                menuExpanded = false
                                onNewTab(true)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Nova AI Asistan (Çevrimdışı)") },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.AutoAwesome,
                                    null,
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onOpenOverlay(BrowserOverlay.AI_CHAT)
                            }
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("Yer İmleri") },
                            leadingIcon = { Icon(Icons.Rounded.Bookmark, null) },
                            onClick = {
                                menuExpanded = false
                                onOpenOverlay(BrowserOverlay.BOOKMARKS)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Geçmiş") },
                            leadingIcon = { Icon(Icons.Rounded.History, null) },
                            onClick = {
                                menuExpanded = false
                                onOpenOverlay(BrowserOverlay.HISTORY)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("İndirilenler") },
                            leadingIcon = { Icon(Icons.Rounded.Download, null) },
                            onClick = {
                                menuExpanded = false
                                onOpenOverlay(BrowserOverlay.DOWNLOADS)
                            }
                        )
                        if (!isHome) {
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Sayfada Bul") },
                                leadingIcon = { Icon(Icons.Rounded.FindInPage, null) },
                                onClick = {
                                    menuExpanded = false
                                    onToggleFindInPage(true)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Bağlantıyı Paylaş") },
                                leadingIcon = { Icon(Icons.Rounded.Share, null) },
                                onClick = {
                                    menuExpanded = false
                                    onSharePage()
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Masaüstü Sitesi") },
                            leadingIcon = { Icon(Icons.Rounded.Computer, null) },
                            trailingIcon = {
                                if (activeTab.isDesktopMode) {
                                    Icon(Icons.Rounded.Check, null, tint = NovaEmerald)
                                }
                            },
                            onClick = {
                                menuExpanded = false
                                onToggleDesktopMode()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("İzleyici Kalkanı") },
                            leadingIcon = { Icon(Icons.Rounded.Shield, null) },
                            trailingIcon = {
                                if (settings.trackerShieldEnabled) {
                                    Icon(Icons.Rounded.Check, null, tint = NovaEmerald)
                                }
                            },
                            onClick = {
                                menuExpanded = false
                                onToggleTrackerShield()
                            }
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("Ayarlar ve Hakkında") },
                            leadingIcon = { Icon(Icons.Rounded.Settings, null) },
                            onClick = {
                                menuExpanded = false
                                onOpenOverlay(BrowserOverlay.SETTINGS_ABOUT)
                            }
                        )
                    }
                }
            }

            // Find In Page Bar
            AnimatedVisibility(visible = findInPageVisible && !isHome) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BasicTextField(
                        value = findQuery,
                        onValueChange = onUpdateFindQuery,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.secondary),
                        modifier = Modifier.weight(1f),
                        decorationBox = { inner ->
                            Box {
                                if (findQuery.isEmpty()) {
                                    Text(
                                        text = "Sayfada ara...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                inner()
                            }
                        }
                    )
                    if (findMatchInfo.isNotEmpty()) {
                        Text(
                            text = findMatchInfo,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onFindNext(false) }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Önceki")
                    }
                    IconButton(onClick = { onFindNext(true) }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Sonraki")
                    }
                    IconButton(onClick = { onToggleFindInPage(false) }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Sayfada aramayı kapat")
                    }
                }
            }

            // Page Load Progress Indicator
            if (activeTab.isLoading && !isHome) {
                LinearProgressIndicator(
                    progress = { (activeTab.progress / 100f).coerceIn(0.05f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp),
                    color = MaterialTheme.colorScheme.secondary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            } else {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

@Composable
fun NovaBottomNavigationBar(
    activeTab: BrowserTab,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onOpenAi: () -> Unit,
    onReloadOrStop: () -> Unit,
    onHome: () -> Unit
) {
    val isHome = UrlUtils.isHomeUrl(activeTab.url)

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                IconButton(
                    onClick = onBack,
                    enabled = !isHome,
                    modifier = Modifier.testTag("nav_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Geri"
                    )
                }

                IconButton(
                    onClick = onForward,
                    enabled = !isHome && activeTab.canGoForward,
                    modifier = Modifier.testTag("nav_forward_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = "İleri"
                    )
                }

                // Signature Nova AI Pill
                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("nav_ai_button")
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onOpenAi),
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "Nova AI Asistan",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Nova AI",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }

                IconButton(
                    onClick = onReloadOrStop,
                    enabled = !isHome,
                    modifier = Modifier.testTag("nav_reload_button")
                ) {
                    Icon(
                        imageVector = if (activeTab.isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                        contentDescription = if (activeTab.isLoading) "Durdur" else "Yenile"
                    )
                }

                IconButton(
                    onClick = onHome,
                    modifier = Modifier.testTag("nav_home_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Home,
                        contentDescription = "Ana Sayfa"
                    )
                }
            }
        }
    }
}
