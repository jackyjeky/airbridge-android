package com.airbridge.local.model

import com.airbridge.local.R
import com.airbridge.local.security.SessionSecurity

/**
 * What the receive side offers while the Quick Settings tile is on. The enum
 * carries resource ids, not words, so the model stays testable on the JVM and
 * the UI reads the string in the user's language.
 */
enum class ReceiveVisibility(val titleRes: Int, val subtitleRes: Int?) {
    OFF(R.string.visibility_off_title, null),
    PROTECTED_PIN(R.string.visibility_pin_title, R.string.visibility_pin_subtitle),
    EVERYONE_10_MIN(R.string.visibility_everyone_title, R.string.visibility_everyone_subtitle);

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
            !active -> TileStatus(false, R.string.tile_off)
            sending -> TileStatus(true, R.string.tile_sending)
            receiving -> TileStatus(
                true,
                when (mode) {
                    OFF -> R.string.tile_receiving
                    PROTECTED_PIN -> R.string.tile_private
                    EVERYONE_10_MIN -> R.string.tile_10_min
                }
            )
            else -> TileStatus(true, R.string.tile_active)
        }
    }
}

/** The tile's two words, as a resource id so it can be tested without Android. */
data class TileStatus(val active: Boolean, val subtitleRes: Int)
