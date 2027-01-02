@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.desktop.spotifyimport

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.web.rememberDesktopBrowser
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.apple_music_jam_title
import com.metrolist.shared.generated.resources.close
import org.jetbrains.compose.resources.stringResource

@Composable
@Suppress("FunctionName")
internal fun AppleMusicJamDialog(
    url: String,
    onClose: () -> Unit,
) {
    ProviderBrowserWindow(stringResource(Res.string.apple_music_jam_title), onClose) {
        val browser = rememberDesktopBrowser(initialUrl = url)
        Column(Modifier.fillMaxSize()) {
            if (browser.isLoading) LinearWavyProgressIndicator(Modifier.fillMaxWidth())
            browser.Content(Modifier.fillMaxWidth().weight(1f))
            TextButton(
                onClick = onClose,
                modifier = Modifier.align(Alignment.End).padding(horizontal = 20.dp, vertical = 12.dp),
                shapes = ButtonDefaults.shapes(),
            ) { Text(stringResource(Res.string.close)) }
        }
    }
}
