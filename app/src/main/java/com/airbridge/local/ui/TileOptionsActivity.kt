package com.airbridge.local.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.airbridge.local.MainActivity
import com.airbridge.local.R
import com.airbridge.local.model.ReceiveVisibility
import com.airbridge.local.service.AirBridgeTileService
import com.airbridge.local.service.ReceiveVisibilityPrefs
import com.airbridge.local.service.TransferController
import com.airbridge.local.ui.components.airDropCardBorder
import com.airbridge.local.ui.theme.AirBridgeTheme

/**
 * The long-press sheet of the Quick Settings tile: off, private (PIN), or
 * everyone for ten minutes. A tap outside closes it without a change.
 */
class TileOptionsActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val saved = ReceiveVisibilityPrefs.lastEnabledMode(this)
        setContent {
            AirBridgeTheme {
                val state by TransferController.uiState.collectAsState()
                val active = AirBridgeTileService.isActive(state.phase)
                val mode = state.receiveVisibility ?: saved
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { finish() },
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth(0.92f)
                            .airDropCardBorder(RoundedCornerShape(24.dp)),
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ) {
                        Column(modifier = Modifier.padding(vertical = 18.dp)) {
                            Row(
                                modifier = Modifier.padding(horizontal = 20.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.WifiTethering,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "AirBridge",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (active) stringResource(R.string.tile_active) else stringResource(R.string.tile_off),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            val options = listOf(
                                ReceiveVisibility.OFF,
                                ReceiveVisibility.PROTECTED_PIN,
                                ReceiveVisibility.EVERYONE_10_MIN
                            )
                            options.forEachIndexed { index, option ->
                                if (index > 0) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 20.dp),
                                        color = MaterialTheme.colorScheme.outlineVariant
                                    )
                                }
                                val chosen = if (active) mode == option else option == ReceiveVisibility.OFF
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { choose(option) }
                                        .padding(horizontal = 20.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(stringResource(option.titleRes), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                        option.subtitleRes?.let { subtitle ->
                                            Text(
                                                text = stringResource(subtitle),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    if (chosen) {
                                        Icon(
                                            Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun choose(mode: ReceiveVisibility) {
        ReceiveVisibilityPrefs.saveLastEnabledMode(this, mode)
        if (mode == ReceiveVisibility.OFF) {
            TransferController.stopSession(this)
        } else {
            startActivity(
                Intent(this, MainActivity::class.java).apply {
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP
                    )
                    putExtra(MainActivity.EXTRA_SHORTCUT_ACTION, "receive")
                    putExtra(MainActivity.EXTRA_RECEIVE_VISIBILITY, mode.name)
                }
            )
        }
        finish()
    }
}
