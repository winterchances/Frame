package com.frame.cinema

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember

/**
 * Persists explicit record-card visibility choices independently of library membership.
 */
internal class RecordCardVisibilityState(
    private val preferences: SharedPreferences,
    val hiddenVideoIds: MutableState<Set<Long>>,
    val hiddenStandaloneReviewIds: MutableState<Set<Long>>
) {
    fun hideVideoCard(videoId: Long) {
        val updatedIds = hiddenVideoIds.value + videoId
        hiddenVideoIds.value = updatedIds
        preferences.edit()
            .putStringSet("removed_card_video_ids", updatedIds.map { it.toString() }.toSet())
            .apply()
    }

    fun hideStandaloneCard(reviewId: Long) {
        val updatedIds = hiddenStandaloneReviewIds.value + reviewId
        hiddenStandaloneReviewIds.value = updatedIds
        preferences.edit()
            .putStringSet("removed_standalone_review_ids", updatedIds.map { it.toString() }.toSet())
            .apply()
    }

    fun restoreVideoCard(videoId: Long) = restoreVideoCards(listOf(videoId))

    fun restoreVideoCards(videoIds: Collection<Long>) {
        val idsToRestore = videoIds.filter { it > 0L }.toSet()
        if (idsToRestore.isEmpty()) return
        val storedIds = preferences.getStringSet("removed_card_video_ids", emptySet())
            .orEmpty().mapNotNull { it.toLongOrNull() }.toSet()
        val updatedIds = storedIds - idsToRestore
        hiddenVideoIds.value = updatedIds
        preferences.edit()
            .putStringSet("removed_card_video_ids", updatedIds.map { it.toString() }.toSet())
            .apply()
    }

    fun replaceHiddenCards(videoIds: Collection<Long>, standaloneReviewIds: Collection<Long>) {
        val normalizedVideoIds = videoIds.filter { it > 0L }.toSet()
        val normalizedStandaloneIds = standaloneReviewIds.filter { it > 0L }.toSet()
        hiddenVideoIds.value = normalizedVideoIds
        hiddenStandaloneReviewIds.value = normalizedStandaloneIds
        preferences.edit()
            .putStringSet("removed_card_video_ids", normalizedVideoIds.map { it.toString() }.toSet())
            .putStringSet("removed_standalone_review_ids", normalizedStandaloneIds.map { it.toString() }.toSet())
            .apply()
    }

    fun clear() = replaceHiddenCards(emptySet(), emptySet())
}

@Composable
internal fun rememberRecordCardVisibilityState(context: Context): RecordCardVisibilityState {
    val preferences = remember(context) {
        context.getSharedPreferences("frame_record_card_visibility", Context.MODE_PRIVATE)
    }
    val hiddenVideoIds = remember {
        mutableStateOf(
            preferences.getStringSet("removed_card_video_ids", emptySet())
                .orEmpty().mapNotNull { it.toLongOrNull() }.toSet()
        )
    }
    val hiddenStandaloneIds = remember {
        mutableStateOf(
            preferences.getStringSet("removed_standalone_review_ids", emptySet())
                .orEmpty().mapNotNull { it.toLongOrNull() }.toSet()
        )
    }
    return remember(preferences, hiddenVideoIds, hiddenStandaloneIds) {
        RecordCardVisibilityState(preferences, hiddenVideoIds, hiddenStandaloneIds)
    }
}
