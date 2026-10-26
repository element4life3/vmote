package com.mkonieczki.valerionremote.net

data class DiscoveredProjector(val ipAddress: String, val rawResponse: String) {
    // The search reply is "%2ACKN=<device name>"; the whole value is the name (the user's
    // Visionmaster Max reports "VisionMaster Max x Valerion Visionmaster"). Null when the
    // reply carries no usable name, so callers can fall back to a generic label.
    val name: String?
        get() = (AwolResponseParser.parse(rawResponse) as? AwolResponse.Success)
            ?.takeIf { it.command == "ACKN" }
            ?.value
            ?.trim()
            ?.ifBlank { null }
}
