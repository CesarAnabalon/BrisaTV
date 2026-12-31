package com.brisatv.app.home

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import com.brisatv.app.shared.Catalog
import com.brisatv.app.shared.screenState
import com.brisatv.core.domain.Channel
import com.brisatv.core.domain.PlaylistSource
import com.brisatv.core.domain.Programme
import com.brisatv.core.port.FavoritesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

@Immutable
data class HomeState(
    val loading: Boolean = true,
    /** The live line-up, or whatever is playable when there is none. */
    val channels: List<Channel> = emptyList(),
    val programmes: Map<String, List<Programme>> = emptyMap(),
    val favorites: Set<String> = emptySet(),
    val failedSources: List<PlaylistSource> = emptyList(),
    val online: Boolean = true,
)

class HomeViewModel(catalog: Catalog, favorites: FavoritesRepository, online: Flow<Boolean>) : ViewModel() {
    val state = screenState(
        combine(catalog.state, favorites.favorites, online) { current, favoriteIds, isOnline ->
            val library = current.library
            HomeState(
                loading = current.loading,
                channels = library.live
                    .ifEmpty { library.movies }
                    .ifEmpty { library.series.flatMap { show -> show.seasons.flatMap { it.episodes } } },
                programmes = current.programmes,
                favorites = favoriteIds,
                failedSources = current.failedSources,
                online = isOnline,
            )
        },
        HomeState(),
    )
}
