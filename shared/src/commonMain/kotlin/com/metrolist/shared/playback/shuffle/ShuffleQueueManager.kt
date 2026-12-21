package com.metrolist.shared.playback.shuffle

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.MusicQueue
import com.metrolist.shared.playback.QUEUE_SOURCE_SMART_SHUFFLE
import com.metrolist.shared.playback.isRecommendationGeneratedQueueSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlin.random.Random
import kotlin.time.Clock

/** The caller owns the player looper. Only immutable snapshots leave it. */
class ShuffleQueueManager(
    private val random: Random = Random.Default,
    private val preferences: () -> ShufflePreferences = { ShufflePreferences() },
    private val readHistory: suspend (Set<String>) -> Map<String, Long>?,
) {
    private val selected = MutableStateFlow(ShuffleMode.OFF)
    val mode = selected.asStateFlow()

    fun select(mode: ShuffleMode) {
        selected.value = mode
    }

    fun synchronize(enabled: Boolean) {
        if (!enabled) {
            select(ShuffleMode.OFF)
        } else if (selected.value == ShuffleMode.OFF) {
            select(preferences().mode)
        }
    }

    private val engine = ShuffleEngine()
    private val history = ListeningHistoryProvider { ids, _ -> readHistory(ids)?.let { ShuffleHistory(global = it) } }

    suspend fun initialOrder(songs: List<SongItem>): IntArray =
        withContext(Dispatchers.Default) {
            generate(songs, emptyList())
        }

    suspend fun shuffle(
        queue: MusicQueue,
        cycle: Boolean,
        stillCurrent: () -> Boolean,
    ): Boolean {
        val snapshot = queue.snapshot()
        if (!snapshot.isShuffled || snapshot.displayedItems.isEmpty()) return false
        val order =
            withContext(Dispatchers.Default) {
                val songs = snapshot.displayedItems
                val start = if (cycle) 0 else snapshot.currentIndex + 1
                val slots =
                    (start until songs.size).filter { i ->
                        cycle || snapshot.originalIndices[i] !in snapshot.pinnedOriginalIndices
                    }
                val (generated, explicit) =
                    slots.partition {
                        val source = songs[it].queueSourceTitle
                        source == QUEUE_SOURCE_SMART_SHUFFLE || source.isRecommendationGeneratedQueueSource()
                    }
                val previous = songs.subList(0, snapshot.currentIndex + 1).takeLast(5)
                val shuffled = generate(explicit.map(songs::get), previous)
                val result = IntArray(songs.size) { it }
                slots.forEachIndexed { i, slot ->
                    result[slot] = if (i < shuffled.size) explicit[shuffled[i]] else generated[i - shuffled.size]
                }
                if (cycle && songs[result.first()].id == previous.lastOrNull()?.id) {
                    val other = result.indexOfFirst { songs[it].id != previous.last().id }
                    if (other > 0) {
                        val first = result[0]
                        result[0] = result[other]
                        result[other] = first
                    }
                }
                result
            }
        return stillCurrent() && queue.applyShuffleOrder(snapshot, order, cycle)
    }

    private suspend fun generate(
        songs: List<SongItem>,
        previous: List<SongItem>,
    ) = engine.order(
        tracks = songs.map { it.shuffleTrack() },
        nowMs = Clock.System.now().toEpochMilliseconds(),
        preferences =
            preferences().let { config ->
                val active = mode.value
                if (active == ShuffleMode.OFF) config else config.copy(mode = active)
            },
        previous = previous.map { it.shuffleTrack() },
        historyProvider = history,
        random = random,
    )

    private fun SongItem.shuffleTrack() =
        ShuffleTrack(
            mediaId = id,
            artistIds =
                artists.mapNotNullTo(mutableSetOf()) {
                    it.id?.takeIf(String::isNotBlank) ?: it.name
                        .trim()
                        .takeIf(String::isNotEmpty)
                        ?.let { name -> "name:${name.lowercase()}" }
                },
            albumId = album?.id,
        )
}
