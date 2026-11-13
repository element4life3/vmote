package com.mkonieczki.valerionremote.ui

import com.mkonieczki.valerionremote.net.PictureGroup
import com.mkonieczki.valerionremote.net.urlEncode

// What the Settings tab's About box shows and sends. Free of Android types (the caller passes
// the values in) so it can be unit-tested.

const val FEEDBACK_ADDRESS = "vmote.remote@gmail.com"
const val PRIVACY_POLICY_URL = "https://element4life3.github.io/vmote-privacy/"

/** The app's version as shown: no build number, and "(dev)" on a debug build so the two installs differ. */
fun versionText(versionName: String?, debug: Boolean): String = when {
    versionName.isNullOrBlank() -> NO_VALUE
    debug -> "$versionName (dev)"
    else -> versionName
}

/**
 * The firmware from a %2SVER reply ("V0000.01.00E.Q0718 23 OEM01.0.0.0"): its first word, which
 * is the version; the rest is build detail. An error reply never gets here as a reading, but a
 * stray "ERRn" must not be shown as a version either.
 */
fun firmwareText(reply: String?): String {
    val first = reply?.trim()?.substringBefore(' ').orEmpty()
    return if (first.isEmpty() || first.startsWith("ERR")) NO_VALUE else first
}

/**
 * The firmware reading to remember after a %2SVER reply: the reply when it is a real reading,
 * otherwise [remembered] unchanged, so an error (or a blank reply) never wipes a good value.
 */
fun firmwareToRemember(remembered: String?, reply: String?): String? =
    if (firmwareText(reply) == NO_VALUE) remembered else reply?.trim()

/** What long-pressing the firmware row copies: the text shown, or null (nothing to copy) for the placeholder. */
fun firmwareCopyText(reply: String?): String? = firmwareText(reply).takeIf { it != NO_VALUE }

class FeedbackEmail(val subject: String, val body: String)

/**
 * The feedback email: a blank line to write in, then what a bug report needs, then the projector
 * details that help support a model or region we don't have. [liveReadings] are the current
 * readings while connected (null when not); [learnedLists] are the picture-mode lists the app has
 * learned from the projector, kept on the phone. Only the named readings go out: never the
 * projector's address, MAC or security code.
 */
fun feedbackEmail(
    version: String,
    phone: String,
    androidRelease: String,
    projectorModel: String?,
    firmware: String?,
    liveReadings: Map<String, String>? = null,
    learnedLists: Map<PictureGroup, List<String>> = emptyMap(),
    // "Android" or "iOS", the label for [androidRelease].
    systemName: String = "Android",
): FeedbackEmail {
    fun live(code: String, shown: (String) -> String = { it }): String =
        if (liveReadings == null) "not connected" else liveReadings[code]?.let(shown) ?: "unknown"
    val details = listOf(
        "Projector details (to help support other models):",
        "Input: ${live("INPT") { friendlyValue("INPT", it) }}",
        "Signal: ${live("SINF")}",
        "Picture mode: ${live("PICT")}",
    ) + PictureGroup.entries.map { group ->
        "${group.label} picture modes: ${learnedLists[group]?.takeIf { it.isNotEmpty() }?.joinToString(", ") ?: "(not seen yet)"}"
    }
    return FeedbackEmail(
        subject = "VMote feedback",
        body = "\n\n" + listOf(
            "VMote version: $version",
            "Device: $phone",
            "$systemName: $androidRelease",
            "Projector: ${projectorModel ?: "unknown"}",
            "Projector firmware: ${firmware ?: "unknown"}",
        ).joinToString("\n") + "\n\n" + details.joinToString("\n"),
    )
}

/**
 * The mailto: link Send feedback opens, with the subject and body in it (RFC 6068). Gmail ignores
 * EXTRA_SUBJECT and EXTRA_TEXT on ACTION_SENDTO (tested on a Fold, 2026-10-16: both blank) but reads
 * them from the link. Spaces are %20, not +, which mail apps would show literally.
 */
fun feedbackMailto(email: FeedbackEmail): String {
    fun encode(text: String) = urlEncode(text).replace("+", "%20")
    return "mailto:$FEEDBACK_ADDRESS?subject=${encode(email.subject)}&body=${encode(email.body)}"
}
