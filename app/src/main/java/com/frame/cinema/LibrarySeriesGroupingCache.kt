package com.frame.cinema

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

    @Synchronized
    fun group(
        videos: List<VideoItem>,
        folderSources: Map<Long, VideoFolderSource>
    ): List<LibraryDisplayItem> {
        val input = inputFor(videos, folderSources)
        if (previousInput != input) {
            templates = grouping(videos, folderSources).map { item ->
                when (item) {
                    is LibraryDisplayItem.Single -> Template.Single(item.video.id)
                    is LibraryDisplayItem.Series -> Template.Series(
                        title = item.title,
                        identityKey = item.identityKey,
                        videoIds = item.allVideos.map(VideoItem::id)
                    )
                }
            }
            previousInput = input
        }

        return rebind(videos)
    }
}

internal object LibrarySeriesGroupingCaches {
    val library = LibrarySeriesGroupingCache()
}
