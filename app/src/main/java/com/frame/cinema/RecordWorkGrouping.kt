package com.frame.cinema

import java.text.Normalizer
import java.util.Locale

internal data class RecordWorkIdentity(
    val key: String,
    val title: String,
    val isEpisode: Boolean
)

/**
 * Uses the shared filename metadata parser so episode cards group by the same
 * work title used by library episode sorting. Seasons intentionally stay in
 * one work; the episode number remains attached to each individual note.
 */
internal fun recordWorkIdentity(video: VideoItem): RecordWorkIdentity {
    val metadata = episodeMetadataForVideo(video)
    val parsedTitle = metadata?.displayTitle?.takeIf { it.isNotBlank() }
        ?: VideoFilenameParser.parse(video.originalFileName?.takeIf { it.isNotBlank() } ?: video.name)
            ?.displayTitle
            ?.takeIf { it.isNotBlank() }
    val episodeStart = metadata?.episodeStart
    val hasEpisode = episodeStart != null && episodeStart > 0.0
    if (!hasEpisode || parsedTitle.isNullOrBlank()) {
        return RecordWorkIdentity(
            key = "video:" + video.id,
            title = displayVideoName(video.name),
            isEpisode = false
        )
    }
    val normalizedTitle = Normalizer.normalize(parsedTitle, Normalizer.Form.NFKC)
        .lowercase(Locale.ROOT)
        .replace(Regex("\\s+"), " ")
        .trim()
    return RecordWorkIdentity(
        key = "work:" + normalizedTitle,
        title = parsedTitle,
        isEpisode = true
    )
}
