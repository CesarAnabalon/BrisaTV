package com.brisatv.core

import com.brisatv.core.domain.Facet
import com.brisatv.core.domain.Library
import com.brisatv.core.domain.hasUnknownFormat
import com.brisatv.core.domain.neighbour
import com.brisatv.core.domain.numbered
import com.brisatv.core.domain.pinnedGroups
import com.brisatv.core.domain.startChannel
import com.brisatv.core.parser.M3uParser
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FacetTest {
    private val spanish = Locale.forLanguageTag("es")

    private fun entry(name: String, groups: String, tvgId: String = "", url: String = "https://a.test/${name.hashCode()}") =
        "#EXTINF:-1 tvg-id=\"$tvgId\" group-title=\"$groups\",$name\n$url\n"

    private fun library(vararg entries: String, hide: Boolean = false) =
        Library(M3uParser().parse(entries.joinToString("").reader(), "s").channels, hide, spanish)

    private val curated = library(
        entry("One", "Catalogo - Marea Original;Catalogo - Chile;País - Chile;Categoría - Nacionales;Categoría - Pais - Chile", "One.cl"),
        entry("Two", " Categoría - Noticias ;País - Sweden; ;Categoría - Pais - Suecia;Categoría - noticias;", "Two.se@SD"),
        entry("Three", "País - United Kingdom;Categoría - Noticias;Categoría - Cultura", "Three.uk"),
        entry("Four", "Catalogo - Español;País - España;Categoría - Cultura", "Four"),
        entry("Five", "Categoría - Pais - Romania;Categoría - Cultura"),
    )

    @Test
    fun `groups become categories, countries and collections`() {
        assertEquals(listOf("Marea Original", "Chile", "Español"), curated.groups(Facet.COLLECTION).map { it.name })
        assertEquals(listOf("Nacionales", "Noticias", "Cultura"), curated.groups(Facet.CATEGORY).map { it.name })
        assertEquals(
            listOf("Chile", "España", "Reino Unido", "Rumanía", "Suecia"),
            curated.groups(Facet.COUNTRY).map { it.name },
        )
        assertEquals(listOf("CL", "SE", "GB", "ES", "RO"), curated.live.map { it.country })
    }

    @Test
    fun `a channel in several groups is counted once everywhere else`() {
        assertEquals(listOf("One", "Two", "Three", "Four", "Five"), curated.live.map { it.name })
        assertEquals(listOf("Three", "Four", "Five"), curated.group("cultura")!!.items.map { it.name })
        assertEquals(1, curated.searchIndex.search("three").live.size)
        assertEquals("Four", curated.playableLive.neighbour(curated.live[2].id, 1)?.name)
    }

    @Test
    fun `plain playlists have no countries, whatever their ids end in`() {
        val plain = library(entry("One", "News; Sports;news", "one.tv"), entry("Two", "Sports", "two.cl"), entry("Three", ""))

        assertEquals(listOf("News", "Sports", null), plain.categories.map { it.name })
        assertEquals(listOf("One", "Two"), plain.group("sports")!!.items.map { it.name })
        assertTrue(plain.countries.isEmpty() && plain.collections.isEmpty())
    }

    @Test
    fun `pins resolve for every facet and for whole group titles stored by older versions`() {
        fun names(vararg keys: String) = curated.pinnedGroups(keys.toList()).map { it.name }

        assertEquals(listOf("Suecia", "Español", "Cultura"), names("country:se", "collection:español", "cultura"))
        assertEquals(listOf("Noticias"), names("país - united kingdom;categoría - noticias", "gone"))
        assertEquals(listOf("Marea Original", "Chile", "Español"), curated.pinnedGroups(null).map { it.name })
    }

    @Test
    fun `search covers groups and countries and ranks titles first`() {
        val library = library(
            entry("Diario", "País - Chile;Categoría - Costa"),
            entry("La Costa", "País - Chile;Categoría - Noticias"),
            entry("Costa Norte", "País - Chile;Categoría - Noticias"),
        )

        assertEquals(listOf("Costa Norte", "La Costa", "Diario"), library.searchIndex.search("costa").live.map { it.name })
        assertEquals(3, library.searchIndex.search("chile").live.size)
        assertEquals(listOf("Chile"), library.searchIndex.search("chil").groups.map { it.name })
    }

    @Test(expected = IllegalStateException::class)
    fun `a search can be cancelled`() {
        curated.searchIndex.search("one") { error("cancelled") }
    }

    @Test
    fun `unsupported channels keep their number but are never tuned`() {
        val entries = arrayOf(
            entry("Plain", "News", url = "rtmp://a.test/1"),
            entry("Safe", "News"),
            entry("Plain2", "News", url = "rtmp://a.test/2"),
            entry("Safe2", "News"),
        )
        val all = library(*entries)
        val hidden = library(*entries, hide = true)

        assertEquals(4, all.live.size)
        assertEquals(listOf("Safe" to 2, "Safe2" to 4), hidden.live.map { it.name to it.number })
        assertEquals(hidden.live.map { it.id }, all.playableLive.map { it.id })
        assertEquals("Safe", all.startChannel(all.live.first().id)?.name)
        assertEquals("Safe2", all.playableLive.numbered(4)?.name)
        assertNull(all.playableLive.numbered(3))
    }

    @Test
    fun `other protocols are listed with their status`() {
        val text = entry("A", "x", url = "rtmp://a.test/1") + entry("B", "x", url = "srt://a.test:1") + entry("C", "x") + "notes\n"
        val channels = M3uParser().parse(text.reader(), "s").channels

        assertEquals(listOf("A", "B", "C"), channels.map { it.name })
        assertEquals(listOf(false, false, true), channels.map { it.isPlayable })
        assertEquals(listOf("C"), Library(channels).playableLive.map { it.name })
    }

    @Test
    fun `only addresses without a telling extension may be retried as HLS`() {
        listOf("https://a.test/live", "https://a.test/play.php?u=x.m3u8", "https://a.test:8443/", "https://a.test/v1.2/live")
            .forEach { assertTrue(it, hasUnknownFormat(it)) }
        listOf("https://a.test/a.m3u8?t=1", "https://a.test/a.MPD", "https://a.test/a.mp4", "https://a.test/a.ts")
            .forEach { assertFalse(it, hasUnknownFormat(it)) }
    }
}
