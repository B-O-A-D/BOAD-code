package com.ba.protector

import android.content.Intent
import android.view.View
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RedesignNavigationTest {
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
                assertTrue((0 until deviceGroup.childCount).any { index ->
                    deviceGroup.getChildAt(index).findViewById<TextView>(R.id.settings_row_title)
                        ?.text == "VPN sempre ativa"
                })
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
