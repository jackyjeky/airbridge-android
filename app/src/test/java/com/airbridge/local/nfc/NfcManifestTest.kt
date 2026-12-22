package com.airbridge.local.nfc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * The OS routing of HCE depends on two XML files being exactly right, so they
 * are read as real XML here instead of trusted by eye.
 */
class NfcManifestTest {

    private val android = "http://schemas.android.com/apk/res/android"

    private fun doc(path: String) = DocumentBuilderFactory.newInstance()
        .apply { isNamespaceAware = true }
        .newDocumentBuilder()
        .parse(File(path))

    private fun elements(root: Element, tag: String): List<Element> {
        val nodes = root.getElementsByTagName(tag)
        return (0 until nodes.length).map { nodes.item(it) as Element }
    }

    @Test
    fun the_hce_service_is_declared_and_routed() {
        val manifest = doc("src/main/AndroidManifest.xml").documentElement
        val service = elements(manifest, "service").firstOrNull {
            it.getAttributeNS(android, "name") == ".nfc.AirBridgeNfcService"
        }
        assertNotNull("AirBridgeNfcService tidak ada di manifest", service)
        service!!

        assertEquals("true", service.getAttributeNS(android, "exported"))
        assertEquals(
            "android.permission.BIND_NFC_SERVICE",
            service.getAttributeNS(android, "permission")
        )
        // A separate process would split the diagnostics and the session URL.
        assertEquals("", service.getAttributeNS(android, "process"))

        val actions = elements(service, "action").map { it.getAttributeNS(android, "name") }
        assertTrue(
            "actions: $actions",
            actions.contains("android.nfc.cardemulation.action.HOST_APDU_SERVICE")
        )

        val meta = elements(service, "meta-data").firstOrNull {
            it.getAttributeNS(android, "name") == "android.nfc.cardemulation.host_apdu_service"
        }
        assertNotNull("meta-data HCE tidak ada", meta)
        assertEquals("@xml/apduservice", meta!!.getAttributeNS(android, "resource"))
    }

    @Test
    fun the_aid_group_is_the_ndef_application() {
        val root = doc("src/main/res/xml/apduservice.xml").documentElement
        assertEquals("host-apdu-service", root.localName)
        assertEquals("false", root.getAttributeNS(android, "requireDeviceUnlock"))
        assertTrue(
            "description harus referensi string yang valid",
            root.getAttributeNS(android, "description").startsWith("@string/")
        )

        val groups = elements(root, "aid-group")
        assertEquals(1, groups.size)
        val group = groups.first()
        assertEquals("other", group.getAttributeNS(android, "category"))
        assertTrue(group.getAttributeNS(android, "description").startsWith("@string/"))

        val aids = elements(group, "aid-filter").map { it.getAttributeNS(android, "name") }
        assertEquals(listOf("D2760000850101"), aids)
        assertEquals(14, aids.first().length)
        assertTrue(aids.first(), aids.first().matches(Regex("^[0-9A-F]+$")))

        // No payment category anywhere: no clash with the wallet.
        val categories = groups.map { it.getAttributeNS(android, "category") }
        assertFalse(categories.contains("payment"))
    }
}
