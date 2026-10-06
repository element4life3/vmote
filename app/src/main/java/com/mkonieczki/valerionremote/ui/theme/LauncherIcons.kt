package com.mkonieczki.valerionremote.ui.theme

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import com.mkonieczki.valerionremote.R

// One launcher entry (<activity-alias> in the manifest) per theme, each with that theme's icon;
// exactly one is enabled. Cinema's keeps the activity's old name, .MainActivity, so shortcuts
// made before themes existed still open the app.
object LauncherIcons {
    // Class names resolve against the namespace, not the application ID (which has .debug on dev builds).
    private const val NAMESPACE = "com.mkonieczki.valerionremote"

    fun aliasClass(theme: AppTheme): String =
        if (theme == AppTheme.Cinema) "$NAMESPACE.MainActivity" else "$NAMESPACE.Launcher${theme.name}"

    // DEFAULT means "as the manifest says": only Cinema's entry starts enabled.
    fun isEnabled(setting: Int, theme: AppTheme): Boolean = when (setting) {
        PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
        PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> theme == AppTheme.Cinema
        else -> false
    }

    // Enable the target first, then disable the rest, so the app is never left with no launcher entry.
    fun updates(target: AppTheme, enabled: Set<AppTheme>): List<Pair<AppTheme, Boolean>> {
        if (enabled == setOf(target)) return emptyList()
        val on = if (target in enabled) emptyList() else listOf(target to true)
        return on + AppTheme.entries.filter { it != target && it in enabled }.map { it to false }
    }

    // Folding/unfolding is a configuration change that also stops the activity: swapping then
    // could close the app mid-use. And before the saved theme is read there's nothing to apply.
    fun shouldSwapIcons(isChangingConfigurations: Boolean, theme: AppTheme?): Boolean =
        !isChangingConfigurations && theme != null

    fun apply(context: Context, theme: AppTheme) {
        val pm = context.packageManager
        fun component(t: AppTheme) = ComponentName(context.packageName, aliasClass(t))
        val enabled = AppTheme.entries.filter { isEnabled(pm.getComponentEnabledSetting(component(it)), it) }.toSet()
        updates(theme, enabled).forEach { (t, on) ->
            pm.setComponentEnabledSetting(
                component(t),
                if (on) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP,
            )
        }
    }

    // The projector artwork in the theme's colors, also drawn in-app (DiscoveryParts' ProjectorGlyph).
    @DrawableRes
    fun foreground(theme: AppTheme): Int = when (theme) {
        AppTheme.Cinema -> R.drawable.ic_launcher_foreground
        AppTheme.Midnight -> R.drawable.ic_launcher_foreground_midnight
        AppTheme.Forest -> R.drawable.ic_launcher_foreground_forest
        AppTheme.Crimson -> R.drawable.ic_launcher_foreground_crimson
        AppTheme.Violet -> R.drawable.ic_launcher_foreground_violet
        AppTheme.Slate -> R.drawable.ic_launcher_foreground_slate
    }
}
