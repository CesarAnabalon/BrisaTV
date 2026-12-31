package com.brisatv.core.domain

data class ResumePoint(val channelId: String, val positionMillis: Long, val durationMillis: Long) {
    val progress get() = (positionMillis.toFloat() / durationMillis).coerceIn(0f, 1f)
}

private const val MAX_POINTS = 50
private const val MIN_POSITION_MILLIS = 10_000L
private const val FINISHED_FRACTION = 0.95

/** Puts [point] first. It is dropped when playback barely started or is practically finished. */
fun List<ResumePoint>.withProgress(point: ResumePoint): List<ResumePoint> {
    val others = filterNot { it.channelId == point.channelId }
    val worthResuming = point.positionMillis >= MIN_POSITION_MILLIS &&
        point.positionMillis < point.durationMillis * FINISHED_FRACTION
    return if (worthResuming) (listOf(point) + others).take(MAX_POINTS) else others
}
