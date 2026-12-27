package com.airbridge.local

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import com.airbridge.local.model.SharePayload
import com.airbridge.local.model.SharePayloadMode
import com.airbridge.local.model.BackAction
import com.airbridge.local.model.BackNavigator
import com.airbridge.local.model.TransferPhase
import com.airbridge.local.model.formatFileSize
import com.airbridge.local.nfc.ActiveNfcSession
import com.airbridge.local.nfc.NfcSupport
import com.airbridge.local.service.TransferController
import com.airbridge.local.ui.components.ActiveSessionPanel
import com.airbridge.local.ui.components.AirBridgeMotion
import com.airbridge.local.ui.theme.AirBridgeTheme

/**
 * Translucent Share Sheet Activity:
 * Saat pengguna menekan Share dari Galeri, BottomSheet ini langsung melayang
 * di atas Galeri seperti pop-up AirDrop di iOS.
 */
class ShareActivity : ComponentActivity() {

    private var pendingUris: List<Uri> = emptyList()
    private var unreadable = false
    /** Whether this window holds the NFC HCE preference right now. */
    private var nfcHeld = false
    /** The real foreground state, set directly in onResume / onPause. */
    private var resumed = false

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val required = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.NEARBY_WIFI_DEVICES
        } else {
            Manifest.permission.ACCESS_FINE_LOCATION
        }
        if (result[required] != false) startPending() else finish()
    }

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        TransferController.refreshDeviceName(this)

        pendingUris = extractSharedUris(intent)
        // Text sharing is gone: a text-only share closes quietly.
        if (pendingUris.isEmpty() && !intent.getCharSequenceExtra(Intent.EXTRA_TEXT).isNullOrBlank()) {
            finish()
            return
        }
        unreadable = SharePayload.modeFor(pendingUris.size) == SharePayloadMode.EMPTY

        if (unreadable) {
            // Nothing to transfer: a short explanation with one way out.
            setContent {
                AirBridgeTheme {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .navigationBarsPadding()
                                .padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = stringResource(R.string.share_unreadable_title),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.share_unreadable_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(14.dp))
                            Button(onClick = { finish() }) { Text(stringResource(R.string.close)) }
                        }
                    }
                }
            }
            return
        }

        ensurePermissions()

        setContent {
            AirBridgeTheme {
                val uiState by TransferController.uiState.collectAsState()
                val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                val keepRunningText = stringResource(R.string.share_keep_running)
                var backConfirm by remember { mutableStateOf<BackAction?>(null) }

                // The screen stays on and bright while the QR awaits scanning.
                LaunchedEffect(uiState.phase, uiState.serverUrl, uiState.peerConnected) {
                    val keep = uiState.phase == TransferPhase.WAITING_CONNECTION ||
                        uiState.phase == TransferPhase.WAITING_APPROVAL ||
                        uiState.phase == TransferPhase.TRANSFERRING
                    if (keep) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                    val boostQr = uiState.phase == TransferPhase.WAITING_CONNECTION &&
                        uiState.serverUrl != null &&
                        !uiState.peerConnected
                    window.attributes = window.attributes.apply {
                        screenBrightness = if (boostQr) 1f else WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                    }
                    updateNfcPreference()
                }

                ModalBottomSheet(
                    onDismissRequest = {
                        // A running transfer survives the sheet: the service keeps it.
                        val phase = TransferController.uiState.value.phase
                        val busy = phase == TransferPhase.WAITING_CONNECTION ||
                            phase == TransferPhase.WAITING_APPROVAL ||
                            phase == TransferPhase.TRANSFERRING
                        if (!busy) {
                            TransferController.stopSession(this)
                        } else {
                            Toast.makeText(
                                this,
                                keepRunningText,
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                        finish()
                    },
                    sheetState = sheetState,
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    dragHandle = { SheetDragHandle() }
                ) {
                    // Back never stops a running transfer silently.
                    BackHandler {
                        when (val action = BackNavigator.resolve(phase = uiState.phase)) {
                            BackAction.CONFIRM_STOP_TRANSFER,
                            BackAction.CONFIRM_CLOSE_SESSION -> backConfirm = action
                            else -> finish()
                        }
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                        color = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 22.dp)
                                .padding(bottom = 24.dp)
                                .animateContentSize(AirBridgeMotion.snappy()),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = stringResource(R.string.share_sheet_title),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (uiState.filesToSend.isNotEmpty()) {
                                Spacer(Modifier.height(4.dp))
                                val total = uiState.filesToSend.sumOf { it.size }
                                Text(
                                    text = stringResource(
                                        R.string.share_summary,
                                        uiState.filesToSend.size,
                                        formatFileSize(total)
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Spacer(Modifier.height(16.dp))

                            ActiveSessionPanel(
                                state = uiState,
                                onStop = {
                                    TransferController.stopSession(this@ShareActivity)
                                    finish()
                                },
                                onSwitchToHotspot = {
                                    TransferController.switchSessionNetwork(this@ShareActivity, true)
                                },
                                onSwitchToWifi = {
                                    TransferController.switchSessionNetwork(this@ShareActivity, false)
                                },
                                onUse24Ghz = {
                                    TransferController.restartOn24Ghz(this@ShareActivity)
                                },
                                onRestartSession = {
                                    TransferController.restartSession(this@ShareActivity)
                                },
                                onGrantSenderApproval = { TransferController.grantSenderApproval() },
                                onDenySenderApproval = { TransferController.denySenderApproval() },
                                onOpenAppSettings = { openAppSettings() }
                            )

                            if (uiState.phase == TransferPhase.ERROR) {
                                TextButton(onClick = {
                                    TransferController.stopSession(this@ShareActivity)
                                    finish()
                                }) {
                                    Text(stringResource(R.string.close))
                                }
                            }
                        }
                    }
                }
                backConfirm?.let { action ->
                    val stopping = action == BackAction.CONFIRM_STOP_TRANSFER
                    AlertDialog(
                        onDismissRequest = { backConfirm = null },
                        title = {
                            Text(
                                stringResource(
                                    if (stopping) R.string.back_stop_title else R.string.back_close_title
                                )
                            )
                        },
                        text = if (stopping) {
                            { Text(stringResource(R.string.back_stop_body)) }
                        } else {
                            null
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                backConfirm = null
                                TransferController.stopSession(this@ShareActivity)
                                finish()
                            }) {
                                Text(
                                    stringResource(
                                        if (stopping) R.string.back_stop_leave else R.string.back_close_session
                                    )
                                )
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { backConfirm = null }) {
                                Text(
                                    stringResource(
                                        if (stopping) R.string.back_stay else R.string.back_keep_open
                                    )
                                )
                            }
                        }
                    )
                }
            }
        }
    }

    private fun ensurePermissions() {
        val needed = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.NEARBY_WIFI_DEVICES)
                add(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
            }
        }.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }

        if (needed.isEmpty()) {
            startPending()
        } else {
            permissionLauncher.launch(needed.toTypedArray())
        }
    }

    private fun startPending() {
        when (SharePayload.modeFor(pendingUris.size)) {
            SharePayloadMode.FILES -> TransferController.startSendSession(this, pendingUris)
            SharePayloadMode.EMPTY -> finish()
        }
    }

    override fun onResume() {
        super.onResume()
        resumed = true
        // The OS does not persist the preferred service: claim it on every resume.
        updateNfcPreference()
    }

    override fun onPause() {
        resumed = false
        super.onPause()
        window.attributes = window.attributes.apply {
            screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        }
        if (nfcHeld) {
            NfcSupport.release(this, "onPause")
            nfcHeld = false
        }
    }

    /** Opens this app's page in Settings, where Wi-Fi / notification grants live. */
    private fun openAppSettings() {
        startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", packageName, null)
            }
        )
    }

    /** Holds NFC exactly while a session URL is offered, and only while visible. */
    private fun updateNfcPreference() {
        if (!resumed) return
        if (ActiveNfcSession.current() != null) {
            nfcHeld = NfcSupport.hold(this)
        } else if (nfcHeld) {
            NfcSupport.release(this, "URL sesi dikosongkan")
            nfcHeld = false
        }
    }

    /**
     * Every URI the share carries, from EXTRA_STREAM (one or a list) and from
     * clipData (some galleries fill only that), each once. The API-level safe
     * IntentCompat readers avoid the deprecated overloads.
     */
    private fun extractSharedUris(intent: Intent?): List<Uri> {
        if (intent == null) return emptyList()
        val result = mutableListOf<Uri>()
        when (intent.action) {
            Intent.ACTION_SEND -> {
                IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                    ?.let { result.add(it) }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                    ?.let { result.addAll(it) }
            }
        }
        intent.clipData?.let { clip ->
            for (index in 0 until clip.itemCount) {
                clip.getItemAt(index).uri?.let { result.add(it) }
            }
        }
        return SharePayload.dedupe(result)
    }
}

/** The small iOS grabber: a quiet pill instead of the default wide handle. */
@Composable
private fun SheetDragHandle() {
    Box(
        modifier = Modifier
            .padding(top = 8.dp, bottom = 6.dp)
            .width(36.dp)
            .height(5.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f))
    )
}
