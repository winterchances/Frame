package com.frame.cinema

import android.net.Uri

/**
 * Coordinates record mutations while keeping UI state and sheet navigation in the caller.
 */
internal class RecordMutationCoordinator(
    private val repository: NativeLibraryRepository
) {
    fun saveStandaloneChild(
        reviewId: Long?,
        groupId: Long,
        content: String
    ): Long? {
        return if (reviewId == null) {
            repository.addStandaloneChildReview(groupId, content)
        } else {
            reviewId.takeIf { repository.updateStandaloneChildReview(it, groupId, content) }
        }
    }

    fun saveStandalone(
        reviewId: Long?,
        title: String,
        content: String,
        rating: Float,
        coverUri: Uri?,
        coverPath: String?,
        seriesKey: String? = null
    ): Long? {
        return if (reviewId == null) {
            repository.addStandaloneReview(title, content, rating, coverUri, seriesKey)
        } else {
            reviewId.takeIf {
                repository.updateStandaloneReview(
                    it,
                    title,
                    content,
                    rating,
                    coverUri,
                    coverPath,
                    seriesKey
                )
            }
        }
    }

    /** Returns the persisted review ID so the caller can update only that record. */
    fun saveVideoReview(
        reviewId: Long?,
        videoId: Long?,
        content: String,
        rating: Float
    ): Long? {
        return if (reviewId == null) {
            repository.addReview(videoId, content, rating).takeIf { it > 0L }
        } else {
            repository.updateReview(reviewId, videoId, content, 0f)
            reviewId
        }
    }

    fun deleteReview(reviewId: Long) {
        repository.deleteReview(reviewId)
    }

    fun updateStandaloneReviewCover(entry: ReviewEntry, uri: Uri): Boolean {
        return repository.updateStandaloneReview(
            entry.id,
            entry.title,
            entry.content,
            entry.rating,
            uri,
            entry.coverPath,
            entry.seriesKey
        )
    }

    fun updateStandaloneReviewRating(reviewId: Long, rating: Float) {
        repository.updateStandaloneReviewRating(reviewId, rating)
    }

    fun updateStandaloneReviewDetails(reviewId: Long, detailsJson: String?) {
        repository.updateStandaloneReviewDetails(reviewId, detailsJson)
    }

    fun hideVideoRecordCard(
        videoId: Long,
        visibilityState: RecordCardVisibilityState
    ) = hideVideoRecordCards(listOf(videoId), visibilityState)

    fun hideVideoRecordCard(
        videoId: Long,
        workVideos: List<VideoItem>,
        visibilityState: RecordCardVisibilityState
    ) = hideVideoRecordCards(workVideos.map { it.id } + videoId, visibilityState)

    fun hideVideoRecordCards(
        videoIds: Collection<Long>,
        visibilityState: RecordCardVisibilityState
    ) {
        videoIds.filter { it > 0L }.distinct().forEach(visibilityState::hideVideoCard)
    }

    fun deleteVideoRecordCard(
        videoId: Long,
        visibilityState: RecordCardVisibilityState
    ) = deleteVideoRecordCards(listOf(videoId), visibilityState)

    fun deleteVideoRecordCard(
        videoId: Long,
        workVideos: List<VideoItem>,
        visibilityState: RecordCardVisibilityState
    ) = deleteVideoRecordCards(workVideos.map { it.id } + videoId, visibilityState)

    fun deleteVideoRecordCards(
        videoIds: Collection<Long>,
        visibilityState: RecordCardVisibilityState
    ) {
        videoIds.filter { it > 0L }.distinct().forEach { videoId ->
            repository.deleteVideoRecords(videoId)
            visibilityState.hideVideoCard(videoId)
        }
    }

    fun hideStandaloneRecordCard(
        reviewId: Long,
        visibilityState: RecordCardVisibilityState
    ) {
        visibilityState.hideStandaloneCard(reviewId)
    }

    fun restoreVideoRecordCard(
        videoId: Long,
        visibilityState: RecordCardVisibilityState
    ) {
        visibilityState.restoreVideoCard(videoId)
    }

    fun restoreVideoRecordCards(
        videoIds: Collection<Long>,
        visibilityState: RecordCardVisibilityState
    ) {
        visibilityState.restoreVideoCards(videoIds)
    }
}
