package com.example.system

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object MediaIntelligenceHelper {

    suspend fun extractVideoKeyframes(
        context: Context,
        videoUri: Uri,
        maxFrames: Int = 4,
    ): List<Bitmap> = withContext(Dispatchers.IO) {
        val frames = mutableListOf<Bitmap>()
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, videoUri)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.coerceAtLeast(0L)
                ?: 0L
            val targetCount = maxFrames.coerceIn(1, 6)
            val samplePointsUs = if (durationMs <= 1_000L) {
                listOf(0L)
            } else {
                (0 until targetCount).map { idx ->
                    val fraction = (idx + 0.5) / targetCount.toDouble()
                    (durationMs * 1000L * fraction).toLong()
                }
            }
            for (timeUs in samplePointsUs) {
                val raw = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                if (raw != null) {
                    frames += scaleDown(raw, maxEdge = 1024)
                }
            }
        } catch (_: Exception) {
            // Return whatever keyframes were successfully extracted
        } finally {
            runCatching { retriever.release() }
        }
        frames
    }

    private fun scaleDown(source: Bitmap, maxEdge: Int): Bitmap {
        val w = source.width
        val h = source.height
        val longest = maxOf(w, h)
        if (longest <= maxEdge) return source
        val ratio = maxEdge.toFloat() / longest.toFloat()
        val newW = (w * ratio).toInt().coerceAtLeast(1)
        val newH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, newW, newH, true)
    }
}
