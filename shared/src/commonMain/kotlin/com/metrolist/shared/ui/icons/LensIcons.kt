package com.metrolist.shared.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** The thin line icons drawn for the Lens design. Everything it does not draw comes from [MetrolistIcons]. */
object LensIcons {
    val Back by lazy { lensIcon("Back", "M15 5l-7 7 7 7", autoMirror = true) }
    val Forward by lazy { lensIcon("Forward", "M9 5l7 7-7 7", autoMirror = true) }
    val Search by lazy { lensIcon("Search", "M4 10.5a6.5 6.5 0 1 0 13 0a6.5 6.5 0 1 0 -13 0M15.5 15.5L21 21") }
    val Person by lazy { lensIcon("Person", "M8.5 8.5a3.5 3.5 0 1 0 7 0a3.5 3.5 0 1 0 -7 0M5 20c.8-3.8 3.5-5.5 7-5.5s6.2 1.7 7 5.5") }
    val Playlists by lazy { lensIcon("Playlists", "M4 6h16M4 12h16M4 18h9", autoMirror = true) }
    val Album by lazy { lensIcon("Album", "M3.5 12a8.5 8.5 0 1 0 17 0a8.5 8.5 0 1 0 -17 0M10 12a2 2 0 1 0 4 0a2 2 0 1 0 -4 0") }
    val Songs by lazy {
        lensIcon("Songs", "M9 18V6l10-2v12M4 18a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0 -5 0M14 16a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0 -5 0")
    }
    val Heart by lazy { lensIcon("Heart", HEART) }
    val HeartFilled by lazy { lensIcon("HeartFilled", HEART, filled = true) }
    val Download by lazy { lensIcon("Download", "M12 4v11M7 11l5 5 5-5M5 20h14") }
    val Check by lazy { lensIcon("Check", "M5 12.5l4.5 4.5L19 7") }
    val Reorder by lazy { lensIcon("Reorder", "M3 7h18M3 12h18M3 17h18") }
    val Play by lazy { lensIcon("Play", "M7 4.5v15l12-7.5z", filled = true) }
    val Shuffle by lazy { lensIcon("Shuffle", "M3 7h4l9 10h5M3 17h4l2.5-2.8M13 9.5L16 7h5M18 4l3 3-3 3M18 14l3 3-3 3") }
}

private const val HEART = "M12 20s-7.5-4.6-7.5-10A4.2 4.2 0 0 1 12 7.4 4.2 4.2 0 0 1 19.5 10c0 5.4-7.5 10-7.5 10z"

private fun lensIcon(
    name: String,
    pathData: String,
    filled: Boolean = false,
    autoMirror: Boolean = false,
): ImageVector =
    ImageVector
        .Builder("Lens.$name", 24.dp, 24.dp, 24f, 24f, autoMirror = autoMirror)
        .apply {
            val color = SolidColor(Color.Black)
            addPath(
                pathData = PathParser().parsePathString(pathData).toNodes(),
                fill = color.takeIf { filled },
                stroke = color.takeIf { !filled },
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }.build()
