package com.metrolist.shared.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.go_back
import com.metrolist.shared.generated.resources.more_options
import com.metrolist.shared.ui.design.lens.LensTvPageInset
import com.metrolist.shared.ui.design.lens.lensGlass
import com.metrolist.shared.ui.design.lens.usesLensLook
import com.metrolist.shared.ui.design.lens.usesLensTvLook
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.navigation.navigationPopupSource
import com.metrolist.shared.ui.tv.tvFocusHighlight
import org.jetbrains.compose.resources.stringResource

val CollectionHeaderHorizontalPadding = 16.dp

/** The space beside the song rows, which have 8 dp of their own. Lens draws no card around them, so the covers meet the page edge. */
@Composable
internal fun songRowHorizontalPadding(): Dp = if (usesLensLook()) 8.dp else CollectionHeaderHorizontalPadding

internal fun mediumCollectionArtworkSize(
    contentWidth: Dp,
    contentHeight: Dp,
): Dp =
    minOf(
        256.dp,
        (contentWidth - CollectionHeaderHorizontalPadding * 2 - 24.dp) * 0.4f,
        // Lazy headers have unbounded height; use the viewport to leave room for songs.
        contentHeight.coerceAtLeast(0.dp) * 0.4f,
    )

/** How much of the page the cover takes in Lens, where it sits centered above the title. */
private const val LENS_COVER_WIDTH = 0.66f
private val LensCoverMaxWidth = 260.dp

/** Leaves room for the title and the buttons below the cover on a television. */
private val LensTvCoverWidth = 220.dp

/** Keeps Play and Shuffle together under the cover on wide pages. */
internal val LensHeaderActionsMaxWidth = 440.dp

@Composable
internal fun Modifier.collectionCoverWidth(isWide: Boolean): Modifier =
    if (usesLensTvLook()) {
        widthIn(max = LensTvCoverWidth).fillMaxWidth()
    } else if (usesLensLook() && !isWide) {
        fillMaxWidth(LENS_COVER_WIDTH).wrapContentWidth().widthIn(max = LensCoverMaxWidth).fillMaxWidth()
    } else {
        fillMaxWidth()
    }

@Composable
fun collectionTitleStyle(): TextStyle =
    if (usesLensLook()) {
        MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    } else {
        MaterialTheme.typography.headlineMediumEmphasized
    }

@Composable
internal fun collectionSectionStyle(): TextStyle =
    MaterialTheme.typography.titleLargeEmphasized.let { if (usesLensLook()) it.copy(fontWeight = FontWeight.Bold) else it }

@Composable
fun collectionCreatorStyle(): TextStyle =
    if (usesLensLook()) {
        MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Normal, textAlign = TextAlign.Center)
    } else {
        MaterialTheme.typography.titleLarge
    }

@Composable
fun collectionCoverShape(): RoundedCornerShape = RoundedCornerShape(if (usesLensLook()) 12.dp else 28.dp)

fun collectionInfoCardShape(): RoundedCornerShape = RoundedCornerShape(20.dp)

@Composable
internal fun CollectionHeader(
    isWide: Boolean,
    isMedium: Boolean,
    modifier: Modifier = Modifier,
    mediumArtworkSize: Dp = 176.dp,
    artwork: @Composable (Modifier, Dp) -> Unit,
    actions: @Composable (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val headerModifier =
        when {
            isWide -> Modifier.fillMaxWidth()
            isMedium -> Modifier.fillMaxWidth().padding(horizontal = CollectionHeaderHorizontalPadding, vertical = 16.dp)
            else -> Modifier.fillMaxWidth().padding(horizontal = CollectionHeaderHorizontalPadding).padding(vertical = 8.dp)
        }
    Column(modifier.then(headerModifier)) {
        if (isMedium && !isWide) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                artwork(Modifier.size(mediumArtworkSize), 16.dp)
                CollectionInfoCard(Modifier.weight(1f), content)
            }
        } else {
            if (usesLensLook()) {
                artwork(
                    Modifier
                        .align(Alignment.CenterHorizontally)
                        .collectionCoverWidth(isWide)
                        .aspectRatio(1f),
                    12.dp,
                )
            } else {
                artwork(Modifier.fillMaxWidth().aspectRatio(1f), if (isWide) 20.dp else 28.dp)
            }
            Spacer(Modifier.height(16.dp))
            CollectionInfoCard(content = content)
        }
        actions?.let {
            Spacer(Modifier.height(16.dp))
            it()
        }
    }
}

@Composable
fun CollectionInfoCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (usesLensLook()) {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            content = content,
        )
        return
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = collectionInfoCardShape(),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(modifier = Modifier.padding(16.dp), content = content)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DetailBackButton(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PageBarButton(
        icon = pageBackIcon(),
        contentDescription = stringResource(Res.string.go_back),
        onClick = onBackClick,
        modifier = modifier.padding(start = if (usesLensTvLook()) LensTvPageInset else 8.dp, top = if (usesLensTvLook()) 18.dp else 8.dp),
    )
}

@Composable
fun pageBackIcon(): ImageVector =
    if (usesLensLook()) MetrolistIcons.AutoMirrored.Filled.KeyboardArrowLeft else MetrolistIcons.AutoMirrored.Filled.ArrowBack

/** Lines the back button of a page up with the content below it on a television, and keeps its focus clear of the title. */
@Composable
fun Modifier.pageBackInset(): Modifier = if (usesLensTvLook()) padding(start = LensTvPageInset - 4.dp, end = 12.dp) else this

/** The same for the last button on the other side. */
@Composable
fun Modifier.pageActionInset(): Modifier = if (usesLensTvLook()) padding(end = LensTvPageInset - 8.dp) else this

/** A button in the top corner of a page. Lens draws it as a round glass button. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PageBarButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PageBarButton(onClick, modifier) { Icon(icon, contentDescription) }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PageBarButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val lens = usesLensLook()
    IconButton(
        onClick = onClick,
        modifier = modifier.then(if (lens) Modifier.size(44.dp).lensGlass(CircleShape) else Modifier).tvFocusHighlight(CircleShape),
        shapes = IconButtonDefaults.shapes(),
        colors =
            if (lens) {
                IconButtonDefaults.iconButtonColors(
                    containerColor = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                )
            } else {
                IconButtonDefaults.iconButtonColors()
            },
        content = content,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CollectionHeaderNavigation(
    onBackClick: (() -> Unit)?,
    onMoreOptions: (() -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    selectionControls: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val navigationVisible = selectionControls == null && onBackClick != null
    val barHeight = if (usesLensTvLook()) 80.dp else 64.dp
    Column(Modifier.fillMaxSize()) {
        selectionControls?.invoke()
        // One call site for the content, so starting a selection keeps its state and the focused song.
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Box(Modifier.padding(top = if (navigationVisible) barHeight else 0.dp)) { content() }
            if (navigationVisible) {
                if (title != null) {
                    Box(Modifier.fillMaxWidth().height(barHeight), contentAlignment = Alignment.CenterStart) { title() }
                }
                DetailBackButton(onBackClick)
                if (onMoreOptions != null) {
                    PageBarButton(
                        icon = MetrolistIcons.Default.MoreVert,
                        contentDescription = stringResource(Res.string.more_options),
                        onClick = onMoreOptions,
                        modifier =
                            Modifier
                                .align(
                                    Alignment.TopEnd,
                                ).padding(end = if (usesLensTvLook()) LensTvPageInset else 8.dp, top = (barHeight - 44.dp) / 2)
                                .navigationPopupSource(),
                    )
                }
            }
        }
    }
}
