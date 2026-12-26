package com.lowindex.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import com.lowindex.parser.WikiArticleCleaner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Single repository merging `pack_core.db` (read-only) with `user_data.db` (bookmarks,
 * read log, and permanently cached online fallback articles).
 */
class LowindexRepository(private val context: Context) {

    private val coreDbManager = CoreDbManager(context)
    private val userDbHelper = UserDbHelper(context)
    private val prefs = context.getSharedPreferences("lowindex_prefs", Context.MODE_PRIVATE)

    fun loadPrefs(): ReaderPrefs = ReaderPrefs(
        themeMode = AppThemeMode.fromKey(prefs.getString("theme_mode", AppThemeMode.DARK_VOID.key)),
        fontScale = prefs.getFloat("font_scale", 1.0f).coerceIn(0.85f, 1.35f),
        serifBody = prefs.getBoolean("serif_body", false),
        defaultView = if (prefs.getString("default_view", "brief") == "full") {
            ReaderViewMode.FULL
        } else {
            ReaderViewMode.BRIEF
        },
    )

    fun savePrefs(updated: ReaderPrefs) {
        prefs.edit()
            .putString("theme_mode", updated.themeMode.key)
            .putFloat("font_scale", updated.fontScale)
            .putBoolean("serif_body", updated.serifBody)
            .putString("default_view", if (updated.defaultView == ReaderViewMode.FULL) "full" else "brief")
            .apply()
    }

    suspend fun getCategories(): List<String> = withContext(Dispatchers.IO) {
        val core = coreDbManager.ensureReady()
        val set = linkedSetOf("All")
        core.rawQuery("SELECT DISTINCT category FROM articles ORDER BY category ASC", null).use { c ->
            while (c.moveToNext()) set.add(c.getString(0))
        }
        val user = userDbHelper.readableDatabase
        user.rawQuery("SELECT DISTINCT category FROM cached_articles ORDER BY category ASC", null).use { c ->
            while (c.moveToNext()) set.add(c.getString(0))
        }
        set.toList()
    }

    suspend fun searchArticles(query: String, category: String = "All", limit: Int = 2000): List<ArticleSummary> =
        withContext(Dispatchers.IO) {
            val core = coreDbManager.ensureReady()
            val user = userDbHelper.readableDatabase
            val trimmed = query.trim()
            val results = mutableListOf<ArticleSummary>()
            val seenSlugs = mutableSetOf<String>()

            if (trimmed.isEmpty()) {
                val sql = if (category == "All") {
                    "SELECT slug, title, short_desc, category, lead_summary, word_count FROM articles ORDER BY title ASC LIMIT ?"
                } else {
                    "SELECT slug, title, short_desc, category, lead_summary, word_count FROM articles WHERE category = ? ORDER BY title ASC LIMIT ?"
                }
                val args = if (category == "All") arrayOf(limit.toString()) else arrayOf(category, limit.toString())
                core.rawQuery(sql, args).use { c ->
                    while (c.moveToNext()) {
                        val item = c.toSummary(isCached = false)
                        if (seenSlugs.add(item.slug)) results.add(item)
                    }
                }
                val cachedSql = if (category == "All") {
                    "SELECT slug, title, short_desc, category, lead_summary, word_count FROM cached_articles ORDER BY title ASC LIMIT ?"
                } else {
                    "SELECT slug, title, short_desc, category, lead_summary, word_count FROM cached_articles WHERE category = ? ORDER BY title ASC LIMIT ?"
                }
                user.rawQuery(cachedSql, args).use { c ->
                    while (c.moveToNext()) {
                        val item = c.toSummary(isCached = true)
                        if (seenSlugs.add(item.slug)) results.add(item)
                    }
                }
                return@withContext results.sortedBy { it.title.lowercase() }
            }

            // 1) Core FTS5 search with automatic LIKE fallback if OEM SQLite lacks FTS5
            val ftsQuery = WikiArticleCleaner.sanitizeFtsQuery(trimmed)
            var usedFts = false
            if (coreDbManager.isFts5Supported() && ftsQuery.isNotEmpty()) {
                val sql = if (category == "All") {
                    """
                    SELECT a.slug, a.title, a.short_desc, a.category, a.lead_summary, a.word_count
                    FROM articles_fts f
                    JOIN articles a ON a.id = f.rowid
                    WHERE articles_fts MATCH ?
                    ORDER BY bm25(articles_fts)
                    LIMIT ?
                    """.trimIndent()
                } else {
                    """
                    SELECT a.slug, a.title, a.short_desc, a.category, a.lead_summary, a.word_count
                    FROM articles_fts f
                    JOIN articles a ON a.id = f.rowid
                    WHERE articles_fts MATCH ? AND a.category = ?
                    ORDER BY bm25(articles_fts)
                    LIMIT ?
                    """.trimIndent()
                }
                val args = if (category == "All") {
                    arrayOf(ftsQuery, limit.toString())
                } else {
                    arrayOf(ftsQuery, category, limit.toString())
                }
                runCatching {
                    core.rawQuery(sql, args).use { c ->
                        while (c.moveToNext()) {
                            val item = c.toSummary(isCached = false)
                            if (seenSlugs.add(item.slug)) results.add(item)
                        }
                    }
                    usedFts = true
                }
            }

            if (!usedFts) {
                val like = "%$trimmed%"
                val sql = if (category == "All") {
                    """
                    SELECT slug, title, short_desc, category, lead_summary, word_count
                    FROM articles
                    WHERE title LIKE ? OR short_desc LIKE ? OR lead_summary LIKE ? OR category LIKE ?
                    ORDER BY CASE WHEN title LIKE ? THEN 0 ELSE 1 END, title ASC
                    LIMIT ?
                    """.trimIndent()
                } else {
                    """
                    SELECT slug, title, short_desc, category, lead_summary, word_count
                    FROM articles
                    WHERE category = ? AND (title LIKE ? OR short_desc LIKE ? OR lead_summary LIKE ?)
                    ORDER BY CASE WHEN title LIKE ? THEN 0 ELSE 1 END, title ASC
                    LIMIT ?
                    """.trimIndent()
                }
                val args = if (category == "All") {
                    arrayOf(like, like, like, like, "$trimmed%", limit.toString())
                } else {
                    arrayOf(category, like, like, like, "$trimmed%", limit.toString())
                }
                core.rawQuery(sql, args).use { c ->
                    while (c.moveToNext()) {
                        val item = c.toSummary(isCached = false)
                        if (seenSlugs.add(item.slug)) results.add(item)
                    }
                }
            }

            // 2) Merge offline-cached Wikipedia fallback articles
            val like = "%$trimmed%"
            val cachedSql = if (category == "All") {
                """
                SELECT slug, title, short_desc, category, lead_summary, word_count
                FROM cached_articles
                WHERE title LIKE ? OR short_desc LIKE ? OR lead_summary LIKE ?
                ORDER BY title ASC LIMIT 20
                """.trimIndent()
            } else {
                """
                SELECT slug, title, short_desc, category, lead_summary, word_count
                FROM cached_articles
                WHERE category = ? AND (title LIKE ? OR short_desc LIKE ? OR lead_summary LIKE ?)
                ORDER BY title ASC LIMIT 20
                """.trimIndent()
            }
            val cachedArgs = if (category == "All") arrayOf(like, like, like) else arrayOf(category, like, like, like)
            user.rawQuery(cachedSql, cachedArgs).use { c ->
                while (c.moveToNext()) {
                    val item = c.toSummary(isCached = true)
                    if (seenSlugs.add(item.slug)) results.add(item)
                }
            }

            results
        }

    /**
     * Loads brief article metadata without decompressing `full_text_zlib` (fast Brief View open).
     */
    suspend fun getArticleBrief(slug: String): Article? = withContext(Dispatchers.IO) {
        val core = coreDbManager.ensureReady()
        core.rawQuery(
            """
            SELECT slug, title, short_desc, category, wiki_url, lead_summary, infobox_json, outline_json, word_count, updated_at
            FROM articles WHERE slug = ? LIMIT 1
            """.trimIndent(),
            arrayOf(slug),
        ).use { c ->
            if (c.moveToFirst()) return@withContext c.toBriefArticle(isCached = false)
        }

        val user = userDbHelper.readableDatabase
        user.rawQuery(
            """
            SELECT slug, title, short_desc, category, wiki_url, lead_summary, infobox_json, outline_json, word_count, updated_at
            FROM cached_articles WHERE slug = ? LIMIT 1
            """.trimIndent(),
            arrayOf(slug),
        ).use { c ->
            if (c.moveToFirst()) return@withContext c.toBriefArticle(isCached = true)
        }
        null
    }

    /**
     * Decompresses `full_text_zlib` on demand when the user switches to Full Text View.
     */
    suspend fun getArticleFullSections(slug: String): List<ArticleSection> = withContext(Dispatchers.IO) {
        val core = coreDbManager.ensureReady()
        core.rawQuery(
            "SELECT full_text_zlib FROM articles WHERE slug = ? LIMIT 1",
            arrayOf(slug),
        ).use { c ->
            if (c.moveToFirst()) return@withContext WikiArticleCleaner.decompressSections(c.getBlob(0))
        }

        val user = userDbHelper.readableDatabase
        user.rawQuery(
            "SELECT full_text_zlib FROM cached_articles WHERE slug = ? LIMIT 1",
            arrayOf(slug),
        ).use { c ->
            if (c.moveToFirst()) return@withContext WikiArticleCleaner.decompressSections(c.getBlob(0))
        }
        emptyList()
    }

    suspend fun getArticle(slug: String): Article? = withContext(Dispatchers.IO) {
        val core = coreDbManager.ensureReady()
        core.rawQuery(
            """
            SELECT slug, title, short_desc, category, wiki_url, lead_summary, infobox_json, outline_json, full_text_zlib, word_count, updated_at
            FROM articles WHERE slug = ? LIMIT 1
            """.trimIndent(),
            arrayOf(slug),
        ).use { c ->
            if (c.moveToFirst()) return@withContext c.toArticle(isCached = false)
        }

        val user = userDbHelper.readableDatabase
        user.rawQuery(
            """
            SELECT slug, title, short_desc, category, wiki_url, lead_summary, infobox_json, outline_json, full_text_zlib, word_count, updated_at
            FROM cached_articles WHERE slug = ? LIMIT 1
            """.trimIndent(),
            arrayOf(slug),
        ).use { c ->
            if (c.moveToFirst()) return@withContext c.toArticle(isCached = true)
        }
        null
    }

    suspend fun getRandomArticleSlug(): String? = withContext(Dispatchers.IO) {
        val core = coreDbManager.ensureReady()
        core.rawQuery("SELECT slug FROM articles ORDER BY RANDOM() LIMIT 1", null).use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }

    suspend fun searchOnlineFallback(query: String): FallbackResult<List<String>> = withContext(Dispatchers.IO) {
        WikiFallbackClient.searchTitles(query)
    }

    suspend fun fetchAndCacheOnline(title: String): FallbackResult<Article> = withContext(Dispatchers.IO) {
        when (val result = WikiFallbackClient.fetchAndCleanArticle(title)) {
            is FallbackResult.Success -> {
                val article = result.value
                val values = ContentValues().apply {
                    put("slug", article.slug)
                    put("title", article.title)
                    put("short_desc", article.shortDesc)
                    put("category", article.category)
                    put("wiki_url", article.wikiUrl)
                    put("lead_summary", article.leadSummary)
                    put("infobox_json", WikiArticleCleaner.encodeInfobox(article.infobox))
                    put("outline_json", WikiArticleCleaner.encodeOutline(article.outline))
                    put("full_text_zlib", WikiArticleCleaner.compressSections(article.fullSections))
                    put("word_count", article.wordCount)
                    put("updated_at", article.updatedAt)
                }
                userDbHelper.writableDatabase.insertWithOnConflict(
                    "cached_articles",
                    null,
                    values,
                    SQLiteDatabase.CONFLICT_REPLACE,
                )
                FallbackResult.Success(article)
            }
            is FallbackResult.Offline -> FallbackResult.Offline
            is FallbackResult.NotFound -> FallbackResult.NotFound
            is FallbackResult.Failure -> result
        }
    }

    suspend fun isBookmarked(slug: String): Boolean = withContext(Dispatchers.IO) {
        userDbHelper.readableDatabase.rawQuery(
            "SELECT 1 FROM bookmarks WHERE slug = ? LIMIT 1",
            arrayOf(slug),
        ).use { c -> c.moveToFirst() }
    }

    suspend fun toggleBookmark(article: Article): Boolean = withContext(Dispatchers.IO) {
        val db = userDbHelper.writableDatabase
        val exists = db.rawQuery("SELECT 1 FROM bookmarks WHERE slug = ? LIMIT 1", arrayOf(article.slug))
            .use { it.moveToFirst() }
        if (exists) {
            db.delete("bookmarks", "slug = ?", arrayOf(article.slug))
            false
        } else {
            val values = ContentValues().apply {
                put("slug", article.slug)
                put("title", article.title)
                put("category", article.category)
                put("saved_at", System.currentTimeMillis())
            }
            db.insert("bookmarks", null, values)
            true
        }
    }

    suspend fun removeBookmark(slug: String) = withContext(Dispatchers.IO) {
        userDbHelper.writableDatabase.delete("bookmarks", "slug = ?", arrayOf(slug))
    }

    suspend fun recordRead(article: Article) = withContext(Dispatchers.IO) {
        val db = userDbHelper.writableDatabase
        db.delete("read_log", "slug = ?", arrayOf(article.slug))
        val values = ContentValues().apply {
            put("slug", article.slug)
            put("title", article.title)
            put("category", article.category)
            put("read_at", System.currentTimeMillis())
        }
        db.insert("read_log", null, values)
        db.execSQL(
            """
            DELETE FROM read_log WHERE id NOT IN (
                SELECT id FROM read_log ORDER BY read_at DESC LIMIT 100
            )
            """.trimIndent(),
        )
    }

    suspend fun getBookmarks(): List<SavedEntry> = withContext(Dispatchers.IO) {
        val list = mutableListOf<SavedEntry>()
        userDbHelper.readableDatabase.rawQuery(
            "SELECT slug, title, category, saved_at FROM bookmarks ORDER BY saved_at DESC",
            null,
        ).use { c ->
            while (c.moveToNext()) {
                list.add(SavedEntry(c.getString(0), c.getString(1), c.getString(2), c.getLong(3)))
            }
        }
        list
    }

    suspend fun getRecentReads(limit: Int = 20): List<SavedEntry> = withContext(Dispatchers.IO) {
        val list = mutableListOf<SavedEntry>()
        userDbHelper.readableDatabase.rawQuery(
            "SELECT slug, title, category, read_at FROM read_log ORDER BY read_at DESC LIMIT ?",
            arrayOf(limit.toString()),
        ).use { c ->
            while (c.moveToNext()) {
                list.add(SavedEntry(c.getString(0), c.getString(1), c.getString(2), c.getLong(3)))
            }
        }
        list
    }

    suspend fun clearReadLog() = withContext(Dispatchers.IO) {
        userDbHelper.writableDatabase.delete("read_log", null, null)
    }

    suspend fun getStats(): PackStats = withContext(Dispatchers.IO) {
        val core = coreDbManager.ensureReady()
        val user = userDbHelper.readableDatabase
        val coreCount = queryCount(core, "SELECT COUNT(*) FROM articles")
        val cachedCount = queryCount(user, "SELECT COUNT(*) FROM cached_articles")
        val bookmarkCount = queryCount(user, "SELECT COUNT(*) FROM bookmarks")
        val readCount = queryCount(user, "SELECT COUNT(*) FROM read_log")
        PackStats(
            packVersion = coreDbManager.readMeta("pack_version") ?: "1.0.0",
            builtAt = coreDbManager.readMeta("built_at")?.take(10) ?: "unknown",
            coreArticleCount = coreCount,
            cachedArticleCount = cachedCount,
            bookmarkCount = bookmarkCount,
            readLogCount = readCount,
            coreDbBytes = coreDbManager.dbFile.length(),
            userDbBytes = context.getDatabasePath(UserDbHelper.DB_NAME).length(),
            fts5Enabled = coreDbManager.isFts5Supported(),
        )
    }

    private fun queryCount(db: SQLiteDatabase, sql: String): Int =
        runCatching {
            db.rawQuery(sql, null).use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }
        }.getOrDefault(0)

    private fun Cursor.toSummary(isCached: Boolean): ArticleSummary {
        val shortDesc = getString(2).trim()
        val lead = getString(4).replace("\n", " ")
        val snippet = shortDesc.ifEmpty {
            if (lead.length > 130) lead.take(129).trimEnd() + "…" else lead
        }
        return ArticleSummary(
            slug = getString(0),
            title = getString(1),
            category = getString(3),
            shortDesc = shortDesc,
            leadSnippet = snippet,
            wordCount = getInt(5),
            isCachedOnline = isCached,
        )
    }

    private fun Cursor.toBriefArticle(isCached: Boolean): Article = Article(
        slug = getString(0),
        title = getString(1),
        shortDesc = getString(2),
        category = getString(3),
        wikiUrl = getString(4),
        leadSummary = getString(5),
        infobox = WikiArticleCleaner.decodeInfobox(getString(6)),
        outline = WikiArticleCleaner.decodeOutline(getString(7)),
        fullSections = emptyList(),
        wordCount = getInt(8),
        updatedAt = getString(9),
        isCachedOnline = isCached,
    )

    private fun Cursor.toArticle(isCached: Boolean): Article = Article(
        slug = getString(0),
        title = getString(1),
        shortDesc = getString(2),
        category = getString(3),
        wikiUrl = getString(4),
        leadSummary = getString(5),
        infobox = WikiArticleCleaner.decodeInfobox(getString(6)),
        outline = WikiArticleCleaner.decodeOutline(getString(7)),
        fullSections = WikiArticleCleaner.decompressSections(getBlob(8)),
        wordCount = getInt(9),
        updatedAt = getString(10),
        isCachedOnline = isCached,
    )
}
