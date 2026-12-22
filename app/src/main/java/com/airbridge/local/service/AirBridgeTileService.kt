package com.airbridge.local.service

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.airbridge.local.MainActivity
import com.airbridge.local.R
import com.airbridge.local.model.ReceiveVisibility
import com.airbridge.local.model.TransferMode
import com.airbridge.local.model.TransferPhase

/**
 * The AirDrop-style toggle: a tap turns the receive session on or off, a long
 * press opens the visibility sheet (`TileOptionsActivity`).
 */
class AirBridgeTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        val tile = qsTile ?: return
        val state = TransferController.uiState.value
        val status = ReceiveVisibility.tileStatus(
            active = isActive(state.phase),
            receiving = state.mode == TransferMode.RECEIVE,
            sending = state.mode == TransferMode.SEND,
            mode = state.receiveVisibility ?: ReceiveVisibilityPrefs.lastEnabledMode(this)
        )
        tile.state = if (status.active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = "AirBridge"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) tile.subtitle = getString(status.subtitleRes)
        tile.updateTile()
    }

    override fun onClick() {
        super.onClick()
        if (isLocked) {
            unlockAndRun { toggle() }
        } else {
            toggle()
        }
    }

    @android.annotation.SuppressLint("StartActivityAndCollapseDeprecated")
    private fun toggle() {
        if (isActive(TransferController.uiState.value.phase)) {
            // Off: end the session without opening the app.
            TransferController.stopSession(this)
            qsTile?.apply {
                state = Tile.STATE_INACTIVE
                label = "AirBridge"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) subtitle = getString(R.string.tile_off)
                updateTile()
            }
            return
        }
        // On: restart the mode used last time (long press chooses it).
        val mode = ReceiveVisibilityPrefs.lastEnabledMode(this)
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(MainActivity.EXTRA_SHORTCUT_ACTION, "receive")
            putExtra(MainActivity.EXTRA_RECEIVE_VISIBILITY, mode.name)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(
                PendingIntent.getActivity(
                    this,
                    0,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    companion object {
        /** A session that is on: waiting for the peer, asking, or moving bytes. */
        fun isActive(phase: TransferPhase): Boolean =
            phase == TransferPhase.WAITING_CONNECTION ||
                phase == TransferPhase.WAITING_APPROVAL ||
                phase == TransferPhase.TRANSFERRING
    }
}
