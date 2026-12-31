package com.brisatv.app.shared.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.brisatv.core.domain.Channel
import com.brisatv.core.domain.LibraryItem
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/** The artwork of [item]: its own image when it has one that loads, otherwise a generated cover. */
@Composable
fun Artwork(item: LibraryItem, modifier: Modifier = Modifier, initials: Boolean = true) {
    val url = item.artworkUrl
    var loaded by remember(url) { mutableStateOf(false) }
    val isLogo = item is Channel && item.isLive
    Box(modifier, contentAlignment = Alignment.Center) {
        if (!loaded) Cover(item.id, if (initials) initialsOf(item.title) else null)
        if (url != null) {
            AsyncImage(
                model = url,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (loaded && isLogo) Modifier.background(Palette.RaisedHigh).padding(Space.XS) else Modifier),
                contentScale = if (isLogo) ContentScale.Fit else ContentScale.Crop,
                onSuccess = { loaded = true },
            )
        }
    }
}

/** Night seascape derived only from [seed], so the same item always looks the same. */
@Composable
fun Cover(seed: String, initials: String?, modifier: Modifier = Modifier) {
    val scene = remember(seed) { Scene.of(seed) }
    BoxWithConstraints(modifier.fillMaxSize().clipToBounds().drawScene(scene, moonShift = if (initials == null) 0.2f else 0f)) {
        if (initials != null) {
            val side = minOf(maxWidth, maxHeight).value
            Text(
                initials,
                modifier = Modifier.align(Alignment.Center),
                style = Type.Display.copy(fontSize = (side * 0.38f).sp, lineHeight = (side * 0.42f).sp),
                color = Color.White.copy(alpha = 0.95f),
                maxLines = 1,
            )
        }
    }
}

/** Up to two letters, skipping short words such as articles when there are enough longer ones. */
internal fun initialsOf(title: String): String {
    val words = title.split(' ', '-', '.', '_').map { it.filter(Char::isLetterOrDigit) }.filter(String::isNotEmpty)
    val significant = words.filter { it.length > 3 || it.first().isDigit() }
    return (if (significant.size >= 2) significant else words).take(2).joinToString("") { it.take(1).uppercase() }
}

private class Wave(val baseline: Float, val height: Float, val cycles: Float, val phase: Float)

private class Scene(val colors: CoverColors, val moonX: Float, val moonY: Float, val waves: List<Wave>) {
    companion object {
        fun of(seed: String): Scene {
            val random = Random(seed.hashCode())
            return Scene(
                colors = coverPalettes[random.nextInt(coverPalettes.size)],
                moonX = 0.71f + random.nextFloat() * 0.06f,
                moonY = 0.17f + random.nextFloat() * 0.08f,
                waves = List(4) { index ->
                    Wave(
                        baseline = 0.48f + index * 0.14f + random.nextFloat() * 0.05f,
                        height = 0.04f + random.nextFloat() * 0.05f,
                        cycles = 0.7f + random.nextFloat() * 0.8f,
                        phase = random.nextFloat(),
                    )
                },
            )
        }
    }
}

private class CoverColors(sky: Long, horizon: Long, sea: Long, moon: Long) {
    val sky = Color(sky)
    val horizon = Color(horizon)
    val sea = Color(sea)
    val moon = Color(moon)
}

private val coverPalettes = listOf(
    CoverColors(0xFF123A52, 0xFF2C7A86, 0xFF7FD6C2, 0xFFFFE2B8),
    CoverColors(0xFF1E2454, 0xFF5A4B8C, 0xFFB79BE0, 0xFFFFD0DA),
    CoverColors(0xFF3A1F3F, 0xFFA04E5E, 0xFFFFA98A, 0xFFFFE3B0),
    CoverColors(0xFF0F3B3A, 0xFF2F7F62, 0xFFA9DB9A, 0xFFF4F1C4),
    CoverColors(0xFF15304F, 0xFF3D6FA8, 0xFF9CC8F0, 0xFFFFF0D2),
    CoverColors(0xFF42261C, 0xFFB06A34, 0xFFFFC27C, 0xFFFFEBC9),
    CoverColors(0xFF22303C, 0xFF4F6F80, 0xFFB5CDD6, 0xFFFFDDB0),
    CoverColors(0xFF3B1836, 0xFF8A3F7C, 0xFFE59AC8, 0xFFFFE0C2),
)

/**
 * Paths and gradients are built once per size and reused by every later frame. [moonShift] moves the moon towards
 * the middle on large covers without initials, clear of the clock.
 */
private fun Modifier.drawScene(scene: Scene, moonShift: Float): Modifier = drawWithCache {
    val sky = Brush.verticalGradient(listOf(scene.colors.sky, scene.colors.horizon))
    val moonCenter = Offset(size.width * (scene.moonX - moonShift), size.height * scene.moonY)
    val moonRadius = size.minDimension * 0.1f
    val halo = Brush.radialGradient(
        listOf(scene.colors.moon.copy(alpha = 0.35f), Color.Transparent),
        center = moonCenter,
        radius = moonRadius * 4f + 1f,
    )
    val waves = scene.waves.mapIndexed { index, wave ->
        val depth = index / (scene.waves.size - 1f)
        val color = lerp(scene.colors.sea, scene.colors.sky, 0.3f + depth * 0.6f)
        wavePath(wave, size.width, size.height) to color.copy(alpha = 0.5f + depth * 0.4f)
    }
    onDrawBehind {
        drawRect(sky)
        drawCircle(halo, moonRadius * 4f, moonCenter)
        drawCircle(scene.colors.moon, moonRadius, moonCenter, alpha = 0.9f)
        waves.forEach { (path, color) -> drawPath(path, color) }
    }
}

private fun wavePath(wave: Wave, width: Float, height: Float) = Path().apply {
    val steps = 32
    moveTo(0f, height)
    for (step in 0..steps) {
        val fraction = step / steps.toFloat()
        val angle = (fraction * wave.cycles + wave.phase) * 2 * PI.toFloat()
        lineTo(width * fraction, height * (wave.baseline + wave.height * sin(angle)))
    }
    lineTo(width, height)
    close()
}

/** Dissolves the left and bottom edges; each value is the fraction of the size that takes part in the fade. */
fun Modifier.fadeEdges(start: Float, bottom: Float): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithCache {
            val horizontal = Brush.horizontalGradient(
                0f to Color.Transparent,
                start * 0.5f to Color.Black.copy(alpha = 0.35f),
                start to Color.Black,
            )
            val vertical = Brush.verticalGradient(1f - bottom to Color.Black, 1f to Color.Transparent)
            onDrawWithContent {
                drawContent()
                drawRect(horizontal, blendMode = BlendMode.DstIn)
                drawRect(vertical, blendMode = BlendMode.DstIn)
            }
        }
