package com.metrolist.shared.playback.shuffle

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.buildRadioQueueRecommendations
import com.metrolist.shared.model.isPodcast
import com.metrolist.shared.playback.MusicQueue
import com.metrolist.shared.playback.QUEUE_SOURCE_SMART_SHUFFLE
import com.metrolist.shared.playback.isRecommendationGeneratedQueueSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

class SmartShuffleRecommendationProvider(
    private val loadRadio: suspend (String) -> List<SongItem>,
    private val isBlocked: (SongItem) -> Boolean,
) {
    suspend fun recommendations(
        seed: String,
        excluded: Set<String>,
        songsOnly: Boolean,
    ): List<SongItem> =
        try {
            withTimeoutOrNull(10_000L) {
                buildRadioQueueRecommendations(
                    songs = loadRadio(seed),
                    queuedSongIds = excluded,
                    generatedQueueSourceTitle = QUEUE_SOURCE_SMART_SHUFFLE,
                    isBlocked = { it.isUnavailable || it.isPodcast || it.isLocal || it.isUploaded || isBlocked(it) },
                    songsOnly = songsOnly,
                )
            }.orEmpty()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            emptyList()
        }
}

/** Keep a small window ahead of playback. An anchor is an occurrence, not a media ID. */
class SmartShuffleSession(
    private val provider: SmartShuffleRecommendationProvider,
    private val interval: Int,
    private val startIndex: Int,
    private val seen: MutableSet<String> = mutableSetOf(),
) {
    private val attempted = mutableSetOf<Long>()
    private val pool = ArrayDeque<SongItem>()
    private var lastSeed: String? = null

    init {
        require(interval in 3..5)
    }

    suspend fun fill(queue: MusicQueue): Boolean {
        val snapshot = queue.snapshot()
        if (!snapshot.isShuffled || snapshot.shufflePending || snapshot.currentIndex < 0) return false
        val keys = snapshot.displayedEntryKeys ?: return false
        val songs = snapshot.displayedItems
        val anchors = mutableListOf<Long>()
        var originals = 0
        var pending = 0
        var seed: String? = null
        for (index in startIndex.coerceAtLeast(0) until songs.size) {
            val song = songs[index]
            if (song.queueSourceTitle == QUEUE_SOURCE_SMART_SHUFFLE) {
                seen.add(song.id)
                originals = 0
                if (index > snapshot.currentIndex) pending++
                if (anchors.size + pending >= WINDOW) break
                continue
            }
            if (song.queueSourceTitle.isRecommendationGeneratedQueueSource() ||
                snapshot.originalIndices[index] in snapshot.pinnedOriginalIndices
            ) {
                continue
            }
            originals++
            if (index < snapshot.currentIndex) continue
            if (seed == null && !song.isLocal && !song.isUploaded && !song.isPodcast && song.id.isNotBlank()) seed = song.id
            if (originals % interval != 0) continue
            if (songs.getOrNull(index + 1)?.queueSourceTitle == QUEUE_SOURCE_SMART_SHUFFLE) {
                attempted.add(keys[index])
                continue
            }
            if (keys[index] in attempted) {
                if (++pending + anchors.size >= WINDOW) break
                continue
            }
            if (snapshot.originalIndices.getOrNull(index + 1) in snapshot.pinnedOriginalIndices) continue
            anchors.add(keys[index])
            if (anchors.size + pending >= WINDOW) break
        }
        if (anchors.isEmpty() || seed == null) return false
        val excluded = songs.mapTo(seen.toMutableSet()) { it.id }
        pool.removeAll { it.id in excluded }
        if (pool.isEmpty()) {
            val seedId = seed
            if (seedId == lastSeed) return false
            lastSeed = seedId
            val candidates =
                withContext(Dispatchers.Default) {
                    provider.recommendations(seedId, excluded, snapshot.recommendationsSongsOnly)
                }
            pool.addAll(candidates)
            if (candidates.isEmpty()) attempted.addAll(anchors)
            if (queue.snapshot() !== snapshot) return false
        }
        val additions = mutableMapOf<Long, SongItem>()
        for (key in anchors) {
            val song = pool.removeFirstOrNull() ?: break
            additions[key] = song
            attempted.add(key)
            seen.add(song.id)
        }
        return queue.insertDiscoveries(additions)
    }

    private companion object {
        const val WINDOW = 5
    }
}
