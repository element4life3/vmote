package com.mkonieczki.valerionremote.ui

import com.mkonieczki.valerionremote.net.ProjectorAvailability

// Links from the app to the help page on the website (docs/troubleshooting.md is its source).
// The text lives on the web so it can be corrected without an app release. Free of Compose so
// the choice of section is unit-testable.

const val HELP_URL = "https://michaelkonieczki.com/vmote/help"

/**
 * A section of the help page; [anchor] is that section's id on the page (the website repo's
 * vmote/help/index.html). Renaming an id there breaks the link here.
 */
enum class HelpTopic(val anchor: String) {
    CantFindOrConnect("connect"),
    AnotherDevice("busy"),
    WontTurnOn("power-on"),
    SecurityCode("code"),
}

/** The help page, opened at [topic]'s section; the top of the page for null. */
fun helpUrl(topic: HelpTopic? = null): String = if (topic == null) HELP_URL else "$HELP_URL#${topic.anchor}"

/**
 * The help section the banner's "?" key opens for [availability], or null for no key. Only the
 * states where something is wrong get one: a projector that is simply off or waking needs no help,
 * and a missing security code has its own Enter code key. Off never gets one, not even when
 * the address [refused] the connection (as in [bannerContent]): nobody has tried to turn it on
 * yet, and a "?" on opening the app reads as a fault when Power is all it needs. A wake that
 * then fails does get the key.
 */
fun bannerHelpTopic(availability: ProjectorAvailability, refused: Boolean = false): HelpTopic? = when (availability) {
    ProjectorAvailability.NoNetwork -> HelpTopic.CantFindOrConnect
    ProjectorAvailability.WakeFailed -> HelpTopic.WontTurnOn
    ProjectorAvailability.CodeWrong -> HelpTopic.SecurityCode
    ProjectorAvailability.Busy -> HelpTopic.AnotherDevice
    ProjectorAvailability.Unknown, ProjectorAvailability.On, ProjectorAvailability.Off, ProjectorAvailability.Waking,
    ProjectorAvailability.CodeNeeded -> null
}
