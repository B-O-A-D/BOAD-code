package com.ba.protector

import android.graphics.Bitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class PhotoBitmapLoaderTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun decodesLargePhotoWithinThumbnailBounds() {
        withPhoto(1200, 800) { file ->
            val result = PhotoBitmapLoader.decode(file, 320)
            assertNotNull(result)
            result!!.useBitmap {
                assertTrue(width <= 320)
                assertTrue(height <= 320)
            }
        }
    }

    @Test fun doesNotEnlargeSmallPhoto() {
        withPhoto(100, 60) { file ->
            val result = PhotoBitmapLoader.decode(file, 320)
            assertNotNull(result)
            result!!.useBitmap {
                assertEquals(100, width)
                assertEquals(60, height)
            }
        }
    }

    private fun withPhoto(width: Int, height: Int, test: (File) -> Unit) {
        val file = File.createTempFile("photo_sample_", ".jpg", context.cacheDir)
        try {
            val source = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            try { file.outputStream().use { source.compress(Bitmap.CompressFormat.JPEG, 90, it) } }
            finally { source.recycle() }
            test(file)
        } finally { file.delete() }
    }

    private inline fun Bitmap.useBitmap(block: Bitmap.() -> Unit) {
        try { block() } finally { recycle() }
    }
}
