package com.mkonieczki.valerionremote.ui

/**
 * The spaced-out wordmark at the top of the Remote tab: the projector's model once VMote knows it
 * ("VISIONMASTER MAX", like the name printed on a remote), otherwise the brand.
 */
fun remoteWordmark(model: String?): String =
    model?.trim()?.takeIf { it.isNotEmpty() }?.uppercase() ?: "VALERION"
