package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.mkonieczki.valerionremote.net.CodeProblem
import com.mkonieczki.valerionremote.net.WakeOnLan
import com.mkonieczki.valerionremote.net.sanitizeSecurityCode
import com.mkonieczki.valerionremote.ui.components.KeyIcons
import com.mkonieczki.valerionremote.ui.components.KeyTone
import com.mkonieczki.valerionremote.ui.components.PanelLabel
import com.mkonieczki.valerionremote.ui.components.RecessedTextField
import com.mkonieczki.valerionremote.ui.components.RubberKey
import com.mkonieczki.valerionremote.ui.theme.LampOrange
import com.mkonieczki.valerionremote.ui.theme.OnInkVariant
import com.mkonieczki.valerionremote.ui.theme.RecessWell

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
private const val CODE_LOCATION = "All Settings → Inputs → External Inputs → AWOL Link"

/** The MAC sheet (mockups 1–2): why, where to find it, the field, and dismiss / save keys. */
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
    var input by rememberSaveable { mutableStateOf(currentMac.orEmpty()) }
    var invalid by rememberSaveable { mutableStateOf(false) }
    val valid = WakeOnLan.normalizeMac(input) != null
    val save = { if (!onSave(input)) invalid = true }
    SetupSheet(onDismiss = onDismiss) {
        SheetHeading(copy.title, copy.body)
        WhereToFind("On the projector", MAC_LOCATION)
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
            modifier = Modifier.focusRequester(rememberAutoFocus()),
        )
        if (invalid) ErrorText("Enter the 12-character address, like a1:b2:c3:d4:e5:f6")
        SheetKeys(
            dismissLabel = copy.dismissLabel,
            onDismiss = onDismiss,
            confirmLabel = copy.saveLabel,
            confirmEnabled = valid,
            onConfirm = save,
        )
        if (onRemove != null) {
            TextButton(onClick = onRemove, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("Remove MAC address", color = MaterialTheme.colorScheme.secondary)
            }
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
                IconButton(onClick = { shown = !shown }) {
                    Icon(
                        if (shown) KeyIcons.EyeOff else KeyIcons.Eye,
                        contentDescription = if (shown) "Hide code" else "Show code",
                        tint = OnInkVariant,
                    )
                }
            },
            modifier = Modifier.focusRequester(rememberAutoFocus()),
        )
        if (wrong) ErrorText("That code didn't work. Check it on the projector and try again.")
        SheetKeys(
            dismissLabel = "Cancel",
            onDismiss = onDismiss,
            confirmLabel = if (prompt.checking) "Checking…" else "Connect",
            confirmEnabled = input.isNotEmpty() && !prompt.checking,
            onConfirm = submit,
        )
        if (onRemove != null) {
            TextButton(onClick = onRemove, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("Remove security code", color = MaterialTheme.colorScheme.secondary)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SetupSheet(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

@Composable
private fun SheetHeading(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// The recessed "where to find it" note: an info dot, a small heading and the menu path.
@Composable
private fun WhereToFind(heading: String, path: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(RecessWell)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier.size(28.dp).clip(CircleShape).background(LampOrange.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(KeyIcons.Info, contentDescription = null, tint = LampOrange, modifier = Modifier.size(16.dp))
        }
        Column {
            PanelLabel(heading)
            Text(path, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun ErrorText(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
}

@Composable
private fun SheetKeys(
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
            // Orange only once there's something valid to confirm (like the IP sheet's Connect).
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
