package com.airbridge.local.model

import android.net.Uri
import android.os.Build

enum class TransferMode {
    IDLE,
    SEND,
    RECEIVE
}

enum class NetworkChoice {
    AUTO,
    FORCE_HOTSPOT
}

enum class TransferPhase {
    IDLE,
    STARTING,
    WAITING_CONNECTION,
    WAITING_APPROVAL,
    TRANSFERRING,
    COMPLETED,
    DECLINED,
    TIMEOUT,
    ERROR
}

data class SharedFileItem(
    val id: String,
    val uri: Uri,
    val name: String,
    val size: Long,
    val mimeType: String,
    val hasThumb: Boolean
)

data class IncomingFileMeta(
    val name: String,
    val size: Long,
    val mimeType: String
)

data class IncomingTransferRequest(
    val transferId: String,
    val senderName: String,
    val files: List<IncomingFileMeta>,
    val totalSize: Long
)

data class HotspotInfo(
    val ssid: String,
    val password: String,
    val wifiQrPayload: String,
    /** The band actually used; AUTO when the system chose it. */
    val band: HotspotBandPreference = HotspotBandPreference.AUTO
)

/** A text or link sent between the phone and the browser. */
data class TextNote(
    val text: String,
    val at: Long = System.currentTimeMillis()
)

data class TransferUiState(
    val deviceName: String = Build.MODEL.ifBlank { "Android" },
    val mode: TransferMode = TransferMode.IDLE,
    val networkChoice: NetworkChoice = NetworkChoice.AUTO,
    val phase: TransferPhase = TransferPhase.IDLE,
    val filesToSend: List<SharedFileItem> = emptyList(),
    val receivedCount: Int = 0,
    val serverUrl: String? = null,
    val isUsingHotspot: Boolean = false,
    val hotspotInfo: HotspotInfo? = null,
    val bytesTransferred: Long = 0L,
    val totalBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val currentFileName: String = "",
    val pendingApproval: IncomingTransferRequest? = null,
    val statusMessage: String = "",
    val errorMessage: String? = null,
    /** The device on the other end, as its browser named it ("iPhone", "Windows PC"). */
    val peerDeviceName: String = "Perangkat",
    /** The random token every URL of this session carries (`/s/<token>`). */
    val sessionToken: String = "",
    /** Whether this session asks for a 4-digit PIN. */
    val pinRequired: Boolean = false,
    /** The PIN of this session; empty unless [pinRequired]. */
    val sessionPin: String = "",
    /** Texts and links this device sends to the browser. */
    val outgoingTexts: List<TextNote> = emptyList(),
    /** Texts and links the browser sends here. */
    val incomingTexts: List<TextNote> = emptyList(),
    /** Waktu lu balik dari Hotspot Offline ke Wi-Fi masih mungkin (ada Wi-Fi/hotspot lama). */
    val canReturnToWifi: Boolean = false,
    /** Perangkat lain sudah membuka halaman AirBridge di browser. */
    val peerConnected: Boolean = false,
    /** Sesi sekarang di Hotspot Offline karena dipilih pengguna, bukan otomatis. */
    val manualHotspotOverride: Boolean = false,
    /** When the idle session closes, on the elapsed-realtime clock (immune to clock changes). */
    val idleTimeoutAtElapsedMs: Long? = null,
    /** The session runs on a shared Wi-Fi router, not our own hotspot. */
    val isSharedWifiNetwork: Boolean = false,
    /** On shared Wi-Fi, the sender allowed this browser to see the files. */
    val senderApprovalGranted: Boolean = false,
    /** The band of the running LocalOnlyHotspot (AUTO when the system chose). */
    val activeHotspotBand: HotspotBandPreference = HotspotBandPreference.AUTO,
    /** Estimated time left, hidden while it would only jump around. */
    val etaText: String? = null,
    /** The receive mode the tile started, when one did. */
    val receiveVisibility: ReceiveVisibility? = null
) {
    val progressFraction: Float
        get() = if (totalBytes > 0L) {
            (bytesTransferred.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
}

/** A newer GitHub release: the APK link, its page and a short changelog. */
data class AppUpdateInfo(
    val latestVersion: String,
    val downloadUrl: String,
    val releasePageUrl: String,
    val changelog: String
)

/** The outcome of an update check, for the banner and the manual check button. */
sealed interface UpdateCheckResult {
    data object Idle : UpdateCheckResult
    data object Checking : UpdateCheckResult
    data object UpToDate : UpdateCheckResult
    data class UpdateAvailable(val info: AppUpdateInfo) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val units = arrayOf("B", "KiB", "MiB", "GiB", "TiB")
    var value = bytes.toDouble()
    var idx = 0
    while (value >= 1024.0 && idx < units.lastIndex) {
        value /= 1024.0
        idx++
    }
    return if (idx == 0 || value >= 100.0) {
        String.format("%.0f %s", value, units[idx])
    } else {
        String.format("%.1f %s", value, units[idx])
    }
}
