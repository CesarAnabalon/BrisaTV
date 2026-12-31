package com.brisatv.core.domain

/** The playlist of the home server, offered as a built-in source. It is the only playlist allowed without HTTPS. */
object HomeLab {
    const val PLAYLIST_URL = "http://192.168.1.50:8080/iptv/channels.m3u"

    val source = PlaylistSource(id = stableId(PLAYLIST_URL), name = "Toshiba HomeLab IPTV", playlistUrl = PLAYLIST_URL)
}

/** For playlists and guides. Streams may use plain HTTP, as many broadcasters offer nothing else. */
object NetworkPolicy {
    /** The exception compares the whole address, so no other port, path, host or user information qualifies. */
    fun allowsPlaylist(url: String): Boolean = isHttps(url) || url == HomeLab.PLAYLIST_URL

    fun isHttps(url: String): Boolean = url.startsWith("https://", ignoreCase = true)
}

/** Whether [text] is a usable http(s) address: it names a host and has no spaces. */
fun isWebUrl(text: String): Boolean {
    val hostStart = when {
        text.startsWith("https://", ignoreCase = true) -> 8
        text.startsWith("http://", ignoreCase = true) -> 7
        else -> return false
    }
    return hostStart < text.length && text[hostStart] != '/' && text.none { it == ' ' || it in '\t'..'\r' }
}
