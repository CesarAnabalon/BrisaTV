package com.brisatv.app.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.roundToIntRect

enum class VideoPlacement { HIDDEN, PREVIEW, FULLSCREEN }

/** Where the preview goes; written by the screen that reserves room for it. */
@Stable
class PreviewSlot {
    internal var bounds by mutableStateOf(IntRect.Zero)
}

fun Modifier.previewSlot(slot: PreviewSlot): Modifier =
    onGloballyPositioned { slot.bounds = it.boundsInRoot().roundToIntRect() }

/**
 * Draws the only video surface of the app underneath [content]. Changing between preview and full screen just
 * lays the same surface out again; [content] must leave the area above it transparent.
 */
@Composable
fun PlaybackStage(
    engine: PlaybackEngine,
    placement: VideoPlacement,
    slot: PreviewSlot,
    content: @Composable () -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        if (placement != VideoPlacement.HIDDEN) {
            engine.Video(
                Modifier.layout { measurable, constraints ->
                    val full = IntRect(0, 0, constraints.maxWidth, constraints.maxHeight)
                    val bounds = if (placement == VideoPlacement.FULLSCREEN) full else slot.bounds
                    val video = measurable.measure(Constraints.fixed(bounds.width, bounds.height))
                    layout(full.width, full.height) { video.place(bounds.topLeft) }
                },
            )
        }
        content()
    }
}
