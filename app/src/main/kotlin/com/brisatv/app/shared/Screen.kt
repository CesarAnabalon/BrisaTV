package com.brisatv.app.shared

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.brisatv.core.domain.Channel
import com.brisatv.core.domain.Group
import com.brisatv.core.domain.LibraryItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

/** Places the menu and shortcuts can go to. */
sealed interface Destination {
    data object Home : Destination

    /** [group] is one of the keys in LiveGroups; null means wherever the viewer was last. */
    data class Live(val group: String? = null) : Destination

    data object Featured : Destination

    data object Movies : Destination

    data object Series : Destination

    data object Explore : Destination

    data object Guide : Destination

    data object Sources : Destination
}

/** Which optional entries the menu shows. */
@Immutable
data class MenuState(
    val hasMovies: Boolean = false,
    val hasSeries: Boolean = false,
    /** Groups the viewer pinned, or the default ones. */
    val pinned: List<Group<Channel>> = emptyList(),
)

/** What any screen can ask the app to do. */
@Immutable
class AppActions(
    val navigate: (Destination) -> Unit,
    val open: (LibraryItem) -> Unit,
    val toggleFavorite: (String) -> Unit,
)

val LocalMenu = staticCompositionLocalOf { MenuState() }
val LocalActions = staticCompositionLocalOf<AppActions> { error("No actions provided") }

/** Shares [flow] as screen state, computing it off the main thread. */
fun <T> ViewModel.screenState(flow: Flow<T>, initial: T): StateFlow<T> =
    flow.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)
