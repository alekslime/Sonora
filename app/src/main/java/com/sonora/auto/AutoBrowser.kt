package com.sonora.auto

import android.content.Context
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.MediaLibraryService.LibraryParams
import com.sonora.data.LibraryHolder
import com.sonora.nowplaying.LikedStore
import com.sonora.nowplaying.PlayHistory
import com.sonora.nowplaying.PlaylistsStore
import com.sonora.nowplaying.StoreBoot
import com.sonora.i18n.tr
import com.sonora.i18n.trCount
import com.sonora.R

/** Turns [AutoTree] nodes into the media items the car shows. */
@androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])
class AutoBrowser(private val context: Context) {

    companion object {
        // androidx.media content-style keys the car understands.
        private const val BROWSABLE_HINT = "android.media.browse.CONTENT_STYLE_BROWSABLE_HINT"
        private const val PLAYABLE_HINT = "android.media.browse.CONTENT_STYLE_PLAYABLE_HINT"
        private const val SEARCH_SUPPORTED = "android.media.browse.SEARCH_SUPPORTED"
        private const val STYLE_LIST = 1
        private const val STYLE_GRID = 2
    }

    suspend fun source(): AutoSource {
        StoreBoot.ensure(context)
        val albums = LibraryHolder.get(context)
        return AutoSource(albums, LikedStore.liked, PlayHistory.entries, PlaylistsStore.lists)
    }

    fun rootItem(): MediaItem = MediaItem.Builder()
        .setMediaId(AutoTree.ROOT)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle("Spindle")
                .setIsBrowsable(true)
                .setIsPlayable(false)
                .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
                .build(),
        )
        .build()

    /** The car's words in the phone's language. */
    object Words : AutoWords {
        override val recent get() = tr(R.string.auto_recent)
        override val albums get() = tr(R.string.albums)
        override val artists get() = tr(R.string.artists)
        override val playlists get() = tr(R.string.playlists)
        override val likedSongs get() = tr(R.string.liked_songs)
        override val noMusic get() = tr(R.string.no_music_found)
        override val noMusicHint get() = tr(R.string.auto_no_music_hint)
        override val nothingPlayed get() = tr(R.string.nothing_played)
        override val nothingPlayedHint get() = tr(R.string.auto_nothing_played_hint)
        override fun shuffle(name: String) = tr(R.string.shuffle_x, name)
        override fun songCount(n: Int) = trCount(R.plurals.songs, n)
        override fun albumCount(n: Int) = trCount(R.plurals.albums, n)
    }

    init {
        AutoTree.words = Words
    }

    /** Root extras: lists by default, voice and text search on. */
    fun rootParams(): LibraryParams = LibraryParams.Builder()
        .setExtras(
            Bundle().apply {
                putBoolean(SEARCH_SUPPORTED, true)
                putInt(BROWSABLE_HINT, STYLE_LIST)
                putInt(PLAYABLE_HINT, STYLE_LIST)
            },
        )
        .build()

    fun item(node: AutoNode): MediaItem {
        val type = when {
            node.id.startsWith("album:") -> MediaMetadata.MEDIA_TYPE_ALBUM
            node.id.startsWith("artist:") -> MediaMetadata.MEDIA_TYPE_ARTIST
            node.id.startsWith("playlist:") || node.id == AutoTree.LIKED -> MediaMetadata.MEDIA_TYPE_PLAYLIST
            node.browsable -> MediaMetadata.MEDIA_TYPE_FOLDER_MIXED
            else -> MediaMetadata.MEDIA_TYPE_MUSIC
        }
        val meta = MediaMetadata.Builder()
            .setTitle(node.title)
            .setSubtitle(node.subtitle)
            .setArtist(node.subtitle)
            .setIsBrowsable(node.browsable)
            .setIsPlayable(node.playable)
            .setMediaType(type)
            .apply { node.artAlbum?.let { setArtworkUri(AutoArtProvider.uriFor(context, it)) } }
            .apply {
                if (node.grid) {
                    setExtras(Bundle().apply { putInt(BROWSABLE_HINT, STYLE_GRID) })
                }
            }
            .build()
        return MediaItem.Builder().setMediaId(node.id).setMediaMetadata(meta).build()
    }
}
