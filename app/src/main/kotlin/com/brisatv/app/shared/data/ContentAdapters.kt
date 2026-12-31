package com.brisatv.app.shared.data

import android.content.res.AssetManager
import com.brisatv.core.domain.Playlist
import com.brisatv.core.domain.PlaylistSource
import com.brisatv.core.domain.Programme
import com.brisatv.core.parser.M3uParser
import com.brisatv.core.parser.XmltvParser
import com.brisatv.core.port.ChannelSource
import com.brisatv.core.port.EpgSource
import java.io.InputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val ASSET_SCHEME = "asset:"
private const val MAX_PLAYLIST_BYTES = 32L * 1024 * 1024
private const val MAX_GUIDE_BYTES = 256L * 1024 * 1024

/** The bundled source; user input can never produce an asset URL because only https is accepted. */
val DemoSource = PlaylistSource(id = "demo", name = "Demo", playlistUrl = "${ASSET_SCHEME}demo.m3u")

class M3uChannelSource(
    private val fetcher: HttpFetcher,
    private val assets: AssetManager,
) : ChannelSource {
    private val parser = M3uParser()

    override suspend fun cached(source: PlaylistSource): Playlist? =
        if (source.isBundled) {
            withContext(Dispatchers.IO) {
                assets.open(source.playlistUrl.removePrefix(ASSET_SCHEME)).use { parse(it, source) }
            }
        } else {
            fetcher.cached(source.playlistUrl, MAX_PLAYLIST_BYTES) { parse(it, source) }
        }

    override suspend fun refresh(source: PlaylistSource): Playlist? =
        if (source.isBundled) null else fetcher.refresh(source.playlistUrl, MAX_PLAYLIST_BYTES) { parse(it, source) }

    private val PlaylistSource.isBundled get() = playlistUrl.startsWith(ASSET_SCHEME)

    private fun parse(input: InputStream, source: PlaylistSource) = parser.parse(input.reader(), source.id)
}

class XmltvEpgSource(private val fetcher: HttpFetcher) : EpgSource {
    private val parser = XmltvParser()

    override suspend fun load(url: String, accept: (Programme) -> Boolean): List<Programme> =
        fetcher.fetch(url, MAX_GUIDE_BYTES) { parser.parse(it, accept) }
}
