package com.frame.cinema

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordSearchAndSortingTest {

    private fun video(
        id: Long,
        addedAt: Long = id,
        detailsJson: String? = null
    ) = VideoItem(
        id = id,
        uri = "content://video/" + id,
        name = "影片编号" + id,
        size = "",
        date = "",
        addedAt = addedAt,
        status = "watched",
        detailsJson = detailsJson
    )

    @Test
    fun libraryAndRecordSearchMatchEveryDetailField() {
        val item = video(
            id = 1L,
            detailsJson = """{"genre":"剧情","tags":["治愈","成长"],"production":"North Studio","platform":"Stream Box"}"""
        )

        listOf("剧情", "治愈", "成长", "North Studio", "Stream Box").forEach { query ->
            assertTrue("Expected search to match: " + query, matchesVideoLibrarySearch(item, query))
        }
        assertFalse(matchesVideoLibrarySearch(item, "完全不存在"))

        assertEquals(listOf("治愈"), matchingVideoDetailSearchValues(item, "治愈"))
        assertEquals(
            listOf("剧情", "治愈", "成长", "North Studio", "Stream Box"),
            videoLibraryDetailDisplayValues(item)
        )
    }

    @Test
    fun recordSearchHelpersUseTheSameDetailSearchPredicate() {
        data class SearchEntry(val videoId: Long, val title: String, val content: String)

        val linkedVideo = video(
            id = 9L,
            detailsJson = """{"genre":"纪录片","tags":["自然"],"production":"Field Studio","platform":"Local"}"""
        )
        val entry = SearchEntry(videoId = 9L, title = "随记标题", content = "一段随记")
        val reviewed = findMatchingRecordReviews(
            query = "自然",
            entries = listOf(entry),
            videoForEntry = { linkedVideo },
            contentForEntry = { it.content },
            titleForEntry = { it.title },
            matchesVideoName = ::matchesVideoLibrarySearch
        )
        assertEquals(listOf(entry), reviewed)

        val unreviewed = findMatchingUnreviewedRecordVideos(
            query = "Field Studio",
            videos = listOf(linkedVideo),
            entries = emptyList<SearchEntry>(),
            videoIdForEntry = { it.videoId },
            matchesVideoName = ::matchesVideoLibrarySearch
        )
        assertEquals(listOf(linkedVideo), unreviewed)
    }

    @Test
    fun recordSearchExcludesHiddenStandaloneCardsAndEntireHiddenWorks() {
        val firstEpisode = video(1L).copy(name = "作品 EP1")
        val secondEpisode = video(2L).copy(name = "作品 EP2")
        val visibleVideo = video(3L)
        val entries = listOf(
            ReviewEntry(id = 11L, videoId = 2L, content = "作品记录", createdAt = 11L),
            ReviewEntry(id = 22L, videoId = 3L, content = "可见记录", createdAt = 22L),
            ReviewEntry(id = 33L, videoId = null, content = "独立记录", title = "独立", createdAt = 33L),
            ReviewEntry(id = 44L, videoId = null, content = "合集记录", title = "作品", createdAt = 44L, seriesKey = "work:hidden")
        )
        val matches = findMatchingRecordReviews(
            query = "记录",
            entries = entries,
            videoForEntry = { entry -> listOf(firstEpisode, secondEpisode, visibleVideo).firstOrNull { it.id == entry.videoId } },
            contentForEntry = { it.content },
            titleForEntry = { it.title },
            matchesVideoName = ::matchesVideoLibrarySearch,
            hiddenStandaloneReviewIds = setOf(33L),
            hiddenVideoIds = setOf(1L),
            hiddenWorkIdentityKeys = setOf("work:hidden"),
            workIdentityKeyForVideo = { video ->
                if (video.id == 1L || video.id == 2L) "work:hidden" else null
            }
        )

        assertEquals(listOf(22L), matches.map { it.id })

        val hiddenUnreviewedEpisode = video(4L)
        val visibleUnreviewedVideo = video(5L)
        val unreviewed = findMatchingUnreviewedRecordVideos(
            query = "影片",
            videos = listOf(hiddenUnreviewedEpisode, visibleUnreviewedVideo),
            entries = entries,
            videoIdForEntry = { it.videoId },
            matchesVideoName = ::matchesVideoLibrarySearch,
            hiddenVideoIds = setOf(1L),
            hiddenWorkIdentityKeys = setOf("work:hidden"),
            workIdentityKeyForVideo = { video ->
                if (video.id == 1L || video.id == 2L || video.id == 4L) "work:hidden" else null
            }
        )
        assertEquals(listOf(visibleUnreviewedVideo), unreviewed)
    }

    @Test
    fun backupRoundTripsHiddenRecordCardIds() {
        val backup = LibraryBackup(
            videos = listOf(video(1L)),
            reviews = emptyList(),
            hiddenVideoIds = listOf(1L),
            hiddenStandaloneReviewIds = listOf(22L)
        )

        val json = com.google.gson.Gson().toJson(backup)
        val restored = com.google.gson.Gson().fromJson(json, LibraryBackup::class.java)

        assertEquals(listOf(1L), restored.hiddenVideoIds)
        assertEquals(listOf(22L), restored.hiddenStandaloneReviewIds)
    }

    @Test
    fun olderBackupsLeaveHiddenIdsAbsentForImportToClear() {
        val restored = com.google.gson.Gson().fromJson(
            """{"videos":[],"reviews":[]}""",
            LibraryBackup::class.java
        )

        assertNull(restored.hiddenVideoIds)
        assertNull(restored.hiddenStandaloneReviewIds)
    }

    @Test
    fun episodeRecordsForSameWorkAreCombinedIntoOneCardWithoutLosingEntryOwnership() {
        fun episode(id: Long, episode: Int) = video(id).copy(
            name = "测试剧集 EP" + episode,
            originalFileName = "测试剧集 EP" + episode + ".mkv",
            filenameMetadataJson = com.google.gson.Gson().toJson(
                ParsedFilenameMetadata(
                    chineseTitle = "测试剧集",
                    episodeStart = episode.toDouble(),
                    episodeEnd = episode.toDouble()
                )
            )
        )

        val first = episode(1L, 1)
        val second = episode(2L, 2)
        val third = episode(3L, 3)
        val otherWork = episode(4L, 1).copy(
            name = "另一部剧 EP1",
            originalFileName = "另一部剧 EP1.mkv",
            filenameMetadataJson = com.google.gson.Gson().toJson(
                ParsedFilenameMetadata(chineseTitle = "另一部剧", episodeStart = 1.0, episodeEnd = 1.0)
            )
        )
        val reviews = listOf(
            ReviewEntry(id = 11L, videoId = first.id, content = "第一集随记", createdAt = 100L),
            ReviewEntry(id = 22L, videoId = second.id, content = "第二集随记", createdAt = 200L),
            ReviewEntry(id = 44L, videoId = otherWork.id, content = "另一部剧随记", createdAt = 150L)
        )

        val result = buildRecordsPageData(
            videos = listOf(first, second, third, otherWork),
            hiddenVideoIds = emptySet(),
            hiddenStandaloneReviewIds = emptySet(),
            reviews = reviews,
            movieReviews = emptyList(),
            targetReviewId = null,
            sortMode = RecordSortMode.RECORD_TIME,
            sortDirection = SortDirection.DESCENDING
        )

        assertEquals(2, result.recordItems.size)
        val firstWorkCard = result.recordItems.first().first!!
        assertEquals("测试剧集", result.recordTitlesByCardId[firstWorkCard.id])
        assertEquals(setOf(1L, 2L, 3L), result.recordVideosByCardId[firstWorkCard.id].orEmpty().map { it.id }.toSet())
        assertEquals(
            listOf(22L, 11L),
            result.sortedReviewsByRecordCard[firstWorkCard.id].orEmpty().map { it.id }
        )
        assertEquals(
            listOf(2L, 1L),
            result.sortedReviewsByRecordCard[firstWorkCard.id].orEmpty().mapNotNull { it.videoId }
        )
        assertEquals(2, result.recordedWorksCount)
    }

    @Test
    fun recordTimeSortingKeepsRecordedItemsAheadOfUnrecordedInBothDirections() {
        val firstVideo = video(id = 1L, addedAt = 10L)
        val secondVideo = video(id = 2L, addedAt = 5L)
        val thirdVideo = video(id = 3L, addedAt = 20L)
        val reviews = listOf(
            ReviewEntry(id = 11L, videoId = firstVideo.id, content = "first", createdAt = 100L),
            ReviewEntry(id = 33L, videoId = thirdVideo.id, content = "third", createdAt = 300L),
            ReviewEntry(id = 44L, videoId = null, content = "standalone", title = "独立记录", createdAt = 200L)
        )

        val ascending = buildRecordsPageData(
            videos = listOf(firstVideo, secondVideo, thirdVideo),
            hiddenVideoIds = emptySet(),
            hiddenStandaloneReviewIds = emptySet(),
            reviews = reviews,
            movieReviews = emptyList(),
            targetReviewId = null,
            sortMode = RecordSortMode.RECORD_TIME,
            sortDirection = SortDirection.ASCENDING
        )
        assertEquals(listOf(1L, 3L, 2L), ascending.recordGroupVideos.map { it.id })
        assertEquals(listOf(1L, 44L, 3L, 2L), ascending.recordItems.map { it.first?.id ?: it.second!!.id })

        val descending = buildRecordsPageData(
            videos = listOf(firstVideo, secondVideo, thirdVideo),
            hiddenVideoIds = emptySet(),
            hiddenStandaloneReviewIds = emptySet(),
            reviews = reviews,
            movieReviews = emptyList(),
            targetReviewId = null,
            sortMode = RecordSortMode.RECORD_TIME,
            sortDirection = SortDirection.DESCENDING
        )
        assertEquals(listOf(3L, 1L, 2L), descending.recordGroupVideos.map { it.id })
        assertEquals(listOf(3L, 44L, 1L, 2L), descending.recordItems.map { it.first?.id ?: it.second!!.id })
    }
}
