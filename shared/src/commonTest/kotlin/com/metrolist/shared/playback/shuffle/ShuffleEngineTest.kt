package com.metrolist.shared.playback.shuffle

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.MusicQueue
import com.metrolist.shared.playback.QUEUE_SOURCE_RECOMMENDED
import com.metrolist.shared.playback.QUEUE_SOURCE_SMART_SHUFFLE
import com.metrolist.shared.playback.StoredQueueSnapshotSerializer
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ShuffleEngineTest {
    private fun song(id: String) = SongItem(id, id, null, emptyList(), null)

    private val manager = ShuffleQueueManager(Random(42)) { emptyMap() }

    @Test
    fun shufflePreservesHistoryPlayNextAndDuplicateOccurrencesAfterRestore() =
        runTest {
            val queue = MusicQueue()
            val original = listOf("a", "b", "c", "b", "d", "e").map(::song)
            queue.setQueue(original, 1)
            queue.playNext(song("pin"))
            val before =
                queue.state.value.entries
                    .take(3)
            queue.beginShuffle(true)
            assertTrue(manager.shuffle(queue, false) { true })
            assertEquals(
                before,
                queue.state.value.entries
                    .take(3),
            )
            assertEquals(1, queue.currentIndex.value)
            assertEquals("pin", queue.next()?.id)
            assertEquals("b", queue.previous()?.id)
            val encoded = Json.encodeToString(StoredQueueSnapshotSerializer, queue.snapshot())
            val restored = MusicQueue()
            restored.restore(Json.decodeFromString(StoredQueueSnapshotSerializer, encoded))
            assertEquals(queue.snapshot(), restored.snapshot())
            restored.toggleShuffle()
            assertEquals(listOf("a", "b", "pin", "c", "b", "d", "e"), restored.items.value.map { it.id })
        }

    @Test
    fun restoredSmartQueueKeepsDuplicateOriginalsAndCurrentDiscoveryWhenDisabled() =
        runTest {
            val queue = MusicQueue()
            val originals = listOf("a", "b", "a", "c", "d", "e", "f", "g", "h").map(::song)
            queue.setQueue(originals, shuffleOrder = IntArray(originals.size) { it })
            queue.playNext(song("pin"))
            val provider =
                SmartShuffleRecommendationProvider(
                    loadRadio = { listOf("a", "pin", "blocked", "x", "x", "y", "z").map(::song) },
                    isBlocked = { it.id == "blocked" },
                )
            val session = SmartShuffleSession(provider, 3, 0)
            assertTrue(session.fill(queue))
            assertEquals(listOf("a", "pin", "b", "a", "x", "c", "d", "e", "y", "f", "g", "h", "z"), queue.items.value.map { it.id })
            queue.removeAt(setOf(8))
            assertFalse(session.fill(queue))
            queue.skipTo(4)
            val encoded = Json.encodeToString(StoredQueueSnapshotSerializer, queue.snapshot())
            val restored = MusicQueue()
            restored.restore(Json.decodeFromString(StoredQueueSnapshotSerializer, encoded))
            restored.toggleShuffle()
            assertEquals("x", restored.currentSong()?.id)
            assertEquals(QUEUE_SOURCE_SMART_SHUFFLE, restored.currentSong()?.queueSourceTitle)
            assertEquals(listOf("a", "pin", "b", "a", "x", "c", "d", "e", "f", "g", "h"), restored.items.value.map { it.id })
        }

    @Test
    fun failedDiscoveryKeepsTheRestoredIntelligentOrder() =
        runTest {
            val tracks = List(16) { song(it.toString()) }
            val order = manager.initialOrder(tracks)
            val original = MusicQueue().apply { setQueue(tracks, shuffleOrder = order) }
            val queue = MusicQueue().apply { restore(original.snapshot()) }
            val provider =
                SmartShuffleRecommendationProvider(
                    loadRadio = { throw IllegalStateException() },
                    isBlocked = { false },
                )
            assertFalse(SmartShuffleSession(provider, 4, 0).fill(queue))
            assertEquals(original.snapshot(), queue.snapshot())
        }

    @Test
    fun offlineCleanupPreservesRestoredLocalPlaybackAndOriginalOrder() =
        runTest {
            val tracks = List(12) { song(it.toString()).copy(isLocal = it == 0) }
            val queue = MusicQueue().apply { setQueue(tracks, shuffleOrder = IntArray(tracks.size) { it }) }
            val original = queue.snapshot()
            val provider =
                SmartShuffleRecommendationProvider(
                    loadRadio = { listOf(song("remote-a"), song("remote-b")) },
                    isBlocked = { false },
                )
            assertTrue(SmartShuffleSession(provider, 5, 0).fill(queue))
            val restored = MusicQueue().apply { restore(queue.snapshot()) }
            assertTrue(restored.removePendingDiscoveries())
            assertEquals(original, restored.snapshot())
            assertEquals(tracks.first(), restored.currentSong())
            assertEquals(tracks[1], restored.next())
        }

    @Test
    fun stalePlansCannotReplaceAnEditedOrNewQueue() =
        runTest {
            val queue = MusicQueue()
            val originals = List(12) { song(it.toString()) }
            queue.setQueue(originals)
            queue.beginShuffle(true)
            val stale = queue.snapshot()
            queue.move(6, 1)
            queue.removeAt(setOf(4))
            assertFalse(queue.applyShuffleOrder(stale, IntArray(12) { it }, false))
            queue.appendPage(listOf(song("page")), mixImmediately = false)
            queue.addToQueue(song("radio").copy(queueSourceTitle = QUEUE_SOURCE_RECOMMENDED))
            assertTrue(manager.shuffle(queue, false) { true })
            assertEquals("6", queue.peekNext()?.id)
            assertEquals(
                "radio",
                queue.items.value
                    .last()
                    .id,
            )
            assertEquals(1, queue.items.value.count { it.id == "page" })
            val pending = queue.snapshot()
            queue.setQueue(originals)
            assertFalse(queue.applyShuffleOrder(pending, IntArray(12) { 11 - it }, false))
            assertEquals(originals, queue.items.value)
        }

    @Test
    fun selectingADistantOccurrencePreservesActualHistoryAndUnplayedTracks() {
        val queue = MusicQueue()
        val original = listOf("a", "b", "c", "b", "d").map(::song)
        queue.setQueue(original, shuffleOrder = intArrayOf(0, 1, 2, 3, 4))
        val selectedKey =
            queue.state.value.entries[3]
                .key
        assertEquals("b", queue.selectForPlayback(3)?.id)
        assertEquals(
            selectedKey,
            queue.state.value.entries[queue.currentIndex.value]
                .key,
        )
        assertEquals("a", queue.previous()?.id)
        assertEquals("b", queue.next()?.id)
        assertEquals(
            listOf("b", "c", "d"),
            queue.items.value
                .drop(2)
                .map { it.id },
        )
        assertEquals(original, queue.snapshot().originalItems)
        assertEquals("a", queue.selectForPlayback(0)?.id)
        assertEquals("b", queue.previous()?.id)
    }

    @Test
    fun repeatCycleAvoidsLastSongAndSupportsPreviousAcrossBoundary() =
        runTest {
            val queue = MusicQueue()
            val songs = listOf("a", "b", "a", "a").map(::song)
            queue.setQueue(songs, shuffleOrder = intArrayOf(0, 1, 2, 3))
            queue.skipTo(3)
            assertFalse(manager.shuffle(queue, true) { false })
            assertEquals(3, queue.currentIndex.value)
            assertTrue(manager.shuffle(queue, true) { true })
            assertEquals("b", queue.currentSong()?.id)
            queue.updateCurrentDuration(90)
            val next = queue.snapshot()
            assertTrue(queue.revisitCycle(true))
            assertEquals(songs.map { it.id }, queue.items.value.map { it.id })
            assertEquals(90L, queue.items.value[1].duration)
            assertEquals(3, queue.currentIndex.value)
            assertTrue(queue.revisitCycle(false))
            assertEquals(next, queue.snapshot())
        }

    @Test
    fun pendingShuffleCanResumeAfterSerializationAndManualRemoval() =
        runTest {
            val queue = MusicQueue()
            queue.setQueue(List(7) { song(it.toString()) }, 4)
            queue.beginShuffle(false)
            queue.playNext(song("first"))
            val removal = requireNotNull(queue.removeAt(setOf(1)))
            queue.restore(removal)
            val encoded = Json.encodeToString(StoredQueueSnapshotSerializer, queue.snapshot())
            queue.restore(Json.decodeFromString(StoredQueueSnapshotSerializer, encoded))
            assertTrue(queue.snapshot().shufflePending)
            assertTrue(manager.shuffle(queue, false) { true })
            assertFalse(queue.snapshot().shufflePending)
            assertEquals("4", queue.currentSong()?.id)
            assertEquals("first", queue.peekNext()?.id)
            assertEquals(8, queue.items.value.size)
        }

    private val engine = ShuffleEngine()
    private val standard = ShufflePreferences(mode = ShuffleMode.STANDARD)
    private val now = 2_000_000_000L

    @Test
    fun emptySingletonAndTwoEntries() =
        runTest {
            val pair = listOf(ShuffleTrack("a"), ShuffleTrack("b"))
            for (preferences in listOf(standard, ShufflePreferences())) {
                val starts = mutableSetOf<Int>()
                for (seed in 0..31) {
                    val order = engine.order(pair, now, preferences, random = Random(seed))
                    assertContentEquals(intArrayOf(0, 1), order.sortedArray())
                    starts.add(order.first())
                }
                assertEquals(setOf(0, 1), starts)
                assertTrue(engine.order(emptyList(), now, preferences).isEmpty())
                assertContentEquals(intArrayOf(0), engine.order(pair.take(1), now, preferences))
            }
        }

    @Test
    fun coversEveryOccurrenceEvenWithDuplicatesAndMissingMetadata() =
        runTest {
            val tracks =
                List(10_000) { index ->
                    if (index % 3 == 0) ShuffleTrack("") else ShuffleTrack("song-${index % 13}", setOf("solo"), "album")
                }
            val indices = IntArray(tracks.size) { it }
            for (preferences in listOf(standard, ShufflePreferences())) {
                val order = engine.order(tracks, now, preferences, random = Random(17))
                assertContentEquals(indices, order.sortedArray())
                assertFalse(indices.contentEquals(order))
                assertContentEquals(order, engine.order(tracks, now, preferences, random = Random(17)))
            }
        }

    @Test
    fun actualListeningThresholdHandlesShortAndUnknownDurations() {
        assertFalse(qualifiesForShuffleHistory(0, 0))
        assertFalse(qualifiesForShuffleHistory(9_999, 20_000))
        assertFalse(qualifiesForShuffleHistory(10_000, 20_001))
        assertTrue(qualifiesForShuffleHistory(10_001, 20_001))
        assertFalse(qualifiesForShuffleHistory(29_999, null))
        assertTrue(qualifiesForShuffleHistory(30_000, null))
        assertTrue(qualifiesForShuffleHistory(30_000, 240_000))
    }

    @Test
    fun freshnessUsesOneBracketAndCountsTheMostRecentPlayOnce() {
        val hours = listOf(0, 1, 6, 24, 72, 168, 336)
        val scores = hours.map { freshnessScore(now, now - it * 3_600_000L) }
        assertEquals(listOf(-100, -80, -60, -40, -20, -10, 0), scores)
        val twoHoursAgo = now - 7_200_000L
        val history = ShuffleHistory(mapOf("a" to now, "b" to 0L), mapOf("a" to now, "b" to twoHoursAgo))
        val scorer = ShuffleScorer(listOf(ShuffleTrack("a"), ShuffleTrack("b"), ShuffleTrack("c")), emptyList(), history, now, true)
        assertEquals(-100.0 - 80.0 / 1.15 + 20.0 / 1.30, scorer.score(intArrayOf(0, 1, 2)), 0.0001)
        assertTrue(scorer.score(intArrayOf(2, 1, 0)) > scorer.score(intArrayOf(0, 1, 2)))
    }

    @Test
    fun reducesAdjacentArtistRepeatsAcrossSeededOrders() =
        runTest {
            val tracks = List(48) { ShuffleTrack(it.toString(), setOf("artist-${it % 6}")) }

            fun repeats(order: IntArray) = (1 until order.size).count { order[it] % 6 == order[it - 1] % 6 }
            var plain = 0
            var intelligent = 0
            repeat(64) { seed ->
                plain += repeats(engine.order(tracks, now, standard, random = Random(seed)))
                intelligent += repeats(engine.order(tracks, now, random = Random(seed)))
            }
            assertTrue(intelligent < plain, "Intelligent=$intelligent, Standard=$plain")
        }

    @Test
    fun onlyStrongestArtistOverlapAppliesAcrossTheQueueBoundary() {
        val previous = listOf(ShuffleTrack("a", setOf("guest")), ShuffleTrack("b", setOf("lead"), "record"))
        val tracks = listOf(ShuffleTrack("b", setOf("lead", "guest"), "record")) + List(5) { ShuffleTrack("", setOf(" "), "") }
        val order = IntArray(6) { it }
        val scorer = ShuffleScorer(tracks, previous, null, now, true)
        assertEquals(-310.0, scorer.score(order))
        assertEquals(-40.0, scorer.score(intArrayOf(1, 2, 0, 3, 4, 5)))
        assertEquals(-15.0, scorer.score(intArrayOf(1, 2, 3, 4, 0, 5)))
        assertEquals(0.0, scorer.score(intArrayOf(1, 2, 3, 4, 5, 0)))
        assertEquals(-230.0, ShuffleScorer(tracks, previous, null, now, false).score(order))
    }

    @Test
    fun relaxesUnavoidableArtistAndAlbumRepetition() {
        val tracks = List(6) { ShuffleTrack(it.toString(), setOf("solo"), "record") }
        val order = IntArray(6) { it }
        assertEquals(0.0, ShuffleScorer(tracks, emptyList(), null, now, true).score(order))
        val mixed = tracks.dropLast(1) + ShuffleTrack("other")
        val penalty = ShuffleScorer(mixed, emptyList(), null, now, true).score(order)
        assertTrue(penalty < 0 && penalty > -440)
    }

    @Test
    fun privateHistoryFallsBackToStandardAndOffLeavesOrderIntact() =
        runTest {
            val tracks = List(12) { ShuffleTrack(it.toString(), setOf((it % 3).toString())) }
            val privateHistory = ListeningHistoryProvider { _, _ -> null }
            val forbidden = ListeningHistoryProvider { _, _ -> error("Unexpected history read") }
            val expected = engine.order(tracks, now, standard, historyProvider = forbidden, random = Random(12))
            assertContentEquals(expected, engine.order(tracks, now, historyProvider = privateHistory, random = Random(12)))
            val off = ShufflePreferences(mode = ShuffleMode.OFF)
            assertContentEquals(IntArray(12) { it }, engine.order(tracks, now, off, historyProvider = forbidden))
            engine.order(tracks, now, ShufflePreferences(avoidRecentlyPlayed = false), historyProvider = forbidden)
        }

    @Test
    fun recentTracksMoveLaterWithoutLosingDuplicates() =
        runTest {
            val tracks = List(40) { ShuffleTrack((it % 20).toString()) }
            var batches = 0
            val source =
                ListeningHistoryProvider { ids, playlistId ->
                    batches++
                    assertEquals(20, ids.size)
                    assertEquals("list", playlistId)
                    ShuffleHistory(ids.filter { it.toInt() < 5 }.associateWith { now })
                }
            var plain = 0
            var intelligent = 0
            repeat(100) { seed ->
                val baseline = engine.order(tracks, now, standard, random = Random(seed))
                val order = engine.order(tracks, now, playlistId = "list", historyProvider = source, random = Random(seed))
                assertContentEquals(IntArray(40) { it }, order.sortedArray())
                plain += baseline.take(10).count { it % 20 < 5 }
                intelligent += order.take(10).count { it % 20 < 5 }
            }
            assertEquals(100, batches)
            assertTrue(intelligent < plain, "Intelligent=$intelligent, Standard=$plain")
        }
}
