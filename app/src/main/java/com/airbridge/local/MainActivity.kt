package com.airbridge.local

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.airbridge.local.model.AppUpdateInfo
import com.airbridge.local.model.UpdateCheckResult
import com.airbridge.local.service.TransferController
import com.airbridge.local.ui.screens.MainScreen
import com.airbridge.local.ui.theme.AirBridgeTheme
import com.airbridge.local.update.UpdateChecker
import kotlinx.coroutines.launch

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
                val scope = rememberCoroutineScope()
                val installedVersion = remember { UpdateChecker.installedVersion(this@MainActivity) }
                var updateInfo by remember { mutableStateOf<AppUpdateInfo?>(null) }
                var updateStatus by remember { mutableStateOf<UpdateCheckResult>(UpdateCheckResult.Idle) }

                // One silent check per launch, at most once a day, only with real internet.
                LaunchedEffect(Unit) {
                    val result = UpdateChecker.check(this@MainActivity, manual = false)
                    if (result is UpdateCheckResult.UpdateAvailable &&
                        result.info.latestVersion != UpdateChecker.dismissedTag(this@MainActivity)
                    ) {
                        updateInfo = result.info
                    }
                }

                MainScreen(
                    state = uiState,
                    installedVersion = installedVersion,
                    updateInfo = updateInfo,
                    updateStatus = updateStatus,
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
                    onRespondApproval = { id, approved ->
                        TransferController.respondToIncomingApproval(id, approved)
                    },
                    onSwitchToHotspot = {
                        TransferController.switchSessionNetwork(this, forceHotspot = true)
                    },
                    onSwitchToWifi = {
                        TransferController.switchSessionNetwork(this, forceHotspot = false)
                    },
                    onDownloadUpdate = { info ->
                        // The browser downloads the APK: no install permission in the app.
                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(info.downloadUrl)))
                    },
                    onDismissUpdate = {
                        updateInfo?.let { UpdateChecker.dismiss(this, it.latestVersion) }
                        updateInfo = null
                    },
                    onCheckUpdate = {
                        scope.launch {
                            updateStatus = UpdateCheckResult.Checking
                            val result = UpdateChecker.check(this@MainActivity, manual = true)
                            updateStatus = result
                            if (result is UpdateCheckResult.UpdateAvailable) {
                                updateInfo = result.info
                            }
                        }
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
