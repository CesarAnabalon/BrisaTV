package com.brisatv.core.domain

data class Programme(
    val epgId: String,
    val title: String,
    val startMillis: Long,
    /** XMLTV allows the end to be omitted; the programme then runs until the next one starts. */
    val endMillis: Long? = null,
    val description: String? = null,
)

data class NowNext(val now: Programme? = null, val next: Programme? = null) {
    val endMillis: Long? get() = now?.endMillis ?: next?.startMillis

    /** How much of the current programme has aired, from 0 to 1; null when its end is unknown. */
    fun progress(nowMillis: Long): Float? {
        val start = now?.startMillis ?: return null
        val end = endMillis ?: return null
        return ((nowMillis - start).toFloat() / (end - start)).coerceIn(0f, 1f)
    }
}

fun List<Programme>.nowNext(nowMillis: Long): NowNext {
    val started = filter { it.startMillis <= nowMillis }
    val latestStart = started.maxOfOrNull { it.startMillis }
    val current = started
        .filter { it.endMillis?.let { end -> end > nowMillis } ?: (it.startMillis == latestStart) }
        .maxByOrNull { it.startMillis }
    val next = filter { it.startMillis > nowMillis }.minByOrNull { it.startMillis }
    return NowNext(current, next)
}

/** One slot of a time grid; a null [programme] is a stretch without information. */
data class GuideCell(val startMillis: Long, val endMillis: Long, val programme: Programme?)

/** Lays programmes out as contiguous, non-overlapping cells that exactly cover [from] until [until]. */
fun List<Programme>.guideCells(from: Long, until: Long): List<GuideCell> {
    val sorted = sortedBy { it.startMillis }
    val cells = mutableListOf<GuideCell>()
    var cursor = from
    sorted.forEachIndexed { index, programme ->
        val nextStart = sorted.getOrNull(index + 1)?.startMillis ?: Long.MAX_VALUE
        val start = maxOf(programme.startMillis, cursor)
        val end = minOf(programme.endMillis ?: Long.MAX_VALUE, nextStart, until)
        if (end > start) {
            if (start > cursor) cells += GuideCell(cursor, start, null)
            cells += GuideCell(start, end, programme)
            cursor = end
        }
    }
    if (cursor < until) cells += GuideCell(cursor, until, null)
    return cells
}
