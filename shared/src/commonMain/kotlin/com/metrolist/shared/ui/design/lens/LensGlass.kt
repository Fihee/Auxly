package com.metrolist.shared.ui.design.lens

import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.LocalIsTv

/** Whether shared screens use the Lens look. Where television differs, ask [usesLensTvLook] first. */
@Composable
@ReadOnlyComposable
fun usesLensLook(): Boolean = Settings.shared.usesLensLook

/** Whether the Lens look is drawn for a television: clear glass over the colors of a cover. */
@Composable
@ReadOnlyComposable
fun usesLensTvLook(): Boolean = Settings.shared.usesLensLook && LocalIsTv.current

/** The fill of the floating bars. Opaque, because blurring live content behind them on every scrolled frame is too slow on phones. */
@Composable
fun lensGlassColor(): Color {
    val scheme = MaterialTheme.colorScheme
    return if (scheme.surface.luminance() < 0.5f) scheme.surfaceContainerHigh else scheme.surface
}

/** The light that catches the upper edge of the glass and fades toward the lower one. */
@Composable
fun lensGlassBorder(): BorderStroke {
    val scheme = MaterialTheme.colorScheme
    val colors =
        if (scheme.surface.luminance() < 0.5f) {
            listOf(Color.White.copy(alpha = 0.28f), Color.White.copy(alpha = 0.1f))
        } else {
            listOf(Color.Black.copy(alpha = 0.06f), Color.Black.copy(alpha = 0.12f))
        }
    return BorderStroke(0.5.dp, Brush.verticalGradient(colors))
}

/** The shadow under the floating bars. Dark pages get none: it would not show there, yet every scrolled frame would blur it again. */
@Composable
fun lensGlassElevation(): Dp = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) 0.dp else 8.dp
