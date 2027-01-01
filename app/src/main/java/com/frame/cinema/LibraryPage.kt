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
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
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
internal fun LibraryPage(
    hazeState: HazeState,
    selectedVideoIdsState: MutableState<Set<Long>>,
    listState: androidx.compose.foundation.lazy.grid.LazyGridState,
    stickyCategoryScrollState: androidx.compose.foundation.ScrollState,
    floatingCategoryScrollState: androidx.compose.foundation.ScrollState,
    videos: List<VideoItem>, videosLoaded: Boolean, folderSources: Map<Long, VideoFolderSource>, folderSourcesLoaded: Boolean, manualGroups: List<ManualSeriesGroup>, seriesTitleOverrides: Map<String, String>, categories: List<String>, status: String, category: String, compact: Boolean,
    sort: SortMode, sortDirection: SortDirection,
    onSortModeChange: (SortMode) -> Unit, onSortDirectionChange: (SortDirection) -> Unit,
    onCompactChange: (Boolean) -> Unit,
    onStatus: (String) -> Unit, onCategory: (String) -> Unit,
    categoryDrawerVisible: Boolean, playerActive: Boolean, onOpenCategoryDrawer: () -> Unit, onOpenSeries: (LibraryDisplayItem.Series) -> Unit, onLongSeries: (LibraryDisplayItem.Series, Rect, List<LibraryDisplayItem>) -> Unit, onLongVideo: (VideoItem, Rect, List<LibraryDisplayItem>) -> Unit, onPlay: (VideoItem) -> Unit,
    contextMenuVideo: VideoItem?, contextMenuSeriesId: String?, contextMenuReturnProgress: Float, onContextMenuBoundsChanged: (Rect) -> Unit,
    onViewportBoundsChanged: (Rect) -> Unit, onStickyHeaderBoundsChanged: (Rect) -> Unit,
    multiSelectMode: Boolean, onMultiSelectModeChange: (Boolean) -> Unit
) {
    var selectedVideoIds by selectedVideoIdsState
    var showSortMenu by remember { mutableStateOf(false) }
    LaunchedEffect(playerActive) {
        if (playerActive) showSortMenu = false
    }
    val selectedCount = selectedVideoIds.size
    BackHandler(enabled = multiSelectMode && !categoryDrawerVisible) {
        selectedVideoIds = emptySet()
        onMultiSelectModeChange(false)
    }
    val density = LocalDensity.current
    val statusBarBottomPx = WindowInsets.statusBars.getTop(density).toFloat()
    val libraryStickyHeaderHeightPx = remember { mutableIntStateOf(0) }
    val libraryBottomFadeEndPx = with(density) { (LocalConfiguration.current.screenHeightDp.dp - 72.dp).toPx() }
    val libraryFadeLengthPx = with(density) { 48.dp.toPx() }
    val titleSafetyGapPx = with(density) { 4.dp.toPx() }
    val libraryTitleTopPx = remember { mutableFloatStateOf(0f) }
    val titleAlphaState = remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 0f
            else titleFadeAlpha(
                listState.firstVisibleItemScrollOffset.toFloat(),
                libraryTitleTopPx.floatValue,
                statusBarBottomPx,
                titleSafetyGapPx
            )
        }
    }
    // Filter immediately so source video cards are visible without waiting for grouping.
    val filtered = remember(videos, status, category) {
        videos.filter {
            (status == "全部" ||
                (status == "未看" && it.status == "all" && it.progress <= 0f) ||
                (status == "在看" && (it.status == "playing" || it.progress in .01f..99.99f)) ||
                (status == "已看" && (it.status == "watched" || it.progress >= 100f))) &&
                (category == "全部" ||
                    (category == "全部分类" && it.category == "全部分类") ||
                    (category == "我的最爱" && it.isFav) ||
                    (category != "全部" && category != "全部分类" &&
                        category != "我的最爱" && it.category == category))
        }
    }
    LaunchedEffect(videosLoaded, folderSourcesLoaded, videos.size, filtered.size, status, category) {
        if (videosLoaded && folderSourcesLoaded && filtered.isEmpty()) {
            FrameDiagnosticLogger.event(
                "library_ui",
                "empty_state_visible",
                mapOf(
                    "video_count" to videos.size.toString(),
                    "filtered_count" to filtered.size.toString(),
                    "status_filter_active" to (status != "全部").toString(),
                    "category_filter_active" to (category != "全部").toString()
                )
            )
        }
    }
    // Keep the grouping cache across page disposal/re-entry. Do not project any
    // cards until folder provenance has been loaded; otherwise the empty initial
    // map briefly turns valid series into individual cards.
    val groupingCache = LibrarySeriesGroupingCaches.library
    var groupedItems by remember {
        mutableStateOf(groupingCache.cachedGroup(videos, folderSources, manualGroups)
            ?: videos.map { LibraryDisplayItem.Single(it) })
    }
    LaunchedEffect(videos, folderSources, folderSourcesLoaded, videosLoaded, manualGroups) {
        if (!folderSourcesLoaded || !videosLoaded) {
            FrameDiagnosticLogger.event(
                "library_ui",
                "snapshot_not_ready",
                mapOf(
                    "videos_loaded" to videosLoaded.toString(),
                    "folder_sources_loaded" to folderSourcesLoaded.toString(),
                    "video_count" to videos.size.toString()
                ),
                detailedOnly = true
            )
            // Invalidate work that may still be finishing after this page/snapshot
            // stops being eligible to publish a grouping result.
            groupingCache.beginRequest()
            return@LaunchedEffect
        }

        FrameDiagnosticLogger.event(
            "library_ui",
            "snapshot_ready",
            mapOf(
                "video_count" to videos.size.toString(),
                "folder_source_count" to folderSources.size.toString(),
                "empty_snapshot" to videos.isEmpty().toString()
            )
        )
        // A request token prevents an older background projection from publishing
        // after a newer video/folder snapshot has arrived.
        val requestId = groupingCache.beginRequest()
        groupingCache.cachedGroup(videos, folderSources, manualGroups)?.let { groupedItems = it }
        val groupingStartedAt = SystemClock.elapsedRealtime()
        try {
            val result = withContext(Dispatchers.Default) {
                groupingCache.group(videos, folderSources, requestId, manualGroups)
            }
            FrameDiagnosticLogger.event(
                "library_ui",
                "grouping_complete",
                mapOf(
                    "duration_ms" to (SystemClock.elapsedRealtime() - groupingStartedAt).toString(),
                    "input_videos" to videos.size.toString(),
                    "output_items" to result.size.toString()
                )
            )
            if (groupingCache.isCurrentRequest(requestId)) {
                groupedItems = result
            }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            FrameDiagnosticLogger.event(
                "library_ui",
                "grouping_failed",
                mapOf("error_type" to error.javaClass.simpleName)
            )
            if (groupingCache.isCurrentRequest(requestId)) {
                Log.e("FrameLibrary", "Series grouping failed; keeping individual video cards", error)
                groupedItems = videos.map { LibraryDisplayItem.Single(it) }
            }
        }
    }
    val projectedItems = remember(groupedItems, filtered, seriesTitleOverrides) {
        val visibleVideoIds = filtered.mapTo(mutableSetOf()) { it.id }
        groupedItems.mapNotNull { item ->
            when (item) {
                is LibraryDisplayItem.Single ->
                    item.takeIf { it.video.id in visibleVideoIds }
                is LibraryDisplayItem.Series -> {
                    val visibleEpisodes = item.allVideos.filter { it.id in visibleVideoIds }
                    item.copy(title = seriesTitleOverrides[item.identityKey] ?: item.title, videos = visibleEpisodes)
                        .takeIf { visibleEpisodes.isNotEmpty() }
                }
            }
        }
    }
    // Name sorting can be comparatively expensive for a large library. Keep it
    // off the UI thread so changing the sort mode does not block menu dismissal.
    var nameSortSnapshot by remember {
        mutableStateOf<Pair<List<LibraryDisplayItem>, List<LibraryDisplayItem>>?>(null)
    }
    var lastNonNameDisplayItems by remember {
        mutableStateOf(projectedItems)
    }
    // Selection mode changes the projection from series cards to individual
    // videos. It must not disable name sorting or discard the last sorted order.
    LaunchedEffect(projectedItems, sort, sortDirection) {
        if (sort == SortMode.NAME) {
            val sorted = withContext(Dispatchers.Default) {
                sortLibraryDisplayItemsByName(projectedItems, sortDirection)
            }
            nameSortSnapshot = projectedItems to sorted
        } else {
            nameSortSnapshot = null
            lastNonNameDisplayItems = projectedItems
        }
    }
    val retainedDisplayItems = remember(projectedItems, lastNonNameDisplayItems, nameSortSnapshot) {
        val previousOrder = nameSortSnapshot?.second ?: lastNonNameDisplayItems
        // Carry ordering across Series <-> Single projections using their
        // underlying video IDs, rather than the presentation-specific stableId.
        val previousVideoRanks = buildMap<Long, Int> {
            previousOrder.forEachIndexed { index, item ->
                val videoIds = when (item) {
                    is LibraryDisplayItem.Single -> listOf(item.video.id)
                    is LibraryDisplayItem.Series -> item.allVideos.map { it.id }
                }
                videoIds.forEach { videoId -> putIfAbsent(videoId, index) }
            }
        }
        projectedItems.withIndex()
            .sortedWith(compareBy<IndexedValue<LibraryDisplayItem>> { entry ->
                val videoIds = when (val item = entry.value) {
                    is LibraryDisplayItem.Single -> listOf(item.video.id)
                    is LibraryDisplayItem.Series -> item.allVideos.map { it.id }
                }
                videoIds.mapNotNull(previousVideoRanks::get).minOrNull() ?: Int.MAX_VALUE
            }.thenBy { it.index })
            .map { it.value }
    }
    val displayItems = when {
        sort != SortMode.NAME -> projectedItems
        nameSortSnapshot?.first === projectedItems -> nameSortSnapshot!!.second
        else -> retainedDisplayItems
    }
    val columns = if (compact) 3 else 2
    val gap = if (compact) 10.dp else 16.dp
    PrefetchLazyGridThumbnails(listState, displayItems) { itemIndex ->
        when (val item = displayItems.getOrNull(itemIndex - 2)) {
            is LibraryDisplayItem.Single -> item.video
            is LibraryDisplayItem.Series -> item.videos.firstOrNull()
            null -> null
        }
    }
    val libraryTitleHeightPx = remember { mutableIntStateOf(0) }
    val libraryOffscreenPx = with(LocalDensity.current) { LocalConfiguration.current.screenHeightDp.dp.toPx() }
    val libraryTitleScrollDistancePx = remember {
        derivedStateOf {
            when (listState.firstVisibleItemIndex) {
                0 -> listState.firstVisibleItemScrollOffset.toFloat()
                1 -> (libraryTitleHeightPx.intValue + listState.firstVisibleItemScrollOffset).toFloat()
                else -> libraryTitleHeightPx.intValue + libraryOffscreenPx
            }
        }
    }
    Box(
        Modifier.fillMaxSize().clipToBounds()
            .onGloballyPositioned { onViewportBoundsChanged(it.boundsInRoot()) }
            
    ) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            state = listState,
            modifier = Modifier.fillMaxSize().background(PageBg).clipToBounds(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = if (compact) 114.dp else 108.dp),
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalArrangement = Arrangement.spacedBy(gap)
        ) {
            item(key = "library-title", span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                Row(
                    Modifier.fillMaxWidth()
                        .onGloballyPositioned {
                            libraryTitleHeightPx.intValue = it.size.height
                            if (listState.firstVisibleItemIndex == 0) {
                                libraryTitleTopPx.floatValue = it.positionInWindow().y + listState.firstVisibleItemScrollOffset + with(density) { 40.dp.toPx() }
                            }
                        }
                        .graphicsLayer { alpha = 0f }
                        .padding(top = 40.dp, bottom = 15.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("片库", Modifier.weight(1f), fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, color = MainText)
                    Spacer(Modifier.size(36.dp))
                    Spacer(Modifier.size(36.dp))
                    Spacer(Modifier.size(36.dp))
                }
            }
            item(key = "library-filter-header", span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                LibraryFilterHeader(
                    categories = categories, status = status, category = category,
                    categoryScrollState = stickyCategoryScrollState,
                    onStatus = onStatus, onCategory = onCategory,
                    onOpenCategoryDrawer = onOpenCategoryDrawer,
                    alpha = 0f,
                    onBoundsChanged = { libraryStickyHeaderHeightPx.intValue = it.height.roundToInt() },
                    horizontalPadding = 0.dp,
                    categoryBottomPadding = 0.dp,
                    containerBottomPadding = if (compact) 6.dp else 0.dp
                )
            }
            if (!videosLoaded || !folderSourcesLoaded) {
                item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                    EmptyHint("正在加载片库…", horizontalPadding = 0.dp, topPadding = (16.dp - gap).coerceAtLeast(0.dp))
                }
            } else if (filtered.isEmpty()) {
                item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                    EmptyHint(
                        if (videos.isEmpty()) "片库还是空的，点击右下角导入视频" else "没有符合条件的视频",
                        horizontalPadding = 0.dp,
                        topPadding = (16.dp - gap).coerceAtLeast(0.dp)
                    )
                }
            } else {
                items(displayItems, key = { it.stableId }) { displayItem ->
                    when (displayItem) {
                        is LibraryDisplayItem.Single -> {
                            val video = displayItem.video
                            Box(Modifier.fillMaxWidth()) {
                                PosterCard(
                                    video, compact,
                                    onPlay = {
                                        if (multiSelectMode) {
                                            selectedVideoIds = if (video.id in selectedVideoIds) selectedVideoIds - video.id else selectedVideoIds + video.id
                                        } else onPlay(video)
                                    },
                                    onLong = { bounds -> onLongVideo(video, bounds, displayItems) },
                                    modifier = Modifier.fillMaxWidth(),
                                    alpha = 1f,
                                    onBoundsChanged = if (contextMenuVideo?.id == video.id) onContextMenuBoundsChanged else null
                                )
                                if (multiSelectMode) {
                                    Box(
                                        Modifier.align(Alignment.TopEnd).padding(7.dp).size(25.dp)
                                            .clip(CircleShape)
                                            .background(if (video.id in selectedVideoIds) ActiveAccent else Color.Black.copy(alpha = .42f))
                                            .border(1.5.dp, Color.White, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (video.id in selectedVideoIds) Icon(Icons.Outlined.Check, null, tint = Color.White, modifier = Modifier.size(17.dp))
                                    }
                                }
                            }
                        }
                        is LibraryDisplayItem.Series -> {
                            val seriesVideoIds = displayItem.videos.mapTo(mutableSetOf()) { it.id }
                            val selectedInSeries = seriesVideoIds.count { it in selectedVideoIds }
                            val allSeriesSelected = seriesVideoIds.isNotEmpty() && selectedInSeries == seriesVideoIds.size
                            Box(Modifier.fillMaxWidth()) {
                                LibrarySeriesPosterCard(
                                    series = displayItem,
                                    compact = compact,
                                    onClick = {
                                        if (multiSelectMode) {
                                            selectedVideoIds = if (allSeriesSelected) {
                                                selectedVideoIds - seriesVideoIds
                                            } else {
                                                selectedVideoIds + seriesVideoIds
                                            }
                                        } else onOpenSeries(displayItem)
                                    },
                                    onLongClick = { bounds -> onLongSeries(displayItem, bounds, displayItems) },
                                    onBoundsChanged = if (contextMenuSeriesId == displayItem.stableId) onContextMenuBoundsChanged else null
                                )
                                if (multiSelectMode) {
                                    Box(
                                        Modifier.align(Alignment.TopEnd).padding(7.dp).size(25.dp)
                                            .clip(CircleShape)
                                            .background(if (selectedInSeries > 0) ActiveAccent else Color.Black.copy(alpha = .42f))
                                            .border(1.5.dp, Color.White, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (allSeriesSelected) {
                                            Icon(Icons.Outlined.Check, null, tint = Color.White, modifier = Modifier.size(17.dp))
                                        } else if (selectedInSeries > 0) {
                                            Text("–", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth()
                .background(PageBg)
                .graphicsLayer {
                    translationY = if (multiSelectMode) 0f else -libraryTitleScrollDistancePx.value
                    alpha = if (multiSelectMode) 1f else titleAlphaState.value
                }
                .padding(start = 20.dp, end = 20.dp, top = 40.dp, bottom = 15.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (multiSelectMode) {
                TextButton(onClick = { selectedVideoIds = emptySet(); onMultiSelectModeChange(false) }, contentPadding = PaddingValues(horizontal = 4.dp)) {
                    Text("取消", color = ActiveAccent, fontSize = 16.sp)
                }
                Text("已选 $selectedCount 项", Modifier.weight(1f), fontSize = 19.sp, fontWeight = FontWeight.Bold, color = MainText, textAlign = TextAlign.Center, maxLines = 1)
                TextButton(onClick = {
                    val visibleIds = filtered.map { it.id }.toSet()
                    selectedVideoIds = if (visibleIds.isNotEmpty() && visibleIds.all { it in selectedVideoIds }) selectedVideoIds - visibleIds else selectedVideoIds + visibleIds
                }, contentPadding = PaddingValues(horizontal = 4.dp)) {
                    Text(if (filtered.isNotEmpty() && filtered.all { it.id in selectedVideoIds }) "取消全选" else "全选", color = ActiveAccent, fontSize = 16.sp)
                }
            } else {
                Text("片库", Modifier.weight(1f), fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, color = MainText)
                ActionIcon(Icons.Outlined.Checklist, "批量选择", {
                    selectedVideoIds = emptySet()
                    onMultiSelectModeChange(true)
                })
                Box {
                    ActionIcon(FrameGridIcon, "视图与排序", { showSortMenu = true })
                    AnimatedDropdownPopup(
                        hazeState = hazeState,
                        expanded = showSortMenu && !playerActive,
                        onDismissRequest = { showSortMenu = false },
                        offset = androidx.compose.ui.unit.IntOffset.Zero,
                        modifier = Modifier.width(192.dp),
                        animateFromAnchor = true
                    ) {
                        CustomSortMenuItem("2列大图", !compact) { onCompactChange(false); showSortMenu = false }
                        CustomSortMenuItem("3列小图", compact) { onCompactChange(true); showSortMenu = false }
                        HorizontalDivider(color = LocalFramePalette.current.divider, thickness = 0.5.dp, modifier = Modifier.padding(horizontal = 12.dp))
                        CustomSortMenuItem("按添加时间", sort == SortMode.ADDED) { onSortModeChange(SortMode.ADDED); showSortMenu = false }
                        CustomSortMenuItem("按名称", sort == SortMode.NAME) { onSortModeChange(SortMode.NAME); showSortMenu = false }
                        HorizontalDivider(color = LocalFramePalette.current.divider, thickness = 0.5.dp, modifier = Modifier.padding(horizontal = 12.dp))
                        CustomSortMenuItem("正序", sortDirection == SortDirection.ASCENDING) { onSortDirectionChange(SortDirection.ASCENDING); showSortMenu = false }
                        CustomSortMenuItem("倒序", sortDirection == SortDirection.DESCENDING) { onSortDirectionChange(SortDirection.DESCENDING); showSortMenu = false }
                    }
                }
            }
        }
        LibraryFilterHeader(
            categories = categories, status = status, category = category,
            categoryScrollState = floatingCategoryScrollState,
            onStatus = onStatus, onCategory = onCategory,
            onOpenCategoryDrawer = onOpenCategoryDrawer,
            alpha = 1f, onBoundsChanged = { rect -> libraryStickyHeaderHeightPx.intValue = rect.height.roundToInt(); onStickyHeaderBoundsChanged(rect) },
            modifier = Modifier.align(Alignment.TopCenter).zIndex(2f)
                .graphicsLayer {
                    translationY = if (multiSelectMode) {
                        libraryTitleHeightPx.intValue.toFloat()
                    } else if (listState.firstVisibleItemIndex == 0) {
                        (libraryTitleHeightPx.intValue - listState.firstVisibleItemScrollOffset).coerceAtLeast(0).toFloat()
                    } else 0f
                }
        )


        }
    }

@Composable
internal fun LibraryBatchActionBar(
    hazeState: HazeState,
    videos: List<VideoItem>,
    categories: List<String>,
    selectedVideoIdsState: MutableState<Set<Long>>,
    multiSelectMode: Boolean,
    onMultiSelectModeChange: (Boolean) -> Unit,
    onBatchMove: (Set<Long>, String) -> Unit,
    onBatchFavorite: (Set<Long>, Boolean) -> Unit,
    onBatchStatus: (Set<Long>, String) -> Unit,
    onBatchRemove: (Set<Long>) -> Unit,
    onBatchMerge: (Set<Long>, String) -> Unit
) {
    var selectedVideoIds by selectedVideoIdsState
    var showMoveDialog by remember { mutableStateOf(false) }
    var showStatusDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showMergeDialog by remember { mutableStateOf(false) }
    var mergeTitle by remember { mutableStateOf("") }
    val selectedCount = selectedVideoIds.size
    val canMerge = selectedCount >= 2
    val selectedVideos = videos.filter { it.id in selectedVideoIds }
    val selectedAreAllFavorite = selectedVideos.let { it.isNotEmpty() && it.all { video -> video.isFav } }
    val commonSelectedCategory = selectedVideos.map { it.category }.distinct().singleOrNull()
    val commonSelectedStatus = selectedVideos.map { it.status }.distinct().singleOrNull()
    val availableMoveCategories = categories.filterNot { it == "我的最爱" }

    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = multiSelectMode && selectedCount > 0,
            enter = slideInVertically(tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing)) { it } + fadeIn(tween(220)),
            exit = slideOutVertically(tween(200, easing = androidx.compose.animation.core.FastOutLinearInEasing)) { it } + fadeOut(tween(160)),
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().zIndex(4f)
        ) {
            Box(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                    .height(56.dp)
                    .shadow(12.dp, RoundedCornerShape(28.dp), ambientColor = Color.Black.copy(alpha = .18f), spotColor = Color.Black.copy(alpha = .28f))
            ) {
                Box(
                    Modifier.fillMaxSize()
                        .frameGlassSurface(hazeState, RoundedCornerShape(28.dp))
                        .padding(5.dp)
                ) {
                    Row(
                        Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                Column(Modifier.weight(1f).fillMaxHeight().noRippleClickable {
                    onBatchFavorite(selectedVideoIds, !selectedAreAllFavorite)
                    selectedVideoIds = emptySet()
                    onMultiSelectModeChange(false)
                }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Icon(Icons.Outlined.FavoriteBorder, null, tint = MainText, modifier = Modifier.size(19.dp))
                    Text(if (selectedAreAllFavorite) "取消收藏" else "添加收藏", fontSize = 11.sp, color = MainText, modifier = Modifier.padding(top = 1.dp))
                }
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    Column(Modifier.fillMaxSize().noRippleClickable { showMoveDialog = true }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Icon(Icons.Outlined.FolderOpen, null, tint = MainText, modifier = Modifier.size(19.dp))
                        Text("移动分类", fontSize = 11.sp, color = MainText, modifier = Modifier.padding(top = 1.dp))
                    }
                    AnimatedDropdownPopup(
                        hazeState = hazeState,
                        expanded = showMoveDialog,
                        onDismissRequest = { showMoveDialog = false },
                        alignment = Alignment.BottomCenter,
                        offset = with(LocalDensity.current) { androidx.compose.ui.unit.IntOffset(0, -66.dp.roundToPx()) },
                        modifier = Modifier.width(160.dp),
                        animateFromAnchor = true,
                        anchorWidth = 64.dp,
                        anchorHeight = 44.dp,
                        anchorCornerRadius = 14.dp
                    ) {
                        availableMoveCategories.forEach { target ->
                            CustomSortMenuItem(
                                if (target == "全部分类") "未分类" else target,
                                commonSelectedCategory == target
                            ) {
                                onBatchMove(selectedVideoIds, target)
                                selectedVideoIds = emptySet()
                                onMultiSelectModeChange(false)
                                showMoveDialog = false
                            }
                        }
                    }
                }
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    Column(Modifier.fillMaxSize().noRippleClickable {
                        if (canMerge) {
                            mergeTitle = selectedVideos.firstOrNull()?.let { displayVideoName(it.name) }.orEmpty()
                            showMergeDialog = true
                        }
                    }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Icon(Icons.Outlined.Collections, null, tint = if (canMerge) MainText else MutedText, modifier = Modifier.size(19.dp))
                        Text("合并", fontSize = 11.sp, color = if (canMerge) MainText else MutedText, modifier = Modifier.padding(top = 1.dp))
                    }
                }
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    Column(Modifier.fillMaxSize().noRippleClickable { showStatusDialog = true }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Icon(Icons.Outlined.CheckCircleOutline, null, tint = MainText, modifier = Modifier.size(19.dp))
                        Text("修改状态", fontSize = 11.sp, color = MainText, modifier = Modifier.padding(top = 1.dp))
                    }
                    AnimatedDropdownPopup(
                        hazeState = hazeState,
                        expanded = showStatusDialog,
                        onDismissRequest = { showStatusDialog = false },
                        alignment = Alignment.BottomCenter,
                        offset = with(LocalDensity.current) { androidx.compose.ui.unit.IntOffset(0, -66.dp.roundToPx()) },
                        modifier = Modifier.width(112.dp),
                        animateFromAnchor = true,
                        anchorWidth = 64.dp,
                        anchorHeight = 44.dp,
                        anchorCornerRadius = 14.dp
                    ) {
                        listOf("未看", "在看", "已看").forEach { target ->
                            val targetStatus = when (target) {
                                "未看" -> "all"
                                "在看" -> "playing"
                                else -> "watched"
                            }
                            CustomSortMenuItem(target, commonSelectedStatus == targetStatus) {
                                onBatchStatus(selectedVideoIds, target)
                                selectedVideoIds = emptySet()
                                onMultiSelectModeChange(false)
                                showStatusDialog = false
                            }
                        }
                    }
                }
                Column(Modifier.weight(1f).fillMaxHeight().noRippleClickable { showDeleteDialog = true }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Icon(Icons.Outlined.DeleteOutline, null, tint = LocalFramePalette.current.danger, modifier = Modifier.size(19.dp))
                    Text("批量移除", fontSize = 11.sp, color = LocalFramePalette.current.danger, modifier = Modifier.padding(top = 1.dp))
                    }
                }
            }
        }
        }
        if (showMergeDialog) {
            Dialog(onDismissRequest = { showMergeDialog = false }) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(30.dp),
                    color = PageBg,
                    shadowElevation = 0.dp
                ) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 24.dp)) {
                        Text(
                            "合并为合集",
                            modifier = Modifier.fillMaxWidth(),
                            color = MainText,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            "所选的 $selectedCount 个视频会成为一个合集。原视频文件、播放进度和随记不会被改动。",
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 16.dp),
                            color = MutedText,
                            fontSize = 14.sp,
                            lineHeight = 21.sp,
                            textAlign = TextAlign.Center
                        )
                        BasicTextField(
                            value = mergeTitle,
                            onValueChange = { mergeTitle = it },
                            singleLine = true,
                            textStyle = TextStyle(color = MainText, fontSize = 16.sp),
                            modifier = Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White)
                                .padding(horizontal = 14.dp, vertical = 13.dp),
                            decorationBox = { inner ->
                                if (mergeTitle.isBlank()) {
                                    Text("输入合集名称", color = MutedText, fontSize = 16.sp)
                                }
                                inner()
                            }
                        )
                        Spacer(Modifier.height(12.dp))
                        SheetActionPair(
                            confirmText = "确认合并",
                            confirmOnRight = true,
                            spacing = 12.dp,
                            onConfirm = {
                                val title = mergeTitle.trim()
                                if (selectedVideoIds.size >= 2 && title.isNotBlank()) {
                                    onBatchMerge(selectedVideoIds, title)
                                    selectedVideoIds = emptySet()
                                    onMultiSelectModeChange(false)
                                    showMergeDialog = false
                                }
                            },
                            onCancel = { showMergeDialog = false }
                        )
                    }
                }
            }
        }
        if (showDeleteDialog) {
            Dialog(onDismissRequest = { showDeleteDialog = false }) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(30.dp),
                    color = PageBg,
                    shadowElevation = 0.dp
                ) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 24.dp)) {
                        Text(
                            "移出所选视频？",
                            modifier = Modifier.fillMaxWidth(),
                            color = MainText,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            "确定将 $selectedCount 个视频移出片库吗？视频感想、评分、观看时长和封面缓存都会保留。",
                            modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 22.dp),
                            color = MainText,
                            fontSize = 15.sp,
                            lineHeight = 23.sp,
                            textAlign = TextAlign.Center
                        )
                        SheetActionPair(
                            confirmText = "移出片库",
                            confirmDanger = true,
                            confirmOnRight = true,
                            spacing = 12.dp,
                            onConfirm = {
                                onBatchRemove(selectedVideoIds)
                                selectedVideoIds = emptySet()
                                onMultiSelectModeChange(false)
                                showDeleteDialog = false
                            },
                            onCancel = { showDeleteDialog = false }
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun LibraryFilterHeader(
    categories: List<String>, status: String, category: String,
    categoryScrollState: androidx.compose.foundation.ScrollState,
    onStatus: (String) -> Unit, onCategory: (String) -> Unit,
    onOpenCategoryDrawer: () -> Unit,
    alpha: Float, onBoundsChanged: (Rect) -> Unit,
    modifier: Modifier = Modifier,
    horizontalPadding: androidx.compose.ui.unit.Dp = 20.dp,
    categoryBottomPadding: androidx.compose.ui.unit.Dp = 10.dp,
    containerBottomPadding: androidx.compose.ui.unit.Dp = 1.dp
) {
    Column(
        modifier.fillMaxWidth()
            .noRippleClickable { }
            .graphicsLayer { this.alpha = alpha }
            .onGloballyPositioned { onBoundsChanged(it.boundsInRoot()) }
            .background(PageBg)
            .statusBarsPadding()
            .padding(start = horizontalPadding, end = horizontalPadding, top = 9.dp, bottom = containerBottomPadding)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(top = 0.dp, bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(25.dp)
        ) {
            listOf("全部", "未看", "在看", "已看").forEach { value ->
                Column(Modifier.noRippleClickable { onStatus(value) }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(value, color = if (status == value) MainText else MutedText, fontWeight = FontWeight.Medium, fontSize = 17.sp)
                    if (status == value) Spacer(Modifier.padding(top = 5.dp).width(20.dp).height(3.dp).clip(CircleShape).background(ActiveAccent))
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 0.dp, bottom = categoryBottomPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ActionIcon(Icons.Outlined.FolderOpen, "分类总览", onOpenCategoryDrawer)
            Spacer(Modifier.width(10.dp))
            Row(
                Modifier.weight(1f).horizontalScroll(categoryScrollState),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                (listOf("全部") + categories.filterNot { it == "全部分类" } + listOf("全部分类")).forEach { value ->
                    Surface(
                        Modifier.shadow(4.dp, CircleShape, ambientColor = Color.Black.copy(alpha = .03f), spotColor = Color.Black.copy(alpha = .03f))
                            .noRippleClickable { onCategory(value) },
                        shape = CircleShape,
                        color = if (category == value) ActiveAccent else MaterialTheme.colorScheme.surface,
                        shadowElevation = 0.dp,
                    ) {
                        val label = when (value) { "全部" -> "全部"; "全部分类" -> "未分类"; "我的最爱" -> "收藏"; else -> value }
                        Text(label, color = if (category == value) Color.White else MutedText, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                    }
                    }
            }
        }
    }
}

