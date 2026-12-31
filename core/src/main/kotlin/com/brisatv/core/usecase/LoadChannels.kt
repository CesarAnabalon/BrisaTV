package com.brisatv.core.usecase

import com.brisatv.core.domain.Channel
import com.brisatv.core.domain.PlaylistSource
import com.brisatv.core.domain.SourceFailure
import com.brisatv.core.port.ChannelSource
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/** What one source contributes. */
class SourceChannels(val sourceId: String, val channels: List<Channel>)

class ChannelLoad(val sources: List<SourceChannels>, val failures: List<SourceFailure>, val complete: Boolean) {
    val channels: List<Channel> by lazy { sources.flatMap { it.channels } }
}

class LoadChannels(private val channelSource: ChannelSource) {
    /**
     * Reports what is cached at once, if anything, and then the up-to-date result. When a source cannot be
     * refreshed its cached copy remains in use next to the failure. Unchanged sources keep the same instances.
     */
    suspend operator fun invoke(sources: List<PlaylistSource>, onLoaded: suspend (ChannelLoad) -> Unit) {
        val enabled = sources.filter { it.enabled }
        val (cachedSources, _) = enabled.loadEach { source ->
            listOfNotNull(channelSource.cached(source)?.let { SourceChannels(source.id, it.channels) })
        }
        val cached = cachedSources.flatten().associateBy { it.sourceId }
        if (cached.isNotEmpty()) onLoaded(ChannelLoad(cached.values.toList(), emptyList(), complete = false))

        val (refreshed, failures) = enabled.loadEach { source ->
            channelSource.refresh(source)
                ?.also { if (it.channels.isEmpty()) throw IOException("Playlist has no entries") }
                ?.let { SourceChannels(source.id, it.channels) }
                ?: cached[source.id]
                ?: throw IOException("Unchanged playlist is not cached")
        }
        val current = refreshed.associateBy { it.sourceId }
        val result = enabled.mapNotNull { current[it.id] ?: cached[it.id] }
        onLoaded(ChannelLoad(result, failures, complete = true))
    }
}

/** Loads all sources concurrently; a failing source is reported without affecting the others. */
internal suspend fun <T : Any> List<PlaylistSource>.loadEach(
    load: suspend (PlaylistSource) -> T,
): Pair<List<T>, List<SourceFailure>> {
    val outcomes: List<Pair<T?, SourceFailure?>> = coroutineScope {
        map { source ->
            async {
                try {
                    load(source) to null
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null to SourceFailure(source, e)
                }
            }
        }.awaitAll()
    }
    return outcomes.mapNotNull { it.first } to outcomes.mapNotNull { it.second }
}
