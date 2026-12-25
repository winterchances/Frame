package com.frame.cinema

internal data class RecordsPageData(
    val reviewsByVideo: Map<Long, List<ReviewEntry>>,
    val movieReviewsByVideo: Map<Long, List<MovieReviewEntry>>,
    val movieReviewsByStandalone: Map<Long, MovieReviewEntry>,
    val movieReviewCounts: Map<Long, Int>,
    val sortedReviewsByVideo: Map<Long, List<ReviewEntry>>,
    val sortedReviewsByRecordCard: Map<Long, List<ReviewEntry>>,
    val recordVideosByCardId: Map<Long, List<VideoItem>>,
    val recordTitlesByCardId: Map<Long, String>,
    val recordIdentityKeysByCardId: Map<Long, String>,
    val movieReviewCountsByRecordCard: Map<Long, Int>,
    val sortedReviewsByStandaloneGroup: Map<Long, List<ReviewEntry>>,
    val targetReviewStandaloneGroupId: Long?,
    val standaloneReviews: List<ReviewEntry>,
    val recordItems: List<Pair<VideoItem?, ReviewEntry?>>,
    val recordGroupVideos: List<VideoItem>,
    val folderSources: Map<Long, VideoFolderSource>,
    val recordedWorksCount: Int,
    val noteCount: Int,
    val movieReviewCount: Int
)

/** Applies name sorting to the final record cards, including edited series titles. */
internal fun sortRecordItemsByDisplayTitle(
    items: List<Pair<VideoItem?, ReviewEntry?>>,
    seriesTitlesByCardId: Map<Long, String>,
    sortDirection: SortDirection
): List<Pair<VideoItem?, ReviewEntry?>> = items.sortedWith { first, second ->
    fun title(item: Pair<VideoItem?, ReviewEntry?>): String =
        item.first?.let { seriesTitlesByCardId[it.id] ?: it.name }
            ?: item.second?.title.orEmpty()
    val comparison = compareNaturalVideoNames(title(first), title(second))
    if (comparison != 0) {
        if (sortDirection == SortDirection.ASCENDING) comparison else -comparison
    } else {
        val firstAddedAt = first.first?.addedAt ?: first.second?.createdAt ?: 0L
        val secondAddedAt = second.first?.addedAt ?: second.second?.createdAt ?: 0L
        val addedComparison = firstAddedAt.compareTo(secondAddedAt)
        val tieComparison = if (addedComparison != 0) addedComparison
            else (first.first?.id ?: first.second?.id ?: 0L)
                .compareTo(second.first?.id ?: second.second?.id ?: 0L)
        if (sortDirection == SortDirection.ASCENDING) tieComparison else -tieComparison
    }
}

internal fun buildRecordsPageData(
    videos: List<VideoItem>,
    hiddenVideoIds: Set<Long>,
    hiddenStandaloneReviewIds: Set<Long>,
    reviews: List<ReviewEntry>,
    movieReviews: List<MovieReviewEntry>,
    targetReviewId: Long?,
    sortMode: RecordSortMode,
    sortDirection: SortDirection,
    folderSources: Map<Long, VideoFolderSource> = emptyMap(),
    manualGroups: List<ManualSeriesGroup> = emptyList()
): RecordsPageData {
    val identityByVideoId = recordWorkIdentities(videos, folderSources, manualGroups)
    fun identityFor(video: VideoItem): RecordWorkIdentity =
        identityByVideoId[video.id] ?: recordWorkIdentity(video)
    val videoIds = videos.mapTo(mutableSetOf()) { it.id }
    val activeManualGroups = manualGroups.filter { group ->
        group.videoIds.orEmpty().count { it in videoIds } >= 2
    }
    val seriesReviewKeysByIdentityKey = activeManualGroups.associate { group ->
        val key = "manual:${group.id}"
        key to (listOf(key) + group.recordIdentityKeys.orEmpty()).distinct()
    }
    fun seriesReviewKeysFor(identityKey: String): List<String> =
        seriesReviewKeysByIdentityKey[identityKey] ?: listOf(identityKey)
    val knownSeriesKeys = (
        identityByVideoId.values.groupBy { it.key }
            .filterValues { identities -> identities.size > 1 && identities.any { it.isEpisode } }
            .keys + seriesReviewKeysByIdentityKey.values.flatten()
        ).toSet()
    val seriesReviewsByKey = reviews.asSequence()
        .filter {
            it.videoId == null && it.standaloneGroupId == null &&
                it.id !in hiddenStandaloneReviewIds && it.seriesKey in knownSeriesKeys
        }
        .groupBy { it.seriesKey!! }
        .mapValues { (_, entries) -> entries.sortedByDescending { it.createdAt } }

    val reviewsByVideo = reviews.filter { it.videoId != null }.groupBy { it.videoId!! }
    val movieReviewsByVideo = movieReviews.filter { it.standaloneReviewId == null }.groupBy { it.videoId }
    val movieReviewsByStandalone = movieReviews.filter { it.standaloneReviewId != null }.associateBy { it.standaloneReviewId!! }
    val movieReviewCounts = movieReviewsByVideo.mapValues { (_, entries) -> entries.size }
    val sortedReviewsByVideo = reviewsByVideo.mapValues { (_, entries) -> entries.sortedByDescending { it.createdAt } }
    val sortedReviewsByStandaloneGroup = reviews.asSequence()
        .filter { it.standaloneGroupId != null }
        .groupBy { it.standaloneGroupId!! }
        .mapValues { (_, entries) -> entries.sortedByDescending { it.createdAt } }
    val targetReviewStandaloneGroupId = targetReviewId?.let { targetId ->
        reviews.firstOrNull { it.id == targetId }?.standaloneGroupId
    }
    fun videoHasRecords(video: VideoItem): Boolean =
        reviewsByVideo[video.id].orEmpty().isNotEmpty() ||
            movieReviewsByVideo[video.id].orEmpty().isNotEmpty() ||
            seriesReviewKeysFor(identityFor(video).key).any { seriesReviewsByKey.containsKey(it) }

    fun videoRecordTime(video: VideoItem): Long = maxOf(
        reviewsByVideo[video.id].orEmpty().maxOfOrNull { it.createdAt } ?: 0L,
        movieReviewsByVideo[video.id].orEmpty().maxOfOrNull { it.createdAt } ?: 0L,
        seriesReviewKeysFor(identityFor(video).key)
            .mapNotNull { key -> seriesReviewsByKey[key]?.maxOfOrNull { it.createdAt } }
            .maxOrNull() ?: 0L
    )

    val displayVideos = videos.filter { video ->
        if (video.id in hiddenVideoIds) return@filter false
        val completed = video.status == "watched" || video.progress >= 100f
        completed || videoHasRecords(video)
    }.sortedWith { a, b ->
        val directed = if (sortMode == RecordSortMode.RECORD_TIME) {
            val aHasRecords = videoHasRecords(a)
            val bHasRecords = videoHasRecords(b)
            when {
                aHasRecords != bHasRecords -> if (aHasRecords) -1 else 1
                aHasRecords -> {
                    val comparison = videoRecordTime(a).compareTo(videoRecordTime(b))
                    if (sortDirection == SortDirection.ASCENDING) comparison else -comparison
                }
                else -> {
                    val comparison = a.addedAt.compareTo(b.addedAt)
                    if (sortDirection == SortDirection.ASCENDING) comparison else -comparison
                }
            }
        } else {
            val primary = when (sortMode) {
                RecordSortMode.ADDED -> a.addedAt.compareTo(b.addedAt)
                RecordSortMode.NAME -> compareNaturalVideoNames(a.name, b.name)
                RecordSortMode.WATCHED -> a.lastPlayedAt.compareTo(b.lastPlayedAt)
                RecordSortMode.RATING -> 0
                RecordSortMode.RECORD_TIME -> 0
            }
            if (sortDirection == SortDirection.ASCENDING) primary else -primary
        }
        if (directed != 0) directed else {
            val addedComparison = a.addedAt.compareTo(b.addedAt)
            val tieComparison = if (addedComparison != 0) addedComparison else a.id.compareTo(b.id)
            if (sortDirection == SortDirection.ASCENDING) tieComparison else -tieComparison
        }
    }

    // Group only videos with a confidently parsed episode and work title. Films
    // and ambiguous filenames remain independent cards. The first item in the
    // selected record sort remains the representative card for its work.
    val videosByWork = linkedMapOf<String, MutableList<VideoItem>>()
    val workIdentityByKey = linkedMapOf<String, RecordWorkIdentity>()
    displayVideos.forEach { video ->
        val identity = identityFor(video)
        videosByWork.getOrPut(identity.key) { mutableListOf() }.add(video)
        workIdentityByKey.putIfAbsent(identity.key, identity)
    }
    val cardVideos = videosByWork.values.map { it.first() }
    val recordVideosByCardId = videosByWork.values.associate { group ->
        group.first().id to group
    }
    val recordTitlesByCardId = videosByWork.entries.associate { (key, group) -> group.first().id to workIdentityByKey.getValue(key).title }
    val recordIdentityKeysByCardId = videosByWork.entries.associate { (key, group) -> group.first().id to key }
    val mappedSeriesKeys = videosByWork.keys.flatMapTo(mutableSetOf()) { identityKey ->
        seriesReviewKeysFor(identityKey).filter { it in seriesReviewsByKey }
    }
    val sortedReviewsByRecordCard = videosByWork.entries.associate { (key, group) ->
        group.first().id to (
            group.flatMap { sortedReviewsByVideo[it.id].orEmpty() } +
                seriesReviewKeysFor(key).flatMap { seriesReviewsByKey[it].orEmpty() }
            ).sortedByDescending { it.createdAt }
    }
    val movieReviewCountsByRecordCard = videosByWork.values.associate { group ->
        group.first().id to group.sumOf { movieReviewCounts[it.id] ?: 0 }
    }

    val standaloneReviews = reviews.filter {
        it.videoId == null && it.standaloneGroupId == null &&
            it.id !in hiddenStandaloneReviewIds &&
            (it.seriesKey.isNullOrBlank() || it.seriesKey !in mappedSeriesKeys)
    }.sortedWith { a, b ->
        val primary = when (sortMode) {
            RecordSortMode.NAME -> compareNaturalVideoNames(a.title, b.title)
            RecordSortMode.ADDED, RecordSortMode.RECORD_TIME, RecordSortMode.WATCHED, RecordSortMode.RATING -> a.createdAt.compareTo(b.createdAt)
        }
        val directed = if (sortDirection == SortDirection.ASCENDING) primary else -primary
        if (directed != 0) directed else a.createdAt.compareTo(b.createdAt)
    }
    fun itemHasRecords(video: VideoItem?, review: ReviewEntry?): Boolean =
        review != null || (video != null && videoHasRecords(video))

    fun itemRecordTime(video: VideoItem?, review: ReviewEntry?): Long {
        if (review != null) return review.createdAt
        return video?.let { videoRecordTime(it) } ?: 0L
    }

    fun itemAddedTime(video: VideoItem?, review: ReviewEntry?): Long =
        video?.addedAt ?: review?.createdAt ?: 0L

    fun itemTitle(video: VideoItem?, review: ReviewEntry?): String =
        video?.let { recordTitlesByCardId[it.id] ?: it.name } ?: review?.title.orEmpty()

    fun itemWatchedTime(video: VideoItem?, review: ReviewEntry?): Long =
        video?.lastPlayedAt ?: review?.createdAt ?: 0L

    fun itemMovieReviewScore(video: VideoItem?, review: ReviewEntry?): Float? {
        val scoreJson = if (video != null) {
            recordVideosByCardId[video.id].orEmpty()
                .flatMap { movieReviewsByVideo[it.id].orEmpty() }
                .maxByOrNull { it.updatedAt }
                ?.scoreJson
        } else {
            review?.let { movieReviewsByStandalone[it.id]?.scoreJson }
        }
        return movieReviewAverageScore(scoreJson)
    }

    fun itemId(video: VideoItem?, review: ReviewEntry?): Long =
        video?.id ?: review?.id ?: 0L

    val recordItems = (cardVideos.map { Pair<VideoItem?, ReviewEntry?>(it, null) } +
        standaloneReviews.map { Pair<VideoItem?, ReviewEntry?>(null, it) })
        .sortedWith { a, b ->
            val aVideo = a.first
            val bVideo = b.first
            val aReview = a.second
            val bReview = b.second
            val directed = if (sortMode == RecordSortMode.RECORD_TIME) {
                val aHasRecords = itemHasRecords(aVideo, aReview)
                val bHasRecords = itemHasRecords(bVideo, bReview)
                when {
                    aHasRecords != bHasRecords -> if (aHasRecords) -1 else 1
                    aHasRecords -> {
                        val comparison = itemRecordTime(aVideo, aReview)
                            .compareTo(itemRecordTime(bVideo, bReview))
                        if (sortDirection == SortDirection.ASCENDING) comparison else -comparison
                    }
                    else -> {
                        val comparison = itemAddedTime(aVideo, aReview)
                            .compareTo(itemAddedTime(bVideo, bReview))
                        if (sortDirection == SortDirection.ASCENDING) comparison else -comparison
                    }
                }
            } else {
                val primary = when (sortMode) {
                    RecordSortMode.ADDED -> itemAddedTime(aVideo, aReview)
                        .compareTo(itemAddedTime(bVideo, bReview))
                    RecordSortMode.NAME -> compareNaturalVideoNames(
                        itemTitle(aVideo, aReview),
                        itemTitle(bVideo, bReview)
                    )
                    RecordSortMode.WATCHED -> itemWatchedTime(aVideo, aReview)
                        .compareTo(itemWatchedTime(bVideo, bReview))
                    RecordSortMode.RATING -> 0
                    RecordSortMode.RECORD_TIME -> 0
                }
                if (sortMode == RecordSortMode.RATING) {
                    val aScore = itemMovieReviewScore(aVideo, aReview)
                    val bScore = itemMovieReviewScore(bVideo, bReview)
                    when {
                        aScore == null && bScore != null -> 1
                        aScore != null && bScore == null -> -1
                        aScore == null && bScore == null -> 0
                        else -> {
                            val comparison = aScore!!.compareTo(bScore!!)
                            if (sortDirection == SortDirection.ASCENDING) comparison else -comparison
                        }
                    }
                } else if (sortDirection == SortDirection.ASCENDING) primary else -primary
            }
            if (directed != 0) directed else {
                val tie = itemAddedTime(aVideo, aReview).compareTo(itemAddedTime(bVideo, bReview))
                val tieComparison = if (tie != 0) tie
                    else itemId(aVideo, aReview).compareTo(itemId(bVideo, bReview))
                if (sortDirection == SortDirection.ASCENDING) tieComparison else -tieComparison
            }
        }

    val recordGroupVideos = recordItems.mapNotNull { it.first }
    val videoById = videos.associateBy { it.id }
    val recordedWorkKeys = buildSet {
        reviews.mapNotNull { it.videoId }.forEach { id ->
            videoById[id]?.let { add(identityFor(it).key) } ?: add("video:" + id)
        }
        movieReviews.filter { it.standaloneReviewId == null }.forEach { review ->
            videoById[review.videoId]?.let { add(identityFor(it).key) } ?: add("video:" + review.videoId)
        }
        videosByWork.keys.filter { identityKey ->
            seriesReviewKeysFor(identityKey).any { it in seriesReviewsByKey }
        }.forEach(::add)
    }
    val recordedWorksCount = recordedWorkKeys.size +
        reviews.count {
            it.videoId == null && it.standaloneGroupId == null &&
                (it.seriesKey.isNullOrBlank() || it.seriesKey !in mappedSeriesKeys)
        }

    return RecordsPageData(
        reviewsByVideo = reviewsByVideo,
        movieReviewsByVideo = movieReviewsByVideo,
        movieReviewsByStandalone = movieReviewsByStandalone,
        movieReviewCounts = movieReviewCounts,
        sortedReviewsByVideo = sortedReviewsByVideo,
        sortedReviewsByRecordCard = sortedReviewsByRecordCard,
        recordVideosByCardId = recordVideosByCardId,
        recordTitlesByCardId = recordTitlesByCardId,
        recordIdentityKeysByCardId = recordIdentityKeysByCardId,
        movieReviewCountsByRecordCard = movieReviewCountsByRecordCard,
        sortedReviewsByStandaloneGroup = sortedReviewsByStandaloneGroup,
        targetReviewStandaloneGroupId = targetReviewStandaloneGroupId,
        standaloneReviews = standaloneReviews,
        recordItems = recordItems,
        recordGroupVideos = recordGroupVideos,
        folderSources = folderSources,
        recordedWorksCount = recordedWorksCount,
        noteCount = reviews.size,
        movieReviewCount = movieReviews.size
    )
}


/**
 * Keeps the expensive records projection alive at the app composition level,
 * so leaving and re-entering the Records page does not rebuild it.
 */
internal class RecordsPageDataCache {
    private val _data = androidx.compose.runtime.mutableStateOf(emptyRecordsPageData())
    val data: androidx.compose.runtime.State<RecordsPageData> get() = _data
    private val _loaded = androidx.compose.runtime.mutableStateOf(false)
    val loaded: androidx.compose.runtime.State<Boolean> get() = _loaded
    private var generation = 0L

    suspend fun update(
        videos: List<VideoItem>,
        hiddenVideoIds: Set<Long>,
        hiddenStandaloneReviewIds: Set<Long>,
        reviews: List<ReviewEntry>,
        movieReviews: List<MovieReviewEntry>,
        sortMode: RecordSortMode,
        sortDirection: SortDirection,
        folderSources: Map<Long, VideoFolderSource> = emptyMap(),
        manualGroups: List<ManualSeriesGroup> = emptyList()
    ) {
        val request = ++generation
        val result = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            buildRecordsPageData(
                videos = videos,
                hiddenVideoIds = hiddenVideoIds,
                hiddenStandaloneReviewIds = hiddenStandaloneReviewIds,
                reviews = reviews,
                movieReviews = movieReviews,
                targetReviewId = null,
                sortMode = sortMode,
                sortDirection = sortDirection,
                folderSources = folderSources,
                manualGroups = manualGroups
            )
        }
        if (request == generation) {
            val linkedVideoIds = buildSet {
                reviews.mapNotNullTo(this) { it.videoId }
                movieReviews.filter { it.standaloneReviewId == null }.forEach { add(it.videoId) }
            }
            val completedVideoCount = videos.count { it.status == "watched" || it.progress >= 100f }
            val hiddenVideoCount = videos.count { it.id in hiddenVideoIds }
            android.util.Log.i(
                "FrameRecordsDiag",
                "projection videos=${videos.size}, completedVideos=$completedVideoCount, linkedReviewVideos=${linkedVideoIds.size}, hiddenVideoMatches=$hiddenVideoCount, reviews=${reviews.size}, movieReviews=${movieReviews.size}, hiddenStandalone=${hiddenStandaloneReviewIds.size}, videoCards=${result.recordVideosByCardId.size}, standaloneCards=${result.standaloneReviews.size}, totalCards=${result.recordItems.size}"
            )
            _data.value = result
            _loaded.value = true
        }
    }
}

private fun emptyRecordsPageData() = RecordsPageData(
    reviewsByVideo = emptyMap(),
    movieReviewsByVideo = emptyMap(),
    movieReviewsByStandalone = emptyMap(),
    movieReviewCounts = emptyMap(),
    sortedReviewsByVideo = emptyMap(),
    sortedReviewsByRecordCard = emptyMap(),
    recordVideosByCardId = emptyMap(),
    recordTitlesByCardId = emptyMap(),
    recordIdentityKeysByCardId = emptyMap(),
    movieReviewCountsByRecordCard = emptyMap(),
    sortedReviewsByStandaloneGroup = emptyMap(),
    targetReviewStandaloneGroupId = null,
    standaloneReviews = emptyList(),
    recordItems = emptyList(),
    recordGroupVideos = emptyList(),
    folderSources = emptyMap(),
    recordedWorksCount = 0,
    noteCount = 0,
    movieReviewCount = 0
)
