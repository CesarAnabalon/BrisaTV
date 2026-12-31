package com.brisatv.app.explore

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Text
import com.brisatv.app.R
import com.brisatv.app.live.LiveGroups
import com.brisatv.app.shared.Chip
import com.brisatv.app.shared.ContentStart
import com.brisatv.app.shared.Destination
import com.brisatv.app.shared.EmptyState
import com.brisatv.app.shared.ItemCard
import com.brisatv.app.shared.LocalActions
import com.brisatv.app.shared.MenuScreen
import com.brisatv.app.shared.ScreenHeader
import com.brisatv.app.shared.TvTextField
import com.brisatv.app.shared.design.Cover
import com.brisatv.app.shared.design.FocusMemory
import com.brisatv.app.shared.design.FocusSurface
import com.brisatv.app.shared.design.Icons
import com.brisatv.app.shared.design.MarginScroll
import com.brisatv.app.shared.design.Palette
import com.brisatv.app.shared.design.Space
import com.brisatv.app.shared.design.Type
import com.brisatv.app.shared.design.rememberFocusMemory
import com.brisatv.app.shared.design.remembersFocus
import com.brisatv.app.shared.facetName
import com.brisatv.app.shared.rememberNowNext
import com.brisatv.app.shared.usableFacets
import com.brisatv.core.domain.Channel
import com.brisatv.core.domain.Facet
import com.brisatv.core.domain.Group
import com.brisatv.core.domain.Library
import com.brisatv.core.domain.LibraryItem
import com.brisatv.core.domain.SearchIndex

@Composable
fun ExploreRoute(viewModel: ExploreViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ExploreScreen(state, viewModel.query)
}

/** Search across everything; until something is typed it offers the live groups to browse. */
@Composable
fun ExploreScreen(state: ExploreState, query: TextFieldState) {
    val memory = rememberFocusMemory()
    val density = LocalDensity.current
    val vertical = with(density) { 48.dp.toPx() }
    MenuScreen(Destination.Explore, memory, defaultFocus = "query", ready = !state.loading) {
        Column(Modifier.fillMaxSize().padding(top = Space.ScreenV)) {
            ScreenHeader(stringResource(R.string.explore), Modifier.padding(start = ContentStart, end = Space.ScreenH))
            TvTextField(
                query,
                stringResource(R.string.search_hint),
                Modifier
                    .padding(start = ContentStart, end = Space.ScreenH, top = 12.dp, bottom = 8.dp)
                    .fillMaxWidth()
                    .remembersFocus(memory, "query"),
                leadingIcon = Icons.Search,
            )
            CompositionLocalProvider(LocalBringIntoViewSpec provides remember(vertical) { MarginScroll(vertical, vertical) }) {
                if (state.query.isEmpty()) Browse(state.library, memory) else Results(state, memory)
            }
        }
        if (state.query.isNotEmpty() && state.results.isEmpty) {
            EmptyState(stringResource(R.string.no_results), stringResource(R.string.no_results_text, state.query), Icons.Search)
        }
    }
}

@Composable
private fun Browse(library: Library, memory: FocusMemory) {
    val facets = remember(library) { library.usableFacets() }
    var chosen by rememberSaveable { mutableStateOf<Facet?>(null) }
    val facet = chosen?.takeIf { it in facets } ?: facets.first()
    if (facets.size > 1) {
        Row(
            Modifier.padding(start = ContentStart, top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            facets.forEach {
                Chip(facetName(it), it == facet, { chosen = it }, Modifier.remembersFocus(memory, "facet:$it"))
            }
        }
    }
    key(facet) { Groups(library.groups(facet), memory) }
}

@Composable
private fun Groups(groups: List<Group<Channel>>, memory: FocusMemory) {
    LazyVerticalGrid(
        GridCells.Fixed(4),
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = ContentStart, end = Space.ScreenH, top = 12.dp, bottom = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        items(groups, key = { it.key }) { group -> GroupTile(group, memory, Modifier.fillMaxWidth()) }
    }
}

@Composable
private fun GroupTile(group: Group<Channel>, memory: FocusMemory, modifier: Modifier = Modifier) {
    val actions = LocalActions.current
    val name = group.name ?: stringResource(R.string.uncategorised)
    FocusSurface(
        onClick = { actions.navigate(Destination.Live(LiveGroups.of(group.key))) },
        modifier = modifier
            .height(104.dp)
            .remembersFocus(memory, "group:${group.key}")
            .semantics { contentDescription = name },
    ) {
        Cover("group:${group.key}", initials = null)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Palette.Ink.copy(alpha = 0.85f)))))
        Column(Modifier.align(Alignment.BottomStart).padding(12.dp)) {
            Text(name, style = Type.BodyStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(pluralStringResource(R.plurals.channels, group.items.size, group.items.size), style = Type.Label)
        }
    }
}

@Composable
private fun Results(state: ExploreState, memory: FocusMemory) {
    val live = stringResource(R.string.live_tv)
    val movies = stringResource(R.string.movies)
    val series = stringResource(R.string.series)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 40.dp)) {
        if (state.results.groups.isNotEmpty()) {
            item(key = "groups") {
                LazyRow(
                    contentPadding = PaddingValues(start = ContentStart, end = Space.ScreenH, top = 12.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                ) { items(state.results.groups, key = { it.key }) { GroupTile(it, memory, Modifier.width(187.dp)) } }
            }
        }
        resultRow(live, state.results.live, state, memory)
        resultRow(movies, state.results.movies, state, memory)
        resultRow(series, state.results.series, state, memory)
    }
}

private fun LazyListScope.resultRow(title: String, items: List<LibraryItem>, state: ExploreState, memory: FocusMemory) {
    if (items.isEmpty()) return
    item(key = title) {
        val actions = LocalActions.current
        Column {
            Text("$title  ·  ${items.size}${if (items.size >= SearchIndex.LIMIT) "+" else ""}", Modifier.padding(start = ContentStart, top = 8.dp), style = Type.Title)
            LazyRow(
                contentPadding = PaddingValues(start = ContentStart, end = Space.ScreenH, top = 12.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                items(items, key = { it.id }) { item ->
                    ItemCard(
                        item = item,
                        isFavorite = item.id in state.favorites,
                        onClick = { actions.open(item) },
                        onLongClick = { actions.toggleFavorite(item.id) },
                        modifier = Modifier.remembersFocus(memory, item.id),
                        subtitle = rememberNowNext(state.programmes[item.id]).now?.title ?: item.category,
                    )
                }
            }
        }
    }
}
