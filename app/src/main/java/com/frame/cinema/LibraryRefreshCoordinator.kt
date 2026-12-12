package com.frame.cinema

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicLong

internal data class NativeLibraryStartupSnapshot(
    val videos: List<VideoItem>,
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
 * Owns page-scoped database loading so the Activity only applies results to UI state.
 * The library is loaded at startup; complete record data is fetched only on demand.
 */
internal class LibraryRefreshCoordinator {
    private val refreshGeneration = AtomicLong(0L)
    private val recordsGeneration = AtomicLong(0L)

    suspend fun loadStartupMetadata(repository: NativeLibraryRepository): NativeLibraryStartupMetadata =
        withContext(Dispatchers.IO) {
            NativeLibraryStartupMetadata(
                categories = repository.categories(),
                weeklyWatchTimeMs = repository.weeklyWatchTimeMs()
            )
        }

    suspend fun loadLibraryVideos(repository: NativeLibraryRepository): List<VideoItem> =
        withContext(Dispatchers.IO) { repository.videos() }

    suspend fun loadRecords(repository: NativeLibraryRepository): NativeLibraryRecordsSnapshot? {
        val request = recordsGeneration.incrementAndGet()
        val snapshot = withContext(Dispatchers.IO) { repository.loadRecordsPageSnapshot() }
        return snapshot.takeIf { recordsGeneration.get() == request }
    }

    suspend fun refreshLibrary(repository: NativeLibraryRepository): NativeLibraryLibraryRefreshSnapshot =
        withContext(Dispatchers.IO) {
            NativeLibraryLibraryRefreshSnapshot(
                videos = repository.videos(),
                categories = repository.categories()
            )
        }

    suspend fun refresh(
        repository: NativeLibraryRepository,
        includeRecords: Boolean
    ): NativeLibraryRefreshSnapshot? {
        val request = refreshGeneration.incrementAndGet()
        val recordsRequest = recordsGeneration.incrementAndGet()
        val snapshot = withContext(Dispatchers.IO) {
            val library = NativeLibraryStartupSnapshot(
                videos = repository.videos(),
                categories = repository.categories(),
                weeklyWatchTimeMs = repository.weeklyWatchTimeMs()
            )
            val records = if (includeRecords) repository.loadRecordsPageSnapshot() else null
            NativeLibraryRefreshSnapshot(library, records)
        }
        if (refreshGeneration.get() != request) return null
        return if (includeRecords && recordsGeneration.get() != recordsRequest) {
            snapshot.copy(records = null)
        } else {
            snapshot
        }
    }
}
