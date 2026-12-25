package com.frame.cinema

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun ReviewedRecordSearchResultContent(
    entry: ReviewEntry,
    video: VideoItem?,
    matchingMetadata: String = "",
    displayTitle: String? = null
) {
    RecordSearchResultRow(
        poster = {
            val standaloneCoverBitmap = remember(entry.coverPath, video?.id) {
                if (video == null) entry.coverPath?.let {
                    runCatching { BitmapFactory.decodeFile(it) }.getOrNull()
                } else null
            }
            Box(
                Modifier.size(width = 84.dp, height = 58.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (video != null) PosterBrush(video.bgIndex)
                        else Brush.linearGradient(
                            listOf(
                                LocalFramePalette.current.secondarySurface,
                                LocalFramePalette.current.secondarySurface
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (video != null) {
                    Thumbnail(video, Modifier.fillMaxSize())
                } else if (standaloneCoverBitmap != null) {
                    Image(
                        standaloneCoverBitmap.asImageBitmap(),
                        null,
                        Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Text(
                        "感想",
                        color = ActiveAccent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        },
        details = {
            ReviewedRecordSearchResultDetails(
                title = {
                    if (video != null && entry.content.isNotBlank()) {
                        VideoCardTitle(
                            name = displayTitle?.takeIf { it.isNotBlank() } ?: video.name,
                            modifier = Modifier.fillMaxWidth(),
                            fontWeight = FontWeight.Medium,
                            fontSize = 16.sp,
                            color = MainText,
                            englishFontSize = 14.sp,
                            englishColor = MutedText,
                            lineHeight = 21.sp,
                            maxLines = 1,
                            showEnglish = true,
                            textAlign = TextAlign.Start
                        )
                    } else {
                        if (video == null) {
                            VideoCardTitle(
                                name = entry.title.ifBlank { "未命名" },
                                modifier = Modifier.fillMaxWidth(),
                                fontWeight = FontWeight.Medium,
                                fontSize = 16.sp,
                                color = if (entry.title.isBlank()) MutedText else MainText,
                                englishFontSize = 14.sp,
                                englishColor = MutedText,
                                lineHeight = 21.sp,
                                maxLines = 1,
                                showEnglish = true,
                                textAlign = TextAlign.Start
                            )
                        } else {
                            Text(
                                displayVideoName(displayTitle?.takeIf { it.isNotBlank() } ?: video.name),
                                color = MainText,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium,
                                lineHeight = 21.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                content = entry.content,
                matchingMetadata = matchingMetadata
            )
        }
    )
}
