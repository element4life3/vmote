package com.mkonieczki.valerionremote.ui

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember

@Composable
fun AppRoot(viewModel: ConnectionViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            // Several user commands can fail together, and each error reply queues
            // its own snackbar behind showSnackbar's ~4s suspend. Dismiss whatever's showing
            // so the most recent error is visible instead of a multi-minute backlog.
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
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
    when (val state = uiState) {
        is ConnectionUiState.Connected -> MainTabsScaffold(viewModel, state.ipAddress, snackbarHostState)
        else -> DiscoveryScreen(viewModel, uiState, snackbarHostState)
    }
}
