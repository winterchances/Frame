package com.frame.cinema

import java.util.concurrent.CompletableFuture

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
    private val inFlight = mutableMapOf<List<Input>, CompletableFuture<List<Template>>>()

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
        videos: List<VideoItem>,
        sourceTemplates: List<Template> = templates
    ): List<LibraryDisplayItem> {
        val latestById = videos.associateBy(VideoItem::id)
        return sourceTemplates.mapNotNull { template ->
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

    private fun toTemplates(items: List<LibraryDisplayItem>): List<Template> =
        items.map { item ->
            when (item) {
                is LibraryDisplayItem.Single -> Template.Single(item.video.id)
                is LibraryDisplayItem.Series -> Template.Series(
                    title = item.title,
                    identityKey = item.identityKey,
                    videoIds = item.allVideos.map(VideoItem::id)
                )
            }
        }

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
        var ownsComputation = false
        val pendingOrCached = synchronized(this) {
            if (requestId != null && requestGeneration != requestId) {
                return@synchronized CompletableFuture.completedFuture(emptyList())
            }
            if (previousInput == input) {
                return@synchronized CompletableFuture.completedFuture(templates)
            }
            inFlight[input] ?: CompletableFuture<List<Template>>().also {
                inFlight[input] = it
                ownsComputation = true
            }
        }

        if (!ownsComputation) {
            val sharedTemplates = pendingOrCached.join()
            val accepted = synchronized(this) {
                if (requestId != null && requestGeneration != requestId) {
                    false
                } else {
                    if (requestId != null && previousInput != input) {
                        previousInput = input
                        templates = sharedTemplates
                    }
                    true
                }
            }
            return if (accepted) rebind(videos, sharedTemplates) else emptyList()
        }

        try {
            val computedTemplates = toTemplates(grouping(videos, folderSources))
            val accepted = synchronized(this) {
                if (requestId != null && requestGeneration != requestId) {
                    false
                } else {
                    previousInput = input
                    templates = computedTemplates
                    true
                }
            }
            pendingOrCached.complete(computedTemplates)
            return if (accepted) rebind(videos, computedTemplates) else emptyList()
        } catch (failure: Throwable) {
            pendingOrCached.completeExceptionally(failure)
            throw failure
        } finally {
            synchronized(this) {
                if (inFlight[input] === pendingOrCached) inFlight.remove(input)
            }
        }
    }
}

internal object LibrarySeriesGroupingCaches {
    val library = LibrarySeriesGroupingCache()
}
