package com.ba.protector

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/** Saved snapshots of external sources. The built-in resource is never stored here. */
internal class BlocklistSources(
    context: Context,
    private val state: ProtectionStateStore = ProtectionStateStore(context),
    databaseName: String = "blocklist_sources.db",
) : SQLiteOpenHelper(context.applicationContext, databaseName, null, 1) {
    @Volatile private var cached: Map<String, DomainBlocklistRepository>? = null

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE sources (url TEXT PRIMARY KEY NOT NULL, domains TEXT NOT NULL)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) =
        error("Unsupported blocklist database upgrade")

    @Synchronized
    fun urls(): List<String> = loadSources().keys.toList()

    fun shouldBlock(host: String): Boolean = cached?.values?.any { it.shouldBlock(host) } == true

    fun add(input: String, download: (String) -> String = BlocklistSource::download) {
        val url = requireNotNull(BlocklistSource.url(input))
        synchronized(this) { checkCanAdd(loadSources(), url) }
        val domains = BlocklistSource.validatedDomains(download(url))
        // A single source must fit in Android's SQLite cursor window when it is loaded.
        require(domains.length <= MAX_SAVED_CHARS)
        val index = DomainBlocklistRepository(domains)
        synchronized(this) {
            val before = loadSources()
            checkCanAdd(before, url)
            val row = ContentValues().apply {
                put("url", url)
                put("domains", domains)
            }
            writableDatabase.insertOrThrow("sources", null, row)
            cached = before + (url to index)
        }
    }

    fun canRemove(): Boolean = BlocklistSource.canRemove(
        state.load(), System.currentTimeMillis(), BlockVpnService.isRunning || BlockVpnService.isStarting,
    )

    @Synchronized
    fun remove(input: String) {
        val url = requireNotNull(BlocklistSource.url(input))
        val before = loadSources()
        check(canRemove())
        if (url in before) {
            writableDatabase.delete("sources", "url = ?", arrayOf(url))
            cached = before - url
        }
    }

    private fun loadSources(): Map<String, DomainBlocklistRepository> = cached ?: buildMap {
        readableDatabase.query("sources", arrayOf("url", "domains"), null, null, null, null, "rowid").use {
            while (it.moveToNext()) put(it.getString(0), DomainBlocklistRepository(it.getString(1)))
        }
    }.also { cached = it }

    private fun checkCanAdd(sources: Map<String, DomainBlocklistRepository>, url: String) {
        check(url !in sources && sources.size < MAX_SOURCES)
    }

    companion object {
        const val MAX_SOURCES = 5
        private const val MAX_SAVED_CHARS = BlocklistSource.MAX_DOWNLOAD_BYTES - 4_096
        private var instance: BlocklistSources? = null

        @Synchronized
        fun get(context: Context): BlocklistSources =
            instance ?: BlocklistSources(context.applicationContext).also { instance = it }
    }
}
