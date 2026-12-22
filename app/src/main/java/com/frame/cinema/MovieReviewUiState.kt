package com.frame.cinema

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.Composable

internal enum class MovieReviewScreen { LIST, DETAIL, EDITOR }

/**
 * Owns the navigation, draft state and state transitions for the movie-review flow.
 * UI visibility and page refresh side effects remain with the caller.
 */
internal class MovieReviewUiState(
    val screen: MutableState<MovieReviewScreen?>,
    val videoId: MutableState<Long?>,
    val standaloneId: MutableState<Long?>,
    val selectedReviewId: MutableState<Long?>,
    val editingReviewId: MutableState<Long?>,
    val editorSession: MutableState<Int>,
    val editorReturnToList: MutableState<Boolean>,
    val draftTitle: MutableState<String>,
    val draftContent: MutableState<String>
) {
    fun openVideoReview(videoId: Long, existing: MovieReviewEntry?) {
        this.videoId.value = videoId
        standaloneId.value = null
        selectedReviewId.value = existing?.id
        editingReviewId.value = null
        draftTitle.value = ""
        draftContent.value = existing?.content.orEmpty()
        editorReturnToList.value = false
        screen.value = MovieReviewScreen.DETAIL
    }

    fun openStandaloneReview(root: ReviewEntry, existing: MovieReviewEntry?) {
        videoId.value = null
        standaloneId.value = root.id
        selectedReviewId.value = existing?.id
        editingReviewId.value = null
        draftTitle.value = root.title
        draftContent.value = existing?.content.orEmpty()
        editorReturnToList.value = false
        screen.value = MovieReviewScreen.DETAIL
    }

    fun openEditor(entry: MovieReviewEntry?) {
        editorReturnToList.value = true
        editorSession.value++
        editingReviewId.value = entry?.id
        selectedReviewId.value = entry?.id ?: selectedReviewId.value
        draftTitle.value = entry?.title.orEmpty()
        draftContent.value = entry?.content.orEmpty()
        screen.value = MovieReviewScreen.EDITOR
    }

    fun save(
        repository: NativeLibraryRepository,
        reviewEntries: List<ReviewEntry>,
        recordVideos: List<VideoItem>,
        movieReviewEntries: List<MovieReviewEntry>,
        content: String,
        scoreJson: String?
    ): Long? {
        val standaloneReviewId = standaloneId.value
        val editingId = selectedReviewId.value
        val workTitle = if (standaloneReviewId != null) {
            reviewEntries.firstOrNull { it.id == standaloneReviewId }?.title.orEmpty()
        } else {
            recordVideos.firstOrNull { it.id == videoId.value }?.name
                ?: movieReviewEntries.firstOrNull { it.id == editingId }?.title.orEmpty()
        }

        val savedId = (if (editingId == null) {
            if (standaloneReviewId != null) {
                repository.addStandaloneMovieReview(standaloneReviewId, content)
            } else {
                val targetVideoId = videoId.value ?: return null
                repository.addMovieReview(targetVideoId, workTitle, content, scoreJson)
            }
        } else {
            if (!repository.updateMovieReview(editingId, workTitle, content)) return null
            if (!repository.updateMovieReviewScores(editingId, scoreJson)) return null
            editingId
        }) ?: return null

        if (standaloneReviewId != null && editingId == null) repository.updateMovieReviewScores(savedId, scoreJson)
        selectedReviewId.value = savedId
        draftContent.value = content
        editorReturnToList.value = true
        editingReviewId.value = null
        return savedId
    }

    fun close() {
        screen.value = null
        videoId.value = null
        standaloneId.value = null
        selectedReviewId.value = null
        editingReviewId.value = null
        editorReturnToList.value = true
    }
}

@Composable
internal fun rememberMovieReviewUiState(): MovieReviewUiState = MovieReviewUiState(
    screen = rememberSaveable { mutableStateOf<MovieReviewScreen?>(null) },
    videoId = rememberSaveable { mutableStateOf<Long?>(null) },
    standaloneId = rememberSaveable { mutableStateOf<Long?>(null) },
    selectedReviewId = rememberSaveable { mutableStateOf<Long?>(null) },
    editingReviewId = rememberSaveable { mutableStateOf<Long?>(null) },
    editorSession = rememberSaveable { mutableIntStateOf(0) },
    editorReturnToList = rememberSaveable { mutableStateOf(true) },
    draftTitle = rememberSaveable { mutableStateOf("") },
    draftContent = rememberSaveable { mutableStateOf("") }
)
