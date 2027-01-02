@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.design.lens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.done
import com.metrolist.shared.generated.resources.edit_pins
import com.metrolist.shared.generated.resources.edit_sections
import com.metrolist.shared.generated.resources.more_options
import com.metrolist.shared.generated.resources.move_down
import com.metrolist.shared.generated.resources.move_up
import com.metrolist.shared.generated.resources.pins_hint
import com.metrolist.shared.generated.resources.unpin_item
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.displayThumbnailUrl
import com.metrolist.shared.settings.LibraryFilterType
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.initialLibraryFilter
import com.metrolist.shared.settings.libraryRows
import com.metrolist.shared.settings.saveLibraryRows
import com.metrolist.shared.ui.components.DropdownMenu
import com.metrolist.shared.ui.components.PlaylistCoverImage
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.LensIcons
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.navigation.navigationPopupSource
import com.metrolist.shared.ui.theme.rememberReducedMotion
import org.jetbrains.compose.resources.stringResource
import sh.calvin.reorderable.ReorderableColumn
import kotlin.math.roundToInt

/** How the Library is being edited, as in Apple Music: its pinned covers, its sections, or not at all. */
enum class LensLibraryEdit { PINS, SECTIONS }

/** What of the Library is being edited. The buttons for it sit in the bar of the app, the rest in the Library itself. */
object LensLibraryEditor {
    var editing by mutableStateOf<LensLibraryEdit?>(null)
}

/**
 * The button that starts editing the Library, in the bar over it, followed by the [account] button. While editing, one blue
 * check takes their place.
 */
@Composable
fun LensLibraryActions(account: @Composable () -> Unit) {
    if (LensLibraryEditor.editing != null) {
        IconButton(
            onClick = { LensLibraryEditor.editing = null },
            modifier = Modifier.padding(end = 14.dp).size(44.dp),
            shapes = IconButtonDefaults.shapes(),
            colors =
                IconButtonDefaults.iconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
        ) {
            Icon(LensIcons.Check, stringResource(Res.string.done), Modifier.size(24.dp))
        }
        return
    }
    if (Settings.shared.initialLibraryFilter() == LibraryFilterType.ALL) {
        var expanded by remember { mutableStateOf(false) }
        Box(Modifier.padding(end = 10.dp)) {
            IconButton(
                onClick = { expanded = true },
                modifier = Modifier.navigationPopupSource().size(44.dp),
                shapes = IconButtonDefaults.shapes(),
                colors =
                    IconButtonDefaults.iconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
            ) {
                Icon(MetrolistIcons.Default.MoreHoriz, stringResource(Res.string.more_options), Modifier.size(24.dp))
            }
            DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
                listOf(
                    LensLibraryEdit.PINS to Res.string.edit_pins,
                    LensLibraryEdit.SECTIONS to Res.string.edit_sections,
                ).forEach { (edit, label) ->
                    DropdownMenuItem(
                        text = { Text(stringResource(label)) },
                        onClick = {
                            expanded = false
                            LensLibraryEditor.editing = edit
                        },
                    )
                }
            }
        }
    }
    account()
}

/** All sections of the Library: a check shows one, and dragging the handle moves it. */
@Composable
internal fun LensLibrarySections(
    contentPadding: PaddingValues,
    label: @Composable (LibraryFilterType) -> String,
    icon: (LibraryFilterType) -> ImageVector,
) {
    val settings = Settings.shared
    val rows = settings.libraryRows()
    val scheme = MaterialTheme.colorScheme
    val moveUp = stringResource(Res.string.move_up)
    val moveDown = stringResource(Res.string.move_down)

    fun move(
        from: Int,
        to: Int,
    ) = settings.saveLibraryRows(rows.toMutableList().apply { add(to, removeAt(from)) })

    ReorderableColumn(
        list = rows,
        onSettle = ::move,
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding),
    ) { index, row, _ ->
        key(row.filter) {
            ReorderableItem {
                Column(Modifier.background(scheme.surface)) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .toggleable(row.visible, role = Role.Checkbox) { visible ->
                                settings.saveLibraryRows(rows.map { if (it.filter == row.filter) it.copy(visible = visible) else it })
                            }.semantics {
                                customActions =
                                    listOfNotNull(
                                        CustomAccessibilityAction(moveUp) {
                                            move(index, index - 1)
                                            true
                                        }.takeIf { index > 0 },
                                        CustomAccessibilityAction(moveDown) {
                                            move(index, index + 1)
                                            true
                                        }.takeIf { index < rows.lastIndex },
                                    )
                            }.heightIn(min = 54.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .size(25.dp)
                                .clip(CircleShape)
                                .then(
                                    if (row.visible) {
                                        Modifier.background(scheme.onSurface)
                                    } else {
                                        Modifier.border(1.5.dp, scheme.outline, CircleShape)
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (row.visible) Icon(LensIcons.Check, null, Modifier.size(17.dp), tint = scheme.surface)
                        }
                        Icon(icon(row.filter), null, Modifier.size(25.dp), tint = scheme.onSurface)
                        Text(
                            label(row.filter),
                            Modifier.weight(1f),
                            color = scheme.onSurface,
                            fontSize = 19.sp,
                            lineHeight = 24.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Box(Modifier.draggableHandle().size(44.dp), contentAlignment = Alignment.CenterEnd) {
                            Icon(LensIcons.Reorder, null, Modifier.size(25.dp), tint = scheme.outline)
                        }
                    }
                    LensDivider(Modifier.padding(start = 82.dp))
                }
            }
        }
    }
}

private val PinGap = 12.dp
private val PinLineGap = 16.dp
private val PinNameHeight = 28.dp

/**
 * The pinned covers at the top of the Library, [columns] in a row. While [editing], a long press drags a cover to another
 * place, [onMove] saves the new order, and the minus calls [onUnpin]. Otherwise [pin] draws each one with its clicks.
 */
@Composable
internal fun LensPinGrid(
    pins: List<YTItem>,
    columns: Int,
    editing: Boolean,
    onMove: (List<String>) -> Unit,
    onUnpin: (YTItem) -> Unit,
    pin: @Composable (YTItem) -> Unit,
) {
    if (pins.isEmpty()) {
        if (editing) {
            Text(
                stringResource(Res.string.pins_hint),
                Modifier.padding(vertical = 16.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }
    var order by remember(pins) { mutableStateOf(pins) }
    var draggedId by remember { mutableStateOf<String?>(null) }
    var drag by remember { mutableStateOf(Offset.Zero) }
    val save by rememberUpdatedState(onMove)
    val turn = pinTurn(editing)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val cell = (maxWidth - PinGap * (columns - 1)) / columns
        val line = cell + PinNameHeight + PinLineGap
        val step = with(LocalDensity.current) { Offset((cell + PinGap).toPx(), line.toPx()) }
        Box(Modifier.padding(top = PinGap).fillMaxWidth().height(line * ((order.size + columns - 1) / columns))) {
            // The children keep one order, so a cover stays the same element while it is dragged.
            pins.forEach { item ->
                key(item.id) {
                    val index = order.indexOfFirst { it.id == item.id }
                    val place = IntOffset((index % columns * step.x).roundToInt(), (index / columns * step.y).roundToInt())
                    val moving by animateIntOffsetAsState(place, MaterialTheme.motionScheme.defaultSpatialSpec())
                    val dragged = draggedId == item.id
                    Box(
                        Modifier
                            .zIndex(if (dragged) 1f else 0f)
                            .offset { if (dragged) IntOffset(drag.x.roundToInt(), drag.y.roundToInt()) else moving }
                            .width(cell),
                    ) {
                        // The turning layer always holds the same content: Compose fails when a layer turns and gets new content at once.
                        Box(
                            Modifier.graphicsLayer {
                                rotationZ = if (dragged) 0f else turn.value * if (pins.indexOf(item) % 2 == 0) -1f else 1f
                                val scale = if (dragged) 1.06f else 1f
                                scaleX = scale
                                scaleY = scale
                            },
                        ) { pin(item) }
                        if (editing) {
                            // It covers the item, so that a tap does not open it.
                            Box(
                                Modifier.matchParentSize().pointerInput(pins, item.id, step, columns) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = {
                                            val from = order.indexOfFirst { it.id == item.id }
                                            drag = Offset(from % columns * step.x, from / columns * step.y)
                                            draggedId = item.id
                                        },
                                        onDragEnd = {
                                            draggedId = null
                                            save(order.map { it.id })
                                        },
                                        onDragCancel = {
                                            draggedId = null
                                            order = pins
                                        },
                                    ) { change, amount ->
                                        change.consume()
                                        drag += amount
                                        val column = (drag.x / step.x).roundToInt().coerceIn(0, columns - 1)
                                        val row = (drag.y / step.y).roundToInt().coerceAtLeast(0)
                                        val to = (row * columns + column).coerceAtMost(order.lastIndex)
                                        val from = order.indexOfFirst { it.id == item.id }
                                        if (from >= 0 && to != from) order = order.toMutableList().apply { add(to, removeAt(from)) }
                                    }
                                },
                            )
                            UnpinButton { onUnpin(item) }
                        }
                    }
                }
            }
        }
    }
}

/** The covers rock a little while they can be edited, and stand still where motion is reduced. */
@Composable
private fun pinTurn(editing: Boolean): State<Float> {
    if (!editing || rememberReducedMotion() || Settings.shared.usesCompatibilityMode) return remember { mutableFloatStateOf(0f) }
    return rememberInfiniteTransition().animateFloat(
        initialValue = -1.2f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 140, easing = LinearEasing), RepeatMode.Reverse),
    )
}

@Composable
private fun UnpinButton(onClick: () -> Unit) {
    Box(
        Modifier
            .offset(x = (-14).dp, y = (-14).dp)
            .size(44.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(26.dp).clip(CircleShape).background(UnpinColor), contentAlignment = Alignment.Center) {
            Icon(MetrolistIcons.Default.Remove, stringResource(Res.string.unpin_item), Modifier.size(18.dp), tint = Color.White)
        }
    }
}

/** It sits on covers of any color, so it is the same in light and dark. */
private val UnpinColor = Color(0xFF85858B)

/** A pinned item at the top of the Library: its cover with the name below. */
@Composable
internal fun LensPin(pin: YTItem) {
    val cover = Modifier.fillMaxWidth().aspectRatio(1f).clip(if (pin is ArtistItem) CircleShape else RoundedCornerShape(10.dp))
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        if (pin is PlaylistItem) {
            PlaylistCoverImage(pin, cover)
        } else {
            AsyncImage(
                url = pin.displayThumbnailUrl,
                contentDescription = null,
                modifier = cover.background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentScale = ContentScale.Crop,
            )
        }
        Text(
            pin.title,
            Modifier.padding(top = 6.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
