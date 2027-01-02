package com.metrolist.shared.ui.design.lens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.BasicAlertDialog
import com.metrolist.shared.ui.components.controls.Button
import com.metrolist.shared.ui.components.materialFocusOutline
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
        surfaceContainerHighest = tile,
        outline = if (highContrast) Color.White else Color.White.copy(alpha = 0.3f),
        outlineVariant = if (highContrast) muted else Color.White.copy(alpha = 0.12f),
        error = Color(0xFFFFB4A4),
        onError = ink,
    )
}

/** Paints the light once per size. Nothing behind it is blurred, which keeps scrolling smooth on phones. */
private fun Modifier.glow(glow: LensGlow): Modifier =
    drawWithCache {
        val lights: List<DrawScope.() -> Unit> =
            glow.lights.map { light ->
                val center = Offset(size.width * light.center.x, size.height * light.center.y)
                val radius = size.width * light.radii.width
                val stretch = size.height * light.radii.height / radius
                val brush = Brush.radialGradient(listOf(light.color, light.color.copy(alpha = 0f)), center, radius.coerceAtLeast(1f));
                {
                    scale(1f, stretch, center) {
                        drawCircle(brush, radius, center)
                    }
                }
            }
        onDrawBehind {
            drawRect(glow.base)
            lights.forEach { it() }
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
        CompositionLocalProvider(LocalContentColor provides Color.White) {
            Box(modifier.clip(RoundedCornerShape(0.dp)).glow(glow)) { content() }
        }
    }
}

/** A window with the same look as the page. The [footer] stays in sight while the rest scrolls. */
@Composable
internal fun LensGlowDialog(
    glow: LensGlow,
    onDismissRequest: () -> Unit,
    footer: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    BasicAlertDialog(
        onDismissRequest = onDismissRequest,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 24.dp).widthIn(max = 440.dp).fillMaxWidth(),
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        LensGlowSurface(glow, Modifier.clip(RoundedCornerShape(36.dp))) {
            Column(Modifier.fillMaxWidth()) {
                Column(
                    Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScrollWithDrag(rememberScrollState())
                        .padding(20.dp),
                    content = content,
                )
                if (footer != null) Box(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 20.dp)) { footer() }
            }
        }
    }
}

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

/** White with [prominent], and translucent otherwise. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun LensPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    prominent: Boolean = false,
    large: Boolean = false,
    contentColor: Color = if (prominent) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer,
    content: @Composable RowScope.() -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = modifier.materialFocusOutline(CircleShape).then(if (large) Modifier.fillMaxWidth().heightIn(min = 48.dp) else Modifier),
        shapes = ButtonDefaults.shapes(),
        colors =
            ButtonDefaults.buttonColors(
                containerColor = if (prominent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
                contentColor = contentColor,
            ),
        contentPadding = PaddingValues(horizontal = 15.dp, vertical = 8.dp),
    ) { ProvideTextStyle(LocalTextStyle.current.copy(fontWeight = FontWeight.Bold)) { content() } }
}

/** The round translucent buttons at the top of the page. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun LensRoundButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IconButton(
        onClick = onClick,
        modifier = modifier.size(40.dp).materialFocusOutline(CircleShape),
        shapes = IconButtonDefaults.shapes(),
        colors =
            IconButtonDefaults.iconButtonColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ),
    ) { Icon(icon, label, Modifier.size(24.dp)) }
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
