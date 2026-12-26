package com.lowindex

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.lowindex.core.feedback.ProvideTactileEngine
import com.lowindex.data.AppThemeMode
import com.lowindex.data.Article
import com.lowindex.data.ArticleSummary
import com.lowindex.data.FallbackResult
import com.lowindex.data.LowindexRepository
import com.lowindex.data.PackStats
import com.lowindex.data.ReaderPrefs
import com.lowindex.data.ReaderViewMode
import com.lowindex.data.SavedEntry
import com.lowindex.ui.index.IndexScreen
import com.lowindex.ui.reader.ReaderScreen
import com.lowindex.ui.saved.SavedScreen
import com.lowindex.ui.theme.LocalLowindexPalette
import com.lowindex.ui.theme.LocalReducedMotion
import com.lowindex.ui.theme.LowindexMotion
import com.lowindex.ui.theme.LowindexTheme
import kotlinx.coroutines.launch

private sealed interface ScreenRoute {
    data object Index : ScreenRoute
    data class Reader(val slug: String) : ScreenRoute
    data object Saved : ScreenRoute
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repo = (application as LowindexApp).repository
        val initialPrefs = repo.loadPrefs()
        applyEdgeToEdge(initialPrefs.themeMode)

        setContent {
            var prefs by remember { mutableStateOf(initialPrefs) }

            LaunchedEffect(prefs.themeMode) {
                applyEdgeToEdge(prefs.themeMode)
            }

            LowindexTheme(
                themeMode = prefs.themeMode,
                fontScale = prefs.fontScale,
                serifBody = prefs.serifBody,
            ) {
                ProvideTactileEngine {
                    LowindexRoot(
                        repo = repo,
                        prefs = prefs,
                        onUpdatePrefs = { updated ->
                            prefs = updated
                            repo.savePrefs(updated)
                        },
                    )
                }
            }
        }
    }

    private fun applyEdgeToEdge(mode: AppThemeMode) {
        val style = if (mode == AppThemeMode.DARK_VOID) {
            SystemBarStyle.dark(Color.TRANSPARENT)
        } else {
            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        }
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }
}

@Composable
private fun LowindexRoot(
    repo: LowindexRepository,
    prefs: ReaderPrefs,
    onUpdatePrefs: (ReaderPrefs) -> Unit,
) {
    val palette = LocalLowindexPalette.current
    val reducedMotion = LocalReducedMotion.current
    val scope = rememberCoroutineScope()
    var route by remember { mutableStateOf<ScreenRoute>(ScreenRoute.Index) }

    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var categories by remember { mutableStateOf(listOf("All")) }
    var articles by remember { mutableStateOf<List<ArticleSummary>>(emptyList()) }
    var recentReads by remember { mutableStateOf<List<SavedEntry>>(emptyList()) }
    var bookmarks by remember { mutableStateOf<List<SavedEntry>>(emptyList()) }
    var stats by remember { mutableStateOf<PackStats?>(null) }

    var activeArticle by remember { mutableStateOf<Article?>(null) }
    var readerMode by remember { mutableStateOf(prefs.defaultView) }
    var isLoadingFullText by remember { mutableStateOf(false) }
    var isActiveBookmarked by remember { mutableStateOf(false) }
    var jumpMenuOpen by remember { mutableStateOf(false) }

    var onlineMatches by remember { mutableStateOf<List<String>>(emptyList()) }
    var isSearchingOnline by remember { mutableStateOf(false) }
    var onlineStatus by remember { mutableStateOf<String?>(null) }

    fun refreshIndex() {
        scope.launch {
            categories = repo.getCategories()
            articles = repo.searchArticles(query, selectedCategory)
            recentReads = repo.getRecentReads(12)
            bookmarks = repo.getBookmarks()
        }
    }

    fun refreshSaved() {
        scope.launch {
            bookmarks = repo.getBookmarks()
            recentReads = repo.getRecentReads(30)
            stats = repo.getStats()
        }
    }

    fun openArticle(slug: String) {
        scope.launch {
            // Load brief fields first without paying zlib decompression cost
            val loaded = repo.getArticleBrief(slug) ?: return@launch
            activeArticle = loaded
            readerMode = prefs.defaultView
            jumpMenuOpen = false
            isActiveBookmarked = repo.isBookmarked(loaded.slug)
            repo.recordRead(loaded)
            route = ScreenRoute.Reader(loaded.slug)
            recentReads = repo.getRecentReads(12)
        }
    }

    // On-demand zlib decompression when switching into Full Text View
    LaunchedEffect(activeArticle?.slug, readerMode) {
        val current = activeArticle
        if (current != null && readerMode == ReaderViewMode.FULL && current.fullSections.isEmpty()) {
            isLoadingFullText = true
            val sections = repo.getArticleFullSections(current.slug)
            if (activeArticle?.slug == current.slug) {
                activeArticle = current.copy(fullSections = sections)
            }
            isLoadingFullText = false
        }
    }

    LaunchedEffect(query, selectedCategory) {
        onlineMatches = emptyList()
        onlineStatus = null
        categories = repo.getCategories()
        articles = repo.searchArticles(query, selectedCategory)
    }

    LaunchedEffect(Unit) {
        recentReads = repo.getRecentReads(12)
        bookmarks = repo.getBookmarks()
        stats = repo.getStats()
    }

    // Layered BackHandler: Jump Menu -> Subscreen -> Active Search Query
    BackHandler(enabled = jumpMenuOpen || route != ScreenRoute.Index || query.isNotEmpty()) {
        when {
            jumpMenuOpen -> jumpMenuOpen = false
            route != ScreenRoute.Index -> {
                route = ScreenRoute.Index
                refreshIndex()
            }
            query.isNotEmpty() -> query = ""
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        Crossfade(
            targetState = route,
            animationSpec = tween(
                durationMillis = if (reducedMotion) 1 else LowindexMotion.MicroMs,
                easing = LowindexMotion.EaseOut,
            ),
            label = "route_crossfade",
        ) { currentRoute ->
            when (currentRoute) {
                ScreenRoute.Index -> IndexScreen(
                    query = query,
                    selectedCategory = selectedCategory,
                    categories = categories,
                    articles = articles,
                    recentReads = recentReads,
                    bookmarkCount = bookmarks.size,
                    onlineMatches = onlineMatches,
                    isSearchingOnline = isSearchingOnline,
                    onlineStatus = onlineStatus,
                    onQueryChange = { query = it },
                    onCategorySelect = { selectedCategory = it },
                    onArticleClick = { openArticle(it) },
                    onRandomClick = {
                        scope.launch {
                            repo.getRandomArticleSlug()?.let { openArticle(it) }
                        }
                    },
                    onSavedClick = {
                        refreshSaved()
                        route = ScreenRoute.Saved
                    },
                    onSearchOnline = {
                        if (query.isBlank()) return@IndexScreen
                        scope.launch {
                            isSearchingOnline = true
                            onlineStatus = null
                            when (val result = repo.searchOnlineFallback(query)) {
                                is FallbackResult.Success -> {
                                    onlineMatches = result.value
                                    onlineStatus = null
                                }
                                is FallbackResult.Offline -> {
                                    onlineMatches = emptyList()
                                    onlineStatus = "Device is offline. Connect briefly to fetch from Wikipedia — saved articles stay offline permanently."
                                }
                                is FallbackResult.NotFound -> {
                                    onlineMatches = emptyList()
                                    onlineStatus = "No Wikipedia articles matched \"$query\"."
                                }
                                is FallbackResult.Failure -> {
                                    onlineMatches = emptyList()
                                    onlineStatus = result.reason
                                }
                            }
                            isSearchingOnline = false
                        }
                    },
                    onFetchOnlineTitle = { title ->
                        scope.launch {
                            isSearchingOnline = true
                            onlineStatus = "Fetching & cleaning $title…"
                            when (val result = repo.fetchAndCacheOnline(title)) {
                                is FallbackResult.Success -> {
                                    val fetched = result.value
                                    onlineStatus = null
                                    onlineMatches = emptyList()
                                    activeArticle = fetched
                                    readerMode = prefs.defaultView
                                    jumpMenuOpen = false
                                    isActiveBookmarked = repo.isBookmarked(fetched.slug)
                                    repo.recordRead(fetched)
                                    route = ScreenRoute.Reader(fetched.slug)
                                    refreshIndex()
                                }
                                is FallbackResult.Offline -> {
                                    onlineStatus = "Device is offline. Reconnect to download \"$title\" into user_data.db."
                                }
                                is FallbackResult.NotFound -> {
                                    onlineStatus = "Could not extract clean text for \"$title\"."
                                }
                                is FallbackResult.Failure -> {
                                    onlineStatus = result.reason
                                }
                            }
                            isSearchingOnline = false
                        }
                    },
                )

                is ScreenRoute.Reader -> {
                    val art = activeArticle
                    if (art != null) {
                        ReaderScreen(
                            article = art,
                            viewMode = readerMode,
                            isLoadingFullText = isLoadingFullText,
                            isBookmarked = isActiveBookmarked,
                            jumpMenuOpen = jumpMenuOpen,
                            onJumpMenuToggle = { jumpMenuOpen = !jumpMenuOpen },
                            onJumpMenuClose = { jumpMenuOpen = false },
                            onBack = {
                                jumpMenuOpen = false
                                route = ScreenRoute.Index
                                refreshIndex()
                            },
                            onViewModeChange = { readerMode = it },
                            onToggleBookmark = {
                                scope.launch {
                                    isActiveBookmarked = repo.toggleBookmark(art)
                                    bookmarks = repo.getBookmarks()
                                }
                            },
                        )
                    }
                }

                ScreenRoute.Saved -> SavedScreen(
                    prefs = prefs,
                    bookmarks = bookmarks,
                    readLog = recentReads,
                    stats = stats,
                    onBack = {
                        route = ScreenRoute.Index
                        refreshIndex()
                    },
                    onArticleClick = { openArticle(it) },
                    onRemoveBookmark = { slug ->
                        scope.launch {
                            repo.removeBookmark(slug)
                            refreshSaved()
                        }
                    },
                    onUpdatePrefs = onUpdatePrefs,
                    onClearReadLog = {
                        scope.launch {
                            repo.clearReadLog()
                            refreshSaved()
                        }
                    },
                )
            }
        }
    }
}
