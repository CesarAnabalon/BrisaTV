package com.brisatv.core.domain

import java.text.Normalizer

/** Anything that can be shown on a card: a playable [Channel] or a [Series]. */
sealed interface LibraryItem {
    val id: String
    val title: String
    val categories: List<String>
    val artworkUrl: String?

    /** The main category, for places with room for one. */
    val category: String? get() = categories.firstOrNull()
}

/** One playlist entry: a live channel, a movie or an episode, depending on [kind]. */
data class Channel(
    override val id: String,
    val sourceId: String,
    val name: String,
    val streamUrl: String,
    val logoUrl: String? = null,
    override val categories: List<String> = emptyList(),
    /** ISO 3166 code, only for playlists that say where their channels are from. */
    val country: String? = null,
    val collections: List<String> = emptyList(),
    val epgId: String? = null,
    val kind: MediaKind = MediaKind.Live,
    val durationSeconds: Int? = null,
    /** Position in the live line-up, starting at 1; zero for on-demand entries. */
    val number: Int = 0,
) : LibraryItem {
    override val title get() = name
    override val artworkUrl get() = logoUrl
    val isLive get() = kind == MediaKind.Live

    /** Streams in other protocols are listed but never played. */
    val isPlayable get() = isWebUrl(streamUrl)
}

data class Season(val number: Int, val episodes: List<Channel>)

data class Series(
    override val id: String,
    override val title: String,
    val seasons: List<Season>,
    override val categories: List<String> = emptyList(),
    override val artworkUrl: String? = null,
) : LibraryItem {
    val episodeCount get() = seasons.sumOf { it.episodes.size }
}

/** The channel [offset] positions away, wrapping around; null when [channelId] is not in the list. */
fun List<Channel>.neighbour(channelId: String, offset: Int): Channel? {
    val index = indexOfFirst { it.id == channelId }
    return if (index < 0) null else this[(index + offset).mod(size)]
}

/** Finds a channel by [number] in a list ordered by it. */
fun List<Channel>.numbered(number: Int): Channel? =
    binarySearch { it.number.compareTo(number) }.let { index -> if (index < 0) null else this[index] }

private val combiningMarks = Regex("\\p{Mn}+")

/** Lower case without accents, for comparisons. */
internal fun String.folded(): String =
    if (all { it.code < 128 }) {
        lowercase()
    } else {
        Normalizer.normalize(this, Normalizer.Form.NFD).replace(combiningMarks, "").lowercase()
    }
