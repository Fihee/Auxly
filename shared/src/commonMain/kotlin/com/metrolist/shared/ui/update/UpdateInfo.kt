package com.metrolist.shared.ui.update

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.updates_version
import com.metrolist.shared.ui.components.controls.lensFill
import com.metrolist.shared.ui.design.lens.usesLensLook
import org.jetbrains.compose.resources.stringResource

@Composable
fun UpdateInfo(
    version: String,
    details: List<Pair<String, String>>,
    versionLabel: String = stringResource(Res.string.updates_version),
) {
    val lens = usesLensLook()
    val outer = if (lens) 22.dp else 24.dp
    val inner = if (lens) 22.dp else 4.dp
    val gap = if (lens) 8.dp else 2.dp
    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
        InfoTile(
            label = versionLabel,
            value = version,
            containerColor = if (lens) lensFill() else MaterialTheme.colorScheme.primaryContainer,
            contentColor = if (lens) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onPrimaryContainer,
            shape = RoundedCornerShape(topStart = outer, topEnd = outer, bottomStart = inner, bottomEnd = inner),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier = Modifier.height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(gap),
        ) {
            details.forEachIndexed { index, (label, value) ->
                InfoTile(
                    label = label,
                    value = value,
                    containerColor = if (lens) lensFill() else MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = if (lens) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSecondaryContainer,
                    shape =
                        RoundedCornerShape(
                            topStart = inner,
                            topEnd = inner,
                            bottomStart = if (index == 0) outer else inner,
                            bottomEnd = if (index == details.lastIndex) outer else inner,
                        ),
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
            }
        }
    }
}

@Composable
private fun InfoTile(
    label: String,
    value: String,
    containerColor: Color,
    contentColor: Color,
    shape: RoundedCornerShape,
    modifier: Modifier = Modifier,
) {
    val lens = usesLensLook()
    Column(
        modifier = modifier.background(containerColor, shape).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = if (lens) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge, color = contentColor)
        Text(
            text = value,
            style =
                (if (lens) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge)
                    .copy(
                        fontFamily =
                            FontFamily.Monospace.takeUnless {
                                lens
                            },
                        fontWeight = FontWeight.Bold,
                    ),
            color = contentColor,
        )
    }
}
