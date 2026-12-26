package com.example.data.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.model.AttachedMedia
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.UUID

object MediaAttachmentLoader {
    private const val MAX_IMAGE_DIM = 1400
    private const val MAX_INLINE_VIDEO_BYTES = 16L * 1024L * 1024L // 16 MB safety margin under 20 MB cap
    private const val MAX_KEYFRAMES = 5

    suspend fun loadImage(context: Context, uri: Uri): Result<AttachedMedia> = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val mimeType = resolver.getType(uri) ?: "image/jpeg"
            val name = queryDisplayName(context, uri) ?: "image.jpg"

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }

            var sampleSize = 1
            val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
            while (maxDim / sampleSize > MAX_IMAGE_DIM) {
                sampleSize *= 2
            }

            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                ?: return@withContext Result.failure(IllegalStateException("Unable to decode image."))

            val baos = ByteArrayOutputStream()
            decoded.compress(Bitmap.CompressFormat.JPEG, 85, baos)
            val bytes = baos.toByteArray()

            Result.success(
                AttachedMedia(
                    id = UUID.randomUUID().toString(),
                    uriString = uri.toString(),
                    mimeType = if (mimeType.startsWith("image/")) "image/jpeg" else mimeType,
                    isVideo = false,
                    displayName = name,
                    sizeBytes = bytes.size.toLong(),
                    bytes = bytes,
                    previewBitmap = decoded
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun loadVideo(context: Context, uri: Uri): Result<AttachedMedia> = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val mimeType = resolver.getType(uri) ?: "video/mp4"
            val name = queryDisplayName(context, uri) ?: "video.mp4"
            val size = queryFileSize(context, uri)

            val retriever = MediaMetadataRetriever()
            var durationMs = 0L
            val frames = mutableListOf<Bitmap>()
            try {
                retriever.setDataSource(context, uri)
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L
                val durationUs = durationMs * 1000L
                if (durationUs > 0L) {
                    val step = durationUs / (MAX_KEYFRAMES + 1)
                    for (i in 1..MAX_KEYFRAMES) {
                        val frame = retriever.getFrameAtTime(step * i, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        if (frame != null) {
                            frames.add(scaleBitmap(frame, 800))
                        }
                    }
                } else {
                    retriever.getFrameAtTime(0L)?.let { frames.add(scaleBitmap(it, 800)) }
                }
            } finally {
                try { retriever.release() } catch (_: Exception) {}
            }

            // Read full video bytes only if safely under inline size limit (enables audio+video analysis)
            val inlineBytes = if (size in 1..MAX_INLINE_VIDEO_BYTES) {
                resolver.openInputStream(uri)?.use { it.readBytes() }
            } else {
                null
            }

            Result.success(
                AttachedMedia(
                    id = UUID.randomUUID().toString(),
                    uriString = uri.toString(),
                    mimeType = mimeType,
                    isVideo = true,
                    displayName = name,
                    sizeBytes = size,
                    bytes = inlineBytes,
                    durationMs = durationMs,
                    previewBitmap = frames.firstOrNull(),
                    extractedFrames = frames
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun scaleBitmap(src: Bitmap, maxDim: Int): Bitmap {
        val largest = maxOf(src.width, src.height)
        if (largest <= maxDim) return src
        val ratio = maxDim.toFloat() / largest.toFloat()
        return Bitmap.createScaledBitmap(
            src,
            (src.width * ratio).toInt().coerceAtLeast(1),
            (src.height * ratio).toInt().coerceAtLeast(1),
            true
        )
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? =
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }

    private fun queryFileSize(context: Context, uri: Uri): Long =
        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getLong(0) else 0L
        } ?: 0L
}
