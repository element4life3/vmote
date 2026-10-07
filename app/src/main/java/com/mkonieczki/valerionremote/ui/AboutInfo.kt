package com.mkonieczki.valerionremote.ui

// What the Settings tab's About box shows and sends. Free of Android types (the caller passes
// the values in) so it can be unit-tested.

const val FEEDBACK_ADDRESS = "vmote.remote@gmail.com"
const val PRIVACY_POLICY_URL = "https://element4life3.github.io/vmote-privacy/"

/** The app's version as shown: no build number, and "(dev)" on a debug build so the two installs differ. */
internal fun versionText(versionName: String?, debug: Boolean): String = when {
    versionName.isNullOrBlank() -> NO_VALUE
    debug -> "$versionName (dev)"
    else -> versionName
}

/**
 * The firmware from a %2SVER reply ("V0000.01.00E.Q0718 23 OEM01.0.0.0"): its first word, which
 * is the version; the rest is build detail. An error reply never gets here as a reading, but a
 * stray "ERRn" must not be shown as a version either.
 */
internal fun firmwareText(reply: String?): String {
    val first = reply?.trim()?.substringBefore(' ').orEmpty()
    return if (first.isEmpty() || first.startsWith("ERR")) NO_VALUE else first
}

/**
 * The firmware reading to remember after a %2SVER reply: the reply when it is a real reading,
 * otherwise [remembered] unchanged, so an error (or a blank reply) never wipes a good value.
 */
internal fun firmwareToRemember(remembered: String?, reply: String?): String? =
    if (firmwareText(reply) == NO_VALUE) remembered else reply?.trim()

/** What long-pressing the firmware row copies: the text shown, or null (nothing to copy) for the placeholder. */
internal fun firmwareCopyText(reply: String?): String? = firmwareText(reply).takeIf { it != NO_VALUE }

internal class FeedbackEmail(val subject: String, val body: String)

/** The feedback email: a blank line to write in, then what a bug report needs. */
internal fun feedbackEmail(
    version: String,
    phone: String,
    androidRelease: String,
    projectorModel: String?,
    firmware: String?,
): FeedbackEmail = FeedbackEmail(
    subject = "VMote feedback",
    body = "\n\n" + listOf(
        "VMote version: $version",
        "Phone: $phone",
        "Android: $androidRelease",
        "Projector: ${projectorModel ?: "unknown"}",
        "Projector firmware: ${firmware ?: "unknown"}",
    ).joinToString("\n"),
)
