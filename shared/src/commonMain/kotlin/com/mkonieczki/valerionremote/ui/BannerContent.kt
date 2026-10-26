package com.mkonieczki.valerionremote.ui

import com.mkonieczki.valerionremote.net.ProjectorAvailability

/**
 * What the projector-off banner (ui/components/ProjectorOffBanner.kt) shows for a given
 * [ProjectorAvailability]: a bold title, a smaller subtitle, whether it's the reddish warning
 * variant, and whether it shows a spinner instead of an icon. Kept free of Compose so the text
 * itself is JVM-testable; see .superpowers/sdd/projector-off/design.md.
 */
data class BannerContent(
    val title: String,
    val subtitle: String,
    val warning: Boolean = false,
    val spinner: Boolean = false,
)

/** The banner for [availability]; null (no banner) for Unknown and On. */
fun bannerContent(availability: ProjectorAvailability): BannerContent? = when (availability) {
    ProjectorAvailability.Unknown, ProjectorAvailability.On -> null
    ProjectorAvailability.Off -> BannerContent("Projector is off", "or in standby")
    ProjectorAvailability.NoNetwork -> BannerContent("Can't reach the projector", "Check you're on the same Wi-Fi")
    ProjectorAvailability.Waking -> BannerContent("Waking the projector…", "This takes a few seconds", spinner = true)
    // Power On searches for a projector that moved, so a wake that still gets no answer is
    // almost always deep standby: after a long standby its network is off and only its own
    // remote wakes it (observed 2026-09-28).
    ProjectorAvailability.WakeFailed -> BannerContent(
        "Couldn't wake projector",
        "After a long standby, turn it on with its own remote",
        warning = true,
    )
    ProjectorAvailability.CodeNeeded ->
        BannerContent("Needs a security code", "Enter the code set in AWOL Link", warning = true)
    ProjectorAvailability.CodeWrong ->
        BannerContent("Security code didn't work", "Enter the code set in AWOL Link", warning = true)
    // Clears by itself once the other device lets go (the next poll gets through).
    ProjectorAvailability.Busy -> BannerContent("Projector is busy", "Another device is connected to it")
}

/** What a banner's button does when tapped. */
enum class BannerButtonAction { PowerOn, EnterCode }

/** A banner's optional button: its label and what it does. */
data class BannerButton(val label: String, val action: BannerButtonAction)

/**
 * The banner's button for [availability] on [tab], or null for no button. Per the design's
 * amendment, the Remote tab's banner has no button for Off/WakeFailed (the Power key pulses
 * instead, since pressing it is exactly what those two need). The security code states are the
 * exception on every tab: pressing Power can't fix them, so their banner offers Enter code.
 */
fun bannerButton(availability: ProjectorAvailability, tab: AppTab): BannerButton? = when (availability) {
    ProjectorAvailability.Off ->
        if (tab == AppTab.Remote) null else BannerButton("Power On", BannerButtonAction.PowerOn)
    ProjectorAvailability.WakeFailed ->
        if (tab == AppTab.Remote) null else BannerButton("Try again", BannerButtonAction.PowerOn)
    // On every tab, Remote included: pressing Power can't fix a missing or wrong code.
    ProjectorAvailability.CodeNeeded, ProjectorAvailability.CodeWrong ->
        BannerButton("Enter code", BannerButtonAction.EnterCode)
    else -> null
}

/**
 * Whether the Remote tab's Power key should pulse: Off or WakeFailed, both of which mean "press
 * Power" and have no banner button of their own on the Remote tab. Not the security code states:
 * Power can't fix those.
 */
fun powerKeyPulses(availability: ProjectorAvailability): Boolean =
    availability == ProjectorAvailability.Off || availability == ProjectorAvailability.WakeFailed
