package com.ba.protector

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.util.concurrent.Executors

internal class AppUpdateUi(
    private val activity: Activity,
    private val mayAnnounce: () -> Boolean,
    savedState: Bundle?,
) {
    private val prefs = activity.getSharedPreferences(
        "app_updates_${GithubUpdateSource.REPOSITORY.replace('/', '_')}",
        Context.MODE_PRIVATE
    )
    private val source = GithubUpdateSource()
    private val installer = UpdateInstaller(activity.applicationContext)
    private val worker = Executors.newSingleThreadExecutor()
    private var available = cachedRelease()
    private var resumed = false
    private var destroyed = false
    private var checking = false
    private var downloading = false
    private var permissionVersion = savedState?.getInt("update_install_permission", 0) ?: 0
    private var readyToInstall: File? = null
    private var error: Int? = null
    private var prompt: AlertDialog? = null

    init {
        activity.findViewById<Button>(R.id.update_action).setOnClickListener {
            val release = available
            if (release == null) checkForUpdate(force = true) else requestUpdate(release)
        }
        render()
    }

    fun resume() {
        resumed = true
        installWhenVisible()
        if (resumed && !downloading) checkForUpdate(force = false)
    }

    fun pause() {
        resumed = false
    }

    fun destroy() {
        destroyed = true
        prompt?.dismiss()
        worker.shutdownNow()
    }

    fun saveState(outState: Bundle) {
        outState.putInt("update_install_permission", permissionVersion)
    }

    fun offerIfReady() {
        val release = available ?: return
        if (!resumed || checking || downloading || readyToInstall != null || permissionVersion != 0 ||
            !activity.hasWindowFocus() || activity.isFinishing || !mayAnnounce() || prompt != null ||
            !release.shouldAnnounce(installer.installedVersionCode, prefs.getInt("announced_version", 0))
        ) return
        prompt = AlertDialog.Builder(activity)
            .setTitle(R.string.update_prompt_title)
            .setMessage(activity.getString(R.string.update_prompt_message, release.versionName))
            .setNegativeButton(R.string.update_later, null)
            .setPositiveButton(R.string.update_now) { _, _ -> requestUpdate(release) }
            .create().apply {
                setOnDismissListener { prompt = null }
                show()
            }
        prefs.edit().putInt("announced_version", release.versionCode).apply()
    }

    fun onActivityResult(requestCode: Int): Boolean {
        if (requestCode != INSTALL_PERMISSION_REQUEST) return false
        val release = available
        val requested = permissionVersion
        permissionVersion = 0
        if (release?.versionCode == requested && installer.canInstall()) {
            download(release)
        } else {
            showError(R.string.update_permission_needed)
        }
        return true
    }

    private fun checkForUpdate(force: Boolean) {
        if (checking || downloading || permissionVersion != 0 || readyToInstall != null) return
        val now = System.currentTimeMillis()
        if (!force && now - prefs.getLong("last_check", 0) in 0 until CHECK_INTERVAL_MS) {
            offerIfReady()
            return
        }
        prefs.edit().putLong("last_check", now).apply()
        checking = true
        error = null
        render()
        worker.execute {
            val result = runCatching { source.latest() }
            activity.runOnUiThread {
                if (destroyed) return@runOnUiThread
                checking = false
                result.onSuccess { latest ->
                    available = latest?.takeIf { it.isNewerThan(installer.installedVersionCode) }
                    rememberRelease(available)
                }.onFailure { error = R.string.update_check_failed }
                render()
                offerIfReady()
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun requestUpdate(release: UpdateRelease) {
        if (release != available || checking || downloading || permissionVersion != 0) return
        if (installer.canInstall()) {
            download(release)
        } else {
            permissionVersion = release.versionCode
            try {
                activity.startActivityForResult(installer.permissionSettings(), INSTALL_PERMISSION_REQUEST)
            } catch (_: RuntimeException) {
                permissionVersion = 0
                showError(R.string.update_permission_needed)
            }
        }
    }

    private fun download(release: UpdateRelease) {
        if (downloading) return
        downloading = true
        error = null
        render()
        worker.execute {
            val result = runCatching { installer.prepare(release, source) }
            activity.runOnUiThread {
                if (destroyed) return@runOnUiThread
                downloading = false
                result.onSuccess { apk ->
                    readyToInstall = apk
                    render()
                    installWhenVisible()
                }.onFailure {
                    showError(if (it is InvalidUpdateException) R.string.update_invalid_apk else R.string.update_download_failed)
                }
            }
        }
    }

    private fun installWhenVisible() {
        val apk = readyToInstall ?: return
        if (!resumed || activity.isFinishing) return
        readyToInstall = null
        try {
            installer.showConfirmation(activity, apk)
        } catch (_: RuntimeException) {
            showError(R.string.update_installer_failed)
        }
    }

    private fun render() {
        val release = available
        activity.findViewById<View>(R.id.update_badge).visibility = if (release == null) View.GONE else View.VISIBLE
        activity.findViewById<View>(R.id.settings_app_group).apply {
            findViewById<View>(R.id.settings_row_badge).visibility =
                if (release == null) View.GONE else View.VISIBLE
            findViewById<TextView>(R.id.settings_row_title).text =
                if (release == null) "Atualização do app" else "Atualização disponível"
            findViewById<TextView>(R.id.settings_row_description).text =
                if (release == null) "Buscar ou instalar uma nova versão"
                else "Download verificado. A instalação pede sua confirmação."
        }
        activity.findViewById<View>(R.id.settings).contentDescription = activity.getString(
            if (release == null) R.string.settings_description else R.string.settings_update_description
        )
        activity.findViewById<TextView>(R.id.update_status).text = when {
            downloading -> activity.getString(R.string.update_downloading)
            checking -> activity.getString(R.string.update_checking)
            release != null -> activity.getString(R.string.update_available, release.versionName)
            else -> activity.getString(R.string.update_none)
        }
        val message = error
        activity.findViewById<TextView>(R.id.update_error).apply {
            text = message?.let(activity::getString)
            visibility = if (message == null) View.GONE else View.VISIBLE
        }
        activity.findViewById<Button>(R.id.update_action).apply {
            isEnabled = !checking && !downloading
            setText(if (release == null) R.string.update_check else R.string.update_apply)
        }
    }

    private fun showError(message: Int) {
        error = message
        render()
        if (resumed) Toast.makeText(activity, message, Toast.LENGTH_LONG).show()
    }

    private fun cachedRelease() = UpdateRelease.fromAsset(
        prefs.getString("available_tag", "").orEmpty(),
        prefs.getString("available_asset", "").orEmpty(),
        prefs.getString("available_digest", "").orEmpty(),
        prefs.getLong("available_size", 0),
    )?.takeIf { it.isNewerThan(installer.installedVersionCode) }

    private fun rememberRelease(release: UpdateRelease?) {
        prefs.edit().putString("available_tag", release?.versionName)
            .putString("available_asset", release?.assetName)
            .putString("available_digest", release?.digest)
            .putLong("available_size", release?.size ?: 0)
            .apply()
    }

    private companion object {
        const val INSTALL_PERMISSION_REQUEST = 102
        const val CHECK_INTERVAL_MS = 15 * 60 * 1000L
    }
}
