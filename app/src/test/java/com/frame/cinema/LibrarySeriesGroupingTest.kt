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
    fun recordWorkVideoIdsResolvesOnlyTheSelectedFilenameSeries() {
        val selected = video(1, "剧名 Series", "1")
        val sameWork = video(2, "剧名 Series", "2")
        val otherWork = video(3, "另一部剧 Another", "1")
        val unrelated = VideoItem(
            id = 4L, uri = "content://video/4", name = "Arrival (2016).mp4",
            size = "", date = "", addedAt = 4L
        )

        val ids = recordWorkVideoIds(selected, listOf(selected, sameWork, otherWork, unrelated))

        assertEquals(setOf(1L, 2L), ids.toSet())
    }

    @Test
    fun recordWorkVideoIdsKeepsFolderExtrasAndSeasonSubfoldersTogether() {
        val videos = listOf(
            video(1, "EP01.mp4", "1").copy(filenameMetadataJson = null),
            video(2, "EP02.mp4", "2").copy(filenameMetadataJson = null),
            video(3, "Behind the Scenes.mp4", "1").copy(filenameMetadataJson = null),
            video(4, "EP01.mp4", "1").copy(filenameMetadataJson = null),
            video(5, "EP02.mp4", "2").copy(filenameMetadataJson = null)
        )
        val sources = mapOf(
            1L to VideoFolderSource("tree://studio", "夜之回响/Season 1"),
            2L to VideoFolderSource("tree://studio", "夜之回响/Season 1"),
            3L to VideoFolderSource("tree://studio", "夜之回响/Extras"),
            4L to VideoFolderSource("tree://studio", "星之轨迹"),
            5L to VideoFolderSource("tree://studio", "星之轨迹")
        )

        val ids = recordWorkVideoIds(videos.first(), videos, sources)

        assertEquals(setOf(1L, 2L, 3L), ids.toSet())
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
    fun seasonAnchoredFolderKeepsNumericEpisodeOrderAndMovesSpecialsAfterRegularEpisodes() {
        fun file(id: Long, name: String) = VideoItem(
            id = id,
            uri = "content://video/$id",
            name = name,
            originalFileName = name,
            size = "",
            date = "",
            addedAt = id
        )

        val videos = listOf(
            file(1, "EP13.mp4"),
            file(2, "EP14.mp4"),
            file(3, "EP15.mp4"),
            file(4, "第一季.mp4"),
            file(5, "EP01.mp4"),
            file(6, "番外2.mp4"),
            file(7, "EP02.mp4"),
            file(8, "第二季.mp4")
        )
        val sources = videos.associate { video ->
            video.id to VideoFolderSource("tree://series", when (video.id) {
                1L, 2L, 3L -> "夜之回响/第一季"
                5L, 6L, 7L -> "夜之回响/第二季"
                else -> "夜之回响"
            })
        }

        val series = groupLibraryDisplayItems(videos, sources).single() as LibraryDisplayItem.Series

        assertEquals(
            listOf(4L, 1L, 2L, 3L, 8L, 5L, 7L, 6L),
            series.videos.map { it.id }
        )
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
    fun groupsStandaloneSpFilesWhenFolderTitleContainsBonusWord() {
        val videos = listOf(
            video(1, "SP1.mp4", "1").copy(originalFileName = "SP1.mp4", filenameMetadataJson = null),
            video(2, "SP2.mp4", "2").copy(originalFileName = "SP2.mp4", filenameMetadataJson = null),
            video(3, "SP3.mp4", "3").copy(originalFileName = "SP3.mp4", filenameMetadataJson = null),
            video(4, "SP4.mp4", "4").copy(originalFileName = "SP4.mp4", filenameMetadataJson = null)
        )
        val sources = videos.associate {
            it.id to VideoFolderSource("tree://library", "王储狂想曲番外")
        }

        val result = groupLibraryDisplayItems(videos, sources)

        assertEquals(1, result.size)
        val series = result.single() as LibraryDisplayItem.Series
        assertEquals("王储狂想曲番外", series.title)
        assertEquals(listOf(1L, 2L, 3L, 4L), series.videos.map { it.id })
        assertEquals(
            listOf("SP1", "SP2", "SP3", "SP4"),
            series.videos.map { video -> episodeBadgeText(video, series.title) }
        )
    }

    @Test
    fun folderDrawerKeepsUnnumberedBonusNextToNumberedBonusEpisodes() {
        val videos = listOf(
            video(1, "EP02.mp4", "2").copy(originalFileName = "EP02.mp4"),
            video(2, "番外1.mp4", "1").copy(
                originalFileName = "番外1.mp4",
                filenameMetadataJson = null
            ),
            video(3, "番外.mp4", "1").copy(
                originalFileName = "番外.mp4",
                filenameMetadataJson = null
            ),
            video(4, "EP01.mp4", "1").copy(originalFileName = "EP01.mp4"),
            video(5, "番外2.mp4", "2").copy(
                originalFileName = "番外2.mp4",
                filenameMetadataJson = null
            )
        )
        val sources = videos.associate {
            it.id to VideoFolderSource("tree://series", "夜之回响")
        }

        val series = groupLibraryDisplayItems(videos, sources).single() as LibraryDisplayItem.Series

        assertEquals(listOf(4L, 1L, 3L, 2L, 5L), series.videos.map { it.id })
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
    fun playbackIdentityUsesOnlySelectedEpisodeFolderProvenance() {
        val episode = video(1, "EP01.mp4", "1").copy(filenameMetadataJson = null)
        val source = VideoFolderSource("tree://library", "作品集/夜之回响/Season 1")

        val identity = recordWorkIdentity(episode, source)

        assertTrue(identity.isEpisode)
        assertEquals("夜之回响", identity.title)
        assertEquals("folder:tree://library:作品集/夜之回响", identity.key)
    }

    @Test
    fun playbackIdentityDoesNotTreatNonEpisodeFolderVideoAsSeriesEpisode() {
        val movie = VideoItem(
            id = 1L, uri = "content://video/1", name = "Arrival (2016).mp4",
            size = "", date = "", addedAt = 1L
        )
        val source = VideoFolderSource("tree://library", "电影/Arrival")

        val identity = recordWorkIdentity(movie, source)

        assertTrue(!identity.isEpisode)
        assertEquals("video:1", identity.key)
    }

    @Test
    fun newlyScannedEpisodeInheritsCategoryFromItsSeriesNotJustItsFolder() {
        val sharedSource = VideoFolderSource("tree://library", "下载")
        val existingVideos = listOf(
            video(1, "剧甲 SeriesA", "1").copy(category = "分类A"),
            video(2, "剧甲 SeriesA", "2").copy(category = "分类A"),
            video(3, "剧乙 SeriesB", "1").copy(category = "分类B"),
            video(4, "剧乙 SeriesB", "2").copy(category = "分类B")
        )
        // Existing files were first imported individually. The current scan
        // supplies provenance for them as well as for the new episode.
        val incomingSources = existingVideos.associate { it.id to sharedSource }
        val candidate = video(5, "剧甲 SeriesA", "3").copy(category = "全部分类")

        val inherited = inheritedCategoryForSeriesCandidate(
            existingVideos = existingVideos,
            storedFolderSources = emptyMap(),
            incomingFolderSources = incomingSources,
            candidate = candidate,
            candidateSource = sharedSource
        )

        assertEquals("分类A", inherited)
    }

    @Test
    fun newlyScannedEpisodeDoesNotInheritWhenItsSeriesHasConflictingCategories() {
        val source = VideoFolderSource("tree://library", "剧集/剧A")
        val existingVideos = listOf(
            video(1, "剧名 Series", "1").copy(category = "分类A"),
            video(2, "剧名 Series", "2").copy(category = "分类B")
        )
        val storedSources = existingVideos.associate { it.id to source }
        val candidate = video(3, "剧名 Series", "3")

        val inherited = inheritedCategoryForSeriesCandidate(
            existingVideos = existingVideos,
            storedFolderSources = storedSources,
            incomingFolderSources = emptyMap(),
            candidate = candidate,
            candidateSource = source
        )

        assertEquals(null, inherited)
    }

    @Test
    fun newlyScannedEpisodeUsesIncomingProvenanceForPreviouslyUntrackedSeries() {
        val source = VideoFolderSource("tree://library", "剧集/剧A")
        val existingVideos = (1L..7L).map { id ->
            video(id, "剧A Series", id.toString()).copy(category = "分类A")
        }
        val incomingSources = existingVideos.associate { it.id to source }
        val candidate = video(8, "剧A Series", "8")

        val inherited = inheritedCategoryForSeriesCandidate(
            existingVideos = existingVideos,
            storedFolderSources = emptyMap(),
            incomingFolderSources = incomingSources,
            candidate = candidate,
            candidateSource = source
        )

        assertEquals("分类A", inherited)
    }


    @Test
    fun groupsStandaloneSeasonFilesAndAuxiliaryVideosInTheSameWorkFolder() {
        val videos = listOf(
            VideoItem(1L, "content://video/1", "第一季.mp4", size = "", date = "", addedAt = 1L),
            VideoItem(2L, "content://video/2", "第二季.mp4", size = "", date = "", addedAt = 2L),
            VideoItem(3L, "content://video/3", "幕后花絮.mp4", size = "", date = "", addedAt = 3L),
            VideoItem(4L, "content://video/4", "预告片.mp4", size = "", date = "", addedAt = 4L)
        )
        val sources = videos.associate {
            it.id to VideoFolderSource("tree://library", "去月球")
        }

        val result = groupLibraryDisplayItems(videos, sources)

        assertEquals(1, result.size)
        val series = result.single() as LibraryDisplayItem.Series
        assertEquals("去月球", series.title)
        assertEquals(listOf(1L, 2L, 3L, 4L), series.videos.map { it.id })
    }

    @Test
    fun keepsClearlyDifferentWorkAsSingleBesideSeasonAnchoredFolderGroup() {
        val videos = listOf(
            VideoItem(1L, "content://video/1", "第一季.mp4", size = "", date = "", addedAt = 1L),
            VideoItem(2L, "content://video/2", "第二季.mp4", size = "", date = "", addedAt = 2L),
            VideoItem(3L, "content://video/3", "幕后花絮.mp4", size = "", date = "", addedAt = 3L),
            VideoItem(4L, "content://video/4", "另一部电影 (2016).mp4", size = "", date = "", addedAt = 4L),
            VideoItem(5L, "content://video/5", "另一部电影预告片.mp4", size = "", date = "", addedAt = 5L)
        )
        val sources = videos.associate {
            it.id to VideoFolderSource("tree://library", "去月球")
        }

        val result = groupLibraryDisplayItems(videos, sources)

        assertEquals(3, result.size)
        val series = result.filterIsInstance<LibraryDisplayItem.Series>().single()
        assertEquals(listOf(1L, 2L, 3L), series.videos.map { it.id })
        val unrelatedIds = result.filterIsInstance<LibraryDisplayItem.Single>()
            .map { it.video.id }.toSet()
        assertEquals(setOf(4L, 5L), unrelatedIds)
    }

    @Test
    fun doesNotGroupRepeatedStandaloneSeasonLabelsOrUnrelatedFolderFiles() {
        val repeatedSeason = listOf(
            VideoItem(1L, "content://video/1", "第一季.mp4", size = "", date = "", addedAt = 1L),
            VideoItem(2L, "content://video/2", "第一季-备份.mp4", size = "", date = "", addedAt = 2L)
        )
        val repeatedSources = repeatedSeason.associate {
            it.id to VideoFolderSource("tree://library", "去月球")
        }
        val repeatedResult = groupLibraryDisplayItems(repeatedSeason, repeatedSources)
        assertTrue(repeatedResult.all { it is LibraryDisplayItem.Single })

        val unrelated = listOf(
            VideoItem(3L, "content://video/3", "预告片.mp4", size = "", date = "", addedAt = 3L),
            VideoItem(4L, "content://video/4", "幕后花絮.mp4", size = "", date = "", addedAt = 4L)
        )
        val unrelatedSources = unrelated.associate {
            it.id to VideoFolderSource("tree://library", "去月球")
        }
        val unrelatedResult = groupLibraryDisplayItems(unrelated, unrelatedSources)
        assertTrue(unrelatedResult.all { it is LibraryDisplayItem.Single })
    }

    @Test
    fun groupsBareNumericFilesAcrossChineseSeasonFoldersAndKeepsSeasonOrder() {
        val videos = listOf(
            VideoItem(1L, "content://video/1", "02.mkv", size = "", date = "", addedAt = 1L),
            VideoItem(2L, "content://video/2", "01.mkv", size = "", date = "", addedAt = 2L),
            VideoItem(3L, "content://video/3", "02.mkv", size = "", date = "", addedAt = 3L),
            VideoItem(4L, "content://video/4", "01.mkv", size = "", date = "", addedAt = 4L)
        )
        val sources = mapOf(
            1L to VideoFolderSource("tree://series", "夜之回响/第一季"),
            2L to VideoFolderSource("tree://series", "夜之回响/第一季"),
            3L to VideoFolderSource("tree://series", "夜之回响/第二季"),
            4L to VideoFolderSource("tree://series", "夜之回响/第二季")
        )

        val result = groupLibraryDisplayItems(videos, sources)

        assertEquals(1, result.size)
        val series = result.single() as LibraryDisplayItem.Series
        assertEquals(listOf(2L, 1L, 4L, 3L), series.videos.map { it.id })
        // Season is inferred from folder provenance for sorting; it is not
        // persisted into the video's filename metadata.
        assertEquals(listOf("第一季", "第一季", "第二季", "第二季"), series.videos.map {
            sources.getValue(it.id).relativePath.substringAfterLast('/')
        })
    }


    @Test
    fun manualGroupOverridesOnlyItsSelectedMembersOfAnAutomaticSeries() {
        val videos = listOf(
            video(1, "剧名 Series", "1"),
            video(2, "剧名 Series", "2"),
            video(3, "剧名 Series", "3"),
            video(4, "剧名 Series", "4")
        )
        val manual = ManualSeriesGroup("manual-a", "精选合集", listOf(1L, 3L))

        val result = groupLibraryDisplayItems(videos, manualGroups = listOf(manual))

        assertEquals(2, result.size)
        val manualSeries = result[0] as LibraryDisplayItem.Series
        assertEquals("精选合集", manualSeries.title)
        assertEquals("manual:manual-a", manualSeries.identityKey)
        assertEquals(listOf(1L, 3L), manualSeries.videos.map { it.id })
        val remainingAutomatic = result[1] as LibraryDisplayItem.Series
        assertEquals(listOf(2L, 4L), remainingAutomatic.videos.map { it.id })
        assertTrue(remainingAutomatic.identityKey.startsWith("title:"))
    }

    @Test
    fun changingManualMembershipReusesCachedAutomaticGrouping() {
        var computationCount = 0
        val cache = LibrarySeriesGroupingCache { videos, sources ->
            computationCount++
            groupLibraryDisplayItemsAutomatically(videos, sources)
        }
        val videos = listOf(
            video(1, "剧名 Series", "1"),
            video(2, "剧名 Series", "2"),
            video(3, "剧名 Series", "3")
        )
        val automatic = cache.group(videos, emptyMap())
        assertEquals(1, computationCount)
        val manual = ManualSeriesGroup("manual-b", "手动合集", listOf(1L, 3L))

        val projected = cache.group(videos, emptyMap(), manualGroups = listOf(manual))

        assertEquals(1, computationCount)
        assertEquals("manual:manual-b", (projected.first() as LibraryDisplayItem.Series).identityKey)
        val cachedAutomatic = cache.cachedAutomaticGroup(videos, emptyMap())!!
        assertEquals(listOf(1L, 2L, 3L), (cachedAutomatic.single() as LibraryDisplayItem.Series).videos.map { it.id })
        assertEquals(listOf(1L, 2L, 3L), cache.cachedAutomaticSeriesMemberships(videos, emptyMap())!!.single().second)
        assertEquals(
            cache.cachedAutomaticSeriesMemberships(videos, emptyMap())!!.single().first,
            cache.cachedAutomaticSeriesKeysFullySelectedBy(videos, emptyMap(), setOf(1L, 2L, 3L)).single()
        )
        assertEquals(listOf(1L, 2L, 3L), (automatic.single() as LibraryDisplayItem.Series).videos.map { it.id })
    }

}
