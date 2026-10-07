package com.mkonieczki.valerionremote.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

/**
 * Where the ViewModel's messages are shown. A modal sheet is its own window, drawn over the
 * screen's [main] host, so a message shown there while a sheet that sends commands is open can't
 * be seen (and its action can't be tapped). While one is open ([sheetOpened] to [sheetClosed]),
 * messages go to [sheet] instead, a host drawn inside the sheet; the main one stays quiet so a
 * message is never shown twice.
 */
class MessageHosts(val main: SnackbarHostState = SnackbarHostState(), val sheet: SnackbarHostState = SnackbarHostState()) {
    private var sheetsOpen by mutableIntStateOf(0)

    /** The host the next message belongs in. */
    val current: SnackbarHostState get() = if (sheetsOpen > 0) sheet else main

    // A message already showing on the main host would keep running behind the sheet and hold up
    // the next one, so it goes: the next message shows at once, in the sheet.
    fun sheetOpened() {
        sheetsOpen++
        main.currentSnackbarData?.dismiss()
    }

    // A message still showing in the sheet's host would never time out (the host's timer runs in
    // its composition, which is gone) and would hold up every message behind it.
    fun sheetClosed() {
        sheetsOpen--
        sheet.currentSnackbarData?.dismiss()
    }
}

/** The app's [MessageHosts]; null where there is no host to show messages (previews, tests). */
val LocalMessageHosts = compositionLocalOf<MessageHosts?> { null }
