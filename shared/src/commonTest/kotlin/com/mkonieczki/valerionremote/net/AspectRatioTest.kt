package com.mkonieczki.valerionremote.net
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue


// Values and lock behavior measured on the user's VisionMaster Max (firmware Q0718, 2026-10-07):
// all ten set fine on an HDMI source with a signal; on the Home screen a different value answers
// ERR2 and the current one ERR3.
class AspectRatioTest {

    private val signal = "3840*2160p@24Hz 6 3 2 1 2"
    private val noSignal = "0*0p@0Hz 0 0 0 0 0"

    @Test
    fun `every value has its name`() {
        val names = listOf(
            "Auto", "4:3", "Zoom", "16:9", "21:9", "32:9",
            "Anamorphic 16:9", "Anamorphic 2.39:1", "Anamorphic 1.85:1", "Anamorphic 2.0:1",
        )
        names.forEachIndexed { value, name -> assertEquals(name, aspectRatioName(value.toString())) }
    }

    @Test
    fun `no reading or an unknown value has no name`() {
        assertNull(aspectRatioName(null))
        assertNull(aspectRatioName("10"))
        assertNull(aspectRatioName("-1"))
        assertNull(aspectRatioName("abc"))
        assertNull(aspectRatioName(""))
    }

    @Test
    fun `the keys send values 0 to 9 in the sheet's order`() {
        val all = AwolCommands.ASPECT_RATIOS + AwolCommands.ASPECT_RATIOS_ANAMORPHIC
        assertEquals((0..9).map { "%3ASPR $it" }, all.map { it.code })
        assertEquals(listOf("Auto", "4:3", "Zoom", "16:9", "21:9", "32:9"), AwolCommands.ASPECT_RATIOS.map { it.label })
        assertEquals(listOf("16:9", "2.39:1", "1.85:1", "2.0:1"), AwolCommands.ASPECT_RATIOS_ANAMORPHIC.map { it.label })
    }

    @Test
    fun `the home screen locks it`() {
        assertTrue(aspectRatioLocked("30", noSignal))
        assertTrue(aspectRatioLocked("30", signal))
    }

    @Test
    fun `an HDMI input with no signal locks it`() {
        assertTrue(aspectRatioLocked("31", noSignal))
        assertTrue(aspectRatioLocked("33", "0*0p@0Hz"))
        assertTrue(aspectRatioLocked("33", "00p@0Hz 0 255 3 0 0"))
    }

    @Test
    fun `an HDMI input with a real signal leaves it unlocked`() {
        listOf("31", "32", "33").forEach { assertFalse(aspectRatioLocked(it, signal)) }
        assertFalse(aspectRatioLocked("32", "1920*1080i@50Hz 0 1 0 0 0"))
    }

    // Like Gamma (see AdvancedLocks.kt): no reading yet never hides a control that may work.
    @Test
    fun `missing readings lock nothing`() {
        assertFalse(aspectRatioLocked(null, null))
        assertFalse(aspectRatioLocked("32", null))
        assertFalse(aspectRatioLocked(null, signal))
        assertFalse(aspectRatioLocked("32", "garbage"))
    }

    @Test
    fun `either reading alone can lock it`() {
        assertTrue(aspectRatioLocked("30", null))
        assertTrue(aspectRatioLocked(null, noSignal))
    }

    @Test
    fun `ERR3 on an aspect ratio set shows the locked message`() {
        val err3 = AwolResponse.Error("%3", "ASPR", "ERR3", "Command not available")
        assertEquals(ReplyEffect.ShowError(ASPECT_RATIO_LOCKED_MESSAGE), replyEffect(err3, SentKind.SETTING))
        assertEquals("Aspect ratio can only be changed while watching an HDMI source.", ASPECT_RATIO_LOCKED_MESSAGE)
    }

    @Test
    fun `ERR3 on the background query stays silent`() {
        val err3 = AwolResponse.Error("%3", "ASPR", "ERR3", "Command not available")
        assertEquals(ReplyEffect.Forget("ASPR"), replyEffect(err3, SentKind.QUERY))
    }
}
