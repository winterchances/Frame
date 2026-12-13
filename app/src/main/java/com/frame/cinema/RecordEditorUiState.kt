package com.frame.cinema

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember

/**
 * Draft and target state for creating and editing record notes.
 * Sheet navigation and selected-video ownership remain in MainActivity.
 */
internal class RecordEditorUiState(
    val content: MutableState<String>,
    val rating: MutableState<Float>,
    val title: MutableState<String>,
    val coverUri: MutableState<Uri?>,
    val coverPath: MutableState<String?>,
    val reviewId: MutableState<Long?>,
    val videoId: MutableState<Long?>,
    val standaloneGroupId: MutableState<Long?>,
    val seriesKey: MutableState<String?>,
    val showVideoActions: MutableState<Boolean>,
    val allowRating: MutableState<Boolean>
) {
    fun startNew(video: VideoItem?, showVideoActions: Boolean, allowRating: Boolean) {
        this.showVideoActions.value = showVideoActions
        this.allowRating.value = allowRating
        reviewId.value = null
        videoId.value = video?.id
        standaloneGroupId.value = null
        seriesKey.value = null
        content.value = ""
        rating.value = video?.rating ?: 0f
        title.value = ""
        coverUri.value = null
        coverPath.value = null
    }

    fun edit(entry: ReviewEntry) {
        reviewId.value = entry.id
        videoId.value = entry.videoId
        standaloneGroupId.value = entry.standaloneGroupId
        seriesKey.value = entry.seriesKey
        content.value = entry.content
        rating.value = entry.rating
        title.value = entry.title
        coverUri.value = null
        coverPath.value = entry.coverPath
    }

    fun startStandaloneChild(parent: ReviewEntry) {
        showVideoActions.value = false
        reviewId.value = null
        videoId.value = null
        standaloneGroupId.value = parent.id
        seriesKey.value = null
        content.value = ""
        rating.value = 0f
        title.value = parent.title
        coverUri.value = null
        coverPath.value = null
    }
}

@Composable
internal fun rememberRecordEditorUiState(): RecordEditorUiState = remember {
    RecordEditorUiState(
        content = mutableStateOf(""),
        rating = mutableFloatStateOf(0f),
        title = mutableStateOf(""),
        coverUri = mutableStateOf<Uri?>(null),
        coverPath = mutableStateOf<String?>(null),
        reviewId = mutableStateOf<Long?>(null),
        videoId = mutableStateOf<Long?>(null),
        standaloneGroupId = mutableStateOf<Long?>(null),
        seriesKey = mutableStateOf<String?>(null),
        showVideoActions = mutableStateOf(true),
        allowRating = mutableStateOf(true)
    )
}
