@file:Suppress("FunctionName")
@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.metrolist.shared.deviceconnect.AppleMusicJamWindow
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.apple_music_jam_hint
import com.metrolist.shared.generated.resources.apple_music_jam_load_failed
import com.metrolist.shared.generated.resources.apple_music_jam_reopen
import com.metrolist.shared.generated.resources.apple_music_jam_title
import com.metrolist.shared.generated.resources.close
import com.metrolist.shared.generated.resources.retry
import com.metrolist.shared.ui.design.lens.LensGlow
import com.metrolist.shared.ui.design.lens.LensGlowSurface
import com.metrolist.shared.ui.design.lens.LensPill
import com.metrolist.shared.ui.design.lens.LensTitle
import com.metrolist.shared.ui.design.lens.LensTopButton
import com.metrolist.shared.ui.design.lens.LensTopButtons
import com.metrolist.shared.ui.design.lens.LensWaitingBar
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.stringResource

/** Shows Apple's web page for a jam. Apple handles sign-in, the host's approval and playback control there. */
typealias AppleMusicJamPage = @Composable (url: String, onClose: () -> Unit) -> Unit

/** Mount once at the root of each app. [AppleMusicJamWindow] opens it from anywhere. */
@Composable
fun AppleMusicJamHost(page: AppleMusicJamPage) {
    AppleMusicJamWindow.link?.let { page(it, AppleMusicJamWindow::close) }
}

/**
 * The jam look around Apple's [page], which stays unchanged. Apple drops the invitation after sign-in and after a failed
 * attempt, so [onReopen] loads the link again. Nothing may be drawn over [page], because desktop browsers sit above the app.
 */
@Composable
fun AppleMusicJamFrame(
    isLoading: Boolean,
    onReopen: () -> Unit,
    onClose: () -> Unit,
    failed: Boolean = false,
    page: @Composable (Modifier) -> Unit,
) {
    LensGlowSurface(LensGlow.JAM, Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            Column(Modifier.padding(horizontal = 20.dp), Arrangement.spacedBy(6.dp)) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 64.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LensTopButtons { LensTopButton(MetrolistIcons.Filled.Close, stringResource(Res.string.close), onClose) }
                    LensPill(onClick = onReopen, modifier = Modifier.height(48.dp), glass = true) {
                        Text(stringResource(Res.string.apple_music_jam_reopen))
                    }
                }
                LensTitle(stringResource(Res.string.apple_music_jam_title))
                JamNote(stringResource(Res.string.apple_music_jam_hint))
            }
            Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(20.dp), contentAlignment = Alignment.Center) {
                if (isLoading && !failed) LensWaitingBar()
            }
            if (failed) {
                Box(Modifier.padding(horizontal = 20.dp)) {
                    JamProblem(stringResource(Res.string.apple_music_jam_load_failed)) {
                        LensPill(onClick = onReopen, prominent = true) { Text(stringResource(Res.string.retry)) }
                    }
                }
            }
            // The page stays in place while it failed, so that it can load again.
            page(if (failed) Modifier.size(0.dp) else Modifier.fillMaxWidth().weight(1f))
        }
    }
}
