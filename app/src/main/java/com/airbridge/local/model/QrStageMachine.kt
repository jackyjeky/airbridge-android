package com.airbridge.local.model

/** Which QR the single card shows: join the Wi-Fi, or open the session link. */
enum class QrStage { WIFI, LINK }

/**
 * The single-card QR flow: on our own hotspot, start with Wi-Fi and advance to
 * the link once a peer is really seen; on a shared network, the link is first.
 * An automatic step happens at most once, and never after the user chose a
 * step by hand.
 */
class QrStageMachine {

    var stage: QrStage = QrStage.LINK
        private set

    private var autoAdvanced = false
    private var manual = false

    fun start(onHotspot: Boolean) {
        stage = if (onHotspot) QrStage.WIFI else QrStage.LINK
        autoAdvanced = false
        manual = false
    }

    /** A peer appeared: true when this moved the card WIFI -> LINK. */
    fun peerSeen(): Boolean {
        if (stage != QrStage.WIFI || autoAdvanced || manual) return false
        stage = QrStage.LINK
        autoAdvanced = true
        return true
    }

    fun showLink() {
        manual = true
        stage = QrStage.LINK
    }

    fun showWifi() {
        manual = true
        stage = QrStage.WIFI
    }
}
