package com.frame.cinema

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable

/**
 * Owns the UI state used by the library page and its category editor.
 *
 * Repository operations and drawer presentation remain coordinated by FrameNativeApp.
 */
@Stable
internal class LibraryUiState(
    val multiSelectMode: MutableState<Boolean>,
    val selectedVideoIds: MutableState<Set<Long>>,
    val categoryEditMode: MutableState<Boolean>,
    val editingCategoryName: MutableState<String?>,
    val editingCategoryDraft: MutableState<String>,
    val pendingCategoryDelete: MutableState<String?>,
    val categories: MutableState<List<String>>,
    val status: MutableState<String>,
    val category: MutableState<String>,
    val compact: MutableState<Boolean>,
    val sort: MutableState<SortMode>,
    val sortDirection: MutableState<SortDirection>
)

@Composable
internal fun rememberLibraryUiState(initialCategories: List<String>): LibraryUiState {
    val multiSelectMode = remember { mutableStateOf(false) }
    val selectedVideoIds = remember { mutableStateOf<Set<Long>>(emptySet()) }
    val categoryEditMode = remember { mutableStateOf(false) }
    val editingCategoryName = remember { mutableStateOf<String?>(null) }
    val editingCategoryDraft = remember { mutableStateOf("") }
    val pendingCategoryDelete = remember { mutableStateOf<String?>(null) }
    val categories = remember { mutableStateOf(initialCategories) }
    val status = rememberSaveable { mutableStateOf("全部") }
    val category = rememberSaveable { mutableStateOf("全部") }
    val compact = rememberSaveable { mutableStateOf(true) }
    val sort = rememberSaveable { mutableStateOf(SortMode.ADDED) }
    val sortDirection = rememberSaveable { mutableStateOf(SortDirection.DESCENDING) }

    return remember {
        LibraryUiState(
            multiSelectMode = multiSelectMode,
            selectedVideoIds = selectedVideoIds,
            categoryEditMode = categoryEditMode,
            editingCategoryName = editingCategoryName,
            editingCategoryDraft = editingCategoryDraft,
            pendingCategoryDelete = pendingCategoryDelete,
            categories = categories,
            status = status,
            category = category,
            compact = compact,
            sort = sort,
            sortDirection = sortDirection
        )
    }
}
