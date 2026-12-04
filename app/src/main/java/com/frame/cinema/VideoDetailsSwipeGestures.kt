package com.frame.cinema

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

internal fun Modifier.videoDetailsSwipeGestures(
    videoId: Long,
    editing: Boolean,
    settling: Boolean,
    groupVideos: List<VideoItem>,
    swipeWidthPx: Float,
    swipeGapPx: Float,
    velocityThreshold: Float,
    swipeOffset: Animatable<Float, AnimationVector1D>,
    scope: CoroutineScope,
    onSettlingChanged: (Boolean) -> Unit,
    onVideoSelected: (VideoItem) -> Unit
): Modifier = pointerInput(videoId, editing, settling, groupVideos, swipeWidthPx) {
    if (!editing && !settling && groupVideos.size > 1 && swipeWidthPx > 0f) {
        val currentIndex = groupVideos.indexOfFirst { it.id == videoId }
        val previousVideo = groupVideos.getOrNull(currentIndex - 1)
        val nextVideo = groupVideos.getOrNull(currentIndex + 1)
        var lastX = 0f
        var lastTime = 0L
        var rawDragOffset = 0f
        var velocity = 0f

        detectHorizontalDragGestures(
            onDragStart = { start ->
                lastX = start.x
                lastTime = 0L
                rawDragOffset = 0f
                velocity = 0f
            },
            onHorizontalDrag = { change, dragAmount ->
                change.consume()
                rawDragOffset += dragAmount
                val hasNeighbor = if (rawDragOffset < 0f) nextVideo != null else previousVideo != null
                val adjusted = if (hasNeighbor) {
                    rawDragOffset.coerceIn(-swipeWidthPx, swipeWidthPx)
                } else {
                    rawDragOffset.coerceIn(-swipeWidthPx * .2f, swipeWidthPx * .2f) * .3f
                }
                scope.launch { swipeOffset.snapTo(adjusted) }
                val now = change.uptimeMillis
                if (lastTime > 0L && now > lastTime) {
                    velocity = (change.position.x - lastX) * 1000f / (now - lastTime)
                }
                lastX = change.position.x
                lastTime = now
            },
            onDragEnd = {
                val offset = swipeOffset.value
                val direction = when {
                    offset < 0f -> -1
                    offset > 0f -> 1
                    velocity < 0f -> -1
                    else -> 1
                }
                val target = if (direction < 0) nextVideo else previousVideo
                val byDistance = abs(offset) >= swipeWidthPx * .25f
                val byVelocity = abs(velocity) >= velocityThreshold && velocity * direction > 0f
                onSettlingChanged(true)
                scope.launch {
                    if (target != null && (byDistance || byVelocity)) {
                        swipeOffset.animateTo(
                            direction * (swipeWidthPx + swipeGapPx),
                            tween(220, easing = FastOutSlowInEasing)
                        )
                        onVideoSelected(target)
                        swipeOffset.snapTo(0f)
                    } else {
                        swipeOffset.animateTo(0f, tween(250, easing = FastOutSlowInEasing))
                    }
                    onSettlingChanged(false)
                }
            },
            onDragCancel = {
                onSettlingChanged(true)
                scope.launch {
                    swipeOffset.animateTo(0f, tween(250, easing = FastOutSlowInEasing))
                    onSettlingChanged(false)
                }
            }
        )
    }
}
