package com.mkonieczki.valerionremote.ui

import androidx.compose.ui.unit.Dp

// What's new: a sheet shown once, the first time VMote opens after an update that adds a feature
// worth knowing about. Releases without an entry show nothing; a fresh install shows nothing (all
// of it is new). Its Show me key goes to the feature's place in Settings, where its notes are,
// rather than switching anything on. A feature can be for some devices only (a layout a phone
// never shows); a device with nothing in a release sees nothing for it.

/** A box in Settings that Show me scrolls to and highlights. */
enum class SettingsSpot { VolumeKeys, TabletMode, Help }

/** A feature's icon; each phone draws its own (Android: AndroidPlatformUi). */
enum class WhatsNewIcon { VolumeKeys, Foldable, Tablet, Help }

/** What kind of device VMote is on, for which features to tell about. [Tablet]: one that offers Tablet mode. */
enum class DeviceKind { Phone, Foldable, Tablet }

/** [foldable]: the device has a hinge. A tablet too small for Tablet mode counts as a phone. */
fun deviceKind(foldable: Boolean, tabletShortestSide: Dp?): DeviceKind = when {
    foldable -> DeviceKind.Foldable
    tabletModeAvailable(tabletShortestSide) -> DeviceKind.Tablet
    else -> DeviceKind.Phone
}

/** [spot]: where Show me goes, or null for a feature with no setting. [devices]: who it's for. */
data class WhatsNewFeature(
    val title: String,
    val body: String,
    val icon: WhatsNewIcon,
    val spot: SettingsSpot?,
    val devices: Set<DeviceKind> = DeviceKind.entries.toSet(),
)

data class WhatsNewRelease(val versionCode: Long, val versionName: String, val features: List<WhatsNewFeature>) {
    /** Where Show me goes: the first feature with a place in Settings. Null: the sheet has no Show me. */
    val showMeSpot: SettingsSpot? get() = features.firstNotNullOfOrNull { it.spot }
}

// Told on both stores, each under its own version (WhatsNewReleases, IosWhatsNewReleases).
private val HelpLinksFeature = WhatsNewFeature(
    title = "Help when you're stuck",
    body = "Settings has a new Help section with fixes for common problems. If VMote can't connect, tap the ? next to the message for help with that problem.",
    icon = WhatsNewIcon.Help,
    spot = SettingsSpot.Help,
)

/**
 * Android's releases, by Play version code. Oldest first. Add an entry only for a release with a
 * feature people should hear about; one that ships on iPhone too also goes in [IosWhatsNewReleases].
 */
val WhatsNewReleases = listOf(
    WhatsNewRelease(
        versionCode = 14,
        versionName = "1.12",
        features = listOf(
            WhatsNewFeature(
                title = "Volume buttons in the background",
                body = "Your device's volume buttons can now change the projector's volume while you use other apps or the screen is locked. It's off until you turn it on.",
                icon = WhatsNewIcon.VolumeKeys,
                spot = SettingsSpot.VolumeKeys,
            ),
        ),
    ),
    // The bigger-screen layouts (user 2026-10-28): told only where they show.
    WhatsNewRelease(
        versionCode = 15,
        versionName = "1.13",
        features = listOf(
            WhatsNewFeature(
                title = "More on the big screen",
                body = "Unfold your phone and the Remote tab now shows Picture mode, Black level and Scenes next to the remote, plus what's playing, like HDR10 and Dolby Atmos.",
                icon = WhatsNewIcon.Foldable,
                spot = null,
                devices = setOf(DeviceKind.Foldable),
            ),
            WhatsNewFeature(
                title = "Tablet mode",
                body = "Remote, Picture and Advanced now share one screen on your tablet. You can turn it off in Settings.",
                icon = WhatsNewIcon.Tablet,
                spot = SettingsSpot.TabletMode,
                devices = setOf(DeviceKind.Tablet),
            ),
        ),
    ),
    WhatsNewRelease(versionCode = 22, versionName = "1.20", features = listOf(HelpLinksFeature)),
)

/**
 * The iPhone and iPad app's releases, by build number (CFBundleVersion): its versions count
 * separately from Android's, and it never had the Android-only features above. Oldest first.
 */
val IosWhatsNewReleases = listOf(
    WhatsNewRelease(versionCode = 4, versionName = "1.0.3", features = listOf(HelpLinksFeature)),
)

/** The list for this install's store. */
fun whatsNewReleasesFor(install: AppInstall): List<WhatsNewRelease> =
    if (install.ios) IosWhatsNewReleases else WhatsNewReleases

/**
 * The release to tell about now, or null: the newest entry up to [currentVersion] that's newer than
 * [lastSeen], the version the sheet was last closed on (null if it never was), with only the
 * features for [device]; an entry with none for it doesn't count. [freshInstall]: nothing to show.
 * Updating from before What's new existed ([lastSeen] null) shows the newest entry.
 */
fun whatsNewToShow(
    releases: List<WhatsNewRelease>,
    currentVersion: Long,
    lastSeen: Long?,
    freshInstall: Boolean,
    device: DeviceKind = DeviceKind.Phone,
): WhatsNewRelease? {
    if (freshInstall) return null
    return releases
        .filter { it.versionCode <= currentVersion && it.versionCode > (lastSeen ?: Long.MIN_VALUE) }
        .map { release -> release.copy(features = release.features.filter { device in it.devices }) }
        .lastOrNull { it.features.isNotEmpty() }
}
