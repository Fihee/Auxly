package com.metrolist.shared.ui.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.group
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.karaoke
import com.metrolist.shared.generated.resources.karaoke_vocal_level
import com.metrolist.shared.generated.resources.karaoke_vocal_level_value
import com.metrolist.shared.generated.resources.percent_symbol
import com.metrolist.shared.generated.resources.phone_mic
import com.metrolist.shared.karaoke.Karaoke
import com.metrolist.shared.karaoke.mic.PhoneMic
import com.metrolist.shared.karaoke.mic.PhoneMicWindow
import com.metrolist.shared.ui.haptics.rememberMetrolistHaptics
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.navigation.navigationPopupSource
import com.metrolist.shared.ui.theme.rememberReducedMotion
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/** The singer's microphone over the lyrics. While karaoke is on, a bar above it sets how loud the singer stays. */
@Composable
fun LensKaraoke(
    color: Color,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberMetrolistHaptics()
    val enabled = Karaoke.enabled
    val resize = if (rememberReducedMotion()) snap<IntSize>() else spring()
    var dragged by remember { mutableStateOf<Float?>(null) }
    val level = dragged ?: Karaoke.vocalLevel
    val levelText =
        stringResource(
            Res.string.karaoke_vocal_level_value,
            (level * 100).roundToInt(),
            stringResource(Res.string.percent_symbol),
        )
    val onFill = if (color.luminance() > 0.5f) Color.Black else Color.White

    fun change(
        value: Float,
        finished: Boolean,
    ) {
        val rounded = (value.coerceIn(0f, 1f) * LEVEL_STEPS).roundToInt() / LEVEL_STEPS
        dragged = if (finished) null else value.coerceIn(0f, 1f)
        if (rounded != Karaoke.vocalLevel) Karaoke.vocalLevel = rounded
    }

    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        if (enabled) {
            val phoneMic by PhoneMic.state.collectAsState()
            val connected = phoneMic.connectedTo != null
            IconButton(
                onClick = PhoneMicWindow::open,
                modifier =
                    Modifier
                        .padding(bottom = 8.dp)
                        .size(48.dp)
                        .navigationPopupSource()
                        .background(color.copy(alpha = color.alpha * if (connected) 0.92f else 0.26f), CircleShape)
                        .focusedPlayerBorder(CircleShape, color = color)
                        .semantics { selected = connected },
            ) {
                Icon(
                    MetrolistIcons.Outlined.PhoneMic,
                    contentDescription = stringResource(Res.string.phone_mic),
                    tint = if (connected) onFill else color,
                    modifier = Modifier.size(24.dp),
                )
            }
            Text(
                text = levelText,
                color = color,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 6.dp),
            )
        }
        Column(
            modifier =
                Modifier
                    .width(48.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(color.copy(alpha = color.alpha * 0.26f))
                    .animateContentSize(resize),
        ) {
            if (enabled) {
                val label = stringResource(Res.string.karaoke_vocal_level)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                        .semantics {
                            contentDescription = label
                            stateDescription = levelText
                            progressBarRangeInfo = ProgressBarRangeInfo(level, 0f..1f, LEVEL_STEPS.toInt() - 1)
                            setProgress { target ->
                                change(target, finished = true)
                                true
                            }
                        }.pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown()
                                down.consume()
                                var value = 1f - down.position.y / size.height
                                change(value, finished = false)
                                // The lyrics and the player sheet must not move along with the finger.
                                verticalDrag(down.id) { touch ->
                                    touch.consume()
                                    value = 1f - touch.position.y / size.height
                                    change(value, finished = false)
                                }
                                change(value, finished = true)
                            }
                        }.drawBehind {
                            val filled = size.height * level
                            drawRect(
                                color = color.copy(alpha = color.alpha * 0.92f),
                                topLeft = Offset(0f, size.height - filled),
                                size = Size(size.width, filled),
                            )
                        },
                )
            }
            val container by animateColorAsState(
                color.copy(alpha = if (enabled) color.alpha * 0.92f else 0f),
                label = "karaokeContainer",
            )
            val content by animateColorAsState(if (enabled) onFill else color, label = "karaokeContent")
            val label = stringResource(Res.string.karaoke)
            Box(Modifier.size(48.dp).drawBehind { drawRect(container) }, contentAlignment = Alignment.Center) {
                IconButton(
                    onClick = {
                        haptics.toggle(!enabled)
                        dragged = null
                        Karaoke.enabled = !enabled
                    },
                    modifier =
                        Modifier
                            .size(48.dp)
                            .focusedPlayerBorder(CircleShape, color = color)
                            .semantics { selected = enabled },
                ) {
                    Icon(SingerMicrophone, contentDescription = label, tint = content, modifier = Modifier.size(24.dp))
                }
                if (enabled && Karaoke.isPreparing && LocalPlayerContentActive.current) {
                    CircularProgressIndicator(color = content, strokeWidth = 2.dp, modifier = Modifier.size(40.dp))
                }
            }
        }
    }
}

internal const val LEVEL_STEPS = 20f

/** Material Symbols only has studio and voice memo microphones. */
internal val SingerMicrophone: ImageVector by lazy {
    ImageVector
        .Builder(
            name = "SingerMicrophone",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).group(rotate = 42f, pivotX = 12f, pivotY = 12f) {
            val ink = SolidColor(Color.Black)
            addPath(
                pathData =
                    addPathNodes(
                        "M8.7 10.8h6.6l-1.3 10.4a1.3 1.3 0 0 1-1.3 1.1h-1.4a1.3 1.3 0 0 1-1.3-1.1z",
                    ),
                fill = ink,
            )
            addPath(
                pathData = addPathNodes("M7.3 5.5a4.7 4.7 0 0 1 9.4 0c0 1.5-.5 2.6-1.3 3.5H8.6c-.8-.9-1.3-2-1.3-3.5z"),
                stroke = ink,
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
            addPath(
                pathData = addPathNodes("M8 3.8h8M7.5 6.4h9M10.3 1.5v7M13.7 1.5v7"),
                stroke = ink,
                strokeLineWidth = 1f,
                strokeLineCap = StrokeCap.Round,
            )
        }.build()
}
