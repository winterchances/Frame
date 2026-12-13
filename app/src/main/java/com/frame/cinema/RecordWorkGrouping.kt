package com.frame.cinema

import java.text.Normalizer
import java.util.Locale

internal data class RecordWorkIdentity(
    val key: String,
    val title: String,
    val isEpisode: Boolean
)

/** Derives record-card identities from the same folder/title grouping used by the library. */
internal fun recordWorkIdentities(
    videos: List<VideoItem>,
    folderSources: Map<Long, VideoFolderSource> = emptyMap()
): Map<Long, RecordWorkIdentity> {
    val identities = linkedMapOf<Long, RecordWorkIdentity>()
    groupLibraryDisplayItems(videos, folderSources).forEach { displayItem ->
        when (displayItem) {
            is LibraryDisplayItem.Single ->
                identities[displayItem.video.id] = filenameRecordWorkIdentity(displayItem.video)
            is LibraryDisplayItem.Series -> {
                val identity = RecordWorkIdentity(
                    key = displayItem.identityKey,
                    title = displayItem.title,
                    isEpisode = true
                )
                displayItem.allVideos.forEach { identities[it.id] = identity }
            }
        }
    }
    return identities
}

internal fun recordWorkIdentity(video: VideoItem): RecordWorkIdentity =
    filenameRecordWorkIdentity(video)

private fun filenameRecordWorkIdentity(video: VideoItem): RecordWorkIdentity {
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
