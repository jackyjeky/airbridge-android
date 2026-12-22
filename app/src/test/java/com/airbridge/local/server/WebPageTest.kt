package com.airbridge.local.server

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The per-request page: the browser's language and the CSP nonce. */
class WebPageTest {

    private val html = File("src/main/assets/web/index.html").readText()

    @Test
    fun an_indonesian_header_renders_the_indonesian_page() {
        val page = WebPage.render(html, WebLanguage.fromAcceptLanguage("id-ID,id;q=0.9"), "n")
        assertTrue(page.contains("""<html lang="id">"""))
    }

    @Test
    fun an_english_header_or_an_empty_one_renders_the_english_page() {
        listOf("en-US,en;q=0.9", "", null).forEach { header ->
            val page = WebPage.render(html, WebLanguage.fromAcceptLanguage(header), "n")
            assertTrue("header=$header", page.contains("""<html lang="en">"""))
        }
    }

    @Test
    fun every_style_and_script_gets_the_nonce_exactly_once() {
        val page = WebPage.render(html, "en", "abc123")
        val scripts = Regex("<script").findAll(page).count()
        val scriptNonces = Regex("""<script nonce="abc123"""").findAll(page).count()
        assertEquals(scripts, scriptNonces)
        assertTrue(scripts >= 2)
        assertTrue(page.contains("""<style nonce="abc123">"""))
        assertFalse(page.contains("""nonce="abc123" nonce"""))
    }

    @Test
    fun rendering_an_already_rendered_page_does_not_double_the_nonce() {
        val once = WebPage.render(html, "id", "one")
        val twice = WebPage.render(once, "en", "two")
        assertEquals(Regex("<script").findAll(once).count(), Regex("<script").findAll(twice).count())
        assertEquals(Regex("""<script nonce="two"""").findAll(twice).count(), Regex("<script").findAll(twice).count())
        assertTrue(twice.contains("""<html lang="en">"""))
    }
}
