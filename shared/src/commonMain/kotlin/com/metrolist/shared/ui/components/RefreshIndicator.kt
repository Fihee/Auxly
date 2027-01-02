package com.metrolist.shared.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.LocalIsTv
import com.metrolist.shared.ui.components.controls.LensSpinner
import com.metrolist.shared.ui.design.lens.usesLensLook

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RefreshIndicator(
    state: PullToRefreshState,
    isRefreshing: Boolean,
    modifier: Modifier = Modifier,
) {
    if (usesLensLook()) {
        val spinner = modifier.padding(top = 16.dp)
        if (isRefreshing) {
            LensSpinner(spinner)
        } else if (state.distanceFraction > 0f) {
            LensSpinner({ state.distanceFraction }, spinner)
        }
        return
    }
    PullToRefreshDefaults.LoadingIndicator(
        state = state,
        isRefreshing = isRefreshing,
        modifier =
            modifier.then(
                if (!isRefreshing && state.distanceFraction == 0f) Modifier.clearAndSetSemantics {} else Modifier,
            ),
    )
}

// A TV remote cannot pull a list down, and focus scrolling at the top of a list would leave the pull half done.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TouchPullToRefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    state: PullToRefreshState = rememberPullToRefreshState(),
    indicator: @Composable BoxScope.() -> Unit,
    content: @Composable BoxScope.() -> Unit,
) {
    if (LocalIsTv.current) {
        Box(modifier, content = content)
    } else {
        PullToRefreshBox(isRefreshing, onRefresh, modifier, state, indicator = indicator, content = content)
    }
}
