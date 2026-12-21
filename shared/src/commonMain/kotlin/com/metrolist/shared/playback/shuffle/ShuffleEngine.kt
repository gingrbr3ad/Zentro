package com.metrolist.shared.playback.shuffle

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.random.Random

internal class ShuffleEngine(
    private val counts: ShuffleCandidateCounts = ShuffleCandidateCounts(),
) {
    /** Supply an immutable snapshot of eligible upcoming tracks, excluding pinned entries. */
    suspend fun order(
        tracks: List<ShuffleTrack>,
        nowMs: Long,
        preferences: ShufflePreferences = ShufflePreferences(),
        previous: List<ShuffleTrack> = emptyList(),
        playlistId: String? = null,
        historyProvider: ListeningHistoryProvider? = null,
        random: Random = Random.Default,
    ): IntArray =
        withContext(Dispatchers.Default) {
            val size = tracks.size
            val candidate = IntArray(size) { it }
            if (size < 2 || preferences.mode == ShuffleMode.OFF) return@withContext candidate
            if (preferences.mode == ShuffleMode.STANDARD) {
                candidate.randomize(random)
                return@withContext candidate
            }

            // Smart uses the same original-track order before discovery insertions.
            val history =
                if (preferences.avoidRecentlyPlayed && historyProvider != null) {
                    val mediaIds = tracks.mapNotNullTo(mutableSetOf()) { it.mediaId.takeIf(String::isNotBlank) }
                    if (mediaIds.isEmpty()) {
                        null
                    } else {
                        historyProvider.load(mediaIds, playlistId) ?: run {
                            ensureActive()
                            candidate.randomize(random)
                            return@withContext candidate
                        }
                    }
                } else {
                    null
                }
            ensureActive()
            val scorer = ShuffleScorer(tracks, previous, history, nowMs, preferences.artistDiversity)
            val best = IntArray(size)
            var highScore = Double.NEGATIVE_INFINITY
            var tied = 0
            repeat(counts.forSize(size)) {
                ensureActive()
                candidate.randomize(random)
                val score = scorer.score(candidate)
                if (score > highScore) {
                    highScore = score
                    tied = 1
                    candidate.copyInto(best)
                } else if (score == highScore) {
                    // Reservoir sampling keeps every tied candidate equally likely.
                    tied++
                    if (random.nextInt(tied) == 0) candidate.copyInto(best)
                }
            }
            best
        }

    private fun IntArray.randomize(random: Random) {
        for (i in lastIndex downTo 1) {
            val j = random.nextInt(i + 1)
            val value = this[i]
            this[i] = this[j]
            this[j] = value
        }
    }
}
