package com.ba.protector

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class AppealPhotosUi(private val activity: Activity) {
    private val store = AppealPhotoStore(activity)
    private var renderedIds: List<String>? = null
    private var renderedEditable: Boolean? = null
    private var renderedGrid: Int? = null
    private var importing = false
    private var editable = true

    init {
        activity.findViewById<Button>(R.id.setup_add_photo).setOnClickListener { pickPhotos() }
    }

    fun render(canEdit: Boolean = editable) {
        editable = canEdit
        val photos = store.photos()
        val grid = when {
            activity.findViewById<View>(R.id.main_root).visibility == View.VISIBLE &&
                activity.findViewById<View>(R.id.setup_panel).visibility == View.VISIBLE -> R.id.setup_photo_grid
            activity.findViewById<View>(R.id.aux_root).visibility == View.VISIBLE &&
                activity.findViewById<View>(R.id.reflection_content_panel).visibility == View.VISIBLE -> R.id.settings_photo_grid
            else -> 0
        }
        if (photos.map { it.id } != renderedIds || canEdit != renderedEditable || grid != renderedGrid) {
            listOf(R.id.setup_photo_grid, R.id.settings_photo_grid).forEach { id ->
                if (id == grid) renderGrid(id, photos) else clearGrid(id)
            }
            renderedIds = photos.map { it.id }
            renderedEditable = canEdit
            renderedGrid = grid
        }
        val count = if (photos.size == AppealPhotoPolicy.MAX_PHOTOS) "3 de 3 fotos. Limite atingido."
            else "${photos.size} de 3 fotos. Você pode escolher até ${AppealPhotoPolicy.availableSlots(photos.size)}."
        val status = if (canEdit) count else "$count Cancele o pedido para editar."
        activity.findViewById<TextView>(R.id.setup_photo_count).text = status
        activity.findViewById<TextView>(R.id.settings_photo_count).text =
            "${photos.size} de ${AppealPhotoPolicy.MAX_PHOTOS} · opcionais"
        activity.findViewById<Button>(R.id.setup_add_photo).apply {
            isEnabled = canEdit && !importing && photos.size < AppealPhotoPolicy.MAX_PHOTOS
            text = when {
                importing -> "Adicionando fotos..."
                photos.size == AppealPhotoPolicy.MAX_PHOTOS -> "Limite de 3 fotos atingido"
                else -> "Adicionar fotos"
            }
        }
    }

    fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?): Boolean {
        if (requestCode != PICK_PHOTOS_REQUEST) return false
        if (resultCode != Activity.RESULT_OK || data == null) return true
        val uris = mutableListOf<Uri>()
        data.clipData?.let { clips ->
            repeat(clips.itemCount) { index -> uris += clips.getItemAt(index).uri }
        }
        if (uris.isEmpty()) data.data?.let(uris::add)
        if (uris.isEmpty()) return true
        importing = true
        render()
        Thread {
            val imported = store.importPhotos(uris)
            activity.runOnUiThread {
                if (activity.isDestroyed) return@runOnUiThread
                importing = false
                renderedIds = null
                render()
                val notice = when {
                    imported == 0 -> "Não foi possível adicionar estas fotos."
                    imported < uris.size -> "$imported foto(s) adicionada(s). Verifique o limite de 3 e os arquivos escolhidos."
                    else -> "$imported foto(s) adicionada(s)."
                }
                Toast.makeText(activity, notice, Toast.LENGTH_SHORT).show()
            }
        }.start()
        return true
    }

    private fun pickPhotos() {
        if (!editable || importing || store.photos().size >= AppealPhotoPolicy.MAX_PHOTOS) return
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
        }
        activity.startActivityForResult(intent, PICK_PHOTOS_REQUEST)
    }

    private fun renderGrid(containerId: Int, photos: List<AppealPhotoStore.Photo>) {
        val row = activity.findViewById<LinearLayout>(containerId)
        clearGrid(containerId)
        val reflectionGrid = containerId == R.id.settings_photo_grid
        row.visibility = if (photos.isEmpty() && !reflectionGrid) View.GONE else View.VISIBLE
        photos.forEachIndexed { index, photo ->
            val tile = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(0, dp(96), 1f).apply {
                    if (index > 0) marginStart = dp(8)
                }
                setBackgroundResource(R.drawable.card_outline)
                clipToOutline = true
            }
            tile.addView(ImageView(activity).apply {
                layoutParams = FrameLayout.LayoutParams(-1, -1)
                scaleType = ImageView.ScaleType.CENTER_CROP
                PhotoBitmapLoader.decode(photo.file, 320)?.let(::setImageBitmap)
                contentDescription = "Foto pessoal ${index + 1}"
            })
            tile.addView(Button(activity).apply {
                layoutParams = FrameLayout.LayoutParams(dp(36), dp(36), Gravity.TOP or Gravity.END)
                setBackgroundResource(R.drawable.settings_circle)
                text = "×"
                textSize = 20f
                setTextColor(0xff1b332e.toInt())
                contentDescription = "Remover foto ${index + 1}"
                isEnabled = editable
                alpha = if (editable) 1f else 0.45f
                setOnClickListener {
                    if (!editable) return@setOnClickListener
                    if (store.remove(photo.id)) {
                        renderedIds = null
                        render()
                    } else Toast.makeText(activity, "Não foi possível remover a foto.", Toast.LENGTH_SHORT).show()
                }
            })
            row.addView(tile)
        }
        if (reflectionGrid) {
            repeat(AppealPhotoPolicy.MAX_PHOTOS - photos.size) { slot ->
                row.addView(Button(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(0, dp(96), 1f).apply {
                        if (photos.size + slot > 0) marginStart = dp(8)
                    }
                    setBackgroundResource(R.drawable.photo_empty_slot)
                    text = "+\nAdicionar"
                    textSize = 14f
                    setTextColor(0xff236a52.toInt())
                    isAllCaps = false
                    contentDescription = "Adicionar foto"
                    isEnabled = editable && !importing
                    alpha = if (isEnabled) 1f else 0.45f
                    setOnClickListener { pickPhotos() }
                })
            }
        }
    }

    private fun clearGrid(containerId: Int) {
        activity.findViewById<LinearLayout>(containerId).apply {
            for (index in 0 until childCount) {
                (getChildAt(index) as? FrameLayout)?.getChildAt(0)?.let { image ->
                    (image as? ImageView)?.setImageDrawable(null)
                }
            }
            removeAllViews()
        }
    }

    private fun dp(value: Int): Int = (value * activity.resources.displayMetrics.density + 0.5f).toInt()

    companion object { private const val PICK_PHOTOS_REQUEST = 101 }
}
