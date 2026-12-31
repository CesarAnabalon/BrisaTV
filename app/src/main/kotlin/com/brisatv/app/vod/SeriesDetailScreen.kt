package com.brisatv.app.vod

import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Text
import com.brisatv.app.R
import com.brisatv.app.shared.ActionButton
import com.brisatv.app.shared.Chip
import com.brisatv.app.shared.ClockPill
import com.brisatv.app.shared.ContentStart
import com.brisatv.app.shared.Destination
import com.brisatv.app.shared.EmptyState
import com.brisatv.app.shared.LocalActions
import com.brisatv.app.shared.MenuScreen
import com.brisatv.app.shared.ProgressBar
import com.brisatv.app.shared.UnavailableNotice
import com.brisatv.app.shared.design.Artwork
import com.brisatv.app.shared.design.FocusSurface
import com.brisatv.app.shared.design.Icons
import com.brisatv.app.shared.design.MarginScroll
import com.brisatv.app.shared.design.Palette
import com.brisatv.app.shared.design.Shapes
import com.brisatv.app.shared.design.Space
import com.brisatv.app.shared.design.Type
import com.brisatv.app.shared.design.fadeEdges
import com.brisatv.app.shared.design.rememberFocusMemory
import com.brisatv.app.shared.design.remembersFocus
import com.brisatv.app.shared.itemDetails
import com.brisatv.core.domain.Channel
import com.brisatv.core.domain.MediaKind
import com.brisatv.core.domain.Series

@Composable
fun SeriesDetailRoute(viewModel: VodViewModel, seriesId: String) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    SeriesDetailScreen(state.library.find(seriesId) as? Series, state)
}

@Composable
fun SeriesDetailScreen(series: Series?, state: VodState) {
    val actions = LocalActions.current
    val memory = rememberFocusMemory()
    var seasonIndex by rememberSaveable { mutableIntStateOf(0) }
    val season = series?.seasons?.let { it.getOrNull(seasonIndex) ?: it.first() }

    MenuScreen(
        Destination.Series,
        memory,
        defaultFocus = season?.episodes?.first()?.id,
        ready = !state.loading,
    ) {
        if (series == null || season == null) {
            if (!state.loading) EmptyState(stringResource(R.string.nothing_here), stringResource(R.string.empty_text), Icons.Series)
            return@MenuScreen
        }
        Artwork(
            series,
            Modifier.align(Alignment.TopEnd).size(560.dp, 300.dp).fadeEdges(start = 0.7f, bottom = 0.6f),
            initials = false,
        )
        ClockPill(Modifier.align(Alignment.TopEnd))
        Row(Modifier.fillMaxSize().padding(start = ContentStart, top = Space.ScreenV + 6.dp)) {
            Column(Modifier.width(270.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Artwork(series, Modifier.size(150.dp, 225.dp).clip(Shapes.Large))
                Text(series.title, style = Type.Headline, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(itemDetails(series), style = Type.Label, color = Palette.TextMuted)
                val isFavorite = series.id in state.favorites
                ActionButton(
                    stringResource(if (isFavorite) R.string.favorite_remove else R.string.favorite_add),
                    if (isFavorite) Icons.HeartFilled else Icons.Heart,
                    { actions.toggleFavorite(series.id) },
                    Modifier.padding(top = 4.dp).remembersFocus(memory, "favorite"),
                )
            }
            Column(Modifier.weight(1f).padding(start = 12.dp, top = 60.dp)) {
                LazyRow(
                    contentPadding = PaddingValues(start = 8.dp, end = Space.ScreenH, top = 8.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(series.seasons.size) { index ->
                        Chip(
                            stringResource(R.string.season, series.seasons[index].number),
                            selected = index == seasonIndex,
                            onClick = { seasonIndex = index },
                            modifier = Modifier.remembersFocus(memory, "season:$index"),
                        )
                    }
                }
                val margin = with(LocalDensity.current) { 72.dp.toPx() }
                CompositionLocalProvider(LocalBringIntoViewSpec provides remember(margin) { MarginScroll(margin, margin) }) {
                    LazyColumn(
                        Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 8.dp, end = Space.ScreenH, top = 8.dp, bottom = 40.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(season.episodes, key = { it.id }) { episode ->
                            EpisodeRow(
                                episode,
                                watched = state.progress[episode.id],
                                onClick = { actions.open(episode) },
                                modifier = Modifier.remembersFocus(memory, episode.id),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EpisodeRow(episode: Channel, watched: Float?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val kind = episode.kind as MediaKind.Episode
    val title = kind.title ?: stringResource(R.string.episode, kind.number)
    FocusSurface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().height(66.dp).semantics { contentDescription = title },
        color = Palette.Raised.copy(alpha = 0.8f),
        focusedScale = 1.02f,
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            Modifier.padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(82.dp, 46.dp).clip(Shapes.Small), contentAlignment = Alignment.Center) {
                Artwork(episode, Modifier.fillMaxSize(), initials = false)
                Text("${kind.number}", style = Type.Title)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = Type.BodyStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (!episode.isPlayable) {
                    UnavailableNotice()
                } else if (watched != null) {
                    ProgressBar({ watched }, Modifier.width(160.dp), color = Palette.Sand)
                } else {
                    Text(
                        stringResource(R.string.episode_code, kind.season, kind.number),
                        style = Type.Label,
                        color = Palette.TextMuted,
                    )
                }
            }
            episode.durationSeconds?.let {
                Text(stringResource(R.string.minutes, (it + 59) / 60), style = Type.Label, color = Palette.TextMuted)
            }
        }
    }
}
