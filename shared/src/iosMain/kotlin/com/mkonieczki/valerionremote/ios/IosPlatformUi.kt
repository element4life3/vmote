@file:OptIn(ExperimentalComposeUiApi::class, ExperimentalNativeApi::class, ExperimentalForeignApi::class, ExperimentalResourceApi::class)

package com.mkonieczki.valerionremote.ios

import com.mkonieczki.valerionremote.ui.components.KeyIcons
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.ClipEntry
import com.mkonieczki.valerionremote.net.ScannedLine
import com.mkonieczki.valerionremote.ui.AboutThisPhone
import com.mkonieczki.valerionremote.ui.CameraAccess
import com.mkonieczki.valerionremote.ui.ConnectionViewModel
import com.mkonieczki.valerionremote.ui.PlatformUi
import com.mkonieczki.valerionremote.ui.WhatsNewIcon
import com.mkonieczki.valerionremote.ui.theme.AppTheme
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.toKString
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalDensity
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.decodeToImageVector
import platform.Foundation.NSBundle
import platform.Foundation.NSURL
import platform.UIKit.UIAccessibilityIsReduceMotionEnabled
import platform.UIKit.UIApplication
import platform.UIKit.UIDevice
import platform.UIKit.UIScreen
import platform.UIKit.UIUserInterfaceIdiomPad
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.cinterop.useContents
import platform.posix.uname
import platform.posix.utsname
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlin.experimental.ExperimentalNativeApi

/** The shared screens' iPhone parts (see PlatformUi). */
class IosPlatformUi : PlatformUi {
    @Composable
    override fun animationsEnabled(): Boolean = remember { !UIAccessibilityIsReduceMotionEnabled() }

    // What Android's ViewConfiguration gives; UIKit has no such setting.
    override val tapTimeoutMs = 100L

    // iPhones have no Back button; each sheet has its own keys to leave it.
    @Composable
    override fun BackHandler(enabled: Boolean, onBack: () -> Unit) = Unit

    @Composable
    override fun appIcon(theme: AppTheme): Painter = vectorPainter(
        when (theme) {
            AppTheme.Cinema -> icLauncherForegroundXml
            AppTheme.Midnight -> icLauncherForegroundMidnightXml
            AppTheme.Forest -> icLauncherForegroundForestXml
            AppTheme.Crimson -> icLauncherForegroundCrimsonXml
            AppTheme.Violet -> icLauncherForegroundVioletXml
            AppTheme.Slate -> icLauncherForegroundSlateXml
        },
    )

    @Composable
    override fun whatsNewIcon(icon: WhatsNewIcon): Painter = when (icon) {
        WhatsNewIcon.VolumeKeys -> vectorPainter(icVolumeKeysXml)
        // Line drawings, like the keys' icons (KeyIcons).
        WhatsNewIcon.Foldable -> rememberVectorPainter(KeyIcons.Foldable)
        WhatsNewIcon.Tablet -> rememberVectorPainter(KeyIcons.Tablet)
        WhatsNewIcon.Help -> rememberVectorPainter(KeyIcons.Help)
    }

    // An Android vector drawable file (IosIcons.kt), drawn like painterResource draws it there.
    @Composable
    private fun vectorPainter(xml: String): Painter {
        val density = LocalDensity.current
        val vector = remember(xml, density) { xml.encodeToByteArray().decodeToImageVector(density) }
        return rememberVectorPainter(vector)
    }

    @Composable
    override fun rememberCameraAccess(onRequestResult: (granted: Boolean, canAskAgain: Boolean) -> Unit): CameraAccess =
        rememberIosCameraAccess(onRequestResult)

    @Composable
    override fun MacScanCamera(onLines: (List<ScannedLine>) -> Unit, onReaderUnavailable: () -> Unit, modifier: Modifier) =
        IosMacScanCamera(onLines, onReaderUnavailable, modifier)

    // iOS doesn't let an app take the volume buttons, in the background or otherwise.
    @Composable
    override fun PhoneVolumeButtonsPanel(viewModel: ConnectionViewModel, spotlight: Boolean) = Unit

    @Composable
    override fun aboutThisPhone(): AboutThisPhone = remember {
        AboutThisPhone(
            versionName = NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleShortVersionString") as? String,
            debug = Platform.isDebugBinary,
            phone = "Apple ${appleModelName(machineName())}",
            systemName = "iOS",
            systemRelease = UIDevice.currentDevice.systemVersion,
        )
    }

    override fun clipEntry(label: String, text: String): ClipEntry = ClipEntry.withPlainText(text)

    override val confirmsCopies = false

    // iOS 27.1 puts tab bars upright below the clock on the iPhone Duo's outer screen (2026-10-27).
    override val tabsInSideColumn = true

    // No foldable iPhone shows What's new yet: VMote for iPhone isn't out, and a fresh install
    // shows nothing. The iPhone Duo would need its own check here before an update that tells it.
    @Composable
    override fun isFoldable(): Boolean = false

    // Every iPad, by its screen (not VMote's window, which split view can shrink): the mini is
    // 744 points across, the 11-inch iPads 834. The iPhone Duo is an iPhone, so never.
    @Composable
    override fun tabletScreenShortestSide(): Dp? = remember {
        if (UIDevice.currentDevice.userInterfaceIdiom != UIUserInterfaceIdiomPad) null
        else UIScreen.mainScreen.bounds.useContents { minOf(size.width, size.height) }.dp
    }

    override fun sendEmail(mailto: String): Boolean = open(mailto)

    override fun openWebPage(url: String): Boolean = open(url)

    private fun open(link: String): Boolean {
        val url = NSURL.URLWithString(link) ?: return false
        val app = UIApplication.sharedApplication
        if (!app.canOpenURL(url)) return false
        app.openURL(url, options = emptyMap<Any?, Any>(), completionHandler = null)
        return true
    }
}

// "iPhone15,2": the model identifier, which says which iPhone it is ("iPhone" alone wouldn't).
private fun machineName(): String = memScoped {
    val info = alloc<utsname>()
    uname(info.ptr)
    info.machine.toKString()
}
