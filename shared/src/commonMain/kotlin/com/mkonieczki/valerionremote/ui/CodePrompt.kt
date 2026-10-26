package com.mkonieczki.valerionremote.ui

import com.mkonieczki.valerionremote.net.CodeProblem
import com.mkonieczki.valerionremote.net.SendOutcome

/** The security code sheet: why it's open, and whether a code just entered is being checked. */
data class CodePrompt(val problem: CodeProblem, val checking: Boolean = false)

/**
 * The code sheet ([prompt], null if closed) once a send has gone as [outcome], [previous] being
 * the code problem before it. Never left `checking`: every outcome settles a check — accepted
 * (closed), rejected (the error shows), or nothing answered (closed; the banner says why).
 *
 * - Got through: closed if there was a problem or a check (the code works, or none is wanted);
 *   otherwise left alone — e.g. opened from the Status tab to add a code.
 * - A code problem: opened on it when it's new or changed, or a check just failed; not reopened
 *   every poll round the user leaves it dismissed.
 * - Nothing answered, or busy with another device: only a check is closed. A sheet the user may be typing into stays open —
 *   a failed poll round says nothing about their code.
 */
fun codePromptAfterSend(prompt: CodePrompt?, previous: CodeProblem?, outcome: SendOutcome): CodePrompt? {
    val checking = prompt?.checking == true
    return when (outcome) {
        SendOutcome.GOT_THROUGH -> if (previous != null || checking) null else prompt
        // Busy: the code never reached the projector, so like nothing answering.
        SendOutcome.NOTHING_ANSWERED, SendOutcome.BUSY -> if (checking) null else prompt
        SendOutcome.CODE_NEEDED, SendOutcome.CODE_WRONG -> {
            val problem = if (outcome == SendOutcome.CODE_NEEDED) CodeProblem.NEEDED else CodeProblem.WRONG
            if (previous != problem || checking) CodePrompt(problem) else prompt
        }
    }
}
