package com.sonora.data

import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The scanned library, shared by the app and the playback service. The
 * app publishes every scan here; Android Auto, which can start the service
 * with no screen open, scans on first use instead.
 */
object LibraryHolder {
    @Volatile
    var albums: List<Album>? = null
        private set

    private val mutex = Mutex()

    fun publish(scanned: List<Album>) {
        albums = scanned
    }

    /** The library, scanning once if nothing has been published yet. Empty without permission. */
    suspend fun get(context: Context): List<Album> {
        albums?.let { return it }
        return mutex.withLock {
            albums?.let { return@withLock it }
            val app = context.applicationContext
            if (ContextCompat.checkSelfPermission(app, audioLibraryPermission()) != PackageManager.PERMISSION_GRANTED) {
                return@withLock emptyList()
            }
            // A failed scan is not kept, so the next caller tries again.
            MediaLibrary.scanLibrary(app.contentResolver)?.also { albums = it } ?: emptyList()
        }
    }
}
