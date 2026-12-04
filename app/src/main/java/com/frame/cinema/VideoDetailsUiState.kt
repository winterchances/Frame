package com.frame.cinema

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember

internal class VideoDetailsUiState {
    val target: MutableState<VideoItem?> = mutableStateOf(null)
    val standaloneReviewId: MutableState<Long?> = mutableStateOf(null)
    val groupVideos: MutableState<List<VideoItem>> = mutableStateOf(emptyList())

    val swipeOffset = Animatable(0f)
    val swipeWidthPx = mutableFloatStateOf(0f)
    val cardBottomPx = mutableFloatStateOf(0f)
    val swipeSettling: MutableState<Boolean> = mutableStateOf(false)

    val editing: MutableState<Boolean> = mutableStateOf(false)
    val draft: MutableState<VideoDetailsDraft> = mutableStateOf(VideoDetailsDraft())
    val tagInput: MutableState<String> = mutableStateOf("")

    fun loadDraft(json: String?) {
        draft.value = VideoDetailsDraft.fromJson(json)
        tagInput.value = ""
    }

    fun resetEditor() {
        draft.value = VideoDetailsDraft()
        tagInput.value = ""
        editing.value = false
    }
}

@Composable
internal fun rememberVideoDetailsUiState(): VideoDetailsUiState =
    remember { VideoDetailsUiState() }
