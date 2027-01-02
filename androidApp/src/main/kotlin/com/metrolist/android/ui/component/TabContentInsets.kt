package com.metrolist.android.ui.component

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.exclude
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.design.lens.lensTabBarHeight
import com.metrolist.shared.ui.design.lens.usesLensLook
import com.metrolist.shared.ui.utils.derivedInset

val TabTopBarHeight = 64.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun tabContentTopPadding(isLibrary: Boolean = false): Dp {
    val insets = TopAppBarDefaults.windowInsets.exclude(WindowInsets.captionBar)
    return derivedInset(insets) { insets.getTop(this).toDp() } + tabTopBarHeight(isLibrary)
}

/** The height of the bar over the tabs. In Lens it makes room for the large title. */
@Composable
fun tabTopBarHeight(isLibrary: Boolean): Dp = if (usesLensLook()) lensTabBarHeight(isLibrary) else TabTopBarHeight
