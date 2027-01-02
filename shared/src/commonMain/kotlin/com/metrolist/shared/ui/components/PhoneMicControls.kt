package com.metrolist.shared.ui.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.karaoke_vocal_level_value
import com.metrolist.shared.generated.resources.loudness_value
import com.metrolist.shared.generated.resources.percent_symbol
import com.metrolist.shared.generated.resources.phone_mic_bass
import com.metrolist.shared.generated.resources.phone_mic_echo
import com.metrolist.shared.generated.resources.phone_mic_reverb
import com.metrolist.shared.generated.resources.phone_mic_treble
import com.metrolist.shared.generated.resources.phone_mic_volume
import com.metrolist.shared.karaoke.mic.PhoneMic
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.controls.Slider
import com.metrolist.shared.ui.components.sliders.FillBar
import kotlin.math.roundToInt
import kotlin.reflect.KMutableProperty0
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** The singer's sound controls, shown while singing and in the settings. */
internal enum class PhoneMicControl(
    val label: StringResource,
    private val property: (Settings) -> KMutableProperty0<Float>,
    val range: ClosedFloatingPointRange<Float>,
    private val step: Float,
) {
    VOLUME(Res.string.phone_mic_volume, { it::phoneMicVolume }, 0f..PhoneMic.MAX_VOLUME, 0.05f),
    ECHO(Res.string.phone_mic_echo, { it::phoneMicEcho }, 0f..1f, 0.05f),
    REVERB(Res.string.phone_mic_reverb, { it::phoneMicReverb }, 0f..1f, 0.05f),
    BASS(Res.string.phone_mic_bass, { it::phoneMicBass }, -PhoneMic.MAX_TONE..PhoneMic.MAX_TONE, 1f),
    TREBLE(Res.string.phone_mic_treble, { it::phoneMicTreble }, -PhoneMic.MAX_TONE..PhoneMic.MAX_TONE, 1f),
    ;

    private val setting: KMutableProperty0<Float> get() = property(Settings.shared)
    val settingId: String get() = setting.name
    val defaultValue: Float get() = Settings.shared.defaultValue(setting)
    val steps: Int get() = ((range.endInclusive - range.start) / step).roundToInt() - 1

    var value: Float
        get() = setting.get().coerceIn(range)
        set(value) = setting.set(((value / step).roundToInt() * step).coerceIn(range))

    @Composable
    fun valueLabel(): String {
        if (this != BASS && this != TREBLE) {
            return stringResource(
                Res.string.karaoke_vocal_level_value,
                (value * 100).roundToInt(),
                stringResource(Res.string.percent_symbol),
            )
        }
        val decibels = value.roundToInt()
        return stringResource(Res.string.loudness_value, if (decibels > 0) "+$decibels" else "$decibels")
    }
}

/** The bars fill without a handle, like the volume bar of the player. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PhoneMicControls() {
    val color = MaterialTheme.colorScheme.primary
    PhoneMicControl.entries.forEach { control ->
        val label = stringResource(control.label)
        val interactionSource = remember { MutableInteractionSource() }
        val dragged by interactionSource.collectIsDraggedAsState()
        val pressed by interactionSource.collectIsPressedAsState()
        val sliderState = rememberSliderState(value = control.value, trackRange = control.range)
        val value = control.value
        LaunchedEffect(value) { sliderState.value = value }
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth()) {
                Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                Text(control.valueLabel(), style = MaterialTheme.typography.labelLarge)
            }
            Slider(
                state = sliderState,
                onValueChange = { control.value = it },
                modifier = Modifier.materialFocusOutline(CircleShape).semantics { contentDescription = label },
                interactionSource = interactionSource,
                thumb = { Spacer(Modifier.size(0.dp)) },
                track = {
                    val span = control.range.endInclusive - control.range.start
                    FillBar(
                        fraction = { (control.value - control.range.start) / span },
                        color = color,
                        touched = dragged || pressed,
                    )
                },
            )
        }
    }
}
