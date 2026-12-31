package com.brisatv.app.shared.design

import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.LocalTextStyle
import com.brisatv.app.R

/** "Sea breeze at night". */
object Palette {
    val Ink = Color(0xFF08131C)
    val Deep = Color(0xFF0D1F2D)
    val Raised = Color(0xFF13293A)
    val RaisedHigh = Color(0xFF1B384D)
    val Text = Color(0xFFEAF2F5)
    val TextMuted = Color(0xFF9FB4C0)
    val Sand = Color(0xFFFFB86B)
    val OnSand = Color(0xFF2B1800)
    val Seafoam = Color(0xFF7FD6C2)
    val Coral = Color(0xFFFF8A7A)

    /** The screen background; [top] and [bottom] place the screen relative to whatever draws it. */
    fun background(top: Float, bottom: Float) = Brush.verticalGradient(listOf(Deep, Ink), top, bottom)
}

object Space {
    val XS = 4.dp
    val S = 8.dp
    val M = 12.dp
    val L = 16.dp
    val XL = 24.dp

    /** Five percent of a 960 x 540 dp screen, the area some TVs crop. */
    val ScreenH = 48.dp
    val ScreenV = 27.dp
}

object Shapes {
    val Small = RoundedCornerShape(8.dp)
    val Medium = RoundedCornerShape(12.dp)
    val Large = RoundedCornerShape(18.dp)
    val Pill = RoundedCornerShape(50)
}

object Motion {
    const val FOCUS_MILLIS = 170
    const val FADE_MILLIS = 220
    const val HERO_DELAY_MILLIS = 250L
    const val FOCUS_SCALE = 1.06f
}

/** Variable axes need Android 8; older versions would show every weight as Light, so they use the system font. */
@OptIn(ExperimentalTextApi::class)
private val figtree: FontFamily =
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
        FontFamily.SansSerif
    } else {
        FontFamily(
            listOf(FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold).map { weight ->
                Font(R.font.figtree, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))
            },
        )
    }

/** Sized for reading from three metres; nothing goes below 14 sp. */
object Type {
    private fun style(size: Int, line: Int, weight: FontWeight, spacing: Double = 0.0) = TextStyle(
        fontFamily = figtree,
        fontSize = size.sp,
        lineHeight = line.sp,
        fontWeight = weight,
        letterSpacing = spacing.sp,
    )

    val Display = style(38, 42, FontWeight.Bold, -0.6)
    val Headline = style(28, 34, FontWeight.Bold, -0.3)
    val Title = style(20, 26, FontWeight.SemiBold)
    val Body = style(16, 22, FontWeight.Medium)
    val BodyStrong = style(16, 22, FontWeight.SemiBold)
    val Label = style(14, 19, FontWeight.Medium)
    val LabelStrong = style(14, 19, FontWeight.Bold)
}

@Composable
fun BrisaTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalContentColor provides Palette.Text, LocalTextStyle provides Type.Body) {
        Box(Modifier.fillMaxSize().drawBehind { drawRect(Palette.background(0f, size.height)) }) { content() }
    }
}
