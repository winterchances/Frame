package com.frame.cinema

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember


internal fun <Entry> findMatchingRecordReviews(
    query: String,
    entries: List<Entry>,
    videoForEntry: (Entry) -> VideoItem?,
    contentForEntry: (Entry) -> String,
    titleForEntry: (Entry) -> String,
    matchesVideoName: (VideoItem, String) -> Boolean,
    hiddenStandaloneReviewIds: Set<Long> = emptySet(),
    hiddenVideoIds: Set<Long> = emptySet(),
    hiddenWorkIdentityKeys: Set<String> = emptySet(),
    workIdentityKeyForVideo: (VideoItem) -> String? = { null }
): List<Entry> {
    if (query.isBlank()) return emptyList()
    return entries.filter { entry ->
        if (entry is ReviewEntry &&
            (entry.id in hiddenStandaloneReviewIds ||
                entry.standaloneGroupId?.let { it in hiddenStandaloneReviewIds } == true ||
                entry.seriesKey?.let { it in hiddenWorkIdentityKeys } == true)
        ) return@filter false
        val linkedVideo = videoForEntry(entry)
        if (linkedVideo != null &&
            (linkedVideo.id in hiddenVideoIds ||
                workIdentityKeyForVideo(linkedVideo) in hiddenWorkIdentityKeys)
        ) return@filter false
        contentForEntry(entry).contains(query, true) ||
            titleForEntry(entry).contains(query, true) ||
            linkedVideo?.let { matchesVideoName(it, query) } == true
    }.take(30)
}

internal fun <Entry> findMatchingUnreviewedRecordVideos(
    query: String,
    videos: List<VideoItem>,
    entries: List<Entry>,
    videoIdForEntry: (Entry) -> Long?,
    matchesVideoName: (VideoItem, String) -> Boolean,
    hiddenVideoIds: Set<Long> = emptySet(),
    hiddenWorkIdentityKeys: Set<String> = emptySet(),
    workIdentityKeyForVideo: (VideoItem) -> String? = { null }
): List<VideoItem> {
    if (query.isBlank()) return emptyList()
    val reviewedVideoIds = entries.mapNotNull(videoIdForEntry).toSet()
    return videos.filter { video ->
        (video.status == "watched" || video.progress >= 100f) &&
            video.id !in reviewedVideoIds &&
            video.id !in hiddenVideoIds &&
            workIdentityKeyForVideo(video) !in hiddenWorkIdentityKeys &&
            matchesVideoName(video, query)
    }.take(30)
}

internal data class RecordSearchResults(
    val reviewedEntries: List<ReviewEntry>,
    val unreviewedVideos: List<VideoItem>
)

@Composable
internal fun rememberRecordSearchResults(
    query: String,
    reviewEntries: List<ReviewEntry>,
    videos: List<VideoItem>,
    videoById: Map<Long, VideoItem>,
    matchesVideoName: (VideoItem, String) -> Boolean,
    hiddenVideoIds: Set<Long> = emptySet(),
    hiddenStandaloneReviewIds: Set<Long> = emptySet(),
    workIdentityKeyByVideoId: Map<Long, String> = emptyMap()
): RecordSearchResults {
    val hiddenWorkIdentityKeys = remember(hiddenVideoIds, workIdentityKeyByVideoId) {
        hiddenVideoIds.mapNotNullTo(mutableSetOf()) { workIdentityKeyByVideoId[it] }
    }
    val workIdentityKeyForVideo: (VideoItem) -> String? = { video ->
        workIdentityKeyByVideoId[video.id]
    }
    val matchingReviewEntries = remember(
        query, reviewEntries, videoById, hiddenVideoIds, hiddenStandaloneReviewIds,
        hiddenWorkIdentityKeys, workIdentityKeyByVideoId
    ) {
        findMatchingRecordReviews(
            query = query,
            entries = reviewEntries,
            videoForEntry = { videoById[it.videoId] },
            contentForEntry = { it.content },
            titleForEntry = { it.title },
            matchesVideoName = matchesVideoName,
            hiddenStandaloneReviewIds = hiddenStandaloneReviewIds,
            hiddenVideoIds = hiddenVideoIds,
            hiddenWorkIdentityKeys = hiddenWorkIdentityKeys,
            workIdentityKeyForVideo = workIdentityKeyForVideo
        )
    }
    val matchingUnreviewedVideos = remember(
        query, videos, reviewEntries, hiddenVideoIds, hiddenWorkIdentityKeys, workIdentityKeyByVideoId
    ) {
        findMatchingUnreviewedRecordVideos(
            query = query,
            videos = videos,
            entries = reviewEntries,
            videoIdForEntry = { it.videoId },
            matchesVideoName = matchesVideoName,
            hiddenVideoIds = hiddenVideoIds,
            hiddenWorkIdentityKeys = hiddenWorkIdentityKeys,
            workIdentityKeyForVideo = workIdentityKeyForVideo
        )
    }
    return RecordSearchResults(
        reviewedEntries = matchingReviewEntries,
        unreviewedVideos = matchingUnreviewedVideos
    )
}
