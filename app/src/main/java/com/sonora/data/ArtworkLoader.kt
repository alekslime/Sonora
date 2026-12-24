package com.sonora.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.util.Size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/**
 * Requested cover sizes, in pixels on the long edge. Every request is
 * rounded up to one of these buckets, so a 52dp row and a 64dp row
 * share one bitmap instead of decoding twice.
 */
object ArtSize {
    /** List rows, mini-player, small cards. */
    const val THUMB = 192
    /** Grid tiles and shelf cards. */
    const val CARD = 384
    /** Album hero and Now Playing cover. */
    const val HERO = 768

    fun bucket(px: Int): Int = when {
        px <= THUMB -> THUMB
        px <= CARD -> CARD
        else -> HERO
    }
}

/**
 * Artwork pipeline. Real albums load their embedded cover; anything
 * without usable art (mock albums, missing tags, revoked permission)
 * falls back to deterministic procedural covers.
 *
 * Performance notes, since covers drive most of the scrolling cost:
 * - The system's cached MediaStore thumbnail is tried first (API 29+),
 *   which is far cheaper than opening the file with a retriever.
 * - Embedded pictures decode with inSampleSize, never at full size.
 * - The cache is bounded by bytes (1/8 of the heap), not by count, so
 *   a long list of thumbnails stays resident while scrolling back.
 * - Concurrent requests for one cover share a single load, and loads
 *   run on a small pool so a fling cannot spawn dozens of decoders.
 * - Accent colours and pre-blurred backdrops are computed once per
 *   album off the main thread and cached next to the bitmaps.
 */
object ArtworkCache {
    private const val MAX_BACKDROPS = 8
    private const val BACKDROP_PX = 160
    private const val BACKDROP_BLUR_RADIUS = 5

    private val cacheBytes: Int =
        (Runtime.getRuntime().maxMemory() / 8).coerceIn(16L * 1024 * 1024, 96L * 1024 * 1024).toInt()

    private val cache = object : LruCache<String, ImageBitmap>(cacheBytes) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height * 4
    }
    private val backdrops = LruCache<String, ImageBitmap>(MAX_BACKDROPS)
    private val accents = ConcurrentHashMap<String, Color>()
    private val noAccent: MutableSet<String> = ConcurrentHashMap.newKeySet()

    /** Albums known to have no embedded art: skip straight to procedural. */
    private val noArt: MutableSet<String> = ConcurrentHashMap.newKeySet()

    private val inFlight = ConcurrentHashMap<String, Deferred<ImageBitmap>>()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val loaderDispatcher = Dispatchers.IO.limitedParallelism(4)
    private val scope = CoroutineScope(SupervisorJob() + loaderDispatcher)

    fun get(albumId: String, sizePx: Int): ImageBitmap? =
        cache.get(key(albumId, ArtSize.bucket(sizePx)))

    /** Cached cover or a shared in-flight load of it. Never throws. */
    suspend fun load(context: Context, album: Album, sizePx: Int): ImageBitmap {
        val bucket = ArtSize.bucket(sizePx)
        val key = key(album.id, bucket)
        cache.get(key)?.let { return it }
        val appContext = context.applicationContext
        val fresh = CompletableDeferred<ImageBitmap>()
        val existing = inFlight.putIfAbsent(key, fresh)
        if (existing != null) return existing.await()
        scope.launch {
            val art = try {
                decode(appContext, album, bucket)
            } catch (_: Throwable) {
                ArtworkGenerator.generate(album.artSeed, bucket).asImageBitmap()
            }
            cache.put(key, art)
            inFlight.remove(key)
            fresh.complete(art)
        }
        return fresh.await()
    }

    /** Blocking variant for callers already on a worker thread. */
    fun getOrLoad(context: Context, album: Album, sizePx: Int): ImageBitmap {
        val bucket = ArtSize.bucket(sizePx)
        val key = key(album.id, bucket)
        cache.get(key)?.let { return it }
        val art = decode(context.applicationContext, album, bucket)
        cache.put(key, art)
        return art
    }

    private fun decode(context: Context, album: Album, bucket: Int): ImageBitmap {
        val bitmap = loadRealBitmap(context, album, bucket)
            ?: ArtworkGenerator.generate(album.artSeed, bucket)
        return bitmap.asImageBitmap()
    }

    /**
     * Vivid cover colour for tints, or null for grey art. Computed from
     * the thumbnail once per album and cached; null while unknown.
     */
    fun cachedAccent(albumId: String): Color? = accents[albumId]

    fun accentKnown(albumId: String): Boolean = accents.containsKey(albumId) || albumId in noAccent

    suspend fun accent(context: Context, album: Album): Color? {
        accents[album.id]?.let { return it }
        if (album.id in noAccent) return null
        val thumb = load(context, album, ArtSize.THUMB)
        val color = vibrantColor(thumb) ?: averageColor(thumb)
        if (color != null) accents[album.id] = color else noAccent += album.id
        return color
    }

    /**
     * Small pre-blurred cover for full-bleed backdrops. The blur runs
     * once per album off-thread and is cached, keeping the GPU blur
     * out of the frame path on every API level.
     */
    fun getBackdrop(context: Context, album: Album): ImageBitmap {
        backdrops.get(album.id)?.let { return it }
        val bitmap = loadRealBitmap(context.applicationContext, album, BACKDROP_PX)
            ?: ArtworkGenerator.generate(album.artSeed, BACKDROP_PX)
        val art = blurBitmap(bitmap, BACKDROP_BLUR_RADIUS).asImageBitmap()
        backdrops.put(album.id, art)
        return art
    }

    fun evictAll() {
        cache.evictAll()
        backdrops.evictAll()
        accents.clear()
        noAccent.clear()
        noArt.clear()
    }

    private fun key(albumId: String, bucket: Int) = "$albumId@$bucket"

    /** Real cover for [album] scaled to about [sizePx], or null. */
    private fun loadRealBitmap(context: Context, album: Album, sizePx: Int): Bitmap? {
        val artUri = album.artUri ?: return null
        if (album.id in noArt) return null
        val uri = Uri.parse(artUri)
        val bitmap = systemThumbnail(context, uri, sizePx) ?: embeddedBitmap(context, uri, sizePx)
        if (bitmap == null) noArt += album.id
        return bitmap?.let(::trimLetterbox)
    }

    /**
     * Covers taken from video frames often carry black letterbox bars,
     * which show up as a dark band across the top of the hero and the
     * player. Cut them off when both opposite edges agree.
     */
    private fun trimLetterbox(bitmap: Bitmap): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w < 16 || h < 16) return bitmap
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val crop = letterboxCrop(pixels, w, h) ?: return bitmap
        return Bitmap.createBitmap(bitmap, crop[0], crop[1], crop[2] - crop[0], crop[3] - crop[1])
    }

    /** MediaStore's own cached thumbnail; cheap when the system has it. */
    private fun systemThumbnail(context: Context, uri: Uri, sizePx: Int): Bitmap? {
        if (Build.VERSION.SDK_INT < 29) return null
        return try {
            val thumb = context.contentResolver.loadThumbnail(uri, Size(sizePx, sizePx), null)
            scaleDown(thumb, sizePx)
        } catch (_: Exception) {
            null
        }
    }

    private fun embeddedBitmap(context: Context, uri: Uri, sizePx: Int): Bitmap? {
        val bytes = embeddedBytes(context, uri) ?: return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val longest = maxOf(bounds.outWidth, bounds.outHeight)
        if (longest <= 0) return null
        var sample = 1
        while (longest / (sample * 2) >= sizePx) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: return null
        return scaleDown(decoded, sizePx)
    }

    private fun embeddedBytes(context: Context, uri: Uri): ByteArray? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            retriever.embeddedPicture
        } catch (_: Exception) {
            null
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
                // Already gone; nothing to do.
            }
        }
    }

    /**
     * Two-pass separable box blur (a cheap gaussian stand-in) over ARGB
     * pixels with clamped edges. Fast enough at backdrop size to run
     * once per album on a worker thread.
     */
    private fun blurBitmap(src: Bitmap, radius: Int): Bitmap {
        val w = src.width
        val h = src.height
        val input = IntArray(w * h)
        src.getPixels(input, 0, w, 0, 0, w, h)
        val output = IntArray(w * h)
        repeat(2) {
            blurPass(input, output, w, h, radius, horizontal = true)
            blurPass(output, input, w, h, radius, horizontal = false)
        }
        // Even passes land back in `input`.
        return Bitmap.createBitmap(input, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun blurPass(
        src: IntArray,
        dst: IntArray,
        w: Int,
        h: Int,
        radius: Int,
        horizontal: Boolean,
    ) {
        for (y in 0 until h) {
            for (x in 0 until w) {
                var a = 0
                var r = 0
                var g = 0
                var b = 0
                var n = 0
                for (d in -radius..radius) {
                    val xx = if (horizontal) (x + d).coerceIn(0, w - 1) else x
                    val yy = if (horizontal) y else (y + d).coerceIn(0, h - 1)
                    val color = src[yy * w + xx]
                    a += color ushr 24
                    r += (color shr 16) and 0xFF
                    g += (color shr 8) and 0xFF
                    b += color and 0xFF
                    n++
                }
                dst[y * w + x] = (a / n shl 24) or (r / n shl 16) or (g / n shl 8) or (b / n)
            }
        }
    }

    private fun scaleDown(bitmap: Bitmap, sizePx: Int): Bitmap {
        val longest = maxOf(bitmap.width, bitmap.height)
        if (longest <= sizePx) return bitmap
        val scale = sizePx.toFloat() / longest
        return Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * scale).toInt().coerceAtLeast(1),
            (bitmap.height * scale).toInt().coerceAtLeast(1),
            true,
        )
    }
}

/**
 * Remembers an album cover, loading it asynchronously on first use.
 * Returns null while loading so callers can show a placeholder. Pass
 * [ArtSize.THUMB] for rows: it is several times cheaper than the hero.
 */
@Composable
fun rememberAlbumArtwork(album: Album, sizePx: Int = ArtSize.HERO): ImageBitmap? {
    val context = LocalContext.current
    val bucket = ArtSize.bucket(sizePx)
    var art by remember(album.id, bucket) { mutableStateOf(ArtworkCache.get(album.id, bucket)) }
    if (art == null) {
        LaunchedEffect(album.id, bucket) {
            art = ArtworkCache.load(context, album, bucket)
        }
    }
    return art
}

/**
 * Remembers the cover's accent colour (vivid hue, else the average).
 * Null while it is being computed.
 */
@Composable
fun rememberAlbumAccent(album: Album): Color? {
    val context = LocalContext.current
    var accent by remember(album.id) { mutableStateOf(ArtworkCache.cachedAccent(album.id)) }
    if (accent == null && !ArtworkCache.accentKnown(album.id)) {
        LaunchedEffect(album.id) {
            accent = ArtworkCache.accent(context, album)
        }
    }
    return accent
}

/**
 * Average cover color, sampled on a stride. Pure over the pixels.
 */
fun averageColor(art: ImageBitmap): Color {
    val w = art.width
    val h = art.height
    if (w <= 0 || h <= 0) return Color.Gray
    val pixels = IntArray(w * h)
    art.readPixels(pixels, 0, 0, w, h)
    var r = 0L
    var g = 0L
    var b = 0L
    var n = 0L
    val stride = 8
    for (y in 0 until h step stride) {
        for (x in 0 until w step stride) {
            val color = pixels[y * w + x]
            r += (color shr 16) and 0xFF
            g += (color shr 8) and 0xFF
            b += color and 0xFF
            n++
        }
    }
    if (n == 0L) return Color.Gray
    return Color((r / n).toInt(), (g / n).toInt(), (b / n).toInt())
}

/**
 * Most vivid cover colour, for accents that follow the album. Buckets
 * pixels by hue weighted by saturation x brightness, averages the winning
 * bucket and lifts it into a range that reads on glass. Null for
 * grayscale or near-black art. Pure over ARGB pixels.
 */
fun vibrantFromPixels(pixels: IntArray): Color? {
    val buckets = 12
    val weight = FloatArray(buckets)
    val sumR = FloatArray(buckets)
    val sumG = FloatArray(buckets)
    val sumB = FloatArray(buckets)
    for (px in pixels) {
        val r = ((px shr 16) and 0xFF) / 255f
        val g = ((px shr 8) and 0xFF) / 255f
        val b = (px and 0xFF) / 255f
        val max = maxOf(r, g, b)
        val min = minOf(r, g, b)
        val delta = max - min
        if (max < 0.2f || delta <= 0f) continue
        val sat = delta / max
        if (sat < 0.25f) continue
        val hue = when (max) {
            r -> ((g - b) / delta + 6f) % 6f
            g -> (b - r) / delta + 2f
            else -> (r - g) / delta + 4f
        } * 60f
        val bucket = ((hue / 360f) * buckets).toInt().coerceIn(0, buckets - 1)
        val w = sat * max
        weight[bucket] += w
        sumR[bucket] += r * w
        sumG[bucket] += g * w
        sumB[bucket] += b * w
    }
    var best = -1
    for (i in 0 until buckets) {
        if (weight[i] > 0f && (best < 0 || weight[i] > weight[best])) best = i
    }
    if (best < 0) return null
    val r = sumR[best] / weight[best]
    val g = sumG[best] / weight[best]
    val b = sumB[best] / weight[best]
    // Lift toward a bright, saturated accent: scale so the peak channel is 0.9.
    val peak = maxOf(r, g, b).coerceAtLeast(0.001f)
    val scale = 0.9f / peak
    return Color(
        (r * scale).coerceIn(0f, 1f),
        (g * scale).coerceIn(0f, 1f),
        (b * scale).coerceIn(0f, 1f),
    )
}

/** [vibrantFromPixels] over a cover bitmap, sampled on a stride. */
fun vibrantColor(art: ImageBitmap): Color? {
    val w = art.width
    val h = art.height
    if (w <= 0 || h <= 0) return null
    val pixels = IntArray(w * h)
    art.readPixels(pixels, 0, 0, w, h)
    val stride = 4
    val sampled = IntArray(((w + stride - 1) / stride) * ((h + stride - 1) / stride))
    var n = 0
    for (y in 0 until h step stride) {
        for (x in 0 until w step stride) {
            sampled[n++] = pixels[y * w + x]
        }
    }
    return vibrantFromPixels(sampled.copyOf(n))
}

/**
 * Remembers the pre-blurred backdrop bitmap, loading it off-thread on
 * first use. Null while loading; callers keep their gradient wash.
 */
@Composable
fun rememberBackdropArtwork(album: Album): ImageBitmap? {
    val context = LocalContext.current
    var art by remember(album.id) { mutableStateOf<ImageBitmap?>(null) }
    if (art == null) {
        LaunchedEffect(album.id) {
            art = kotlinx.coroutines.withContext(Dispatchers.IO) {
                ArtworkCache.getBackdrop(context, album)
            }
        }
    }
    return art
}

/**
 * Letterbox (top and bottom) or pillarbox (left and right) bands in a
 * cover, as a crop rect [left, top, right, bottom], or null to keep it
 * whole. A band is a run of edge rows (or columns) that are almost all
 * near-black. Only matched pairs count: both opposite bands must exist
 * and be about the same size, so dark artwork with a black sky or a
 * black floor is left alone. Pure over ARGB pixels.
 */
internal fun letterboxCrop(pixels: IntArray, w: Int, h: Int): IntArray? {
    fun dark(px: Int): Boolean {
        val r = (px shr 16) and 0xFF
        val g = (px shr 8) and 0xFF
        val b = px and 0xFF
        return maxOf(r, g, b) <= 36
    }
    fun rowDark(y: Int, x0: Int, x1: Int): Boolean {
        var n = 0
        for (x in x0 until x1) if (dark(pixels[y * w + x])) n++
        return n >= (x1 - x0) * 0.97f
    }
    fun colDark(x: Int, y0: Int, y1: Int): Boolean {
        var n = 0
        for (y in y0 until y1) if (dark(pixels[y * w + x])) n++
        return n >= (y1 - y0) * 0.97f
    }
    fun paired(a: Int, b: Int, size: Int): Boolean {
        val min = maxOf(2, (size * 0.01f).toInt())
        val slack = maxOf(4, (size * 0.04f).toInt())
        return a >= min && b >= min && kotlin.math.abs(a - b) <= slack && size - a - b >= size * 0.3f
    }

    var top = 0
    while (top < h && rowDark(top, 0, w)) top++
    if (top == h) return null // all dark: nothing to frame
    var bottom = 0
    while (bottom < h - top && rowDark(h - 1 - bottom, 0, w)) bottom++
    var t = 0
    var b = h
    if (paired(top, bottom, h)) {
        t = top
        b = h - bottom
    }

    var left = 0
    while (left < w && colDark(left, t, b)) left++
    var right = 0
    while (right < w - left && colDark(w - 1 - right, t, b)) right++
    var l = 0
    var r = w
    if (paired(left, right, w)) {
        l = left
        r = w - right
    }

    if (t == 0 && b == h && l == 0 && r == w) return null
    // Step a hair inside, past the soft edge compression leaves behind.
    val insetY = if (t > 0) maxOf(1, h / 200) else 0
    val insetX = if (l > 0) maxOf(1, w / 200) else 0
    return intArrayOf(l + insetX, t + insetY, r - insetX, b - insetY)
}
