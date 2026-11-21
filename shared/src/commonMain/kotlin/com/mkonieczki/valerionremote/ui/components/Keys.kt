package com.mkonieczki.valerionremote.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.composed
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mkonieczki.valerionremote.ui.theme.VMote

enum class KeyTone { Rubber, Ok, Power }

/**
 * Whether keys should render dimmed while staying pressable — while the projector is off,
 * unreachable, waking or has failed to wake (see ProjectorAvailability.blocksPresses), provided by
 * MainTabsScaffold around every tab's content, and overridden back to false around the Status
 * tab's Connection card (Disconnect / MAC dialog aren't projector commands, so they stay active).
 * [RubberKey] (every text/icon key except the Power key and the D-pad's OK key) reads it directly;
 * [DPad] and [Rocker] dim their whole disc/body as one group instead (so the backdrop dims along
 * with the arrows/halves, and OK doesn't get dimmed twice); [LevelStepper] dims its level ladder
 * the same way. One CompositionLocal instead of a flag threaded through every call site, so a
 * screen can't forget to pass it.
 */
val LocalKeysDimmed = compositionLocalOf { false }

/** How transparent a dimmed key renders: about 40%, per the approved design. */
const val DimmedKeyAlpha = 0.4f

/** How much a locked setting's keys fade (Gamma, Aspect ratio): still readable, clearly not in use. */
const val LockedKeyAlpha = 0.32f

/** Press state for a key-like surface: the interaction source backing it, and whether it's pressed. */
class KeyPress(val interaction: MutableInteractionSource, val pressed: Boolean)

/** Remembers a [MutableInteractionSource] and tracks whether it is currently pressed. */
@Composable
fun rememberKeyPress(): KeyPress {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    return KeyPress(interaction, pressed)
}

/**
 * A ring around a control while a keyboard has the focus on it (Tab or the arrow keys moved there),
 * so someone using a keyboard can see what Enter will press. A finger or a stylus never gives a
 * control the focus, so the ring never shows for touch. It goes before the clickable in the chain,
 * and before the control's own border so it draws over it, or on a Material control's own modifier
 * (their own focus tint is too faint to see on these themes).
 */
fun Modifier.focusRing(shape: Shape): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    onFocusChanged { focused = it.hasFocus }.then(if (focused) Modifier.border(2.dp, VMote.colors.onBackground, shape) else Modifier)
}

/** A clickable that ticks the haptics on click; the interaction/haptic/clickable wiring shared by every key-like surface. */
fun Modifier.keyClickable(
    press: KeyPress,
    haptics: HapticFeedback,
    enabled: Boolean = true,
    onClick: () -> Unit,
): Modifier = clickable(
    interactionSource = press.interaction,
    indication = null,
    enabled = enabled,
    role = Role.Button,
    onClick = {
        haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
        onClick()
    },
)

/**
 * Like [keyClickable], for keys that repeat while held (D-pad arrows, volume): [onPress] fires
 * the moment the key goes down and [onRelease] when it's let go (see KeyRepeater), so a tap is
 * one press and a hold repeats. A click with no press first (TalkBack's double-tap) presses and
 * releases at once.
 *
 * While held, the tab swipe is off ([LocalSwipeLock]), so a finger drifting sideways can't turn the
 * hold into a swipe. The press is released however it ends: lifting the finger, sliding it off the
 * key (both end the press), or the key leaving the screen while held (e.g. a tab tapped with
 * another finger) — a key left repeating would keep moving the projector.
 */
@Composable
fun Modifier.holdToRepeat(press: KeyPress, onPress: () -> Unit, onRelease: () -> Unit): Modifier {
    val haptics = LocalHapticFeedback.current
    val currentPress by rememberUpdatedState(onPress)
    val currentRelease by rememberUpdatedState(onRelease)
    val swipeLock = LocalSwipeLock.current
    // Whether this press already fired from going down: the click that ends a tap must not fire again.
    val down = remember { booleanArrayOf(false) }
    LaunchedEffect(press.pressed) {
        if (press.pressed) {
            swipeLock.hold(down)
            haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
            down[0] = true
            currentPress()
        } else {
            swipeLock.letGo(down)
            if (down[0]) {
                down[0] = false
                currentRelease()
            }
        }
    }
    DisposableEffect(swipeLock) {
        onDispose {
            swipeLock.letGo(down)
            if (down[0]) {
                down[0] = false
                currentRelease()
            }
        }
    }
    return clickable(
        interactionSource = press.interaction,
        indication = null,
        role = Role.Button,
        onClick = {
            if (!down[0]) {
                haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
                currentPress()
                currentRelease()
            }
        },
    )
}

/**
 * A raised soft-touch key: sinks ~2dp and loses its shadow while pressed, ticks the haptics, and
 * when [active] (the projector's current setting) shows an accent-colored label and ring.
 *
 * [active] is null for a key that isn't a setting (Power, OK, Return, ...): it then carries no
 * selected state, so TalkBack doesn't announce "not selected" on every plain button.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RubberKey(
    onClick: () -> Unit,
    // Long-press action; null keeps the plain tap-only path.
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(10.dp),
    tone: KeyTone = KeyTone.Rubber,
    active: Boolean? = null,
    enabled: Boolean = true,
    // Overrides what TalkBack announces (e.g. a key whose visible label is shortened for space);
    // null leaves it to whatever the content composes (usually a Text picked up automatically).
    contentDescription: String? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = VMote.colors
    val press = rememberKeyPress()
    val pressed = press.pressed
    val haptics = LocalHapticFeedback.current
    val lit = active == true
    val (top, bottom) = when (tone) {
        KeyTone.Rubber -> colors.keyTop to colors.keyBottom
        KeyTone.Ok -> colors.keyOkTop to colors.keyOkBottom
        KeyTone.Power -> colors.powerKeyTop to colors.powerKeyBottom
    }
    val contentColor = when {
        !enabled -> colors.onSurfaceVariant.copy(alpha = 0.4f)
        tone == KeyTone.Power -> colors.onAccent
        lit -> colors.accent
        else -> colors.onBackground
    }
    val edge = if (lit) {
        BorderStroke(1.5.dp, colors.accent)
    } else {
        // The soft highlight along the key's top edge.
        val highlight = if (tone == KeyTone.Power) 0.35f else 0.07f
        BorderStroke(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = highlight), Color.Transparent)))
    }
    val glow = if (lit || tone == KeyTone.Power) colors.accent else Color.Black
    // The Power key never dims — it's the one key that still does something while the projector
    // is off (and it pulses instead on the Remote tab; see RemoteScreen's PowerKey). The OK key
    // (KeyTone.Ok, used only inside DPad) doesn't dim itself either: DPad dims its whole disc
    // (backdrop + arrows + OK) as one group, and dimming OK again here would double it up.
    val dimmed = LocalKeysDimmed.current && tone != KeyTone.Power && tone != KeyTone.Ok

    Box(
        // Keys can be drawn shorter than 48dp (e.g. TextKey's default 36dp), but the touch target
        // never is: this pads the tappable area out to 48dp around the drawn key.
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .then(modifier)
            .alpha(if (dimmed) DimmedKeyAlpha else 1f)
            .offset(y = if (pressed) 2.dp else 0.dp)
            .shadow(elevation = if (pressed) 1.dp else 6.dp, shape = shape, ambientColor = glow, spotColor = glow)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(top, bottom)))
            .focusRing(shape)
            .border(edge, shape)
            .drawWithContent {
                drawContent()
                if (pressed) drawRect(Color.Black.copy(alpha = 0.18f))
            }
            .then(
                if (onLongClick == null) {
                    Modifier.keyClickable(press, haptics, enabled = enabled, onClick = onClick)
                } else {
                    Modifier.combinedClickable(
                        interactionSource = press.interaction,
                        indication = null,
                        enabled = enabled,
                        role = Role.Button,
                        onLongClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLongClick()
                        },
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
                            onClick()
                        },
                    )
                }
            )
            .then(if (active != null) Modifier.semantics { selected = active } else Modifier)
            // clearAndSetSemantics (not a plain .semantics{}) so this replaces what TalkBack would
            // otherwise collect from the content below (e.g. a short visible label) instead of
            // adding to it — without it, a key overriding its description would get announced as
            // both the override and its visible text.
            .then(
                if (contentDescription != null) {
                    Modifier.clearAndSetSemantics { this.contentDescription = contentDescription }
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) { content() }
    }
}

@Composable
fun TextKey(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean? = null,
    height: Dp = 36.dp,
    fontSize: TextUnit = 13.sp,
    onLongClick: (() -> Unit)? = null,
    shrinkToFit: Boolean = false,
) {
    RubberKey(onClick = onClick, onLongClick = onLongClick, modifier = modifier.height(height), active = active) {
        if (shrinkToFit) {
            // Steps down from [fontSize] until the whole label fits, rather than cutting it off.
            BasicText(
                label,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = fontSize, color = LocalContentColor.current),
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = ShrinkToFitMinSize, maxFontSize = fontSize, stepSize = 0.5.sp),
            )
        } else {
            Text(
                label,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = fontSize),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// The smallest a [TextKey] label shrinks to fit; below this it reads worse than cut off.
private val ShrinkToFitMinSize = 9.sp

@Composable
fun RoundIconKey(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    tone: KeyTone = KeyTone.Rubber,
) {
    RubberKey(onClick = onClick, modifier = modifier.size(size), shape = CircleShape, tone = tone) {
        Icon(icon, contentDescription = contentDescription, modifier = Modifier.size(size * 0.42f))
    }
}
