package com.airbridge.local.network

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.net.wifi.WifiManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.airbridge.local.model.WifiBand

/** The current Wi-Fi band, read only when the user already granted the Wi-Fi permission. */
object WifiBandReader {

    @SuppressLint("MissingPermission")
    fun currentLabel(context: Context): String {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.NEARBY_WIFI_DEVICES
                ) == PackageManager.PERMISSION_GRANTED)
        if (!granted) return WifiBand.UNKNOWN
        val wifi = context.applicationContext
            .getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return WifiBand.UNKNOWN
        val frequency = runCatching { wifi.connectionInfo.frequency }.getOrDefault(0)
        return WifiBand.label(frequency)
    }
}
