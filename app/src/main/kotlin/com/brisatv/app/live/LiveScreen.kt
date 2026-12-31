package com.brisatv.app.live

import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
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
import com.brisatv.app.shared.ActionButton
import com.brisatv.app.shared.Chip
import com.brisatv.app.shared.Clock
import com.brisatv.app.shared.ContentStart
import com.brisatv.app.shared.Destination
import com.brisatv.app.shared.JumpLabel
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
import com.brisatv.app.shared.design.MarginScroll
import com.brisatv.app.shared.design.Palette
import com.brisatv.app.shared.design.Shapes
import com.brisatv.app.shared.design.Space
import com.brisatv.app.shared.design.Type
import com.brisatv.app.shared.design.rememberFocusMemory
import com.brisatv.app.shared.design.remembersFocus
import com.brisatv.app.shared.facetName
import com.brisatv.app.shared.formatCount
import com.brisatv.app.shared.itemDetails
import com.brisatv.app.shared.numberColumnWidth
import com.brisatv.app.shared.quickJump
import com.brisatv.app.shared.rememberNowNext
import com.brisatv.app.shared.rememberQuickJump
import com.brisatv.app.shared.timeOfDay
import com.brisatv.app.shared.usableFacets
import com.brisatv.core.domain.Channel
import com.brisatv.core.domain.Facet
import com.brisatv.core.domain.Programme
import kotlinx.coroutines.delay

private const val SETTLE_MILLIS = 140L

@Composable
fun LiveRoute(viewModel: LiveViewModel, initialGroup: String?) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LiveScreen(state, initialGroup, viewModel.position, viewModel::togglePinned)
}

@Composable
fun LiveScreen(state: LiveState, initialGroup: String?, position: LivePosition, onTogglePinned: (LiveGroup) -> Unit) {
    if (state.loading) {
        MenuScreen(Destination.Live(initialGroup), rememberFocusMemory(), defaultFocus = null, ready = false) {
            Header(emptyList(), null, rememberFocusMemory(), onChoose = {}, onDown = {})
        }
        return
    }
    val library = state.library
    val memory = rememberFocusMemory()
    val facets = remember(library) { library.usableFacets() }
    var chosenFacet by rememberSaveable {
        mutableStateOf(initialGroup?.let(LiveGroups::groupKey)?.let(library::group)?.facet ?: position.facet)
    }
    val facet = chosenFacet?.takeIf { it in facets } ?: facets.first()
    var focusedKey by rememberSaveable { mutableStateOf(initialGroup ?: position.groups[facet] ?: LiveGroups.ALL) }
    // Lags behind the focus while it runs through the groups, so that only the one it stops on is drawn.
    var shownKey by rememberSaveable { mutableStateOf(focusedKey) }
    LaunchedEffect(focusedKey) {
        if (focusedKey == shownKey) return@LaunchedEffect
        delay(SETTLE_MILLIS)
        shownKey = focusedKey
    }

    val favorites = remember(library, state.favorites) {
        state.favorites.mapNotNull(library::channel).filter { it.isLive }.sortedBy { it.number }
    }
    val groups = remember(library, facet, favorites) {
        listOf(
            LiveGroup(LiveGroups.ALL, null, library.live),
            LiveGroup(LiveGroups.FAVORITES, null, favorites),
        ) + library.groups(facet).map { LiveGroup(LiveGroups.of(it.key), it.name, it.items) }
    }
    val group = groups.find { it.key == shownKey } ?: groups.first()

    fun startingChannel(key: String): Int {
        val remembered = position.channels[key] ?: return 0
        return groups.find { it.key == key }?.channels.orEmpty().indexOfFirst { it.id == remembered }.coerceAtLeast(0)
    }

    fun enterChannels() {
        shownKey = focusedKey
        val channels = groups.find { it.key == focusedKey }?.channels ?: return
        val channel = channels.getOrNull(startingChannel(focusedKey)) ?: return
        memory.aim("channel:${channel.id}")
        memory.restore()
    }

    fun chooseFacet(newFacet: Facet) {
        chosenFacet = newFacet
        position.facet = newFacet
        focusedKey = position.groups[newFacet] ?: LiveGroups.ALL
        shownKey = focusedKey
    }

    MenuScreen(
        selected = Destination.Live(initialGroup),
        memory = memory,
        defaultFocus = group.channels.getOrNull(startingChannel(group.key))?.let { "channel:${it.id}" } ?: "group:${group.key}",
        ready = true,
    ) {
        Column(Modifier.fillMaxSize()) {
            Header(facets, facet, memory, ::chooseFacet) {
                memory.aim("group:$focusedKey")
                memory.restore()
            }
            Row(
                Modifier.fillMaxSize().padding(start = ContentStart - 8.dp, end = Space.ScreenH),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                key(facet) {
                    GroupList(
                        groups = groups,
                        selectedKey = focusedKey,
                        pinned = state.pinned,
                        memory = memory,
                        onFocused = {
                            focusedKey = it
                            position.groups[facet] = it
                        },
                        onOpen = ::enterChannels,
                        onTogglePinned = onTogglePinned,
                    )
                }
                key(group.key) {
                    Channels(state, group, startingChannel(group.key), memory) { position.channels[group.key] = it.id }
                }
            }
        }
    }
}

@Composable
private fun Header(
    facets: List<Facet>,
    selected: Facet?,
    memory: FocusMemory,
    onChoose: (Facet) -> Unit,
    onDown: () -> Unit,
) {
    Row(
        Modifier.leaveDown(onDown).fillMaxWidth().padding(start = ContentStart, end = Space.ScreenH, top = Space.ScreenV).height(44.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(stringResource(R.string.live_tv), Modifier.padding(end = 18.dp), style = Type.Headline)
        if (facets.size > 1) {
            facets.forEach { facet ->
                Chip(facetName(facet), facet == selected, { onChoose(facet) }, Modifier.remembersFocus(memory, "facet:$facet"))
            }
        }
        Spacer(Modifier.weight(1f))
        Clock()
    }
}

/** Down leads to the groups, which the chips are about, rather than to whatever happens to be below. */
private fun Modifier.leaveDown(action: () -> Unit) = onPreviewKeyEvent { event ->
    val down = event.key == Key.DirectionDown
    if (down && event.type == KeyEventType.KeyDown) action()
    down
}

@Composable
private fun GroupList(
    groups: List<LiveGroup>,
    selectedKey: String,
    pinned: Set<String>,
    memory: FocusMemory,
    onFocused: (String) -> Unit,
    onOpen: () -> Unit,
    onTogglePinned: (LiveGroup) -> Unit,
) {
    val selectedIndex = groups.indexOfFirst { it.key == selectedKey }.coerceAtLeast(0)
    val list = rememberLazyListState((selectedIndex - 3).coerceAtLeast(0))
    val jump = rememberQuickJump(list, memory)
    val selected = remember { FocusRequester() }
    Box(Modifier.width(236.dp).fillMaxHeight()) {
        CompositionLocalProvider(LocalBringIntoViewSpec provides listScroll()) {
            LazyColumn(
                Modifier
                    .fillMaxSize()
                    .focusProperties { onEnter = { selected.requestFocus() } }
                    .onPreviewKeyEvent { event ->
                        val enter = event.key == Key.DirectionRight
                        if (enter && event.type == KeyEventType.KeyDown) onOpen()
                        enter
                    }
                    .quickJump(jump, groups.size, { "group:${groups[it].key}" }) { index ->
                        groups[index].name?.trim()?.take(1)?.uppercase() ?: "–"
                    },
                state = list,
                contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                itemsIndexed(groups, key = { _, group -> group.key }) { index, group ->
                    val isSelected = group.key == selectedKey
                    GroupRow(
                        group = group,
                        isSelected = isSelected,
                        isPinned = LiveGroups.groupKey(group.key) in pinned,
                        onClick = onOpen,
                        onLongClick = { onTogglePinned(group) },
                        modifier = Modifier
                            .then(if (isSelected) Modifier.focusRequester(selected) else Modifier)
                            .remembersFocus(memory, "group:${group.key}")
                            .onFocusChanged {
                                if (it.isFocused) {
                                    jump.index = index
                                    onFocused(group.key)
                                }
                            },
                    )
                }
            }
        }
        JumpLabel(jump, Modifier.align(Alignment.TopEnd).padding(top = 8.dp))
    }
}

@Composable
private fun listScroll(): MarginScroll {
    val margin = with(LocalDensity.current) { 64.dp.toPx() }
    return remember(margin) { MarginScroll(margin, margin) }
}

/** The channels of a group and, next to them, more about the one in focus. */
@Composable
private fun Channels(
    state: LiveState,
    group: LiveGroup,
    startIndex: Int,
    memory: FocusMemory,
    onFocused: (Channel) -> Unit,
) {
    val actions = LocalActions.current
    val channels = group.channels
    val list = rememberLazyListState((startIndex - 3).coerceAtLeast(0))
    val jump = rememberQuickJump(list, memory)
    var focusedId by rememberSaveable { mutableStateOf(channels.getOrNull(startIndex)?.id) }
    val numberWidth = numberColumnWidth(channels)
    val favoriteButton = remember { FocusRequester() }

    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.weight(1f).fillMaxHeight()) {
            if (channels.isEmpty()) {
                val message = if (group.key == LiveGroups.FAVORITES) R.string.no_favorites else R.string.empty_text
                Text(stringResource(message), Modifier.padding(24.dp), color = Palette.TextMuted)
            }
            CompositionLocalProvider(LocalBringIntoViewSpec provides listScroll()) {
                LazyColumn(
                    Modifier.fillMaxSize().quickJump(jump, channels.size, { "channel:${channels[it].id}" }) {
                        "${channels[it].number}"
                    },
                    state = list,
                    contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 40.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    itemsIndexed(channels, key = { _, channel -> channel.id }) { index, channel ->
                        ChannelRow(
                            channel = channel,
                            numberWidth = numberWidth,
                            programmes = state.programmes[channel.id],
                            isFavorite = channel.id in state.favorites,
                            onClick = { actions.open(channel) },
                            onLongClick = { actions.toggleFavorite(channel.id) },
                            modifier = Modifier
                                .focusProperties { right = favoriteButton }
                                .remembersFocus(memory, "channel:${channel.id}")
                                .onFocusChanged {
                                    if (it.isFocused) {
                                        jump.index = index
                                        focusedId = channel.id
                                        onFocused(channel)
                                    }
                                },
                        )
                    }
                }
            }
            JumpLabel(jump, Modifier.align(Alignment.TopEnd).padding(8.dp))
        }
        val focused = focusedId?.let(state.library::channel) ?: channels.firstOrNull()
        if (focused != null) {
            ChannelDetail(focused, state.programmes[focused.id], Modifier.width(216.dp)) {
                FavoriteButton(
                    isFavorite = focused.id in state.favorites,
                    onClick = { actions.toggleFavorite(focused.id) },
                    onLeave = {
                        memory.aim("channel:${focused.id}")
                        memory.restore()
                    },
                    modifier = Modifier.focusRequester(favoriteButton).remembersFocus(memory, "favorite"),
                )
            }
        }
    }
}

@Composable
private fun GroupRow(
    group: LiveGroup,
    isSelected: Boolean,
    isPinned: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val name = when (group.key) {
        LiveGroups.ALL -> stringResource(R.string.all_channels)
        LiveGroups.FAVORITES -> stringResource(R.string.favorites)
        else -> group.name ?: stringResource(R.string.uncategorised)
    }
    FocusSurface(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier.fillMaxWidth().height(42.dp).semantics {
            contentDescription = name
            selected = isSelected
        },
        color = if (isSelected) Palette.Raised else Color.Transparent,
        focusedColor = Palette.Sand,
        contentColor = if (isSelected) Palette.Sand else Palette.Text,
        focusedContentColor = Palette.OnSand,
        focusedScale = 1f,
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(name, Modifier.weight(1f), style = Type.BodyStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (isPinned) Icon(Icons.Pin, stringResource(R.string.pinned), size = 16.dp)
            Text(formatCount(group.channels.size), style = Type.Label)
        }
    }
}

@Composable
private fun ChannelRow(
    channel: Channel,
    numberWidth: Dp,
    programmes: List<Programme>?,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val nowNext = rememberNowNext(programmes)
    val now = LocalNow.current
    val faded = if (channel.isPlayable) 1f else 0.5f
    FocusSurface(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier.fillMaxWidth().height(58.dp).semantics { contentDescription = channel.title },
        color = Palette.Raised.copy(alpha = 0.55f),
        focusedScale = 1.02f,
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            Modifier.padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("${channel.number}", Modifier.width(numberWidth), style = Type.LabelStrong, color = Palette.TextMuted, maxLines = 1)
            Artwork(channel, Modifier.size(58.dp, 40.dp).clip(Shapes.Small).alpha(faded))
            Column(Modifier.weight(1f)) {
                Text(channel.name, Modifier.alpha(faded), style = Type.BodyStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (!channel.isPlayable) {
                    UnavailableNotice()
                } else {
                    nowNext.now?.let {
                        Text(it.title, style = Type.Label, color = Palette.TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            if (isFavorite) Icon(Icons.HeartFilled, stringResource(R.string.favorites), size = 16.dp, tint = Palette.Sand)
            if (nowNext.now != null) ProgressBar({ nowNext.progress(now.value) }, Modifier.width(44.dp), height = 3.dp)
        }
    }
}

/** Left leads back to the channel it is about, rather than to the row that happens to be beside it. */
@Composable
private fun FavoriteButton(isFavorite: Boolean, onClick: () -> Unit, onLeave: () -> Unit, modifier: Modifier = Modifier) {
    ActionButton(
        stringResource(if (isFavorite) R.string.favorite_remove else R.string.favorite_add),
        if (isFavorite) Icons.HeartFilled else Icons.Heart,
        onClick,
        modifier
            .fillMaxWidth()
            .focusProperties {
                up = FocusRequester.Cancel
                down = FocusRequester.Cancel
            }
            .onPreviewKeyEvent { event ->
                val left = event.key == Key.DirectionLeft
                if (left && event.type == KeyEventType.KeyDown) onLeave()
                left
            },
    )
}

@Composable
private fun ChannelDetail(
    channel: Channel,
    programmes: List<Programme>?,
    modifier: Modifier = Modifier,
    button: @Composable () -> Unit,
) {
    val nowNext = rememberNowNext(programmes)
    val now = LocalNow.current
    val time = timeOfDay()
    Column(modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Artwork(channel, Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(Shapes.Large))
        Text(channel.name, style = Type.Title, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(itemDetails(channel), style = Type.Label, color = Palette.TextMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
        button()
        val current = nowNext.now
        when {
            !channel.isPlayable ->
                Text(stringResource(R.string.error_unsupported), style = Type.Label, color = Palette.Coral)
            current == null -> Text(stringResource(R.string.no_guide_data), style = Type.Label, color = Palette.TextMuted)
            else -> {
                Text(current.title, style = Type.BodyStrong, color = Palette.Seafoam, maxLines = 2, overflow = TextOverflow.Ellipsis)
                ProgressBar({ nowNext.progress(now.value) })
                current.description?.let {
                    Text(it, style = Type.Label, color = Palette.TextMuted, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        nowNext.next?.let {
            Text(
                stringResource(R.string.next_title, time(it.startMillis), it.title),
                style = Type.Label,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (channel.isPlayable) Text(stringResource(R.string.live_hint), style = Type.Label, color = Palette.TextMuted)
    }
}
