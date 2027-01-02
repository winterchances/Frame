package com.frame.cinema

import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryEpisodeSortingTest {
    private val gson = Gson()

    @Test
    fun mergedEpisodeRangesSortByStartThenEndAndStayInOneWorkGroup() {
        val videos = listOf(
            video(1, "作品 EP1-3", 40, 1, 3),
            video(6, "作品 EP1-2", 50, 1, 2),
            video(2, "普通电影", 30),
            video(3, "作品 EP12-15", 20, 12, 15),
            video(4, "作品 EP5", 10, 5, 5),
            video(5, "作品 EP11", 5, 11, 11)
        )

        val sorted = sortLibraryVideos(videos, SortMode.ADDED, SortDirection.DESCENDING)

        assertEquals(
            listOf("作品 EP1-2", "作品 EP1-3", "作品 EP5", "作品 EP11", "作品 EP12-15", "普通电影"),
            sorted.map { it.name }
        )
    }

    @Test
    fun globalSortChangesWorkPlacementButNotAscendingEpisodeOrder() {
        val videos = listOf(
            video(1, "Zeta EP3", 30, 3, 3, title = "Zeta"),
            video(2, "Alpha EP2", 20, 2, 2, title = "Alpha"),
            video(3, "Zeta EP1", 10, 1, 1, title = "Zeta"),
            video(4, "Alpha EP1", 5, 1, 1, title = "Alpha")
        )

        val byAdded = sortLibraryVideos(videos, SortMode.ADDED, SortDirection.DESCENDING)
        assertEquals(
            listOf("Zeta EP1", "Zeta EP3", "Alpha EP1", "Alpha EP2"),
            byAdded.map { it.name }
        )

        val byName = sortLibraryVideos(videos, SortMode.NAME, SortDirection.ASCENDING)
        assertEquals(
            listOf("Alpha EP1", "Alpha EP2", "Zeta EP1", "Zeta EP3"),
            byName.map { it.name }
        )
    }

    @Test
    fun finalLibraryCardsSortByDisplayedSeriesTitle() {
        val cards = listOf(
            LibraryDisplayItem.Series("Zeta 合集", listOf(video(1, "Zeta EP1", 10))),
            LibraryDisplayItem.Single(video(2, "Beta", 20)),
            LibraryDisplayItem.Series("Alpha 合集", listOf(video(3, "Alpha EP1", 30)))
        )

        val sorted = sortLibraryDisplayItemsByName(cards, SortDirection.ASCENDING)

        assertEquals(
            listOf("Alpha 合集", "Beta", "Zeta 合集"),
            sorted.map {
                when (it) {
                    is LibraryDisplayItem.Single -> it.video.name
                    is LibraryDisplayItem.Series -> it.title
                }
            }
        )
    }

    @Test
    fun seriesDrawerUsesNewlyEditedEpisodeNumbers() {
        val videos = listOf(
            video(1, "剧集 EP03", 30, 3, 3).copy(nameManuallyEdited = true),
            video(2, "剧集 EP01", 20, 1, 1).copy(nameManuallyEdited = true),
            video(3, "剧集 EP02", 10, 2, 2).copy(nameManuallyEdited = true)
        )

        val sorted = sortLibrarySeriesEpisodesForDrawer(videos)

        assertEquals(listOf(2L, 3L, 1L), sorted.map { it.id })
    }

    @Test
    fun unnumberedBonusStaysAdjacentToNumberedBonusEpisodes() {
        val videos = listOf(
            video(1, "作品 EP01", 10, 1, 1),
            video(2, "番外2.mp4", 30, 2, 2).copy(
                originalFileName = "番外2.mp4",
                filenameMetadataJson = gson.toJson(
                    ParsedFilenameMetadata(chineseTitle = "作品", episodeStart = 2.0, episodeEnd = 2.0, episodeType = "番外")
                )
            ),
            video(3, "番外.mp4", 40).copy(
                originalFileName = "番外.mp4",
                filenameMetadataJson = gson.toJson(
                    ParsedFilenameMetadata(chineseTitle = "作品", episodeType = "番外")
                )
            ),
            video(4, "番外1.mp4", 20, 1, 1).copy(
                originalFileName = "番外1.mp4",
                filenameMetadataJson = gson.toJson(
                    ParsedFilenameMetadata(chineseTitle = "作品", episodeStart = 1.0, episodeEnd = 1.0, episodeType = "番外")
                )
            )
        )

        val sorted = sortLibrarySeriesEpisodesForDrawer(videos, "作品")

        assertEquals(listOf(1L, 3L, 4L, 2L), sorted.map { it.id })
    }

    @Test
    fun seriesTitleContextCorrectsStaleBonusMetadataBeforeSortingSpEpisodes() {
        val videos = listOf(
            video(1, "SP1.mp4", 10).copy(
                originalFileName = "SP1.mp4",
                filenameMetadataJson = gson.toJson(
                    ParsedFilenameMetadata(chineseTitle = "作品", episodeType = "番外")
                )
            ),
            video(2, "番外.mp4", 20).copy(
                originalFileName = "番外.mp4",
                filenameMetadataJson = gson.toJson(
                    ParsedFilenameMetadata(chineseTitle = "作品", episodeType = "番外")
                )
            )
        )

        val sorted = sortLibrarySeriesEpisodesForDrawer(videos, "作品番外")

        assertEquals(listOf(1L, 2L), sorted.map { it.id })
    }

    @Test
    fun videosWithoutEpisodesRemainStandaloneAndDifferentWorksDoNotMerge() {
        val videos = listOf(
            video(1, "作品甲 EP3", 40, 3, 3, title = "作品甲"),
            video(2, "插在中间的电影", 30),
            video(3, "作品乙 EP2", 20, 2, 2, title = "作品乙"),
            video(4, "作品甲 EP1", 10, 1, 1, title = "作品甲"),
            video(5, "作品乙 EP1", 5, 1, 1, title = "作品乙")
        )

        val sorted = sortLibraryVideos(videos, SortMode.ADDED, SortDirection.DESCENDING)

        assertEquals(
            listOf("作品甲 EP1", "作品甲 EP3", "插在中间的电影", "作品乙 EP1", "作品乙 EP2"),
            sorted.map { it.name }
        )
    }

    @Test
    fun seasonsSortBeforeEpisodeNumbersWithinOneWork() {
        val videos = listOf(
            video(1, "Series S02E01", 40, 1, 1, title = "Series", season = 2),
            video(2, "Series S01E02", 30, 2, 2, title = "Series", season = 1),
            video(3, "Series S01E01", 20, 1, 1, title = "Series", season = 1)
        )

        val sorted = sortLibraryVideos(videos, SortMode.ADDED, SortDirection.DESCENDING)

        assertEquals(
            listOf("Series S01E01", "Series S01E02", "Series S02E01"),
            sorted.map { it.name }
        )
    }


    @Test
    fun manuallyEditedEpisodeTitlesOverrideImportedEpisodeNumbers() {
        val videos = listOf(
            video(1, "剧集 EP03", 30, 1, 1).copy(nameManuallyEdited = true),
            video(2, "剧集 EP01", 20, 3, 3).copy(nameManuallyEdited = true),
            video(3, "剧集 EP02", 10, 2, 2).copy(nameManuallyEdited = true)
        )

        val sorted = sortLibraryVideos(videos, SortMode.ADDED, SortDirection.DESCENDING)

        assertEquals(listOf("剧集 EP01", "剧集 EP02", "剧集 EP03"), sorted.map { it.name })
    }

    @Test
    fun editedEpisodeNumberKeepsStoredSeasonWhenTitleOmitsSeason() {
        val renamedSeasonTwoEpisode = video(
            1, "剧集 EP01", 20, 4, 4, season = 2
        ).copy(nameManuallyEdited = true)
        val seasonOneEpisode = video(
            2, "剧集 S01E02", 10, 2, 2, season = 1
        )

        val sorted = sortLibrarySeriesEpisodesForDrawer(
            listOf(renamedSeasonTwoEpisode, seasonOneEpisode)
        )

        assertEquals(listOf(2L, 1L), sorted.map { it.id })
    }

    @Test
    fun decimalEpisodesSortBetweenAdjacentWholeNumbers() {
        val videos = listOf(
            video(1, "剧集 EP3", 40, 3, 3, title = "剧集"),
            video(2, "剧集 EP2.5", 30, 2, 2, title = "剧集").copy(
                filenameMetadataJson = gson.toJson(
                    ParsedFilenameMetadata(chineseTitle = "剧集", episodeStart = 2.5, episodeEnd = 2.5)
                )
            ),
            video(3, "剧集 EP10", 20, 10, 10, title = "剧集"),
            video(4, "剧集 EP2", 10, 2, 2, title = "剧集")
        )

        val sorted = sortLibraryVideos(videos, SortMode.ADDED, SortDirection.DESCENDING)

        assertEquals(
            listOf("剧集 EP2", "剧集 EP2.5", "剧集 EP3", "剧集 EP10"),
            sorted.map { it.name }
        )
    }


    @Test
    fun manuallyRenamedVideosWithStaleMetadataStillSortAsOneVisibleWork() {
        val videos = listOf(
            video(1, "新剧名 New Show", 30, 7, 7, title = "旧标题"),
            video(2, "新剧名 New Show", 20, 2, 2, title = "另一个旧标题"),
            video(3, "新剧名 New Show", 10, 5, 5, title = "第三个旧标题")
        )

        val sorted = sortLibraryVideos(videos, SortMode.ADDED, SortDirection.DESCENDING)

        assertEquals(listOf(2L, 3L, 1L), sorted.map { it.id })
    }

    @Test
    fun legacyVideosUseOriginalFileNameWhenStoredMetadataIsMissing() {
        val videos = listOf(
            video(1, "剧集 EP3", 30).copy(originalFileName = "剧集EP3.mkv"),
            video(2, "剧集 EP1", 10).copy(originalFileName = "剧集EP1.mkv")
        )

        val sorted = sortLibraryVideos(videos, SortMode.ADDED, SortDirection.DESCENDING)

        assertEquals(listOf("剧集 EP1", "剧集 EP3"), sorted.map { it.name })
    }

    private fun video(
        id: Long,
        name: String,
        addedAt: Long,
        episodeStart: Int? = null,
        episodeEnd: Int? = null,
        title: String = "作品",
        season: Int? = null
    ) = VideoItem(
        id = id,
        uri = "content://test/$id",
        name = name,
        size = "",
        date = "",
        addedAt = addedAt,
        filenameMetadataJson = episodeStart?.let {
            gson.toJson(
                ParsedFilenameMetadata(
                    chineseTitle = title,
                    season = season,
                    episodeStart = it.toDouble(),
                    episodeEnd = episodeEnd?.toDouble()
                )
            )
        }
    )
}
