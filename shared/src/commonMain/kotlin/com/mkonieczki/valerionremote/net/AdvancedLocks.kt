package com.mkonieczki.valerionremote.net

// Which Advanced settings the playing format locks. Measured on the user's Visionmaster Max
// (2026-10-03) by re-sending each setting's current value during SDR, HDR10, HLG, HDR10+ and Dolby
// Vision: the projector answers ERR3 ("command not available") for a locked one. Gamma presets only
// work in SDR (HDR uses its own curve); dynamic tone mapping only works in HDR10 (SDR has nothing to
// map, HLG/HDR10+/Dolby Vision bring their own). Laser, black level, motion and color temperature
// work in every format. In Dolby Vision gamma still reads 2.2, so the value alone can't tell.
// With no signal (the Home screen without a preview) tone mapping is refused too (user,
// 2026-10-08); gamma was never seen refused there, so it stays open.

private const val NO_SIGNAL = "No signal"

enum class LockableSetting(val commandName: String, private val title: String) {
    Gamma("GAMA", "Gamma"),
    ToneMapping("DYTM", "Tone mapping");

    internal fun reason(format: String): String? = when (this) {
        Gamma -> if (format == "SDR" || format == NO_SIGNAL) null else "$title is set by $format"
        ToneMapping -> when (format) {
            "HDR10" -> null
            "SDR", NO_SIGNAL -> "$title only works with HDR10"
            else -> "$title is set by $format"
        }
    }
}

/**
 * Why [setting] can't be changed with the format [signalInfo] (a %3SINF reply) reports, or null
 * when it can. Unknown formats lock nothing, so VMote never hides a working setting.
 */
fun lockReason(setting: LockableSetting, signalInfo: String?): String? {
    val format = if (reportsNoSignal(signalInfo)) NO_SIGNAL else hdrFormatName(signalInfo)
    return format?.let(setting::reason)
}

// A whole %3SINF reply saying nothing is playing; an empty or garbled one stays unknown.
private fun reportsNoSignal(signalInfo: String?): Boolean =
    signalInfo != null &&
        signalInfo.trim().split(Regex("\\s+")).size >= 6 &&
        formatSignalInfo(signalInfo) == NO_SIGNAL
