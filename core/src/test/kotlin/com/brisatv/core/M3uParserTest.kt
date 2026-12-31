package com.brisatv.core

import com.brisatv.core.domain.Channel
import com.brisatv.core.parser.M3uParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class M3uParserTest {
    private fun parse(text: String, sourceId: String = "src"): List<Channel> =
        M3uParser().parse(text.reader(), sourceId).channels

    @Test
    fun `reads extended attributes`() {
        val channel = parse(
            """
            #EXTM3U
            #EXTINF:-1 tvg-id="one.tv" tvg-name="One" tvg-logo="https://a.test/l.png" group-title="News",Channel One
            https://a.test/one.m3u8
            """.trimIndent(),
        ).single()

        assertEquals("Channel One", channel.name)
        assertEquals("https://a.test/one.m3u8", channel.streamUrl)
        assertEquals("https://a.test/l.png", channel.logoUrl)
        assertEquals("News", channel.category)
        assertEquals("one.tv", channel.epgId)
        assertEquals("src", channel.sourceId)
    }

    @Test
    fun `commas inside quoted attributes and names are kept`() {
        val channel = parse("#EXTINF:-1 group-title=\"News, Weather\",Local, Live\nhttps://a.test/1").single()

        assertEquals("News, Weather", channel.category)
        assertEquals("Local, Live", channel.name)
    }

    @Test
    fun `unbalanced quotes still yield a name`() {
        assertEquals("One", parse("#EXTINF:-1 group-title=\"News,One\nhttps://a.test/1").single().name)
    }

    @Test
    fun `accepts byte order mark and CRLF`() {
        val channel = parse("\uFEFF#EXTM3U\r\n#EXTINF:-1,One\r\nhttps://a.test/1\r\n").single()

        assertEquals("One", channel.name)
        assertEquals("https://a.test/1", channel.streamUrl)
    }

    @Test
    fun `byte order mark directly before EXTINF is ignored`() {
        assertEquals("One", parse("\uFEFF#EXTINF:-1,One\nhttps://a.test/1").single().name)
    }

    @Test
    fun `url without EXTINF is named after its path`() {
        val channel = parse("https://a.test/live/one.m3u8?token=x").single()

        assertEquals("one.m3u8", channel.name)
        assertNull(channel.category)
    }

    @Test
    fun `empty display name falls back to tvg-name`() {
        assertEquals("One", parse("#EXTINF:-1 tvg-name=\"One\",\nhttps://a.test/1").single().name)
    }

    @Test
    fun `EXTGRP supplies the category`() {
        assertEquals("Films", parse("#EXTINF:-1,One\n#EXTGRP:Films\nhttps://a.test/1").single().category)
    }

    @Test
    fun `every described entry is listed, only web ones play and none leaks its metadata`() {
        val channels = parse(
            """
            #EXTINF:-1,File
            file:///etc/passwd
            #EXTINF:-1,Script
            javascript:alert(1)
            #EXTINF:-1,Relative
            segment.ts
            http://a.test/plain
            HTTPS://a.test/upper
            #EXTINF:-1,Spaces
            https://a.test/a b
            file:///undescribed
            """.trimIndent(),
        )

        assertEquals(listOf("File", "Script", "Relative", "plain", "upper", "Spaces"), channels.map { it.name })
        assertEquals(listOf("plain", "upper"), channels.filter { it.isPlayable }.map { it.name })
    }

    @Test
    fun `entries that cannot be played do not change the ids of the others`() {
        val web = "#EXTINF:-1 tvg-id=\"one\",One\nhttps://a.test/1\n"
        val other = "#EXTINF:-1 tvg-id=\"one\",One\nrtmp://a.test/1\n"
        val both = parse(other + web)

        assertEquals(parse(web).single().id, both.last().id)
        assertEquals(2, both.map { it.id }.toSet().size)
    }

    @Test
    fun `non web logos are dropped`() {
        assertNull(parse("#EXTINF:-1 tvg-logo=\"file:///x.png\",One\nhttps://a.test/1").single().logoUrl)
    }

    @Test
    fun `a web page is not a playlist`() {
        assertTrue(parse("<!DOCTYPE html>\n<html><body>Not found</body></html>").isEmpty())
    }

    @Test
    fun `ids survive reordering, regrouping and a rotated url`() {
        val before = parse("#EXTINF:-1,One\nhttps://a.test/1?t=a\n#EXTINF:-1,Two\nhttps://a.test/2")
        val after = parse("#EXTINF:-1,Two\nhttps://a.test/2\n#EXTINF:-1 group-title=\"X\",One\nhttps://a.test/1?t=b")

        assertEquals(before.associate { it.name to it.id }, after.associate { it.name to it.id })
    }

    @Test
    fun `ids differ across sources`() {
        val playlist = "#EXTINF:-1,One\nhttps://a.test/1"

        assertNotEquals(parse(playlist, "a").single().id, parse(playlist, "b").single().id)
    }

    @Test
    fun `variants sharing name and tvg-id get distinct ids regardless of order`() {
        val hd = "#EXTINF:-1 tvg-id=\"one\",One\nhttps://a.test/hd\n"
        val sd = "#EXTINF:-1 tvg-id=\"one\",One\nhttps://a.test/sd\n"
        val forward = parse(hd + sd).associate { it.streamUrl to it.id }

        assertEquals(2, forward.values.toSet().size)
        assertEquals(forward, parse(sd + hd).associate { it.streamUrl to it.id })
    }

    @Test
    fun `exact duplicates are collapsed so ids stay unique`() {
        assertEquals(1, parse("#EXTINF:-1,One\nhttps://a.test/1\n".repeat(2)).size)
    }
}
