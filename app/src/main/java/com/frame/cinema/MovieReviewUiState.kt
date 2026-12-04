package com.frame.cinema

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.Composable

internal enum class MovieReviewScreen { LIST, DETAIL, EDITOR }

/**
 * Owns the saveable navigation and draft state for the movie-review flow.
 * Repository operations and page-transition coordination remain in MainActivity.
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
)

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
