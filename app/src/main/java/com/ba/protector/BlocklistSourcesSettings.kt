package com.ba.protector

import android.app.Activity
import android.app.AlertDialog
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import java.util.concurrent.Executors

internal class BlocklistSourcesSettings(private val activity: Activity) {
    private val sources = BlocklistSources.get(activity)
    private val input = activity.findViewById<EditText>(R.id.blocklist_source_url)
    private val addButton = activity.findViewById<Button>(R.id.blocklist_source_add)
    private val rows = activity.findViewById<LinearLayout>(R.id.blocklist_source_rows)
    private val message = activity.findViewById<TextView>(R.id.blocklist_source_message)
    private val removalHint = activity.findViewById<TextView>(R.id.blocklist_source_removal_hint)
    private val removalButtons = mutableListOf<Button>()
    private var initialized = false
    private var busy = false

    init {
        addButton.setOnClickListener {
            val url = input.text.toString()
            runChange(R.string.blocklist_source_add_failed, R.string.blocklist_source_added) {
                sources.add(url)
            }
        }
    }

    fun render() {
        if (!initialized) {
            initialized = true
            runChange(R.string.blocklist_source_load_failed) {}
        }
        val canRemove = sources.canRemove()
        removalHint.visibility = if (removalButtons.isNotEmpty() && !canRemove) View.VISIBLE else View.GONE
        removalButtons.forEach { it.isEnabled = canRemove && !busy }
        addButton.isEnabled = !busy
        input.isEnabled = !busy
    }

    private fun runChange(errorMessage: Int, successMessage: Int? = null, change: () -> Unit) {
        if (busy) return
        busy = true
        render()
        message.setText(R.string.blocklist_source_loading)
        message.visibility = View.VISIBLE
        worker.execute {
            val result = runCatching {
                change()
                sources.entries()
            }
            activity.runOnUiThread {
                if (activity.isDestroyed || activity.isFinishing) return@runOnUiThread
                busy = false
                result.onSuccess {
                    showSources(it)
                    message.visibility = if (successMessage == null) View.GONE else View.VISIBLE
                    successMessage?.let(message::setText)
                    if (successMessage == R.string.blocklist_source_added) input.text.clear()
                }.onFailure {
                    message.setText(errorMessage)
                    message.visibility = View.VISIBLE
                }
                render()
            }
        }
    }

    private fun showSources(entries: List<String>) {
        rows.removeAllViews()
        removalButtons.clear()
        for (url in entries) {
            val row = activity.layoutInflater.inflate(R.layout.blocklist_source_row, rows, false)
            row.findViewById<TextView>(R.id.blocklist_source_link).text = url
            removalButtons += row.findViewById<Button>(R.id.blocklist_source_remove).apply {
                contentDescription = activity.getString(R.string.blocklist_source_remove_named, url)
                setOnClickListener {
                    if (!sources.canRemove()) {
                        render()
                        return@setOnClickListener
                    }
                    AlertDialog.Builder(activity)
                        .setTitle(R.string.blocklist_source_remove_title)
                        .setMessage(url)
                        .setNegativeButton(android.R.string.cancel, null)
                        .setPositiveButton(R.string.blocklist_source_remove) { _, _ ->
                            runChange(R.string.blocklist_source_remove_failed, R.string.blocklist_source_removed) {
                                sources.remove(url)
                            }
                        }
                        .show()
                }
            }
            rows.addView(row)
        }
    }

    private companion object {
        val worker = Executors.newSingleThreadExecutor()
    }
}
