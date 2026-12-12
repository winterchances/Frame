package com.frame.cinema

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.height
import androidx.compose.ui.draw.drawBehind
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun RecordVideoTimeline(
    entries: List<ReviewEntry>,
    highlightedEntryId: Long?,
    expanded: Boolean,
    highlightedTextColor: Color,
    targetEntryBringIntoViewRequester: BringIntoViewRequester?,
    video: VideoItem,
    onEdit: (ReviewEntry) -> Unit,
    onPlayEpisode: (VideoItem) -> Unit,
    onSeekToTimestamp: (VideoItem, Long) -> Unit
) {
    val episodeLabel by produceState<String?>(
        initialValue = null,
        video.id,
        video.name,
        video.nameManuallyEdited,
        video.filenameMetadataJson,
        video.originalFileName
    ) {
        value = withContext(Dispatchers.Default) { episodeBadgeText(video) }
    }
                            AnimatedVisibility(
                                visible = expanded,
                                enter = expandVertically(
                                    animationSpec = tween(300, easing = androidx.compose.animation.core.FastOutSlowInEasing)
                                ) + fadeIn(tween(220)),
                                exit = shrinkVertically(
                                    animationSpec = tween(300, easing = androidx.compose.animation.core.FastOutSlowInEasing)
                                ) + fadeOut(tween(220)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.fillMaxWidth()) {
                                    entries.forEachIndexed { index, entry ->
                                        val entryHighlight = entry.id == highlightedEntryId
                                        val entryTextColor = if (entryHighlight) highlightedTextColor else MainText.copy(alpha = 0.78f)
                                        val timelineAccent = ActiveAccent
                                        Row(
                                            Modifier.fillMaxWidth().drawBehind {
                                                val axisX = 7.dp.toPx()
                                                val dotCenterY = 8.dp.toPx()
                                                val lineWidth = 0.8.dp.toPx()
                                                val lineColor = timelineAccent.copy(alpha = 0.32f)
                                                val dotColor = timelineAccent.copy(alpha = 0.48f)
                                                if (entries.size > 1) {
                                                    val dotRadius = 3.dp.toPx()
                                                    if (index > 0) {
                                                        drawLine(
                                                            lineColor,
                                                            Offset(axisX, 0f),
                                                            Offset(axisX, dotCenterY - dotRadius),
                                                            strokeWidth = lineWidth
                                                        )
                                                    }
                                                    if (index < entries.lastIndex) {
                                                        drawLine(
                                                            lineColor,
                                                            Offset(axisX, dotCenterY + dotRadius),
                                                            Offset(axisX, size.height),
                                                            strokeWidth = lineWidth
                                                        )
                                                    }
                                                }
                                                drawCircle(
                                                    color = dotColor,
                                                    radius = 3.dp.toPx(),
                                                    center = Offset(axisX, dotCenterY)
                                                )
                                            }
                                        ) {
                                            Spacer(Modifier.width(14.dp))
                                            Column(
                                                Modifier.weight(1f).padding(start = 10.dp, top = 1.dp, bottom = 8.dp)
                                                    .then(if (entryHighlight) targetEntryBringIntoViewRequester?.let { Modifier.bringIntoViewRequester(it) } ?: Modifier else Modifier)
                                                    .noRippleClickable { onEdit(entry) }
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                ) {
                                                    Text(
                                                        SimpleDateFormat("M/d/yyyy HH:mm", Locale.getDefault()).format(Date(entry.createdAt)),
                                                        color = MutedText.copy(alpha = 0.8f),
                                                        fontSize = 10.sp,
                                                        lineHeight = 14.sp,
                                                        style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
                                                    )
                                                    episodeLabel?.let { label ->
                                                        Text(
                                                            "|",
                                                            color = MutedText.copy(alpha = 0.28f),
                                                            fontSize = 10.sp,
                                                            lineHeight = 14.sp,
                                                            style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
                                                        )
                                                        Text(
                                                            label,
                                                            modifier = if (video.fileDeleted) Modifier else Modifier.noRippleClickable { onPlayEpisode(video) },
                                                            color = if (video.fileDeleted) MutedText else ActiveAccent,
                                                            fontSize = 10.sp,
                                                            lineHeight = 14.sp,
                                                            style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
                                                        )
                                                    }
                                                    entry.playbackPositionMs?.let { positionMs ->
                                                        Text(
                                                            "|",
                                                            color = MutedText.copy(alpha = 0.28f),
                                                            fontSize = 10.sp,
                                                            lineHeight = 14.sp,
                                                            style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
                                                        )
                                                        Text(
                                                            formatTime(positionMs),
                                                            modifier = if (video.fileDeleted) Modifier else Modifier.noRippleClickable { onSeekToTimestamp(video, positionMs) },
                                                            color = if (video.fileDeleted) MutedText else ActiveAccent,
                                                            fontSize = 10.sp,
                                                            lineHeight = 14.sp,
                                                            style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
                                                        )
                                                    }
                                                }
                                                Text(entry.content, color = entryTextColor, fontSize = 14.sp, lineHeight = 21.sp, modifier = Modifier.padding(top = 7.dp))
                                            }
                                        }
                                    }
                                }
    
}
}
