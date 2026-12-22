package com.airbridge.local.model

import com.airbridge.local.security.SessionSecurity

/** What the receive side offers while the Quick Settings tile is on. */
enum class ReceiveVisibility(val title: String, val subtitle: String) {
    OFF("Penerimaan Mati", ""),
    PROTECTED_PIN("Privat (Wajib PIN)", "Wajib PIN 4 digit & konfirmasi"),
    EVERYONE_10_MIN("Semua Orang (10 Menit)", "Tanpa PIN, otomatis mati dalam 10 menit");

    companion object {
        /** The ordinary unscanned wait. */
        const val DEFAULT_TIMEOUT_MS = 3 * 60_000L
        /** The "everyone" mode's own, longer window. */
        const val EVERYONE_TIMEOUT_MS = 10 * 60_000L

        /** A saved name, or the default mode. */
        fun fromName(name: String?): ReceiveVisibility =
            entries.firstOrNull { it.name == name } ?: EVERYONE_10_MIN

        /** How long a fresh receive session may wait before it closes itself. */
        fun timeoutMs(mode: ReceiveVisibility): Long =
            if (mode == EVERYONE_10_MIN) EVERYONE_TIMEOUT_MS else DEFAULT_TIMEOUT_MS

        fun requiresPin(mode: ReceiveVisibility): Boolean = mode == PROTECTED_PIN

        /** The random PIN of a private session; null for the other modes. */
        fun pinFor(mode: ReceiveVisibility): String? =
            if (requiresPin(mode)) SessionSecurity.newPin() else null

        /**
         * What the Quick Settings tile shows: active only while a session runs,
         * and a subtitle that names the mode or the transfer.
         */
        fun tileStatus(
            active: Boolean,
            receiving: Boolean,
            sending: Boolean,
            mode: ReceiveVisibility
        ): TileStatus = when {
            !active -> TileStatus(false, "Mati")
            sending -> TileStatus(true, "Mengirim...")
            receiving -> TileStatus(
                true,
                when (mode) {
                    OFF -> "Menerima..."
                    PROTECTED_PIN -> "Privat"
                    EVERYONE_10_MIN -> "10 menit"
                }
            )
            else -> TileStatus(true, "Aktif")
        }
    }
}

/** The tile's two words, separate from the Android Tile so it can be tested. */
data class TileStatus(val active: Boolean, val subtitle: String)
