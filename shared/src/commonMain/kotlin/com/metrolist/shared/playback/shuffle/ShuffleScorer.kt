package com.metrolist.shared.playback.shuffle

private const val HOUR_MS = 3_600_000L
private const val ARTIST_WINDOW = 5

internal fun freshnessScore(
    nowMs: Long,
    lastPlayMs: Long?,
): Int {
    if (lastPlayMs == null) return 20
    val age = nowMs - lastPlayMs
    return when {
        age < HOUR_MS -> -100
        age < 6 * HOUR_MS -> -80
        age < 24 * HOUR_MS -> -60
        age < 72 * HOUR_MS -> -40
        age < 168 * HOUR_MS -> -20
        age < 336 * HOUR_MS -> -10
        else -> 0
    }
}

/** Metadata only. The position in the input snapshot identifies an occurrence. */
internal data class ShuffleTrack(
    val mediaId: String,
    val artistIds: Set<String> = emptySet(),
    val albumId: String? = null,
)

/** Prepared once per request. Scratch space belongs to this scoring run. */
internal class ShuffleScorer(
    tracks: List<ShuffleTrack>,
    previous: List<ShuffleTrack>,
    history: ShuffleHistory?,
    nowMs: Long,
    artistDiversity: Boolean,
) {
    private val items = tracks.toTypedArray()
    private val prefix = previous.takeLast(ARTIST_WINDOW)
    private val freshness =
        IntArray(items.size) { index ->
            val id = items[index].mediaId
            if (history == null || id.isBlank()) 0 else freshnessScore(nowMs, history.latest(id))
        }
    private val weights = DoubleArray(items.size) { 1.0 / (1.0 + it * 0.15) }
    private val artists: Array<IntArray>
    private val initialPositions: IntArray
    private val lastPositions: IntArray
    private val artistScale: DoubleArray
    private val albumScale: Double

    init {
        val ids = mutableMapOf<String, Int>()
        val albums = mutableMapOf<String, Int>()
        val empty = IntArray(0)
        artists =
            Array(items.size) { index ->
                val track = items[index]
                track.albumId?.takeIf { it.isNotBlank() }?.let { albums[it] = (albums[it] ?: 0) + 1 }
                if (artistDiversity) {
                    track.artistIds
                        .filter { it.isNotBlank() }
                        .map { ids.getOrPut(it) { ids.size } }
                        .toIntArray()
                } else {
                    empty
                }
            }
        val counts = IntArray(ids.size)
        for (credits in artists) for (artist in credits) counts[artist]++
        artistScale = DoubleArray(ids.size) { diversityScale(counts[it]) }
        albumScale = diversityScale(albums.values.maxOrNull() ?: 0)
        initialPositions = IntArray(ids.size) { -ARTIST_WINDOW - 1 }
        prefix.forEachIndexed { index, track ->
            for (id in track.artistIds) ids[id]?.let { initialPositions[it] = index - prefix.size }
        }
        lastPositions = IntArray(ids.size)
    }

    // Fade out spacing constraints for short queues and unavoidable majority credits.
    private fun diversityScale(count: Int): Double {
        val size = items.size.coerceAtLeast(1)
        return minOf(1.0, size / 6.0) * minOf(1.0, 2.0 * (size - count) / size)
    }

    fun score(order: IntArray): Double {
        initialPositions.copyInto(lastPositions)
        var previousTrack = prefix.lastOrNull()
        var total = 0.0
        for (position in order.indices) {
            val index = order[position]
            val track = items[index]
            total += freshness[index] * weights[position]
            if (track.mediaId.isNotBlank() && track.mediaId == previousTrack?.mediaId) total -= 200
            if (!track.albumId.isNullOrBlank() && track.albumId == previousTrack?.albumId) total -= 30 * albumScale
            var strongest = 0.0
            for (artist in artists[index]) {
                val penalty =
                    when (position - lastPositions[artist]) {
                        1 -> 80
                        2, 3 -> 40
                        4, 5 -> 15
                        else -> 0
                    }
                strongest = maxOf(strongest, penalty * artistScale[artist])
                lastPositions[artist] = position
            }
            total -= strongest
            previousTrack = track
        }
        return total
    }
}
