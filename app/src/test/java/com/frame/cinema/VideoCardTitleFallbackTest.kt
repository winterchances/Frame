package com.frame.cinema

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoCardTitleFallbackTest {
    @Test
    fun englishOnlyTitlesAreNotTreatedAsChineseEnglishPairs() {
        assertFalse(containsChineseTitleCharacters("The First Word Comes First"))
        assertFalse(containsChineseTitleCharacters("1832: Sold to My First Love"))
    }

    @Test
    fun titlesContainingChineseKeepTheExistingBilingualPath() {
        assertTrue(containsChineseTitleCharacters("越位心跳 Off-Side Heartbeat"))
    }
}
