package com.frame.cinema

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun VideoDetailsToolbar(
    editing: Boolean,
    mutedTextColor: Color,
    accentColor: Color,
    onCancel: () -> Unit,
    onSave: () -> Unit,
    onEdit: () -> Unit
) {
    val cancelInteraction = remember { MutableInteractionSource() }
    val saveInteraction = remember { MutableInteractionSource() }
    val editInteraction = remember { MutableInteractionSource() }

    Row(
        Modifier.fillMaxWidth().height(48.dp).padding(start = 18.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("影片详情", Modifier.weight(1f), color = mutedTextColor, fontSize = 12.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)
        if (editing) {
            Text(
                "取消",
                color = mutedTextColor,
                fontSize = 12.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Normal,
                modifier = Modifier.clickable(interactionSource = cancelInteraction, indication = null, onClick = onCancel)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            )
            Text(
                "保存",
                color = accentColor,
                fontSize = 12.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Normal,
                modifier = Modifier.clickable(interactionSource = saveInteraction, indication = null, onClick = onSave)
                    .padding(start = 8.dp, end = 2.dp, top = 6.dp, bottom = 6.dp)
            )
        } else {
            Box(
                Modifier.size(32.dp).clickable(interactionSource = editInteraction, indication = null, onClick = onEdit),
                contentAlignment = Alignment.Center
            ) {
                Canvas(Modifier.size(20.dp)) {
                    val scale = size.width / 24f
                    val featherOutline = androidx.compose.ui.graphics.Path().apply {
                        moveTo(4.2f, 20.1f)
                        cubicTo(3.8f, 15.4f, 7.2f, 7.0f, 17.8f, 3.0f)
                        cubicTo(19.4f, 2.4f, 20.9f, 2.1f, 22.0f, 2.0f)
                        cubicTo(21.8f, 3.4f, 21.4f, 5.0f, 20.7f, 6.5f)
                        cubicTo(16.8f, 14.7f, 9.8f, 18.8f, 4.2f, 20.1f)
                    }
                    val featherDetails = androidx.compose.ui.graphics.Path().apply {
                        moveTo(3.0f, 22.0f)
                        cubicTo(8.2f, 15.5f, 14.4f, 8.4f, 21.0f, 3.0f)
                        moveTo(7.0f, 16.8f)
                        cubicTo(7.0f, 14.4f, 6.9f, 12.8f, 6.5f, 11.7f)
                        moveTo(10.0f, 13.8f)
                        cubicTo(10.0f, 11.7f, 10.2f, 10.2f, 10.7f, 8.9f)
                        moveTo(13.1f, 10.6f)
                        cubicTo(13.4f, 8.9f, 14.0f, 7.6f, 14.8f, 6.4f)
                        moveTo(7.4f, 18.2f)
                        cubicTo(9.0f, 18.1f, 10.6f, 17.7f, 12.1f, 17.0f)
                    }
                    val nib = androidx.compose.ui.graphics.Path().apply {
                        moveTo(3.0f, 22.0f)
                        lineTo(4.2f, 20.1f)
                        lineTo(5.2f, 21.0f)
                        close()
                    }
                    drawContext.transform.scale(scale, scale, pivot = androidx.compose.ui.geometry.Offset.Zero)
                    drawPath(featherOutline, color = accentColor, style = Stroke(width = 1.35f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    drawPath(featherDetails, color = accentColor, style = Stroke(width = 1.1f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    drawPath(nib, color = accentColor, style = Stroke(width = 1.35f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    drawContext.transform.scale(1f / scale, 1f / scale, pivot = androidx.compose.ui.geometry.Offset.Zero)
                }
            }
        }
    }
}
