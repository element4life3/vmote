package com.mkonieczki.valerionremote.ui

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.WindowManager
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import android.view.ViewConfiguration
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import com.mkonieczki.valerionremote.ui.components.KeyIcons
import androidx.compose.ui.res.painterResource
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.mkonieczki.valerionremote.R
import com.mkonieczki.valerionremote.net.ScannedLine
import com.mkonieczki.valerionremote.ui.theme.AppTheme
import com.mkonieczki.valerionremote.ui.theme.LauncherIcons
import androidx.activity.compose.BackHandler as ActivityBackHandler

/** The shared screens' Android parts (see PlatformUi). [context] is the activity, for starting other apps. */
class AndroidPlatformUi(private val context: Context) : PlatformUi {

    /**
     * False when the system's "Remove animations" accessibility setting is on. That setting drives
     * ANIMATOR_DURATION_SCALE to 0 (also TRANSITION_ and WINDOW_ANIMATION_SCALE, but this app has no
     * transitions/window animations of its own to skip), so a decorative loop like the Remote tab's
     * pulsing Power key can render statically instead of animating regardless. Read once per
     * composition rather than observed, like the rest of the app's layout constants.
     */
    @Composable
    override fun animationsEnabled(): Boolean {
        val context = LocalContext.current
        return remember {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f
        }
    }

    override val tapTimeoutMs = ViewConfiguration.getTapTimeout().toLong()

    @Composable
    override fun BackHandler(enabled: Boolean, onBack: () -> Unit) = ActivityBackHandler(enabled, onBack)

    @Composable
    override fun appIcon(theme: AppTheme): Painter = painterResource(LauncherIcons.foreground(theme))

    @Composable
    override fun whatsNewIcon(icon: WhatsNewIcon): Painter = when (icon) {
        WhatsNewIcon.VolumeKeys -> painterResource(R.drawable.ic_volume_keys)
        // Line drawings, like the keys' icons (KeyIcons).
        WhatsNewIcon.Foldable -> rememberVectorPainter(KeyIcons.Foldable)
        WhatsNewIcon.Tablet -> rememberVectorPainter(KeyIcons.Tablet)
        WhatsNewIcon.Help -> rememberVectorPainter(KeyIcons.Help)
    }

    @Composable
    override fun rememberCameraAccess(onRequestResult: (granted: Boolean, canAskAgain: Boolean) -> Unit): CameraAccess {
        val context = LocalContext.current
        val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            // After a refusal Android says whether it would still show its dialog.
            val canAsk = !granted && context.findActivity()
                ?.let { ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.CAMERA) } == true
            onRequestResult(granted, canAsk)
        }
        return remember(context, launcher) {
            object : CameraAccess {
                override val available = context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)

                override fun granted() =
                    ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

                override fun request() = launcher.launch(Manifest.permission.CAMERA)

                override fun openSettings() = context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        }
    }

    @Composable
    override fun MacScanCamera(onLines: (List<ScannedLine>) -> Unit, onReaderUnavailable: () -> Unit, modifier: Modifier) =
        com.mkonieczki.valerionremote.ui.MacScanCamera(onLines, onReaderUnavailable, modifier)

    // A device with no hinge (foldables report one: the Fold, the Pixel Fold) whose whole screen is
    // at least 600dp across its shortest side, Android's own line for a tablet. The screen, not
    // VMote's window, which split screen can shrink.
    @Composable
    override fun tabletScreenShortestSide(): Dp? {
        val context = LocalContext.current
        return remember(context) {
            val hinge = hasHinge(context)
            val windowManager = context.getSystemService(WindowManager::class.java)
            val (width, height) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                windowManager.maximumWindowMetrics.bounds.let { it.width() to it.height() }
            } else {
                @Suppress("DEPRECATION")
                DisplayMetrics().also { windowManager.defaultDisplay.getRealMetrics(it) }.let { it.widthPixels to it.heightPixels }
            }
            val shortest = (minOf(width, height) / context.resources.displayMetrics.density).dp
            if (hinge || shortest < 600.dp) null else shortest
        }
    }

    @Composable
    override fun isFoldable(): Boolean {
        val context = LocalContext.current
        return remember(context) { hasHinge(context) }
    }

    @Composable
    override fun PhoneVolumeButtonsPanel(viewModel: ConnectionViewModel, spotlight: Boolean) =
        VolumeKeysPanel(viewModel, spotlight = spotlight)

    @Composable
    override fun aboutThisPhone(): AboutThisPhone {
        val context = LocalContext.current
        return remember(context) {
            AboutThisPhone(
                versionName = appVersionName(context),
                debug = context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0,
                phone = "${Build.MANUFACTURER} ${Build.MODEL}",
                systemName = "Android",
                systemRelease = Build.VERSION.RELEASE,
            )
        }
    }

    override fun clipEntry(label: String, text: String) = ClipEntry(ClipData.newPlainText(label, text))

    // Android 13+ shows its own "copied" pop-up; older versions show nothing.
    override val confirmsCopies = Build.VERSION.SDK_INT >= 33

    // Subject and body ride in the link only (see feedbackMailto): extras as well could show the
    // text twice in a mail app that reads both.
    override fun sendEmail(mailto: String) = tryStart(Intent(Intent.ACTION_SENDTO, Uri.parse(mailto)))

    override fun openWebPage(url: String) = tryStart(Intent(Intent.ACTION_VIEW, Uri.parse(url)))

    /** False when nothing on the phone handles [intent]. */
    private fun tryStart(intent: Intent): Boolean = try {
        context.startActivity(intent)
        true
    } catch (e: ActivityNotFoundException) {
        false
    }
}

// The installed app's own versionName, so it can't drift from build.gradle.kts.
private fun appVersionName(context: Context): String? = try {
    context.packageManager.getPackageInfo(context.packageName, 0).versionName
} catch (e: Exception) {
    null
}

internal tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

// A hinge sensor is what makes a foldable (the Fold, the Pixel Fold); Android 11 added the feature.
private fun hasHinge(context: Context): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_SENSOR_HINGE_ANGLE)
