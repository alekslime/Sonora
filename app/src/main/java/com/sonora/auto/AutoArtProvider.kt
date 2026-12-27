package com.sonora.auto

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.graphics.Bitmap
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.compose.ui.graphics.asAndroidBitmap
import com.sonora.data.Album
import com.sonora.data.ArtworkCache
import com.sonora.data.LibraryHolder
import java.io.File
import java.io.FileNotFoundException

/**
 * Album covers for the car's browser. Covers live inside the audio files,
 * which the car cannot read, so this serves them as JPEGs by album id.
 * Only the car and system apps may read them, and only albums in the
 * library: it never turns into a way around the audio permission.
 */
class AutoArtProvider : ContentProvider() {

    companion object {
        private const val SIZE_PX = 480
        private val READERS = setOf(
            "com.google.android.projection.gearhead", // Android Auto
            "com.android.car.media", // cars with Android built in
            "com.google.android.carassistant",
            "com.android.systemui",
        )

        fun uriFor(context: Context, album: Album): Uri = Uri.Builder()
            .scheme("content")
            .authority("${context.packageName}.art")
            .appendPath("album")
            .appendPath(album.id)
            .build()
    }

    override fun onCreate() = true

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val context = context ?: throw FileNotFoundException()
        val caller = callingPackage
        if (caller != context.packageName && caller !in READERS) throw SecurityException("Not for $caller")
        val albumId = uri.pathSegments.getOrNull(1) ?: throw FileNotFoundException()
        val album = LibraryHolder.albums?.firstOrNull { it.id == albumId } ?: throw FileNotFoundException()
        val dir = File(context.cacheDir, "auto-art").apply { mkdirs() }
        val file = File(dir, "${album.id.hashCode().toUInt()}-${album.artSeed.toULong()}.jpg")
        if (!file.exists()) {
            val bitmap = ArtworkCache.getOrLoad(context, album, SIZE_PX).asAndroidBitmap()
            val tmp = File(dir, file.name + ".tmp")
            tmp.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            tmp.renameTo(file)
        }
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun getType(uri: Uri) = "image/jpeg"
    override fun query(uri: Uri, p: Array<out String>?, s: String?, a: Array<out String>?, o: String?): Cursor? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, s: String?, a: Array<out String>?) = 0
    override fun update(uri: Uri, v: ContentValues?, s: String?, a: Array<out String>?) = 0
}
