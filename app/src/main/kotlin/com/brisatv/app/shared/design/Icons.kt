package com.brisatv.app.shared.design

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.LocalContentColor

/** Original icon set on a 24-unit grid: rounded strokes, solid shapes only for "on" states. */
object Icons {
    private const val HEART = "M12,19.8C6,15.6 3.8,12.6 3.8,9.4C3.8,6.8 5.7,5 8,5C9.7,5 11.1,5.9 12,7.4" +
        "C12.9,5.9 14.3,5 16,5C18.3,5 20.2,6.8 20.2,9.4C20.2,12.6 18,15.6 12,19.8z"
    private const val PIN = "M8.5,4H15.5 M9.5,4V10L7,13.5H17L14.5,10V4 M12,13.5V20"
    private const val SIGNAL = "M12,17.8v0.2 M8.4,14.2a5.2,5.2 0 0 1 7.2,0 M5.4,11a9.6,9.6 0 0 1 13.2,0 M2.6,7.8a13.8,13.8 0 0 1 18.8,0"

    val Logo = icon("Logo", "M3,9.5H13.5a3,3 0 1 0 -3,-3 M3,13.5H18.5 M3,17.5H10.5a2.2,2.2 0 1 1 -2.2,2.2", strokeWidth = 2.4f)
    val Live = icon("Live", "M5,8.5H19a1.5,1.5 0 0 1 1.5,1.5V18.5a1.5,1.5 0 0 1 -1.5,1.5H5a1.5,1.5 0 0 1 -1.5,-1.5V10a1.5,1.5 0 0 1 1.5,-1.5z M8,4L12,8.5L16,4 M7.5,14.5c1.5,-2 3,-2 4.5,0s3,2 4.5,0")
    val Featured = icon("Featured", "M12,4L14.3,9.2L20,9.8L15.7,13.6L17,19.2L12,16.3L7,19.2L8.3,13.6L4,9.8L9.7,9.2z")
    val Movies = icon("Movies", "M4,9.5H20V18a2,2 0 0 1 -2,2H6a2,2 0 0 1 -2,-2z M4,9.5L5,5.2L20,4.5L19.6,9.5 M9.5,5L8.5,9.5 M14.7,4.8L13.7,9.5")
    val Series = icon("Series", "M4,10.5H20V19a1.5,1.5 0 0 1 -1.5,1.5H5.5A1.5,1.5 0 0 1 4,19z M6,7.2H18 M8,4H16 M10.5,13.2L14.5,15.5L10.5,17.8z")
    val Explore = icon("Explore", "M12,3.5a8.5,8.5 0 1 0 0,17a8.5,8.5 0 1 0 0,-17z M15.8,8.2L13.6,13.6L8.2,15.8L10.4,10.4z")
    val Search = icon("Search", "M10.5,4a6.5,6.5 0 1 0 0,13a6.5,6.5 0 1 0 0,-13z M15.3,15.3L20,20")
    val Guide = icon("Guide", "M5.5,5H18.5a2,2 0 0 1 2,2V17.5a2,2 0 0 1 -2,2H5.5a2,2 0 0 1 -2,-2V7a2,2 0 0 1 2,-2z M3.5,10H20.5 M9,10V19.5 M9,14.7H20.5 M15,10V14.7")
    val Sources = icon("Sources", "M4,7H20 M4,12H20 M4,17H11 M16.5,14.5V20 M13.7,17.3H19.3")
    val Online = icon("Online", SIGNAL)
    val Offline = icon("Offline", "$SIGNAL M4,20.5L20,3.5")
    val Heart = icon("Heart", HEART)
    val HeartFilled = icon("HeartFilled", HEART, filled = true)
    val Pin = icon("Pin", PIN, filled = true)
    val Play = icon("Play", "M8,5.5L18.5,12L8,18.5z", filled = true)
    val Pause = icon("Pause", "M8,6V18 M16,6V18", strokeWidth = 4f)
    val Fullscreen = icon("Fullscreen", "M4,9V4.5H9 M15,4.5H20V9 M20,15V19.5H15 M9,19.5H4V15")
    val Up = icon("Up", "M6,14.5L12,8.5L18,14.5")
    val Down = icon("Down", "M6,9.5L12,15.5L18,9.5")
    val Plus = icon("Plus", "M12,5V19 M5,12H19")
    val Trash = icon("Trash", "M5,7H19 M9.5,7V4.5H14.5V7 M7,7L7.8,19.5H16.2L17,7 M10.3,10.5V16 M13.7,10.5V16")
    val Refresh = icon("Refresh", "M19.5,12a7.5,7.5 0 1 1 -2.4,-5.5 M19.5,4V8H15.5")

    private fun icon(name: String, path: String, filled: Boolean = false, strokeWidth: Float = 1.9f): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
            .addPath(
                pathData = addPathNodes(path),
                fill = if (filled) SolidColor(Color.White) else null,
                stroke = SolidColor(Color.White),
                strokeLineWidth = strokeWidth,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
            .build()
}

@Composable
fun Icon(
    image: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    tint: Color = LocalContentColor.current,
) {
    Image(image, contentDescription, modifier.size(size), colorFilter = ColorFilter.tint(tint))
}
