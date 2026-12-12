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
        assertEquals(1, parsed.metadata.episodeStart)
        assertEquals(3, parsed.metadata.episodeEnd)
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
