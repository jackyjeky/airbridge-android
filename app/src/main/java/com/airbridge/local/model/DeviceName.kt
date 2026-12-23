package com.airbridge.local.model

import android.content.Context
import android.os.Build
import android.provider.Settings

/**
 * The Android device name shown in the app and on the web page: the user's
 * choice first, then the system name, then the hardware model. Sanitising and
 * resolving are pure, so the JVM tests never need an Android context.
 */
object DeviceName {

    const val PREFS = "airbridge_prefs"
    const val CUSTOM_KEY = "device_name"
    const val MAX_LENGTH = 32
    const val FALLBACK = "Android"

    private val CONTROL = Regex("[\\p{Cntrl}]")
    private val SPACES = Regex("\\s+")

    /** One clean line, at most [MAX_LENGTH] characters; blank stays blank. */
    fun sanitize(raw: String?): String =
        CONTROL.replace(raw.orEmpty(), " ")
            .replace(SPACES, " ")
            .trim()
            .take(MAX_LENGTH)
            .trim()

    /** The first non-blank source wins: custom, system, model, then "Android". */
    fun resolve(custom: String?, system: String?, model: String?): String =
        listOf(custom, system, model)
            .map { sanitize(it) }
            .firstOrNull { it.isNotEmpty() }
            ?: FALLBACK

    /** The name saved by the user, or null when they cleared it. */
    fun savedCustom(context: Context): String? =
        sanitize(
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(CUSTOM_KEY, null)
        ).ifEmpty { null }

    /** Stores the custom name; an empty value removes the override. */
    fun saveCustom(context: Context, raw: String) {
        val clean = sanitize(raw)
        val editor = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        if (clean.isEmpty()) editor.remove(CUSTOM_KEY) else editor.putString(CUSTOM_KEY, clean)
        editor.apply()
    }

    /** The system name, when this Android build exposes it. */
    fun systemName(context: Context): String? = try {
        Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME)
    } catch (_: Exception) {
        null
    }

    /** The name to show now, from the saved choice, the system and the model. */
    fun display(context: Context): String =
        resolve(savedCustom(context), systemName(context), Build.MODEL)

    /** The text made safe for an HTML context (element text or attribute). */
    fun htmlEscape(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&#39;")
}
