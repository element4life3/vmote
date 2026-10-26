package com.mkonieczki.valerionremote.ui

// What's new: a sheet shown once, the first time VMote opens after an update that adds a feature
// worth knowing about. Releases without an entry show nothing; a fresh install shows nothing (all
// of it is new). Its Show me key goes to the feature's place in Settings, where its notes are,
// rather than switching anything on.

/** A box in Settings that Show me scrolls to and highlights. */
enum class SettingsSpot { VolumeKeys }

/** A feature's icon; each phone draws its own (Android: WhatsNewSheet). */
enum class WhatsNewIcon { VolumeKeys }

data class WhatsNewFeature(
    val title: String,
    val body: String,
    val icon: WhatsNewIcon,
    val spot: SettingsSpot,
)

data class WhatsNewRelease(val versionCode: Long, val versionName: String, val features: List<WhatsNewFeature>)

/** Oldest first. Add an entry only for a release with a feature people should hear about. */
val WhatsNewReleases = listOf(
    WhatsNewRelease(
        versionCode = 14,
        versionName = "1.12",
        features = listOf(
            WhatsNewFeature(
                title = "Volume buttons in the background",
                body = "Your phone's volume buttons can now change the projector's volume while you use other apps or the screen is locked. It's off until you turn it on.",
                icon = WhatsNewIcon.VolumeKeys,
                spot = SettingsSpot.VolumeKeys,
            ),
        ),
    ),
)

/**
 * The release to tell about now, or null: the newest entry up to [currentVersion] that's newer than
 * [lastSeen], the version the sheet was last closed on (null if it never was). [freshInstall]:
 * nothing to show. Updating from before What's new existed ([lastSeen] null) shows the newest entry.
 */
fun whatsNewToShow(
    releases: List<WhatsNewRelease>,
    currentVersion: Long,
    lastSeen: Long?,
    freshInstall: Boolean,
): WhatsNewRelease? {
    if (freshInstall) return null
    return releases.lastOrNull { it.versionCode <= currentVersion && it.versionCode > (lastSeen ?: Long.MIN_VALUE) }
}
