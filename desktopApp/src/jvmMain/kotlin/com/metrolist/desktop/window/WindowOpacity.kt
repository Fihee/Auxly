package com.metrolist.desktop.window

import com.metrolist.desktop.utils.WaylandScale
import com.metrolist.shared.utils.OsUtil
import com.sun.jna.Native
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef.HWND
import com.sun.jna.platform.win32.WinUser
import java.awt.GraphicsDevice.WindowTranslucency
import java.awt.GraphicsEnvironment
import javax.swing.JFrame
import kotlin.math.roundToInt

/** Native Wayland windows have no AWT frame, and their toolkit offers no window opacity. */
internal fun supportsWindowOpacity(): Boolean =
    !WaylandScale.isNativeWaylandActive() &&
        !GraphicsEnvironment.isHeadless() &&
        GraphicsEnvironment
            .getLocalGraphicsEnvironment()
            .defaultScreenDevice
            .isWindowTranslucencySupported(WindowTranslucency.TRANSLUCENT)

/** Fades the whole window, whatever its content draws. Call it on the AWT event thread. */
internal fun JFrame.setWindowOpacity(opacity: Float) {
    if (!OsUtil.isWindows) {
        this.opacity = opacity
        return
    }
    // AWT refuses to fade a window with a system frame, which the Windows miniplayer has.
    val user32 = User32.INSTANCE
    val handle = HWND(Native.getComponentPointer(this))
    val style = user32.GetWindowLong(handle, WinUser.GWL_EXSTYLE)
    val layered = style and WinUser.WS_EX_LAYERED != 0
    if (opacity >= 1f) {
        if (layered) user32.SetWindowLong(handle, WinUser.GWL_EXSTYLE, style and WinUser.WS_EX_LAYERED.inv())
        return
    }
    if (!layered) user32.SetWindowLong(handle, WinUser.GWL_EXSTYLE, style or WinUser.WS_EX_LAYERED)
    user32.SetLayeredWindowAttributes(handle, 0, (opacity * 255).roundToInt().toByte(), WinUser.LWA_ALPHA)
}
