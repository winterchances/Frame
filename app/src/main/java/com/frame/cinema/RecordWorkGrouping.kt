package com.frame.cinema

import java.text.Normalizer
import java.util.Locale

internal data class RecordWorkIdentity(
    val key: String,
    val title: String,
    val isEpisode: Boolean
)

private data class RecordFolderWorkKey(val treeUri: String, val relativePath: String)

private val recordSeriesSubfolderRegex = Regex("""(?i)(?:(?:season|series|disc|disk|cd)\s*\d*|第?\s*\d+\s*季|s\d{1,2})""")
private val recordIdentityWhitespaceRegex = Regex("\\s+")

/** Derives record-card identities from the same folder/title grouping used by the library. */
internal fun recordWorkIdentities(
    videos: List<VideoItem>,
    folderSources: Map<Long, VideoFolderSource> = emptyMap(),
    manualGroups: List<ManualSeriesGroup> = emptyList()
): Map<Long, RecordWorkIdentity> {
    val identities = linkedMapOf<Long, RecordWorkIdentity>()
    groupLibraryDisplayItems(videos, folderSources, manualGroups).forEach { displayItem ->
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


/**
 * Resolves only the selected video's record-work group.
 *
 * It narrows candidates to the selected filename-title group and the complete
 * folder groups that could take precedence over that title group. The existing
 * library grouping function remains authoritative for grouping decisions.
 */
internal fun recordWorkVideoIds(
    video: VideoItem,
    videos: List<VideoItem>,
    folderSources: Map<Long, VideoFolderSource> = emptyMap(),
    manualGroups: List<ManualSeriesGroup> = emptyList()
): List<Long> {
    manualGroups.firstOrNull { video.id in it.videoIds.orEmpty() }?.let { group ->
        return group.videoIds.orEmpty()
    }
    val candidates = if (videos.any { it.id == video.id }) videos else videos + video
    val relevantIds = linkedSetOf(video.id)

    val selectedMetadata = episodeMetadataForVideo(video)
    val selectedTitle = if (selectedMetadata?.episodeStart?.let { it > 0.0 } == true) {
        normalizeSeriesTitle(libraryEpisodeWorkTitle(video))
    } else {
        ""
    }

    if (selectedTitle.isNotEmpty()) {
        candidates.forEach { candidate ->
            val metadata = episodeMetadataForVideo(candidate)
            if (metadata?.episodeStart?.let { it > 0.0 } == true &&
                normalizeSeriesTitle(libraryEpisodeWorkTitle(candidate)) == selectedTitle
            ) {
                relevantIds += candidate.id
            }
        }
    }

    // Folder grouping can include unnumbered extras; retain complete folder evidence.
    val relevantFolderKeys = relevantIds.mapNotNull { id ->
        folderSources[id]?.let(::recordFolderWorkKey)
    }.toSet()
    if (relevantFolderKeys.isNotEmpty()) {
        candidates.forEach { candidate ->
            val key = folderSources[candidate.id]?.let(::recordFolderWorkKey)
            if (key != null && key in relevantFolderKeys) relevantIds += candidate.id
        }
    }

    val relevantVideos = candidates.filter { it.id in relevantIds }
    val relevantSources = folderSources.filterKeys { it in relevantIds }
    val selectedSeries = groupLibraryDisplayItems(relevantVideos, relevantSources)
        .filterIsInstance<LibraryDisplayItem.Series>()
        .firstOrNull { series -> series.allVideos.any { it.id == video.id } }

    return selectedSeries?.allVideos?.map { it.id } ?: listOf(video.id)
}

private fun recordFolderWorkKey(source: VideoFolderSource): RecordFolderWorkKey? {
    val segments = source.relativePath
        .replace('\\', '/')
        .split('/')
        .filter { it.isNotBlank() }
        .toMutableList()
    if (segments.isEmpty()) return null
    while (segments.size > 1 && isRecordSeriesSubfolder(segments.last())) {
        segments.removeAt(segments.lastIndex)
    }
    return RecordFolderWorkKey(source.treeUri, segments.joinToString("/"))
}

internal fun recordWorkIdentity(video: VideoItem): RecordWorkIdentity =
    filenameRecordWorkIdentity(video)

/** Resolves a folder-backed episode from only the selected video's saved provenance. */
internal fun recordWorkIdentity(
    video: VideoItem,
    source: VideoFolderSource?
): RecordWorkIdentity {
    if (source == null) return recordWorkIdentity(video)
    val segments = source.relativePath.replace('\\', '/').split('/').filter { it.isNotBlank() }.toMutableList()
    while (segments.size > 1 && isRecordSeriesSubfolder(segments.last())) segments.removeAt(segments.lastIndex)
    val title = segments.lastOrNull()?.trim().orEmpty()
    if (title.isBlank()) return recordWorkIdentity(video)
    val sourceName = video.originalFileName?.takeIf { it.isNotBlank() } ?: video.name
    val metadata = episodeMetadataForVideo(video)
        ?: VideoFilenameParser.parse("$title $sourceName")?.metadata
    if (metadata?.episodeStart == null || metadata.episodeStart <= 0.0) return recordWorkIdentity(video)
    return RecordWorkIdentity(
        key = "folder:${source.treeUri}:${segments.joinToString("/")}",
        title = title,
        isEpisode = true
    )
}

private fun isRecordSeriesSubfolder(name: String): Boolean {
    val normalized = Normalizer.normalize(name, Normalizer.Form.NFKC).lowercase(Locale.ROOT).trim()
    return normalized.matches(recordSeriesSubfolderRegex) ||
        normalized in setOf("extras", "extra", "bonus", "specials", "special", "trailer", "trailers", "番外", "番外篇", "特别篇", "特典", "花絮", "预告", "预告片", "幕后", "sp", "ova", "ncop", "nced")
}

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
        .replace(recordIdentityWhitespaceRegex, " ")
        .trim()
    return RecordWorkIdentity(
        key = "work:" + normalizedTitle,
        title = parsedTitle,
        isEpisode = true
    )
}
