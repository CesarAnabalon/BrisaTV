package com.brisatv.core

import com.brisatv.core.domain.Programme
import com.brisatv.core.parser.XmltvParser
import com.brisatv.core.parser.parseXmltvTime
import java.io.File
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.xml.sax.SAXException

class XmltvParserTest {
    private fun parse(xml: String, accept: (Programme) -> Boolean = { true }) =
        XmltvParser().parse(xml.byteInputStream(), accept)

    private fun millis(instant: String) = Instant.parse(instant).toEpochMilli()

    @Test
    fun `reads programmes from a file with a DOCTYPE`() {
        val programme = parse(
            """
            <?xml version="1.0" encoding="UTF-8"?>
            <!DOCTYPE tv SYSTEM "xmltv.dtd">
            <tv>
              <channel id="one"><display-name>One</display-name></channel>
              <programme start="20260101120000 +0000" stop="20260101130000 +0000" channel="one">
                <title lang="en">News &amp; Weather</title>
                <title lang="es">Noticias</title>
                <desc>Daily update</desc>
              </programme>
            </tv>
            """.trimIndent(),
        ).single()

        assertEquals("one", programme.epgId)
        assertEquals("News & Weather", programme.title)
        assertEquals("Daily update", programme.description)
        assertEquals(millis("2026-01-01T12:00:00Z"), programme.startMillis)
        assertEquals(millis("2026-01-01T13:00:00Z"), programme.endMillis)
    }

    @Test
    fun `external entities are never resolved`() {
        val secret = File.createTempFile("brisatv", ".txt").apply {
            writeText("TOP-SECRET")
            deleteOnExit()
        }
        val xml = """
            <!DOCTYPE tv [<!ENTITY leak SYSTEM "${secret.toURI()}">]>
            <tv><programme start="20260101120000" channel="one"><title>Safe &leak;</title></programme></tv>
        """.trimIndent()

        // Rejecting the document is as acceptable as dropping the entity; leaking it is not.
        val titles = try {
            parse(xml).map { it.title }
        } catch (_: SAXException) {
            emptyList()
        }

        assertFalse(titles.any { "TOP-SECRET" in it })
    }

    @Test
    fun `incomplete programmes are skipped`() {
        val programmes = parse(
            """
            <tv>
              <programme start="20260101120000" channel="one"></programme>
              <programme channel="one"><title>No start</title></programme>
              <programme start="nonsense" channel="one"><title>Bad start</title></programme>
              <programme start="20260101120000"><title>No channel</title></programme>
              <programme start="20260101120000" channel="one"><title>Good</title></programme>
            </tv>
            """.trimIndent(),
        )

        assertEquals(listOf("Good"), programmes.map { it.title })
    }

    @Test
    fun `missing or inverted stop becomes open ended`() {
        val programmes = parse(
            """
            <tv>
              <programme start="20260101120000" channel="one"><title>A</title></programme>
              <programme start="20260101120000" stop="20260101110000" channel="one"><title>B</title></programme>
            </tv>
            """.trimIndent(),
        )

        assertEquals(2, programmes.size)
        assertTrue(programmes.all { it.endMillis == null })
    }

    @Test
    fun `only accepted programmes are returned`() {
        val xml = """
            <tv>
              <programme start="20260101120000" channel="one"><title>A</title></programme>
              <programme start="20260101120000" channel="two"><title>B</title></programme>
            </tv>
        """.trimIndent()

        assertEquals(listOf("B"), parse(xml) { it.epgId == "two" }.map { it.title })
    }

    @Test
    fun `applies time zone offsets`() {
        assertEquals(millis("2026-01-01T12:00:00Z"), parseXmltvTime("20260101090000 -0300"))
        assertEquals(millis("2025-12-31T18:30:00Z"), parseXmltvTime("20260101000000 +0530"))
        assertEquals(millis("2026-01-01T12:00:00Z"), parseXmltvTime("20260101120000"))
        assertEquals(millis("2026-01-01T12:00:00Z"), parseXmltvTime("202601011200 UTC"))
    }

    @Test
    fun `rejects ambiguous or impossible times`() {
        assertNull(parseXmltvTime("20260101120000 BST"))
        assertNull(parseXmltvTime("20261301120000"))
        assertNull(parseXmltvTime(""))
    }
}
