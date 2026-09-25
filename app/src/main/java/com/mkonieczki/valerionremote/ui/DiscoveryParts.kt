package com.mkonieczki.valerionremote.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mkonieczki.valerionremote.R
import com.mkonieczki.valerionremote.net.DiscoveredProjector
import com.mkonieczki.valerionremote.ui.components.KeyTone
import com.mkonieczki.valerionremote.ui.components.PanelLabel
import com.mkonieczki.valerionremote.ui.components.RubberKey
import com.mkonieczki.valerionremote.ui.theme.CoreInner
import com.mkonieczki.valerionremote.ui.theme.CoreOuter
import com.mkonieczki.valerionremote.ui.theme.CoreRim
import com.mkonieczki.valerionremote.ui.theme.RecessWell
import kotlin.math.cos
import kotlin.math.sin

// Building blocks for DiscoveryScreen. The projector artwork is the launcher icon's
// foreground drawable, so the app icon and the in-app projector can never drift apart.

@Composable
fun ProjectorGlyph(size: Dp, modifier: Modifier = Modifier, dimmed: Boolean = false) {
    Image(
        painter = painterResource(R.drawable.ic_launcher_foreground),
        contentDescription = null,
        modifier = modifier.size(size),
        alpha = if (dimmed) 0.6f else 1f,
        colorFilter = if (dimmed) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.35f) }) else null
    )
}

// The projector inside its round, warmly lit "lens housing". The click target is applied
// after the glow is drawn so the circular clip doesn't cut the glow off.
@Composable
fun ProjectorCore(
    diameter: Dp,
    modifier: Modifier = Modifier,
    dimmed: Boolean = false,
    onClick: (() -> Unit)? = null
) {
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
                    Modifier.clickable(onClickLabel = "Search network", role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                }
            )
            .background(Brush.radialGradient(listOf(CoreInner, CoreOuter)))
            .border(1.dp, CoreRim, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        ProjectorGlyph(size = diameter * 0.93f, dimmed = dimmed)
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
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center
            ) {
                ProjectorGlyph(size = 38.dp)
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

private val setupChecks = listOf(
    "Projector is awake and on Wi-Fi" to null,
    "AWOL Link is turned on" to "Settings → Inputs → External Inputs",
    "Phone is on the same network" to null
)

// The numbered things to check when a search finds nothing; the caller puts it in a panel.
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
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 24.dp)) {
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
            IpAddressField(
                value = ipAddress,
                onValueChange = { ipAddress = it },
                onDone = { if (canConnect) onConnect(ipAddress.trim()) },
                modifier = Modifier.focusRequester(focusRequester)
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
                    // Orange only once there's an address to connect to.
                    tone = if (canConnect) KeyTone.Power else KeyTone.Rubber,
                    enabled = canConnect
                ) { label("Connect") }
            }
        }
    }

    // Open straight onto the number keyboard: typing the address is the only thing to do here.
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
}

// A sunken entry well, like the panels on the tabs, instead of Material's outlined text field.
// The border lights orange while it has focus.
@Composable
private fun IpAddressField(
    value: String,
    onValueChange: (String) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = MaterialTheme.typography.titleMedium.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .semantics { contentDescription = "Projector IP address" },
        decorationBox = { inner ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(shape)
                    .background(RecessWell)
                    .border(
                        if (focused) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f))
                        else BorderStroke(1.dp, Brush.verticalGradient(listOf(Color.Black, Color.White.copy(alpha = 0.04f)))),
                        shape
                    )
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterStart
            ) { inner() }
        }
    )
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
        val end = Math.toRadians((startDeg + sweepDeg).toDouble())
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
