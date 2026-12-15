package com.frame.cinema

import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Projects cached library grouping titles onto video IDs for lightweight card
 * presentation without querying the database or grouping on the UI thread.
 */
@Composable
internal fun rememberLibrarySeriesTitleMap(
    videos: List<VideoItem>,
    folderSources: Map<Long, VideoFolderSource>,
    enabled: Boolean,
    manualGroups: List<ManualSeriesGroup> = emptyList(),
    titleOverrides: Map<String, String> = emptyMap()
): Map<Long, String> {
    val titleMap = produceState(
        initialValue = emptyMap<Long, Pair<String, String>>(),
        videos,
        folderSources,
        enabled,
        manualGroups
    ) {
        if (!enabled || videos.isEmpty()) {
            value = emptyMap()
            return@produceState
        }

        value = withContext(Dispatchers.Default) {
            val cache = LibrarySeriesGroupingCaches.library
            val groupedItems = cache.cachedGroup(videos, folderSources, manualGroups)
                ?: cache.group(videos, folderSources, manualGroups = manualGroups)
            buildMap {
                groupedItems.filterIsInstance<LibraryDisplayItem.Series>().forEach { series ->
                    val title = series.title.trim().takeIf { it.isNotBlank() } ?: return@forEach
                    series.videos.forEach { video -> put(video.id, series.identityKey to title) }
                }
            }
        }
    }
    return remember(titleMap.value, titleOverrides) {
        titleMap.value.mapValues { (_, pair) -> titleOverrides[pair.first]?.takeIf { it.isNotBlank() } ?: pair.second }
    }
}
