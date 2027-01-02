package com.metrolist.shared.ui.design.lens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.ui.components.controls.lensFill
import com.metrolist.shared.ui.settings.SettingsPageId

/** The colored tile behind a white icon, as in the settings of an iPhone. */
@Composable
fun LensIconTile(
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 30.dp,
    icon: @Composable () -> Unit,
) {
    val fill = remember(color) { Brush.verticalGradient(listOf(lerp(color, Color.White, 0.18f), color)) }
    Box(modifier.size(size).background(fill, RoundedCornerShape(size * 0.3f)), contentAlignment = Alignment.Center) { icon() }
}

/** Apple's system colors. Each page keeps its own, so it can be found by color. */
object LensTileColors {
    val Red = Color(0xFFFF453A)
    val Orange = Color(0xFFFF9500)
    val Green = Color(0xFF30B858)
    val Teal = Color(0xFF2BAFC4)
    val Blue = Color(0xFF0A84FF)
    val Indigo = Color(0xFF5E5CE6)
    val Purple = Color(0xFFAF52DE)
    val Pink = Color(0xFFFF2D55)
    val Gray = Color(0xFF8E8E93)
}

internal fun lensTileColor(page: SettingsPageId): Color =
    when (page) {
        SettingsPageId.APPEARANCE -> LensTileColors.Indigo
        SettingsPageId.ACCESSIBILITY -> LensTileColors.Blue
        SettingsPageId.PLAYER -> LensTileColors.Pink
        SettingsPageId.LYRICS -> LensTileColors.Orange
        SettingsPageId.CONTENT -> LensTileColors.Green
        SettingsPageId.PRIVACY -> LensTileColors.Blue
        SettingsPageId.WIDGETS -> LensTileColors.Purple
        SettingsPageId.ANDROID_AUTO -> LensTileColors.Green
        SettingsPageId.UPDATES -> LensTileColors.Red
        SettingsPageId.BACKUP_RESTORE -> LensTileColors.Teal
        SettingsPageId.DISCORD -> LensTileColors.Indigo
        SettingsPageId.SCROBBLING -> LensTileColors.Red
        SettingsPageId.REMOTE_API -> LensTileColors.Teal
        SettingsPageId.DEVICE_CONNECT -> LensTileColors.Blue
        SettingsPageId.LISTEN_TOGETHER -> LensTileColors.Pink
        SettingsPageId.EQUALIZER -> LensTileColors.Purple
        else -> LensTileColors.Gray
    }

/** A few short choices, all in sight and one tap away. */
@Composable
internal fun LensChoicePills(
    labels: List<String>,
    selectedIndex: Int,
    enabled: Boolean,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.38f).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        labels.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            val colors = MaterialTheme.colorScheme
            val container by animateColorAsState(if (selected) colors.onSurface else lensFill(), label = "choicePill")
            val content by animateColorAsState(if (selected) colors.surface else colors.onSurface, label = "choicePillText")
            LensChoicePill(label, container, content, selected, enabled) { onSelect(index) }
        }
    }
}

@Composable
private fun LensChoicePill(
    label: String,
    container: Color,
    content: Color,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Text(
        text = label,
        modifier =
            Modifier
                .clip(CircleShape)
                .background(container)
                .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
                .heightIn(min = 44.dp)
                .wrapContentHeight()
                .padding(horizontal = 16.dp),
        color = content,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
    )
}
