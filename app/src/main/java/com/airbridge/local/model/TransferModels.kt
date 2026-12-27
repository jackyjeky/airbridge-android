package com.airbridge.local.model

import android.net.Uri
import android.os.Build
import java.util.Locale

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
    CANCELLED,
    TIMEOUT,
    ERROR
}

data class SharedFileItem(
    val id: String,
    val uri: Uri,
    val name: String,
    val size: Long,
    val mimeType: String,
    val hasThumb: Boolean,
    val isMotionPhoto: Boolean = false,
    val imageByteLength: Long = 0L,
    val videoOffset: Long = 0L,
    val videoByteLength: Long = 0L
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
    /** The engine of the last hotspot start (LOHS 5 GHz or LOHS Standard), kept after autoClose. */
    val activeHotspotMode: String = "-",
    /** Estimated time left, hidden while it would only jump around. */
    val etaText: String? = null,
    /** The receive mode the tile started, when one did. */
    val receiveVisibility: ReceiveVisibility? = null,
    /** Pre-session mode selected from the Home status pill menu (defaults to AUTO = Same Network). */
    val preferredNetworkChoice: NetworkChoice = NetworkChoice.AUTO,
    /** Latest unique bytes delivered per file ID for active-row circular progress rings. */
    val fileProgressBytes: Map<String, Long> = emptyMap(),
    /** IDs of files completely delivered in the current run. */
    val finishedFileIds: Set<String> = emptySet(),
    /** Elapsed milliseconds since the current transfer started (ETA stays hidden for first 2s). */
    val transferElapsedMs: Long = 0L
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

fun formatFileSize(bytes: Long, locale: Locale = Locale.getDefault()): String {
    if (bytes <= 0L) return "0 B"
    // Decimal units (1000), like the Android Download Manager and iOS Files.
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var idx = 0
    while (value >= 1000.0 && idx < units.lastIndex) {
        value /= 1000.0
        idx++
    }
    if (idx == 0) return "$bytes B"
    val text = String.format(Locale.US, "%.1f", value)
    // Indonesian uses the comma, English the dot: 327,5 MB vs 327.5 MB.
    val localized = if (locale.language == "in" || locale.language == "id") {
        text.replace('.', ',')
    } else {
        text
    }
    return "$localized ${units[idx]}"
}
