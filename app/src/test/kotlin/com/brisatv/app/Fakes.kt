package com.brisatv.app

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import com.brisatv.app.player.PlaybackEngine
import com.brisatv.app.player.PlaybackStatus
import com.brisatv.core.domain.Playlist
import com.brisatv.core.domain.PlaylistSource
import com.brisatv.core.domain.Programme
import com.brisatv.core.domain.ResumePoint
import com.brisatv.core.parser.M3uParser
import com.brisatv.core.port.ChannelSource
import com.brisatv.core.port.EpgSource
import com.brisatv.core.port.FavoritesRepository
import com.brisatv.core.port.ResumeRepository
import com.brisatv.core.port.SourceRepository
import com.brisatv.core.port.ViewingRepository
import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update

val TEST_NOW: Long = Instant.parse("2026-01-01T20:10:00Z").toEpochMilli()

val NEVER_LOADS = mapOf<String, String>("never" to "")

/** Records what the app asks of the player and draws a still frame where the video would be. */
class FakeEngine : PlaybackEngine {
    override var status by mutableStateOf(PlaybackStatus.READY)
    override var playing by mutableStateOf(true)
    override var positionMillis = 0L
    override var durationMillis = 0L
    val opened = mutableListOf<String>()
    val startPositions = mutableListOf<Long>()
    val seeks = mutableListOf<Long>()
    var stops = 0
    var retries = 0
    var released = false

    override fun open(url: String, startMillis: Long, loop: Boolean) {
        opened += url
        startPositions += startMillis
        if (status == PlaybackStatus.ENDED) status = PlaybackStatus.READY
        playing = true
    }

    override fun retry() {
        retries++
    }

    override fun play() {
        playing = true
    }

    override fun pause() {
        playing = false
    }

    override fun seekTo(positionMillis: Long) {
        seeks += positionMillis
        this.positionMillis = positionMillis
    }

    override fun stop() {
        stops++
        if (status == PlaybackStatus.ENDED) status = PlaybackStatus.READY
    }

    override fun release() {
        released = true
    }

    @Composable
    override fun Video(modifier: Modifier) {
        Canvas(modifier) {
            drawRect(Brush.verticalGradient(listOf(Color(0xFFF6C08A), Color(0xFFEFE3CF), Color(0xFF7FA9B8))))
            drawCircle(Color(0xFFFFF4DC), size.height * 0.11f, Offset(size.width * 0.62f, size.height * 0.36f))
            listOf(0.50f to Color(0xFF6F8F9C), 0.60f to Color(0xFF45687A), 0.74f to Color(0xFF274657)).forEachIndexed { i, (y, color) ->
                drawPath(
                    Path().apply {
                        moveTo(0f, size.height)
                        lineTo(0f, size.height * (y + 0.08f))
                        lineTo(size.width * (0.25f + i * 0.08f), size.height * (y - 0.06f))
                        lineTo(size.width * (0.5f + i * 0.05f), size.height * (y + 0.07f))
                        lineTo(size.width * (0.8f - i * 0.04f), size.height * (y - 0.03f))
                        lineTo(size.width, size.height * (y + 0.05f))
                        lineTo(size.width, size.height)
                        close()
                    },
                    color,
                )
            }
            drawRect(Color(0xFFB4483C), Offset(size.width * 0.8f, size.height * 0.42f), Size(size.width * 0.018f, size.height * 0.24f))
        }
    }
}

class FakeStore(
    sources: List<PlaylistSource>,
    favorites: Set<String> = emptySet(),
    resume: List<ResumePoint> = emptyList(),
    lastChannel: String? = null,
) {
    val sourceFlow = MutableStateFlow(sources)
    val favoriteFlow = MutableStateFlow(favorites)
    val resumeFlow = MutableStateFlow(resume)
    val lastChannelFlow = MutableStateFlow(lastChannel)
    val pinnedFlow = MutableStateFlow<List<String>?>(null)
    val hideFlow = MutableStateFlow(false)

    val sources = object : SourceRepository {
        override val sources = sourceFlow
        override suspend fun update(transform: (List<PlaylistSource>) -> List<PlaylistSource>) = sourceFlow.update(transform)
    }
    val favorites = object : FavoritesRepository {
        override val favorites = favoriteFlow
        override suspend fun update(transform: (Set<String>) -> Set<String>) = favoriteFlow.update(transform)
    }
    val resume = object : ResumeRepository {
        override val points = resumeFlow
        override suspend fun update(transform: (List<ResumePoint>) -> List<ResumePoint>) = resumeFlow.update(transform)
    }
    val viewing = object : ViewingRepository {
        override val lastChannelId = lastChannelFlow
        override suspend fun setLastChannel(channelId: String) {
            lastChannelFlow.value = channelId
        }

        override val hideUnavailable = hideFlow
        override suspend fun setHideUnavailable(hide: Boolean) {
            hideFlow.value = hide
        }

        override val pinnedCategories = pinnedFlow
        override suspend fun updatePinned(transform: (List<String>?) -> List<String>) = pinnedFlow.update(transform)
    }
}

private fun playlistSource(playlists: Map<String, String>) = object : ChannelSource {
        override suspend fun cached(source: PlaylistSource): Playlist? = null

        override suspend fun refresh(source: PlaylistSource): Playlist = if (playlists === NEVER_LOADS) {
            awaitCancellation()
        } else {
            M3uParser().parse((playlists[source.id] ?: throw IOException("down")).reader(), source.id)
        }
    }

/** An app fed by [playlists], keyed by source id; a source without one fails to load. */
fun testContainer(
    store: FakeStore,
    engine: FakeEngine,
    playlists: Map<String, String>,
    guide: List<Programme> = emptyList(),
    channels: ChannelSource = playlistSource(playlists),
) =
    AppContainer(
        sources = store.sources,
        favorites = store.favorites,
        resume = store.resume,
        viewing = store.viewing,
        channelSource = channels,
        epgSource = object : EpgSource {
            override suspend fun load(url: String, accept: (Programme) -> Boolean) = guide.filter(accept)
        },
        online = flowOf(true),
        now = { TEST_NOW },
        createEngine = { engine },
    )

/** Invented line-up used by the screenshots and the D-pad tests. */
object SampleData {
    val source = PlaylistSource("main", "Marea Televisión", "https://listas.marea.example/tv.m3u", "https://listas.marea.example/guide.xml")
    val second = PlaylistSource("club", "Club de Cine del Puerto", "https://cine.puerto.example/list.m3u")
    val broken = PlaylistSource("broken", "Radio Acantilado", "https://acantilado.example/list.m3u")

    private val live = listOf(
        "News" to listOf("Faro Norte", "Costa 24", "Horizonte Noticias", "Meridiano", "Puerto Abierto"),
        "Culture" to listOf("Sala Verde", "Letra Viva", "Teatro del Río", "Archivo Vivo"),
        "Sports" to listOf("Cancha Uno", "Vela y Remo", "Pista Central", "Cumbre Deportes"),
        "Kids" to listOf("Pequeña Ballena", "Globo Rojo"),
        "Music" to listOf("Onda Tropical", "Jazz de Medianoche", "Cuerdas"),
        "Nature" to listOf("Bosque Profundo", "Arrecife"),
    )
    private val films = listOf(
        "Drama" to "The Lighthouse Keeper's Map", "Drama" to "Salt and Paper", "Adventure" to "Beyond the Blue Ridge",
        "Adventure" to "Nine Days North", "Comedy" to "The Wrong Ferry", "Comedy" to "Dinner for Eleven",
        "Documentary" to "Slow Tides", "Documentary" to "The Glass Forest", "Drama" to "A Letter in October",
    )

    val playlist = buildString {
        live.forEach { (category, names) ->
            names.forEach { append("#EXTINF:-1 tvg-id=\"$it\" group-title=\"$category\",$it\nhttps://tv.example/${it.hashCode()}\n") }
        }
        films.forEachIndexed { index, (category, name) ->
            append("#EXTINF:${5100 + index * 430} group-title=\"$category\",$name\nhttps://tv.example/film$index\n")
        }
        listOf("Arrival", "The Borrowed Boat", "Fog Signals", "Low Water", "A Light on the Point", "The Pilot's Daughter").forEachIndexed { index, title ->
            append("#EXTINF:2700 group-title=\"Drama\",Harbour Lane S01E0${index + 1} - $title\nhttps://tv.example/hl1$index\n")
        }
        repeat(4) { append("#EXTINF:2700 group-title=\"Drama\",Harbour Lane S02E0${it + 1}\nhttps://tv.example/hl2$it\n") }
        repeat(8) { append("#EXTINF:1500 group-title=\"Comedy\",Two Left Oars 1x0${it + 1}\nhttps://tv.example/oars$it\n") }
        repeat(5) { append("#EXTINF:1500 group-title=\"Documentary\",Island Kitchens 1x0${it + 1}\nhttps://tv.example/ik$it\n") }
    }

    private val shows = listOf(
        "Morning Harbour Report", "The Long Table", "Coastlines", "Open Studio", "Weather and Tides", "Night Ferry",
        "Voices of the Valley", "Small Orchestras", "The Workshop", "City Rooftops",
    )

    val guide: List<Programme> = live.flatMap { it.second }.filterNot { it == "Cuerdas" }.flatMapIndexed { channel, name ->
        val minutes = listOf(30, 60, 45, 90, 30, 75)
        var start = TEST_NOW - (20 + channel % 4 * 15) * 60_000L
        List(14) { index ->
            val end = start + minutes[(index + channel) % minutes.size] * 60_000L
            Programme(
                name, shows[(index * 3 + channel) % shows.size], start, end,
                "Stories from the shore: this edition visits three small towns and the people who keep them running through the winter.",
            ).also { start = end }
        }
    }

    fun id(name: String, sourceId: String = "main"): String =
        M3uParser().parse(playlist.reader(), sourceId).channels.first { it.name == name }.id

    fun store() = FakeStore(
        sources = listOf(source, second, broken),
        favorites = setOf(id("Costa 24"), id("Sala Verde"), id("Slow Tides")),
        resume = listOf(
            ResumePoint(id("Salt and Paper"), 2_100_000, 5_530_000),
            ResumePoint(id("Harbour Lane S01E02 - The Borrowed Boat"), 1_500_000, 2_700_000),
        ),
        lastChannel = id("Horizonte Noticias"),
    )

    val playlists = mapOf("main" to playlist, "club" to "#EXTINF:5400 group-title=\"Classics\",The Paper Harbour\nhttps://cine.example/1")
}
