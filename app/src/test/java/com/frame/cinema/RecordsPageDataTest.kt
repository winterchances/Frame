package com.frame.cinema

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordsPageDataTest {
    @Test
    fun seriesLevelReviewAppearsInsideMatchingSeriesRecordCard() {
        val videos = listOf(episodeVideo(1L, 1.0), episodeVideo(2L, 2.0))
        val seriesKey = recordWorkIdentities(videos).getValue(1L).key
        val seriesReview = ReviewEntry(
            id = 30L,
            videoId = null,
            content = "整部作品的感想",
            createdAt = 30L,
            title = "剧名",
            seriesKey = seriesKey
        )

        val result = buildRecordsPageData(
            videos = videos,
            hiddenVideoIds = emptySet(),
            hiddenStandaloneReviewIds = emptySet(),
            reviews = listOf(seriesReview),
            movieReviews = emptyList(),
            targetReviewId = null,
            sortMode = RecordSortMode.ADDED,
            sortDirection = SortDirection.DESCENDING
        )

        assertTrue(result.standaloneReviews.isEmpty())
        assertEquals(1, result.recordItems.size)
        val card = result.recordItems.single().first!!
        assertEquals(listOf(seriesReview), result.sortedReviewsByRecordCard.getValue(card.id))
        assertEquals(2, result.recordVideosByCardId.getValue(card.id).size)
        assertEquals(1, result.recordedWorksCount)
    }

    @Test
    fun unmatchedSeriesKeyRemainsVisibleAsStandaloneReview() {
        val review = ReviewEntry(
            id = 31L,
            videoId = null,
            content = "旧合集随记",
            createdAt = 31L,
            title = "旧作品",
            seriesKey = "folder:removed"
        )
        val result = buildRecordsPageData(
            videos = emptyList(),
            hiddenVideoIds = emptySet(),
            hiddenStandaloneReviewIds = emptySet(),
            reviews = listOf(review),
            movieReviews = emptyList(),
            targetReviewId = null,
            sortMode = RecordSortMode.ADDED,
            sortDirection = SortDirection.DESCENDING
        )
        assertEquals(listOf(review), result.standaloneReviews)
    }

    private fun episodeVideo(id: Long, episode: Double) = VideoItem(
        id = id,
        uri = "content://video/$id",
        name = "剧名 EP${episode.toInt().toString().padStart(2, '0')}.mkv",
        originalFileName = "剧名 EP${episode.toInt().toString().padStart(2, '0')}.mkv",
        size = "",
        date = "",
        addedAt = id,
        filenameMetadataJson = """{"chineseTitle":"剧名","episodeStart":$episode,"episodeEnd":$episode}"""
    )
}
