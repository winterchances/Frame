package com.frame.cinema

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember


internal fun <Entry> findMatchingRecordReviews(
    query: String,
    entries: List<Entry>,
    videoForEntry: (Entry) -> VideoItem?,
    contentForEntry: (Entry) -> String,
    titleForEntry: (Entry) -> String,
    matchesVideoName: (VideoItem, String) -> Boolean
): List<Entry> {
    if (query.isBlank()) return emptyList()
    return entries.filter { entry ->
        val linkedVideo = videoForEntry(entry)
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
    matchesVideoName: (VideoItem, String) -> Boolean
): List<VideoItem> {
    if (query.isBlank()) return emptyList()
    val reviewedVideoIds = entries.mapNotNull(videoIdForEntry).toSet()
    return videos.filter { video ->
        (video.status == "watched" || video.progress >= 100f) &&
            video.id !in reviewedVideoIds &&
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
    matchesVideoName: (VideoItem, String) -> Boolean
): RecordSearchResults {
    val matchingReviewEntries = remember(query, reviewEntries, videoById) {
        findMatchingRecordReviews(
            query = query,
            entries = reviewEntries,
            videoForEntry = { videoById[it.videoId] },
            contentForEntry = { it.content },
            titleForEntry = { it.title },
            matchesVideoName = { video, value -> matchesVideoName(video, value) || matchesVideoLibrarySearch(video, value) }
        )
    }
    val matchingUnreviewedVideos = remember(query, videos, reviewEntries) {
        findMatchingUnreviewedRecordVideos(
            query = query,
            videos = videos,
            entries = reviewEntries,
            videoIdForEntry = { it.videoId },
            matchesVideoName = { video, value -> matchesVideoName(video, value) || matchesVideoLibrarySearch(video, value) }
        )
    }
    return RecordSearchResults(
        reviewedEntries = matchingReviewEntries,
        unreviewedVideos = matchingUnreviewedVideos
    )
}
