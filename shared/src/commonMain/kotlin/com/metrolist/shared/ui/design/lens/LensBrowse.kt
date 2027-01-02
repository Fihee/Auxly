package com.metrolist.shared.ui.design.lens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.model.BrowseItem
import com.metrolist.shared.state.GlobalYouTube
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.LocalIsTv
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.navigation.ContentMaxWidth
import com.metrolist.shared.ui.tv.tvFocusHighlight
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

private const val MOODS_AND_GENRES_BROWSE_ID = "FEmusic_moods_and_genres"
private val TileShape = RoundedCornerShape(10.dp)
private val TileColors =
    listOf(
        Color(0xFF1D3E93),
        Color(0xFFAB3D1B),
        Color(0xFF8A2450),
        Color(0xFF0E5E63),
        Color(0xFF4A2A9C),
        Color(0xFF8E2F22),
        Color(0xFF2B5B34),
        Color(0xFF7A4A12),
    )

/** The moods and genres on the Search tab. Kept for as long as the app runs, so opening the tab again costs nothing. */
internal object LensBrowse {
    var categories by mutableStateOf<List<BrowseItem>>(emptyList())
    val covers = mutableStateMapOf<String, String>()
    private val coverRequests = Semaphore(2)
    private var locale: String? = null

    fun key(item: BrowseItem) = "${item.id}|${item.params}"

    suspend fun load() {
        val current = GlobalYouTube.innerTube.locale.let { "${it.hl}:${it.gl}" }
        if (categories.isNotEmpty() && (locale == null || locale == current)) return
        val loaded =
            attempt { GlobalYouTubeRepository.instance.getBrowsePageData(MOODS_AND_GENRES_BROWSE_ID, loadAllPages = false) }
                ?.sections
                .orEmpty()
                .flatMap { it.items }
                .filterIsInstance<BrowseItem>()
                .distinctBy(::key)
        if (loaded.isEmpty()) return
        locale = current
        covers.clear()
        categories = loaded
    }

    /** The first cover inside a category, asked for once and only for tiles that were on screen. */
    suspend fun loadCover(item: BrowseItem) {
        val key = key(item)
        if (key in covers) return
        item.thumbnail?.let {
            covers[key] = it
            return
        }
        coverRequests.withPermit {
            val page = attempt { GlobalYouTubeRepository.instance.getBrowsePageData(item.id, item.params, loadAllPages = false) } ?: return
            covers[key] = page.sections.firstNotNullOfOrNull { section -> section.items.firstNotNullOfOrNull { it.thumbnail } }.orEmpty()
        }
    }

    private suspend fun <T> attempt(block: suspend () -> T): T? =
        try {
            block()
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            null
        }
}

/** One row of category tiles. */
@Composable
internal fun LensBrowseRow(
    items: List<BrowseItem>,
    firstIndex: Int,
    columns: Int,
    onClick: (BrowseItem) -> Unit,
) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Row(
            Modifier.widthIn(max = ContentMaxWidth).fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items.forEachIndexed { index, item ->
                LensBrowseTile(item, TileColors[(firstIndex + index) % TileColors.size], { onClick(item) }, Modifier.weight(1f))
            }
            repeat(columns - items.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun LensBrowseTile(
    item: BrowseItem,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(item) { LensBrowse.loadCover(item) }
    Box(
        modifier
            .height(104.dp)
            .then(if (LocalIsTv.current) Modifier.tvFocusHighlight(TileShape, solid = false) else Modifier)
            .graphicsLayer {
                shape = TileShape
                clip = true
            }.background(color)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        val cover = LensBrowse.covers[LensBrowse.key(item)]
        if (!cover.isNullOrEmpty()) {
            AsyncImage(
                url = cover,
                contentDescription = null,
                modifier =
                    Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 14.dp, y = 8.dp)
                        .size(72.dp)
                        .graphicsLayer {
                            rotationZ = 16f
                            shape = RoundedCornerShape(6.dp)
                            clip = true
                        },
                contentScale = ContentScale.Crop,
            )
        }
        Text(
            text = item.title,
            modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth(0.72f).padding(start = 14.dp, bottom = 12.dp),
            color = Color.White,
            fontSize = 16.sp,
            lineHeight = 19.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
