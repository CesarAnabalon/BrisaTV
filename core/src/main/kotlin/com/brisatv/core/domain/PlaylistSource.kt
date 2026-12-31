package com.brisatv.core.domain

data class PlaylistSource(
    val id: String,
    val name: String,
    val playlistUrl: String,
    val epgUrl: String? = null,
    val enabled: Boolean = true,
)

data class SourceFailure(val source: PlaylistSource, val cause: Exception)

class Playlist(val channels: List<Channel>)
