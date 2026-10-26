package com.mkonieczki.valerionremote.ui

import com.mkonieczki.valerionremote.net.CodeProblem
import com.mkonieczki.valerionremote.net.SendOutcome
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CodePromptTest {

    private val problems = listOf(null, CodeProblem.NEEDED, CodeProblem.WRONG)
    private val typing = listOf(null, CodePrompt(CodeProblem.NEEDED), CodePrompt(CodeProblem.WRONG))
    private val checking = listOf(CodePrompt(CodeProblem.NEEDED, checking = true), CodePrompt(CodeProblem.WRONG, checking = true))

    @Test
    fun `no send leaves the sheet checking`() {
        for (prompt in typing + checking) for (previous in problems) for (outcome in SendOutcome.entries) {
            val after = codePromptAfterSend(prompt, previous, outcome)
            assertTrue(after?.checking != true, "$prompt $previous $outcome -> $after")
        }
    }

    @Test
    fun `nothing answering closes a sheet that was checking`() {
        for (prompt in checking) for (previous in problems) {
            assertNull(codePromptAfterSend(prompt, previous, SendOutcome.NOTHING_ANSWERED))
            assertNull(codePromptAfterSend(prompt, previous, SendOutcome.BUSY))
        }
    }

    @Test
    fun `nothing answering leaves a sheet the user is typing into alone`() {
        for (prompt in typing) for (previous in problems) {
            assertEquals(prompt, codePromptAfterSend(prompt, previous, SendOutcome.NOTHING_ANSWERED))
            assertEquals(prompt, codePromptAfterSend(prompt, previous, SendOutcome.BUSY))
        }
    }

    @Test
    fun `getting through closes the sheet once there was a problem or a check`() {
        for (prompt in typing + checking) for (previous in listOf(CodeProblem.NEEDED, CodeProblem.WRONG)) {
            assertNull(codePromptAfterSend(prompt, previous, SendOutcome.GOT_THROUGH))
        }
        for (prompt in checking) assertNull(codePromptAfterSend(prompt, null, SendOutcome.GOT_THROUGH))
    }

    @Test
    fun `getting through with no problem leaves a sheet opened from the Status tab alone`() {
        for (prompt in typing) assertEquals(prompt, codePromptAfterSend(prompt, null, SendOutcome.GOT_THROUGH))
    }

    @Test
    fun `a new or changed problem opens the sheet on it`() {
        assertEquals(CodePrompt(CodeProblem.NEEDED), codePromptAfterSend(null, null, SendOutcome.CODE_NEEDED))
        assertEquals(CodePrompt(CodeProblem.WRONG), codePromptAfterSend(null, CodeProblem.NEEDED, SendOutcome.CODE_WRONG))
        assertEquals(CodePrompt(CodeProblem.NEEDED), codePromptAfterSend(CodePrompt(CodeProblem.WRONG), CodeProblem.WRONG, SendOutcome.CODE_NEEDED))
    }

    @Test
    fun `the same problem again doesn't reopen a sheet the user dismissed`() {
        assertNull(codePromptAfterSend(null, CodeProblem.NEEDED, SendOutcome.CODE_NEEDED))
        assertNull(codePromptAfterSend(null, CodeProblem.WRONG, SendOutcome.CODE_WRONG))
    }

    @Test
    fun `a code just entered and rejected shows the sheet's error`() {
        for (prompt in checking) {
            assertEquals(CodePrompt(CodeProblem.WRONG), codePromptAfterSend(prompt, CodeProblem.WRONG, SendOutcome.CODE_WRONG))
        }
    }
}
