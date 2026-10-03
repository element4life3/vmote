package com.mkonieczki.valerionremote.net

// Which Advanced settings the playing format locks. Measured on the user's Visionmaster Max
// (2026-10-03) by re-sending each setting's current value during SDR, HDR10, HLG, HDR10+ and Dolby
// Vision: the projector answers ERR3 ("command not available") for a locked one. Gamma presets only
// work in SDR (HDR uses its own curve); dynamic tone mapping only works in HDR10 (SDR has nothing to
// map, HLG/HDR10+/Dolby Vision bring their own). Laser, black level, motion and color temperature
// work in every format. In Dolby Vision gamma still reads 2.2, so the value alone can't tell.

enum class LockableSetting(val commandName: String, private val title: String) {
    Gamma("GAMA", "Gamma"),
    ToneMapping("DYTM", "Tone mapping");

    internal fun reason(format: String): String? = when (this) {
        Gamma -> if (format == "SDR") null else "$title is set by $format"
        ToneMapping -> when (format) {
            "HDR10" -> null
            "SDR" -> "$title only works with HDR10"
            else -> "$title is set by $format"
        }
    }
}

/**
 * Why [setting] can't be changed with the format [signalInfo] (a %3SINF reply) reports, or null
 * when it can. Unknown formats and no signal lock nothing, so VMote never hides a working setting.
 */
fun lockReason(setting: LockableSetting, signalInfo: String?): String? =
    hdrFormatName(signalInfo)?.let(setting::reason)
