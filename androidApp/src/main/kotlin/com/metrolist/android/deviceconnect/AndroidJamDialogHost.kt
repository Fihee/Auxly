package com.metrolist.android.deviceconnect

import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import com.metrolist.android.R
import com.metrolist.shared.ui.components.JamDialogHost

@Composable
fun AndroidJamDialogHost() {
    val context = LocalContext.current
    var onCode by remember { mutableStateOf<(String) -> Unit>({}) }
    var onPermission by remember { mutableStateOf<(Boolean) -> Unit>({}) }
    val scanner = rememberLauncherForActivityResult(ScanContract()) { result -> result.contents?.let(onCode) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onPermission(it) }
    val hasCamera = remember(context) { context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY) }
    val prompt = stringResource(R.string.jam_scan_hint)
    JamDialogHost(
        manager = AndroidDeviceConnect.manager,
        platformContext = context.applicationContext,
        scan =
            if (hasCamera) {
                { received, _ ->
                    onCode = received
                    scanner.launch(
                        ScanOptions()
                            .setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                            .setPrompt(prompt)
                            .setBeepEnabled(false)
                            .setOrientationLocked(false),
                    )
                }
            } else {
                null
            },
        withLocalNetwork = { action, onDenied ->
            val required = AndroidDeviceConnect.requiredLocalNetworkPermission()
            if (required == null || AndroidDeviceConnect.canUseLocalNetwork(context)) {
                action()
            } else {
                onPermission = { granted -> if (granted) action() else onDenied() }
                permission.launch(required)
            }
        },
    )
}
