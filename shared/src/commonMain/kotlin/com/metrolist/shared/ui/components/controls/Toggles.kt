package com.metrolist.shared.ui.components.controls

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.CheckboxColors
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButtonColors
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.design.lens.usesLensLook
import com.metrolist.shared.ui.theme.LensMotion
import androidx.compose.material3.Checkbox as MaterialCheckbox
import androidx.compose.material3.RadioButton as MaterialRadioButton
import androidx.compose.material3.Switch as MaterialSwitch

/** A switch whose knob stretches under the finger and springs across. */
@Composable
fun Switch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    thumbContent: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    colors: SwitchColors = SwitchDefaults.colors(),
    interactionSource: MutableInteractionSource? = null,
) {
    if (!usesLensLook()) {
        MaterialSwitch(checked, onCheckedChange, modifier, thumbContent, enabled, colors, interactionSource)
        return
    }
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val position = animateFloatAsState(if (checked) 1f else 0f, LensMotion.press(), label = "switchKnob")
    val stretch = animateDpAsState(if (pressed) 7.dp else 0.dp, LensMotion.press(), label = "switchStretch")
    val on = lensAccentFill()
    val knob = lensOnAccentFill()
    val off = lensFill(strong = true)
    Spacer(
        modifier
            .then(
                if (onCheckedChange != null) {
                    Modifier
                        .minimumInteractiveComponentSize()
                        .toggleable(checked, source, null, enabled, Role.Switch, onCheckedChange)
                } else {
                    Modifier
                },
            ).alpha(if (enabled) 1f else 0.4f)
            .size(54.dp, 32.dp)
            .drawBehind {
                val at = position.value
                val shown = at.coerceIn(0f, 1f)
                drawRoundRect(lerp(off, on, shown), cornerRadius = CornerRadius(size.height / 2))
                val gap = 3.dp.toPx()
                val height = size.height - gap * 2
                val width = height + stretch.value.toPx()
                val travel = size.width - width - gap * 2
                val fromStart = gap + travel * at
                val x = if (layoutDirection == LayoutDirection.Ltr) fromStart else size.width - width - fromStart
                drawRoundRect(Color.Black.copy(alpha = 0.12f), Offset(x, gap + 1.dp.toPx()), Size(width, height), CornerRadius(height / 2))
                drawRoundRect(lerp(Color.White, knob, shown), Offset(x, gap), Size(width, height), CornerRadius(height / 2))
            },
    )
}

/** A round mark that draws its check when it is set. */
@Composable
fun Checkbox(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: CheckboxColors = CheckboxDefaults.colors(),
    interactionSource: MutableInteractionSource? = null,
) {
    if (!usesLensLook()) {
        MaterialCheckbox(checked, onCheckedChange, modifier, enabled, colors, interactionSource)
        return
    }
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val action =
        if (onCheckedChange != null) {
            Modifier.minimumInteractiveComponentSize().toggleable(checked, source, null, enabled, Role.Checkbox, onCheckedChange)
        } else {
            Modifier
        }
    LensMark(checked, enabled, source, filled = true, modifier = modifier.then(action))
}

/** One of several choices: the chosen one has a check mark and the others stay empty. */
@Composable
fun RadioButton(
    selected: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: RadioButtonColors = RadioButtonDefaults.colors(),
    interactionSource: MutableInteractionSource? = null,
) {
    if (!usesLensLook()) {
        MaterialRadioButton(selected, onClick, modifier, enabled, colors, interactionSource)
        return
    }
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val action =
        if (onClick != null) {
            Modifier.minimumInteractiveComponentSize().selectable(selected, source, null, enabled, Role.RadioButton, onClick)
        } else {
            Modifier
        }
    LensMark(selected, enabled, source, filled = false, modifier = modifier.then(action))
}

@Composable
private fun LensMark(
    checked: Boolean,
    enabled: Boolean,
    interactionSource: InteractionSource,
    filled: Boolean,
    modifier: Modifier,
) {
    val progress = animateFloatAsState(if (checked) 1f else 0f, LensMotion.press(), label = "checkMark")
    val fill = lensAccentFill()
    val scheme = MaterialTheme.colorScheme
    val mark by animateColorAsState(if (filled) lensOnAccentFill() else scheme.primary, label = "checkMarkColor")
    val ring = scheme.onSurfaceVariant.copy(alpha = 0.7f)
    val whole = remember { Path() }
    val part = remember { Path() }
    val measure = remember { PathMeasure() }
    Spacer(
        modifier
            .lensPress(interactionSource, 1.12f)
            .alpha(if (enabled) 1f else 0.4f)
            .size(24.dp)
            .drawBehind {
                val shown = progress.value
                if (filled) {
                    val line = 1.5.dp.toPx()
                    if (shown <
                        1f
                    ) {
                        drawCircle(ring, size.minDimension / 2 - line, style = Stroke(line), alpha = (1f - shown).coerceIn(0f, 1f))
                    }
                    if (shown > 0f) drawCircle(fill, size.minDimension / 2 * (0.6f + 0.4f * shown), alpha = shown.coerceIn(0f, 1f))
                }
                drawCheck(shown.coerceIn(0f, 1f), mark, whole, part, measure, if (filled) 0.5f else 0.72f)
            },
    )
}

private fun DrawScope.drawCheck(
    progress: Float,
    color: Color,
    whole: Path,
    part: Path,
    measure: PathMeasure,
    share: Float,
) {
    if (progress <= 0.02f) return
    val side = size.minDimension * share
    val left = (size.width - side) / 2
    val top = (size.height - side) / 2
    whole.rewind()
    whole.moveTo(left, top + side * 0.55f)
    whole.lineTo(left + side * 0.36f, top + side * 0.88f)
    whole.lineTo(left + side, top + side * 0.14f)
    measure.setPath(whole, false)
    part.rewind()
    measure.getSegment(0f, measure.length * progress, part, true)
    drawPath(part, color, style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
}
