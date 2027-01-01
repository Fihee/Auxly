package com.metrolist.shared.settings

import com.russhwolf.settings.Settings as MultiplatformSettings

/** The desktop player has its own layout, and TVs are driven by a remote, so only phones and tablets start with Lens. */
internal expect val usesLensPlayerByDefault: Boolean

/**
 * The cover, background and seek bar defaults belong to Lens where it is the default player. Settings stores only changed values,
 * so someone who already chose another player gets that player's previous styles written down instead of falling back to Lens ones.
 */
internal fun keepStylesOfChosenPlayer(
    settings: MultiplatformSettings,
    lensIsDefault: Boolean = usesLensPlayerByDefault,
) {
    val chosen = settings.getIntOrNull("playerType") ?: return
    if (!lensIsDefault || chosen == PlayerType.LENS.ordinal) return
    earlierStyles.forEach { (key, value) -> if (!settings.hasKey(key)) settings.putInt(key, value) }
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
    return lensStyles.filterTo(mutableMapOf()) { (key, value) -> key !in backupKeys && settings.getIntOrNull(key) == value }.keys
}

private val earlierStyles =
    mapOf(
        "playerThumbnailStyle" to PlayerThumbnailStyle.COMPACT.ordinal,
        "playerBackgroundStyle" to PlayerBackgroundStyle.SOLID.ordinal,
        "sliderStyle" to SliderStyle.DEFAULT.ordinal,
    )

private val lensStyles =
    mapOf(
        "playerThumbnailStyle" to PlayerThumbnailStyle.FULLSCREEN.ordinal,
        "playerBackgroundStyle" to PlayerBackgroundStyle.BLURRED_ARTWORK.ordinal,
        "sliderStyle" to SliderStyle.LENS.ordinal,
    )
