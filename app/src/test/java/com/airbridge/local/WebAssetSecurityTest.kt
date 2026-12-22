package com.airbridge.local

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Reads the real web page: its security promises must hold in the file we ship. */
class WebAssetSecurityTest {

    private val html = File("src/main/assets/web/index.html").readText()

    @Test
    fun there_are_no_inline_event_handlers() {
        val handlers = Regex("""\son[a-z]+\s*=""").findAll(html).map { it.value }.toList()
        assertTrue("inline handlers left: $handlers", handlers.isEmpty())
    }

    @Test
    fun no_dynamic_inner_html_is_left() {
        // The one exception is the static Apple Pay SVG, which carries no data.
        val lines = html.lines().filter { it.contains("innerHTML") }
        assertTrue(
            "innerHTML lines: $lines",
            lines.all { it.contains("iconEl.innerHTML") }
        )
        assertTrue(html.contains("function isSafeHttpUrl"))
        assertTrue(html.contains("noopener"))
    }
}
