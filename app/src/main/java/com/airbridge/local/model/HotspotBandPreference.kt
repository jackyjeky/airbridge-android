package com.airbridge.local.model

/**
 * Which band the LocalOnlyHotspot should use. [AUTO] is what the system picks;
 * this build has no API to ask for a band (see HotspotManager).
 */
enum class HotspotBandPreference { AUTO, GHZ_5, GHZ_2_4 }
