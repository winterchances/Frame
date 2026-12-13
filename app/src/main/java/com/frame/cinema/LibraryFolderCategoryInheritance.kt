package com.frame.cinema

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
