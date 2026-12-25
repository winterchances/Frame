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
        assertEquals(seriesKey, result.recordIdentityKeysByCardId.getValue(card.id))
        assertEquals(1, result.recordedWorksCount)
    }

    @Test
    fun recordNameSortUsesEditedSeriesCardTitle() {
        val seriesCard = episodeVideo(1L, 1.0).copy(name = "旧剧名")
        val regularCard = episodeVideo(2L, 2.0).copy(name = "Beta")
        val standalone = ReviewEntry(
            id = 90L,
            videoId = null,
            content = "独立随记",
            createdAt = 90L,
            title = "Gamma"
        )
        val items = listOf(
            Pair<VideoItem?, ReviewEntry?>(regularCard, null),
            Pair<VideoItem?, ReviewEntry?>(null, standalone),
            Pair<VideoItem?, ReviewEntry?>(seriesCard, null)
        )

        val ascending = sortRecordItemsByDisplayTitle(
            items,
            seriesTitlesByCardId = mapOf(seriesCard.id to "Alpha 合集"),
            sortDirection = SortDirection.ASCENDING
        )
        assertEquals(
            listOf("Alpha 合集", "Beta", "Gamma"),
            ascending.map { item -> item.first?.let { if (it.id == seriesCard.id) "Alpha 合集" else it.name } ?: item.second!!.title }
        )

        val descending = sortRecordItemsByDisplayTitle(
            items,
            seriesTitlesByCardId = mapOf(seriesCard.id to "Alpha 合集"),
            sortDirection = SortDirection.DESCENDING
        )
        assertEquals(
            listOf("Gamma", "Beta", "Alpha 合集"),
            descending.map { item -> item.first?.let { if (it.id == seriesCard.id) "Alpha 合集" else it.name } ?: item.second!!.title }
        )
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

    @Test
    fun equalPrimarySortValuesUseDirectionForAddedTimeAndIdTieBreakers() {
        val first = ReviewEntry(
            id = 1L,
            videoId = null,
            content = "第一条",
            createdAt = 100L,
            title = "相同标题"
        )
        val second = ReviewEntry(
            id = 2L,
            videoId = null,
            content = "第二条",
            createdAt = 100L,
            title = "相同标题"
        )

        RecordSortMode.values().forEach { mode ->
            val ascending = buildRecordsPageData(
                videos = emptyList(),
                hiddenVideoIds = emptySet(),
                hiddenStandaloneReviewIds = emptySet(),
                reviews = listOf(first, second),
                movieReviews = emptyList(),
                targetReviewId = null,
                sortMode = mode,
                sortDirection = SortDirection.ASCENDING
            )
            val descending = buildRecordsPageData(
                videos = emptyList(),
                hiddenVideoIds = emptySet(),
                hiddenStandaloneReviewIds = emptySet(),
                reviews = listOf(first, second),
                movieReviews = emptyList(),
                targetReviewId = null,
                sortMode = mode,
                sortDirection = SortDirection.DESCENDING
            )

            assertEquals(listOf(1L, 2L), ascending.recordItems.map { it.second!!.id })
            assertEquals(listOf(2L, 1L), descending.recordItems.map { it.second!!.id })
        }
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

    @Test
    fun manualSeriesCardCollectsSourceSeriesNotesWithoutDuplicatingThem() {
        fun namedEpisode(id: Long, title: String, episode: Int) = episodeVideo(id, episode.toDouble()).copy(
            name = "$title EP${episode.toString().padStart(2, '0')}.mkv",
            originalFileName = "$title EP${episode.toString().padStart(2, '0')}.mkv",
            filenameMetadataJson = """{"chineseTitle":"$title","episodeStart":$episode,"episodeEnd":$episode}"""
        )
        val videos = listOf(
            namedEpisode(1L, "作品甲", 1),
            namedEpisode(2L, "作品甲", 2),
            namedEpisode(3L, "作品乙", 1),
            namedEpisode(4L, "作品乙", 2)
        )
        val automaticIdentities = recordWorkIdentities(videos)
        val firstKey = automaticIdentities.getValue(1L).key
        val secondKey = automaticIdentities.getValue(3L).key
        val manual = ManualSeriesGroup(
            id = "manual-series",
            title = "跨作品合集",
            videoIds = listOf(1L, 2L, 3L, 4L),
            recordIdentityKeys = listOf(firstKey, secondKey)
        )
        val firstSeriesNote = ReviewEntry(
            id = 41L, videoId = null, content = "作品甲原有合集随记",
            createdAt = 41L, title = "作品甲", seriesKey = firstKey
        )
        val secondSeriesNote = ReviewEntry(
            id = 42L, videoId = null, content = "作品乙原有合集随记",
            createdAt = 42L, title = "作品乙", seriesKey = secondKey
        )

        val result = buildRecordsPageData(
            videos = videos,
            hiddenVideoIds = emptySet(),
            hiddenStandaloneReviewIds = emptySet(),
            reviews = listOf(firstSeriesNote, secondSeriesNote),
            movieReviews = emptyList(),
            targetReviewId = null,
            sortMode = RecordSortMode.ADDED,
            sortDirection = SortDirection.DESCENDING,
            manualGroups = listOf(manual)
        )

        assertTrue(result.standaloneReviews.isEmpty())
        assertEquals(1, result.recordItems.size)
        val card = result.recordItems.single().first!!
        assertEquals("跨作品合集", result.recordTitlesByCardId.getValue(card.id))
        assertEquals(setOf(1L, 2L, 3L, 4L), result.recordVideosByCardId.getValue(card.id).map { it.id }.toSet())
        assertEquals(setOf(41L, 42L), result.sortedReviewsByRecordCard.getValue(card.id).map { it.id }.toSet())
        assertEquals(1, result.recordedWorksCount)
    }

}
