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
import android.app.RecoverableSecurityException
import android.content.Intent
import android.provider.MediaStore
import android.content.ComponentName
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.util.LruCache
import android.view.WindowManager
import androidx.activity.ComponentActivity
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.IntentSenderRequest
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.animation.AnimatedContent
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
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.Animatable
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
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.positionInRoot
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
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


internal enum class MainPage(val label: String) { HOME("首页"), LIBRARY("片库"), RECENT("最近"), RECORDS("记录") }
private enum class SheetType { NONE, IMPORT, SETTINGS, SEARCH, RECORD_SEARCH, RENAME, MOVE, NOTE, REVIEW_CREATE_OPTIONS, REVIEW_VIDEO_PICKER, CLEAR_RECENT, CLEAR_DATA, DELETE_RECENT, HIDE_RECORD_CARD, DELETE_RECORD_DATA, DELETE_LOCAL_VIDEO, HIDE_STANDALONE_RECORD, DELETE_STANDALONE_RECORD, DELETE_MOVIE_REVIEW, DELETE_CATEGORY, NEW_CATEGORY, VIDEO_DETAILS }
internal enum class SortMode { ADDED, NAME }
internal enum class SortDirection { ASCENDING, DESCENDING }
internal enum class RecordSortMode { ADDED, RECORD_TIME, NAME, WATCHED, RATING }

class MainActivity : ComponentActivity() {
    companion object {
        const val ACTION_OPEN_PLAYER = "com.frame.cinema.OPEN_PLAYER"
    }

    private var player: Player? = null
    private val activePlayerState = mutableStateOf<Player?>(null)
    private var controllerFuture: com.google.common.util.concurrent.ListenableFuture<MediaController>? = null
    private var fallbackPlayer: ExoPlayer? = null
    private lateinit var repository: NativeLibraryRepository
    private var backgroundPlaybackAllowed = true
    private var playbackRequestGeneration = 0L
    private val playbackScope = MainScope()
    private var appearanceMode by mutableStateOf("system")
    private val openPlayerRequest = mutableIntStateOf(0)
    private val appIconBytes: ByteArray? by lazy {
        runCatching {
            val drawable = packageManager.getApplicationIcon(packageName)
            val bitmap = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
            try {
                val canvas = android.graphics.Canvas(bitmap)
                drawable.setBounds(0, 0, 256, 256)
                drawable.draw(canvas)
                java.io.ByteArrayOutputStream().use { stream ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
                    stream.toByteArray()
                }
            } finally {
                bitmap.recycle()
            }
        }.getOrNull()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        FrameDiagnosticLogger.initialize(this)
        if (intent?.action == ACTION_OPEN_PLAYER) {
            openPlayerRequest.intValue++
            intent.action = null
        }
        appearanceMode = when (getSharedPreferences("frame_preferences", Context.MODE_PRIVATE)
            .getString("appearance_mode", "system")) {
            "dark" -> "dark"
            "light" -> "light"
            else -> "system"
        }
        repository = NativeLibraryRepository(this)

        // Render the library immediately; connecting the background playback session
        // must not be a prerequisite for showing the app's main UI.
        val fallback = runCatching { ExoPlayer.Builder(this).build() }
            .onFailure { Log.e("Frame", "Fallback player creation failed", it) }
            .getOrNull() ?: throw IllegalStateException("Unable to initialize playback")
        fallbackPlayer = fallback
        player = fallback
        activePlayerState.value = fallback
        installContent()

        val token = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        val future = MediaController.Builder(this, token).buildAsync()
        controllerFuture = future
        future.addListener({
            runOnUiThread {
                if (isFinishing || isDestroyed || controllerFuture !== future) return@runOnUiThread

                try {
                    val controller = future.get()
                    if (isFinishing || isDestroyed || controllerFuture !== future) return@runOnUiThread

                    val previous = player
                    if (previous !== controller) {
                        previous?.currentMediaItem?.let { mediaItem ->
                            val startPosition = previous.currentPosition.coerceAtLeast(0L)
                            val shouldResume = previous.playWhenReady
                            previous.pause()
                            controller.setMediaItem(mediaItem, startPosition)
                            controller.repeatMode = previous.repeatMode
                            controller.playbackParameters = previous.playbackParameters
                            controller.prepare()
                            controller.playWhenReady = shouldResume
                        }
                        player = controller
                        activePlayerState.value = controller
                    }
                } catch (error: Exception) {
                    // Keep the already-rendered fallback player if the service is unavailable.
                    Log.e("Frame", "MediaController connection failed", error)
                }
            }
        }, java.util.concurrent.Executor { command -> command.run() })
    }

    private fun installContent() {
        setContent {
                        val controller = activePlayerState.value ?: return@setContent
                        val systemDark = isSystemInDarkTheme()
                        val useDarkTheme = when (appearanceMode) {
                            "dark" -> true
                            "light" -> false
                            else -> systemDark
                        }
                        val palette = if (useDarkTheme) FrameThemeColors.Dark else FrameThemeColors.Light
                        LaunchedEffect(useDarkTheme) {
                            window.statusBarColor = if (useDarkTheme) android.graphics.Color.rgb(23, 27, 27) else android.graphics.Color.WHITE
                            WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightStatusBars = !useDarkTheme
                        }
                        CompositionLocalProvider(LocalFramePalette provides palette) {
                            MaterialTheme(
                                colorScheme = if (useDarkTheme) {
                                    darkColorScheme(
                                        background = palette.pageBackground,
                                        surface = palette.cardBackground,
                                        primary = palette.accent,
                                        onBackground = palette.primaryText,
                                        onSurface = palette.primaryText
                                    )
                                } else {
                                    lightColorScheme(
                                        background = palette.pageBackground,
                                        surface = palette.cardBackground,
                                        primary = palette.accent,
                                        onBackground = palette.primaryText,
                                        onSurface = palette.primaryText
                                    )
                                }
                            ) {
                            FrameNativeApp(
                                repository = repository,
                                player = controller,
                                openPlayerRequest = openPlayerRequest,
                                appearanceMode = appearanceMode,
                                onAppearanceModeChange = { mode ->
                                    appearanceMode = mode
                                    getSharedPreferences("frame_preferences", Context.MODE_PRIVATE)
                                        .edit().putString("appearance_mode", mode).apply()
                                },
                                onPlay = { item, seriesTitle -> startNativePlayback(item, knownSeriesTitle = seriesTitle) },
                                onPlayAt = { item, positionMs, seriesTitle -> startNativePlayback(item, positionMs, seriesTitle) },
                                onBackgroundPlaybackChanged = { backgroundPlaybackAllowed = it },
                                onOrientation = { requested ->
                                    requestedOrientation = if (requested) ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                },
                                onKeepAwake = { enabled ->
                                    if (enabled) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                                    else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                                },
                                onSystemBarsVisible = { visible ->
                                    val controller = WindowInsetsControllerCompat(window, window.decorView)
                                    if (visible) controller.show(WindowInsetsCompat.Type.statusBars()) else controller.hide(WindowInsetsCompat.Type.statusBars())
                                },
                                onCategoryDrawerOverlay = { progress ->
                                    val factor = 1f - 0.28f * progress.coerceIn(0f, 1f)
                                    window.statusBarColor = if (useDarkTheme) {
                                        android.graphics.Color.rgb(
                                            (23f * factor).toInt(),
                                            (27f * factor).toInt(),
                                            (27f * factor).toInt()
                                        )
                                    } else {
                                        val channel = (255f * factor).toInt().coerceIn(0, 255)
                                        android.graphics.Color.rgb(channel, channel, channel)
                                    }
                                }
                            )
                            }
                        }
                    
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == ACTION_OPEN_PLAYER) {
            openPlayerRequest.intValue++
            intent.action = null
        }
        setIntent(intent)
    }

    private fun startNativePlayback(
        requestedItem: VideoItem,
        positionMs: Long? = null,
        knownSeriesTitle: String? = null
    ) {
        if (requestedItem.fileDeleted) return
        if (player == null) return
        val requestGeneration = ++playbackRequestGeneration
        val iconBytes = appIconBytes

        playbackScope.launch {
            data class PlaybackPreparation(
                val item: VideoItem,
                val folderSource: VideoFolderSource?,
                val subtitlePreference: SubtitlePreference,
                val readableSubtitle: Pair<Uri, String>?
            )

            // Keep database and SAF provider work off the UI thread. Only the
            // selected video's row/source and its optional sibling subtitles are read.
            val preparation = withContext(Dispatchers.IO) {
                val item = repository.videoById(requestedItem.id) ?: requestedItem
                if (item.fileDeleted) return@withContext null

                val folderSource = repository.videoFolderSource(item.id)
                val subtitlePreference = repository.subtitlePreference(item.id)
                val matchedSubtitles = if (
                    subtitlePreference.enabled && subtitlePreference.selectedUri == null
                ) {
                    repository.findSiblingSubtitles(item.id, item.name)
                } else emptyList()
                val selectedSubtitle = subtitlePreference.selectedUri?.let { saved ->
                    runCatching {
                        val uri = Uri.parse(saved)
                        val name = uri.lastPathSegment?.substringAfterLast('/') ?: "外部字幕"
                        uri to name
                    }.getOrNull()
                } ?: if (subtitlePreference.enabled) matchedSubtitles.firstOrNull() else null
                val readableSubtitle = selectedSubtitle?.takeIf { candidate ->
                    runCatching {
                        contentResolver.openFileDescriptor(candidate.first, "r")?.use { true } ?: false
                    }.getOrDefault(false)
                }
                if (
                    subtitlePreference.selectedUri == null &&
                    subtitlePreference.enabled &&
                    readableSubtitle != null
                ) {
                    repository.saveSubtitlePreference(
                        item.id,
                        SubtitlePreference(readableSubtitle.first.toString(), true)
                    )
                }
                PlaybackPreparation(item, folderSource, subtitlePreference, readableSubtitle)
            } ?: return@launch

            if (requestGeneration != playbackRequestGeneration) return@launch
            val controller = player ?: return@launch
            val item = preparation.item
            val playbackFolderSource = preparation.folderSource
            val playbackIdentity = recordWorkIdentity(item, playbackFolderSource)
            // A title supplied by the already-computed library projection proves
            // this item belongs to a recognized series, including season-only files.
            val projectedSeriesTitle = knownSeriesTitle?.trim()?.takeIf { it.isNotBlank() }
            val isFolderEpisode = playbackIdentity.isEpisode &&
                playbackFolderSource != null &&
                playbackIdentity.title.isNotBlank()
            val notificationWorkTitle = projectedSeriesTitle
                ?: playbackIdentity.title.takeIf { isFolderEpisode }
            val notificationTitleMetadata = VideoFilenameParser.parse(notificationWorkTitle ?: item.name)?.metadata
            val chineseNotificationTitle = notificationTitleMetadata?.chineseTitle
            val englishNotificationTitle = notificationTitleMetadata?.englishTitle
            val notificationTitle = chineseNotificationTitle?.takeIf { it.isNotBlank() } ?: notificationWorkTitle ?: item.name
            val notificationEpisode = notificationWorkTitle?.let {
                groupedPlaybackSubtitle(item, it)
            }
            val metadataBuilder = MediaMetadata.Builder().setTitle(notificationTitle)
            if (notificationWorkTitle != null && !notificationEpisode.isNullOrBlank()) metadataBuilder.setSubtitle(notificationEpisode)
            if (!englishNotificationTitle.isNullOrBlank()) metadataBuilder.setArtist(englishNotificationTitle)
            if (iconBytes != null) {
                metadataBuilder.setArtworkData(iconBytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
            }
            val mediaItemBuilder = MediaItem.Builder()
                .setMediaId(item.id.toString())
                .setUri(item.contentUri)
                .setMediaMetadata(metadataBuilder.build())
            if (preparation.subtitlePreference.enabled && preparation.readableSubtitle != null) {
                mediaItemBuilder.setSubtitleConfigurations(
                    listOf(
                        subtitleConfiguration(
                            preparation.readableSubtitle.first,
                            preparation.readableSubtitle.second
                        )
                    )
                )
            }
            val mediaItem = mediaItemBuilder.build()
            val startPositionMs = when {
                positionMs != null -> positionMs.coerceAtLeast(0L)
                item.playbackCompleted -> 0L
                item.playbackPositionMs != null -> item.playbackPositionMs.coerceAtLeast(0L)
                item.durationMs > 0L && item.progress > 0f ->
                    (item.durationMs * item.progress / 100f).toLong().coerceAtLeast(0L)
                else -> 0L
            }
            // Set the media item and its start position together so the initial prepare
            // cannot briefly expose position 0 and overwrite the saved position.
            controller.setMediaItem(mediaItem, startPositionMs)
            controller.prepare()
            controller.play()
        }
    }

    override fun onStop() {
        val activePlayer = player
        val mediaId = activePlayer?.currentMediaItem?.mediaId
        val videoId = mediaId?.toLongOrNull()
        val progressCapturedAt = System.currentTimeMillis()
        if (videoId != null &&
            (activePlayer.playbackState == Player.STATE_READY ||
                activePlayer.playbackState == Player.STATE_ENDED)
        ) {
            val expectedUri = activePlayer.currentMediaItem?.localConfiguration?.uri?.toString()
            if (expectedUri != null) {
                repository.updatePlayback(
                    videoId,
                    activePlayer.currentPosition.coerceAtLeast(0L),
                    activePlayer.duration.coerceAtLeast(0L),
                    activePlayer.playbackState == Player.STATE_ENDED,
                    progressCapturedAt,
                    expectedUri
                )
            }
        }
        if (!backgroundPlaybackAllowed) activePlayer?.pause()
        super.onStop()
    }

    override fun onDestroy() {
        playbackScope.cancel()
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        player = null
        fallbackPlayer?.release()
        fallbackPlayer = null
        if (::repository.isInitialized) repository.close()
        super.onDestroy()
    }
}

private const val MAX_BACKUP_FILE_BYTES = 24 * 1024 * 1024

private class LimitedBackupInputStream(
    input: java.io.InputStream,
    private val maxBytes: Long
) : java.io.FilterInputStream(input) {
    private var readBytes = 0L

    override fun read(): Int {
        val value = super.read()
        if (value >= 0) recordBytes(1)
        return value
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        val allowed = minOf(length.toLong(), (maxBytes - readBytes + 1).coerceAtLeast(0L)).toInt()
        val count = super.read(buffer, offset, allowed)
        if (count > 0) recordBytes(count)
        return count
    }

    private fun recordBytes(count: Int) {
        readBytes += count
        if (readBytes > maxBytes) throw java.io.IOException("备份文件超过大小限制")
    }
}

private class LimitedBackupOutputStream(
    output: java.io.OutputStream,
    private val maxBytes: Long
) : java.io.FilterOutputStream(output) {
    private var writtenBytes = 0L

    override fun write(value: Int) {
        ensureCapacity(1)
        out.write(value)
        writtenBytes++
    }

    override fun write(buffer: ByteArray, offset: Int, length: Int) {
        ensureCapacity(length)
        out.write(buffer, offset, length)
        writtenBytes += length
    }

    private fun ensureCapacity(additionalBytes: Int) {
        if (writtenBytes + additionalBytes > maxBytes) {
            throw java.io.IOException("备份文件超过大小限制")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun FrameNativeApp(
    repository: NativeLibraryRepository,
    player: Player,
    openPlayerRequest: State<Int>,
    appearanceMode: String,
    onAppearanceModeChange: (String) -> Unit,
    onPlay: (VideoItem, String?) -> Unit,
    onPlayAt: (VideoItem, Long, String?) -> Unit,
    onBackgroundPlaybackChanged: (Boolean) -> Unit,
    onOrientation: (Boolean) -> Unit,
    onKeepAwake: (Boolean) -> Unit,
    onSystemBarsVisible: (Boolean) -> Unit,
    onCategoryDrawerOverlay: (Float) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val openPlayerRequestValue by openPlayerRequest
    val appVersion = remember(context) {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull().orEmpty()
    }
    val hazeState = remember { HazeState() }
    val dropdownScrimTargets = remember { mutableStateMapOf<Any, Boolean>() }
    val dropdownScrimReporter: (Any, Boolean) -> Unit = remember {
        { key, visible -> dropdownScrimTargets[key] = visible }
    }
    val dropdownScrimVisible = dropdownScrimTargets.values.any { it }
    val dropdownScrimAlpha by animateFloatAsState(
        targetValue = if (dropdownScrimVisible) 0.06f else 0f,
        animationSpec = tween(
            durationMillis = if (dropdownScrimVisible) 320 else 280,
            easing = androidx.compose.animation.core.FastOutSlowInEasing
        ),
        label = "dropdown-background-scrim"
    )
    val homeListState = rememberLazyListState()
    val libraryListState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    val libraryStickyCategoryScrollState = rememberScrollState()
    val libraryFloatingCategoryScrollState = rememberScrollState()
    val recentListState = rememberLazyListState()
    val recordsListState = rememberLazyListState()
    var page by rememberSaveable { mutableStateOf(MainPage.HOME) }
    var showCategoryDrawer by remember { mutableStateOf(false) }
    var selectedLibrarySeries by remember { mutableStateOf<LibraryDisplayItem.Series?>(null) }
    var contextMenuSeries by remember { mutableStateOf<LibraryDisplayItem.Series?>(null) }
    var sheetFromSeriesDrawer by remember { mutableStateOf(false) }
    var pendingMoveVideoIds by remember { mutableStateOf<List<Long>>(emptyList()) }
    var pendingCoverVideoIds by remember { mutableStateOf<List<Long>>(emptyList()) }
    var libraryFolderSources by remember {
        mutableStateOf<Map<Long, VideoFolderSource>>(emptyMap())
    }
    var libraryFolderSourcesLoaded by remember { mutableStateOf(false) }
    var manualSeriesGroups by remember { mutableStateOf<List<ManualSeriesGroup>>(emptyList()) }
    var seriesTitleOverrides by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var pendingSeriesTitleRenameKey by remember { mutableStateOf<String?>(null) }
    var recordFolderSources by remember {
        mutableStateOf<Map<Long, VideoFolderSource>>(emptyMap())
    }
    LaunchedEffect(page) {
        if (page != MainPage.LIBRARY) selectedLibrarySeries = null
    }
    val categoryRenameFocusRequester = remember { FocusRequester() }
    var sheet by remember { mutableStateOf(SheetType.NONE) }
    var parentSheet by remember { mutableStateOf(SheetType.NONE) }
    var sheetKeyboardUp by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<VideoItem?>(null) }
    val videoDetailsUiState = rememberVideoDetailsUiState()
    var videoDetailsTarget by videoDetailsUiState.target
    var videoDetailsStandaloneReviewId by videoDetailsUiState.standaloneReviewId
    var videoDetailsSeriesKey by remember { mutableStateOf<String?>(null) }
    var videoDetailsSeriesTitle by remember { mutableStateOf<String?>(null) }
    var videoDetailsSeriesDetailsJson by remember { mutableStateOf<String?>(null) }
    var videoDetailsSeriesDetailsByIdentityKey by remember { mutableStateOf<Map<String, String?>>(emptyMap()) }
    var videoDetailsSeriesByRepresentativeId by remember { mutableStateOf<Map<Long, LibraryDisplayItem.Series>>(emptyMap()) }
    var videoDetailsGroupVideos by videoDetailsUiState.groupVideos
    val videoDetailsSwipeOffset = videoDetailsUiState.swipeOffset
    var videoDetailsSwipeWidthPx by videoDetailsUiState.swipeWidthPx
    var videoDetailsCardBottomPx by videoDetailsUiState.cardBottomPx
    var videoDetailsSwipeSettling by videoDetailsUiState.swipeSettling
    var videoDetailsEditing by videoDetailsUiState.editing
    var videoDetailsDraft by videoDetailsUiState.draft
    var videoDetailsTagInput by videoDetailsUiState.tagInput
    val recordCardVisibilityState = rememberRecordCardVisibilityState(context)
    val recordMutationCoordinator = remember(repository) { RecordMutationCoordinator(repository) }
    val hiddenRecordCardVideoIds by recordCardVisibilityState.hiddenVideoIds
    val hiddenStandaloneReviewIds by recordCardVisibilityState.hiddenStandaloneReviewIds
    val recordPendingActionsUiState = rememberRecordPendingActionsUiState()
    var pendingRecordCardHideId by recordPendingActionsUiState.recordCardHideId
    var pendingRecordCardWorkVideoIds by recordPendingActionsUiState.recordCardWorkVideoIds
    var pendingLocalVideoDeleteId by remember { mutableStateOf<Long?>(null) }
    var pendingReplaceVideoId by remember { mutableStateOf<Long?>(null) }
    var pendingStandaloneRecordId by recordPendingActionsUiState.standaloneRecordId
    var pendingStandaloneRenameId by recordPendingActionsUiState.standaloneRenameId
    var pendingStandaloneCoverId by recordPendingActionsUiState.standaloneCoverId
    val recordContextMenuUiState = rememberRecordContextMenuUiState()
    var contextMenuStandaloneEntry by recordContextMenuUiState.standaloneEntry
    var contextMenuVideo by remember { mutableStateOf<VideoItem?>(null) }
    var contextMenuGroupVideos by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var contextMenuRecordTitle by remember { mutableStateOf("") }
    var contextMenuDetailNavigationItems by remember { mutableStateOf<List<LibraryDisplayItem>>(emptyList()) }
    var contextMenuFromRecords by remember { mutableStateOf(false) }
    var contextMenuFromSearchResults by remember { mutableStateOf(false) }
    var contextMenuFromSeriesDrawer by remember { mutableStateOf(false) }
    var contextMenuFromSeriesCard by remember { mutableStateOf(false) }
    var contextMenuRecordExpanded by recordContextMenuUiState.expanded
    var contextMenuRecordVideoBounds by remember { mutableStateOf<Rect?>(null) }
    var contextMenuBounds by remember { mutableStateOf<Rect?>(null) }
    var contextMenuOverlayOrigin by remember { mutableStateOf(Offset.Zero) }
    var contextMenuStartBounds by remember { mutableStateOf<Rect?>(null) }
    var contextMenuViewportBounds by remember { mutableStateOf<Rect?>(null) }
    var contextMenuStickyHeaderBounds by remember { mutableStateOf<Rect?>(null) }
    var contextMenuNavigationBounds by remember { mutableStateOf<Rect?>(null) }
    var contextMenuFabBounds by remember { mutableStateOf<Rect?>(null) }
    var contextMenuOpen by remember { mutableStateOf(false) }
    var recordsDataLoaded by remember { mutableStateOf(false) }
    var recordsDataLoading by remember { mutableStateOf(false) }
    var recordsDataRequestGeneration by remember { mutableIntStateOf(0) }
    var recordsDataLoadError by remember { mutableStateOf(false) }
    val libraryRefreshCoordinator = remember(repository) { LibraryRefreshCoordinator() }
    var videos by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var libraryVideosLoaded by remember { mutableStateOf(false) }
    var recordVideos by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var reviewEntries by remember { mutableStateOf<List<ReviewEntry>>(emptyList()) }
    var movieReviewEntries by remember { mutableStateOf<List<MovieReviewEntry>>(emptyList()) }
    val recordsPageDataCache = remember { RecordsPageDataCache() }
    val recordsPageData by recordsPageDataCache.data
    val recordsPageDataLoaded by recordsPageDataCache.loaded
    val movieReviewUiState = rememberMovieReviewUiState()
    var movieReviewScreen by movieReviewUiState.screen
    var movieReviewVideoId by movieReviewUiState.videoId
    var movieReviewDisplayTitle by rememberSaveable { mutableStateOf("") }
    var movieReviewStandaloneId by movieReviewUiState.standaloneId
    var selectedMovieReviewId by movieReviewUiState.selectedReviewId
    var editingMovieReviewId by movieReviewUiState.editingReviewId
    var movieReviewEditorSession by movieReviewUiState.editorSession
    var movieReviewEditorReturnToList by movieReviewUiState.editorReturnToList
    var movieReviewDraftTitle by movieReviewUiState.draftTitle
    var movieReviewDraftContent by movieReviewUiState.draftContent
    var weeklyWatchTimeMs by remember { mutableLongStateOf(0L) }
    var diagnosticsEnabled by remember { mutableStateOf(FrameDiagnosticLogger.isEnabled()) }
    var detailedDiagnosticsEnabled by remember { mutableStateOf(FrameDiagnosticLogger.isDetailedEnabled()) }
    LaunchedEffect(detailedDiagnosticsEnabled) {
        if (detailedDiagnosticsEnabled) {
            delay(60L * 60L * 1000L)
            detailedDiagnosticsEnabled = false
            FrameDiagnosticLogger.setDetailedEnabled(context, false)
        }
    }
    val libraryUiState = rememberLibraryUiState(listOf("我的最爱", "全部分类"))
    var libraryMultiSelectMode by libraryUiState.multiSelectMode
    val librarySelectedVideoIds = libraryUiState.selectedVideoIds
    var categoryEditMode by libraryUiState.categoryEditMode
    var editingCategoryName by libraryUiState.editingCategoryName
    var editingCategoryDraft by libraryUiState.editingCategoryDraft
    var pendingCategoryDelete by libraryUiState.pendingCategoryDelete
    var categories by libraryUiState.categories
    var status by libraryUiState.status
    var category by libraryUiState.category
    var compact by libraryUiState.compact
    var sort by libraryUiState.sort
    var sortDirection by libraryUiState.sortDirection
    LaunchedEffect(repository) {
        // Load videos and their folder provenance as one reusable startup snapshot.
        // Page changes must never trigger another database read for this data.
        val startup = libraryRefreshCoordinator.loadStartupSnapshot(repository)
        videos = startup.videos
        libraryFolderSources = startup.folderSources
        manualSeriesGroups = startup.manualGroups
        seriesTitleOverrides = startup.seriesTitleOverrides
        libraryVideosLoaded = true
        libraryFolderSourcesLoaded = true
        FrameDiagnosticLogger.event(
            "library_startup",
            "snapshot_published",
            mapOf(
                "video_count" to startup.videos.size.toString(),
                "folder_source_count" to startup.folderSources.size.toString()
            )
        )
        val storedCategories = startup.categories
        weeklyWatchTimeMs = startup.weeklyWatchTimeMs
        val orderedCategories = listOf("我的最爱") +
            storedCategories.filterNot { it == "全部" || it == "全部分类" || it == "我的最爱" }.distinct() +
            "全部分类"
        categories = orderedCategories
        if (orderedCategories != storedCategories) {
            withContext(Dispatchers.IO) { repository.saveCategories(orderedCategories) }
        }
    }
    // Prepare records in the background after the shared startup library snapshot,
    // rather than waiting until the user opens the Records page.
    LaunchedEffect(libraryVideosLoaded) {
        if (!libraryVideosLoaded || recordsDataLoaded || recordsDataLoading) return@LaunchedEffect
        recordsDataLoading = true
        recordsDataLoadError = false
        val requestGeneration = ++recordsDataRequestGeneration
        // Launch in the composition-owned scope rather than this page-keyed effect.
        // Leaving Records while the first snapshot is loading must not cancel it.
        scope.launch {
            try {
                val snapshot = libraryRefreshCoordinator.loadRecords(repository)
                if (requestGeneration != recordsDataRequestGeneration) return@launch
                recordFolderSources = snapshot.folderSources
                manualSeriesGroups = snapshot.manualGroups
                recordVideos = snapshot.videos
                reviewEntries = snapshot.reviews
                movieReviewEntries = snapshot.movieReviews
                recordsDataLoaded = true

                // Cover migration belongs to the records workflow, not application startup.
                val migratedReviews = withContext(Dispatchers.IO) {
                    repository.migrateLegacyMovieReviewCoverSnapshots()
                }
                if (migratedReviews.isNotEmpty() && requestGeneration == recordsDataRequestGeneration) {
                    val migratedById = migratedReviews.associateBy { it.id }
                    movieReviewEntries = movieReviewEntries.map { migratedById[it.id] ?: it }
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (requestGeneration == recordsDataRequestGeneration) {
                    Log.e("FrameRecords", "Unable to load records page snapshot", error)
                    recordsDataLoadError = true
                }
            } finally {
                if (requestGeneration == recordsDataRequestGeneration) {
                    recordsDataLoading = false
                }
            }
        }
    }
    LaunchedEffect(page) {
        if (page != MainPage.LIBRARY) librarySelectedVideoIds.value = emptySet()
    }
    LaunchedEffect(editingCategoryName) {
        if (editingCategoryName != null) categoryRenameFocusRequester.requestFocus()
    }
    var showFab by remember { mutableStateOf(false) }
    val fabRotation by animateFloatAsState(
        if (showFab) 45f else 0f,
        tween(300, easing = androidx.compose.animation.core.CubicBezierEasing(.4f, 0f, .2f, 1f)),
        label = "fab-rotation"
    )
    val showScrollToTop by remember(homeListState, libraryListState, recentListState, recordsListState, page) {
        derivedStateOf {
            when (page) {
                MainPage.HOME ->
                    homeListState.firstVisibleItemIndex > 0 || homeListState.firstVisibleItemScrollOffset > 20
                MainPage.LIBRARY ->
                    libraryListState.firstVisibleItemIndex > 0 || libraryListState.firstVisibleItemScrollOffset > 20
                MainPage.RECENT ->
                    recentListState.firstVisibleItemIndex > 0 || recentListState.firstVisibleItemScrollOffset > 20
                MainPage.RECORDS ->
                    recordsListState.firstVisibleItemIndex > 0 || recordsListState.firstVisibleItemScrollOffset > 20
            }
        }
    }
    val scrollTopButtonProgress by animateFloatAsState(
        if (showScrollToTop) 1f else 0f,
        tween(300, easing = androidx.compose.animation.core.CubicBezierEasing(.4f, 0f, .2f, 1f)),
        label = "scroll-top-progress"
    )
    val scrollTopButtonLift by animateDpAsState(
        if (showFab) 120.dp else 0.dp,
        tween(300, easing = androidx.compose.animation.core.CubicBezierEasing(.4f, 0f, .2f, 1f)),
        label = "scroll-top-lift"
    )
    var search by remember { mutableStateOf("") }
    val searchFocusRequester = remember { FocusRequester() }
    val recordSearchFocusRequester = remember { FocusRequester() }
    val searchKeyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val recordPageUiState = rememberRecordPageUiState()
    var recordSearch by recordPageUiState.search
    val recordSearchWorkIdentities = remember(recordVideos, recordFolderSources, manualSeriesGroups) {
        recordWorkIdentities(recordVideos, recordFolderSources, manualSeriesGroups)
    }
    val recordSearchIdentityKeys = remember(recordSearchWorkIdentities) {
        recordSearchWorkIdentities.mapValues { it.value.key }
    }
    val recordSearchDisplayTitles = remember(recordSearchWorkIdentities, seriesTitleOverrides) {
        recordSearchWorkIdentities.mapValues { (id, identity) ->
            seriesTitleOverrides[identity.key]?.takeIf { it.isNotBlank() } ?: identity.title
        }
    }
    var reviewVideoSearch by recordPageUiState.reviewVideoSearch
    var targetReviewId by recordPageUiState.targetReviewId
    var targetRecordVideoId by recordPageUiState.targetVideoId
    var recordSortMode by recordPageUiState.sortMode
    var recordSortDirection by recordPageUiState.sortDirection
    LaunchedEffect(
        recordsDataLoaded,
        System.identityHashCode(recordVideos),
        hiddenRecordCardVideoIds,
        hiddenStandaloneReviewIds,
        System.identityHashCode(reviewEntries),
        System.identityHashCode(movieReviewEntries),
        recordFolderSources,
        manualSeriesGroups,
        recordSortMode,
        recordSortDirection
    ) {
        if (!recordsDataLoaded) return@LaunchedEffect
        recordsPageDataCache.update(
            videos = recordVideos,
            hiddenVideoIds = hiddenRecordCardVideoIds,
            hiddenStandaloneReviewIds = hiddenStandaloneReviewIds,
            reviews = reviewEntries,
            movieReviews = movieReviewEntries,
            sortMode = recordSortMode,
            sortDirection = recordSortDirection,
            folderSources = recordFolderSources,
            manualGroups = manualSeriesGroups
        )
    }
    var editName by remember { mutableStateOf("") }
    val recordEditorUiState = rememberRecordEditorUiState()
    var editReview by recordEditorUiState.content
    var editRating by recordEditorUiState.rating
    var editReviewTitle by recordEditorUiState.title
    var editReviewCoverUri by recordEditorUiState.coverUri
    var editReviewCoverPath by recordEditorUiState.coverPath
    var editReviewId by recordEditorUiState.reviewId
    var editReviewVideoId by recordEditorUiState.videoId
    var editStandaloneGroupId by recordEditorUiState.standaloneGroupId
    var editSeriesKey by recordEditorUiState.seriesKey
    var showReviewVideoActions by recordEditorUiState.showVideoActions
    var allowReviewRating by recordEditorUiState.allowRating
    var newCategoryName by remember { mutableStateOf("") }
    val videoById = remember(videos) { videos.associateBy { it.id } }
    val recordVideoById = remember(recordVideos) { recordVideos.associateBy { it.id } }
    val libraryEpisodeSortCache = remember { LibraryEpisodeSortCache() }
    val sortedLibraryState by produceState(
        initialValue = videos to false,
        videos,
        sort,
        sortDirection
    ) {
        // Playback refreshes replace VideoItem instances even when none of the
        // fields used for ordering changed. Reuse the cached ID order in that case.
        val sortStartedAt = SystemClock.elapsedRealtime()
        val sortedVideos = withContext(Dispatchers.Default) {
            libraryEpisodeSortCache.sort(videos, sort, sortDirection)
        }
        value = sortedVideos to true
        FrameDiagnosticLogger.event(
            "library_ui",
            "sort_complete",
            mapOf(
                "duration_ms" to (SystemClock.elapsedRealtime() - sortStartedAt).toString(),
                "video_count" to videos.size.toString()
            ),
            detailedOnly = true
        )
    }
    val sortedLibraryVideos = sortedLibraryState.first
    val librarySortReady = sortedLibraryState.second
    val librarySeriesProjection = rememberLibrarySeriesProjection(
        videos = sortedLibraryVideos,
        folderSources = libraryFolderSources,
        enabled = libraryVideosLoaded && libraryFolderSourcesLoaded && librarySortReady,
        manualGroups = manualSeriesGroups,
        titleOverrides = seriesTitleOverrides
    )
    val seriesTitleByVideoId = librarySeriesProjection.titleByVideoId
    val seriesItemsForSearch = librarySeriesProjection.seriesItems
    var allowBackground by remember { mutableStateOf(true) }
    var keepAwake by remember { mutableStateOf(true) }
    val preferences = remember { context.getSharedPreferences("frame_preferences", android.content.Context.MODE_PRIVATE) }
    LaunchedEffect(Unit) {
        allowBackground = preferences.getBoolean("allow_background", true)
        keepAwake = preferences.getBoolean("keep_awake", true)
        onBackgroundPlaybackChanged(allowBackground)
        onKeepAwake(keepAwake)
    }
    var playing by remember { mutableStateOf<VideoItem?>(null) }
    val playerVisibility = remember { MutableTransitionState(false) }
    var playerClosing by remember { mutableStateOf(false) }
    var playerBackgroundFading by remember { mutableStateOf(false) }
    val playerBackgroundAlpha by animateFloatAsState(
        targetValue = if (playerBackgroundFading) 0f else 1f,
        animationSpec = tween(220, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        label = "player-background-exit"
    )
    LaunchedEffect(playerClosing) {
        if (playerClosing) {
            delay(300)
            if (playerClosing) {
                playerBackgroundFading = true
                delay(220)
                if (playerClosing) playerVisibility.targetState = false
            }
        }
    }
    var isLandscape by remember { mutableStateOf(false) }
    var speedIndex by remember { mutableIntStateOf(0) }
    val speeds = listOf(1f, 1.25f, 1.5f, 2f, .75f)
    var controlsVisible by remember { mutableStateOf(true) }
    var locked by remember { mutableStateOf(false) }
    LaunchedEffect(playing, controlsVisible, locked) {
        onSystemBarsVisible(playing == null || (controlsVisible && !locked))
    }
    var showClearDataDialog by remember { mutableStateOf(false) }
    var clearCacheConfirmation by remember { mutableStateOf(false) }
    var showImportDataDialog by remember { mutableStateOf(false) }
    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }
    val sheetProgress by animateFloatAsState(
        targetValue = if (sheet == SheetType.NONE) 0f else 1f,
        animationSpec = tween(if (sheet == SheetType.NONE) 240 else 340, easing = if (sheet == SheetType.NONE) androidx.compose.animation.core.CubicBezierEasing(.4f, 0f, 1f, 1f) else androidx.compose.animation.core.CubicBezierEasing(.34f, 1.56f, .64f, 1f)),
        label = "sheet-background-progress"
    )
    val clearDialogProgress by animateFloatAsState(
        targetValue = if (showClearDataDialog) 1f else 0f,
        animationSpec = tween(if (showClearDataDialog) 300 else 240, easing = androidx.compose.animation.core.CubicBezierEasing(.2f, 0f, .2f, 1f)),
        label = "clear-data-backdrop-progress"
    )
    val importDialogProgress by animateFloatAsState(
        targetValue = if (showImportDataDialog) 1f else 0f,
        animationSpec = tween(if (showImportDataDialog) 300 else 240, easing = androidx.compose.animation.core.CubicBezierEasing(.2f, 0f, .2f, 1f)),
        label = "import-data-backdrop-progress"
    )
    val movieReviewTransition = updateTransition(
        targetState = movieReviewScreen,
        label = "movie-review-page"
    )
    val movieReviewNavigationExitOffset = -LocalConfiguration.current.screenWidthDp.dp / 12f
    val movieReviewNavigationOffset by movieReviewTransition.animateDp(
        transitionSpec = { tween(if (targetState != null) 260 else 300) },
        label = "movie-review-navigation-follow"
    ) { reviewScreen ->
        if (reviewScreen != null) movieReviewNavigationExitOffset else 0.dp
    }
    val movieReviewNavigationAlpha by movieReviewTransition.animateFloat(
        transitionSpec = { tween(if (targetState != null) 260 else 300) },
        label = "movie-review-navigation-alpha"
    ) { reviewScreen ->
        if (reviewScreen != null) 0f else 1f
    }
    val showMovieReviewNavigation =
        movieReviewTransition.currentState == null || movieReviewTransition.targetState == null
    val contextMenuProgress by animateFloatAsState(
        if (contextMenuOpen) 1f else 0f,
        tween(if (contextMenuOpen) 200 else 280, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        label = "library-context-backdrop"
    )
    val contextMenuReturnProgress by animateFloatAsState(
        targetValue = if (contextMenuVideo != null && !contextMenuOpen) 1f else 0f,
        animationSpec = tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        label = "library-context-card-return"
    )
    val contextMenuBackdropProgress by animateFloatAsState(
        if (contextMenuOpen) 1f else 0f,
        tween(
            if (contextMenuOpen) 200 else 240,
            easing = if (contextMenuOpen) androidx.compose.animation.core.FastOutSlowInEasing
            else androidx.compose.animation.core.CubicBezierEasing(.4f, 0f, 1f, 1f)
        ),
        label = "library-context-backdrop-blur"
    )
    val categoryDrawerProgress by animateFloatAsState(
        targetValue = if (showCategoryDrawer) 1f else 0f,
        animationSpec = tween(if (showCategoryDrawer) 300 else 220, easing = if (showCategoryDrawer) androidx.compose.animation.core.FastOutSlowInEasing else androidx.compose.animation.core.FastOutLinearInEasing),
        label = "category-drawer-backdrop-progress"
    )
    val seriesDrawerProgress by animateFloatAsState(
        targetValue = if (selectedLibrarySeries != null) 1f else 0f,
        animationSpec = tween(if (selectedLibrarySeries != null) 300 else 220, easing = if (selectedLibrarySeries != null) androidx.compose.animation.core.FastOutSlowInEasing else androidx.compose.animation.core.FastOutLinearInEasing),
        label = "series-drawer-backdrop-progress"
    )
    SideEffect { onCategoryDrawerOverlay(maxOf(categoryDrawerProgress, seriesDrawerProgress)) }
    LaunchedEffect(contextMenuOpen) {
        if (!contextMenuOpen && contextMenuVideo != null) {
            // Fade the backdrop while the crisp floating card returns to its original position.
            delay(260)
            contextMenuVideo = null
            contextMenuStandaloneEntry = null
            contextMenuGroupVideos = emptyList()
            contextMenuFromRecords = false
            contextMenuFromSearchResults = false
            contextMenuFromSeriesDrawer = false
            contextMenuFromSeriesCard = false
            contextMenuSeries = null
            contextMenuBounds = null
            contextMenuStartBounds = null
            contextMenuViewportBounds = null
            contextMenuStickyHeaderBounds = null
            contextMenuNavigationBounds = null
            contextMenuFabBounds = null
        }
    }
    LaunchedEffect(sheet) {
        if (sheet != SheetType.NONE && !contextMenuOpen && contextMenuVideo != null) {
            // A sheet opened from the context menu replaces its floating card immediately.
            contextMenuVideo = null
            contextMenuStandaloneEntry = null
            contextMenuGroupVideos = emptyList()
            contextMenuFromRecords = false
            contextMenuFromSeriesDrawer = false
            contextMenuFromSeriesCard = false
            contextMenuSeries = null
            contextMenuBounds = null
            contextMenuStartBounds = null
            contextMenuViewportBounds = null
            contextMenuStickyHeaderBounds = null
            contextMenuNavigationBounds = null
            contextMenuFabBounds = null
        }
    }
    LaunchedEffect(sheet, sheetProgress) {
        if (sheet == SheetType.NONE && sheetProgress <= 0f) {
            sheetFromSeriesDrawer = false
            pendingMoveVideoIds = emptyList()
        }
    }
    val backdropBlur = maxOf(5.dp * maxOf(sheetProgress, clearDialogProgress, importDialogProgress, categoryDrawerProgress, seriesDrawerProgress), 5.dp * contextMenuBackdropProgress)
    var displayedSheet by remember { mutableStateOf(SheetType.NONE) }
    LaunchedEffect(sheet) {
        if (sheet == SheetType.SEARCH) {
            // Key this effect to every SEARCH opening, not displayedSheet:
            // displayedSheet intentionally retains the last visible sheet after close.
            withFrameNanos { }
            searchFocusRequester.requestFocus()
            searchKeyboardController?.show()
        }
    }
    LaunchedEffect(sheet) {
        if (sheet == SheetType.RECORD_SEARCH) {
            withFrameNanos { }
            recordSearchFocusRequester.requestFocus()
            searchKeyboardController?.show()
        }
    }

    fun applyFolderSourceUpdates(
        videoIds: Collection<Long>,
        loadedSources: Map<Long, VideoFolderSource>
    ) {
        val ids = videoIds.toSet()
        if (ids.isEmpty()) return
        libraryFolderSources = (libraryFolderSources - ids) + loadedSources.filterKeys { it in ids }
        if (recordsDataLoaded) {
            recordFolderSources = (recordFolderSources - ids) + loadedSources.filterKeys { it in ids }
        }
    }

    suspend fun updateFolderSources(videoIds: Collection<Long>) {
        val ids = videoIds.distinct()
        if (ids.isEmpty()) return
        val loadedSources = withContext(Dispatchers.IO) {
            repository.withConsistentRead {
                repository.folderSources(ids).associate { it.videoId to it.source }
            }
        }
        applyFolderSourceUpdates(ids, loadedSources)
    }

    fun refreshVideo(videoId: Long, refreshWatchTime: Boolean = false) {
        scope.launch {
            val (latestVideo, latestSource, latestWeeklyWatchTimeMs) = withContext(Dispatchers.IO) {
                repository.withConsistentRead {
                    Triple(
                        repository.videoById(videoId),
                        repository.videoFolderSource(videoId),
                        if (refreshWatchTime) repository.weeklyWatchTimeMs() else null
                    )
                }
            }
            applyFolderSourceUpdates(
                listOf(videoId),
                latestSource?.let { mapOf(videoId to it) }.orEmpty()
            )
            if (latestVideo == null) {
                videos = videos.filterNot { it.id == videoId }
                if (recordsDataLoaded) {
                    recordVideos = recordVideos.filterNot { it.id == videoId }
                }
            } else {
                videos = if (latestVideo.isInLibrary == false) {
                    videos.filterNot { it.id == videoId }
                } else if (videos.any { it.id == videoId }) {
                    videos.map { if (it.id == videoId) latestVideo else it }
                } else {
                    videos + latestVideo
                }
                if (recordsDataLoaded) {
                    recordVideos = if (recordVideos.any { it.id == videoId }) {
                        recordVideos.map { if (it.id == videoId) latestVideo else it }
                    } else {
                        recordVideos + latestVideo
                    }
                }
            }
            latestWeeklyWatchTimeMs?.let { weeklyWatchTimeMs = it }
        }
    }

    fun applyCachedVideoUpdates(updatedVideos: Collection<VideoItem>) {
        if (updatedVideos.isEmpty()) return
        val updatesById = updatedVideos.associateBy { it.id }
        val existingLibraryIds = videos.mapTo(mutableSetOf()) { it.id }
        videos = videos.mapNotNull { current ->
            (updatesById[current.id] ?: current).takeIf { it.isInLibrary != false }
        } + updatedVideos.filter {
            it.isInLibrary != false && it.id !in existingLibraryIds
        }
        if (recordsDataLoaded) {
            recordVideos = recordVideos.map { updatesById[it.id] ?: it }
        }
        selectedLibrarySeries?.let { currentSeries ->
            if (currentSeries.allVideos.any { it.id in updatesById }) {
                selectedLibrarySeries = currentSeries.copy(
                    videos = currentSeries.videos.mapNotNull { current ->
                        (updatesById[current.id] ?: current).takeIf { it.isInLibrary != false }
                    },
                    allVideos = currentSeries.allVideos.mapNotNull { current ->
                        (updatesById[current.id] ?: current).takeIf { it.isInLibrary != false }
                    }
                )
            }
        }
    }

    fun refreshVideos(videoIds: List<Long>) {
        if (videoIds.isEmpty()) return
        val ids = videoIds.distinct()
        scope.launch {
            val (updated, loadedSources) = withContext(Dispatchers.IO) {
                repository.withConsistentRead {
                    repository.videosByIds(ids) to repository.folderSources(ids)
                        .associate { it.videoId to it.source }
                }
            }
            applyCachedVideoUpdates(updated)
            applyFolderSourceUpdates(ids, loadedSources)
        }
    }

    fun refreshReview(reviewId: Long) {
        scope.launch {
            val latestReview = withContext(Dispatchers.IO) { repository.reviewById(reviewId) } ?: return@launch
            reviewEntries = (reviewEntries.filterNot { it.id == reviewId } + latestReview)
                .sortedWith(compareByDescending<ReviewEntry> { it.createdAt }.thenByDescending { it.id })
        }
    }

    fun refreshMovieReview(reviewId: Long) {
        scope.launch {
            val latestReview = withContext(Dispatchers.IO) { repository.movieReviewById(reviewId) } ?: return@launch
            movieReviewEntries = (movieReviewEntries.filterNot { it.id == reviewId } + latestReview)
                .sortedWith(compareByDescending<MovieReviewEntry> { it.createdAt }.thenByDescending { it.id })
        }
    }

    fun updateMovieReviewRatingState(videoId: Long, rating: Float) {
        val normalizedRating = rating.coerceIn(0f, 5f)
        movieReviewEntries = movieReviewEntries.map { entry ->
            if (entry.videoId == videoId && entry.standaloneReviewId == null) {
                entry.copy(rating = normalizedRating)
            } else {
                entry
            }
        }
    }

    fun refreshWeeklyWatchTime() {
        scope.launch {
            weeklyWatchTimeMs = withContext(Dispatchers.IO) { repository.weeklyWatchTimeMs() }
        }
    }

    fun refresh() {
        scope.launch {
            val includeRecords = recordsDataLoaded || recordsDataLoading || page == MainPage.RECORDS
            val recordsRequestGeneration = if (includeRecords) ++recordsDataRequestGeneration else null
            val snapshot = try {
                libraryRefreshCoordinator.refresh(
                    repository,
                    includeRecords = includeRecords
                )
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (recordsRequestGeneration == recordsDataRequestGeneration) {
                    recordsDataLoading = false
                    recordsDataLoadError = true
                }
                Log.e("Frame", "Unable to refresh page snapshots", error)
                return@launch
            } ?: return@launch
            val storedCategories = snapshot.library.categories
            videos = snapshot.library.videos
            libraryFolderSources = snapshot.library.folderSources
            manualSeriesGroups = snapshot.library.manualGroups
            seriesTitleOverrides = snapshot.library.seriesTitleOverrides
            libraryFolderSourcesLoaded = true
            weeklyWatchTimeMs = snapshot.library.weeklyWatchTimeMs
            val orderedCategories = listOf("我的最爱") +
                storedCategories.filterNot { it == "全部" || it == "全部分类" || it == "我的最爱" }.distinct() +
                "全部分类"
            categories = orderedCategories
            if (orderedCategories != storedCategories) {
                withContext(Dispatchers.IO) { repository.saveCategories(orderedCategories) }
            }
            snapshot.records?.let { records ->
                if (recordsRequestGeneration == recordsDataRequestGeneration) {
                    recordFolderSources = records.folderSources
                    manualSeriesGroups = records.manualGroups
                    recordVideos = records.videos
                    reviewEntries = records.reviews
                    movieReviewEntries = records.movieReviews
                    recordsDataLoaded = true
                    recordsDataLoading = false
                    recordsDataLoadError = false
                }
            }
        }
    }
    fun restoreRecordCard(videoId: Long) {
        recordMutationCoordinator.restoreVideoRecordCard(videoId, recordCardVisibilityState)
    }
    fun restoreRecordWorkCard(video: VideoItem) {
        scope.launch {
            val restoreStartedAt = SystemClock.elapsedRealtime()
            FrameDiagnosticLogger.event(
                "record_card_restore",
                "begin",
                mapOf("video_id" to video.id.toString(), "records_loaded" to recordsDataLoaded.toString())
            )
            val candidatesStartedAt = SystemClock.elapsedRealtime()
            val candidates = if (recordsDataLoaded) {
                recordVideos
            } else {
                withContext(Dispatchers.IO) { repository.videosWithRecords() }
            }
            FrameDiagnosticLogger.event(
                "record_card_restore",
                "candidates_loaded",
                mapOf(
                    "count" to candidates.size.toString(),
                    "duration_ms" to (SystemClock.elapsedRealtime() - candidatesStartedAt).toString()
                )
            )
            val sourcesStartedAt = SystemClock.elapsedRealtime()
            val folderSources = if (recordsDataLoaded) recordFolderSources else {
                withContext(Dispatchers.IO) {
                    repository.folderSources(candidates.map { it.id }).associate { it.videoId to it.source }
                }
            }
            val identityStartedAt = SystemClock.elapsedRealtime()
            val manualGroups = manualSeriesGroups
            val workVideoIds = withContext(Dispatchers.Default) {
                recordWorkVideoIds(video, candidates, folderSources, manualGroups)
            }
            FrameDiagnosticLogger.event(
                "record_card_restore",
                "identity_resolved",
                mapOf(
                    "folder_source_count" to folderSources.size.toString(),
                    "candidate_count" to candidates.size.toString(),
                    "work_video_count" to workVideoIds.distinct().size.toString(),
                    "source_and_grouping_duration_ms" to (SystemClock.elapsedRealtime() - sourcesStartedAt).toString(),
                    "identity_duration_ms" to (SystemClock.elapsedRealtime() - identityStartedAt).toString()
                )
            )
            recordMutationCoordinator.restoreVideoRecordCards(workVideoIds, recordCardVisibilityState)
            FrameDiagnosticLogger.event(
                "record_card_restore",
                "complete",
                mapOf("total_duration_ms" to (SystemClock.elapsedRealtime() - restoreStartedAt).toString())
            )
        }
    }
    LaunchedEffect(playerVisibility.currentState, playerVisibility.targetState) {
        if (!playerVisibility.currentState && !playerVisibility.targetState && playing != null) {
            playing?.id?.let { refreshVideo(it, refreshWatchTime = true) }
            playing = null
            playerClosing = false
        }
    }
    fun openMovieReviewList(video: VideoItem, displayTitle: String = video.name) {
        showFab = false
        movieReviewDisplayTitle = displayTitle
        val existing = movieReviewEntries
            .filter { it.videoId == video.id }
            .maxWithOrNull(compareBy<MovieReviewEntry> { it.createdAt }.thenBy { it.id })
        movieReviewUiState.openVideoReview(video.id, existing)
    }
    fun openStandaloneMovieReview(root: ReviewEntry) {
        showFab = false
        val existing = movieReviewEntries.firstOrNull { it.standaloneReviewId == root.id }
        movieReviewUiState.openStandaloneReview(root, existing)
    }
    fun openMovieReviewEditor(entry: MovieReviewEntry? = null) {
        movieReviewUiState.openEditor(entry)
    }
    fun saveMovieReview(title: String, content: String, scoreJson: String?): Boolean {
        val isNewVideoReview = movieReviewStandaloneId == null && selectedMovieReviewId == null
        val videoId = movieReviewVideoId
        val savedReviewId = movieReviewUiState.save(repository, reviewEntries, recordVideos, movieReviewEntries, content, scoreJson) ?: return false
        if (isNewVideoReview) videoId?.let(::restoreRecordCard)
        refreshMovieReview(savedReviewId)
        return true
    }
    fun closeMovieReviewPages() {
        movieReviewUiState.close()
    }
    fun startNewReview(video: VideoItem? = null, showVideoActions: Boolean = true, allowRating: Boolean = true) {
        sheetFromSeriesDrawer = contextMenuFromSeriesDrawer
        recordEditorUiState.startNew(video, showVideoActions, allowRating)
        selected = video
        parentSheet = SheetType.NONE
        sheet = SheetType.NOTE
    }
    fun openReviewEditor(entry: ReviewEntry) {
        recordEditorUiState.edit(entry)
        selected = videos.firstOrNull { it.id == entry.videoId }
        parentSheet = SheetType.NONE
        sheet = SheetType.NOTE
    }
    fun startNewSeriesReview(series: LibraryDisplayItem.Series) {
        val existing = reviewEntries.firstOrNull { it.seriesKey == series.identityKey && it.videoId == null && it.standaloneGroupId == null }
        if (existing != null) {
            openReviewEditor(existing)
        } else {
            startNewReview(null, showVideoActions = false, allowRating = false)
            editReviewTitle = series.title
            editSeriesKey = series.identityKey
        }
    }
    fun startStandaloneChildReview(groupId: Long) {
        val parent = reviewEntries.firstOrNull { it.id == groupId && it.videoId == null && it.standaloneGroupId == null } ?: return
        recordEditorUiState.startStandaloneChild(parent)
        selected = null
        parentSheet = SheetType.NONE
        sheet = SheetType.NOTE
    }
    fun openSeriesDetails(
        series: LibraryDisplayItem.Series,
        navigationVideos: List<VideoItem>? = null,
        navigationSeriesByRepresentativeId: Map<Long, LibraryDisplayItem.Series> = emptyMap()
    ) {
        val representative = series.videos.firstOrNull() ?: return
        sheetFromSeriesDrawer = contextMenuFromSeriesDrawer
        videoDetailsStandaloneReviewId = null
        videoDetailsSeriesKey = series.identityKey
        videoDetailsSeriesTitle = series.title
        val contextNavigationItems = contextMenuDetailNavigationItems
        val resolvedNavigationVideos = navigationVideos?.takeIf { it.isNotEmpty() }
            ?: contextNavigationItems.mapNotNull { item ->
                when (item) {
                    is LibraryDisplayItem.Single -> item.video
                    is LibraryDisplayItem.Series -> item.videos.firstOrNull()
                }
            }.takeIf { it.isNotEmpty() }
        val contextSeriesByRepresentativeId = contextNavigationItems.mapNotNull { item ->
            (item as? LibraryDisplayItem.Series)?.let { navigationSeries ->
                navigationSeries.videos.firstOrNull()?.let { it.id to navigationSeries }
            }
        }.toMap()
        videoDetailsGroupVideos = resolvedNavigationVideos ?: listOf(representative)
        videoDetailsSeriesByRepresentativeId =
            navigationSeriesByRepresentativeId + contextSeriesByRepresentativeId + (representative.id to series)
        videoDetailsTarget = representative
        videoDetailsSwipeSettling = false
        scope.launch { videoDetailsSwipeOffset.snapTo(0f) }
        contextMenuGroupVideos = emptyList()
        contextMenuDetailNavigationItems = emptyList()
        videoDetailsSeriesDetailsJson = null
        videoDetailsDraft = VideoDetailsDraft()
        scope.launch {
            val memberIds = series.allVideos.mapTo(mutableSetOf()) { it.id }
            val seriesKeys = (videoDetailsSeriesByRepresentativeId.values.map { it.identityKey } + series.identityKey)
                .distinct()
            val loadedDetails = withContext(Dispatchers.IO) {
                repository.clearVideoDetails(memberIds)
                seriesKeys.associateWith { key -> repository.seriesDetails(key) }
            }
            // Remove only the legacy detail fields; preserve all other video data.
            videos = videos.map { item ->
                if (item.id in memberIds) item.copy(detailsJson = null) else item
            }
            if (recordsDataLoaded) {
                recordVideos = recordVideos.map { item ->
                    if (item.id in memberIds) item.copy(detailsJson = null) else item
                }
            }
            videoDetailsSeriesDetailsByIdentityKey = loadedDetails
            if (videoDetailsSeriesKey == series.identityKey) {
                val savedDetails = loadedDetails[series.identityKey]
                videoDetailsSeriesDetailsJson = savedDetails
                videoDetailsDraft = VideoDetailsDraft.fromJson(savedDetails)
            }
        }
        videoDetailsTagInput = ""
        videoDetailsEditing = false
        selected = representative
        contextMenuOpen = false
        contextMenuVideo = null
        contextMenuStandaloneEntry = null
        contextMenuFromRecords = false
        contextMenuFromSearchResults = false
        contextMenuBounds = null
        contextMenuStartBounds = null
        contextMenuViewportBounds = null
        contextMenuStickyHeaderBounds = null
        contextMenuNavigationBounds = null
        contextMenuFabBounds = null
        sheet = SheetType.VIDEO_DETAILS
    }
    fun openVideoDetails(
        video: VideoItem,
        groupVideos: List<VideoItem>,
        navigationItems: List<LibraryDisplayItem>? = null
    ) {
        videoDetailsSeriesKey = null
        videoDetailsSeriesTitle = null
        videoDetailsSeriesDetailsJson = null
        sheetFromSeriesDrawer = contextMenuFromSeriesDrawer
        videoDetailsStandaloneReviewId = null
        val navigationVideos = navigationItems?.mapNotNull { item ->
            when (item) {
                is LibraryDisplayItem.Single -> item.video
                is LibraryDisplayItem.Series -> item.videos.firstOrNull()
            }
        }?.takeIf { it.isNotEmpty() }
        videoDetailsSeriesByRepresentativeId = navigationItems.orEmpty().mapNotNull { item ->
            (item as? LibraryDisplayItem.Series)?.let { series ->
                series.videos.firstOrNull()?.let { representative -> representative.id to series }
            }
        }.toMap()
        videoDetailsGroupVideos = (navigationVideos ?: groupVideos.ifEmpty { listOf(video) })
            .let { group -> if (group.any { it.id == video.id }) group else group + video }
        videoDetailsTarget = video
        videoDetailsSwipeSettling = false
        scope.launch { videoDetailsSwipeOffset.snapTo(0f) }
        contextMenuGroupVideos = emptyList()
        contextMenuDetailNavigationItems = emptyList()
        videoDetailsDraft = VideoDetailsDraft.fromJson(video.detailsJson)
        videoDetailsTagInput = ""
        videoDetailsEditing = false
        selected = video
        contextMenuOpen = false
        contextMenuVideo = null
        contextMenuStandaloneEntry = null
        contextMenuFromRecords = false
        contextMenuFromSearchResults = false
        contextMenuBounds = null
        contextMenuStartBounds = null
        contextMenuViewportBounds = null
        contextMenuStickyHeaderBounds = null
        contextMenuNavigationBounds = null
        contextMenuFabBounds = null
        sheet = SheetType.VIDEO_DETAILS
    }
    fun openStandaloneRecordDetails(entry: ReviewEntry) {
        val detailVideo = VideoItem(
            id = entry.id,
            uri = "",
            name = entry.title.ifBlank { "未命名" },
            size = "",
            date = "",
            addedAt = entry.createdAt,
            rating = entry.rating,
            thumbPath = entry.coverPath,
            detailsJson = entry.detailsJson
        )
        videoDetailsStandaloneReviewId = entry.id
        videoDetailsSeriesKey = null
        videoDetailsSeriesTitle = null
        videoDetailsSeriesDetailsJson = null
        videoDetailsSeriesByRepresentativeId = emptyMap()
        videoDetailsGroupVideos = listOf(detailVideo)
        videoDetailsTarget = detailVideo
        videoDetailsSwipeSettling = false
        scope.launch { videoDetailsSwipeOffset.snapTo(0f) }
        videoDetailsDraft = VideoDetailsDraft.fromJson(entry.detailsJson)
        videoDetailsTagInput = ""
        videoDetailsEditing = false
        selected = detailVideo
        contextMenuOpen = false
        contextMenuVideo = null
        contextMenuStandaloneEntry = null
        contextMenuFromRecords = false
        contextMenuBounds = null
        contextMenuStartBounds = null
        contextMenuViewportBounds = null
        contextMenuStickyHeaderBounds = null
        contextMenuNavigationBounds = null
        contextMenuFabBounds = null
        sheet = SheetType.VIDEO_DETAILS
    }

    fun notify(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }
    fun playVideo(item: VideoItem) {
        if (item.fileDeleted) { notify("原视频已删除，无法播放"); return }
        showFab = false
        speedIndex = 0
        controlsVisible = true
        locked = false
        playing = item
        playerClosing = false
        playerBackgroundFading = false
        playerVisibility.targetState = true
        onPlay(item, seriesTitleByVideoId[item.id])
    }
    fun playVideoAt(item: VideoItem, positionMs: Long) {
        if (item.fileDeleted) { notify("原视频已删除，无法跳转"); return }
        showFab = false
        speedIndex = 0
        controlsVisible = true
        locked = false
        playing = item
        playerClosing = false
        playerBackgroundFading = false
        playerVisibility.targetState = true
        onPlayAt(item, positionMs, seriesTitleByVideoId[item.id])
    }
    fun closePlayer(completed: Boolean = player.playbackState == Player.STATE_ENDED) {
        if (playing == null || !playerVisibility.targetState || playerClosing) return
        playing?.let { repository.updatePlayback(it.id, player.currentPosition, player.duration.coerceAtLeast(0L), completed) }
        player.pause()
        playerClosing = true
        controlsVisible = false
        locked = false
        if (isLandscape) { isLandscape = false; onOrientation(false) }
    }

    val importPicker = rememberLauncherForActivityResult(
        object : androidx.activity.result.contract.ActivityResultContract<Array<String>, List<Uri>>() {
            private val delegate = ActivityResultContracts.OpenMultipleDocuments()
            override fun createIntent(context: Context, input: Array<String>): Intent =
                delegate.createIntent(context, input).addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION)

            override fun parseResult(resultCode: Int, intent: Intent?): List<Uri> =
                delegate.parseResult(resultCode, intent)
        }
    ) { uris ->
        scope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    repository.importUris(uris, onMetadataReady = { videoIds -> refreshVideos(videoIds) })
                }
            }
            result.onSuccess { imported ->
                applyCachedVideoUpdates(imported.videos)
                notify("已导入 ${imported.addedCount} 个视频")
            }.onFailure { error ->
                if (error is kotlinx.coroutines.CancellationException) throw error
                Log.e("Frame", "Unable to import selected videos", error)
                notify("导入失败，请重试")
            }
        }
        sheet = SheetType.NONE
    }
    val galleryPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { uris ->
        scope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    repository.importUris(uris, onMetadataReady = { videoIds -> refreshVideos(videoIds) })
                }
            }
            result.onSuccess { imported ->
                applyCachedVideoUpdates(imported.videos)
                notify("已从相册导入 ${imported.addedCount} 个视频")
            }.onFailure { error ->
                if (error is kotlinx.coroutines.CancellationException) throw error
                Log.e("Frame", "Unable to import gallery videos", error)
                notify("导入失败，请重试")
            }
        }
        sheet = SheetType.NONE
    }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            scope.launch {
                val result = runCatching {
                    withContext(Dispatchers.IO) {
                        repository.importFolder(
                            uri,
                            onMetadataReady = { videoIds -> refreshVideos(videoIds) },
                        )
                    }
                }
                result.onSuccess { imported ->
                    applyCachedVideoUpdates(imported.videos)
                    updateFolderSources(imported.videos.map { it.id })
                    notify("已扫描并导入 ${imported.addedCount} 个视频")
                }.onFailure { error ->
                    if (error is kotlinx.coroutines.CancellationException) throw error
                    Log.e("Frame", "Unable to scan selected video folder", error)
                    notify("扫描失败，请重试")
                }
            }
        }
        sheet = SheetType.NONE
    }
    val localVideoDeleteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val videoId = pendingLocalVideoDeleteId
        if (result.resultCode == Activity.RESULT_OK && videoId != null) {
            if (repository.markLocalVideoDeleted(videoId)) {
                refreshVideo(videoId)
                notify("本地视频已删除，观影记录已保留")
            }
        } else if (videoId != null) {
            notify("未删除本地视频")
        }
        pendingLocalVideoDeleteId = null
    }
    val replaceVideoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val videoId = pendingReplaceVideoId
        if (uri != null && videoId != null) {
            scope.launch {
                val result = runCatching {
                    withContext(Dispatchers.IO) { repository.replaceVideoSource(videoId, uri) }
                }
                result.onSuccess { replaced ->
                    refreshVideo(videoId)
                    notify(if (replaced) "片源已替换，原有随记和影评已保留；原视频文件仍保留在设备中" else "替换未完成")
                }.onFailure { error ->
                    if (error is kotlinx.coroutines.CancellationException) throw error
                    Log.e("Frame", "Unable to replace video source", error)
                    notify(error.message ?: "替换视频失败，请重试")
                }
            }
        }
        pendingReplaceVideoId = null
        sheet = SheetType.NONE
    }
    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        val coverIds = pendingCoverVideoIds
        if (uri != null && coverIds.isNotEmpty()) {
            scope.launch {
                val updated = withContext(Dispatchers.IO) { repository.updateCovers(coverIds, uri) }
                applyCachedVideoUpdates(updated)
                notify(if (updated.size == coverIds.distinct().size) "整组封面已更新" else "部分视频封面更新失败")
            }
        } else {
            val standaloneId = pendingStandaloneCoverId
            if (uri != null && standaloneId != null) {
                reviewEntries.firstOrNull { it.id == standaloneId }?.let { entry ->
                    if (recordMutationCoordinator.updateStandaloneReviewCover(entry, uri)) {
                        refreshReview(entry.id)
                        notify("封面已更新")
                    }
                }
            } else {
                val item = selected
                if (uri != null && item != null && repository.updateCover(item.id, uri)) {
                    refreshVideo(item.id); notify("封面已更新")
                }
            }
        }
        pendingStandaloneCoverId = null
        pendingCoverVideoIds = emptyList()
        sheet = SheetType.NONE
    }
    val reviewCoverPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            editReviewCoverUri = uri
        }
    }
    val exportDataLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            val hiddenVideoIdsSnapshot = hiddenRecordCardVideoIds.toList()
            val hiddenStandaloneIdsSnapshot = hiddenStandaloneReviewIds.toList()
            scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val appPreferences = context.getSharedPreferences("frame_preferences", Context.MODE_PRIVATE)
                    val backup = repository.withConsistentRead {
                        LibraryBackup(
                        videos = repository.backupVideos(),
                        reviews = repository.backupReviews(),
                        categories = repository.categories(),
                        watchTimes = repository.backupWatchTimes(),
                        folderSources = repository.backupFolderSources(),
                        subtitlePreferences = repository.backupSubtitlePreferences(),
                        subtitleTracks = repository.backupSubtitleTracks(),
                        movieReviews = repository.backupMovieReviews(),
                        assets = repository.backupAssets(),
                        hiddenVideoIds = hiddenVideoIdsSnapshot,
                        hiddenStandaloneReviewIds = hiddenStandaloneIdsSnapshot,
                        manualSeriesGroups = repository.backupManualSeriesGroups(),
                        seriesTitleOverrides = repository.backupSeriesTitleOverrides(),
                        seriesDetails = repository.backupSeriesDetails(),
                        appPreferences = BackupAppPreferences(
                            allowBackground = appPreferences.getBoolean("allow_background", true),
                            keepAwake = appPreferences.getBoolean("keep_awake", true),
                            subtitleTextSizePercent = appPreferences.getInt("subtitle_text_size_percent", 100).coerceIn(50, 100),
                            appearanceMode = appPreferences.getString("appearance_mode", "system") ?: "system"
                        )
                        )
                    }
                    try {
                        val output = context.contentResolver.openOutputStream(uri)
                            ?: throw java.io.IOException("无法打开目标文件")
                        LimitedBackupOutputStream(output, MAX_BACKUP_FILE_BYTES.toLong())
                            .bufferedWriter(Charsets.UTF_8).use { writer ->
                                com.google.gson.Gson().toJson(backup, writer)
                            }
                    } catch (error: Exception) {
                        // CreateDocument has already created the destination; remove a partial backup if possible.
                        runCatching { android.provider.DocumentsContract.deleteDocument(context.contentResolver, uri) }
                        throw error
                    }
                }
                notify("数据导出成功")
                sheet = SheetType.NONE
            } catch (error: BackupAssetException) {
                notify("数据导出失败：" + (error.message ?: "备份资源无效"))
            } catch (error: java.io.IOException) {
                if (error.message?.contains("超过大小限制") == true) {
                    notify("数据导出失败：备份文件超过24MB，请减少封面数量")
                } else {
                    notify("数据导出失败")
                }
            } catch (_: Exception) {
                notify("数据导出失败")
            }
            }
        }
    }
    val exportDiagnosticsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        FrameDiagnosticLogger.exportTo(context, uri)
                    }
                    notify("诊断日志已导出")
                } catch (error: Exception) {
                    Log.e("FrameDiag", "Unable to export diagnostic logs", error)
                    notify("诊断日志导出失败")
                }
            }
        }
    }
    val importDataLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingImportUri = uri
            showImportDataDialog = true
            sheet = SheetType.NONE
        }
    }

    fun importBackup(uri: Uri) {
        scope.launch {
            try {
                val imported = withContext(Dispatchers.IO) {
                    val backup = context.contentResolver.openInputStream(uri)?.use { input ->
                        val limitedInput = LimitedBackupInputStream(input, MAX_BACKUP_FILE_BYTES.toLong())
                        val reader = com.google.gson.stream.JsonReader(
                            java.io.InputStreamReader(limitedInput, Charsets.UTF_8)
                        )
                        reader.use {
                            val gson = com.google.gson.Gson()
                            if (reader.peek() == com.google.gson.stream.JsonToken.BEGIN_ARRAY) {
                                val type = object : com.google.gson.reflect.TypeToken<List<VideoItem>>() {}.type
                                val legacyVideos = gson.fromJson<List<VideoItem>>(reader, type)
                                // Keep reviews null so the restore path can migrate legacy video.review fields.
                                LibraryBackup(legacyVideos, reviews = null)
                            } else {
                                gson.fromJson(reader, LibraryBackup::class.java)
                                    ?: throw com.google.gson.JsonSyntaxException("JSON 内容为空")
                            }
                        }
                    } ?: throw java.io.IOException("无法读取文件")
                    require(isSupportedLibraryBackupSchemaVersion(backup.schemaVersion))
                    require(backup.videos.all {
                        it.uri.isNotBlank() && it.name.isNotBlank() && it.date.isNotBlank() &&
                            it.status.isNotBlank() && it.category.isNotBlank() &&
                            it.progress.isFinite()
                    })
                    require(backup.videos.map { it.uri }.distinct().size == backup.videos.size)
                    require(
                        hasValidBackupReviewOwnership(
                            videos = backup.videos,
                            reviews = backup.reviews,
                            movieReviews = backup.movieReviews.orEmpty()
                        )
                    )
                    repository.replaceAll(
                        backup.videos,
                        backup.reviews,
                        backup.categories,
                        backup.watchTimes.orEmpty(),
                        backup.folderSources.orEmpty(),
                        backup.subtitlePreferences.orEmpty(),
                        backup.subtitleTracks.orEmpty(),
                        backup.assets.orEmpty(),
                        backup.movieReviews,
                        backup.manualSeriesGroups.orEmpty(),
                        backup.seriesTitleOverrides.orEmpty(),
                        backup.seriesDetails.orEmpty()
                    )
                    backup
                }
                val importedVideoIds = imported.videos.map { it.id }.toSet()
                val importedStandaloneIds = imported.reviews.orEmpty()
                    .filter { it.videoId == null && it.standaloneGroupId == null }
                    .map { it.id }
                    .toSet()
                recordCardVisibilityState.replaceHiddenCards(
                    imported.hiddenVideoIds.orEmpty().filter { it in importedVideoIds },
                    imported.hiddenStandaloneReviewIds.orEmpty().filter { it in importedStandaloneIds }
                )
                imported.appPreferences?.let { saved ->
                    preferences.edit()
                        .putBoolean("allow_background", saved.allowBackground)
                        .putBoolean("keep_awake", saved.keepAwake)
                        .putInt("subtitle_text_size_percent", saved.subtitleTextSizePercent.coerceIn(50, 100))
                        .apply()
                    saved.appearanceMode?.takeIf { it == "system" || it == "light" || it == "dark" }?.let { mode ->
                        onAppearanceModeChange(mode)
                    }
                    allowBackground = saved.allowBackground
                    keepAwake = saved.keepAwake
                    onBackgroundPlaybackChanged(saved.allowBackground)
                    onKeepAwake(saved.keepAwake)
                }
                refresh()
                notify("数据导入成功；如视频或外挂字幕无法访问，请重新授权文件/文件夹")
            } catch (_: BackupAssetException) {
                notify("数据导入失败：备份中的封面或缩略图无效，原有数据未替换")
            } catch (_: java.io.IOException) {
                notify("数据导入失败：文件无法读取或超过大小限制")
            } catch (_: Exception) {
                notify("数据导入失败：文件格式错误或数据无效")
            }
        }
    }

    var sheetVisibility by remember { mutableStateOf(androidx.compose.animation.core.MutableTransitionState(false)) }
    LaunchedEffect(openPlayerRequestValue) {
        if (openPlayerRequestValue > 0) {
            val mediaId = player.currentMediaItem?.mediaId
            val currentVideo = mediaId?.toLongOrNull()?.let(repository::videoById)
            if (currentVideo != null) {
                // Clear main-screen overlays in the same state update that opens the player.
                // This prevents drawers and menus from being drawn over the player transition.
                showCategoryDrawer = false
                categoryEditMode = false
                editingCategoryName = null
                sheet = SheetType.NONE
                parentSheet = SheetType.NONE
                sheetKeyboardUp = false
                displayedSheet = SheetType.NONE
                // Replace the transition state instead of only changing its target.
                // The sheet subtree is detached while the player is open; this prevents
                // a stale half-open sheet from replaying its exit when the player closes.
                sheetVisibility = androidx.compose.animation.core.MutableTransitionState(false)
                contextMenuOpen = false
                contextMenuVideo = null
                contextMenuStandaloneEntry = null
                contextMenuGroupVideos = emptyList()
                contextMenuFromRecords = false
                contextMenuBounds = null
                contextMenuStartBounds = null
                contextMenuViewportBounds = null
                contextMenuStickyHeaderBounds = null
                contextMenuNavigationBounds = null
                contextMenuFabBounds = null
                dropdownScrimTargets.clear()
                showClearDataDialog = false
                showImportDataDialog = false
                pendingImportUri = null
                showFab = false
                playing = currentVideo
                playerClosing = false
                playerBackgroundFading = false
                playerVisibility.targetState = true
                controlsVisible = true
                locked = false
            }
        }
    }
    val showNestedCategorySheet = showCategoryDrawer && (sheet == SheetType.DELETE_CATEGORY || sheet == SheetType.NEW_CATEGORY)
    LaunchedEffect(sheet, showCategoryDrawer) {
        sheetVisibility.targetState = sheet != SheetType.NONE && !showNestedCategorySheet
        if (sheet == SheetType.NONE) { sheetKeyboardUp = false; parentSheet = SheetType.NONE } else displayedSheet = sheet
    }
    BackHandler(enabled = movieReviewScreen != null || selectedLibrarySeries != null || showCategoryDrawer || contextMenuOpen || showClearDataDialog || showImportDataDialog || clearDialogProgress > 0f || sheet != SheetType.NONE || sheetVisibility.currentState || sheetVisibility.targetState || playing != null || showFab) {
        when {
            playing != null -> closePlayer()
            contextMenuOpen -> { contextMenuOpen = false }
            sheetFromSeriesDrawer && sheet != SheetType.NONE -> sheet = SheetType.NONE
            selectedLibrarySeries != null -> selectedLibrarySeries = null
            showNestedCategorySheet -> sheet = SheetType.NONE
            showCategoryDrawer -> { showCategoryDrawer = false; categoryEditMode = false }
            showClearDataDialog || clearDialogProgress > 0f -> showClearDataDialog = false
            showImportDataDialog -> { showImportDataDialog = false; pendingImportUri = null }
            sheet != SheetType.NONE && parentSheet != SheetType.NONE -> { sheet = parentSheet; parentSheet = SheetType.NONE }
            sheet != SheetType.NONE -> sheet = SheetType.NONE
            sheetVisibility.currentState || sheetVisibility.targetState -> Unit
            movieReviewScreen == MovieReviewScreen.EDITOR -> {
                when {
                    editingMovieReviewId != null -> movieReviewScreen = MovieReviewScreen.DETAIL
                    movieReviewEditorReturnToList -> movieReviewScreen = MovieReviewScreen.LIST
                    else -> closeMovieReviewPages()
                }
                editingMovieReviewId = null
            }
            movieReviewScreen == MovieReviewScreen.DETAIL -> closeMovieReviewPages()
            movieReviewScreen == MovieReviewScreen.LIST -> closeMovieReviewPages()
            showFab -> showFab = false
        }
    }

    Box(
        Modifier.fillMaxSize().background(PageBg)
            .pointerInput(page, sheet, playing, contextMenuVideo, movieReviewScreen, selectedLibrarySeries) {
                var horizontalDistance = 0f
                detectHorizontalDragGestures(
                    onHorizontalDrag = { change, dragAmount ->
                        if (sheet == SheetType.NONE && playing == null && contextMenuVideo == null && movieReviewScreen == null && selectedLibrarySeries == null) {
                            horizontalDistance += dragAmount
                        }
                    },
                    onDragEnd = {
                        if (sheet == SheetType.NONE && playing == null && contextMenuVideo == null && movieReviewScreen == null && selectedLibrarySeries == null && kotlin.math.abs(horizontalDistance) > 50f) {
                            val next = when {
                                horizontalDistance < 0f -> MainPage.values().getOrNull(MainPage.values().indexOf(page) + 1)
                                else -> MainPage.values().getOrNull(MainPage.values().indexOf(page) - 1)
                            }
                            if (next != null) { page = next; showFab = false }
                        }
                        horizontalDistance = 0f
                    },
                    onDragCancel = { horizontalDistance = 0f }
                )
            }
    ) {
        Box(Modifier.fillMaxSize().background(PageBg)) {
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    val keepBackgroundScale = sheetFromSeriesDrawer || displayedSheet == SheetType.VIDEO_DETAILS ||
                        (displayedSheet == SheetType.NEW_CATEGORY && showCategoryDrawer)
                    scaleX = if (keepBackgroundScale) 1f else 1f - .02f * sheetProgress
                    scaleY = if (keepBackgroundScale) 1f else 1f - .02f * sheetProgress
                }
            ) {
        androidx.compose.animation.AnimatedContent(
            targetState = null as VideoItem?,
            contentKey = { it },
            modifier = Modifier.fillMaxSize().background(Color.Transparent),
            contentAlignment = Alignment.Center,
            transitionSpec = {
                if (targetState != null) {
                    (androidx.compose.animation.slideInVertically(
                        initialOffsetY = { it / 10 },
                        animationSpec = tween(350, easing = androidx.compose.animation.core.FastOutSlowInEasing)
                    ) + fadeIn(tween(350))) togetherWith
                        fadeOut(tween(0))
                } else {
                    androidx.compose.animation.EnterTransition.None togetherWith
                        androidx.compose.animation.slideOutVertically(
                            targetOffsetY = { it / 10 },
                            animationSpec = tween(350, easing = androidx.compose.animation.core.FastOutSlowInEasing)
                        )
                }
            },
            label = "player-card-transition"
        ) { targetPlaying ->
          if (targetPlaying == null) {
            Box(
                Modifier.fillMaxSize()
                    .blur(backdropBlur)
            ) {
                androidx.compose.animation.AnimatedContent(
                    modifier = Modifier.fillMaxSize()
                                 .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
                                 .hazeSource(hazeState, zIndex = 0f)
                                 .graphicsLayer {
                                     compositingStrategy = if (
                                         page == MainPage.RECORDS &&
                                         movieReviewTransition.currentState != movieReviewTransition.targetState
                                     ) {
                                         androidx.compose.ui.graphics.CompositingStrategy.Offscreen
                                     } else {
                                         androidx.compose.ui.graphics.CompositingStrategy.Auto
                                     }
                                 },
                    targetState = page,
                    transitionSpec = {
                        val forward = targetState.ordinal > initialState.ordinal
                        (androidx.compose.animation.slideInHorizontally(
                            animationSpec = tween(350, easing = androidx.compose.animation.core.CubicBezierEasing(.25f, 1f, .5f, 1f))
                        ) { fullWidth -> if (forward) fullWidth else -fullWidth } ) togetherWith
                            androidx.compose.animation.slideOutHorizontally(
                                animationSpec = tween(350, easing = androidx.compose.animation.core.CubicBezierEasing(.25f, 1f, .5f, 1f))
                            ) { fullWidth -> if (forward) -fullWidth else fullWidth }
                    },
                    label = "frame-page"
                ) { target ->
                    when (target) {
                            MainPage.HOME -> HomePage(
                                videos = videos,
                                weeklyWatchTimeMs = weeklyWatchTimeMs,
                                hazeState = hazeState,
                                listState = homeListState,
                                onSettings = { sheet = SheetType.SETTINGS },
                                seriesTitleByVideoId = seriesTitleByVideoId,
                                onVideo = { selected = it; playVideo(it) }
                            )
                            MainPage.LIBRARY -> CompositionLocalProvider(LocalDropdownScrimReporter provides dropdownScrimReporter) {
                                LibraryPage(
                                hazeState = hazeState,
                                selectedVideoIdsState = librarySelectedVideoIds,
                                listState = libraryListState,
                                stickyCategoryScrollState = libraryStickyCategoryScrollState,
                                floatingCategoryScrollState = libraryFloatingCategoryScrollState,
                                videos = sortedLibraryVideos,
                                videosLoaded = libraryVideosLoaded && librarySortReady,
                                folderSources = libraryFolderSources,
                                folderSourcesLoaded = libraryFolderSourcesLoaded,
                                manualGroups = manualSeriesGroups,
                                seriesTitleOverrides = seriesTitleOverrides,
                                categories = categories,
                                status = status,
                                category = category,
                                compact = compact,
                                sort = sort,
                                sortDirection = sortDirection,
                                onSortModeChange = { sort = it },
                                onSortDirectionChange = { sortDirection = it },
                                onCompactChange = { compact = it },
                                onStatus = { status = it },
                                onCategory = { category = it },
                                categoryDrawerVisible = showCategoryDrawer,
                                playerActive = playing != null,
                                onOpenCategoryDrawer = { selectedLibrarySeries = null; showCategoryDrawer = true },
                                onOpenSeries = {
                                    selectedLibrarySeries = it.copy(videos = it.allVideos)
                                    showCategoryDrawer = false
                                },
                                onLongSeries = { series, bounds, navigationItems ->
                                    contextMenuDetailNavigationItems = navigationItems
                                    val fullSeries = series.copy(videos = series.allVideos)
                                    val representative = fullSeries.videos.firstOrNull() ?: return@LibraryPage
                                    selected = representative
                                    pendingStandaloneRenameId = null
                                    pendingSeriesTitleRenameKey = null
                                    contextMenuStandaloneEntry = null
                                    contextMenuFromRecords = false
                                    contextMenuFromSearchResults = false
                                    contextMenuFromSeriesDrawer = false
                                    contextMenuFromSeriesCard = true
                                    contextMenuSeries = fullSeries
                                    contextMenuGroupVideos = fullSeries.videos
                                    contextMenuRecordVideoBounds = null
                                    contextMenuVideo = representative
                                    contextMenuBounds = bounds
                                    contextMenuStartBounds = bounds
                                    contextMenuOpen = true
                                    showFab = false
                                },
                                onLongVideo = { item, bounds, navigationItems ->
                                    selected = item
                                    pendingStandaloneRenameId = null
                                    contextMenuStandaloneEntry = null
                                    contextMenuFromRecords = false
                                    contextMenuFromSearchResults = false
                                    contextMenuRecordVideoBounds = null
                                    contextMenuDetailNavigationItems = navigationItems
                                    contextMenuGroupVideos = navigationItems.flatMap { displayItem ->
                                        when (displayItem) {
                                            is LibraryDisplayItem.Single -> listOf(displayItem.video)
                                            is LibraryDisplayItem.Series -> displayItem.videos
                                        }
                                    }
                                    contextMenuVideo = item
                                    contextMenuBounds = bounds
                                    contextMenuStartBounds = bounds
                                    contextMenuFromSeriesDrawer = false
                                    contextMenuFromSeriesCard = false
                                    contextMenuSeries = null
                                    contextMenuOpen = true
                                    showFab = false
                                },
                                onPlay = { selectedLibrarySeries = null; selected = it; playVideo(it) },
                                contextMenuVideo = contextMenuVideo,
                                contextMenuSeriesId = if (contextMenuFromSeriesCard) contextMenuSeries?.stableId else null,
                                contextMenuReturnProgress = contextMenuReturnProgress,
                                onContextMenuBoundsChanged = { latestBounds -> if (contextMenuBounds != latestBounds) contextMenuBounds = latestBounds },
                                onViewportBoundsChanged = { viewport -> contextMenuViewportBounds = viewport },
                                onStickyHeaderBoundsChanged = { header -> contextMenuStickyHeaderBounds = header },
                                multiSelectMode = libraryMultiSelectMode,
                                onMultiSelectModeChange = { libraryMultiSelectMode = it }
                            )
                            }
                            MainPage.RECENT -> RecentPage(
                                hazeState = hazeState,
                                listState = recentListState,
                                videos = videos,
                                seriesTitleByVideoId = seriesTitleByVideoId,
                                onVideo = { selected = it; playVideo(it) },
                                onClear = { sheet = SheetType.CLEAR_RECENT },
                                onMore = { selected = it; sheet = SheetType.DELETE_RECENT }
                            )
                            MainPage.RECORDS -> CompositionLocalProvider(LocalDropdownScrimReporter provides dropdownScrimReporter) {
                                movieReviewTransition.AnimatedContent(
                                transitionSpec = {
                                    val initialDepth = when (initialState) {
                                        null -> 0
                                        MovieReviewScreen.LIST -> 1
                                        MovieReviewScreen.DETAIL -> 2
                                        MovieReviewScreen.EDITOR -> 3
                                    }
                                    val targetDepth = when (targetState) {
                                        null -> 0
                                        MovieReviewScreen.LIST -> 1
                                        MovieReviewScreen.DETAIL -> 2
                                        MovieReviewScreen.EDITOR -> 3
                                    }
                                    val forward = targetDepth > initialDepth
                                    if (forward) {
                                        (slideInHorizontally(tween(300)) { it / 12 } + fadeIn(tween(300))) togetherWith
                                            (slideOutHorizontally(tween(260)) { -it / 12 } + fadeOut(tween(260)))
                                    } else {
                                        (slideInHorizontally(tween(300)) { -it / 12 } + fadeIn(tween(300))) togetherWith
                                            (slideOutHorizontally(tween(260)) { it / 12 } + fadeOut(tween(260)))
                                    }
                                }
                            ) { reviewScreen ->
                                val standaloneReviewRoot = reviewEntries.firstOrNull {
                                    it.id == movieReviewStandaloneId && it.videoId == null && it.standaloneGroupId == null
                                }
                                val selectedMovieReview = movieReviewEntries.firstOrNull { it.id == selectedMovieReviewId }
                                val movieReviewSnapshot = selectedMovieReview ?: movieReviewEntries.firstOrNull {
                                    it.videoId == movieReviewVideoId && it.standaloneReviewId == null
                                }
                                val reviewVideo = recordVideos.firstOrNull { it.id == movieReviewVideoId }
                                    ?: movieReviewSnapshot?.let { entry ->
                                        VideoItem(
                                            id = entry.videoId,
                                            uri = "",
                                            name = entry.title.ifBlank { "未命名" },
                                            size = "",
                                            date = "",
                                            addedAt = entry.createdAt,
                                            rating = entry.rating,
                                            thumbPath = entry.coverPath
                                        )
                                    }
                                    ?: standaloneReviewRoot?.let { root ->
                                        VideoItem(
                                            id = root.id,
                                            uri = "",
                                            name = root.title.ifBlank { "未命名" },
                                            size = "",
                                            date = "",
                                            addedAt = root.createdAt,
                                            rating = root.rating,
                                            thumbPath = root.coverPath
                                        )
                                    }
                                when (reviewScreen) {
                                    null -> RecordsPage(
                                        hazeState = hazeState,
                                        listState = recordsListState,
                                        pageData = recordsPageData,
                                        seriesTitleOverrides = seriesTitleOverrides,
                                        dataLoaded = recordsPageDataLoaded,
                                        loadingError = recordsDataLoadError,
                                        videos = recordVideos,
                                        hiddenVideoIds = hiddenRecordCardVideoIds,
                                        hiddenStandaloneReviewIds = hiddenStandaloneReviewIds,
                                        reviews = reviewEntries,
                                        movieReviews = movieReviewEntries,
                                        targetReviewId = targetReviewId,
                                        targetVideoId = targetRecordVideoId,
                                        sortMode = recordSortMode,
                                        sortDirection = recordSortDirection,
                                        onRecordSortModeChange = { recordSortMode = it },
                                        onRecordSortDirectionChange = { recordSortDirection = it },
                                        onSearch = { recordSearch = ""; sheet = SheetType.RECORD_SEARCH },
                                        onCreateSeries = { identityKey, title, groupVideos ->
                                            if (identityKey.isNotBlank() && groupVideos.size > 1) {
                                                startNewSeriesReview(LibraryDisplayItem.Series(title, groupVideos, identityKey))
                                            } else {
                                                groupVideos.firstOrNull()?.let { startNewReview(it, showVideoActions = false, allowRating = false) }
                                            }
                                        },
                                        onCreate = { video ->
                                            if (video == null) {
                                                selected = null
                                                editReviewId = null
                                                editReviewVideoId = null
                                                editReview = ""
                                                editRating = 0f
                                                parentSheet = SheetType.NONE
                                                sheet = SheetType.REVIEW_CREATE_OPTIONS
                                            } else {
                                                startNewReview(video, showVideoActions = false, allowRating = false)
                                            }
                                        },
                                        onCreateStandalone = { groupId -> startStandaloneChildReview(groupId) },
                                        onEdit = { openReviewEditor(it) },
                                        onOpenMovieReviews = { video, title -> openMovieReviewList(video, title) },
                                        onOpenStandaloneMovieReview = { root -> openStandaloneMovieReview(root) },
                                        onPlayVideo = { video -> playVideo(video) },
                                        onLongRecordCard = { video, recordTitle, bounds, videoBounds, expanded, groupVideos ->
                                            selected = video
                                            pendingStandaloneRenameId = null
                                            contextMenuStandaloneEntry = null
                                            contextMenuFromRecords = true
                                            contextMenuFromSearchResults = false
                                            contextMenuGroupVideos = groupVideos
                                            contextMenuRecordTitle = recordTitle
                                            contextMenuRecordExpanded = expanded
                                            contextMenuRecordVideoBounds = videoBounds
                                            contextMenuVideo = video
                                            contextMenuBounds = bounds
                                            contextMenuStartBounds = bounds
                                            contextMenuFromSeriesDrawer = false
                                            contextMenuOpen = true
                                            showFab = false
                                        },
                                        onLongStandaloneRecordCard = { entry, bounds, expanded ->
                                            pendingStandaloneRenameId = null
                                            contextMenuStandaloneEntry = entry
                                            contextMenuFromRecords = true
                                            contextMenuFromSearchResults = false
                                            contextMenuGroupVideos = emptyList()
                                            contextMenuRecordExpanded = expanded
                                            contextMenuRecordVideoBounds = null
                                            contextMenuVideo = VideoItem(
                                                id = entry.id,
                                                uri = "",
                                                name = entry.title.ifBlank { "未命名" },
                                                size = "",
                                                date = "",
                                                addedAt = entry.createdAt,
                                                rating = entry.rating,
                                                thumbPath = entry.coverPath
                                            )
                                            contextMenuBounds = bounds
                                            contextMenuStartBounds = bounds
                                            contextMenuFromSeriesDrawer = false
                                            contextMenuOpen = true
                                            showFab = false
                                        },
                                        onViewportBoundsChanged = { viewport -> contextMenuViewportBounds = viewport },
                                        onStickyHeaderBoundsChanged = { header -> contextMenuStickyHeaderBounds = header },
                                        onSeekToTimestamp = { video, positionMs -> playVideoAt(video, positionMs) },
                                        onTargetHandled = { targetReviewId = null; targetRecordVideoId = null }
                                    )
                                    MovieReviewScreen.LIST -> Box(Modifier.fillMaxSize())
                                    MovieReviewScreen.DETAIL -> if (reviewVideo != null) {
                                        MovieReviewDetailPage(
                                            hazeState = hazeState,
                                            video = reviewVideo,
                                            displayTitle = movieReviewDisplayTitle.ifBlank { reviewVideo.name },
                                            entry = selectedMovieReview,
                                            stateKey = movieReviewStandaloneId?.let { "standalone_$it" } ?: "video_${reviewVideo.id}",
                                            initialContent = movieReviewDraftContent,
                                            onBack = { closeMovieReviewPages() },
                                            onSave = { content, scoreJson -> saveMovieReview("", content, scoreJson) },
                                            onDelete = { sheet = SheetType.DELETE_MOVIE_REVIEW },
                                            onExport = {
                                                scope.launch {
                                                    var bitmap: android.graphics.Bitmap? = null
                                                    val saved = try {
                                                        bitmap = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                                                            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                                                                textSize = 32f
                                                                typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL)
                                                            }
                                                            createUnifiedReviewExportBitmap(
                                                                title = displayVideoName(movieReviewDisplayTitle.ifBlank { reviewVideo.name }),
                                                                coverPath = reviewVideo.thumbPath,
                                                                rating = reviewVideo.rating,
                                                                reviews = emptyList(),
                                                                singleReviewBody = wrapReviewExportText(formatMovieReviewBody(selectedMovieReview?.content ?: movieReviewDraftContent), paint, 936f),
                                                                eyebrowLabel = "REVIEW"
                                                            )
                                                        }
                                                        saveVideoScreenshot(context, bitmap!!)
                                                    } catch (_: Exception) {
                                                        false
                                                    } finally {
                                                        bitmap?.recycle()
                                                    }
                                                    notify(if (saved) "影评已导出到相册" else "影评导出失败")
                                                }
                                            },
                                            onCopy = {
                                                val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                                clipboard.setPrimaryClip(android.content.ClipData.newPlainText("影评", formatMovieReviewBody(selectedMovieReview?.content ?: movieReviewDraftContent)))
                                                notify("已复制影评")
                                            }
                                        )
                                    } else Box(Modifier.fillMaxSize())
                                    MovieReviewScreen.EDITOR -> Box(Modifier.fillMaxSize())
                                }
                                if (reviewScreen == null && !(page == MainPage.LIBRARY && libraryMultiSelectMode)) {
                                    Box(
                                        Modifier.fillMaxSize()
                                            .blur(5.dp * maxOf(sheetProgress, contextMenuBackdropProgress, clearDialogProgress, importDialogProgress, categoryDrawerProgress, seriesDrawerProgress))
                                    ) {
                                        val bottomFadePageBg = PageBg
                                        Box(
                                            Modifier.align(Alignment.BottomCenter)
                                                .fillMaxWidth()
                                                .height(145.dp)
                                                .drawWithCache {
                                                    val verticalFade = Brush.verticalGradient(
                                                        0f to Color.Transparent,
                                                        0.20f to Color.Transparent,
                                                        0.48f to bottomFadePageBg.copy(alpha = 0.04f),
                                                        0.76f to bottomFadePageBg.copy(alpha = 0.18f),
                                                        1f to bottomFadePageBg.copy(alpha = 0.42f),
                                                        startY = 0f,
                                                        endY = size.height
                                                    )
                                                    onDrawWithContent {
                                                        drawContent()
                                                        drawRect(verticalFade)
                                                    }
                                                }
                                        )
                                    }
                                }

                                }
                            }
                        }
                    }
        if (page != MainPage.RECORDS && !(page == MainPage.LIBRARY && libraryMultiSelectMode) && movieReviewScreen == null) {
            val bottomFadePageBg = PageBg
            Box(
                Modifier.fillMaxSize()
                    .blur(5.dp * maxOf(sheetProgress, contextMenuBackdropProgress, clearDialogProgress, importDialogProgress, categoryDrawerProgress, seriesDrawerProgress))
            ) {
                Box(
                    Modifier.align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(145.dp)
                        .drawWithCache {
                            val verticalFade = Brush.verticalGradient(
                                0f to Color.Transparent,
                                0.20f to Color.Transparent,
                                0.48f to bottomFadePageBg.copy(alpha = 0.04f),
                                0.76f to bottomFadePageBg.copy(alpha = 0.18f),
                                1f to bottomFadePageBg.copy(alpha = 0.42f),
                                startY = 0f,
                                endY = size.height
                            )
                            onDrawWithContent {
                                drawContent()
                                drawRect(verticalFade)
                            }
                        }
                )
            }
        }

            }

          } else {
            NativePlayerOverlay(
                item = targetPlaying,
                knownSeriesTitle = seriesTitleByVideoId[targetPlaying.id],
                knownFolderSource = libraryFolderSources[targetPlaying.id],
                player = player,
                repository = repository,
                speeds = speeds,
                speedIndex = speedIndex,
                locked = locked,
                controlsVisible = controlsVisible,
                onClose = { closePlayer() },
                onToggleControls = {
                    controlsVisible = !controlsVisible
                    onSystemBarsVisible(controlsVisible && !locked)
                },
                onAutoHideControls = {
                    controlsVisible = false
                    onSystemBarsVisible(false)
                },
                onToggleLock = {
                    locked = !locked
                    controlsVisible = !locked
                    onSystemBarsVisible(!locked)
                },
                onSpeed = {
                    speedIndex = (speedIndex + 1) % speeds.size
                },
                onOrientation = {
                    isLandscape = !isLandscape
                    onOrientation(isLandscape)
                },
                onEnded = {
                    controlsVisible = true
                    playing?.let { repository.updatePlayback(it.id, player.currentPosition.coerceAtLeast(0L), player.duration.coerceAtLeast(0L), ended = true) }

                },
                onWatchTime = { deltaMs ->
                    playing?.let { repository.recordWatchTime(it.id, deltaMs) }
                },
                onFlushWatchTime = { repository.flushWatchTime() },
                onSaveTimestampRecord = { positionMs, content ->
                    playing?.let { currentVideo ->
                        val saveStartedAt = SystemClock.elapsedRealtime()
                        FrameDiagnosticLogger.event(
                            "timestamp_record",
                            "save_begin",
                            mapOf("video_id" to currentVideo.id.toString(), "position_ms" to positionMs.toString())
                        )
                        try {
                            val reviewId = repository.addTimestampReview(currentVideo.id, content, positionMs)
                            FrameDiagnosticLogger.event(
                                "timestamp_record",
                                "database_save_complete",
                                mapOf(
                                    "video_id" to currentVideo.id.toString(),
                                    "saved" to (reviewId != null).toString(),
                                    "duration_ms" to (SystemClock.elapsedRealtime() - saveStartedAt).toString()
                                )
                            )
                            if (reviewId != null) {
                                val restoreStartedAt = SystemClock.elapsedRealtime()
                                restoreRecordCard(currentVideo.id)
                                FrameDiagnosticLogger.event(
                                    "timestamp_record",
                                    "card_restore_requested",
                                    mapOf("duration_ms" to (SystemClock.elapsedRealtime() - restoreStartedAt).toString())
                                )
                                refreshReview(reviewId)
                            } else {
                                notify("记录内容不能为空")
                            }
                        } catch (error: Throwable) {
                            FrameDiagnosticLogger.event(
                                "timestamp_record",
                                "save_exception",
                                mapOf("error_type" to error.javaClass.simpleName)
                            )
                            throw error
                        }
                    }
                }
            )
          }
        }

        if (playing == null) {
            val bottomFadePageBg = PageBg
            Box(Modifier.fillMaxSize().blur(5.dp * maxOf(sheetProgress, contextMenuBackdropProgress, clearDialogProgress, importDialogProgress, categoryDrawerProgress, seriesDrawerProgress))) {
                if (page == MainPage.LIBRARY && libraryMultiSelectMode && movieReviewScreen == null) {
                    CompositionLocalProvider(LocalDropdownScrimReporter provides dropdownScrimReporter) {
                        LibraryBatchActionBar(
                        hazeState = hazeState,
                        videos = sortedLibraryVideos,
                        categories = categories,
                        selectedVideoIdsState = librarySelectedVideoIds,
                        multiSelectMode = libraryMultiSelectMode,
                        onMultiSelectModeChange = { libraryMultiSelectMode = it },
                        onBatchMove = { ids, target ->
                            val updated = ids.mapNotNull { id ->
                                videos.firstOrNull { it.id == id }?.copy(category = target)
                            }
                            applyCachedVideoUpdates(updated)
                            scope.launch {
                                withContext(Dispatchers.IO) { updated.forEach(repository::update) }
                            }
                        },
                        onBatchFavorite = { ids, value ->
                            val updated = ids.mapNotNull { id ->
                                videos.firstOrNull { it.id == id }?.copy(isFav = value)
                            }
                            applyCachedVideoUpdates(updated)
                            scope.launch {
                                withContext(Dispatchers.IO) { updated.forEach(repository::update) }
                            }
                        },
                        onBatchStatus = { ids, target ->
                            scope.launch {
                                val updated = withContext(Dispatchers.IO) {
                                    ids.mapNotNull { id ->
                                        repository.updateStatus(id, target)
                                        repository.videoById(id)
                                    }
                                }
                                applyCachedVideoUpdates(updated)
                            }
                        },
                        onBatchRemove = { ids ->
                            val removedIds = ids.toSet()
                            videos = videos.filterNot { it.id in removedIds }
                            scope.launch {
                                withContext(Dispatchers.IO) {
                                    removedIds.forEach(repository::removeFromLibrary)
                                }
                                if (recordsDataLoaded) {
                                    recordVideos = recordVideos.map { video ->
                                        if (video.id in removedIds) video.copy(isInLibrary = false) else video
                                    }
                                }
                            }
                        },
                        onBatchMerge = { ids, title ->
                            val selectedIds = ids.toSet()
                            val libraryVideosSnapshot = sortedLibraryVideos
                            val folderSourcesSnapshot = libraryFolderSources
                            val orderedIds = libraryVideosSnapshot.filter { it.id in selectedIds }.map { it.id }
                            scope.launch {
                                try {
                                    val automaticAliases = withContext(Dispatchers.Default) {
                                        LibrarySeriesGroupingCaches.library
                                            .cachedAutomaticSeriesKeysFullySelectedBy(
                                                libraryVideosSnapshot,
                                                folderSourcesSnapshot,
                                                selectedIds
                                            )
                                    }
                                    val updatedGroups = withContext(Dispatchers.IO) {
                                        repository.mergeManualSeries(title, orderedIds, automaticAliases)
                                        repository.manualSeriesGroups()
                                    }
                                    manualSeriesGroups = updatedGroups
                                    notify("已合并为手动合集")
                                } catch (error: Exception) {
                                    Log.e("FrameLibrary", "Unable to merge selected videos", error)
                                    notify(error.message?.takeIf { it.isNotBlank() } ?: "合并失败")
                                }
                            }
                        }
                        )
                    }
                }
                if (!(page == MainPage.LIBRARY && libraryMultiSelectMode) && movieReviewScreen == null) Column(
                    Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 84.dp).width(56.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val fabEasing = androidx.compose.animation.core.CubicBezierEasing(.4f, 0f, .2f, 1f)
                val searchProgress by animateFloatAsState(
                    if (showFab) 1f else 0f,
                    tween(300, delayMillis = 50, easing = fabEasing),
                    label = "fab-search-progress"
                )
                val importProgress by animateFloatAsState(
                    if (showFab) 1f else 0f,
                    tween(300, delayMillis = 100, easing = fabEasing),
                    label = "fab-import-progress"
                )
                Box(
                    Modifier.size(48.dp)
                        .graphicsLayer {
                            alpha = searchProgress
                            scaleX = .5f + .5f * searchProgress
                            scaleY = .5f + .5f * searchProgress
                            translationY = 20.dp.toPx() * (1f - searchProgress)
                        }
                        .then(if (showFab) Modifier.noRippleClickable { search = ""; sheet = SheetType.SEARCH; showFab = false } else Modifier),
                    contentAlignment = Alignment.Center
                ) {
                    Box(Modifier.size(48.dp).shadow(4.dp, CircleShape, ambientColor = ActiveAccent.copy(alpha = .4f), spotColor = ActiveAccent.copy(alpha = .4f)).clip(CircleShape).background(ActiveAccent), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.Search, "搜索", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }
                Box(
                    Modifier.size(48.dp)
                        .graphicsLayer {
                            alpha = importProgress
                            scaleX = .5f + .5f * importProgress
                            scaleY = .5f + .5f * importProgress
                            translationY = 20.dp.toPx() * (1f - importProgress)
                        }
                        .then(if (showFab) Modifier.noRippleClickable { sheet = SheetType.IMPORT; showFab = false } else Modifier),
                    contentAlignment = Alignment.Center
                ) {
                    Box(Modifier.size(48.dp).shadow(4.dp, CircleShape, ambientColor = ActiveAccent.copy(alpha = .4f), spotColor = ActiveAccent.copy(alpha = .4f)).clip(CircleShape).background(ActiveAccent), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.Add, "导入视频", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }
                }
        }
            }
        }
        }

        if (!(page == MainPage.LIBRARY && libraryMultiSelectMode) && showMovieReviewNavigation) {
            Box(
                Modifier.fillMaxSize()
                    .graphicsLayer {
                        translationX = movieReviewNavigationOffset.toPx()
                        alpha = movieReviewNavigationAlpha
                    }
                    .blur(5.dp * maxOf(sheetProgress, contextMenuBackdropProgress, clearDialogProgress, importDialogProgress, categoryDrawerProgress, seriesDrawerProgress))
            ) {
                Box(
                    Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 16.dp)
                        .size(56.dp)
                        .onGloballyPositioned { contextMenuFabBounds = it.boundsInRoot() }
                        .shadow(8.dp, CircleShape, ambientColor = Color.Black.copy(alpha = .10f), spotColor = Color.Black.copy(alpha = .10f))
                        .frameGlassSurface(hazeState, CircleShape)
                        .noRippleClickable { if (playing == null) showFab = !showFab },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(FrameHamburgerIcon, null, tint = MainText, modifier = Modifier.size(20.dp).rotate(fabRotation))
                }
                Box(
                    Modifier.align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = 84.dp)
                        .size(width = 56.dp, height = 48.dp)
                        .graphicsLayer {
                            alpha = scrollTopButtonProgress
                            scaleX = .5f + .5f * scrollTopButtonProgress
                            scaleY = .5f + .5f * scrollTopButtonProgress
                            translationY = -scrollTopButtonLift.toPx() + 20.dp.toPx() * (1f - scrollTopButtonProgress)
                        }
                        .then(
                            if (showScrollToTop) {
                                Modifier.noRippleClickable {
                                    scope.launch {
                                        when (page) {
                                            MainPage.HOME -> homeListState.animateScrollToItem(0)
                                            MainPage.LIBRARY -> libraryListState.animateScrollToItem(0)
                                            MainPage.RECENT -> recentListState.animateScrollToItem(0)
                                            MainPage.RECORDS -> recordsListState.animateScrollToItem(0)
                                        }
                                    }
                                }
                            } else Modifier
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier.size(48.dp)
                            .shadow(4.dp, CircleShape, ambientColor = ActiveAccent.copy(alpha = .4f), spotColor = ActiveAccent.copy(alpha = .4f))
                            .clip(CircleShape)
                            .background(ActiveAccent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.KeyboardArrowUp, "回到顶部", tint = Color.White, modifier = Modifier.size(24.dp))
                    }
                }
                Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().zIndex(1f)) {
                    BottomPillNavigation(page, hazeState, backdropBlur, onBoundsChanged = { contextMenuNavigationBounds = it }) { page = it; showFab = false }
                }
            }
        }

        if (dropdownScrimAlpha > 0f) {
            Box(
                Modifier.fillMaxSize()
                    .zIndex(3f)
                    .background(Color.Black.copy(alpha = dropdownScrimAlpha))
            )
        }

        // The shared sheet uses its measured full height for a complete entrance/exit.
        // The complete background layer (page, bottom navigation and adjacent FAB) scales together.

        
        }

        if (playing == null && contextMenuVideo != null && contextMenuBounds != null && contextMenuStartBounds != null) {
            val video = contextMenuVideo!!
            val targetBounds = contextMenuBounds!!
            val startBounds = contextMenuStartBounds!!
            val p = contextMenuReturnProgress
            val bounds = Rect(
                startBounds.left + (targetBounds.left - startBounds.left) * p,
                startBounds.top + (targetBounds.top - startBounds.top) * p,
                startBounds.right + (targetBounds.right - startBounds.right) * p,
                startBounds.bottom + (targetBounds.bottom - startBounds.bottom) * p
            )
            BoxWithConstraints(
                Modifier.fillMaxSize()
                    .onGloballyPositioned { contextMenuOverlayOrigin = it.positionInRoot() }
                    .zIndex(20f)
            ) {
                val density = LocalDensity.current
                val cardLeft = with(density) { bounds.left.toDp() }
                val cardTop = with(density) { bounds.top.toDp() }
                val cardWidth = with(density) { bounds.width.toDp() }
                val recordVideoClipBottom = contextMenuRecordVideoBounds?.let { it.bottom - startBounds.top }
                val menuAnchorLeft = with(density) { startBounds.left.toDp() }
                val menuAnchorTop = with(density) { startBounds.top.toDp() }
                val menuAnchorWidth = with(density) { startBounds.width.toDp() }
                val menuAnchorBottom = with(density) { startBounds.bottom.toDp() }
                val menuWidth = minOf(184.dp, maxWidth - 32.dp)
                val menuHeight = when {
                    contextMenuStandaloneEntry != null -> 38.dp * 5 + 12.dp
                    contextMenuFromRecords -> 38.dp * 5 + 12.dp
                    contextMenuFromSeriesCard -> 38.dp * (if (contextMenuSeries?.identityKey?.startsWith("manual:") == true) 7 else 6) + 12.dp
                    else -> 38.dp * 9 + 9.dp
                }
                val menuX = (menuAnchorLeft + menuAnchorWidth / 2f - menuWidth / 2f)
                    .coerceIn(16.dp, (maxWidth - menuWidth - 16.dp).coerceAtLeast(16.dp))
                val safeTop = 60.dp
                val safeBottom = 80.dp
                val spaceAbove = (menuAnchorTop - safeTop - 8.dp).coerceAtLeast(0.dp)
                val spaceBelow = (maxHeight - safeBottom - menuAnchorBottom - 8.dp).coerceAtLeast(0.dp)
                val placeBelow = when {
                    spaceBelow >= menuHeight -> true
                    spaceAbove >= menuHeight -> false
                    else -> spaceBelow >= spaceAbove
                }
                val menuY = if (placeBelow) {
                    menuAnchorBottom + 8.dp
                } else {
                    menuAnchorTop - menuHeight - 8.dp
                }
                val libraryMenuPosition = if (!contextMenuFromRecords) {
                    calculateLibraryContextMenuPosition(
                        anchorLeft = menuAnchorLeft,
                        anchorTop = menuAnchorTop,
                        anchorRight = menuAnchorLeft + menuAnchorWidth,
                        anchorBottom = menuAnchorBottom,
                        menuWidth = menuWidth,
                        menuHeight = menuHeight,
                        viewportWidth = maxWidth,
                        viewportHeight = maxHeight
                    )
                } else {
                    null
                }
                val displayedMenuX = libraryMenuPosition?.x ?: menuX
                val displayedMenuY = libraryMenuPosition?.y ?: menuY
                Box(
                    Modifier.fillMaxSize()
                        .drawWithContent {
                            drawContent()
                            val scrimColor = Color.Black.copy(alpha = .28f * if (contextMenuFromSeriesDrawer) 1f else contextMenuProgress)
                            if (contextMenuFromSearchResults || contextMenuFromSeriesDrawer) {
                                val localLeft = bounds.left - contextMenuOverlayOrigin.x
                                val localTop = bounds.top - contextMenuOverlayOrigin.y
                                val localRight = bounds.right - contextMenuOverlayOrigin.x
                                val localBottom = bounds.bottom - contextMenuOverlayOrigin.y
                                val highlightPath = androidx.compose.ui.graphics.Path().apply {
                                    fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd
                                    addRect(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height))
                                    addRoundRect(
                                        androidx.compose.ui.geometry.RoundRect(
                                            left = localLeft.coerceIn(0f, size.width),
                                            top = localTop.coerceIn(0f, size.height),
                                            right = localRight.coerceIn(0f, size.width),
                                            bottom = localBottom.coerceIn(0f, size.height),
                                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(
                                                if (contextMenuFromSeriesDrawer) 12.dp.toPx() else 16.dp.toPx(),
                                                if (contextMenuFromSeriesDrawer) 12.dp.toPx() else 16.dp.toPx()
                                            )
                                        )
                                    )
                                }
                                drawPath(highlightPath, scrimColor)
                            } else {
                                drawRect(scrimColor)
                            }
                        }
                        .noRippleClickable { contextMenuOpen = false }
                )
                if (!contextMenuFromRecords && !contextMenuFromSearchResults && !contextMenuFromSeriesDrawer && !contextMenuFromSeriesCard) {
                    Box(
                        Modifier.offset(x = cardLeft, y = cardTop)
                            .width(cardWidth)
                            .graphicsLayer {
                                alpha = if (contextMenuOpen) contextMenuProgress else 1f
                                compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen
                            }
                            .drawWithContent {
                                drawContent()
                                fun clearRootRect(rect: Rect) {
                                    val left = maxOf(rect.left, bounds.left)
                                    val top = maxOf(rect.top, bounds.top)
                                    val right = minOf(rect.right, bounds.right)
                                    val bottom = minOf(rect.bottom, bounds.bottom)
                                    if (right > left && bottom > top) {
                                        drawRect(
                                            color = Color.Transparent,
                                            topLeft = Offset(left - bounds.left, top - bounds.top),
                                            size = Size(right - left, bottom - top),
                                            blendMode = androidx.compose.ui.graphics.BlendMode.Clear
                                        )
                                    }
                                }
                                fun clearRootRoundRect(rect: Rect, radius: Float) {
                                    drawRoundRect(
                                        color = Color.Transparent,
                                        topLeft = Offset(rect.left - bounds.left, rect.top - bounds.top),
                                        size = Size(rect.width, rect.height),
                                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius, radius),
                                        blendMode = androidx.compose.ui.graphics.BlendMode.Clear
                                    )
                                }
                                fun clearRootCircle(rect: Rect) {
                                    drawCircle(
                                        color = Color.Transparent,
                                        radius = minOf(rect.width, rect.height) / 2f,
                                        center = Offset(
                                            rect.center.x - bounds.left,
                                            rect.center.y - bounds.top
                                        ),
                                        blendMode = androidx.compose.ui.graphics.BlendMode.Clear
                                    )
                                }
                                val viewport = contextMenuViewportBounds
                                if (viewport != null) {
                                    if (bounds.top < viewport.top) clearRootRect(Rect(bounds.left, bounds.top, bounds.right, viewport.top))
                                    if (bounds.bottom > viewport.bottom) clearRootRect(Rect(bounds.left, viewport.bottom, bounds.right, bounds.bottom))
                                    if (bounds.left < viewport.left) clearRootRect(Rect(bounds.left, bounds.top, viewport.left, bounds.bottom))
                                    if (bounds.right > viewport.right) clearRootRect(Rect(viewport.right, bounds.top, bounds.right, bounds.bottom))
                                }
                                contextMenuStickyHeaderBounds?.let { clearRootRect(it) }
                                contextMenuNavigationBounds?.let { clearRootRoundRect(it, 28.dp.toPx()) }
                                contextMenuFabBounds?.let { clearRootCircle(it) }
                            },
                        content = { PosterCardVisual(video, compact) }
                    )
                } else if (contextMenuFromSeriesCard) {
                    val series = contextMenuSeries
                    if (series != null) {
                        Box(
                            Modifier.offset(x = cardLeft, y = cardTop)
                                .width(cardWidth)
                                .graphicsLayer {
                                    alpha = if (contextMenuOpen) contextMenuProgress else 1f
                                    compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen
                                }
                                .drawWithContent {
                                    drawContent()
                                    fun clearRootRect(rect: Rect) {
                                        val left = maxOf(rect.left, bounds.left)
                                        val top = maxOf(rect.top, bounds.top)
                                        val right = minOf(rect.right, bounds.right)
                                        val bottom = minOf(rect.bottom, bounds.bottom)
                                        if (right > left && bottom > top) {
                                            drawRect(
                                                color = Color.Transparent,
                                                topLeft = Offset(left - bounds.left, top - bounds.top),
                                                size = Size(right - left, bottom - top),
                                                blendMode = androidx.compose.ui.graphics.BlendMode.Clear
                                            )
                                        }
                                    }
                                    fun clearRootRoundRect(rect: Rect, radius: Float) {
                                        drawRoundRect(
                                            color = Color.Transparent,
                                            topLeft = Offset(rect.left - bounds.left, rect.top - bounds.top),
                                            size = Size(rect.width, rect.height),
                                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius, radius),
                                            blendMode = androidx.compose.ui.graphics.BlendMode.Clear
                                        )
                                    }
                                    fun clearRootCircle(rect: Rect) {
                                        drawCircle(
                                            color = Color.Transparent,
                                            radius = minOf(rect.width, rect.height) / 2f,
                                            center = Offset(
                                                rect.center.x - bounds.left,
                                                rect.center.y - bounds.top
                                            ),
                                            blendMode = androidx.compose.ui.graphics.BlendMode.Clear
                                        )
                                    }
                                    contextMenuViewportBounds?.let { viewport ->
                                        if (bounds.top < viewport.top) clearRootRect(Rect(bounds.left, bounds.top, bounds.right, viewport.top))
                                        if (bounds.bottom > viewport.bottom) clearRootRect(Rect(bounds.left, viewport.bottom, bounds.right, bounds.bottom))
                                        if (bounds.left < viewport.left) clearRootRect(Rect(bounds.left, bounds.top, viewport.left, bounds.bottom))
                                        if (bounds.right > viewport.right) clearRootRect(Rect(viewport.right, bounds.top, bounds.right, bounds.bottom))
                                    }
                                    contextMenuStickyHeaderBounds?.let { clearRootRect(it) }
                                    contextMenuNavigationBounds?.let { clearRootRoundRect(it, 28.dp.toPx()) }
                                    contextMenuFabBounds?.let { clearRootCircle(it) }
                                }
                        ) {
                            LibrarySeriesPosterCardVisual(
                                series = series,
                                compact = compact
                            )
                        }
                    }
                } else if (contextMenuFromRecords && !contextMenuFromSearchResults) {
                    Box(
                        Modifier.offset(x = cardLeft, y = cardTop)
                            .width(cardWidth)
                            .graphicsLayer {
                                alpha = if (contextMenuOpen) contextMenuProgress else 1f
                                compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen
                            }
                            .drawWithContent {
                                drawContent()
                                fun clearRootRect(rect: Rect) {
                                    val left = maxOf(rect.left, bounds.left)
                                    val top = maxOf(rect.top, bounds.top)
                                    val right = minOf(rect.right, bounds.right)
                                    val bottom = minOf(rect.bottom, bounds.bottom)
                                    if (right > left && bottom > top) {
                                        drawRect(
                                            color = Color.Transparent,
                                            topLeft = Offset(left - bounds.left, top - bounds.top),
                                            size = Size(right - left, bottom - top),
                                            blendMode = androidx.compose.ui.graphics.BlendMode.Clear
                                        )
                                    }
                                }
                                fun clearRootRoundRect(rect: Rect, radius: Float) {
                                    drawRoundRect(
                                        color = Color.Transparent,
                                        topLeft = Offset(rect.left - bounds.left, rect.top - bounds.top),
                                        size = Size(rect.width, rect.height),
                                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius, radius),
                                        blendMode = androidx.compose.ui.graphics.BlendMode.Clear
                                    )
                                }
                                fun clearRootCircle(rect: Rect) {
                                    drawCircle(
                                        color = Color.Transparent,
                                        radius = minOf(rect.width, rect.height) / 2f,
                                        center = Offset(rect.center.x - bounds.left, rect.center.y - bounds.top),
                                        blendMode = androidx.compose.ui.graphics.BlendMode.Clear
                                    )
                                }
                                contextMenuViewportBounds?.let { viewport ->
                                    if (bounds.top < viewport.top) clearRootRect(Rect(bounds.left, bounds.top, bounds.right, viewport.top))
                                    if (bounds.bottom > viewport.bottom) clearRootRect(Rect(bounds.left, viewport.bottom, bounds.right, bounds.bottom))
                                    if (bounds.left < viewport.left) clearRootRect(Rect(bounds.left, bounds.top, viewport.left, bounds.bottom))
                                    if (bounds.right > viewport.right) clearRootRect(Rect(viewport.right, bounds.top, bounds.right, bounds.bottom))
                                }
                                contextMenuStickyHeaderBounds?.let { clearRootRect(it) }
                                contextMenuNavigationBounds?.let { clearRootRoundRect(it, 28.dp.toPx()) }
                                contextMenuFabBounds?.let { clearRootCircle(it) }
                            }
                            .then(
                                if (contextMenuRecordVideoBounds != null && contextMenuStandaloneEntry == null) {
                                    Modifier.drawWithContent {
                                        val clipBottom = (recordVideoClipBottom ?: size.height).coerceIn(0f, size.height)
                                        val cardHorizontalInset = 20.dp.toPx()
                                        val clipShape = androidx.compose.ui.graphics.Path().apply {
                                            addRoundRect(
                                                androidx.compose.ui.geometry.RoundRect(
                                                    cardHorizontalInset,
                                                    0f,
                                                    size.width - cardHorizontalInset,
                                                    clipBottom,
                                                    androidx.compose.ui.geometry.CornerRadius(16.dp.toPx(), 16.dp.toPx())
                                                )
                                            )
                                        }
                                        clipPath(clipShape) { this@drawWithContent.drawContent() }
                                    }
                                } else Modifier
                            )
                            .zIndex(1f)
                    ) {
                        val standaloneEntry = contextMenuStandaloneEntry
                        if (standaloneEntry != null) {
                            StandaloneRecordCardContextPreview(
                                entry = standaloneEntry,
                                childEntries = reviewEntries.filter { it.standaloneGroupId == standaloneEntry.id }.sortedByDescending { it.createdAt },
                                movieReviewScoreJson = movieReviewEntries
                                    .filter { it.standaloneReviewId == standaloneEntry.id }
                                    .maxByOrNull { it.updatedAt }?.scoreJson,
                                expanded = contextMenuRecordExpanded,
                                targetReviewId = targetReviewId
                            )
                        } else {
                            RecordCardContextPreview(
                                video = video,
                                recordTitle = contextMenuRecordTitle.ifBlank { video.name },
                                groupVideos = contextMenuGroupVideos,
                                entries = reviewEntries.filter { entry -> contextMenuGroupVideos.any { it.id == entry.videoId } }
                                    .sortedByDescending { it.createdAt },
                                movieReviewCount = movieReviewEntries.count { review -> contextMenuGroupVideos.any { it.id == review.videoId } },
                                movieReviewScoreJson = movieReviewEntries
                                    .filter { it.videoId == video.id }
                                    .maxByOrNull { it.updatedAt }?.scoreJson,
                                expanded = contextMenuRecordExpanded,
                                targetReviewId = targetReviewId
                            )
                        }
                    }
                }
                val menuShadowOutset = 24.dp
                Box(
                    Modifier.offset(
                        x = displayedMenuX - menuShadowOutset,
                        y = displayedMenuY - menuShadowOutset
                    )
                        .width(menuWidth + menuShadowOutset * 2)
                        .graphicsLayer {
                            val p = contextMenuProgress
                            alpha = p
                            scaleX = .9f + .1f * p
                            scaleY = .9f + .1f * p
                            transformOrigin = TransformOrigin(
                                .5f,
                                menuShadowOutset.toPx() / size.height.coerceAtLeast(1f)
                            )
                        }
                        .zIndex(2f)
                ) {
                    Column(
                        Modifier.padding(menuShadowOutset)
                            .width(menuWidth)
                            .shadow(16.dp, RoundedCornerShape(18.dp))
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(vertical = 4.dp)
                    ) {
                    if (contextMenuFromRecords) {
                        val entry = contextMenuStandaloneEntry
                        RecordContextMenuActions(
                            onChangeCover = {
                                if (entry != null) pendingStandaloneCoverId = entry.id else selected = video
                                contextMenuOpen = false
                                coverPicker.launch("image/*")
                            },
                            onRename = {
                                focusManager.clearFocus(force = true)
                                searchKeyboardController?.hide()
                                sheetKeyboardUp = false
                                pendingSeriesTitleRenameKey = null
                                if (entry != null) {
                                    pendingStandaloneRenameId = entry.id
                                    editName = entry.title
                                } else {
                                    pendingStandaloneRenameId = null
                                    selected = video
                                    editName = displayVideoName(video.name)
                                }
                                parentSheet = SheetType.NONE
                                contextMenuOpen = false
                                sheet = SheetType.RENAME
                            },
                            onViewDetails = {
                                if (entry != null) openStandaloneRecordDetails(entry)
                                else openVideoDetails(video, contextMenuGroupVideos)
                            },
                            onHide = {
                                if (entry != null) {
                                    pendingStandaloneRecordId = entry.id
                                    contextMenuOpen = false
                                    sheet = SheetType.HIDE_STANDALONE_RECORD
                                } else {
                                    pendingRecordCardHideId = video.id
                                    pendingRecordCardWorkVideoIds = contextMenuGroupVideos.map { it.id }
                                    contextMenuOpen = false
                                    sheet = SheetType.HIDE_RECORD_CARD
                                }
                            },
                            onDelete = {
                                if (entry != null) {
                                    pendingStandaloneRecordId = entry.id
                                    contextMenuOpen = false
                                    sheet = SheetType.DELETE_STANDALONE_RECORD
                                } else {
                                    pendingRecordCardHideId = video.id
                                    pendingRecordCardWorkVideoIds = contextMenuGroupVideos.map { it.id }
                                    contextMenuOpen = false
                                    sheet = SheetType.DELETE_RECORD_DATA
                                }
                            }
                        )
                    } else if (contextMenuFromSeriesCard) {
                        val series = contextMenuSeries
                        val groupVideos = contextMenuGroupVideos
                        val allFavorited = groupVideos.isNotEmpty() && groupVideos.all { it.isFav }
                        ContextMenuAction(
                            if (allFavorited) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                            if (allFavorited) "取消收藏" else "加入收藏",
                            compact = true
                        ) {
                            val targetFavorite = !allFavorited
                            val targetIds = groupVideos.map { it.id }
                            contextMenuOpen = false
                            scope.launch {
                                val updated = withContext(Dispatchers.IO) {
                                    targetIds.mapNotNull { id ->
                                        val latest = repository.videoById(id) ?: return@mapNotNull null
                                        latest.copy(isFav = targetFavorite).also(repository::update)
                                    }
                                }
                                applyCachedVideoUpdates(updated)
                            }
                        }
                        ContextMenuAction(Icons.Outlined.FolderOpen, "移动到分类", compact = true) {
                            pendingMoveVideoIds = groupVideos.map { it.id }
                            selected = video
                            sheetFromSeriesDrawer = false
                            parentSheet = SheetType.NONE
                            sheetKeyboardUp = false
                            searchKeyboardController?.hide()
                            contextMenuOpen = false
                            sheet = SheetType.MOVE
                        }
                        ContextMenuAction(Icons.Outlined.Edit, "修改合集标题", compact = true) {
                            if (series != null) {
                                pendingSeriesTitleRenameKey = series.identityKey
                                editName = seriesTitleOverrides[series.identityKey] ?: series.title
                                parentSheet = SheetType.NONE
                                sheetKeyboardUp = false
                                contextMenuOpen = false
                                sheet = SheetType.RENAME
                            }
                        }
                        ContextMenuAction(Icons.Outlined.EditNote, "记录感想", compact = true) {
                            contextMenuOpen = false
                            series?.let(::startNewSeriesReview)
                        }
                        HorizontalDivider(color = LocalFramePalette.current.divider, thickness = 0.5.dp, modifier = Modifier.padding(horizontal = 12.dp))
                        ContextMenuAction(Icons.Outlined.Image, "更换封面", compact = true) {
                            pendingCoverVideoIds = groupVideos.map { it.id }
                            selected = video
                            contextMenuOpen = false
                            coverPicker.launch("image/*")
                        }
                        ContextMenuAction(Icons.Outlined.Info, "查看详情", compact = true) {
                            if (series != null) openSeriesDetails(series)
                        }
                        if (series?.identityKey?.startsWith("manual:") == true) {
                            ContextMenuAction(Icons.Outlined.RemoveCircleOutline, "解除合并", compact = true) {
                                val groupId = series.identityKey.removePrefix("manual:")
                                contextMenuOpen = false
                                scope.launch {
                                    try {
                                        val updatedGroups = withContext(Dispatchers.IO) {
                                            check(repository.dissolveManualSeries(groupId)) { "合集已不存在" }
                                            repository.manualSeriesGroups()
                                        }
                                        manualSeriesGroups = updatedGroups
                                        notify("已解除手动合并")
                                    } catch (error: Exception) {
                                        Log.e("FrameLibrary", "Unable to dissolve manual series", error)
                                        notify("解除合并失败")
                                    }
                                }
                            }
                        }
                    } else {
                        ContextMenuAction(if (video.isFav) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder, if (video.isFav) "取消收藏" else "加入收藏", compact = true) { repository.favorite(video.id); refreshVideo(video.id); contextMenuOpen = false }
                        ContextMenuAction(Icons.Outlined.FolderOpen, "移动到分类", compact = true) { pendingMoveVideoIds = emptyList(); sheetFromSeriesDrawer = contextMenuFromSeriesDrawer; selected = video; parentSheet = SheetType.NONE; sheetKeyboardUp = false; searchKeyboardController?.hide(); contextMenuOpen = false; sheet = SheetType.MOVE }
                        ContextMenuAction(Icons.Outlined.EditNote, "记录感想", compact = true) { contextMenuOpen = false; startNewReview(video, showVideoActions = false, allowRating = false) }
                        HorizontalDivider(color = LocalFramePalette.current.divider, thickness = 0.5.dp, modifier = Modifier.padding(horizontal = 12.dp))
                        ContextMenuAction(Icons.Outlined.Image, "更换封面", compact = true) { selected = video; contextMenuOpen = false; coverPicker.launch("image/*") }
                        ContextMenuAction(Icons.Outlined.SwapHoriz, "替换视频文件", compact = true) {
                            pendingReplaceVideoId = video.id
                            selected = video
                            contextMenuOpen = false
                            replaceVideoPicker.launch(arrayOf("video/*"))
                        }
                        ContextMenuAction(Icons.Outlined.Edit, "修改标题", compact = true) {
                            focusManager.clearFocus(force = true)
                            searchKeyboardController?.hide()
                            sheetKeyboardUp = false
                            pendingSeriesTitleRenameKey = null
                            pendingStandaloneRenameId = null
                            selected = video
                            editName = displayVideoName(video.name)
                            parentSheet = SheetType.NONE
                            sheetFromSeriesDrawer = contextMenuFromSeriesDrawer
                            contextMenuOpen = false
                            sheet = SheetType.RENAME
                        }
                        ContextMenuAction(Icons.Outlined.Info, "查看详情", compact = true) {
                            val drawerSeries = selectedLibrarySeries?.takeIf { contextMenuFromSeriesDrawer }
                            if (drawerSeries != null) {
                                openSeriesDetails(drawerSeries.copy(videos = drawerSeries.allVideos))
                            } else if (contextMenuFromRecords && contextMenuGroupVideos.size > 1) {
                                val identityKey = recordsPageData?.recordIdentityKeysByCardId?.get(video.id)
                                    ?.takeIf { it.isNotBlank() }
                                    ?: "title:${normalizeSeriesTitle(libraryEpisodeWorkTitle(video))}"
                                val title = seriesTitleOverrides[identityKey]?.takeIf { it.isNotBlank() }
                                    ?: libraryEpisodeWorkTitle(video)
                                openSeriesDetails(LibraryDisplayItem.Series(title, contextMenuGroupVideos, identityKey))
                            } else {
                                val navigationItems = contextMenuDetailNavigationItems.takeIf {
                                    it.isNotEmpty() && !contextMenuFromRecords && !contextMenuFromSearchResults && !contextMenuFromSeriesDrawer
                                }
                                openVideoDetails(video, contextMenuGroupVideos, navigationItems)
                            }
                        }
                        HorizontalDivider(color = LocalFramePalette.current.divider, thickness = 0.5.dp, modifier = Modifier.padding(horizontal = 12.dp))
                        ContextMenuAction(Icons.Outlined.DeleteOutline, "移出片库", compact = true) {
                            val removedId = video.id
                            videos = videos.filterNot { it.id == removedId }
                            if (recordsDataLoaded) {
                                recordVideos = recordVideos.map { item ->
                                    if (item.id == removedId) item.copy(isInLibrary = false) else item
                                }
                            }
                            contextMenuOpen = false
                            scope.launch {
                                withContext(Dispatchers.IO) { repository.removeFromLibrary(removedId) }
                            }
                        }
                        ContextMenuAction(Icons.Outlined.DeleteForever, "删除本地视频", danger = true, compact = true) {
                            pendingLocalVideoDeleteId = video.id
                            sheetFromSeriesDrawer = contextMenuFromSeriesDrawer
                            contextMenuOpen = false
                            sheet = SheetType.DELETE_LOCAL_VIDEO
                        }
                    }
                    }
                }
            }
        }
        if (playing == null && (showClearDataDialog || clearDialogProgress > 0f)) {
            Box(Modifier.fillMaxSize().zIndex(5f).background(Color.Black.copy(alpha = .28f * clearDialogProgress)).noRippleClickable { showClearDataDialog = false }, contentAlignment = Alignment.Center) {
                androidx.compose.animation.AnimatedVisibility(visible = showClearDataDialog,
                    enter = androidx.compose.animation.scaleIn(initialScale = .8f, animationSpec = tween(340, easing = androidx.compose.animation.core.CubicBezierEasing(.34f, 1.56f, .64f, 1f))) + fadeIn(tween(340)),
                    exit = androidx.compose.animation.scaleOut(targetScale = .9f, animationSpec = tween(240, easing = androidx.compose.animation.core.CubicBezierEasing(.4f, 0f, 1f, 1f))) + fadeOut(tween(240))) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 28.dp).shadow(18.dp, RoundedCornerShape(24.dp)).clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.surface).noRippleClickable { }.padding(start = 22.dp, end = 22.dp, top = 26.dp, bottom = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (clearCacheConfirmation) "清理缓存？" else "清空全部数据？", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = MainText)
                        Text(if (clearCacheConfirmation) "只会删除未被引用的封面文件和应用临时缓存，不会删除正在使用的封面、随记、影评、播放进度或影片详情。" else "此操作会删除片库条目、分类、封面和本地记录，且无法撤销。", fontSize = 14.sp, lineHeight = 21.sp, color = MutedText, modifier = Modifier.padding(top = 26.dp, bottom = 22.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(14.dp)).background(LocalFramePalette.current.secondarySurface).noRippleClickable { showClearDataDialog = false }, contentAlignment = Alignment.Center) { Text("取消", color = MainText, fontWeight = FontWeight.Medium) }
                            Box(Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(14.dp)).background(if (clearCacheConfirmation) ActiveAccent else LocalFramePalette.current.danger).noRippleClickable {
                                showClearDataDialog = false
                                if (clearCacheConfirmation) {
                                    repository.clearUnusedCache { result ->
                                        val size = android.text.format.Formatter.formatShortFileSize(context, result.freedBytes)
                                        notify(if (result.deletedFiles == 0) "没有需要清理的缓存" else "已清理 ${result.deletedFiles} 个文件，释放 $size")
                                    }
                                } else {
                                    scope.launch {
                                        withContext(Dispatchers.IO) { repository.clearAll() }
                                        recordCardVisibilityState.clear()
                                        refresh()
                                    }
                                }
                            }, contentAlignment = Alignment.Center) { Text(if (clearCacheConfirmation) "确认清理" else "确认清空", color = Color.White, fontWeight = FontWeight.SemiBold) }
                        }
                    }
                }
            }
        }
        if (playing == null && (showImportDataDialog || importDialogProgress > 0f)) {
            Box(Modifier.fillMaxSize().zIndex(7f).background(Color.Black.copy(alpha = .28f * importDialogProgress)).noRippleClickable { showImportDataDialog = false; pendingImportUri = null }, contentAlignment = Alignment.Center) {
                androidx.compose.animation.AnimatedVisibility(visible = showImportDataDialog,
                    enter = androidx.compose.animation.scaleIn(initialScale = .8f, animationSpec = tween(340, easing = androidx.compose.animation.core.CubicBezierEasing(.34f, 1.56f, .64f, 1f))) + fadeIn(tween(340)),
                    exit = androidx.compose.animation.scaleOut(targetScale = .9f, animationSpec = tween(240, easing = androidx.compose.animation.core.CubicBezierEasing(.4f, 0f, 1f, 1f))) + fadeOut(tween(240))) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 28.dp).shadow(18.dp, RoundedCornerShape(24.dp)).clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.surface).noRippleClickable { }.padding(start = 22.dp, end = 22.dp, top = 26.dp, bottom = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("导入并覆盖数据？", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = MainText)
                        Text("导入会覆盖当前片库中的全部数据，且无法撤销。确定继续吗？", fontSize = 14.sp, lineHeight = 21.sp, color = MutedText, modifier = Modifier.padding(top = 26.dp, bottom = 22.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(14.dp)).background(LocalFramePalette.current.secondarySurface).noRippleClickable { showImportDataDialog = false; pendingImportUri = null }, contentAlignment = Alignment.Center) { Text("取消", color = MainText, fontWeight = FontWeight.Medium) }
                            Box(Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(14.dp)).background(ActiveAccent).noRippleClickable {
                                val uri = pendingImportUri
                                showImportDataDialog = false
                                pendingImportUri = null
                                if (uri != null) importBackup(uri)
                            }, contentAlignment = Alignment.Center) { Text("确认导入", color = Color.White, fontWeight = FontWeight.SemiBold) }
                        }
                    }
                }
            }
        }
if (playing == null) {
        Box(Modifier.fillMaxSize().zIndex(if (sheetFromSeriesDrawer) 20f else 4f)) {
            AnimatedVisibility(
                visibleState = sheetVisibility,
                enter = fadeIn(tween(320, easing = androidx.compose.animation.core.FastOutSlowInEasing)),
                exit = fadeOut(tween(280, easing = androidx.compose.animation.core.FastOutSlowInEasing)),
                modifier = Modifier.zIndex(2f)
            ) {
                Box(
                    Modifier.fillMaxSize().blur(5.dp * maxOf(clearDialogProgress, importDialogProgress))
                        .background(Color.Black.copy(alpha = .28f * (1f - maxOf(clearDialogProgress, importDialogProgress))))
                        .clickable(
                            indication = null,
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                        ) { sheet = SheetType.NONE }
                )
            }
            Box(Modifier.fillMaxSize().zIndex(if (sheetFromSeriesDrawer) 12f else 3f)) {
                AnimatedVisibility(
                    visibleState = sheetVisibility,
                    enter = androidx.compose.animation.EnterTransition.None,
                    exit = androidx.compose.animation.ExitTransition.None,
                    modifier = Modifier.fillMaxSize().zIndex(3f)
                ) {
                    Box(Modifier.fillMaxSize()) {
                    Column(
                    Modifier.align(if (displayedSheet == SheetType.VIDEO_DETAILS) Alignment.Center else Alignment.BottomCenter)
                        .animateEnterExit(
                            enter = if (displayedSheet == SheetType.VIDEO_DETAILS && !sheetFromSeriesDrawer) {
                                scaleIn(tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing), initialScale = .96f) + fadeIn(tween(260))
                            } else if (displayedSheet == SheetType.VIDEO_DETAILS) {
                                fadeIn(tween(180))
                            } else {
                                slideInVertically(animationSpec = tween(300, easing = androidx.compose.animation.core.FastOutSlowInEasing)) { fullHeight -> fullHeight } + fadeIn(tween(300, easing = androidx.compose.animation.core.FastOutSlowInEasing))
                            },
                            exit = if (displayedSheet == SheetType.VIDEO_DETAILS && !sheetFromSeriesDrawer) {
                                scaleOut(tween(180, easing = androidx.compose.animation.core.FastOutLinearInEasing), targetScale = .98f) + fadeOut(tween(180))
                            } else if (displayedSheet == SheetType.VIDEO_DETAILS) {
                                fadeOut(tween(140))
                            } else {
                                slideOutVertically(animationSpec = tween(250, easing = androidx.compose.animation.core.FastOutLinearInEasing)) { fullHeight -> fullHeight }
                            }
                        )
                        .fillMaxWidth(if (displayedSheet == SheetType.VIDEO_DETAILS) .88f else 1f)
                        .then(
                            when (displayedSheet) {
                                SheetType.SETTINGS ->
                                    Modifier.heightIn(max = LocalConfiguration.current.screenHeightDp.dp * .85f)
                                SheetType.MOVE ->
                                    Modifier.wrapContentHeight(align = Alignment.Bottom)
                                        .heightIn(max = LocalConfiguration.current.screenHeightDp.dp * .85f)
                                SheetType.VIDEO_DETAILS -> Modifier.fillMaxHeight(.78f)
                                SheetType.SEARCH, SheetType.RECORD_SEARCH ->
                                    Modifier.fillMaxHeight(.85f)
                                else ->
                                    Modifier.heightIn(max = LocalConfiguration.current.screenHeightDp.dp * .85f)
                            }
                        )
                        .then(
                            if (displayedSheet == SheetType.VIDEO_DETAILS) Modifier
                            else Modifier
                                .shadow(12.dp, RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp), ambientColor = Color.Black.copy(alpha = .12f), spotColor = Color.Black.copy(alpha = .12f))
                                .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                                .background(PageBg)
                        )
                        .then(
                            if (displayedSheet == SheetType.SETTINGS ||
                                displayedSheet == SheetType.RECORD_SEARCH ||
                                displayedSheet == SheetType.SEARCH ||
                                displayedSheet == SheetType.MOVE ||
                                displayedSheet == SheetType.VIDEO_DETAILS
                            ) Modifier
                            else Modifier.verticalScroll(rememberScrollState())
                        )
                        .clickable(
                            indication = null,
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                        ) { }
                         .padding(
                            top = if (displayedSheet == SheetType.VIDEO_DETAILS) 0.dp else 26.dp,
                            bottom = when {
                                displayedSheet == SheetType.VIDEO_DETAILS -> 0.dp
                                sheetKeyboardUp && displayedSheet != SheetType.SEARCH && displayedSheet != SheetType.RECORD_SEARCH -> 400.dp
                                displayedSheet == SheetType.SEARCH || displayedSheet == SheetType.RECORD_SEARCH -> 0.dp
                                displayedSheet == SheetType.SETTINGS -> 0.dp
                                displayedSheet == SheetType.MOVE -> 0.dp
                                else -> 50.dp
                            }
                        )
                        .then(if (displayedSheet == SheetType.VIDEO_DETAILS) Modifier else Modifier.navigationBarsPadding())
                ) {
                when (displayedSheet) {
                    SheetType.IMPORT -> SheetContent("导入本地视频") {
                        SheetAction("从相册导入") {
                            galleryPicker.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                        }
                        SheetAction("从文件中选择视频") { importPicker.launch(arrayOf("video/*")) }
                        SheetAction("扫描整个文件夹", bottomPadding = 0.dp) { folderPicker.launch(null) }
                    }
                    SheetType.SETTINGS -> Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                        SheetHeading("设置", bottomPadding = 20.dp)
                        Column(
                            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)
                        ) {
                        Text("播放偏好", color = MutedText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 10.dp, bottom = 8.dp))
                        Column(Modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(16.dp), ambientColor = Color.Black.copy(alpha = .03f), spotColor = Color.Black.copy(alpha = .03f)).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surface)) {
                            SettingRow("允许后台播放", allowBackground) { allowBackground = it; onBackgroundPlaybackChanged(it); preferences.edit().putBoolean("allow_background", it).apply() }
                            Box(Modifier.fillMaxWidth().height(0.5.dp).background(LocalFramePalette.current.divider))
                            SettingRow("保持屏幕常亮", keepAwake) { keepAwake = it; preferences.edit().putBoolean("keep_awake", it).apply(); onKeepAwake(it) }
                        }
                        Text("外观", color = MutedText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 10.dp, top = 20.dp, bottom = 8.dp))
                        Column(Modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(16.dp), ambientColor = Color.Black.copy(alpha = .03f), spotColor = Color.Black.copy(alpha = .03f)).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surface)) {
                            listOf("system" to "跟随系统", "dark" to "深色模式").forEachIndexed { index, option ->
                                val selected = appearanceMode == option.first
                                Row(
                                    Modifier.fillMaxWidth().height(52.dp).noRippleClickable {
                                        onAppearanceModeChange(if (selected) "light" else option.first)
                                    }.padding(horizontal = 20.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(option.second, Modifier.weight(1f), color = MainText, fontSize = 16.sp)
                                    Box(
                                        Modifier.size(44.dp, 24.dp)
                                            .clip(CircleShape)
                                            .background(if (selected) ActiveAccent else LocalFramePalette.current.secondarySurface)
                                    ) {
                                        val knobOffset by animateDpAsState(if (selected) 22.dp else 2.dp, tween(300), label = "setting-switch")
                                        Box(
                                            Modifier.align(Alignment.CenterStart)
                                                .offset(x = knobOffset)
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .background(Color.White)
                                        )
                                    }
                                }
                                if (index < 1) {
                                    Box(Modifier.fillMaxWidth().height(0.5.dp).background(LocalFramePalette.current.divider))
                                }
                            }
                        }
                        Text("运行诊断", color = MutedText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 10.dp, top = 20.dp, bottom = 8.dp))
                        Column(Modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(16.dp), ambientColor = Color.Black.copy(alpha = .03f), spotColor = Color.Black.copy(alpha = .03f)).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surface)) {
                            SettingRow("轻量诊断日志", diagnosticsEnabled) {
                                diagnosticsEnabled = it
                                FrameDiagnosticLogger.setEnabled(context, it)
                                if (!it) {
                                    detailedDiagnosticsEnabled = false
                                    FrameDiagnosticLogger.setDetailedEnabled(context, false)
                                }
                            }
                            Box(Modifier.fillMaxWidth().height(0.5.dp).background(LocalFramePalette.current.divider))
                            SettingRow("详细诊断模式", detailedDiagnosticsEnabled) {
                                FrameDiagnosticLogger.setDetailedEnabled(context, it)
                                detailedDiagnosticsEnabled = FrameDiagnosticLogger.isDetailedEnabled()
                            }
                            Box(Modifier.fillMaxWidth().height(0.5.dp).background(LocalFramePalette.current.divider))
                            Row(Modifier.fillMaxWidth().height(52.dp).noRippleClickable {
                                exportDiagnosticsLauncher.launch("Frame-diagnostics.zip")
                            }.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("导出诊断日志", Modifier.weight(1f), color = MainText, fontSize = 16.sp)
                            }
                        }
                        Text("数据与隐私", color = MutedText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 10.dp, top = 20.dp, bottom = 8.dp))
                        Column(Modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(16.dp), ambientColor = Color.Black.copy(alpha = .03f), spotColor = Color.Black.copy(alpha = .03f)).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surface)) {
                            Row(Modifier.fillMaxWidth().height(52.dp).noRippleClickable { clearCacheConfirmation = true; showClearDataDialog = true; sheet = SheetType.NONE }.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("清理缓存", Modifier.weight(1f), color = MainText, fontSize = 16.sp)
                            }
                            Box(Modifier.fillMaxWidth().height(0.5.dp).background(LocalFramePalette.current.divider))
                            Row(Modifier.fillMaxWidth().height(52.dp).noRippleClickable { notify("数据仅保存在本地") }.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("关于与隐私", Modifier.weight(1f), color = MainText, fontSize = 16.sp)
                                Text(
                                    if (appVersion.isBlank()) "" else "v$appVersion",
                                    color = LocalFramePalette.current.tertiaryText,
                                    fontSize = 11.sp
                                )
                            }
                            Box(Modifier.fillMaxWidth().height(0.5.dp).background(LocalFramePalette.current.divider))
                            Row(Modifier.fillMaxWidth().height(52.dp).noRippleClickable { exportDataLauncher.launch("Frame-backup.json") }.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("导出数据", Modifier.weight(1f), color = MainText, fontSize = 16.sp)
                            }
                            Box(Modifier.fillMaxWidth().height(0.5.dp).background(LocalFramePalette.current.divider))
                            Row(Modifier.fillMaxWidth().height(52.dp).noRippleClickable { importDataLauncher.launch(arrayOf("application/json")) }.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("导入数据", Modifier.weight(1f), color = MainText, fontSize = 16.sp)
                            }
                            Box(Modifier.fillMaxWidth().height(0.5.dp).background(LocalFramePalette.current.divider))
                            Row(Modifier.fillMaxWidth().height(52.dp).noRippleClickable { clearCacheConfirmation = false; showClearDataDialog = true; sheet = SheetType.NONE }.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("清空所有数据", color = LocalFramePalette.current.danger, fontSize = 16.sp)
                            }
                        }
                        }
                    }
                    SheetType.RECORD_SEARCH -> Column(
                        Modifier.fillMaxHeight().fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .animateContentSize(
                                tween(320, easing = androidx.compose.animation.core.CubicBezierEasing(.2f, 0f, .2f, 1f))
                            )
                    ) {
                        SheetHeading("搜索", bottomPadding = 20.dp)
                        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
                        BasicTextField(
                            recordSearch,
                            { recordSearch = it },
                            Modifier.fillMaxWidth().height(50.dp)
                                .focusRequester(recordSearchFocusRequester)
                                .onFocusChanged { sheetKeyboardUp = it.isFocused }
                                .shadow(4.dp, RoundedCornerShape(16.dp), ambientColor = Color.Black.copy(alpha = .03f), spotColor = Color.Black.copy(alpha = .03f))
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .padding(horizontal = 15.dp),
                            singleLine = true,
                            decorationBox = { inner ->
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                                    if (recordSearch.isEmpty()) Text("搜索视频名称或观影感想...", color = MutedText, fontSize = 16.sp)
                                    inner()
                                }
                            },
                            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 16.sp, color = MainText)
                        )
                        val recordQuery = recordSearch.trim()
                        val recordSearchResults = rememberRecordSearchResults(
                            query = recordQuery,
                            reviewEntries = reviewEntries,
                            videos = recordVideos,
                            videoById = recordVideoById,
                            matchesVideoName = { video, query -> matchesVideoLibrarySearch(video, query) },
                            hiddenVideoIds = hiddenRecordCardVideoIds,
                            hiddenStandaloneReviewIds = hiddenStandaloneReviewIds,
                            workIdentityKeyByVideoId = recordSearchIdentityKeys
                        )
                        val matchingReviewEntries = recordSearchResults.reviewedEntries
                        val matchingUnreviewedVideos = recordSearchResults.unreviewedVideos
                        matchingReviewEntries.forEach { entry ->
                            key("review_search_${entry.id}") {
                                val video = recordVideoById[entry.videoId]
                                ReviewedRecordSearchResultItem(
                                    entry = entry,
                                    video = video,
                                    displayTitle = video?.let { recordSearchDisplayTitles[it.id] },
                                    matchingMetadata = video?.let {
                                        matchingVideoDetailSearchValues(it, recordQuery).joinToString(" · ")
                                    }.orEmpty(),
                                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                                    onClick = {
                                        targetRecordVideoId = null
                                        targetReviewId = entry.id
                                        recordSearch = ""
                                        sheet = SheetType.NONE
                                    },
                                    onLongPress = { bounds ->
                                        val standaloneRoot = when {
                                            entry.standaloneGroupId != null ->
                                                reviewEntries.firstOrNull { it.id == entry.standaloneGroupId } ?: entry
                                            entry.videoId == null -> entry
                                            else -> null
                                        }
                                        val menuVideo = if (standaloneRoot != null) {
                                            VideoItem(
                                                id = standaloneRoot.id,
                                                uri = "",
                                                name = standaloneRoot.title.ifBlank { "未命名" },
                                                size = "",
                                                date = "",
                                                addedAt = standaloneRoot.createdAt,
                                                rating = standaloneRoot.rating,
                                                thumbPath = standaloneRoot.coverPath
                                            )
                                        } else {
                                            video ?: recordVideos.firstOrNull { it.id == entry.videoId } ?: VideoItem(
                                                id = entry.videoId ?: entry.id,
                                                uri = "",
                                                name = entry.title.ifBlank { "未命名" },
                                                size = "",
                                                date = "",
                                                addedAt = entry.createdAt,
                                                rating = entry.rating,
                                                thumbPath = entry.coverPath
                                            )
                                        }
                                        pendingStandaloneRenameId = null
                                        contextMenuStandaloneEntry = standaloneRoot
                                        contextMenuFromRecords = true
                                        contextMenuFromSearchResults = true
                                        contextMenuNavigationBounds = null
                                        contextMenuFabBounds = null
                                        contextMenuGroupVideos = emptyList()
                                        contextMenuRecordExpanded = true
                                        contextMenuRecordVideoBounds = null
                                        contextMenuVideo = menuVideo
                                        selected = menuVideo
                                        contextMenuBounds = bounds
                                        contextMenuStartBounds = bounds
                                        contextMenuFromSeriesDrawer = false
                                        contextMenuOpen = true
                                        showFab = false
                                    }
                                )
                            }
                        }
                        matchingUnreviewedVideos.forEach { video ->
                            key("video_search_${video.id}") {
                                UnreviewedVideoSearchResultItem(
                                    video = video,
                                    matchingMetadata = matchingVideoDetailSearchValues(video, recordQuery).joinToString(" · "),
                                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                                    onClick = {
                                        targetReviewId = null
                                        targetRecordVideoId = video.id
                                        recordSearch = ""
                                        sheet = SheetType.NONE
                                    },
                                    onLongPress = { bounds ->
                                        pendingStandaloneRenameId = null
                                        contextMenuStandaloneEntry = null
                                        contextMenuFromRecords = true
                                        contextMenuFromSearchResults = true
                                        contextMenuNavigationBounds = null
                                        contextMenuFabBounds = null
                                        contextMenuGroupVideos = emptyList()
                                        contextMenuRecordExpanded = true
                                        contextMenuRecordVideoBounds = null
                                        contextMenuVideo = video
                                        selected = video
                                        contextMenuBounds = bounds
                                        contextMenuStartBounds = bounds
                                        contextMenuFromSeriesDrawer = false
                                        contextMenuOpen = true
                                        showFab = false
                                    }
                                )
                            }
                        }
                        }
                    }
                    SheetType.SEARCH -> Column(
                        Modifier.fillMaxHeight().fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .animateContentSize(
                                tween(320, easing = androidx.compose.animation.core.CubicBezierEasing(.2f, 0f, .2f, 1f))
                            )
                    ) {
                        SheetHeading("搜索", bottomPadding = 20.dp)
                        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
                        BasicTextField(
                            search,
                            { search = it },
                            Modifier.fillMaxWidth().height(50.dp)
                                .focusRequester(searchFocusRequester)
                                .onFocusChanged { sheetKeyboardUp = it.isFocused }
                                .shadow(4.dp, RoundedCornerShape(16.dp), ambientColor = Color.Black.copy(alpha = .03f), spotColor = Color.Black.copy(alpha = .03f))
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .padding(horizontal = 15.dp),
                            singleLine = true,
                            decorationBox = { inner ->
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                                    if (search.isEmpty()) Text("搜索本地视频...", color = MutedText, fontSize = 16.sp)
                                    inner()
                                }
                            },
                            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 16.sp, color = MainText)
                        )
                        val searchResults = remember(search, videos, seriesItemsForSearch, seriesTitleByVideoId) {
                            buildLibrarySearchResults(
                                query = search,
                                videos = videos,
                                seriesItems = seriesItemsForSearch,
                                seriesTitleByVideoId = seriesTitleByVideoId
                            )
                        }
                        searchResults.forEach { result ->
                            val video = when (result) {
                                is LibrarySearchResult.Series -> result.series.allVideos.firstOrNull()
                                is LibrarySearchResult.Video -> result.video
                            } ?: return@forEach
                            val series = (result as? LibrarySearchResult.Series)?.series
                            val displayTitle = series?.title ?: (result as? LibrarySearchResult.Video)?.seriesTitle ?: video.name
                            val episodeSubtitle = when (result) {
                                is LibrarySearchResult.Series -> "共 ${result.series.allVideos.size} 个视频"
                                is LibrarySearchResult.Video -> result.seriesTitle?.let { episodeCardSubtitleText(video, it) }
                            }
                            key(result.stableKey) {
                                var searchCardBounds by remember(result.stableKey) { mutableStateOf(Rect.Zero) }
                                AnimatedVisibility(
                                    visible = true,
                                    enter = fadeIn(tween(260, easing = androidx.compose.animation.core.CubicBezierEasing(.2f, 0f, .2f, 1f))) +
                                        androidx.compose.animation.slideInVertically(tween(260, easing = androidx.compose.animation.core.CubicBezierEasing(.2f, 0f, .2f, 1f))) { it / 10 }
                                ) {
                                    Surface(
                                        Modifier.fillMaxWidth().padding(top = 12.dp)
                                            .shadow(4.dp, RoundedCornerShape(16.dp), ambientColor = Color.Black.copy(alpha = .03f), spotColor = Color.Black.copy(alpha = .03f))
                                            .clip(RoundedCornerShape(16.dp))
                                            .onGloballyPositioned { searchCardBounds = it.boundsInRoot() }
                                            .pointerInput(result.stableKey) {
                                                detectTapGestures(
                                                    onTap = {
                                                        if (series != null) {
                                                            page = MainPage.LIBRARY
                                                            selectedLibrarySeries = series.copy(videos = series.allVideos)
                                                            showCategoryDrawer = false
                                                            sheet = SheetType.NONE
                                                            sheetVisibility = androidx.compose.animation.core.MutableTransitionState(false)
                                                        } else {
                                                            selected = video
                                                            sheet = SheetType.NONE
                                                            sheetVisibility = androidx.compose.animation.core.MutableTransitionState(false)
                                                            playVideo(video)
                                                        }
                                                    },
                                                    onLongPress = {
                                                        if (searchCardBounds != Rect.Zero) {
                                                            if (series != null) {
                                                                val fullSeries = series.copy(videos = series.allVideos)
                                                                contextMenuSeries = fullSeries
                                                                contextMenuFromSeriesCard = true
                                                                contextMenuGroupVideos = fullSeries.allVideos
                                                            } else {
                                                                contextMenuSeries = null
                                                                contextMenuFromSeriesCard = false
                                                                contextMenuGroupVideos = emptyList()
                                                            }
                                                            selected = video
                                                            pendingStandaloneRenameId = null
                                                            pendingSeriesTitleRenameKey = null
                                                            contextMenuStandaloneEntry = null
                                                            contextMenuFromRecords = false
                                                            contextMenuFromSearchResults = true
                                                            contextMenuNavigationBounds = null
                                                            contextMenuFabBounds = null
                                                            contextMenuRecordVideoBounds = null
                                                            contextMenuVideo = video
                                                            contextMenuBounds = searchCardBounds
                                                            contextMenuStartBounds = searchCardBounds
                                                            contextMenuFromSeriesDrawer = false
                                                            contextMenuOpen = true
                                                            showFab = false
                                                        }
                                                    }
                                                )
                                            },
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        shadowElevation = 0.dp
                                    ) {
                                        Row(
                                            Modifier.fillMaxWidth().padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Box(
                                                Modifier.size(width = 84.dp, height = 58.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(PosterBrush(video.bgIndex))
                                            ) {
                                                Thumbnail(video, Modifier.fillMaxSize())
                                            }
                                            Column(Modifier.weight(1f)) {
                                                VideoCardTitleWithEnglishFallback(
                                                    displayTitle,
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
                                                if (!episodeSubtitle.isNullOrBlank()) {
                                                    Text(
                                                        episodeSubtitle,
                                                        color = MutedText,
                                                        fontSize = 11.sp,
                                                        lineHeight = 16.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.padding(top = 2.dp)
                                                    )
                                                }
                                                val matchingDetailValues = if (series == null) videoLibraryDetailDisplayValues(video) else emptyList()
                                                if (matchingDetailValues.isNotEmpty()) {
                                                    Text(
                                                        matchingDetailValues.joinToString(" · "),
                                                        color = MutedText,
                                                        fontSize = 13.sp,
                                                        lineHeight = 19.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.padding(top = if (episodeSubtitle == null) 3.dp else 2.dp)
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
                    SheetType.RENAME -> Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                        SheetHeading(if (pendingSeriesTitleRenameKey != null) "修改合集标题" else "重命名")
                        Row(
                            Modifier.fillMaxWidth()
                                .height(52.dp)
                                .shadow(4.dp, RoundedCornerShape(16.dp), ambientColor = Color.Black.copy(alpha = .03f), spotColor = Color.Black.copy(alpha = .03f))
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surface),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BasicTextField(
                                editName,
                                { editName = it },
                                Modifier.fillMaxWidth()
                                    .onFocusChanged { sheetKeyboardUp = it.isFocused }
                                    .padding(horizontal = 16.dp),
                                singleLine = true,
                                textStyle = TextStyle(
                                    fontSize = 16.sp,
                                    lineHeight = 18.sp,
                                    color = MainText,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                                )
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        Box(
                            Modifier.fillMaxWidth()
                                .height(52.dp)
                                .shadow(4.dp, RoundedCornerShape(16.dp), ambientColor = Color.Black.copy(alpha = .03f), spotColor = Color.Black.copy(alpha = .03f))
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .noRippleClickable {
                                    val newName = editName.trim()
                                    if (newName.isEmpty()) notify("名称不能为空")
                                    else {
                                        val seriesKey = pendingSeriesTitleRenameKey
                                        if (seriesKey != null) {
                                            scope.launch {
                                                val renamed = runCatching { withContext(Dispatchers.IO) { repository.saveSeriesTitleOverride(seriesKey, newName) } }.getOrDefault(false)
                                                if (renamed) {
                                                    seriesTitleOverrides = seriesTitleOverrides + (seriesKey to newName)
                                                    selectedLibrarySeries = selectedLibrarySeries?.let { if (it.identityKey == seriesKey) it.copy(title = newName) else it }
                                                    contextMenuSeries = contextMenuSeries?.let { if (it.identityKey == seriesKey) it.copy(title = newName) else it }
                                                    notify("合集标题已更新")
                                                } else notify("修改合集标题失败，请重试")
                                            }
                                            pendingSeriesTitleRenameKey = null
                                        } else {
                                        val standaloneId = pendingStandaloneRenameId
                                        if (standaloneId != null) {
                                            scope.launch {
                                                val renamed = runCatching {
                                                    withContext(Dispatchers.IO) {
                                                        repository.renameStandaloneReview(standaloneId, newName)
                                                    }
                                                }.getOrDefault(false)
                                                if (renamed) {
                                                    reviewEntries = reviewEntries.map { entry ->
                                                        if (entry.id == standaloneId) entry.copy(title = newName) else entry
                                                    }
                                                    movieReviewEntries = movieReviewEntries.map { entry ->
                                                        if (entry.standaloneReviewId == standaloneId) entry.copy(title = newName) else entry
                                                    }
                                                } else {
                                                    notify("修改标题失败，请重试")
                                                }
                                            }
                                        } else {
                                            selected?.let { video ->
                                                scope.launch {
                                                    val updatedVideo = runCatching {
                                                        withContext(Dispatchers.IO) {
                                                            repository.rename(video.id, newName)
                                                        }
                                                    }.getOrNull()
                                                    if (updatedVideo != null) {
                                                        applyCachedVideoUpdates(listOf(updatedVideo))
                                                    } else {
                                                        notify("修改标题失败，请重试")
                                                    }
                                                }
                                            }
                                        }
                                        }
                                        pendingStandaloneRenameId = null
                                        sheet = SheetType.NONE
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("保存", color = MainText, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                    SheetType.MOVE -> {
                        val moveCategories = categories.filterNot { it == "全部分类" || it == "我的最爱" }
                        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                            SheetHeading("移动到分类", bottomPadding = 20.dp)
                            Column(
                                Modifier.fillMaxWidth()
                                    .weight(1f, fill = false)
                                    .verticalScroll(rememberScrollState())
                                    .padding(bottom = 24.dp)
                            ) {
                                moveCategories.forEachIndexed { index, cat ->
                                    SheetAction(cat, bottomPadding = if (index == moveCategories.lastIndex) 0.dp else 12.dp) {
                                        val targetIds = pendingMoveVideoIds.ifEmpty { listOfNotNull(selected?.id) }
                                        scope.launch {
                                            val updated = withContext(Dispatchers.IO) {
                                                targetIds.distinct().mapNotNull { id ->
                                                    val current = repository.videoById(id) ?: return@mapNotNull null
                                                    current.copy(category = cat).also(repository::update)
                                                }
                                            }
                                            applyCachedVideoUpdates(updated)
                                        }
                                        pendingMoveVideoIds = emptyList()
                                        sheet = SheetType.NONE
                                    }
                                }
                            }
                        }
                    }
                    SheetType.REVIEW_CREATE_OPTIONS -> Column(
                        Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SheetHeading("新增观影感想")
                        Box(
                            Modifier.fillMaxWidth().height(52.dp)
                                .shadow(4.dp, RoundedCornerShape(16.dp), ambientColor = Color.Black.copy(alpha = .03f), spotColor = Color.Black.copy(alpha = .03f))
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .noRippleClickable {
                                    selected = null
                                    editReviewId = null
                                    editReviewVideoId = null
                                    editReview = ""
                                    editRating = 0f
                                    editReviewTitle = ""
                                    editReviewCoverUri = null
                                    editReviewCoverPath = null
                                    reviewVideoSearch = ""
                                    parentSheet = SheetType.NONE
                                    allowReviewRating = false
                                    sheet = SheetType.REVIEW_VIDEO_PICKER
                                }
                                .padding(horizontal = 20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("关联视频", color = MainText, fontSize = 16.sp)
                        }
                        Box(
                            Modifier.fillMaxWidth().height(52.dp)
                                .shadow(4.dp, RoundedCornerShape(16.dp), ambientColor = Color.Black.copy(alpha = .03f), spotColor = Color.Black.copy(alpha = .03f))
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .noRippleClickable { startNewReview(null) }
                                .padding(horizontal = 20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("不关联视频", color = MainText, fontSize = 16.sp)
                        }
                    }
                    SheetType.NOTE -> Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                        SheetHeading(if (editStandaloneGroupId != null) { if (editReviewId == null) "新增感想" else "编辑感想" } else if (editSeriesKey != null) { if (editReviewId == null) "新增剧集感想" else "编辑剧集感想" } else if (editReviewVideoId == null) { if (editReviewId == null) "新增记录" else "编辑记录" } else { if (editReviewId == null) "新增观影感想" else "编辑观影感想" })
                        val linkedVideo = videos.firstOrNull { it.id == editReviewVideoId }
                        if (editReviewVideoId == null) {
                            if (editStandaloneGroupId != null) {
                                val parentTitle = reviewEntries.firstOrNull { it.id == editStandaloneGroupId }?.title?.ifBlank { "未命名" } ?: "未命名"
                                Text(
                                    parentTitle,
                                    color = MainText,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Normal,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
                                )
                                BasicTextField(
                                    editReview, { editReview = it },
                                    Modifier.fillMaxWidth().padding(bottom = 20.dp).height(120.dp)
                                        .onFocusChanged { sheetKeyboardUp = it.isFocused }
                                        .shadow(4.dp, RoundedCornerShape(16.dp), ambientColor = Color.Black.copy(alpha = .03f), spotColor = Color.Black.copy(alpha = .03f))
                                        .clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surface).padding(15.dp),
                                    decorationBox = { inner -> if (editReview.isEmpty()) Text("写下你的感想...", color = MutedText, fontSize = 16.sp); inner() },
                                    textStyle = TextStyle(fontSize = 16.sp, color = MainText, lineHeight = 24.sp)
                                )
                                val canSaveChild = editReview.isNotBlank()
                                Box(
                                    Modifier.fillMaxWidth().padding(top = 10.dp).height(52.dp)
                                        .shadow(if (canSaveChild) 4.dp else 0.dp, RoundedCornerShape(16.dp), ambientColor = Color.Black.copy(alpha = .03f), spotColor = Color.Black.copy(alpha = .03f))
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(if (canSaveChild) ActiveAccent else LocalFramePalette.current.secondarySurface)
                                        .then(if (canSaveChild) Modifier.noRippleClickable {
                                            val groupId = editStandaloneGroupId!!
                                            val savedReviewId = recordMutationCoordinator.saveStandaloneChild(
                                                reviewId = editReviewId,
                                                groupId = groupId,
                                                content = editReview
                                            )
                                            if (savedReviewId != null) {
                                                refreshReview(savedReviewId)
                                                sheet = SheetType.NONE
                                            }
                                        } else Modifier),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("保存记录", color = if (canSaveChild) Color.White else LocalFramePalette.current.tertiaryText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)))
                                }
                                if (editReviewId != null) {
                                    Box(Modifier.fillMaxWidth().padding(top = 12.dp).height(52.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surface).noRippleClickable {
                                        editReviewId?.let { id ->
                                            recordMutationCoordinator.deleteReview(id)
                                            reviewEntries = reviewEntries.filterNot { it.id == id }
                                        }
                                        sheet = SheetType.NONE
                                    }, contentAlignment = Alignment.Center) {
                                        Text("删除这条感想", color = LocalFramePalette.current.danger, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                                    }
                                }
                            } else if (editSeriesKey != null) {
                                Text(
                                    editReviewTitle.ifBlank { "剧集感想" },
                                    color = MainText,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
                                )
                                BasicTextField(
                                    editReview,
                                    { editReview = it },
                                    Modifier.fillMaxWidth().padding(bottom = 20.dp).height(120.dp)
                                        .onFocusChanged { sheetKeyboardUp = it.isFocused }
                                        .shadow(4.dp, RoundedCornerShape(16.dp), ambientColor = Color.Black.copy(alpha = .03f), spotColor = Color.Black.copy(alpha = .03f))
                                        .clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surface).padding(15.dp),
                                    decorationBox = { inner -> if (editReview.isEmpty()) Text("写下这部剧的感想...", color = MutedText, fontSize = 16.sp); inner() },
                                    textStyle = TextStyle(fontSize = 16.sp, color = MainText, lineHeight = 24.sp)
                                )
                                val canSaveSeriesReview = editReview.isNotBlank()
                                Box(
                                    Modifier.fillMaxWidth().padding(top = 10.dp).height(52.dp)
                                        .shadow(if (canSaveSeriesReview) 4.dp else 0.dp, RoundedCornerShape(16.dp), ambientColor = Color.Black.copy(alpha = .03f), spotColor = Color.Black.copy(alpha = .03f))
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(if (canSaveSeriesReview) ActiveAccent else LocalFramePalette.current.secondarySurface)
                                        .then(if (canSaveSeriesReview) Modifier.noRippleClickable {
                                            val savedReviewId = recordMutationCoordinator.saveStandalone(
                                                reviewId = editReviewId,
                                                title = editReviewTitle,
                                                content = editReview,
                                                rating = if (editReviewId != null) editRating else 0f,
                                                coverUri = editReviewCoverUri,
                                                coverPath = editReviewCoverPath,
                                                seriesKey = editSeriesKey
                                            )
                                            if (savedReviewId != null) {
                                                refreshReview(savedReviewId)
                                                sheet = SheetType.NONE
                                            }
                                        } else Modifier),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("保存感想", color = if (canSaveSeriesReview) Color.White else LocalFramePalette.current.tertiaryText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)))
                                }
                                if (editReviewId != null) {
                                    Box(Modifier.fillMaxWidth().padding(top = 12.dp).height(52.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surface).noRippleClickable {
                                        editReviewId?.let { id ->
                                            recordMutationCoordinator.deleteReview(id)
                                            reviewEntries = reviewEntries.filterNot { it.id == id }
                                        }
                                        sheet = SheetType.NONE
                                    }, contentAlignment = Alignment.Center) {
                                        Text("删除这条感想", color = LocalFramePalette.current.danger, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                                    }
                                }
                            } else {
                            val coverBitmap = remember(editReviewCoverPath, editReviewCoverUri) {
                                runCatching {
                                    when {
                                        editReviewCoverUri != null -> context.contentResolver.openInputStream(editReviewCoverUri!!)?.use { BitmapFactory.decodeStream(it) }
                                        editReviewCoverPath != null -> BitmapFactory.decodeFile(editReviewCoverPath)
                                        else -> null
                                    }
                                }.getOrNull()
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.Top) {
                                Box(
                                    Modifier.size(75.dp, 100.dp).clip(RoundedCornerShape(10.dp))
                                        .background(LocalFramePalette.current.secondarySurface)
                                        .noRippleClickable {
                                            reviewCoverPicker.launch(
                                                androidx.activity.result.PickVisualMediaRequest(
                                                    ActivityResultContracts.PickVisualMedia.ImageOnly
                                                )
                                            )
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (coverBitmap != null) Image(coverBitmap.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                    else Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                        Icon(Icons.Outlined.Image, null, tint = LocalFramePalette.current.tertiaryText, modifier = Modifier.size(22.dp))
                                        Text("添加封面", color = LocalFramePalette.current.tertiaryText, fontSize = 10.sp)
                                    }
                                }
                                Column(Modifier.weight(1f).height(100.dp), verticalArrangement = Arrangement.SpaceBetween) {
                                    BasicTextField(
                                        editReviewTitle,
                                        { editReviewTitle = it },
                                        Modifier.fillMaxWidth().heightIn(min = 42.dp)
                                            .shadow(4.dp, RoundedCornerShape(12.dp), ambientColor = Color.Black.copy(alpha = .03f), spotColor = Color.Black.copy(alpha = .03f))
                                            .clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surface).padding(11.dp),
                                        singleLine = true,
                                        decorationBox = { inner -> if (editReviewTitle.isEmpty()) Text("输入标题（选填）", color = MutedText, fontSize = 14.sp); inner() },
                                        textStyle = TextStyle(fontSize = 14.sp, color = MainText, fontWeight = FontWeight.Medium)
                                    )
                                }
                            }
                            Spacer(Modifier.height(16.dp))
                            BasicTextField(
                                editReview, { editReview = it },
                                Modifier.fillMaxWidth().padding(bottom = 20.dp).height(120.dp)
                                    .onFocusChanged { sheetKeyboardUp = it.isFocused }
                                    .shadow(4.dp, RoundedCornerShape(16.dp), ambientColor = Color.Black.copy(alpha = .03f), spotColor = Color.Black.copy(alpha = .03f))
                                    .clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surface).padding(15.dp),
                                decorationBox = { inner -> if (editReview.isEmpty()) Text("写下你的感想...", color = MutedText, fontSize = 16.sp); inner() },
                                textStyle = TextStyle(fontSize = 16.sp, color = MainText, lineHeight = 24.sp)
                            )
                            val canSaveStandalone = editReview.isNotBlank()
                            Box(
                                Modifier.fillMaxWidth().padding(top = 10.dp).height(52.dp)
                                    .shadow(if (canSaveStandalone) 4.dp else 0.dp, RoundedCornerShape(16.dp), ambientColor = Color.Black.copy(alpha = .03f), spotColor = Color.Black.copy(alpha = .03f))
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (canSaveStandalone) ActiveAccent else LocalFramePalette.current.secondarySurface)
                                    .then(if (canSaveStandalone) Modifier.noRippleClickable {
                                        val savedReviewId = recordMutationCoordinator.saveStandalone(
                                            reviewId = editReviewId,
                                            title = editReviewTitle,
                                            content = editReview,
                                            rating = if (editReviewId != null) editRating else 0f,
                                            coverUri = editReviewCoverUri,
                                            coverPath = editReviewCoverPath,
                                            seriesKey = editSeriesKey
                                        )
                                        if (savedReviewId != null) {
                                            refreshReview(savedReviewId)
                                            movieReviewEntries = movieReviewEntries.map { entry ->
                                                if (entry.standaloneReviewId == savedReviewId) entry.copy(title = editReviewTitle) else entry
                                            }
                                            sheet = SheetType.NONE
                                        }
                                    } else Modifier),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("保存记录", color = if (canSaveStandalone) Color.White else LocalFramePalette.current.tertiaryText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)))
                            }
                            if (editReviewId != null) {
                                Box(Modifier.fillMaxWidth().padding(top = 12.dp).height(52.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surface).noRippleClickable {
                                    editReviewId?.let { id ->
                                        recordMutationCoordinator.deleteReview(id)
                                        reviewEntries = reviewEntries.filterNot { it.id == id || it.standaloneGroupId == id }
                                        movieReviewEntries = movieReviewEntries.filterNot { it.standaloneReviewId == id }
                                    }
                                    sheet = SheetType.NONE
                                }, contentAlignment = Alignment.Center) {
                                    Text("删除这条感想", color = LocalFramePalette.current.danger, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                            }
                        } else {
                        if (editReviewId == null && showReviewVideoActions) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(20.dp)
                            ) {
                                Box(
                                    Modifier.weight(1f).height(48.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(if (linkedVideo != null) ActiveAccent else MaterialTheme.colorScheme.surface)
                                        .noRippleClickable {
                                            reviewVideoSearch = ""
                                            sheet = SheetType.REVIEW_VIDEO_PICKER
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        linkedVideo?.let { displayVideoName(it.name) } ?: "关联视频",
                                        color = if (linkedVideo != null) Color.White else MainText,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Normal,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)
                                    )
                                }
                                Box(
                                    Modifier.weight(1f).height(48.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(if (linkedVideo == null) ActiveAccent else MaterialTheme.colorScheme.surface)
                                        .noRippleClickable {
                                            editReviewVideoId = null
                                            selected = null
                                            editRating = 0f
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        "不关联视频",
                                        color = if (linkedVideo == null) Color.White else MainText,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                            Spacer(Modifier.height(16.dp))
                        } else if (linkedVideo != null) {
                            VideoCardTitleWithEnglishFallback(
                                linkedVideo.name,
                                color = MainText,
                                fontSize = 14.sp,
                                englishFontSize = 12.sp,
                                englishColor = MutedText,
                                fontWeight = FontWeight.Normal,
                                maxLines = 1,
                                showEnglish = true,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(16.dp))
                        }
                        BasicTextField(editReview, { editReview = it }, Modifier.fillMaxWidth().padding(bottom = 20.dp).height(120.dp).onFocusChanged { sheetKeyboardUp = it.isFocused }.shadow(4.dp, RoundedCornerShape(16.dp), ambientColor = Color.Black.copy(alpha = .03f), spotColor = Color.Black.copy(alpha = .03f)).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surface).padding(15.dp), decorationBox = { inner -> if (editReview.isEmpty()) Text("写下你此刻的观影感受...", color = MutedText, fontSize = 16.sp); inner() }, textStyle = TextStyle(fontSize = 16.sp, color = MainText, lineHeight = 24.sp))
                        Box(Modifier.fillMaxWidth().padding(top = 10.dp).height(52.dp).shadow(4.dp, RoundedCornerShape(16.dp), ambientColor = Color.Black.copy(alpha = .03f), spotColor = Color.Black.copy(alpha = .03f)).clip(RoundedCornerShape(16.dp)).background(ActiveAccent).noRippleClickable {
                            if (editReview.isBlank()) {
                                notify("先写下一些感想再保存")
                            } else {
                                val savedReviewId = recordMutationCoordinator.saveVideoReview(
                                    reviewId = editReviewId,
                                    videoId = editReviewVideoId,
                                    content = editReview,
                                    rating = if (editReviewId != null) editRating else 0f
                                )
                                if (savedReviewId != null) {
                                    editReviewVideoId?.let { videoId ->
                                        restoreRecordCard(videoId)
                                        refreshVideo(videoId)
                                    }
                                    refreshReview(savedReviewId)
                                }
                                sheet = SheetType.NONE
                            }
                        }, contentAlignment = Alignment.Center) {
                            Text("保存记录", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)))
                        }
                        if (editReviewId != null) {
                            Box(
                                Modifier.fillMaxWidth().padding(top = 12.dp).height(52.dp)
                                    .shadow(4.dp, RoundedCornerShape(16.dp), ambientColor = Color.Black.copy(alpha = .03f), spotColor = Color.Black.copy(alpha = .03f))
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .noRippleClickable {
                                        editReviewId?.let { id ->
                                            recordMutationCoordinator.deleteReview(id)
                                            reviewEntries = reviewEntries.filterNot { it.id == id }
                                        }
                                        sheet = SheetType.NONE
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text("删除这条感想", color = LocalFramePalette.current.danger, fontSize = 16.sp, fontWeight = FontWeight.Medium, style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)))
                            }
                        }
                        }
                    }
                    SheetType.REVIEW_VIDEO_PICKER -> Column(
                        Modifier.fillMaxWidth().padding(horizontal = 20.dp)
                            .animateContentSize(tween(320, easing = androidx.compose.animation.core.CubicBezierEasing(.2f, 0f, .2f, 1f)))
                    ) {
                        SheetHeading("关联到")
                        BasicTextField(
                            reviewVideoSearch,
                            { reviewVideoSearch = it },
                            Modifier.fillMaxWidth().heightIn(min = 50.dp)
                                .onFocusChanged { sheetKeyboardUp = it.isFocused }
                                .shadow(4.dp, RoundedCornerShape(16.dp), ambientColor = Color.Black.copy(alpha = .03f), spotColor = Color.Black.copy(alpha = .03f))
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                
                                .padding(15.dp),
                            singleLine = true,
                            decorationBox = { inner ->
                                if (reviewVideoSearch.isEmpty()) Text("搜索要关联的视频...", color = MutedText, fontSize = 16.sp)
                                inner()
                            },
                            textStyle = TextStyle(fontSize = 16.sp, color = MainText)
                        )
                        val query = reviewVideoSearch.trim()
                        val matchingVideos = remember(query, videos) {
                            if (query.isBlank()) emptyList() else videos.filter {
                                matchesVideoFilenameSearch(it, query)
                            }.take(30)
                        }
                        matchingVideos.forEach { video ->
                            key("review_link_${video.id}") {
                                AnimatedVisibility(
                                    visible = true,
                                    enter = fadeIn(tween(260, easing = androidx.compose.animation.core.CubicBezierEasing(.2f, 0f, .2f, 1f))) +
                                        slideInVertically(tween(260, easing = androidx.compose.animation.core.CubicBezierEasing(.2f, 0f, .2f, 1f))) { it / 10 }
                                ) {
                                    Surface(
                                        Modifier.fillMaxWidth().padding(top = 12.dp)
                                            .shadow(4.dp, RoundedCornerShape(16.dp), ambientColor = Color.Black.copy(alpha = .03f), spotColor = Color.Black.copy(alpha = .03f))
                                            .clip(RoundedCornerShape(16.dp))
                                            .noRippleClickable {
                                                editReviewVideoId = video.id
                                                editRating = 0f
                                                reviewVideoSearch = ""
                                                parentSheet = SheetType.NONE
                                                sheet = SheetType.NOTE
                                            },
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        shadowElevation = 0.dp
                                    ) {
                                        Row(
                                            Modifier.fillMaxWidth().padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Box(
                                                Modifier.size(width = 84.dp, height = 58.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(PosterBrush(video.bgIndex))
                                            ) { Thumbnail(video, Modifier.fillMaxSize()) }
                                            VideoCardTitleWithEnglishFallback(
                                                video.name,
                                                color = MainText,
                                                fontSize = 15.sp,
                                                englishFontSize = 13.sp,
                                                englishColor = MutedText,
                                                fontWeight = FontWeight.Medium,
                                                lineHeight = 21.sp,
                                                maxLines = 1,
                                                showEnglish = true,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    SheetType.CLEAR_RECENT -> SheetContent("清空播放记录？") {
                        Text("只清除观看进度，不会删除片库中的视频。", fontSize = 14.sp, lineHeight = 21.sp, color = MutedText, modifier = Modifier.padding(bottom = 12.dp))
                        SheetAction("确认清空", danger = true, bottomPadding = 0.dp) {
                            repository.clearRecent()
                            videos = videos.map { it.copy(lastPlayedAt = 0L) }
                            if (recordsDataLoaded) {
                                recordVideos = recordVideos.map { it.copy(lastPlayedAt = 0L) }
                            }
                            refreshWeeklyWatchTime()
                            sheet = SheetType.NONE
                        }
                    }
                    SheetType.CLEAR_DATA -> Unit
                    SheetType.DELETE_RECENT -> SheetContent("删除这条播放记录？") {
                        SheetAction("删除播放记录", danger = true, bottomPadding = 0.dp) { selected?.let { repository.deleteRecent(it.id); refreshVideo(it.id) }; refreshWeeklyWatchTime(); sheet = SheetType.NONE }
                    }
                    SheetType.HIDE_RECORD_CARD -> SheetContent("隐藏这部作品的记录卡片？") {
                        SheetAction("隐藏记录卡片", danger = true, bottomPadding = 0.dp) {
                            pendingRecordCardHideId?.let { videoId ->
                                recordMutationCoordinator.hideVideoRecordCards(pendingRecordCardWorkVideoIds + videoId, recordCardVisibilityState)
                            }
                            pendingRecordCardHideId = null
                            pendingRecordCardWorkVideoIds = emptyList()
                            sheet = SheetType.NONE
                        }
                    }
                    SheetType.DELETE_RECORD_DATA -> SheetContent("彻底删除这部作品的记录？") {
                        Text(
                            "将永久删除这部作品各集的评分、随记和影评，且无法恢复。影片详情、原视频文件和观看进度会保留。",
                            fontSize = 14.sp,
                            lineHeight = 21.sp,
                            color = MutedText,
                            modifier = Modifier.padding(bottom = 16.dp)
                        )
                        SheetActionPair(
                            confirmText = "彻底删除",
                            cancelText = "取消",
                            confirmDanger = true,
                            confirmOnRight = true,
                            onConfirm = {
                                val affectedVideoIds = pendingRecordCardWorkVideoIds + listOfNotNull(pendingRecordCardHideId)
                                recordMutationCoordinator.deleteVideoRecordCards(affectedVideoIds, recordCardVisibilityState)
                                pendingRecordCardHideId = null
                                pendingRecordCardWorkVideoIds = emptyList()
                                reviewEntries = reviewEntries.filterNot { it.videoId in affectedVideoIds }
                                movieReviewEntries = movieReviewEntries.filterNot {
                                    it.standaloneReviewId == null && it.videoId in affectedVideoIds
                                }
                                affectedVideoIds.forEach(::refreshVideo)
                                sheet = SheetType.NONE
                            },
                            onCancel = {
                                pendingRecordCardHideId = null
                                pendingRecordCardWorkVideoIds = emptyList()
                                sheet = SheetType.NONE
                            }
                        )
                    }
                    SheetType.DELETE_LOCAL_VIDEO -> SheetContent("删除本地视频？") {
                        Text(
                            "将从手机存储中永久删除原始视频文件。影片评分、随记、影评、详情、封面和观看记录都会保留；删除后无法继续播放或跳转到时间点。",
                            fontSize = 14.sp,
                            lineHeight = 21.sp,
                            color = MutedText,
                            modifier = Modifier.padding(bottom = 16.dp)
                        )
                        SheetActionPair(
                            confirmText = "删除本地视频",
                            cancelText = "取消",
                            confirmDanger = true,
                            confirmOnRight = true,
                            onConfirm = {
                                val videoId = pendingLocalVideoDeleteId
                                if (videoId != null) {
                                    if (repository.hasVideoFolderSource(videoId)) {
                                        if (!repository.hasWritableVideoFolderSource(videoId)) {
                                            pendingLocalVideoDeleteId = null
                                            notify("扫描文件夹未保留写入权限，请重新选择该文件夹后再试")
                                        } else if (repository.deleteFolderVideo(videoId)) {
                                            if (repository.markLocalVideoDeleted(videoId)) {
                                                pendingLocalVideoDeleteId = null
                                                refreshVideo(videoId)
                                                notify("本地视频已删除，观影记录已保留")
                                            } else {
                                                pendingLocalVideoDeleteId = null
                                                notify("原视频已删除，但记录状态更新失败")
                                            }
                                        } else {
                                            pendingLocalVideoDeleteId = null
                                            notify("无法通过已授权文件夹删除原视频，记录未更改")
                                        }
                                    } else {
                                        val mediaUri = repository.mediaStoreUriForVideo(videoId)
                                        if (mediaUri != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                            try {
                                                val request = MediaStore.createDeleteRequest(context.contentResolver, listOf(mediaUri))
                                                localVideoDeleteLauncher.launch(IntentSenderRequest.Builder(request.intentSender).build())
                                            } catch (error: Exception) {
                                                pendingLocalVideoDeleteId = null
                                                Log.e("Frame", "Unable to request MediaStore delete authorization", error)
                                                notify("无法请求系统删除授权：${error.javaClass.simpleName}")
                                            }
                                        } else if (mediaUri != null && Build.VERSION.SDK_INT == Build.VERSION_CODES.Q) {
                                            try {
                                                val deleted = context.contentResolver.delete(mediaUri, null, null) > 0
                                                if (deleted) {
                                                    if (repository.markLocalVideoDeleted(videoId)) {
                                                        pendingLocalVideoDeleteId = null
                                                        refreshVideo(videoId)
                                                        notify("本地视频已删除，观影记录已保留")
                                                    } else {
                                                        pendingLocalVideoDeleteId = null
                                                        notify("原视频已删除，但记录状态更新失败")
                                                    }
                                                } else {
                                                    pendingLocalVideoDeleteId = null
                                                    notify("未能删除本地视频")
                                                }
                                            } catch (error: RecoverableSecurityException) {
                                                localVideoDeleteLauncher.launch(
                                                    IntentSenderRequest.Builder(error.userAction.actionIntent.intentSender).build()
                                                )
                                            } catch (error: Exception) {
                                                pendingLocalVideoDeleteId = null
                                                Log.e("Frame", "Unable to delete MediaStore video", error)
                                                notify("无法删除本地视频")
                                            }
                                        } else if (repository.hasWritableDirectDocument(videoId)) {
                                            if (repository.deleteDirectDocument(videoId)) {
                                                if (repository.markLocalVideoDeleted(videoId)) {
                                                    pendingLocalVideoDeleteId = null
                                                    refreshVideo(videoId)
                                                    notify("本地视频已删除，观影记录已保留")
                                                } else {
                                                    pendingLocalVideoDeleteId = null
                                                    notify("原视频已删除，但记录状态更新失败")
                                                }
                                            } else {
                                                pendingLocalVideoDeleteId = null
                                                notify("文件提供方未能删除原视频，记录未更改")
                                            }
                                        } else {
                                            pendingLocalVideoDeleteId = null
                                            notify("该文件未授予直接删除权限。请重新导入时通过文件选择器授予写入权限，或扫描所在文件夹后再删除")
                                        }
                                    }
                                }
                                sheet = SheetType.NONE
                            },
                            onCancel = {
                                pendingLocalVideoDeleteId = null
                                sheet = SheetType.NONE
                            }
                        )
                    }
                    SheetType.HIDE_STANDALONE_RECORD -> SheetContent("隐藏这张记录卡片？") {
                        SheetAction("隐藏记录卡片", danger = true, bottomPadding = 0.dp) {
                            pendingStandaloneRecordId?.let { id ->
                                recordMutationCoordinator.hideStandaloneRecordCard(id, recordCardVisibilityState)
                            }
                            pendingStandaloneRecordId = null
                            sheet = SheetType.NONE
                        }
                    }
                    SheetType.DELETE_STANDALONE_RECORD -> SheetContent("彻底删除这张记录卡片？") {
                        Text(
                            "将永久删除这张卡片、卡片内的随记和关联影评，且无法恢复。",
                            fontSize = 14.sp,
                            lineHeight = 21.sp,
                            color = MutedText,
                            modifier = Modifier.padding(bottom = 16.dp)
                        )
                        SheetActionPair(
                            confirmText = "删除",
                            cancelText = "取消",
                            confirmDanger = true,
                            confirmOnRight = true,
                            onConfirm = {
                                pendingStandaloneRecordId?.let { id ->
                                    recordMutationCoordinator.deleteReview(id)
                                    reviewEntries = reviewEntries.filterNot { it.id == id || it.standaloneGroupId == id }
                                    movieReviewEntries = movieReviewEntries.filterNot { it.standaloneReviewId == id }
                                }
                                pendingStandaloneRecordId = null
                                sheet = SheetType.NONE
                            },
                            onCancel = {
                                pendingStandaloneRecordId = null
                                sheet = SheetType.NONE
                            }
                        )
                    }
                    SheetType.DELETE_MOVIE_REVIEW -> SheetContent("删除这篇影评？") {
                        Text("删除后无法恢复，但不会影响作品评分和随记。", fontSize = 14.sp, lineHeight = 21.sp, color = MutedText, modifier = Modifier.padding(bottom = 16.dp))
                        SheetActionPair(
                            confirmText = "删除",
                            cancelText = "取消",
                            confirmDanger = true,
                            confirmOnRight = true,
                            onConfirm = {
                                selectedMovieReviewId?.let { id ->
                                    repository.deleteMovieReview(id)
                                    movieReviewEntries = movieReviewEntries.filterNot { it.id == id }
                                }
                                sheet = SheetType.NONE
                                closeMovieReviewPages()
                            },
                            onCancel = { sheet = SheetType.NONE }
                        )
                    }
                    SheetType.DELETE_CATEGORY -> SheetContent("确定删除该分类？") {
                        SheetAction("删除该分类", danger = true, bottomPadding = 0.dp) {
                            val target = pendingCategoryDelete
                            if (target != null) {
                                val remainingCategories = categories - target
                                categories = remainingCategories
                                repository.saveCategories(remainingCategories)
                                val updated = videos.filter { it.category == target }
                                    .map { it.copy(category = "全部分类") }
                                updated.forEach(repository::update)
                                applyCachedVideoUpdates(updated)
                                if (category == target) category = "全部"
                                pendingCategoryDelete = null
                            }
                            sheet = SheetType.NONE
                        }
                    }
                    SheetType.NEW_CATEGORY -> Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                        SheetHeading("新建分类")
                        BasicTextField(
                            value = newCategoryName,
                            onValueChange = { newCategoryName = it },
                            modifier = Modifier.fillMaxWidth().height(52.dp)
                                .onFocusChanged { sheetKeyboardUp = it.isFocused }
                                .shadow(4.dp, RoundedCornerShape(16.dp), ambientColor = Color.Black.copy(alpha = .03f), spotColor = Color.Black.copy(alpha = .03f))
                                .clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surface).padding(horizontal = 20.dp),
                            singleLine = true,
                            decorationBox = { inner ->
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                                    if (newCategoryName.isEmpty()) Text("输入分类名称", color = MutedText, fontSize = 16.sp)
                                    inner()
                                }
                            },
                            textStyle = TextStyle(fontSize = 16.sp, lineHeight = 18.sp, color = MainText, platformStyle = PlatformTextStyle(includeFontPadding = false))
                        )
                        Spacer(Modifier.height(12.dp))
                        SheetActionPair(
                            confirmOnRight = true,
                            confirmTheme = true,
                            spacing = 12.dp,
                            onConfirm = {
                                val name = newCategoryName.trim()
                                when {
                                    name.isEmpty() -> notify("分类名称不能为空")
                                    name in categories -> notify("分类名称已存在")
                                    else -> {
                                        val updatedCategories = if (categories.lastOrNull() == "全部分类") categories.dropLast(1) + name + "全部分类" else categories + name
                                        categories = updatedCategories
                                        repository.saveCategories(updatedCategories)
                                        newCategoryName = ""
                                        sheet = SheetType.NONE
                                    }
                                }
                            },
                            onCancel = {
                                newCategoryName = ""
                                sheet = SheetType.NONE
                            }
                        )
                    }
                    SheetType.VIDEO_DETAILS -> {
                        val detailVideo = if (videoDetailsStandaloneReviewId != null) videoDetailsTarget
                            else videos.firstOrNull { it.id == videoDetailsTarget?.id } ?: videoDetailsTarget
                        if (detailVideo != null) {
                            val detailGroup = remember(videoDetailsGroupVideos, videos, videoDetailsStandaloneReviewId) {
                                if (videoDetailsStandaloneReviewId != null) videoDetailsGroupVideos
                                else videoDetailsGroupVideos.map { item -> videos.firstOrNull { it.id == item.id } ?: item }
                            }
                            val detailIndex = detailGroup.indexOfFirst { it.id == detailVideo.id }
                            val previousDetailVideo = detailGroup.getOrNull(detailIndex - 1)
                            val nextDetailVideo = detailGroup.getOrNull(detailIndex + 1)
                            val swipeOffset = videoDetailsSwipeOffset.value
                            val swipeNeighbor = if (swipeOffset < 0f) nextDetailVideo else previousDetailVideo
                            val videoDetailsSwipeGapPx = with(LocalDensity.current) { (LocalConfiguration.current.screenWidthDp.dp * 0.06f).toPx() }
                            val swipeNeighborBaseOffset = if (swipeOffset < 0f) videoDetailsSwipeWidthPx + videoDetailsSwipeGapPx else -videoDetailsSwipeWidthPx - videoDetailsSwipeGapPx
                            val swipeVelocityThreshold = with(LocalDensity.current) { 900.dp.toPx() }
                            val details = videoDetailsDraft
                            val detailTextStyle = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 14.sp, lineHeight = 20.sp, color = MainText, letterSpacing = 0.sp, platformStyle = PlatformTextStyle(includeFontPadding = false))
                            val detailScrollState = rememberScrollState()
                            val detailPosterScrollState = key(detailVideo.id) { rememberScrollState() }
                            LaunchedEffect(detailVideo.id) { detailScrollState.scrollTo(0) }
                            val detailImeState = rememberVideoDetailsImeState(videoDetailsCardBottomPx) {
                                sheetKeyboardUp = it
                            }
                            val detailImeBottomPadding = detailImeState.bottomPadding
                            val detailLabelStyle = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 14.sp, lineHeight = 20.sp, color = MutedText, letterSpacing = 0.sp, platformStyle = PlatformTextStyle(includeFontPadding = false))
                            Box(
                                Modifier.fillMaxSize()
                                    .onGloballyPositioned { videoDetailsCardBottomPx = it.positionInWindow().y + it.size.height }
                                    .onSizeChanged { videoDetailsSwipeWidthPx = it.width.toFloat() }
                                    .videoDetailsSwipeGestures(
                                        videoId = detailVideo.id,
                                        editing = videoDetailsEditing,
                                        settling = videoDetailsSwipeSettling,
                                        groupVideos = detailGroup,
                                        swipeWidthPx = videoDetailsSwipeWidthPx,
                                        swipeGapPx = videoDetailsSwipeGapPx,
                                        velocityThreshold = swipeVelocityThreshold,
                                        swipeOffset = videoDetailsSwipeOffset,
                                        scope = scope,
                                        onSettlingChanged = { videoDetailsSwipeSettling = it },
                                        onVideoSelected = { target ->
                                            val targetSeries = videoDetailsSeriesByRepresentativeId[target.id]
                                            if (targetSeries != null) {
                                                openSeriesDetails(
                                                    targetSeries,
                                                    navigationVideos = videoDetailsGroupVideos,
                                                    navigationSeriesByRepresentativeId = videoDetailsSeriesByRepresentativeId
                                                )
                                            } else {
                                                val latest = videos.firstOrNull { it.id == target.id } ?: target
                                                videoDetailsSeriesKey = null
                                                videoDetailsSeriesTitle = null
                                                videoDetailsSeriesDetailsJson = null
                                                videoDetailsTarget = latest
                                                videoDetailsDraft = VideoDetailsDraft.fromJson(latest.detailsJson)
                                            }
                                            videoDetailsTagInput = ""
                                        }
                                    )
                            ) {
                                if (swipeNeighbor != null && kotlin.math.abs(swipeOffset) > .5f) {
                                    val swipeNeighborSeries = videoDetailsSeriesByRepresentativeId[swipeNeighbor.id]
                                    VideoDetailsSwipePreview(
                                        video = swipeNeighbor,
                                        detailsJson = if (swipeNeighborSeries != null) {
                                            videoDetailsSeriesDetailsByIdentityKey[swipeNeighborSeries.identityKey]
                                        } else {
                                            swipeNeighbor.detailsJson
                                        },
                                        modifier = Modifier.offset { androidx.compose.ui.unit.IntOffset((swipeNeighborBaseOffset + swipeOffset).roundToInt(), 0) }.fillMaxSize(),
                                        posterBackground = PosterBrush(swipeNeighbor.bgIndex),
                                        surfaceColor = MaterialTheme.colorScheme.surface,
                                        mainTextColor = MainText,
                                        mutedTextColor = MutedText,
                                        accentColor = ActiveAccent,
                                        dividerColor = LocalFramePalette.current.divider.copy(alpha = .65f),
                                        secondarySurfaceColor = LocalFramePalette.current.secondarySurface,
                                        posterContent = { item, modifier ->
                                            Thumbnail(item, modifier, contentScale = ContentScale.FillWidth)
                                        },
                                        titleContent = { name, modifier ->
                                            val seriesTitle = videoDetailsSeriesByRepresentativeId[swipeNeighbor.id]?.title
                                            VideoCardTitleWithEnglishFallback(
                                                seriesTitle ?: name,
                                                modifier = modifier,
                                                fontSize = 20.sp,
                                                color = MainText,
                                                englishFontSize = 16.sp,
                                                englishColor = MutedText,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = Int.MAX_VALUE,
                                                showEnglish = true,
                                                lineHeight = 26.sp,
                                                englishSpacing = 2.dp
                                            )
                                        }
                                    )
                                }
                                Column(Modifier.offset { androidx.compose.ui.unit.IntOffset(swipeOffset.roundToInt(), 0) }.fillMaxSize()) {
                                VideoDetailsCard {
                                    Box(Modifier.fillMaxWidth().height(184.dp).clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)).background(PosterBrush(detailVideo.bgIndex)).verticalScroll(detailPosterScrollState)) {
                                        key(detailVideo.id) { Thumbnail(detailVideo, Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth) }
                                    }
                                    VideoDetailsToolbar(
                                        editing = videoDetailsEditing,
                                        mutedTextColor = MutedText,
                                        accentColor = ActiveAccent,
                                        onCancel = {
                                            videoDetailsDraft = VideoDetailsDraft.fromJson(if (videoDetailsSeriesKey != null) videoDetailsSeriesDetailsJson else detailVideo.detailsJson)
                                            videoDetailsTagInput = ""
                                            videoDetailsEditing = false
                                            sheetKeyboardUp = false
                                        },
                                        onSave = {
                                            val json = VideoDetailsDraft.toJson(videoDetailsDraft)
                                            val standaloneId = videoDetailsStandaloneReviewId
                                            val seriesKey = videoDetailsSeriesKey
                                            if (seriesKey != null) {
                                                scope.launch {
                                                    val saved = withContext(Dispatchers.IO) { repository.saveSeriesDetails(seriesKey, json) }
                                                    if (saved) {
                                                        videoDetailsSeriesDetailsJson = json
                                                        notify("合集详情已保存")
                                                    } else notify("保存合集详情失败")
                                                }
                                            } else if (standaloneId != null) {
                                                recordMutationCoordinator.updateStandaloneReviewDetails(standaloneId, json)
                                                reviewEntries = reviewEntries.map { entry ->
                                                    if (entry.id == standaloneId) entry.copy(detailsJson = json) else entry
                                                }
                                            } else {
                                                scope.launch {
                                                    val updatedDetail = withContext(Dispatchers.IO) {
                                                        val latest = repository.videoById(detailVideo.id) ?: return@withContext null
                                                        latest.copy(detailsJson = json).also(repository::update)
                                                    }
                                                    if (updatedDetail != null) {
                                                        applyCachedVideoUpdates(listOf(updatedDetail))
                                                        videoDetailsTarget = updatedDetail
                                                    }
                                                }
                                            }
                                            if (videoDetailsStandaloneReviewId != null) {
                                                videoDetailsTarget = detailVideo.copy(detailsJson = json)
                                            }
                                            videoDetailsTagInput = ""
                                            videoDetailsEditing = false
                                            sheetKeyboardUp = false
                                        },
                                        onEdit = { videoDetailsEditing = true }
                                    )
                                    Column(Modifier.weight(1f).fillMaxWidth().padding(bottom = detailImeBottomPadding).verticalScroll(detailScrollState).padding(horizontal = 18.dp).padding(bottom = 24.dp)) {
                                        VideoCardTitleWithEnglishFallback(name = videoDetailsSeriesTitle ?: detailVideo.name, modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                                            fontSize = 20.sp, color = MainText, englishFontSize = 16.sp, englishColor = MutedText,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = Int.MAX_VALUE, showEnglish = true, lineHeight = 26.sp, englishSpacing = 2.dp)
                                        Spacer(Modifier.fillMaxWidth().height(0.5.dp).background(LocalFramePalette.current.divider.copy(alpha = 0.65f)))
                                        Spacer(Modifier.height(8.dp))

                                        VideoDetailsFields(
                                            details = details,
                                            editing = videoDetailsEditing,
                                            tagInput = videoDetailsTagInput,
                                            textStyle = detailTextStyle,
                                            labelStyle = detailLabelStyle,
                                            mutedTextColor = MutedText,
                                            secondarySurfaceColor = LocalFramePalette.current.secondarySurface,
                                            onFieldChanged = { field, value ->
                                                videoDetailsDraft = when (field) {
                                                    "类型" -> videoDetailsDraft.copy(genre = value)
                                                    "制作" -> videoDetailsDraft.copy(production = value)
                                                    else -> videoDetailsDraft.copy(platform = value)
                                                }
                                            },
                                            onTipsChanged = { videoDetailsDraft = videoDetailsDraft.copy(tips = it) },
                                            onTagInputChanged = { value ->
                                                if (value.any { it.isWhitespace() }) {
                                                    val tag = value.trim().removePrefix("#")
                                                    if (tag.isNotEmpty() && tag !in videoDetailsDraft.tags.orEmpty()) {
                                                        videoDetailsDraft = videoDetailsDraft.copy(tags = videoDetailsDraft.tags.orEmpty() + tag)
                                                    }
                                                    videoDetailsTagInput = ""
                                                } else {
                                                    videoDetailsTagInput = value
                                                }
                                            },
                                            onTagRemoved = { tag ->
                                                videoDetailsDraft = videoDetailsDraft.copy(tags = videoDetailsDraft.tags.orEmpty() - tag)
                                            },
                                            onFocusChanged = detailImeState.onFocusChanged
                                        )

                                    }
                                }
                                }
                            }
                        }
                    }
                    SheetType.NONE -> Unit
                }
                }
                    }
                }
            }
            }
        }

            if (playing == null) {
    Box(Modifier.fillMaxSize().zIndex(if (sheet == SheetType.DELETE_CATEGORY || sheet == SheetType.NEW_CATEGORY) 2f else 10f)) {
            LibraryCategoryDrawer(
                visible = showCategoryDrawer,
                videos = videos,
                categories = categories,
                selectedCategory = category,
                editMode = categoryEditMode,
                editingCategoryName = editingCategoryName,
                editingCategoryDraft = editingCategoryDraft,
                renameFocusRequester = categoryRenameFocusRequester,
                onBackdropClick = {
                    showCategoryDrawer = false
                    categoryEditMode = false
                    editingCategoryName = null
                },
                onToggleEditMode = {
                    categoryEditMode = !categoryEditMode
                    editingCategoryName = null
                },
                onNewCategory = {
                    newCategoryName = ""
                    sheet = SheetType.NEW_CATEGORY
                },
                onSelectCategory = {
                    category = it
                    showCategoryDrawer = false
                },
                onReorderCategories = { reordered ->
                    categories = reordered
                    repository.saveCategories(reordered)
                },
                onEditingCategoryDraftChange = { editingCategoryDraft = it },
                onStartRename = { value ->
                    editingCategoryName = value
                    editingCategoryDraft = value
                },
                onSaveRename = { value, draft ->
                    val renamed = draft.trim()
                    when {
                        renamed.isEmpty() -> notify("分类名称不能为空")
                        renamed != value && renamed in categories -> notify("分类名称已存在")
                        else -> {
                            val renamedCategories = categories.map { if (it == value) renamed else it }
                            categories = renamedCategories
                            repository.saveCategories(renamedCategories)
                            val updated = videos.filter { it.category == value }
                                .map { it.copy(category = renamed) }
                            updated.forEach(repository::update)
                            applyCachedVideoUpdates(updated)
                            if (category == value) category = renamed
                            editingCategoryName = null
                            editingCategoryDraft = ""
                        }
                    }
                },
                onCancelRename = {
                    editingCategoryName = null
                    editingCategoryDraft = ""
                },
                onDeleteCategory = {
                    pendingCategoryDelete = it
                    sheet = SheetType.DELETE_CATEGORY
                }
            )
            LibrarySeriesDrawer(
                series = if (page == MainPage.LIBRARY) selectedLibrarySeries else null,
                contextMenuVideoId = if (contextMenuFromSeriesDrawer) contextMenuVideo?.id else null,
                onDismiss = { selectedLibrarySeries = null },
                onPlay = { video ->
                    selectedLibrarySeries = null
                    selected = video
                    playVideo(video)
                },
                onLongVideo = { item, bounds ->
                    selected = item
                    pendingStandaloneRenameId = null
                    contextMenuStandaloneEntry = null
                    contextMenuFromRecords = false
                    contextMenuFromSearchResults = false
                    contextMenuFromSeriesDrawer = true
                    contextMenuFromSeriesCard = false
                    contextMenuSeries = null
                    contextMenuRecordVideoBounds = null
                    contextMenuGroupVideos = selectedLibrarySeries?.videos ?: videos
                    contextMenuVideo = item
                    contextMenuBounds = bounds
                    contextMenuStartBounds = bounds
                    contextMenuOpen = true
                    showFab = false
                }
            )

            if (showNestedCategorySheet) {
                Box(Modifier.fillMaxSize().zIndex(2f)) {
                    Box(
                        Modifier.fillMaxSize()
                            .background(Color.Black.copy(alpha = .28f))
                            .noRippleClickable { sheet = SheetType.NONE }
                    )
                    Column(
                        Modifier.align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .imePadding()
                            .heightIn(max = LocalConfiguration.current.screenHeightDp.dp * .85f)
                            .shadow(10.dp, RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp), ambientColor = Color.Black.copy(alpha = .10f), spotColor = Color.Black.copy(alpha = .10f))
                            .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                            .background(PageBg)
                            .verticalScroll(rememberScrollState())
                            .padding(start = 20.dp, top = 26.dp, end = 20.dp, bottom = 30.dp)
                    ) {
                        if (sheet == SheetType.DELETE_CATEGORY) {
                            SheetHeading("确定删除该分类？")
                            SheetAction("删除该分类", danger = true, bottomPadding = 0.dp) {
                                val target = pendingCategoryDelete
                                if (target != null) {
                                    val remainingCategories = categories - target
                                    categories = remainingCategories
                                    repository.saveCategories(remainingCategories)
                                    val updated = videos.filter { it.category == target }
                                        .map { it.copy(category = "全部分类") }
                                    updated.forEach(repository::update)
                                    applyCachedVideoUpdates(updated)
                                    if (category == target) category = "全部"
                                    pendingCategoryDelete = null
                                }
                                sheet = SheetType.NONE
                            }
                        } else {
                            SheetHeading("新建分类")
                            BasicTextField(
                                value = newCategoryName,
                                onValueChange = { newCategoryName = it },
                                modifier = Modifier.fillMaxWidth().height(52.dp)
                                    .shadow(4.dp, RoundedCornerShape(16.dp), ambientColor = Color.Black.copy(alpha = .03f), spotColor = Color.Black.copy(alpha = .03f))
                                    .clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surface).padding(horizontal = 20.dp),
                                singleLine = true,
                                decorationBox = { inner ->
                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                                        if (newCategoryName.isEmpty()) Text("输入分类名称", color = MutedText, fontSize = 16.sp)
                                        inner()
                                    }
                                },
                                textStyle = TextStyle(fontSize = 16.sp, lineHeight = 18.sp, color = MainText, platformStyle = PlatformTextStyle(includeFontPadding = false))
                            )
                            Spacer(Modifier.height(12.dp))
                            SheetActionPair(
                                confirmOnRight = true,
                                confirmTheme = true,
                                spacing = 12.dp,
                                onConfirm = {
                                    val name = newCategoryName.trim()
                                    when {
                                        name.isEmpty() -> notify("分类名称不能为空")
                                        name in categories -> notify("分类名称已存在")
                                        else -> {
                                            val updatedCategories = if (categories.lastOrNull() == "全部分类") categories.dropLast(1) + name + "全部分类" else categories + name
                                            categories = updatedCategories
                                            repository.saveCategories(updatedCategories)
                                            newCategoryName = ""
                                            sheet = SheetType.NONE
                                        }
                                    }
                                },
                                onCancel = {
                                    newCategoryName = ""
                                    sheet = SheetType.NONE
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    AnimatedVisibility(
        visibleState = playerVisibility,
        enter = androidx.compose.animation.EnterTransition.None,
        exit = androidx.compose.animation.ExitTransition.None,
        modifier = Modifier.fillMaxSize().zIndex(100f)
            .graphicsLayer { alpha = playerBackgroundAlpha }
    ) {
            val overlayVideo = playing
            if (overlayVideo != null) {
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    NativePlayerOverlay(
                        item = overlayVideo,
                        knownSeriesTitle = seriesTitleByVideoId[overlayVideo.id],
                        knownFolderSource = libraryFolderSources[overlayVideo.id],
                        player = player,
                        repository = repository,
                        speeds = speeds,
                        speedIndex = speedIndex,
                        locked = locked,
                        controlsVisible = controlsVisible,
                        onClose = { closePlayer() },
                        onToggleControls = {
                            controlsVisible = !controlsVisible
                            onSystemBarsVisible(controlsVisible && !locked)
                        },
                        onAutoHideControls = {
                            controlsVisible = false
                            onSystemBarsVisible(false)
                        },
                        onToggleLock = {
                            locked = !locked
                            controlsVisible = !locked
                            onSystemBarsVisible(!locked)
                        },
                        onSpeed = { speedIndex = (speedIndex + 1) % speeds.size },
                        onOrientation = {
                            isLandscape = !isLandscape
                            onOrientation(isLandscape)
                        },
                        onEnded = {
                            controlsVisible = true
                            playing?.let { repository.updatePlayback(it.id, player.currentPosition.coerceAtLeast(0L), player.duration.coerceAtLeast(0L), ended = true) }

                        },
                        onWatchTime = { deltaMs -> playing?.let { repository.recordWatchTime(it.id, deltaMs) } },
                        onFlushWatchTime = { repository.flushWatchTime() },
                        onSaveTimestampRecord = { positionMs, content ->
                            val saveStartedAt = SystemClock.elapsedRealtime()
                            FrameDiagnosticLogger.event(
                                "timestamp_record",
                                "save_begin",
                                mapOf("video_id" to overlayVideo.id.toString(), "position_ms" to positionMs.toString(), "entry" to "overlay")
                            )
                            try {
                                val reviewId = repository.addTimestampReview(overlayVideo.id, content, positionMs)
                                FrameDiagnosticLogger.event(
                                    "timestamp_record",
                                    "database_save_complete",
                                    mapOf(
                                        "video_id" to overlayVideo.id.toString(),
                                        "saved" to (reviewId != null).toString(),
                                        "duration_ms" to (SystemClock.elapsedRealtime() - saveStartedAt).toString(),
                                        "entry" to "overlay"
                                    )
                                )
                                if (reviewId != null) {
                                    val restoreStartedAt = SystemClock.elapsedRealtime()
                                    restoreRecordWorkCard(overlayVideo)
                                    FrameDiagnosticLogger.event(
                                        "timestamp_record",
                                        "card_restore_requested",
                                        mapOf("duration_ms" to (SystemClock.elapsedRealtime() - restoreStartedAt).toString(), "entry" to "overlay")
                                    )
                                    refreshReview(reviewId)
                                } else {
                                    notify("记录内容不能为空")
                                }
                            } catch (error: Throwable) {
                                FrameDiagnosticLogger.event(
                                    "timestamp_record",
                                    "save_exception",
                                    mapOf("error_type" to error.javaClass.simpleName, "entry" to "overlay")
                                )
                                throw error
                            }
                        }
                    )
                }
            }
        }

    }
