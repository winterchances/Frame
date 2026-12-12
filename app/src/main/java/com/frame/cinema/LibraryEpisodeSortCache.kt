package com.frame.cinema

/**
 * Caches the library's ordering independently from mutable playback/UI fields.
 *
 * Playback refreshes often replace every VideoItem instance. Only fields that
 * affect the selected global order or episode grouping invalidate this cache.
 * The cached order stores IDs, then resolves them against the latest instances
 * so playback progress and other refreshed fields never become stale.
 */
internal class LibraryEpisodeSortCache {
    private data class SortInput(
        val id: Long,
        val name: String,
        val addedAt: Long,
        val originalFileName: String?,
        val filenameMetadataJson: String?,
        val nameManuallyEdited: Boolean
    )

    private var previousInputs: List<SortInput>? = null
    private var previousSortMode: SortMode? = null
    private var previousSortDirection: SortDirection? = null
    private var sortedVideoIds: List<Long> = emptyList()

    fun sort(
        videos: List<VideoItem>,
        sortMode: SortMode,
        sortDirection: SortDirection
    ): List<VideoItem> {
        val inputs = videos.map { video ->
            SortInput(
                id = video.id,
                name = video.name,
                addedAt = video.addedAt,
                originalFileName = video.originalFileName,
                filenameMetadataJson = video.filenameMetadataJson,
                nameManuallyEdited = video.nameManuallyEdited
            )
        }

        val cacheHit = previousInputs == inputs &&
            previousSortMode == sortMode &&
            previousSortDirection == sortDirection

        if (!cacheHit) {
            sortedVideoIds = sortLibraryVideos(videos, sortMode, sortDirection).map { it.id }
            previousInputs = inputs
            previousSortMode = sortMode
            previousSortDirection = sortDirection
        }

        val videosById = videos.associateBy { it.id }
        return sortedVideoIds.mapNotNull(videosById::get)
    }
}
