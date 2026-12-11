package com.ba.protector

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Test
import org.w3c.dom.Element

class VpnSettingsLayoutTest {
    @Test fun alwaysOnCardReportsStatusWithoutOpeningAndroidSettings() {
        val layout = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
        }.newDocumentBuilder().parse(File("src/main/res/layout/aux_screen.xml"))
        val panels = layout.getElementsByTagName("LinearLayout")
        val card = (0 until panels.length).map { panels.item(it) as Element }.single {
            it.getAttributeNS("http://schemas.android.com/apk/res/android", "id") == "@+id/always_on_settings"
        }
        assertEquals(0, card.getElementsByTagName("Button").length)
    }
}
