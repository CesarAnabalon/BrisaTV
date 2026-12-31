package com.brisatv.app.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Text
import com.brisatv.app.R
import com.brisatv.app.shared.Catalog
import com.brisatv.app.shared.ClockPill
import com.brisatv.app.shared.JumpLabel
import com.brisatv.app.shared.LiveBadge
import com.brisatv.app.shared.LocalActions
import com.brisatv.app.shared.LocalNow
import com.brisatv.app.shared.ProgressBar
import com.brisatv.app.shared.design.Artwork
import com.brisatv.app.shared.design.FocusMemoryScope
import com.brisatv.app.shared.design.FocusSurface
import com.brisatv.app.shared.design.Icon
import com.brisatv.app.shared.design.Icons
import com.brisatv.app.shared.design.Motion
import com.brisatv.app.shared.design.Palette
import com.brisatv.app.shared.design.PinnedScroll
import com.brisatv.app.shared.design.Shapes
import com.brisatv.app.shared.design.Space
import com.brisatv.app.shared.design.Type
import com.brisatv.app.shared.design.rememberFocusMemory
import com.brisatv.app.shared.design.remembersFocus
import com.brisatv.app.shared.formatDuration
import com.brisatv.app.shared.itemDetails
import com.brisatv.app.shared.itemTitle
import com.brisatv.app.shared.numberColumnWidth
import com.brisatv.app.shared.quickJump
import com.brisatv.app.shared.rememberNowNext
import com.brisatv.app.shared.rememberQuickJump
import com.brisatv.app.shared.timeOfDay
import com.brisatv.core.domain.Channel
import com.brisatv.core.domain.MediaKind
import com.brisatv.core.domain.Programme
import com.brisatv.core.domain.neighbour
import com.brisatv.core.domain.numbered
import com.brisatv.core.port.FavoritesRepository
import kotlinx.coroutines.delay

private const val CONTROLS_MILLIS = 5_000L
private const val NUMBER_ENTRY_MILLIS = 1_600L
private const val SEEK_SETTLE_MILLIS = 450L
private const val MAX_NUMBER_DIGITS = 5

@Composable
fun PlayerRoute(
    session: PlaybackSession,
    catalog: Catalog,
    favorites: FavoritesRepository,
    onTune: (Channel) -> Unit,
    onClose: () -> Unit,
) {
    val state by catalog.state.collectAsStateWithLifecycle()
    val favoriteIds by favorites.favorites.collectAsStateWithLifecycle(emptySet())
    val engine = session.engine
    LaunchedEffect(engine.status) { if (engine.status == PlaybackStatus.ENDED) onClose() }
    PlayerScreen(
        channel = session.current,
        channels = state.library.playableLive,
        programmes = state.programmes,
        favorites = favoriteIds,
        engine = engine,
        onTune = onTune,
        onClose = onClose,
    )
}

/** Everything drawn over the full-screen video, and the remote control handling. */
@Composable
fun PlayerScreen(
    channel: Channel?,
    channels: List<Channel>,
    programmes: Map<String, List<Programme>>,
    favorites: Set<String>,
    engine: PlaybackEngine,
    onTune: (Channel) -> Unit,
    onClose: () -> Unit,
) {
    val actions = LocalActions.current
    val focus = remember { FocusRequester() }
    var listOpen by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var interactions by remember { mutableIntStateOf(0) }
    var digits by remember { mutableStateOf("") }
    var seekTarget by remember { mutableStateOf<Long?>(null) }
    val isLive = channel?.isLive != false

    // Episodes are kept through their series.
    val canBeFavorite = channel != null && channel.kind !is MediaKind.Episode
    // The video keeps the focus, so that every key works at any time; the button is only marked as chosen.
    var favoriteChosen by remember { mutableStateOf(false) }
    val status = engine.status

    LaunchedEffect(listOpen) { if (!listOpen) focus.requestFocus() }
    LaunchedEffect(channel?.id, interactions, engine.playing) {
        controlsVisible = true
        // While a film is paused the controls stay, so that it is clear why nothing moves.
        if (isLive || engine.playing) {
            delay(CONTROLS_MILLIS)
            controlsVisible = false
        }
    }

    LaunchedEffect(channel?.id) { favoriteChosen = false }
    LaunchedEffect(controlsVisible) { if (!controlsVisible) favoriteChosen = false }

    fun chooseFavorite() {
        favoriteChosen = canBeFavorite
        controlsVisible = true
        interactions++
    }

    fun commitNumber() {
        val number = digits.toIntOrNull()
        digits = ""
        channels.numbered(number ?: return)?.let(onTune)
    }
    LaunchedEffect(digits) {
        if (digits.isEmpty()) return@LaunchedEffect
        delay(NUMBER_ENTRY_MILLIS)
        commitNumber()
    }
    LaunchedEffect(seekTarget) {
        val target = seekTarget ?: return@LaunchedEffect
        delay(SEEK_SETTLE_MILLIS)
        engine.seekTo(target)
        seekTarget = null
    }

    BackHandler(enabled = digits.isNotEmpty()) { digits = "" }
    BackHandler(enabled = controlsVisible && !listOpen && !status.isError) { controlsVisible = false }
    BackHandler(enabled = listOpen) { listOpen = false }

    fun zap(offset: Int) {
        channel?.let { channels.neighbour(it.id, offset) }?.let(onTune)
    }

    fun seek(direction: Int, repeatCount: Int) {
        val duration = engine.durationMillis
        if (duration <= 0) return
        val step = when {
            repeatCount < 6 -> 10_000L
            repeatCount < 18 -> 30_000L
            else -> 60_000L
        }
        favoriteChosen = false
        seekTarget = ((seekTarget ?: engine.positionMillis) + direction * step).coerceIn(0, duration)
        interactions++
    }

    fun onKey(event: KeyEvent): Boolean {
        val pressed = event.type == KeyEventType.KeyDown
        val repeat = event.nativeKeyEvent.repeatCount
        fun once(action: () -> Unit): Boolean {
            if (pressed && repeat == 0) action()
            return true
        }

        fun eachRepeat(action: () -> Unit): Boolean {
            if (pressed) action()
            return true
        }
        val digit = digitOf(event.key)
        return when {
            event.key == Key.ChannelUp && isLive -> once { zap(1) }
            event.key == Key.ChannelDown && isLive -> once { zap(-1) }
            event.key == Key.MediaPlayPause -> once { engine.togglePlaying() }
            event.key == Key.MediaPlay -> once { engine.play() }
            event.key == Key.MediaPause || event.key == Key.MediaStop -> once { engine.pause() }
            event.key == Key.MediaNext && isLive -> once { zap(1) }
            event.key == Key.MediaPrevious && isLive -> once { zap(-1) }
            event.key == Key.MediaFastForward && !isLive -> eachRepeat { seek(1, repeat) }
            event.key == Key.MediaRewind && !isLive -> eachRepeat { seek(-1, repeat) }
            listOpen -> false
            digit != null && isLive -> once {
                favoriteChosen = false
                if (digits.length < MAX_NUMBER_DIGITS) digits += digit
            }
            event.key == Key.DirectionCenter || event.key == Key.Enter -> once {
                when {
                    favoriteChosen -> channel?.let { actions.toggleFavorite(it.id) }
                    status.isError -> engine.retry()
                    digits.isNotEmpty() -> commitNumber()
                    isLive -> interactions++
                    else -> engine.togglePlaying()
                }
                interactions++
            }
            event.key == Key.DirectionUp -> once {
                favoriteChosen = false
                if (isLive) zap(1) else interactions++
            }
            event.key == Key.DirectionDown -> once { if (isLive) zap(-1) else chooseFavorite() }
            event.key == Key.DirectionLeft -> if (isLive) once { if (favoriteChosen) favoriteChosen = false else listOpen = true } else eachRepeat { seek(-1, repeat) }
            event.key == Key.DirectionRight -> if (isLive) once { chooseFavorite() } else eachRepeat { seek(1, repeat) }
            else -> false
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .keepScreenOn()
            .onPreviewKeyEvent(::onKey),
    ) {
        Box(Modifier.fillMaxSize().focusRequester(focus).focusable())
        Fade(channel != null && !listOpen && (controlsVisible || status.isError)) {
            if (channel != null) {
                Controls(channel, programmes[channel.id], engine, seekTarget) {
                    if (canBeFavorite) FavoriteButton(channel.id in favorites, favoriteChosen)
                }
            }
        }
        when {
            channel == null -> Message(stringResource(R.string.channel_unavailable))
            status.isError -> Message(stringResource(errorMessage(status)), stringResource(R.string.press_ok_to_retry), isError = true)
            status == PlaybackStatus.BUFFERING -> Message(stringResource(R.string.tuning))
        }
        if (digits.isNotEmpty()) NumberEntry(digits, channels.numbered(digits.toIntOrNull() ?: 0))
        Fade(listOpen) {
            QuickList(channels, channel, programmes) { chosen ->
                if (chosen.id == channel?.id) listOpen = false else onTune(chosen)
            }
        }
    }
}

fun errorMessage(status: PlaybackStatus): Int = when (status) {
    PlaybackStatus.UNREACHABLE -> R.string.error_network
    else -> R.string.error_unsupported
}

private fun PlaybackEngine.togglePlaying() = if (playing) pause() else play()

private val digitKeys = listOf(
    Key.Zero to Key.NumPad0, Key.One to Key.NumPad1, Key.Two to Key.NumPad2, Key.Three to Key.NumPad3,
    Key.Four to Key.NumPad4, Key.Five to Key.NumPad5, Key.Six to Key.NumPad6, Key.Seven to Key.NumPad7,
    Key.Eight to Key.NumPad8, Key.Nine to Key.NumPad9,
)

private fun digitOf(key: Key): Int? =
    digitKeys.indexOfFirst { (main, pad) -> key == main || key == pad }.takeIf { it >= 0 }

@Composable
private fun Fade(visible: Boolean, content: @Composable () -> Unit) {
    AnimatedVisibility(visible, enter = fadeIn(tween(Motion.FADE_MILLIS)), exit = fadeOut(tween(Motion.FADE_MILLIS))) {
        content()
    }
}

@Composable
private fun Controls(
    channel: Channel,
    programmes: List<Programme>?,
    engine: PlaybackEngine,
    seekTarget: Long?,
    button: @Composable () -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(260.dp)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Palette.Ink.copy(alpha = 0.94f)))),
        )
        ClockPill(Modifier.align(Alignment.TopEnd))
        Row(
            Modifier.align(Alignment.BottomStart).fillMaxWidth()
                .padding(start = Space.ScreenH, end = Space.ScreenH, bottom = Space.ScreenV + 4.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Artwork(channel, Modifier.size(if (channel.isLive) 136.dp else 80.dp, if (channel.isLive) 92.dp else 116.dp).clip(Shapes.Medium))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (channel.isLive) LiveBadge()
                    Text(itemDetails(channel), style = Type.Label, color = Palette.TextMuted, maxLines = 1)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        itemTitle(channel),
                        Modifier.weight(1f),
                        style = Type.Headline,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    button()
                }
                if (channel.isLive) LiveControls(programmes) else SeekControls(engine, seekTarget, channel.kind == MediaKind.Movie)
            }
        }
    }
}

@Composable
private fun FavoriteButton(isFavorite: Boolean, chosen: Boolean) {
    val content = if (chosen) Palette.OnSand else Palette.Text
    Row(
        Modifier
            .background(if (chosen) Palette.Sand else Palette.RaisedHigh, Shapes.Pill)
            .semantics(mergeDescendants = true) { selected = chosen }
            .padding(start = 14.dp, end = 18.dp, top = 7.dp, bottom = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(if (isFavorite) Icons.HeartFilled else Icons.Heart, null, size = 20.dp, tint = content)
        Text(
            stringResource(if (isFavorite) R.string.favorite_remove else R.string.favorite_add),
            style = Type.LabelStrong,
            color = content,
            maxLines = 1,
        )
    }
}

@Composable
private fun LiveControls(programmes: List<Programme>?) {
    val nowNext = rememberNowNext(programmes)
    val now = LocalNow.current
    val time = timeOfDay()
    val current = nowNext.now
    if (current == null) {
        Text(stringResource(R.string.no_guide_data), color = Palette.TextMuted)
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(current.title, Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis)
            nowNext.endMillis?.let {
                Text("${time(current.startMillis)} – ${time(it)}", style = Type.Label, color = Palette.TextMuted)
            }
        }
        ProgressBar({ nowNext.progress(now.value) })
    }
    Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
        Text(
            nowNext.next?.let { stringResource(R.string.next_title, time(it.startMillis), it.title) }.orEmpty(),
            Modifier.weight(1f),
            style = Type.Label,
            color = Palette.TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(stringResource(R.string.player_live_hint), style = Type.Label, color = Palette.TextMuted)
    }
}

@Composable
private fun SeekControls(engine: PlaybackEngine, seekTarget: Long?, canBeFavorite: Boolean) {
    val position by produceState(engine.positionMillis, engine) {
        while (true) {
            delay(500)
            value = engine.positionMillis
        }
    }
    val shown = seekTarget ?: position
    val duration = engine.durationMillis
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (engine.playing) Icons.Pause else Icons.Play,
            stringResource(if (engine.playing) R.string.playing_now else R.string.paused),
            size = 26.dp,
            tint = Palette.Sand,
        )
        Text(formatDuration(shown), style = Type.BodyStrong)
        ProgressBar(
            { if (duration > 0) shown.toFloat() / duration else 0f },
            Modifier.weight(1f),
            color = Palette.Sand,
            height = 6.dp,
        )
        Text(formatDuration(duration), style = Type.BodyStrong)
    }
    val hint = stringResource(if (engine.playing) R.string.player_seek_hint else R.string.player_paused_hint)
    Text(
        if (canBeFavorite) "$hint · ${stringResource(R.string.player_favorite_hint)}" else hint,
        style = Type.Label,
        color = Palette.TextMuted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun BoxScope.Message(text: String, hint: String? = null, isError: Boolean = false) {
    Column(
        Modifier.align(Alignment.Center).background(Palette.Ink.copy(alpha = 0.85f), Shapes.Large).padding(horizontal = 28.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text, style = Type.Title, color = if (isError) Palette.Coral else Palette.Text)
        if (hint != null) Text(hint, style = Type.Label, color = Palette.TextMuted)
    }
}

@Composable
private fun BoxScope.NumberEntry(digits: String, match: Channel?) {
    Column(
        Modifier
            .align(Alignment.TopStart)
            .padding(start = Space.ScreenH, top = Space.ScreenV)
            .background(Palette.Ink.copy(alpha = 0.88f), Shapes.Large)
            .padding(horizontal = 24.dp, vertical = 14.dp),
    ) {
        Text(digits, style = Type.Display, color = Palette.Sand)
        Text(match?.name ?: stringResource(R.string.no_such_channel), style = Type.Label, color = Palette.TextMuted)
    }
}

private val QuickRowHeight = 56.dp

@Composable
private fun QuickList(
    channels: List<Channel>,
    current: Channel?,
    programmes: Map<String, List<Programme>>,
    onChoose: (Channel) -> Unit,
) {
    // The row where the list opened; later zaps must not move the focus.
    val opened = remember { current?.id }
    val index = remember { channels.indexOfFirst { it.id == opened }.coerceAtLeast(0) }
    val numberWidth = numberColumnWidth(channels)
    val pivot = with(LocalDensity.current) { ((QuickRowHeight + 6.dp) * 3).toPx() }
    Column(
        Modifier
            .width(400.dp)
            .fillMaxHeight()
            .background(Brush.horizontalGradient(0.8f to Palette.Ink.copy(alpha = 0.95f), 1f to Color.Transparent))
            .padding(start = Space.ScreenH - 8.dp, end = 48.dp, top = Space.ScreenV),
    ) {
        Text(stringResource(R.string.channels_title), Modifier.padding(start = 8.dp, bottom = 6.dp), style = Type.Title)
        val list = rememberLazyListState((index - 3).coerceAtLeast(0))
        val memory = rememberFocusMemory()
        val jump = rememberQuickJump(list, memory)
        LaunchedEffect(Unit) { memory.restore() }
        CompositionLocalProvider(LocalBringIntoViewSpec provides remember(pivot) { PinnedScroll(pivot) }) {
            FocusMemoryScope(memory, defaultKey = opened) {
                LazyColumn(
                    Modifier.quickJump(jump, channels.size, { channels[it].id }) { "${channels[it].number}" },
                    state = list,
                    contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 8.dp, bottom = Space.ScreenV),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    itemsIndexed(channels, key = { _, channel -> channel.id }) { row, channel ->
                        QuickRow(
                            channel,
                            numberWidth,
                            programmes[channel.id],
                            isCurrent = channel.id == current?.id,
                            onClick = { onChoose(channel) },
                            modifier = Modifier
                                .remembersFocus(memory, channel.id)
                                .onFocusChanged { if (it.isFocused) jump.index = row },
                        )
                    }
                }
                JumpLabel(jump, Modifier.align(Alignment.TopEnd))
            }
        }
    }
}

@Composable
private fun QuickRow(
    channel: Channel,
    numberWidth: Dp,
    programmes: List<Programme>?,
    isCurrent: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val nowNext = rememberNowNext(programmes)
    FocusSurface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().height(QuickRowHeight).semantics { contentDescription = channel.name },
        color = if (isCurrent) Palette.RaisedHigh else Color.Transparent,
        focusedScale = 1.02f,
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            Modifier.padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("${channel.number}", Modifier.width(numberWidth), style = Type.LabelStrong, color = Palette.TextMuted, maxLines = 1)
            Artwork(channel, Modifier.size(54.dp, 38.dp).clip(Shapes.Small))
            Column {
                Text(
                    channel.name,
                    style = Type.BodyStrong,
                    color = if (isCurrent) Palette.Seafoam else Palette.Text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                nowNext.now?.let {
                    Text(it.title, style = Type.Label, color = Palette.TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
