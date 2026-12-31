package com.brisatv.app.live

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import com.brisatv.app.AppContainer
import com.brisatv.app.shared.screenState
import com.brisatv.core.domain.Channel
import com.brisatv.core.domain.Facet
import com.brisatv.core.domain.Library
import com.brisatv.core.domain.Programme
import com.brisatv.core.domain.pinnedGroups
import com.brisatv.core.domain.togglePinned
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** One row of the group list. [name] is null for those the app names itself. */
@Immutable
class LiveGroup(val key: String, val name: String?, val channels: List<Channel>)

object LiveGroups {
    const val ALL = "all:"
    const val FAVORITES = "favorites:"
    private const val GROUP = "group:"

    /** The key for a group of the library, which has its own keys. */
    fun of(groupKey: String) = GROUP + groupKey

    fun groupKey(key: String): String? = key.takeIf { it.startsWith(GROUP) }?.removePrefix(GROUP)
}

/** Remembers which group each facet was on, and which channel each group was on. */
class LivePosition {
    var facet: Facet? = null
    val groups = HashMap<Facet, String>()
    val channels = HashMap<String, String>()
}

@Immutable
data class LiveState(
    val loading: Boolean = true,
    val library: Library = Library(emptyList()),
    val favorites: Set<String> = emptySet(),
    val programmes: Map<String, List<Programme>> = emptyMap(),
    /** Keys of the groups pinned to the menu. */
    val pinned: Set<String> = emptySet(),
)

class LiveViewModel(private val container: AppContainer) : ViewModel() {
    val position = container.livePosition

    val state = screenState(
        combine(
            container.catalog.state,
            container.favorites.favorites,
            container.viewing.pinnedCategories,
        ) { catalog, favorites, storedPins ->
            LiveState(
                loading = catalog.loading && catalog.library.live.isEmpty(),
                library = catalog.library,
                favorites = favorites,
                programmes = catalog.programmes,
                pinned = catalog.library.pinnedGroups(storedPins).mapTo(HashSet()) { it.key },
            )
        },
        LiveState(),
    )

    fun togglePinned(group: LiveGroup) {
        val key = LiveGroups.groupKey(group.key)?.ifEmpty { null } ?: return
        container.scope.launch {
            container.viewing.updatePinned { stored ->
                container.catalog.state.value.library.pinnedGroups(stored).map { it.key }.togglePinned(key)
            }
        }
    }
}
