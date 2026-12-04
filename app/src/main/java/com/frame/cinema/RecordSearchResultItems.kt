package com.frame.cinema

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
internal fun ReviewedRecordSearchResultItem(
    entry: ReviewEntry,
    video: VideoItem?,
    modifier: Modifier,
    onClick: () -> Unit
) {
    RecordSearchResultCard(
        modifier = modifier
            .shadow(
                4.dp,
                RoundedCornerShape(16.dp),
                ambientColor = Color.Black.copy(alpha = .03f),
                spotColor = Color.Black.copy(alpha = .03f)
            )
            .clip(RoundedCornerShape(16.dp))
            .noRippleClickable(onClick),
        content = {
            ReviewedRecordSearchResultContent(entry = entry, video = video)
        }
    )
}

@Composable
internal fun UnreviewedVideoSearchResultItem(
    video: VideoItem,
    matchingMetadata: String,
    modifier: Modifier,
    onClick: () -> Unit
) {
    RecordSearchResultCard(
        modifier = modifier
            .shadow(
                4.dp,
                RoundedCornerShape(16.dp),
                ambientColor = Color.Black.copy(alpha = .03f),
                spotColor = Color.Black.copy(alpha = .03f)
            )
            .clip(RoundedCornerShape(16.dp))
            .noRippleClickable(onClick),
        content = {
            UnreviewedVideoSearchResultContent(
                video = video,
                matchingMetadata = matchingMetadata
            )
        }
    )
}
