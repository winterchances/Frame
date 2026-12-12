package com.frame.cinema

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember

/**
 * Pending identifiers for actions initiated from record cards.
 * Local-video deletion remains owned by the library flow.
 */
internal class RecordPendingActionsUiState(
    val recordCardHideId: MutableState<Long?>,
    val recordCardWorkVideoIds: MutableState<List<Long>>,
    val standaloneRecordId: MutableState<Long?>,
    val standaloneRenameId: MutableState<Long?>,
    val standaloneCoverId: MutableState<Long?>
)

@Composable
internal fun rememberRecordPendingActionsUiState(): RecordPendingActionsUiState = remember {
    RecordPendingActionsUiState(
        recordCardHideId = mutableStateOf(null),
        recordCardWorkVideoIds = mutableStateOf(emptyList()),
        standaloneRecordId = mutableStateOf(null),
        standaloneRenameId = mutableStateOf(null),
        standaloneCoverId = mutableStateOf(null)
    )
}
