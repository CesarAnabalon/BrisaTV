package com.brisatv.app.featured

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Text
import com.brisatv.app.R
import com.brisatv.app.shared.ActionButton
import com.brisatv.app.shared.ClockPill
import com.brisatv.app.shared.ContentStart
import com.brisatv.app.shared.Destination
import com.brisatv.app.shared.EmptyState
import com.brisatv.app.shared.ItemCard
import com.brisatv.app.shared.LiveBadge
import com.brisatv.app.shared.LocalActions
import com.brisatv.app.shared.LocalNow
import com.brisatv.app.shared.MenuScreen
import com.brisatv.app.shared.ProgressBar
import com.brisatv.app.shared.SkeletonRows
import com.brisatv.app.shared.design.Artwork
import com.brisatv.app.shared.design.FocusMemory
import com.brisatv.app.shared.design.Icons
import com.brisatv.app.shared.design.MarginScroll
import com.brisatv.app.shared.design.Motion
import com.brisatv.app.shared.design.Palette
import com.brisatv.app.shared.design.PinnedScroll
import com.brisatv.app.shared.design.Space
import com.brisatv.app.shared.design.Type
import com.brisatv.app.shared.design.fadeEdges
import com.brisatv.app.shared.design.rememberFocusMemory
import com.brisatv.app.shared.design.remembersFocus
import com.brisatv.app.shared.itemDetails
import com.brisatv.app.shared.itemTitle
import com.brisatv.app.shared.rememberNowNext
import com.brisatv.app.shared.shortDetails
import com.brisatv.app.shared.timeOfDay
import com.brisatv.core.domain.Channel
import com.brisatv.core.domain.LibraryItem
import com.brisatv.core.domain.Programme
import kotlinx.coroutines.delay

private val HeroHeight = 256.dp

@Composable
fun FeaturedRoute(viewModel: FeaturedViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    FeaturedScreen(state)
}

@Composable
fun FeaturedScreen(state: FeaturedState) {
    val memory = rememberFocusMemory()
    var focusedKey by rememberSaveable { mutableStateOf<String?>(null) }
    var heroKey by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(focusedKey) {
        delay(Motion.HERO_DELAY_MILLIS)
        heroKey = focusedKey
    }
    val hero = remember(state.rows, heroKey) {
        state.rows.firstNotNullOfOrNull { row -> row.items.find { "${row.key}/${it.id}" == heroKey } }
            ?: state.rows.firstOrNull()?.items?.first()
    }

    MenuScreen(Destination.Featured, memory, defaultFocus = "watch", ready = !state.loading) {
        when {
            state.loading -> SkeletonRows(Modifier.padding(start = ContentStart, top = HeroHeight))
            hero == null -> EmptyState(stringResource(R.string.empty_title), stringResource(R.string.empty_text), Icons.Featured)
            else -> {
                Hero(hero, hero.id in state.favorites, state.programmes[hero.id], memory)
                Rows(state, memory, onFocused = { focusedKey = it }, Modifier.padding(top = HeroHeight))
            }
        }
        ClockPill(Modifier.align(Alignment.TopEnd))
    }
}

@Composable
private fun Hero(item: LibraryItem, isFavorite: Boolean, programmes: List<Programme>?, memory: FocusMemory) {
    val actions = LocalActions.current
    Box(Modifier.fillMaxWidth().height(HeroHeight + 44.dp)) {
        Crossfade(
            item,
            Modifier.align(Alignment.TopEnd).width(600.dp).fillMaxHeight().fadeEdges(start = 0.55f, bottom = 0.5f),
            animationSpec = tween(Motion.FADE_MILLIS),
            label = "hero",
        ) { Artwork(it, Modifier.fillMaxSize(), initials = false) }

        Column(
            Modifier.padding(start = ContentStart, top = 34.dp).width(450.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val isLive = (item as? Channel)?.isLive == true
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (isLive) LiveBadge()
                Text(itemDetails(item), style = Type.Label, color = Palette.TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(itemTitle(item), style = Type.Display, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Box(Modifier.height(58.dp)) { if (isLive) HeroProgramme(programmes) }
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                ActionButton(
                    stringResource(R.string.watch),
                    Icons.Play,
                    { actions.open(item) },
                    Modifier.remembersFocus(memory, "watch"),
                    color = Palette.RaisedHigh,
                )
                ActionButton(
                    stringResource(if (isFavorite) R.string.favorite_remove else R.string.favorite_add),
                    if (isFavorite) Icons.HeartFilled else Icons.Heart,
                    { actions.toggleFavorite(item.id) },
                    Modifier.remembersFocus(memory, "favorite"),
                )
            }
        }
    }
}

@Composable
private fun HeroProgramme(programmes: List<Programme>?) {
    val nowNext = rememberNowNext(programmes)
    val now = LocalNow.current
    val time = timeOfDay()
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val current = nowNext.now
        if (current == null) {
            Text(stringResource(R.string.no_guide_data), color = Palette.TextMuted)
            return
        }
        Text(current.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
        ProgressBar({ nowNext.progress(now.value) }, Modifier.width(300.dp))
        nowNext.next?.let {
            Text(
                stringResource(R.string.next_title, time(it.startMillis), it.title),
                style = Type.Label,
                color = Palette.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun Rows(state: FeaturedState, memory: FocusMemory, onFocused: (String) -> Unit, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val pinTop = with(density) { 42.dp.toPx() }
    val (marginStart, marginEnd) = with(density) { ContentStart.toPx() to 200.dp.toPx() }
    CompositionLocalProvider(LocalBringIntoViewSpec provides remember(pinTop) { PinnedScroll(pinTop) }) {
        LazyColumn(
            modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 60.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(state.rows, key = { it.key }) { row ->
                Column {
                    Text(rowTitle(row), Modifier.padding(start = ContentStart, top = 4.dp), style = Type.Title)
                    CompositionLocalProvider(
                        LocalBringIntoViewSpec provides remember(marginEnd) { MarginScroll(marginStart, marginEnd) },
                    ) {
                        LazyRow(
                            contentPadding = PaddingValues(start = ContentStart, end = Space.ScreenH, top = 12.dp, bottom = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(18.dp),
                        ) {
                            items(row.items, key = { it.id }) { item ->
                                val key = "${row.key}/${item.id}"
                                FeaturedCard(
                                    row, item, state,
                                    Modifier.remembersFocus(memory, key).onFocusChanged { if (it.isFocused) onFocused(key) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeaturedCard(row: FeaturedRow, item: LibraryItem, state: FeaturedState, modifier: Modifier) {
    val actions = LocalActions.current
    val nowNext = rememberNowNext(state.programmes[item.id])
    val now = LocalNow.current
    val watched = state.progress[item.id]
    ItemCard(
        item = item,
        isFavorite = item.id in state.favorites,
        onClick = { actions.open(item) },
        onLongClick = { actions.toggleFavorite(item.id) },
        modifier = modifier,
        poster = row.kind == FeaturedKind.MOVIES || row.kind == FeaturedKind.SERIES,
        subtitle = nowNext.now?.title ?: shortDetails(item).ifEmpty { item.category },
        progress = when {
            nowNext.now != null -> ({ nowNext.progress(now.value) })
            watched != null -> ({ watched })
            else -> null
        },
    )
}

@Composable
private fun rowTitle(row: FeaturedRow): String = when (row.kind) {
    FeaturedKind.CONTINUE -> stringResource(R.string.continue_watching)
    FeaturedKind.FAVORITES -> stringResource(R.string.favorites)
    FeaturedKind.LIVE_NOW -> stringResource(R.string.live_now)
    FeaturedKind.MOVIES -> stringResource(R.string.movies)
    FeaturedKind.SERIES -> stringResource(R.string.series)
    FeaturedKind.GROUP -> row.name ?: stringResource(R.string.uncategorised)
}
