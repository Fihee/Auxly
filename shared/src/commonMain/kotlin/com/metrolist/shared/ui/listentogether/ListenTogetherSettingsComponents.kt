@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.listentogether

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.ui.components.CollapsingTopAppBar
import com.metrolist.shared.ui.components.PageBarButton
import com.metrolist.shared.ui.components.controls.LensFlatRowShape
import com.metrolist.shared.ui.components.controls.lensFlatRow
import com.metrolist.shared.ui.components.focusOutline
import com.metrolist.shared.ui.components.pageBackIcon
import com.metrolist.shared.ui.components.pageBackInset
import com.metrolist.shared.ui.design.lens.usesLensLook
import com.metrolist.shared.ui.utils.segmentedGroupShape
import com.metrolist.shared.ui.utils.verticalScrollWithDrag
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSubScreen(
    title: String,
    onNavigateBack: (() -> Unit)?,
    bottomInset: Dp = 0.dp,
    floatingActionButton: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            CollapsingTopAppBar(
                title = title,
                navigationIcon = {
                    if (onNavigateBack != null) {
                        PageBarButton(
                            pageBackIcon(),
                            stringResource(Res.string.back),
                            onClick = onNavigateBack,
                            modifier = Modifier.pageBackInset(),
                        )
                    }
                },
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        scrolledContainerColor =
                            if (usesLensLook()) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
                scrollBehavior = scrollBehavior,
            )
        },
        floatingActionButton = {
            Box(Modifier.padding(bottom = bottomInset)) {
                floatingActionButton()
            }
        },
    ) { paddingValues ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .verticalScrollWithDrag(rememberScrollState())
                    .focusGroup()
                    .padding(top = 16.dp, bottom = 16.dp + bottomInset),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            content()
        }
    }
}

@Composable
internal fun SettingsSubScreenGroup(
    title: String? = null,
    content: @Composable () -> Unit,
) {
    val lens = usesLensLook()
    Column(Modifier.fillMaxWidth().focusGroup()) {
        title?.let {
            Text(
                text = it,
                style =
                    if (lens) {
                        MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    } else {
                        MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium)
                    },
                color = if (lens) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary,
                modifier =
                    Modifier.padding(
                        start = 16.dp,
                        end = 32.dp,
                        top = if (lens) 12.dp else 24.dp,
                        bottom = if (lens) 8.dp else 12.dp,
                    ),
            )
        }
        content()
    }
}

@Composable
internal fun SettingsSubScreenGroup(
    title: String? = null,
    items: List<SettingsSubScreenItem>,
    horizontalPadding: Dp = 16.dp,
) {
    SettingsSubScreenGroup(title) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(if (usesLensLook()) 0.dp else 4.dp),
        ) {
            items.forEachIndexed { index, item ->
                SettingsSubScreenItemRow(
                    item = item,
                    isFirst = index == 0,
                    isLast = index == items.lastIndex,
                    horizontalPadding = horizontalPadding,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SettingsSubScreenItemRow(
    item: SettingsSubScreenItem,
    isFirst: Boolean,
    isLast: Boolean,
    horizontalPadding: Dp = 16.dp,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val lens = usesLensLook()
    val shape = if (lens) LensFlatRowShape else segmentedGroupShape(isFirst, isLast, isPressed)
    val isFocused by interactionSource.collectIsFocusedAsState()
    val backgroundColor by animateColorAsState(
        if (isPressed || isFocused) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
    )

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPadding)
                .then(if (lens) Modifier.lensFlatRow() else Modifier)
                .clip(shape)
                .background(if (lens) Color.Transparent else backgroundColor)
                .focusOutline(shape)
                .clickable(
                    interactionSource = interactionSource,
                    enabled = item.onClick != null,
                    onClick = { item.onClick?.invoke() },
                ).padding(horizontal = 16.dp, vertical = if (lens) 12.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        item.leadingContent?.let {
            it()
            Spacer(Modifier.width(16.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = item.title,
                style =
                    if (lens) {
                        MaterialTheme.typography.bodyLarge
                    } else {
                        MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Medium,
                        )
                    },
            )
            item.description?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item.trailingContent?.let {
            Spacer(Modifier.width(8.dp))
            it()
        }
    }
}

internal data class SettingsSubScreenItem(
    val title: String,
    val description: String? = null,
    val leadingContent: (@Composable () -> Unit)? = null,
    val trailingContent: (@Composable () -> Unit)? = null,
    val onClick: (() -> Unit)? = null,
)
