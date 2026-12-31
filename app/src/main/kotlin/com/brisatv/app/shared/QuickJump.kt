package com.brisatv.app.shared

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import com.brisatv.app.shared.design.FocusMemory
import com.brisatv.app.shared.design.Palette
import com.brisatv.app.shared.design.Shapes
import com.brisatv.app.shared.design.Type
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Holding up or down in a long list first moves row by row and then in growing leaps, showing where it is.
 * Leaps skip the rows in between, so that a slow device does not have to draw them.
 */
@Stable
class QuickJump(private val list: LazyListState, private val memory: FocusMemory, private val scope: CoroutineScope) {
    /** Row that has focus; kept up to date by the list. */
    var index = 0
    internal var label by mutableStateOf("")
    internal var leaps by mutableIntStateOf(0)
    private var leap: Job? = null

    internal fun onKey(event: KeyEvent, count: Int, keyAt: (Int) -> String, labelAt: (Int) -> String): Boolean {
        val direction = when (event.key) {
            Key.DirectionUp -> -1
            Key.DirectionDown -> 1
            else -> return false
        }
        val repeats = event.nativeKeyEvent.repeatCount
        if (event.type != KeyEventType.KeyDown || repeats < FIRST_LEAP || count < MIN_ROWS) return false
        if (leap?.isActive == true) return true
        val step = when {
            repeats < 30 -> 5
            repeats < 60 -> 15
            else -> maxOf(30, count / 50)
        }
        val target = (index + direction * step).coerceIn(0, count - 1)
        if (target == index) return true
        leap = scope.launch {
            index = target
            label = labelAt(target)
            leaps++
            list.scrollToItem((target - ROWS_ABOVE).coerceAtLeast(0))
            memory.aim(keyAt(target))
            memory.restore()
            delay(PAUSE_MILLIS)
        }
        return true
    }

    private companion object {
        const val FIRST_LEAP = 8
        const val MIN_ROWS = 30
        const val ROWS_ABOVE = 2
        const val PAUSE_MILLIS = 90L
    }
}

@Composable
fun rememberQuickJump(list: LazyListState, memory: FocusMemory): QuickJump {
    val scope = rememberCoroutineScope()
    return remember(list, memory) { QuickJump(list, memory, scope) }
}

fun Modifier.quickJump(jump: QuickJump, count: Int, keyAt: (Int) -> String, labelAt: (Int) -> String): Modifier =
    onPreviewKeyEvent { jump.onKey(it, count, keyAt, labelAt) }

/** The letter or number the list is leaping through. */
@Composable
fun JumpLabel(jump: QuickJump, modifier: Modifier = Modifier) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(jump.leaps) {
        if (jump.leaps == 0) return@LaunchedEffect
        visible = true
        delay(700)
        visible = false
    }
    AnimatedVisibility(visible, modifier, enter = fadeIn(), exit = fadeOut()) {
        Box(
            Modifier.background(Palette.Sand, Shapes.Large).widthIn(min = 64.dp).padding(horizontal = 18.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(jump.label, Modifier.clearAndSetSemantics {}, style = Type.Headline, color = Palette.OnSand, maxLines = 1)
        }
    }
}
