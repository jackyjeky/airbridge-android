package com.airbridge.local.server

/**
 * Builds the per-request web page: the browser's language goes on the `<html>`
 * tag, and the CSP nonce goes on every style and script block (the JSON text
 * dictionary included). Rendering is idempotent: an existing nonce is replaced,
 * never doubled.
 */
object WebPage {

    private val HTML_LANG = Regex("<html lang=\"[a-zA-Z-]+\">")
    private val NONCE_ATTR = Regex("\\s+nonce=\"[^\"]*\"")
    private val STYLE = Regex("<style(?=[\\s>])")
    private val SCRIPT = Regex("<script(?=[\\s>])")

    fun render(html: String, lang: String, nonce: String): String = html
        .replace(HTML_LANG, "<html lang=\"$lang\">")
        .replace(NONCE_ATTR, "")
        .replace(STYLE, "<style nonce=\"$nonce\"")
        .replace(SCRIPT, "<script nonce=\"$nonce\"")
}
