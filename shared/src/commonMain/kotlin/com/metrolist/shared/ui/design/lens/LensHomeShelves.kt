package com.metrolist.shared.ui.design.lens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.deviceconnect.JamWindow
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.app_name
import com.metrolist.shared.generated.resources.jam_open
import com.metrolist.shared.generated.resources.jam_open_desc
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.settings.displayName
import com.metrolist.shared.ui.components.CollectionPreviews
import com.metrolist.shared.ui.components.DesktopHorizontalScrollControls
import com.metrolist.shared.ui.components.PlaylistCoverImage
import com.metrolist.shared.ui.components.focusOutline
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.LensPlayerIcons
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.menu.onSecondaryClick
import com.metrolist.shared.ui.utils.carouselScroll
import com.metrolist.shared.ui.utils.rememberGalleryFlingBehavior
import org.jetbrains.compose.resources.stringResource

private val HeroShape = RoundedCornerShape(14.dp)
private val JamCardShape = RoundedCornerShape(16.dp)
private val HeroWidth = 248.dp
private val HeroHeight = 330.dp

internal val LensTileSize = 156.dp
internal val LensTileSpacing = 14.dp

/** The space between the page edge and everything on the page. */
internal val LensPageInset = 20.dp

/** A row of covers that scrolls freely, each at its full size. */
@Composable
internal fun LensCoverRow(
    items: List<YTItem>,
    itemKey: (Int, YTItem) -> Any,
    horizontalPadding: Dp,
    modifier: Modifier = Modifier,
    content: @Composable (YTItem) -> Unit,
) {
    val state = rememberLazyListState()
    val flingBehavior = rememberGalleryFlingBehavior()
    DesktopHorizontalScrollControls(state) {
        LazyRow(
            state = state,
            horizontalArrangement = Arrangement.spacedBy(LensTileSpacing),
            contentPadding = PaddingValues(horizontal = horizontalPadding),
            flingBehavior = flingBehavior,
            modifier = modifier.fillMaxWidth().carouselScroll(state, flingBehavior),
        ) {
            itemsIndexed(items, key = itemKey, contentType = { _, _ -> "cover" }) { _, item -> content(item) }
        }
    }
}

/** The tall card for the first picks on Home, with its text on the cover. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LensHeroCard(
    item: YTItem,
    subtitle: String?,
    enabled: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .size(HeroWidth, HeroHeight)
                // One layer clips the cover, the shade and the press together.
                .graphicsLayer {
                    alpha = if (enabled) 1f else 0.38f
                    shape = HeroShape
                    clip = true
                }.background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .focusOutline(HeroShape)
                .combinedClickable(
                    enabled = enabled,
                    onClick = {
                        CollectionPreviews.record(item)
                        onClick()
                    },
                    onLongClick = onLongClick,
                ).onSecondaryClick(onLongClick),
        contentAlignment = Alignment.BottomStart,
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
        Box(
            Modifier.fillMaxSize().drawWithCache {
                val shade =
                    Brush.verticalGradient(
                        // Dark enough to hide the title that many playlist covers carry themselves.
                        0.42f to Color.Transparent,
                        0.72f to Color.Black.copy(alpha = 0.62f),
                        1f to Color.Black.copy(alpha = 0.86f),
                    )
                onDrawBehind { drawRect(shade) }
            },
        )
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            val detail = subtitle ?: (item as? AlbumItem)?.artists?.joinToString { it.displayName }
            if (!detail.isNullOrBlank()) {
                Text(
                    text = detail,
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 14.sp,
                    lineHeight = 19.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = item.title,
                color = Color.White,
                fontSize = 18.sp,
                lineHeight = 23.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val count = (item as? PlaylistItem)?.songCount?.takeIf { it != detail }
            if (!count.isNullOrBlank()) {
                Text(
                    text = count,
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 14.sp,
                    lineHeight = 19.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** The wide card for the newest music, with its text above the picture. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LensFeatureCard(
    item: YTItem,
    subtitle: String?,
    enabled: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .width(320.dp)
                .alpha(if (enabled) 1f else 0.38f)
                .focusOutline(HeroShape)
                .combinedClickable(
                    enabled = enabled,
                    interactionSource = null,
                    indication = null,
                    onClick = {
                        CollectionPreviews.record(item)
                        onClick()
                    },
                    onLongClick = onLongClick,
                ).onSecondaryClick(onLongClick),
    ) {
        Text(
            text = subtitle ?: (item as? AlbumItem)?.artists?.joinToString { it.displayName }.orEmpty(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = item.title,
            fontSize = 20.sp,
            lineHeight = 26.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp, bottom = 10.dp),
        )
        val picture =
            Modifier
                .fillMaxWidth()
                .height(210.dp)
                .clip(HeroShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        if (item is PlaylistItem) {
            PlaylistCoverImage(item, picture)
        } else {
            AsyncImage(url = item.thumbnail, contentDescription = null, modifier = picture, contentScale = ContentScale.Crop)
        }
    }
}

/** Opens the jam window from Home. */
@Composable
internal fun LensJamCard(modifier: Modifier = Modifier) {
    Row(
        modifier =
            modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .heightIn(min = 76.dp)
                .clip(JamCardShape)
                .background(MaterialTheme.colorScheme.primaryContainer)
                .focusOutline(JamCardShape)
                .clickable(onClick = JamWindow::open)
                .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        val color = MaterialTheme.colorScheme.onPrimaryContainer
        Icon(LensPlayerIcons.People, contentDescription = null, tint = color, modifier = Modifier.size(28.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(Res.string.jam_open),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = color,
            )
            Text(
                text = stringResource(Res.string.jam_open_desc, stringResource(Res.string.app_name)),
                style = MaterialTheme.typography.bodyMedium,
                color = color,
            )
        }
        Icon(
            MetrolistIcons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(20.dp),
        )
    }
}
