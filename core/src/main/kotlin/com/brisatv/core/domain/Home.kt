package com.brisatv.core.domain

private const val MAX_PINNED = 3

/** The groups shown in the menu; [stored] is null until the viewer pins or unpins something. */
fun Library.pinnedGroups(stored: List<String>?): List<Group<Channel>> =
    if (stored == null) {
        (collections + categories.filter { it.name != null }.sortedByDescending { it.items.size }).take(MAX_PINNED)
    } else {
        stored.mapNotNull(::pinnedGroup).distinct()
    }

/** Pins stored before groups were split hold a whole group title, whose first value stands for it. */
private fun Library.pinnedGroup(key: String): Group<Channel>? =
    group(key) ?: key.takeIf { ';' in it }
        ?.let { GroupTitle.parse(it).categories.firstOrNull() }
        ?.let { group(it.lowercase()) }

/** Adds or removes [key]; a pin over the limit replaces the oldest one. */
fun List<String>.togglePinned(key: String): List<String> =
    if (key in this) this - key else (this + key).takeLast(MAX_PINNED)

/** What to play on launch: the last live channel, else the first one, else anything playable. */
fun Library.startChannel(lastChannelId: String?): Channel? =
    lastChannelId?.let(::channel)?.takeIf { it.isLive && it.isPlayable }
        ?: playableLive.firstOrNull()
        ?: movies.firstOrNull { it.isPlayable }
        ?: series.firstNotNullOfOrNull { show -> show.seasons.flatMap { it.episodes }.firstOrNull { it.isPlayable } }
