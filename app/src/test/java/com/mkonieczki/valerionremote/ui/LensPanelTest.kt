package com.mkonieczki.valerionremote.ui

import com.mkonieczki.valerionremote.net.AwolCommands
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LensPanelTest {

    @Test
    fun `opening the panel opens that lens menu on the projector`() {
        assertEquals(listOf(AwolCommands.LENS_SHIFT_MENU), openLensPanel(LensMode.Shift).commands)
        assertEquals(listOf(AwolCommands.ZOOM_MENU), openLensPanel(LensMode.Zoom).commands)
        assertEquals(listOf(AwolCommands.FOCUS_MENU), openLensPanel(LensMode.Focus).commands)
        assertEquals(LensPanelState(LensMode.Zoom), openLensPanel(LensMode.Zoom).state)
    }

    @Test
    fun `switching closes the open menu before opening the next - the projector stacks them`() {
        val step = LensPanelState(LensMode.Shift).switchTo(LensMode.Focus)
        assertEquals(listOf(AwolCommands.NAV_RETURN, AwolCommands.FOCUS_MENU), step.commands)
        assertEquals(LensPanelState(LensMode.Focus), step.state)
    }

    @Test
    fun `switching to the mode already open sends nothing`() {
        val state = LensPanelState(LensMode.Zoom, zoomPosition = true)
        val step = state.switchTo(LensMode.Zoom)
        assertEquals(emptyList<Any>(), step.commands)
        assertEquals(state, step.state)
    }

    @Test
    fun `switching into zoom starts on size, not position`() {
        val step = LensPanelState(LensMode.Zoom, zoomPosition = true).switchTo(LensMode.Shift).state!!.switchTo(LensMode.Zoom)
        assertEquals(LensPanelState(LensMode.Zoom, zoomPosition = false), step.state)
    }

    @Test
    fun `closing sends exactly one Back - one Back closes a lens menu`() {
        for (state in listOf(LensPanelState(LensMode.Shift), LensPanelState(LensMode.Zoom, zoomPosition = true), LensPanelState(LensMode.Focus))) {
            val step = state.close()
            assertEquals(listOf(AwolCommands.NAV_RETURN), step.commands)
            assertNull(step.state)
        }
    }

    @Test
    fun `in zoom the menu key swaps between size and position`() {
        val toPosition = LensPanelState(LensMode.Zoom).pressMenu()
        assertEquals(listOf(AwolCommands.NAV_MENU), toPosition.commands)
        assertEquals(LensPanelState(LensMode.Zoom, zoomPosition = true), toPosition.state)
        assertEquals(LensPanelState(LensMode.Zoom, zoomPosition = false), toPosition.state!!.pressMenu().state)
    }

    @Test
    fun `in lens shift the menu key resets the position and stays in shift`() {
        val step = LensPanelState(LensMode.Shift).pressMenu()
        assertEquals(listOf(AwolCommands.NAV_MENU), step.commands)
        assertEquals(LensPanelState(LensMode.Shift), step.state)
    }

    @Test
    fun `focus has no menu key`() {
        assertFalse(LensPanelState(LensMode.Focus).showsMenuKey)
        assertTrue(LensPanelState(LensMode.Shift).showsMenuKey)
        assertTrue(LensPanelState(LensMode.Zoom).showsMenuKey)
    }

    @Test
    fun `lit arrows follow what each menu uses`() {
        val upDown = setOf(LensArrow.Up, LensArrow.Down)
        assertEquals(upDown, LensPanelState(LensMode.Shift).litArrows)
        assertEquals(setOf(LensArrow.Left, LensArrow.Right), LensPanelState(LensMode.Zoom).litArrows)
        assertEquals(LensArrow.entries.toSet(), LensPanelState(LensMode.Zoom, zoomPosition = true).litArrows)
        assertEquals(upDown, LensPanelState(LensMode.Focus).litArrows)
    }

    @Test
    fun `every mode has a title and an instruction`() {
        val states = listOf(LensPanelState(LensMode.Shift), LensPanelState(LensMode.Zoom),
            LensPanelState(LensMode.Zoom, zoomPosition = true), LensPanelState(LensMode.Focus))
        for (state in states) {
            assertTrue(state.toString(), state.title.isNotBlank())
            assertTrue(state.toString(), state.instruction.isNotBlank())
        }
        // Size and position read differently, so the swap is visible.
        assertTrue(LensPanelState(LensMode.Zoom).instruction != LensPanelState(LensMode.Zoom, zoomPosition = true).instruction)
    }

    @Test
    fun `both zoom modes carry a note on how to reset - AWOL Link can't send the hold`() {
        for (position in listOf(false, true)) {
            val note = LensPanelState(LensMode.Zoom, zoomPosition = position).note
            assertTrue(note.toString(), note != null && "hold OK on the projector's remote" in note)
        }
        assertNull(LensPanelState(LensMode.Shift).note)
        assertNull(LensPanelState(LensMode.Focus).note)
    }

    @Test
    fun `models without a shiftable lens get zoom and focus only`() {
        listOf("VisionMaster Plus", "VisionMaster Plus2", "VisionMaster Pro", "VisionMaster Pro2").forEach { model ->
            assertEquals(model, listOf(LensMode.Zoom, LensMode.Focus), lensModesFor(model))
        }
    }

    @Test
    fun `the Max gets all three lens modes`() {
        assertEquals(LensMode.entries, lensModesFor("VisionMaster Max"))
    }

    @Test
    fun `an unknown or future model keeps every lens mode rather than hide one it may have`() {
        assertEquals(LensMode.entries, lensModesFor(null))
        assertEquals(LensMode.entries, lensModesFor(""))
        assertEquals(LensMode.entries, lensModesFor("VisionMaster Max2"))
        assertEquals(LensMode.entries, lensModesFor("VisionMaster Pro3"))
    }

    @Test
    fun `model matching ignores case and surrounding spaces`() {
        assertEquals(listOf(LensMode.Zoom, LensMode.Focus), lensModesFor("  visionmaster PRO2 "))
        assertEquals(listOf(LensMode.Zoom, LensMode.Focus), lensModesFor("VisionMaster  Plus"))
    }
}
