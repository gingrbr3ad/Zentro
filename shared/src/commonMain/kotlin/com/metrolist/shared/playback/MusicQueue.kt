package com.metrolist.shared.playback

import com.metrolist.shared.model.SongItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlin.random.Random

data class MusicQueueEntry(
    val key: Long,
    val song: SongItem,
)

data class MusicQueueState(
    val entries: List<MusicQueueEntry> = emptyList(),
    val currentIndex: Int = -1,
    val playbackQueueSize: Int = entries.size,
    val hasQueueContinuation: Boolean = false,
) {
    fun promotedSuggestion(index: Int): SongItem? {
        val song = entries.getOrNull(index)?.song ?: return null
        if (index <= currentIndex || !song.queueSourceTitle.isRecommendedQueueSource()) return null
        return song.asManuallyAddedQueueItem()
    }
}

class MusicQueue {
    private class Entry(
        val key: Long,
        var song: SongItem,
        var pinned: Boolean = false,
    ) {
        var published = MusicQueueEntry(key, song)

        fun publish(): MusicQueueEntry {
            if (published.song !== song) published = MusicQueueEntry(key, song)
            return published
        }
    }

    var recommendationsSongsOnly: Boolean = false
        private set

    private var queueIdentity = Any()
    private var nextEntryKey = 0L
    private val _items = MutableStateFlow<List<SongItem>>(emptyList())
    val items: StateFlow<List<SongItem>> = _items.asStateFlow()
    val songs: StateFlow<List<SongItem>> = items

    private val _snapshots = MutableStateFlow(MusicQueueSnapshot())
    val snapshots: StateFlow<MusicQueueSnapshot> = _snapshots.asStateFlow()

    private val _currentIndex = MutableStateFlow(-1)
    val currentIndex: StateFlow<Int> = _currentIndex.asStateFlow()

    private val _state = MutableStateFlow(MusicQueueState())

    val state: StateFlow<MusicQueueState> = _state.asStateFlow()

    private var displayedEntries = emptyList<Entry>()
    private var previousCycle: List<Entry>? = null
    private var nextCycle: List<Entry>? = null
    private var shufflePending = false
    private var originalEntries = emptyList<Entry>()
    private val _shuffleEnabled = MutableStateFlow(false)
    val shuffleEnabled: StateFlow<Boolean> = _shuffleEnabled.asStateFlow()
    var isShuffled: Boolean
        get() = _shuffleEnabled.value
        private set(value) {
            _shuffleEnabled.value = value
        }

    fun snapshot(): MusicQueueSnapshot = _snapshots.value.also { it.undoIdentity = queueIdentity }

    fun restore(snapshot: MusicQueueSnapshot) {
        val hasOccurrenceKeys = snapshot.displayedEntryKeys?.size == snapshot.displayedItems.size
        queueIdentity = snapshot.undoIdentity.takeIf { hasOccurrenceKeys } ?: Any()
        val normalized = snapshot.forRestore(true)
        recommendationsSongsOnly = normalized.recommendationsSongsOnly
        val originalKeys =
            normalized.displayedEntryKeys
                ?.takeIf { queueIdentity === normalized.undoIdentity && it.size == normalized.displayedItems.size }
                ?.let { keys ->
                    LongArray(normalized.originalItems.size) { -1L }.also { byOriginalIndex ->
                        normalized.originalIndices.forEachIndexed { displayedIndex, originalIndex ->
                            byOriginalIndex[originalIndex] = keys[displayedIndex]
                        }
                    }
                }
        val original =
            normalized.originalItems.mapIndexed { index, song ->
                val key = originalKeys?.get(index)?.takeIf { it >= 0L } ?: nextEntryKey++
                nextEntryKey = maxOf(nextEntryKey, key + 1L)
                Entry(key, song, index in normalized.pinnedOriginalIndices)
            }
        val displayed = normalized.originalIndices.map(original::get)
        originalEntries = original.filterNot { it.song.isUnavailable }
        displayedEntries = displayed.filterNot { it.song.isUnavailable }
        isShuffled = normalized.isShuffled
        shufflePending = normalized.shufflePending && isShuffled
        val playableIndex =
            if (normalized.currentIndex <
                0
            ) {
                -1
            } else {
                displayed.take(normalized.currentIndex).count { !it.song.isUnavailable }
            }
        publishItems(playableIndex.coerceAtMost(displayedEntries.lastIndex))
    }

    fun setQueue(
        songs: List<SongItem>,
        startIndex: Int = 0,
        recommendationsSongsOnly: Boolean = false,
        shuffleOrder: IntArray? = null,
    ) {
        queueIdentity = Any()
        shufflePending = false
        this.recommendationsSongsOnly = recommendationsSongsOnly
        val playableSongs = songs.filterNot { it.isUnavailable }
        originalEntries = playableSongs.map { Entry(nextEntryKey++, it) }
        if (shuffleOrder != null && shuffleOrder.isNotEmpty() && shuffleOrder.size == originalEntries.size) {
            displayedEntries = shuffleOrder.map(originalEntries::get)
            isShuffled = true
            publishItems(0)
            return
        }
        displayedEntries = originalEntries
        isShuffled = false
        val selectedIndex = startIndex.coerceIn(-1, songs.lastIndex)
        val playableIndex = if (selectedIndex < 0) -1 else songs.take(selectedIndex).count { !it.isUnavailable }
        publishItems(playableIndex.coerceAtMost(playableSongs.lastIndex))
    }

    internal fun syncQueue(
        songs: List<SongItem>,
        index: Int,
        persistentShuffle: Boolean,
        legacyShuffle: Boolean = false,
    ) {
        val playableSongs = songs.filterNot { it.isUnavailable }
        val playableIndex = if (index < 0) -1 else songs.take(index).count { !it.isUnavailable }.coerceAtMost(playableSongs.lastIndex)
        val current = _items.value
        if (playableSongs.take(current.size) == current) {
            addToQueue(playableSongs.drop(current.size))
            skipTo(playableIndex)
        } else {
            val wasShuffled = isShuffled && persistentShuffle
            setQueue(playableSongs, playableIndex)
            if (wasShuffled && songs.isNotEmpty()) toggleShuffle(legacyShuffle = legacyShuffle)
        }
    }

    fun peekNext(): SongItem? = _items.value.getOrNull(_currentIndex.value + 1)

    fun getNext(): SongItem? = skipTo(_currentIndex.value + 1)

    fun next(): SongItem? = getNext()

    fun getPrevious(): SongItem? = skipTo(_currentIndex.value - 1)

    fun previous(): SongItem? = getPrevious()

    fun hasPrevious(): Boolean = _currentIndex.value > 0

    fun currentItem(): SongItem? = _items.value.getOrNull(_currentIndex.value)

    fun currentSong(): SongItem? = currentItem()

    fun updateCurrentDuration(
        durationSeconds: Long,
        expectedSong: SongItem? = currentItem(),
    ): SongItem? {
        if (durationSeconds <= 0L) return null
        val entry = displayedEntries.getOrNull(_currentIndex.value) ?: return null
        // StateFlow can retain an equal published instance after restoring a snapshot.
        val current = currentItem() ?: return null
        if (current !== expectedSong || (current.duration ?: 0L) > 0L) return null
        entry.song = current.copy(duration = durationSeconds)
        publishItems(metadataOnly = true)
        return entry.song
    }

    fun replaceCurrent(song: SongItem): SongItem? {
        val entry = displayedEntries.getOrNull(_currentIndex.value) ?: return null
        val previous = entry.song
        entry.song = song
        publishItems(metadataOnly = true)
        return previous
    }

    // A tap selects one occurrence. Keep skipped entries eligible and the last played occurrence directly behind it.
    fun selectForPlayback(index: Int): SongItem? {
        val current = _currentIndex.value
        if (!isShuffled || current < 0 || index == current || index == current + 1) return skipTo(index)
        if (index !in displayedEntries.indices) return null
        val target = if (index < current) current else current + 1
        displayedEntries = displayedEntries.toMutableList().apply { add(target, removeAt(index)) }
        publishItems(target)
        return currentSong()
    }

    fun skipTo(index: Int): SongItem? {
        val song = _items.value.getOrNull(index) ?: return null
        _currentIndex.value = index
        _state.value = _state.value.copy(currentIndex = index)
        publishSnapshot()
        return song
    }

    fun appendPage(
        songs: List<SongItem>,
        mixImmediately: Boolean = true,
    ) {
        if (songs.isEmpty()) return
        val entries = songs.filterNot { it.isUnavailable }.map { Entry(nextEntryKey++, it) }
        originalEntries = originalEntries + entries
        if (isShuffled && !mixImmediately) shufflePending = true
        displayedEntries =
            if (isShuffled && mixImmediately) {
                // Inserting each song at a random upcoming position keeps later pages mixed with the loaded ones.
                displayedEntries.toMutableList().apply {
                    val firstUpcoming = (_currentIndex.value + 1).coerceIn(0, size)
                    entries.forEach { add(Random.nextInt(firstUpcoming, size + 1), it) }
                }
            } else {
                displayedEntries + entries
            }
        publishItems()
    }

    fun addToQueue(
        songs: List<SongItem>,
        preventDuplicates: Boolean = false,
        insertIndex: Int? = null,
        pinPosition: Boolean = false,
    ) {
        val playableSongs = songs.filterNot { it.isUnavailable }
        var insertAt = (insertIndex ?: displayedEntries.size).coerceIn(0, displayedEntries.size)
        if (preventDuplicates) {
            val songIds = playableSongs.mapTo(mutableSetOf()) { it.id }
            val current = displayedEntries.getOrNull(_currentIndex.value)
            insertAt -= displayedEntries.take(insertAt).count { it !== current && it.song.id in songIds }
            removeSongs(songIds, keepCurrent = true)
        }
        val currentId = currentItem()?.id
        val newSongs = if (preventDuplicates) playableSongs.distinctBy { it.id }.filterNot { it.id == currentId } else playableSongs
        if (newSongs.isEmpty()) return
        val entries = newSongs.map { Entry(nextEntryKey++, it, pinPosition || it.queueSourceTitle == QUEUE_SOURCE_ADDED_MANUALLY) }
        displayedEntries = displayedEntries.toMutableList().apply { addAll(insertAt, entries) }
        originalEntries = originalEntries.toMutableList().apply { addAll(if (isShuffled) size else insertAt, entries) }
        publishItems(_currentIndex.value + if (insertAt <= _currentIndex.value) entries.size else 0)
    }

    fun addToQueue(
        song: SongItem,
        preventDuplicates: Boolean = false,
        insertIndex: Int? = null,
    ) = addToQueue(listOf(song), preventDuplicates, insertIndex)

    fun playNext(
        songs: List<SongItem>,
        preventDuplicates: Boolean = false,
    ) {
        val playableSongs = songs.filterNot { it.isUnavailable }
        if (preventDuplicates) removeSongs(playableSongs.mapTo(mutableSetOf()) { it.id }, keepCurrent = true)
        val current = displayedEntries.getOrNull(_currentIndex.value)
        val newSongs = if (preventDuplicates) playableSongs.distinctBy { it.id }.filterNot { it.id == current?.song?.id } else playableSongs
        if (newSongs.isEmpty()) return
        val entries = newSongs.map { Entry(nextEntryKey++, it, pinned = true) }
        val insertAt = (_currentIndex.value + 1).coerceIn(0, displayedEntries.size)
        val originalInsertAt = if (isShuffled) originalEntries.indexOf(current) + 1 else insertAt
        displayedEntries = displayedEntries.toMutableList().apply { addAll(insertAt, entries) }
        originalEntries = originalEntries.toMutableList().apply { addAll(originalInsertAt, entries) }
        publishItems()
    }

    fun playNext(
        song: SongItem,
        preventDuplicates: Boolean = false,
    ) = playNext(listOf(song), preventDuplicates)

    fun move(
        from: Int,
        to: Int,
        updatedItem: SongItem? = null,
    ) {
        if (from !in displayedEntries.indices || to !in displayedEntries.indices) return
        if (from == to && updatedItem == null) return
        val current = displayedEntries.getOrNull(_currentIndex.value)
        val moved = displayedEntries[from]
        if (isShuffled) moved.pinned = true
        if (updatedItem != null) moved.song = updatedItem
        displayedEntries = displayedEntries.toMutableList().apply { add(to, removeAt(from)) }
        if (!isShuffled) originalEntries = displayedEntries
        publishItems(displayedEntries.indexOf(current))
    }

    fun reorder(order: List<Int>) {
        if (order.size != displayedEntries.size || order.toSet() != displayedEntries.indices.toSet()) return
        val current = displayedEntries.getOrNull(_currentIndex.value)
        if (isShuffled) order.forEachIndexed { to, from -> if (to != from) displayedEntries[from].pinned = true }
        displayedEntries = order.map(displayedEntries::get)
        if (!isShuffled) originalEntries = displayedEntries
        publishItems(displayedEntries.indexOf(current))
    }

    fun updateItems(updates: Map<Int, SongItem>) {
        if (updates.isEmpty()) return
        updates.forEach { (index, song) -> displayedEntries.getOrNull(index)?.song = song }
        publishItems(metadataOnly = true)
    }

    fun replaceUpcomingQueue(songs: List<SongItem>) {
        val prefix = displayedEntries.take((_currentIndex.value + 1).coerceAtLeast(0))
        val retained = prefix.toSet()
        val entries = songs.filterNot { it.isUnavailable }.map { Entry(nextEntryKey++, it) }
        displayedEntries = prefix + entries
        originalEntries = originalEntries.filter { it in retained } + entries
        publishItems()
    }

    fun removeAt(
        indices: Set<Int>,
        advanceCurrentToSuccessor: Boolean = false,
        successorIndex: Int? = null,
    ): QueueRemoval? {
        val validIndices = indices.filter { it in displayedEntries.indices }.sorted()
        if (validIndices.isEmpty()) return null
        val previousCurrentIndex = _currentIndex.value
        val originalIndices = originalEntries.withIndex().associate { it.value to it.index }
        val removedEntries = validIndices.map(displayedEntries::get).toSet()
        val removedPins = validIndices.indices.filterTo(mutableSetOf()) { displayedEntries[validIndices[it]].pinned }
        val successorEntry = successorIndex?.takeIf { it in displayedEntries.indices && it !in validIndices }?.let(displayedEntries::get)
        val removed = validIndices.map { IndexedQueueItem(it, displayedEntries[it].song) }
        val removedOriginal =
            validIndices.map { index ->
                val entry = displayedEntries[index]
                IndexedQueueItem(originalIndices.getValue(entry), entry.song)
            }
        displayedEntries = displayedEntries.filterNot { it in removedEntries }
        originalEntries = originalEntries.filterNot { it in removedEntries }
        val removedIndexSet = validIndices.toHashSet()
        val currentIndex =
            if (advanceCurrentToSuccessor && previousCurrentIndex in removedIndexSet) {
                successorEntry?.let(displayedEntries::indexOf) ?: -1
            } else {
                (previousCurrentIndex - validIndices.count { it < previousCurrentIndex }).coerceIn(-1, displayedEntries.lastIndex)
            }
        publishItems(currentIndex)
        return QueueRemoval(removed, removedOriginal, previousCurrentIndex, _currentIndex.value, isShuffled).also {
            it.pinned = removedPins
            it.undoIdentity = queueIdentity
            it.autoAdvancedEntryKey = successorEntry?.key
        }
    }

    fun removeQueueItem(index: Int) {
        removeAt(setOf(index))
    }

    fun restore(removals: List<QueueRemoval>) {
        removals.asReversed().forEach(::restore)
    }

    fun restore(removal: QueueRemoval) {
        if (removal.undoIdentity !== queueIdentity || removal.items.size != removal.originalItems.size) return
        val entries = removal.items.mapIndexed { i, item -> Entry(nextEntryKey++, item.song, i in removal.pinned) }
        val currentIndexBeforeRestore = _currentIndex.value
        val current = displayedEntries.getOrNull(currentIndexBeforeRestore)
        val restoredItems = if (isShuffled) removal.items else removal.originalItems
        val restoredCanonical = mergeRestoredEntries(originalEntries, removal.originalItems, entries)
        val restored =
            if (!isShuffled && removal.wasShuffled) {
                val history = removal.items.withIndex().filter { it.value.index <= removal.previousCurrentIndex }
                val prefix =
                    mergeRestoredEntries(
                        displayedEntries.take(currentIndexBeforeRestore + 1),
                        history.map { it.value },
                        history.map { entries[it.index] },
                    )
                val retained = prefix.toSet()
                prefix + restoredCanonical.filterNot { it in retained }
            } else {
                mergeRestoredEntries(displayedEntries, restoredItems, entries)
            }
        val shiftedCurrentIndex = restored.indexOf(current)
        displayedEntries = restored
        val currentIndex =
            if (isShuffled == removal.wasShuffled &&
                (
                    removal.autoAdvancedEntryKey?.let { current?.key == it }
                        ?: (currentIndexBeforeRestore == removal.currentIndexAfterRemoval)
                )
            ) {
                removal.previousCurrentIndex
            } else {
                shiftedCurrentIndex
            }.coerceIn(-1, restored.lastIndex)
        originalEntries = if (isShuffled) restoredCanonical else restored
        publishItems(currentIndex)
    }

    private fun mergeRestoredEntries(
        retained: List<Entry>,
        positions: List<IndexedQueueItem>,
        entries: List<Entry>,
    ): List<Entry> =
        buildList(retained.size + entries.size) {
            var retainedIndex = 0
            positions.withIndex().sortedBy { it.value.index }.forEach { (index, item) ->
                while (size < item.index && retainedIndex < retained.size) add(retained[retainedIndex++])
                add(entries[index])
            }
            while (retainedIndex < retained.size) add(retained[retainedIndex++])
        }

    fun removeSongs(
        songIds: Set<String>,
        keepCurrent: Boolean = true,
    ) {
        if (songIds.isEmpty()) return
        val current = displayedEntries.getOrNull(_currentIndex.value)
        val removed = displayedEntries.filter { it.song.id in songIds && (!keepCurrent || it !== current) }.toSet()
        if (removed.isEmpty()) return
        val successorIndex = displayedEntries.take(_currentIndex.value.coerceAtLeast(0)).count { it !in removed }
        displayedEntries = displayedEntries.filterNot { it in removed }
        originalEntries = originalEntries.filterNot { it in removed }
        publishItems(if (current in removed) successorIndex - 1 else displayedEntries.indexOf(current))
    }

    internal fun insertDiscoveries(after: Map<Long, SongItem>): Boolean {
        if (!isShuffled || after.isEmpty()) return false
        val ids = displayedEntries.mapTo(mutableSetOf()) { it.song.id }
        val additions = mutableListOf<Entry>()
        val mixed =
            buildList {
                displayedEntries.forEachIndexed { index, entry ->
                    add(entry)
                    val song = after[entry.key] ?: return@forEachIndexed
                    if (index < _currentIndex.value || entry.pinned || !ids.add(song.id)) return@forEachIndexed
                    val discovery = Entry(nextEntryKey++, song.copy(queueSourceTitle = QUEUE_SOURCE_SMART_SHUFFLE, queuePlaylistId = null))
                    additions.add(discovery)
                    add(discovery)
                }
            }
        if (additions.isEmpty()) return false
        originalEntries = originalEntries + additions
        displayedEntries = mixed
        publishItems(metadataOnly = true)
        return true
    }

    fun removePendingDiscoveries(): Boolean {
        val pending =
            displayedEntries
                .asSequence()
                .drop(_currentIndex.value + 1)
                .filter { it.song.queueSourceTitle == QUEUE_SOURCE_SMART_SHUFFLE }
                .toSet()
        if (pending.isEmpty()) return false
        displayedEntries = displayedEntries.filterNot { it in pending }
        originalEntries = originalEntries.filterNot { it in pending }
        publishItems()
        return true
    }

    fun restoreShuffleMode(enabled: Boolean) {
        if (!enabled) removePendingDiscoveries()
        isShuffled = enabled && displayedEntries.isNotEmpty()
        if (!isShuffled) shufflePending = false
        publishSnapshot()
    }

    fun toggleShuffle(
        preserveHistory: Boolean = true,
        legacyShuffle: Boolean = false,
    ) {
        if (displayedEntries.isEmpty()) return
        if (isShuffled) removePendingDiscoveries()
        shufflePending = false
        if (isShuffled && legacyShuffle) {
            val current = displayedEntries.getOrNull(_currentIndex.value)
            displayedEntries = originalEntries
            isShuffled = false
            publishItems(displayedEntries.indexOf(current))
            return
        }
        val prefix =
            if ((preserveHistory && !legacyShuffle) || isShuffled) {
                displayedEntries.take((_currentIndex.value + 1).coerceAtLeast(0))
            } else {
                listOfNotNull(displayedEntries.getOrNull(_currentIndex.value))
            }
        val retained = prefix.toSet()
        val upcoming = originalEntries.filterNot { it in retained }
        isShuffled = !isShuffled
        displayedEntries =
            prefix +
            if (isShuffled) {
                val (recommendations, explicit) = upcoming.partition { it.song.queueSourceTitle.isRecommendationGeneratedQueueSource() }
                explicit.shuffled() + recommendations
            } else {
                val unpinned = upcoming.filterNot { it.pinned }.iterator()
                displayedEntries.drop(prefix.size).map { if (it.pinned) it else unpinned.next() }
            }
        if (!isShuffled) originalEntries = displayedEntries
        publishItems(prefix.lastIndex)
    }

    /** Stage an Android shuffle without moving the active item or drawing a second random order. */
    fun beginShuffle(preserveHistory: Boolean) {
        if (displayedEntries.isEmpty() || isShuffled) return
        val current = displayedEntries.getOrNull(_currentIndex.value)
        if (!preserveHistory && current != null) {
            displayedEntries = listOf(current) + displayedEntries.filterNot { it === current }
        }
        isShuffled = true
        shufflePending = true
        publishItems(if (!preserveHistory && current != null) 0 else _currentIndex.value)
    }

    internal fun applyShuffleOrder(
        expected: MusicQueueSnapshot,
        order: IntArray,
        cycle: Boolean,
    ): Boolean {
        if (expected !== _snapshots.value || expected.undoIdentity !== queueIdentity || order.size != displayedEntries.size) return false
        val before = displayedEntries
        val ordered = order.map(displayedEntries::get)
        if (cycle && ordered.any { it.song.queueSourceTitle != QUEUE_SOURCE_SMART_SHUFFLE }) {
            displayedEntries = ordered.filterNot { it.song.queueSourceTitle == QUEUE_SOURCE_SMART_SHUFFLE }
            originalEntries = originalEntries.filterNot { it.song.queueSourceTitle == QUEUE_SOURCE_SMART_SHUFFLE }
        } else {
            displayedEntries = ordered
        }
        shufflePending = false
        isShuffled = true
        publishItems(if (cycle) 0 else expected.currentIndex)
        if (cycle) previousCycle = before
        return true
    }

    fun revisitCycle(backward: Boolean): Boolean {
        val target = (if (backward) previousCycle else nextCycle) ?: return false
        val before = displayedEntries
        originalEntries = originalEntries.filterNot { it.song.queueSourceTitle == QUEUE_SOURCE_SMART_SHUFFLE } +
            target.filter { it.song.queueSourceTitle == QUEUE_SOURCE_SMART_SHUFFLE }
        displayedEntries = target
        publishItems(if (backward) target.lastIndex else 0)
        if (backward) nextCycle = before else previousCycle = before
        return true
    }

    private fun publishItems(
        index: Int = _currentIndex.value,
        metadataOnly: Boolean = false,
    ) {
        if (!metadataOnly) {
            previousCycle = null
            nextCycle = null
        }
        val entries = displayedEntries.map { it.publish() }
        _items.value = entries.map { it.song }
        _currentIndex.value = index
        _state.value = MusicQueueState(entries, index)
        val originalIndices = originalEntries.withIndex().associate { it.value to it.index }
        _snapshots.value =
            MusicQueueSnapshot(
                displayedItems = _items.value,
                originalItems = originalEntries.map { it.song },
                originalIndices = displayedEntries.map(originalIndices::getValue),
                pinnedOriginalIndices = originalEntries.indices.filterTo(mutableSetOf()) { originalEntries[it].pinned },
                shufflePending = shufflePending,
                currentIndex = index,
                isShuffled = isShuffled,
                recommendationsSongsOnly = recommendationsSongsOnly,
            ).also {
                it.undoIdentity = queueIdentity
                it.displayedEntryKeys = displayedEntries.map { entry -> entry.key }
            }
    }

    private fun publishSnapshot() {
        _snapshots.value =
            _snapshots.value.copy(currentIndex = _currentIndex.value, isShuffled = isShuffled, shufflePending = shufflePending).also {
                it.undoIdentity = queueIdentity
                it.displayedEntryKeys = displayedEntries.map { entry -> entry.key }
            }
    }
}

private fun <T> List<T>.hasSameOccurrencesAs(other: List<T>): Boolean =
    size == other.size && groupingBy { it }.eachCount() == other.groupingBy { it }.eachCount()

@Serializable
data class MusicQueueSnapshot(
    val displayedItems: List<SongItem> = emptyList(),
    val originalItems: List<SongItem> = emptyList(),
    val currentIndex: Int = -1,
    val isShuffled: Boolean = false,
    val originalIndices: List<Int> = emptyList(),
    val recommendationsSongsOnly: Boolean = false,
    val pinnedOriginalIndices: Set<Int> = emptySet(),
    val shufflePending: Boolean = false,
) {
    @Transient
    internal var undoIdentity: Any? = null

    @Transient
    internal var displayedEntryKeys: List<Long>? = null

    fun forRestore(rememberShuffle: Boolean): MusicQueueSnapshot {
        val canonical = originalItems.takeIf { it.hasSameOccurrencesAs(displayedItems) } ?: displayedItems
        val indices =
            originalIndices.takeIf { indices ->
                canonical === originalItems && indices.size == displayedItems.size &&
                    indices.toSet().size == canonical.size &&
                    indices.indices.all { canonical.getOrNull(indices[it]) == displayedItems[it] }
            } ?: run {
                val occurrences = canonical.withIndex().groupBy({ it.value }, { it.index }).mapValues { ArrayDeque(it.value) }
                displayedItems.map { occurrences.getValue(it).removeFirst() }
            }
        val index = currentIndex.coerceIn(-1, displayedItems.lastIndex)
        if (!rememberShuffle && isShuffled && displayedItems.isNotEmpty()) {
            val prefix = indices.take(index + 1)
            val retained = prefix.toSet()
            val pending = canonical.indices.filterNot { it in retained || it in pinnedOriginalIndices }.iterator()
            val orderedIndices = prefix + indices.drop(prefix.size).map { if (it in pinnedOriginalIndices) it else pending.next() }
            val ordered = orderedIndices.map(canonical::get)
            return copy(
                displayedItems = ordered,
                originalItems = ordered,
                originalIndices = canonical.indices.toList(),
                pinnedOriginalIndices = orderedIndices.indices.filterTo(mutableSetOf()) { orderedIndices[it] in pinnedOriginalIndices },
                currentIndex = index,
                isShuffled = false,
                shufflePending = false,
            ).also {
                it.undoIdentity = undoIdentity
                it.displayedEntryKeys = keysForOriginalIndices(orderedIndices)
            }
        }
        return copy(
            originalItems = canonical,
            originalIndices = indices,
            currentIndex = index,
            isShuffled =
                isShuffled && displayedItems.isNotEmpty(),
        ).also {
            it.undoIdentity = undoIdentity
            it.displayedEntryKeys = keysForOriginalIndices(indices)
        }
    }

    private fun keysForOriginalIndices(indices: List<Int>): List<Long>? {
        val keys = displayedEntryKeys?.takeIf { it.size == displayedItems.size } ?: return null
        if (originalIndices.size != keys.size) return null
        val keyByOriginalIndex =
            originalIndices.withIndex().associate { (displayedIndex, originalIndex) ->
                originalIndex to
                    keys[displayedIndex]
            }
        return indices.mapNotNull(keyByOriginalIndex::get)
    }
}

data class IndexedQueueItem(
    val index: Int,
    val song: SongItem,
)

data class QueueRemoval(
    val items: List<IndexedQueueItem>,
    val originalItems: List<IndexedQueueItem>,
    val previousCurrentIndex: Int,
    val currentIndexAfterRemoval: Int,
    val wasShuffled: Boolean,
) {
    internal var undoIdentity: Any? = null
    internal var autoAdvancedEntryKey: Long? = null
    internal var pinned: Set<Int> = emptySet()
}
