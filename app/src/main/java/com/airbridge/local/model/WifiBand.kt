package com.airbridge.local.model

/** Wi-Fi frequency to the band a person recognizes. No permission involved. */
object WifiBand {

    const val UNKNOWN = "tidak diketahui"

    fun label(frequencyMhz: Int): String = when {
        frequencyMhz in 2400..2500 -> "2.4 GHz"
        frequencyMhz in 4900..5900 -> "5 GHz"
        frequencyMhz in 5925..7125 -> "6 GHz"
        else -> UNKNOWN
    }
}
