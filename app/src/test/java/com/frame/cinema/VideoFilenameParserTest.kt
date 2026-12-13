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
}
