package com.ba.protector

import android.app.Activity
import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import java.text.DateFormat
import java.util.Locale
import java.util.Date

class MainActivity : Activity() {
    private lateinit var store: ProtectionStateStore
    private lateinit var controller: DeactivationController
    private lateinit var auxScreens: AuxScreens
    private lateinit var appealPhotosUi: AppealPhotosUi
    private lateinit var updates: AppUpdateUi
    private val appealPhotoStore by lazy { AppealPhotoStore(this) }
    private val nativeVpn by lazy { NativeVpn(this) }
    private var nativeUnhealthySince: Long? = null
    private var nativeStopFailed = false
    private var appealPhotoProgress = AppealPhotoProgress()
    private var appealPhotoDialog: AppealPhotoDialog? = null
    private val handler = Handler(Looper.getMainLooper())
    private var consentPending = false
    private var startPending = false
    private var previousExitChecked = false
    private var startElapsedMs = 0L
    private var selectedDateMs: Long? = null
    private var messageAccepted = false
    private var selectedDateOption = false
    private val ticker = object : Runnable {
        override fun run() {
            val snapshot = store.load()
            val remaining = controller.remainingWaitMs(SystemClock.elapsedRealtime())
            if (auxScreens.isMain && snapshot.mode == ProtectionMode.WAITING &&
                remaining > 0L && !BuildConfig.NATIVE_VPN_PILOT && BlockVpnService.isRunning) {
                findViewById<ReflectionTimerView>(R.id.countdown).apply {
                    timeText = ProtectionUiPolicy.countdown(remaining)
                    fraction = remaining.toFloat() / WAIT_DURATION_MS
                }
            } else refresh()
            handler.postDelayed(this, 1000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = ProtectionStateStore(this)
        store.reconcileBoot()
        controller = DeactivationController(store)
        consentPending = savedInstanceState?.getBoolean("consent_pending") ?: false
        startPending = savedInstanceState?.getBoolean("start_pending") ?: false
        startElapsedMs = savedInstanceState?.getLong("start_elapsed") ?: 0L
        selectedDateMs = savedInstanceState?.takeIf { it.containsKey("selected_date") }?.getLong("selected_date")
        messageAccepted = savedInstanceState?.getBoolean("message_accepted") ?: false
        appealPhotoProgress = AppealPhotoProgress(savedInstanceState?.getInt("appeal_photos_viewed") ?: 0)
        selectedDateOption = savedInstanceState?.getBoolean("date_option") ?: false
        setContentView(R.layout.activity_main)
        if (BuildConfig.NATIVE_VPN_PILOT) {
            title = getString(R.string.native_vpn_title)
            findViewById<TextView>(R.id.active_badge).setText(R.string.native_vpn_connected_badge)
            findViewById<TextView>(R.id.active_title).setText(R.string.native_vpn_connected)
            findViewById<TextView>(R.id.active_description).setText(R.string.native_vpn_filter_description)
            findViewById<TextView>(R.id.active_filter_status).setText(R.string.native_vpn_safe_search)
        }
        findViewById<EditText>(R.id.message_input).setText(store.load().message)
        auxScreens = AuxScreens(this, store, ::vpnRunning, { render(store.load()) },
            { message -> findViewById<EditText>(R.id.message_input).setText(message) },
            { date ->
                selectedDateMs = date
                render(store.load())
            }, savedInstanceState)
        appealPhotosUi = AppealPhotosUi(this)
        updates = AppUpdateUi(this, {
            !BuildConfig.NATIVE_VPN_PILOT && auxScreens.isMain && !consentPending && !startPending && !BlockVpnService.isStarting &&
                store.load().mode !in setOf(ProtectionMode.WAITING, ProtectionMode.READY_TO_DISABLE)
        }, savedInstanceState)
        findViewById<View>(android.R.id.content).setOnApplyWindowInsetsListener { view, insets ->
            view.setPadding(insets.systemWindowInsetLeft, insets.systemWindowInsetTop,
                insets.systemWindowInsetRight, insets.systemWindowInsetBottom)
            insets
        }
        findViewById<Button>(R.id.choose_date).setOnClickListener { auxScreens.openDate(selectedDateMs) }
        findViewById<ImageButton>(R.id.settings).setOnClickListener { auxScreens.openSettings() }
        findViewById<View>(R.id.manual_option).setOnClickListener {
            selectedDateOption = false
            render(store.load())
        }
        findViewById<View>(R.id.date_option).setOnClickListener {
            selectedDateOption = true
            render(store.load())
        }
        render(store.load())
    }

    override fun onResume() {
        super.onResume()
        updates.resume()
        handler.removeCallbacks(ticker)
        handler.post(ticker)
    }

    override fun onPause() {
        updates.pause()
        handler.removeCallbacks(ticker)
        super.onPause()
    }

    override fun onDestroy() {
        updates.destroy()
        appealPhotoDialog?.dismiss()
        appealPhotoDialog = null
        super.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("consent_pending", consentPending)
        outState.putBoolean("start_pending", startPending)
        outState.putLong("start_elapsed", startElapsedMs)
        selectedDateMs?.let { outState.putLong("selected_date", it) }
        outState.putBoolean("message_accepted", messageAccepted)
        outState.putInt("appeal_photos_viewed", appealPhotoProgress.viewed)
        outState.putBoolean("date_option", selectedDateOption)
        auxScreens.saveState(outState)
        updates.saveState(outState)
        super.onSaveInstanceState(outState)
    }

    @Deprecated("Uses Activity back navigation for the single-Activity Views UI")
    override fun onBackPressed() {
        if (!auxScreens.back()) super.onBackPressed()
    }

    private fun vpnRunning(): Boolean = if (BuildConfig.NATIVE_VPN_PILOT) nativeVpn.network() == NativeNetwork.VALIDATED
        else BlockVpnService.isRunning && VpnService.prepare(this) == null

    private fun refresh() {
        var snapshot = store.reconcileBoot()
        if (BuildConfig.NATIVE_VPN_PILOT) snapshot = refreshNativeVpn(snapshot)
        if (!startPending && !consentPending && !BlockVpnService.isStarting && shouldRecoverAfterExit(snapshot)) {
            startVpn()
            return
        }
        if ((!BuildConfig.NATIVE_VPN_PILOT || store.hasNativeProfile()) &&
            !startPending && !consentPending && !BlockVpnService.isStarting &&
            ProtectionLifecyclePolicy.shouldReactivate(snapshot, System.currentTimeMillis())) {
            if (BuildConfig.NATIVE_VPN_PILOT) startNativeVpn() else beginActivation()
            return
        }
        if (startPending && !BuildConfig.NATIVE_VPN_PILOT) {
            if (vpnRunning() && snapshot.mode in setOf(ProtectionMode.PROTECTED, ProtectionMode.WAITING,
                    ProtectionMode.READY_TO_DISABLE)) {
                startPending = false
            } else if (snapshot.mode == ProtectionMode.PROTECTION_ERROR ||
                SystemClock.elapsedRealtime() - startElapsedMs >= 10_000L) {
                startPending = false
                snapshot = snapshot.copy(mode = ProtectionMode.PROTECTION_ERROR)
                store.save(snapshot)
            }
        }
        if (!startPending && !consentPending && snapshot.mode == ProtectionMode.WAITING && vpnRunning()) {
            snapshot = controller.completeWait(SystemClock.elapsedRealtime())
        }
        render(snapshot)
        updates.offerIfReady()
    }

    private fun shouldRecoverAfterExit(snapshot: ProtectionSnapshot): Boolean {
        if (BuildConfig.NATIVE_VPN_PILOT) return false
        if (previousExitChecked) return false
        previousExitChecked = true
        if (Build.VERSION.SDK_INT < 30 || vpnRunning() || store.wasVpnAuthorizationRevoked()) return false
        if (snapshot.mode !in setOf(ProtectionMode.PROTECTED, ProtectionMode.WAITING,
                ProtectionMode.READY_TO_DISABLE)) return false
        val establishedAt = store.lastVpnEstablishedAtMs()
        if (establishedAt == 0L) return false
        val previousExit = runCatching {
            getSystemService(ActivityManager::class.java).getHistoricalProcessExitReasons(packageName, 0, 1).firstOrNull()
        }.getOrNull() ?: return false
        if (previousExit.timestamp < establishedAt) return false
        return previousExit.reason in setOf(ApplicationExitInfo.REASON_LOW_MEMORY,
            ApplicationExitInfo.REASON_CRASH, ApplicationExitInfo.REASON_CRASH_NATIVE,
            ApplicationExitInfo.REASON_ANR, ApplicationExitInfo.REASON_SIGNALED)
    }

    private fun render(snapshot: ProtectionSnapshot) {
        val starting = consentPending || startPending || BlockVpnService.isStarting
        val mode = if (starting) snapshot.mode else ProtectionUiPolicy.visibleMode(snapshot.mode, vpnRunning())
        val ready = !starting && mode == ProtectionMode.READY_TO_DISABLE
        if (!ready) {
            messageAccepted = false
            appealPhotoProgress = AppealPhotoProgress()
            appealPhotoDialog?.dismiss()
            appealPhotoDialog = null
        }
        val photos = if (ready) appealPhotoStore.photos() else emptyList()
        val pendingPhoto = if (ready) appealPhotoProgress.currentIndex(photos.size) else null
        if (pendingPhoto != null) {
            messageAccepted = false
        }
        auxScreens.render(snapshot.copy(mode = mode))
        val setup = !starting && mode == ProtectionMode.SETUP_REQUIRED
        val disabled = !starting && mode in setOf(ProtectionMode.DISABLED_MANUAL, ProtectionMode.DISABLED_UNTIL)
        val generic = starting || mode == ProtectionMode.PROTECTION_ERROR
        findViewById<View>(R.id.active_panel).visibility = if (!starting && mode == ProtectionMode.PROTECTED) View.VISIBLE else View.GONE
        findViewById<View>(R.id.wait_panel).visibility = if (!starting && mode == ProtectionMode.WAITING) View.VISIBLE else View.GONE
        findViewById<View>(R.id.reflection_panel).visibility = if (ready && !messageAccepted) View.VISIBLE else View.GONE
        findViewById<View>(R.id.duration_panel).visibility = if (ready && messageAccepted) View.VISIBLE else View.GONE
        findViewById<View>(R.id.disabled_panel).visibility = if (disabled) View.VISIBLE else View.GONE
        findViewById<View>(R.id.setup_panel).visibility = if (setup) View.VISIBLE else View.GONE
        findViewById<View>(R.id.generic_panel).visibility = if (generic) View.VISIBLE else View.GONE
        appealPhotosUi.render(mode !in setOf(ProtectionMode.WAITING, ProtectionMode.READY_TO_DISABLE))
        findViewById<TextView>(R.id.safe_search_status).apply {
            text = if (BuildConfig.NATIVE_VPN_PILOT) getString(R.string.native_vpn_safe_search)
                else if (store.safeSearchEnabled()) "Ligado" else "Desligado"
            setTextColor(if (BuildConfig.NATIVE_VPN_PILOT || store.safeSearchEnabled()) 0xff236a52.toInt() else 0xff9f5d16.toInt())
        }
        val countdown = findViewById<ReflectionTimerView>(R.id.countdown)
        val remaining = controller.remainingWaitMs(SystemClock.elapsedRealtime())
        countdown.timeText = ProtectionUiPolicy.countdown(remaining)
        countdown.fraction = remaining.toFloat() / WAIT_DURATION_MS
        findViewById<TextView>(R.id.personal_message).text = snapshot.message
        findViewById<View>(R.id.manual_option).apply {
            setBackgroundResource(if (selectedDateOption) R.drawable.option_unselected else R.drawable.option_selected)
            isSelected = !selectedDateOption
            contentDescription = "Até eu ativar novamente, " + if (selectedDateOption) "não selecionado" else "selecionado"
        }
        findViewById<View>(R.id.date_option).apply {
            setBackgroundResource(if (selectedDateOption) R.drawable.option_selected else R.drawable.option_unselected)
            isSelected = selectedDateOption
            contentDescription = "Até uma data e hora, " + if (selectedDateOption) "selecionado" else "não selecionado"
        }
        findViewById<ImageView>(R.id.manual_radio).setImageResource(if (selectedDateOption) R.drawable.radio_off else R.drawable.radio_on)
        findViewById<ImageView>(R.id.date_radio).setImageResource(if (selectedDateOption) R.drawable.radio_on else R.drawable.radio_off)
        findViewById<View>(R.id.choose_date).visibility = if (selectedDateOption) View.VISIBLE else View.GONE
        findViewById<TextView>(R.id.chosen_date).apply {
            visibility = if (selectedDateOption) View.VISIBLE else View.GONE
            text = selectedDateMs?.let(::formatDate) ?: getString(R.string.date_not_selected)
        }
        val primary = findViewById<Button>(R.id.primary_action)
        val secondary = findViewById<Button>(R.id.secondary_action)
        val hint = findViewById<TextView>(R.id.action_hint)
        primary.isEnabled = !starting && pendingPhoto == null
        secondary.isEnabled = !starting && pendingPhoto == null
        findViewById<ImageButton>(R.id.settings).isEnabled = pendingPhoto == null
        secondary.visibility = View.GONE
        hint.visibility = View.GONE
        primary.setBackgroundResource(R.drawable.button_fill)
        primary.setTextColor(0xffffffff.toInt())
        secondary.setBackgroundResource(R.drawable.button_outline)
        secondary.setTextColor(0xff236a52.toInt())
        if (starting) {
            showGeneric("ATIVANDO", R.string.starting_title, R.string.starting_description, false)
            primary.setText(R.string.starting_title)
            return
        }
        when (mode) {
            ProtectionMode.SETUP_REQUIRED -> {
                primary.setText(R.string.activate)
                primary.setOnClickListener { beginActivation() }
            }
            ProtectionMode.PROTECTED -> {
                hint.visibility = View.VISIBLE
                hint.text = "Para desativar, você terá uma pausa antes de decidir."
                primary.setBackgroundResource(R.drawable.button_outline)
                primary.setTextColor(0xff236a52.toInt())
                primary.setText(R.string.request_disable)
                primary.setOnClickListener { safeAction { requireRunning(); controller.request() } }
            }
            ProtectionMode.WAITING -> {
                hint.visibility = View.VISIBLE
                hint.text = "Você pode cancelar o pedido a qualquer momento."
                primary.setText(R.string.cancel_request)
                primary.setOnClickListener { safeAction { requireRunning(); controller.cancel() } }
            }
            ProtectionMode.READY_TO_DISABLE -> {
                secondary.visibility = View.VISIBLE
                primary.text = if (messageAccepted) "Manter proteção" else "Manter minha proteção"
                primary.setOnClickListener { safeAction { requireRunning(); controller.cancel() } }
                if (messageAccepted) {
                    secondary.setText(R.string.confirm_disable)
                    secondary.setOnClickListener { confirmDisable() }
                } else {
                    secondary.setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    secondary.text = "Continuar para desativar"
                    secondary.setOnClickListener {
                        messageAccepted = true
                        render(store.load())
                        findViewById<View>(R.id.main_scroll).scrollTo(0, 0)
                    }
                }
            }
            ProtectionMode.DISABLED_MANUAL, ProtectionMode.DISABLED_UNTIL -> {
                findViewById<TextView>(R.id.disabled_description).text =
                    "O filtro de sites adultos está desligado. Você pode ativá-lo novamente quando quiser."
                findViewById<TextView>(R.id.disabled_note).text = if (mode == ProtectionMode.DISABLED_UNTIL)
                    "A proteção ficará desativada até " +
                        (snapshot.disableUntilEpochMs?.let(::formatDate) ?: getString(R.string.date_not_selected)) +
                        ". Ela será retomada ao abrir ou retornar ao app após esse horário."
                else "A proteção ficará desativada até você ativá-la novamente."
                hint.visibility = View.VISIBLE
                hint.text = "Retome sua proteção com um toque."
                primary.setText(R.string.activate_now)
                primary.setOnClickListener { beginActivation() }
            }
            ProtectionMode.PROTECTION_ERROR -> {
                val description = if (store.wasVpnAuthorizationRevoked()) R.string.vpn_authorization_required
                    else R.string.error_description
                showGeneric("PROTEÇÃO INATIVA", R.string.error_title, description, true)
                primary.setText(R.string.restore)
                primary.setOnClickListener { beginActivation() }
            }
        }
        if (pendingPhoto != null && auxScreens.isMain) showAppealPhotoDialog(photos, pendingPhoto)
    }

    private fun showAppealPhotoDialog(photos: List<AppealPhotoStore.Photo>, index: Int) {
        if (appealPhotoDialog?.isShowing == true || isFinishing || isDestroyed) return
        appealPhotoDialog = AppealPhotoDialog(this, photos, index,
            onViewed = { appealPhotoProgress = appealPhotoProgress.advance(photos.size) },
            onComplete = {
                appealPhotoDialog = null
                render(store.load())
            },
            onKeepProtection = {
                appealPhotoDialog = null
                safeAction { requireRunning(); controller.cancel() }
            },
        ).also { it.show() }
    }

    private fun showGeneric(badge: String, title: Int, description: Int, warning: Boolean) {
        findViewById<TextView>(R.id.generic_badge).apply {
            text = "•  $badge"
            setBackgroundResource(if (warning) R.drawable.chip_amber else R.drawable.chip_green)
            setTextColor(if (warning) 0xff9f5d16.toInt() else 0xff236a52.toInt())
        }
        findViewById<View>(R.id.generic_halo).setBackgroundResource(if (warning) R.drawable.halo_amber else R.drawable.halo_green)
        findViewById<ImageView>(R.id.generic_icon).setImageResource(if (warning) R.drawable.alert_triangle else R.drawable.shield_outline)
        findViewById<TextView>(R.id.generic_title).setText(title)
        findViewById<TextView>(R.id.generic_description).setText(description)
    }

    private fun beginActivation() {
        if (consentPending || startPending) return
        clearError()
        val snapshot = store.load()
        val message = if (snapshot.mode == ProtectionMode.SETUP_REQUIRED || snapshot.message.isBlank()) {
            findViewById<EditText>(R.id.message_input).text.toString().trim()
        } else snapshot.message
        if (message.isBlank()) {
            store.save(snapshot.copy(mode = ProtectionMode.SETUP_REQUIRED))
            render(store.load())
            showError(R.string.message_required)
            return
        }
        store.save(snapshot.copy(message = message))
        if (BuildConfig.NATIVE_VPN_PILOT) {
            beginNativeActivation()
            return
        }
        try {
            val consent = VpnService.prepare(this)
            if (consent != null) {
                consentPending = true
                render(store.load())
                startActivityForResult(consent, VPN_REQUEST)
            } else startVpn()
        } catch (_: Exception) { activationFailed() }
    }

    @Deprecated("Uses the native Activity result API for the minimal Views app")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (updates.onActivityResult(requestCode)) return
        if (appealPhotosUi.onActivityResult(requestCode, resultCode, data)) return
        if (requestCode != VPN_REQUEST) return
        consentPending = false
        if (BuildConfig.NATIVE_VPN_PILOT) {
            if (resultCode == RESULT_OK) {
                store.setNativeProfileReady(true)
                startNativeVpn()
            } else activationFailed(R.string.consent_denied)
            return
        }
        if (resultCode == RESULT_OK && VpnService.prepare(this) == null) {
            startVpn()
        } else {
            activationFailed(R.string.consent_denied)
        }
    }

    private fun startVpn() {
        try {
            // Clear an old error while waiting; only the service may declare PROTECTED.
            val snapshot = store.load()
            if (snapshot.mode == ProtectionMode.PROTECTION_ERROR) {
                store.save(snapshot.copy(mode = ProtectionMode.SETUP_REQUIRED))
            }
            startPending = true
            startElapsedMs = SystemClock.elapsedRealtime()
            render(store.load())
            BlockVpnService.startProtection(this)
        } catch (_: Exception) { activationFailed() }
    }

    private fun beginNativeActivation() {
        if (!nativeVpn.supported) {
            activationFailed(R.string.native_vpn_unsupported)
        } else if (store.hasNativeProfile() && nativeVpn.state() != NativeState.FAILED) {
            startNativeVpn()
        } else {
            nativeVpn.requestCredentials(this) { host, user, password ->
                try {
                    val consent = nativeVpn.provision(host, user, password)
                    if (consent == null) {
                        store.setNativeProfileReady(true)
                        startNativeVpn()
                    } else {
                        consentPending = true
                        render(store.load())
                        startActivityForResult(consent, VPN_REQUEST)
                    }
                } catch (_: Exception) { activationFailed(R.string.native_vpn_failed) }
            }
        }
    }

    private fun startNativeVpn() {
        if (nativeVpn.lockdownActive()) {
            activationFailed(R.string.native_vpn_stop_in_settings)
            return
        }
        try {
            if (nativeVpn.state() !in setOf(NativeState.CONNECTING, NativeState.CONNECTED)) nativeVpn.start()
            startPending = true
            startElapsedMs = SystemClock.elapsedRealtime()
            nativeUnhealthySince = null
            nativeStopFailed = false
            render(store.load())
        } catch (_: Exception) {
            store.setNativeProfileReady(false)
            activationFailed(R.string.native_vpn_failed)
        }
    }

    private fun refreshNativeVpn(snapshot: ProtectionSnapshot): ProtectionSnapshot {
        val state = nativeVpn.state()
        if (!store.hasNativeProfile() && state == NativeState.DISCONNECTED) return snapshot
        val network = nativeVpn.network()
        val online = state == NativeState.CONNECTED && network == NativeNetwork.VALIDATED
        val elapsed = SystemClock.elapsedRealtime()
        if (startPending) {
            when (NativeVpnPolicy.activation(state, online, elapsed - startElapsedMs,
                incompatibleRouting = network == NativeNetwork.INCOMPATIBLE)) {
                NativeActivation.ACTIVE -> {
                    startPending = false
                    store.recordVpnEstablished()
                    return if (snapshot.mode in setOf(ProtectionMode.WAITING, ProtectionMode.READY_TO_DISABLE)) snapshot
                        else controller.reactivate()
                }
                NativeActivation.FAILED -> {
                    stopUnhealthyNativeVpn()
                    return store.load()
                }
                NativeActivation.WAIT -> return snapshot
            }
        }
        // Reopening the app reads the platform session instead of starting a process-owned tunnel.
        if (online && snapshot.message.isNotBlank() &&
            snapshot.mode in setOf(ProtectionMode.SETUP_REQUIRED, ProtectionMode.PROTECTION_ERROR)) {
            return controller.reactivate()
        }
        if (state == NativeState.CONNECTED && !online && !nativeStopFailed) {
            val since = nativeUnhealthySince ?: elapsed.also { nativeUnhealthySince = it }
            if (NativeVpnPolicy.activation(state, false, elapsed - since,
                incompatibleRouting = network == NativeNetwork.INCOMPATIBLE) == NativeActivation.FAILED) {
                stopUnhealthyNativeVpn()
                return store.load()
            }
        } else nativeUnhealthySince = null
        return snapshot
    }

    private fun stopUnhealthyNativeVpn() {
        val locked = nativeVpn.lockdownActive()
        val stopped = !locked && runCatching { nativeVpn.stop() }.isSuccess
        nativeUnhealthySince = null
        nativeStopFailed = !stopped
        if (stopped) store.setNativeProfileReady(false)
        activationFailed(if (stopped) R.string.native_vpn_failed else R.string.native_vpn_stop_in_settings)
    }

    private fun activationFailed(error: Int = R.string.start_failed) {
        consentPending = false
        startPending = false
        val snapshot = store.load()
        if (!BuildConfig.NATIVE_VPN_PILOT || snapshot.mode !in setOf(ProtectionMode.WAITING,
                ProtectionMode.READY_TO_DISABLE)) {
            store.save(snapshot.copy(mode = ProtectionMode.PROTECTION_ERROR))
        }
        render(store.load())
        showError(error)
    }

    private fun confirmDisable() {
        clearError()
        if (BuildConfig.NATIVE_VPN_PILOT && nativeVpn.alwaysOn()) {
            showError(R.string.native_vpn_always_on)
            return
        }
        val untilDate = selectedDateOption
        val date = selectedDateMs
        if (untilDate && (date == null || date <= System.currentTimeMillis())) {
            showError(R.string.date_required)
            return
        }
        safeAction {
            requireRunning()
            if (BuildConfig.NATIVE_VPN_PILOT && runCatching { nativeVpn.stop() }.isFailure) {
                showError(R.string.state_changed)
                return@safeAction
            }
            if (untilDate) controller.disableUntil(requireNotNull(date), System.currentTimeMillis())
            else controller.disableManually()
            if (!BuildConfig.NATIVE_VPN_PILOT) BlockVpnService.stopProtection(this)
        }
    }

    private fun requireRunning() {
        check(vpnRunning()) { "VPN is not active." }
    }

    private fun safeAction(action: () -> Unit) {
        clearError()
        try { action() } catch (_: IllegalStateException) {
            showError(R.string.state_changed)
        } catch (_: IllegalArgumentException) {
            showError(R.string.date_required)
        }
        refresh()
    }

    private fun formatDate(epochMs: Long): String = DateFormat.getDateTimeInstance(
        DateFormat.MEDIUM, DateFormat.SHORT, Locale.forLanguageTag("pt-BR")).format(Date(epochMs))

    private fun clearError() {
        findViewById<TextView>(R.id.action_error).apply {
            text = ""
            visibility = View.GONE
        }
    }

    private fun showError(message: Int) {
        findViewById<TextView>(R.id.action_error).apply {
            setText(message)
            visibility = View.VISIBLE
        }
    }

    companion object {
        private const val VPN_REQUEST = 100
    }
}
