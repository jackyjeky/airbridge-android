package com.airbridge.local.network

import android.content.Context
import android.net.wifi.WifiManager
import android.os.Build
import androidx.annotation.RequiresApi
import com.airbridge.local.model.HotspotCodes
import com.airbridge.local.model.HotspotProbe
import com.airbridge.local.nfc.InMemoryNfcDiagnostics
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.lang.reflect.Method
import java.util.concurrent.Executor
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** A successful experimental start: the live reservation and what it reported. */
data class LohsProbeResult(
    val reservation: WifiManager.LocalOnlyHotspotReservation,
    val band: String,
    val channel: String
)

/**
 * Experimental, reflection-only probe: can LocalOnlyHotspot be asked for 5 GHz
 * on this device? Every step is guarded by `catch (Throwable)`; a null result
 * always means "fall back to the standard public hotspot". No hidden-API bypass
 * library and no native code.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
object Lohs5GhzProbe {

    private const val TIMEOUT_MS = 10_000L
    private const val TAG = "Hotspot"
    private const val ALPHABET = "abcdefghjkmnpqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    private fun log(line: String) = InMemoryNfcDiagnostics.record(TAG, "5GHz exp: $line")

    suspend fun start(context: Context, wifiManager: WifiManager): LohsProbeResult? {
        log(
            "sdk=${Build.VERSION.SDK_INT} ${Build.MANUFACTURER}/${Build.MODEL} " +
                "fiveGhzSupported=${wifiManager.is5GHzBandSupported} " +
                "targetSdk=${context.applicationInfo.targetSdkVersion}"
        )
        scanOverloads(wifiManager)
        return try {
            attempt(context, wifiManager)
        } catch (e: Throwable) {
            log("gagal total: ${HotspotProbe.describe(e)}")
            null
        }
    }

    /** Logs every runtime `startLocalOnlyHotspot` signature, hidden ones included. */
    private fun scanOverloads(wifiManager: WifiManager) {
        val seen = LinkedHashSet<String>()
        listOf(wifiManager.javaClass.methods, wifiManager.javaClass.declaredMethods).forEach { all ->
            all.filter { it.name == "startLocalOnlyHotspot" }
                .map { it.toGenericString() }
                .forEach { if (seen.add(it)) log("overload: $it") }
        }
        log("overload count=${seen.size}")
    }

    private suspend fun attempt(context: Context, wifiManager: WifiManager): LohsProbeResult? {
        val softApClass = runCatching { Class.forName("android.net.wifi.SoftApConfiguration") }
            .getOrElse { log("SoftApConfiguration: ${HotspotProbe.describe(it)}"); return null }
        val builderClass = runCatching { Class.forName("android.net.wifi.SoftApConfiguration\$Builder") }
            .getOrElse { log("Builder: ${HotspotProbe.describe(it)}"); return null }
        log("Builder methods: " + (builderClass.methods + builderClass.declaredMethods)
            .map { it.name }.distinct().joinToString(",").take(400))

        val band5 = staticInt(softApClass, "BAND_5GHZ") ?: run {
            log("BAND_5GHZ tidak terbaca")
            return null
        }
        val band24 = staticInt(softApClass, "BAND_2GHZ")
        val security = staticInt(softApClass, "SECURITY_TYPE_WPA2_PSK")
        log("konstanta: BAND_5GHZ=$band5 BAND_2GHZ=${band24 ?: "-"} WPA2=${security ?: "-"}")

        val builder = runCatching {
            builderClass.getDeclaredConstructor().apply { isAccessible = true }.newInstance()
        }.getOrElse { log("Builder(): ${HotspotProbe.describe(it)}"); return null }

        val setBand = find(builderClass, "setBand", Int::class.javaPrimitiveType)
        if (setBand != null) {
            invoke(builder, setBand, band5)
            log("setBand($band5) dipanggil")
        } else {
            val setBands = find(builderClass, "setBands", IntArray::class.java)
            if (setBands != null) {
                invoke(builder, setBands, intArrayOf(band5))
                log("setBands([$band5]) dipanggil")
            } else {
                log("tidak ada setBand/setBands")
                return null
            }
        }

        val ssid = "AirBridge_" + (1000..9999).random()
        val passphrase = (1..12).map { ALPHABET.random() }.joinToString("")
        find(builderClass, "setSsid", String::class.java)?.let { invoke(builder, it, ssid) }
            ?: log("setSsid tidak ada")
        if (security != null) {
            val setPass = find(builderClass, "setPassphrase", String::class.java, Int::class.javaPrimitiveType)
                ?: find(builderClass, "setWpa2Passphrase", String::class.java)
            if (setPass != null) {
                if (setPass.parameterCount == 2) invoke(builder, setPass, passphrase, security)
                else invoke(builder, setPass, passphrase)
            } else {
                log("setPassphrase tidak ada")
            }
        }
        log("config: ssid=$ssid passphraseLength=${passphrase.length}")

        val build = find(builderClass, "build") ?: run { log("build tidak ada"); return null }
        val config = runCatching { build.invoke(builder) }
            .getOrElse { log("build: ${HotspotProbe.describe(it)}"); return null }

        val callbackClass = WifiManager.LocalOnlyHotspotCallback::class.java
        val start = (wifiManager.javaClass.methods + wifiManager.javaClass.declaredMethods)
            .firstOrNull { method ->
                method.name == "startLocalOnlyHotspot" &&
                    method.parameterTypes.size == 3 &&
                    method.parameterTypes[0].isAssignableFrom(softApClass) &&
                    Executor::class.java.isAssignableFrom(method.parameterTypes[1]) &&
                    method.parameterTypes[2].isAssignableFrom(callbackClass)
            } ?: run { log("overload 3 argumen tidak ditemukan"); return null }
        log("memanggil: ${start.toGenericString()}")

        val executor = context.mainExecutor
        val outcome = withTimeoutOrNull(TIMEOUT_MS) {
            suspendCancellableCoroutine { cont ->
                val callback = object : WifiManager.LocalOnlyHotspotCallback() {
                    override fun onStarted(reservation: WifiManager.LocalOnlyHotspotReservation) {
                        if (!cont.isActive) {
                            runCatching { reservation.close() }
                            return
                        }
                        val (band, channel) = readActual(reservation, band5, band24)
                        log("onStarted • band=$band • channel=$channel")
                        cont.resume(LohsProbeResult(reservation, band, channel))
                    }

                    override fun onFailed(reason: Int) {
                        log("onFailed: kode=$reason (${HotspotCodes.localOnlyLabel(reason)})")
                        if (cont.isActive) {
                            cont.resumeWithException(IllegalStateException("onFailed $reason"))
                        }
                    }
                }
                try {
                    start.invoke(wifiManager, config, executor, callback)
                } catch (e: Throwable) {
                    log("invoke: ${HotspotProbe.describe(e)}")
                    if (cont.isActive) cont.resumeWithException(e)
                }
            }
        }
        if (outcome == null) log("timeout ${TIMEOUT_MS}ms")
        return outcome
    }

    /** Reads back what the system really started: band label and channel detail. */
    private fun readActual(
        reservation: WifiManager.LocalOnlyHotspotReservation,
        band5: Int,
        band24: Int?
    ): Pair<String, String> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return "unknown" to "unknown"
        val config = runCatching { reservation.softApConfiguration }
            .getOrElse { log("softApConfiguration: ${HotspotProbe.describe(it)}"); return "unknown" to "unknown" }
        log("actual ssid=${config.ssid} passphraseLength=${config.passphrase?.length ?: 0}")
        val bandValue = readValue(config, "getBand", "getBands")
        val bandNumber = when (bandValue) {
            is Int -> bandValue
            is IntArray -> bandValue.firstOrNull()
            else -> null
        }
        val band = when {
            bandNumber == null -> "unknown"
            bandNumber == band5 -> "5 GHz"
            bandNumber == band24 -> "2.4 GHz"
            else -> "unknown($bandNumber)"
        }
        val channel = valueText(readValue(config, "getChannel", "getChannels", "getFrequency"))
        return band to channel
    }

    private fun staticInt(clazz: Class<*>, name: String): Int? = try {
        clazz.getField(name).getInt(null)
    } catch (e: Throwable) {
        log("$name: ${HotspotProbe.describe(e)}")
        null
    }

    private fun find(clazz: Class<*>, name: String, vararg params: Class<*>?): Method? =
        (clazz.methods + clazz.declaredMethods).firstOrNull { method ->
            method.name == name && method.parameterTypes.size == params.size &&
                params.indices.all { params[it] == null || method.parameterTypes[it] == params[it] }
        }

    private fun invoke(target: Any, method: Method, vararg args: Any?): Any? = try {
        method.isAccessible = true
        method.invoke(target, *args)
    } catch (e: Throwable) {
        log("${method.name}: ${HotspotProbe.describe(e)}")
        null
    }

    private fun readValue(target: Any, vararg names: String): Any? {
        for (name in names) {
            val method = (target.javaClass.methods + target.javaClass.declaredMethods)
                .firstOrNull { it.name == name && it.parameterTypes.isEmpty() } ?: continue
            try {
                method.isAccessible = true
                return method.invoke(target)
            } catch (e: Throwable) {
                log("$name: ${HotspotProbe.describe(e)}")
            }
        }
        return null
    }

    private fun valueText(value: Any?): String = when (value) {
        null -> "unreadable"
        is IntArray -> value.joinToString(",")
        else -> value.toString()
    }
}
