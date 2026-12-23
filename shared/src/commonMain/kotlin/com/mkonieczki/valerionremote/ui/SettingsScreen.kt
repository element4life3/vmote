package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import com.mkonieczki.valerionremote.net.AwolCommands
import com.mkonieczki.valerionremote.net.ProjectorAvailability
import com.mkonieczki.valerionremote.ui.components.*
import com.mkonieczki.valerionremote.ui.theme.AppTheme
import com.mkonieczki.valerionremote.ui.theme.VMote
import com.mkonieczki.valerionremote.ui.theme.VMotePalette

// Row padding for the Connection and About boxes in the compact layout (default is 8dp).
private val CompactRowPadding = 5.dp

// Power first, like every other tab: it's how the banner notices standby and how the About box
// knows the projector came on, to ask for its firmware. Then the readings Send feedback's email
// reports (input, signal, picture mode), so they are fresh when it's tapped. All are queries only.
val SettingsQueries = listOf(
    AwolCommands.POWER_QUERY,
    AwolCommands.INPUT_QUERY,
    AwolCommands.SIGNAL_INFO_QUERY,
    AwolCommands.PICTURE_MODE_QUERY,
)

@Composable
fun SettingsScreen(viewModel: ConnectionViewModel, connectedIpAddress: String) {
    PollWhileVisible(viewModel, SettingsQueries)
    val theme by viewModel.appTheme.collectAsState()
    val selected = theme ?: AppTheme.Default
    val settingsSpot by viewModel.settingsSpot.collectAsState()
    // Tablet mode's switch only where it's offered (TabletMode.kt), and Scenes named where it is.
    val tabletModeOffered = tabletModeAvailable(LocalPlatformUi.current.tabletScreenShortestSide())
    val scenesTab = if (isTabletModeShown(viewModel)) "Remote" else "Picture"
    // Neither the theme nor the connection are projector commands: they work while it's off, so
    // nothing here dims (see ConnectionCard's own note).
    CompositionLocalProvider(LocalKeysDimmed provides false) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            if (maxWidth >= WideLayoutMinWidth) {
                Row(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(WidePadding),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    // The projector and the app on the left, the choices about how VMote looks and
                    // behaves on the right: about the same height each, where Connection alone on the
                    // left left half the page empty.
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        ConnectionCard(viewModel, connectedIpAddress)
                        AboutPanel(viewModel, spotlightHelp = settingsSpot == SettingsSpot.Help)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        ThemePanel(selected, viewModel::selectTheme)
                        VolumePresetsPanel(viewModel)
                        LocalPlatformUi.current.PhoneVolumeButtonsPanel(viewModel, spotlight = settingsSpot == SettingsSpot.VolumeKeys)
                        ScenesSettingsPanel(viewModel, tab = scenesTab)
                        if (tabletModeOffered) TabletModePanel(viewModel, spotlight = settingsSpot == SettingsSpot.TabletMode)
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                    // Tighter spacing throughout; the page scrolls to reach About.
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ConnectionCard(viewModel, connectedIpAddress, rowPadding = CompactRowPadding)
                    ThemePanel(selected, viewModel::selectTheme, compact = true)
                    VolumePresetsPanel(viewModel)
                    LocalPlatformUi.current.PhoneVolumeButtonsPanel(viewModel, spotlight = settingsSpot == SettingsSpot.VolumeKeys)
                    ScenesSettingsPanel(viewModel, tab = scenesTab)
                    // A big tablet's narrow split-view window: the switch is still its to change.
                    if (tabletModeOffered) TabletModePanel(viewModel, spotlight = settingsSpot == SettingsSpot.TabletMode)
                    AboutPanel(viewModel, rowPadding = CompactRowPadding, spotlightHelp = settingsSpot == SettingsSpot.Help)
                }
            }
        }
    }
}

// [spotlightHelp]: What's new's Show me sent the user to the Help box (see Spotlight.kt).
@Composable
private fun AboutPanel(viewModel: ConnectionViewModel, rowPadding: Dp = 8.dp, spotlightHelp: Boolean = false) {
    val platform = LocalPlatformUi.current
    val colors = VMote.colors
    val clipboard = LocalClipboard.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val availability by viewModel.availability.collectAsState()
    val firmware by viewModel.firmware.collectAsState()
    val model by viewModel.projectorModel.collectAsState()
    val on = availability == ProjectorAvailability.On
    val readings by viewModel.statusValues.collectAsState()
    val learnedLists by viewModel.learnedPictureLists.collectAsState()
    // Asked once each time the projector becomes On while this tab is on screen (including
    // mid-swipe): the firmware doesn't change, so it is not polled. Off or unreachable, the
    // remembered reading from earlier still shows.
    LaunchedEffect(on) { if (on) viewModel.queryFirmware() }
    val about = platform.aboutThisPhone()
    val version = remember(about) { versionText(about.versionName, about.debug) }

    // Help comes first: it is what someone scrolling down here with a problem is looking for.
    RecessedPanel(
        modifier = Modifier.spotlight(spotlightHelp, viewModel::settingsSpotShown),
        label = "Help",
        highlighted = spotlightHelp,
    ) {
        Text(
            "Can't find, connect to or wake your projector? The help page has the common fixes.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
        )
        // Neither key is a projector command, so neither dims (see SettingsScreen).
        CompositionLocalProvider(LocalKeysDimmed provides false) {
            Row(
                Modifier.padding(bottom = PanelNoteBottomPadding),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextKey(
                    "Open help page",
                    {
                        if (!platform.openWebPage(helpUrl())) {
                            viewModel.showNotice("No browser found")
                        }
                    },
                    Modifier.weight(1f),
                    height = 40.dp,
                )
                TextKey(
                    "Send feedback",
                    {
                        val email = feedbackEmail(
                            version = version,
                            phone = about.phone,
                            androidRelease = about.systemRelease,
                            systemName = about.systemName,
                            projectorModel = model,
                            firmware = firmware?.let(::firmwareText)?.takeIf { it != NO_VALUE },
                            liveReadings = readings.takeIf { on },
                            learnedLists = learnedLists,
                        )
                        // Subject and body ride in the link only (see feedbackMailto): extras as well could
                        // show the text twice in a mail app that reads both.
                        if (!platform.sendEmail(feedbackMailto(email))) {
                            viewModel.showNotice("No email app found. Write to $FEEDBACK_ADDRESS")
                        }
                    },
                    Modifier.weight(1f),
                    height = 40.dp,
                )
            }
        }
    }
    RecessedPanel(label = "About") {
        DisplayRows(
            listOf(
                DisplayItem("VMote version", version),
                DisplayItem(
                    "Projector firmware",
                    firmwareText(firmware),
                    // Only with a reading: the placeholder has nothing to copy, so no gesture at all.
                    onLongPress = firmwareCopyText(firmware)?.let { text ->
                        {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            scope.launch { clipboard.setClipEntry(platform.clipEntry("Projector firmware", text)) }
                            // Android 13+ shows its own "copied" pop-up; older versions show nothing.
                            if (!platform.confirmsCopies) viewModel.showNotice("Copied")
                        }
                    },
                    longPressLabel = "Copy firmware version",
                ),
            ),
            rowPadding = rowPadding,
        )
        // Not a projector command, so it doesn't dim (see SettingsScreen).
        CompositionLocalProvider(LocalKeysDimmed provides false) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextKey(
                    "Privacy policy",
                    {
                        if (!platform.openWebPage(PRIVACY_POLICY_URL)) {
                            viewModel.showNotice("No browser found")
                        }
                    },
                    Modifier.weight(1f),
                    height = 40.dp,
                )
            }
        }
        Text(
            "VMote is an independent app. It is not made, endorsed or supported by Valerion or AWOL Vision.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(bottom = PanelNoteBottomPadding),
        )
    }
}

@Composable
private fun ThemePanel(
    selected: AppTheme,
    onSelect: (AppTheme) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    RecessedPanel(modifier = modifier, label = "Theme") {
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppTheme.entries.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { theme ->
                        ThemeTile(theme, theme == selected, { onSelect(theme) }, Modifier.weight(1f), compact)
                    }
                }
            }
        }
    }
}

// A tile drawn in its own theme's colors (so each previews itself), outlined in the *current*
// theme's accent when selected.
@Composable
private fun ThemeTile(
    theme: AppTheme,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val p = theme.palette
    val current = VMote.colors
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(p.background)
            .focusRing(shape)
            .border(if (selected) 2.dp else 1.dp, if (selected) current.accent else p.outlineVariant, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            // More room above than below: the power key sits high in the art and must stay clear of the border.
            // Compact trims 4dp each side so the tab fits the Fold's cover screen with the projector on.
            .padding(top = if (compact) 10.dp else 14.dp, bottom = if (compact) 6.dp else 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        MiniRemote(p)
        Text(
            theme.label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) current.accent else p.onBackground,
        )
    }
}

// A small copy of the real D-pad and power key, drawn in the tile's own palette. Built from plain
// boxes rather than DPad/RubberKey so nothing inside is clickable or dimmed: the tile is the one target.
// Laid out in dp on a 64dp art box, the proportions of the approved mockup.
@Composable
private fun MiniRemote(p: VMotePalette, modifier: Modifier = Modifier) {
    val discRadius = 25.dp
    val okSize = discRadius * 2 * 0.43f
    // Decorative art: hide it from TalkBack so the "OK" isn't read aloud; the tile's label names the theme.
    Box(modifier.size(64.dp).clearAndSetSemantics {}) {
        // Centered at y=36 rather than 32 to leave the top-left corner for the power key.
        Box(
            Modifier
                .size(discRadius * 2)
                .align(Alignment.TopCenter)
                .offset(y = 11.dp)
                .shadow(3.dp, CircleShape)
                .clip(CircleShape)
                .drawBehind {
                    drawCircle(
                        Brush.radialGradient(
                            listOf(p.keyTop, p.dPadEdge),
                            center = Offset(size.width / 2, size.height / 2 - size.width / 2 * 0.3f),
                            radius = size.width / 2 * 1.4f,
                        )
                    )
                },
        )
        // A 12dp icon draws the 24-unit vectors' 2-unit stroke at about 1dp, the thin line we want;
        // each chevron is centered 18dp from the disc center, which puts its tip near the edge.
        listOf(
            KeyIcons.Up to Pair(0.dp, -18.dp), KeyIcons.Down to Pair(0.dp, 18.dp),
            KeyIcons.Left to Pair(-18.dp, 0.dp), KeyIcons.Right to Pair(18.dp, 0.dp),
        ).forEach { (icon, at) ->
            Icon(
                icon, contentDescription = null, tint = p.accent,
                modifier = Modifier.size(12.dp).align(Alignment.TopCenter).offset(x = at.first, y = 36.dp + at.second - 6.dp),
            )
        }
        Box(
            Modifier
                .size(okSize)
                .align(Alignment.TopCenter)
                .offset(y = 36.dp - okSize / 2)
                .shadow(3.dp, CircleShape)
                .clip(CircleShape)
                .background(Brush.verticalGradient(listOf(p.keyOkTop, p.keyOkBottom)))
                .border(0.8.dp, Color.White.copy(alpha = 0.07f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "OK", color = p.onBackground, fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp, fontSize = 8.sp, lineHeight = 8.sp,
            )
        }
        Box(
            Modifier
                .offset(1.dp, 1.dp)
                .size(14.dp)
                .shadow(3.dp, CircleShape)
                .clip(CircleShape)
                .background(Brush.verticalGradient(listOf(p.powerKeyTop, p.powerKeyBottom))),
            contentAlignment = Alignment.Center,
        ) {
            Icon(KeyIcons.Power, contentDescription = null, tint = p.onAccent, modifier = Modifier.size(9.dp))
        }
    }
}

// "Connected" only means an address was recorded (ProjectorConnection opens its session
// lazily), so this card is where a user can see that nothing has come back and get out.
@Composable
private fun ConnectionCard(
    viewModel: ConnectionViewModel,
    connectedIpAddress: String,
    modifier: Modifier = Modifier,
    rowPadding: Dp = 8.dp,
) {
    val colors = VMote.colors
    val wakeMacAddress by viewModel.wakeMacAddress.collectAsState()
    val securityCodeSaved by viewModel.securityCodeSaved.collectAsState()
    // Not "no readings right now": those also age out, e.g. ten seconds after Standby.
    val hasReplied by viewModel.hasReplied.collectAsState()

    RecessedPanel(modifier = modifier, label = "Connection") {
        Text(
            "Connected to $connectedIpAddress",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = PanelPadding + 1.dp), // Align with MAC address inside DisplayRows
        )
        if (!hasReplied) {
            Text(
                "No reply from the projector yet — check the IP, that it's on the same Wi-Fi, and that AWOL Link is on.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = PanelPadding + 1.dp), // Align with MAC address inside DisplayRows
            )
        }
        DisplayRows(
            listOf(
                DisplayItem("MAC address", wakeMacAddress ?: "Not set"),
                DisplayItem("Security code", if (securityCodeSaved) "Saved" else "None"),
            ),
            rowPadding = rowPadding,
        )
        // Disconnect, the MAC and the security code aren't projector commands — they work while
        // off (design.md), and they are how the MAC and security code get changed, so these keys
        // must not look inactive like the rest of the (genuinely blocked) UI.
        CompositionLocalProvider(LocalKeysDimmed provides false) {
            // One row: a second row of keys was what tipped the cover screen into scrolling.
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextKey(
                    if (wakeMacAddress == null) "Add MAC" else "Change MAC",
                    { viewModel.openMacSettings() },
                    Modifier.weight(1f),
                    height = 40.dp,
                )
                TextKey("Security code", { viewModel.openCodeSettings() }, Modifier.weight(1f), height = 40.dp)
                TextKey("Disconnect", { viewModel.disconnect() }, Modifier.weight(1f), height = 40.dp)
            }
        }
    }
}
