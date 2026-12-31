package com.brisatv.core.domain

sealed interface MediaKind {
    data object Live : MediaKind

    data object Movie : MediaKind

    data class Episode(val series: String, val season: Int, val number: Int, val title: String?) : MediaKind
}

private val videoExtensions = setOf("mp4", "m4v", "mkv", "avi", "mov", "webm", "wmv", "flv", "mpg", "mpeg")
private val episodeMarker =
    Regex("\\bS(\\d{1,2})[ ._-]?E(\\d{1,3})\\b|\\b(\\d{1,2})x(\\d{2,3})\\b", RegexOption.IGNORE_CASE)
private const val SEPARATORS = " -–—|:._[]()"

/**
 * Conservative on purpose: without a positive duration or a video-file URL an entry stays live, because a
 * channel filed under movies is harder to find than a movie filed under channels.
 */
fun classify(name: String, url: String, durationSeconds: Int?): MediaKind {
    val path = pathOf(url)
    val onDemand = (durationSeconds ?: 0) > 0 || path.substringAfterLast('.', "").lowercase() in videoExtensions
    if (!onDemand) return MediaKind.Live

    val marker = episodeMarker.find(name) ?: return MediaKind.Movie
    val series = name.substring(0, marker.range.first).trim { it in SEPARATORS }
    if (series.isEmpty()) return MediaKind.Movie
    val (season, number) = marker.groupValues.drop(1).filter(String::isNotEmpty).map(String::toInt)
    val title = name.substring(marker.range.last + 1).trim { it in SEPARATORS }
    return MediaKind.Episode(series, season, number, title.ifEmpty { null })
}

private val streamExtensions = videoExtensions + setOf("m3u8", "mpd", "ism", "ts", "aac", "mp3")

/** Whether the address says nothing about the format, in which case an unreadable stream may still be HLS. */
fun hasUnknownFormat(url: String): Boolean =
    pathOf(url).substringAfterLast('/').substringAfterLast('.', "").lowercase() !in streamExtensions

private fun pathOf(url: String) = url.substringBefore('?').substringBefore('#')
