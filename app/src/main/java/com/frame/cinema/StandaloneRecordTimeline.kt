package com.frame.cinema

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.draw.drawBehind
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun StandaloneRecordTimeline(
    entry: ReviewEntry,
    childReviews: List<ReviewEntry>,
    expanded: Boolean,
    highlightedEntryId: Long?,
    targetEntryBringIntoViewRequester: BringIntoViewRequester,
    entryTextColor: Color,
    onEdit: (ReviewEntry) -> Unit
) {
    val timelineTopSpacing by animateDpAsState(
        targetValue = if (expanded) 16.dp else 0.dp,
        animationSpec = tween(
            durationMillis = 300,
            easing = androidx.compose.animation.core.FastOutSlowInEasing
        ),
        label = "standalone-timeline-spacing-${entry.id}"
    )
    Spacer(Modifier.height(timelineTopSpacing))
    AnimatedVisibility(
        visible = expanded,
        enter = expandVertically(
            animationSpec = tween(300, easing = androidx.compose.animation.core.FastOutSlowInEasing)
        ) + fadeIn(tween(220)),
        exit = shrinkVertically(
            animationSpec = tween(300, easing = androidx.compose.animation.core.FastOutSlowInEasing)
        ) + fadeOut(tween(220)),
        modifier = Modifier.fillMaxWidth()
    ) {
        val timelineEntries = listOf(entry) + childReviews
        Column(Modifier.fillMaxWidth()) {
            timelineEntries.forEachIndexed { index, timelineEntry ->
                val timelineAccent = ActiveAccent
                val timelineRowTopRootY = remember(timelineEntry.id) { mutableFloatStateOf(0f) }
                val dateRowCenterRootY = remember(timelineEntry.id) { mutableFloatStateOf(0f) }
                Row(
                    Modifier.fillMaxWidth().drawBehind {
                        val axisX = 7.dp.toPx()
                        val dotCenterY = dateRowCenterRootY.floatValue - timelineRowTopRootY.floatValue
                        val lineWidth = 0.8.dp.toPx()
                        val lineColor = timelineAccent.copy(alpha = 0.32f)
                        val dotColor = timelineAccent.copy(alpha = 0.48f)
                        if (timelineEntries.size > 1) {
                            val dotRadius = 3.dp.toPx()
                            if (index > 0) {
                                drawLine(
                                    lineColor,
                                    Offset(axisX, 0f),
                                    Offset(axisX, dotCenterY - dotRadius),
                                    strokeWidth = lineWidth
                                )
                            }
                            if (index < timelineEntries.lastIndex) {
                                drawLine(
                                    lineColor,
                                    Offset(axisX, dotCenterY + dotRadius),
                                    Offset(axisX, size.height),
                                    strokeWidth = lineWidth
                                )
                            }
                        }
                        drawCircle(
                            color = dotColor,
                            radius = 3.dp.toPx(),
                            center = Offset(axisX, dotCenterY)
                        )
                    }
                    .onGloballyPositioned { coordinates ->
                        timelineRowTopRootY.floatValue = coordinates.positionInRoot().y
                    }
                ) {
                    Spacer(Modifier.width(14.dp))
                    Column(
                        Modifier.weight(1f)
                            .padding(start = 10.dp, top = 1.dp, bottom = 8.dp)
                            .then(
                                if (timelineEntry.id == highlightedEntryId) {
                                    Modifier.bringIntoViewRequester(targetEntryBringIntoViewRequester)
                                } else Modifier
                            )
                            .noRippleClickable { onEdit(timelineEntry) }
                    ) {
                        Text(
                            SimpleDateFormat("M/d/yyyy HH:mm", Locale.getDefault()).format(Date(timelineEntry.createdAt)),
                            color = MutedText.copy(alpha = 0.8f),
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                            style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)),
                            modifier = Modifier.onGloballyPositioned { coordinates ->
                                dateRowCenterRootY.floatValue = coordinates.positionInRoot().y + coordinates.size.height / 2f
                            }
                        )
                        Text(
                            timelineEntry.content,
                            color = if (timelineEntry.id == highlightedEntryId) ActiveAccent else MainText.copy(alpha = 0.78f),
                            fontSize = 14.sp,
                            lineHeight = 21.sp,
                            modifier = Modifier.padding(top = 7.dp)
                        )
                    }
                }
            }
        }
    }
}
