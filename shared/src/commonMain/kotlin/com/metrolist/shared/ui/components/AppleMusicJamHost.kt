@file:Suppress("FunctionName")
@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.metrolist.shared.deviceconnect.AppleMusicJamWindow
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.apple_music_jam_hint
import com.metrolist.shared.generated.resources.apple_music_jam_reopen
import org.jetbrains.compose.resources.stringResource

/** Shows Apple's web page for a jam. Apple handles sign-in, the host's approval and playback control there. */
typealias AppleMusicJamPage = @Composable (url: String, onClose: () -> Unit) -> Unit

/** Mount once at the root of each app. [AppleMusicJamWindow] opens it from anywhere. */
@Composable
fun AppleMusicJamHost(page: AppleMusicJamPage) {
    AppleMusicJamWindow.link?.let { page(it, AppleMusicJamWindow::close) }
}

/** Apple's page drops the invitation after sign-in and after a failed attempt, so [onReopen] loads the link again. */
@Composable
fun AppleMusicJamHint(onReopen: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(Res.string.apple_music_jam_hint),
            Modifier.weight(1f),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
        TextButton(onClick = onReopen, shapes = ButtonDefaults.shapes()) { Text(stringResource(Res.string.apple_music_jam_reopen)) }
    }
}
