package com.metrolist.shared.playback.shuffle

data class ShufflePreferences(
    val mode: ShuffleMode = ShuffleMode.INTELLIGENT,
    val avoidRecentlyPlayed: Boolean = true,
    val artistDiversity: Boolean = true,
    val discoveryInterval: Int = 4,
)

internal data class ShuffleCandidateCounts(
    val under50: Int = 30,
    val through200: Int = 20,
    val through500: Int = 15,
    val through2000: Int = 10,
    val large: Int = 5,
) {
    init {
        require(minOf(under50, through200, through500, through2000, large) > 0)
    }

    fun forSize(size: Int): Int =
        when {
            size < 50 -> under50
            size <= 200 -> through200
            size <= 500 -> through500
            size <= 2000 -> through2000
            else -> large
        }
}
