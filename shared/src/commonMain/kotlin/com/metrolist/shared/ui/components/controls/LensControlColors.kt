package com.metrolist.shared.ui.components.controls

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import com.metrolist.shared.ui.design.lens.usesLensLook
import com.metrolist.shared.ui.theme.LensMotion

/** What the buttons of a dialog do, so Lens can set the main one apart without every dialog naming its colors. */
internal enum class DialogActionRole { CONFIRM, DISMISS }

internal val LocalDialogActionRole = staticCompositionLocalOf<DialogActionRole?> { null }

/** The quiet fill of controls and rows. Translucent, so it works on a plain page and on glass alike. */
@Composable
@ReadOnlyComposable
fun lensFill(strong: Boolean = false): Color {
    val dark = MaterialTheme.colorScheme.onSurface.luminance() > 0.5f
    val ink = if (dark) DarkFillInk else LightFillInk
    val alpha = if (dark) 0.2f else 0.11f
    return ink.copy(alpha = if (strong) alpha * 1.8f else alpha)
}

/** They turn into the cool gray of the Lens design, #1E2029 on black and #ECEEF4 on white. */
private val DarkFillInk = Color(0xFF96A0CD)
private val LightFillInk = Color(0xFF52649B)

/** [usual] in the Material look and the quiet fill in the Lens look. */
@Composable
@ReadOnlyComposable
fun quietFill(usual: Color): Color = if (usesLensLook()) lensFill() else usual

/** The saturated accent behind white marks: switches, sliders, check marks and the main button. */
@Composable
@ReadOnlyComposable
fun lensAccentFill(): Color {
    val scheme = MaterialTheme.colorScheme
    // A white accent belongs to pages drawn over a cover, where there is no second tone.
    val onCover = scheme.primary == Color.White
    return if (!onCover && scheme.primary.luminance() > 0.35f) scheme.inversePrimary else scheme.primary
}

@Composable
@ReadOnlyComposable
fun lensOnAccentFill(): Color = if (lensAccentFill().luminance() > 0.5f) MaterialTheme.colorScheme.onPrimary else Color.White

/** How far a press has gone, from 0 at rest to 1 while held. Read it while drawing, so a press never lays anything out again. */
@Composable
fun rememberLensPress(interactionSource: InteractionSource): State<Float> {
    val pressed by interactionSource.collectIsPressedAsState()
    return animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = LensMotion.press(),
        label = "lensPress",
    )
}

/** Grows under the finger and springs back, as Apple's glass buttons do. */
@Composable
fun Modifier.lensPress(
    interactionSource: InteractionSource,
    pressedScale: Float = 1.04f,
    press: State<Float> = rememberLensPress(interactionSource),
): Modifier =
    graphicsLayer {
        val scale = 1f + (pressedScale - 1f) * press.value
        scaleX = scale
        scaleY = scale
    }
