package com.brisatv.app.shared.design

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.tv.material3.LocalContentColor

/** The one focusable, clickable surface of the app, so that focus looks the same everywhere. */
@Composable
fun FocusSurface(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    shape: Shape = Shapes.Medium,
    color: Color = Palette.Raised,
    focusedColor: Color = Palette.RaisedHigh,
    contentColor: Color = Palette.Text,
    focusedContentColor: Color = Palette.Text,
    focusedScale: Float = Motion.FOCUS_SCALE,
    contentAlignment: Alignment = Alignment.TopStart,
    /** Keeps the focused look while a child holds the focus. */
    active: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val interactions = remember { MutableInteractionSource() }
    val hasFocus by interactions.collectIsFocusedAsState()
    val focused = hasFocus || active
    val focus = animateFloatAsState(if (focused) 1f else 0f, tween(Motion.FOCUS_MILLIS), label = "focus")

    Box(
        modifier = modifier
            .graphicsLayer {
                val scale = 1f + (focusedScale - 1f) * focus.value
                scaleX = scale
                scaleY = scale
            }
            .focusRing(shape) { focus.value }
            .clip(shape)
            .background(if (focused) focusedColor else color)
            .combinedClickable(
                interactionSource = interactions,
                indication = null,
                onLongClick = onLongClick,
                onClick = onClick,
            ),
        contentAlignment = contentAlignment,
    ) {
        CompositionLocalProvider(LocalContentColor provides if (focused) focusedContentColor else contentColor) {
            content()
        }
    }
}

/** Sand border with a soft glow made of a few translucent strokes, which costs far less than a blur. */
fun Modifier.focusRing(shape: Shape, amount: () -> Float): Modifier = drawWithCache {
    val gap = 3.dp.toPx()
    val outline = shape.createOutline(Size(size.width + gap * 2, size.height + gap * 2), layoutDirection, this)
    val border = Stroke(2.dp.toPx())
    val glow = listOf(5.dp to 0.20f, 9.dp to 0.12f, 14.dp to 0.07f).map { (width, alpha) -> Stroke(width.toPx()) to alpha }
    onDrawWithContent {
        val visible = amount()
        if (visible > 0f) {
            translate(-gap, -gap) {
                glow.forEach { (stroke, alpha) -> drawOutline(outline, Palette.Sand, visible * alpha, stroke) }
            }
        }
        drawContent()
        if (visible > 0f) translate(-gap, -gap) { drawOutline(outline, Palette.Sand, visible, border) }
    }
}

/**
 * Remembers which item of a screen had focus, by key, so that focus can return to it after visiting the menu,
 * another screen or the player.
 */
@Stable
class FocusMemory(internal var lastKey: String? = null) {
    internal var wantedKey by mutableStateOf<String?>(null)
    internal var requests by mutableIntStateOf(0)
        private set

    /** Moves focus to the last focused item, or to the scope's default one. */
    fun restore() {
        requests++
    }

    /** Makes [key] the item to return to. */
    fun aim(key: String) {
        lastKey = key
    }

    companion object {
        val Saver = Saver<FocusMemory, String>({ it.lastKey }, { FocusMemory(it) })
    }
}

@Composable
fun rememberFocusMemory(): FocusMemory = rememberSaveable(saver = FocusMemory.Saver) { FocusMemory() }

@Composable
fun FocusMemoryScope(
    memory: FocusMemory,
    defaultKey: String?,
    modifier: Modifier = Modifier,
    onNothingToFocus: () -> Unit = {},
    content: @Composable BoxScope.() -> Unit,
) {
    val group = remember { FocusRequester() }
    LaunchedEffect(memory.requests) {
        if (memory.requests == 0) return@LaunchedEffect
        for (key in listOfNotNull(memory.lastKey, defaultKey).distinct()) {
            memory.wantedKey = key
            // The item may only appear once its list has been laid out.
            repeat(FRAMES_TO_APPEAR) { if (memory.wantedKey != null) withFrameNanos { } }
            if (memory.wantedKey == null) return@LaunchedEffect
        }
        memory.wantedKey = null
        if (!group.requestFocus()) onNothingToFocus()
    }
    Box(modifier.focusRequester(group).focusGroup(), content = content)
}

private const val FRAMES_TO_APPEAR = 8

/** Registers a focusable item in [memory] under [key], which must be unique within the scope. */
@Composable
fun Modifier.remembersFocus(memory: FocusMemory, key: String): Modifier {
    val requester = remember { FocusRequester() }
    val wanted by remember(memory, key) { derivedStateOf { memory.wantedKey == key } }
    if (wanted) {
        LaunchedEffect(Unit) {
            requester.requestFocus()
            memory.wantedKey = null
        }
    }
    return focusRequester(requester).onFocusChanged { if (it.hasFocus) memory.lastKey = key }
}

/** Keeps the focused item at a fixed distance from the start, so rows glide under a steady focus. */
class PinnedScroll(private val offsetPx: Float) : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float) = offset - offsetPx
}

/** Scrolls only when the focused item gets within a margin of either edge, keeping its neighbours visible. */
class MarginScroll(private val startPx: Float, private val endPx: Float) : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float = when {
        offset < startPx -> offset - startPx
        offset + size > containerSize - endPx -> offset + size - (containerSize - endPx)
        else -> 0f
    }
}
