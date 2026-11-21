package com.mkonieczki.valerionremote.ui

import com.mkonieczki.valerionremote.ui.components.focusRing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mkonieczki.valerionremote.net.DiscoveredProjector
import com.mkonieczki.valerionremote.ui.components.KeyTone
import com.mkonieczki.valerionremote.ui.components.PanelLabel
import com.mkonieczki.valerionremote.ui.components.RecessedTextField
import com.mkonieczki.valerionremote.ui.components.RubberKey
import com.mkonieczki.valerionremote.ui.theme.LocalAppTheme
import com.mkonieczki.valerionremote.ui.theme.VMote
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// Building blocks for DiscoveryScreen. The projector artwork is the launcher icon's
// foreground drawable, so the app icon and the in-app projector can never drift apart.

@Composable
fun ProjectorGlyph(size: Dp, modifier: Modifier = Modifier, dimmed: Boolean = false) {
    Image(
        painter = LocalPlatformUi.current.appIcon(LocalAppTheme.current),
        contentDescription = null,
        modifier = modifier.size(size),
        alpha = if (dimmed) 0.6f else 1f,
        colorFilter = if (dimmed) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.35f) }) else null
    )
}

// The projector drawn larger than the launcher icon's layer allows: the icon has to leave room for
// every launcher's mask, the in-app disc doesn't. 0.93 fits the whole 108dp layer in the disc;
// 1.35 on top of that is the size the user picked from mockups.
private const val DiscGlyphScale = 0.93f * 1.35f

// The shaded disc the projector sits on, in the theme's power-key color — the power key's face, so
// the search screen matches the app icon: its gradient, a sheen over the top half, and a light rim fading down.
private fun Modifier.projectorDisc(dimmed: Boolean, top: Color, bottom: Color): Modifier {
    val alpha = if (dimmed) 0.6f else 1f
    return this
        .clip(CircleShape)
        .background(Brush.verticalGradient(listOf(top.copy(alpha = alpha), bottom.copy(alpha = alpha))))
        .drawBehind {
            drawRect(
                Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.35f * alpha), Color.Transparent), endY = size.height * 0.33f)
            )
        }
        .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.45f * alpha), Color.Transparent)), CircleShape)
}

// The projector centred on a projectorDisc of the given diameter. requiredSize lets it be larger
// than the disc's own box (the layer's empty margin is what overflows; the disc clips it), and the
// small lift centres the projector-plus-stand, which sits 1.5 units low in the 108-unit layer.
@Composable
private fun DiscGlyph(discDiameter: Dp, dimmed: Boolean) {
    val glyph = discDiameter * DiscGlyphScale
    ProjectorGlyph(
        size = glyph,
        dimmed = dimmed,
        modifier = Modifier.requiredSize(glyph).offset(y = -glyph * (1.5f / 108f)),
    )
}

// The projector on its power-key-colored disc, softly lit from behind. The click target is applied
// after the glow is drawn so the circular clip doesn't cut the glow off.
@Composable
fun ProjectorCore(
    diameter: Dp,
    modifier: Modifier = Modifier,
    dimmed: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val colors = VMote.colors
    val glow = MaterialTheme.colorScheme.primary
    Box(
        modifier = modifier
            .size(diameter)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glow.copy(alpha = if (dimmed) 0.05f else 0.16f), Color.Transparent),
                        radius = size.minDimension * 0.85f
                    ),
                    radius = size.minDimension * 0.85f
                )
            }
            .clip(CircleShape)
            .then(
                if (onClick != null) {
                    Modifier.focusRing(CircleShape).clickable(onClickLabel = "Search network", role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                }
            )
            .projectorDisc(dimmed, colors.powerKeyTop, colors.powerKeyBottom),
        contentAlignment = Alignment.Center
    ) {
        DiscGlyph(discDiameter = diameter, dimmed = dimmed)
    }
}

// Rings around the projector: faint and still when idle, pulsing outward while searching.
// Tapping the projector starts a search when onClick is non-null.
@Composable
fun ProjectorRadar(
    pulsing: Boolean,
    diameter: Dp,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    dimmed: Boolean = false
) {
    val ringColor = MaterialTheme.colorScheme.primary
    // Only animate while searching; an idle infinite transition would still tick every frame.
    val pulse = if (pulsing) {
        rememberInfiniteTransition(label = "radar").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(durationMillis = 2600, easing = LinearEasing)),
            label = "pulse"
        )
    } else {
        null
    }

    Box(
        modifier = modifier
            .size(diameter)
            .drawBehind {
                val stroke = Stroke(width = 1.5.dp.toPx())
                val maxRadius = size.minDimension / 2 - stroke.width
                if (pulse == null) {
                    // Dimmed (nothing found) keeps faint rings rather than none, so the radar still
                    // reads as a radar, just a quiet one.
                    val ringAlpha = if (dimmed) 0.45f else 1f
                    drawCircle(ringColor.copy(alpha = 0.10f * ringAlpha), radius = maxRadius, style = stroke)
                    drawCircle(ringColor.copy(alpha = 0.18f * ringAlpha), radius = maxRadius * 0.72f, style = stroke)
                } else {
                    // Read inside the draw phase, so each frame only redraws, never recomposes.
                    val t = pulse.value
                    repeat(3) { i ->
                        val p = (t + i / 3f) % 1f
                        val easedOut = 1f - (1f - p) * (1f - p)
                        drawCircle(
                            color = ringColor.copy(alpha = 0.95f * (1f - p)),
                            radius = maxRadius * (0.4f + 0.6f * easedOut),
                            style = stroke
                        )
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        ProjectorCore(diameter = diameter * 0.49f, dimmed = dimmed, onClick = onClick)
    }
}

// One found projector, as a rubber key: tap it to connect.
@Composable
fun ProjectorKey(projector: DiscoveredProjector, onClick: () -> Unit) {
    val colors = VMote.colors
    RubberKey(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 62.dp),
        shape = RoundedCornerShape(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .projectorDisc(dimmed = false, top = colors.powerKeyTop, bottom = colors.powerKeyBottom),
                contentAlignment = Alignment.Center
            ) {
                DiscGlyph(discDiameter = 40.dp, dimmed = false)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    projector.name ?: "Valerion projector",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    projector.ipAddress,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            ChevronRightIcon(tint = MaterialTheme.colorScheme.primary)
        }
    }
}

internal val setupChecks = listOf(
    "Projector is awake and on Wi-Fi" to null,
    // A no-break space keeps "AWOL Link" whole when the path wraps (the closed iPhone Duo).
    "AWOL Link is turned on" to "All Settings → Inputs → External Inputs → AWOL\u00A0Link",
    "This device is on the same network" to null
)

// The checklist's panel label: shown before and during a search too, so a first-time user turns
// AWOL Link on before searching rather than after a search fails. Null once projectors are found.
internal fun checklistLabel(uiState: ConnectionUiState): String? = when (uiState) {
    is ConnectionUiState.Disconnected, is ConnectionUiState.Searching -> "Before you search"
    is ConnectionUiState.NothingFound -> "Check these"
    else -> null
}

val RadarFullDiameter = 220.dp
// The radar's size above the checklist or found projectors on screens too short for the full one.
val RadarCompactDiameter = 130.dp
val RadarHeadlineGap = 10.dp

// The radar keeps its full size whenever it, the gap and the headline fit the space the panel under
// them leaves (most phones, the Fold's cover screen); only short screens, large fonts or a long list
// of found projectors shrink it. Every state uses the same rule, so finding a projector no longer
// shrinks it (the user found the jump jarring, 2026-10-30).
internal fun radarDiameterFor(available: Dp, headlineHeight: Dp): Dp =
    if (RadarFullDiameter + RadarHeadlineGap + headlineHeight <= available) RadarFullDiameter
    else RadarCompactDiameter

/** The radar's top edge and diameter, in pixels, inside the space above the panel. */
internal data class RadarPlacement(val top: Int, val diameter: Int)

// Centered as a pair with the headline, at the size that fits. With projectors found, [pinned] is
// where the search left the radar: it stays exactly there, at that size, whenever it and the new
// headline still fit above the list (always for one projector, which leaves more room than the
// checklist). The user found any move jarring (2026-10-30); only a list too long for that lets the
// radar re-center, and shrink if it must.
internal fun radarPlacement(height: Int, headlineHeight: Int, gap: Int, fitDiameter: Int, pinned: RadarPlacement?): RadarPlacement {
    if (pinned != null && pinned.top >= 0 && pinned.top + pinned.diameter + gap + headlineHeight <= height) return pinned
    return RadarPlacement(top = (height - (fitDiameter + gap + headlineHeight)) / 2, diameter = fitDiameter)
}

// The numbered things to check before a search and when one finds nothing; the caller puts it in a panel.
@Composable
fun SetupChecklist(modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth().padding(horizontal = 2.dp)) {
        setupChecks.forEachIndexed { index, (check, detail) ->
            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainer)
            Row(modifier = Modifier.padding(vertical = 9.dp)) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "${index + 1}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(check, style = MaterialTheme.typography.bodyMedium)
                    if (detail != null) {
                        Text(
                            detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManualIpSheet(onDismiss: () -> Unit, onConnect: (String) -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var ipAddress by rememberSaveable { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    val canConnect = ipAddress.isNotBlank()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.sheetClearOfSides()
    ) {
        // Scrolls when the keyboard leaves too little height for it all (the closed iPhone Duo).
        Column(modifier = Modifier.onEscapeKey(onDismiss).releasesKeyboard().verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 24.dp)) {
            Text(
                "Know the IP address?",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                "It's shown in the projector's network settings. We'll remember it for next time.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(16.dp))
            PanelLabel("Projector IP address")
            Spacer(modifier = Modifier.height(8.dp))
            RecessedTextField(
                value = ipAddress,
                onValueChange = { ipAddress = it },
                description = "Projector IP address",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                onDone = { if (canConnect) onConnect(ipAddress.trim()) },
                modifier = Modifier.focusRequester(focusRequester),
            )
            Spacer(modifier = Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val keyModifier = Modifier.height(50.dp)
                val shape = RoundedCornerShape(14.dp)
                val label = @Composable { text: String ->
                    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                RubberKey(onClick = onDismiss, modifier = keyModifier.weight(1f), shape = shape) { label("Cancel") }
                RubberKey(
                    onClick = { onConnect(ipAddress.trim()) },
                    modifier = keyModifier.weight(1.4f),
                    shape = shape,
                    // Accent color only once there's an address to connect to.
                    tone = if (canConnect) KeyTone.Power else KeyTone.Rubber,
                    enabled = canConnect
                ) { label("Connect") }
            }
        }
    }

    // Open straight onto the number keyboard: typing the address is the only thing to do here.
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
}

@Composable
fun SearchIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(20.dp)) {
        val width = size.minDimension * 0.11f
        drawCircle(
            color = tint,
            radius = size.minDimension * 0.28f,
            center = Offset(size.width * 0.44f, size.height * 0.44f),
            style = Stroke(width = width)
        )
        drawLine(
            color = tint,
            start = Offset(size.width * 0.66f, size.height * 0.66f),
            end = Offset(size.width * 0.88f, size.height * 0.88f),
            strokeWidth = width,
            cap = StrokeCap.Round
        )
    }
}

@Composable
fun RefreshIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(20.dp)) {
        val width = size.minDimension * 0.11f
        val radius = size.minDimension * 0.33f
        val center = Offset(size.width / 2, size.height / 2)
        val startDeg = 20f
        val sweepDeg = 290f
        drawArc(
            color = tint,
            startAngle = startDeg,
            sweepAngle = sweepDeg,
            useCenter = false,
            topLeft = Offset(center.x - radius, center.y - radius),
            size = Size(radius * 2, radius * 2),
            style = Stroke(width = width, cap = StrokeCap.Round)
        )
        // Arrowhead at the arc's end, pointing clockwise into the gap.
        val end = (startDeg + sweepDeg).toDouble() * (PI / 180.0)
        val tip = Offset(center.x + radius * cos(end).toFloat(), center.y + radius * sin(end).toFloat())
        val along = Offset(-sin(end).toFloat(), cos(end).toFloat())
        val outward = Offset(cos(end).toFloat(), sin(end).toFloat())
        val head = size.minDimension * 0.16f
        drawPath(
            path = Path().apply {
                moveTo(tip.x + along.x * head, tip.y + along.y * head)
                lineTo(tip.x + outward.x * head, tip.y + outward.y * head)
                lineTo(tip.x - outward.x * head, tip.y - outward.y * head)
                close()
            },
            color = tint
        )
    }
}

@Composable
fun ChevronRightIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(18.dp)) {
        drawPath(
            path = Path().apply {
                moveTo(size.width * 0.38f, size.height * 0.22f)
                lineTo(size.width * 0.66f, size.height * 0.5f)
                lineTo(size.width * 0.38f, size.height * 0.78f)
            },
            color = tint,
            style = Stroke(width = size.minDimension * 0.14f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}
