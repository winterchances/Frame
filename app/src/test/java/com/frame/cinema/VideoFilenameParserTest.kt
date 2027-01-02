package com.frame.cinema

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VideoFilenameParserTest {
    @Test
    fun bilingualTitleKeepsFullWidthQuestionMarks() {
        assertEquals(
            "你们宿舍有直男吗？",
            splitDisplayVideoTitle("你们宿舍有直男吗？ Any Straight Guys in Your Dorm？").first
        )
        assertEquals(
            "Any Straight Guys in Your Dorm？",
            splitDisplayVideoTitle("你们宿舍有直男吗？ Any Straight Guys in Your Dorm？").second
        )
    }

    @Test
    fun bilingualTitleSupportsFullWidthCjkPunctuation() {
        val cases = listOf(
            "中文标题！ English Title！",
            "中文标题。 English Title。",
            "中文标题： English Title：",
            "中文标题、 English Title、",
            "中文标题（特别篇） English Title（Special）",
            "中文标题【特别篇】 English Title【Special】",
            "中文标题《特别篇》 English Title《Special》"
        )
        cases.forEach { title ->
            val (chinese, english) = splitDisplayVideoTitle(title)
            assertEquals(title.substringBefore(" English"), chinese)
            assertEquals(title.substringAfter("中文标题").let { "English Title" + it.substringAfter(" English Title", "") }, english)
        }
    }

    @Test
    fun episodeRangeIsExtractedWithoutLosingBilingualTitle() {
        val parsed = VideoFilenameParser.parse("越界EP1-3 Out of Line.mkv")!!
        assertEquals("越界", parsed.metadata.chineseTitle)
        assertEquals("Out of Line", parsed.metadata.englishTitle)
        assertEquals(1.0, parsed.metadata.episodeStart)
        assertEquals(3.0, parsed.metadata.episodeEnd)
    }

    @Test
    fun episodeOnlyFilenameUsesFolderWorkTitleForItsLabel() {
        val video = VideoItem(
            id = 1L,
            uri = "content://video/1",
            name = "EP01.mp4",
            originalFileName = "EP01.mp4",
            size = "",
            date = "",
            addedAt = 1L
        )

        assertEquals("EP1", episodeBadgeText(video, "夜之回响"))

        val numericOnly = video.copy(name = "01.mkv", originalFileName = "01.mkv")
        assertEquals("EP1", episodeBadgeText(numericOnly, "夜之回响"))
    }

    @Test
    fun episodeOnlySpecialMarkersAreParsedWithoutReadingWordsFromTheWorkTitle() {
        val cases = listOf(
            "SP1.mp4" to ("SP" to 1.0),
            "SP2.mp4" to ("SP" to 2.0),
            "SP3.mp4" to ("SP" to 3.0),
            "SP4.mp4" to ("SP" to 4.0)
        )
        cases.forEachIndexed { index, (fileName, expected) ->
            val parsed = VideoFilenameParser.parseWithWorkTitle(fileName, "王储狂想曲番外")!!
            assertEquals("王储狂想曲番外", parsed.displayTitle)
            assertEquals(expected.first, parsed.metadata.episodeType)
            assertEquals(expected.second, parsed.metadata.episodeStart)

            val video = VideoItem(
                id = index + 1L,
                uri = "content://video/${index + 1}",
                name = fileName,
                originalFileName = fileName,
                size = "",
                date = "",
                addedAt = index + 1L
            )
            assertEquals("SP${index + 1}", episodeBadgeText(video, "王储狂想曲番外"))
            assertEquals("SP${index + 1}", episodeDrawerTitle(video, "王储狂想曲番外"))
        }
    }

    @Test
    fun sourceSpMarkerOverridesStaleBonusTypeFromOlderMetadata() {
        val video = VideoItem(
            id = 91L,
            uri = "content://video/91",
            name = "SP1.mp4",
            originalFileName = "SP1.mp4",
            size = "",
            date = "",
            addedAt = 91L,
            filenameMetadataJson = """{"episodeType":"番外"}"""
        )
        assertEquals("SP1", episodeBadgeText(video, "王储狂想曲番外"))
        assertEquals("SP1", episodeDrawerTitle(video, "王储狂想曲番外"))
    }

    @Test
    fun unnumberedStandaloneBonusMarkerRemainsRecognizable() {
        val parsed = VideoFilenameParser.parseWithWorkTitle("番外.mp4", "王储狂想曲番外")!!
        assertEquals("番外", parsed.metadata.episodeType)
        assertNull(parsed.metadata.episodeStart)
    }

    @Test
    fun standaloneSeasonFileIsShownAsCardAndNotificationSubtitle() {
        val video = VideoItem(
            id = 11L,
            uri = "content://video/11",
            name = "第一季.mp4",
            originalFileName = "第一季.mp4",
            size = "",
            date = "",
            addedAt = 11L
        )

        assertEquals("第1季", episodeCardSubtitleText(video, "去月球"))
        assertEquals("第1季", groupedPlaybackSubtitle(video, "去月球"))
    }

    @Test
    fun groupedPlaybackUsesProjectedWorkTitleContextForEpisodeOnlyFiles() {
        val video = VideoItem(
            id = 12L,
            uri = "content://video/12",
            name = "EP03.mkv",
            originalFileName = "EP03.mkv",
            size = "",
            date = "",
            addedAt = 12L
        )
        assertEquals("EP3", groupedPlaybackSubtitle(video, "去月球"))
    }

    @Test
    fun decimalEpisodeInManualTitleWithoutFileExtensionIsNotStripped() {
        val parsed = VideoFilenameParser.parse("测试作品 EP2.5")
        assertEquals(2.5, parsed?.metadata?.episodeStart)
        assertEquals("测试作品", parsed?.displayTitle)
    }

    @Test
    fun manuallyEditedBilingualTitleRemovesEpisodeFromBothTitleParts() {
        val update = prepareManualVideoTitleUpdate(
            "边界EP2.5 The Boundary",
            existingFilenameMetadataJson = """{"season":2,"languageTags":["英语"],"subtitleTags":["中文字幕"],"technicalInfo":{"resolution":["1080P"]}}"""
        )
        assertEquals("边界 The Boundary", update.name)
        val metadata = com.google.gson.Gson().fromJson(
            update.filenameMetadataJson,
            ParsedFilenameMetadata::class.java
        )
        assertEquals("边界", metadata.chineseTitle)
        assertEquals("The Boundary", metadata.englishTitle)
        assertEquals(2.5, metadata.episodeStart)
        assertEquals(2, metadata.season)
        assertEquals(listOf("英语"), metadata.languageTags)
        assertEquals(listOf("中文字幕"), metadata.subtitleTags)
        assertEquals(listOf("1080P"), metadata.technicalInfo["resolution"])
    }

    @Test
    fun manuallyEditedTitleWithoutEpisodeUpdatesWorkTitleAndPreservesEpisodeMetadata() {
        val originalMetadata = """{"chineseTitle":"旧标题","englishTitle":"Old Show","season":2,"episodeStart":4,"episodeEnd":6}"""
        val update = prepareManualVideoTitleUpdate("新剧名 New Show", originalMetadata)
        assertEquals("新剧名 New Show", update.name)
        val metadata = com.google.gson.Gson().fromJson(
            update.filenameMetadataJson,
            ParsedFilenameMetadata::class.java
        )
        assertEquals("新剧名", metadata.chineseTitle)
        assertEquals("New Show", metadata.englishTitle)
        assertEquals(2, metadata.season)
        assertEquals(4.0, metadata.episodeStart)
        assertEquals(6.0, metadata.episodeEnd)
    }

    @Test
    fun manuallyEditedTitleCanSupplyOrOverrideEpisodeBadge() {
        val editedOnly = videoWithMetadata(null).copy(
            name = "测试作品 EP03",
            nameManuallyEdited = true
        )
        assertEquals("EP3", episodeBadgeText(editedOnly))

        val editedOverridesImported = videoWithMetadata(
            """{"chineseTitle":"测试作品","episodeStart":1,"episodeEnd":1}"""
        ).copy(
            name = "测试作品 EP03",
            nameManuallyEdited = true,
            originalFileName = "测试作品EP01.mkv"
        )
        assertEquals("EP3", episodeBadgeText(editedOverridesImported))
    }

    @Test
    fun manuallyEditedTitleWithoutEpisodeKeepsImportedEpisodeMetadata() {
        val edited = videoWithMetadata(
            """{"chineseTitle":"测试作品","episodeStart":2,"episodeEnd":2}"""
        ).copy(
            name = "我自己改的标题",
            nameManuallyEdited = true,
            originalFileName = "测试作品EP01.mkv"
        )
        assertEquals("EP2", episodeBadgeText(edited))
    }

    @Test
    fun episodeBadgeCacheInvalidatesWhenManualTitleFlagChanges() {
        val imported = videoWithMetadata(
            """{"chineseTitle":"测试作品","episodeStart":2,"episodeEnd":2}"""
        ).copy(
            name = "测试作品 EP2.5",
            originalFileName = "测试作品EP02.mkv",
            nameManuallyEdited = false
        )
        assertEquals("EP2", episodeBadgeText(imported))

        val manuallyEdited = imported.copy(nameManuallyEdited = true)
        assertEquals("EP2.5", episodeBadgeText(manuallyEdited))
    }

    @Test
    fun decimalEpisodesAndDecimalRangesAreParsedAndDisplayed() {
        val single = VideoFilenameParser.parse("作品 EP2.5.mkv")!!
        assertEquals(2.5, single.metadata.episodeStart)
        assertEquals(2.5, single.metadata.episodeEnd)
        assertEquals("EP2.5", episodeBadgeText(videoWithMetadata(
            """{"episodeStart":2.5,"episodeEnd":2.5}"""
        )))

        val range = VideoFilenameParser.parse("作品 EP2.5-3.5.mkv")!!
        assertEquals(2.5, range.metadata.episodeStart)
        assertEquals(3.5, range.metadata.episodeEnd)
        assertEquals("EP2.5-3.5", episodeBadgeText(videoWithMetadata(
            """{"episodeStart":2.5,"episodeEnd":3.5}"""
        )))
    }

    @Test
    fun episodeBadgeUsesSingleEpisodeAndRangeFormats() {
        val rangeVideo = videoWithMetadata("""{"episodeStart":1,"episodeEnd":3}""")
        val singleVideo = videoWithMetadata("""{"episodeStart":2,"episodeEnd":2}""")
        assertEquals("EP1-3", episodeBadgeText(rangeVideo))
        assertEquals("EP2", episodeBadgeText(singleVideo))
        assertNull(episodeBadgeText(videoWithMetadata(null)))
        val legacyVideo = videoWithMetadata(null).copy(
            originalFileName = "越界EP1-3 Out of Line.mkv"
        )
        assertEquals("EP1-3", episodeBadgeText(legacyVideo))
    }

    @Test
    fun episodeDrawerTitlePreservesDescriptiveSuffixAndRemovesExtension() {
        val video = videoWithMetadata("""{"episodeStart":1,"episodeEnd":1}""").copy(
            name = "剧A",
            originalFileName = "剧A EP01加长版.mp4"
        )
        assertEquals("EP1 加长版", episodeDrawerTitle(video))
    }

    @Test
    fun episodeDrawerTitleFallbackRemovesVideoExtension() {
        val video = videoWithMetadata(null).copy(
            name = "单集视频.mkv",
            originalFileName = null
        )
        assertEquals("单集视频", episodeDrawerTitle(video))
    }

    @Test
    fun episodeMetadataCacheInvalidatesWhenSourceFieldsChange() {
        val withoutEpisode = videoWithMetadata(null).copy(
            name = "测试作品",
            originalFileName = "测试作品.mkv"
        )
        assertNull(episodeMetadataForVideo(withoutEpisode)?.episodeStart)

        val storedWithoutEpisode = videoWithMetadata("""{"chineseTitle":"夜之回响"}""").copy(
            originalFileName = "夜之回响 01.mkv"
        )
        assertEquals(1.0, episodeMetadataForVideo(storedWithoutEpisode)?.episodeStart)

        val editedTitle = withoutEpisode.copy(
            name = "测试作品 EP2.5",
            nameManuallyEdited = true
        )
        assertEquals(2.5, episodeMetadataForVideo(editedTitle)?.episodeStart)

        val changedSourceFile = withoutEpisode.copy(
            originalFileName = "测试作品EP03.mkv"
        )
        assertEquals(3.0, episodeMetadataForVideo(changedSourceFile)?.episodeStart)
    }

    private fun videoWithMetadata(json: String?) = VideoItem(
        id = 1L,
        uri = "content://test/video",
        name = "测试",
        size = "",
        date = "",
        addedAt = 0L,
        filenameMetadataJson = json
    )

    @Test
    fun parsesChineseAndArabicSeasonAndEpisodeMarkers() {
        val cases = listOf(
            "夜之回响 第一集.mkv" to (null to 1.0),
            "夜之回响 第二集.mkv" to (null to 2.0),
            "夜之回响 第十二集.mkv" to (null to 12.0),
            "夜之回响 第一季 第一集.mkv" to (1 to 1.0),
            "夜之回响 第二季 第二集.mkv" to (2 to 2.0),
            "夜之回响 第2季 第12集.mkv" to (2 to 12.0),
            "夜之回响 Season 2 EP03.mkv" to (2 to 3.0),
            "夜之回响 S2E03.mkv" to (2 to 3.0)
        )
        cases.forEach { (filename, expected) ->
            val metadata = VideoFilenameParser.parse(filename)!!.metadata
            assertEquals(expected.first, metadata.season)
            assertEquals(expected.second, metadata.episodeStart)
        }
    }

    @Test
    fun parsesBareNumericDecimalAndEpisodeRangesOnlyWhenTitleContextExists() {
        val cases = listOf(
            "夜之回响 01.mkv" to (1.0 to 1.0),
            "夜之回响_002.mkv" to (2.0 to 2.0),
            "夜之回响 3.5.mkv" to (3.5 to 3.5),
            "夜之回响 1-3.mkv" to (1.0 to 3.0),
            "夜之回响 01~03.mkv" to (1.0 to 3.0),
            "夜之回响 第1-3集.mkv" to (1.0 to 3.0)
        )
        cases.forEach { (filename, expected) ->
            val metadata = VideoFilenameParser.parse(filename)!!.metadata
            assertEquals(expected.first, metadata.episodeStart)
            assertEquals(expected.second, metadata.episodeEnd)
        }
        assertNull(VideoFilenameParser.parse("01.mkv"))
        assertNull(VideoFilenameParser.parse("夜之回响 2024.mkv")?.metadata?.episodeStart)
        assertNull(VideoFilenameParser.parse("夜之回响 1080p.mkv")?.metadata?.episodeStart)
        assertNull(VideoFilenameParser.parse("夜之回响 v2.mkv")?.metadata?.episodeStart)
    }

    @Test
    fun bilingualTitleTrailingNumberIsNotAnEpisodeWithoutMatchingSeriesContext() {
        val fileName = "王子的黑手党骑士2 Royal Blood & Mafia Knight 2.mkv"
        val parsed = VideoFilenameParser.parse(fileName)!!
        assertNull(parsed.metadata.episodeStart)
        assertEquals("王子的黑手党骑士2", parsed.metadata.chineseTitle)
        assertEquals("Royal Blood & Mafia Knight 2", parsed.metadata.englishTitle)
        assertEquals(false, VideoFilenameParser.containsEpisodeMarker(fileName))

        val legacyFalsePositive = videoWithMetadata(
            """{"chineseTitle":"王子的黑手党骑士2","englishTitle":"Royal Blood & Mafia Knight","episodeStart":2,"episodeEnd":2}"""
        ).copy(name = fileName, originalFileName = fileName)
        assertNull(episodeBadgeText(legacyFalsePositive))

        val numberedEpisode = videoWithMetadata(null).copy(
            name = "王子的黑手党骑士2 Royal Blood & Mafia Knight 02.mkv",
            originalFileName = "王子的黑手党骑士2 Royal Blood & Mafia Knight 02.mkv"
        )
        assertEquals(
            "EP2",
            episodeBadgeText(numberedEpisode, "王子的黑手党骑士2 Royal Blood & Mafia Knight")
        )
    }

    @Test
    fun numberedSpecialMarkerDoesNotConsumeBonusWordInWorkTitle() {
        val parsed = VideoFilenameParser.parse("王储狂想曲番外 SP1.mkv")!!
        assertEquals("王储狂想曲番外", parsed.displayTitle)
        assertEquals("SP", parsed.metadata.episodeType)
        assertEquals(1.0, parsed.metadata.episodeStart)
    }

    @Test
    fun explicitEpisodeMarkersStillWinForBilingualTitles() {
        val parsed = VideoFilenameParser.parse(
            "王子的黑手党骑士2 Royal Blood & Mafia Knight EP02.mkv"
        )!!
        assertEquals(2.0, parsed.metadata.episodeStart)
        assertEquals("王子的黑手党骑士2", parsed.metadata.chineseTitle)
        assertEquals("Royal Blood & Mafia Knight", parsed.metadata.englishTitle)
    }

    @Test
    fun cardSubtitlePrefersDescriptiveEpisodeNameAndFallsBackToNumber() {
        val descriptive = videoWithMetadata(
            """{"episodeStart":1,"episodeEnd":1}"""
        ).copy(name = "剧A", originalFileName = "剧A EP01加长版.mp4")
        assertEquals("加长版", episodeCardSubtitleText(descriptive))

        val numbered = videoWithMetadata(null).copy(
            name = "夜之回响 01.mkv",
            originalFileName = "夜之回响 01.mkv"
        )
        assertEquals("EP1", episodeCardSubtitleText(numbered))
    }

    @Test
    fun parsesSpecialEpisodeKinds() {
        val cases = listOf(
            "夜之回响 SP1.mkv" to ("SP" to 1.0),
            "夜之回响 OVA2.mkv" to ("OVA" to 2.0),
            "夜之回响 OAD1.mkv" to ("OAD" to 1.0),
            "夜之回响 番外篇2.mkv" to ("番外" to 2.0),
            "夜之回响 特别篇3.mkv" to ("特别篇" to 3.0)
        )
        cases.forEach { (filename, expected) ->
            val metadata = VideoFilenameParser.parse(filename)!!.metadata
            assertEquals("夜之回响", metadata.displayTitle)
            assertEquals(expected.first, metadata.episodeType)
            assertEquals(expected.second, metadata.episodeStart)
        }
    }

    @Test
    fun recordTimelineLabelIncludesSeasonSpecialKindAndSeasonOnlyFiles() {
        val seasonOnly = videoWithMetadata(null).copy(
            name = "第一季.mp4",
            originalFileName = "第一季.mp4"
        )
        assertEquals("第1季", recordTimelineEntryLabel(seasonOnly, "去月球"))

        val seasonEpisode = videoWithMetadata(
            """{"season":2,"episodeStart":3,"episodeEnd":3}"""
        )
        assertEquals("第2季 EP3", recordTimelineEntryLabel(seasonEpisode, "夜之回响"))

        val folderSeasonEpisode = videoWithMetadata(null).copy(
            name = "EP03.mkv",
            originalFileName = "EP03.mkv"
        )
        assertEquals(
            "第2季 EP3",
            recordTimelineEntryLabel(
                folderSeasonEpisode,
                "夜之回响",
                VideoFolderSource("tree://series", "夜之回响/第二季")
            )
        )

        val specialCases = listOf(
            """{"episodeType":"SP","episodeStart":1,"episodeEnd":1}""" to "SP1",
            """{"episodeType":"OVA","episodeStart":2,"episodeEnd":2}""" to "OVA2",
            """{"episodeType":"OAD","episodeStart":1,"episodeEnd":1}""" to "OAD1",
            """{"episodeType":"番外","episodeStart":2,"episodeEnd":2}""" to "番外篇2",
            """{"episodeType":"特别篇","episodeStart":3,"episodeEnd":3}""" to "特别篇3"
        )
        specialCases.forEach { (metadata, expected) ->
            assertEquals(expected, recordTimelineEntryLabel(videoWithMetadata(metadata), "夜之回响"))
        }
    }

    @Test
    fun seasonOnlyMarkerIsNotMistakenForAnEpisode() {
        val parsed = VideoFilenameParser.parse("夜之回响 第一季.mkv")!!
        assertEquals("夜之回响", parsed.displayTitle)
        assertEquals(1, parsed.metadata.season)
        assertNull(parsed.metadata.episodeStart)
    }



    @Test
    fun parsesBracketedBareNumbersAndAdditionalRangeSeparators() {
        val cases = listOf(
            "夜之回响 (05).mkv" to (5.0 to 5.0),
            "夜之回响 [006].mkv" to (6.0 to 6.0),
            "夜之回响 {07}.mkv" to (7.0 to 7.0),
            "夜之回响 01–03.mkv" to (1.0 to 3.0),
            "夜之回响 04—06.mkv" to (4.0 to 6.0)
        )
        cases.forEach { (filename, expected) ->
            val metadata = VideoFilenameParser.parse(filename)!!.metadata
            assertEquals(expected.first, metadata.episodeStart)
            assertEquals(expected.second, metadata.episodeEnd)
        }
    }

    @Test
    fun parsesSpecialEpisodeRanges() {
        val cases = listOf(
            "夜之回响 SP1-2.mkv" to ("SP" to (1.0 to 2.0)),
            "夜之回响 OVA 1.5~2.5.mkv" to ("OVA" to (1.5 to 2.5)),
            "夜之回响 番外篇1至3.mkv" to ("番外" to (1.0 to 3.0)),
            "夜之回响 特别篇2–4.mkv" to ("特别篇" to (2.0 to 4.0))
        )
        cases.forEach { (filename, expected) ->
            val metadata = VideoFilenameParser.parse(filename)!!.metadata
            assertEquals("夜之回响", metadata.displayTitle)
            assertEquals(expected.first, metadata.episodeType)
            assertEquals(expected.second.first, metadata.episodeStart)
            assertEquals(expected.second.second, metadata.episodeEnd)
        }
        assertEquals(
            "SP1-2",
            episodeBadgeText(videoWithMetadata("""{"episodeType":"SP","episodeStart":1,"episodeEnd":2}"""))
        )
    }

}
