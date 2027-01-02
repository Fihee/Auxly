@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TwoRowsTopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.constants.GridRowSpacing
import com.metrolist.shared.constants.GridTileSpacing
import com.metrolist.shared.constants.SectionGridCells
import com.metrolist.shared.constants.currentGridCells
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.browse
import com.metrolist.shared.generated.resources.loading
import com.metrolist.shared.generated.resources.nothing_to_show
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.BrowseItem
import com.metrolist.shared.model.BrowsePageData
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.HomeSectionLayout
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.canonicalHomeItemId
import com.metrolist.shared.model.homeSectionLayout
import com.metrolist.shared.model.playableSongs
import com.metrolist.shared.ui.LocalIsTv
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.components.GenreCard
import com.metrolist.shared.ui.components.PageBarButton
import com.metrolist.shared.ui.components.RetryButton
import com.metrolist.shared.ui.components.SectionTitle
import com.metrolist.shared.ui.components.YTGridItem
import com.metrolist.shared.ui.components.YTListItem
import com.metrolist.shared.ui.components.images.ImageLoadingPlaceholder
import com.metrolist.shared.ui.components.pageBackIcon
import com.metrolist.shared.ui.components.rememberItemPlayback
import com.metrolist.shared.ui.design.lens.LensBrowseRow
import com.metrolist.shared.ui.design.lens.LensCoverRow
import com.metrolist.shared.ui.design.lens.LensFeatureCard
import com.metrolist.shared.ui.design.lens.LensLibraryRow
import com.metrolist.shared.ui.design.lens.LensPageInset
import com.metrolist.shared.ui.design.lens.LensSectionHeading
import com.metrolist.shared.ui.design.lens.LensTileSize
import com.metrolist.shared.ui.design.lens.LensTitle
import com.metrolist.shared.ui.design.lens.LensTvPageInset
import com.metrolist.shared.ui.design.lens.lensGridGap
import com.metrolist.shared.ui.design.lens.lensGridRowGap
import com.metrolist.shared.ui.design.lens.usesLensLook
import com.metrolist.shared.ui.design.lens.usesLensTvLook
import com.metrolist.shared.ui.tv.tvFocusHighlight
import com.metrolist.shared.ui.utils.DragScrollableGrid
import com.metrolist.shared.ui.utils.desktopArrowScroll
import com.metrolist.shared.utils.isDesktop
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BrowseContent(
    page: BrowsePageData,
    isLoading: Boolean,
    isLoadingMore: Boolean,
    onBackClick: (() -> Unit)?,
    onItemClick: (YTItem, List<SongItem>) -> Unit,
    onItemLongClick: ((YTItem) -> Unit)?,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = page.title,
    hasMore: Boolean = page.continuation != null || page.sections.any { it.continuation != null },
    contentPadding: PaddingValues = PaddingValues(0.dp),
    error: String? = null,
    onRetry: () -> Unit = {},
    loadMoreError: String? = null,
    onLoadMoreRetry: () -> Unit = onLoadMore,
    browseId: String? = null,
    sectionPage: Boolean = false,
    currentSongId: State<String?> = remember { mutableStateOf(null) },
    isPlaying: State<Boolean> = remember { mutableStateOf(false) },
    onArtistClick: ((String) -> Unit)? = null,
    isItemEnabled: (YTItem) -> Boolean = { true },
    headerContent: (@Composable () -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
    songContainer: @Composable (SongItem, @Composable () -> Unit) -> Unit = { _, content -> content() },
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val layoutDirection = LocalLayoutDirection.current
    val isTv = LocalIsTv.current
    val contentFocusRequester = remember { FocusRequester() }
    val contentFocus = if (isTv) Modifier.focusRequester(contentFocusRequester).focusRestorer().focusGroup() else Modifier
    // Phones keep two category cards per row; desktop and TV fit as many as the width allows.
    val fitCategories = isDesktop || isTv
    // Loading and empty states have nothing to focus, so Down keeps the default search (for example to the mini player).
    // Retry buttons for the first page and for a failed next page count as content.
    val hasFocusableContent =
        page.sections.any { it.items.isNotEmpty() } ||
            (error != null && page.sections.isEmpty()) ||
            (hasMore && !isLoadingMore && loadMoreError != null)
    val categoriesOnly =
        page.sections.any { it.items.isNotEmpty() } && page.sections.all { section -> section.items.all { it is BrowseItem } }
    val lensTv = usesLensTvLook()
    val lens = usesLensLook() || lensTv
    // The pages of the side menu show the colors behind them on a television. Pages opened from them cover the page below.
    val showsAmbience = lensTv && onBackClick == null
    val barColor = if (showsAmbience || !lensTv) Color.Transparent else MaterialTheme.colorScheme.surface
    val sideInset =
        when {
            lensTv -> LensTvPageInset
            lens -> LensPageInset
            else -> 16.dp
        }
    val tileSpacing = if (lensTv) lensGridGap() else GridTileSpacing
    val rowSpacing = if (lensTv) lensGridRowGap() else GridRowSpacing
    val backButton: @Composable () -> Unit = {
        if (onBackClick != null) {
            PageBarButton(
                onClick = onBackClick,
                // The grid starts behind this bar, so D-pad focus search never treats it as below.
                modifier =
                    Modifier
                        .padding(start = if (lensTv) LensTvPageInset - 4.dp else 0.dp, end = if (lensTv) 12.dp else 0.dp)
                        .focusProperties { if (isTv && hasFocusableContent) down = contentFocusRequester },
            ) {
                Icon(pageBackIcon(), stringResource(Res.string.back))
            }
        }
    }
    Scaffold(
        modifier =
            modifier
                .then(if (lens && !lensTv) Modifier.background(MaterialTheme.colorScheme.surface) else Modifier)
                // Without a bar that collapses, the connection would take every scroll for itself.
                .then(if (lensTv) Modifier else Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)),
        containerColor = if (showsAmbience || (lens && !lensTv)) Color.Transparent else MaterialTheme.colorScheme.background,
        topBar = {
            if (lensTv || (lens && onBackClick == null)) {
                TopAppBar(
                    title = {
                        LensTitle(
                            title.orEmpty().ifBlank { stringResource(Res.string.browse) },
                            Modifier.padding(start = if (showsAmbience) LensTvPageInset - 16.dp else 0.dp),
                        )
                    },
                    navigationIcon = backButton,
                    actions = actions ?: {},
                    expandedHeight = if (lensTv) 80.dp else TopAppBarDefaults.TopAppBarExpandedHeight,
                    colors =
                        TopAppBarDefaults.topAppBarColors(
                            containerColor = barColor,
                            scrolledContainerColor = barColor,
                        ),
                    // The title of a tab scrolls away with the page.
                    scrollBehavior = scrollBehavior.takeIf { !lensTv },
                )
                return@Scaffold
            }
            TwoRowsTopAppBar(
                expandedHeight = if (lens) 124.dp else 128.dp,
                title = { expanded ->
                    if (lens && expanded) {
                        LensTitle(
                            title.orEmpty().ifBlank { stringResource(Res.string.browse) },
                            Modifier.padding(end = 16.dp, bottom = 14.dp),
                        )
                        return@TwoRowsTopAppBar
                    }
                    Text(
                        title.orEmpty().ifBlank { stringResource(Res.string.browse) },
                        style =
                            if (expanded) {
                                MaterialTheme.typography.headlineMediumEmphasized
                            } else {
                                MaterialTheme.typography.titleLargeEmphasized
                            },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier =
                            if (expanded) {
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = if (categoriesOnly) 6.dp else 0.dp, vertical = 16.dp)
                            } else {
                                Modifier
                            },
                    )
                },
                navigationIcon = backButton,
                scrollBehavior = scrollBehavior,
            )
        },
    ) { scaffoldPadding ->
        val padding =
            PaddingValues(
                start = contentPadding.calculateLeftPadding(layoutDirection),
                top = scaffoldPadding.calculateTopPadding() + contentPadding.calculateTopPadding(),
                end = contentPadding.calculateRightPadding(layoutDirection),
                bottom = scaffoldPadding.calculateBottomPadding() + contentPadding.calculateBottomPadding() + 16.dp,
            )
        when {
            error != null && page.sections.isEmpty() -> {
                Column(
                    Modifier.fillMaxSize().padding(padding).then(contentFocus),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(error, color = MaterialTheme.colorScheme.error)
                    RetryButton(onClick = onRetry)
                }
            }

            isLoading && page.sections.isEmpty() -> {
                val loadingLabel = stringResource(Res.string.loading)
                val isSongList = browseId?.startsWith("VLOL") == true
                DragScrollableGrid(
                    columns = if (sectionPage) SectionGridCells else currentGridCells(),
                    modifier = Modifier.fillMaxSize().semantics { contentDescription = loadingLabel }.then(contentFocus),
                    contentPadding =
                        PaddingValues(
                            start = padding.calculateLeftPadding(layoutDirection) + sideInset,
                            top = padding.calculateTopPadding(),
                            end = padding.calculateRightPadding(layoutDirection) + sideInset,
                            bottom = padding.calculateBottomPadding(),
                        ),
                    horizontalArrangement = Arrangement.spacedBy(tileSpacing),
                    verticalArrangement = Arrangement.spacedBy(rowSpacing),
                    userScrollEnabled = false,
                ) {
                    if (isSongList) {
                        items(12, span = { GridItemSpan(maxLineSpan) }) {
                            Row(
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ImageLoadingPlaceholder(Modifier.size(48.dp).clip(RoundedCornerShape(4.dp)))
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    val density = LocalDensity.current
                                    val titleHeight =
                                        with(density) {
                                            MaterialTheme.typography.bodyMedium.lineHeight
                                                .toDp()
                                        }
                                    val subtitleHeight =
                                        with(density) {
                                            MaterialTheme.typography.labelSmall.lineHeight
                                                .toDp()
                                        }
                                    ImageLoadingPlaceholder(Modifier.fillMaxWidth(0.8f).height(titleHeight))
                                    ImageLoadingPlaceholder(Modifier.fillMaxWidth(0.5f).height(subtitleHeight))
                                }
                            }
                        }
                    } else {
                        repeat(3) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                ImageLoadingPlaceholder(Modifier.padding(vertical = 8.dp).fillMaxWidth(0.55f).height(28.dp))
                            }
                            items(12) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ImageLoadingPlaceholder(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(4.dp)))
                                    ImageLoadingPlaceholder(Modifier.fillMaxWidth(0.8f).height(16.dp))
                                    ImageLoadingPlaceholder(Modifier.fillMaxWidth(0.5f).height(12.dp))
                                }
                            }
                        }
                    }
                }
            }

            page.sections.all { it.items.isEmpty() } && !hasMore && !isLoadingMore -> {
                Box(Modifier.fillMaxSize().padding(padding).then(contentFocus), contentAlignment = Alignment.Center) {
                    Text(stringResource(Res.string.nothing_to_show), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            else -> {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val categorySpacing =
                        when {
                            isDesktop -> GridTileSpacing
                            lensTv -> 12.dp
                            categoriesOnly -> 5.dp
                            else -> 3.dp
                        }
                    val categoryPadding =
                        when {
                            lensTv -> 0.dp
                            categoriesOnly -> 6.dp
                            else -> 22.dp
                        }
                    val categoryInset = categoryPadding + sideInset
                    val categoryWidth =
                        maxWidth - padding.calculateLeftPadding(layoutDirection) - padding.calculateRightPadding(layoutDirection) -
                            categoryInset * 2
                    val categoryColumns =
                        if (fitCategories) {
                            ((categoryWidth + GridTileSpacing) / ((if (lensTv) 180.dp else 240.dp) + GridTileSpacing))
                                .toInt()
                                .coerceAtLeast(
                                    1,
                                )
                        } else {
                            2
                        }
                    val gridState = rememberLazyGridState()
                    DragScrollableGrid(
                        desktopScrollbar = true,
                        state = gridState,
                        columns = if (sectionPage) SectionGridCells else currentGridCells(),
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .padding(horizontal = if (categoriesOnly) sideInset else 0.dp)
                                .desktopArrowScroll(gridState)
                                .then(contentFocus),
                        contentPadding =
                            PaddingValues(
                                start = padding.calculateLeftPadding(layoutDirection) + if (categoriesOnly) 0.dp else sideInset,
                                top = padding.calculateTopPadding(),
                                end = padding.calculateRightPadding(layoutDirection) + if (categoriesOnly) 0.dp else sideInset,
                                bottom = padding.calculateBottomPadding(),
                            ),
                        horizontalArrangement = Arrangement.spacedBy(tileSpacing),
                        verticalArrangement = Arrangement.spacedBy(if (categoriesOnly) categorySpacing else rowSpacing),
                    ) {
                        if (headerContent != null) {
                            item(key = "section_actions", span = { GridItemSpan(maxLineSpan) }) { headerContent() }
                        }
                        val isNewTab = lens && !lensTv && onBackClick == null && !categoriesOnly
                        // The New tab opens with wide pictures of its first albums or playlists.
                        val featured =
                            page.sections.firstOrNull { it.items.isNotEmpty() && it.items.any { item -> item !is BrowseItem } }?.takeIf {
                                isNewTab && it.items.all { item -> item is AlbumItem || item is PlaylistItem }
                            }
                        if (featured != null) {
                            item(key = "featured", span = { GridItemSpan(maxLineSpan) }) {
                                LensCoverRow(
                                    items = featured.items,
                                    itemKey = { index, item -> "featured_${item.id}_$index" },
                                    horizontalPadding = sideInset,
                                    modifier = Modifier.reachPageEdges(sideInset).padding(bottom = 12.dp),
                                ) { item ->
                                    LensFeatureCard(
                                        item = item,
                                        subtitle = homeCardSubtitle(item),
                                        enabled = !item.isUnavailable && isItemEnabled(item),
                                        onClick = { onItemClick(item, emptyList()) },
                                        onLongClick = onItemLongClick?.let { callback -> { callback(item) } },
                                    )
                                }
                            }
                        }
                        page.sections.forEachIndexed { sectionIndex, section ->
                            if (section.items.isEmpty() || section === featured) return@forEachIndexed
                            val songs = section.items.playableSongs()
                            val title = section.title
                            val links = section.items.filterIsInstance<BrowseItem>()
                            if (isNewTab && links.size == section.items.size && links.size > MAX_LINK_ROWS) {
                                item(key = "section_${sectionIndex}_title", span = { GridItemSpan(maxLineSpan) }) {
                                    LensSectionHeading(title, Modifier.padding(vertical = 8.dp))
                                }
                                itemsIndexed(
                                    items = links.chunked(2),
                                    key = { row, _ -> "section_${sectionIndex}_tiles_$row" },
                                    span = { _, _ -> GridItemSpan(maxLineSpan) },
                                    contentType = { _, _ -> "category_tiles" },
                                ) { row, tiles ->
                                    Box(Modifier.reachPageEdges(sideInset)) {
                                        LensBrowseRow(tiles, row * 2, 2) { link -> onItemClick(link, songs) }
                                    }
                                }
                                return@forEachIndexed
                            }
                            if (isNewTab && links.size == section.items.size) {
                                item(key = "section_${sectionIndex}_links", span = { GridItemSpan(maxLineSpan) }) {
                                    Column(Modifier.padding(bottom = 8.dp)) {
                                        if (title.isNotBlank()) LensSectionHeading(title, Modifier.padding(vertical = 8.dp))
                                        links.forEach { link ->
                                            LensLibraryRow(icon = null, label = link.title, onClick = { onItemClick(link, songs) })
                                        }
                                    }
                                }
                                return@forEachIndexed
                            }
                            if (isNewTab && !section.isListStyle && section.items.none { it is SongItem || it is EpisodeItem }) {
                                item(key = "section_${sectionIndex}_shelf", span = { GridItemSpan(maxLineSpan) }) {
                                    Column(Modifier.padding(bottom = 12.dp)) {
                                        if (title.isNotBlank()) LensSectionHeading(title, Modifier.padding(vertical = 10.dp))
                                        LensCoverRow(
                                            items = section.items,
                                            itemKey = { index, item -> "shelf_${item.id}_$index" },
                                            horizontalPadding = sideInset,
                                            modifier = Modifier.reachPageEdges(sideInset),
                                        ) { item ->
                                            CarouselItem(
                                                item,
                                                LensTileSize,
                                                LensTileSize,
                                                false,
                                                isItemEnabled,
                                                { onItemClick(it, songs) },
                                                onItemLongClick,
                                                onArtistClick,
                                                currentSongId,
                                                isPlaying,
                                            )
                                        }
                                    }
                                }
                                return@forEachIndexed
                            }
                            if (section.items.all { it is BrowseItem }) {
                                if (!lensTv || section.title.isNotBlank()) {
                                    item(key = "section_${sectionIndex}_title", span = { GridItemSpan(maxLineSpan) }) {
                                        Text(
                                            section.title,
                                            style = MaterialTheme.typography.headlineSmallEmphasized,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier =
                                                Modifier
                                                    .padding(horizontal = categoryPadding)
                                                    .padding(top = 15.dp, bottom = 10.dp),
                                        )
                                    }
                                }
                                val categoryRows = section.items.chunked(categoryColumns)
                                itemsIndexed(
                                    items = categoryRows,
                                    key = { _, items -> "section_${sectionIndex}_categories_${canonicalHomeItemId(items.first())}" },
                                    span = { _, _ -> GridItemSpan(maxLineSpan) },
                                    contentType = { _, _ -> "category_row" },
                                ) { row, items ->
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = categoryPadding)
                                            .padding(bottom = if (categoriesOnly || isDesktop || lensTv) 0.dp else 3.dp),
                                        horizontalArrangement = Arrangement.spacedBy(categorySpacing),
                                    ) {
                                        items.forEachIndexed { column, item ->
                                            val lastRow = row == categoryRows.lastIndex
                                            GenreCard(
                                                title = item.title,
                                                onClick = { onItemClick(item, songs) },
                                                shape =
                                                    if (lensTv) {
                                                        RoundedCornerShape(16.dp)
                                                    } else {
                                                        RoundedCornerShape(
                                                            topStart = if (row == 0 && column == 0) 12.dp else 5.dp,
                                                            topEnd = if (row == 0 && column == items.lastIndex) 12.dp else 5.dp,
                                                            bottomStart = if (lastRow && column == 0) 12.dp else 5.dp,
                                                            bottomEnd = if (lastRow && column == items.lastIndex) 12.dp else 5.dp,
                                                        )
                                                    },
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                        // Hold the empty columns of a short last row so its cards keep the grid width.
                                        val emptyColumns = categoryColumns - items.size
                                        if (lensTv) {
                                            repeat(emptyColumns) { Spacer(Modifier.weight(1f)) }
                                        } else if (!isDesktop && emptyColumns > 0) {
                                            Spacer(Modifier.weight(emptyColumns.toFloat()))
                                        }
                                    }
                                }
                            } else {
                                if (section.title.isNotBlank() && (page.sections.size > 1 || page.title.isNullOrBlank())) {
                                    item(key = "section_${sectionIndex}_title", span = { GridItemSpan(maxLineSpan) }) {
                                        SectionTitle(
                                            title = section.title,
                                            modifier = Modifier.padding(vertical = 8.dp),
                                        )
                                    }
                                }
                                val layout = section.items.homeSectionLayout()
                                val isList =
                                    if (sectionPage) {
                                        layout == HomeSectionLayout.LIST
                                    } else {
                                        section.isListStyle ||
                                            section.items.all { it is SongItem || it is EpisodeItem }
                                    }
                                val isVideo = sectionPage && layout == HomeSectionLayout.VIDEOS
                                itemsIndexed(
                                    items = section.items,
                                    key = { index, item -> "section_${sectionIndex}_${item.id}_$index" },
                                    span = { _, _ -> GridItemSpan(if (isList || isVideo) maxLineSpan else 1) },
                                    contentType = { _, item -> item::class },
                                ) { _, item ->
                                    val playback by rememberItemPlayback(item.id, currentSongId, isPlaying)
                                    val enabled = !item.isUnavailable && isItemEnabled(item)
                                    val menu = onItemLongClick?.let { callback -> { callback(item) } }
                                    if (isList) {
                                        val row: @Composable () -> Unit = {
                                            YTListItem(
                                                item = item,
                                                onClick = { onItemClick(item, songs) },
                                                onLongClick = menu,
                                                onShowMenu = menu,
                                                onArtistClick = onArtistClick.takeIf { enabled },
                                                isCurrent = playback.isCurrent,
                                                isPlaying = playback.isPlaying,
                                                enabled = enabled,
                                                clickableMetadata = !sectionPage,
                                                modifier = if (sectionPage && !lensTv) Modifier.tvFocusHighlight() else Modifier,
                                            )
                                        }
                                        if (item is SongItem && enabled) songContainer(item, row) else row()
                                    } else {
                                        YTGridItem(
                                            item = item,
                                            onClick = { onItemClick(item, songs) },
                                            onLongClick = menu,
                                            onShowMenu = onItemLongClick,
                                            onArtistClick = onArtistClick.takeIf { enabled },
                                            isCurrent = playback.isCurrent,
                                            isPlaying = playback.isPlaying,
                                            enabled = enabled,
                                            clickableMetadata = !sectionPage,
                                            modifier =
                                                Modifier.fillMaxWidth().then(
                                                    if (sectionPage && !lensTv) Modifier.tvFocusHighlight() else Modifier,
                                                ),
                                            fillWidth = true,
                                            artworkAspectRatio = if (isVideo) 16f / 9f else null,
                                            squareArtwork = sectionPage && !isVideo,
                                            subtitleOverride = if (sectionPage) homeCardSubtitle(item) else null,
                                            showDurationBadge = sectionPage && item is EpisodeItem,
                                            showAlbumYear = true,
                                        )
                                    }
                                }
                            }
                        }
                        if (error != null) {
                            item(key = "browse_error", span = { GridItemSpan(maxLineSpan) }) {
                                Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(error, color = MaterialTheme.colorScheme.error)
                                    RetryButton(onClick = onRetry)
                                }
                            }
                        }
                        if (isLoadingMore || hasMore) {
                            item(key = "browse_more", span = {
                                GridItemSpan(maxLineSpan)
                            }) { LoadMore(isLoadingMore, hasMore, loadMoreError, onLoadMore, onLoadMoreRetry) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadMore(
    isLoadingMore: Boolean,
    hasMore: Boolean,
    error: String?,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
) {
    if (hasMore && !isLoadingMore && error == null) LaunchedEffect(Unit) { onLoadMore() }
    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
        when {
            isLoadingMore -> ContainedLoadingIndicator()
            error != null -> RetryButton(onClick = onRetry)
        }
    }
}

/** More categories than this show as colored tiles, as on the Search tab. */
private const val MAX_LINK_ROWS = 6

/** Lets a row scroll from edge to edge inside a list that keeps [inset] free at both sides. */
private fun Modifier.reachPageEdges(inset: Dp): Modifier =
    layout { measurable, constraints ->
        val extra = inset.roundToPx() * 2
        val placeable =
            measurable.measure(
                constraints.copy(minWidth = constraints.minWidth + extra, maxWidth = constraints.maxWidth + extra),
            )
        layout(constraints.maxWidth, placeable.height) { placeable.place(-extra / 2, 0) }
    }
