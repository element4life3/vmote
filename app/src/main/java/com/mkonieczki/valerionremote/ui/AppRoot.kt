package com.mkonieczki.valerionremote.ui

import androidx.compose.material3.SnackbarHostState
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
        viewModel.errorEvents.collect { message ->
            // refreshStatus() can fire several queries at once, and each error reply queues
            // its own snackbar behind showSnackbar's ~4s suspend. Dismiss whatever's showing
            // so the most recent error is visible instead of a multi-minute backlog.
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    // The host itself lives inside each screen: at the app's root it drew over the navigation
    // bar and over the discovery screen's "Know the IP address?" link, swallowing taps.
    when (val state = uiState) {
        is ConnectionUiState.Connected -> MainTabsScaffold(viewModel, state.ipAddress, snackbarHostState)
        else -> DiscoveryScreen(viewModel, uiState, snackbarHostState)
    }
}
