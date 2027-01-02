package com.metrolist.shared.ui.design.lens

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.metrolist.shared.ui.components.BasicAlertDialog
import com.metrolist.shared.ui.components.controls.Button
import com.metrolist.shared.ui.components.controls.lensAccentFill
import com.metrolist.shared.ui.components.controls.lensFill
import com.metrolist.shared.ui.components.controls.lensOnAccentFill
import com.metrolist.shared.ui.components.controls.lensPress
import com.metrolist.shared.ui.components.controls.rememberLensPress
import com.metrolist.shared.ui.components.materialFocusOutline
import com.metrolist.shared.ui.utils.verticalScrollWithDrag

/** The room that [LensFloatingLayout] leaves for the buttons at its top. */
internal val LensTopButtonsHeight = 64.dp

/** Scrolls [content] over a plain [background], below the glass buttons at its [top] and [bottom]. The glass bends what passes below it. */
@Composable
internal fun LensFloatingLayout(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(20.dp),
    maxWidth: Dp = Dp.Unspecified,
    background: Color = MaterialTheme.colorScheme.surface,
    top: (@Composable RowScope.() -> Unit)? = null,
    bottom: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val backdrop = rememberLensBackdrop(usesLensLook(), null)
    val density = LocalDensity.current
    var bottomHeight by remember { mutableStateOf(0.dp) }
    val sides =
        Modifier.padding(
            start = padding.calculateStartPadding(LocalLayoutDirection.current),
            end = padding.calculateEndPadding(LocalLayoutDirection.current),
        )
    CompositionLocalProvider(LocalLensBackdrop provides backdrop) {
        Box {
            // The background fills a page that is longer than its content, so the glass at the bottom has it behind.
            Box(modifier, propagateMinConstraints = true) {
                LensBackdropSource {
                    Box(Modifier.matchParentSize().background(background))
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

/** A plain window for a [LensFloatingLayout], which draws its background. */
@Composable
internal fun LensPanelDialog(
    onDismissRequest: () -> Unit,
    content: @Composable () -> Unit,
) {
    BasicAlertDialog(
        onDismissRequest = onDismissRequest,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 24.dp).widthIn(max = 440.dp).fillMaxWidth(),
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(36.dp),
            color = lensPanelColor(),
            contentColor = MaterialTheme.colorScheme.onSurface,
            content = content,
        )
    }
}

@Composable
internal fun lensPanelColor(): Color = MaterialTheme.colorScheme.surfaceContainerHigh.compositeOver(MaterialTheme.colorScheme.surface)

/** Flat, because glass belongs to what floats over the page. */
@Composable
internal fun LensCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = lensFill(),
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(Modifier.padding(contentPadding), content = content)
    }
}

/** Apple's glass buttons grow by about a tenth. A button as wide as the page has less room. */
private const val PRESSED_SCALE = 1.1f
private const val LARGE_PRESSED_SCALE = 1.03f
private const val DISABLED_ALPHA = 0.45f

/** In the accent color with [prominent], and a quiet fill otherwise. Use [glass] only where it floats over the page. */
@Composable
internal fun LensPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    prominent: Boolean = false,
    large: Boolean = false,
    glass: Boolean = false,
    enabled: Boolean = true,
    contentColor: Color = if (prominent) lensOnAccentFill() else MaterialTheme.colorScheme.onSurface,
    content: @Composable RowScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val press = rememberLensPress(interactionSource)
    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        modifier =
            modifier
                .lensPress(interactionSource, if (large) LARGE_PRESSED_SCALE else PRESSED_SCALE, press)
                .materialFocusOutline(CircleShape)
                .then(if (large) Modifier.fillMaxWidth().heightIn(min = 50.dp) else Modifier)
                .then(if (glass) Modifier.lensGlass(CircleShape, light = { press.value }) else Modifier),
        shape = CircleShape,
        colors =
            ButtonDefaults.buttonColors(
                disabledContainerColor = if (prominent) lensAccentFill().copy(alpha = DISABLED_ALPHA) else lensFill(),
                disabledContentColor = contentColor.copy(alpha = DISABLED_ALPHA),
                containerColor =
                    when {
                        glass -> Color.Transparent
                        prominent -> lensAccentFill()
                        else -> lensFill()
                    },
                contentColor = contentColor,
            ),
        contentPadding = PaddingValues(horizontal = 15.dp, vertical = 8.dp),
    ) { ProvideTextStyle(LocalTextStyle.current.copy(fontWeight = FontWeight.Bold)) { content() } }
}

/** A round piece of glass that floats at the top of the page. */
@Composable
internal fun LensTopButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val press = rememberLensPress(interactionSource)
    IconButton(
        onClick = onClick,
        modifier =
            modifier
                .size(44.dp)
                .lensPress(interactionSource, PRESSED_SCALE, press)
                .materialFocusOutline(CircleShape)
                .lensGlass(CircleShape, light = { press.value }),
        interactionSource = interactionSource,
        shape = CircleShape,
    ) {
        Icon(icon, label, Modifier.size(24.dp))
    }
}

/** The square behind a row's icon. A [strong] one has the accent color and marks the main choice. */
@Composable
internal fun LensIconTile(
    icon: ImageVector,
    strong: Boolean = false,
    large: Boolean = strong,
    color: Color = if (strong) lensAccentFill() else lensFill(),
    contentColor: Color = if (strong) lensOnAccentFill() else MaterialTheme.colorScheme.onSurface,
) {
    Box(
        modifier =
            Modifier
                .size(if (large) 50.dp else 38.dp)
                .background(
                    color,
                    RoundedCornerShape(if (large) 16.dp else 12.dp),
                ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            null,
            Modifier.size(if (large) 26.dp else 20.dp),
            tint = contentColor,
        )
    }
}
