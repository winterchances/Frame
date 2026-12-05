package com.frame.cinema

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

@Composable
internal fun RecordsStatsOverlay(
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
