package com.brisatv.core

import com.brisatv.core.domain.Channel
import com.brisatv.core.domain.GuideCell
import com.brisatv.core.domain.Library
import com.brisatv.core.domain.NowNext
import com.brisatv.core.domain.Programme
import com.brisatv.core.domain.SearchIndex
import com.brisatv.core.domain.groupByCategory
import com.brisatv.core.domain.guideCells
import com.brisatv.core.domain.neighbour
import com.brisatv.core.domain.nowNext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogRulesTest {
    private fun channel(name: String, category: String? = null) =
        Channel(id = name, sourceId = "s", name = name, streamUrl = "https://a.test/$name", categories = listOfNotNull(category))

    @Test
    fun `groups keep playlist order, merge case variants and end with uncategorised`() {
        val groups = listOf(
            channel("a"),
            channel("b", "Sports"),
            channel("c", "News"),
            channel("d", "SPORTS"),
        ).groupByCategory()

        assertEquals(listOf("Sports", "News", null), groups.map { it.name })
        assertEquals(listOf("b", "d"), groups.first().items.map { it.name })
    }

    @Test
    fun `search ignores case, accents and word order across name and category`() {
        val index = SearchIndex(Library(listOf(channel("Televisión Uno", "Películas"), channel("Radio", "Music"))))

        assertEquals(listOf("Televisión Uno"), index.search("peliculas TELEVISION").live.map { it.name })
        assertTrue(index.search("uno music").isEmpty)
        assertTrue(index.search("  ").isEmpty)
    }

    @Test
    fun `zapping wraps around and ignores unknown channels`() {
        val channels = listOf(channel("a"), channel("b"), channel("c"))

        assertEquals("a", channels.neighbour("c", 1)?.name)
        assertEquals("c", channels.neighbour("a", -1)?.name)
        assertNull(channels.neighbour("gone", 1))
        assertNull(emptyList<Channel>().neighbour("a", 1))
    }

    private fun programme(title: String, start: Long, end: Long? = null) = Programme("one", title, start, end)

    @Test
    fun `now and next change exactly at the boundary`() {
        val a = programme("A", 0, 100)
        val b = programme("B", 100, 200)

        assertEquals(NowNext(a, b), listOf(b, a).nowNext(99))
        assertEquals(NowNext(b, null), listOf(b, a).nowNext(100))
        assertEquals(NowNext(null, null), listOf(b, a).nowNext(200))
    }

    @Test
    fun `a gap has no current programme but still has a next one`() {
        val later = programme("Later", 200, 300)

        assertEquals(NowNext(null, later), listOf(programme("Early", 0, 100), later).nowNext(150))
    }

    @Test
    fun `an open ended programme runs until the next one starts`() {
        val open = programme("Open", 0)
        val next = programme("Next", 100, 200)

        assertEquals(open, listOf(open, next).nowNext(50).now)
        assertEquals(next, listOf(open, next).nowNext(100).now)
        assertNull(listOf(open, next).nowNext(250).now)
    }

    @Test
    fun `a long programme is current again after a nested one ends`() {
        val long = programme("Long", 0, 300)

        assertEquals(long, listOf(long, programme("Nested", 100, 150)).nowNext(200).now)
    }

    @Test
    fun `no programmes means nothing now or next`() {
        assertEquals(NowNext(), emptyList<Programme>().nowNext(0))
    }

    @Test
    fun `progress follows the clock and needs a known end`() {
        assertEquals(0.25f, NowNext(programme("A", 0, 400)).progress(100))
        assertEquals(0.5f, NowNext(programme("Open", 0), programme("Next", 200)).progress(100))
        assertNull(NowNext(programme("Open", 0)).progress(100))
        assertNull(NowNext(null, programme("Next", 200)).progress(100))
    }

    @Test
    fun `guide cells cover the window without gaps or overlaps`() {
        val before = programme("Before", 0, 50)
        val running = programme("Running", 80, 150)
        val overlapping = programme("Overlapping", 140, 200)
        val open = programme("Open", 250)

        assertEquals(
            listOf(
                GuideCell(100, 140, running),
                GuideCell(140, 200, overlapping),
                GuideCell(200, 250, null),
                GuideCell(250, 400, open),
            ),
            listOf(open, overlapping, before, running).guideCells(100, 400),
        )
        assertEquals(listOf(GuideCell(100, 400, null)), emptyList<Programme>().guideCells(100, 400))
    }
}
