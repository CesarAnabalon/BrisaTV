package com.brisatv.app.guide

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Text
import com.brisatv.app.R
import com.brisatv.app.shared.ContentStart
import com.brisatv.app.shared.Destination
import com.brisatv.app.shared.EmptyState
import com.brisatv.app.shared.LocalActions
import com.brisatv.app.shared.LocalNow
import com.brisatv.app.shared.MenuScreen
import com.brisatv.app.shared.ScreenHeader
import com.brisatv.app.shared.SkeletonRows
import com.brisatv.app.shared.design.Artwork
import com.brisatv.app.shared.design.Icons
import com.brisatv.app.shared.design.Motion
import com.brisatv.app.shared.design.Palette
import com.brisatv.app.shared.design.Shapes
import com.brisatv.app.shared.design.Space
import com.brisatv.app.shared.design.Type
import com.brisatv.app.shared.design.focusRing
import com.brisatv.app.shared.design.rememberFocusMemory
import com.brisatv.app.shared.design.remembersFocus
import com.brisatv.app.shared.timeOfDay
import com.brisatv.core.domain.GuideCell
import com.brisatv.core.domain.guideCells

private const val SLOT_MILLIS = 30 * 60_000L
private const val WINDOW_MILLIS = 24 * 60 * 60_000L
private val SlotWidth = 118.dp
private val ChannelWidth = 168.dp
private val RowHeight = 50.dp
private const val ROWS_ABOVE_SELECTION = 2

@Composable
fun GuideRoute(viewModel: GuideViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    GuideScreen(state)
}

@Composable
fun GuideScreen(state: GuideState) {
    val memory = rememberFocusMemory()
    MenuScreen(Destination.Guide, memory, defaultFocus = "grid", ready = !state.loading) {
        Column(Modifier.fillMaxSize().padding(start = ContentStart, top = Space.ScreenV)) {
            ScreenHeader(stringResource(R.string.guide), Modifier.padding(end = Space.ScreenH))
            when {
                state.loading -> SkeletonRows(Modifier.padding(top = Space.XL))
                state.rows.isNotEmpty() -> Grid(state.rows, Modifier.remembersFocus(memory, "grid"))
            }
        }
        if (!state.loading && state.rows.isEmpty()) {
            EmptyState(stringResource(R.string.guide_empty_title), stringResource(R.string.guide_empty_text), Icons.Guide)
        }
    }
}

/**
 * The grid is a single focus target that moves its own selection. Making every cell focusable would mean
 * composing cells far outside the screen just so that the D-pad could reach them.
 */
@Composable
private fun Grid(rows: List<GuideRow>, modifier: Modifier) {
    val actions = LocalActions.current
    val now = LocalNow.current
    val windowStart by remember(now) { derivedStateOf { now.value / SLOT_MILLIS * SLOT_MILLIS } }
    var selectedRow by rememberSaveable { mutableIntStateOf(0) }
    var anchor by rememberSaveable { mutableLongStateOf(0L) }
    var focused by remember { mutableStateOf(false) }

    val row = rows[selectedRow.coerceIn(rows.indices)]
    val cells = remember(row, windowStart) { row.cells(windowStart) }
    val time = if (anchor < windowStart) now.value.coerceAtLeast(windowStart) else anchor
    val selected = cells.find { time < it.endMillis } ?: cells.last()

    BoxWithConstraints(modifier.fillMaxSize()) {
        // The grid runs on to the edge of the screen, but only what every TV shows counts as visible.
        val visibleMillis = (((maxWidth - ChannelWidth - Space.ScreenH) / SlotWidth) * SLOT_MILLIS).toLong()
        var scrollStart by rememberSaveable { mutableLongStateOf(0L) }
        // Scroll just enough to show where the selected programme starts and at least an hour of it.
        val wantedEnd = minOf(selected.endMillis, selected.startMillis + 2 * SLOT_MILLIS)
        val scroll = scrollStart.coerceAtLeast(windowStart).let { current ->
            when {
                selected.startMillis < current -> selected.startMillis / SLOT_MILLIS * SLOT_MILLIS
                wantedEnd > current + visibleMillis -> (wantedEnd - visibleMillis) / SLOT_MILLIS * SLOT_MILLIS + SLOT_MILLIS
                else -> current
            }
        }
        LaunchedEffect(scroll) { scrollStart = scroll }
        val shift = animateFloatAsState((scroll - windowStart).toFloat() / SLOT_MILLIS, tween(Motion.FADE_MILLIS), label = "time")

        val list = rememberLazyListState()
        LaunchedEffect(selectedRow) { list.animateScrollToItem((selectedRow - ROWS_ABOVE_SELECTION).coerceAtLeast(0)) }

        fun move(cell: GuideCell?): Boolean {
            anchor = (cell ?: return false).startMillis
            return true
        }

        Column(
            Modifier
                .fillMaxSize()
                .onFocusChanged { focused = it.isFocused }
                .onKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                    val index = cells.indexOf(selected)
                    when (event.key) {
                        // At the edges the event is left alone so that focus can move on to the menu.
                        Key.DirectionLeft -> move(cells.getOrNull(index - 1))
                        Key.DirectionRight -> {
                            move(cells.getOrNull(index + 1))
                            true
                        }
                        Key.DirectionUp -> (selectedRow > 0).also { if (it) selectedRow-- }
                        Key.DirectionDown -> {
                            if (selectedRow < rows.lastIndex) selectedRow++
                            true
                        }
                        Key.DirectionCenter, Key.Enter -> {
                            actions.open(row.channel)
                            true
                        }
                        else -> false
                    }
                }
                .focusable(),
        ) {
            ProgrammeDetail(row, selected)
            TimeHeader(windowStart, scroll, visibleMillis, shift)
            LazyColumn(
                Modifier.fillMaxSize().nowLine(windowStart, shift, now),
                state = list,
                userScrollEnabled = false,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(top = 8.dp, bottom = Space.ScreenV),
            ) {
                itemsIndexed(rows, key = { _, item -> item.channel.id }) { index, item ->
                    ChannelTimeline(
                        row = item,
                        windowStart = windowStart,
                        visible = (scroll - 2 * SLOT_MILLIS)..(scroll + visibleMillis + 2 * SLOT_MILLIS),
                        scroll = scroll,
                        shift = shift,
                        selected = if (index == selectedRow) selected else null,
                        focused = focused,
                    )
                }
            }
        }
    }
}

private fun GuideRow.cells(windowStart: Long) = programmes.guideCells(windowStart, windowStart + WINDOW_MILLIS)

private fun widthOf(millis: Long): Dp = SlotWidth * (millis.toFloat() / SLOT_MILLIS)

@Composable
private fun ProgrammeDetail(row: GuideRow, cell: GuideCell) {
    val time = timeOfDay()
    val title = cell.programme?.title ?: stringResource(R.string.no_guide_data)
    val description = "${row.channel.name}, $title, ${time(cell.startMillis)}"
    Row(
        Modifier.fillMaxWidth().height(96.dp).padding(top = 8.dp, end = Space.ScreenH).semantics(mergeDescendants = true) {
            contentDescription = description
            liveRegion = LiveRegionMode.Polite
        },
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Artwork(row.channel, Modifier.size(134.dp, 76.dp).clip(Shapes.Medium))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = Type.Title, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val start = cell.programme?.startMillis ?: cell.startMillis
            Text(
                "${time(start)} – ${time(cell.endMillis)}  ·  ${row.channel.name}",
                style = Type.LabelStrong,
                color = Palette.Seafoam,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                cell.programme?.description.orEmpty(),
                style = Type.Label,
                color = Palette.TextMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TimeHeader(windowStart: Long, scroll: Long, visibleMillis: Long, shift: State<Float>) {
    val time = timeOfDay()
    Box(Modifier.padding(start = ChannelWidth).fillMaxWidth().height(26.dp).clipToBounds()) {
        Box(Modifier.graphicsLayer { translationX = -shift.value * SlotWidth.toPx() }) {
            val first = (scroll - windowStart) / SLOT_MILLIS - 2
            val last = first + visibleMillis / SLOT_MILLIS + 5
            for (slot in first.coerceAtLeast(0)..last) {
                Text(
                    time(windowStart + slot * SLOT_MILLIS),
                    Modifier.offset(x = SlotWidth * slot.toInt() + 4.dp),
                    style = Type.LabelStrong,
                    color = Palette.TextMuted,
                    softWrap = false,
                )
            }
        }
    }
}

/** Clips only left and right, so that the focus glow can spill over the neighbouring rows. */
private fun Modifier.clipSides(): Modifier = drawWithContent {
    clipRect(left = -3.dp.toPx(), top = -size.height, bottom = size.height * 2) { this@drawWithContent.drawContent() }
}

private fun Modifier.nowLine(windowStart: Long, shift: State<Float>, now: State<Long>): Modifier = drawWithContent {
    drawContent()
    val slots = (now.value - windowStart).toFloat() / SLOT_MILLIS - shift.value
    if (slots < 0) return@drawWithContent
    val x = ChannelWidth.toPx() + slots * SlotWidth.toPx()
    drawLine(Palette.Seafoam, Offset(x, 0f), Offset(x, size.height), 2.dp.toPx())
    drawCircle(Palette.Seafoam, 4.dp.toPx(), Offset(x, 0f))
}

@Composable
private fun ChannelTimeline(
    row: GuideRow,
    windowStart: Long,
    visible: LongRange,
    scroll: Long,
    shift: State<Float>,
    selected: GuideCell?,
    focused: Boolean,
) {
    val cells = remember(row, windowStart) { row.cells(windowStart) }
    Row(Modifier.fillMaxWidth().height(RowHeight)) {
        Row(
            Modifier.width(ChannelWidth).fillMaxHeight().padding(end = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Artwork(row.channel, Modifier.size(52.dp, 38.dp).clip(Shapes.Small))
            Text(
                row.channel.name,
                style = Type.LabelStrong,
                color = if (selected != null) Palette.Sand else Palette.Text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(Modifier.weight(1f).fillMaxHeight().clipSides()) {
            Box(Modifier.graphicsLayer { translationX = -shift.value * SlotWidth.toPx() }) {
                cells.forEach { cell ->
                    if (cell.startMillis < visible.last && cell.endMillis > visible.first) {
                        Cell(cell, windowStart, visible, scroll, isSelected = cell == selected, focused)
                    }
                }
            }
        }
    }
}

@Composable
private fun Cell(
    cell: GuideCell,
    windowStart: Long,
    visible: LongRange,
    scroll: Long,
    isSelected: Boolean,
    focused: Boolean,
) {
    // Very long programmes are cut to the visible stretch: a day-wide box would exceed layout limits.
    val start = maxOf(cell.startMillis, visible.first.coerceAtLeast(windowStart))
    val end = minOf(cell.endMillis, visible.last)
    val highlighted = isSelected && focused
    Box(
        Modifier
            .offset(x = widthOf(start - windowStart) + 2.dp)
            .width((widthOf(end - start) - 4.dp).coerceAtLeast(2.dp))
            .fillMaxHeight()
            .focusRing(Shapes.Small) { if (highlighted) 1f else 0f }
            .clip(Shapes.Small)
            .background(
                when {
                    highlighted -> Palette.Sand
                    isSelected -> Palette.RaisedHigh
                    cell.programme == null -> Color.White.copy(alpha = 0.03f)
                    else -> Palette.Raised
                },
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            cell.programme?.title ?: stringResource(R.string.no_guide_data),
            Modifier.padding(start = widthOf((scroll - start).coerceAtLeast(0)) + 10.dp, end = 8.dp),
            style = Type.Label,
            color = when {
                highlighted -> Palette.OnSand
                cell.programme == null -> Palette.TextMuted
                else -> Palette.Text
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
