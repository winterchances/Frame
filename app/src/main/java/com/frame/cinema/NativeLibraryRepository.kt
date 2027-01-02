package com.frame.cinema

import android.os.SystemClock
import android.content.Context
import android.content.ContentResolver
import android.util.Log
import android.content.ContentUris
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.provider.MediaStore
import android.provider.DocumentsContract
import android.system.Os
import android.system.OsConstants
import androidx.documentfile.provider.DocumentFile
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.io.File
import android.util.Base64
import java.util.concurrent.Executors
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.locks.ReentrantReadWriteLock
import kotlin.concurrent.write
import kotlin.concurrent.withLock

/**
 * Android storage adapter for the original browser data model.
 *
 * The visible fields map directly to the original JS record:
 * name/size/date/progress/status/isFav/category/bgIndex/review/rating.
 * Android-only fields (persisted content URI, duration and thumbnail path)
 * keep the same user-visible behavior across process restarts.
 */
data class CacheCleanupResult(val deletedFiles: Int, val freedBytes: Long)

internal data class NativeLibraryUiSnapshot(
    val videos: List<VideoItem>,
    val recordVideos: List<VideoItem>,
    val reviews: List<ReviewEntry>,
    val movieReviews: List<MovieReviewEntry>,
    val categories: List<String>,
    val weeklyWatchTimeMs: Long
)

/**
 * Removes temporary cache contents without traversing symbolic links.
 * A linked cache root is left untouched; nested links are removed as links only.
 */
internal fun clearTemporaryCacheFiles(cacheDirectory: File, onFileDeleted: (Long) -> Unit) {
    if (java.nio.file.Files.isSymbolicLink(cacheDirectory.toPath())) return

    fun clear(file: File) {
        val path = file.toPath()
        if (java.nio.file.Files.isSymbolicLink(path)) {
            runCatching { java.nio.file.Files.deleteIfExists(path) }
            return
        }
        if (file.isFile) {
            val size = file.length()
            if (runCatching { file.delete() }.getOrDefault(false)) onFileDeleted(size)
        } else if (file.isDirectory) {
            file.listFiles()?.forEach(::clear)
            runCatching { file.delete() }
        }
    }

    cacheDirectory.listFiles()?.forEach(::clear)
}


internal fun backupImageSampleSize(width: Int, height: Int, maxDimension: Int): Int {
    require(width > 0 && height > 0 && maxDimension > 0)
    var sampleSize = 1
    while (
        maxOf(
            (width + sampleSize - 1) / sampleSize,
            (height + sampleSize - 1) / sampleSize
        ) > maxDimension
    ) {
        sampleSize *= 2
    }
    return sampleSize
}

internal class BackupAssetException(message: String, cause: Throwable? = null) : Exception(message, cause)

internal fun sameDocumentIdentity(first: Uri, second: Uri): Boolean {
    if (first == second) return true
    if (first.scheme != second.scheme || first.authority.isNullOrBlank() ||
        first.authority != second.authority
    ) return false
    val firstId = runCatching { DocumentsContract.getDocumentId(first) }.getOrNull()
    val secondId = runCatching { DocumentsContract.getDocumentId(second) }.getOrNull()
    return firstId != null && firstId == secondId
}

private data class OpenFileIdentity(val device: Long, val inode: Long)

private fun openFileIdentity(resolver: ContentResolver, uri: Uri): OpenFileIdentity? =
    runCatching {
        resolver.openFileDescriptor(uri, "r")?.use { descriptor ->
            val stat = Os.fstat(descriptor.fileDescriptor)
            if (!OsConstants.S_ISREG(stat.st_mode) || stat.st_ino == 0L) null
            else OpenFileIdentity(stat.st_dev, stat.st_ino)
        }
    }.getOrNull()

internal fun sameDocumentIdentity(
    resolver: ContentResolver,
    first: Uri,
    second: Uri
): Boolean {
    if (sameDocumentIdentity(first, second)) return true
    if (first.scheme == second.scheme && first.authority == second.authority) {
        val firstId = runCatching { DocumentsContract.getDocumentId(first) }.getOrNull()
        val secondId = runCatching { DocumentsContract.getDocumentId(second) }.getOrNull()
        if (firstId != null && secondId != null) return false
    }
    val firstIdentity = openFileIdentity(resolver, first)
    val secondIdentity = openFileIdentity(resolver, second)
    val matches = firstIdentity != null && firstIdentity == secondIdentity
    return matches
}

private data class DocumentIdentityKey(
    val scheme: String,
    val authority: String,
    val documentId: String
)

private fun documentIdentityKey(uri: Uri): DocumentIdentityKey? {
    val scheme = uri.scheme ?: return null
    val authority = uri.authority?.takeIf { it.isNotBlank() } ?: return null
    val documentId = runCatching { DocumentsContract.getDocumentId(uri) }
        .getOrNull()
        ?.takeIf { it.isNotBlank() }
        ?: return null
    return DocumentIdentityKey(scheme, authority, documentId)
}

private fun preferredImportMatch(matches: List<VideoItem>): VideoItem? =
    matches.firstOrNull { it.isInLibrary != false && !it.fileDeleted }
        ?: matches.firstOrNull { it.isInLibrary != false }
        ?: matches.firstOrNull()

/**
 * Builds file identity information once for the current library/import batch.
 * The old per-URI lookup reopened every candidate file descriptor, producing
 * quadratic work for large multi-select imports.
 */
private data class IndexedVideoIdentityKeys(
    val uri: String,
    val documentKey: DocumentIdentityKey?,
    val fileIdentity: OpenFileIdentity?
)

private class VideoImportIdentityIndex(
    private val resolver: ContentResolver,
    initialVideos: List<VideoItem>
) {
    private val byUri = mutableMapOf<String, MutableList<VideoItem>>()
    private val byDocumentKey = mutableMapOf<DocumentIdentityKey, MutableList<VideoItem>>()
    private val byFileIdentity = mutableMapOf<OpenFileIdentity, MutableList<VideoItem>>()
    private val keysByVideoId = mutableMapOf<Long, IndexedVideoIdentityKeys>()
    private val orderByVideoId = mutableMapOf<Long, Long>()
    private var nextOrder = 0L

    init {
        initialVideos.forEach(::add)
    }

    fun add(video: VideoItem) {
        val uri = runCatching { Uri.parse(video.uri) }.getOrNull() ?: return
        val keys = IndexedVideoIdentityKeys(
            uri = video.uri,
            documentKey = documentIdentityKey(uri),
            fileIdentity = openFileIdentity(resolver, uri)
        )
        keysByVideoId[video.id] = keys
        if (video.id !in orderByVideoId) orderByVideoId[video.id] = nextOrder++
        byUri.getOrPut(keys.uri) { mutableListOf() } += video
        keys.documentKey?.let { key ->
            byDocumentKey.getOrPut(key) { mutableListOf() } += video
        }
        keys.fileIdentity?.let { identity ->
            byFileIdentity.getOrPut(identity) { mutableListOf() } += video
        }
    }

    fun update(video: VideoItem) {
        val keys = keysByVideoId[video.id] ?: return add(video)
        byUri[keys.uri]?.replaceAll { indexed ->
            if (indexed.id == video.id) video else indexed
        }
        keys.documentKey?.let { key ->
            byDocumentKey[key]?.replaceAll { indexed ->
                if (indexed.id == video.id) video else indexed
            }
        }
        keys.fileIdentity?.let { identity ->
            byFileIdentity[identity]?.replaceAll { indexed ->
                if (indexed.id == video.id) video else indexed
            }
        }
    }

    fun find(uri: Uri): VideoItem? {
        val matches = mutableListOf<VideoItem>()
        byUri[uri.toString()]?.let(matches::addAll)

        val incomingDocumentKey = documentIdentityKey(uri)
        if (incomingDocumentKey != null) {
            byDocumentKey[incomingDocumentKey]?.let(matches::addAll)
        }

        val incomingFileIdentity = openFileIdentity(resolver, uri)
        if (incomingFileIdentity != null) {
            byFileIdentity[incomingFileIdentity].orEmpty().forEach { candidate ->
                val existingKey = keysByVideoId[candidate.id]?.documentKey
                // Preserve the old rule: two different document IDs from the same
                // provider are distinct even if the provider exposes a shared inode.
                val isDifferentDocumentInSameProvider =
                    incomingDocumentKey != null &&
                    existingKey != null &&
                    incomingDocumentKey.scheme == existingKey.scheme &&
                    incomingDocumentKey.authority == existingKey.authority &&
                    incomingDocumentKey.documentId != existingKey.documentId
                if (!isDifferentDocumentInSameProvider) matches += candidate
            }
        }
        val orderedMatches = matches.distinctBy { it.id }
            .sortedBy { orderByVideoId[it.id] ?: Long.MAX_VALUE }
        return preferredImportMatch(orderedMatches)
    }
}

internal fun findExistingVideoForImport(
    videos: List<VideoItem>,
    uri: Uri,
    resolver: ContentResolver
): VideoItem? = VideoImportIdentityIndex(resolver, videos).find(uri)

internal data class NativeLibraryRecordsSnapshot(
    val videos: List<VideoItem>,
    val reviews: List<ReviewEntry>,
    val movieReviews: List<MovieReviewEntry>,
    val folderSources: Map<Long, VideoFolderSource>,
    val manualGroups: List<ManualSeriesGroup>
)

data class NativeLibraryImportResult(
    val addedCount: Int,
    val videos: List<VideoItem>
)

class NativeLibraryRepository(context: Context) {
    private val app = context.applicationContext
    private val store = VideoStore(app)
    private val thumbnailExecutor = Executors.newSingleThreadExecutor()
    private companion object {
        // Shared by the Activity and PlaybackService repositories in this process.
        val dataMutationLock = ReentrantReadWriteLock(true)
        val importLock = java.util.concurrent.locks.ReentrantLock(true)
        // Protect thumbnails while they are generated outside the database lock.
        val pendingThumbnailVideoIds = ConcurrentHashMap.newKeySet<Long>()
        const val MAX_BACKUP_ASSET_BYTES = 8 * 1024 * 1024
        const val MAX_BACKUP_TOTAL_ASSET_BYTES = 16 * 1024 * 1024
        const val MAX_BACKUP_ASSET_BASE64_CHARS = MAX_BACKUP_ASSET_BYTES * 4 / 3 + 8
        const val MAX_BACKUP_IMAGE_DIMENSION = 8192
        const val MAX_BACKUP_IMAGE_PIXELS = 16_000_000L
    }
    private val pendingWatchTimes = linkedMapOf<Pair<Long, String>, Long>()
    @Volatile private var closed = false
    private var activeImports = 0
    private var backgroundCloseScheduled = false
    private var pendingWatchTimeTotalMs = 0L

    fun <T> withConsistentRead(block: () -> T): T {
        val requestedAt = SystemClock.elapsedRealtime()
        return dataMutationLock.write {
            val lockAcquiredAt = SystemClock.elapsedRealtime()
            if (!beginImport()) throw IllegalStateException("Repository is closed")
            try {
                block()
            } catch (error: Exception) {
                FrameDiagnosticLogger.event(
                    "repository",
                    "consistent_read_failed",
                    mapOf("error_type" to error.javaClass.simpleName)
                )
                throw error
            } finally {
                finishImport()
                val totalDuration = SystemClock.elapsedRealtime() - requestedAt
                if (totalDuration >= 200L) {
                    FrameDiagnosticLogger.event(
                        "repository",
                        "slow_consistent_read",
                        mapOf(
                            "lock_wait_ms" to (lockAcquiredAt - requestedAt).toString(),
                            "total_duration_ms" to totalDuration.toString(),
                            "thread" to Thread.currentThread().name
                        )
                    )
                }
            }
        }
    }

    fun videos(): List<VideoItem> = store.libraryVideos()
    fun videosByIds(ids: Collection<Long>): List<VideoItem> = store.videosByIds(ids)
    fun videoById(id: Long): VideoItem? = store.videoById(id)
    fun backupVideos(): List<VideoItem> = store.allVideos()
    fun reviews(): List<ReviewEntry> = store.allReviews()
    fun reviewById(id: Long): ReviewEntry? = store.reviewById(id)
    fun backupReviews(): List<ReviewEntry> = store.allReviews().map { review ->
        val safeCover = review.coverPath?.takeIf { path ->
            val file = File(path)
            file.isFile && file.length() in 1..MAX_BACKUP_ASSET_BYTES.toLong() &&
                isOwnedFile(file, "review_covers")
        }
        review.copy(coverPath = safeCover)
    }
    fun movieReviewById(id: Long): MovieReviewEntry? = store.movieReviewById(id)

    fun movieReviews(): List<MovieReviewEntry> = store.allMovieReviews()

    /**
     * Moves legacy movie-review covers out of the video thumbnail directory.
     * This is intentionally separate from ordinary reads and is run off the UI thread.
     */
    fun migrateLegacyMovieReviewCoverSnapshots(): List<MovieReviewEntry> {
        // Never hold the process-wide mutation lock while copying image files.
        // A migration can involve many covers; long copies must not block normal
        // actions such as removing a video from the library.
        val thumbnailDirectory = ownedDirectory("video-thumbnails") ?: return emptyList()
        val prefix = thumbnailDirectory.canonicalPath + File.separator
        val legacyReviews = store.movieReviewsWithCoverPathPrefix(prefix)
        val migrated = mutableListOf<MovieReviewEntry>()
        legacyReviews.forEach { review ->
            val sourcePath = review.coverPath ?: return@forEach
            val source = File(sourcePath)
            if (
                !source.isFile ||
                source.length() !in 1..MAX_BACKUP_ASSET_BYTES.toLong() ||
                !isOwnedFile(source, "video-thumbnails")
            ) return@forEach
            val directory = ensureOwnedDirectory("review_covers") ?: return@forEach
            val destination = runCatching {
                source.copyTo(
                    File(directory, "movie_review_${UUID.randomUUID()}.jpg"),
                    overwrite = false
                )
            }.getOrNull() ?: return@forEach

            val updated = runCatching {
                withMutation {
                    // Do not overwrite a cover that changed while the file copy ran.
                    val current = store.movieReviewById(review.id)
                    if (current?.coverPath != sourcePath) {
                        false
                    } else {
                        store.updateMovieReviewCover(review.id, destination.absolutePath)
                        true
                    }
                }
            }.getOrDefault(false)
            if (updated) {
                migrated += review.copy(coverPath = destination.absolutePath)
            } else {
                destination.delete()
            }
        }
        return migrated
    }

    fun backupMovieReviews(): List<MovieReviewEntry> = store.allMovieReviews()
    fun backupManualSeriesGroups(): List<ManualSeriesGroup> = store.manualSeriesGroups()
    fun backupSeriesTitleOverrides(): Map<String, String> = store.seriesTitleOverrides()
    fun seriesTitleOverrides(): Map<String, String> = store.seriesTitleOverrides()
    fun saveSeriesTitleOverride(identityKey: String, title: String) = withMutation { store.saveSeriesTitleOverride(identityKey, title) }
    fun seriesDetails(identityKey: String): String? = store.seriesDetails(identityKey)
    fun backupSeriesDetails(): Map<String, String?> = store.seriesDetails()
    fun saveSeriesDetails(identityKey: String, detailsJson: String?) = withMutation { store.saveSeriesDetails(identityKey, detailsJson) }
    fun clearVideoDetails(videoIds: Collection<Long>): Int = withMutation { store.clearVideoDetails(videoIds) }
    fun manualSeriesGroups(): List<ManualSeriesGroup> = store.manualSeriesGroups()
    fun mergeManualSeries(title: String, videoIds: List<Long>, automaticRecordIdentityKeys: List<String>) = withMutation {
        val orderedIds = videoIds.distinct()
        // A custom cover is identifiable by its persisted filename. Prefer the
        // first explicitly customized member and make it the new group's cover.
        val selectedCover = orderedIds.asSequence()
            .mapNotNull(store::videoById)
            .mapNotNull { it.thumbPath }
            .firstOrNull { it.substringAfterLast('/').contains("-custom-") }
        val group = store.mergeManualSeries(title, orderedIds, automaticRecordIdentityKeys)
        if (selectedCover != null) {
            val oldPaths = orderedIds.mapNotNull(store::videoById).mapNotNull { it.thumbPath }.distinct()
            orderedIds.forEach { id ->
                store.videoById(id)?.takeIf { it.thumbPath != selectedCover }?.let {
                    store.updateMetadata(it.copy(thumbPath = selectedCover))
                }
            }
            oldPaths.filter { it != selectedCover }.forEach { oldPath ->
                if (!store.isAssetPathReferenced(oldPath)) ThumbnailStore.delete(app, oldPath)
            }
        }
        group
    }
    fun renameManualSeries(groupId: String, title: String) =
        withMutation { store.renameManualSeries(groupId, title) }
    fun dissolveManualSeries(groupId: String) =
        withMutation { store.dissolveManualSeries(groupId) }
    fun categories(): List<String> = store.categories()

    /**
     * Loads the record page's data only when that page is opened.
     * The related tables are read together so the page starts from one
     * consistent database view.
     */
    internal fun loadRecordsPageSnapshot(): NativeLibraryRecordsSnapshot = withConsistentRead {
        val videos = store.allVideos()
        NativeLibraryRecordsSnapshot(
            videos = videos,
            reviews = store.allReviews(),
            movieReviews = store.allMovieReviews(),
            folderSources = store.folderSources(videos.map { it.id })
                .associate { it.videoId to it.source },
            manualGroups = store.manualSeriesGroups()
        )
    }

    internal fun loadUiSnapshot(): NativeLibraryUiSnapshot = withConsistentRead {
        // The UI snapshot needs both the filtered library and the complete
        // record-video collection. Read the videos table once and derive both.
        // Keep the related tables consistent while the snapshot is assembled.
        val allVideos = store.allVideos()
        NativeLibraryUiSnapshot(
            videos = allVideos.filter { it.isInLibrary != false },
            recordVideos = allVideos,
            reviews = reviews(),
            movieReviews = movieReviews(),
            categories = categories(),
            weeklyWatchTimeMs = weeklyWatchTimeMs()
        )
    }
    fun backupWatchTimes(): List<BackupWatchTime> {
        flushWatchTime()
        return store.allWatchTimes()
    }
    fun backupFolderSources(): List<BackupFolderSource> = store.allFolderSources()
    fun folderSources(videoIds: Collection<Long>): List<BackupFolderSource> = store.folderSources(videoIds)
    fun videosWithRecords(): List<VideoItem> = store.videosWithRecords()
    fun videoFolderSource(videoId: Long): VideoFolderSource? = store.videoFolderSource(videoId)
    fun backupSubtitlePreferences(): List<BackupSubtitlePreference> = store.allSubtitlePreferences()
    fun backupSubtitleTracks(): List<BackupSubtitleTrack> = store.allSubtitleTracks()

    fun backupAssets(): List<BackupAsset> = buildList {
        var totalAssetBytes = 0L
        val assetDeduplicator = BackupAssetDeduplicator()
        fun addAsset(kind: String, ownerId: Long, path: String) {
            val file = File(path)
            val isExpectedPath = when (kind) {
                "video_thumbnail" -> isOwnedFile(file, "video-thumbnails")
                "review_cover" -> isOwnedFile(file, "review_covers")
                "movie_review_cover" -> isOwnedFile(file, "review_covers") || isOwnedFile(file, "video-thumbnails")
                else -> false
            }
            if (!file.isFile || !isExpectedPath ||
                file.length() <= 0L || file.length() > MAX_BACKUP_ASSET_BYTES
            ) {
                throw BackupAssetException("备份资源路径无效或超过大小限制：" + kind + "/" + ownerId)
            }
            val bytes = try {
                file.readBytes()
            } catch (error: Exception) {
                throw BackupAssetException("无法读取备份资源：" + kind + "/" + ownerId, error)
            }
            if (bytes.isEmpty() || bytes.size > MAX_BACKUP_ASSET_BYTES) {
                throw BackupAssetException("备份资源为空或超过单文件大小限制：" + kind + "/" + ownerId)
            }
            val imageOptions = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, imageOptions)
            val imagePixels = imageOptions.outWidth.toLong() * imageOptions.outHeight.toLong()
            if (
                imageOptions.outWidth <= 0 || imageOptions.outHeight <= 0 ||
                imageOptions.outWidth > MAX_BACKUP_IMAGE_DIMENSION ||
                imageOptions.outHeight > MAX_BACKUP_IMAGE_DIMENSION ||
                imagePixels > MAX_BACKUP_IMAGE_PIXELS
            ) {
                throw BackupAssetException("备份图片无法解码或分辨率超过安全限制：" + kind + "/" + ownerId)
            }
            // Only backup copies are resized; source cover files remain unchanged.
            val maxDimension = if (kind == "video_thumbnail") 1200 else 1400
            val sampleSize = backupImageSampleSize(
                imageOptions.outWidth,
                imageOptions.outHeight,
                maxDimension
            )
            val bitmap = android.graphics.BitmapFactory.decodeByteArray(
                bytes,
                0,
                bytes.size,
                android.graphics.BitmapFactory.Options().apply { inSampleSize = sampleSize }
            ) ?: throw BackupAssetException("备份图片无法解码：" + kind + "/" + ownerId)
            val optimizedBytes = try {
                val output = java.io.ByteArrayOutputStream()
                // WebP preserves alpha and is substantially smaller than PNG.
                val format = if (bitmap.hasAlpha()) android.graphics.Bitmap.CompressFormat.WEBP
                    else android.graphics.Bitmap.CompressFormat.JPEG
                val quality = 76
                check(bitmap.compress(format, quality, output)) {
                    "备份图片压缩失败：" + kind + "/" + ownerId
                }
                val compressed = output.toByteArray()
                if (compressed.isNotEmpty() && compressed.size < bytes.size) compressed else bytes
            } finally {
                bitmap.recycle()
            }
            if (optimizedBytes.size > MAX_BACKUP_ASSET_BYTES) {
                throw BackupAssetException("备份图片超过单文件大小限制：" + kind + "/" + ownerId)
            }
            val storageGroup = when (kind) {
                "video_thumbnail" -> "video-thumbnails"
                "review_cover" -> "review_covers"
                // Movie-review assets always restore into review_covers, regardless of their source directory.
                "movie_review_cover" -> "movie-review-covers"
                else -> kind
            }
            val assetRef = assetDeduplicator.referenceFor(storageGroup, kind, ownerId, optimizedBytes)
            if (assetRef != null) {
                add(BackupAsset(kind, ownerId, "", assetRef))
                return
            }
            totalAssetBytes += optimizedBytes.size
            if (totalAssetBytes > MAX_BACKUP_TOTAL_ASSET_BYTES) {
                throw BackupAssetException("备份图片总量仍超过限制；请检查自定义封面数量")
            }
            add(BackupAsset(kind, ownerId, Base64.encodeToString(optimizedBytes, Base64.NO_WRAP)))
        }

        store.allVideos().forEach { video ->
            video.thumbPath?.let { addAsset("video_thumbnail", video.id, it) }
        }
        store.allReviews().forEach { review ->
            review.coverPath
                ?.takeIf { isOwnedFile(File(it), "review_covers") }
                ?.let { addAsset("review_cover", review.id, it) }
        }
        store.allMovieReviews().forEach { review ->
            review.coverPath?.let { addAsset("movie_review_cover", review.id, it) }
        }
    }

    fun addMovieReview(videoId: Long, title: String, content: String, scoreJson: String? = null): Long? = withMutation {
        val cleanContent = content.trim()
        val video = store.videoById(videoId) ?: return@withMutation null
        if (cleanContent.isEmpty() && scoreJson.isNullOrBlank()) return@withMutation null
        val reviewCoverPath = video.thumbPath?.let { sourcePath ->
            runCatching {
                val source = File(sourcePath).takeIf { it.isFile && isOwnedFile(it, "video-thumbnails") }
                    ?: return@runCatching null
                val directory = ensureOwnedDirectory("review_covers") ?: return@runCatching null
                source.copyTo(File(directory, "movie_review_${UUID.randomUUID()}.jpg"), overwrite = true).absolutePath
            }.getOrNull()
        } ?: video.thumbPath
        store.addMovieReview(
            videoId, title.trim(), cleanContent, System.currentTimeMillis(), reviewCoverPath, video.rating, scoreJson
        ).takeIf { it > 0L }
    }

    fun addStandaloneMovieReview(standaloneReviewId: Long, content: String, scoreJson: String? = null): Long? = withMutation {
        val parent = store.reviewById(standaloneReviewId)?.takeIf {
            it.videoId == null && it.standaloneGroupId == null
        } ?: return@withMutation null
        val cleanContent = content.trim()
        if (cleanContent.isEmpty() && scoreJson.isNullOrBlank()) return@withMutation null
        val existing = store.movieReviewByStandaloneReviewId(standaloneReviewId)
        if (existing != null) {
            store.updateMovieReviewWithScores(existing.id, parent.title.trim(), cleanContent, System.currentTimeMillis(), scoreJson)
            return@withMutation existing.id
        }
        store.addStandaloneMovieReview(
            standaloneReviewId,
            parent.title.trim(),
            cleanContent,
            System.currentTimeMillis(),
            scoreJson
        ).takeIf { it > 0L }
    }

    fun renameStandaloneReview(standaloneReviewId: Long, title: String): Boolean = withMutation {
        val entry = store.reviewById(standaloneReviewId)?.takeIf {
            it.videoId == null && it.standaloneGroupId == null
        } ?: return@withMutation false
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return@withMutation false
        store.updateReview(entry.id, null, entry.content, entry.rating, cleanTitle, entry.coverPath, seriesKey = entry.seriesKey)
        store.updateStandaloneMovieReviewTitle(entry.id, cleanTitle)
        true
    }

    fun updateStandaloneReviewDetails(standaloneReviewId: Long, detailsJson: String?): Boolean = withMutation {
        val parent = store.reviewById(standaloneReviewId)?.takeIf {
            it.videoId == null && it.standaloneGroupId == null
        } ?: return@withMutation false
        store.updateStandaloneReviewDetails(parent.id, detailsJson)
        true
    }

    fun updateStandaloneReviewRating(standaloneReviewId: Long, rating: Float): Boolean = withMutation {
        val parent = store.reviewById(standaloneReviewId)?.takeIf {
            it.videoId == null && it.standaloneGroupId == null
        } ?: return@withMutation false
        store.updateStandaloneReviewRating(parent.id, rating)
        true
    }

    fun updateMovieReview(id: Long, title: String, content: String): Boolean = withMutation {
        val cleanContent = content.trim()
        if (cleanContent.isEmpty()) return@withMutation false
        if (store.movieReviewById(id) == null) return@withMutation false
        store.updateMovieReview(id, title.trim(), cleanContent, System.currentTimeMillis())
        true
    }

    fun updateMovieReview(id: Long, title: String, content: String, scoreJson: String?): Boolean = withMutation {
        val cleanContent = content.trim()
        if (cleanContent.isEmpty() && scoreJson.isNullOrBlank()) return@withMutation false
        if (store.movieReviewById(id) == null) return@withMutation false
        store.updateMovieReviewWithScores(id, title.trim(), cleanContent, System.currentTimeMillis(), scoreJson)
        true
    }

    fun updateMovieReviewScores(id: Long, scoreJson: String?): Boolean = withMutation {
        if (store.movieReviewById(id) == null) return@withMutation false
        store.updateMovieReviewScores(id, scoreJson, System.currentTimeMillis())
        true
    }

    fun deleteMovieReview(id: Long) = withMutation {
        val coverPath = store.movieReviewById(id)?.coverPath
        store.deleteMovieReview(id)
        deleteOwnedReviewCoverIfUnreferenced(coverPath)
    }

    fun addReview(videoId: Long?, content: String, rating: Float): Long = withMutation {
        val text = content.trim()
        if (text.isEmpty()) return@withMutation -1L
        val reviewId = store.addReview(videoId, text, 0f, System.currentTimeMillis())
        if (videoId != null && rating > 0f) updateVideoRating(videoId, rating)
        reviewId
    }

    fun addTimestampReview(videoId: Long, content: String, playbackPositionMs: Long): Long? = withMutation {
        val text = content.trim()
        if (text.isEmpty() || !store.containsVideo(videoId)) return@withMutation null
        store.addReview(
            videoId = videoId,
            content = text,
            rating = 0f,
            createdAt = System.currentTimeMillis(),
            playbackPositionMs = playbackPositionMs.coerceAtLeast(0L)
        ).takeIf { it > 0L }
    }

    fun updateReview(id: Long, videoId: Long?, content: String, rating: Float) = withMutation {
        val text = content.trim()
        if (text.isNotEmpty()) store.updateReview(id, videoId, text, 0f)
        else store.deleteReview(id)
    }

    fun addStandaloneReview(title: String, content: String, rating: Float, coverUri: Uri?, seriesKey: String? = null): Long? = withMutation {
        val text = content.trim()
        if (text.isEmpty()) return@withMutation null
        val now = System.currentTimeMillis()
        val id = store.addReview(null, text, rating, now, title.trim(), null, seriesKey = seriesKey)
        if (id <= 0L) return@withMutation null
        val coverPath = coverUri?.let { saveReviewCover(it, id) }
        if (coverPath != null) store.updateReview(id, null, text, rating, title.trim(), coverPath, seriesKey = seriesKey)
        id
    }

    fun addStandaloneChildReview(groupId: Long, content: String): Long? = withMutation {
        val text = content.trim()
        if (text.isEmpty()) return@withMutation null
        val parent = store.reviewById(groupId)?.takeIf { it.videoId == null && it.standaloneGroupId == null }
            ?: return@withMutation null
        store.addReview(null, text, 0f, System.currentTimeMillis(), standaloneGroupId = parent.id)
            .takeIf { it > 0L }
    }

    fun updateStandaloneChildReview(id: Long, groupId: Long, content: String): Boolean = withMutation {
        val text = content.trim()
        if (text.isEmpty()) return@withMutation false
        val child = store.reviewById(id)?.takeIf { it.standaloneGroupId == groupId }
            ?: return@withMutation false
        store.updateReview(child.id, null, text, 0f, standaloneGroupId = groupId)
        true
    }

    fun updateStandaloneReview(id: Long, title: String, content: String, rating: Float, coverUri: Uri?, existingCoverPath: String?, seriesKey: String? = null): Boolean = withMutation {
        val text = content.trim()
        if (text.isEmpty()) return@withMutation false
        val newPath = coverUri?.let { saveReviewCover(it, id) }
        val finalPath = newPath ?: existingCoverPath
        store.updateReview(id, null, text, rating, title.trim(), finalPath, seriesKey = seriesKey)
        store.updateStandaloneMovieReviewTitle(id, title.trim())
        if (newPath != null && existingCoverPath != null && existingCoverPath != newPath) {
            deleteOwnedReviewCoverIfUnreferenced(existingCoverPath)
        }
        true
    }

    fun updateVideoRating(id: Long, rating: Float) = withMutation {
        val normalizedRating = rating.coerceIn(0f, 5f)
        store.videoById(id)?.let { video ->
            store.updateMetadata(video.copy(rating = normalizedRating))
        }
        store.updateMovieReviewRating(id, normalizedRating)
    }

    fun deleteVideoRecords(videoId: Long) = withMutation {
        val reviewCoverPaths = store.reviewCoverPathsForVideo(videoId)
        val movieReviewCoverPaths = store.movieReviewCoverPathsForVideo(videoId)
        store.deleteRecordData(videoId)
        (reviewCoverPaths + movieReviewCoverPaths).distinct().forEach(::deleteOwnedReviewCoverIfUnreferenced)
    }

    fun deleteReview(id: Long) = withMutation {
        val entry = store.reviewById(id) ?: return@withMutation
        val isStandaloneRoot = entry.standaloneGroupId == null && entry.videoId == null
        val childEntries = if (isStandaloneRoot) store.reviewsByStandaloneGroupId(id) else emptyList()
        val movieReviewCoverPaths = if (isStandaloneRoot) {
            store.movieReviewCoverPathsForStandaloneReview(id)
        } else {
            emptyList()
        }
        if (isStandaloneRoot) store.deleteStandaloneMovieReviews(id)
        childEntries.forEach { store.deleteReview(it.id) }
        store.deleteReview(id)
        (childEntries.mapNotNull { it.coverPath } + listOfNotNull(entry.coverPath) + movieReviewCoverPaths)
            .distinct().forEach(::deleteOwnedReviewCoverIfUnreferenced)
    }

    private fun deleteOwnedReviewCoverIfUnreferenced(path: String?) {
        if (path.isNullOrBlank()) return
        val isReferenced = store.isAssetPathReferenced(path)
        if (!isReferenced) deleteOwnedReviewCover(path)
    }

    private fun ensureOwnedDirectory(directoryName: String): File? = runCatching {
        val filesRoot = app.filesDir.canonicalFile
        val expected = File(filesRoot, directoryName)
        if (java.nio.file.Files.isSymbolicLink(expected.toPath())) return@runCatching null
        if (!expected.exists() && !expected.mkdirs()) return@runCatching null
        expected.canonicalFile.takeIf { it.path == expected.path && it.isDirectory }
    }.getOrNull()

    private fun ownedDirectory(directoryName: String): File? = runCatching {
        val filesRoot = app.filesDir.canonicalFile
        val expected = File(filesRoot, directoryName)
        if (!expected.exists()) return@runCatching null
        expected.canonicalFile.takeIf { it.path == expected.path && it.isDirectory }
    }.getOrNull()

    private fun isOwnedFile(file: File, directoryName: String): Boolean = runCatching {
        val root = ownedDirectory(directoryName) ?: return@runCatching false
        val candidate = file.canonicalFile
        candidate.path.startsWith(root.path + File.separator)
    }.getOrDefault(false)

    private fun deleteOwnedReviewCover(path: String?) {
        if (path.isNullOrBlank()) return
        if (isOwnedFile(File(path), "review_covers")) {
            runCatching { File(path).delete() }
        }
    }

    private fun saveReviewCover(uri: Uri, reviewId: Long): String? {
        val directory = ensureOwnedDirectory("review_covers") ?: return null
        return writeReviewCoverAtomically(directory, reviewId) {
            app.contentResolver.openInputStream(uri)
        }
    }

    private fun isReadableVideoSource(uri: Uri): Boolean =
        runCatching {
            app.contentResolver.openFileDescriptor(uri, "r")?.use { true } ?: false
        }.getOrDefault(false)

    fun importUris(
        uris: List<Uri>,
        onMetadataReady: (List<Long>) -> Unit = {},
        folderSources: Map<String, VideoFolderSource> = emptyMap(),
        onProgress: (String) -> Unit = {},
        allowRestoreDeletedSource: Boolean = true
    ): NativeLibraryImportResult = importLock.withLock {
        val importStartedAt = SystemClock.elapsedRealtime()
        FrameDiagnosticLogger.event("folder_import", "import_begin", mapOf("incoming_count" to uris.size.toString()))
        val knownVideos = dataMutationLock.write {
            if (!beginImport()) return@withLock NativeLibraryImportResult(0, emptyList())
            try {
                store.allVideos().toMutableList()
            } finally {
                finishImport()
            }
        }
        FrameDiagnosticLogger.event("folder_import", "existing_videos_loaded",
            mapOf("existing_count" to knownVideos.size.toString(),
                "duration_ms" to (SystemClock.elapsedRealtime() - importStartedAt).toString()))
        importUrisInternal(
            uris, onMetadataReady, folderSources, knownVideos, onProgress,
            allowRestoreDeletedSource
        )
    }

    private fun importUrisInternal(
        uris: List<Uri>,
        onMetadataReady: (List<Long>) -> Unit,
        folderSources: Map<String, VideoFolderSource>,
        knownVideos: MutableList<VideoItem>,
        onProgress: (String) -> Unit,
        allowRestoreDeletedSource: Boolean
    ): NativeLibraryImportResult {
        val importStartedAt = SystemClock.elapsedRealtime()
        var added = 0
        val changedVideos = mutableListOf<VideoItem>()
        val metadataReadyIds = mutableListOf<Long>()
        val scheduledThumbnailIds = mutableListOf<Long>()
        val identityStartedAt = SystemClock.elapsedRealtime()
        val identityIndex = VideoImportIdentityIndex(app.contentResolver, knownVideos)
        FrameDiagnosticLogger.event("folder_import", "identity_index_ready",
            mapOf("existing_count" to knownVideos.size.toString(),
                "duration_ms" to (SystemClock.elapsedRealtime() - identityStartedAt).toString()))
        val usedIds = knownVideos.mapTo(mutableSetOf()) { it.id }
        // Resolve category inheritance from series membership, not folder
        // identity: one scanned directory can contain multiple independent works.
        // Resolve each incoming URI once. The same pass also lets this scan
        // supply folder provenance for existing videos that were originally
        // imported through the file picker and therefore have no stored source.
        val matchingStartedAt = SystemClock.elapsedRealtime()
        val existingByUri = uris.associate { uri -> uri.toString() to identityIndex.find(uri) }
        FrameDiagnosticLogger.event("folder_import", "existing_matches_ready",
            mapOf("incoming_count" to uris.size.toString(),
                "duration_ms" to (SystemClock.elapsedRealtime() - matchingStartedAt).toString()))
        val incomingFolderSourcesByVideoId = buildMap {
            uris.forEach { uri ->
                val existing = existingByUri[uri.toString()] ?: return@forEach
                folderSources[uri.toString()]?.let { source ->
                    put(existing.id, source)
                }
            }
        }
        val folderSourceLoadStartedAt = SystemClock.elapsedRealtime()
        // Load provenance in one batched query instead of issuing one SQLite
        // query per existing video during every folder scan.
        val storedFolderSourcesByVideoId = store.folderSources(knownVideos.map { it.id })
            .associate { it.videoId to it.source }
        FrameDiagnosticLogger.event(
            "folder_import",
            "stored_folder_sources_ready",
            mapOf(
                "existing_count" to knownVideos.size.toString(),
                "source_count" to storedFolderSourcesByVideoId.size.toString(),
                "duration_ms" to (SystemClock.elapsedRealtime() - folderSourceLoadStartedAt).toString()
            )
        )
        // Folder scans share one persisted tree grant across all child videos.
        // Resolve/upgrade that grant once instead of querying it for every URI.
        val permissionByGrantUri = mutableMapOf<String, Boolean>()
        var categoryInheritanceCount = 0
        var categoryInheritanceTotalMs = 0L
        var processedUris = 0
        uris.forEach { uri ->
            processedUris++
            if (processedUris == 1 || processedUris % 10 == 0 || processedUris == uris.size) {
                onProgress("正在导入：$processedUris/${uris.size} 个视频")
                FrameDiagnosticLogger.event("folder_import", "video_import_progress",
                    mapOf("processed" to processedUris.toString(), "total" to uris.size.toString()))
            }
            val existing = existingByUri[uri.toString()]
            val existingSource = existing?.let { storedFolderSourcesByVideoId[it.id] }
            val grantUri = folderSources[uri.toString()]?.treeUri?.let(Uri::parse)
                ?: existingSource?.treeUri?.let(Uri::parse)
                ?: uri
            val permissionConfirmed = permissionByGrantUri.getOrPut(grantUri.toString()) {
                val persistedBefore = app.contentResolver.persistedUriPermissions.firstOrNull {
                    it.uri == grantUri
                }
                // Preserve read-only -> read/write upgrades, but perform them once
                // per selected tree/document grant rather than once per child video.
                if (persistedBefore?.isWritePermission != true) {
                    val readWritePersisted = runCatching {
                        app.contentResolver.takePersistableUriPermission(
                            grantUri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                        )
                        true
                    }.getOrElse {
                        Log.w("Frame", "Unable to persist read/write access for imported video", it)
                        false
                    }
                    if (!readWritePersisted && persistedBefore?.isReadPermission != true) {
                        runCatching {
                            app.contentResolver.takePersistableUriPermission(
                                grantUri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                            )
                        }.onFailure {
                            Log.e("Frame", "Unable to persist read access for imported video", it)
                        }
                    }
                }
                val persistedAfter = app.contentResolver.persistedUriPermissions.firstOrNull {
                    it.uri == grantUri
                }
                Log.i(
                    "Frame",
                    "Imported folder grant: read=${persistedAfter?.isReadPermission == true}, " +
                        "write=${persistedAfter?.isWritePermission == true}, authority=${grantUri.authority}"
                )
                persistedAfter?.isReadPermission == true
            }
            if (!permissionConfirmed) {
                Log.e("Frame", "Skipping video without persistent read permission")
                return@forEach
            }

            val source = folderSources[uri.toString()]

            if (existing != null) {
                // A folder scan is passive discovery, not an explicit request to
                // restore a source the user previously deleted. A file-picker import keeps
                // the default opt-in behavior and can restore that existing record.
                if (existing.fileDeleted && !allowRestoreDeletedSource) {
                    FrameDiagnosticLogger.event(
                        "folder_import",
                        "skip_restore_explicitly_deleted_source",
                        mapOf(
                            "video_id" to existing.id.toString(),
                            "authority" to (uri.authority ?: "unknown")
                        )
                    )
                    return@forEach
                }
                val shouldRestoreFromSnapshot =
                    existing.isInLibrary == false || (existing.fileDeleted && allowRestoreDeletedSource)
                // A stored URI is only a historical source reference. Validate it before
                // restoring records that were merely removed from the library.
                if (existing.isInLibrary == false && !existing.fileDeleted && !isReadableVideoSource(uri)) {
                    FrameDiagnosticLogger.event(
                        "folder_import",
                        "skip_restore_unreadable_source",
                        mapOf(
                            "video_id" to existing.id.toString(),
                            "authority" to (uri.authority ?: "unknown")
                        )
                    )
                    return@forEach
                }
                val sourceChanged = source != null && source != existingSource
                // Category inheritance is needed only when an existing picker-imported
                // video first receives folder provenance, or when it is restored.
                // Rebuilding the full series grouping for every unchanged URI made
                // large folder scans repeatedly regroup the entire library.
                val inheritanceStartedAt = SystemClock.elapsedRealtime()
                val inheritedCategory = if (
                    source != null &&
                    existing.category == "全部分类" &&
                    (sourceChanged || shouldRestoreFromSnapshot)
                ) {
                    categoryInheritanceCount++
                    inheritedCategoryForSeriesCandidate(
                        knownVideos,
                        storedFolderSourcesByVideoId,
                        incomingFolderSourcesByVideoId,
                        existing,
                        source
                    )
                } else null
                val inheritanceDuration = SystemClock.elapsedRealtime() - inheritanceStartedAt
                categoryInheritanceTotalMs += inheritanceDuration
                if (inheritanceDuration >= 250L) {
                    FrameDiagnosticLogger.event(
                        "folder_import",
                        "slow_category_inheritance",
                        mapOf(
                            "video_index" to processedUris.toString(),
                            "duration_ms" to inheritanceDuration.toString()
                        )
                    )
                }
                val nextCategoryFromSnapshot = if (existing.category == "全部分类") {
                    inheritedCategory ?: existing.category
                } else {
                    existing.category
                }
                val categoryChangedFromSnapshot = nextCategoryFromSnapshot != existing.category
                if (!shouldRestoreFromSnapshot && !categoryChangedFromSnapshot && !sourceChanged) {
                    return@forEach
                }
                val lockRequestedAt = SystemClock.elapsedRealtime()
                var lockAcquiredAt = lockRequestedAt
                val updateResult = dataMutationLock.write {
                    lockAcquiredAt = SystemClock.elapsedRealtime()
                    if (!beginImport()) return@write null
                    try {
                        val current = store.videoById(existing.id) ?: return@write null
                        if (sourceChanged) source?.let { store.saveVideoFolderSource(current.id, it) }
                        val shouldRestore =
                            current.isInLibrary == false || (current.fileDeleted && allowRestoreDeletedSource)
                        val nextCategory = if (current.category == "全部分类") {
                            inheritedCategory ?: current.category
                        } else {
                            current.category
                        }
                        val categoryChanged = nextCategory != current.category
                        if (shouldRestore) {
                            store.updateLibraryState(current.id, inLibrary = true, fileDeleted = false)
                        }
                        if (categoryChanged) {
                            store.updateMetadata(current.copy(category = nextCategory))
                        }
                        if (shouldRestore || categoryChanged || sourceChanged) {
                            current.copy(
                                isInLibrary = if (shouldRestore) true else current.isInLibrary,
                                fileDeleted = if (shouldRestore) false else current.fileDeleted,
                                category = nextCategory
                            ) to shouldRestore
                        } else null
                    } finally {
                        finishImport()
                    }
                }
                val lockWaitDuration = lockAcquiredAt - lockRequestedAt
                if (lockWaitDuration >= 250L) {
                    FrameDiagnosticLogger.event(
                        "folder_import",
                        "slow_database_lock_wait",
                        mapOf(
                            "video_index" to processedUris.toString(),
                            "duration_ms" to lockWaitDuration.toString()
                        )
                    )
                }
                if (updateResult != null) {
                    val (updated, wasRestored) = updateResult
                    val index = knownVideos.indexOfFirst { it.id == updated.id }
                    if (index >= 0) knownVideos[index] = updated
                    identityIndex.update(updated)
                    changedVideos += updated
                    if (wasRestored) added++
                }
                return@forEach
            }

            // Provider metadata calls can be slow; keep them outside the shared DB lock.
            val originalFileName = queryName(uri)
            val parsedFilename = VideoFilenameParser.parse(originalFileName)
            val id = generateSequence {
                UUID.randomUUID().leastSignificantBits and Long.MAX_VALUE
            }.first { it != 0L && it !in usedIds }
            usedIds += id
            val now = System.currentTimeMillis()
            val candidate = VideoItem(
                id = id,
                uri = uri.toString(),
                name = parsedFilename?.displayTitle ?: originalFileName,
                size = "",
                date = SimpleDateFormat("M/d/yyyy", Locale.getDefault()).format(Date(now)),
                addedAt = now,
                category = "全部分类",
                bgIndex = ((id % 4) + 1).toInt(),
                originalFileName = originalFileName,
                filenameMetadataJson = parsedFilename?.let { com.google.gson.Gson().toJson(it.metadata) },
                nameManuallyEdited = false
            )
            val inheritedCategory = if (source != null) {
                categoryInheritanceCount++
                val inheritanceStartedAt = SystemClock.elapsedRealtime()
                inheritedCategoryForSeriesCandidate(
                    knownVideos,
                    storedFolderSourcesByVideoId,
                    incomingFolderSourcesByVideoId,
                    candidate,
                    source
                ).also {
                    categoryInheritanceTotalMs += SystemClock.elapsedRealtime() - inheritanceStartedAt
                }
            } else null
            val item = candidate.copy(
                size = querySize(uri),
                category = inheritedCategory ?: "全部分类"
            )
            val inserted = dataMutationLock.write {
                if (!beginImport()) return@write false
                try {
                    store.upsert(item)
                    folderSources[uri.toString()]?.let { store.saveVideoFolderSource(id, it) }
                    true
                } finally {
                    finishImport()
                }
            }
            if (!inserted) return@forEach

            knownVideos += item
            identityIndex.add(item)
            changedVideos += item
            added++
            pendingThumbnailVideoIds.add(id)
            scheduledThumbnailIds += id
            thumbnailExecutor.execute {
                var metadataWasStored = false
                var metadata: VideoMediaDetails? = null
                try {
                    // MediaMetadataRetriever may take seconds. Never hold the process-wide
                    // database lock while reading the source video or extracting a frame.
                    val extractedMetadata = ThumbnailStore.createVideoMetadata(app, uri, id)
                    metadata = extractedMetadata
                    dataMutationLock.write {
                        if (beginImport()) {
                            try {
                                val current = store.videoById(id)
                                if (current != null && current.uri == uri.toString()) {
                                    store.updateImportedMediaMetadata(id, extractedMetadata.thumbnailPath, extractedMetadata.durationMs)
                                    val updated = store.videoById(id)?.takeIf { it.uri == uri.toString() }
                                    metadataWasStored = updated?.thumbPath == extractedMetadata.thumbnailPath
                                }
                            } finally {
                                finishImport()
                            }
                        }
                    }
                } finally {
                    pendingThumbnailVideoIds.remove(id)
                    if (!metadataWasStored) ThumbnailStore.delete(app, metadata?.thumbnailPath)
                }
                if (metadataWasStored) metadataReadyIds += id
            }
        }
        // Automatically grouped series inherit an explicitly chosen custom cover.
        // Newly imported videos may not have extracted thumbnails yet; assigning
        // the shared cover now also prevents the async thumbnail job overwriting it.
        val folderSourcesByVideoId = knownVideos.mapNotNull { video ->
            (folderSources[video.uri] ?: storedFolderSourcesByVideoId[video.id])
                ?.let { video.id to it }
        }.toMap()
        val groupedItems = groupLibraryDisplayItems(
            knownVideos,
            folderSourcesByVideoId,
            store.manualSeriesGroups()
        )
        groupedItems.filterIsInstance<LibraryDisplayItem.Series>().forEach { series ->
            val sharedCustomCover = series.allVideos.asSequence()
                .mapNotNull { it.thumbPath }
                .firstOrNull { it.substringAfterLast('/').contains("-custom-") }
                ?: return@forEach
            val oldPaths = series.allVideos.mapNotNull { it.thumbPath }
                .filter { it != sharedCustomCover }.distinct()
            series.allVideos.forEach { member ->
                if (member.thumbPath != sharedCustomCover) {
                    store.updateMetadata(member.copy(thumbPath = sharedCustomCover))
                    val updated = member.copy(thumbPath = sharedCustomCover)
                    val knownIndex = knownVideos.indexOfFirst { it.id == member.id }
                    if (knownIndex >= 0) knownVideos[knownIndex] = updated
                    val changedIndex = changedVideos.indexOfFirst { it.id == member.id }
                    if (changedIndex >= 0) changedVideos[changedIndex] = updated
                    else changedVideos += updated
                }
            }
            oldPaths.forEach { oldPath ->
                if (!store.isAssetPathReferenced(oldPath)) ThumbnailStore.delete(app, oldPath)
            }
        }

        // Folder-based automatic series use their normalized folder identity as
        // a direct cover-inheritance path, independent of full-library regrouping.
        fun folderSeriesKey(source: VideoFolderSource): String {
            val segments = source.relativePath.replace('\\', '/')
                .split('/').filter { it.isNotBlank() }.toMutableList()
            val seasonOrExtras = Regex("""(?i)(?:(?:season|series|disc|disk|cd)\s*\d*|第?\s*[零〇一二两三四五六七八九十百\d]+\s*季|s\d{1,2}|extras?|bonus|specials?|trailers?|番外|番外篇|特别篇|特典|花絮|预告|预告片|幕后|sp|ova|ncop|nced)""")
            while (segments.size > 1 && seasonOrExtras.matches(segments.last())) {
                segments.removeAt(segments.lastIndex)
            }
            return source.treeUri + "|" + segments.joinToString("/")
        }
        val customCoverByFolder = knownVideos.mapNotNull { video ->
            val source = folderSources[video.uri] ?: storedFolderSourcesByVideoId[video.id]
            val cover = video.thumbPath?.takeIf {
                it.substringAfterLast('/').contains("-custom-")
            }
            if (source == null || cover == null) null
            else folderSeriesKey(source) to cover
        }.toMap()
        knownVideos.forEachIndexed { index, video ->
            if (video.id !in scheduledThumbnailIds) return@forEachIndexed
            val source = folderSources[video.uri] ?: storedFolderSourcesByVideoId[video.id] ?: return@forEachIndexed
            val inheritedCover = customCoverByFolder[folderSeriesKey(source)] ?: return@forEachIndexed
            if (video.thumbPath != inheritedCover) {
                store.updateMetadata(video.copy(thumbPath = inheritedCover))
                knownVideos[index] = video.copy(thumbPath = inheritedCover)
                val changedIndex = changedVideos.indexOfFirst { it.id == video.id }
                if (changedIndex >= 0) changedVideos[changedIndex] = knownVideos[index]
            }
        }

        // All thumbnail jobs for this import are queued on the same single-thread executor.
        // Notify the UI once after the batch finishes, not once per imported video.
        if (scheduledThumbnailIds.isNotEmpty()) {
            thumbnailExecutor.execute {
                val readyIds = metadataReadyIds.toList()
                if (readyIds.isNotEmpty()) {
                    Handler(Looper.getMainLooper()).post {
                        if (!closed) onMetadataReady(readyIds)
                    }
                }
            }
        }
        FrameDiagnosticLogger.event("folder_import", "import_complete",
            mapOf("incoming_count" to uris.size.toString(), "added_count" to added.toString(),
                "changed_count" to changedVideos.size.toString(),
                "category_inheritance_count" to categoryInheritanceCount.toString(),
                "category_inheritance_total_ms" to categoryInheritanceTotalMs.toString(),
                "duration_ms" to (SystemClock.elapsedRealtime() - importStartedAt).toString()))
        onProgress("正在完成导入…")
        return NativeLibraryImportResult(added, changedVideos)
    }

    fun importFolder(
        treeUri: Uri,
        onMetadataReady: (List<Long>) -> Unit = {},
        onProgress: (String) -> Unit = {}
    ): NativeLibraryImportResult {
        val requestedFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        val readWritePersisted = runCatching {
            app.contentResolver.takePersistableUriPermission(treeUri, requestedFlags)
            true
        }.getOrElse {
            Log.e("Frame", "Unable to persist read/write access for selected video folder", it)
            false
        }
        if (!readWritePersisted) {
            runCatching {
                app.contentResolver.takePersistableUriPermission(treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }.onFailure {
                Log.e("Frame", "Unable to persist read access for selected video folder", it)
            }
        }
        val persistedPermission = app.contentResolver.persistedUriPermissions.firstOrNull { it.uri == treeUri }
        if (persistedPermission?.isReadPermission != true) {
            Log.e("Frame", "Skipping folder import because persistent read permission was not granted")
            return NativeLibraryImportResult(0, emptyList())
        }
        Log.i(
            "Frame",
            "Selected video folder permission: read=${persistedPermission.isReadPermission}, " +
                "write=${persistedPermission.isWritePermission}, " +
                "readWritePersisted=$readWritePersisted"
        )
        val root = DocumentFile.fromTreeUri(app, treeUri)
            ?: return NativeLibraryImportResult(0, emptyList())
        val scanStartedAt = SystemClock.elapsedRealtime()
        val files = mutableListOf<Uri>()
        val folderSources = mutableMapOf<String, VideoFolderSource>()
        var scannedDirectories = 0
        var lastProgressAt = scanStartedAt
        FrameDiagnosticLogger.event("folder_scan", "scan_begin")
        onProgress("正在扫描文件夹…")
        fun collect(directory: DocumentFile, relativePath: String) {
            val directoryStartedAt = SystemClock.elapsedRealtime()
            scannedDirectories++
            val children = try {
                directory.listFiles().toList()
            } catch (error: Exception) {
                FrameDiagnosticLogger.event("folder_scan", "directory_read_failed",
                    mapOf("depth" to relativePath.count { it == '/' }.plus(if (relativePath.isBlank()) 0 else 1).toString(),
                        "error_type" to error.javaClass.simpleName,
                        "directory_index" to scannedDirectories.toString()))
                emptyList()
            }
            children.forEach { child ->
                runCatching {
                    if (child.isDirectory) {
                        val childPath = if (relativePath.isBlank()) child.name.orEmpty()
                            else "$relativePath/${child.name.orEmpty()}"
                        collect(child, childPath)
                    } else if (child.type?.startsWith("video/") == true) {
                        files += child.uri
                        folderSources[child.uri.toString()] = VideoFolderSource(treeUri.toString(), relativePath)
                    }
                }.onFailure { error ->
                    FrameDiagnosticLogger.event("folder_scan", "entry_read_failed",
                        mapOf("error_type" to error.javaClass.simpleName))
                }
            }
            val duration = SystemClock.elapsedRealtime() - directoryStartedAt
            FrameDiagnosticLogger.event("folder_scan", "directory_read_complete",
                mapOf("directory_index" to scannedDirectories.toString(),
                    "depth" to relativePath.count { it == '/' }.plus(if (relativePath.isBlank()) 0 else 1).toString(),
                    "child_count" to children.size.toString(), "video_count" to files.size.toString(),
                    "duration_ms" to duration.toString()))
            val now = SystemClock.elapsedRealtime()
            if (scannedDirectories == 1 || scannedDirectories % 5 == 0 || now - lastProgressAt >= 2000L) {
                lastProgressAt = now
                onProgress("正在扫描：已检查 $scannedDirectories 个文件夹，发现 ${files.size} 个视频")
            }
        }
        // Keep the selected root name in provenance so selecting a work folder
        // itself still provides a grouping title. Delete/subtitle lookup strips
        // this optional root prefix before traversing from the tree root.
        collect(root, root.name.orEmpty())
        FrameDiagnosticLogger.event("folder_scan", "scan_complete",
            mapOf("directory_count" to scannedDirectories.toString(), "video_count" to files.size.toString(),
                "duration_ms" to (SystemClock.elapsedRealtime() - scanStartedAt).toString()))
        onProgress("扫描完成，发现 ${files.size} 个视频，正在导入…")
        return importUris(
            files,
            onMetadataReady,
            folderSources,
            onProgress,
            allowRestoreDeletedSource = false
        )
    }

    /**
     * Rebinds an existing record to a different local video without changing its identity.
     * Notes, reviews, rating, details, watch timeline and cover remain attached to the same ID.
     */
    fun replaceVideoSource(videoId: Long, newUri: Uri): Boolean = withMutation {
        val current = store.videoById(videoId) ?: return@withMutation false
        if (sameDocumentIdentity(app.contentResolver, Uri.parse(current.uri), newUri)) return@withMutation false
        val conflictingVideo = store.allVideos().firstOrNull {
            it.id != videoId && sameDocumentIdentity(app.contentResolver, Uri.parse(it.uri), newUri)
        }

        val originalFileName = queryName(newUri).takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("无法读取新视频的文件名")
        val parsedFilename = VideoFilenameParser.parse(originalFileName)
        val metadata = ThumbnailStore.createVideoMetadata(
            app,
            newUri,
            (UUID.randomUUID().leastSignificantBits and Long.MAX_VALUE).coerceAtLeast(1L)
        )
        if (metadata.durationMs <= 0L && metadata.thumbnailPath == null) {
            throw IllegalArgumentException("无法读取新视频，请选择有效的视频文件")
        }

        var permissionConfirmed = app.contentResolver.persistedUriPermissions.any {
            it.uri == newUri && it.isReadPermission
        }
        if (!permissionConfirmed) {
            runCatching {
                app.contentResolver.takePersistableUriPermission(
                    newUri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }.onFailure {
                Log.e("Frame", "Unable to persist read access for replacement video", it)
            }
            permissionConfirmed = app.contentResolver.persistedUriPermissions.any {
                it.uri == newUri && it.isReadPermission
            }
        }
        if (!permissionConfirmed) {
            ThumbnailStore.delete(app, metadata.thumbnailPath)
            throw IllegalStateException("无法保存新视频的访问权限，请重新选择文件")
        }

        val parsedName = parsedFilename?.displayTitle
        val storedThumbnail = metadata.thumbnailPath.takeIf { current.thumbPath == null }
        val replaced = try {
            store.replaceVideoSource(
                id = videoId,
                uri = newUri.toString(),
                size = querySize(newUri),
                originalFileName = originalFileName,
                parsedName = parsedName,
                filenameMetadataJson = parsedFilename?.let { com.google.gson.Gson().toJson(it.metadata) },
                durationMs = metadata.durationMs,
                thumbnailPath = storedThumbnail,
                conflictingVideoId = conflictingVideo?.id
            )
        } catch (error: Exception) {
            ThumbnailStore.delete(app, metadata.thumbnailPath)
            throw error
        }
        if (!replaced) {
            ThumbnailStore.delete(app, metadata.thumbnailPath)
            return@withMutation false
        }
        if (storedThumbnail == null) ThumbnailStore.delete(app, metadata.thumbnailPath)
        true
    }

    fun subtitlePreference(videoId: Long): SubtitlePreference = store.subtitlePreference(videoId)

    fun saveSubtitlePreference(videoId: Long, preference: SubtitlePreference) = withMutation {
        store.saveSubtitlePreference(videoId, preference)
    }

    fun saveSubtitleTrack(videoId: Long, track: SubtitleTrackEntry) = withMutation {
        store.saveSubtitleTrack(videoId, track)
    }

    fun manualSubtitleTracks(videoId: Long): List<SubtitleTrackEntry> = store.subtitleTracks(videoId)

    fun hasVideoFolderSource(videoId: Long): Boolean {
        val source = store.videoFolderSource(videoId) ?: return false
        val treeUri = Uri.parse(source.treeUri)
        return app.contentResolver.persistedUriPermissions.any {
            it.uri == treeUri && it.isReadPermission
        }
    }

    fun hasWritableVideoFolderSource(videoId: Long): Boolean {
        val source = store.videoFolderSource(videoId) ?: return false
        val treeUri = Uri.parse(source.treeUri)
        val permissions = app.contentResolver.persistedUriPermissions
        val matchingPermission = permissions.firstOrNull { it.uri == treeUri }
        val hasWritePermission = matchingPermission?.isWritePermission == true
        if (!hasWritePermission) {
            Log.w(
                "Frame",
                "Video folder has no persisted write permission: videoId=$videoId"
            )
        }
        return hasWritePermission
    }

    fun registerVideoFolderSource(videoId: Long, videoUri: Uri, treeUri: Uri): Boolean = withMutation {
        runCatching {
            app.contentResolver.takePersistableUriPermission(
                treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }.onFailure {
            runCatching { app.contentResolver.takePersistableUriPermission(treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        }
        val hasPersistedRead = app.contentResolver.persistedUriPermissions.any {
            it.uri == treeUri && it.isReadPermission
        }
        if (!hasPersistedRead) {
            Log.e("Frame", "Unable to register video folder without persistent read permission")
            return@withMutation false
        }
        val root = DocumentFile.fromTreeUri(app, treeUri) ?: return@withMutation false
        fun find(directory: DocumentFile, relativePath: String): String? {
            directory.listFiles().forEach { child ->
                if (child.isDirectory) {
                    val next = if (relativePath.isBlank()) child.name.orEmpty() else "$relativePath/${child.name.orEmpty()}"
                    find(child, next)?.let { return it }
                } else if (sameDocument(child.uri, videoUri)) {
                    return relativePath
                }
            }
            return null
        }
        val parentPath = find(root, "") ?: return@withMutation false
        store.saveVideoFolderSource(videoId, VideoFolderSource(treeUri.toString(), parentPath))
        true
    }

    fun findSiblingSubtitles(videoId: Long, videoName: String): List<Pair<Uri, String>> {
        val source = store.videoFolderSource(videoId) ?: return emptyList()
        return runCatching {
            val root = DocumentFile.fromTreeUri(app, Uri.parse(source.treeUri)) ?: return emptyList()
            var directory = root
            val storedSegments = source.relativePath.split('/').filter { it.isNotBlank() }
            val pathSegments = if (storedSegments.firstOrNull() == root.name) storedSegments.drop(1) else storedSegments
            pathSegments.forEach { segment ->
                directory = directory.findFile(segment) ?: return emptyList()
            }
            val siblings = directory.listFiles()
            val storedVideoUri = store.videoById(videoId)?.uri
            val actualVideoName = siblings.firstOrNull { storedVideoUri != null && sameDocument(it.uri, Uri.parse(storedVideoUri)) }?.name ?: videoName
            val baseName = actualVideoName.substringBeforeLast('.', actualVideoName).trim()
            siblings
                .filter { !it.isDirectory && fileExtension(it.name) in setOf("srt", "ass", "ssa", "vtt") }
                .mapNotNull { file ->
                    val name = file.name ?: return@mapNotNull null
                    val subtitleBase = name.substringBeforeLast('.', name)
                    val exact = subtitleBase.equals(baseName, ignoreCase = true)
                    val languageVariant = subtitleBase.startsWith("$baseName.", ignoreCase = true) ||
                        subtitleBase.startsWith("${baseName}_", ignoreCase = true) ||
                        subtitleBase.startsWith("$baseName-", ignoreCase = true)
                    if (exact || languageVariant) Triple(file.uri, name, exact) else null
                }
                .sortedWith(compareByDescending<Triple<Uri, String, Boolean>> { it.third }.thenBy { it.second.lowercase(Locale.ROOT) })
                .map { it.first to it.second }
        }.getOrDefault(emptyList())
    }



    private fun sameDocument(first: Uri, second: Uri): Boolean {
        if (first == second) return true
        val firstId = runCatching { DocumentsContract.getDocumentId(first) }.getOrNull()
        val secondId = runCatching { DocumentsContract.getDocumentId(second) }.getOrNull()
        return firstId != null && firstId == secondId
    }

    private fun fileExtension(name: String?): String = name?.substringAfterLast('.', "")?.lowercase(Locale.ROOT).orEmpty()

    fun update(item: VideoItem) = withMutation { store.updateMetadata(item) }

    fun updateStatus(videoId: Long, target: String) = withMutation { store.updateStatus(videoId, target) }

    fun replaceAll(
        items: List<VideoItem>,
        reviews: List<ReviewEntry>? = null,
        categories: List<String>? = null,
        watchTimes: List<BackupWatchTime> = emptyList(),
        folderSources: List<BackupFolderSource> = emptyList(),
        subtitlePreferences: List<BackupSubtitlePreference> = emptyList(),
        subtitleTracks: List<BackupSubtitleTrack> = emptyList(),
        assets: List<BackupAsset> = emptyList(),
        movieReviews: List<MovieReviewEntry>? = null,
        manualSeriesGroups: List<ManualSeriesGroup> = emptyList(),
        seriesTitleOverrides: Map<String, String> = emptyMap(),
        seriesDetails: Map<String, String?> = emptyMap()
    ) = dataMutationLock.write {
        if (!beginImport()) return@write
        try {
        val oldThumbnails = store.allVideos().mapNotNull { it.thumbPath }.toSet()
        val oldReviewCovers = (store.allReviews().mapNotNull { it.coverPath } +
            store.allMovieReviews().mapNotNull { it.coverPath }).toSet()
        val oldPersistedPermissions = app.contentResolver.persistedUriPermissions.toList()
        val retainedUris = buildSet {
            items.mapNotNullTo(this) { runCatching { Uri.parse(it.uri) }.getOrNull() }
            folderSources.mapNotNullTo(this) { runCatching { Uri.parse(it.source.treeUri) }.getOrNull() }
            subtitlePreferences.mapNotNullTo(this) {
                it.preference.selectedUri?.let { value -> runCatching { Uri.parse(value) }.getOrNull() }
            }
            subtitleTracks.mapNotNullTo(this) {
                runCatching { Uri.parse(it.track.uri) }.getOrNull()
            }
        }
        val restoredAssetPaths = mutableMapOf<Pair<String, Long>, String>()
        val restoredAssetPathsByReference = mutableMapOf<String, String>()
        val createdAssetFiles = mutableListOf<File>()

        var restoredAssetBytes = 0L
        try {
            val videoIds = items.map { it.id }.toSet()
            val reviewIds = reviews.orEmpty().map { it.id }.toSet()
            val movieReviewIds = movieReviews.orEmpty().map { it.id }.toSet()
            val seenAssets = mutableSetOf<Pair<String, Long>>()

            assets.forEach { asset ->
                val key = asset.kind to asset.ownerId
                require(seenAssets.add(key)) { "重复的备份资源：" + asset.kind + "/" + asset.ownerId }
                val ownerExists = when (asset.kind) {
                    "video_thumbnail" -> asset.ownerId in videoIds
                    "review_cover" -> asset.ownerId in reviewIds
                    "movie_review_cover" -> asset.ownerId in movieReviewIds
                    else -> throw IllegalArgumentException("不支持的备份资源类型：" + asset.kind)
                }
                require(ownerExists) { "备份资源找不到对应记录：" + asset.kind + "/" + asset.ownerId }

                if (asset.assetRef != null) {
                    require(asset.assetRef.isNotBlank() && asset.dataBase64.isEmpty()) {
                        "备份资源引用格式无效：" + asset.kind + "/" + asset.ownerId
                    }
                    val sharedPath = restoredAssetPathsByReference[asset.assetRef]
                        ?: throw IllegalArgumentException("备份资源引用不存在：" + asset.assetRef)
                    val sharedFile = File(sharedPath)
                    val compatibleReference = when (asset.kind) {
                        "video_thumbnail" -> isOwnedFile(sharedFile, "video-thumbnails")
                        "review_cover" -> isOwnedFile(sharedFile, "review_covers")
                        "movie_review_cover" ->
                            isOwnedFile(sharedFile, "review_covers") || isOwnedFile(sharedFile, "video-thumbnails")
                        else -> false
                    }
                    require(compatibleReference) { "备份资源引用类型不匹配：" + asset.kind + "/" + asset.ownerId }
                    restoredAssetPaths[key] = sharedPath
                    restoredAssetPathsByReference["${asset.kind}/${asset.ownerId}"] = sharedPath
                    return@forEach
                }

                require(asset.dataBase64.isNotEmpty() && asset.dataBase64.length <= MAX_BACKUP_ASSET_BASE64_CHARS) {
                    "备份资源超过单文件大小限制：" + asset.kind + "/" + asset.ownerId
                }
                val bytes = Base64.decode(asset.dataBase64, Base64.DEFAULT)
                require(bytes.isNotEmpty() && bytes.size <= MAX_BACKUP_ASSET_BYTES) {
                    "备份资源为空或超过单文件大小限制：" + asset.kind + "/" + asset.ownerId
                }
                restoredAssetBytes += bytes.size
                require(restoredAssetBytes <= MAX_BACKUP_TOTAL_ASSET_BYTES) { "备份图片总量超过限制" }
                val imageOptions = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, imageOptions)
                require(imageOptions.outWidth > 0 && imageOptions.outHeight > 0) {
                    "备份图片无法解码：" + asset.kind + "/" + asset.ownerId
                }
                val imagePixels = imageOptions.outWidth.toLong() * imageOptions.outHeight.toLong()
                require(
                    imageOptions.outWidth <= MAX_BACKUP_IMAGE_DIMENSION &&
                        imageOptions.outHeight <= MAX_BACKUP_IMAGE_DIMENSION &&
                        imagePixels <= MAX_BACKUP_IMAGE_PIXELS
                ) {
                    "备份图片分辨率超过安全限制：" + asset.kind + "/" + asset.ownerId
                }

                val directoryName = if (asset.kind == "video_thumbnail") "video-thumbnails" else "review_covers"
                val directory = ensureOwnedDirectory(directoryName)
                    ?: throw IllegalStateException("备份资源目录不安全或无法创建")
                val target = File(directory, "backup_" + asset.kind + "_" + asset.ownerId + "_" + UUID.randomUUID() + ".jpg")
                createdAssetFiles += target
                java.io.FileOutputStream(target).use { output ->
                    output.write(bytes)
                    output.fd.sync()
                }
                check(target.isFile && target.length() == bytes.size.toLong()) { "备份资源写入不完整" }
                restoredAssetPaths[key] = target.absolutePath
                restoredAssetPathsByReference["${asset.kind}/${asset.ownerId}"] = target.absolutePath
            }
        } catch (error: Exception) {
            createdAssetFiles.forEach { it.delete() }
            throw BackupAssetException("备份中的封面或缩略图无效，数据未导入", error)
        }

        val restored = items.map { item ->
            item.copy(
                thumbPath = restoredAssetPaths["video_thumbnail" to item.id],
                category = if (item.category == "全部") "全部分类" else item.category
            )
        }
        val restoredReviews = reviews?.map { review ->
            review.copy(
                coverPath = restoredAssetPaths["review_cover" to review.id]
            )
        }
        val restoredMovieReviews = movieReviews?.map { review ->
            review.copy(
                coverPath = restoredAssetPaths["movie_review_cover" to review.id]
            )
        }
        val restoredCategories = (categories?.takeIf { it.isNotEmpty() }
            ?: (listOf("我的最爱") + restored.map { it.category } + "全部分类")).let { names ->
            listOf("我的最爱") +
                names.filterNot { it == "全部" || it == "全部分类" || it == "我的最爱" }.distinct() +
                "全部分类"
        }
        try {
            synchronized(this) {
                flushWatchTime()
                store.replaceAll(
                    restored, restoredCategories, restoredReviews,
                    watchTimes, folderSources, subtitlePreferences, subtitleTracks, restoredMovieReviews,
                    manualSeriesGroups, seriesTitleOverrides, seriesDetails
                )
                pendingWatchTimes.clear()
                pendingWatchTimeTotalMs = 0L
            }
        } catch (error: Exception) {
            createdAssetFiles.forEach { it.delete() }
            throw error
        }
        oldPersistedPermissions.filter { it.uri !in retainedUris }.forEach { permission ->
            val flags = (if (permission.isReadPermission) Intent.FLAG_GRANT_READ_URI_PERMISSION else 0) or
                (if (permission.isWritePermission) Intent.FLAG_GRANT_WRITE_URI_PERMISSION else 0)
            if (flags != 0) {
                runCatching { app.contentResolver.releasePersistableUriPermission(permission.uri, flags) }
                    .onFailure { Log.w("Frame", "Unable to release obsolete URI permission after restore", it) }
            }
        }
        oldThumbnails.forEach { path ->
            val stillReferenced = store.isAssetPathReferenced(path)
            if (!stillReferenced) ThumbnailStore.delete(app, path)
        }
        val currentReviewCovers = (store.allReviews().mapNotNull { it.coverPath } +
            store.allMovieReviews().mapNotNull { it.coverPath }).toSet()
        (oldReviewCovers - currentReviewCovers).distinct().forEach(::deleteOwnedReviewCoverIfUnreferenced)
        } finally {
            finishImport()
        }
    }

    fun rename(id: Long, name: String): VideoItem? = withMutation {
        val current = store.videoById(id) ?: return@withMutation null
        val titleUpdate = prepareManualVideoTitleUpdate(name, current.filenameMetadataJson)
        val updated = current.copy(
            name = titleUpdate.name,
            filenameMetadataJson = titleUpdate.filenameMetadataJson,
            nameManuallyEdited = true
        )
        store.updateMetadata(updated)
        updated
    }

    fun favorite(id: Long) = withMutation {
        store.videoById(id)?.let {
            store.updateMetadata(it.copy(isFav = !it.isFav))
        }
    }

    fun moveCategory(id: Long, category: String) = withMutation {
        store.videoById(id)?.let {
            store.updateMetadata(it.copy(category = category))
        }
    }

    fun updateCovers(ids: Collection<Long>, source: Uri): List<VideoItem> = withMutation {
        val items = ids.distinct().mapNotNull(store::videoById)
        if (items.isEmpty()) return@withMutation emptyList()
        val sharedPath = ThumbnailStore.saveCustomCover(app, source, items.first().id)
            ?: return@withMutation emptyList()
        val oldPaths = items.mapNotNull { it.thumbPath }.distinct()
        items.forEach { item -> store.updateMetadata(item.copy(thumbPath = sharedPath)) }
        oldPaths.filter { it != sharedPath }.forEach { oldPath ->
            if (!store.isAssetPathReferenced(oldPath)) ThumbnailStore.delete(app, oldPath)
        }
        items.map { it.copy(thumbPath = sharedPath) }
    }

    fun updateCover(id: Long, source: Uri): Boolean = withMutation {
        val item = store.videoById(id) ?: return@withMutation false
        val path = ThumbnailStore.saveCustomCover(app, source, id) ?: return@withMutation false
        store.updateMetadata(item.copy(thumbPath = path))
        if (item.thumbPath != path) {
            val stillReferenced = item.thumbPath?.let(store::isAssetPathReferenced) ?: false
            if (!stillReferenced) ThumbnailStore.delete(app, item.thumbPath)
        }
        true
    }

    fun removeFromLibrary(id: Long) = withMutation {
        store.setInLibrary(id, false)
    }

    fun mediaStoreUriForVideo(id: Long): Uri? {
        val item = store.videoById(id) ?: return null
        val uri = Uri.parse(item.uri)
        if (uri.authority == MediaStore.AUTHORITY && uri.pathSegments.any { it == "video" }) {
            return uri
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val convertedUri = runCatching { MediaStore.getMediaUri(app, uri) }.getOrNull()
            if (convertedUri != null) return convertedUri
        }
        val documentId = runCatching {
            if (DocumentsContract.isDocumentUri(app, uri)) DocumentsContract.getDocumentId(uri) else null
        }.getOrNull() ?: return null
        val mediaId = documentId.takeIf { it.startsWith("video:") }
            ?.substringAfter(':')?.toLongOrNull() ?: return null
        return ContentUris.withAppendedId(MediaStore.Video.Media.getContentUri("external"), mediaId)
    }

    fun hasWritableDirectDocument(id: Long): Boolean {
        val item = store.videoById(id) ?: return false
        val uri = Uri.parse(item.uri)
        if (!runCatching { DocumentsContract.isDocumentUri(app, uri) }.getOrDefault(false)) return false
        return app.contentResolver.persistedUriPermissions.any {
            it.uri == uri && it.isWritePermission
        }
    }

    fun deleteDirectDocument(id: Long): Boolean = withMutation {
        val item = store.videoById(id) ?: return@withMutation false
        val uri = Uri.parse(item.uri)
        if (!runCatching { DocumentsContract.isDocumentUri(app, uri) }.getOrDefault(false)) {
            return@withMutation false
        }
        val hasWriteGrant = app.contentResolver.persistedUriPermissions.any {
            it.uri == uri && it.isWritePermission
        }
        if (!hasWriteGrant) {
            Log.w("Frame", "Direct document delete denied: missing persisted write grant, videoId=$id")
            return@withMutation false
        }
        runCatching { DocumentsContract.deleteDocument(app.contentResolver, uri) }
            .onFailure { Log.e("Frame", "Direct document delete failed, videoId=$id", it) }
            .getOrDefault(false)
    }

    fun deleteFolderVideo(id: Long): Boolean = withMutation {
        val item = store.videoById(id) ?: return@withMutation false
        val source = store.videoFolderSource(id) ?: return@withMutation false
        val treeUri = Uri.parse(source.treeUri)
        val permission = app.contentResolver.persistedUriPermissions.firstOrNull {
            it.uri == treeUri
        }
        if (permission?.isWritePermission != true) {
            Log.w(
                "Frame",
                "Folder video delete denied: missing persisted write grant, " +
                    "videoId=$id, authority=${treeUri.authority}"
            )
            return@withMutation false
        }

        val storedSegments = source.relativePath.split('/').filter { it.isNotBlank() }
        var stage = "open_tree"
        runCatching {
            var directory = DocumentFile.fromTreeUri(app, treeUri)
                ?: run {
                    Log.w("Frame", "Folder video delete failed at $stage: tree root unavailable, videoId=$id")
                    return@runCatching false
                }
            val pathSegments = if (storedSegments.firstOrNull() == directory.name) {
                storedSegments.drop(1)
            } else {
                storedSegments
            }

            for (segment in pathSegments) {
                stage = "resolve_parent"
                val next = directory.findFile(segment)
                if (next == null || !next.isDirectory) {
                    Log.w(
                        "Frame",
                        "Folder video delete failed at $stage: directory not found, " +
                            "videoId=$id, depth=${pathSegments.indexOf(segment) + 1}"
                    )
                    return@runCatching false
                }
                directory = next
            }

            stage = "list_target_directory"
            val children = directory.listFiles()
            val targetUri = Uri.parse(item.uri)
            stage = "match_target_document"
            val target = children.firstOrNull { child ->
                !child.isDirectory &&
                    sameDocumentIdentity(app.contentResolver, child.uri, targetUri)
            }
            if (target == null) {
                Log.w(
                    "Frame",
                    "Folder video delete failed at $stage: target URI not found, " +
                        "videoId=$id, childCount=${children.size}, " +
                        "targetAuthority=${targetUri.authority}, treeAuthority=${treeUri.authority}"
                )
                return@runCatching false
            }

            stage = "delete_target"
            val deleted = target.delete()
            if (!deleted) {
                Log.w(
                    "Frame",
                    "Folder video delete failed at $stage: provider returned false, " +
                        "videoId=$id, targetAuthority=${target.uri.authority}"
                )
            } else {
                Log.i("Frame", "Folder video deleted through selected tree, videoId=$id")
            }
            deleted
        }.onFailure { error ->
            Log.e(
                "Frame",
                "Folder video delete failed at $stage, videoId=$id, " +
                    "treeAuthority=${treeUri.authority}, pathDepth=${storedSegments.size}",
                error
            )
        }.getOrDefault(false)
    }

    fun markLocalVideoDeleted(id: Long): Boolean = withMutation {
        store.videoById(id) ?: return@withMutation false
        store.updateLibraryState(id, inLibrary = false, fileDeleted = true)
        true
    }

    fun clearRecent() = withMutation {
        flushWatchTime()
        store.clearRecentTimestamps()
    }

    fun deleteRecent(id: Long) = withMutation {
        flushWatchTime()
        store.clearRecentTimestamp(id)
    }

    fun clearUnusedCache(onComplete: (CacheCleanupResult) -> Unit) {
        thumbnailExecutor.execute {
            val result = runCatching {
                dataMutationLock.write {
                    if (!beginImport()) return@write CacheCleanupResult(0, 0L)
                    try {
                        clearUnusedCacheLocked()
                    } finally {
                        finishImport()
                    }
                }
            }.getOrDefault(CacheCleanupResult(0, 0L))
            Handler(Looper.getMainLooper()).post {
                if (!closed) onComplete(result)
            }
        }
    }

    private fun clearUnusedCacheLocked(): CacheCleanupResult {
                val pendingThumbnailPaths = pendingThumbnailVideoIds.map { id ->
                    File(File(app.filesDir, "video-thumbnails"), "$id.jpg").path
                }
                val retainedThumbnails = (
                    store.allVideos().mapNotNull { it.thumbPath } +
                        store.allReviews().mapNotNull { it.coverPath } +
                        store.allMovieReviews().mapNotNull { it.coverPath } +
                        pendingThumbnailPaths
                    ).mapNotNull { path -> runCatching { File(path).canonicalPath }.getOrNull() }
                    .toSet()
                val retainedReviewCovers = (store.allReviews().mapNotNull { it.coverPath } +
                    store.allMovieReviews().mapNotNull { it.coverPath })
                    .mapNotNull { path -> runCatching { File(path).canonicalPath }.getOrNull() }
                    .toSet()
                var deletedFiles = 0
                var freedBytes = 0L

                fun removeUnreferenced(directory: File, retainedPaths: Set<String>) {
                    directory.listFiles()?.forEach { file ->
                        if (file.isFile) {
                            val path = runCatching { file.canonicalPath }.getOrNull()
                            if (path != null && path !in retainedPaths) {
                                val size = file.length()
                                if (runCatching { file.delete() }.getOrDefault(false)) {
                                    deletedFiles++
                                    freedBytes += size
                                }
                            }
                        }
                    }
                }

                ownedDirectory("video-thumbnails")?.let {
                    removeUnreferenced(it, retainedThumbnails)
                }
                ownedDirectory("review_covers")?.let {
                    removeUnreferenced(it, retainedReviewCovers)
                }

                clearTemporaryCacheFiles(app.cacheDir) { size ->
                    deletedFiles++
                    freedBytes += size
                }
        return CacheCleanupResult(deletedFiles, freedBytes)
    }

    fun clearAll() = dataMutationLock.write {
        if (!beginImport()) return@write
        try {
        val thumbnailPaths = synchronized(this) {
            flushWatchTime()
            val paths = store.allVideos().mapNotNull { it.thumbPath }
            store.clear()
            pendingWatchTimes.clear()
            pendingWatchTimeTotalMs = 0L
            paths
        }
        thumbnailPaths.forEach { ThumbnailStore.delete(app, it) }
        ownedDirectory("review_covers")?.listFiles()?.forEach { file ->
            if (isOwnedFile(file, "review_covers")) runCatching { file.delete() }
        }
        ThumbnailStore.clear(app)
        store.saveCategories(listOf("全部分类", "我的最爱"))
        app.contentResolver.persistedUriPermissions.toList().forEach { permission ->
            val flags = (if (permission.isReadPermission) Intent.FLAG_GRANT_READ_URI_PERMISSION else 0) or
                (if (permission.isWritePermission) Intent.FLAG_GRANT_WRITE_URI_PERMISSION else 0)
            if (flags != 0) {
                runCatching { app.contentResolver.releasePersistableUriPermission(permission.uri, flags) }
                    .onFailure { Log.w("Frame", "Unable to release persisted URI permission", it) }
            }
        }
        } finally {
            finishImport()
        }
    }

    fun saveCategories(names: List<String>) = withMutation { store.saveCategories(names) }

    fun recordWatchTime(videoId: Long, durationMs: Long, timestamp: Long = System.currentTimeMillis()) =
        dataMutationLock.write {
            if (closed || durationMs <= 0L) return@write
            synchronized(this) {
                if (closed || !store.containsVideo(videoId)) return@write
                val dayKey = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(timestamp))
                val key = videoId to dayKey
                pendingWatchTimes[key] = (pendingWatchTimes[key] ?: 0L) + durationMs
                pendingWatchTimeTotalMs += durationMs
                if (pendingWatchTimeTotalMs >= 10_000L) flushWatchTime()
            }
        }

    @Synchronized fun flushWatchTime() {
        val pending = pendingWatchTimes.toList()
        for ((key, durationMs) in pending) {
            val saved = runCatching { store.addWatchTime(key.first, key.second, durationMs) }.isSuccess
            if (saved) {
                pendingWatchTimes.remove(key)
                pendingWatchTimeTotalMs = (pendingWatchTimeTotalMs - durationMs).coerceAtLeast(0L)
            }
        }
    }

    fun weeklyWatchTimeMs(now: Long = System.currentTimeMillis()): Long = withMutation {
        flushWatchTime()
        val calendar = java.util.Calendar.getInstance().apply {
            timeInMillis = now
            firstDayOfWeek = java.util.Calendar.MONDAY
            set(java.util.Calendar.DAY_OF_WEEK, java.util.Calendar.MONDAY)
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val firstDay = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(calendar.time)
        store.watchTimeSince(firstDay)
    }

    fun videoDurationMs(id: Long): Long = store.videoDurationMs(id)

    fun updatePlayback(
        id: Long,
        positionMs: Long,
        durationMs: Long,
        ended: Boolean = false,
        lastPlayedAt: Long = System.currentTimeMillis(),
        expectedUri: String? = null
    ) = withMutation {
        store.updatePlayback(id, positionMs, durationMs, ended, lastPlayedAt, expectedUri)
    }

    private fun queryName(uri: Uri): String {
        var result: String? = null
        app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst()) result = cursor.getString(0) }
        return result ?: uri.lastPathSegment?.substringAfterLast('/') ?: "未命名视频"
    }

    private fun querySize(uri: Uri): String {
        var bytes = 0L
        app.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst()) bytes = cursor.getLong(0) }
        return if (bytes > 0) String.format(Locale.getDefault(), "%.1f MB", bytes / 1048576f) else ""
    }

    private inline fun <T> withMutation(block: () -> T): T {
        val requestedAt = SystemClock.elapsedRealtime()
        return dataMutationLock.write {
            val lockAcquiredAt = SystemClock.elapsedRealtime()
            if (!beginImport()) throw IllegalStateException("Repository is closed")
            try {
                block()
            } catch (error: Exception) {
                FrameDiagnosticLogger.event(
                    "repository",
                    "mutation_failed",
                    mapOf("error_type" to error.javaClass.simpleName)
                )
                throw error
            } finally {
                finishImport()
                val totalDuration = SystemClock.elapsedRealtime() - requestedAt
                if (totalDuration >= 200L) {
                    FrameDiagnosticLogger.event(
                        "repository",
                        "slow_mutation",
                        mapOf(
                            "lock_wait_ms" to (lockAcquiredAt - requestedAt).toString(),
                            "total_duration_ms" to totalDuration.toString(),
                            "thread" to Thread.currentThread().name
                        )
                    )
                }
            }
        }
    }

    @Synchronized private fun beginImport(): Boolean {
        if (closed) return false
        activeImports++
        return true
    }

    @Synchronized private fun finishImport() {
        activeImports = (activeImports - 1).coerceAtLeast(0)
        if (closed && activeImports == 0) scheduleBackgroundClose()
    }

    @Synchronized private fun scheduleBackgroundClose() {
        if (backgroundCloseScheduled) return
        backgroundCloseScheduled = true
        // The close task runs after all queued thumbnail/cache tasks and after active imports finish.
        thumbnailExecutor.execute {
            dataMutationLock.write {
                flushWatchTime()
                store.close()
            }
        }
        thumbnailExecutor.shutdown()
    }

    fun close() = dataMutationLock.write {
        synchronized(this) {
            if (closed) return@write
            closed = true
            // Persist sub-threshold watch time before returning; queued cleanup still owns final DB close.
            flushWatchTime()
            if (activeImports == 0) scheduleBackgroundClose()
        }
    }
}
