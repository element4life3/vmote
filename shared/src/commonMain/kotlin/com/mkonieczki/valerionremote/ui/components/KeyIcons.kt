package com.mkonieczki.valerionremote.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

// Line icons for the keys, from the same 24×24 SVG path data as the approved mockups. Drawn
// white; Icon() tints them with the key's content colour. SVG <circle>s are written as two arcs.
private fun strokeIcon(name: String, vararg paths: String): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        paths.forEach { d ->
            addPath(
                pathData = PathParser().parsePathString(d).toNodes(),
                fill = null,
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
    }.build()

object KeyIcons {
    val Power = strokeIcon("Power", "M12 3v8", "M6.3 6.8a8 8 0 1 0 11.4 0")
    val Up = strokeIcon("Up", "M6 15l6-6 6 6")
    val Down = strokeIcon("Down", "M6 9l6 6 6-6")
    val Left = strokeIcon("Left", "M15 6l-6 6 6 6")
    val Right = strokeIcon("Right", "M9 6l6 6-6 6")
    val Return = strokeIcon("Return", "M9 14L4 9l5-5", "M4 9h11a5 5 0 0 1 0 10h-4")
    val Home = strokeIcon("Home", "M4 11l8-7 8 7", "M6 10v10h12V10")
    val Menu = strokeIcon("Menu", "M5 7h14M5 12h14M5 17h14")
    val Settings = strokeIcon(
        "Settings",
        "M4 7h10M18 7h2M4 17h4M12 17h8",
        "M14 7a2 2 0 1 0 4 0a2 2 0 1 0 -4 0",
        "M8 17a2 2 0 1 0 4 0a2 2 0 1 0 -4 0",
    )
    val Plus = strokeIcon("Plus", "M12 6v12M6 12h12")
    val Minus = strokeIcon("Minus", "M6 12h12")
    val Mute = strokeIcon("Mute", "M4 9v6h4l5 4V5L8 9z", "M17 9l4 6M21 9l-4 6")
    val Unmute = strokeIcon("Unmute", "M4 9v6h4l5 4V5L8 9z", "M17 8.5a5 5 0 0 1 0 7")
    val LensShift = strokeIcon("LensShift", "M12 3v18M3 12h18M12 3l-3 3M12 3l3 3M12 21l-3-3M12 21l3-3")
    val Zoom = strokeIcon("Zoom", "M5 11a6 6 0 1 0 12 0a6 6 0 1 0 -12 0", "M20 20l-4.5-4.5M8.5 11h5M11 8.5v5")
    val Focus = strokeIcon("Focus", "M4 8V4h4M16 4h4v4M20 16v4h-4M8 20H4v-4", "M9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0")
    // The projector-off banner's warning variant (WakeFailed/CodeNeeded/CodeWrong): a circled
    // exclamation mark, matching the mockup's reddish "Couldn't wake projector" icon.
    val Warning = strokeIcon("Warning", "M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0", "M12 7v6", "M12 16.5v.5")
    // What's new for 1.13: a foldable opened flat (two halves) and a tablet.
    val Foldable = strokeIcon("Foldable", "M11 5H5a1 1 0 0 0-1 1v12a1 1 0 0 0 1 1h6z", "M13 5h6a1 1 0 0 1 1 1v12a1 1 0 0 1-1 1h-6z")
    // What's new for the help links: a question mark in a circle.
    val Help = strokeIcon("Help", "M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0", "M9.6 9.3a2.5 2.5 0 1 1 3.6 2.4c-.8.4-1.2.9-1.2 1.8", "M12 16.5v.5")
    val Tablet = strokeIcon("Tablet", "M7 3h10a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z", "M11 18h2")
    // The security code sheet's show/hide toggle.
    val Eye = strokeIcon("Eye", "M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7S2 12 2 12z", "M9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0")
    val EyeOff = strokeIcon("EyeOff", "M3 3l18 18", "M10.6 5.1A10.9 10.9 0 0 1 12 5c6.4 0 10 7 10 7a17.6 17.6 0 0 1-3.2 4.2", "M6.6 6.6A17.4 17.4 0 0 0 2 12s3.6 7 10 7a10.4 10.4 0 0 0 5.4-1.6", "M9.9 9.9a3 3 0 0 0 4.2 4.2")
    // The MAC and security code sheets' "where to find it" note.
    val Info = strokeIcon("Info", "M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0", "M12 11v5", "M12 7.5v.5")
    // The MAC sheet's "Scan with camera" key, its "camera not allowed" state, and the "Scanned" note.
    val Camera = strokeIcon("Camera", "M4 8h3l2-3h6l2 3h3v11H4z", "M8.5 13a3.5 3.5 0 1 0 7 0a3.5 3.5 0 1 0 -7 0")
    val CameraOff = strokeIcon("CameraOff", "M4 8h3l2-3h6l2 3h3v11H4z", "M3 3l18 18")
    val Check = strokeIcon("Check", "M5 12l5 5 9-10")
    // The Settings tab.
    val Gear = strokeIcon(
        "Gear",
        "M9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0",
        "M19.4 15a1.7 1.7 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.7 1.7 0 0 0-1.8-.3 1.7 1.7 0 0 0-1 1.5V21a2 2 0 1 1-4 0v-.1a1.7 1.7 0 0 0-1.1-1.5 1.7 1.7 0 0 0-1.8.3l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1a1.7 1.7 0 0 0 .3-1.8 1.7 1.7 0 0 0-1.5-1H3a2 2 0 1 1 0-4h.1a1.7 1.7 0 0 0 1.5-1.1 1.7 1.7 0 0 0-.3-1.8l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.7 1.7 0 0 0 1.8.3H9a1.7 1.7 0 0 0 1-1.5V3a2 2 0 1 1 4 0v.1a1.7 1.7 0 0 0 1 1.5 1.7 1.7 0 0 0 1.8-.3l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1a1.7 1.7 0 0 0-.3 1.8V9a1.7 1.7 0 0 0 1.5 1H21a2 2 0 1 1 0 4h-.1a1.7 1.7 0 0 0-1.5 1z",
    )
}
