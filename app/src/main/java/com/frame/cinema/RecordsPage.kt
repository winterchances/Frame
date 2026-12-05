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



@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun RecordsPage(
    hazeState: HazeState,
    listState: LazyListState,
    videos: List<VideoItem>,
    hiddenVideoIds: Set<Long>,
    hiddenStandaloneReviewIds: Set<Long>,
    reviews: List<ReviewEntry>,
    movieReviews: List<MovieReviewEntry>,
    targetReviewId: Long?,
    targetVideoId: Long?,
    sortMode: RecordSortMode,
    sortDirection: SortDirection,
    onRecordSortModeChange: (RecordSortMode) -> Unit,
    onRecordSortDirectionChange: (SortDirection) -> Unit,
    onSearch: () -> Unit,
    onCreate: (VideoItem?) -> Unit,
    onCreateStandalone: (Long) -> Unit,
    onEdit: (ReviewEntry) -> Unit,
    onRateVideo: (VideoItem, Float) -> Unit,
    onOpenMovieReviews: (VideoItem) -> Unit,
    onOpenStandaloneMovieReview: (ReviewEntry) -> Unit,
    onPlayVideo: (VideoItem) -> Unit,
    onLongRecordCard: (VideoItem, androidx.compose.ui.geometry.Rect, androidx.compose.ui.geometry.Rect, Boolean, List<VideoItem>) -> Unit,
    onLongStandaloneRecordCard: (ReviewEntry, androidx.compose.ui.geometry.Rect, Boolean) -> Unit,
    onSeekToTimestamp: (VideoItem, Long) -> Unit,
    onTargetHandled: () -> Unit,
    onViewportBoundsChanged: (androidx.compose.ui.geometry.Rect) -> Unit,
    onStickyHeaderBoundsChanged: (androidx.compose.ui.geometry.Rect) -> Unit
) {
    var showRecordSortMenu by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val exportScope = rememberCoroutineScope()
    var exportingReviewVideoId by remember { mutableStateOf<Long?>(null) }
    var exportingStandaloneReviewId by remember { mutableStateOf<Long?>(null) }
    val recordExpansionPreferences = remember {
        context.getSharedPreferences("frame_record_expansion", Context.MODE_PRIVATE)
    }
    val expandedVideoReviews = remember {
        mutableStateMapOf<Long, Boolean>().apply {
            recordExpansionPreferences.all.forEach { (key, value) ->
                if (key.startsWith("video_") && value is Boolean) {
                    key.removePrefix("video_").toLongOrNull()?.let { this[it] = value }
                }
            }
        }
    }
    val expandedStandaloneReviews = remember {
        mutableStateMapOf<Long, Boolean>().apply {
            recordExpansionPreferences.all.forEach { (key, value) ->
                if (key.startsWith("standalone_") && value is Boolean) {
                    key.removePrefix("standalone_").toLongOrNull()?.let { this[it] = value }
                }
            }
        }
    }
    fun setVideoReviewsExpanded(id: Long, expanded: Boolean) {
        expandedVideoReviews[id] = expanded
        recordExpansionPreferences.edit().putBoolean("video_$id", expanded).apply()
    }
    fun setStandaloneReviewExpanded(id: Long, expanded: Boolean) {
        expandedStandaloneReviews[id] = expanded
        recordExpansionPreferences.edit().putBoolean("standalone_$id", expanded).apply()
    }
    fun exportVideoRecord(video: VideoItem, entries: List<ReviewEntry>) {
        if (exportingReviewVideoId != null) return
        exportingReviewVideoId = video.id
        exportScope.launch {
            var bitmap: Bitmap? = null
            val saved = try {
                bitmap = withContext(Dispatchers.Default) {
                    createReviewExportBitmap(video, entries)
                }
                saveVideoScreenshot(context, bitmap!!)
            } catch (_: Exception) {
                false
            } finally {
                bitmap?.recycle()
                exportingReviewVideoId = null
            }
            Toast.makeText(
                context,
                if (saved) "观影记录图片已保存到图片/一帧" else "观影记录图片保存失败",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun exportStandaloneRecord(entry: ReviewEntry, timelineEntries: List<ReviewEntry>) {
        if (exportingStandaloneReviewId != null) return
        exportingStandaloneReviewId = entry.id
        exportScope.launch {
            var bitmap: Bitmap? = null
            val saved = try {
                bitmap = withContext(Dispatchers.Default) {
                    createStandaloneReviewExportBitmap(entry, timelineEntries)
                }
                saveVideoScreenshot(context, bitmap!!)
            } catch (_: Exception) {
                false
            } finally {
                bitmap?.recycle()
                exportingStandaloneReviewId = null
            }
            Toast.makeText(
                context,
                if (saved) "观影记录图片已保存到图片/一帧" else "观影记录图片保存失败",
                Toast.LENGTH_SHORT
            ).show()
        }
    }
    val showTopBar by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 20
        }
    }
    val density = LocalDensity.current
    val statusBarBottomPx = WindowInsets.statusBars.getTop(density).toFloat()
    val titleSafetyGapPx = with(density) { 4.dp.toPx() }
    val recordsTopFadeStartPx = statusBarBottomPx + with(density) { 48.dp.toPx() }
    val recordsBottomFadeEndPx = with(density) { (LocalConfiguration.current.screenHeightDp.dp - 72.dp).toPx() }
    val recordsFadeLengthPx = with(density) { 48.dp.toPx() }
    val recordsTitleTopPx = remember { mutableFloatStateOf(0f) }
    val recordsTitleAlphaState = remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 0f
            else titleFadeAlpha(
                listState.firstVisibleItemScrollOffset.toFloat(),
                recordsTitleTopPx.floatValue,
                statusBarBottomPx,
                titleSafetyGapPx
            )
        }
    }
    val recordsTitleHeightPx = remember { mutableIntStateOf(0) }
    val recordsOffscreenPx = with(LocalDensity.current) { LocalConfiguration.current.screenHeightDp.dp.toPx() }
    val recordsTitleScrollDistancePx = remember {
        derivedStateOf {
            when (listState.firstVisibleItemIndex) {
                0 -> listState.firstVisibleItemScrollOffset.toFloat()
                1 -> (recordsTitleHeightPx.intValue + listState.firstVisibleItemScrollOffset).toFloat()
                else -> recordsTitleHeightPx.intValue + recordsOffscreenPx
            }
        }
    }
    val pageData = remember(videos, hiddenVideoIds, hiddenStandaloneReviewIds, reviews, movieReviews, targetReviewId, sortMode, sortDirection) {
        buildRecordsPageData(
            videos = videos,
            hiddenVideoIds = hiddenVideoIds,
            hiddenStandaloneReviewIds = hiddenStandaloneReviewIds,
            reviews = reviews,
            movieReviews = movieReviews,
            targetReviewId = targetReviewId,
            sortMode = sortMode,
            sortDirection = sortDirection
        )
    }
    val reviewsByVideo = pageData.reviewsByVideo
    val movieReviewsByVideo = pageData.movieReviewsByVideo
    val movieReviewsByStandalone = pageData.movieReviewsByStandalone
    val movieReviewCounts = pageData.movieReviewCounts
    val sortedReviewsByVideo = pageData.sortedReviewsByVideo
    val sortedReviewsByStandaloneGroup = pageData.sortedReviewsByStandaloneGroup
    val targetReviewStandaloneGroupId = pageData.targetReviewStandaloneGroupId
    val standaloneReviews = pageData.standaloneReviews
    val recordItems = pageData.recordItems
    val recordGroupVideos = pageData.recordGroupVideos
    val hasRecords = recordItems.isNotEmpty()
    val recordedWorksCount = pageData.recordedWorksCount
    val noteCount = pageData.noteCount
    val movieReviewCount = pageData.movieReviewCount
    Box(Modifier.fillMaxSize().clipToBounds().onGloballyPositioned { onViewportBoundsChanged(it.boundsInRoot()) }) {
        AnimatedVisibility(
            visible = showTopBar,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(200)),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Box(
                Modifier.fillMaxWidth()
                    .background(PageBg)
                    .statusBarsPadding()
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("记录", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MainText, modifier = Modifier.graphicsLayer { alpha = 0f })
            }
        }
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize().clipToBounds(), contentPadding = PaddingValues(bottom = 88.dp)) {
            item(key = "records-large-title") {
                Row(
                    Modifier.fillMaxWidth().zIndex(1f)
                    .onGloballyPositioned {
                        recordsTitleHeightPx.intValue = it.size.height
                        if (listState.firstVisibleItemIndex == 0) {
                            recordsTitleTopPx.floatValue = it.positionInWindow().y + listState.firstVisibleItemScrollOffset + with(density) { 40.dp.toPx() }
                        }
                    }
                    .graphicsLayer { alpha = 0f }
                    .padding(start = 20.dp, end = 20.dp, top = 40.dp, bottom = 24.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("记录", Modifier.weight(1f), fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, color = MainText)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ActionIcon(FrameSearchIcon, "搜索观影感想", onSearch)
                        ActionIcon(Icons.Outlined.Add, "新增感想", { onCreate(null) }, iconSize = 24.dp)
                    }
                }
            }
            item(key = "records-stat-panel") {
                Column(
                    Modifier.fillMaxWidth()
                        .graphicsLayer { alpha = 0f }
                        .background(PageBg.copy(alpha = .95f))
                ) {
                    Row(
                        Modifier.fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 10.dp)
                            .shadow(8.dp, RoundedCornerShape(20.dp), ambientColor = Color.Black.copy(alpha = .07f), spotColor = Color.Black.copy(alpha = .05f))
                            .clip(RoundedCornerShape(20.dp))
                            .background(Glass)
                            .padding(horizontal = 10.dp, vertical = 15.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Stat("记录作品", recordedWorksCount.toString(), "个", Modifier.weight(1f))
                        Box(Modifier.width(1.dp).height(30.dp).background(Color.Black.copy(alpha = .05f)))
                        Stat("随记", noteCount.toString(), "条", Modifier.weight(1f))
                        Box(Modifier.width(1.dp).height(30.dp).background(Color.Black.copy(alpha = .05f)))
                        Stat("影评", movieReviewCount.toString(), "篇", Modifier.weight(1f))
                    }
                }
            }
            if (!hasRecords) {
                item {
                    EmptyHint("暂无观影记录，点击右上角＋新增感想")
                    Spacer(Modifier.height(20.dp))
                }
            } else {
                item(key = "records-list-heading-gap-top") { Spacer(Modifier.height(4.dp)) }
                item(key = "records-list-heading") { SectionHeading("观看记录", horizontalPadding = 20.dp, showAccentLine = false, strongerTitle = true) }
                item(key = "records-list-heading-gap-bottom") { Spacer(Modifier.height(4.dp)) }
                recordItems.forEach { recordItem ->
                    val recordVideo = recordItem.first
                    if (recordVideo != null) {
                        item(key = "video_${recordVideo.id}") {
                            val video = recordVideo
                            val entries = sortedReviewsByVideo[video.id].orEmpty()
                            val completed = video.status == "watched" || video.progress >= 100f
                            val expanded = expandedVideoReviews[video.id] ?: true
                            val highlightedEntryId = entries.firstOrNull {
                                it.id == targetReviewId || targetReviewStandaloneGroupId == it.id
                            }?.id
                            val targetEntryBringIntoViewRequester = remember(video.id, highlightedEntryId) {
                                if (highlightedEntryId != null) BringIntoViewRequester() else null
                    }
                            val highlightedTextColor by androidx.compose.animation.animateColorAsState(
                                if (highlightedEntryId != null && expanded) ActiveAccent else MainText.copy(alpha = 0.78f),
                                animationSpec = tween(420),
                                label = "record-review-highlight-${video.id}"
                        )
                            VideoRecordCard(
                                video = video,
                                entries = entries,
                                completed = completed,
                                expanded = expanded,
                                highlightedEntryId = highlightedEntryId,
                                highlightedTextColor = highlightedTextColor,
                                targetEntryBringIntoViewRequester = targetEntryBringIntoViewRequester,
                                recordGroupVideos = recordGroupVideos,
                                movieReviewCount = movieReviewCounts[video.id] ?: 0,
                                isExporting = exportingReviewVideoId != null,
                                onRateVideo = onRateVideo,
                                onOpenMovieReviews = onOpenMovieReviews,
                                onPlayVideo = onPlayVideo,
                                onCreate = onCreate,
                                onLongRecordCard = onLongRecordCard,
                                onTargetHandled = onTargetHandled,
                                onEdit = onEdit,
                                onSeekToTimestamp = onSeekToTimestamp,
                                onExpandedChange = { setVideoReviewsExpanded(video.id, it) },
                                onExport = { item, timeline -> exportVideoRecord(item, timeline) }
                        )
                        }
                        
                    } else {
                        item(key = "review_${recordItem.second!!.id}") {
                            val entry = recordItem.second!!
                            StandaloneRecordCard(
                                entry = entry,
                                expanded = expandedStandaloneReviews[entry.id] ?: true,
                                targetReviewId = targetReviewId,
                                childReviews = sortedReviewsByStandaloneGroup[entry.id].orEmpty(),
                                standaloneMovieReview = movieReviewsByStandalone[entry.id],
                                isExporting = exportingStandaloneReviewId != null,
                                onTargetHandled = onTargetHandled,
                                onEdit = onEdit,
                                onOpenStandaloneMovieReview = onOpenStandaloneMovieReview,
                                onLongPress = onLongStandaloneRecordCard,
                                onCreateChild = onCreateStandalone,
                                onExpandedChange = { setStandaloneReviewExpanded(entry.id, it) },
                                onExport = { item, timeline -> exportStandaloneRecord(item, timeline) }
                            )
                
                        }
                    }
                }
                item { Spacer(Modifier.height(20.dp)) }
            }
        }

        Row(
            Modifier.fillMaxWidth().zIndex(1f)
                .graphicsLayer {
                    translationY = -recordsTitleScrollDistancePx.value
                    alpha = recordsTitleAlphaState.value
                }
                .padding(start = 20.dp, end = 20.dp, top = 40.dp, bottom = 24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("记录", Modifier.weight(1f), fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, color = MainText)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ActionIcon(FrameSearchIcon, "搜索观影感想", onSearch)
                ActionIcon(Icons.Outlined.Add, "新增感想", { onCreate(null) }, iconSize = 24.dp)
                Box {
                    ActionIcon(FrameGridIcon, "记录排序与视图", { showRecordSortMenu = true })
                    AnimatedDropdownPopup(
                        hazeState = hazeState,
                        expanded = showRecordSortMenu,
                        onDismissRequest = { showRecordSortMenu = false },
                        offset = androidx.compose.ui.unit.IntOffset.Zero,
                        modifier = Modifier.width(192.dp),
                        animateFromAnchor = true
                    ) {
                        CustomSortMenuItem("按添加时间", sortMode == RecordSortMode.ADDED) {
                            onRecordSortModeChange(RecordSortMode.ADDED)
                            showRecordSortMenu = false
                        }
                        CustomSortMenuItem("按记录时间", sortMode == RecordSortMode.RECORD_TIME) {
                            onRecordSortModeChange(RecordSortMode.RECORD_TIME)
                            showRecordSortMenu = false
                        }
                        CustomSortMenuItem("按名称", sortMode == RecordSortMode.NAME) {
                            onRecordSortModeChange(RecordSortMode.NAME)
                            showRecordSortMenu = false
                        }
                        CustomSortMenuItem("按看完时间", sortMode == RecordSortMode.WATCHED) {
                            onRecordSortModeChange(RecordSortMode.WATCHED)
                            showRecordSortMenu = false
                        }
                        CustomSortMenuItem("按评分", sortMode == RecordSortMode.RATING) {
                            onRecordSortModeChange(RecordSortMode.RATING)
                            showRecordSortMenu = false
                        }
                        HorizontalDivider(
                            color = LocalFramePalette.current.divider,
                            thickness = 0.5.dp,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                        CustomSortMenuItem("正序", sortDirection == SortDirection.ASCENDING) {
                            onRecordSortDirectionChange(SortDirection.ASCENDING)
                            showRecordSortMenu = false
                        }
                        CustomSortMenuItem("倒序", sortDirection == SortDirection.DESCENDING) {
                            onRecordSortDirectionChange(SortDirection.DESCENDING)
                            showRecordSortMenu = false
                        }
                    }
                }
            }
        }
        RecordsStatsOverlay(
            listState = listState,
            recordedWorksCount = recordedWorksCount,
            noteCount = noteCount,
            movieReviewCount = movieReviewCount
        )

        val showStickyTitle = showTopBar && recordsTitleAlphaState.value <= 0f
        val stickyTitleVisibility = remember { MutableTransitionState(false) }
        stickyTitleVisibility.targetState = showStickyTitle
        var recordsStickyHeaderBounds by remember { mutableStateOf(Rect.Zero) }
        LaunchedEffect(stickyTitleVisibility.currentState, stickyTitleVisibility.targetState, recordsStickyHeaderBounds) {
            onStickyHeaderBoundsChanged(
                if (stickyTitleVisibility.currentState || stickyTitleVisibility.targetState) recordsStickyHeaderBounds
                else Rect.Zero
            )
        }
        Box(
            Modifier.align(Alignment.TopCenter)
                .fillMaxWidth()
                .onGloballyPositioned { recordsStickyHeaderBounds = it.boundsInRoot() }
                .noRippleClickable { }
                .background(
                    if (stickyTitleVisibility.currentState || stickyTitleVisibility.targetState) PageBg
                    else Color.Transparent
                )
                .statusBarsPadding()
                .padding(vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            AnimatedVisibility(
                visibleState = stickyTitleVisibility,
                enter = fadeIn(tween(200)),
                exit = fadeOut(tween(200))
            ) {
                Text("记录", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MainText)
            }
        }
    }
}


@Composable
private fun RecordsStatsOverlay(
    listState: LazyListState,
    recordedWorksCount: Int,
    noteCount: Int,
    movieReviewCount: Int
) {
    var statsOffset by remember(listState) { mutableStateOf<Float?>(null) }

    LaunchedEffect(listState) {
        androidx.compose.runtime.snapshotFlow {
            listState.layoutInfo.visibleItemsInfo
                .firstOrNull { it.key == "records-stat-panel" }
                ?.offset?.toFloat()
        }.collect { statsOffset = it }
    }

    val offset = statsOffset ?: return
    Column(
        Modifier.fillMaxWidth()
            .graphicsLayer { translationY = offset }
            .background(PageBg.copy(alpha = .95f))
    ) {
        Row(
            Modifier.fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 10.dp)
                .shadow(8.dp, RoundedCornerShape(20.dp), ambientColor = Color.Black.copy(alpha = .07f), spotColor = Color.Black.copy(alpha = .05f))
                .clip(RoundedCornerShape(20.dp))
                .background(Glass)
                .padding(horizontal = 10.dp, vertical = 15.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Stat("记录作品", recordedWorksCount.toString(), "个", Modifier.weight(1f))
            Box(Modifier.width(1.dp).height(30.dp).background(Color.Black.copy(alpha = .05f)))
            Stat("随记", noteCount.toString(), "条", Modifier.weight(1f))
            Box(Modifier.width(1.dp).height(30.dp).background(Color.Black.copy(alpha = .05f)))
            Stat("影评", movieReviewCount.toString(), "篇", Modifier.weight(1f))
        }
    }
}


