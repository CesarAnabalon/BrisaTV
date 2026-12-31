package com.brisatv.core

import com.brisatv.core.domain.Library
import com.brisatv.core.domain.MediaKind
import com.brisatv.core.domain.ResumePoint
import com.brisatv.core.domain.SearchIndex
import com.brisatv.core.domain.classify
import com.brisatv.core.domain.pinnedGroups
import com.brisatv.core.domain.startChannel
import com.brisatv.core.domain.togglePinned
import com.brisatv.core.domain.withProgress
import com.brisatv.core.parser.M3uParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryTest {
    private fun library(playlist: String, sourceId: String = "src") =
        Library(M3uParser().parse(playlist.reader(), sourceId).channels)

    @Test
    fun `only a duration or a video file makes an entry on demand`() {
        assertEquals(MediaKind.Live, classify("One", "https://a.test/one.m3u8", null))
        assertEquals(MediaKind.Live, classify("One", "https://a.test/live.ts", null))
        assertEquals(MediaKind.Live, classify("One", "https://a.test/play?file=x.mp4", null))
        assertEquals(MediaKind.Movie, classify("One", "https://a.test/one.m3u8", 600))
        assertEquals(MediaKind.Movie, classify("One", "https://a.test/one.MKV?token=1", null))
    }

    @Test
    fun `episode markers are recognised only on demand`() {
        val url = "https://a.test/e.mp4"

        assertEquals(MediaKind.Episode("The Tide", 1, 2, "Storm"), classify("The Tide S01E02 - Storm", url, null))
        assertEquals(MediaKind.Episode("The Tide", 3, 10, null), classify("The Tide - 3x10", url, null))
        assertEquals(MediaKind.Episode("The Tide", 1, 4, null), classify("The Tide s1 e4", url, null))
        assertEquals(MediaKind.Live, classify("The Tide S01E02", "https://a.test/live.m3u8", null))
        assertEquals(MediaKind.Movie, classify("S01E02", url, null))
        assertEquals(MediaKind.Movie, classify("Sample 1920x1080", url, null))
        assertEquals(MediaKind.Movie, classify("Frame 16x9", url, null))
    }

    @Test
    fun `parser reads durations and ignores live markers`() {
        val library = library(
            """
            #EXTINF:-1,Live
            https://a.test/1
            #EXTINF:0,Also live
            https://a.test/2
            #EXTINF:634.5 group-title="Films",Film
            https://a.test/3.m3u8
            """.trimIndent(),
        )

        assertEquals(listOf("Live", "Also live"), library.live.map { it.name })
        assertEquals(634, library.movies.single().durationSeconds)
    }

    @Test
    fun `marking an entry as a movie does not change its id`() {
        val before = M3uParser().parse("#EXTINF:-1,Big Buck Bunny\nhttps://a.test/3.m3u8".reader(), "demo").channels.single()
        val after = M3uParser().parse("#EXTINF:634,Big Buck Bunny\nhttps://a.test/3.m3u8".reader(), "demo").channels.single()

        assertEquals(before.id, after.id)
        // Frozen value: installed apps have favourites stored under ids built this way.
        assertEquals("demo-47e00b49b8aaa330", after.id)
    }

    @Test
    fun `episodes are grouped by series and season in order`() {
        val library = library(
            """
            #EXTINF:-1 group-title="Drama",The Tide S02E01
            https://a.test/21.mp4
            #EXTINF:-1 group-title="Drama",The Tide S01E10
            https://a.test/110.mp4
            #EXTINF:-1 group-title="Drama",THE TIDE S01E02
            https://a.test/12.mp4
            #EXTINF:-1,Harbour 1x01
            https://a.test/h.mp4
            """.trimIndent(),
        )

        assertEquals(listOf("The Tide", "Harbour"), library.series.map { it.title })
        val tide = library.series.first()
        assertEquals(listOf(1, 2), tide.seasons.map { it.number })
        assertEquals(listOf("THE TIDE S01E02", "The Tide S01E10"), tide.seasons.first().episodes.map { it.name })
        assertEquals("Drama", tide.category)
        assertEquals(tide, library.find(tide.id))
        assertTrue(library.movies.isEmpty() && library.live.isEmpty())
    }

    @Test
    fun `numbers follow display order and skip on demand entries`() {
        val library = library(
            """
            #EXTINF:-1 group-title="News",A
            https://a.test/a
            #EXTINF:-1,Film
            https://a.test/film.mp4
            #EXTINF:-1 group-title="Music",B
            https://a.test/b
            #EXTINF:-1 group-title="News",C
            https://a.test/c
            """.trimIndent(),
        )

        assertEquals(listOf("A" to 1, "C" to 2, "B" to 3), library.live.map { it.name to it.number })
        assertEquals(0, library.movies.single().number)
    }

    @Test
    fun `ten thousand entries stay complete, unique and searchable`() {
        val playlist = buildString {
            repeat(10_000) { index ->
                val category = "Category ${index % 40}"
                when (index % 10) {
                    0 -> append("#EXTINF:5400 group-title=\"$category\",Film $index\nhttps://a.test/$index.m3u8\n")
                    1 -> append("#EXTINF:-1,Show ${index % 7} S01E${index % 1000}\nhttps://a.test/$index.mp4\n")
                    else -> append("#EXTINF:-1 group-title=\"$category\",Canal Ñandú $index\nhttps://a.test/$index\n")
                }
            }
        }
        val library = library(playlist)

        assertEquals(8_000, library.live.size)
        assertEquals(1_000, library.movies.size)
        assertEquals(1_000, library.series.sumOf { it.episodeCount })
        assertEquals((1..8_000).toList(), library.live.map { it.number })
        val index = SearchIndex(library)
        assertEquals(listOf("Canal Ñandú 9998"), index.search("nandu 9998").live.map { it.name })
        assertEquals(60, index.search("canal").live.size)
        assertEquals("Film 9990", index.search("film 9990").movies.single().name)
    }

    @Test
    fun `resume keeps the latest first and one entry per title`() {
        val points = emptyList<ResumePoint>()
            .withProgress(ResumePoint("a", 60_000, 600_000))
            .withProgress(ResumePoint("b", 60_000, 600_000))
            .withProgress(ResumePoint("a", 90_000, 600_000))

        assertEquals(listOf("a", "b"), points.map { it.channelId })
        assertEquals(90_000, points.first().positionMillis)
    }

    @Test
    fun `resume is dropped near the start, near the end and without a duration`() {
        val saved = listOf(ResumePoint("a", 60_000, 600_000))

        assertTrue(saved.withProgress(ResumePoint("a", 590_000, 600_000)).isEmpty())
        assertTrue(saved.withProgress(ResumePoint("a", 2_000, 600_000)).isEmpty())
        assertTrue(saved.withProgress(ResumePoint("a", 60_000, 0)).isEmpty())
    }

    @Test
    fun `resume list is bounded`() {
        val points = (1..200).fold(emptyList<ResumePoint>()) { list, id ->
            list.withProgress(ResumePoint("$id", 60_000, 600_000))
        }

        assertEquals(50, points.size)
        assertEquals("200", points.first().channelId)
    }

    @Test
    fun `unknown ids are simply absent`() {
        val library = library("#EXTINF:-1,One\nhttps://a.test/1")

        assertNotNull(library.channel(library.live.single().id))
        assertNull(library.find("gone"))
    }

    private val pinning = library(
        listOf("Big", "Big", "Big", "Tiny", "Mid", "Mid", "Large", "Large", "Large", "Large")
            .mapIndexed { index, group -> "#EXTINF:-1 group-title=\"$group\",C$index\nhttps://a.test/$index" }
            .joinToString("\n", postfix = "\n#EXTINF:-1,Loose\nhttps://a.test/loose"),
    )

    @Test
    fun `the largest named groups are pinned until the viewer chooses`() {
        assertEquals(listOf("Large", "Big", "Mid"), pinning.pinnedGroups(null).map { it.name })
        assertTrue(pinning.pinnedGroups(emptyList()).isEmpty())
        assertEquals(listOf("Tiny"), pinning.pinnedGroups(listOf("gone", "tiny")).map { it.name })
    }

    @Test
    fun `pinning a fourth category replaces the oldest`() {
        assertEquals(listOf("b", "c", "d"), listOf("a", "b", "c").togglePinned("d"))
        assertEquals(listOf("a", "c"), listOf("a", "b", "c").togglePinned("b"))
    }

    @Test
    fun `startup prefers the last channel, then live, then anything playable`() {
        val last = pinning.live[4]
        assertEquals(last, pinning.startChannel(last.id))
        assertEquals(pinning.live.first(), pinning.startChannel("gone"))
        assertEquals("Film", library("#EXTINF:60,Film\nhttps://a.test/f").startChannel(null)?.name)
        assertEquals("A S01E01", library("#EXTINF:60,A S01E01\nhttps://a.test/f").startChannel(null)?.name)
        assertNull(library("").startChannel(null))
    }
}
