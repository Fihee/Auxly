package com.metrolist.shared.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** The tab and player icons drawn for the Lens design, with round 1.9 dp lines. */
object LensPlayerIcons {
    val Home by lensIcon(
        "Home",
        LensPath("M3.5 11.5L12 4l8.5 7.5"),
        LensPath("M6 10.5V20h4.5v-5.5h3V20H18v-9.5L12 5z", filled = true),
    )
    val New by lensIcon(
        "New",
        LensPath(
            box(4.5f, 4.5f, 6.4f, 6.4f, 1f) + box(4.5f, 13.1f, 6.4f, 6.4f, 1f) +
                box(13.1f, 4.5f, 6.4f, 6.4f, 1f) + box(13.1f, 13.1f, 6.4f, 6.4f, 1f),
            filled = true,
        ),
    )
    val People by lensIcon(
        "People",
        LensPath(
            circle(8.5f, 9f, 3.2f) + circle(16.5f, 10.5f, 2.5f) +
                "M2.8 19c.6-3.4 2.9-5 5.7-5s5.1 1.6 5.7 5M16 15.2c2.7-.2 4.6 1 5.2 3.8",
        ),
    )
    val Library by lensIcon(
        "Library",
        LensPath("M7.5 3h9M6 6h12" + box(4.5f, 9f, 15f, 12f, 2.5f) + "M10.5 18v-5.5l4-1V17"),
        LensPath(circle(9.5f, 18f, 1f) + circle(13.5f, 17f, 1f), filled = true),
    )
    val Search by lensIcon("Search", LensPath(circle(10.5f, 10.5f, 6.5f) + "M15.5 15.5L21 21"))
    val Star by lensIcon("Star", LensPath(STAR))
    val StarFilled by lensIcon("StarFilled", LensPath(STAR, filled = true))
    val Lyrics by lensIcon(
        "Lyrics",
        LensPath(
            "M5.5 4h13A2.5 2.5 0 0 1 21 6.5v8a2.5 2.5 0 0 1-2.5 2.5H12l-4.5 4v-4h-2A2.5 2.5 0 0 1 3 14.5v-8A2.5 2.5 0 0 1 5.5 4z",
        ),
        LensPath("M9.5 9v1.5c0 1-.5 1.7-1.3 2M15 9v1.5c0 1-.5 1.7-1.3 2", width = 2.4f),
    )
    val Sound by lensIcon(
        "Sound",
        LensPath("M5 20v-6M5 10V4M12 20v-9M12 7V4M19 20v-4M19 12V4M2.8 14h4.4M9.8 7h4.4M16.8 16h4.4"),
    )
    val PlayOn by lensIcon(
        "PlayOn",
        LensPath("M7.2 17.5A8.3 8.3 0 1 1 16.8 17.5M9 14.3a4.6 4.6 0 1 1 6 0"),
        LensPath("M12 13.5l5 6.5H7z", filled = true, width = 1f),
    )
    val Queue by lensIcon(
        "Queue",
        LensPath("M9 6h11M9 12h11M9 18h11"),
        LensPath("M4 6h.1M4 12h.1M4 18h.1", width = 2.6f),
        mirrors = true,
    )
    val Volume by lensIcon(
        "Volume",
        LensPath("M2 9.5v5h3l5 4v-13l-5 4z", filled = true, width = 0f),
        LensPath("M13 9.5a4 4 0 0 1 0 5M15.8 7.5a7 7 0 0 1 0 9M18.6 5.5a10 10 0 0 1 0 13"),
    )
    val Previous by lensIcon("Previous", LensPath("M21 6.5v11L12.5 12zM11.5 6.5v11L3 12z", filled = true))
    val Next by lensIcon("Next", LensPath("M3 6.5v11l8.5-5.5zM12.5 6.5v11l8.5-5.5z", filled = true))
    val Play by lensIcon("Play", LensPath("M7 4.5v15l12-7.5z", filled = true, width = 0f))
    val Pause by lensIcon("Pause", LensPath("M7 5h3.6v14H7zM13.4 5H17v14h-3.6z", filled = true, width = 0f))
    val MoveUp by lensIcon("MoveUp", LensPath("M12 19V5M6 11l6-6 6 6"))
    val Remove by lensIcon("Remove", LensPath("M6 6l12 12M18 6L6 18"))
    val Translate by lensIcon(
        "Translate",
        LensPath(
            "M3 5.5h10M8 3.5v2M11 5.5c-.8 3.8-3.5 6.6-7 8M5.5 8.5c1.2 2.3 3.3 4 5.8 5M12 20.5l4.3-10 4.3 10M13.5 17.2h5.6",
        ),
    )
    val Shuffle by lensIcon(
        "Shuffle",
        LensPath("M3 7h4l9 10h5M3 17h4l2.5-2.8M13 9.5L16 7h5M18 4l3 3-3 3M18 14l3 3-3 3"),
    )
    val Repeat by lensIcon(
        "Repeat",
        LensPath("M4 11V9a3 3 0 0 1 3-3h13M17 3l3 3-3 3M20 13v2a3 3 0 0 1-3 3H4M7 21l-3-3 3-3"),
    )
    val Blend by lensIcon("Blend", LensPath(circle(9f, 12f, 5.5f) + circle(15f, 12f, 5.5f)))
    val Autoplay by lensIcon(
        "Autoplay",
        LensPath(
            "M12 12c-1.7-2.6-3.3-4-5.3-4a4 4 0 0 0 0 8c2 0 3.6-1.4 5.3-4s3.3-4 5.3-4a4 4 0 0 1 0 8c-2 0-3.6-1.4-5.3-4z",
        ),
    )
}

private const val STAR = "M12 3.8l2.5 5.2 5.7.8-4.1 4 1 5.7-5.1-2.7-5.1 2.7 1-5.7-4.1-4 5.7-.8z"

private class LensPath(
    val data: String,
    val filled: Boolean = false,
    val width: Float = 1.9f,
)

private fun circle(
    x: Float,
    y: Float,
    radius: Float,
) = "M${x - radius} ${y}a$radius $radius 0 1 0 ${radius * 2} 0a$radius $radius 0 1 0 ${-radius * 2} 0z"

private fun box(
    x: Float,
    y: Float,
    width: Float,
    height: Float,
    corner: Float,
): String {
    val across = width - corner * 2
    val down = height - corner * 2
    return "M${x + corner} ${y}h${across}a$corner $corner 0 0 1 $corner ${corner}v${down}a$corner $corner 0 0 1 ${-corner} $corner" +
        "h${-across}a$corner $corner 0 0 1 ${-corner} ${-corner}v${-down}a$corner $corner 0 0 1 $corner ${-corner}z"
}

private fun lensIcon(
    name: String,
    vararg paths: LensPath,
    mirrors: Boolean = false,
): Lazy<ImageVector> =
    lazy(LazyThreadSafetyMode.NONE) {
        ImageVector
            .Builder("Lens.$name", 24.dp, 24.dp, 24f, 24f, autoMirror = mirrors)
            .apply {
                val color = SolidColor(Color.Black)
                paths.forEach { path ->
                    addPath(
                        pathData = PathParser().parsePathString(path.data).toNodes(),
                        fill = color.takeIf { path.filled },
                        stroke = color.takeIf { path.width > 0f },
                        strokeLineWidth = path.width,
                        strokeLineCap = StrokeCap.Round,
                        strokeLineJoin = StrokeJoin.Round,
                    )
                }
            }.build()
    }
