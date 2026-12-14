package com.frame.cinema

import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/**
 * Keeps the expensive filename/folder grouping independent from playback-only
 * VideoItem refreshes. Cached templates contain IDs, never stale VideoItem
 * instances; each read is rebound to the latest list.
 */
internal class LibrarySeriesGroupingCache(
    private val grouping: (List<VideoItem>, Map<Long, VideoFolderSource>) -> List<LibraryDisplayItem> =
        ::groupLibraryDisplayItems
) {
    private data class Input(
        val id: Long,
        val name: String,
        val originalFileName: String?,
        val filenameMetadataJson: String?,
        val nameManuallyEdited: Boolean,
        val folderSource: VideoFolderSource?
    )

    private sealed interface Template {
        data class Single(val videoId: Long) : Template
        data class Series(
            val title: String,
            val identityKey: String,
            val videoIds: List<Long>
        ) : Template
    }

    private var previousInput: List<Input>? = null
    private var templates: List<Template> = emptyList()
    private var requestGeneration: Long = 0L
    private val groupingLock = ReentrantLock()

    /** Marks a new projection request before its background work is dispatched. */
    @Synchronized
    fun beginRequest(): Long {
        requestGeneration += 1L
        return requestGeneration
    }

    @Synchronized
    fun isCurrentRequest(requestId: Long): Boolean = requestGeneration == requestId

    private fun inputFor(
        videos: List<VideoItem>,
        folderSources: Map<Long, VideoFolderSource>
    ): List<Input> = videos.map { video ->
        Input(
            id = video.id,
            name = video.name,
            originalFileName = video.originalFileName,
            filenameMetadataJson = video.filenameMetadataJson,
            nameManuallyEdited = video.nameManuallyEdited,
            folderSource = folderSources[video.id]
        )
    }

    private fun rebind(
        videos: List<VideoItem>
    ): List<LibraryDisplayItem> {
        val latestById = videos.associateBy(VideoItem::id)
        return templates.mapNotNull { template ->
            when (template) {
                is Template.Single ->
                    latestById[template.videoId]?.let { LibraryDisplayItem.Single(it) }
                is Template.Series -> {
                    val latestVideos = template.videoIds.mapNotNull(latestById::get)
                    if (latestVideos.isEmpty()) null
                    else LibraryDisplayItem.Series(
                        title = template.title,
                        videos = latestVideos,
                        identityKey = template.identityKey,
                        allVideos = latestVideos
                    )
                }
            }
        }
    }

    /** Returns an already-computed grouping only when grouping inputs still match. */
    @Synchronized
    fun cachedGroup(
        videos: List<VideoItem>,
        folderSources: Map<Long, VideoFolderSource>
    ): List<LibraryDisplayItem>? {
        if (previousInput != inputFor(videos, folderSources)) return null
        return rebind(videos)
    }

    fun group(
        videos: List<VideoItem>,
        folderSources: Map<Long, VideoFolderSource>,
        requestId: Long? = null
    ): List<LibraryDisplayItem> {
        val input = inputFor(videos, folderSources)
        val cached = synchronized(this) {
            if (requestId != null && requestGeneration != requestId) return@synchronized emptyList()
            if (previousInput == input) rebind(videos) else null
        }
        if (cached != null) return cached

        // Serialize cache misses so the home/recent projection and library page
        // cannot run the same full grouping pass concurrently.
        return groupingLock.withLock {
            val cachedAfterWait = synchronized(this) {
                if (requestId != null && requestGeneration != requestId) return@synchronized emptyList()
                if (previousInput == input) rebind(videos) else null
            }
            if (cachedAfterWait != null) return@withLock cachedAfterWait

            val computedTemplates = grouping(videos, folderSources).map { item ->
                when (item) {
                    is LibraryDisplayItem.Single -> Template.Single(item.video.id)
                    is LibraryDisplayItem.Series -> Template.Series(
                        title = item.title,
                        identityKey = item.identityKey,
                        videoIds = item.allVideos.map(VideoItem::id)
                    )
                }
            }

            synchronized(this) {
                if (requestId != null && requestGeneration != requestId) return@synchronized emptyList()
                if (previousInput != input) {
                    templates = computedTemplates
                    previousInput = input
                }
                rebind(videos)
            }
        }
    }
}

internal object LibrarySeriesGroupingCaches {
    val library = LibrarySeriesGroupingCache()
}
