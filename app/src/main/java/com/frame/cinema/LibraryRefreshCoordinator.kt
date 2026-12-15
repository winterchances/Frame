package com.frame.cinema

import android.util.Log
import android.os.SystemClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicLong

internal data class NativeLibraryStartupSnapshot(
    val videos: List<VideoItem>,
    val folderSources: Map<Long, VideoFolderSource>,
    val manualGroups: List<ManualSeriesGroup>,
    val seriesTitleOverrides: Map<String, String>,
    val categories: List<String>,
    val weeklyWatchTimeMs: Long
)

internal data class NativeLibraryRefreshSnapshot(
    val library: NativeLibraryStartupSnapshot,
    val records: NativeLibraryRecordsSnapshot?
)

/**
 * Owns database snapshots for the library and records pages.
 * Library videos and their folder provenance are read together once at startup;
 * complete record data is loaded on demand and retained by the UI state owner.
 */
internal class LibraryRefreshCoordinator {
    private val refreshGeneration = AtomicLong(0L)

    suspend fun loadStartupSnapshot(repository: NativeLibraryRepository): NativeLibraryStartupSnapshot =
        withContext(Dispatchers.IO) {
            val totalStartedAt = SystemClock.elapsedRealtime()
            FrameDiagnosticLogger.event("library_startup", "snapshot_begin")
            repository.withConsistentRead {
                val videosStartedAt = SystemClock.elapsedRealtime()
                val videos = repository.videos()
                FrameDiagnosticLogger.event(
                    "library_startup",
                    "videos_loaded",
                    mapOf(
                        "count" to videos.size.toString(),
                        "duration_ms" to (SystemClock.elapsedRealtime() - videosStartedAt).toString()
                    )
                )
                val sourcesStartedAt = SystemClock.elapsedRealtime()
                val folderSources = repository.folderSources(videos.map { it.id })
                    .associate { it.videoId to it.source }
                FrameDiagnosticLogger.event(
                    "library_startup",
                    "folder_sources_loaded",
                    mapOf(
                        "count" to folderSources.size.toString(),
                        "duration_ms" to (SystemClock.elapsedRealtime() - sourcesStartedAt).toString()
                    )
                )
                val manualGroups = repository.manualSeriesGroups()
                val seriesTitleOverrides = repository.seriesTitleOverrides()
                val categories = repository.categories()
                val watchTimeStartedAt = SystemClock.elapsedRealtime()
                val weeklyWatchTimeMs = repository.weeklyWatchTimeMs()
                FrameDiagnosticLogger.event(
                    "library_startup",
                    "snapshot_complete",
                    mapOf(
                        "videos" to videos.size.toString(),
                        "folder_sources" to folderSources.size.toString(),
                        "categories" to categories.size.toString(),
                        "watch_time_duration_ms" to (SystemClock.elapsedRealtime() - watchTimeStartedAt).toString(),
                        "total_duration_ms" to (SystemClock.elapsedRealtime() - totalStartedAt).toString()
                    )
                )
                NativeLibraryStartupSnapshot(
                    videos = videos,
                    folderSources = folderSources,
                    manualGroups = manualGroups,
                    seriesTitleOverrides = seriesTitleOverrides,
                    categories = categories,
                    weeklyWatchTimeMs = weeklyWatchTimeMs
                )
            }
        }

    suspend fun loadRecords(repository: NativeLibraryRepository): NativeLibraryRecordsSnapshot =
        withContext(Dispatchers.IO) {
            repository.loadRecordsPageSnapshot().also { snapshot ->
                Log.i(
                    "FrameRecordsDiag",
                    "snapshot videos=${snapshot.videos.size}, reviews=${snapshot.reviews.size}, movieReviews=${snapshot.movieReviews.size}, folderSources=${snapshot.folderSources.size}"
                )
            }
        }

    suspend fun refresh(
        repository: NativeLibraryRepository,
        includeRecords: Boolean
    ): NativeLibraryRefreshSnapshot? {
        val request = refreshGeneration.incrementAndGet()
        val startedAt = SystemClock.elapsedRealtime()
        FrameDiagnosticLogger.event(
            "library_refresh",
            "begin",
            mapOf("include_records" to includeRecords.toString(), "request" to request.toString())
        )
        val snapshot = withContext(Dispatchers.IO) {
            repository.withConsistentRead {
                val videos = repository.videos()
                val folderSources = repository.folderSources(videos.map { it.id })
                    .associate { it.videoId to it.source }
                val library = NativeLibraryStartupSnapshot(
                    videos = videos,
                    folderSources = folderSources,
                    manualGroups = repository.manualSeriesGroups(),
                    seriesTitleOverrides = repository.seriesTitleOverrides(),
                    categories = repository.categories(),
                    weeklyWatchTimeMs = repository.weeklyWatchTimeMs()
                )
                val records = if (includeRecords) repository.loadRecordsPageSnapshot() else null
                NativeLibraryRefreshSnapshot(library, records)
            }
        }
        FrameDiagnosticLogger.event(
            "library_refresh",
            "complete",
            mapOf(
                "request" to request.toString(),
                "duration_ms" to (SystemClock.elapsedRealtime() - startedAt).toString(),
                "video_count" to snapshot.library.videos.size.toString(),
                "folder_source_count" to snapshot.library.folderSources.size.toString(),
                "stale" to (refreshGeneration.get() != request).toString()
            )
        )
        if (refreshGeneration.get() != request) return null
        return snapshot
    }
}
