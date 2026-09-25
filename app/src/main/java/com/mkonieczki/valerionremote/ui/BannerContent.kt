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
    ProjectorAvailability.WakeFailed -> BannerContent(
        "Couldn't wake it",
        "Turn it on with its own remote once, then try again",
        warning = true,
    )
    ProjectorAvailability.WakeFailedNoMac -> BannerContent(
        "Couldn't wake it",
        "Add the projector's MAC address under Status so the app can wake it",
        warning = true,
    )
}

/** What a banner's button does when tapped. */
enum class BannerButtonAction { PowerOn, OpenStatus }

/** A banner's optional button: its label and what it does. */
data class BannerButton(val label: String, val action: BannerButtonAction)

/**
 * The banner's button for [availability] on [tab], or null for no button. Per the design's
 * amendment, the Remote tab's banner has no button for Off/WakeFailed (the Power key pulses
 * instead, since pressing it is exactly what those two need). WakeFailedNoMac is the one
 * exception, on every *other* tab including Remote: pressing Power can't fix a missing MAC, so its
 * button sends the user to add one on the Status tab — except on the Status tab itself, where
 * "Open Status" would just point at the screen already on screen.
 */
fun bannerButton(availability: ProjectorAvailability, tab: AppTab): BannerButton? = when (availability) {
    ProjectorAvailability.Off ->
        if (tab == AppTab.Remote) null else BannerButton("Power On", BannerButtonAction.PowerOn)
    ProjectorAvailability.WakeFailed ->
        if (tab == AppTab.Remote) null else BannerButton("Try again", BannerButtonAction.PowerOn)
    ProjectorAvailability.WakeFailedNoMac ->
        if (tab == AppTab.LensStatus) null else BannerButton("Open Status", BannerButtonAction.OpenStatus)
    else -> null
}

/**
 * Whether the Remote tab's Power key should pulse: Off or WakeFailed, both of which mean "press
 * Power" and have no banner button of their own on that tab to draw the eye instead.
 * WakeFailedNoMac doesn't pulse — pressing Power can't fix a missing MAC, and that state's banner
 * has an "Open Status" button on the Remote tab instead (see [bannerButton]).
 */
fun powerKeyPulses(availability: ProjectorAvailability): Boolean =
    availability == ProjectorAvailability.Off || availability == ProjectorAvailability.WakeFailed
