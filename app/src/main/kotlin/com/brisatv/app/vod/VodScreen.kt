package com.brisatv.app.vod

import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.brisatv.app.R
import com.brisatv.app.shared.Chip
import com.brisatv.app.shared.ContentStart
import com.brisatv.app.shared.Destination
import com.brisatv.app.shared.EmptyState
import com.brisatv.app.shared.ItemCard
import com.brisatv.app.shared.LocalActions
import com.brisatv.app.shared.MenuScreen
import com.brisatv.app.shared.ScreenHeader
import com.brisatv.app.shared.SkeletonRows
import com.brisatv.app.shared.design.Icons
import com.brisatv.app.shared.design.MarginScroll
import com.brisatv.app.shared.design.Space
import com.brisatv.app.shared.design.rememberFocusMemory
import com.brisatv.app.shared.design.remembersFocus
import com.brisatv.app.shared.shortDetails
import com.brisatv.core.domain.LibraryItem
import com.brisatv.core.domain.groupByCategory

@Composable
fun MoviesRoute(viewModel: VodViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    PosterScreen(stringResource(R.string.movies), Destination.Movies, state.library.movies, state)
}

@Composable
fun SeriesRoute(viewModel: VodViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    PosterScreen(stringResource(R.string.series), Destination.Series, state.library.series, state)
}

@Composable
fun PosterScreen(title: String, destination: Destination, items: List<LibraryItem>, state: VodState) {
    val actions = LocalActions.current
    val memory = rememberFocusMemory()
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    val groups = remember(items) { items.groupByCategory() }
    val visible = groups.find { it.key == category }?.items ?: items
    val margin = with(LocalDensity.current) { 56.dp.toPx() }

    MenuScreen(destination, memory, defaultFocus = visible.firstOrNull()?.id, ready = !state.loading) {
        Column(Modifier.fillMaxSize().padding(top = Space.ScreenV)) {
            ScreenHeader(title, Modifier.padding(start = ContentStart, end = Space.ScreenH))
            if (state.loading) SkeletonRows(Modifier.padding(start = ContentStart, top = Space.XL))
            CompositionLocalProvider(LocalBringIntoViewSpec provides remember(margin) { MarginScroll(margin, margin) }) {
                if (groups.size > 1) {
                    LazyRow(
                        contentPadding = PaddingValues(start = ContentStart, end = Space.ScreenH, top = 10.dp, bottom = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        item {
                            Chip(
                                stringResource(R.string.all),
                                selected = category == null,
                                onClick = { category = null },
                                modifier = Modifier.remembersFocus(memory, "filter:"),
                            )
                        }
                        items(groups, key = { it.key }) { group ->
                            Chip(
                                group.name ?: stringResource(R.string.uncategorised_items),
                                selected = category == group.key,
                                onClick = { category = group.key },
                                modifier = Modifier.remembersFocus(memory, "filter:${group.key}"),
                            )
                        }
                    }
                }
                LazyVerticalGrid(
                    GridCells.Fixed(6),
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = ContentStart, end = Space.ScreenH, top = 16.dp, bottom = 48.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    items(visible, key = { it.id }) { item ->
                        ItemCard(
                            item = item,
                            isFavorite = item.id in state.favorites,
                            onClick = { actions.open(item) },
                            onLongClick = { actions.toggleFavorite(item.id) },
                            modifier = Modifier.remembersFocus(memory, item.id),
                            subtitle = shortDetails(item),
                            progress = state.progress[item.id]?.let { watched -> { watched } },
                        )
                    }
                }
            }
        }
        if (!state.loading && items.isEmpty()) {
            EmptyState(stringResource(R.string.nothing_here), stringResource(R.string.empty_text), Icons.Movies)
        }
    }
}
