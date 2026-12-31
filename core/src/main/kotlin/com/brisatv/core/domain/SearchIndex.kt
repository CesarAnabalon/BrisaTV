package com.brisatv.core.domain

data class SearchResults(
    val live: List<Channel> = emptyList(),
    val movies: List<Channel> = emptyList(),
    val series: List<Series> = emptyList(),
    val groups: List<Group<Channel>> = emptyList(),
) {
    val isEmpty get() = live.isEmpty() && movies.isEmpty() && series.isEmpty() && groups.isEmpty()
}

/** Folds every name once, so that each keystroke only compares strings. */
class SearchIndex(library: Library) {
    private class Entry<T>(val item: T, val title: String, val text: String)

    private val countryNames = library.countries.associate { it.key.substringAfter(':') to it.name.orEmpty() }
    private val live = library.live.indexed()
    private val movies = library.movies.indexed()
    private val series = library.series.indexed()
    private val groups = Facet.entries.flatMap(library::groups).filter { it.name != null }.map {
        val name = it.name!!.folded()
        Entry(it, name, name)
    }

    /**
     * Every word must appear in the title, a category, a collection or the country, ignoring case and accents.
     * Titles that start with the query come first, then those that contain it. A blank query finds nothing.
     *
     * [checkCancelled] is called regularly, so that a search nobody waits for any more can stop.
     */
    fun search(query: String, limit: Int = LIMIT, checkCancelled: () -> Unit = {}): SearchResults {
        val phrase = query.folded().trim()
        val words = phrase.split(' ').filter(String::isNotEmpty)
        if (words.isEmpty()) return SearchResults()
        return SearchResults(
            live.matching(phrase, words, limit, checkCancelled),
            movies.matching(phrase, words, limit, checkCancelled),
            series.matching(phrase, words, limit, checkCancelled),
            groups.matching(phrase, words, limit, checkCancelled),
        )
    }

    private fun <T : LibraryItem> List<T>.indexed(): List<Entry<T>> {
        // Channels share a few hundred combinations of groups, which are folded only once.
        val labels = HashMap<List<String>, String>()
        return map { item ->
            val channel = item as? Channel
            val names = item.categories + channel?.collections.orEmpty() +
                listOfNotNull(channel?.country?.let { countryNames[it.lowercase()] })
            val title = item.title.folded()
            Entry(item, title, title + ' ' + labels.getOrPut(names) { names.joinToString(" ").folded() })
        }
    }

    private fun <T> List<Entry<T>>.matching(
        phrase: String,
        words: List<String>,
        limit: Int,
        checkCancelled: () -> Unit,
    ): List<T> {
        val starting = ArrayList<T>()
        val containing = ArrayList<T>()
        val related = ArrayList<T>()
        for (index in indices) {
            if (index % CHECK_EVERY == 0) checkCancelled()
            val entry = this[index]
            if (words.all { it in entry.text }) {
                val tier = when {
                    entry.title.startsWith(phrase) -> starting
                    words.all { it in entry.title } -> containing
                    else -> related
                }
                if (tier.size < limit) tier += entry.item
                if (starting.size == limit) break
            }
        }
        return (starting + containing + related).take(limit)
    }

    companion object {
        const val LIMIT = 60
        private const val CHECK_EVERY = 500
    }
}
