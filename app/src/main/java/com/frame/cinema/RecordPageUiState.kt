package com.frame.cinema

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember

/**
 * UI state owned by the records page and its related search flows.
 * Search fields and targets remain transient; sort preferences remain saveable.
 */
internal class RecordPageUiState(
    val search: MutableState<String>,
    val reviewVideoSearch: MutableState<String>,
    val targetReviewId: MutableState<Long?>,
    val targetVideoId: MutableState<Long?>,
    val sortMode: MutableState<RecordSortMode>,
    val sortDirection: MutableState<SortDirection>
)

@Composable
internal fun rememberRecordPageUiState(): RecordPageUiState = RecordPageUiState(
    search = remember { mutableStateOf("") },
    reviewVideoSearch = remember { mutableStateOf("") },
    targetReviewId = remember { mutableStateOf<Long?>(null) },
    targetVideoId = remember { mutableStateOf<Long?>(null) },
    sortMode = rememberSaveable { mutableStateOf(RecordSortMode.WATCHED) },
    sortDirection = rememberSaveable { mutableStateOf(SortDirection.DESCENDING) }
)
