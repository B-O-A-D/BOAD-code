package com.ba.protector

import android.app.Activity
import android.app.AlertDialog
import android.app.admin.DevicePolicyManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TableLayout
import android.widget.TableRow
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class AuxScreens(
    private val activity: Activity,
    private val store: ProtectionStateStore,
    private val vpnRunning: () -> Boolean,
    private val onRender: () -> Unit,
    private val onMessageSaved: (String) -> Unit,
    private val onDateSelected: (Long) -> Unit,
    savedState: Bundle?,
) {
    private enum class Screen { MAIN, SETTINGS, MESSAGE, DATE, TIME }
    private var screen = savedState?.getString("aux_screen")?.let { name ->
        runCatching { Screen.valueOf(name) }.getOrNull()
    } ?: Screen.MAIN
    private var draftDateMs = savedState?.getLong("aux_draft_date")
        ?: (System.currentTimeMillis() + 60 * 60 * 1000L)
    private var visibleMonthMs = savedState?.getLong("aux_visible_month") ?: draftDateMs
    private val restoredHour = savedState?.getString("aux_time_hour")
    private val restoredMinute = savedState?.getString("aux_time_minute")
    private var calendarDirty = true
    private var editorError = false
    private val locale = Locale.forLanguageTag("pt-BR")
    private val pilotAdmin = if (BuildConfig.DEVICE_ADMIN_PILOT && Build.VERSION.SDK_INT >= 33 &&
        activity.packageManager.hasSystemFeature(PackageManager.FEATURE_DEVICE_ADMIN)
    ) {
        ComponentName(activity, PilotDeviceAdminReceiver::class.java)
    } else null

    val isMain: Boolean get() = screen == Screen.MAIN

    init {
        activity.findViewById<ImageButton>(R.id.aux_back).setOnClickListener { back() }
        activity.findViewById<Button>(R.id.open_message_editor).setOnClickListener { openMessageEditor() }
        pilotAdmin?.let { component ->
            activity.findViewById<View>(R.id.device_admin_settings).visibility = View.VISIBLE
            activity.findViewById<Button>(R.id.authorize_device_admin).setOnClickListener {
                requestDeviceAdmin(component)
            }
        }
        activity.findViewById<View>(R.id.always_on_settings).visibility =
            if (Build.VERSION.SDK_INT >= 24) View.VISIBLE else View.GONE
        activity.findViewById<TextView>(R.id.always_on_instructions).text = activity.getString(
            R.string.always_on_instructions, activity.getString(R.string.app_name),
        )
        activity.findViewById<Button>(R.id.open_vpn_settings).setOnClickListener {
            try {
                activity.startActivity(Intent(Settings.ACTION_VPN_SETTINGS))
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(activity, R.string.vpn_settings_fallback, Toast.LENGTH_LONG).show()
            }
        }
        activity.findViewById<Switch>(R.id.safe_search_switch).setOnClickListener { toggleSafeSearch() }
        activity.findViewById<Button>(R.id.safe_search_confirm).setOnClickListener { confirmSafeSearch() }
        activity.findViewById<Button>(R.id.safe_search_cancel).setOnClickListener {
            store.cancelSafeSearchDisable()
            onRender()
        }
        activity.findViewById<Button>(R.id.calendar_previous).setOnClickListener { moveMonth(-1) }
        activity.findViewById<Button>(R.id.calendar_next).setOnClickListener { moveMonth(1) }
        activity.findViewById<EditText>(R.id.message_editor_input).apply {
            setText(savedState?.getString("aux_message_draft") ?: store.load().message)
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    updateMessageCount()
                    if (editorError && !s.isNullOrBlank()) showEditorError(false)
                }
                override fun afterTextChanged(s: Editable?) = Unit
            })
        }
        updateMessageCount()
        if (screen == Screen.TIME) {
            setTimeInputs()
            restoredHour?.let { activity.findViewById<EditText>(R.id.time_hour).setText(it) }
            restoredMinute?.let { activity.findViewById<EditText>(R.id.time_minute).setText(it) }
        }
    }

    fun saveState(outState: Bundle) {
        outState.putString("aux_screen", screen.name)
        outState.putLong("aux_draft_date", draftDateMs)
        outState.putLong("aux_visible_month", visibleMonthMs)
        outState.putString("aux_message_draft",
            activity.findViewById<EditText>(R.id.message_editor_input).text.toString())
        outState.putString("aux_time_hour", activity.findViewById<EditText>(R.id.time_hour).text.toString())
        outState.putString("aux_time_minute", activity.findViewById<EditText>(R.id.time_minute).text.toString())
    }

    fun openSettings() {
        screen = Screen.SETTINGS
        showScreen()
    }

    fun openDate(selectedDateMs: Long?) {
        draftDateMs = selectedDateMs ?: (System.currentTimeMillis() + 60 * 60 * 1000L)
        visibleMonthMs = draftDateMs
        calendarDirty = true
        screen = Screen.DATE
        showScreen()
    }

    fun back(): Boolean {
        when (screen) {
            Screen.MAIN -> return false
            Screen.SETTINGS, Screen.DATE -> screen = Screen.MAIN
            Screen.MESSAGE -> {
                hideKeyboard()
                screen = Screen.SETTINGS
            }
            Screen.TIME -> {
                hideKeyboard()
                screen = Screen.DATE
                calendarDirty = true
            }
        }
        showScreen()
        return true
    }

    fun render(snapshot: ProtectionSnapshot) {
        if (screen in setOf(Screen.DATE, Screen.TIME) && snapshot.mode != ProtectionMode.READY_TO_DISABLE) {
            screen = Screen.MAIN
        }
        activity.findViewById<View>(R.id.main_root).visibility = if (isMain) View.VISIBLE else View.GONE
        activity.findViewById<View>(R.id.aux_root).visibility = if (isMain) View.GONE else View.VISIBLE
        activity.findViewById<View>(R.id.settings_panel).visibility = if (screen == Screen.SETTINGS) View.VISIBLE else View.GONE
        activity.findViewById<View>(R.id.message_editor_panel).visibility = if (screen == Screen.MESSAGE) View.VISIBLE else View.GONE
        activity.findViewById<View>(R.id.date_picker_panel).visibility = if (screen == Screen.DATE) View.VISIBLE else View.GONE
        activity.findViewById<View>(R.id.time_picker_panel).visibility = if (screen == Screen.TIME) View.VISIBLE else View.GONE
        if (isMain) return

        val title = activity.findViewById<TextView>(R.id.aux_header_title)
        val primary = activity.findViewById<Button>(R.id.aux_primary_action)
        val secondary = activity.findViewById<Button>(R.id.aux_secondary_action)
        secondary.visibility = if (screen == Screen.SETTINGS) View.GONE else View.VISIBLE
        when (screen) {
            Screen.SETTINGS -> {
                title.text = "Configurações"
                primary.text = "Concluir"
                primary.setOnClickListener { back() }
                activity.findViewById<View>(R.id.vpn_lockdown_warning).visibility =
                    if (BlockVpnService.lockdownActive) View.VISIBLE else View.GONE
                pilotAdmin?.let(::renderDeviceAdmin)
                renderSafeSearch()
            }
            Screen.MESSAGE -> {
                title.text = "Mensagem pessoal"
                primary.text = "Salvar mensagem"
                primary.setOnClickListener { saveMessage() }
                secondary.setOnClickListener { back() }
            }
            Screen.DATE -> {
                title.text = "Escolher duração"
                primary.text = "Continuar para horário"
                primary.setOnClickListener {
                    screen = Screen.TIME
                    setTimeInputs()
                    showScreen()
                }
                secondary.setOnClickListener { cancelDateSelection() }
                if (calendarDirty) renderCalendar()
            }
            Screen.TIME -> {
                title.text = "Escolher duração"
                primary.text = "Confirmar horário"
                primary.setOnClickListener { confirmTime() }
                secondary.setOnClickListener { cancelDateSelection() }
                activity.findViewById<TextView>(R.id.time_selected_date).text =
                    SimpleDateFormat("d 'de' MMMM 'de' yyyy", locale).format(Date(draftDateMs))
            }
            Screen.MAIN -> Unit
        }
    }

    private fun showScreen() {
        activity.findViewById<TextView>(R.id.aux_action_error).visibility = View.GONE
        onRender()
        activity.findViewById<ScrollView>(R.id.aux_scroll).scrollTo(0, 0)
    }

    private fun requestDeviceAdmin(component: ComponentName) {
        val consent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
            .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, component)
            .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, activity.getString(R.string.device_admin_explanation))
        try {
            activity.startActivity(consent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(activity, R.string.device_admin_unavailable, Toast.LENGTH_LONG).show()
        }
    }

    private fun renderDeviceAdmin(component: ComponentName) {
        val active = activity.getSystemService(DevicePolicyManager::class.java)?.isAdminActive(component) == true
        activity.findViewById<TextView>(R.id.device_admin_status).setText(
            if (active) R.string.device_admin_enabled else R.string.device_admin_disabled,
        )
        activity.findViewById<Button>(R.id.authorize_device_admin).visibility =
            if (active) View.GONE else View.VISIBLE
    }

    private fun openMessageEditor() {
        val input = activity.findViewById<EditText>(R.id.message_editor_input)
        input.setText(store.load().message)
        input.setSelection(input.text.length)
        showEditorError(false)
        screen = Screen.MESSAGE
        showScreen()
    }

    private fun updateMessageCount() {
        val count = activity.findViewById<EditText>(R.id.message_editor_input).text.length
        activity.findViewById<TextView>(R.id.message_character_count).text = "$count / 2.000"
    }

    private fun showEditorError(visible: Boolean) {
        editorError = visible
        activity.findViewById<View>(R.id.message_editor_card).setBackgroundResource(
            if (visible) R.drawable.card_error else R.drawable.card_outline)
        activity.findViewById<TextView>(R.id.message_editor_label).setTextColor(
            if (visible) 0xffbf4338.toInt() else 0xff236a52.toInt())
        activity.findViewById<View>(R.id.message_editor_error).visibility = if (visible) View.VISIBLE else View.GONE
        activity.findViewById<View>(R.id.message_editor_private).visibility = if (visible) View.GONE else View.VISIBLE
    }

    private fun saveMessage() {
        val message = activity.findViewById<EditText>(R.id.message_editor_input).text.toString().trim()
        if (message.isBlank()) {
            showEditorError(true)
            return
        }
        if (!store.updateMessage(message)) {
            activity.findViewById<TextView>(R.id.aux_action_error).apply {
                text = activity.getString(R.string.message_save_failed)
                visibility = View.VISIBLE
            }
            return
        }
        hideKeyboard()
        onMessageSaved(message)
        screen = Screen.SETTINGS
        showScreen()
    }

    private fun toggleSafeSearch() {
        if (store.safeSearchEnabled()) {
            val mode = store.load().mode
            val protectionRunning = vpnRunning() && mode in setOf(
                ProtectionMode.PROTECTED, ProtectionMode.WAITING, ProtectionMode.READY_TO_DISABLE)
            if (!protectionRunning || store.safeSearchRemaining() == null) {
                store.requestSafeSearchDisable(protectionRunning)
            }
        } else store.enableSafeSearch()
        renderSafeSearch()
    }

    private fun renderSafeSearch() {
        val enabled = store.safeSearchEnabled()
        val remaining = store.safeSearchRemaining()
        activity.findViewById<Switch>(R.id.safe_search_switch).isChecked = enabled
        activity.findViewById<TextView>(R.id.safe_search_setting_status).apply {
            text = if (enabled) "Preferência ligada" else "Preferência desligada"
            setTextColor(if (enabled) 0xff236a52.toInt() else 0xff9f5d16.toInt())
        }
        activity.findViewById<View>(R.id.safe_search_pending).visibility = if (remaining == null) View.GONE else View.VISIBLE
        if (remaining != null) {
            activity.findViewById<TextView>(R.id.safe_search_wait_text).text =
                if (remaining > 0L) "Pausa para alterar: ${ProtectionUiPolicy.countdown(remaining)}" else
                    "A pausa terminou. Leia sua mensagem antes de confirmar."
            activity.findViewById<Button>(R.id.safe_search_confirm).apply {
                isEnabled = remaining == 0L
                alpha = if (isEnabled) 1f else 0.45f
            }
        }
    }

    private fun confirmSafeSearch() {
        if (store.safeSearchRemaining() != 0L) return
        AlertDialog.Builder(activity)
            .setTitle("Desativar o filtro de buscas?")
            .setMessage(store.load().message + "\n\nO bloqueio de sites adultos continuará ativo.")
            .setNegativeButton("Manter filtro") { _, _ ->
                store.cancelSafeSearchDisable()
                onRender()
            }
            .setPositiveButton("Confirmar desativação") { _, _ ->
                store.confirmSafeSearchDisable()
                onRender()
            }.show()
    }

    private fun cancelDateSelection() {
        hideKeyboard()
        screen = Screen.MAIN
        showScreen()
    }

    private fun moveMonth(months: Int) {
        val calendar = Calendar.getInstance().apply {
            timeInMillis = visibleMonthMs
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, months)
        }
        visibleMonthMs = calendar.timeInMillis
        calendarDirty = true
        renderCalendar()
    }

    private fun renderCalendar() {
        calendarDirty = false
        val month = Calendar.getInstance().apply {
            timeInMillis = visibleMonthMs
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val selected = Calendar.getInstance().apply { timeInMillis = draftDateMs }
        val dayOfMonth = selected.get(Calendar.DAY_OF_MONTH)
        activity.findViewById<TextView>(R.id.selected_calendar_day).text =
            SimpleDateFormat("EEEE, d 'de' MMMM", locale).format(Date(draftDateMs))
                .replaceFirstChar { it.titlecase(locale) }
        activity.findViewById<TextView>(R.id.calendar_month).text =
            SimpleDateFormat("MMMM yyyy", locale).format(Date(visibleMonthMs))
                .replaceFirstChar { it.titlecase(locale) }
        val table = activity.findViewById<TableLayout>(R.id.calendar_table)
        table.removeAllViews()
        val headings = listOf("D", "S", "T", "Q", "Q", "S", "S")
        val headingRow = TableRow(activity)
        headings.forEach { label -> headingRow.addView(dayCell(label, false, false, null)) }
        table.addView(headingRow)
        val offset = month.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
        val days = month.getActualMaximum(Calendar.DAY_OF_MONTH)
        val weeks = (offset + days + 6) / 7
        repeat(weeks) { week ->
            val row = TableRow(activity)
            repeat(7) { weekday ->
                val day = week * 7 + weekday - offset + 1
                val valid = day in 1..days
                val highlighted = valid && day == dayOfMonth &&
                    month.get(Calendar.YEAR) == selected.get(Calendar.YEAR) &&
                    month.get(Calendar.MONTH) == selected.get(Calendar.MONTH)
                row.addView(dayCell(if (valid) day.toString() else "", highlighted, valid,
                    if (valid) {
                        {
                            val chosen = Calendar.getInstance().apply {
                                timeInMillis = draftDateMs
                                set(Calendar.DAY_OF_MONTH, 1)
                                set(Calendar.YEAR, month.get(Calendar.YEAR))
                                set(Calendar.MONTH, month.get(Calendar.MONTH))
                                set(Calendar.DAY_OF_MONTH, day)
                            }
                            draftDateMs = chosen.timeInMillis
                            renderCalendar()
                        }
                    } else null))
            }
            table.addView(row)
        }
    }

    private fun dayCell(label: String, selected: Boolean, clickable: Boolean, action: (() -> Unit)?): View {
        val holder = LinearLayout(activity).apply {
            gravity = Gravity.CENTER
            layoutParams = TableRow.LayoutParams(0, dp(48), 1f)
            if (clickable) {
                contentDescription = "Dia $label"
                isClickable = true
                isFocusable = true
                setOnClickListener { action?.invoke() }
            }
        }
        val text = TextView(activity).apply {
            this.text = label
            textSize = if (clickable) 14f else 11f
            gravity = Gravity.CENTER
            setTextColor(if (selected) Color.WHITE else if (clickable) 0xff1b332e.toInt() else 0xff60716b.toInt())
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38))
            if (selected) setBackgroundResource(R.drawable.calendar_selected)
        }
        holder.addView(text)
        return holder
    }

    private fun setTimeInputs() {
        val calendar = Calendar.getInstance().apply { timeInMillis = draftDateMs }
        activity.findViewById<EditText>(R.id.time_hour).setText("%02d".format(locale, calendar.get(Calendar.HOUR_OF_DAY)))
        activity.findViewById<EditText>(R.id.time_minute).setText("%02d".format(locale, calendar.get(Calendar.MINUTE)))
    }

    private fun confirmTime() {
        val calendar = Calendar.getInstance().apply { timeInMillis = draftDateMs }
        val hour = activity.findViewById<EditText>(R.id.time_hour).text.toString().toIntOrNull() ?: -1
        val minute = activity.findViewById<EditText>(R.id.time_minute).text.toString().toIntOrNull() ?: -1
        val selected = DateTimeSelection.futureEpochOrNull(
            calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH),
            hour, minute, System.currentTimeMillis())
        if (selected == null) {
            activity.findViewById<TextView>(R.id.aux_action_error).apply {
                text = activity.getString(R.string.date_required)
                visibility = View.VISIBLE
            }
            return
        }
        hideKeyboard()
        screen = Screen.MAIN
        onDateSelected(selected)
    }

    private fun hideKeyboard() {
        (activity.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
            .hideSoftInputFromWindow(activity.findViewById<View>(R.id.aux_root).windowToken, 0)
        activity.currentFocus?.clearFocus()
    }

    private fun dp(value: Int) = (value * activity.resources.displayMetrics.density).toInt()
}
