package com.frame.cinema

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember

/**
 * Record-card-only preview state for the shared floating context menu.
 * Shared menu visibility, geometry and video selection remain in MainActivity.
 */
internal class RecordContextMenuUiState(
    val standaloneEntry: MutableState<ReviewEntry?>,
    val expanded: MutableState<Boolean>
)

@Composable
internal fun rememberRecordContextMenuUiState(): RecordContextMenuUiState = remember {
    RecordContextMenuUiState(
        standaloneEntry = mutableStateOf(null),
        expanded = mutableStateOf(true)
    )
}
