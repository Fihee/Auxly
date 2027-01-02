package com.metrolist.shared.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import com.metrolist.shared.settings.Settings

/** The colors of the app around the player, for the look chosen in the settings. */
fun ColorScheme.appLook(
    darkTheme: Boolean,
    pureBlack: Boolean,
): ColorScheme {
    val settings = Settings.shared
    return when {
        // Dark Lens is black already.
        settings.usesLensLook -> {
            lens(darkTheme, keepAccent = settings.lensThemeColors, highContrast = settings.usesHighContrast)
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
