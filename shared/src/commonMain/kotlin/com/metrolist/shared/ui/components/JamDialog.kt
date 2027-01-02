@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.metrolist.shared.deviceconnect.DeviceConnectManager
import com.metrolist.shared.deviceconnect.JamWindow
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.close
import com.metrolist.shared.generated.resources.jam_open
import com.metrolist.shared.generated.resources.jam_title
import com.metrolist.shared.ui.utils.verticalScrollWithDrag
import org.jetbrains.compose.resources.stringResource

/** Runs an action once the app has a permission, or reports that the user refused. */
typealias PermissionAccess = (action: () -> Unit, onDenied: () -> Unit) -> Unit

/** Opens the camera and passes on the text of the scanned code. */
typealias JamScanner = (onCode: (String) -> Unit, onUnavailable: () -> Unit) -> Unit

/** Mount once at the root of each app. [JamWindow] opens it from anywhere, and [JamPage] needs it too. */
@Composable
fun JamDialogHost(
    manager: DeviceConnectManager,
    platformContext: Any?,
    scan: JamScanner? = null,
    withLocalNetwork: PermissionAccess = { action, _ -> action() },
) {
    val jam by manager.jam.collectAsState()
    val access = JamAccess(manager, platformContext, scan, withLocalNetwork)
    DisposableEffect(access) {
        JamAccess.current = access
        onDispose { if (JamAccess.current === access) JamAccess.current = null }
    }
    // Someone who asks to join needs an answer, wherever the host is in the app.
    LaunchedEffect(jam.requests.lastOrNull()?.id) {
        if (jam.requests.isNotEmpty() && !JamAccess.pageVisible) JamWindow.open()
    }
    PopupVisibility(visible = JamWindow.visible) { JamDialog(access) }
}

@Composable
fun JamButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilledTonalButton(onClick = onClick, modifier = modifier.fillMaxWidth(), shapes = ButtonDefaults.shapes()) {
        Text(stringResource(Res.string.jam_open))
    }
}

@Composable
private fun JamDialog(access: JamAccess) {
    val close = {
        access.manager.dismissJamError()
        JamWindow.close()
    }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(stringResource(Res.string.jam_title)) },
        text = {
            JamContent(
                access = access,
                invite = JamWindow.invite,
                modifier = Modifier.verticalScrollWithDrag(rememberScrollState()),
                cardColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            )
        },
        confirmButton = {
            TextButton(onClick = close, shapes = ButtonDefaults.shapes()) { Text(stringResource(Res.string.close)) }
        },
    )
}
