package com.metrolist.shared.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import com.metrolist.shared.ui.design.lens.usesLensLook
import com.metrolist.shared.ui.design.lens.usesLensTvLook

/** One typeface drawn for small [text] and for large [titles]. */
@Immutable
internal class LensFonts(
    val text: FontFamily,
    val titles: FontFamily,
)

/** The font that replaces the system font in Lens, or null on Apple devices, which keep their own. */
@Composable
internal expect fun lensFonts(): LensFonts?

/** Lens sets text tighter than Material, and larger text tighter still. A font chosen in Settings stays. */
@Composable
fun Typography.appLook(): Typography {
    if (!usesLensLook() && !usesLensTvLook()) return this
    val fonts = lensFonts()
    return remember(this, fonts) {
        fun TextStyle.styled(
            spacing: TextUnit,
            font: FontFamily?,
        ) = copy(
            letterSpacing = spacing,
            fontFamily = font.takeIf { fontFamily == null || fontFamily == FontFamily.Default } ?: fontFamily,
        )

        fun TextStyle.title() = styled((-0.02).em, fonts?.titles)

        fun TextStyle.text() = styled((-0.012).em, fonts?.text)

        fun TextStyle.small() = styled(0.em, fonts?.text)
        copy(
            displayLarge = displayLarge.title(),
            displayMedium = displayMedium.title(),
            displaySmall = displaySmall.title(),
            headlineLarge = headlineLarge.title(),
            headlineMedium = headlineMedium.title(),
            headlineSmall = headlineSmall.title(),
            titleLarge = titleLarge.title(),
            titleMedium = titleMedium.text(),
            titleSmall = titleSmall.text(),
            bodyLarge = bodyLarge.text(),
            bodyMedium = bodyMedium.text(),
            bodySmall = bodySmall.small(),
            labelLarge = labelLarge.text(),
            labelMedium = labelMedium.small(),
            labelSmall = labelSmall.small(),
            // Controls that blend a plain and an emphasized style, such as the sleep timer wheels, need the same unit in both.
            displayLargeEmphasized = displayLargeEmphasized.title(),
            displayMediumEmphasized = displayMediumEmphasized.title(),
            displaySmallEmphasized = displaySmallEmphasized.title(),
            headlineLargeEmphasized = headlineLargeEmphasized.title(),
            headlineMediumEmphasized = headlineMediumEmphasized.title(),
            headlineSmallEmphasized = headlineSmallEmphasized.title(),
            titleLargeEmphasized = titleLargeEmphasized.title(),
            titleMediumEmphasized = titleMediumEmphasized.text(),
            titleSmallEmphasized = titleSmallEmphasized.text(),
            bodyLargeEmphasized = bodyLargeEmphasized.text(),
            bodyMediumEmphasized = bodyMediumEmphasized.text(),
            bodySmallEmphasized = bodySmallEmphasized.small(),
            labelLargeEmphasized = labelLargeEmphasized.text(),
            labelMediumEmphasized = labelMediumEmphasized.small(),
            labelSmallEmphasized = labelSmallEmphasized.small(),
        )
    }
}
