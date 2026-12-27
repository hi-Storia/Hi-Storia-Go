package it.historia.player.data.audio

import android.media.MediaMetadataRetriever
import java.io.File

/** Quello che serve sapere di un file: se è audio e quanto dura. */
data class AudioInfo(val durationMs: Long)

object AudioProbe {
    /** `null` se il telefono non riconosce un audio nel file. */
    fun read(file: File): AudioInfo? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val hasAudio = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) != null
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
            if (!hasAudio || duration == null || duration <= 0L) null else AudioInfo(duration)
        } catch (_: RuntimeException) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }
}
