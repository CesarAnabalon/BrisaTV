package com.brisatv.app.vod

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import com.brisatv.app.AppContainer
import com.brisatv.app.shared.screenState
import com.brisatv.core.domain.Library
import kotlinx.coroutines.flow.combine

@Immutable
data class VodState(
    val loading: Boolean = true,
    val library: Library = Library(emptyList()),
    val favorites: Set<String> = emptySet(),
    val progress: Map<String, Float> = emptyMap(),
)

class VodViewModel(container: AppContainer) : ViewModel() {
    val state = screenState(
        combine(container.catalog.state, container.favorites.favorites, container.resume.points) { catalog, favorites, resume ->
            VodState(
                loading = catalog.loading && catalog.library.isEmpty,
                library = catalog.library,
                favorites = favorites,
                progress = resume.associate { it.channelId to it.progress },
            )
        },
        VodState(),
    )
}
