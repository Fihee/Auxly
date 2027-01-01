package com.metrolist.android.deviceconnect

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.metrolist.shared.ui.components.PermissionAccess
import com.metrolist.shared.ui.components.PhoneMicDialogHost

@Composable
fun AndroidPhoneMicDialogHost() {
    val context = LocalContext.current
    var onPermission by remember { mutableStateOf<(Boolean) -> Unit>({}) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onPermission(it) }

    fun access(permission: String?): PermissionAccess =
        { action, onDenied ->
            if (permission == null || ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED) {
                action()
            } else {
                onPermission = { granted -> if (granted) action() else onDenied() }
                launcher.launch(permission)
            }
        }
    PhoneMicDialogHost(
        scan = rememberCodeScanner(),
        withLocalNetwork = access(AndroidDeviceConnect.requiredLocalNetworkPermission()),
        withMicrophone = access(Manifest.permission.RECORD_AUDIO),
    )
}
