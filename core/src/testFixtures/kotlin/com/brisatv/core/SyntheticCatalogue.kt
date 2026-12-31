package com.brisatv.core

import kotlin.random.Random

/** Builds a large invented playlist with the irregularities found in real ones. */
class SyntheticCatalogue(val size: Int = 12_500) {
    val text: String
    var live = 0
        private set
    var unsupported = 0
        private set
    var movies = 0
        private set
    var repeated = 0
        private set

    init {
        val random = Random(7)
        val places = listOf("Faro", "Costa", "Puerto", "Cumbre", "Valle", "Ribera", "Laguna", "Bosque", "Islote", "Pampa")
        val kinds = listOf("Uno", "Visión", "Ñandú", "Noticias", "Cultura", "Abierto", "Regional", "Central", "Azul", "Vivo")
        val topics = listOf("Noticias", "Cultura", "Música", "Deportes", "Regionales", "Infantiles", "Documentales")
        val countries = listOf("cl" to "Chile", "se" to "Sweden", "uk" to "United Kingdom", "ro" to "Romania", "ar" to "Argentina", "in" to "India")
        text = buildString {
            append("\uFEFF#EXTM3U\r\n")
            repeat(size) { index ->
                val (suffix, country) = countries[random.nextInt(countries.size)]
                val name = "${places[index % 10]} ${kinds[index / 10 % 10]} $index"
                val title = if (index % 50 == 3) "$name, señal \"B\"" else name
                val duration = if (index % 100 == 9) 5400 else -1
                val scheme = when {
                    index % 1000 == 501 -> "rtmp"
                    index % 6 == 1 -> "http"
                    else -> "https"
                }
                val collections = if (index % 40 == 0) "Catalogo - HomeLab Original;" else if (index % 4 == 0) "Catalogo - Español;" else ""
                val groups = "${collections}País - $country;Categoría - ${topics[index % 7]};Categoría - ${topics[index % 5]};Categoría - Pais - $country"
                val entry = "#EXTINF:$duration tvg-chno=\"$index\" tvg-id=\"C$index.$suffix@SD\" " +
                    "tvg-logo=\"https://logos.example/$index.png\" group-title=\"$groups\",$title\r\n" +
                    (if (index % 90 == 0) "#EXTVLCOPT:http-user-agent=Test\r\n" else "") +
                    "$scheme://media.example/$index${if (index % 30 == 7) "" else ".m3u8"}\r\n"
                append(entry)
                when {
                    duration > 0 -> movies++
                    else -> {
                        live++
                        if (scheme == "rtmp") unsupported++
                    }
                }
                if (index % 500 == 0 && scheme != "rtmp") {
                    append(entry)
                    repeated++
                }
            }
        }
    }
}
