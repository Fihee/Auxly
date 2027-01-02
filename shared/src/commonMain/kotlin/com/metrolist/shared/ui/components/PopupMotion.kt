package com.metrolist.shared.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.roundToIntRect
import androidx.compose.ui.unit.toOffset
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.lerp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.LocalIsTv
import com.metrolist.shared.ui.design.lens.LensTvSolidColors
import com.metrolist.shared.ui.navigation.LocalNavigationContainerState
import com.metrolist.shared.ui.navigation.NavigationPopupOrigin
import com.metrolist.shared.ui.navigation.blockInput
import com.metrolist.shared.ui.navigation.isUsable
import com.metrolist.shared.ui.navigation.resetPopupSource
import com.metrolist.shared.ui.theme.currentAppearanceLocals
import com.metrolist.shared.ui.utils.supportsNativeBlur
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.window.Dialog as PlatformDialog
import androidx.compose.ui.window.Popup as PlatformPopup

internal class PopupSession {
    val state = PopupTransitionState()
    val alpha = Animatable(0f)

    /** 0 is at the button that opened the popup and 1 is fully open. A spring can pass either end. */
    val growth = Animatable(0f)
    val sheetVisible = mutableStateOf(false)
    var origin: NavigationPopupOrigin? = null
}

internal val LocalPopupSession = staticCompositionLocalOf<PopupSession?> { null }

@Composable
internal fun popupSheetVisibility(
    visible: Boolean,
    sheetVisible: Boolean,
): Boolean {
    val session = LocalPopupSession.current ?: return visible
    val requested = visible && session.state.targetVisible
    SideEffect { session.sheetVisible.value = requested || sheetVisible }
    DisposableEffect(session.sheetVisible) {
        onDispose { session.sheetVisible.value = false }
    }
    return requested
}

@Composable
private fun rememberPopupSession(visible: Boolean): PopupSession {
    val session = remember { PopupSession() }
    val containers = LocalNavigationContainerState.current
    if (session.state.request(visible) && visible) session.origin = containers?.takePopupSource()
    val effects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    LaunchedEffect(visible) {
        // Hiding stops once nothing shows, which leaves the last popup partly grown.
        if (visible && session.alpha.value == 0f) session.growth.snapTo(0f)
        session.state.animate {
            coroutineScope {
                val growing = launch { session.growth.animateTo(if (visible) 1f else 0f, spatial) }
                session.alpha.animateTo(if (visible) 1f else 0f, effects)
                // The window under an invisible popup must not wait for the rest of the spring.
                if (!visible) growing.cancel()
            }
        }
    }
    DisposableEffect(session) {
        onDispose { session.state.dispose() }
    }
    return session
}

@Composable
fun PopupVisibility(
    visible: Boolean,
    onHidden: (() -> Unit)? = null,
    onFullyVisible: ((Boolean) -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val session = rememberPopupSession(visible)
    val hidden = rememberUpdatedState(onHidden)
    val fullyVisible = visible && !session.state.running
    SideEffect { onFullyVisible?.invoke(fullyVisible) }
    var requested by remember { mutableStateOf(false) }
    LaunchedEffect(visible, session.state.retained, session.sheetVisible.value) {
        if (visible) requested = true
        if (requested && !visible && !session.state.retained && !session.sheetVisible.value) {
            requested = false
            hidden.value?.invoke()
        }
    }
    if (visible || session.state.retained || session.sheetVisible.value) {
        CompositionLocalProvider(LocalPopupSession provides session, content = content)
    }
}

/** How much smaller a popup starts. One that grows out of a button starts about as wide as that button. */
private const val PLAIN_START_SCALE = 0.95f
private const val SMALLEST_START_SCALE = 0.3f
private const val LARGEST_START_SCALE = 0.6f

/** The text sharpens while the popup grows, so the change of size is not read as stretched letters. */
private val PopupBlurRadius = 16.dp

/** Grows the popup out of the button that opened it, and back into it. At rest the layer changes nothing. */
@Composable
fun Modifier.popupMotion(interactive: Boolean = true): Modifier {
    val session = LocalPopupSession.current ?: rememberPopupSession(true)
    val calm = Settings.shared.usesCompatibilityMode || LocalIsTv.current
    val blurs = !calm && supportsNativeBlur() && Settings.shared.allowsLiveBlur
    var screenBounds by remember { mutableStateOf(Rect.Zero) }
    return onGloballyPositioned { coordinates ->
        val topLeft = coordinates.localToScreen(Offset.Zero)
        val bounds = Rect(topLeft, coordinates.size.toSize())
        screenBounds = if (bounds.isUsable()) bounds else Rect.Zero
    }.graphicsLayer {
        alpha = session.alpha.value.coerceIn(0f, 1f)
        val growth = session.growth.value
        if (growth == 1f) return@graphicsLayer
        val button = session.origin?.screenBounds?.takeUnless { calm || screenBounds.isEmpty }
        val start = button?.let { (it.width / screenBounds.width).coerceIn(SMALLEST_START_SCALE, LARGEST_START_SCALE) } ?: PLAIN_START_SCALE
        val scale = lerp(start, 1f, growth).coerceAtLeast(0f)
        scaleX = scale
        scaleY = scale
        if (button != null) {
            transformOrigin =
                TransformOrigin(
                    (button.center.x - screenBounds.left) / screenBounds.width,
                    (button.center.y - screenBounds.top) / screenBounds.height,
                )
        }
        val rest = (1f - growth).coerceIn(0f, 1f)
        val radius = PopupBlurRadius.toPx() * rest * rest
        if (blurs && radius >= 1f) renderEffect = BlurEffect(radius, radius, TileMode.Decal)
    }.blockInput(!session.state.acceptsInput || !interactive)
}

@Composable
internal fun Modifier.popupWindowBounds(
    windowSize: IntSize,
    onDismissRequest: () -> Unit,
    dismissOnClickOutside: Boolean = true,
    positionProvider: PopupPositionProvider? = null,
): Modifier {
    val origin = LocalPopupSession.current?.origin ?: return this
    var contentBounds by remember { mutableStateOf(Rect.Zero) }
    var popupScreenOrigin by remember { mutableStateOf<Offset?>(null) }
    val acceptsInput = LocalPopupSession.current?.state?.acceptsInput != false
    return blockInput(!acceptsInput)
        .resetPopupSource(LocalNavigationContainerState.current)
        .pointerInput(dismissOnClickOutside, onDismissRequest) {
            detectTapGestures { position ->
                if (dismissOnClickOutside && !contentBounds.contains(position)) onDismissRequest()
            }
        }.onGloballyPositioned { coordinates ->
            val screenOrigin = coordinates.localToScreen(Offset.Zero)
            popupScreenOrigin = screenOrigin.takeIf { it.x.isFinite() && it.y.isFinite() }
        }.layout { measurable, constraints ->
            val width = constraints.constrainWidth(windowSize.width)
            val height = constraints.constrainHeight(windowSize.height)
            val child = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0, maxWidth = width, maxHeight = height))
            // The popup is its own window, which the platform can place away from the app window's origin (on Android
            // below the status bar), so the anchor is taken from screen coordinates into the popup's own.
            val anchorBounds = popupScreenOrigin?.let { origin.screenBounds.translate(-it) } ?: origin.windowBounds
            val offset =
                positionProvider?.calculatePosition(
                    anchorBounds.roundToIntRect(),
                    IntSize(width, height),
                    layoutDirection,
                    IntSize(child.width, child.height),
                ) ?: IntOffset((width - child.width) / 2, (height - child.height) / 2)
            contentBounds = Rect(offset.toOffset(), IntSize(child.width, child.height).toSize())
            layout(width, height) { child.place(offset) }
        }
}

@Composable
fun <T : Any> PopupContent(
    value: T?,
    content: @Composable (T) -> Unit,
) {
    var retained by remember { mutableStateOf(value) }
    if (value != null) retained = value
    PopupVisibility(value != null) { retained?.let { content(it) } }
}

@Composable
fun Dialog(
    onDismissRequest: () -> Unit,
    properties: DialogProperties = DialogProperties(),
    content: @Composable () -> Unit,
) {
    val appearanceLocals = currentAppearanceLocals()
    PlatformDialog(onDismissRequest, properties) {
        CompositionLocalProvider(*appearanceLocals) {
            Box(Modifier.popupMotion()) { LensTvSolidColors(content) }
        }
    }
}

@Composable
internal fun Popup(
    popupPositionProvider: PopupPositionProvider,
    onDismissRequest: () -> Unit,
    properties: PopupProperties = PopupProperties(focusable = true),
    content: @Composable () -> Unit,
) {
    val appearanceLocals = currentAppearanceLocals()
    val windowSize = LocalWindowInfo.current.containerSize
    val sourced = LocalPopupSession.current?.origin != null
    val position =
        if (sourced) {
            remember {
                object : PopupPositionProvider {
                    override fun calculatePosition(
                        anchorBounds: IntRect,
                        windowSize: IntSize,
                        layoutDirection: LayoutDirection,
                        popupContentSize: IntSize,
                    ) = IntOffset.Zero
                }
            }
        } else {
            popupPositionProvider
        }
    PlatformPopup(position, onDismissRequest, properties = properties) {
        CompositionLocalProvider(*appearanceLocals) {
            Box(
                Modifier.popupWindowBounds(windowSize, onDismissRequest, properties.dismissOnClickOutside, popupPositionProvider),
            ) { LensTvSolidColors(content) }
        }
    }
}
