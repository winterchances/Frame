package com.frame.cinema

/**
 * Resolve a newly scanned episode's category from its actual series membership.
 *
 * Folder provenance is used only as an input to the existing series grouper.
 * It is not itself a category identity: a directory may contain more than one
 * series, and those series may have different library categories.
 */
internal fun inheritedCategoryForSeriesCandidate(
    existingVideos: List<VideoItem>,
    storedFolderSources: Map<Long, VideoFolderSource>,
    incomingFolderSources: Map<Long, VideoFolderSource>,
    candidate: VideoItem,
    candidateSource: VideoFolderSource?
): String? {
    val eligibleVideos = existingVideos.filter {
        it.isInLibrary != false && !it.fileDeleted
    }
    val sources = buildMap {
        eligibleVideos.forEach { video ->
            (incomingFolderSources[video.id] ?: storedFolderSources[video.id])
                ?.let { put(video.id, it) }
        }
        candidateSource?.let { put(candidate.id, it) }
    }
    val series = groupLibraryDisplayItems(eligibleVideos.filter { it.id != candidate.id } + candidate, sources)
        .filterIsInstance<LibraryDisplayItem.Series>()
        .firstOrNull { item -> item.allVideos.any { it.id == candidate.id } }
        ?: return null

    val categories = series.allVideos.asSequence()
        .filter { it.id != candidate.id && it.isInLibrary != false && !it.fileDeleted }
        .map { it.category }
        .filter { it != "全部分类" }
        .distinct()
        .toList()

    return categories.singleOrNull()
}
