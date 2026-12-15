package com.frame.cinema

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LibrarySearchResultsTest {
    private fun video(id: Long, name: String) = VideoItem(
        id = id,
        uri = "content://video/$id",
        name = name,
        size = "",
        date = "",
        addedAt = id
    )

    @Test
    fun searchingDisplayedSeriesTitleReturnsOneCollectionInsteadOfDuplicateEpisodes() {
        val first = video(1, "第一集.mkv")
        val second = video(2, "第二集.mkv")
        val series = LibraryDisplayItem.Series(
            title = "自定义合集 Custom Collection",
            videos = listOf(first, second),
            identityKey = "manual:collection-1"
        )

        val results = buildLibrarySearchResults(
            query = "Custom Collection",
            videos = listOf(first, second),
            seriesItems = listOf(series),
            seriesTitleByVideoId = mapOf(1L to series.title, 2L to series.title)
        )

        assertEquals(1, results.size)
        val result = results.single() as? LibrarySearchResult.Series
        assertTrue(result != null)
        assertEquals(series.identityKey, result?.series?.identityKey)
    }

    @Test
    fun searchingEpisodeNameKeepsSeriesTitleAndEpisodeAsVideoResult() {
        val first = video(1, "作品 EP01.mkv")
        val second = video(2, "作品 EP02.mkv")
        val series = LibraryDisplayItem.Series(
            title = "作品",
            videos = listOf(first, second),
            identityKey = "title:作品"
        )

        val results = buildLibrarySearchResults(
            query = "EP02",
            videos = listOf(first, second),
            seriesItems = listOf(series),
            seriesTitleByVideoId = mapOf(1L to series.title, 2L to series.title)
        )

        assertEquals(1, results.size)
        val result = results.single() as? LibrarySearchResult.Video
        assertTrue(result != null)
        assertEquals(second.id, result?.video?.id)
        assertEquals(series.title, result?.seriesTitle)
    }
}
