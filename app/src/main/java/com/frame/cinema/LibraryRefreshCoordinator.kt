package com.frame.cinema

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicLong

/**
 * Loads the UI-facing repository snapshot away from the main thread and
 * prevents an older overlapping refresh from replacing a newer snapshot.
 */
internal class LibraryRefreshCoordinator {
    private val requestGeneration = AtomicLong(0L)

    suspend fun refresh(
        repository: NativeLibraryRepository,
        onSnapshot: (NativeLibraryUiSnapshot) -> Unit
    ) {
        val request = requestGeneration.incrementAndGet()
        val snapshot = withContext(Dispatchers.IO) {
            repository.loadUiSnapshot()
        }
        if (requestGeneration.get() == request) {
            onSnapshot(snapshot)
        }
    }
}
