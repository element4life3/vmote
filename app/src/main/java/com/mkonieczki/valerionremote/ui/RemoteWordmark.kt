package com.mkonieczki.valerionremote.ui

/**
 * The spaced-out wordmark at the top of the Remote tab: the projector's model once VMote knows it
 * ("VISIONMASTER MAX", like the name printed on a remote), otherwise the app's own name. Never
 * "VALERION" on its own: VMote isn't an official Valerion app and mustn't look like one.
 */
fun remoteWordmark(model: String?): String =
    model?.trim()?.takeIf { it.isNotEmpty() }?.uppercase() ?: "VMOTE"
