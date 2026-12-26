package com.lowindex.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import java.io.File
import java.io.FileOutputStream

/**
 * Manages copying and versioning `assets/pack_core.db` into app-internal storage.
 * Only replaces the core DB if missing or if the bundled `meta.pack_version` differs.
 * Never touches `user_data.db`.
 */
class CoreDbManager(private val context: Context) {

    companion object {
        const val ASSET_NAME = "pack_core.db"
        const val DB_NAME = "pack_core.db"
        private const val PREF_COPIED_VERSION = "copied_pack_version"
    }

    private val prefs = context.getSharedPreferences("lowindex_core_meta", Context.MODE_PRIVATE)
    val dbFile: File get() = context.getDatabasePath(DB_NAME)

    @Volatile
    private var database: SQLiteDatabase? = null

    @Volatile
    private var fts5Available: Boolean? = null

    fun ensureReady(): SQLiteDatabase {
        database?.let { if (it.isOpen) return it }
        synchronized(this) {
            database?.let { if (it.isOpen) return it }
            dbFile.parentFile?.mkdirs()
            val needsCopy = !dbFile.exists() || dbFile.length() == 0L || shouldUpgradeFromAsset()
            if (needsCopy) {
                copyFromAssets()
            }
            val db = SQLiteDatabase.openDatabase(
                dbFile.absolutePath,
                null,
                SQLiteDatabase.OPEN_READONLY,
            )
            database = db
            fts5Available = detectFts5(db)
            return db
        }
    }

    fun isFts5Supported(): Boolean {
        fts5Available?.let { return it }
        val db = ensureReady()
        return detectFts5(db).also { fts5Available = it }
    }

    fun readMeta(key: String): String? {
        val db = ensureReady()
        return runCatching {
            db.rawQuery("SELECT value FROM meta WHERE key = ? LIMIT 1", arrayOf(key)).use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
    }

    private fun shouldUpgradeFromAsset(): Boolean {
        val tempFile = File(context.cacheDir, "pack_core_check.db")
        return try {
            val bundledVersion = readBundledVersion(tempFile) ?: return false
            val savedVersion = prefs.getString(PREF_COPIED_VERSION, null)
            savedVersion == null || savedVersion != bundledVersion
        } catch (_: Exception) {
            false
        } finally {
            tempFile.delete()
        }
    }

    private fun readBundledVersion(tempFile: File): String? {
        context.assets.open(ASSET_NAME).use { input ->
            FileOutputStream(tempFile).use { output -> input.copyTo(output) }
        }
        return SQLiteDatabase.openDatabase(tempFile.absolutePath, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            readStamp(db)
        }
    }

    private fun readStamp(db: SQLiteDatabase): String? {
        val version = db.rawQuery("SELECT value FROM meta WHERE key = 'pack_version' LIMIT 1", null).use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        } ?: return null
        val builtAt = db.rawQuery("SELECT value FROM meta WHERE key = 'built_at' LIMIT 1", null).use { c ->
            if (c.moveToFirst()) c.getString(0) else ""
        }
        return "$version|$builtAt"
    }

    private fun copyFromAssets() {
        val tempOut = File(dbFile.parentFile, "$DB_NAME.tmp")
        context.assets.open(ASSET_NAME).use { input ->
            FileOutputStream(tempOut).use { output ->
                input.copyTo(output, bufferSize = 64 * 1024)
            }
        }
        if (dbFile.exists()) dbFile.delete()
        tempOut.renameTo(dbFile)

        runCatching {
            SQLiteDatabase.openDatabase(dbFile.absolutePath, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                val stamp = readStamp(db) ?: "1.0.0|"
                prefs.edit().putString(PREF_COPIED_VERSION, stamp).apply()
            }
        }
    }

    private fun detectFts5(db: SQLiteDatabase): Boolean =
        runCatching {
            db.rawQuery("SELECT rowid FROM articles_fts LIMIT 1", null).use { c -> c.count >= 0 }
        }.getOrDefault(false)
}
