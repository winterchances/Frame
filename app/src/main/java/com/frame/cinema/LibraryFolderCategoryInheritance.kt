package com.frame.cinema

/**
 * Resolve the category for a newly imported file from videos already registered
 * in the exact same selected folder and relative directory.
 *
 * A category is inherited only when every matching library video agrees.
 * Mixed or missing evidence deliberately falls back to the default category.
 */
internal fun inheritedCategoryForFolderSource(
    source: VideoFolderSource,
    existingFolderCategories: List<Pair<VideoFolderSource, String>>
): String? {
    val matchingCategories = existingFolderCategories
        .asSequence()
        .filter { (existingSource, _) -> existingSource == source }
        .map { (_, category) -> category }
        .distinct()
        .toList()

    return matchingCategories.singleOrNull()
}
