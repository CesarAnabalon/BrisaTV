package com.brisatv.core.parser

import com.brisatv.core.domain.Programme
import java.io.InputStream
import java.io.StringReader
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.TimeZone
import javax.xml.XMLConstants
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import org.xml.sax.helpers.DefaultHandler

/** Streaming XMLTV parser. SAX is used because it exists on both the JVM and Android. */
class XmltvParser {
    fun parse(input: InputStream, accept: (Programme) -> Boolean = { true }): List<Programme> {
        val handler = Handler(accept)
        secureFactory().newSAXParser().parse(input, handler)
        return handler.programmes
    }

    /**
     * XMLTV files normally carry a DOCTYPE, so it is tolerated but never resolved. Android's parser rejects
     * unknown features; there [Handler.resolveEntity] is what blocks external entities.
     */
    private fun secureFactory() = SAXParserFactory.newInstance().apply {
        listOf(
            XMLConstants.FEATURE_SECURE_PROCESSING to true,
            "http://xml.org/sax/features/external-general-entities" to false,
            "http://xml.org/sax/features/external-parameter-entities" to false,
            "http://apache.org/xml/features/nonvalidating/load-external-dtd" to false,
        ).forEach { (feature, enabled) -> 
            try {
                setFeature(feature, enabled)
            } catch (_: SAXException) {
                // Not supported by this parser.
            }
        }
    }

    private class Handler(private val accept: (Programme) -> Boolean) : DefaultHandler() {
        val programmes = mutableListOf<Programme>()

        private var epgId: String? = null
        private var start: Long? = null
        private var end: Long? = null
        private var title: String? = null
        private var description: String? = null
        private var text: StringBuilder? = null
        private var totalChars = 0L

        override fun resolveEntity(publicId: String?, systemId: String?) = InputSource(StringReader(""))

        override fun startElement(uri: String?, localName: String?, qName: String?, attributes: Attributes) {
            when (elementName(localName, qName)) {
                "programme" -> {
                    epgId = attributes.getValue("channel")?.trim()
                    start = attributes.getValue("start")?.let(::parseXmltvTime)
                    end = attributes.getValue("stop")?.let(::parseXmltvTime)
                    title = null
                    description = null
                }
                "title", "desc" -> text = StringBuilder()
            }
        }

        override fun characters(chars: CharArray, offset: Int, length: Int) {
            // Bounds internal entity expansion on parsers without their own limit.
            totalChars += length
            if (totalChars > MAX_TOTAL_CHARS) throw SAXException("Guide is too large")
            text?.let { if (it.length < MAX_TEXT_CHARS) it.append(chars, offset, length) }
        }

        override fun endElement(uri: String?, localName: String?, qName: String?) {
            when (elementName(localName, qName)) {
                "title" -> title = title ?: takeText()
                "desc" -> description = description ?: takeText()
                "programme" -> finishProgramme()
            }
        }

        private fun takeText() = text?.toString()?.trim()?.ifEmpty { null }.also { text = null }

        private fun finishProgramme() {
            val programme = Programme(
                epgId = epgId?.ifEmpty { null } ?: return,
                title = title ?: return,
                startMillis = start ?: return,
                endMillis = end?.takeIf { it > start!! },
                description = description,
            )
            if (accept(programme)) programmes += programme
        }

        private fun elementName(localName: String?, qName: String?) =
            if (qName.isNullOrEmpty()) localName else qName
    }

    private companion object {
        const val MAX_TOTAL_CHARS = 200_000_000L
        const val MAX_TEXT_CHARS = 4_000
    }
}

private val xmltvTime = Regex("(\\d{8})(\\d{2})?(\\d{2})?(\\d{2})?\\s*(?:([+-])(\\d{2}):?(\\d{2})|UTC|GMT|Z)?")

/** Parses `YYYYMMDD[hh[mm[ss]]] [+hhmm]`; no offset means UTC. Ambiguous zone names such as BST yield null. */
internal fun parseXmltvTime(value: String): Long? {
    val groups = xmltvTime.matchEntire(value.trim())?.groupValues ?: return null
    val date = groups[1]
    fun part(index: Int) = groups[index].ifEmpty { "0" }.toInt()

    val calendar = GregorianCalendar(TimeZone.getTimeZone("UTC")).apply {
        isLenient = false
        clear()
        set(Calendar.YEAR, date.substring(0, 4).toInt())
        set(Calendar.MONTH, date.substring(4, 6).toInt() - 1)
        set(Calendar.DAY_OF_MONTH, date.substring(6, 8).toInt())
        set(Calendar.HOUR_OF_DAY, part(2))
        set(Calendar.MINUTE, part(3))
        set(Calendar.SECOND, part(4))
    }
    val local = runCatching { calendar.timeInMillis }.getOrNull() ?: return null
    val offset = (part(6) * 60 + part(7)) * 60_000L
    return if (groups[5] == "-") local + offset else local - offset
}
