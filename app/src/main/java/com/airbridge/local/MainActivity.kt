package com.airbridge.local

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import com.airbridge.local.service.TransferController
import com.airbridge.local.ui.screens.MainScreen
import com.airbridge.local.ui.theme.AirBridgeTheme

class MainActivity : ComponentActivity() {

    private var pendingAction: (() -> Unit)? = null

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        pendingAction?.invoke()
        pendingAction = null
    }

    private val pickMediaLauncher = registerForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = 50)
    ) { uris ->
        if (uris.isNotEmpty()) {
            TransferController.startSendSession(this, uris)
        }
    }

    private val pickDocumentsLauncher = registerForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            TransferController.startSendSession(this, uris)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            AirBridgeTheme {
                val uiState by TransferController.uiState.collectAsState()
                MainScreen(
                    state = uiState,
                    onPickMedia = {
                        runWithRequiredPermissions {
                            pickMediaLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        }
                    },
                    onPickFiles = {
                        runWithRequiredPermissions {
                            pickDocumentsLauncher.launch(arrayOf("*/*"))
                        }
                    },
                    onStartReceive = {
                        runWithRequiredPermissions {
                            TransferController.startReceiveSession(this)
                        }
                    },
                    onStopSession = {
                        TransferController.stopSession(this)
                    },
                    onChangeNetworkChoice = { choice ->
                        TransferController.setNetworkChoice(this, choice)
                    },
                    onRespondApproval = { id, approved ->
                        TransferController.respondToIncomingApproval(id, approved)
                    }
                )
            }
        }
    }

    private fun runWithRequiredPermissions(action: () -> Unit) {
        val needed = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.NEARBY_WIFI_DEVICES)
                add(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
            }
            if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
                add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
        }.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }

        if (needed.isEmpty()) {
            action()
        } else {
            pendingAction = action
            permissionLauncher.launch(needed.toTypedArray())
        }
    }
}
