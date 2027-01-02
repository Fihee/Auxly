package com.metrolist.shared.ui.design.lens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.autoplay
import com.metrolist.shared.generated.resources.crossfade
import com.metrolist.shared.generated.resources.repeat
import com.metrolist.shared.generated.resources.repeat_mode_all
import com.metrolist.shared.generated.resources.repeat_mode_off
import com.metrolist.shared.generated.resources.repeat_mode_one
import com.metrolist.shared.generated.resources.shuffle
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.LensIcons
import com.metrolist.shared.ui.icons.LensPlayerIcons
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.stringResource

/** How the queue goes on: shuffle, repeat, crossfade and similar songs at the end. */
@Composable
internal fun LensQueueChips(
    isShuffleOn: Boolean,
    repeatMode: Int,
    onShuffle: () -> Unit,
    onRepeat: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val settings = Settings.shared
    val repeatState =
        stringResource(
            when (repeatMode) {
                1 -> Res.string.repeat_mode_one
                2 -> Res.string.repeat_mode_all
                else -> Res.string.repeat_mode_off
            },
        )
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        QueueChip(LensIcons.Shuffle, stringResource(Res.string.shuffle), isShuffleOn) { onShuffle() }
        QueueChip(
            icon = if (repeatMode == 1) MetrolistIcons.Rounded.RepeatOne else LensPlayerIcons.Repeat,
            label = stringResource(Res.string.repeat),
            on = repeatMode != 0,
            modifier = Modifier.semantics { stateDescription = repeatState },
        ) { onRepeat() }
        QueueChip(LensPlayerIcons.Blend, stringResource(Res.string.crossfade), settings.crossfadeEnabled) {
            settings.crossfadeEnabled = it
        }
        QueueChip(LensPlayerIcons.Autoplay, stringResource(Res.string.autoplay), settings.autoLoadMore) {
            settings.autoLoadMore = it
        }
    }
}

@Composable
private fun RowScope.QueueChip(
    icon: ImageVector,
    label: String,
    on: Boolean,
    modifier: Modifier = Modifier,
    onChange: (Boolean) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val container by animateColorAsState(if (on) colors.onSurface else colors.onSurface.copy(alpha = 0.12f), label = "queueChip")
    val content by animateColorAsState(if (on) colors.surface else colors.onSurface, label = "queueChipContent")
    Column(
        modifier =
            Modifier
                .weight(1f)
                .clip(RoundedCornerShape(18.dp))
                .background(container)
                .toggleable(value = on, role = Role.Switch, onValueChange = onChange)
                .then(modifier)
                .heightIn(min = 48.dp)
                .padding(horizontal = 4.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = content)
        Text(
            text = label,
            color = content,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 13.sp, stepSize = 0.5.sp),
        )
    }
}

/** The cover behind the queue is dark, so everything on it is white. */
internal fun ColorScheme.onLensBackdrop(): ColorScheme =
    copy(
        primary = Color.White,
        onPrimary = Color.Black,
        secondary = Color.White.copy(alpha = 0.72f),
        surface = Color.Black,
        onSurface = Color.White,
        onSurfaceVariant = Color.White.copy(alpha = 0.72f),
    )
