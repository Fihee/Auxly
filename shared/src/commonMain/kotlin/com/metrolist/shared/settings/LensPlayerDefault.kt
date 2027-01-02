package com.metrolist.shared.settings

import com.metrolist.shared.constants.LyricsNeutralColorKey
import com.russhwolf.settings.Settings as MultiplatformSettings

/** Every device starts with Lens. TVs and desktop have their own layouts of it. */
internal expect val usesLensPlayerByDefault: Boolean

/**
 * The cover, background, seek bar and lyrics alignment defaults belong to Lens where it is the default player. Settings stores
 * only changed values, so someone who already chose another player gets that player's previous styles written down instead of
 * falling back to Lens ones.
 */
internal fun keepStylesOfChosenPlayer(
    settings: MultiplatformSettings,
    lensIsDefault: Boolean = usesLensPlayerByDefault,
) {
    val chosen = settings.getIntOrNull("playerType") ?: return
    if (!lensIsDefault || chosen == PlayerType.LENS.ordinal) return
    earlierStyles.forEach { (key, value) ->
        if (settings.hasKey(key)) return@forEach
        when (value) {
            is Int -> settings.putInt(key, value)
            is String -> settings.putString(key, value)
            is Boolean -> settings.putBoolean(key, value)
        }
    }
}

/** Stored Lens styles that a backup with another player would otherwise keep, because restoring leaves missing settings alone. */
internal fun lensStyleKeysReplacedBy(
    backup: PortableSettings,
    settings: MultiplatformSettings,
    lensIsDefault: Boolean = usesLensPlayerByDefault,
): Set<String> {
    val restored =
        backup.entries
            .firstOrNull { it.key == "playerType" }
            ?.value
            ?.toIntOrNull()
    if (!lensIsDefault || restored == null || restored == PlayerType.LENS.ordinal) return emptySet()
    val backupKeys = backup.entries.mapTo(mutableSetOf(), PortableSetting::key)
    return lensStyles
        .filterTo(mutableMapOf()) { (key, value) ->
            key !in backupKeys &&
                value ==
                when (value) {
                    is Int -> settings.getIntOrNull(key)
                    is Boolean -> settings.getBooleanOrNull(key)
                    else -> settings.getStringOrNull(key)
                }
        }.keys
}

private val earlierStyles: Map<String, Any> =
    mapOf(
        "playerThumbnailStyle" to PlayerThumbnailStyle.COMPACT.ordinal,
        "playerBackgroundStyle" to PlayerBackgroundStyle.SOLID.ordinal,
        "sliderStyle" to SliderStyle.DEFAULT.ordinal,
        "lyricsTextPosition" to "CENTER",
        LyricsNeutralColorKey to false,
    )

private val lensStyles: Map<String, Any> =
    mapOf(
        "playerThumbnailStyle" to PlayerThumbnailStyle.FULLSCREEN.ordinal,
        "playerBackgroundStyle" to PlayerBackgroundStyle.BLURRED_ARTWORK.ordinal,
        "sliderStyle" to SliderStyle.LENS.ordinal,
        "lyricsTextPosition" to "LEFT",
        LyricsNeutralColorKey to true,
    )
