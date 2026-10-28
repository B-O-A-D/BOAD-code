package com.ba.protector

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import java.io.File
import java.util.UUID

class AppealPhotoStore(
    context: Context,
    preferencesName: String = "appeal_photos",
) {
    data class Photo(val id: String, val file: File)

    private val appContext = context.applicationContext
    private val preferences = appContext.getSharedPreferences(preferencesName, Context.MODE_PRIVATE)
    private val directory = File(appContext.filesDir, preferencesName).apply { mkdirs() }

    @Synchronized fun photos(): List<Photo> = storedIds()
        .filter { it.matches(Regex("[a-f0-9-]+")) }
        .map { Photo(it, File(directory, "$it.jpg")) }
        .filter { it.file.isFile }

    @Synchronized fun importPhotos(uris: List<Uri>): Int {
        val current = photos().map { it.id }.toMutableList()
        val added = mutableListOf<String>()
        AppealPhotoPolicy.accept(uris, current.size).forEach { uri ->
            val id = UUID.randomUUID().toString()
            val output = File(directory, "$id.jpg")
            try {
                val bitmap = decodeReduced(uri)
                val saved = try {
                    output.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }
                } finally {
                    bitmap.recycle()
                }
                if (saved && output.length() > 0) added += id else output.delete()
            } catch (_: Exception) {
                output.delete()
            }
        }
        if (added.isEmpty()) return 0
        if (!preferences.edit().putString(KEY_PHOTOS, (current + added).joinToString(",")).commit()) {
            added.forEach { File(directory, "$it.jpg").delete() }
            return 0
        }
        return added.size
    }

    @Synchronized fun remove(id: String): Boolean {
        val current = photos().map { it.id }
        if (id !in current) return false
        if (!preferences.edit().putString(KEY_PHOTOS, current.filterNot { it == id }.joinToString(",")).commit()) return false
        File(directory, "$id.jpg").delete()
        return true
    }

    private fun storedIds(): List<String> = preferences.getString(KEY_PHOTOS, "")
        .orEmpty().split(',').filter { it.isNotBlank() }

    private fun decodeReduced(uri: Uri): Bitmap {
        val resolver = appContext.contentResolver
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
                val width = info.size.width
                val height = info.size.height
                require(width > 0 && height > 0) { "Invalid image dimensions" }
                val scale = minOf(1f, 1200f / maxOf(width, height))
                decoder.setTargetSize(maxOf(1, (width * scale).toInt()), maxOf(1, (height * scale).toInt()))
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Invalid image" }
        val options = BitmapFactory.Options()
        while (maxOf(bounds.outWidth, bounds.outHeight) / options.inSampleSize > 1200) {
            options.inSampleSize *= 2
        }
        return resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: error("Could not read image")
    }

    private companion object { const val KEY_PHOTOS = "photos" }
}
