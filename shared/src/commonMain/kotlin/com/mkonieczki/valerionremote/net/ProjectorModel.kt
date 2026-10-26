package com.mkonieczki.valerionremote.net

/**
 * The projector's model from a %1INF2 (product name) reply, e.g. "VisionMaster Max"; null for any
 * other reply, an error, or a blank value.
 */
fun productModelOf(response: AwolResponse): String? =
    (response as? AwolResponse.Success)
        ?.takeIf { it.command == "INF2" }
        ?.value
        ?.trim()
        ?.takeIf { it.isNotEmpty() && it != "OK" }
