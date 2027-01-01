package com.frame.cinema

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex

@Composable
internal fun LibrarySeriesPosterCardVisual(
    series: LibraryDisplayItem.Series,
    compact: Boolean
) {
    Column(Modifier.fillMaxWidth()) {
        LibrarySeriesPosterCardContent(series, compact)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LibrarySeriesPosterCard(
    series: LibraryDisplayItem.Series,
    compact: Boolean,
    onClick: () -> Unit,
    onLongClick: (Rect) -> Unit,
    onBoundsChanged: ((Rect) -> Unit)? = null
) {
    val haptic = LocalHapticFeedback.current
    val seriesCardBounds = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<Rect?>(null) }
    Column(
        Modifier.fillMaxWidth()
            .onGloballyPositioned { coordinates ->
                val bounds = coordinates.boundsInRoot()
                seriesCardBounds.value = bounds
                onBoundsChanged?.invoke(bounds)
            }
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    seriesCardBounds.value?.let(onLongClick)
                },
                indication = null,
                interactionSource = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
            )
    ) {
        LibrarySeriesPosterCardContent(series, compact)
    }
}

@Composable
private fun LibrarySeriesPosterCardContent(
    series: LibraryDisplayItem.Series,
    compact: Boolean
) {
    val representative = series.videos.firstOrNull() ?: return
    Box(
        Modifier.fillMaxWidth()
            .aspectRatio(1f / 1.4f)
            .shadow(
                4.dp,
                RoundedCornerShape(if (compact) 12.dp else 16.dp),
                ambientColor = Color.Black.copy(alpha = .03f),
                spotColor = Color.Black.copy(alpha = .03f)
            )
            .clip(RoundedCornerShape(if (compact) 12.dp else 16.dp))
            .background(PosterBrush(representative.bgIndex))
    ) {
        Thumbnail(representative, Modifier.fillMaxSize(), showEpisodeBadge = false)
        Text(
            text = "${series.videos.size} 个视频",
            color = Color.White,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            fontWeight = FontWeight.SemiBold,
            style = androidx.compose.ui.text.TextStyle(
                fontFamily = androidx.compose.ui.text.font.FontFamily.SansSerif,
                platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false)
            ),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(6.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(Color.Black.copy(alpha = 0.68f))
                .padding(horizontal = 5.dp, vertical = 3.dp)
        )
    }
    VideoCardTitleWithEnglishFallback(
        series.title,
        fontSize = 13.sp,
        color = MainText,
        englishColor = MutedText,
        fontWeight = FontWeight.Medium,
        maxLines = if (compact) 2 else 1,
        showEnglish = !compact,
        combineEnglish = compact,
        modifier = Modifier.padding(top = 8.dp)
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LibrarySeriesDrawer(
    series: LibraryDisplayItem.Series?,
    contextMenuVideoId: Long?,
    onDismiss: () -> Unit,
    onPlay: (VideoItem) -> Unit,
    onLongVideo: (VideoItem, Rect) -> Unit
) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val drawerDividerColor = androidx.compose.ui.graphics.lerp(
        LocalFramePalette.current.divider,
        LocalFramePalette.current.secondaryText,
        0.16f
    )
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = series != null,
            enter = fadeIn(tween(320)),
            exit = fadeOut(tween(280)),
            modifier = Modifier.fillMaxSize().zIndex(0f)
        ) {
            Box(
                Modifier.fillMaxSize()
                    .background(Color.Black.copy(alpha = .28f))
                    .noRippleClickable(onDismiss)
            )
        }
        AnimatedVisibility(
            visible = series != null,
            enter = slideInHorizontally(
                initialOffsetX = { it },
                animationSpec = tween(320, easing = androidx.compose.animation.core.FastOutSlowInEasing)
            ) + fadeIn(tween(320)),
            exit = slideOutHorizontally(
                targetOffsetX = { it },
                animationSpec = tween(280, easing = androidx.compose.animation.core.FastOutSlowInEasing)
            ) + fadeOut(tween(280)),
            modifier = Modifier.align(Alignment.CenterEnd).zIndex(1f)
        ) {
            val currentSeries = series
            if (currentSeries != null) {
                // Series grouping already publishes season/episode order with folder context.
                // Re-sorting here would discard folder-derived seasons and move specials between episodes.
                val sortedEpisodes = currentSeries.videos
                BoxWithConstraints(
                    Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                ) {
                    Column(
                        Modifier.width(maxWidth * .75f)
                            .align(Alignment.CenterEnd)
                            .padding(end = 12.dp)
                            .fillMaxHeight()
                            .padding(vertical = 40.dp)
                            .shadow(12.dp, RoundedCornerShape(24.dp))
                            .clip(RoundedCornerShape(24.dp))
                            .background(PageBg)
                            .noRippleClickable { }
                            .padding(horizontal = 18.dp, vertical = 20.dp)
                    ) {
                        VideoCardTitleWithEnglishFallback(
                            name = currentSeries.title,
                            modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
                            fontSize = 19.sp,
                            color = MainText,
                            englishFontSize = 14.sp,
                            englishColor = MutedText,
                            fontWeight = FontWeight.Bold,
                            englishFontWeight = FontWeight.Normal,
                            maxLines = 1,
                            showEnglish = true,
                            lineHeight = 24.sp,
                            englishSpacing = 2.dp
                        )
                        androidx.compose.material3.HorizontalDivider(
                            color = drawerDividerColor,
                            thickness = .5.dp
                        )
                        LazyColumn(
                            Modifier.weight(1f).fillMaxWidth(),
                            contentPadding = PaddingValues(0.dp),
                            verticalArrangement = Arrangement.spacedBy(0.dp)
                        ) {
                            items(sortedEpisodes, key = { it.id }) { video ->
                                val bounds = androidx.compose.runtime.remember { arrayOf(Rect.Zero) }
                                val isContextSelected = contextMenuVideoId == video.id
                                Row(
                                    Modifier.fillMaxWidth()
                                        .height(46.dp)
                                        .padding(vertical = 3.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (isContextSelected) Color.White else Color.Transparent)
                                        .onGloballyPositioned { bounds[0] = it.boundsInRoot() }
                                        .combinedClickable(
                                            onClick = { onPlay(video) },
                                            onLongClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                onLongVideo(video, bounds[0])
                                            }
                                        )
                                        .padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        episodeDrawerTitle(video, currentSeries.title),
                                        modifier = Modifier.weight(1f),
                                        color = MainText,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Icon(
                                        imageVector = Icons.Filled.PlayArrow,
                                        contentDescription = "播放",
                                        tint = MutedText,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
