package com.metrolist.shared.playback.shuffle

/** One local batch per shuffle. Null means history is unavailable or private. */
internal fun interface ListeningHistoryProvider {
    suspend fun load(
        mediaIds: Set<String>,
        playlistId: String?,
    ): ShuffleHistory?
}

/** UTC epoch milliseconds for qualified plays only. */
internal data class ShuffleHistory(
    val global: Map<String, Long> = emptyMap(),
    val playlist: Map<String, Long> = emptyMap(),
) {
    fun latest(mediaId: String): Long? {
        val anywhere = global[mediaId] ?: return playlist[mediaId]
        return maxOf(anywhere, playlist[mediaId] ?: anywhere)
    }
}

// Use accumulated playing time, never the seek position.
fun qualifiesForShuffleHistory(
    playedMs: Long,
    durationMs: Long?,
): Boolean = playedMs >= 30_000L || (durationMs != null && durationMs > 0L && playedMs >= durationMs / 2 + durationMs % 2)
