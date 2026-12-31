package com.brisatv.app

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import com.brisatv.app.shared.MenuState
import com.brisatv.app.shared.screenState
import com.brisatv.core.domain.Channel
import com.brisatv.core.domain.Library
import com.brisatv.core.domain.ResumePoint
import com.brisatv.core.domain.pinnedGroups
import com.brisatv.core.domain.withProgress
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

@Immutable
data class AppState(
    val ready: Boolean = false,
    /** Some sources may still be missing from [library]. */
    val loading: Boolean = true,
    val library: Library = Library(emptyList()),
    val menu: MenuState = MenuState(),
    val lastChannelId: String? = null,
    val resume: List<ResumePoint> = emptyList(),
)

/** State the whole app needs regardless of the screen. Writes outlive it, so they use the container's scope. */
class AppViewModel(private val container: AppContainer) : ViewModel() {
    val state = screenState(
        combine(
            container.catalog.state,
            container.viewing.pinnedCategories,
            container.viewing.lastChannelId,
            container.resume.points,
        ) { catalog, pinned, lastChannelId, resume ->
            AppState(
                ready = !catalog.loading || !catalog.library.isEmpty,
                loading = catalog.loading,
                library = catalog.library,
                menu = MenuState(
                    hasMovies = catalog.library.movies.isNotEmpty(),
                    hasSeries = catalog.library.series.isNotEmpty(),
                    pinned = catalog.library.pinnedGroups(pinned),
                ),
                lastChannelId = lastChannelId,
                resume = resume,
            )
        },
        AppState(),
    )

    fun remember(channel: Channel) {
        if (channel.isLive && channel.isPlayable) container.scope.launch { container.viewing.setLastChannel(channel.id) }
    }

    fun toggleFavorite(id: String) {
        container.scope.launch { container.toggleFavorite(id) }
    }

    fun saveProgress(point: ResumePoint) {
        container.scope.launch { container.resume.update { it.withProgress(point) } }
    }
}
