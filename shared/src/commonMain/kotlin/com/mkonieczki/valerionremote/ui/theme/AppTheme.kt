package com.mkonieczki.valerionremote.ui.theme

// The themes in the order Settings offers them. An entry's name is what's saved (ProjectorPrefs,
// key "app_theme") and part of its launcher alias's name (LauncherIcons): never rename one.
enum class AppTheme(val label: String, val palette: VMotePalette) {
    Cinema("Cinema", CinemaPalette),
    Midnight("Midnight", MidnightPalette),
    Forest("Forest", ForestPalette),
    Crimson("Crimson", CrimsonPalette),
    Violet("Violet", VioletPalette),
    Slate("Slate", SlatePalette);

    companion object {
        val Default = Cinema

        // Nothing saved, or a name from a newer version this one doesn't know: today's look.
        fun fromStored(name: String?): AppTheme = entries.firstOrNull { it.name == name } ?: Default
    }
}
