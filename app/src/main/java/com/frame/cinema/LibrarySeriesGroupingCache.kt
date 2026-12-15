package com.frame.cinema

import java.util.concurrent.CompletableFuture

/**
 * Caches automatic filename/folder grouping separately from the cheap manual
 * membership overlay. Editing a manual group therefore never reruns the full
 * automatic grouping pass.
 */
internal class LibrarySeriesGroupingCache(
    private val grouping: (List<VideoItem>, Map<Long, VideoFolderSource>) -> List<LibraryDisplayItem> =
        ::groupLibraryDisplayItemsAutomatically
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
    private var previousManualGroups: List<ManualSeriesGroup> = emptyList()
    private var automaticTemplates: List<Template> = emptyList()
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
        sourceTemplates: List<Template>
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
        folderSources: Map<Long, VideoFolderSource>,
        manualGroups: List<ManualSeriesGroup> = emptyList()
    ): List<LibraryDisplayItem>? {
        if (previousInput != inputFor(videos, folderSources) || previousManualGroups != manualGroups) {
            return null
        }
        return rebind(videos, templates)
    }

    @Synchronized
    fun cachedAutomaticGroup(
        videos: List<VideoItem>,
        folderSources: Map<Long, VideoFolderSource>
    ): List<LibraryDisplayItem>? {
        if (previousInput != inputFor(videos, folderSources)) return null
        return rebind(videos, automaticTemplates)
    }

    /**
     * Returns only the cached automatic group keys and member IDs. The caller
     * validates the current input on a background dispatcher before using them.
     */
    @Synchronized
    fun cachedAutomaticSeriesMemberships(
        videos: List<VideoItem>,
        folderSources: Map<Long, VideoFolderSource>
    ): List<Pair<String, List<Long>>>? {
        if (previousInput != inputFor(videos, folderSources)) return null
        return automaticTemplates.mapNotNull { template ->
            (template as? Template.Series)?.let { it.identityKey to it.videoIds }
        }
    }

    @Synchronized
    fun cachedAutomaticSeriesKeysFullySelectedBy(
        videos: List<VideoItem>,
        folderSources: Map<Long, VideoFolderSource>,
        selectedVideoIds: Set<Long>
    ): List<String> {
        if (previousInput != inputFor(videos, folderSources)) return emptyList()
        return automaticTemplates.mapNotNull { template ->
            (template as? Template.Series)?.takeIf { series ->
                series.videoIds.isNotEmpty() && series.videoIds.all { it in selectedVideoIds }
            }?.identityKey
        }
    }

    fun group(
        videos: List<VideoItem>,
        folderSources: Map<Long, VideoFolderSource>,
        requestId: Long? = null,
        manualGroups: List<ManualSeriesGroup> = emptyList()
    ): List<LibraryDisplayItem> {
        val input = inputFor(videos, folderSources)
        val alreadyComputed = synchronized(this) {
            if (requestId != null && requestGeneration != requestId) return@synchronized true
            if (previousInput == input) {
                if (previousManualGroups != manualGroups) {
                    val automatic = rebind(videos, automaticTemplates)
                    templates = toTemplates(applyManualSeriesGroups(automatic, videos, manualGroups))
                    previousManualGroups = manualGroups.toList()
                }
                return rebind(videos, templates)
            }
            false
        }
        if (alreadyComputed) return emptyList()

        var ownsComputation = false
        val pendingOrCached = synchronized(this) {
            if (requestId != null && requestGeneration != requestId) {
                return@synchronized CompletableFuture.completedFuture(emptyList())
            }
            if (previousInput == input) {
                return@synchronized CompletableFuture.completedFuture(automaticTemplates)
            }
            inFlight[input] ?: CompletableFuture<List<Template>>().also {
                inFlight[input] = it
                ownsComputation = true
            }
        }

        if (!ownsComputation) {
            val sharedTemplates = pendingOrCached.join()
            val accepted = synchronized(this) {
                if (requestId != null && requestGeneration != requestId) false
                else {
                    if (previousInput != input) {
                        previousInput = input
                        automaticTemplates = sharedTemplates
                    }
                    val automatic = rebind(videos, automaticTemplates)
                    templates = toTemplates(applyManualSeriesGroups(automatic, videos, manualGroups))
                    previousManualGroups = manualGroups.toList()
                    true
                }
            }
            return if (accepted) rebind(videos, templates) else emptyList()
        }

        try {
            val computedAutomatic = toTemplates(grouping(videos, folderSources))
            val accepted = synchronized(this) {
                if (requestId != null && requestGeneration != requestId) false
                else {
                    previousInput = input
                    automaticTemplates = computedAutomatic
                    val automatic = rebind(videos, computedAutomatic)
                    templates = toTemplates(applyManualSeriesGroups(automatic, videos, manualGroups))
                    previousManualGroups = manualGroups.toList()
                    true
                }
            }
            pendingOrCached.complete(computedAutomatic)
            return if (accepted) rebind(videos, templates) else emptyList()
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
