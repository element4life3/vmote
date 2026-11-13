package com.mkonieczki.valerionremote.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.ClipEntry
import com.mkonieczki.valerionremote.net.ScannedLine
import com.mkonieczki.valerionremote.ui.theme.AppTheme

/**
 * What the shared screens need from the phone they run on: its camera, permissions, back gesture,
 * other apps, clipboard, images and settings. Android: AndroidPlatformUi. Provided at the root
 * with [LocalPlatformUi].
 */
interface PlatformUi {
    /** False when the phone's "remove animations" setting is on: decorative loops then stay still. */
    @Composable
    fun animationsEnabled(): Boolean

    /** How long a press waits inside a scrollable before it counts as a press (Android: 100 ms). */
    val tapTimeoutMs: Long

    /** Handles Back (gesture or button) while [enabled]. Inside a sheet, it must be called inside it. */
    @Composable
    fun BackHandler(enabled: Boolean, onBack: () -> Unit)

    /** The app icon's foreground in [theme], for the setup screen's header. */
    @Composable
    fun appIcon(theme: AppTheme): Painter

    /** A What's new feature's icon. */
    @Composable
    fun whatsNewIcon(icon: WhatsNewIcon): Painter

    /**
     * The camera for MAC scanning. [onRequestResult] gets the answer to [CameraAccess.request]:
     * granted, and if not, whether asking again would still show the system's dialog.
     */
    @Composable
    fun rememberCameraAccess(onRequestResult: (granted: Boolean, canAskAgain: Boolean) -> Unit): CameraAccess

    /**
     * The back camera's picture, with every frame's text handed to [onLines] (on the main thread).
     * [onReaderUnavailable] when the text reader or the camera isn't there.
     */
    @Composable
    fun MacScanCamera(onLines: (List<ScannedLine>) -> Unit, onReaderUnavailable: () -> Unit, modifier: Modifier)

    /** Settings' Device volume buttons box, on phones that have the feature; nothing elsewhere. */
    @Composable
    fun PhoneVolumeButtonsPanel(viewModel: ConnectionViewModel, spotlight: Boolean)

    /** This install, the phone and its system, for Settings' About box and the feedback email. */
    @Composable
    fun aboutThisPhone(): AboutThisPhone

    /** What the clipboard gets for [text], under [label]. */
    fun clipEntry(label: String, text: String): ClipEntry

    /** True where the system confirms a copy itself (Android 13+), so VMote shouldn't too. */
    val confirmsCopies: Boolean

    /**
     * True where, on a screen with a status column down one side (the iPhone Duo's outer screen),
     * the tabs stand in that column, as Apple's own tab bars do there, instead of along the bottom.
     */
    val tabsInSideColumn: Boolean get() = false

    /**
     * The whole screen's shortest side when this device is a tablet, else null: an iPad, or an
     * Android device with no hinge and a tablet-sized screen. Phones and foldables are null,
     * whatever their screen size. See TabletMode.kt.
     */
    @Composable
    fun tabletScreenShortestSide(): Dp?

    /** True on a foldable (a device with a hinge), folded or not. For What's new (DeviceKind). */
    @Composable
    fun isFoldable(): Boolean

    /** Opens the mail app on [mailto]; false if there's none. */
    fun sendEmail(mailto: String): Boolean

    /** Opens [url] in the browser; false if there's none. */
    fun openWebPage(url: String): Boolean
}

/** [versionName] null if unreadable; [debug] for a development build; [systemName] "Android" or "iOS". */
data class AboutThisPhone(
    val versionName: String?,
    val debug: Boolean,
    val phone: String,
    val systemName: String,
    val systemRelease: String,
)

/** See [PlatformUi.rememberCameraAccess]. */
interface CameraAccess {
    /** Whether the phone has a camera at all. */
    val available: Boolean

    /** Whether VMote may use it now. */
    fun granted(): Boolean

    /** Asks for it; the answer goes to rememberCameraAccess's callback. */
    fun request()

    /** Opens VMote's page in the system settings, where a refused permission can be granted. */
    fun openSettings()
}

val LocalPlatformUi = staticCompositionLocalOf<PlatformUi> { error("No PlatformUi provided") }
