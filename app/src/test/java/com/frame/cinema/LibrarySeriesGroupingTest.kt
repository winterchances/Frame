package com.frame.cinema

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class LibrarySeriesGroupingTest {
    private fun video(id: Long, title: String, episode: String, end: String = episode): VideoItem {
        val metadata = """{"chineseTitle":"剧名","englishTitle":"Series","episodeStart":$episode,"episodeEnd":$end}"""
        return VideoItem(
            id = id,
            uri = "content://video/$id",
            name = title,
            size = "",
            date = "",
            addedAt = id,
            filenameMetadataJson = metadata
        )
    }

    @Test
    fun groupsSameVisibleTitleAndSortsEpisodesIncludingDecimalsAndRanges() {
        val title = "剧名 Series"
        val videos = listOf(
            video(1, title, "1", "6"),
            video(2, title, "7", "10"),
            video(3, title, "2.5"),
            video(4, title, "7.5"),
            video(5, title, "9.5"),
            video(6, title, "5.5"),
            video(7, title, "8.5")
        )

        val result = groupLibraryDisplayItems(videos)

        assertEquals(1, result.size)
        val series = result.single() as LibraryDisplayItem.Series
        assertEquals(title, series.title)
        assertEquals(listOf(1L, 3L, 6L, 2L, 4L, 7L, 5L), series.videos.map { it.id })
    }


    @Test
    fun groupsByVisibleTitleEvenWhenStoredMetadataTitleIsStale() {
        val visibleTitle = "新剧名 New Show"
        val first = video(1, visibleTitle, "1").copy(
            filenameMetadataJson = """{"chineseTitle":"旧标题","englishTitle":"Old Show","episodeStart":1,"episodeEnd":1}"""
        )
        val second = video(2, visibleTitle, "2").copy(
            filenameMetadataJson = """{"chineseTitle":"旧标题","englishTitle":"Old Show","episodeStart":2,"episodeEnd":2}"""
        )

        val result = groupLibraryDisplayItems(listOf(first, second))

        assertEquals(1, result.size)
        val series = result.single() as LibraryDisplayItem.Series
        assertEquals(visibleTitle, series.title)
        assertEquals(listOf(1L, 2L), series.videos.map { it.id })
    }


    @Test
    fun sameTitleVideoWithoutEpisodeMetadataRemainsStandalone() {
        val first = video(1, "剧名 Series", "1")
        val second = video(2, "剧名 Series", "2")
        val featurette = video(3, "剧名 Series", "3").copy(filenameMetadataJson = null)

        val result = groupLibraryDisplayItems(listOf(first, second, featurette))

        assertEquals(2, result.size)
        val series = result[0] as LibraryDisplayItem.Series
        assertEquals(listOf(1L, 2L), series.videos.map { it.id })
        assertEquals(3L, (result[1] as LibraryDisplayItem.Single).video.id)
    }

    @Test
    fun recordWorkIdentitiesUseLibraryFolderSeriesGrouping() {
        val first = video(1, "EP01.mp4", "1").copy(filenameMetadataJson = null)
        val second = video(2, "EP02.mp4", "2").copy(filenameMetadataJson = null)
        val videos = listOf(first, second)
        val sources = videos.associate {
            it.id to VideoFolderSource("tree://studio", "EMOstudio/夜之回响")
        }

        val identities = recordWorkIdentities(videos, sources)

        assertEquals(identities[1L]?.key, identities[2L]?.key)
        assertEquals("夜之回响", identities[1L]?.title)
        assertTrue(identities[1L]?.isEpisode == true)
    }

    @Test
    fun keepsDifferentVisibleTitlesSeparate() {
        val result = groupLibraryDisplayItems(
            listOf(video(1, "剧名 Series", "1"), video(2, "另一部剧 Another", "2"))
        )

        assertEquals(2, result.size)
        assertTrue(result.all { it is LibraryDisplayItem.Single })
    }

    @Test
    fun keepsSingleRecognizedEpisodeAsRegularVideoCard() {
        val result = groupLibraryDisplayItems(listOf(video(1, "剧名 Series", "2.5")))

        assertEquals(1, result.size)
        assertTrue(result.single() is LibraryDisplayItem.Single)
    }

    @Test
    fun doesNotGroupVideosWithoutEpisodeMetadata() {
        val first = video(1, "剧名 Series", "1").copy(filenameMetadataJson = null)
        val second = video(2, "剧名 Series", "2").copy(filenameMetadataJson = null)

        val result = groupLibraryDisplayItems(listOf(first, second))

        assertEquals(2, result.size)
        assertTrue(result.all { it is LibraryDisplayItem.Single })
    }

    @Test
    fun groupsAllVideosInSameWorkFolderIncludingUnnumberedExtras() {
        val videos = listOf(
            video(1, "EP01.mp4", "1"),
            video(2, "EP02.mp4", "2"),
            video(3, "SPECIAL万圣节特别视频.mp4", "1").copy(filenameMetadataJson = null),
            video(4, "TEASER.mp4", "1").copy(filenameMetadataJson = null)
        )
        val sources = videos.associate { it.id to VideoFolderSource("tree://movies", "EMOstudio/夜之回响") }

        val result = groupLibraryDisplayItems(videos, sources)

        assertEquals(1, result.size)
        val series = result.single() as LibraryDisplayItem.Series
        assertEquals("夜之回响", series.title)
        assertEquals(listOf(1L, 2L, 3L, 4L), series.videos.map { it.id })
    }

    @Test
    fun unnumberedExtrasWithDifferentNamesDoNotPreventFolderGrouping() {
        val videos = listOf(
            video(1, "EP02.mp4", "2").copy(filenameMetadataJson = null),
            video(2, "EP01.mp4", "1").copy(filenameMetadataJson = null),
            video(3, "Behind the Scenes.mp4", "1").copy(filenameMetadataJson = null),
            video(4, "Trailer.mp4", "1").copy(filenameMetadataJson = null)
        )
        val sources = videos.associate {
            it.id to VideoFolderSource("tree://studio", "夜之回响")
        }

        val result = groupLibraryDisplayItems(videos, sources)

        assertEquals(1, result.size)
        val series = result.single() as LibraryDisplayItem.Series
        assertEquals(listOf(2L, 1L, 3L, 4L), series.videos.map { it.id })
    }

    @Test
    fun mergesSeasonAndExtrasSubfoldersIntoTheirWorkFolder() {
        val videos = listOf(
            video(1, "EP02.mp4", "2"),
            video(2, "EP01.mp4", "1"),
            video(3, "SPECIAL.mp4", "1").copy(filenameMetadataJson = null)
        )
        val sources = mapOf(
            1L to VideoFolderSource("tree://movies", "EMOstudio/夜之回响/Season 1"),
            2L to VideoFolderSource("tree://movies", "EMOstudio/夜之回响/Season 1"),
            3L to VideoFolderSource("tree://movies", "EMOstudio/夜之回响/Extras")
        )

        val result = groupLibraryDisplayItems(videos, sources)

        assertEquals(1, result.size)
        val series = result.single() as LibraryDisplayItem.Series
        assertEquals("夜之回响", series.title)
        assertEquals(listOf(2L, 1L, 3L), series.videos.map { it.id })
    }

    @Test
    fun keepsDifferentWorkFoldersUnderOneProductionFolderSeparate() {
        val first = video(1, "EP01.mp4", "1").copy(filenameMetadataJson = null)
        val second = video(2, "EP02.mp4", "2").copy(filenameMetadataJson = null)
        val third = video(3, "EP01.mp4", "1").copy(filenameMetadataJson = null)
        val fourth = video(4, "EP02.mp4", "2").copy(filenameMetadataJson = null)
        val sources = mapOf(
            1L to VideoFolderSource("tree://movies", "EMOstudio/夜之回响"),
            2L to VideoFolderSource("tree://movies", "EMOstudio/夜之回响"),
            3L to VideoFolderSource("tree://movies", "EMOstudio/星之轨迹"),
            4L to VideoFolderSource("tree://movies", "EMOstudio/星之轨迹")
        )

        val result = groupLibraryDisplayItems(listOf(first, second, third, fourth), sources)

        assertEquals(2, result.size)
        assertEquals("夜之回响", (result[0] as LibraryDisplayItem.Series).title)
        assertEquals("星之轨迹", (result[1] as LibraryDisplayItem.Series).title)
    }

    @Test
    fun groupsWorkFoldersDirectlyUnderSelectedProductionRoot() {
        val videos = listOf(
            video(1, "EP02.mp4", "2").copy(filenameMetadataJson = null),
            video(2, "EP01.mp4", "1").copy(filenameMetadataJson = null),
            video(3, "EP02.mp4", "2").copy(filenameMetadataJson = null),
            video(4, "EP01.mp4", "1").copy(filenameMetadataJson = null)
        )
        val sources = mapOf(
            1L to VideoFolderSource("tree://studio", "夜之回响"),
            2L to VideoFolderSource("tree://studio", "夜之回响"),
            3L to VideoFolderSource("tree://studio", "星之轨迹"),
            4L to VideoFolderSource("tree://studio", "星之轨迹")
        )
        val result = groupLibraryDisplayItems(videos, sources)
        assertEquals(2, result.size)
        assertEquals("夜之回响", (result[0] as LibraryDisplayItem.Series).title)
        assertEquals(listOf(2L, 1L), (result[0] as LibraryDisplayItem.Series).videos.map { it.id })
        assertEquals("星之轨迹", (result[1] as LibraryDisplayItem.Series).title)
        assertEquals(listOf(4L, 3L), (result[1] as LibraryDisplayItem.Series).videos.map { it.id })
    }

    @Test
    fun doesNotGroupDifferentMoviesMerelyBecauseTheyShareAFolder() {
        val first = VideoItem(
            id = 101L, uri = "content://video/101", name = "Arrival (2016).mp4",
            size = "", date = "", addedAt = 101L
        )
        val second = VideoItem(
            id = 102L, uri = "content://video/102", name = "Dune (2021).mp4",
            size = "", date = "", addedAt = 102L
        )
        val sources = mapOf(
            101L to VideoFolderSource("tree://movies", "电影"),
            102L to VideoFolderSource("tree://movies", "电影")
        )

        val result = groupLibraryDisplayItems(listOf(first, second), sources)

        assertEquals(2, result.size)
        assertTrue(result.all { it is LibraryDisplayItem.Single })
    }

    @Test
    fun doesNotTreatGenericDownloadsFolderAsOneWork() {
        val videos = listOf(
            video(1, "EP01.mp4", "1").copy(filenameMetadataJson = null),
            video(2, "EP02.mp4", "2").copy(filenameMetadataJson = null)
        )
        val sources = videos.associate {
            it.id to VideoFolderSource("tree://root", "Downloads")
        }
        val result = groupLibraryDisplayItems(videos, sources)
        assertEquals(2, result.size)
        assertTrue(result.all { it is LibraryDisplayItem.Single })
    }

    @Test
    fun doesNotGroupEpisodeOnlyFilesInsideChineseMovieContainer() {
        val first = VideoItem(
            id = 201L, uri = "content://video/201", name = "EP01.mp4",
            size = "", date = "", addedAt = 201L
        )
        val second = VideoItem(
            id = 202L, uri = "content://video/202", name = "EP02.mp4",
            size = "", date = "", addedAt = 202L
        )
        val sources = mapOf(
            201L to VideoFolderSource("tree://movies", "电影"),
            202L to VideoFolderSource("tree://movies", "电影")
        )

        val result = groupLibraryDisplayItems(listOf(first, second), sources)

        assertEquals(2, result.size)
        assertTrue(result.all { it is LibraryDisplayItem.Single })
    }

    @Test
    fun doesNotGuessWhenOnlyProductionFolderAndEpisodeOnlyNamesAreAvailable() {
        val first = video(1, "EP01.mp4", "1").copy(filenameMetadataJson = null)
        val second = video(2, "EP02.mp4", "2").copy(filenameMetadataJson = null)
        val sources = mapOf(
            1L to VideoFolderSource("tree://movies", "EMOstudio"),
            2L to VideoFolderSource("tree://movies", "EMOstudio")
        )

        val result = groupLibraryDisplayItems(listOf(first, second), sources)

        assertEquals(2, result.size)
        assertTrue(result.all { it is LibraryDisplayItem.Single })
    }

    @Test
    fun doesNotTreatProductionStudioFolderAsWorkWhenFilenamesHaveNoWorkTitle() {
        val first = video(1, "EP01.mp4", "1").copy(filenameMetadataJson = null)
        val second = video(2, "EP02.mp4", "2").copy(filenameMetadataJson = null)
        val sources = mapOf(
            1L to VideoFolderSource("tree://movies", "电影/EMOstudio"),
            2L to VideoFolderSource("tree://movies", "电影/EMOstudio")
        )

        val result = groupLibraryDisplayItems(listOf(first, second), sources)

        assertEquals(2, result.size)
        assertTrue(result.all { it is LibraryDisplayItem.Single })
    }

    @Test
    fun groupingCacheRebindsPlaybackUpdatesWithoutRecomputingAndInvalidatesGroupingInputs() {
        var computationCount = 0
        val cache = LibrarySeriesGroupingCache { videos, sources ->
            computationCount++
            groupLibraryDisplayItems(videos, sources)
        }
        val first = video(1, "剧名 Series", "1")
        val second = video(2, "剧名 Series", "2")
        val original = listOf(first, second)

        val initial = cache.group(original, emptyMap())
        assertEquals(1, computationCount)
        assertTrue(initial.single() is LibraryDisplayItem.Series)

        val playbackRefresh = original.map { it.copy(progress = 42f, lastPlayedAt = 99L) }
        val refreshed = cache.group(playbackRefresh, emptyMap())
        assertEquals(1, computationCount)
        val refreshedSeries = refreshed.single() as LibraryDisplayItem.Series
        assertEquals(listOf(42f, 42f), refreshedSeries.videos.map { it.progress })

        val renamed = playbackRefresh.mapIndexed { index, item ->
            if (index == 0) item.copy(name = "新剧名 New Series") else item
        }
        cache.group(renamed, emptyMap())
        assertEquals(2, computationCount)

        val changedSources = renamed.associate { it.id to VideoFolderSource("tree://new", "作品集/剧名") }
        cache.group(renamed, changedSources)
        assertEquals(3, computationCount)
    }

    @Test
    fun staleGroupingRequestCannotOverwriteNewerProjection() {
        val oldGroupingStarted = CountDownLatch(1)
        val releaseOldGrouping = CountDownLatch(1)
        val executor = Executors.newSingleThreadExecutor()
        val cache = LibrarySeriesGroupingCache { videos, sources ->
            if (videos.firstOrNull()?.id == 1L) {
                oldGroupingStarted.countDown()
                check(releaseOldGrouping.await(5, TimeUnit.SECONDS))
            }
            groupLibraryDisplayItems(videos, sources)
        }
        val oldVideos = listOf(
            video(1, "旧剧名 Old Show", "1"),
            video(2, "旧剧名 Old Show", "2")
        )
        val latestVideos = listOf(
            video(11, "新剧名 New Show", "1"),
            video(12, "新剧名 New Show", "2")
        )

        try {
            val oldRequest = cache.beginRequest()
            val oldFuture = executor.submit<List<LibraryDisplayItem>> {
                cache.group(oldVideos, emptyMap(), oldRequest)
            }
            assertTrue(oldGroupingStarted.await(5, TimeUnit.SECONDS))

            val latestRequest = cache.beginRequest()
            val latestResult = cache.group(latestVideos, emptyMap(), latestRequest)
            assertTrue(cache.isCurrentRequest(latestRequest))
            assertEquals(listOf(11L, 12L), (latestResult.single() as LibraryDisplayItem.Series).videos.map { it.id })

            releaseOldGrouping.countDown()
            val staleResult = oldFuture.get(5, TimeUnit.SECONDS)

            assertTrue(staleResult.isEmpty())
            val cachedLatest = cache.cachedGroup(latestVideos, emptyMap())!!.single() as LibraryDisplayItem.Series
            assertEquals(listOf(11L, 12L), cachedLatest.videos.map { it.id })
        } finally {
            releaseOldGrouping.countDown()
            executor.shutdownNow()
        }
    }

    @Test
    fun filteredSeriesRetainsAllEpisodesForWholeSeriesActions() {
        val videos = listOf(
            video(1, "剧名 Series", "1"),
            video(2, "剧名 Series", "2"),
            video(3, "剧名 Series", "3")
        )
        val grouped = groupLibraryDisplayItems(videos).single() as LibraryDisplayItem.Series
        val visibleOnly = grouped.copy(videos = grouped.videos.take(1))

        assertEquals(listOf(1L), visibleOnly.videos.map { it.id })
        assertEquals(listOf(1L, 2L, 3L), visibleOnly.allVideos.map { it.id })
    }

    @Test
    fun newlyImportedEpisodesInheritCategoryFromMatchingWorkFolder() {
        val source = VideoFolderSource("tree://library", "剧集/剧A")
        // Seven episodes are already categorized; two previously imported episodes
        // still have the default category and must be corrected on the next scan.
        val existing = List(7) { source to "分类A" } + List(2) { source to "全部分类" }

        val inherited = inheritedCategoryForFolderSource(source, existing)

        assertEquals("分类A", inherited)
        val videos = (1L..9L).map { id ->
            video(id, "剧A Series", id.toString()).copy(
                category = if (id <= 7L) "分类A" else inherited ?: "全部分类"
            )
        }
        val visibleIds = videos.filter { it.category == "分类A" }.map { it.id }.toSet()
        val grouped = groupLibraryDisplayItems(videos).single() as LibraryDisplayItem.Series
        val categoryEpisodes = grouped.allVideos.filter { it.id in visibleIds }

        assertEquals(9, categoryEpisodes.size)
        assertEquals((1L..9L).toList(), categoryEpisodes.map { it.id })
    }

    @Test
    fun folderScanUsesNewlyDiscoveredSourcesForPreviouslyUntrackedVideos() {
        val source = VideoFolderSource("tree://library", "剧集/剧A")
        val existingVideos = (1L..7L).map { id ->
            video(id, "剧A Series", id.toString()).copy(category = "分类A")
        }
        // These videos were imported individually, so the database has no
        // stored provenance. The current folder scan identifies all seven.
        val incomingSources = existingVideos.associate { it.id to source }

        val candidates = folderCategorySourcesForImport(
            videos = existingVideos,
            storedFolderSources = emptyMap(),
            incomingFolderSources = incomingSources
        )

        assertEquals(7, candidates.size)
        assertEquals("分类A", inheritedCategoryForFolderSource(source, candidates))
    }

    @Test
    fun folderCategoryInheritanceRequiresOneUnambiguousCategory() {
        val source = VideoFolderSource("tree://library", "剧集/剧A")
        val otherFolder = VideoFolderSource("tree://library", "剧集/剧B")

        assertEquals(
            null,
            inheritedCategoryForFolderSource(
                source,
                listOf(source to "分类A", source to "分类B", source to "全部分类")
            )
        )
        assertEquals(
            null,
            inheritedCategoryForFolderSource(source, listOf(otherFolder to "分类A"))
        )
        assertEquals(
            "分类A",
            inheritedCategoryForFolderSource(source, listOf(source to "分类A", otherFolder to "分类B"))
        )
    }

}
