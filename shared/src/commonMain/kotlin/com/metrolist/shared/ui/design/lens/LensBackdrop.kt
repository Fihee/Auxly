package com.metrolist.shared.ui.design.lens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.utils.ContentBackdrop
import com.metrolist.shared.ui.utils.contentBackdropSource
import com.metrolist.shared.ui.utils.rememberContentBackdrop

/** What glass shows through itself. */
@Stable
sealed interface LensBackdrop

/**
 * The content that scrolls below the glass. Glass that cannot draw it shows [still] instead.
 *
 * @param fromPopup Whether the glass is in the window of a menu, sheet or dialog above the content, instead of in the same window.
 */
@Immutable
internal class LiveLensBackdrop(
    val content: ContentBackdrop,
    val still: StillLensBackdrop?,
    val fromPopup: Boolean = false,
) : LensBackdrop {
    fun forPopup() = LiveLensBackdrop(content, still, fromPopup = true)
}

/** Colors that fill the window and stand still, such as a stretched cover. Glass over them never blurs anything. */
@Immutable
internal class StillLensBackdrop(
    val draw: DrawScope.() -> Unit,
) : LensBackdrop

/** The backdrop of [lensGlass], or null where glass has nothing to show and draws a translucent fill. */
val LocalLensBackdrop = compositionLocalOf<LensBackdrop?> { null }

/** The page that menus, sheets and dialogs opened from it show through their glass. */
private val LocalLensPopupBackdrop = compositionLocalOf<LensBackdrop?> { null }

/** Glass for menus, sheets and dialogs. It shows the page below them, and is fuller than a bar so that long text stays easy to read. */
@Composable
fun Modifier.lensPopupGlass(
    shape: Shape,
    tint: Color = Color.Unspecified,
): Modifier {
    val page = LocalLensPopupBackdrop.current ?: LocalLensBackdrop.current
    val backdrop = remember(page) { if (page is LiveLensBackdrop) page.forPopup() else page }
    return lensGlass(
        shape = shape,
        tint = if (tint.isSpecified) tint else lensGlassColor().copy(alpha = PopupFillAlpha),
        backdrop = backdrop,
        blur = PopupBlur,
    )
}

private const val PopupFillAlpha = 0.5f
private val PopupBlur = 14.dp

/**
 * A backdrop that follows live content, captured with [LensBackdropSource].
 *
 * It is the still colors of the playing cover when [enabled] is off, in compatibility mode, in Battery Saver, with Reduce
 * Transparency and on Android versions that cannot blur live content. It is null with high contrast or Disable blur, which want solid bars.
 */
@Composable
fun rememberLensBackdrop(
    enabled: Boolean = true,
    art: LensArt? = LocalLensArt.current,
): LensBackdrop? {
    val content = rememberContentBackdrop(enabled && Settings.shared.allowsLiveBlur)
    val still = rememberLensArtBackdrop(art)
    if (Settings.shared.removesBlur || Settings.shared.usesHighContrast) return null
    return remember(content, still) { if (content == null) still else LiveLensBackdrop(content, still) }
}

/**
 * The content that glass on top of it shows. The glass must be outside of [content], since content cannot draw itself
 * through its own glass: glass inside of it gets the still colors instead.
 */
@Composable
fun LensBackdropSource(
    modifier: Modifier = Modifier,
    backdrop: LensBackdrop? = LocalLensBackdrop.current,
    content: @Composable BoxScope.() -> Unit,
) {
    val live = backdrop as? LiveLensBackdrop
    Box(modifier.contentBackdropSource(live?.content)) {
        val scope = this
        CompositionLocalProvider(
            LocalLensBackdrop provides if (live != null) live.still else backdrop,
            LocalLensPopupBackdrop provides live,
        ) { scope.content() }
    }
}

/** A backdrop that [draw] paints over the size of the window. It works in dialogs too, which cannot see the page behind them. */
@Composable
fun rememberLensStillBackdrop(
    vararg keys: Any?,
    draw: DrawScope.() -> Unit,
): LensBackdrop = remember(*keys) { StillLensBackdrop(draw) }

/** A still backdrop of one brush over the window. */
@Composable
fun rememberLensBrushBackdrop(brush: Brush): LensBackdrop = remember(brush) { StillLensBackdrop { drawRect(brush) } }
