package com.frame.cinema

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicLong

internal data class NativeLibraryStartupSnapshot(
    val videos: List<VideoItem>,
    val folderSources: Map<Long, VideoFolderSource>,
    val categories: List<String>,
    val weeklyWatchTimeMs: Long
)

internal data class NativeLibraryStartupMetadata(
    val categories: List<String>,
    val weeklyWatchTimeMs: Long
)

internal data class NativeLibraryLibraryRefreshSnapshot(
    val videos: List<VideoItem>,
    val categories: List<String>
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
            repository.withConsistentRead {
                val videos = repository.videos()
                NativeLibraryStartupSnapshot(
                    videos = videos,
                    folderSources = repository.folderSources(videos.map { it.id })
                        .associate { it.videoId to it.source },
                    categories = repository.categories(),
                    weeklyWatchTimeMs = repository.weeklyWatchTimeMs()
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
        val snapshot = withContext(Dispatchers.IO) {
            val library = repository.withConsistentRead {
                val videos = repository.videos()
                NativeLibraryStartupSnapshot(
                    videos = videos,
                    folderSources = repository.folderSources(videos.map { it.id })
                        .associate { it.videoId to it.source },
                    categories = repository.categories(),
                    weeklyWatchTimeMs = repository.weeklyWatchTimeMs()
                )
            }
            val records = if (includeRecords) repository.loadRecordsPageSnapshot() else null
            NativeLibraryRefreshSnapshot(library, records)
        }
        if (refreshGeneration.get() != request) return null
        return snapshot
    }
}
