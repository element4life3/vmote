package com.mkonieczki.valerionremote.ui

import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.mkonieczki.valerionremote.net.AwolCommand

/**
 * Polls [queries] while this composable is on screen and the app is in the foreground. Pass a
 * stable list (a top-level val): a new list instance restarts the poll.
 */
@Composable
fun PollWhileVisible(viewModel: ConnectionViewModel, queries: List<AwolCommand>) {
    LifecycleResumeEffect(queries) {
        val job = viewModel.startPolling(queries)
        onPauseOrDispose { viewModel.stopPolling(job) }
    }
}
