package com.frame.cinema

import com.google.gson.Gson
import java.text.Normalizer
import java.util.Locale

private val libraryEpisodeMetadataGson = Gson()
private val episodeTitleWhitespace = Regex("\\s+")

private data class EpisodeGroupKey(
    val normalizedTitle: String,

)

private data class EpisodeEntry(
    val video: VideoItem,
    val season: Int,
    val episodeStart: Int,
    val episodeEnd: Int,
    val originalIndex: Int
)

/**
 * Applies the selected library sort to works, then orders recognized episodes
 * inside each work. A work is placed where its first item appears in the
 * globally sorted list; non-episode videos remain standalone items.
 */
internal fun sortLibraryVideos(
    videos: List<VideoItem>,
    sortMode: SortMode,
    sortDirection: SortDirection
): List<VideoItem> {
    val globallySorted = videos.sortedWith { a, b ->
        val primary = when (sortMode) {
            SortMode.NAME -> compareNaturalVideoNames(a.name, b.name)
            SortMode.ADDED -> a.addedAt.compareTo(b.addedAt)
        }
        val directed = if (sortDirection == SortDirection.ASCENDING) primary else -primary
        if (directed != 0) directed else {
            val addedComparison = a.addedAt.compareTo(b.addedAt)
            if (addedComparison != 0) addedComparison else a.id.compareTo(b.id)
        }
    }

    val episodeEntries = globallySorted.mapIndexedNotNull { index, video ->
        val metadata = libraryEpisodeMetadata(video) ?: return@mapIndexedNotNull null
        val start = metadata.episodeStart?.takeIf { it > 0 } ?: return@mapIndexedNotNull null
        val title = normalizeEpisodeWorkTitle(metadata.displayTitle)
            .takeIf { it.isNotEmpty() } ?: return@mapIndexedNotNull null
        val end = metadata.episodeEnd?.takeIf { it >= start && it > 0 } ?: start
        (EpisodeGroupKey(title) to EpisodeEntry(video, metadata.season ?: 1, start, end, index))
    }

    if (episodeEntries.isEmpty()) return globallySorted

    val entriesByWork = episodeEntries.groupBy({ it.first }, { it.second })
    val entryByVideoId = episodeEntries.associate { it.second.video.id to it.first }
    val emittedWorks = mutableSetOf<EpisodeGroupKey>()

    return buildList(globallySorted.size) {
        globallySorted.forEach { video ->
            val workKey = entryByVideoId[video.id]
            if (workKey == null) {
                add(video)
            } else if (emittedWorks.add(workKey)) {
                addAll(
                    entriesByWork.getValue(workKey)
                        .sortedWith(
                            compareBy<EpisodeEntry> { it.season }
                                .thenBy { it.episodeStart }
                                .thenBy { it.episodeEnd }
                                .thenBy { it.originalIndex }
                        )
                        .map { it.video }
                )
            }
        }
    }
}

private fun libraryEpisodeMetadata(video: VideoItem): ParsedFilenameMetadata? {
    val json = video.filenameMetadataJson?.takeIf { it.isNotBlank() }
    if (json != null) {
        val stored = runCatching {
            libraryEpisodeMetadataGson.fromJson(json, ParsedFilenameMetadata::class.java)
        }.getOrNull()
        if (stored != null) return stored
    }

    val sourceName = video.originalFileName?.takeIf { it.isNotBlank() } ?: video.name
    return VideoFilenameParser.parse(sourceName)?.metadata
}

private fun normalizeEpisodeWorkTitle(title: String): String =
    Normalizer.normalize(title, Normalizer.Form.NFKC)
        .lowercase(Locale.ROOT)
        .replace(episodeTitleWhitespace, " ")
        .trim()
