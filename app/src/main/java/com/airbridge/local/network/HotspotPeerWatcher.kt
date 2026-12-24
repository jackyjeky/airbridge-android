package com.airbridge.local.network

import android.content.Context
import android.net.wifi.WifiManager
import com.airbridge.local.model.HotspotSubnet
import com.airbridge.local.model.HotspotInterface
import com.airbridge.local.nfc.InMemoryNfcDiagnostics
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.net.ConnectException
import java.net.DatagramPacket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MulticastSocket
import java.net.NetworkInterface
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.URI
import java.util.Collections

/** Which detector noticed the first hotspot client. */
enum class HotspotSignal { MDNS, SSDP, TCP, HTTP }

/**
 * Detects the first device that joins our LocalOnlyHotspot while QR 1 is
 * shown, without root and without NSD discovery:
 *
 * - a passive mDNS listener on 224.0.0.251:5353 (the primary signal),
 * - a dynamic TCP probe of the real /24 taken from the server address
 *   (a refused connection, RST, proves the host exists too),
 * - the HTTP request the server already sees (handled by the caller).
 *
 * Every signal is best effort: a failed bind or an absent interface only
 * removes that signal, never the others. The MulticastLock is held only while
 * the watcher runs and is released by [stop].
 */
class HotspotPeerWatcher(
    private val context: Context,
    serverUrl: String,
    private val onSignal: (HotspotSignal) -> Unit
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var stopped = false

    @Volatile
    private var multicastLock: WifiManager.MulticastLock? = null

    private val selfIp: String?
    private val port: Int

    init {
        val uri = runCatching { URI(serverUrl) }.getOrNull()
        selfIp = uri?.host
        port = uri?.port?.takeIf { it > 0 } ?: 80
        val prefix = HotspotSubnet.prefix(selfIp.orEmpty())
        InMemoryNfcDiagnostics.record(
            "Hotspot",
            "interface=${interfaceFor(selfIp)?.name ?: "?"} subnet=${prefix ?: "?"}.0/24"
        )
    }

    fun start() {
        val self = selfIp ?: run {
            InMemoryNfcDiagnostics.record("Hotspot", "URL tanpa host: deteksi dilewati")
            return
        }
        if (HotspotSubnet.prefix(self) == null) {
            InMemoryNfcDiagnostics.record("Hotspot", "IP server tidak valid: deteksi dilewati")
            return
        }
        acquireMulticastLock()
        scope.launch { watchMulticast(self, "224.0.0.251", 5353, "mDNS", HotspotSignal.MDNS) }
        scope.launch { watchMulticast(self, "239.255.255.250", 1900, "SSDP", HotspotSignal.SSDP) }
        scope.launch { probeTcp(self) }
    }

    /** One lock for both passive listeners, held only while the watcher runs. */
    private fun acquireMulticastLock() {
        try {
            val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            multicastLock = wifi?.createMulticastLock("airbridge-hotspot")?.apply {
                setReferenceCounted(false)
                acquire()
            }
        } catch (_: Exception) {
            multicastLock = null
        }
        InMemoryNfcDiagnostics.record("Hotspot", "MulticastLock=${multicastLock?.isHeld == true}")
    }

    /** Stops both detectors and gives the multicast lock back at once. */
    fun stop() {
        stopped = true
        scope.cancel()
        runCatching { multicastLock?.release() }
        multicastLock = null
    }

    private fun interfaceFor(ip: String?): NetworkInterface? {
        if (ip == null) return null
        return try {
            Collections.list(NetworkInterface.getNetworkInterfaces()).firstOrNull { nif ->
                nif.isUp && !nif.isLoopback &&
                    Collections.list(nif.inetAddresses).any { it.hostAddress == ip }
            }
        } catch (_: Exception) {
            null
        }
    }

    /** One passive multicast listener: any packet from another host of our subnet. */
    private fun watchMulticast(
        self: String,
        groupIp: String,
        port: Int,
        label: String,
        signal: HotspotSignal
    ) {
        val nif = interfaceFor(self)
        var socket: MulticastSocket? = null
        try {
            val group = InetAddress.getByName(groupIp)
            val sock = MulticastSocket(null).apply {
                reuseAddress = true
                bind(InetSocketAddress(port))
                soTimeout = 1000
                if (nif != null) networkInterface = nif
            }
            socket = sock
            if (nif != null) {
                sock.joinGroup(InetSocketAddress(group, port), nif)
            } else {
                sock.joinGroup(group)
            }
            InMemoryNfcDiagnostics.record("Hotspot", "$label bind OK (:$port)")
            val buffer = ByteArray(2048)
            while (!stopped && scope.isActive) {
                val packet = DatagramPacket(buffer, buffer.size)
                try {
                    sock.receive(packet)
                } catch (_: SocketTimeoutException) {
                    continue
                }
                val from = packet.address?.hostAddress ?: continue
                if (!HotspotInterface.isPeerSource(from, self)) continue
                InMemoryNfcDiagnostics.record("Hotspot", "$label dari ...${HotspotSubnet.lastOctet(from)}")
                onSignal(signal)
                return
            }
        } catch (e: Exception) {
            // A phone that forbids the bind still has the other signals.
            InMemoryNfcDiagnostics.record("Hotspot", "$label gagal: ${e.javaClass.simpleName}")
        } finally {
            runCatching { socket?.close() }
        }
    }

    /** A light sweep of the real subnet: an open port or an RST both count. */
    private suspend fun probeTcp(self: String) {
        val gate = Semaphore(32)
        val targets = HotspotSubnet.candidates(self).filter { HotspotInterface.isProbeable(it, self) }
        while (!stopped) {
            val found = coroutineScope {
                val hit = CompletableDeferred<String?>()
                val sweepJob = launch {
                    val jobs = targets.map { ip ->
                        launch {
                            gate.withPermit {
                                val responded = try {
                                    Socket().use { it.connect(InetSocketAddress(ip, port), 150) }
                                    true
                                } catch (_: ConnectException) {
                                    true // refused: the host answered with a RST
                                } catch (_: Exception) {
                                    false
                                }
                                if (responded) hit.complete(ip)
                            }
                        }
                    }
                    jobs.joinAll()
                    hit.complete(null)
                }
                try {
                    hit.await()
                } finally {
                    sweepJob.cancel()
                }
            }
            if (found != null) {
                InMemoryNfcDiagnostics.record(
                    "Hotspot",
                    "TCP/RST dari ...${HotspotSubnet.lastOctet(found)}"
                )
                onSignal(HotspotSignal.TCP)
                return
            }
            delay(1200)
        }
    }
}
