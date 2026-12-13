package com.frame.cinema

/**
 * Build the folder/category snapshot used by an import batch.
 *
 * A folder scan can be the first operation that discovers folder provenance
 * for videos previously imported through the file picker. Prefer provenance
 * supplied by the current scan for those existing videos; otherwise retain
 * their previously stored source.
 */
internal fun folderCategorySourcesForImport(
    videos: List<VideoItem>,
    storedFolderSources: Map<Long, VideoFolderSource>,
    incomingFolderSources: Map<Long, VideoFolderSource>
): List<Pair<VideoFolderSource, String>> =
    videos.asSequence()
        .filter { it.isInLibrary != false && !it.fileDeleted }
        .mapNotNull { video ->
            (incomingFolderSources[video.id] ?: storedFolderSources[video.id])
                ?.let { source -> source to video.category }
        }
        .toList()

/**
 * Resolve the category for a video in a selected folder and relative directory.
 *
 * The default category is treated as unassigned. A non-default category is
 * inherited only when all matching videos with an assigned category agree.
 * Conflicting assigned categories deliberately produce no inference.
 */
internal fun inheritedCategoryForFolderSource(
    source: VideoFolderSource,
    existingFolderCategories: List<Pair<VideoFolderSource, String>>
): String? {
    val matchingCategories = existingFolderCategories
        .asSequence()
        .filter { (existingSource, _) -> existingSource == source }
        .map { (_, category) -> category }
        .filter { it != "全部分类" }
        .distinct()
        .toList()

    return when (matchingCategories.size) {
        1 -> matchingCategories.single()
        else -> null
    }
}
