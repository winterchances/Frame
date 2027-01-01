package com.frame.cinema

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun VideoDetailsSwipePreview(
    video: VideoItem,
    detailsJson: String? = video.detailsJson,
    modifier: Modifier = Modifier,
    posterBackground: Brush,
    surfaceColor: Color,
    mainTextColor: Color,
    mutedTextColor: Color,
    accentColor: Color,
    dividerColor: Color,
    secondarySurfaceColor: Color,
    posterContent: @Composable (VideoItem, Modifier) -> Unit,
    titleContent: @Composable (String, Modifier) -> Unit
) {
    val details = remember(video.id, detailsJson) {
        VideoDetailsDraft.fromJson(detailsJson)
    }
    val bodyStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = mainTextColor,
        letterSpacing = 0.sp,
        platformStyle = PlatformTextStyle(includeFontPadding = false)
    )
    val labelStyle = bodyStyle.copy(color = mutedTextColor)

    Column(
        modifier.fillMaxSize()
            .shadow(4.dp, RoundedCornerShape(24.dp), ambientColor = Color.Black.copy(alpha = .04f), spotColor = Color.Black.copy(alpha = .04f))
            .clip(RoundedCornerShape(24.dp))
            .background(surfaceColor)
    ) {
        Box(
            Modifier.fillMaxWidth().height(184.dp)
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(posterBackground)
                .verticalScroll(rememberScrollState())
        ) {
            key(video.id) { posterContent(video, Modifier.fillMaxWidth()) }
        }
        Row(
            Modifier.fillMaxWidth().height(48.dp).padding(start = 18.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("影片详情", Modifier.weight(1f), color = mutedTextColor, fontSize = 12.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)
            Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(20.dp)) {
                    val scale = size.width / 24f
                    val outline = androidx.compose.ui.graphics.Path().apply {
                        moveTo(4.2f, 20.1f); cubicTo(3.8f, 15.4f, 7.2f, 7.0f, 17.8f, 3.0f)
                        cubicTo(19.4f, 2.4f, 20.9f, 2.1f, 22.0f, 2.0f); cubicTo(21.8f, 3.4f, 21.4f, 5.0f, 20.7f, 6.5f)
                        cubicTo(16.8f, 14.7f, 9.8f, 18.8f, 4.2f, 20.1f)
                    }
                    val detailsPath = androidx.compose.ui.graphics.Path().apply {
                        moveTo(3.0f, 22.0f); cubicTo(8.2f, 15.5f, 14.4f, 8.4f, 21.0f, 3.0f)
                        moveTo(7.0f, 16.8f); cubicTo(7.0f, 14.4f, 6.9f, 12.8f, 6.5f, 11.7f)
                        moveTo(10.0f, 13.8f); cubicTo(10.0f, 11.7f, 10.2f, 10.2f, 10.7f, 8.9f)
                        moveTo(13.1f, 10.6f); cubicTo(13.4f, 8.9f, 14.0f, 7.6f, 14.8f, 6.4f)
                        moveTo(7.4f, 18.2f); cubicTo(9.0f, 18.1f, 10.6f, 17.7f, 12.1f, 17.0f)
                    }
                    val nib = androidx.compose.ui.graphics.Path().apply {
                        moveTo(3.0f, 22.0f); lineTo(4.2f, 20.1f); lineTo(5.2f, 21.0f); close()
                    }
                    drawContext.transform.scale(scale, scale, pivot = androidx.compose.ui.geometry.Offset.Zero)
                    drawPath(outline, color = accentColor, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.35f, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
                    drawPath(detailsPath, color = accentColor, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.1f, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
                    drawPath(nib, color = accentColor, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.35f, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
                    drawContext.transform.scale(1f / scale, 1f / scale, pivot = androidx.compose.ui.geometry.Offset.Zero)
                }
            }
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
            titleContent(
                video.name,
                Modifier.fillMaxWidth().padding(bottom = 12.dp)
            )
            Spacer(Modifier.fillMaxWidth().height(.5.dp).background(dividerColor))
            Spacer(Modifier.height(8.dp))
            val fields = listOf("类型" to details.genre, "制作" to details.production, "平台" to details.platform)
                .filter { it.second.isNotBlank() }
            fields.forEachIndexed { index, field ->
                if (index > 0) Spacer(Modifier.height(0.dp))
                Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(field.first, Modifier.width(58.dp), style = labelStyle)
                    Text(field.second, Modifier.weight(1f), style = bodyStyle)
                }
            }
            androidx.compose.ui.layout.SubcomposeLayout(Modifier.fillMaxWidth()) { constraints ->
                val noteMinHeight = 44.dp.roundToPx()
                val notePlaceable = if (details.tips.isNotBlank()) {
                    subcompose("note") {
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 44.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Text("附记", Modifier.width(58.dp).padding(top = 12.dp), style = labelStyle)
                            Text(
                                details.tips,
                                Modifier.weight(1f).padding(top = 12.dp),
                                style = bodyStyle.copy(lineHeight = 20.sp)
                            )
                        }
                    }.first().measure(constraints)
                } else null

                val tagPlaceable = if (details.tags.orEmpty().isNotEmpty()) {
                    subcompose("tags") {
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 44.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(Modifier.width(58.dp).height(44.dp), contentAlignment = Alignment.CenterStart) {
                                Text("标签", style = labelStyle)
                            }
                            FlowRow(
                                Modifier.weight(1f).heightIn(min = 44.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                details.tags.orEmpty().forEach { tag ->
                                    Box(
                                        Modifier.padding(top = 6.dp).clip(RoundedCornerShape(50))
                                            .background(secondarySurfaceColor)
                                            .padding(horizontal = 11.dp, vertical = 6.dp),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        Text(tag, style = bodyStyle.copy(color = mutedTextColor), softWrap = true)
                                    }
                                }
                            }
                        }
                    }.first().measure(constraints)
                } else null

                val gap = if (
                    notePlaceable != null &&
                    tagPlaceable != null &&
                    notePlaceable.height > noteMinHeight
                ) 12.dp.roundToPx() else 0
                val width = constraints.maxWidth
                val height = (notePlaceable?.height ?: 0) + gap + (tagPlaceable?.height ?: 0)
                layout(width, constraints.constrainHeight(height)) {
                    var y = 0
                    notePlaceable?.placeRelative(0, y)
                    y += notePlaceable?.height ?: 0
                    y += gap
                    tagPlaceable?.placeRelative(0, y)
                }
            }
        }
    }
}
