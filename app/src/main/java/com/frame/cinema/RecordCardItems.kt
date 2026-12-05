package com.frame.cinema

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateDpAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Image as OutlinedImage
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun VideoRecordCard(
    video: VideoItem,
    entries: List<ReviewEntry>,
    completed: Boolean,
    expanded: Boolean,
    highlightedEntryId: Long?,
    highlightedTextColor: Color,
    targetEntryBringIntoViewRequester: BringIntoViewRequester?,
    recordGroupVideos: List<VideoItem>,
    movieReviewCount: Int,
    isExporting: Boolean,
    onRateVideo: (VideoItem, Float) -> Unit,
    onOpenMovieReviews: (VideoItem) -> Unit,
    onPlayVideo: (VideoItem) -> Unit,
    onCreate: (VideoItem) -> Unit,
    onLongRecordCard: (VideoItem, Rect, Rect, Boolean, List<VideoItem>) -> Unit,
    onTargetHandled: () -> Unit,
    onEdit: (ReviewEntry) -> Unit,
    onSeekToTimestamp: (VideoItem, Long) -> Unit,
    onExpandedChange: (Boolean) -> Unit,
    onExport: (VideoItem, List<ReviewEntry>) -> Unit
) {
    val density = LocalDensity.current
    var recordCardBounds by remember(video.id) { mutableStateOf(Rect.Zero) }
    var recordVideoBounds by remember(video.id) { mutableStateOf(Rect.Zero) }
    val currentExpanded by rememberUpdatedState(expanded)
    Column(
                        Modifier.fillMaxWidth()
                            .onGloballyPositioned { recordCardBounds = it.boundsInRoot() }
                            .pointerInput(video.id) {
                                detectTapGestures(onLongPress = {
                                    if (recordCardBounds != androidx.compose.ui.geometry.Rect.Zero) {
                                        val videoBounds = recordVideoBounds
                                        if (videoBounds != androidx.compose.ui.geometry.Rect.Zero) {
                                            val collapsedCardBounds = androidx.compose.ui.geometry.Rect(
                                                recordCardBounds.left,
                                                recordCardBounds.top,
                                                recordCardBounds.right,
                                                videoBounds.bottom + with(density) { 16.dp.toPx() }
                                            )
                                            onLongRecordCard(video, recordCardBounds, collapsedCardBounds, currentExpanded, recordGroupVideos)
                                        }
                                    }
                                })
                            }
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 16.dp)
                            .shadow(6.dp, RoundedCornerShape(16.dp), ambientColor = Color.Black.copy(alpha = .03f), spotColor = Color.Black.copy(alpha = .03f))
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 16.dp)
                    ) {
                        Column(
                            Modifier.fillMaxWidth().onGloballyPositioned { recordVideoBounds = it.boundsInRoot() }
                        ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                Modifier.size(80.dp, 106.dp)
                                    .shadow(2.dp, RoundedCornerShape(10.dp), ambientColor = Color.Black.copy(alpha = .10f), spotColor = Color.Black.copy(alpha = .10f))
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(PosterBrush(video.bgIndex))
                                    .then(if (video.fileDeleted) Modifier else Modifier.noRippleClickable { onPlayVideo(video) })
                            ) { Thumbnail(video, Modifier.fillMaxSize()) }
                            Column(
                                Modifier.weight(1f).height(106.dp)
                            ) {
                                VideoCardTitle(
                                    video.name,
                                    modifier = Modifier.fillMaxWidth(),
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 16.sp,
                                    color = if (displayVideoName(video.name) == "未命名") MutedText else MainText,
                                    englishFontSize = 14.sp,
                                    englishColor = MutedText,
                                    lineHeight = 22.sp,
                                    englishSpacing = 2.dp,
                                    maxLines = 1,
                                    showEnglish = true
                                )
                                Spacer(Modifier.weight(1f))
                                RatingStars(
                                    video.rating,
                                    14.dp,
                                    onRate = { onRateVideo(video, it) },
                                    spacing = 1.dp,
                                    modifier = Modifier.graphicsLayer { translationX = -4.dp.toPx() }
                                )
                                Spacer(Modifier.height(4.dp))
                                Spacer(Modifier.weight(1f))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        if (completed) video.date + " · 已看完" else "尚未看完 · ${video.progress.toInt()}%",
                                        color = MutedText,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
                                    )
                                    Text(
                                        " · ",
                                        color = MutedText,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
                                    )
                                    Text(
                                        if (movieReviewCount > 0) "影评" else "写影评",
                                        color = ActiveAccent,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        maxLines = 1,
                                        style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)),
                                        modifier = Modifier.noRippleClickable { onOpenMovieReviews(video) }
                                    )
                                }
                                Spacer(Modifier.weight(1f))
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        Box(Modifier.fillMaxWidth().height(0.5.dp).background(LocalFramePalette.current.divider))
                        Spacer(Modifier.height(16.dp))
                        Row(
                            Modifier.fillMaxWidth().padding(end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "随记",
                                color = MutedText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "${entries.size} 条",
                                modifier = Modifier,
                                color = MutedText,
                                fontSize = 13.sp,
                                style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                "导出",
                                modifier = Modifier.then(
                                    if (!isExporting) Modifier.noRippleClickable { onExport(video, entries) } else Modifier
                                ),
                                color = MutedText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
                            )
                            Text(" 〡 ", color = MutedText.copy(alpha = 0.28f), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Text(
                                "添加",
                                modifier = Modifier.noRippleClickable { onCreate(video) },
                                color = MutedText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
                            )
                            Text(" 〡 ", color = MutedText.copy(alpha = 0.28f), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Text(
                                if (entries.isEmpty()) "展开" else if (expanded) "关闭" else "展开",
                                modifier = Modifier.then(
                                    if (entries.isNotEmpty()) Modifier.noRippleClickable {
                                        onExpandedChange(!expanded)
                                    } else Modifier
                                ),
                                color = MutedText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
                            )
                        }
                        }
                        val timelineTopSpacing by animateDpAsState(
                            targetValue = if (entries.isNotEmpty() && expanded) 16.dp else 0.dp,
                            animationSpec = tween(
                                durationMillis = 300,
                                easing = androidx.compose.animation.core.FastOutSlowInEasing
                            ),
                            label = "record-timeline-spacing-${video.id}"
                        )
                        Spacer(Modifier.height(timelineTopSpacing))
                        LaunchedEffect(highlightedEntryId, expanded) {
                            if (highlightedEntryId != null && expanded) {
                                delay(360)
                                targetEntryBringIntoViewRequester?.bringIntoView()
                                delay(1500)
                                onTargetHandled()
                            }
                        }
                        RecordVideoTimeline(
                            entries = entries,
                            highlightedEntryId = highlightedEntryId,
                            expanded = expanded,
                            highlightedTextColor = highlightedTextColor,
                            targetEntryBringIntoViewRequester = targetEntryBringIntoViewRequester,
                            video = video,
                            onEdit = onEdit,
                            onSeekToTimestamp = onSeekToTimestamp
                        )
                        }
}

@Composable
internal fun StandaloneRecordCard(
    entry: ReviewEntry,
    expanded: Boolean,
    targetReviewId: Long?,
    childReviews: List<ReviewEntry>,
    standaloneMovieReview: MovieReviewEntry?,
    isExporting: Boolean,
    onTargetHandled: () -> Unit,
    onEdit: (ReviewEntry) -> Unit,
    onOpenStandaloneMovieReview: (ReviewEntry) -> Unit,
    onLongPress: (ReviewEntry, Rect, Boolean) -> Unit,
    onCreateChild: (Long) -> Unit,
    onExpandedChange: (Boolean) -> Unit,
    onExport: (ReviewEntry, List<ReviewEntry>) -> Unit
) {
    var standaloneCardBounds by remember(entry.id) { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
                    val entryBringIntoView = remember(entry.id) { BringIntoViewRequester() }
                    val entryHighlight = entry.id == targetReviewId
                                        LaunchedEffect(targetReviewId, expanded) {
                        if (entryHighlight && expanded) {
                            delay(360)
                            entryBringIntoView.bringIntoView()
                            delay(1500)
                            onTargetHandled()
                        }
                    }
                    val standaloneTitle = entry.title.ifBlank { "未命名" }
                    val coverBitmap = rememberStandaloneCoverBitmap(entry.coverPath)
                    val entryTextColor by androidx.compose.animation.animateColorAsState(
                        if (entryHighlight) ActiveAccent else MainText.copy(alpha = 0.78f),
                        animationSpec = tween(420),
                        label = "standalone-review-text-highlight-${entry.id}"
                    )
                    Column(
                        Modifier.fillMaxWidth()
                            .onGloballyPositioned { standaloneCardBounds = it.boundsInRoot() }
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 16.dp)
                            .shadow(6.dp, RoundedCornerShape(16.dp), ambientColor = Color.Black.copy(alpha = .03f), spotColor = Color.Black.copy(alpha = .03f))
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .pointerInput(entry.id) {
                                detectTapGestures(
                                    onTap = { onEdit(entry) },
                                    onLongPress = {
                                        if (standaloneCardBounds != androidx.compose.ui.geometry.Rect.Zero) {
                                            onLongPress(entry, standaloneCardBounds, expanded)
                                        }
                                    }
                                )
                            }
                            .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 16.dp)
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                Modifier.size(80.dp, 106.dp)
                                    .shadow(2.dp, RoundedCornerShape(10.dp), ambientColor = Color.Black.copy(alpha = .10f), spotColor = Color.Black.copy(alpha = .10f))
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(LocalFramePalette.current.secondarySurface),
                                contentAlignment = Alignment.Center
                            ) {
                                if (coverBitmap != null) {
                                    Image(coverBitmap.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                } else {
                                    Icon(Icons.Outlined.OutlinedImage, null, tint = LocalFramePalette.current.tertiaryText, modifier = Modifier.size(25.dp))
                                }
                            }
                            Column(Modifier.weight(1f).height(106.dp)) {
                                VideoCardTitle(
                                    standaloneTitle,
                                    modifier = Modifier.fillMaxWidth(),
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 16.sp,
                                    color = if (entry.title.isBlank()) MutedText else MainText,
                                    englishFontSize = 14.sp,
                                    englishColor = MutedText,
                                    lineHeight = 22.sp,
                                    englishSpacing = 2.dp,
                                    maxLines = 1,
                                    showEnglish = true
                                )
                                Spacer(Modifier.weight(1f))
                                RatingStars(
                                    entry.rating,
                                    14.dp,
                                    onRate = null,
                                    spacing = 1.dp,
                                    modifier = Modifier.graphicsLayer { translationX = -4.dp.toPx() }
                                )
                                Spacer(Modifier.height(4.dp))
                                Spacer(Modifier.weight(1f))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        SimpleDateFormat("M/d/yyyy HH:mm", Locale.getDefault()).format(Date(entry.createdAt)),
                                        color = MutedText,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
                                    )
                                                                        Text(
                                        " · ",
                                        color = MutedText,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
                                    )
                                    Text(
                                        if (standaloneMovieReview != null) "影评" else "写影评",
                                        color = ActiveAccent,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        maxLines = 1,
                                        style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)),
                                        modifier = Modifier.noRippleClickable { onOpenStandaloneMovieReview(entry) }
                                    )
                                }
                                Spacer(Modifier.weight(1f))
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        Box(Modifier.fillMaxWidth().height(0.5.dp).background(LocalFramePalette.current.divider))
                        Spacer(Modifier.height(16.dp))
                        Row(
                            Modifier.fillMaxWidth().padding(end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "随记",
                                color = MutedText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "${1 + childReviews.size} 条",
                                modifier = Modifier,
                                color = MutedText,
                                fontSize = 13.sp,
                                style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                "导出",
                                modifier = Modifier.then(
                                    if (!isExporting) Modifier.noRippleClickable { onExport(entry, listOf(entry) + childReviews) } else Modifier
                                ),
                                color = MutedText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
                            )
                            Text(" 〡 ", color = MutedText.copy(alpha = 0.28f), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Text(
                                "添加",
                                modifier = Modifier.noRippleClickable { onCreateStandalone(entry.id) },
                                color = MutedText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
                            )
                            Text(" 〡 ", color = MutedText.copy(alpha = 0.28f), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Text(
                                if (expanded) "关闭" else "展开",
                                modifier = Modifier.noRippleClickable {
                                    onExpandedChange(!expanded)
                                },
                                color = MutedText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
                            )
                        }
                        val timelineTopSpacing by animateDpAsState(
                            targetValue = if (expanded) 16.dp else 0.dp,
                            animationSpec = tween(
                                durationMillis = 300,
                                easing = androidx.compose.animation.core.FastOutSlowInEasing
                            ),
                            label = "standalone-timeline-spacing-${entry.id}"
                        )
                        Spacer(Modifier.height(timelineTopSpacing))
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
                            val timelineEntries = listOf(entry) +
                                childReviews
                            Column(Modifier.fillMaxWidth()) {
                                timelineEntries.forEachIndexed { index, timelineEntry ->
                                    val timelineAccent = ActiveAccent
                                    Row(
                                        Modifier.fillMaxWidth().drawBehind {
                                            val axisX = 7.dp.toPx()
                                            val dotCenterY = 8.dp.toPx()
                                            val lineWidth = 0.8.dp.toPx()
                                            val lineColor = timelineAccent.copy(alpha = 0.32f)
                                            val dotColor = timelineAccent.copy(alpha = 0.48f)
                                            if (timelineEntries.size > 1) {
                                                val dotRadius = 3.dp.toPx()
                                                if (index > 0) {
                                                    drawLine(
                                                        lineColor,
                                                        Offset(axisX, 0f),
                                                        Offset(axisX, dotCenterY - dotRadius),
                                                        strokeWidth = lineWidth
                                                    )
                                                }
                                                if (index < timelineEntries.lastIndex) {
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
                                            Modifier.weight(1f)
                                                .padding(start = 10.dp, top = 1.dp, bottom = 8.dp)
                                                .then(if (timelineEntry.id == entry.id) Modifier.bringIntoViewRequester(entryBringIntoView) else Modifier)
                                                .noRippleClickable { onEdit(timelineEntry) }
                                        ) {
                                            Text(
                                                SimpleDateFormat("M/d/yyyy HH:mm", Locale.getDefault()).format(Date(timelineEntry.createdAt)),
                                                color = MutedText.copy(alpha = 0.8f),
                                                fontSize = 10.sp,
                                                lineHeight = 14.sp,
                                                style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
                                            )
                                            Text(
                                                timelineEntry.content,
                                                color = entryTextColor,
                                                fontSize = 14.sp,
                                                lineHeight = 21.sp,
                                                modifier = Modifier.padding(top = 7.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
}
