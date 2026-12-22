package com.mkonieczki.valerionremote.ui

import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.Key
import com.mkonieczki.valerionremote.ui.components.focusRing
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.mkonieczki.valerionremote.net.CodeProblem
import com.mkonieczki.valerionremote.net.MacReading
import com.mkonieczki.valerionremote.net.MacScanStabilizer
import com.mkonieczki.valerionremote.net.WakeOnLan
import com.mkonieczki.valerionremote.net.readMac
import com.mkonieczki.valerionremote.net.sanitizeSecurityCode
import com.mkonieczki.valerionremote.ui.components.KeyIcons
import com.mkonieczki.valerionremote.ui.components.KeyTone
import com.mkonieczki.valerionremote.ui.components.PanelLabel
import com.mkonieczki.valerionremote.ui.components.RecessedTextField
import com.mkonieczki.valerionremote.ui.components.RubberKey
import com.mkonieczki.valerionremote.ui.theme.VMote
import kotlinx.coroutines.delay

/** The MAC sheet's wording for why it's open. */
data class MacSheetCopy(val title: String, val body: String, val dismissLabel: String, val saveLabel: String)

fun macSheetCopy(reason: MacPromptReason): MacSheetCopy = when (reason) {
    MacPromptReason.FIRST_CONNECTION -> MacSheetCopy(
        title = "Turn it on from VMote",
        body = "To wake the projector from standby, VMote needs its MAC address. You only do this once.",
        dismissLabel = "Not now",
        saveLabel = "Save",
    )
    MacPromptReason.POWER -> MacSheetCopy(
        title = "Add the MAC address to turn it on",
        body = "The projector is in standby, so VMote wakes it using its MAC address.",
        dismissLabel = "Cancel",
        saveLabel = "Save and turn on",
    )
    MacPromptReason.SETTINGS -> MacSheetCopy(
        title = "MAC address",
        body = "Power On wakes the projector from standby using its MAC address.",
        dismissLabel = "Cancel",
        saveLabel = "Save",
    )
}

private const val MAC_LOCATION = "All Settings → System → About → Status"
// AWOL support (2026-09-29): the Max wakes by Wake-on-Wi-Fi, not Wake-on-LAN, so a projector on a
// network cable never wakes.
const val WAKE_NEEDS_WIFI_NOTE = "Waking only works when the projector is on Wi-Fi, not a network cable."
private const val CODE_LOCATION = "All Settings → Inputs → External Inputs → AWOL Link → Security Code"

private val MacSheetModeSaver = Saver<MacSheetMode, List<String>>(
    save = { it.toSaved() },
    restore = { macSheetModeFromSaved(it) },
)

const val SCAN_BODY = "Point the camera at \"Device MAC address\" on the projector's Status page."
private const val SCAN_TITLE = "Scan the MAC address"
const val READER_UNAVAILABLE_MESSAGE = "The text reader isn't available yet. Try again in a minute, or type the address."
private const val SCANNED_NOTE = "Scanned. Check it matches, then save."

/** Title and body when several addresses were read and none can be told apart. */
fun chooseMacCopy(): Pair<String, String> =
    "Which one is the Device MAC address?" to
        "VMote found more than one address. Pick the one labeled Device MAC address, not the Bluetooth address."

/** The camera-refused message and its key: ask again while Android will, else its settings. */
fun cameraBlockedCopy(canAsk: Boolean): Pair<String, String> =
    "VMote needs the camera to read the address. The picture never leaves your device." to
        (if (canAsk) "Allow camera" else "Open settings")

/** The MAC sheet (mockups 1–2): why, where to find it, the field, Scan, and dismiss / save keys. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MacAddressSheet(
    reason: MacPromptReason,
    currentMac: String?,
    onDismiss: () -> Unit,
    onSave: (String) -> Boolean,
    onRemove: (() -> Unit)?,
) {
    val copy = macSheetCopy(reason)
    val platform = LocalPlatformUi.current
    val keyboard = LocalSoftwareKeyboardController.current
    var input by rememberSaveable { mutableStateOf(currentMac.orEmpty()) }
    var invalid by rememberSaveable { mutableStateOf(false) }
    // Saved, so folding, unfolding or rotating mid-scan keeps the view (and the "Scanned" note).
    var mode by rememberSaveable(stateSaver = MacSheetModeSaver) { mutableStateOf<MacSheetMode>(MacSheetMode.Form()) }
    val valid = WakeOnLan.normalizeMac(input) != null
    val save = { if (!onSave(input)) invalid = true }
    // After a refusal the phone says whether it would still show its dialog; once it won't,
    // only the app's settings page can grant it.
    val camera = platform.rememberCameraAccess { granted, canAskAgain ->
        mode = if (granted) MacSheetMode.Scanning else MacSheetMode.CameraBlocked(canAskAgain)
    }
    val hasCamera = camera.available
    val startScan = {
        keyboard?.hide()
        if (camera.granted()) mode = MacSheetMode.Scanning else camera.request()
    }
    val backToForm = { mode = MacSheetMode.Form() }

    SetupSheet(
        onDismiss = onDismiss,
        fillHeight = mode !is MacSheetMode.Form,
        dismissOnBack = mode is MacSheetMode.Form,
        onEscape = { if (mode is MacSheetMode.Form) onDismiss() else backToForm() },
    ) {
        // Inside the sheet: it has its own window, so a handler outside never sees back. Back
        // leaves a scan view for the form rather than closing the whole sheet.
        platform.BackHandler(enabled = mode !is MacSheetMode.Form, onBack = backToForm)
        when (val m = mode) {
            is MacSheetMode.Form -> {
                SheetHeading(copy.title, copy.body)
                WhereToFind("On the projector", MAC_LOCATION, note = WAKE_NEEDS_WIFI_NOTE)
                PanelLabel("MAC address")
                RecessedTextField(
                    value = input,
                    onValueChange = { input = it; invalid = false },
                    description = "MAC address",
                    placeholder = "e.g. 00:1A:2B:3C:4D:5E",
                    isError = invalid,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Ascii,
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        imeAction = ImeAction.Done,
                    ),
                    onDone = save,
                    // Straight onto the keyboard — except after a scan, where it would cover the
                    // note and the save key.
                    modifier = if (m.scannedMac == null) Modifier.focusRequester(rememberAutoFocus()) else Modifier,
                )
                if (invalid) ErrorText("Enter the 12-character address, like a1:b2:c3:d4:e5:f6")
                if (showScannedNote(m, input)) ScannedNote()
                if (hasCamera) WideKey("Scan with camera", onClick = startScan, icon = KeyIcons.Camera)
                SheetKeys(
                    dismissLabel = copy.dismissLabel,
                    onDismiss = onDismiss,
                    confirmLabel = copy.saveLabel,
                    confirmEnabled = valid,
                    onConfirm = save,
                )
                if (onRemove != null) {
                    TextButton(onClick = onRemove, modifier = Modifier.align(Alignment.CenterHorizontally).focusRing(CircleShape)) {
                        Text("Remove MAC address", color = MaterialTheme.colorScheme.secondary)
                    }
                }
            }
            MacSheetMode.Scanning -> ScanView(
                onResult = { next ->
                    if (next is MacSheetMode.Form) next.scannedMac?.let { input = it; invalid = false }
                    mode = next
                },
                onReaderUnavailable = { mode = MacSheetMode.ReaderUnavailable },
                onTypeInstead = backToForm,
            )
            is MacSheetMode.Choosing -> ChooseView(
                macs = m.macs,
                onPick = { mac -> input = mac; invalid = false; mode = MacSheetMode.Form(scannedMac = mac) },
                onScanAgain = { mode = MacSheetMode.Scanning },
                onTypeInstead = backToForm,
            )
            is MacSheetMode.CameraBlocked -> {
                // Granted in the system settings meanwhile: straight on to scanning.
                LifecycleResumeEffect(Unit) {
                    if (camera.granted()) mode = MacSheetMode.Scanning
                    onPauseOrDispose { }
                }
                val (message, keyLabel) = cameraBlockedCopy(m.canAsk)
                BlockedView(
                    icon = KeyIcons.CameraOff,
                    message = message,
                    keyLabel = keyLabel,
                    onKey = {
                        if (m.canAsk) camera.request() else camera.openSettings()
                    },
                    onTypeInstead = backToForm,
                )
            }
            MacSheetMode.ReaderUnavailable -> BlockedView(
                icon = KeyIcons.Camera,
                message = READER_UNAVAILABLE_MESSAGE,
                keyLabel = "Try again",
                onKey = { mode = MacSheetMode.Scanning },
                onTypeInstead = backToForm,
            )
        }
    }
}

// The camera with its guide frame and hint. Readings go through the stabilizer; a stable one ends
// the scan via [onResult]. Callbacks still in flight after it has left do nothing.
@Composable
private fun ColumnScope.ScanView(
    onResult: (MacSheetMode) -> Unit,
    onReaderUnavailable: () -> Unit,
    onTypeInstead: () -> Unit,
) {
    val colors = VMote.colors
    val stabilizer = remember { MacScanStabilizer() }
    var slow by remember { mutableStateOf(false) }
    var sawUnlabelled by remember { mutableStateOf(false) }
    var active by remember { mutableStateOf(true) }
    DisposableEffect(Unit) { onDispose { active = false } }
    LaunchedEffect(Unit) {
        delay(SLOW_SCAN_MS)
        slow = true
    }
    SheetHeading(SCAN_TITLE, SCAN_BODY)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .clip(RoundedCornerShape(18.dp))
            .background(Color.Black),
    ) {
        LocalPlatformUi.current.MacScanCamera(
            onLines = { lines ->
                if (!active) return@MacScanCamera
                val reading = readMac(lines)
                if (reading is MacReading.Unlabelled) sawUnlabelled = true
                stabilizer.accept(reading)?.let(::modeAfterReading)?.let { next ->
                    active = false
                    onResult(next)
                }
            },
            onReaderUnavailable = { if (active) onReaderUnavailable() },
            modifier = Modifier.fillMaxSize(),
        )
        // Only a guide: the whole picture is read.
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth(0.76f)
                .fillMaxHeight(0.22f)
                .border(2.5.dp, colors.accent, RoundedCornerShape(12.dp)),
        )
        Text(
            scanHintText(scanHint(slow, sawUnlabelled)),
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White,
            textAlign = TextAlign.Center,
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(12.dp),
        )
    }
    WideKey("Type it instead", onClick = onTypeInstead)
}

@Composable
private fun ColumnScope.ChooseView(macs: List<String>, onPick: (String) -> Unit, onScanAgain: () -> Unit, onTypeInstead: () -> Unit) {
    val (title, body) = chooseMacCopy()
    SheetHeading(title, body)
    for (mac in macs) {
        RubberKey(
            onClick = { onPick(mac) },
            modifier = Modifier.fillMaxWidth().height(62.dp),
            shape = RoundedCornerShape(14.dp),
        ) {
            Text(
                mac,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.align(Alignment.CenterStart).padding(horizontal = 16.dp),
            )
        }
    }
    Spacer(Modifier.weight(1f))
    WideKey("Scan again", onClick = onScanAgain)
    WideKey("Type it instead", onClick = onTypeInstead)
}

// Camera refused or text reader missing: why, one key to fix it, and the way back to typing.
@Composable
private fun ColumnScope.BlockedView(
    icon: ImageVector,
    message: String,
    keyLabel: String,
    onKey: () -> Unit,
    onTypeInstead: () -> Unit,
) {
    val colors = VMote.colors
    SheetHeading(SCAN_TITLE, SCAN_BODY)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .clip(RoundedCornerShape(18.dp))
            .background(colors.recessWell)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
    ) {
        Box(
            modifier = Modifier.size(54.dp).clip(CircleShape).background(colors.accent.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = colors.accent, modifier = Modifier.size(26.dp))
        }
        Text(message, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
        RubberKey(
            onClick = onKey,
            modifier = Modifier.fillMaxWidth(0.8f).height(50.dp),
            shape = RoundedCornerShape(14.dp),
            tone = KeyTone.Power,
        ) {
            Text(keyLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
    }
    WideKey("Type it instead", onClick = onTypeInstead)
}

@Composable
private fun ScannedNote() {
    val colors = VMote.colors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(KeyIcons.Check, contentDescription = null, tint = colors.accent, modifier = Modifier.size(16.dp))
        Text(SCANNED_NOTE, style = MaterialTheme.typography.bodySmall, color = colors.accent)
    }
}

// A full-width key: the sheet's secondary actions (Scan, Type it instead, Scan again).
@Composable
private fun WideKey(label: String, onClick: () -> Unit, icon: ImageVector? = null) {
    val colors = VMote.colors
    RubberKey(onClick = onClick, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(14.dp)) {
        Row(
            modifier = Modifier.align(Alignment.Center),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (icon != null) Icon(icon, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
            Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

/**
 * The code sheet's line under its title. Opened from the Status tab ([fromSettings]) the projector
 * may well have no code, so it mustn't claim one.
 */
fun securityCodeSheetBody(fromSettings: Boolean): String =
    if (fromSettings) "If the projector has an AWOL Link security code, enter it here. VMote will remember it."
    else "This projector has an AWOL Link security code. VMote will remember it."

/** The security code sheet (mockups 3–4): hidden field with show/hide, and the wrong-code state. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecurityCodeSheet(
    prompt: CodePrompt,
    fromSettings: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit,
    onRemove: (() -> Unit)?,
) {
    val colors = VMote.colors
    var input by rememberSaveable { mutableStateOf("") }
    var shown by rememberSaveable { mutableStateOf(false) }
    // The error shows until the user starts typing a new code.
    var edited by rememberSaveable(prompt) { mutableStateOf(false) }
    val wrong = prompt.problem == CodeProblem.WRONG && !prompt.checking && !edited
    val submit = { if (input.isNotEmpty() && !prompt.checking) onSubmit(input) }
    SetupSheet(onDismiss = onDismiss) {
        SheetHeading("Enter the security code", securityCodeSheetBody(fromSettings))
        WhereToFind("Set on the projector at", CODE_LOCATION)
        PanelLabel("Security code")
        RecessedTextField(
            value = input,
            onValueChange = { input = sanitizeSecurityCode(it); edited = true },
            description = "Security code",
            hidden = !shown,
            isError = wrong,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Done,
            ),
            onDone = submit,
            trailing = {
                IconButton(onClick = { shown = !shown }, modifier = Modifier.focusRing(CircleShape)) {
                    Icon(
                        if (shown) KeyIcons.EyeOff else KeyIcons.Eye,
                        contentDescription = if (shown) "Hide code" else "Show code",
                        tint = colors.onSurfaceVariant,
                    )
                }
            },
            modifier = Modifier.focusRequester(rememberAutoFocus()),
        )
        if (wrong) {
            ErrorText("That code didn't work. Check it on the projector and try again.")
            val platform = LocalPlatformUi.current
            TextButton(
                onClick = { platform.openWebPage(helpUrl(HelpTopic.SecurityCode)) },
                modifier = Modifier.focusRing(CircleShape),
            ) {
                Text("Get help with the security code", color = MaterialTheme.colorScheme.secondary)
            }
        }
        SheetKeys(
            dismissLabel = "Cancel",
            onDismiss = onDismiss,
            confirmLabel = if (prompt.checking) "Checking…" else "Connect",
            confirmEnabled = input.isNotEmpty() && !prompt.checking,
            onConfirm = submit,
        )
        if (onRemove != null) {
            TextButton(onClick = onRemove, modifier = Modifier.align(Alignment.CenterHorizontally).focusRing(CircleShape)) {
                Text("Remove security code", color = MaterialTheme.colorScheme.secondary)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetupSheet(
    onDismiss: () -> Unit,
    // The scan views grow the sheet to (nearly) the full screen, for the biggest camera picture.
    fillHeight: Boolean = false,
    // False while a view inside handles back itself (the scan views go back to the form).
    dismissOnBack: Boolean = true,
    // True for a sheet whose keys send projector commands: the app's messages ("Turn the projector
    // on first", errors) show inside it, since the screen's own host is behind the sheet's window.
    showsMessages: Boolean = false,
    // False for a sheet holding unsaved work (the scene editor): no swipe-down (it scrolls
    // instead) and no tap-outside close; only its own keys and Back (via [dismissOnBack]) leave it.
    swipeToDismiss: Boolean = true,
    // What Esc on a keyboard does: close the sheet, unless the sheet does something else on Back.
    onEscape: () -> Unit = onDismiss,
    content: @Composable ColumnScope.() -> Unit,
) {
    val hosts = LocalMessageHosts.current
    if (showsMessages && hosts != null) {
        DisposableEffect(hosts) {
            hosts.sheetOpened()
            onDispose { hosts.sheetClosed() }
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(
            skipPartiallyExpanded = true,
            confirmValueChange = { swipeToDismiss || it != SheetValue.Hidden },
        ),
        sheetGesturesEnabled = swipeToDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = dismissOnBack, shouldDismissOnClickOutside = swipeToDismiss),
        modifier = Modifier.sheetClearOfSides(),
    ) {
        // The message floats over the bottom of the content rather than adding to it, so the keys
        // never move under a finger when one appears.
        Box(Modifier.onEscapeKey(onEscape)) {
            Column(
                modifier = Modifier
                    .releasesKeyboard()
                    // A full-height view lays itself out (and scrolls itself, where it needs to).
                    // Any other sheet scrolls when the keyboard leaves it too little height: the
                    // closed iPhone Duo had its keys hidden behind the keyboard (2026-10-29).
                    .then(if (fillHeight) Modifier.fillMaxHeight() else Modifier.verticalScroll(rememberScrollState()))
                    .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content,
            )
            if (showsMessages && hosts != null) SnackbarHost(hostState = hosts.sheet, modifier = Modifier.align(Alignment.BottomCenter))
        }
    }
}

/**
 * Esc on a keyboard does [onEscape]. Android doesn't turn Esc into Back for an app, so without this
 * a sheet opened from the keyboard could only be left by tabbing to its Done or Cancel key.
 */
fun Modifier.onEscapeKey(onEscape: () -> Unit): Modifier = onKeyEvent {
    if (it.key != Key.Escape) return@onKeyEvent false
    if (it.type == KeyEventType.KeyUp) onEscape()
    true
}

/**
 * For a sheet with a text box: tapping an empty part of the sheet, or scrolling it by hand, lets go
 * of the box, which closes the keyboard. iPhone has no Back to do that, and the keyboard covered
 * the scene editor's choices.
 */
@Composable
fun Modifier.releasesKeyboard(): Modifier {
    val focus = LocalFocusManager.current
    val onScroll = remember(focus) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput) focus.clearFocus()
                return Offset.Zero
            }
        }
    }
    return nestedScroll(onScroll).pointerInput(focus) { detectTapGestures { focus.clearFocus() } }
}

// Where a bottom sheet sits across a window [width] wide, as (left edge, width): centered at up to
// [maxWidth], unless that would run under something along a side (the closed iPhone Duo's clock
// and camera column down the right edge), when it narrows to stop at it. A sheet that already
// clears the side keeps its full width, with no gap inside it (the open Duo, 2026-10-29).
internal fun sheetSpan(width: Int, maxWidth: Int, insetLeft: Int, insetRight: Int): Pair<Int, Int> {
    val centered = minOf(width, maxWidth)
    val centeredLeft = (width - centered) / 2
    if (centeredLeft >= insetLeft && centeredLeft + centered <= width - insetRight) return centeredLeft to centered
    val narrowed = minOf(maxWidth, width - insetLeft - insetRight).coerceAtLeast(0)
    val left = ((width - narrowed) / 2).coerceIn(insetLeft, (width - insetRight - narrowed).coerceAtLeast(insetLeft))
    return left to narrowed
}

// Places a bottom sheet per [sheetSpan], so the sheet itself stops at what sits along the screen's
// sides rather than padding its contents (which left an empty band down one side of every sheet).
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Modifier.sheetClearOfSides(): Modifier {
    val sides = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
    return layout { measurable, constraints ->
        val width = constraints.maxWidth
        val (left, sheetWidth) = sheetSpan(
            width = width,
            maxWidth = BottomSheetDefaults.SheetMaxWidth.roundToPx(),
            insetLeft = sides.getLeft(this, layoutDirection),
            insetRight = sides.getRight(this, layoutDirection),
        )
        val sheet = measurable.measure(constraints.copy(minWidth = sheetWidth, maxWidth = sheetWidth))
        layout(width, sheet.height) { sheet.place(left, 0) }
    }
}

@Composable
fun SheetHeading(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// The recessed "where to find it" note: an info dot, a small heading and the menu path.
@Composable
private fun WhereToFind(heading: String, path: String, note: String? = null) {
    val colors = VMote.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.recessWell)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier.size(28.dp).clip(CircleShape).background(colors.accent.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(KeyIcons.Info, contentDescription = null, tint = colors.accent, modifier = Modifier.size(16.dp))
        }
        Column {
            PanelLabel(heading)
            Text(path, style = MaterialTheme.typography.bodyMedium)
            if (note != null) {
                Text(
                    note,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

@Composable
fun ErrorText(text: String) {
    // With the keyboard up, a sheet can end just above where the message appears (the closed
    // iPhone Duo cut it in half, 2026-10-30): scroll it into view.
    val bringIntoView = remember { BringIntoViewRequester() }
    LaunchedEffect(text) { bringIntoView.bringIntoView() }
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier.bringIntoViewRequester(bringIntoView),
    )
}

@Composable
fun SheetKeys(
    dismissLabel: String,
    onDismiss: () -> Unit,
    confirmLabel: String,
    confirmEnabled: Boolean,
    onConfirm: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        val shape = RoundedCornerShape(14.dp)
        val label = @Composable { text: String ->
            Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
        RubberKey(onClick = onDismiss, modifier = Modifier.height(50.dp).weight(1f), shape = shape) { label(dismissLabel) }
        RubberKey(
            onClick = onConfirm,
            modifier = Modifier.height(50.dp).weight(1.4f),
            shape = shape,
            // Accent color only once there's something valid to confirm (like the IP sheet's Connect).
            tone = if (confirmEnabled) KeyTone.Power else KeyTone.Rubber,
            enabled = confirmEnabled,
        ) { label(confirmLabel) }
    }
}

// Opens the sheet straight onto the keyboard: typing is the only thing to do there.
@Composable
private fun rememberAutoFocus(): FocusRequester {
    val requester = remember { FocusRequester() }
    LaunchedEffect(Unit) { requester.requestFocus() }
    return requester
}
