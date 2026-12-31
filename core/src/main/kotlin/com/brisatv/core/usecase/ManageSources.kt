package com.brisatv.core.usecase

import com.brisatv.core.domain.NetworkPolicy
import com.brisatv.core.domain.PlaylistSource
import com.brisatv.core.domain.stableId
import com.brisatv.core.port.SourceRepository
import java.net.URI

enum class AddSourceResult { ADDED, INVALID_PLAYLIST_URL, INVALID_EPG_URL, HTTPS_REQUIRED, DUPLICATE }

class ManageSources(private val repository: SourceRepository) {
    suspend fun add(name: String, playlistUrl: String, epgUrl: String): AddSourceResult {
        val playlist = playlistUrl.trim()
        val epg = epgUrl.trim().ifEmpty { null }
        val playlistUri = webUri(playlist) ?: return AddSourceResult.INVALID_PLAYLIST_URL
        if (epg != null && webUri(epg) == null) return AddSourceResult.INVALID_EPG_URL
        if (!NetworkPolicy.allowsPlaylist(playlist) || epg?.let(NetworkPolicy::isHttps) == false) {
            return AddSourceResult.HTTPS_REQUIRED
        }

        // Deriving the id from the URL keeps favourites valid when a source is removed and added again.
        val source = PlaylistSource(
            id = stableId(playlist),
            name = name.trim().ifEmpty { playlistUri.host },
            playlistUrl = playlist,
            epgUrl = epg,
        )
        var result = AddSourceResult.ADDED
        repository.update { sources ->
            if (sources.any { it.id == source.id }) {
                result = AddSourceResult.DUPLICATE
                sources
            } else {
                result = AddSourceResult.ADDED
                sources + source
            }
        }
        return result
    }

    suspend fun remove(sourceId: String) =
        repository.update { sources -> sources.filterNot { it.id == sourceId } }

    suspend fun setEnabled(sourceId: String, enabled: Boolean) =
        repository.update { sources ->
            sources.map { if (it.id == sourceId) it.copy(enabled = enabled) else it }
        }

    private fun webUri(url: String): URI? =
        runCatching { URI(url) }.getOrNull()?.takeIf {
            it.host != null && it.scheme?.lowercase() in setOf("http", "https")
        }
}
