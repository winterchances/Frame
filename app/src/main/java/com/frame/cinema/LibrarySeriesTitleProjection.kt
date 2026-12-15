package com.frame.cinema

import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * One asynchronous projection feeds all series-title surfaces and search.
 * Grouping is shared with the library cache; no database or UI-thread scan is
 * introduced by opening the search sheet or typing a query.
 */
internal data class LibrarySeriesProjection(
    val titleByVideoId: Map<Long, String>,
    val seriesItems: List<LibraryDisplayItem.Series>
)

@Composable
internal fun rememberLibrarySeriesProjection(
    videos: List<VideoItem>,
    folderSources: Map<Long, VideoFolderSource>,
    enabled: Boolean,
    manualGroups: List<ManualSeriesGroup> = emptyList(),
    titleOverrides: Map<String, String> = emptyMap()
): LibrarySeriesProjection {
    val groupedSeries = produceState(
        initialValue = emptyList<LibraryDisplayItem.Series>(),
        videos,
        folderSources,
        enabled,
        manualGroups
    ) {
        if (!enabled || videos.isEmpty()) {
            value = emptyList()
            return@produceState
        }
        value = withContext(Dispatchers.Default) {
            val cache = LibrarySeriesGroupingCaches.library
            cache.cachedGroup(videos, folderSources, manualGroups)
                ?: cache.group(videos, folderSources, manualGroups = manualGroups)
        }.filterIsInstance<LibraryDisplayItem.Series>()
    }
    val displayedSeries = remember(groupedSeries.value, titleOverrides) {
        groupedSeries.value.map { series ->
            series.copy(title = titleOverrides[series.identityKey]?.takeIf { it.isNotBlank() } ?: series.title)
        }
    }
    val titleMap = remember(displayedSeries) {
        buildMap {
            displayedSeries.forEach { series ->
                val title = series.title.trim().takeIf { it.isNotBlank() } ?: return@forEach
                series.allVideos.forEach { video -> put(video.id, title) }
            }
        }
    }
    return LibrarySeriesProjection(titleMap, displayedSeries)
}
