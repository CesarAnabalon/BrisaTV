package com.brisatv.core.domain

import java.util.Locale

/**
 * Everything the enabled sources offer, indexed once for browsing. With [hideUnavailable], entries that cannot be
 * played are left out, but they still count for channel numbers so that these do not change with the filter.
 */
class Library(
    channels: List<Channel>,
    hideUnavailable: Boolean = false,
    locale: Locale = Locale.getDefault(),
) {
    /** In display order, which channel numbers follow. */
    val live: List<Channel>

    /** What zapping goes through. */
    val playableLive: List<Channel>
    val movies: List<Channel>
    val series: List<Series>

    init {
        val visible = { channel: Channel -> !hideUnavailable || channel.isPlayable }
        live = channels.filter { it.isLive }.inDisplayOrder()
            .mapIndexed { index, channel -> channel.copy(number = index + 1) }
            .filter(visible)
        playableLive = if (live.all { it.isPlayable }) live else live.filter { it.isPlayable }
        movies = channels.filter { it.kind == MediaKind.Movie && visible(it) }
        series = channels.filter(visible).toSeries()
    }

    val categories: List<Group<Channel>> = live.groupByCategory()
    val collections: List<Group<Channel>> = live.groupByCollection()
    val countries: List<Group<Channel>> = live.groupByCountry(locale)

    private val groupsByKey = (categories + collections + countries).associateBy { it.key }
    private val itemsById: Map<String, LibraryItem> = HashMap<String, LibraryItem>().also { items ->
        live.associateByTo(items) { it.id }
        movies.associateByTo(items) { it.id }
        series.forEach { show ->
            items[show.id] = show
            show.seasons.forEach { season -> season.episodes.associateByTo(items) { it.id } }
        }
    }

    /** Built on first use, away from the main thread. */
    val searchIndex: SearchIndex by lazy { SearchIndex(this) }

    val isEmpty get() = itemsById.isEmpty()

    fun groups(facet: Facet): List<Group<Channel>> = when (facet) {
        Facet.COLLECTION -> collections
        Facet.CATEGORY -> categories
        Facet.COUNTRY -> countries
    }

    fun group(key: String): Group<Channel>? = groupsByKey[key]

    fun find(id: String): LibraryItem? = itemsById[id]

    fun channel(id: String): Channel? = itemsById[id] as? Channel

    /**
     * Channels of the same category stay together, uncategorised ones follow, and playlists that sort their
     * channels into collections and countries come last in the order they chose.
     */
    private fun List<Channel>.inDisplayOrder(): List<Channel> {
        val (curated, plain) = partition { it.country != null || it.collections.isNotEmpty() }
        val blocks = plain.groupBy { it.category?.lowercase() }
        return blocks.filterKeys { it != null }.values.flatten() + blocks[null].orEmpty() + curated
    }

    private fun List<Channel>.toSeries(): List<Series> =
        mapNotNull { channel -> (channel.kind as? MediaKind.Episode)?.let { channel to it } }
            .groupBy { (channel, episode) -> channel.sourceId to episode.series.folded() }
            .map { (key, entries) ->
                Series(
                    id = "${key.first}-${stableId("series", key.second)}",
                    title = entries.first().second.series,
                    seasons = entries.groupBy { it.second.season }.toSortedMap().map { (season, inSeason) ->
                        Season(season, inSeason.sortedBy { it.second.number }.map { it.first })
                    },
                    categories = entries.map { it.first.categories }.firstOrNull { it.isNotEmpty() }.orEmpty(),
                    artworkUrl = entries.firstNotNullOfOrNull { it.first.logoUrl },
                )
            }
}
