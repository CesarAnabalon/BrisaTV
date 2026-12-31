package com.brisatv.core

import com.brisatv.core.domain.Channel
import com.brisatv.core.domain.HomeLab
import com.brisatv.core.domain.Playlist
import com.brisatv.core.domain.PlaylistSource
import com.brisatv.core.domain.Programme
import com.brisatv.core.port.ChannelSource
import com.brisatv.core.port.EpgSource
import com.brisatv.core.port.FavoritesRepository
import com.brisatv.core.port.SourceRepository
import com.brisatv.core.usecase.AddSourceResult
import com.brisatv.core.usecase.ChannelLoad
import com.brisatv.core.usecase.LoadChannels
import com.brisatv.core.usecase.LoadGuide
import com.brisatv.core.usecase.ManageSources
import com.brisatv.core.usecase.ToggleFavorite
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class UseCasesTest {
    private fun source(id: String, enabled: Boolean = true) =
        PlaylistSource(id, id, "https://a.test/$id.m3u", "https://a.test/$id.xml", enabled)

    private fun channel(sourceId: String, epgId: String? = null) =
        Channel("$sourceId-1", sourceId, "One", "https://a.test/1", epgId = epgId)

    private class FakeChannels(private val load: (PlaylistSource) -> List<Channel>) : ChannelSource {
        override suspend fun cached(source: PlaylistSource): Playlist? = null
        override suspend fun refresh(source: PlaylistSource) = Playlist(load(source))
    }

    private class FakeEpg(val programmes: (String) -> List<Programme>) : EpgSource {
        override suspend fun load(url: String, accept: (Programme) -> Boolean) = programmes(url).filter(accept)
    }

    private class FakeSources : SourceRepository {
        override val sources = MutableStateFlow(emptyList<PlaylistSource>())
        override suspend fun update(transform: (List<PlaylistSource>) -> List<PlaylistSource>) {
            sources.value = transform(sources.value)
        }
    }

    private class FakeFavorites : FavoritesRepository {
        override val favorites = MutableStateFlow(emptySet<String>())
        override suspend fun update(transform: (Set<String>) -> Set<String>) {
            favorites.value = transform(favorites.value)
        }
    }

    private suspend fun loadOnce(channels: ChannelSource, sources: List<PlaylistSource>): ChannelLoad {
        var last: ChannelLoad? = null
        LoadChannels(channels)(sources) { last = it }
        return last!!
    }

    @Test
    fun `a broken or empty source does not hide the others`() = runBlocking<Unit> {
        val load = loadOnce(
            FakeChannels {
                when (it.id) {
                    "broken" -> throw IOException("down")
                    "empty" -> emptyList()
                    else -> listOf(channel(it.id))
                }
            },
            listOf(source("broken"), source("ok"), source("empty"), source("off", enabled = false)),
        )

        assertEquals(listOf("ok"), load.channels.map { it.sourceId })
        assertEquals(listOf("broken", "empty"), load.failures.map { it.source.id })
    }

    private class CachedChannels(
        val cached: Map<String, Playlist>,
        val refresh: (PlaylistSource) -> Playlist?,
    ) : ChannelSource {
        override suspend fun cached(source: PlaylistSource) = cached[source.id]
        override suspend fun refresh(source: PlaylistSource) = refresh.invoke(source)
    }

    @Test
    fun `cached channels come first and survive an unreachable or unchanged server`() = runBlocking<Unit> {
        val cached = mapOf("same" to Playlist(listOf(channel("same"))), "down" to Playlist(listOf(channel("down"))))
        val loads = mutableListOf<ChannelLoad>()
        LoadChannels(
            CachedChannels(cached) {
                when (it.id) {
                    "same" -> null
                    "down" -> throw IOException("down")
                    else -> Playlist(listOf(channel(it.id)))
                }
            },
        )(listOf(source("same"), source("down"), source("new"))) { loads += it }

        assertEquals(listOf(false, true), loads.map { it.complete })
        assertEquals(listOf("same", "down"), loads[0].channels.map { it.sourceId })
        assertEquals(listOf("same", "down", "new"), loads[1].channels.map { it.sourceId })
        assertEquals(listOf("down"), loads[1].failures.map { it.source.id })
        assertSame(loads[0].sources[0], loads[1].sources[0])
    }

    @Test
    fun `no source loses channels because of their name or host`() = runBlocking<Unit> {
        val playlist = Playlist(
            listOf(channel("x").copy(id = "1", name = "HBO 2"), channel("x").copy(id = "2", name = "Local")),
        )
        val load = loadOnce(CachedChannels(emptyMap()) { playlist }, listOf(source("mine"), HomeLab.source))

        assertEquals(listOf("1", "2"), load.sources[0].channels.map { it.id })
        assertEquals(listOf("1", "2"), load.sources[1].channels.map { it.id })
    }

    @Test
    fun `cancellation is not reported as a source failure`() {
        val load = LoadChannels(FakeChannels { throw CancellationException("stop") })

        assertThrows(CancellationException::class.java) {
            runBlocking { load(listOf(source("a"))) {} }
        }
    }

    @Test
    fun `guides are matched per source, limited to the window and tolerate failures`() = runBlocking<Unit> {
        val hour = 3_600_000L
        val now = 1_000 * hour
        val guide = LoadGuide(
            FakeEpg { url ->
                if ("bad" in url) throw IOException("down")
                listOf(
                    Programme("one", "Past", now - 2 * hour, now - hour),
                    Programme("one", "Now from $url", now - hour, now + hour),
                    Programme("one", "Far", now + 100 * hour, now + 101 * hour),
                    Programme("other", "Unrelated", now, now + hour),
                )
            },
        )(
            sources = listOf(source("a"), source("b"), source("bad")),
            channels = listOf(channel("a", "one"), channel("b", "one"), channel("bad", "one")),
            nowMillis = now,
        )

        assertEquals(setOf("a-1", "b-1"), guide.programmes.keys)
        assertEquals(listOf("Now from https://a.test/a.xml"), guide.programmes.getValue("a-1").map { it.title })
        assertEquals(listOf("Now from https://a.test/b.xml"), guide.programmes.getValue("b-1").map { it.title })
        assertEquals(listOf("bad"), guide.failures.map { it.source.id })
    }

    @Test
    fun `toggling a favourite twice restores the original set`() = runBlocking<Unit> {
        val repository = FakeFavorites()
        val toggle = ToggleFavorite(repository)

        toggle("a")
        assertEquals(setOf("a"), repository.favorites.value)
        toggle("a")
        assertTrue(repository.favorites.value.isEmpty())
    }

    @Test
    fun `adding a source validates its urls`() = runBlocking<Unit> {
        val repository = FakeSources()
        val manage = ManageSources(repository)

        assertEquals(AddSourceResult.INVALID_PLAYLIST_URL, manage.add("", "not a url", ""))
        assertEquals(AddSourceResult.INVALID_PLAYLIST_URL, manage.add("", "file:///list.m3u", ""))
        assertEquals(AddSourceResult.INVALID_EPG_URL, manage.add("", "https://a.test/l.m3u", "guide"))
        assertEquals(AddSourceResult.HTTPS_REQUIRED, manage.add("", "http://a.test/l.m3u", ""))
        val lookalikes = listOf(
            "http://192.168.1.50:8081/iptv/channels.m3u",
            "http://192.168.1.50/iptv/channels.m3u",
            "http://192.168.1.50:8080/iptv/other.m3u",
            "http://192.168.1.50:8080/iptv/channels.m3u?x=1",
            "http://user@192.168.1.50:8080/iptv/channels.m3u",
            "http://192.168.1.50:8080@evil.test/iptv/channels.m3u",
            "http://192.168.1.50.example.com:8080/iptv/channels.m3u",
            "HTTP://192.168.1.50:8080/iptv/channels.m3u",
        )
        lookalikes.forEach { assertEquals(it, AddSourceResult.HTTPS_REQUIRED, manage.add("", it, "")) }
        assertEquals(AddSourceResult.HTTPS_REQUIRED, manage.add("", "https://a.test/l.m3u", HomeLab.PLAYLIST_URL))
        assertTrue(repository.sources.value.isEmpty())

        assertEquals(AddSourceResult.ADDED, manage.add("", " ${HomeLab.PLAYLIST_URL} ", ""))
        assertEquals(HomeLab.source.id, repository.sources.value.single().id)
        manage.remove(HomeLab.source.id)

        assertEquals(AddSourceResult.ADDED, manage.add(" ", " https://a.test/l.m3u ", ""))
        assertEquals(AddSourceResult.DUPLICATE, manage.add("Again", "https://a.test/l.m3u", ""))
        assertEquals("a.test", repository.sources.value.single().name)
    }

    @Test
    fun `a source keeps its id when removed and added again`() = runBlocking<Unit> {
        val repository = FakeSources()
        val manage = ManageSources(repository)
        manage.add("A", "https://a.test/l.m3u", "")
        val id = repository.sources.value.single().id

        manage.setEnabled(id, false)
        assertEquals(false, repository.sources.value.single().enabled)
        manage.remove(id)
        assertTrue(repository.sources.value.isEmpty())
        manage.add("B", "https://a.test/l.m3u", "")
        assertEquals(id, repository.sources.value.single().id)
    }
}
