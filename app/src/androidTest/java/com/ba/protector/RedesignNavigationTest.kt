package com.ba.protector

import android.content.Intent
import android.graphics.Bitmap
import android.view.View
import android.widget.Button
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class RedesignNavigationTest {
    @Test fun photosAdvanceToMessageOnTheSameSurface() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val activity = instrumentation.startActivitySync(
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ) as MainActivity
        val image = File(context.cacheDir, "reflection-flow-test.jpg")
        Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888).apply {
            image.outputStream().use { compress(Bitmap.CompressFormat.JPEG, 80, it) }
            recycle()
        }
        try {
            instrumentation.runOnMainSync {
                var viewed = 0
                var completed = 0
                val photos = listOf(
                    AppealPhotoStore.Photo("one", image),
                    AppealPhotoStore.Photo("two", image),
                )
                val flow = ReflectionFlowOverlay(activity, photos, "Minha mensagem", 0,
                    preview = false,
                    onViewed = { viewed++ },
                    onComplete = { completed++ },
                    onKeepProtection = {},
                )
                flow.show()
                val surface = activity.findViewById<View>(R.id.reflection_flow_root)
                val next = activity.findViewById<Button>(R.id.reflection_flow_primary)
                assertEquals("FOTO 1 DE 2",
                    activity.findViewById<TextView>(R.id.reflection_flow_label).text)

                next.performClick()
                assertSame(surface, activity.findViewById<View>(R.id.reflection_flow_root))
                assertEquals("FOTO 2 DE 2",
                    activity.findViewById<TextView>(R.id.reflection_flow_label).text)

                next.performClick()
                assertSame(surface, activity.findViewById<View>(R.id.reflection_flow_root))
                assertEquals("SUA MENSAGEM",
                    activity.findViewById<TextView>(R.id.reflection_flow_label).text)
                assertEquals("Minha mensagem",
                    activity.findViewById<TextView>(R.id.reflection_flow_message).text)
                assertEquals(2, viewed)
                assertEquals(0, completed)
                assertEquals(3,
                    activity.findViewById<LinearLayout>(R.id.reflection_flow_progress).childCount)

                activity.findViewById<Button>(R.id.reflection_flow_secondary).performClick()
                assertEquals(1, completed)
                assertTrue(!flow.isShowing)

                val preview = ReflectionFlowOverlay(activity, emptyList(), "Sem fotos", 0,
                    preview = true,
                    onViewed = {},
                    onComplete = {},
                    onKeepProtection = {},
                )
                preview.show()
                assertEquals("SUA MENSAGEM",
                    activity.findViewById<TextView>(R.id.reflection_flow_label).text)
                assertEquals(View.GONE,
                    activity.findViewById<View>(R.id.reflection_flow_secondary).visibility)
                activity.findViewById<Button>(R.id.reflection_flow_primary).performClick()
                assertTrue(!preview.isShowing)
            }
        } finally {
            instrumentation.runOnMainSync { activity.finish() }
            image.delete()
        }
    }

    @Test fun reflectionAndSettingsHaveSeparateNavigation() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val activity = instrumentation.startActivitySync(
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ) as MainActivity
        try {
            instrumentation.runOnMainSync {
                activity.findViewById<ImageButton>(R.id.reflection).performClick()
                assertEquals(View.VISIBLE,
                    activity.findViewById<View>(R.id.reflection_content_panel).visibility)
                assertEquals(View.VISIBLE,
                    activity.findViewById<View>(R.id.reflection_message_card).visibility)
                assertEquals(View.VISIBLE,
                    activity.findViewById<View>(R.id.reflection_photos_card).visibility)
                assertEquals(3,
                    activity.findViewById<LinearLayout>(R.id.settings_photo_grid).childCount)
                assertEquals(View.GONE,
                    activity.findViewById<View>(R.id.settings_panel).visibility)

                activity.findViewById<View>(R.id.aux_back).performClick()
                activity.findViewById<ImageButton>(R.id.settings).performClick()
                assertEquals(View.VISIBLE,
                    activity.findViewById<View>(R.id.settings_panel).visibility)
                assertEquals(View.GONE,
                    activity.findViewById<View>(R.id.reflection_content_panel).visibility)
                val deviceGroup = activity.findViewById<LinearLayout>(R.id.settings_device_group)
                val showsAlwaysOn = (0 until deviceGroup.childCount).any { index ->
                    deviceGroup.getChildAt(index).findViewById<TextView>(R.id.settings_row_title)
                        ?.text == "VPN sempre ativa"
                }
                assertEquals(!BuildConfig.SIDE_BY_SIDE_TEST, showsAlwaysOn)
                val protectionGroup = activity.findViewById<LinearLayout>(R.id.settings_protection_group)
                assertTrue((0 until protectionGroup.childCount).none { index ->
                    protectionGroup.getChildAt(index).findViewById<TextView>(R.id.settings_row_title)
                        ?.text == "VPN sempre ativa"
                })
                assertTrue(activity.findViewById<View>(R.id.reflection_message_card).parent ===
                    activity.findViewById<View>(R.id.reflection_content_panel))
                assertTrue(activity.findViewById<View>(R.id.reflection_photos_card).parent ===
                    activity.findViewById<View>(R.id.reflection_content_panel))
            }
        } finally {
            instrumentation.runOnMainSync { activity.finish() }
        }
    }
}
