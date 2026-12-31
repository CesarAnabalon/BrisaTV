package com.brisatv.core.parser

import com.brisatv.core.domain.Channel
import com.brisatv.core.domain.GroupTitle
import com.brisatv.core.domain.Playlist
import com.brisatv.core.domain.classify
import com.brisatv.core.domain.isWebUrl
import com.brisatv.core.domain.stableId
import java.io.Reader

/**
 * Lenient, single-pass parser for extended M3U playlists. Described entries are kept even if their address cannot be
 * played; a line without a description has to be an http(s) URL, so that other text is not taken for a playlist.
 * Playlists can have many thousands of entries, so lines are scanned by hand instead of with expressions.
 */
class M3uParser {
    fun parse(input: Reader, sourceId: String): Playlist {
        val entries = LinkedHashSet<Entry>()
        val groupTitles = HashMap<String, GroupTitle>()
        var info: Info? = null
        var group: String? = null

        input.buffered().forEachLine { rawLine ->
            val line = rawLine.removePrefix("\uFEFF").trim()
            when {
                line.isEmpty() -> Unit
                line.startsWith("#EXTINF:", ignoreCase = true) -> info = parseInfo(line)
                line.startsWith("#EXTGRP:", ignoreCase = true) -> group = line.substringAfter(':').trim()
                line.startsWith("#") -> Unit
                else -> {
                    if (info != null || isWebUrl(line)) entries += entry(line, info ?: Info(), group, groupTitles)
                    info = null
                    group = null
                }
            }
        }
        return Playlist(withStableIds(entries, sourceId))
    }

    private fun parseInfo(line: String): Info {
        val start = line.indexOf(':') + 1
        val separator = nameSeparator(line, start)
        val info = Info(name = line.substring(minOf(separator + 1, line.length)).trim())
        info.durationSeconds = parseDuration(line, start, separator)

        // Each attribute is name="value"; an empty name or a missing closing quote is not an attribute.
        var from = start
        while (true) {
            val equals = line.indexOf("=\"", from)
            if (equals < 0 || equals >= separator) break
            var nameStart = equals
            while (nameStart > from && line[nameStart - 1].isAttributeName()) nameStart--
            val end = line.indexOf('"', equals + 2)
            if (nameStart == equals || end < 0 || end >= separator) {
                from = equals + 2
            } else {
                info.set(line, nameStart, equals, line.substring(equals + 2, end).trim())
                from = end + 1
            }
        }
        return info
    }

    private fun Char.isAttributeName() =
        this in 'a'..'z' || this in 'A'..'Z' || this in '0'..'9' || this == '-' || this == '_'

    /** Whole seconds when positive; live entries use -1 or 0. */
    private fun parseDuration(line: String, start: Int, end: Int): Int? {
        var index = start
        while (index < end && line[index].isWhitespace()) index++
        var seconds = 0L
        while (index < end && line[index] in '0'..'9') {
            seconds = minOf(seconds * 10 + (line[index] - '0'), Int.MAX_VALUE.toLong())
            index++
        }
        return seconds.toInt().takeIf { it > 0 }
    }

    /** The first comma outside quotes, or the last comma when the quotes are unbalanced. */
    private fun nameSeparator(line: String, start: Int): Int {
        var quoted = false
        for (index in start until line.length) {
            when (line[index]) {
                '"' -> quoted = !quoted
                ',' -> if (!quoted) return index
            }
        }
        return line.lastIndexOf(',').takeIf { quoted && it >= start } ?: line.length
    }

    private fun entry(url: String, info: Info, group: String?, groupTitles: HashMap<String, GroupTitle>) = Entry(
        name = info.name.ifEmpty { info.tvgName ?: nameFromUrl(url) },
        url = url,
        epgId = info.tvgId,
        logoUrl = info.logo?.takeIf(::isWebUrl),
        // A few hundred different titles repeat across the whole playlist; sharing them saves time and memory.
        groups = (info.groupTitle ?: group.orEmpty()).let { groupTitles.getOrPut(it) { GroupTitle.parse(it) } },
        durationSeconds = info.durationSeconds,
    )

    private fun nameFromUrl(url: String): String {
        val address = url.substringBefore('?').substringBefore('#').trimEnd('/')
        return address.substringAfterLast('/')
    }

    /**
     * Ids ignore position, category and URL, so reordering or a rotated stream URL keeps favourites valid.
     * The URL is only mixed in to tell apart entries that share both name and tvg-id. Entries without a web address
     * always include it and do not count for the others, whose ids were given out before such entries were listed.
     */
    private fun withStableIds(entries: Collection<Entry>, sourceId: String): List<Channel> {
        val occurrences = entries.filter { it.isWeb }.groupingBy { it.identity }.eachCount()
        return entries.map { entry ->
            val (epgId, name) = entry.identity
            val hash = if (entry.isWeb && occurrences[entry.identity] == 1) {
                stableId(epgId, name)
            } else {
                stableId(epgId, name, entry.url)
            }
            Channel(
                id = "$sourceId-$hash",
                sourceId = sourceId,
                name = entry.name,
                streamUrl = entry.url,
                logoUrl = entry.logoUrl,
                categories = entry.groups.categories,
                country = entry.groups.country(entry.epgId),
                collections = entry.groups.collections,
                epgId = entry.epgId,
                kind = classify(entry.name, entry.url, entry.durationSeconds),
                durationSeconds = entry.durationSeconds,
            )
        }
    }

    private class Info(val name: String = "") {
        var tvgId: String? = null
        var tvgName: String? = null
        var logo: String? = null
        var groupTitle: String? = null
        var durationSeconds: Int? = null

        fun set(line: String, start: Int, end: Int, value: String) {
            fun isNamed(name: String) =
                end - start == name.length && line.regionMatches(start, name, 0, name.length, ignoreCase = true)

            val text = value.ifEmpty { null }
            when {
                isNamed("tvg-id") -> tvgId = text
                isNamed("tvg-name") -> tvgName = text
                isNamed("tvg-logo") -> logo = text
                isNamed("group-title") -> groupTitle = text
            }
        }
    }

    /** Equal when both name and address are, which makes repeated lines collapse into one entry. */
    private class Entry(
        val name: String,
        val url: String,
        val epgId: String?,
        val logoUrl: String?,
        val groups: GroupTitle,
        val durationSeconds: Int?,
    ) {
        val identity = epgId.orEmpty() to name
        val isWeb = isWebUrl(url)

        override fun equals(other: Any?) = other is Entry && url == other.url && identity == other.identity

        override fun hashCode() = url.hashCode()
    }
}
