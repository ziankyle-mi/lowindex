package com.lowindex.data

import kotlinx.serialization.Serializable

@Serializable
data class InfoboxRow(
    val label: String,
    val value: String,
)

@Serializable
data class OutlineItem(
    val heading: String,
    val first_sentence: String,
    val level: Int = 2,
)

@Serializable
data class ArticleSection(
    val heading: String,
    val body: String,
    val level: Int = 2,
)

data class ArticleSummary(
    val slug: String,
    val title: String,
    val category: String,
    val shortDesc: String = "",
    val leadSnippet: String,
    val wordCount: Int,
    val isCachedOnline: Boolean = false,
)

data class Article(
    val slug: String,
    val title: String,
    val shortDesc: String = "",
    val category: String,
    val wikiUrl: String,
    val leadSummary: String,
    val infobox: List<InfoboxRow>,
    val outline: List<OutlineItem>,
    val fullSections: List<ArticleSection>,
    val wordCount: Int,
    val updatedAt: String,
    val isCachedOnline: Boolean = false,
)

data class SavedEntry(
    val slug: String,
    val title: String,
    val category: String,
    val timestampMs: Long,
)

data class PackStats(
    val packVersion: String,
    val builtAt: String,
    val coreArticleCount: Int,
    val cachedArticleCount: Int,
    val bookmarkCount: Int,
    val readLogCount: Int,
    val coreDbBytes: Long,
    val userDbBytes: Long,
    val fts5Enabled: Boolean,
)

enum class AppThemeMode(val key: String, val label: String) {
    DARK_VOID("dark_void", "Dark Void"),
    ARCHIVAL_PAPER("archival_paper", "Archival Paper");

    companion object {
        fun fromKey(key: String?): AppThemeMode =
            entries.firstOrNull { it.key == key } ?: DARK_VOID
    }
}

enum class ReaderViewMode {
    BRIEF,
    FULL,
}

data class ReaderPrefs(
    val themeMode: AppThemeMode = AppThemeMode.DARK_VOID,
    val fontScale: Float = 1.0f,
    val serifBody: Boolean = false,
    val defaultView: ReaderViewMode = ReaderViewMode.BRIEF,
)
