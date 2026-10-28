package com.ba.protector

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class AppealPhotoStoreTest {
    @Test fun importsAtMostThreeAndPersistsUntilRemoved() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val store = AppealPhotoStore(context, "appeal_photo_test")
        store.photos().forEach { store.remove(it.id) }
        val source = File(context.cacheDir, "appeal-photo-test.png")
        Bitmap.createBitmap(1800, 1000, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.GREEN)
            source.outputStream().use { compress(Bitmap.CompressFormat.PNG, 100, it) }
            recycle()
        }
        try {
            assertEquals(3, store.importPhotos(List(4) { Uri.fromFile(source) }))
            val saved = store.photos()
            assertEquals(3, saved.size)
            assertTrue(saved.all { it.file.exists() && it.file.length() > 0 })
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(saved.first().file.path, bounds)
            assertTrue(maxOf(bounds.outWidth, bounds.outHeight) <= 1200)
            assertEquals(3, AppealPhotoStore(context, "appeal_photo_test").photos().size)
            store.remove(saved.first().id)
            assertFalse(saved.first().file.exists())
            assertEquals(1, store.importPhotos(listOf(Uri.fromFile(source))))
            assertEquals(3, store.photos().size)
        } finally {
            store.photos().forEach { store.remove(it.id) }
            source.delete()
        }
    }

    @Test fun ignoresInvalidImage() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val store = AppealPhotoStore(context, "appeal_photo_invalid_test")
        store.photos().forEach { store.remove(it.id) }
        val source = File(context.cacheDir, "appeal-photo-invalid.txt")
        try {
            source.writeText("not an image")
            assertEquals(0, store.importPhotos(listOf(Uri.fromFile(source))))
            assertTrue(store.photos().isEmpty())
        } finally {
            source.delete()
        }
    }
}
