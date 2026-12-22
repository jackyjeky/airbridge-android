package com.airbridge.local.service

import android.content.Context
import com.airbridge.local.model.ReceiveVisibility

/**
 * The last receive mode chosen from the tile sheet, so a quick tap turns on
 * the same one again. It lives in the app's SharedPreferences, which
 * `allowBackup=false` keeps off any cloud backup.
 */
object ReceiveVisibilityPrefs {
    private const val PREFS = "airbridge_prefs"
    private const val KEY = "last_receive_visibility"

    fun lastEnabledMode(context: Context): ReceiveVisibility =
        ReceiveVisibility.fromName(
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        )

    fun saveLastEnabledMode(context: Context, mode: ReceiveVisibility) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY, mode.name)
            .apply()
    }
}
