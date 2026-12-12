package com.ba.protector

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/** Stored user additions. The built-in resource is never stored here. */
internal class BlocklistSources(
    context: Context,
    private val state: ProtectionStateStore = ProtectionStateStore(context),
    databaseName: String = "blocklist_sources.db",
) : SQLiteOpenHelper(context.applicationContext, databaseName, null, 1) {
    private class Snapshot(val rows: Map<String, String>) {
        val domains = DomainBlocklistRepository.fromEntries(rows.values)
    }

    @Volatile private var cached: Snapshot? = null

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE sources (url TEXT PRIMARY KEY NOT NULL, domains TEXT NOT NULL)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) =
        error("Unsupported blocklist database upgrade")

    @Synchronized
    fun entries(): List<String> = loadSources().rows.keys.toList()

    fun shouldBlock(host: String): Boolean = cached?.domains?.shouldBlock(host) == true

    @Synchronized
    fun add(input: String) {
        val domain = requireNotNull(BlocklistSource.domain(input))
        val before = loadSources().rows
        check(domain !in before)
        val after = Snapshot(before + (domain to domain))
        val row = ContentValues().apply {
            put("url", domain)
            put("domains", domain)
        }
        writableDatabase.insertOrThrow("sources", null, row)
        cached = after
    }

    fun canRemove(): Boolean = BlocklistSource.canRemove(
        state.load(), System.currentTimeMillis(), BlockVpnService.isRunning || BlockVpnService.isStarting,
    )

    @Synchronized
    fun remove(entry: String) {
        check(canRemove())
        val before = loadSources().rows
        if (entry !in before) return
        val after = Snapshot(before - entry)
        check(canRemove())
        writableDatabase.delete("sources", "url = ?", arrayOf(entry))
        cached = after
    }

    private fun loadSources(): Snapshot = cached ?: Snapshot(buildMap {
        readableDatabase.query("sources", arrayOf("url", "domains"), null, null, null, null, "rowid").use {
            while (it.moveToNext()) put(it.getString(0), it.getString(1))
        }
    }).also { cached = it }

    companion object {
        private var instance: BlocklistSources? = null

        @Synchronized
        fun get(context: Context): BlocklistSources =
            instance ?: BlocklistSources(context.applicationContext).also { instance = it }
    }
}
