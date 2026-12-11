package com.ba.protector

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Test
import org.w3c.dom.Element

class DeviceAdminManifestTest {
    @Test fun sharedManifestDeclaresDeviceAdministratorForStandardApp() {
        val receivers = adminReceivers("src/main/AndroidManifest.xml")
        assertEquals(1, receivers.size)
        val receiver = receivers.single()
        assertEquals("com.ba.protector.PilotDeviceAdminReceiver", receiver.getAttributeNS(android, "name"))
        assertEquals("true", receiver.getAttributeNS(android, "exported"))
        val action = receiver.getElementsByTagName("action").item(0) as Element
        assertEquals("android.app.action.DEVICE_ADMIN_ENABLED", action.getAttributeNS(android, "name"))
        val metadata = receiver.getElementsByTagName("meta-data").item(0) as Element
        assertEquals("android.app.device_admin", metadata.getAttributeNS(android, "name"))
        assertEquals("@xml/pilot_device_admin", metadata.getAttributeNS(android, "resource"))
    }

    @Test fun administratorDeclaresNoDeviceManagementPolicies() {
        val admin = readXml("src/main/res/xml/pilot_device_admin.xml")
        assertEquals("device-admin", admin.tagName)
        val policies = admin.getElementsByTagName("uses-policies").item(0) as Element
        assertEquals(0, (0 until policies.childNodes.length).count { policies.childNodes.item(it) is Element })
    }

    private fun adminReceivers(path: String): List<Element> {
        val receivers = readXml(path).getElementsByTagName("receiver")
        return (0 until receivers.length).map { receivers.item(it) as Element }
            .filter { it.getAttributeNS(android, "permission") == "android.permission.BIND_DEVICE_ADMIN" }
    }

    private fun readXml(path: String): Element = DocumentBuilderFactory.newInstance().apply {
        isNamespaceAware = true
    }.newDocumentBuilder().parse(File(path)).documentElement

    private companion object {
        const val android = "http://schemas.android.com/apk/res/android"
    }
}
