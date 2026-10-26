package com.mkonieczki.valerionremote.ui

import com.mkonieczki.valerionremote.net.ProjectorAvailability

/** What pressing Power (the Remote key, a banner's Power On / Try again, a snackbar's Power On) does. */
enum class PowerPress { POWER_ON, ASK_FOR_MAC, ASK_FOR_CODE }

/**
 * Nothing gets through while the security code is missing or wrong, so that comes first. With no
 * MAC saved, Power can only reach a projector that's already on (in standby it's off the network),
 * so unless it's known to be on, ask for the MAC instead of trying and failing first — except with
 * no network or while busy, where the MAC sheet's "it's in standby" would be wrong and the banner
 * already explains: Power just tries.
 */
fun powerPressAction(availability: ProjectorAvailability, hasMac: Boolean): PowerPress = when {
    availability == ProjectorAvailability.CodeNeeded || availability == ProjectorAvailability.CodeWrong ->
        PowerPress.ASK_FOR_CODE
    !hasMac && availability != ProjectorAvailability.On && availability != ProjectorAvailability.NoNetwork &&
        availability != ProjectorAvailability.Busy ->
        PowerPress.ASK_FOR_MAC
    else -> PowerPress.POWER_ON
}

/** Whether to show the one-time "Turn it on from VMote" MAC prompt after connecting. */
fun shouldAskForMacAfterConnect(savedMac: String?, promptShown: Boolean): Boolean =
    savedMac == null && !promptShown

/**
 * What the Remote tab's single power key does: turn the projector on (a tap), or, while it's on,
 * turn it off (a hold). Off only while it's known to be on — right after launch (Unknown) a press
 * turns it on, the safe way round.
 */
enum class PowerKeyMode { TURN_ON, TURN_OFF }

fun powerKeyMode(availability: ProjectorAvailability): PowerKeyMode =
    if (availability == ProjectorAvailability.On) PowerKeyMode.TURN_OFF else PowerKeyMode.TURN_ON
