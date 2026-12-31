package com.brisatv.core.domain

import java.text.Collator
import java.util.Locale

/** The ways to browse channels, in the order they are offered. */
enum class Facet { COLLECTION, CATEGORY, COUNTRY }

/** Items that share a value of a [facet]. [key] is stable and safe to store; [name] is null for items that have none. */
class Group<out T>(val key: String, val name: String?, val items: List<T>, val facet: Facet = Facet.CATEGORY)

/** What the `group-title` of an entry says about it. */
internal class GroupTitle(
    val categories: List<String>,
    val collections: List<String>,
    /** Country names as written, only when the playlist labels them as such. */
    private val countries: List<String>,
) {
    /** The code at the end of a tvg-id such as `Mega.cl` or `Name.us@SD`, else the one of the country's name. */
    fun country(tvgId: String?): String? {
        if (countries.isEmpty()) return null
        val suffix = tvgId?.substringBefore('@')?.substringAfterLast('.', "")?.uppercase(Locale.ROOT)
        val code = if (suffix == "UK") "GB" else suffix
        return code?.takeIf { it in isoCountries } ?: countries.firstNotNullOfOrNull { codesByName[it.folded()] }
    }

    companion object {
        private const val COLLECTION = "Catalogo - "
        private const val COUNTRY = "País - "
        private const val CATEGORY = "Categoría - "
        private const val CATEGORY_COUNTRY = "Categoría - Pais - "

        /** Values are separated by semicolons. Without the prefixes above, every value is a category. */
        fun parse(text: String): GroupTitle {
            val categories = mutableListOf<String>()
            val collections = mutableListOf<String>()
            val countries = mutableListOf<String>()
            text.split(';').forEach { part ->
                val value = part.trim()
                when {
                    value.startsWith(COLLECTION, ignoreCase = true) -> collections.addValue(value.drop(COLLECTION.length))
                    value.startsWith(COUNTRY, ignoreCase = true) -> countries.addValue(value.drop(COUNTRY.length))
                    value.startsWith(CATEGORY_COUNTRY, ignoreCase = true) ->
                        countries.addValue(value.drop(CATEGORY_COUNTRY.length))
                    value.startsWith(CATEGORY, ignoreCase = true) -> categories.addValue(value.drop(CATEGORY.length))
                    else -> categories.addValue(value)
                }
            }
            return GroupTitle(categories, collections, countries)
        }

        private fun MutableList<String>.addValue(value: String) {
            val name = value.trim()
            if (name.isNotEmpty() && none { it.equals(name, ignoreCase = true) }) add(name)
        }

        private val isoCountries = Locale.getISOCountries().toSet() + "XK"

        private val codesByName: Map<String, String> by lazy {
            val names = HashMap<String, String>()
            for (language in listOf(Locale.ENGLISH, Locale.forLanguageTag("es"))) {
                isoCountries.forEach { code -> names[countryName(code, language).folded()] = code }
            }
            names += mapOf("czech republic" to "CZ", "republica checa" to "CZ", "turkey" to "TR", "corea del sur" to "KR")
            names
        }
    }
}

fun countryName(code: String, locale: Locale): String =
    Locale.Builder().setRegion(code).build().getDisplayCountry(locale)

/** Keeps playlist order, merges categories that differ only in case, and puts uncategorised items last. */
fun <T : LibraryItem> List<T>.groupByCategory(): List<Group<T>> {
    val uncategorised = filter { it.categories.isEmpty() }
    return groupByNames(Facet.CATEGORY, prefix = "") { it.categories } +
        listOfNotNull(uncategorised.takeIf { it.isNotEmpty() }?.let { Group("", null, it) })
}

internal fun List<Channel>.groupByCollection(): List<Group<Channel>> =
    groupByNames(Facet.COLLECTION, prefix = "collection:") { it.collections }

/** Sorted by the name of the country in [locale]. */
internal fun List<Channel>.groupByCountry(locale: Locale): List<Group<Channel>> {
    val byCode = filter { it.country != null }.groupBy { it.country!! }
    val names = Collator.getInstance(locale)
    return byCode.map { (code, items) ->
        Group("country:" + code.lowercase(Locale.ROOT), countryName(code, locale), items, Facet.COUNTRY)
    }.sortedWith { a, b -> names.compare(a.name, b.name) }
}

private fun <T> List<T>.groupByNames(facet: Facet, prefix: String, names: (T) -> List<String>): List<Group<T>> {
    val groups = LinkedHashMap<String, Pair<String, MutableList<T>>>()
    forEach { item ->
        names(item).forEach { name -> groups.getOrPut(name.lowercase()) { name to mutableListOf() }.second += item }
    }
    return groups.map { (key, group) -> Group(prefix + key, group.first, group.second, facet) }
}
