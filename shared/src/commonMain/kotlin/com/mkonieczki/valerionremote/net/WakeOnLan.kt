package com.mkonieczki.valerionremote.net

// In standby the Visionmaster drops off the network entirely (no ping, no search reply, no
// TCP), so the AWOL Link power command can't reach it. A Wake-on-LAN magic packet does: on
// the user's Visionmaster Max, one broadcast to UDP port 9 brought it fully on within ~2s.
//
// The MAC has to come from the user: Android 10+ hides the ARP table from apps, AWOL Link has
// no MAC query, and the projector's Cast info page masks it as 00:00:00:00:00:00.
object WakeOnLan {
    const val PORT = 9

    /** The MAC in canonical "aa:bb:cc:dd:ee:ff" form, or null if [input] isn't a usable MAC. */
    fun normalizeMac(input: String): String? {
        val hex = input.trim().replace(Regex("[:.\\-]"), "").lowercase()
        if (!hex.matches(Regex("[0-9a-f]{12}"))) return null
        if (hex == "000000000000" || hex == "ffffffffffff") return null
        return hex.chunked(2).joinToString(":")
    }

    /** Six 0xFF bytes followed by the MAC repeated sixteen times. [mac] must be normalized. */
    fun magicPacket(mac: String): ByteArray {
        val macBytes = mac.split(":").map { it.toInt(16).toByte() }.toByteArray()
        return ByteArray(6) { 0xff.toByte() } + ByteArray(16 * 6) { macBytes[it % 6] }
    }
}
