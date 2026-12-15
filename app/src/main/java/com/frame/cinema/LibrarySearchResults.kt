package com.frame.cinema

internal sealed interface LibrarySearchResult {
    val stableKey: String
    val sourceIndex: Int

    data class Series(
        val series: LibraryDisplayItem.Series,
        override val sourceIndex: Int
    ) : LibrarySearchResult {
        override val stableKey: String = "series:${series.identityKey}"
    }

    data class Video(
        val video: VideoItem,
        val seriesTitle: String?,
        override val sourceIndex: Int
    ) : LibrarySearchResult {
        override val stableKey: String = "video:${video.id}"
    }
}

/**
 * Search grouped works by their displayed title, while retaining individual
 * episode results for filename/detail matches. A matching work replaces its
 * member-video duplicates with one collection result.
 */
internal fun buildLibrarySearchResults(
    query: String,
    videos: List<VideoItem>,
    seriesItems: List<LibraryDisplayItem.Series>,
    seriesTitleByVideoId: Map<Long, String>,
    limit: Int = 30
): List<LibrarySearchResult> {
    val normalizedQuery = query.trim()
    if (normalizedQuery.isEmpty() || limit <= 0) return emptyList()

    val sourceIndexByVideoId = videos.withIndex().associate { it.value.id to it.index }
    val matchingSeries = seriesItems.filter { it.title.contains(normalizedQuery, ignoreCase = true) }
    val matchedSeriesVideoIds = matchingSeries
        .flatMapTo(mutableSetOf()) { it.allVideos.map(VideoItem::id) }

    val seriesResults = matchingSeries.mapNotNull { series ->
        val index = series.allVideos.minOfOrNull {
            sourceIndexByVideoId[it.id] ?: Int.MAX_VALUE
        } ?: return@mapNotNull null
        if (index == Int.MAX_VALUE) null else LibrarySearchResult.Series(series, index)
    }
    val videoResults = videos.mapIndexedNotNull { index, video ->
        if (video.id in matchedSeriesVideoIds || !matchesVideoLibrarySearch(video, normalizedQuery)) {
            null
        } else {
            LibrarySearchResult.Video(video, seriesTitleByVideoId[video.id], index)
        }
    }
    return (seriesResults + videoResults)
        .sortedBy(LibrarySearchResult::sourceIndex)
        .take(limit)
}
