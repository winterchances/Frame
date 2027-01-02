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
        val videos: List<VideoItem>,
        val identityKey: String = normalizeSeriesTitle(title),
        val allVideos: List<VideoItem> = videos
    ) : LibraryDisplayItem {
        override val stableId: String = "series:$identityKey"
    }
}

private data class SeriesEpisode(
    val video: VideoItem,
    val season: Int,
    val start: Double?,
    val end: Double?,
    val sourceIndex: Int
)

private data class FolderSeriesKey(
    val treeUri: String,
    val relativePath: String
)

private val seriesWhitespaceRegex = Regex("\\s+")
private val seriesNonAlphaNumericRegex = Regex("[^\\p{L}\\p{N}]")
private val seriesSubfolderRegex = Regex("""(?i)(?:(?:season|series|disc|disk|cd)\s*\d*|第?\s*[零〇一二两三四五六七八九十百\d]+\s*季|s\d{1,2})""")

/**
 * Groups videos using saved folder provenance first, then the existing
 * filename/title rule. Folder grouping includes unnumbered extras and trailers.
 * Only the last meaningful directory (or its parent when the last segment is
 * a season/extras subfolder) is treated as the work directory.
 */
internal fun groupLibraryDisplayItems(
    videos: List<VideoItem>,
    folderSources: Map<Long, VideoFolderSource> = emptyMap(),
    manualGroups: List<ManualSeriesGroup> = emptyList()
): List<LibraryDisplayItem> = applyManualSeriesGroups(
    automaticItems = groupLibraryDisplayItemsAutomatically(videos, folderSources),
    videos = videos,
    manualGroups = manualGroups
)

internal fun applyManualSeriesGroups(
    automaticItems: List<LibraryDisplayItem>,
    videos: List<VideoItem>,
    manualGroups: List<ManualSeriesGroup>
): List<LibraryDisplayItem> {
    if (manualGroups.isEmpty()) return automaticItems
    val videoById = videos.associateBy(VideoItem::id)
    val activeGroups = manualGroups.mapNotNull { group ->
        val members = group.videoIds.orEmpty().mapNotNull(videoById::get)
        if (members.size < 2) null
        else group to LibraryDisplayItem.Series(
            title = group.title,
            videos = sortLibrarySeriesEpisodesForDrawer(members, group.title),
            identityKey = "manual:${group.id}",
            allVideos = members
        )
    }
    if (activeGroups.isEmpty()) return automaticItems
    val manualVideoIds = activeGroups.flatMapTo(mutableSetOf()) { (_, series) ->
        series.allVideos.map(VideoItem::id)
    }
    val remainingAutomatic = automaticItems.mapNotNull { item ->
        when (item) {
            is LibraryDisplayItem.Single ->
                item.takeUnless { it.video.id in manualVideoIds }
            is LibraryDisplayItem.Series -> {
                val remaining = item.allVideos.filterNot { it.id in manualVideoIds }
                when (remaining.size) {
                    0 -> null
                    1 -> LibraryDisplayItem.Single(remaining.single())
                    else -> item.copy(videos = remaining, allVideos = remaining)
                }
            }
        }
    }
    val itemByVideoId = mutableMapOf<Long, LibraryDisplayItem>()
    remainingAutomatic.forEach { item ->
        when (item) {
            is LibraryDisplayItem.Single -> itemByVideoId[item.video.id] = item
            is LibraryDisplayItem.Series -> item.allVideos.forEach { itemByVideoId[it.id] = item }
        }
    }
    activeGroups.forEach { (_, series) ->
        series.allVideos.forEach { itemByVideoId[it.id] = series }
    }
    val emitted = mutableSetOf<String>()
    return buildList {
        videos.forEach { video ->
            val item = itemByVideoId[video.id] ?: LibraryDisplayItem.Single(video)
            if (emitted.add(item.stableId)) add(item)
        }
    }
}

internal fun groupLibraryDisplayItemsAutomatically(
    videos: List<VideoItem>,
    folderSources: Map<Long, VideoFolderSource> = emptyMap()
): List<LibraryDisplayItem> {
    val sourceIndex = videos.withIndex().associate { it.value.id to it.index }
    val folderCandidates = linkedMapOf<FolderSeriesKey, MutableList<VideoItem>>()

    videos.forEach { video ->
        val source = folderSources[video.id] ?: return@forEach
        val segments = source.relativePath
            .replace('\\', '/')
            .split('/')
            .filter { it.isNotBlank() }
            .toMutableList()
        if (segments.isEmpty()) return@forEach

        // Season and bonus subfolders belong to the surrounding work folder.
        while (segments.size > 1 && isSeriesSubfolder(segments.last())) {
            segments.removeAt(segments.lastIndex)
        }
        val workPath = segments.joinToString("/")
        folderCandidates.getOrPut(FolderSeriesKey(source.treeUri, workPath)) { mutableListOf() } += video
    }

    val folderGroups = folderCandidates.mapNotNull { (key, entries) ->
        if (entries.size < 2) return@mapNotNull null
        val pathSegments = key.relativePath.split('/').filter { it.isNotBlank() }
        val directoryTitle = pathSegments.lastOrNull()?.trim().orEmpty()
        if (directoryTitle.isEmpty()) return@mapNotNull null

        // Parse each filename once per folder group. Sorting must not run the
        // filename parser repeatedly from its comparator.
        val sourceMetadataByVideoId = entries.associate { video ->
            val sourceName = video.originalFileName?.takeIf { it.isNotBlank() } ?: video.name
            video.id to VideoFilenameParser.parse(sourceName)?.metadata
        }
        // Resolve episode metadata with the work-folder title as a fallback.
        // This supports EP01/EP02 filenames while still requiring real episode
        // evidence rather than grouping every video that shares a directory.
        val episodeMetadataByVideoId = entries.associate { video ->
            val seasonFolder = folderSources[video.id]?.relativePath
                ?.replace('\\', '/')?.substringAfterLast('/')
            video.id to folderEpisodeMetadata(
                video,
                directoryTitle,
                VideoFilenameParser.seasonNumberFromFolder(seasonFolder.orEmpty())
            )
        }
        val recognizedEpisodeCount = episodeMetadataByVideoId.values.count { it?.episodeStart != null }
        val standaloneSeasonByVideoId = entries.associate { video ->
            val sourceName = video.originalFileName?.takeIf { it.isNotBlank() } ?: video.name
            video.id to VideoFilenameParser.standaloneSeasonNumber(sourceName)
        }
        val distinctStandaloneSeasons = standaloneSeasonByVideoId.values.filterNotNull().distinct()
        // Two different standalone season labels establish the work folder.
        // Other files in the same folder are evaluated separately below.
        val isSeasonAnchoredCollection = distinctStandaloneSeasons.size >= 2
        if (recognizedEpisodeCount < 2 && !isSeasonAnchoredCollection) return@mapNotNull null

        // Explicit episode filenames from different works prevent ordinary
        // episode-based folder grouping. Season-anchored folders instead use
        // the directory title to separate foreign works from extras.
        val parsedWorkTitles = entries.mapNotNull { video ->
            sourceMetadataByVideoId[video.id]
                ?.takeIf { it.episodeStart != null }
                ?.displayTitle
                ?.takeIf { it.isNotBlank() }
                ?.let(::normalizeSeriesTitle)
        }.distinct()
        if (parsedWorkTitles.size > 1 && !isSeasonAnchoredCollection) return@mapNotNull null

        // At a single directory level, an EP-only collection has no evidence
        // distinguishing a work folder from a production-group folder.
        if (isLikelyProductionContainer(directoryTitle) && parsedWorkTitles.isEmpty()) {
            return@mapNotNull null
        }
        if (isLikelyGenericLibraryContainer(directoryTitle) &&
            parsedWorkTitles.isEmpty()
        ) return@mapNotNull null

        val groupedEntries = if (isSeasonAnchoredCollection) {
            val normalizedDirectoryTitle = normalizeSeriesTitle(directoryTitle)
            entries.filter { video ->
                val sourceName = video.originalFileName?.takeIf { it.isNotBlank() } ?: video.name
                val parsedTitle = sourceMetadataByVideoId[video.id]?.displayTitle
                    ?.takeIf { it.isNotBlank() }
                standaloneSeasonByVideoId[video.id] != null ||
                    isLikelyAuxiliaryVideo(sourceName, parsedTitle, directoryTitle) ||
                    parsedTitle == null ||
                    normalizeSeriesTitle(parsedTitle) == normalizedDirectoryTitle
            }
        } else {
            entries
        }
        if (groupedEntries.size < 2) return@mapNotNull null

        val ordered = groupedEntries.sortedWith(
            if (isSeasonAnchoredCollection) {
                compareBy<VideoItem> {
                    standaloneSeasonByVideoId[it.id]
                        ?: episodeMetadataByVideoId[it.id]?.season
                        ?: Int.MAX_VALUE
                }
                    .thenBy {
                        val metadata = episodeMetadataByVideoId[it.id]
                        val sourceName = it.originalFileName?.takeIf { name -> name.isNotBlank() } ?: it.name
                        val parsedTitle = sourceMetadataByVideoId[it.id]?.displayTitle
                        when {
                            standaloneSeasonByVideoId[it.id] != null -> 0
                            metadata?.episodeStart != null &&
                                metadata.episodeType.isNullOrBlank() &&
                                !isLikelyAuxiliaryVideo(sourceName, parsedTitle, directoryTitle) -> 1
                            !metadata?.episodeType.isNullOrBlank() -> 2
                            metadata?.episodeStart != null -> 3
                            else -> 4
                        }
                    }
                    .thenBy { episodeMetadataByVideoId[it.id]?.episodeType.orEmpty() }
                    .thenBy {
                        val metadata = episodeMetadataByVideoId[it.id]
                        metadata?.episodeStart ?: if (metadata?.episodeType == "番外") 0.0 else Double.POSITIVE_INFINITY
                    }
                    .thenBy { episodeMetadataByVideoId[it.id]?.episodeEnd ?: Double.POSITIVE_INFINITY }
                    .thenBy { sourceIndex[it.id] ?: Int.MAX_VALUE }
            } else {
                compareBy<VideoItem> {
                    val metadata = episodeMetadataByVideoId[it.id]
                    when {
                        metadata?.episodeStart != null && metadata.episodeType.isNullOrBlank() -> 0
                        !metadata?.episodeType.isNullOrBlank() -> 1
                        else -> 2
                    }
                }
                    .thenBy { episodeMetadataByVideoId[it.id]?.season ?: Int.MAX_VALUE }
                    .thenBy { episodeMetadataByVideoId[it.id]?.episodeType.orEmpty() }
                    .thenBy {
                        val metadata = episodeMetadataByVideoId[it.id]
                        metadata?.episodeStart ?: if (metadata?.episodeType == "番外") 0.0 else Double.POSITIVE_INFINITY
                    }
                    .thenBy { episodeMetadataByVideoId[it.id]?.episodeEnd ?: Double.POSITIVE_INFINITY }
                    .thenBy { sourceIndex[it.id] ?: Int.MAX_VALUE }
            }
        )
        val identity = "folder:${key.treeUri}:${key.relativePath}"
        identity to LibraryDisplayItem.Series(
            title = directoryTitle,
            videos = ordered,
            identityKey = identity
        )
    }

    val folderVideoIds = folderGroups.flatMapTo(mutableSetOf()) { it.second.videos.map(VideoItem::id) }
    val episodesByTitle = linkedMapOf<String, MutableList<SeriesEpisode>>()

    videos.forEachIndexed { index, video ->
        if (video.id in folderVideoIds) return@forEachIndexed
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

    val titleGroups = episodesByTitle.mapNotNull { (key, entries) ->
        if (entries.size < 2) return@mapNotNull null
        val ordered = entries.sortedWith(
            compareBy<SeriesEpisode> { it.season }
                .thenBy {
                    val metadata = episodeMetadataForVideo(it.video)
                    when {
                        metadata?.episodeStart == null -> 2
                        !metadata?.episodeType.isNullOrBlank() -> 1
                        else -> 0
                    }
                }
                .thenBy { it.start ?: Double.POSITIVE_INFINITY }
                .thenBy { it.end ?: Double.POSITIVE_INFINITY }
                .thenBy { it.sourceIndex }
        )
        "title:$key" to LibraryDisplayItem.Series(
            title = libraryEpisodeWorkTitle(ordered.first().video),
            videos = ordered.map { it.video },
            identityKey = "title:$key"
        )
    }

    val allGroups = (folderGroups + titleGroups).associate { (key, item) ->
        key to item
    }
    val groupByVideoId = buildMap<Long, String> {
        allGroups.forEach { (key, item) -> item.videos.forEach { put(it.id, key) } }
    }
    val emitted = mutableSetOf<String>()

    return buildList {
        videos.forEach { video ->
            val groupKey = groupByVideoId[video.id]
            if (groupKey == null) {
                add(LibraryDisplayItem.Single(video))
            } else if (emitted.add(groupKey)) {
                allGroups[groupKey]?.let(::add)
            }
        }
    }
}

private fun folderEpisodeMetadata(
    video: VideoItem,
    directoryTitle: String,
    folderSeason: Int?
): ParsedFilenameMetadata? {
    val parsed = episodeMetadataForVideo(video)?.takeIf { it.episodeStart != null }
        ?: run {
            val sourceName = video.originalFileName?.takeIf { it.isNotBlank() } ?: video.name
            VideoFilenameParser.parseWithWorkTitle(sourceName, directoryTitle)?.metadata
        }
    return parsed?.let { metadata ->
        if (metadata.season == null && folderSeason != null) metadata.copy(season = folderSeason)
        else metadata
    }
}

private fun isLikelyProductionContainer(name: String): Boolean {
    val normalized = normalizeSeriesTitle(name).replace(seriesNonAlphaNumericRegex, "")
    return normalized.contains("studio") ||
        normalized.contains("production") ||
        normalized.contains("制作组") ||
        normalized.contains("工作室") ||
        normalized == "制作"
}

private fun isLikelyGenericLibraryContainer(name: String): Boolean {
    val normalized = normalizeSeriesTitle(name)
        .replace(seriesNonAlphaNumericRegex, "")
    return normalized in setOf(
        "download", "downloads", "movie", "movies", "video", "videos",
        "media", "dcim", "camera", "documents", "document", "files",
        "storage", "internalstorage"
    ) || listOf("电影", "影片", "视频", "下载", "媒体").any(normalized::contains)
}

private val seriesAuxiliaryContentRegex = Regex(
    """(?i)(?:预告片|花絮|幕后|预告|特典|番外|制作特辑|制作花絮|访谈|采访|删减片段|导演剪辑|片尾彩蛋|trailer|teaser|featurette|behind[ ._-]*the[ ._-]*scenes|making[ ._-]*of|bonus|extras|interview|deleted[ ._-]*scenes|post[ ._-]*credit|pv|ncop|nced)"""
)

private fun isLikelyAuxiliaryVideo(
    fileName: String,
    parsedTitle: String?,
    workTitle: String
): Boolean {
    if (!seriesAuxiliaryContentRegex.containsMatchIn(fileName)) return false

    val normalizedWorkTitle = normalizeSeriesTitle(workTitle)
        .replace(seriesNonAlphaNumericRegex, "")
    val normalizedParsedTitle = parsedTitle
        ?.let(::normalizeSeriesTitle)
        ?.replace(seriesNonAlphaNumericRegex, "")
    if (normalizedParsedTitle == null || normalizedParsedTitle == normalizedWorkTitle) return true

    // A foreign work's trailer is still foreign. Only treat it as an extra
    // when removing the auxiliary marker leaves no title or the current work title.
    val baseName = fileName.substringBeforeLast('.', fileName)
    val remainingTitle = seriesAuxiliaryContentRegex.replace(baseName, " ")
        .let(::normalizeSeriesTitle)
        .replace(seriesNonAlphaNumericRegex, "")
    return remainingTitle.isBlank() || remainingTitle == normalizedWorkTitle
}

private fun isSeriesSubfolder(name: String): Boolean {
    val normalized = normalizeSeriesTitle(name)
    return normalized.matches(seriesSubfolderRegex) ||
        normalized in setOf(
            "extras", "extra", "bonus", "specials", "special", "trailer", "trailers",
            "番外", "番外篇", "特别篇", "特典", "花絮", "预告", "预告片", "幕后",
            "sp", "ova", "ncop", "nced"
        )
}

internal fun normalizeSeriesTitle(title: String): String =
    Normalizer.normalize(title, Normalizer.Form.NFKC)
        .lowercase(Locale.ROOT)
        .replace(seriesWhitespaceRegex, " ")
        .trim()
