package com.frame.cinema

import java.text.Normalizer
import java.util.Locale

/**
 * Presentation-only grouping for the library grid. The underlying VideoItems
 * remain independent records and are never merged or rewritten.
 */
internal sealed interface LibraryDisplayItem {
    val stableId: String

    data class Single(val video: VideoItem) : LibraryDisplayItem {
        override val stableId: String = "video:${video.id}"
    }

    data class Series(
        val title: String,
        val videos: List<VideoItem>
    ) : LibraryDisplayItem {
        override val stableId: String = "series:${normalizeSeriesTitle(title)}"
    }
}

private data class SeriesEpisode(
    val video: VideoItem,
    val season: Int,
    val start: Double,
    val end: Double,
    val sourceIndex: Int
)

/**
 * Groups only videos with recognized episode metadata and an identical
 * normalized visible title. A title with only one recognized episode remains
 * a normal video card. The first occurrence determines the group's grid
 * position; episodes inside the group are ordered by season/start/end.
 */
internal fun groupLibraryDisplayItems(videos: List<VideoItem>): List<LibraryDisplayItem> {
    val episodesByTitle = linkedMapOf<String, MutableList<SeriesEpisode>>()

    videos.forEachIndexed { index, video ->
        val title = libraryEpisodeWorkTitle(video)
        val normalizedTitle = normalizeSeriesTitle(title)
        if (normalizedTitle.isEmpty()) return@forEachIndexed

        val metadata = episodeMetadataForVideo(video) ?: return@forEachIndexed
        val start = metadata.episodeStart?.takeIf { it > 0.0 } ?: return@forEachIndexed
        val end = metadata.episodeEnd?.takeIf { it >= start && it > 0.0 } ?: start

        episodesByTitle.getOrPut(normalizedTitle) { mutableListOf() } += SeriesEpisode(
            video = video,
            season = metadata.season ?: 1,
            start = start,
            end = end,
            sourceIndex = index
        )
    }

    val groupedByTitle = episodesByTitle.mapValues { (_, entries) ->
        entries.sortedWith(
            compareBy<SeriesEpisode> { it.season }
                .thenBy { it.start }
                .thenBy { it.end }
                .thenBy { it.sourceIndex }
        )
    }
    val seriesTitles = groupedByTitle.filterValues { it.size >= 2 }.keys
    if (seriesTitles.isEmpty()) return videos.map { LibraryDisplayItem.Single(it) }
    val episodeVideoIds = groupedByTitle.values.flatten().mapTo(mutableSetOf()) { it.video.id }

    val emitted = mutableSetOf<String>()
    return buildList {
        videos.forEach { video ->
            val key = normalizeSeriesTitle(libraryEpisodeWorkTitle(video))
            val episodes = groupedByTitle[key]
            if (video.id in episodeVideoIds && key in seriesTitles && episodes != null) {
                if (emitted.add(key)) {
                    add(LibraryDisplayItem.Series(
                        title = libraryEpisodeWorkTitle(episodes.first().video),
                        videos = episodes.map { it.video }
                    ))
                }
            } else {
                add(LibraryDisplayItem.Single(video))
            }
        }
    }
}

internal fun normalizeSeriesTitle(title: String): String =
    Normalizer.normalize(title, Normalizer.Form.NFKC)
        .lowercase(Locale.ROOT)
        .replace(Regex("\\s+"), " ")
        .trim()
