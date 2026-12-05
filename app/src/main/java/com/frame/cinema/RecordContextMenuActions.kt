package com.frame.cinema

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Shared action layout for video-backed and standalone record cards.
 * Target-specific behavior is provided by the caller.
 */
@Composable
internal fun RecordContextMenuActions(
    onChangeCover: () -> Unit,
    onRename: () -> Unit,
    onViewDetails: () -> Unit,
    onHide: () -> Unit,
    onDelete: () -> Unit
) {
    ContextMenuAction(Icons.Outlined.Image, "更换封面", compact = true) { onChangeCover() }
    ContextMenuAction(Icons.Outlined.Edit, "修改标题", compact = true) { onRename() }
    ContextMenuAction(Icons.Outlined.Info, "查看详情", compact = true) { onViewDetails() }
    ContextMenuAction(Icons.Outlined.VisibilityOff, "隐藏记录卡片", compact = true) { onHide() }
    HorizontalDivider(
        color = LocalFramePalette.current.divider,
        thickness = 0.5.dp,
        modifier = Modifier.padding(horizontal = 12.dp)
    )
    ContextMenuAction(Icons.Outlined.DeleteOutline, "彻底删除记录", danger = true, compact = true) { onDelete() }
}
