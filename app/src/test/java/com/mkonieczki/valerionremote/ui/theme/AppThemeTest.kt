package com.mkonieczki.valerionremote.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

class AppThemeTest {

    @Test
    fun `themes are offered in the user's order`() {
        assertEquals(
            listOf("Cinema", "Midnight", "Forest", "Crimson", "Violet", "Slate"),
            AppTheme.entries.map { it.label },
        )
    }

    @Test
    fun `cinema is the default`() {
        assertEquals(AppTheme.Cinema, AppTheme.Default)
    }

    @Test
    fun `a stored name gives its theme`() {
        AppTheme.entries.forEach { assertEquals(it, AppTheme.fromStored(it.name)) }
    }

    @Test
    fun `nothing stored, or a name this version doesn't know, gives cinema`() {
        assertEquals(AppTheme.Cinema, AppTheme.fromStored(null))
        assertEquals(AppTheme.Cinema, AppTheme.fromStored(""))
        assertEquals(AppTheme.Cinema, AppTheme.fromStored("Aurora"))
        assertEquals(AppTheme.Cinema, AppTheme.fromStored("forest"))
    }

    @Test
    fun `cinema keeps today's colors exactly`() {
        val p = AppTheme.Cinema.palette
        assertEquals(Color(0xFFF08A3E), p.accent)
        assertEquals(Color(0xFF1C0F05), p.onAccent)
        assertEquals(Color(0xFF4A2A12), p.accentContainer)
        assertEquals(Color(0xFFFFDCC4), p.onAccentContainer)
        assertEquals(Color(0xFFF3B88A), p.secondary)
        assertEquals(Color(0xFF3A1E08), p.onSecondary)
        assertEquals(Color(0xFF3A2A1D), p.secondaryContainer)
        assertEquals(Color(0xFFFBE0CC), p.onSecondaryContainer)
        assertEquals(Color(0xFF0D0D10), p.background)
        assertEquals(Color(0xFFF3EFE9), p.onBackground)
        assertEquals(Color(0xFF2A221C), p.surfaceVariant)
        assertEquals(Color(0xFFB9B2A8), p.onSurfaceVariant)
        assertEquals(Color(0xFF6B5D52), p.outline)
        assertEquals(Color(0xFF3A2A1D), p.outlineVariant)
        assertEquals(Color(0xFF09090B), p.containerLowest)
        assertEquals(Color(0xFF16120F), p.containerLow)
        assertEquals(Color(0xFF1C1612), p.container)
        assertEquals(Color(0xFF241C16), p.containerHigh)
        assertEquals(Color(0xFF2E241C), p.containerHighest)
        assertEquals(Color(0xFF2C1D12), p.glowCenter)
        assertEquals(Color(0xFF2A221C), p.keyTop)
        assertEquals(Color(0xFF1A1510), p.keyBottom)
        assertEquals(Color(0xFF2E251E), p.keyOkTop)
        assertEquals(Color(0xFF1B1611), p.keyOkBottom)
        assertEquals(Color(0xFFF59A55), p.powerKeyTop)
        assertEquals(Color(0xFFD9702A), p.powerKeyBottom)
        assertEquals(Color(0xFF15110D), p.dPadEdge)
        assertEquals(Color(0xFF0A0A0C), p.recessWell)
        assertEquals(Color(0xFF2A1C12), p.bannerAmberTop)
        assertEquals(Color(0xFF1F150E), p.bannerAmberBottom)
    }

    @Test
    fun `the mockup's anchor colors are used for each theme`() {
        fun check(t: AppTheme, accent: Long, powerTop: Long, powerBottom: Long, keyTop: Long, keyBottom: Long, bg: Long, nav: Long) {
            val p = t.palette
            assertEquals(Color(accent), p.accent)
            assertEquals(Color(powerTop), p.powerKeyTop)
            assertEquals(Color(powerBottom), p.powerKeyBottom)
            assertEquals(Color(keyTop), p.keyTop)
            assertEquals(Color(keyBottom), p.keyBottom)
            assertEquals(Color(bg), p.background)
            assertEquals(Color(nav), p.container)
        }
        check(AppTheme.Midnight, 0xFF4FA3F7, 0xFF6CB5FA, 0xFF2F7FD6, 0xFF1C2533, 0xFF121821, 0xFF0A0D12, 0xFF121821)
        check(AppTheme.Forest, 0xFF5CC98A, 0xFF78D7A0, 0xFF36A367, 0xFF1D2A21, 0xFF131C16, 0xFF0A0F0C, 0xFF131C16)
        check(AppTheme.Crimson, 0xFFF0525A, 0xFFF4737A, 0xFFC8323B, 0xFF2E1C1E, 0xFF1E1213, 0xFF100A0B, 0xFF1E1213)
        check(AppTheme.Violet, 0xFFA97CF5, 0xFFBC97F8, 0xFF8352DA, 0xFF271F33, 0xFF191422, 0xFF0E0B12, 0xFF191422)
        check(AppTheme.Slate, 0xFFC9CDD4, 0xFFD9DCE1, 0xFF9DA2AA, 0xFF26282C, 0xFF18191C, 0xFF0E0F11, 0xFF18191C)
    }

    @Test
    fun `every theme has its own accent`() {
        assertEquals(AppTheme.entries.size, AppTheme.entries.map { it.palette.accent }.toSet().size)
    }
}
