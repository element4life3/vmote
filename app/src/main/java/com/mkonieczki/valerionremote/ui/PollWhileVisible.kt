package com.mkonieczki.valerionremote.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.mkonieczki.valerionremote.net.AwolCommand

/**
 * Whether the tab around this composable is the one to poll for: false for a tab page that's only
 * composed because a swipe is passing through it (see [pagePolls]). True outside the tab pager.
 */
val LocalPollingActive = compositionLocalOf { true }

/**
 * Polls [queries] while this composable is on screen, its tab is the settled page of the tab pager
 * ([LocalPollingActive]) and the app is in the foreground. Pass a stable list (a top-level val): a
 * new list instance restarts the poll.
 */
@Composable
fun PollWhileVisible(viewModel: ConnectionViewModel, queries: List<AwolCommand>) {
    if (!LocalPollingActive.current) return
    LifecycleResumeEffect(queries) {
        val job = viewModel.startPolling(queries)
        onPauseOrDispose { viewModel.stopPolling(job) }
    }
}
