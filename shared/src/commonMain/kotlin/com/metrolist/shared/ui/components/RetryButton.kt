@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.components

import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.retry
import com.metrolist.shared.ui.components.controls.Button
import com.metrolist.shared.ui.design.lens.LensCapsule
import com.metrolist.shared.ui.design.lens.usesLensLook
import org.jetbrains.compose.resources.stringResource

/** Loads a page again after it failed. */
@Composable
fun RetryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(Res.string.retry)
    if (usesLensLook()) {
        LensCapsule(label, onClick, modifier)
    } else {
        Button(onClick = onClick, modifier = modifier, shapes = ButtonDefaults.shapes()) { Text(label) }
    }
}
