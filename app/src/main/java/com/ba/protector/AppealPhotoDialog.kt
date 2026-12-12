package com.ba.protector

import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

class AppealPhotoDialog(
    private val activity: Activity,
    private val photos: List<AppealPhotoStore.Photo>,
    startIndex: Int,
    private val onViewed: () -> Unit,
    private val onComplete: () -> Unit,
    private val onKeepProtection: () -> Unit,
) {
    private val dialog = Dialog(activity)
    private var fullScreenDialog: Dialog? = null
    private var index = startIndex
    val isShowing: Boolean get() = dialog.isShowing

    fun show() {
        require(photos.isNotEmpty() && index in photos.indices)
        dialog.setContentView(R.layout.appeal_photo_dialog)
        dialog.setCancelable(false)
        dialog.setCanceledOnTouchOutside(false)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.findViewById<Button>(R.id.appeal_photo_next).setOnClickListener {
            onViewed()
            index++
            if (index < photos.size) render() else {
                dialog.dismiss()
                onComplete()
            }
        }
        dialog.findViewById<Button>(R.id.appeal_photo_keep).setOnClickListener {
            dialog.dismiss()
            onKeepProtection()
        }
        dialog.findViewById<ImageView>(R.id.appeal_photo_image).apply {
            isFocusable = true
            setOnClickListener { showFullScreenPhoto() }
        }
        val frame = dialog.findViewById<FrameLayout>(R.id.appeal_photo_frame)
        frame.layoutParams.height = minOf(dp(280), (activity.resources.displayMetrics.heightPixels * 0.34f).toInt())
        frame.requestLayout()
        render()
        dialog.show()
        dialog.window?.apply {
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            attributes = attributes.apply { dimAmount = 0.65f }
            setLayout(activity.resources.displayMetrics.widthPixels - dp(32), WindowManager.LayoutParams.WRAP_CONTENT)
        }
    }

    fun dismiss() {
        fullScreenDialog?.dismiss()
        dialog.dismiss()
    }

    private fun showFullScreenPhoto() {
        if (fullScreenDialog?.isShowing == true) return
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

    private fun render() {
        ReflectionStageIndicator.render(
            dialog.findViewById<LinearLayout>(R.id.appeal_photo_progress),
            ReflectionStages(photos.size, index),
        )
        dialog.findViewById<TextView>(R.id.appeal_photo_counter).text = "FOTO ${index + 1} DE ${photos.size}"
        dialog.findViewById<ImageView>(R.id.appeal_photo_image).apply {
            setImageBitmap(PhotoBitmapLoader.decode(photos[index].file, 720))
            contentDescription = "Foto pessoal ${index + 1} de ${photos.size}. Toque para ampliar"
        }
        dialog.findViewById<Button>(R.id.appeal_photo_next).text =
            if (index == photos.lastIndex) "Ver minha mensagem" else "Próxima foto"
    }

    private fun dp(value: Int): Int = (value * activity.resources.displayMetrics.density + 0.5f).toInt()
}
