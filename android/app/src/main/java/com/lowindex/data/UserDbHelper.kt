package com.lowindex.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Persistent user-owned SQLite DB (never overwritten by core pack updates).
 * Stores bookmarks, read history, and offline-cached articles fetched from Wikipedia fallback.
 */
class UserDbHelper(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    companion object {
        const val DB_NAME = "user_data.db"
        private const val DB_VERSION = 2
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS bookmarks (
                slug TEXT PRIMARY KEY,
                title TEXT NOT NULL,
                category TEXT NOT NULL,
                saved_at INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS read_log (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                slug TEXT NOT NULL,
                title TEXT NOT NULL,
                category TEXT NOT NULL,
                read_at INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_read_log_time ON read_log(read_at DESC)")
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS cached_articles (
                slug TEXT PRIMARY KEY,
                title TEXT NOT NULL,
                short_desc TEXT NOT NULL DEFAULT '',
                category TEXT NOT NULL,
                wiki_url TEXT NOT NULL,
                lead_summary TEXT NOT NULL,
                infobox_json TEXT NOT NULL,
                outline_json TEXT NOT NULL,
                full_text_zlib BLOB NOT NULL,
                word_count INTEGER NOT NULL,
                updated_at TEXT NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_cached_articles_title ON cached_articles(title)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            runCatching {
                db.execSQL("ALTER TABLE cached_articles ADD COLUMN short_desc TEXT NOT NULL DEFAULT ''")
            }
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_cached_articles_title ON cached_articles(title)")
        }
    }
}
