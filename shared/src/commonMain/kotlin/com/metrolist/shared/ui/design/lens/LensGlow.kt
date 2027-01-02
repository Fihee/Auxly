package com.metrolist.shared.ui.design.lens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.BasicAlertDialog
import com.metrolist.shared.ui.components.controls.Button
import com.metrolist.shared.ui.components.materialFocusOutline
import com.metrolist.shared.ui.utils.rememberContentBackdrop
import com.metrolist.shared.ui.utils.verticalScrollWithDrag

/** One soft light of a [LensGlow]. Its center and radii are shares of the page. */
internal class LensLight(
    val color: Color,
    val center: Offset,
    val radii: Size,
)

/** A page with its own colored light behind translucent cards, like the player. It looks the same in light and dark mode. */
internal enum class LensGlow(
    val base: Color,
    val ink: Color,
    val lights: List<LensLight>,
) {
    JAM(
        base = Color(0xFF1C0B07),
        ink = Color(0xFF2B0F08),
        lights =
            listOf(
                LensLight(Color(0xFF4B1A10), Offset(0f, 0.6f), Size(0.9f, 0.6f)),
                LensLight(Color(0xFF8A3B18), Offset(0.8f, 0f), Size(1.2f, 0.6f)),
            ),
    ),

    /** Blue, so the microphone is never mistaken for a jam. */
    KARAOKE_MIC(
        base = Color(0xFF0D0C22),
        ink = Color(0xFF23215A),
        lights = listOf(LensLight(Color(0xFF3C3A86), Offset(0.5f, 0f), Size(1.1f, 0.6f))),
    ),
}

private fun LensGlow.colorScheme(highContrast: Boolean): ColorScheme {
    val muted = if (highContrast) Color.White else Color.White.copy(alpha = 0.82f)
    val tile = Color.White.copy(alpha = 0.15f)
    return darkColorScheme(
        primary = Color.White,
        onPrimary = ink,
        primaryContainer = tile,
        onPrimaryContainer = Color.White,
        secondary = Color.White,
        onSecondary = ink,
        secondaryContainer = tile,
        onSecondaryContainer = Color.White,
        background = base,
        onBackground = Color.White,
        surface = base,
        onSurface = Color.White,
        surfaceVariant = base,
        onSurfaceVariant = muted,
        // The body of the glass.
        surfaceContainerHigh = lerp(lights.last().color, Color.White, 0.2f),
        surfaceContainerHighest = tile,
        outline = if (highContrast) Color.White else Color.White.copy(alpha = 0.3f),
        outlineVariant = if (highContrast) muted else Color.White.copy(alpha = 0.12f),
        error = Color(0xFFFFB4A4),
        onError = ink,
    )
}

private fun DrawScope.drawGlow(glow: LensGlow) {
    drawRect(glow.base)
    glow.lights.forEach { light ->
        val center = Offset(size.width * light.center.x, size.height * light.center.y)
        val radius = (size.width * light.radii.width).coerceAtLeast(1f)
        val brush = Brush.radialGradient(listOf(light.color, light.color.copy(alpha = 0f)), center, radius)
        scale(1f, size.height * light.radii.height / radius, center) { drawCircle(brush, radius, center) }
    }
}

/** The colored page and its colors: white marks the main action, and everything else is translucent. */
@Composable
internal fun LensGlowSurface(
    glow: LensGlow,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val highContrast = Settings.shared.usesHighContrast
    MaterialTheme(colorScheme = remember(glow, highContrast) { glow.colorScheme(highContrast) }) {
        val still = remember(glow) { StillLensBackdrop { drawGlow(glow) } }
        CompositionLocalProvider(
            LocalContentColor provides Color.White,
            LocalLensGlow provides glow,
            LocalLensBackdrop provides still.takeUnless { highContrast || Settings.shared.removesBlur },
        ) {
            Box(modifier.clipToBounds().drawBehind { drawGlow(glow) }) { content() }
        }
    }
}

private val LocalLensGlow = staticCompositionLocalOf { LensGlow.JAM }

/** The room that [LensGlowLayout] leaves for the buttons at its top. */
internal val LensTopButtonsHeight = 64.dp

/**
 * Scrolls [content] below the glass buttons at its [top] and [bottom], inside a [LensGlowSurface].
 *
 * The glass bends what passes below it. Without live blur, it shows the light of the page instead.
 */
@Composable
internal fun LensGlowLayout(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(20.dp),
    maxWidth: Dp = Dp.Unspecified,
    top: (@Composable RowScope.() -> Unit)? = null,
    bottom: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val glow = LocalLensGlow.current
    val live = rememberContentBackdrop(enabled = true)
    val still = LocalLensBackdrop.current as? StillLensBackdrop
    val backdrop = remember(still, live) { if (still == null || live == null) still else LiveLensBackdrop(live, still) }
    val density = LocalDensity.current
    var bottomHeight by remember { mutableStateOf(0.dp) }
    val sides =
        Modifier.padding(
            start = padding.calculateStartPadding(LocalLayoutDirection.current),
            end = padding.calculateEndPadding(LocalLayoutDirection.current),
        )
    CompositionLocalProvider(LocalLensBackdrop provides backdrop) {
        Box {
            // A page that is shorter than the screen still gives the glass its light all the way down.
            Box(modifier, propagateMinConstraints = true) {
                LensBackdropSource {
                    Box(Modifier.matchParentSize().drawBehind { drawGlow(glow) })
                    Box(
                        Modifier.fillMaxWidth().verticalScrollWithDrag(rememberScrollState()),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        Column(
                            Modifier
                                .widthIn(max = maxWidth)
                                .fillMaxWidth()
                                .then(sides)
                                .padding(
                                    top = padding.calculateTopPadding(),
                                    bottom = padding.calculateBottomPadding() + if (bottom == null) 0.dp else bottomHeight + 16.dp,
                                ),
                            content = content,
                        )
                    }
                }
            }
            Box(Modifier.matchParentSize(), contentAlignment = Alignment.TopCenter) {
                if (top != null) {
                    Row(
                        Modifier
                            .widthIn(max = maxWidth)
                            .fillMaxWidth()
                            .then(sides)
                            .padding(top = padding.calculateTopPadding())
                            .height(LensTopButtonsHeight),
                        verticalAlignment = Alignment.CenterVertically,
                        content = top,
                    )
                }
                if (bottom != null) {
                    Box(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .widthIn(max = maxWidth)
                            .fillMaxWidth()
                            .then(sides)
                            .padding(bottom = padding.calculateBottomPadding())
                            .onSizeChanged { bottomHeight = with(density) { it.height.toDp() } },
                        contentAlignment = Alignment.Center,
                    ) { bottom() }
                }
            }
        }
    }
}

/** A window with the same look as the page. */
@Composable
internal fun LensGlowDialog(
    glow: LensGlow,
    onDismissRequest: () -> Unit,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(36.dp)
    BasicAlertDialog(
        onDismissRequest = onDismissRequest,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 24.dp).widthIn(max = 440.dp).fillMaxWidth(),
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        LensGlowSurface(glow, Modifier.clip(shape)) {
            Box(Modifier.border(lensGlassBorder(), shape)) { content() }
        }
    }
}

/** Plain, because glass belongs to what floats over the page. */
@Composable
internal fun LensGlassCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = Color.White.copy(alpha = 0.11f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(contentPadding), content = content)
    }
}

/** White with [prominent], and translucent otherwise. Use [glass] only where it floats over the page. */
@Composable
internal fun LensPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    prominent: Boolean = false,
    large: Boolean = false,
    glass: Boolean = false,
    contentColor: Color = if (prominent) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer,
    content: @Composable RowScope.() -> Unit,
) {
    Button(
        onClick = onClick,
        modifier =
            modifier
                .materialFocusOutline(CircleShape)
                .then(if (large) Modifier.fillMaxWidth().heightIn(min = 50.dp) else Modifier)
                .then(if (glass) Modifier.lensGlass(CircleShape) else Modifier),
        shape = CircleShape,
        colors =
            ButtonDefaults.buttonColors(
                containerColor =
                    when {
                        glass -> Color.Transparent
                        prominent -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.secondaryContainer
                    },
                contentColor = contentColor,
            ),
        contentPadding = PaddingValues(horizontal = 15.dp, vertical = 8.dp),
    ) { ProvideTextStyle(LocalTextStyle.current.copy(fontWeight = FontWeight.Bold)) { content() } }
}

/** One piece of glass for the buttons that float at the top of the page. */
@Composable
internal fun LensTopButtons(
    modifier: Modifier = Modifier,
    buttons: @Composable RowScope.() -> Unit,
) {
    // The account button of the app brings its own fill, which would put a second circle on the glass.
    MaterialTheme(colorScheme = MaterialTheme.colorScheme.copy(primaryContainer = Color.Transparent)) {
        Row(modifier.height(48.dp).lensGlass(CircleShape), verticalAlignment = Alignment.CenterVertically, content = buttons)
    }
}

@Composable
internal fun LensTopButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IconButton(onClick = onClick, modifier = modifier.size(48.dp).materialFocusOutline(CircleShape), shape = CircleShape) {
        Icon(icon, label, Modifier.size(24.dp))
    }
}

/** The square behind a row's icon. A [strong] one is white and marks the main choice. */
@Composable
internal fun LensIconTile(
    icon: ImageVector,
    strong: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier =
            Modifier
                .size(if (strong) 50.dp else 38.dp)
                .background(
                    if (strong) scheme.primary else scheme.secondaryContainer,
                    RoundedCornerShape(if (strong) 16.dp else 12.dp),
                ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            null,
            Modifier.size(if (strong) 26.dp else 20.dp),
            tint = if (strong) scheme.onPrimary else scheme.onSecondaryContainer,
        )
    }
}
