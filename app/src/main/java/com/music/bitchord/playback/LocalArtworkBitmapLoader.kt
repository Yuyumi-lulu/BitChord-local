package com.music.bitchord.playback

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.util.Size
import androidx.annotation.OptIn
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import com.google.common.util.concurrent.ListenableFuture
import com.music.bitchord.data.model.NOTIFICATION_ART_PX
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.guava.future

/**
 * Strips the trailing `/albumart` segment from a MediaStore track artwork URI
 * (`content://media/.../audio/media/<id>/albumart` → `content://media/.../audio/media/<id>`)
 * so `loadThumbnail` and `MediaMetadataRetriever` can read the underlying audio file.
 */
internal fun stripAlbumArtSuffix(uriString: String): String =
    if (uriString.endsWith("/albumart")) uriString.removeSuffix("/albumart") else uriString

/**
 * Computes a power-of-two `BitmapFactory.Options.inSampleSize` so decoded artwork
 * stays compact around [targetMaxPx] without upscaling or blowing past Binder limits.
 */
internal fun computeSampleSize(width: Int, height: Int, targetMaxPx: Int = NOTIFICATION_ART_PX): Int {
    if (width <= 0 || height <= 0 || targetMaxPx <= 0) return 1
    var sample = 1
    val longest = maxOf(width, height)
    while (longest / (sample * 2) >= targetMaxPx) {
        sample *= 2
    }
    return sample
}

/**
 * Resolves the local playback URI for a `MediaItem` received across Binder from an
 * external controller (Android Auto / Assistant / Bluetooth voice).
 */
internal fun resolveExternalMediaItemUri(localUri: String?, mediaId: String): String? {
    val explicit = localUri?.takeIf { it.isNotBlank() }
    if (explicit != null) return explicit
    return mediaId.takeIf { it.startsWith("content://") || it.startsWith("file://") }
}

/**
 * Local-first [BitmapLoader] for Media3's `MediaSession` and notification provider.
 *
 * Reads the artwork URI directly first, then falls back to `ContentResolver.loadThumbnail`
 * (API 29+) and `MediaMetadataRetriever.embeddedPicture` for formats or OEM MediaStore
 * implementations where `.../audio/media/<id>/albumart` fails. Bitmaps are downscaled to
 * [maxSizePx] and held in a bounded in-memory [LruCache] for snappy track transitions.
 */
@OptIn(UnstableApi::class)
internal class LocalArtworkBitmapLoader(
    context: Context,
    private val scope: CoroutineScope,
    private val maxSizePx: Int = NOTIFICATION_ART_PX,
) : BitmapLoader {

    private val appContext = context.applicationContext
    private val resolver: ContentResolver = appContext.contentResolver

    private val cache = object : LruCache<String, Bitmap>(CACHE_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }

    override fun supportsMimeType(mimeType: String): Boolean =
        mimeType.startsWith("image/", ignoreCase = true)

    override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> =
        scope.future(Dispatchers.IO) {
            decodeSampled(data, maxSizePx)
                ?: throw IllegalStateException("Unable to decode artwork byte array")
        }

    override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> =
        scope.future(Dispatchers.IO) {
            val key = uri.toString()
            cache.get(key)?.takeUnless { it.isRecycled }?.let { return@future it }

            val bitmap = loadFromStream(uri)
                ?: loadFromThumbnail(uri)
                ?: loadFromRetriever(uri)
                ?: throw IllegalStateException("Unable to load artwork for $uri")

            cache.put(key, bitmap)
            bitmap
        }

    private fun loadFromStream(uri: Uri): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        } ?: return null
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, maxSizePx)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        }
    }.getOrNull()

    private fun loadFromThumbnail(uri: Uri): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val target = Uri.parse(stripAlbumArtSuffix(uri.toString()))
        if (target.scheme != ContentResolver.SCHEME_CONTENT) return null
        return runCatching {
            resolver.loadThumbnail(target, Size(maxSizePx, maxSizePx), null)
        }.getOrNull()
    }

    private fun loadFromRetriever(uri: Uri): Bitmap? {
        val target = Uri.parse(stripAlbumArtSuffix(uri.toString()))
        if (target.scheme != ContentResolver.SCHEME_CONTENT && target.scheme != ContentResolver.SCHEME_FILE) {
            return null
        }
        return runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(appContext, target)
                val embedded = retriever.embeddedPicture ?: return null
                decodeSampled(embedded, maxSizePx)
            } finally {
                retriever.release()
            }
        }.getOrNull()
    }

    private fun decodeSampled(data: ByteArray, targetMaxPx: Int): Bitmap? {
        if (data.isEmpty()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val opts = BitmapFactory.Options().apply {
            inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, targetMaxPx)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeByteArray(data, 0, data.size, opts)
    }

    private companion object {
        const val CACHE_BYTES = 4 * 1024 * 1024
    }
}
