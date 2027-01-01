package com.metrolist.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.application
import com.metrolist.desktop.window.DesktopWindow
import com.metrolist.desktop.window.WindowFrameStyle
import com.metrolist.desktop.window.WindowsMiniPlayerWindowFrame
import com.metrolist.desktop.window.asComposeFrameWindowScope
import com.metrolist.desktop.window.setWindowOpacity
import com.metrolist.desktop.window.supportsWindowOpacity
import kotlinx.coroutines.delay
import java.awt.Rectangle
import java.awt.Robot
import java.io.File
import javax.imageio.ImageIO
import javax.swing.JFrame
import kotlin.test.Test
import kotlin.test.assertTrue

class WindowOpacityCheckTest {
    @Test
    fun fadesSystemFramedWindow() {
        assertTrue(supportsWindowOpacity(), "translucency unsupported")
        val seen = mutableListOf<java.awt.Color>()
        val back =
            JFrame().apply {
                isUndecorated = true
                contentPane.background = java.awt.Color.WHITE
                setBounds(50, 50, 700, 500)
                isVisible = true
            }
        application(exitProcessOnExit = false) {
            val state = remember { WindowState(position = WindowPosition(200.dp, 200.dp), width = 420.dp, height = 160.dp) }
            DesktopWindow(::exitApplication, "check", state, frameStyle = WindowFrameStyle.System, resizable = false, alwaysOnTop = true) {
                val frame = awtFrame!!
                asComposeFrameWindowScope()!!.WindowsMiniPlayerWindowFrame(state) {
                    Box(Modifier.fillMaxSize().background(Color.Red))
                }
                LaunchedEffect(Unit) {
                    val robot = Robot()
                    File("build/opacity").mkdirs()
                    for (opacity in listOf(1f, 0.5f, 0.3f, 1f)) {
                        frame.setWindowOpacity(opacity)
                        delay(2000)
                        val at = frame.locationOnScreen
                        seen += robot.getPixelColor(at.x + frame.width / 2, at.y + frame.height / 2)
                        ImageIO.write(
                            robot.createScreenCapture(Rectangle(0, 0, 800, 600)),
                            "png",
                            File("build/opacity/${seen.size}-$opacity.png"),
                        )
                    }
                    exitApplication()
                }
            }
        }
        back.dispose()
        println("OPACITY $seen")
        assertTrue(seen[0].green < 20 && seen[1].green in 100..155 && seen[2].green in 150..205 && seen[3].green < 20, "$seen")
    }
}
