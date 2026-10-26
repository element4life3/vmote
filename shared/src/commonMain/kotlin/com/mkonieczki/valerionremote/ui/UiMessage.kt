package com.mkonieczki.valerionremote.ui

import com.mkonieczki.valerionremote.net.ProjectorAvailability

/** An action a snackbar can offer. */
enum class UiAction(val label: String) { PowerOn("Power On"), EnterCode("Enter code") }

/** A message for the snackbar, with an optional action button. */
data class UiMessage(val text: String, val action: UiAction? = null)

/**
 * What to tell the user instead of sending a key press while [availability] says nothing would
 * answer; null when the press should go through.
 */
fun blockedPressMessage(availability: ProjectorAvailability): UiMessage? = when {
    !availability.blocksPresses -> null
    availability == ProjectorAvailability.NoNetwork -> UiMessage("Connect to the same Wi-Fi as the projector")
    availability == ProjectorAvailability.CodeNeeded || availability == ProjectorAvailability.CodeWrong ->
        UiMessage("Enter the projector's security code first", UiAction.EnterCode)
    availability == ProjectorAvailability.Busy -> UiMessage("Another device is using the projector")
    else -> UiMessage("Turn the projector on first", UiAction.PowerOn)
}
/** Shown when the lit (on) power key is only tapped: turning off takes a hold. */
val holdToTurnOffMessage = UiMessage("Hold the power button to turn the projector off")

/** Told after a background search silently switched to the projector's new address. */
fun backgroundReconnectMessage(ipAddress: String): UiMessage =
    UiMessage("Now connected to the projector at $ipAddress")
