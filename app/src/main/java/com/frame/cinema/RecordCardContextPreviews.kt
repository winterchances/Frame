package com.frame.cinema


import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.view.TextureView
import android.widget.Toast
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.app.Activity
import android.content.Intent
import android.content.ComponentName
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.util.LruCache
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.togetherWith
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.zIndex
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.PlaybackParameters
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.media3.ui.PlayerView
import android.graphics.BitmapFactory
import android.view.ViewGroup
import kotlinx.coroutines.delay
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private object StandaloneCoverBitmapCache {
    private val cache = object : LruCache<String, Bitmap>(
        (Runtime.getRuntime().maxMemory() / 1024L / 8L).toInt()
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    suspend fun load(path: String, targetMaxDimensionPx: Int): Bitmap? = withContext(Dispatchers.IO) {
        val file = File(path)
        if (!file.isFile) return@withContext null
        val key = path + "|" + file.length() + "|" + file.lastModified() + "|" + targetMaxDimensionPx

        synchronized(cache) {
            cache.get(key)?.let { return@synchronized it }

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@synchronized null

            var sampleSize = 1
            val decodeLimit = (targetMaxDimensionPx * 2).coerceAtLeast(1)
            while (maxOf(bounds.outWidth / sampleSize, bounds.outHeight / sampleSize) > decodeLimit) {
                sampleSize *= 2
            }

            val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            BitmapFactory.decodeFile(path, options)?.also { cache.put(key, it) }
        }
    }
}

@Composable
internal fun rememberStandaloneCoverBitmap(path: String?): Bitmap? {
    val targetMaxDimensionPx = with(LocalDensity.current) { 212.dp.roundToPx() }
    return produceState<Bitmap?>(initialValue = null, path, targetMaxDimensionPx) {
        value = path?.let { StandaloneCoverBitmapCache.load(it, targetMaxDimensionPx) }
    }.value
}

@Composable
internal fun RecordCardContextPreview(
    video: VideoItem,
    entries: List<ReviewEntry>,
    movieReviewCount: Int,
    movieReviewScoreJson: String?,
    expanded: Boolean,
    targetReviewId: Long?
) {
    val completed = video.status == "watched" || video.progress >= 100f
    Column(
        Modifier.fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 16.dp)
            .shadow(6.dp, RoundedCornerShape(16.dp), ambientColor = Color.Black.copy(alpha = .03f), spotColor = Color.Black.copy(alpha = .03f))
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 16.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.Top) {
            Box(
                Modifier.size(80.dp, 106.dp)
                    .shadow(2.dp, RoundedCornerShape(10.dp), ambientColor = Color.Black.copy(alpha = .10f), spotColor = Color.Black.copy(alpha = .10f))
                    .clip(RoundedCornerShape(10.dp))
                    .background(PosterBrush(video.bgIndex))
            ) { Thumbnail(video, Modifier.fillMaxSize()) }
            Column(Modifier.weight(1f).height(106.dp)) {
                VideoCardTitle(
                    video.name,
                    modifier = Modifier.fillMaxWidth(),
                    fontWeight = FontWeight.Medium,
                    fontSize = 17.sp,
                    color = if (displayVideoName(video.name) == "未命名") MutedText else MainText,
                    englishFontSize = 14.sp,
                    englishColor = MutedText,
                    lineHeight = 22.sp,
                    englishSpacing = 2.dp,
                    maxLines = 1,
                    showEnglish = true
                )
                Spacer(Modifier.weight(1f))
                if (movieReviewCount > 0) {
                    MovieReviewCardScore(movieReviewScoreJson)
                } else if (video.rating > 0f) {
                    RatingStars(video.rating, 14.dp, onRate = {}, spacing = 1.dp, modifier = Modifier.graphicsLayer { translationX = -4.dp.toPx() })
                }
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
                    Text(" · ", color = MutedText, fontSize = 12.sp, lineHeight = 16.sp, style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)))
                    Text(
                        if (movieReviewCount > 0) "评价" else "写评价",
                        color = ActiveAccent,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        maxLines = 1,
                        style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
                    )
                }
                Spacer(Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(16.dp))
        Box(Modifier.fillMaxWidth().height(0.5.dp).background(LocalFramePalette.current.divider))
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth().padding(end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("随记", color = MutedText, fontSize = 13.sp, fontWeight = FontWeight.Medium, style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)))
            Spacer(Modifier.width(6.dp))
            Text("${entries.size} 条", color = MutedText, fontSize = 13.sp, style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)))
            Spacer(Modifier.weight(1f))
            Text("导出", color = MutedText, fontSize = 13.sp, fontWeight = FontWeight.Medium, style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)))
            Text(" 〡 ", color = MutedText.copy(alpha = 0.28f), fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text("添加", color = MutedText, fontSize = 13.sp, fontWeight = FontWeight.Medium, style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)))
            Text(" 〡 ", color = MutedText.copy(alpha = 0.28f), fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(
                if (entries.isEmpty()) "展开" else if (expanded) "关闭" else "展开",
                color = MutedText,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
            )
        }
        if (entries.isNotEmpty() && expanded) {
            Spacer(Modifier.height(16.dp))
            val timelineAccent = ActiveAccent
            entries.forEachIndexed { index, entry ->
                Row(
                    Modifier.fillMaxWidth().drawBehind {
                        val axisX = 7.dp.toPx()
                        val dotCenterY = 8.dp.toPx()
                        val dotRadius = 3.dp.toPx()
                        val lineColor = timelineAccent.copy(alpha = 0.32f)
                        if (entries.size > 1) {
                            if (index > 0) drawLine(lineColor, Offset(axisX, 0f), Offset(axisX, dotCenterY - dotRadius), strokeWidth = 0.8.dp.toPx())
                            if (index < entries.lastIndex) drawLine(lineColor, Offset(axisX, dotCenterY + dotRadius), Offset(axisX, size.height), strokeWidth = 0.8.dp.toPx())
                        }
                        drawCircle(timelineAccent.copy(alpha = 0.48f), 3.dp.toPx(), Offset(axisX, dotCenterY))
                    }
                ) {
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f).padding(start = 10.dp, top = 1.dp, bottom = 8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(
                                SimpleDateFormat("M/d/yyyy HH:mm", Locale.getDefault()).format(Date(entry.createdAt)),
                                color = MutedText.copy(alpha = 0.8f),
                                fontSize = 10.sp,
                                lineHeight = 14.sp,
                                style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
                            )
                            entry.playbackPositionMs?.let { positionMs ->
                                Text("|", color = MutedText.copy(alpha = 0.28f),
                                                         fontSize = 10.sp, lineHeight = 14.sp, style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)))
                                Text(formatTime(positionMs), color = ActiveAccent, fontSize = 10.sp, lineHeight = 14.sp, style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)))
                            }
                        }
                        Text(
                            entry.content,
                            color = if (entry.id == targetReviewId || entries.any { it.id == targetReviewId && it.standaloneGroupId == entry.id }) ActiveAccent else MainText.copy(alpha = 0.78f),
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

@Composable
internal fun StandaloneRecordCardContextPreview(
    entry: ReviewEntry,
    childEntries: List<ReviewEntry>,
    movieReviewScoreJson: String?,
    expanded: Boolean,
    targetReviewId: Long? = null
) {
    val title = entry.title.ifBlank { "未命名" }
    val coverBitmap = rememberStandaloneCoverBitmap(entry.coverPath)
    val timelineEntries = listOf(entry) + childEntries
    val hasMovieReview = movieReviewScoreJson != null
    val entryTextColor = if (entry.id == targetReviewId) ActiveAccent else MainText.copy(alpha = 0.78f)
    val timelineAccent = ActiveAccent
    Column(
        Modifier.fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 16.dp)
            .shadow(6.dp, RoundedCornerShape(16.dp), ambientColor = Color.Black.copy(alpha = .03f), spotColor = Color.Black.copy(alpha = .03f))
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 16.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.Top) {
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
                    Icon(Icons.Outlined.Image, null, tint = LocalFramePalette.current.tertiaryText, modifier = Modifier.size(25.dp))
                }
            }
            Column(Modifier.weight(1f).height(106.dp)) {
                VideoCardTitle(
                    title,
                    modifier = Modifier.fillMaxWidth(),
                    fontWeight = FontWeight.Medium,
                    fontSize = 17.sp,
                    color = if (entry.title.isBlank()) MutedText else MainText,
                    englishFontSize = 14.sp,
                    englishColor = MutedText,
                    lineHeight = 22.sp,
                    englishSpacing = 2.dp,
                    maxLines = 1,
                    showEnglish = true
                )
                Spacer(Modifier.weight(1f))
                if (movieReviewScoreJson != null) {
                    MovieReviewCardScore(movieReviewScoreJson)
                } else if (entry.rating > 0f) {
                    RatingStars(entry.rating, 14.dp, onRate = null, spacing = 1.dp, modifier = Modifier.graphicsLayer { translationX = -4.dp.toPx() })
                }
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
                    Text(" · ", color = MutedText, fontSize = 12.sp, lineHeight = 16.sp, style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)))
                    Text(
                        if (hasMovieReview) "评价" else "写评价",
                        color = ActiveAccent,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        maxLines = 1,
                        style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
                    )
                }
                Spacer(Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(16.dp))
        Box(Modifier.fillMaxWidth().height(0.5.dp).background(LocalFramePalette.current.divider))
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth().padding(end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("随记", color = MutedText, fontSize = 13.sp, fontWeight = FontWeight.Medium, style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)))
            Spacer(Modifier.width(6.dp))
            Text("${timelineEntries.size} 条", color = MutedText, fontSize = 13.sp, style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)))
            Spacer(Modifier.weight(1f))
            Text("导出", color = MutedText, fontSize = 13.sp, fontWeight = FontWeight.Medium, style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)))
            Text(" 〡 ", color = MutedText.copy(alpha = 0.28f), fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text("添加", color = MutedText, fontSize = 13.sp, fontWeight = FontWeight.Medium, style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)))
            Text(" 〡 ", color = MutedText.copy(alpha = 0.28f), fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(if (expanded) "关闭" else "展开", color = MutedText, fontSize = 13.sp, fontWeight = FontWeight.Medium, style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)))
        }
        if (expanded) {
            Spacer(Modifier.height(16.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                timelineEntries.forEach { timelineEntry ->
                    Row(
                        Modifier.fillMaxWidth().drawBehind {
                            drawCircle(
                                color = timelineAccent.copy(alpha = 0.48f),
                                radius = 3.dp.toPx(),
                                center = Offset(7.dp.toPx(), 8.dp.toPx())
                            )
                        }
                    ) {
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f).padding(start = 10.dp, top = 1.dp, bottom = 8.dp)) {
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
