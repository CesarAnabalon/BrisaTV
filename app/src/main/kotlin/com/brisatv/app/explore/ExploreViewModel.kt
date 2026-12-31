package com.brisatv.app.explore

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import com.brisatv.app.AppContainer
import com.brisatv.app.shared.screenState
import com.brisatv.core.domain.Library
import com.brisatv.core.domain.Programme
import com.brisatv.core.domain.SearchResults
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.job

@Immutable
data class ExploreState(
    val loading: Boolean = true,
    val query: String = "",
    val results: SearchResults = SearchResults(),
    /** Its groups are shown while nothing is being searched. */
    val library: Library = Library(emptyList()),
    val favorites: Set<String> = emptySet(),
    val programmes: Map<String, List<Programme>> = emptyMap(),
)

class ExploreViewModel(container: AppContainer) : ViewModel() {
    val query = TextFieldState()

    /** Waits for a pause in the typing; a new letter or catalogue abandons the search under way. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val results = combine(
        container.catalog.state.map { it.library }.distinctUntilChanged(),
        snapshotFlow { query.text.toString().trim() },
        ::Pair,
    ).mapLatest { (library, text) ->
        if (text.isEmpty()) return@mapLatest text to SearchResults()
        delay(TYPING_PAUSE_MILLIS)
        val job = currentCoroutineContext().job
        text to library.searchIndex.search(text) { job.ensureActive() }
    }

    val state = screenState(
        combine(container.catalog.state, results, container.favorites.favorites) { catalog, (text, results), favorites ->
            ExploreState(
                loading = catalog.loading && catalog.library.isEmpty,
                query = text,
                results = results,
                library = catalog.library,
                favorites = favorites,
                programmes = catalog.programmes,
            )
        },
        ExploreState(),
    )

    private companion object {
        const val TYPING_PAUSE_MILLIS = 180L
    }
}
