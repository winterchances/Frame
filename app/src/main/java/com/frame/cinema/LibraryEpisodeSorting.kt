package com.frame.cinema

import java.text.Normalizer
import java.util.Locale

private val episodeTitleWhitespace = Regex("\\s+")

private data class EpisodeGroupKey(
    val normalizedTitle: String
)

private data class EpisodeEntry(
    val video: VideoItem,
    val season: Int,
    val episodeStart: Double,
    val episodeEnd: Double,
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
        val title = normalizeEpisodeWorkTitle(libraryEpisodeWorkTitle(video))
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

private fun libraryEpisodeMetadata(video: VideoItem): ParsedFilenameMetadata? =
    episodeMetadataForVideo(video)

private fun normalizeEpisodeWorkTitle(title: String): String =
    Normalizer.normalize(title, Normalizer.Form.NFKC)
        .lowercase(Locale.ROOT)
        .replace(episodeTitleWhitespace, " ")
        .trim()

/**
 * Uses the title currently shown in the library as the work identity.
 * Legacy names that still contain an explicit episode token are normalized
 * through the filename parser; manually edited display titles take precedence
 * over stale title fields in imported filename metadata.
 */
internal fun libraryEpisodeWorkTitle(video: VideoItem): String {
    val visibleName = video.name.trim()
    if (!VideoFilenameParser.containsEpisodeMarker(visibleName)) return visibleName
    val parsed = VideoFilenameParser.parse(visibleName)
    return parsed
        ?.takeIf { it.metadata.episodeStart?.let { episode -> episode > 0.0 } == true }
        ?.displayTitle
        ?.takeIf { it.isNotBlank() }
        ?: visibleName
}

/** Sorts the final library cards by the title that is actually displayed. */
internal fun sortLibraryDisplayItemsByName(
    items: List<LibraryDisplayItem>,
    sortDirection: SortDirection
): List<LibraryDisplayItem> = items.sortedWith { first, second ->
    val firstTitle = when (first) {
        is LibraryDisplayItem.Single -> first.video.name
        is LibraryDisplayItem.Series -> first.title
    }
    val secondTitle = when (second) {
        is LibraryDisplayItem.Single -> second.video.name
        is LibraryDisplayItem.Series -> second.title
    }
    val comparison = compareNaturalVideoNames(firstTitle, secondTitle)
    if (sortDirection == SortDirection.ASCENDING) comparison else -comparison
}

/**
 * Reorders the rows in a series drawer from the current editable episode metadata.
 * Unnumbered extras stay after numbered episodes, retaining their source order.
 */
internal fun sortLibrarySeriesEpisodesForDrawer(
    videos: List<VideoItem>,
    fallbackWorkTitle: String? = null
): List<VideoItem> {
    data class DrawerEpisode(
        val video: VideoItem,
        val season: Int,
        val orderClass: Int,
        val episodeType: String,
        val episodeStart: Double,
        val episodeEnd: Double,
        val originalIndex: Int
    )

    return videos.mapIndexed { index, video ->
        val sourceName = if (video.nameManuallyEdited) video.name
            else video.originalFileName?.takeIf { it.isNotBlank() } ?: video.name
        val storedMetadata = episodeMetadataForVideo(video)
        // Resolve ambiguous/stale special metadata against the source filename,
        // using the series title only as display context, never as parse input.
        val metadata = if (!fallbackWorkTitle.isNullOrBlank()) {
            VideoFilenameParser.parseWithWorkTitle(sourceName, fallbackWorkTitle)?.metadata
                ?: storedMetadata
        } else {
            storedMetadata
        }
        val season = metadata?.season
            ?: VideoFilenameParser.standaloneSeasonNumber(sourceName)
            ?: 1
        val episodeType = metadata?.episodeType.orEmpty()
        val hasNumber = metadata?.episodeStart?.let { it > 0.0 } == true
        val start = metadata?.episodeStart?.takeIf { it > 0.0 }
            ?: if (episodeType == "番外") 0.0 else Double.POSITIVE_INFINITY
        val end = metadata?.episodeEnd?.takeIf { it >= start && it > 0.0 }
            ?: start
        val orderClass = when {
            hasNumber && episodeType.isBlank() -> 0
            !episodeType.isBlank() -> 1
            else -> 2
        }
        DrawerEpisode(video, season, orderClass, episodeType, start, end, index)
    }.sortedWith(
        compareBy<DrawerEpisode> { it.season }
            .thenBy { it.orderClass }
            .thenBy { it.episodeType }
            .thenBy { it.episodeStart }
            .thenBy { it.episodeEnd }
            .thenBy { it.originalIndex }
    ).map { it.video }
}
