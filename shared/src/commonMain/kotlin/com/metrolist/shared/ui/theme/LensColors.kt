package com.metrolist.shared.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.metrolist.shared.settings.Settings

/** The colors of the app around the player, for the look chosen in the settings. */
fun ColorScheme.appLook(
    darkTheme: Boolean,
    pureBlack: Boolean,
    isTv: Boolean = false,
): ColorScheme {
    val settings = Settings.shared
    return when {
        // Dark Lens is black already.
        settings.usesLensLook -> {
            val lens = lens(darkTheme, keepAccent = settings.lensThemeColors, highContrast = settings.usesHighContrast)
            if (isTv) lens.tvGlass(darkTheme, settings.lensThemeColors, settings.usesHighContrast) else lens
        }

        darkTheme && pureBlack -> {
            pureBlack()
        }

        else -> {
            this
        }
    }
}

/** The plain Lens surfaces, so covers bring the color. Unless [keepAccent], the accent is the Lens blue as well. */
private fun ColorScheme.lens(
    darkTheme: Boolean,
    keepAccent: Boolean,
    highContrast: Boolean,
): ColorScheme {
    val neutral =
        if (darkTheme) {
            val ink = Color(0xFFF4F5FA)
            val muted = if (highContrast) ink else Color(0xFFA4A9BB)
            copy(
                background = Color.Black,
                onBackground = ink,
                surface = Color.Black,
                onSurface = ink,
                surfaceVariant = Color(0xFF1E2029),
                onSurfaceVariant = muted,
                surfaceTint = Color.Transparent,
                surfaceDim = Color.Black,
                surfaceBright = Color(0xFF2A2C37),
                surfaceContainerLowest = Color.Black,
                surfaceContainerLow = Color(0xFF14151C),
                surfaceContainer = Color(0xFF191A22),
                surfaceContainerHigh = Color(0xFF1E2029),
                surfaceContainerHighest = Color(0xFF2A2C37),
                outline = if (highContrast) muted else Color(0xFF6D7284),
                outlineVariant = if (highContrast) muted else Color(0xFF2A2C37),
            )
        } else {
            val ink = Color(0xFF12131C)
            val muted = if (highContrast) ink else Color(0xFF5F6375)
            copy(
                background = Color.White,
                onBackground = ink,
                surface = Color.White,
                onSurface = ink,
                surfaceVariant = Color(0xFFECEEF4),
                onSurfaceVariant = muted,
                surfaceTint = Color.Transparent,
                surfaceDim = Color(0xFFE3E5ED),
                surfaceBright = Color.White,
                surfaceContainerLowest = Color.White,
                surfaceContainerLow = Color(0xFFF7F8FB),
                surfaceContainer = Color(0xFFF3F4F9),
                surfaceContainerHigh = Color(0xFFECEEF4),
                surfaceContainerHighest = Color(0xFFE3E5ED),
                outline = if (highContrast) muted else Color(0xFF8A8FA1),
                outlineVariant = if (highContrast) muted else Color(0xFFE3E5ED),
            )
        }
    if (keepAccent) return neutral
    return if (darkTheme) {
        val accent = if (highContrast) Color(0xFFCFDAFF) else Color(0xFF86A8FF)
        val tint = Color(0xFF1C2647)
        val onTint = Color(0xFFCFDAFF)
        neutral.copy(
            primary = accent,
            onPrimary = Color(0xFF0B1434),
            primaryContainer = tint,
            onPrimaryContainer = onTint,
            inversePrimary = Color(0xFF1F5BFF),
            secondary = accent,
            onSecondary = Color(0xFF0B1434),
            secondaryContainer = tint,
            onSecondaryContainer = onTint,
            tertiary = accent,
            onTertiary = Color(0xFF0B1434),
            tertiaryContainer = tint,
            onTertiaryContainer = onTint,
        )
    } else {
        val accent = if (highContrast) Color(0xFF1B2F96) else Color(0xFF1F5BFF)
        val tint = Color(0xFFE3E7FB)
        val onTint = Color(0xFF1B2F96)
        neutral.copy(
            primary = accent,
            onPrimary = Color.White,
            primaryContainer = tint,
            onPrimaryContainer = onTint,
            inversePrimary = Color(0xFF86A8FF),
            secondary = accent,
            onSecondary = Color.White,
            secondaryContainer = tint,
            onSecondaryContainer = onTint,
            tertiary = accent,
            onTertiary = Color.White,
            tertiaryContainer = tint,
            onTertiaryContainer = onTint,
        )
    }
}

/**
 * Turns everything that lies on a television page into clear glass, so the colors of the cover behind the page show through.
 * The pages themselves are see-through. What floats above them draws its own backdrop.
 */
private fun ColorScheme.tvGlass(
    darkTheme: Boolean,
    keepAccent: Boolean,
    highContrast: Boolean,
): ColorScheme {
    val ink = onSurface

    fun glass(alpha: Float) = ink.copy(alpha = alpha)
    val page = surface.copy(alpha = 0f)
    val clear =
        copy(
            background = page,
            surface = page,
            surfaceVariant = glass(0.12f),
            onSurfaceVariant = if (highContrast) ink else glass(0.7f),
            surfaceBright = glass(0.18f),
            surfaceContainerLowest = glass(0.04f),
            surfaceContainerLow = glass(0.07f),
            surfaceContainer = glass(0.09f),
            surfaceContainerHigh = glass(0.12f),
            surfaceContainerHighest = glass(0.17f),
            outline = glass(if (highContrast) 0.9f else 0.42f),
            outlineVariant = glass(if (highContrast) 0.7f else 0.14f),
        )
    if (keepAccent) return clear
    val onInk = if (darkTheme) Color(0xFF101116) else Color.White
    return clear.copy(
        primary = ink,
        onPrimary = onInk,
        primaryContainer = glass(0.2f),
        onPrimaryContainer = ink,
        secondary = ink,
        onSecondary = onInk,
        secondaryContainer = glass(0.16f),
        onSecondaryContainer = ink,
        tertiary = ink,
        onTertiary = onInk,
        tertiaryContainer = glass(0.16f),
        onTertiaryContainer = ink,
    )
}

/** A weaker form of a container color. Glass colors are faint already, and setting their alpha would make them solid. */
fun Color.faded(alpha: Float): Color = copy(alpha = if (this.alpha < 1f) this.alpha * alpha else alpha)

/** The color of the page for what has to hide something, because television pages are see-through in the Lens look. */
val ColorScheme.opaqueSurface: Color get() = surface.copy(alpha = 1f)

/** The television colors inside a window that has no glass of its own: the same tones, but solid. */
internal fun ColorScheme.solidGlass(): ColorScheme {
    val dark = surface.luminance() < 0.5f

    fun tone(
        onDark: Long,
        onLight: Long,
    ) = Color(if (dark) onDark else onLight)
    return copy(
        background = tone(0xFF17181E, 0xFFF7F8FB),
        surface = tone(0xFF17181E, 0xFFF7F8FB),
        surfaceContainerLowest = tone(0xFF121318, 0xFFFFFFFF),
        surfaceContainerLow = tone(0xFF23242C, 0xFFFFFFFF),
        surfaceContainer = tone(0xFF2A2B34, 0xFFF3F4F9),
        surfaceContainerHigh = tone(0xFF2A2B34, 0xFFF3F4F9),
        surfaceContainerHighest = tone(0xFF393B46, 0xFFE3E5ED),
    )
}
