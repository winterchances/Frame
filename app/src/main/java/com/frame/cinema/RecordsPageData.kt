package com.frame.cinema

internal data class RecordsPageData(
    val reviewsByVideo: Map<Long, List<ReviewEntry>>,
    val movieReviewsByVideo: Map<Long, List<MovieReviewEntry>>,
    val movieReviewsByStandalone: Map<Long, MovieReviewEntry>,
    val movieReviewCounts: Map<Long, Int>,
    val sortedReviewsByVideo: Map<Long, List<ReviewEntry>>,
    val sortedReviewsByStandaloneGroup: Map<Long, List<ReviewEntry>>,
    val targetReviewStandaloneGroupId: Long?,
    val standaloneReviews: List<ReviewEntry>,
    val recordItems: List<Pair<VideoItem?, ReviewEntry?>>,
    val recordGroupVideos: List<VideoItem>,
    val recordedWorksCount: Int,
    val noteCount: Int,
    val movieReviewCount: Int
)

internal fun buildRecordsPageData(
    videos: List<VideoItem>,
    hiddenVideoIds: Set<Long>,
    hiddenStandaloneReviewIds: Set<Long>,
    reviews: List<ReviewEntry>,
    movieReviews: List<MovieReviewEntry>,
    targetReviewId: Long?,
    sortMode: RecordSortMode,
    sortDirection: SortDirection
): RecordsPageData {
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
    val displayVideos = videos.filter { video ->
        if (video.id in hiddenVideoIds) return@filter false
        val completed = video.status == "watched" || video.progress >= 100f
        val hasReviews = reviewsByVideo[video.id].orEmpty().isNotEmpty()
        val hasMovieReviews = movieReviewsByVideo[video.id].orEmpty().isNotEmpty()
        completed || hasReviews || hasMovieReviews
    }.sortedWith { a, b ->
        val primary = when (sortMode) {
            RecordSortMode.ADDED -> a.addedAt.compareTo(b.addedAt)
            RecordSortMode.RECORD_TIME -> {
                val aHasRecords = reviewsByVideo[a.id].orEmpty().isNotEmpty() ||
                    movieReviewsByVideo[a.id].orEmpty().isNotEmpty()
                val bHasRecords = reviewsByVideo[b.id].orEmpty().isNotEmpty() ||
                    movieReviewsByVideo[b.id].orEmpty().isNotEmpty()
                when {
                    aHasRecords != bHasRecords -> if (aHasRecords) -1 else 1
                    aHasRecords -> {
                        val aRecordTime = maxOf(
                            reviewsByVideo[a.id].orEmpty().maxOfOrNull { it.createdAt } ?: 0L,
                            movieReviewsByVideo[a.id].orEmpty().maxOfOrNull { it.createdAt } ?: 0L
                        )
                        val bRecordTime = maxOf(
                            reviewsByVideo[b.id].orEmpty().maxOfOrNull { it.createdAt } ?: 0L,
                            movieReviewsByVideo[b.id].orEmpty().maxOfOrNull { it.createdAt } ?: 0L
                        )
                        aRecordTime.compareTo(bRecordTime)
                    }
                    else -> a.addedAt.compareTo(b.addedAt)
                }
            }
            RecordSortMode.NAME -> compareNaturalVideoNames(a.name, b.name)
            RecordSortMode.RATING -> a.rating.compareTo(b.rating)
            RecordSortMode.WATCHED -> a.lastPlayedAt.compareTo(b.lastPlayedAt)
        }
        val recordGroupOrder = if (sortMode == RecordSortMode.RECORD_TIME) {
            val aHasRecords = reviewsByVideo[a.id].orEmpty().isNotEmpty() ||
                movieReviewsByVideo[a.id].orEmpty().isNotEmpty()
            val bHasRecords = reviewsByVideo[b.id].orEmpty().isNotEmpty() ||
                movieReviewsByVideo[b.id].orEmpty().isNotEmpty()
            if (aHasRecords == bHasRecords) 0 else if (aHasRecords) -1 else 1
        } else 0
        val directed = if (recordGroupOrder != 0) recordGroupOrder else if (sortMode == RecordSortMode.RATING && (a.rating == 0f || b.rating == 0f)) {
            when {
                a.rating == 0f && b.rating > 0f -> 1
                a.rating > 0f && b.rating == 0f -> -1
                else -> 0
            }
        } else if (sortDirection == SortDirection.ASCENDING) primary else -primary
        if (directed != 0) directed else {
            val addedComparison = a.addedAt.compareTo(b.addedAt)
            if (addedComparison != 0) addedComparison else a.id.compareTo(b.id)
        }
    }
    val standaloneReviews = reviews.filter {
        it.videoId == null && it.standaloneGroupId == null && it.id !in hiddenStandaloneReviewIds
    }.sortedWith { a, b ->
        val primary = when (sortMode) {
            RecordSortMode.NAME -> compareNaturalVideoNames(a.title, b.title)
            RecordSortMode.RATING -> a.rating.compareTo(b.rating)
            RecordSortMode.ADDED, RecordSortMode.RECORD_TIME, RecordSortMode.WATCHED -> a.createdAt.compareTo(b.createdAt)
        }
        val directed = if (sortMode == RecordSortMode.RATING && (a.rating == 0f || b.rating == 0f)) {
            when {
                a.rating == 0f && b.rating > 0f -> 1
                a.rating > 0f && b.rating == 0f -> -1
                else -> 0
            }
        } else if (sortDirection == SortDirection.ASCENDING) primary else -primary
        if (directed != 0) directed else a.createdAt.compareTo(b.createdAt)
    }
    val recordItems = (displayVideos.map { Pair<VideoItem?, ReviewEntry?>(it, null) } +
        standaloneReviews.map { Pair<VideoItem?, ReviewEntry?>(null, it) })
        .sortedWith { a, b ->
            val aVideo = a.first
            val bVideo = b.first
            val aReview = a.second
            val bReview = b.second
            val primary = when (sortMode) {
                RecordSortMode.ADDED -> (aVideo?.addedAt ?: aReview!!.createdAt).compareTo(bVideo?.addedAt ?: bReview!!.createdAt)
                RecordSortMode.RECORD_TIME -> {
                    val aHasRecords = aReview != null || aVideo?.let { video ->
                        reviewsByVideo[video.id].orEmpty().isNotEmpty() ||
                            movieReviewsByVideo[video.id].orEmpty().isNotEmpty()
                    } == true
                    val bHasRecords = bReview != null || bVideo?.let { video ->
                        reviewsByVideo[video.id].orEmpty().isNotEmpty() ||
                            movieReviewsByVideo[video.id].orEmpty().isNotEmpty()
                    } == true
                    when {
                        aHasRecords != bHasRecords -> if (aHasRecords) -1 else 1
                        aHasRecords -> {
                            val aTime = aVideo?.let { video ->
                                maxOf(
                                    reviewsByVideo[video.id].orEmpty().maxOfOrNull { it.createdAt } ?: 0L,
                                    movieReviewsByVideo[video.id].orEmpty().maxOfOrNull { it.createdAt } ?: 0L
                                )
                            } ?: aReview!!.createdAt
                            val bTime = bVideo?.let { video ->
                                maxOf(
                                    reviewsByVideo[video.id].orEmpty().maxOfOrNull { it.createdAt } ?: 0L,
                                    movieReviewsByVideo[video.id].orEmpty().maxOfOrNull { it.createdAt } ?: 0L
                                )
                            } ?: bReview!!.createdAt
                            aTime.compareTo(bTime)
                        }
                        else -> (aVideo?.addedAt ?: aReview!!.createdAt)
                            .compareTo(bVideo?.addedAt ?: bReview!!.createdAt)
                    }
                }
                RecordSortMode.NAME -> compareNaturalVideoNames(
                    aVideo?.name ?: aReview!!.title,
                    bVideo?.name ?: bReview!!.title
                )
                RecordSortMode.RATING -> (aVideo?.rating ?: aReview!!.rating).compareTo(bVideo?.rating ?: bReview!!.rating)
                RecordSortMode.WATCHED -> (aVideo?.lastPlayedAt ?: aReview!!.createdAt).compareTo(bVideo?.lastPlayedAt ?: bReview!!.createdAt)
            }
            val aRating = aVideo?.rating ?: aReview!!.rating
            val bRating = bVideo?.rating ?: bReview!!.rating
            val recordGroupOrder = if (sortMode == RecordSortMode.RECORD_TIME) {
                val aHasRecords = aReview != null || aVideo?.let { video ->
                    reviewsByVideo[video.id].orEmpty().isNotEmpty() ||
                        movieReviewsByVideo[video.id].orEmpty().isNotEmpty()
                } == true
                val bHasRecords = bReview != null || bVideo?.let { video ->
                    reviewsByVideo[video.id].orEmpty().isNotEmpty() ||
                        movieReviewsByVideo[video.id].orEmpty().isNotEmpty()
                } == true
                if (aHasRecords == bHasRecords) 0 else if (aHasRecords) -1 else 1
            } else 0
            val directed = if (recordGroupOrder != 0) recordGroupOrder else if (sortMode == RecordSortMode.RATING && (aRating == 0f || bRating == 0f)) {
                when {
                    aRating == 0f && bRating > 0f -> 1
                    aRating > 0f && bRating == 0f -> -1
                    else -> 0
                }
            } else if (sortDirection == SortDirection.ASCENDING) primary else -primary
            if (directed != 0) directed else {
                val aTie = aVideo?.addedAt ?: aReview!!.createdAt
                val bTie = bVideo?.addedAt ?: bReview!!.createdAt
                val tie = aTie.compareTo(bTie)
                if (tie != 0) tie else {
                    val aId = aVideo?.id ?: aReview!!.id
                    val bId = bVideo?.id ?: bReview!!.id
                    aId.compareTo(bId)
                }
            }
        }
    val recordGroupVideos = recordItems.mapNotNull { it.first }
    val recordedVideoIds = buildSet {
        videos.filter { it.rating > 0f }.forEach { add(it.id) }
        reviews.mapNotNullTo(this) { it.videoId }
        movieReviews.filter { it.standaloneReviewId == null }.mapTo(this) { it.videoId }
    }
    val recordedWorksCount = recordedVideoIds.size +
        reviews.count { it.videoId == null && it.standaloneGroupId == null }

    return RecordsPageData(
        reviewsByVideo = reviewsByVideo,
        movieReviewsByVideo = movieReviewsByVideo,
        movieReviewsByStandalone = movieReviewsByStandalone,
        movieReviewCounts = movieReviewCounts,
        sortedReviewsByVideo = sortedReviewsByVideo,
        sortedReviewsByStandaloneGroup = sortedReviewsByStandaloneGroup,
        targetReviewStandaloneGroupId = targetReviewStandaloneGroupId,
        standaloneReviews = standaloneReviews,
        recordItems = recordItems,
        recordGroupVideos = recordGroupVideos,
        recordedWorksCount = recordedWorksCount,
        noteCount = reviews.size,
        movieReviewCount = movieReviews.size
    )
}
