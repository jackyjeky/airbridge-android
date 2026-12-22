package com.airbridge.local.service

import android.content.ComponentName
import android.content.Context
import android.service.quicksettings.TileService

/** Asks the system to redraw the AirBridge tile after a session change. */
object TileSync {
    fun sync(context: Context) {
        try {
            TileService.requestListeningState(
                context,
                ComponentName(context, AirBridgeTileService::class.java)
            )
        } catch (_: Exception) {
            // No tile on this device (or it is disabled): nothing to redraw.
        }
    }
}
