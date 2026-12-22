package com.airbridge.local

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import androidx.lifecycle.Lifecycle
import com.airbridge.local.model.TransferPhase
import com.airbridge.local.model.formatFileSize
import com.airbridge.local.nfc.NfcSupport
import com.airbridge.local.service.TransferController
import com.airbridge.local.ui.components.ActiveSessionPanel
import com.airbridge.local.ui.theme.AirBridgeTheme

/**
 * Translucent Share Sheet Activity:
 * Saat pengguna menekan Share dari Galeri, BottomSheet ini langsung melayang
 * di atas Galeri seperti pop-up AirDrop di iOS.
 */
class ShareActivity : ComponentActivity() {

    private var pendingUris: List<Uri> = emptyList()
    private var pendingText: String? = null
    /** Whether this window holds the NFC HCE preference right now. */
    private var nfcHeld = false

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        startPending()
    }

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        pendingUris = extractSharedUris(intent)
        pendingText = extractSharedText(intent)
        if (pendingUris.isEmpty() && pendingText.isNullOrBlank()) {
            finish()
            return
        }

        ensurePermissions()

        setContent {
            AirBridgeTheme {
                val uiState by TransferController.uiState.collectAsState()
                val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

                // The screen stays on only while a transfer needs it.
                LaunchedEffect(uiState.phase) {
                    val keep = uiState.phase == TransferPhase.WAITING_CONNECTION ||
                        uiState.phase == TransferPhase.WAITING_APPROVAL ||
                        uiState.phase == TransferPhase.TRANSFERRING
                    if (keep) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                    updateNfcPreference(uiState.phase)
                }

                ModalBottomSheet(
                    onDismissRequest = {
                        TransferController.stopSession(this)
                        finish()
                    },
                    sheetState = sheetState,
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    containerColor = MaterialTheme.colorScheme.surface,
                    dragHandle = { BottomSheetDefaults.DragHandle() }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 22.dp)
                            .padding(bottom = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Kirim via AirBridge",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        if (uiState.filesToSend.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            val total = uiState.filesToSend.sumOf { it.size }
                            Text(
                                text = "${uiState.filesToSend.size} file • ${formatFileSize(total)} • 0% Kompresi",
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
                            onRestartSession = {
                                TransferController.restartSession(this@ShareActivity)
                            },
                            onGrantSenderApproval = { TransferController.grantSenderApproval() },
                            onDenySenderApproval = { TransferController.denySenderApproval() }
                        )
                    }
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
        val text = pendingText
        if (pendingUris.isNotEmpty()) {
            TransferController.startSendSession(this, pendingUris)
        } else if (!text.isNullOrBlank()) {
            TransferController.startTextSession(this, text)
        }
    }

    private fun extractSharedText(intent: Intent?): String? {
        if (intent == null) return null
        val text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)?.trim().orEmpty()
        return when {
            text.isEmpty() -> null
            subject.isEmpty() -> text
            else -> "$subject\n$text"
        }
    }

    override fun onResume() {
        super.onResume()
        updateNfcPreference(TransferController.uiState.value.phase)
    }

    override fun onPause() {
        super.onPause()
        if (nfcHeld) {
            NfcSupport.release(this)
            nfcHeld = false
        }
    }

    /** Holds NFC only while the session waits for a tap, and only while visible. */
    private fun updateNfcPreference(phase: TransferPhase) {
        if (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return
        if (phase == TransferPhase.WAITING_CONNECTION) {
            NfcSupport.hold(this)
            nfcHeld = true
        } else if (nfcHeld) {
            NfcSupport.release(this)
            nfcHeld = false
        }
    }

    private fun extractSharedUris(intent: Intent?): List<Uri> {
        if (intent == null) return emptyList()
        val result = linkedSetOf<Uri>()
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
            for (i in 0 until clip.itemCount) {
                clip.getItemAt(i).uri?.let { result.add(it) }
            }
        }
        return result.toList()
    }
}
