package com.airbridge.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * The English default and the Indonesian translation must stay in sync: the
 * same keys and the same format specifiers (`%1$s`, `%d`, ...).
 */
class StringsParityTest {

    private fun strings(path: String): Map<String, String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File(path))
        val nodes = doc.getElementsByTagName("string")
        return (0 until nodes.length).associate {
            val element = nodes.item(it) as Element
            element.getAttribute("name") to element.textContent
        }
    }

    private fun specifiers(text: String): List<String> =
        Regex("""%(\d+\$)?[sd]""").findAll(text).map { it.value }.sorted().toList()

    @Test
    fun the_two_locales_have_the_same_keys_and_specifiers() {
        val en = strings("src/main/res/values/strings.xml")
        val id = strings("src/main/res/values-in/strings.xml")
        assertEquals("key set differs", en.keys.sorted(), id.keys.sorted())
        en.forEach { (key, value) ->
            assertEquals("specifiers of $key", specifiers(value), specifiers(id.getValue(key)))
            assertTrue(key, value.isNotBlank())
            assertTrue(key, id.getValue(key).isNotBlank())
        }
    }
}
