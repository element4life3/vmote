package com.mkonieczki.valerionremote.ui

import kotlin.math.floor
import kotlin.math.roundToInt

// Pure, JVM-testable sizing math for the compact (folded Fold cover, ordinary phone) tab
// layouts: each tab measures its own available height (BoxWithConstraints's maxHeight) and
// shrinks its keys to fill it, rather than using one fixed size that leaves a phone screen half
// empty or forces the Fold's cover screen to scroll. Float dp/sp in and out, no Compose types, so
// this can be exercised from a plain JVM unit test; see .superpowers/sdd/bigger-keys/design.md
// and AdaptiveSizingTest.

/**
 * The smallest a key's layout slot gets: RubberKey pads every key out to Material's 48dp minimum
 * touch target (minimumInteractiveComponentSize), so drawing one smaller saves no space on screen.
 */
const val MinTouchTarget = 48f

// Low enough that the Remote fits without scrolling on a short screen with the projector-off banner
// up, like the iPhone Duo's outer screen or its inner one held sideways (2026-10-27).
private const val RemoteMinScale = 0.6f
private const val OptionKeyMinHeight = MinTouchTarget
private const val OptionKeyMaxHeight = 52f
private const val OptionKeyMinLabelSize = 13f
private const val OptionKeyMaxLabelSize = 16f

/** How much smaller "Energy Saving"'s label is than its grid's other keys (see [energySavingLabelSize]). */
private const val EnergySavingLabelShrink = 2f

/** The smallest "Energy Saving"'s label ever gets, however small its grid's other keys are. */
private const val EnergySavingLabelMinSize = 11f

/** One element of a layout that scales as a whole: [full] tall at 1x, but never shorter than [min]. */
data class ScaledHeight(val full: Float, val min: Float = 0f) {
    fun at(scale: Float): Float = maxOf(full * scale, min)
}

/** Height of a vertical stack at [scale]: [fixedHeight] (padding, gaps — doesn't scale) plus every part. */
fun stackHeight(scale: Float, fixedHeight: Float, parts: List<ScaledHeight>): Float =
    fixedHeight + parts.sumOf { it.at(scale).toDouble() }.toFloat()

/**
 * Scale factor for the compact Remote layout: the largest scale in 0.6..1 at which
 * [stackHeight] fits [availableHeight], so a tall screen gets full-size keys and a short one
 * shrinks them. Parts held at their floor (keys that can't go below the 48dp touch target) stop
 * shrinking, and the others shrink further to make up for it. Never below 0.6x: if even that
 * doesn't fit, the tab scrolls.
 */
fun remoteScale(availableHeight: Float, fixedHeight: Float, parts: List<ScaledHeight>): Float {
    fun fits(scale: Float) = stackHeight(scale, fixedHeight, parts) <= availableHeight
    if (fits(1f)) return 1f
    if (!fits(RemoteMinScale)) return RemoteMinScale
    // stackHeight only grows with scale, so bisect for the largest scale that still fits.
    var low = RemoteMinScale
    var high = 1f
    repeat(24) {
        val mid = (low + high) / 2
        if (fits(mid)) low = mid else high = mid
    }
    return low
}

/**
 * Option-key height for a compact Picture/Advanced tab: as tall as fits [keyRows] rows of keys
 * plus [fixedHeight] of surrounding chrome (panel padding, labels, gaps, outer padding) into
 * [availableHeight]. Clamped to 48–52dp: below the 48dp touch target a row takes 48dp of layout
 * anyway, so the keys stop shrinking there and the tab scrolls the rest of the way instead.
 */
fun optionKeyHeight(availableHeight: Float, fixedHeight: Float, keyRows: Int): Float =
    ((availableHeight - fixedHeight) / keyRows).coerceIn(OptionKeyMinHeight, OptionKeyMaxHeight)

/** Content height of a compact option tab: its fixed chrome plus [keyRows] rows of [keyHeight] keys. */
fun optionContentHeight(fixedHeight: Float, keyRows: Int, keyHeight: Float): Float =
    fixedHeight + keyRows * keyHeight

/**
 * Option-key label size for [keyHeight]: 13sp at the 48dp floor, growing linearly to 16sp at the
 * 52dp ceiling (and clamped to that range for any height outside it, so callers don't need to
 * pre-clamp). The whole 3sp range sits in the 4dp the key can actually grow by, so the label
 * scales with the key rather than staying at 13sp on every phone but the largest.
 */
fun optionKeyLabelSize(keyHeight: Float): Float {
    val t = ((keyHeight - OptionKeyMinHeight) / (OptionKeyMaxHeight - OptionKeyMinHeight)).coerceIn(0f, 1f)
    return OptionKeyMinLabelSize + t * (OptionKeyMaxLabelSize - OptionKeyMinLabelSize)
}

/**
 * "Energy Saving"'s label size in a picture-mode grid: 2sp smaller than [baseLabelSize] (the
 * grid's other keys), so its longer label still fits on one line even on a 360dp phone. Floored
 * at 11sp so it never gets illegibly small, however small [baseLabelSize] already is.
 */
fun energySavingLabelSize(baseLabelSize: Float): Float =
    (baseLabelSize - EnergySavingLabelShrink).coerceAtLeast(EnergySavingLabelMinSize)

/**
 * Packs items with the given [spans] (each coerced into 1..[columns]) into rows of [columns]
 * width: a row closes as soon as the next item wouldn't fit, exactly like [components.KeyGrid]'s
 * own layout. Returns each row as the list of indices into [spans] it holds, so both the
 * on-screen grid and the row count feeding [optionKeyHeight] come from one algorithm and can't
 * drift apart.
 */
fun packRows(spans: List<Int>, columns: Int): List<List<Int>> {
    val rows = mutableListOf<MutableList<Int>>()
    var used = columns
    spans.forEachIndexed { index, rawSpan ->
        val span = rawSpan.coerceIn(1, columns)
        if (used + span > columns) {
            rows.add(mutableListOf())
            used = 0
        }
        rows.last().add(index)
        used += span
    }
    return rows
}

/**
 * The leading/trailing [components.KeyGrid] spacer weights that pad out a row with [remaining]
 * empty columns: split evenly on both sides when [center] asks to centre the row (e.g. a single
 * leftover key landing under the middle of the row above), or all on the trailing edge
 * (left-aligned) otherwise. Pure so the centring math is JVM-testable alongside [packRows].
 */
fun rowPaddingWeights(remaining: Int, center: Boolean): Pair<Float, Float> =
    if (center) (remaining / 2f) to (remaining - remaining / 2f) else 0f to remaining.toFloat()

/** The Status readout's row padding (top and bottom, each) when there's room to spare. */
const val StatusRowPaddingMax = 10f

/** The tightest the Status rows get; past that the tab scrolls (e.g. very large system fonts). */
const val StatusRowPaddingMin = 3f

/** The Status tab's gaps between its sections, and above and below it. */
data class StatusSpacing(val gapDp: Float, val edgeDp: Float)

val StatusSpacingRoomy = StatusSpacing(gapDp = 12f, edgeDp = 16f)

/** For shorter phones, e.g. an iPhone 13, which came up about 40dp short with roomy spacing. */
val StatusSpacingTight = StatusSpacing(gapDp = 8f, edgeDp = 8f)

/**
 * Roomy, unless the rows would then need less than [StatusRowPaddingMin] to fit; tight spacing buys
 * that room back. [screenDp] is the tab's height, [coreDp] its content with neither row padding nor
 * section gaps (so the answer doesn't flip once the gaps change), [gapCount] the gaps between sections.
 */
fun statusSpacing(screenDp: Float, coreDp: Float, rowCount: Int, gapCount: Int): StatusSpacing {
    val roomy = StatusSpacingRoomy
    val left = screenDp - 2 * roomy.edgeDp - coreDp - gapCount * roomy.gapDp
    return if (left >= StatusRowPaddingMin * 2 * rowCount) roomy else StatusSpacingTight
}

/**
 * The Status readout's row padding on the compact layout, so the tab fits without scrolling —
 * including while the "projector is off" banner takes 88dp above it. [availableDp] is the height
 * the content can use, [otherContentDp] what everything but the readout takes, [rowsNaturalDp]
 * the readout's height with no row padding at all, and [rowCount] its rows (each padded above and
 * below). The leftover is shared out between the rows, within [StatusRowPaddingMin]..Max.
 * Given the screen's [density], rounded down to whole pixels: each edge is laid out in whole
 * pixels, and rounding up 20 edges made the tab 2px too tall to fit (iPhone 15 Pro Max).
 */
fun statusRowPadding(availableDp: Float, otherContentDp: Float, rowsNaturalDp: Float, rowCount: Int, density: Float? = null): Float {
    val padding = ((availableDp - otherContentDp - rowsNaturalDp) / (2 * rowCount))
        .coerceIn(StatusRowPaddingMin, StatusRowPaddingMax)
    return if (density == null) padding else floor(padding * density) / density
}

/**
 * The readout's height without its row padding, from its measured height in pixels. The padding is
 * subtracted as it was laid out — rounded to whole pixels at each row edge — so the result doesn't
 * depend on the padding and the fit settles after one measurement. Subtracting the exact dp value
 * left the rounding in, which nudged the next padding, and the tab shook between two layouts.
 */
fun statusRowsNaturalDp(measuredPx: Int, rowPaddingDp: Float, rowCount: Int, density: Float): Float =
    (measuredPx - (rowPaddingDp * density).roundToInt() * 2 * rowCount) / density
