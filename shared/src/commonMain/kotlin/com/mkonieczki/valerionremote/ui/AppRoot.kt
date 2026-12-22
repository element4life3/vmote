package com.mkonieczki.valerionremote.ui

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember

/** What the app shows for a [ConnectionUiState]. */
enum class RootScreen { Blank, Discovery, Tabs }

/**
 * Blank while starting: the Find screen until the saved address was read flashed on every
 * relaunch before the tabs replaced it.
 */
fun rootScreen(state: ConnectionUiState): RootScreen = when (state) {
    ConnectionUiState.Starting -> RootScreen.Blank
    is ConnectionUiState.Connected -> RootScreen.Tabs
    else -> RootScreen.Discovery
}

@Composable
fun AppRoot(viewModel: ConnectionViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    val hosts = remember { MessageHosts() }
    val snackbarHostState = hosts.main

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            // Several user commands can fail together, and each error reply queues
            // its own snackbar behind showSnackbar's ~4s suspend. Dismiss whatever's showing
            // so the most recent error is visible instead of a multi-minute backlog.
            // The host is picked per message: a sheet that sends commands covers the screen's own.
            val host = hosts.current
            host.currentSnackbarData?.dismiss()
            val result = host.showSnackbar(
                message.text,
                actionLabel = message.action?.label,
                // With an action the default is Indefinite, which would park it on screen.
                duration = if (message.action == null) SnackbarDuration.Short else SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) {
                when (message.action) {
                    UiAction.PowerOn -> viewModel.onPowerPressed()
                    UiAction.EnterCode -> viewModel.openCodePrompt()
                    null -> Unit
                }
            }
        }
    }

    // The host itself lives inside each screen: at the app's root it drew over the navigation
    // bar and over the discovery screen's "Know the IP address?" link, swallowing taps.
    bannerGalleryForTesting?.let { BannerGallery(it); return }
    CompositionLocalProvider(LocalMessageHosts provides hosts) {
        when (rootScreen(uiState)) {
            // Just the background (the Surface behind this), until the saved address is read.
            RootScreen.Blank -> Unit
            RootScreen.Tabs ->
                MainTabsScaffold(viewModel, (uiState as ConnectionUiState.Connected).ipAddress, snackbarHostState)
            RootScreen.Discovery -> DiscoveryScreen(viewModel, uiState, snackbarHostState)
        }
    }

    // Over whichever screen is showing. The security code comes first: nothing works until it's right.
    val codePrompt by viewModel.codePrompt.collectAsState()
    val codeSettingsOpen by viewModel.codeSettingsOpen.collectAsState()
    val securityCodeSaved by viewModel.securityCodeSaved.collectAsState()
    val macPrompt by viewModel.macPrompt.collectAsState()
    val wakeMacAddress by viewModel.wakeMacAddress.collectAsState()
    val code = codePrompt
    val mac = macPrompt
    // What's new tells each device only about what it shows (WhatsNew.kt), so it needs to know which this is.
    val platformUi = LocalPlatformUi.current
    val device = deviceKind(platformUi.isFoldable(), platformUi.tabletScreenShortestSide())
    LaunchedEffect(device) { viewModel.setDeviceKind(device) }
    // What's new waits for the tabs (Show me goes to Settings) and for the setup sheets above.
    val whatsNew by viewModel.whatsNew.collectAsState()
    val release = whatsNew
    if (release != null && code == null && mac == null && rootScreen(uiState) == RootScreen.Tabs) {
        WhatsNewSheet(
            release = release,
            onDismiss = { viewModel.closeWhatsNew(showMe = false) },
            onShowMe = { viewModel.closeWhatsNew(showMe = true) },
        )
    }
    when {
        code != null -> SecurityCodeSheet(
            prompt = code,
            fromSettings = codeSettingsOpen,
            onDismiss = viewModel::dismissCodePrompt,
            onSubmit = viewModel::submitSecurityCode,
            onRemove = if (codeSettingsOpen && securityCodeSaved) viewModel::removeSecurityCode else null,
        )
        mac != null -> MacAddressSheet(
            reason = mac,
            currentMac = wakeMacAddress,
            onDismiss = viewModel::dismissMacPrompt,
            onSave = viewModel::saveMacFromPrompt,
            onRemove = if (mac == MacPromptReason.SETTINGS && wakeMacAddress != null) viewModel::removeMacFromPrompt else null,
        )
    }
    // The scene editor, over the tabs. Drawn here and not by the Scenes card that opened it: folding
    // or turning the device swaps that card for another layout's, and the editor has to outlive it.
    val sceneEditor by viewModel.sceneEditor.collectAsState()
    val editing = sceneEditor
    if (editing != null && code == null && mac == null && rootScreen(uiState) == RootScreen.Tabs) {
        SceneEditorSheet(viewModel, editing, onDismiss = viewModel::closeSceneEditor)
    }
}
