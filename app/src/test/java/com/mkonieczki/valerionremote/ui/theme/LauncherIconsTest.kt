package com.mkonieczki.valerionremote.ui.theme

import android.content.pm.PackageManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherIconsTest {

    @Test
    fun `cinema keeps the old launcher name so existing home-screen shortcuts still work`() {
        assertEquals("com.mkonieczki.valerionremote.MainActivity", LauncherIcons.aliasClass(AppTheme.Cinema))
    }

    @Test
    fun `the other themes each have their own launcher entry`() {
        assertEquals("com.mkonieczki.valerionremote.LauncherMidnight", LauncherIcons.aliasClass(AppTheme.Midnight))
        assertEquals("com.mkonieczki.valerionremote.LauncherSlate", LauncherIcons.aliasClass(AppTheme.Slate))
        assertEquals(AppTheme.entries.size, AppTheme.entries.map(LauncherIcons::aliasClass).toSet().size)
    }

    @Test
    fun `untouched entries follow the manifest - only cinema on`() {
        assertTrue(LauncherIcons.isEnabled(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, AppTheme.Cinema))
        assertFalse(LauncherIcons.isEnabled(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, AppTheme.Forest))
        assertTrue(LauncherIcons.isEnabled(PackageManager.COMPONENT_ENABLED_STATE_ENABLED, AppTheme.Forest))
        assertFalse(LauncherIcons.isEnabled(PackageManager.COMPONENT_ENABLED_STATE_DISABLED, AppTheme.Cinema))
    }

    @Test
    fun `nothing to do when the right icon is already the only one`() {
        assertEquals(emptyList<Pair<AppTheme, Boolean>>(), LauncherIcons.updates(AppTheme.Forest, setOf(AppTheme.Forest)))
    }

    @Test
    fun `the new icon is switched on before the old one goes, so there's always a launcher entry`() {
        assertEquals(
            listOf(AppTheme.Violet to true, AppTheme.Cinema to false),
            LauncherIcons.updates(AppTheme.Violet, setOf(AppTheme.Cinema)),
        )
    }

    @Test
    fun `stray extra entries are switched off too`() {
        assertEquals(
            listOf(AppTheme.Forest to false, AppTheme.Slate to false),
            LauncherIcons.updates(AppTheme.Cinema, setOf(AppTheme.Cinema, AppTheme.Forest, AppTheme.Slate)),
        )
    }

    @Test
    fun `folding or unfolding never swaps the icon`() {
        assertFalse(LauncherIcons.shouldSwapIcons(isChangingConfigurations = true, theme = AppTheme.Forest))
    }

    @Test
    fun `leaving before the saved theme is read changes nothing`() {
        assertFalse(LauncherIcons.shouldSwapIcons(isChangingConfigurations = false, theme = null))
    }

    @Test
    fun `leaving the app swaps the icon`() {
        assertTrue(LauncherIcons.shouldSwapIcons(isChangingConfigurations = false, theme = AppTheme.Forest))
    }
}
