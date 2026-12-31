package com.brisatv.core.port

import com.brisatv.core.domain.Playlist
import com.brisatv.core.domain.PlaylistSource
import com.brisatv.core.domain.Programme
import com.brisatv.core.domain.ResumePoint
import kotlinx.coroutines.flow.Flow

interface ChannelSource {
    /** The copy kept from the last time, without using the network; null when there is none. */
    suspend fun cached(source: PlaylistSource): Playlist?

    /** The current playlist, or null when it has not changed since the cached copy. */
    suspend fun refresh(source: PlaylistSource): Playlist?
}

interface EpgSource {
    /** Guides can be huge, so only programmes passing [accept] are kept in memory. */
    suspend fun load(url: String, accept: (Programme) -> Boolean): List<Programme>
}

interface FavoritesRepository {
    val favorites: Flow<Set<String>>

    /** Applies [transform] atomically. */
    suspend fun update(transform: (Set<String>) -> Set<String>)
}

interface SourceRepository {
    val sources: Flow<List<PlaylistSource>>

    /** Applies [transform] atomically. */
    suspend fun update(transform: (List<PlaylistSource>) -> List<PlaylistSource>)
}

interface ResumeRepository {
    /** Most recently watched first. */
    val points: Flow<List<ResumePoint>>

    /** Applies [transform] atomically. */
    suspend fun update(transform: (List<ResumePoint>) -> List<ResumePoint>)
}

interface ViewingRepository {
    val lastChannelId: Flow<String?>

    suspend fun setLastChannel(channelId: String)

    /** Whether the viewer chose to leave channels that cannot be played out of every list. */
    val hideUnavailable: Flow<Boolean>

    suspend fun setHideUnavailable(hide: Boolean)

    /** Null until the viewer changes the default pins. */
    val pinnedCategories: Flow<List<String>?>

    /** Applies [transform] atomically. */
    suspend fun updatePinned(transform: (List<String>?) -> List<String>)
}
