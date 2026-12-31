package com.brisatv.app.shared

import androidx.compose.runtime.Immutable
import com.brisatv.core.domain.Channel
import com.brisatv.core.domain.Library
import com.brisatv.core.domain.PlaylistSource
import com.brisatv.core.domain.Programme
import com.brisatv.core.port.SourceRepository
import com.brisatv.core.usecase.ChannelLoad
import com.brisatv.core.usecase.LoadChannels
import com.brisatv.core.usecase.LoadGuide
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class SourceStatus(
    val source: PlaylistSource,
    val liveCount: Int = 0,
    val onDemandCount: Int = 0,
    /** Channels whose address or protocol the app cannot play. */
    val unsupportedCount: Int = 0,
    val channelsFailed: Boolean = false,
    val guideFailed: Boolean = false,
) {
    val isEmpty get() = liveCount + onDemandCount == 0
}

@Immutable
data class CatalogState(
    val loading: Boolean = true,
    val library: Library = Library(emptyList()),
    val programmes: Map<String, List<Programme>> = emptyMap(),
    val sources: List<SourceStatus> = emptyList(),
) {
    val failedSources get() = sources.filter { it.channelsFailed || it.guideFailed }.map { it.source }
}

/**
 * Channels and guide shared by every screen; reloads whenever the sources change. The saved copy of each
 * playlist is shown at once and replaced only if the source has something new.
 */
class Catalog(
    sources: SourceRepository,
    private val loadChannels: LoadChannels,
    private val loadGuide: LoadGuide,
    hideUnavailable: Flow<Boolean>,
    private val now: () -> Long,
    scope: CoroutineScope,
) {
    private class Loaded(val sources: List<PlaylistSource>, val load: ChannelLoad)

    private val refreshes = MutableStateFlow(0)
    private val loaded = MutableStateFlow<Loaded?>(null)
    private val failedGuides = MutableStateFlow(emptySet<String>())
    private val _state = MutableStateFlow(CatalogState())
    val state: StateFlow<CatalogState> = _state.asStateFlow()

    init {
        scope.launch {
            combine(sources.sources, refreshes) { current, _ -> current }.collectLatest(::load)
        }
        scope.launch { combine(loaded.filterNotNull(), hideUnavailable, failedGuides, ::Triple).collect(::publish) }
    }

    fun refresh() = refreshes.update { it + 1 }

    private suspend fun load(sources: List<PlaylistSource>) {
        _state.update { it.copy(loading = true) }
        var channels = emptyList<Channel>()
        loadChannels(sources) { load ->
            loaded.value = Loaded(sources, load)
            channels = load.channels
        }
        val guide = loadGuide(sources, channels, now())
        _state.update { it.copy(programmes = guide.programmes) }
        failedGuides.value = guide.failures.mapTo(HashSet()) { it.source.id }
    }

    private var shownChannels: List<List<Channel>>? = null
    private var shownHidden: Boolean? = null

    private fun publish(input: Triple<Loaded, Boolean, Set<String>>) {
        val (loaded, hide, guideFailures) = input
        val channels = loaded.load.sources.map { it.channels }
        val shown = shownChannels
        // An unchanged playlist keeps its library, so that nothing on screen is rebuilt for it.
        val isCurrent = hide == shownHidden && shown != null && shown.size == channels.size &&
            channels.indices.all { channels[it] === shown[it] }
        val library = if (isCurrent) _state.value.library else Library(loaded.load.channels, hide)
        shownChannels = channels
        shownHidden = hide
        _state.update {
            it.copy(loading = !loaded.load.complete, library = library, sources = statuses(loaded, guideFailures))
        }
        library.searchIndex
    }

    private fun statuses(loaded: Loaded, guideFailures: Set<String>): List<SourceStatus> {
        val bySource = loaded.load.sources.associateBy { it.sourceId }
        val failed = loaded.load.failures.mapTo(HashSet()) { it.source.id }
        return loaded.sources.map { source ->
            val channels = bySource[source.id]?.channels.orEmpty()
            val live = channels.count { it.isLive }
            SourceStatus(
                source = source,
                liveCount = live,
                onDemandCount = channels.size - live,
                unsupportedCount = channels.count { !it.isPlayable },
                channelsFailed = source.id in failed,
                guideFailed = source.id in guideFailures,
            )
        }
    }
}
