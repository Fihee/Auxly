package com.metrolist.shared.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.inter
import org.jetbrains.compose.resources.Font

private val LensFontWeights = listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold, FontWeight.ExtraBold)

@Composable
internal actual fun lensFonts(): LensFonts? {
    val text = interFamily(opticalSize = 15f)
    val titles = interFamily(opticalSize = 28f)
    return remember(text, titles) { LensFonts(text, titles) }
}

@Composable
private fun interFamily(opticalSize: Float): FontFamily {
    val fonts =
        LensFontWeights.map { weight ->
            Font(
                resource = Res.font.inter,
                weight = weight,
                style = FontStyle.Normal,
                variationSettings =
                    FontVariation.Settings(
                        FontVariation.weight(weight.weight),
                        FontVariation.Setting("opsz", opticalSize),
                    ),
            )
        }
    return remember(fonts) { FontFamily(fonts) }
}
