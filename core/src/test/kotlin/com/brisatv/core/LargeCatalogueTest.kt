package com.brisatv.core

import com.brisatv.core.domain.Facet
import com.brisatv.core.domain.Library
import com.brisatv.core.domain.Playlist
import com.brisatv.core.domain.SearchIndex
import com.brisatv.core.parser.M3uParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Correctness at the size of a real catalogue. The time ceilings only catch accidental quadratic work. */
class LargeCatalogueTest {
    private val catalogue = SyntheticCatalogue()

    private fun parse(): Playlist = M3uParser().parse(catalogue.text.reader(), "s")

    @Test
    fun `nothing is lost, repeated or misfiled`() {
        val playlist = parse()
        val library = Library(playlist.channels)
        val hidden = Library(playlist.channels, hideUnavailable = true)

        assertTrue(catalogue.repeated > 0)
        assertEquals(catalogue.live, library.live.size)
        assertEquals(catalogue.movies, library.movies.size)
        assertEquals(catalogue.unsupported, playlist.channels.count { !it.isPlayable })
        assertEquals(catalogue.live - catalogue.unsupported, hidden.live.size)
        assertEquals(library.live.size, library.live.map { it.id }.toSet().size)
        assertEquals((1..library.live.size).toList(), library.live.map { it.number })
        assertEquals(library.live.size, library.countries.sumOf { it.items.size })
        library.live.forEach { assertEquals(it.name.substringBefore(',').substringAfterLast(' '), it.epgId!!.substringBefore('.').drop(1)) }
        for (facet in Facet.entries) {
            library.groups(facet).forEach { group -> assertEquals(group.items.size, group.items.distinctBy { it.id }.size) }
        }
        assertEquals(
            listOf("Costa Uno 1201", "Costa Uno 11201"),
            library.searchIndex.search("costa uno 1201").live.map { it.name },
        )
        assertEquals(library.live.count { it.country == "SE" }, library.group("country:se")!!.items.size)
    }

    @Test
    fun `parsing, indexing, searching and switching facets are quick`() {
        val playlist = parse()
        val library = Library(playlist.channels)
        val index = library.searchIndex

        assertTrue(median("parse") { parse() } < 3_000)
        assertTrue(median("library with facets") { Library(playlist.channels) } < 2_000)
        assertTrue(median("search index") { SearchIndex(library) } < 2_000)
        assertTrue(median("search") { index.search("ñandu noticias") } < 300)
        assertTrue(median("facet switch") { Facet.entries.sumOf { library.groups(it).last().items.size } } < 50)
    }

    private fun median(label: String, block: () -> Any): Double {
        val millis = List(15) {
            val start = System.nanoTime()
            block()
            (System.nanoTime() - start) / 1e6
        }.sorted()[7]
        println("MEDIAN %s: %.2f ms on this computer, %d entries".format(label, millis, catalogue.size))
        return millis
    }
}
