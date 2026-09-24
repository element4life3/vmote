package com.mkonieczki.valerionremote.ui

import com.mkonieczki.valerionremote.net.ProjectorAvailability

/** An action a snackbar can offer. */
enum class UiAction(val label: String) { PowerOn("Power On") }

/** A message for the snackbar, with an optional action button. */
data class UiMessage(val text: String, val action: UiAction? = null)

/**
 * What to tell the user instead of sending a key press while [availability] says nothing would
 * answer; null when the press should go through.
 */
fun blockedPressMessage(availability: ProjectorAvailability): UiMessage? = when (availability) {
    ProjectorAvailability.Unknown, ProjectorAvailability.On -> null
    ProjectorAvailability.NoNetwork -> UiMessage("Connect to the same Wi-Fi as the projector")
    ProjectorAvailability.Off, ProjectorAvailability.Waking, ProjectorAvailability.WakeFailed,
    ProjectorAvailability.WakeFailedNoMac ->
        UiMessage("Turn the projector on first", UiAction.PowerOn)
}
