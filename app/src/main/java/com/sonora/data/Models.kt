package com.sonora.data

/** A single track on an album. */
data class Track(
    val number: Int,
    val title: String,
    val durationMs: Long,
    /** Content URI string for real (M5) tracks; null for mock/demo tracks. */
    val uri: String? = null,
    /**
     * Canonical liked/history key for virtual-queue tracks (M12), so
     * hearts and playlists resolve against the library album instead
     * of the queue. Null everywhere else.
     */
    val originKey: String? = null,
    /**
     * Performing artist for this track. Set on MediaStore rows (which
     * vary inside compilation albums) and virtual-queue tracks (which
     * span albums); null elsewhere, where the album artist applies.
     */
    val artist: String? = null,
    /** Folder the file sits in, like "Music/Metal/Tool"; null when unknown. */
    val folder: String? = null,
    /** The library album a queue track comes from, for album shuffle; null on album tracks. */
    val albumId: String? = null,
    /**
     * A favorite part ([com.sonora.nowplaying.FavoriteParts]): play from
     * [partStartMs] and move on at [partEndMs]. 0 end means the whole song.
     */
    val partStartMs: Long = 0L,
    val partEndMs: Long = 0L,
    /** Disc of a multi-disc album; 0 when the file doesn't say. */
    val disc: Int = 0,
) {
    val isPart: Boolean get() = partEndMs > partStartMs
}

/** An album in the library (mock for M1 demo, MediaStore-backed for M5). */
data class Album(
    val id: String,
    val title: String,
    val artist: String,
    val year: Int,
    val label: String,
    val tracks: List<Track>,
    /** Stable seed driving procedural artwork and derived details. */
    val artSeed: Long,
    /** Content URI string used to load embedded art; null for mock albums. */
    val artUri: String? = null,
    /**
     * When the album landed on the device, epoch seconds: the newest
     * track's MediaStore DATE_ADDED. 0 when unknown (queues, snapshots).
     */
    val addedAt: Long = 0L,
) {
    val totalDurationMs: Long get() = tracks.sumOf { it.durationMs }

    /** True when every track points at a real playable file. */
    val isReal: Boolean get() = tracks.isNotEmpty() && tracks.all { it.uri != null }

    /** Year for display; real files often have no year tag. */
    val displayYear: String get() = if (year > 0) year.toString() else "----"
}

/** 184_000 -> "3:04". */
fun Long.toMinSec(): String {
    val totalSeconds = (this / 1000).coerceAtLeast(0)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "$minutes:%02d".format(seconds)
}
