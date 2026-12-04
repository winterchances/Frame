package com.frame.cinema

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

@Composable
internal fun UnreviewedVideoSearchResultContent(
    video: VideoItem,
    matchingMetadata: String
) {
    RecordSearchResultRow(
        poster = {
            Box(
                Modifier.size(width = 84.dp, height = 58.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(PosterBrush(video.bgIndex))
            ) {
                Thumbnail(video, Modifier.fillMaxSize())
            }
        },
        details = {
            UnreviewedVideoSearchResultDetails(
                title = {
                    VideoCardTitle(
                        video.name,
                        color = MainText,
                        fontSize = 16.sp,
                        englishFontSize = 14.sp,
                        englishColor = MutedText,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 21.sp,
                        maxLines = 1,
                        showEnglish = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                matchingMetadata = matchingMetadata
            )
        }
    )
}
