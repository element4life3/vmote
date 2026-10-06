package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.mkonieczki.valerionremote.ui.components.*
import com.mkonieczki.valerionremote.ui.theme.AppTheme
import com.mkonieczki.valerionremote.ui.theme.VMote
import com.mkonieczki.valerionremote.ui.theme.VMotePalette

@Composable
fun SettingsScreen(viewModel: ConnectionViewModel, connectedIpAddress: String) {
    val theme by viewModel.appTheme.collectAsState()
    val selected = theme ?: AppTheme.Default
    // Neither the theme nor the connection are projector commands: they work while it's off, so
    // nothing here dims (see ConnectionCard's own note).
    CompositionLocalProvider(LocalKeysDimmed provides false) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            if (maxWidth >= WideLayoutMinWidth) {
                Row(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(WidePadding),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    ThemePanel(selected, viewModel::selectTheme, Modifier.weight(1f))
                    ConnectionCard(viewModel, connectedIpAddress, modifier = Modifier.weight(1f))
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    ThemePanel(selected, viewModel::selectTheme)
                    ConnectionCard(viewModel, connectedIpAddress)
                }
            }
        }
    }
}

@Composable
private fun ThemePanel(selected: AppTheme, onSelect: (AppTheme) -> Unit, modifier: Modifier = Modifier) {
    RecessedPanel(modifier = modifier, label = "Theme") {
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppTheme.entries.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { theme ->
                        ThemeTile(theme, theme == selected, { onSelect(theme) }, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

// A tile drawn in its own theme's colors (so each previews itself), outlined in the *current*
// theme's accent when selected.
@Composable
private fun ThemeTile(theme: AppTheme, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val p = theme.palette
    val current = VMote.colors
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(p.background)
            .border(if (selected) 2.dp else 1.dp, if (selected) current.accent else p.outlineVariant, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        MiniRemote(p, Modifier.size(56.dp))
        Text(
            theme.label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) current.accent else p.onBackground,
        )
    }
}

// A tiny D-pad (disc, OK key, four accent arrows) with the power key at its top left.
@Composable
private fun MiniRemote(p: VMotePalette, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val r = size.minDimension / 2 * 0.86f
        val c = Offset(size.width / 2, size.height / 2 + size.height * 0.04f)
        drawCircle(
            Brush.radialGradient(listOf(p.keyTop, p.dPadEdge), center = Offset(c.x, c.y - r * 0.3f), radius = r * 1.4f),
            radius = r, center = c,
        )
        val ok = r * 0.38f
        drawCircle(Brush.verticalGradient(listOf(p.keyOkTop, p.keyOkBottom), startY = c.y - ok, endY = c.y + ok), radius = ok, center = c)
        val arrow = r * 0.72f
        listOf(Offset(0f, -arrow), Offset(0f, arrow), Offset(-arrow, 0f), Offset(arrow, 0f)).forEach {
            drawCircle(p.accent, radius = r * 0.08f, center = c + it)
        }
        val power = r * 0.26f
        val pc = Offset(power, power)
        drawCircle(Brush.verticalGradient(listOf(p.powerKeyTop, p.powerKeyBottom), startY = 0f, endY = power * 2), radius = power, center = pc)
    }
}

// "Connected" only means an address was recorded (ProjectorConnection opens its session
// lazily), so this card is where a user can see that nothing has come back and get out.
@Composable
private fun ConnectionCard(
    viewModel: ConnectionViewModel,
    connectedIpAddress: String,
    modifier: Modifier = Modifier,
) {
    val colors = VMote.colors
    val wakeMacAddress by viewModel.wakeMacAddress.collectAsState()
    val securityCodeSaved by viewModel.securityCodeSaved.collectAsState()
    // Not "no readings right now": those also age out, e.g. ten seconds after Standby.
    val hasReplied by viewModel.hasReplied.collectAsState()

    RecessedPanel(modifier = modifier, label = "Connection") {
        Text("Connected to $connectedIpAddress", style = MaterialTheme.typography.bodyMedium)
        if (!hasReplied) {
            Text(
                "No reply from the projector yet — check the IP and that it's on the same Wi-Fi.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
        DisplayRows(
            listOf(
                DisplayItem("MAC address", wakeMacAddress ?: "Not set"),
                DisplayItem("Security code", if (securityCodeSaved) "Saved" else "None"),
            ),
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
