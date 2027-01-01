package com.metrolist.shared.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.metrolist.shared.settings.PlayerType
import com.metrolist.shared.settings.SliderStyle
import com.metrolist.shared.ui.components.VintagePlayerControls
import com.metrolist.shared.ui.components.VintagePlayerControlsText
import com.metrolist.shared.ui.components.sliders.PlaybackProgressSlider
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import java.lang.reflect.Proxy
import kotlin.test.Test
import kotlin.test.assertTrue

@OptIn(ExperimentalComposeUiApi::class)
class LensRenderTest {
    @Test
    fun render() {
        var volume = 0.45f
        val platform =
            Proxy.newProxyInstance(
                PlayerPlatform::class.java.classLoader,
                arrayOf(PlayerPlatform::class.java),
            ) { _, method, _ -> if (method.returnType == Boolean::class.javaPrimitiveType) false else null } as PlayerPlatform
        val scene =
            ImageComposeScene(780, 840, Density(2f)) {
                CompositionLocalProvider(LocalPlayerPlatform provides platform) {
                    MaterialTheme(darkColorScheme()) {
                        Column(
                            Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFFB0563A), Color(0xFF3A2030)))),
                            verticalArrangement = Arrangement.Bottom,
                        ) {
                            Column(Modifier.padding(horizontal = 24.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Song title", color = Color.White, style = MaterialTheme.typography.titleLarge)
                                    LensTitleActions(true, {}, {}, Color.White)
                                }
                                PlaybackProgressSlider(
                                    value = 0.35f,
                                    onValueChange = {},
                                    onValueChangeFinished = {},
                                    isPlaying = true,
                                    style = SliderStyle.LENS,
                                    bufferedFraction = 0.6f,
                                    colors =
                                        androidx.compose.material3.SliderDefaults
                                            .colors(activeTrackColor = Color.White),
                                )
                                VintagePlayerControls(
                                    text = VintagePlayerControlsText("Previous", "Play", "Pause", "Next"),
                                    isPlaying = true,
                                    isLoading = false,
                                    onSkipPrevious = {},
                                    onTogglePlay = {},
                                    onSkipNext = {},
                                    buttonSize = 72.dp,
                                    iconSize = 54.dp,
                                    sideButtonColor = Color.White,
                                    previousIcon = PlayerType.LENS.previousIcon,
                                    nextIcon = PlayerType.LENS.nextIcon,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                LensVolume(0.45f, { volume = it }, true, Color.White, Modifier.padding(top = 8.dp))
                            }
                            LensBottomRow(true, {}, {}, {}, false, {}, {}, Color.White, PaddingValues(24.dp, 12.dp, 24.dp, 24.dp))
                        }
                    }
                }
            }
        val out = File("build/lens").apply { mkdirs() }
        var time = 0L

        fun shot(name: String) {
            repeat(40) {
                scene.render(time)
                time += 16_000_000L
                Thread.sleep(5)
            }
            File(out, name).writeBytes(
                scene
                    .render(time)
                    .encodeToData(EncodedImageFormat.PNG)!!
                    .bytes,
            )
        }
        shot("rest.png")
        // The volume bar sits above the 84 dp bottom row.
        val y = 840f - 2 * (84 + 24)
        scene.sendPointerEvent(PointerEventType.Press, Offset(300f, y))
        scene.sendPointerEvent(PointerEventType.Move, Offset(400f, y))
        scene.sendPointerEvent(PointerEventType.Move, Offset(600f, y))
        shot("drag.png")
        println("LENS volume after drag $volume")
        assertTrue(volume > 0.6f, "volume $volume")
        scene.close()
    }
}
