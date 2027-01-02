package com.metrolist.shared.ui.design.lens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.see_all
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.settings.displayName
import com.metrolist.shared.ui.components.CollectionPreviews
import com.metrolist.shared.ui.components.PlaylistCoverImage
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.stringResource

/** The space between the side menu and what a page shows. */
internal val LensTvPageInset = 24.dp

/** The space between covers. A focused cover lifts over it on a television. */
@Composable
internal fun lensGridGap(): Dp = if (usesLensTvLook()) 20.dp else 12.dp

@Composable
internal fun lensGridRowGap(): Dp = if (usesLensTvLook()) 20.dp else 16.dp

internal val LensTvHeroSize = 204.dp
internal val LensTvTileSize = 132.dp
private val CoverSpacing = 20.dp
private val SeeAllWidth = 168.dp
private val CoverShape = RoundedCornerShape(10.dp)
private const val FOCUSED_SCALE = 1.07f

/** Keeps the focused cover at the start of its row, and the covers after it in view. */
@OptIn(ExperimentalFoundationApi::class)
private class AlignToStart(
    private val inset: Float,
) : BringIntoViewSpec {
    override fun calculateScrollDistance(
        offset: Float,
        size: Float,
        containerSize: Float,
    ): Float = offset - inset
}

/** Leaves room for the heading above a focused row, and moves a row that is cut off at the bottom up to that place. */
@OptIn(ExperimentalFoundationApi::class)
private class KeepHeading(
    private val heading: Float,
    private val margin: Float,
) : BringIntoViewSpec {
    override fun calculateScrollDistance(
        offset: Float,
        size: Float,
        containerSize: Float,
    ): Float = if (offset >= heading && offset + size <= containerSize - margin) 0f else offset - heading
}

/** Scrolls a television page by rows, so the heading of the focused row stays on the screen. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LensTvRowScrolling(
    enabled: Boolean,
    headingSpace: Dp = 112.dp,
    content: @Composable () -> Unit,
) {
    if (!enabled) {
        content()
        return
    }
    val density = LocalDensity.current
    val spec = remember(density, headingSpace) { with(density) { KeepHeading(headingSpace.toPx(), 56.dp.toPx()) } }
    CompositionLocalProvider(LocalBringIntoViewSpec provides spec, content = content)
}

/** One row of covers for a remote. Coming back to the row focuses the cover that had the focus before. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LensTvCoverRow(
    items: List<YTItem>,
    itemKey: (Int, YTItem) -> Any,
    coverSize: Dp,
    horizontalPadding: Dp,
    subtitle: (YTItem) -> String?,
    isItemEnabled: (YTItem) -> Boolean,
    onItemClick: (YTItem) -> Unit,
    onItemLongClick: ((YTItem) -> Unit)?,
    onSeeAll: (() -> Unit)?,
) {
    val density = LocalDensity.current
    val spec = remember(density, horizontalPadding) { with(density) { AlignToStart(horizontalPadding.toPx()) } }
    CompositionLocalProvider(LocalBringIntoViewSpec provides spec) {
        LazyRow(
            state = rememberLazyListState(),
            horizontalArrangement = Arrangement.spacedBy(CoverSpacing),
            contentPadding = PaddingValues(start = horizontalPadding, end = horizontalPadding, top = 8.dp),
            modifier = Modifier.fillMaxWidth().focusRestorer().focusGroup(),
        ) {
            itemsIndexed(items, key = itemKey, contentType = { _, _ -> "tv_cover" }) { _, item ->
                val enabled = !item.isUnavailable && isItemEnabled(item)
                LensTvCover(
                    item = item,
                    size = coverSize,
                    subtitle = subtitle(item) ?: item.artistNames(),
                    enabled = enabled,
                    onClick = { onItemClick(item) },
                    onLongClick = onItemLongClick?.let { handler -> { handler(item) } },
                )
            }
            if (onSeeAll != null) {
                item(key = "see_all", contentType = "tv_see_all") {
                    // Wide enough for the name that appears beside the focused button.
                    Box(Modifier.size(SeeAllWidth, coverSize), contentAlignment = Alignment.CenterStart) {
                        LensTvMenuButton(
                            icon = MetrolistIcons.Outlined.ChevronRight,
                            label = stringResource(Res.string.see_all),
                            selected = true,
                            onClick = onSeeAll,
                            role = Role.Button,
                        )
                    }
                }
            }
        }
    }
}

private fun YTItem.artistNames(): String? =
    when (this) {
        is AlbumItem -> artists?.joinToString { it.displayName }
        is SongItem -> artists.joinToString { it.displayName }
        else -> null
    }?.takeIf(String::isNotBlank)

/** A square cover that grows and gets a light edge while the remote is on it. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LensTvCover(
    item: YTItem,
    size: Dp,
    subtitle: String?,
    enabled: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
) {
    val ambience = LocalLensTvAmbience.current
    val scheme = MaterialTheme.colorScheme
    var focused by remember { mutableStateOf(false) }
    val growth by animateFloatAsState(if (focused) 1f else 0f, MaterialTheme.motionScheme.fastSpatialSpec())
    val isArtist = item is ArtistItem
    val shape = if (isArtist) CircleShape else CoverShape
    Column(
        modifier =
            Modifier
                .width(size)
                .onFocusChanged {
                    focused = it.isFocused
                    if (it.isFocused) ambience?.focusedArtwork = item.thumbnail
                }.graphicsLayer { alpha = if (enabled) 1f else 0.38f }
                .combinedClickable(
                    interactionSource = null,
                    indication = null,
                    enabled = enabled,
                    role = Role.Button,
                    onClick = {
                        CollectionPreviews.record(item)
                        onClick()
                    },
                    onLongClick = onLongClick,
                ),
    ) {
        Box(
            Modifier
                .size(size)
                .graphicsLayer {
                    val scale = 1f + (FOCUSED_SCALE - 1f) * growth
                    scaleX = scale
                    scaleY = scale
                }.shadow(if (focused) 18.dp else 0.dp, shape, clip = false)
                .clip(shape)
                .background(scheme.surfaceContainerHigh),
        ) {
            if (item is PlaylistItem) {
                PlaylistCoverImage(item, Modifier.fillMaxSize())
            } else {
                AsyncImage(
                    url = item.thumbnail,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            }
        }
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
                    .graphicsLayer { translationY = size.toPx() * (FOCUSED_SCALE - 1f) / 2f * growth },
            horizontalAlignment = if (isArtist) Alignment.CenterHorizontally else Alignment.Start,
        ) {
            Text(
                text = item.title,
                color = scheme.onSurface,
                fontSize = 15.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = if (isArtist) TextAlign.Center else TextAlign.Start,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    color = scheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    textAlign = if (isArtist) TextAlign.Center else TextAlign.Start,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** The title of a television page, with what the page can do beside it. */
@Composable
fun LensTvPageHeader(
    title: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    actions: @Composable () -> Unit = {},
) {
    Row(
        modifier = modifier.fillMaxWidth().focusGroup(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LensTitle(title)
        if (detail != null) {
            Text(detail, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        actions()
    }
}
