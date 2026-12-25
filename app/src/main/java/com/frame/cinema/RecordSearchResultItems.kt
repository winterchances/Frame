package com.frame.cinema

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
internal fun ReviewedRecordSearchResultItem(
    entry: ReviewEntry,
    video: VideoItem?,
    matchingMetadata: String = "",
    displayTitle: String? = null,
    modifier: Modifier,
    onClick: () -> Unit,
    onLongPress: (androidx.compose.ui.geometry.Rect) -> Unit
) {
    var cardBounds by remember(entry.id) { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    RecordSearchResultCard(
        modifier = modifier
            .shadow(
                4.dp,
                RoundedCornerShape(16.dp),
                ambientColor = Color.Black.copy(alpha = .03f),
                spotColor = Color.Black.copy(alpha = .03f)
            )
            .clip(RoundedCornerShape(16.dp))
            .onGloballyPositioned { cardBounds = it.boundsInRoot() }
            .pointerInput(entry.id) {
                detectTapGestures(
                    onTap = { onClick() },
                    onLongPress = { if (cardBounds != androidx.compose.ui.geometry.Rect.Zero) onLongPress(cardBounds) }
                )
            },
        content = {
            ReviewedRecordSearchResultContent(
                entry = entry,
                video = video,
                matchingMetadata = matchingMetadata,
                displayTitle = displayTitle
            )
        }
    )
}

@Composable
internal fun UnreviewedVideoSearchResultItem(
    video: VideoItem,
    matchingMetadata: String,
    modifier: Modifier,
    onClick: () -> Unit,
    onLongPress: (androidx.compose.ui.geometry.Rect) -> Unit
) {
    var cardBounds by remember(video.id) { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    RecordSearchResultCard(
        modifier = modifier
            .shadow(
                4.dp,
                RoundedCornerShape(16.dp),
                ambientColor = Color.Black.copy(alpha = .03f),
                spotColor = Color.Black.copy(alpha = .03f)
            )
            .clip(RoundedCornerShape(16.dp))
            .onGloballyPositioned { cardBounds = it.boundsInRoot() }
            .pointerInput(video.id) {
                detectTapGestures(
                    onTap = { onClick() },
                    onLongPress = { if (cardBounds != androidx.compose.ui.geometry.Rect.Zero) onLongPress(cardBounds) }
                )
            },
        content = {
            UnreviewedVideoSearchResultContent(
                video = video,
                matchingMetadata = matchingMetadata
            )
        }
    )
}
