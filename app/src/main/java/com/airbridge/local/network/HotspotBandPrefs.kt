package com.airbridge.local.network

import android.content.Context
import com.airbridge.local.model.HotspotBandPreference

/** The saved offline band choice, read by the hotspot and the settings card. */
object HotspotBandPrefs {
    private const val PREFS = "airbridge_prefs"
    private const val KEY = "hotspot_band"

    fun read(context: Context): HotspotBandPreference {
        val name = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        return HotspotBandPreference.entries.firstOrNull { it.name == name }
            ?: HotspotBandPreference.AUTO
    }

    fun save(context: Context, preference: HotspotBandPreference) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY, preference.name)
            .apply()
    }
}
