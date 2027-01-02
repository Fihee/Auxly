package com.metrolist.shared.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.onest
import com.metrolist.shared.ui.design.lens.usesLensLook
import com.metrolist.shared.ui.design.lens.usesLensTvLook
import org.jetbrains.compose.resources.Font

private val LensFontWeights = listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold, FontWeight.ExtraBold)

/** The font, weights and letter spacing of the Lens design. A font chosen in Settings stays. */
@Composable
fun Typography.appLook(): Typography {
    if (!usesLensLook() && !usesLensTvLook()) return this
    val lensFont = lensFontFamily()
    return remember(this, lensFont) {
        fun TextStyle.lens(
            spacing: Float = 0f,
            weight: FontWeight? = fontWeight,
        ) = copy(
            fontFamily = if (fontFamily == null || fontFamily == FontFamily.Default) lensFont else fontFamily,
            fontWeight = weight,
            letterSpacing = spacing.em,
        )
        copy(
            displayLarge = displayLarge.lens(-0.03f),
            displayMedium = displayMedium.lens(-0.03f),
            displaySmall = displaySmall.lens(-0.03f),
            headlineLarge = headlineLarge.lens(-0.03f),
            headlineMedium = headlineMedium.lens(-0.02f),
            headlineSmall = headlineSmall.lens(-0.02f),
            titleLarge = titleLarge.lens(-0.015f, FontWeight.Bold),
            titleMedium = titleMedium.lens(),
            titleSmall = titleSmall.lens(),
            bodyLarge = bodyLarge.lens(),
            bodyMedium = bodyMedium.lens(),
            bodySmall = bodySmall.lens(),
            labelLarge = labelLarge.lens(weight = FontWeight.SemiBold),
            labelMedium = labelMedium.lens(weight = FontWeight.SemiBold),
            labelSmall = labelSmall.lens(weight = FontWeight.SemiBold),
            // Controls that blend a plain and an emphasized style, such as the sleep timer wheels, need the same unit in both.
            displayLargeEmphasized = displayLargeEmphasized.lens(-0.03f),
            displayMediumEmphasized = displayMediumEmphasized.lens(-0.03f),
            displaySmallEmphasized = displaySmallEmphasized.lens(-0.03f),
            headlineLargeEmphasized = headlineLargeEmphasized.lens(-0.03f),
            headlineMediumEmphasized = headlineMediumEmphasized.lens(-0.02f),
            headlineSmallEmphasized = headlineSmallEmphasized.lens(-0.02f),
            titleLargeEmphasized = titleLargeEmphasized.lens(-0.015f),
            titleMediumEmphasized = titleMediumEmphasized.lens(),
            titleSmallEmphasized = titleSmallEmphasized.lens(),
            bodyLargeEmphasized = bodyLargeEmphasized.lens(),
            bodyMediumEmphasized = bodyMediumEmphasized.lens(),
            bodySmallEmphasized = bodySmallEmphasized.lens(),
            labelLargeEmphasized = labelLargeEmphasized.lens(),
            labelMediumEmphasized = labelMediumEmphasized.lens(),
            labelSmallEmphasized = labelSmallEmphasized.lens(),
        )
    }
}

@Composable
private fun lensFontFamily(): FontFamily {
    val fonts =
        LensFontWeights.map { weight ->
            Font(Res.font.onest, weight, FontStyle.Normal, FontVariation.Settings(FontVariation.weight(weight.weight)))
        }
    return remember(fonts) { FontFamily(fonts) }
}
