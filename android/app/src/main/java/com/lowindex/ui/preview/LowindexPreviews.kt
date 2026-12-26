package com.lowindex.ui.preview

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.lowindex.data.AppThemeMode
import com.lowindex.data.Article
import com.lowindex.data.ArticleSection
import com.lowindex.data.ArticleSummary
import com.lowindex.data.InfoboxRow
import com.lowindex.data.OutlineItem
import com.lowindex.data.PackStats
import com.lowindex.data.ReaderPrefs
import com.lowindex.data.ReaderViewMode
import com.lowindex.data.SavedEntry
import com.lowindex.ui.index.IndexScreen
import com.lowindex.ui.reader.ReaderScreen
import com.lowindex.ui.saved.SavedScreen
import com.lowindex.ui.theme.LowindexTheme

private val sampleArticles = listOf(
    ArticleSummary(
        slug = "Fermi_paradox",
        title = "Fermi paradox",
        category = "Science",
        shortDesc = "Apparent contradiction between high estimates of extraterrestrial life and lack of evidence",
        leadSnippet = "The Fermi paradox is the discrepancy between the lack of conclusive evidence of advanced extraterrestrial life and its apparent likelihood.",
        wordCount = 4820,
    ),
    ArticleSummary(
        slug = "Kintsugi",
        title = "Kintsugi",
        category = "Arts",
        shortDesc = "Japanese art of repairing broken pottery with lacquer dusted with powdered gold",
        leadSnippet = "Kintsugi repairs broken pottery with urushi lacquer dusted with powdered gold.",
        wordCount = 1580,
        isCachedOnline = true,
    ),
)

private val sampleArticle = Article(
    slug = "Fermi_paradox",
    title = "Fermi paradox",
    shortDesc = "Apparent contradiction between high estimates of extraterrestrial life and lack of evidence",
    category = "Science",
    wikiUrl = "https://en.wikipedia.org/wiki/Fermi_paradox",
    leadSummary = "The Fermi paradox is the discrepancy between the lack of conclusive evidence of advanced extraterrestrial life and the apparently high likelihood of its existence.",
    infobox = listOf(
        InfoboxRow("Field", "Astrobiology, cosmology"),
        InfoboxRow("Named after", "Enrico Fermi (1950)"),
        InfoboxRow("Related", "Drake equation, Great Filter"),
    ),
    outline = listOf(
        OutlineItem("Basis of the argument", "The paradox rests on the scale of the observable universe combined with the principle of mediocrity."),
        OutlineItem("The Great Filter", "Robin Hanson proposed that at least one evolutionary step is extraordinarily unlikely."),
    ),
    fullSections = listOf(
        ArticleSection("Overview", "The Fermi paradox is the discrepancy between the lack of conclusive evidence of advanced extraterrestrial life and its apparent likelihood."),
        ArticleSection("Basis of the argument", "The Milky Way contains 100 to 400 billion stars, many billions of years older than the Sun."),
    ),
    wordCount = 4820,
    updatedAt = "2026-12-26T00:00:00Z",
)

@Preview(name = "Index — Dark Void", widthDp = 390, heightDp = 844)
@Composable
private fun PreviewIndexVoid() {
    LowindexTheme(themeMode = AppThemeMode.DARK_VOID) {
        IndexScreen(
            query = "",
            selectedCategory = "All",
            categories = listOf("All", "Science", "History", "Arts"),
            articles = sampleArticles,
            recentReads = listOf(SavedEntry("Fermi_paradox", "Fermi paradox", "Science", 0L)),
            bookmarkCount = 2,
            onlineMatches = emptyList(),
            isSearchingOnline = false,
            onlineStatus = null,
            onQueryChange = {},
            onCategorySelect = {},
            onArticleClick = {},
            onRandomClick = {},
            onSavedClick = {},
            onSearchOnline = {},
            onFetchOnlineTitle = {},
        )
    }
}

@Preview(name = "Brief — Archival Paper", widthDp = 390, heightDp = 844)
@Composable
private fun PreviewBriefPaper() {
    LowindexTheme(themeMode = AppThemeMode.ARCHIVAL_PAPER, serifBody = true) {
        ReaderScreen(
            article = sampleArticle,
            viewMode = ReaderViewMode.BRIEF,
            isLoadingFullText = false,
            isBookmarked = true,
            jumpMenuOpen = false,
            onJumpMenuToggle = {},
            onJumpMenuClose = {},
            onBack = {},
            onViewModeChange = {},
            onToggleBookmark = {},
        )
    }
}

@Preview(name = "Full Text + Jump — Dark Void", widthDp = 390, heightDp = 844)
@Composable
private fun PreviewFullJumpVoid() {
    LowindexTheme(themeMode = AppThemeMode.DARK_VOID) {
        ReaderScreen(
            article = sampleArticle,
            viewMode = ReaderViewMode.FULL,
            isLoadingFullText = false,
            isBookmarked = false,
            jumpMenuOpen = true,
            onJumpMenuToggle = {},
            onJumpMenuClose = {},
            onBack = {},
            onViewModeChange = {},
            onToggleBookmark = {},
        )
    }
}

@Preview(name = "Saved & Settings — Dark Void", widthDp = 390, heightDp = 844)
@Composable
private fun PreviewSavedVoid() {
    LowindexTheme(themeMode = AppThemeMode.DARK_VOID) {
        SavedScreen(
            prefs = ReaderPrefs(),
            bookmarks = listOf(SavedEntry("Fermi_paradox", "Fermi paradox", "Science", 0L)),
            readLog = listOf(SavedEntry("Kintsugi", "Kintsugi", "Arts", 0L)),
            stats = PackStats("1.0.0", "2026-12-26", 1000, 1, 2, 14, 14_800_000L, 64_000L, true),
            onBack = {},
            onArticleClick = {},
            onRemoveBookmark = {},
            onUpdatePrefs = {},
            onClearReadLog = {},
        )
    }
}
