package com.brisatv.app.home

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Text
import com.brisatv.app.R
import com.brisatv.app.player.PlaybackSession
import com.brisatv.app.player.PlaybackStatus
import com.brisatv.app.player.PreviewSlot
import com.brisatv.app.player.errorMessage
import com.brisatv.app.player.isError
import com.brisatv.app.player.previewSlot
import com.brisatv.app.shared.ActionButton
import com.brisatv.app.shared.Clock
import com.brisatv.app.shared.Destination
import com.brisatv.app.shared.EmptyState
import com.brisatv.app.shared.IconButton
import com.brisatv.app.shared.JumpLabel
import com.brisatv.app.shared.LiveBadge
import com.brisatv.app.shared.LocalActions
import com.brisatv.app.shared.LocalNow
import com.brisatv.app.shared.MenuScreen
import com.brisatv.app.shared.ProgressBar
import com.brisatv.app.shared.UnavailableNotice
import com.brisatv.app.shared.design.Artwork
import com.brisatv.app.shared.design.FocusMemory
import com.brisatv.app.shared.design.FocusSurface
import com.brisatv.app.shared.design.Icon
import com.brisatv.app.shared.design.Icons
import com.brisatv.app.shared.design.Palette
import com.brisatv.app.shared.design.PinnedScroll
import com.brisatv.app.shared.design.Shapes
import com.brisatv.app.shared.design.Space
import com.brisatv.app.shared.design.Type
import com.brisatv.app.shared.design.rememberFocusMemory
import com.brisatv.app.shared.design.remembersFocus
import com.brisatv.app.shared.quickJump
import com.brisatv.app.shared.rememberNowNext
import com.brisatv.app.shared.rememberQuickJump
import com.brisatv.app.shared.sourceName
import com.brisatv.app.live.LiveGroups
import com.brisatv.core.domain.Channel
import com.brisatv.core.domain.Programme

private const val CHANNEL_KEY = "channel:"
private const val PREVIEW_KEY = "preview"
private val PreviewStart = 172.dp

/** The part of the preview that dissolves into the background, underneath the menu. */
private val PreviewFade = 52.dp
private val RowHeight = 55.dp
private val RowGap = 7.dp
private val ListHeight = (RowHeight + RowGap) * 6 + RowGap
private const val ROWS_ABOVE_FOCUS = 2

@Composable
fun HomeRoute(viewModel: HomeViewModel, session: PlaybackSession, slot: PreviewSlot, onTune: (Channel) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    HomeScreen(state, session.current, session.engine.status, slot, onTune)
}

@Composable
fun HomeScreen(
    state: HomeState,
    tuned: Channel?,
    status: PlaybackStatus,
    slot: PreviewSlot,
    onTune: (Channel) -> Unit,
) {
    val actions = LocalActions.current
    val memory = rememberFocusMemory()
    LaunchedEffect(tuned?.id) {
        val last = memory.lastKey
        // The preview is also passed through on the way to the menu, so it is not a place to return to.
        val returnToChannel = last == null || last == PREVIEW_KEY || last.startsWith(CHANNEL_KEY)
        if (tuned != null && returnToChannel) memory.aim(CHANNEL_KEY + tuned.id)
    }
    val empty = !state.loading && state.channels.isEmpty()

    MenuScreen(
        selected = Destination.Home,
        memory = memory,
        defaultFocus = if (empty) "add" else tuned?.let { CHANNEL_KEY + it.id },
        ready = tuned != null || empty,
        alwaysOpen = true,
    ) {
        if (empty) {
            Box(Modifier.fillMaxSize().padding(start = 222.dp)) {
                EmptyState(stringResource(R.string.empty_title), stringResource(R.string.empty_text), Icons.Live) {
                    ActionButton(
                        stringResource(R.string.add_source),
                        Icons.Plus,
                        { actions.navigate(Destination.Sources) },
                        Modifier.remembersFocus(memory, "add"),
                    )
                }
            }
        } else {
            Row(
                Modifier
                    .fillMaxSize()
                    .padding(start = PreviewStart, end = Space.ScreenH, top = 90.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    Preview(tuned, tuned?.let { state.programmes[it.id] }, status, slot, memory)
                    QuickButtons(memory)
                }
                ChannelList(state, tuned, memory, onTune)
            }
        }
        TopBar(state, memory)
    }
}

@Composable
private fun BoxScope.TopBar(state: HomeState, memory: FocusMemory) {
    val actions = LocalActions.current
    Row(
        Modifier
            .align(Alignment.TopEnd)
            .fillMaxWidth()
            .padding(start = PreviewStart + PreviewFade, top = Space.ScreenV, end = Space.ScreenH)
            .height(44.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            if (state.failedSources.isNotEmpty()) FailureNotice(state.failedSources.map { sourceName(it) })
        }
        TopButton(R.string.search, Icons.Search, Destination.Explore, memory)
        TopButton(R.string.guide, Icons.Guide, Destination.Guide, memory)
        TopButton(R.string.sources, Icons.Sources, Destination.Sources, memory)
        Icon(
            if (state.online) Icons.Online else Icons.Offline,
            stringResource(if (state.online) R.string.online else R.string.offline),
            Modifier.padding(start = 8.dp),
            size = 22.dp,
            tint = if (state.online) Palette.Seafoam else Palette.Coral,
        )
        Clock()
    }
}

@Composable
private fun TopButton(label: Int, icon: ImageVector, destination: Destination, memory: FocusMemory) {
    val actions = LocalActions.current
    IconButton(
        stringResource(label),
        icon,
        { actions.navigate(destination) },
        Modifier.remembersFocus(memory, "top:$destination"),
    )
}

@Composable
private fun FailureNotice(names: List<String>) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).background(Palette.Coral, Shapes.Pill))
        Text(
            stringResource(R.string.sources_failed, names.joinToString()),
            style = Type.Label,
            color = Palette.TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun Preview(
    channel: Channel?,
    programmes: List<Programme>?,
    status: PlaybackStatus,
    slot: PreviewSlot,
    memory: FocusMemory,
) {
    val actions = LocalActions.current
    val label = stringResource(R.string.preview_of, channel?.title.orEmpty())
    Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).previewSlot(slot)) {
        when {
            channel == null || status.isError -> Box(Modifier.fillMaxSize().background(Palette.Raised))
            status != PlaybackStatus.READY -> {
                Artwork(channel, Modifier.fillMaxSize(), initials = false)
                Box(Modifier.fillMaxSize().background(Palette.Ink.copy(alpha = 0.45f)))
            }
        }
        if (channel != null) {
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(0.55f)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Palette.Ink.copy(alpha = 0.92f)))),
            )
        }
        Box(Modifier.fillMaxSize().blendIntoBackground())
        FocusSurface(
            onClick = { channel?.let(actions.open) },
            modifier = Modifier
                .fillMaxSize()
                .padding(start = PreviewFade)
                .remembersFocus(memory, PREVIEW_KEY)
                .semantics { contentDescription = label },
            shape = Shapes.Large,
            color = Color.Transparent,
            focusedColor = Color.Transparent,
            focusedScale = 1f,
        ) {
            when {
                channel == null -> Text(
                    stringResource(R.string.loading),
                    Modifier.align(Alignment.Center),
                    style = Type.Title,
                )
                status.isError -> PreviewError(status)
                status == PlaybackStatus.BUFFERING -> Text(
                    stringResource(R.string.tuning),
                    Modifier.align(Alignment.Center),
                    style = Type.Title,
                )
            }
            if (channel != null) PreviewInfo(channel, programmes)
        }
    }
}

/**
 * Covers the edges of the video with the screen background, leaving a rounded window that fades out on the
 * left. A video surface can be neither clipped nor made translucent, so this is painted over it.
 */
private fun Modifier.blendIntoBackground(): Modifier {
    var top = 0f
    var screenHeight = 0f
    return onGloballyPositioned {
        top = it.positionInRoot().y
        var root = it
        while (true) root = root.parentLayoutCoordinates ?: break
        screenHeight = root.size.height.toFloat()
    }
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithCache {
            val fade = PreviewFade.toPx()
            val window = Brush.horizontalGradient(
                0f to Color.Transparent,
                0.25f to Color.Black.copy(alpha = 0.08f),
                0.5f to Color.Black.copy(alpha = 0.4f),
                0.75f to Color.Black.copy(alpha = 0.8f),
                1f to Color.Black,
                startX = fade * 0.5f,
                endX = fade * 3.8f,
            )
            val radius = CornerRadius(18.dp.toPx())
            onDrawBehind {
                drawRect(Palette.background(-top, screenHeight - top))
                drawRoundRect(
                    window,
                    topLeft = Offset(-radius.x, 0f),
                    size = Size(size.width + radius.x, size.height),
                    cornerRadius = radius,
                    blendMode = BlendMode.DstOut,
                )
            }
        }
}

@Composable
private fun BoxScope.PreviewInfo(channel: Channel, programmes: List<Programme>?) {
    val nowNext = rememberNowNext(programmes)
    val now = LocalNow.current
    Column(
        Modifier
            .align(Alignment.BottomStart)
            .fillMaxWidth()
            .padding(start = 24.dp, end = 20.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (channel.isLive) LiveBadge()
            Text(
                channel.title,
                Modifier.weight(1f),
                style = Type.Title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(nowNext.now?.title.orEmpty(), Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Icon(Icons.Fullscreen, null, size = 18.dp, tint = Palette.TextMuted)
            Text(stringResource(R.string.fullscreen_hint), style = Type.Label, color = Palette.TextMuted)
        }
        if (nowNext.now != null) ProgressBar({ nowNext.progress(now.value) }, Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun BoxScope.PreviewError(status: PlaybackStatus) {
    Column(
        Modifier.align(Alignment.Center).padding(horizontal = 32.dp).padding(bottom = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.Offline, null, size = 32.dp, tint = Palette.Coral)
        Text(stringResource(errorMessage(status)), style = Type.BodyStrong)
        Text(stringResource(R.string.preview_error_hint), style = Type.Label, color = Palette.TextMuted)
    }
}

@Composable
private fun QuickButtons(memory: FocusMemory) {
    Row(
        Modifier.fillMaxWidth().padding(start = PreviewFade),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        QuickButton(R.string.all_channels, Icons.Live, Destination.Live(LiveGroups.ALL), memory)
        QuickButton(R.string.favorites, Icons.HeartFilled, Destination.Live(LiveGroups.FAVORITES), memory)
        QuickButton(R.string.search, Icons.Search, Destination.Explore, memory)
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.QuickButton(
    label: Int,
    icon: ImageVector,
    destination: Destination,
    memory: FocusMemory,
) {
    val actions = LocalActions.current
    val text = stringResource(label)
    FocusSurface(
        onClick = { actions.navigate(destination) },
        modifier = Modifier
            .weight(1f)
            .remembersFocus(memory, "quick:$label")
            .height(60.dp)
            .semantics { contentDescription = text },
        focusedColor = Palette.Sand,
        focusedContentColor = Palette.OnSand,
        contentAlignment = Alignment.Center,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, size = 22.dp)
            Text(text, style = Type.BodyStrong, maxLines = 1)
        }
    }
}

@Composable
private fun ChannelList(state: HomeState, tuned: Channel?, memory: FocusMemory, onTune: (Channel) -> Unit) {
    val actions = LocalActions.current
    val list = rememberLazyListState()
    LaunchedEffect(tuned != null) {
        val index = state.channels.indexOfFirst { it.id == tuned?.id }
        if (index >= 0) list.scrollToItem((index - ROWS_ABOVE_FOCUS).coerceAtLeast(0))
    }
    val jump = rememberQuickJump(list, memory)
    val canGoUp by remember { derivedStateOf { list.canScrollBackward } }
    val canGoDown by remember { derivedStateOf { list.canScrollForward } }
    val pivot = with(LocalDensity.current) { ((RowHeight + RowGap) * ROWS_ABOVE_FOCUS + RowGap).toPx() }

    Box(Modifier.width(212.dp).offset(y = -RowGap), contentAlignment = Alignment.TopCenter) {
        ScrollArrow(Icons.Up, canGoUp, Modifier.offset(y = (-14).dp))
        CompositionLocalProvider(LocalBringIntoViewSpec provides remember(pivot) { PinnedScroll(pivot) }) {
            LazyColumn(
                Modifier.fillMaxWidth().height(ListHeight)
                    .quickJump(jump, state.channels.size, { CHANNEL_KEY + state.channels[it].id }) { "${state.channels[it].number}" },
                state = list,
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = RowGap),
                verticalArrangement = Arrangement.spacedBy(RowGap),
            ) {
                if (state.channels.isEmpty()) {
                    items(6) { Box(Modifier.fillMaxWidth().height(RowHeight).background(Palette.Raised.copy(alpha = 0.55f), Shapes.Medium)) }
                }
                itemsIndexed(state.channels, key = { _, channel -> channel.id }) { index, channel ->
                    val isTuned = channel.id == tuned?.id
                    ChannelRow(
                        channel = channel,
                        isTuned = isTuned,
                        isFavorite = channel.id in state.favorites,
                        onClick = { if (isTuned) actions.open(channel) else onTune(channel) },
                        onLongClick = { actions.toggleFavorite(channel.id) },
                        modifier = Modifier
                            .remembersFocus(memory, CHANNEL_KEY + channel.id)
                            .onFocusChanged { if (it.isFocused) jump.index = index },
                    )
                }
            }
        }
        ScrollArrow(Icons.Down, canGoDown, Modifier.offset(y = ListHeight - 2.dp))
        JumpLabel(jump, Modifier.align(Alignment.TopStart).offset(x = (-76).dp, y = 12.dp))
    }
}

@Composable
private fun ScrollArrow(icon: ImageVector, active: Boolean, modifier: Modifier) {
    Icon(icon, null, modifier, size = 18.dp, tint = if (active) Palette.TextMuted else Color.Transparent)
}

@Composable
private fun ChannelRow(
    channel: Channel,
    isTuned: Boolean,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FocusSurface(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier.fillMaxWidth().height(RowHeight).semantics {
            contentDescription = channel.title
            selected = isTuned
        },
        color = if (isTuned) Palette.RaisedHigh else Palette.Raised.copy(alpha = 0.55f),
        focusedScale = 1.03f,
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            Modifier.padding(horizontal = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Artwork(channel, Modifier.size(56.dp, 40.dp).clip(Shapes.Small))
            Column(Modifier.weight(1f)) {
                Text(
                    channel.title,
                    style = Type.LabelStrong,
                    color = if (isTuned) Palette.Seafoam else Color.Unspecified,
                    maxLines = if (channel.isPlayable) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!channel.isPlayable) UnavailableNotice()
            }
            if (isFavorite) Icon(Icons.HeartFilled, stringResource(R.string.favorites), size = 14.dp, tint = Palette.Sand)
            if (isTuned) Icon(Icons.Play, stringResource(R.string.playing_now), size = 16.dp, tint = Palette.Seafoam)
        }
    }
}
