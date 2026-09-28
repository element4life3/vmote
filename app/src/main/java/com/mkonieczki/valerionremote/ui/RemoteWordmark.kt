package com.mkonieczki.valerionremote.ui

/**
 * The spaced-out wordmark at the top of the Remote tab: the projector's model once VMote knows it
 * ("VISIONMASTER MAX", like the name printed on a remote), otherwise the app's own name. Never
 * "VALERION" on its own: VMote isn't an official Valerion app and mustn't look like one.
 */
fun remoteWordmark(model: String?): String =
    model?.trim()?.takeIf { it.isNotEmpty() }?.uppercase() ?: "VMOTE"

/**
 * Whether the wordmark is centred on the whole row (balanced by a gap as wide as the power key) or
 * in the space right of the key. The short "VMOTE" goes in the middle of the screen; a model,
 * which can be long ("VISIONMASTER PRO2"), keeps the whole space beside the key.
 */
fun wordmarkCentredOnScreen(model: String?): Boolean = model.isNullOrBlank()
