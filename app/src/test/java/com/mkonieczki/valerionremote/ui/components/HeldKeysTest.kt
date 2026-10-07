package com.mkonieczki.valerionremote.ui.components

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HeldKeysTest {
    @Test
    fun `nothing held at first`() {
        assertFalse(HeldKeys().any)
    }

    @Test
    fun `held from press until let go`() {
        val keys = HeldKeys()
        val up = Any()
        keys.hold(up)
        assertTrue(keys.any)
        keys.letGo(up)
        assertFalse(keys.any)
    }

    @Test
    fun `stays held until every held key is let go`() {
        val keys = HeldKeys()
        val up = Any()
        val volume = Any()
        keys.hold(up)
        keys.hold(volume)
        keys.letGo(up)
        assertTrue(keys.any)
        keys.letGo(volume)
        assertFalse(keys.any)
    }

    @Test
    fun `letting go twice (release, then dispose) or of a key never held is harmless`() {
        val keys = HeldKeys()
        val up = Any()
        keys.hold(up)
        keys.hold(up)
        keys.letGo(up)
        assertFalse(keys.any)
        keys.letGo(up)
        keys.letGo(Any())
        assertFalse(keys.any)
        keys.hold(up)
        assertTrue(keys.any)
    }
}
