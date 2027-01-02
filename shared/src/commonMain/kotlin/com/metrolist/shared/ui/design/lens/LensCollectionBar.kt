package com.metrolist.shared.ui.design.lens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.go_back
import com.metrolist.shared.ui.components.PageBarButton
import com.metrolist.shared.ui.components.controls.LoadingIndicator
import com.metrolist.shared.ui.components.pageBackIcon
import com.metrolist.shared.ui.navigation.navigationPopupSource
import org.jetbrains.compose.resources.stringResource

/** The height of a [LensCollectionBar] without the system bar above it. */
val LensCollectionBarHeight = 64.dp

/** Lets the cover start beside the round buttons. */
private val BarOverlap = 52.dp

/** How far the page reaches up under a [LensCollectionBar]. On a television the cover starts below it, clear of the focus. */
@Composable
fun lensCollectionBarOverlap(): Dp = if (usesLensTvLook()) 0.dp else BarOverlap

/** A round button at the top right of an album or playlist. Only those that [stay] remain once the cover has scrolled away. */
@Immutable
class LensPageAction(
    val icon: ImageVector,
    val label: String,
    val onClick: () -> Unit,
    val stays: Boolean = false,
    val loading: Boolean = false,
)

/** A plain page, as every Lens page behind the tabs. Outside the Lens look this is a plain box. */
@Composable
internal fun LensPage(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    if (!usesLensLook()) {
        Box(modifier, content = content)
        return
    }
    val scheme = MaterialTheme.colorScheme
    CompositionLocalProvider(LocalContentColor provides scheme.onSurface) {
        Box(Modifier.background(scheme.surface).then(modifier), content = content)
    }
}

/**
 * The round buttons over an album or playlist: back on the left, [actions] below each other on the right, beside the cover.
 * Once [collapsed], the [title] shows between them and the page fades away under it.
 *
 * Draw it beside the [LensBackdropSource] that holds the page, not inside of it.
 */
@Composable
fun LensCollectionBar(
    title: String,
    collapsed: Boolean,
    onBack: () -> Unit,
    actions: List<LensPageAction>,
    modifier: Modifier = Modifier,
    topInset: Dp = 0.dp,
) {
    val surface = MaterialTheme.colorScheme.surface
    val fade by animateFloatAsState(if (collapsed) 1f else 0f, MaterialTheme.motionScheme.defaultEffectsSpec())
    Box(
        modifier
            .fillMaxWidth()
            .drawBehind {
                if (fade > 0f) drawRect(Brush.verticalGradient(0.72f to surface, 1f to surface.copy(alpha = 0f)), alpha = fade)
            }.padding(top = topInset)
            .height(LensCollectionBarHeight)
            .padding(horizontal = if (usesLensTvLook()) LensTvPageInset - 4.dp else 16.dp),
    ) {
        PageBarButton(pageBackIcon(), stringResource(Res.string.go_back), onBack, Modifier.padding(top = 8.dp))
        Text(
            text = title,
            modifier =
                Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 58.dp)
                    .graphicsLayer { alpha = fade },
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        val buttons: @Composable (Modifier) -> Unit = { buttonModifier ->
            val shown = actions.filter { it.stays || !collapsed }
            actions.forEach { action ->
                AnimatedVisibility(action in shown) {
                    PageBarButton(
                        onClick = action.onClick,
                        modifier = buttonModifier.navigationPopupSource(),
                        flat = !collapsed,
                    ) {
                        if (action.loading) {
                            LoadingIndicator(Modifier.size(24.dp).semantics { contentDescription = action.label })
                        } else {
                            Icon(action.icon, action.label)
                        }
                    }
                }
            }
        }
        if (usesLensTvLook()) {
            Row(Modifier.align(Alignment.TopEnd).padding(top = 8.dp)) { buttons(Modifier.padding(start = 12.dp)) }
        } else {
            Column(
                // The buttons below the first one hang out of the bar, over the page.
                Modifier.align(Alignment.TopEnd).wrapContentHeight(Alignment.Top, unbounded = true).padding(top = 8.dp),
            ) { buttons(Modifier.padding(bottom = 10.dp)) }
        }
    }
}

/** The soft shadow under the cover of an album or playlist. A black page shows none. */
@Composable
internal fun Modifier.lensCoverShadow(shape: CornerBasedShape): Modifier =
    if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) {
        this
    } else {
        dropShadow(shape, Shadow(radius = 34.dp, color = Color(0xFF12131C), offset = DpOffset(0.dp, 14.dp), alpha = 0.25f))
    }
