package com.ba.protector

import android.app.Activity
import android.app.Dialog
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/** Photos and the personal message share one surface so advancing never opens another screen. */
class ReflectionFlowOverlay(
    private val activity: Activity,
    private val photos: List<AppealPhotoStore.Photo>,
    private val message: String,
    startIndex: Int,
    private val preview: Boolean,
    private val onViewed: () -> Unit,
    private val onComplete: () -> Unit,
    private val onKeepProtection: () -> Unit,
) {
    private val container = activity.findViewById<ViewGroup>(android.R.id.content)
    private val view = activity.layoutInflater.inflate(R.layout.reflection_flow, container, false)
    private val obscuredViews = mutableListOf<Pair<View, Int>>()
    private var fullScreenDialog: Dialog? = null
    private var index = startIndex

    val isShowing: Boolean get() = view.parent != null

    fun show() {
        require(index in 0..photos.size)
        if (isShowing) return
        view.isClickable = true
        view.isFocusable = true
        view.findViewById<TextView>(R.id.reflection_flow_title).text =
            if (preview) "Prévia da reflexão" else "Antes de decidir"
        view.findViewById<ImageButton>(R.id.reflection_flow_back).setOnClickListener { keepProtection() }
        view.findViewById<ImageView>(R.id.reflection_flow_photo).setOnClickListener { showFullScreenPhoto() }
        view.findViewById<Button>(R.id.reflection_flow_primary).setOnClickListener {
            if (index < photos.size) {
                onViewed()
                index++
                render()
            } else keepProtection()
        }
        view.findViewById<Button>(R.id.reflection_flow_secondary).setOnClickListener {
            if (index < photos.size || preview) keepProtection() else {
                dismiss()
                onComplete()
            }
        }
        repeat(container.childCount) { childIndex ->
            container.getChildAt(childIndex).also { child ->
                obscuredViews += child to child.importantForAccessibility
                child.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            }
        }
        container.addView(view, ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        view.bringToFront()
        view.requestFocus()
        render()
    }

    fun keepProtection() {
        dismiss()
        onKeepProtection()
    }

    fun dismiss() {
        fullScreenDialog?.dismiss()
        fullScreenDialog = null
        (view.parent as? ViewGroup)?.removeView(view)
        obscuredViews.forEach { (child, importance) -> child.importantForAccessibility = importance }
        obscuredViews.clear()
    }

    private fun render() {
        ReflectionStageIndicator.render(
            view.findViewById<LinearLayout>(R.id.reflection_flow_progress),
            ReflectionStages(photos.size, index),
        )
        val onMessage = index == photos.size
        view.findViewById<TextView>(R.id.reflection_flow_label).text =
            if (onMessage) "SUA MENSAGEM" else "FOTO ${index + 1} DE ${photos.size}"
        view.findViewById<View>(R.id.reflection_flow_photo_panel).visibility =
            if (onMessage) View.GONE else View.VISIBLE
        view.findViewById<View>(R.id.reflection_flow_message_scroll).visibility =
            if (onMessage) View.VISIBLE else View.GONE
        view.findViewById<Button>(R.id.reflection_flow_primary).text = when {
            onMessage && preview -> "Fechar prévia"
            onMessage -> "Manter proteção"
            index == photos.lastIndex -> "Ver minha mensagem"
            else -> "Próxima foto"
        }
        view.findViewById<Button>(R.id.reflection_flow_secondary).apply {
            visibility = if (onMessage && preview) View.GONE else View.VISIBLE
            text = if (onMessage) "Prosseguir com a desativação" else
                if (preview) "Fechar prévia" else "Manter proteção"
        }
        if (onMessage) {
            view.findViewById<TextView>(R.id.reflection_flow_message).text = message
        } else {
            val photoIndex = index
            val bitmap = PhotoBitmapLoader.decode(photos[photoIndex].file, 720)
            view.findViewById<ImageView>(R.id.reflection_flow_photo).apply {
                setImageBitmap(bitmap)
                contentDescription = "Foto pessoal ${photoIndex + 1} de ${photos.size}. Toque para ampliar"
            }
            val frame = view.findViewById<FrameLayout>(R.id.reflection_flow_photo_frame)
            frame.post {
                if (!isShowing || index != photoIndex) return@post
                val panelWidth = view.findViewById<View>(R.id.reflection_flow_photo_panel).width
                val contentHeight = view.findViewById<View>(R.id.reflection_flow_content).height
                val captionHeight = view.findViewById<View>(R.id.reflection_flow_photo_caption).height
                val maxHeight = (contentHeight - captionHeight - dp(38)).coerceAtLeast(1)
                if (panelWidth <= 0) return@post
                val size = bitmap?.let { PhotoFrameSize.fit(it.width, it.height, panelWidth, maxHeight) }
                    ?: PhotoFrameSize(panelWidth, minOf(panelWidth, maxHeight))
                val params = frame.layoutParams as LinearLayout.LayoutParams
                if (params.width != size.width || params.height != size.height) {
                    params.width = size.width
                    params.height = size.height
                    params.gravity = Gravity.CENTER_HORIZONTAL
                    frame.layoutParams = params
                }
            }
        }
    }

    private fun showFullScreenPhoto() {
        if (index >= photos.size || fullScreenDialog?.isShowing == true) return
        val viewer = Dialog(activity, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        viewer.setContentView(R.layout.appeal_photo_fullscreen)
        viewer.findViewById<ImageView>(R.id.appeal_fullscreen_image).apply {
            setImageURI(Uri.fromFile(photos[index].file))
            contentDescription = "Foto pessoal ampliada ${index + 1} de ${photos.size}"
        }
        viewer.findViewById<ImageButton>(R.id.appeal_fullscreen_close).setOnClickListener {
            viewer.dismiss()
        }
        viewer.setOnDismissListener { fullScreenDialog = null }
        fullScreenDialog = viewer
        viewer.show()
        viewer.window?.apply {
            setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN)
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
        }
    }

    private fun dp(value: Int): Int = (value * activity.resources.displayMetrics.density + 0.5f).toInt()
}
