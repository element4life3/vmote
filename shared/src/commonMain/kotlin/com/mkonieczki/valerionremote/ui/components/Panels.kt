package com.mkonieczki.valerionremote.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.heightIn
import com.mkonieczki.valerionremote.ui.packRows
import com.mkonieczki.valerionremote.ui.rowPaddingWeights
import com.mkonieczki.valerionremote.ui.theme.VMote
import com.mkonieczki.valerionremote.ui.theme.VMotePalette

// Panel layout constants, defined once: the panels below use them, and the compact tabs' sizing
// math (PictureScreen.kt, AdvancedScreen.kt) adds them up to know how much height isn't keys.

/** [RecessedPanel]'s inner padding, on every edge. */
val PanelPadding = 8.dp

/**
 * Extra space under a box's last line of text, on top of [PanelPadding]: a Settings box's closing
 * description, the Remote's readings. Without it the text sat right on the box's bottom edge
 * (user, 2026-10-27).
 */
val PanelNoteBottomPadding = 6.dp

/** [RecessedPanel]'s gap between its children: between the label and the content, and between content items. */
val PanelContentGap = 8.dp

/**
 * [PanelLabel]'s row height: labelSmall's 16sp line height at the default font scale. It's a
 * minimum, so a larger system font grows the label (and the tab scrolls sooner) rather than
 * clipping it.
 */
val PanelLabelHeight = 16.dp

/** [KeyGrid]'s default gap between keys, both between rows and within a row. */
val KeyGridSpacing = 8.dp

/** Everything a labelled [RecessedPanel] adds around its content: padding top and bottom, the label, and the gap under it. */
val LabelledPanelChrome: Dp = PanelPadding * 2 + PanelLabelHeight + PanelContentGap

@Composable
fun PanelLabel(text: String, modifier: Modifier = Modifier, tag: String? = null, onTagClick: (() -> Unit)? = null) {
    val colors = VMote.colors
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = PanelLabelHeight).padding(horizontal = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp),
            color = colors.onSurfaceVariant,
        )
        if (tag != null) {
            Text(
                tag,
                style = MaterialTheme.typography.labelSmall,
                color = colors.accent,
                modifier = if (onTagClick != null) Modifier.focusRing(RoundedCornerShape(6.dp)).clickable(role = Role.Button, onClick = onTagClick).padding(horizontal = 6.dp) else Modifier,
            )
        }
    }
}

/** The inset well that groups keys like a cluster on a real remote. [highlighted] outlines it in the accent color. */
@Composable
fun RecessedPanel(
    modifier: Modifier = Modifier,
    label: String? = null,
    tag: String? = null,
    highlighted: Boolean = false,
    onTagClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = VMote.colors
    val shape = RoundedCornerShape(16.dp)
    val edge = if (highlighted) {
        BorderStroke(1.dp, colors.accent.copy(alpha = 0.45f))
    } else {
        // Dark along the top, a faint catch-light along the bottom: reads as sunk into the body.
        BorderStroke(1.dp, Brush.verticalGradient(listOf(Color.Black, Color.White.copy(alpha = 0.04f))))
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.recessWell)
            .border(edge, shape)
            .padding(PanelPadding),
        verticalArrangement = Arrangement.spacedBy(PanelContentGap),
    ) {
        if (label != null) PanelLabel(label, tag = tag, onTagClick = onTagClick)
        content()
    }
}

/**
 * Keys in a fixed number of equal columns; an item spanning several columns (e.g. "Energy
 * Saving" across a whole row) starts a new row when it doesn't fit. A short last row is padded
 * on the trailing edge (left-aligned) unless [centerLastRow] asks to split the padding evenly on
 * both sides instead (e.g. a single leftover key centred under the row above it).
 */
@Composable
fun <T> KeyGrid(
    items: List<T>,
    columns: Int,
    modifier: Modifier = Modifier,
    span: (T) -> Int = { 1 },
    spacing: Dp = KeyGridSpacing,
    centerLastRow: Boolean = false,
    key: @Composable (item: T, modifier: Modifier) -> Unit,
) {
    // packRows is the same pure algorithm the compact tabs use to count key rows for
    // optionKeyHeight, so the two can't drift apart (see AdaptiveSizing.kt).
    val rows = packRows(items.map(span), columns).map { indices -> indices.map { items[it] } }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(spacing)) {
        rows.forEachIndexed { rowIndex, row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing)) {
                val filled = row.sumOf { span(it).coerceIn(1, columns) }
                val remaining = columns - filled
                val center = centerLastRow && rowIndex == rows.lastIndex
                val (leading, trailing) = rowPaddingWeights(remaining, center)
                if (leading > 0f) Spacer(modifier = Modifier.weight(leading))
                row.forEach { item -> key(item, Modifier.weight(span(item).coerceIn(1, columns).toFloat())) }
                if (trailing > 0f) Spacer(modifier = Modifier.weight(trailing))
            }
        }
    }
}

/**
 * A soft fade along the bottom edge of a scrollable tab, shown only while [scrollState] can
 * still scroll forward — a hint that there's more below, that disappears once everything has
 * been scrolled into view (so it never lingers over content that already fits). Place last, as a
 * sibling of the scrollable content, inside the same [Box]/`BoxWithConstraints`.
 */
@Composable
fun BoxScope.BottomScrollFade(scrollState: ScrollState, height: Dp = 28.dp) {
    val colors = VMote.colors
    if (!scrollState.canScrollForward) return
    Box(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .height(height)
            .background(Brush.verticalGradient(listOf(Color.Transparent, colors.background))),
    )
}

/** [onLongPress], when set, makes a DisplayRows row hold-to-act (with [longPressLabel] for TalkBack); a tap does nothing. */
data class DisplayItem(
    val label: String,
    val value: String,
    val weight: Float = 1f,
    val onLongPress: (() -> Unit)? = null,
    val longPressLabel: String? = null,
)

// The smallest a [DisplayCells] value shrinks to; below this it reads worse than cut off.
private val DisplayShrinkMinSize = 10.sp

private fun displayValueStyle(colors: VMotePalette) = TextStyle(
    color = colors.secondary,
    fontSize = 14.sp,
    fontFeatureSettings = "tnum",
    shadow = Shadow(color = colors.accent.copy(alpha = 0.35f), blurRadius = 8f),
)

/**
 * The Remote's "LCD": one row of small label-over-value cells. [shrinkToFit] steps a value's text
 * down (to [DisplayShrinkMinSize]) until it fits, rather than cutting it off.
 */
@Composable
fun DisplayCells(items: List<DisplayItem>, modifier: Modifier = Modifier, shrinkToFit: Boolean = false) {
    val colors = VMote.colors
    RecessedPanel(modifier = modifier) {
        // The glowing values sat right on the box's bottom edge (user, 2026-10-27).
        Row(Modifier.padding(bottom = PanelNoteBottomPadding), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items.forEach { item ->
                Column(modifier = Modifier.weight(item.weight)) {
                    Text(
                        item.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
                        color = colors.onSurfaceVariant,
                    )
                    if (shrinkToFit) {
                        val style = displayValueStyle(colors)
                        BasicText(
                            item.value,
                            style = style,
                            maxLines = 1,
                            // No ellipsis: with one, the text always "fits" and never shrinks.
                            autoSize = TextAutoSize.StepBased(minFontSize = DisplayShrinkMinSize, maxFontSize = style.fontSize, stepSize = 0.5.sp),
                        )
                    } else {
                        Text(item.value, style = displayValueStyle(colors), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

/**
 * The Status readout: label on the left, glowing value on the right, one row each. [label] is the
 * panel's title inside the well, like every other panel; leave it out when the rows already sit
 * inside a titled panel.
 */
@Composable
fun DisplayRows(items: List<DisplayItem>, modifier: Modifier = Modifier, rowPadding: Dp = 8.dp, label: String? = null) {
    val colors = VMote.colors
    RecessedPanel(modifier = modifier, label = label) {
        items.forEachIndexed { index, item ->
            if (index > 0) HorizontalDivider(color = colors.container)
            Row(
                // Only rows that opt in get a gesture. The empty onClick keeps a plain tap inert,
                // and no indication means no ripple.
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (item.onLongPress == null) Modifier else Modifier.focusRing(RoundedCornerShape(6.dp)).combinedClickable(
                            interactionSource = null,
                            indication = null,
                            onClick = {},
                            onLongClickLabel = item.longPressLabel,
                            onLongClick = item.onLongPress,
                        ),
                    )
                    .padding(vertical = rowPadding),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(item.label, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                Text(item.value, style = displayValueStyle(colors))
            }
        }
    }
}
