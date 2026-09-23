package com.mkonieczki.valerionremote.ui

// Pure, JVM-testable sizing math for the compact (folded Fold cover, ordinary phone) tab
// layouts: each tab measures its own available height (BoxWithConstraints's maxHeight) and
// shrinks its keys to fill it, rather than using one fixed size that leaves a phone screen half
// empty or forces the Fold's cover screen to scroll. Float dp/sp in and out, no Compose types, so
// this can be exercised from a plain JVM unit test; see .superpowers/sdd/bigger-keys/design.md
// and AdaptiveSizingTest.

/**
 * Scale factor for the compact Remote layout: shrinks (but never grows past 1x) so the whole
 * layout — [remoteFullHeight], the content height at 1x including its own spacing and padding —
 * fits [availableHeight] without needing to scroll. Never shrinks past 0.75x; the Remote's
 * target devices (the Fold's cover screen and ordinary phones) never need it to.
 */
fun remoteScale(availableHeight: Float, remoteFullHeight: Float): Float =
    (availableHeight / remoteFullHeight).coerceIn(0.75f, 1f)

/**
 * Option-key height for a compact Picture/Advanced tab: as tall as fits [keyRows] rows of keys
 * plus [fixedHeight] of surrounding chrome (panel padding, labels, gaps, outer padding) into
 * [availableHeight]. Clamped to 40–52dp; below 40dp the keys stop shrinking and the tab scrolls
 * the rest of the way instead.
 */
fun optionKeyHeight(availableHeight: Float, fixedHeight: Float, keyRows: Int): Float =
    ((availableHeight - fixedHeight) / keyRows).coerceIn(40f, 52f)

/**
 * Option-key label size for [keyHeight]: 13sp at the 40dp floor, growing linearly to 16sp at the
 * 52dp ceiling (and clamped to that range for any height outside it, so callers don't need to
 * pre-clamp).
 */
fun optionKeyLabelSize(keyHeight: Float): Float {
    val t = ((keyHeight - 40f) / (52f - 40f)).coerceIn(0f, 1f)
    return 13f + t * 3f
}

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
