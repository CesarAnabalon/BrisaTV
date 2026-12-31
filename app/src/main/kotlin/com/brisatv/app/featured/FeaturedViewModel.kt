package com.brisatv.app.featured

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import com.brisatv.app.AppContainer
import com.brisatv.app.shared.CatalogState
import com.brisatv.app.shared.screenState
import com.brisatv.core.domain.LibraryItem
import com.brisatv.core.domain.Programme
import com.brisatv.core.domain.ResumePoint
import com.brisatv.core.domain.nowNext
import kotlinx.coroutines.flow.combine

enum class FeaturedKind { CONTINUE, FAVORITES, LIVE_NOW, MOVIES, SERIES, GROUP }

@Immutable
data class FeaturedRow(val kind: FeaturedKind, val items: List<LibraryItem>, val groupKey: String = "", val name: String? = null) {
    val key = "$kind:$groupKey"
}

@Immutable
data class FeaturedState(
    val loading: Boolean = true,
    val rows: List<FeaturedRow> = emptyList(),
    val favorites: Set<String> = emptySet(),
    val programmes: Map<String, List<Programme>> = emptyMap(),
    val progress: Map<String, Float> = emptyMap(),
)

class FeaturedViewModel(container: AppContainer) : ViewModel() {
    val state = screenState(
        combine(container.catalog.state, container.favorites.favorites, container.resume.points) { catalog, favorites, resume ->
            FeaturedState(
                loading = catalog.loading && catalog.library.isEmpty,
                rows = featuredRows(catalog, favorites, resume, container.now()),
                favorites = favorites,
                programmes = catalog.programmes,
                progress = resume.associate { it.channelId to it.progress },
            )
        },
        FeaturedState(),
    )
}

private const val ROW_LIMIT = 30

private fun featuredRows(
    catalog: CatalogState,
    favorites: Set<String>,
    resume: List<ResumePoint>,
    nowMillis: Long,
): List<FeaturedRow> {
    val library = catalog.library
    val airing = catalog.programmes.asSequence()
        .filter { (_, programmes) -> programmes.nowNext(nowMillis).now != null }
        .mapNotNull { (id, _) -> library.channel(id) }
        .sortedBy { it.number }.take(ROW_LIMIT).toList()
    return buildList {
        add(FeaturedRow(FeaturedKind.CONTINUE, resume.mapNotNull { library.channel(it.channelId) }))
        add(FeaturedRow(FeaturedKind.FAVORITES, favorites.mapNotNull(library::find).sortedBy { it.title }))
        add(FeaturedRow(FeaturedKind.LIVE_NOW, airing.ifEmpty { library.playableLive.take(ROW_LIMIT) }))
        add(FeaturedRow(FeaturedKind.MOVIES, library.movies.take(ROW_LIMIT)))
        add(FeaturedRow(FeaturedKind.SERIES, library.series.take(ROW_LIMIT)))
        (library.collections + library.categories).mapTo(this) {
            FeaturedRow(FeaturedKind.GROUP, it.items.take(ROW_LIMIT), it.key, it.name)
        }
    }.filter { it.items.isNotEmpty() }
}
