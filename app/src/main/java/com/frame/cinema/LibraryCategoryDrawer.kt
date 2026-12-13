package com.frame.cinema

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LibraryCategoryDrawer(
    visible: Boolean,
    videos: List<VideoItem>,
    categories: List<String>,
    selectedCategory: String,
    editMode: Boolean,
    editingCategoryName: String?,
    editingCategoryDraft: String,
    renameFocusRequester: FocusRequester,
    onBackdropClick: () -> Unit,
    onToggleEditMode: () -> Unit,
    onNewCategory: () -> Unit,
    onSelectCategory: (String) -> Unit,
    onReorderCategories: (List<String>) -> Unit,
    onEditingCategoryDraftChange: (String) -> Unit,
    onStartRename: (String) -> Unit,
    onSaveRename: (String, String) -> Unit,
    onCancelRename: () -> Unit,
    onDeleteCategory: (String) -> Unit
) {
    val drawerDividerColor = androidx.compose.ui.graphics.lerp(
        LocalFramePalette.current.divider,
        LocalFramePalette.current.secondaryText,
        0.16f
    )
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(320, easing = androidx.compose.animation.core.FastOutSlowInEasing)),
            exit = fadeOut(tween(280, easing = androidx.compose.animation.core.FastOutSlowInEasing)),
            modifier = Modifier.fillMaxSize().zIndex(0f)
        ) {
            Box(
                Modifier.fillMaxSize()
                    .background(Color.Black.copy(alpha = .28f))
                    .noRippleClickable(onBackdropClick)
            )
        }
        AnimatedVisibility(
            visible = visible,
            enter = slideInHorizontally(initialOffsetX = { -it }, animationSpec = tween(320, easing = androidx.compose.animation.core.FastOutSlowInEasing)) + fadeIn(tween(320, easing = androidx.compose.animation.core.FastOutSlowInEasing)),
            exit = slideOutHorizontally(targetOffsetX = { -it }, animationSpec = tween(280, easing = androidx.compose.animation.core.FastOutSlowInEasing)) + fadeOut(tween(280, easing = androidx.compose.animation.core.FastOutSlowInEasing)),
            modifier = Modifier.align(Alignment.CenterStart).zIndex(1f)
        ) {
            BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                Column(
                    Modifier.width(maxWidth * 0.75f).padding(start = 12.dp).fillMaxHeight().padding(vertical = 40.dp)
                        .shadow(12.dp, RoundedCornerShape(24.dp)).clip(RoundedCornerShape(24.dp))
                        .background(PageBg).noRippleClickable { }.padding(horizontal = 18.dp, vertical = 20.dp)
                ) {
                    Row(Modifier.fillMaxWidth().padding(bottom = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("分类管理", Modifier.weight(1f), color = MainText, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        ActionIcon(Icons.Outlined.Add, "新建分类", onNewCategory)
                        Spacer(Modifier.width(8.dp))
                        ActionIcon(if (editMode) Icons.Outlined.Check else Icons.Outlined.Edit, if (editMode) "完成编辑" else "编辑分类", onToggleEditMode)
                    }
                    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                        items(listOf("全部", "全部分类", "我的最爱"), key = { it }) { value ->
                            val count = when (value) {
                                "全部" -> videos.size
                                "全部分类" -> videos.count { it.category == "全部分类" }
                                else -> videos.count { it.isFav }
                            }
                            val label = when (value) {
                                "全部" -> "全部"
                                "全部分类" -> "未分类"
                                else -> "收藏"
                            }
                            val itemIcon = when (value) {
                                "全部" -> Icons.Outlined.Apps
                                "全部分类" -> Icons.Outlined.FolderOpen
                                else -> Icons.Outlined.FavoriteBorder
                            }
                            Row(
                                Modifier.fillMaxWidth().height(46.dp).padding(vertical = 3.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (!editMode && selectedCategory == value) Color.White else Color.Transparent)
                                    .then(if (!editMode) Modifier.noRippleClickable { onSelectCategory(value) } else Modifier)
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(itemIcon, null, tint = MainText, modifier = Modifier.size(21.dp))
                                Text(label, Modifier.weight(1f).padding(start = 12.dp), color = MainText, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                                Text(count.toString(), color = MutedText, fontSize = 13.sp)
                            }
                        }
                        item(key = "category-fixed-divider") {
                            Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                                Spacer(Modifier.fillMaxWidth().padding(horizontal = 12.dp).height(0.5.dp).background(drawerDividerColor))
                            }
                        }
                        items(categories.filterNot { it == "全部" || it == "全部分类" || it == "我的最爱" }.distinct(), key = { it }) { value ->
                            var dragRemainder by remember(value) { mutableFloatStateOf(0f) }
                            val latestCategories = rememberUpdatedState(categories)
                            val count = videos.count { it.category == value }
                            Row(
                                Modifier.fillMaxWidth().height(46.dp).padding(vertical = 3.dp)
                                    .animateItemPlacement(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
                                    .then(if (editMode && editingCategoryName != value) Modifier.pointerInput(value) {
                                        detectDragGesturesAfterLongPress(onDragEnd = { dragRemainder = 0f }, onDragCancel = { dragRemainder = 0f }) { change, dragAmount ->
                                            change.consume()
                                            dragRemainder += dragAmount.y
                                            val threshold = 25.dp.toPx()
                                            val step = when {
                                                dragRemainder >= threshold -> 1
                                                dragRemainder <= -threshold -> -1
                                                else -> 0
                                            }
                                            if (step != 0) {
                                                val currentCategories = latestCategories.value
                                                val from = currentCategories.indexOf(value)
                                                val to = (from + step).coerceIn(1, currentCategories.lastIndex - 1)
                                                if (from != to) {
                                                    val reordered = currentCategories.toMutableList()
                                                    val moved = reordered.removeAt(from)
                                                    reordered.add(to, moved)
                                                    onReorderCategories(reordered)
                                                }
                                                dragRemainder = 0f
                                            }
                                        }
                                    } else Modifier)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (!editMode && selectedCategory == value) Color.White else Color.Transparent)
                                    .then(if (!editMode) Modifier.noRippleClickable { onSelectCategory(value) } else Modifier)
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(Modifier.size(21.dp), contentAlignment = Alignment.Center) {
                                    if (editMode) Icon(Icons.Outlined.Menu, "拖动排序", tint = LocalFramePalette.current.tertiaryText, modifier = Modifier.size(18.dp))
                                    else Icon(Icons.Outlined.Folder, null, tint = MainText, modifier = Modifier.size(21.dp))
                                }
                                if (editingCategoryName == value) {
                                    BasicTextField(
                                        value = editingCategoryDraft,
                                        onValueChange = onEditingCategoryDraftChange,
                                        modifier = Modifier.weight(1f).padding(start = 12.dp).focusRequester(renameFocusRequester),
                                        singleLine = true,
                                        textStyle = TextStyle(fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, color = MainText, platformStyle = PlatformTextStyle(includeFontPadding = false))
                                    )
                                    Box(Modifier.size(28.dp).noRippleClickable { onSaveRename(value, editingCategoryDraft) }, contentAlignment = Alignment.CenterEnd) {
                                        Icon(Icons.Outlined.Check, "保存分类名称", tint = ActiveAccent, modifier = Modifier.size(18.dp))
                                    }
                                    Box(Modifier.size(28.dp).noRippleClickable(onCancelRename), contentAlignment = Alignment.CenterEnd) {
                                        Icon(Icons.Outlined.Close, "取消重命名", tint = LocalFramePalette.current.tertiaryText, modifier = Modifier.size(18.dp))
                                    }
                                } else {
                                    Text(
                                        value,
                                        Modifier.weight(1f).padding(start = 12.dp).then(
                                            if (editMode) Modifier.pointerInput(value) {
                                                detectTapGestures(onDoubleTap = { onStartRename(value) })
                                            } else Modifier
                                        ),
                                        color = MainText, fontSize = 16.sp, fontWeight = FontWeight.Medium,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (editMode && editingCategoryName != value) {
                                    Box(Modifier.size(28.dp).noRippleClickable { onDeleteCategory(value) }, contentAlignment = Alignment.CenterEnd) {
                                        Icon(Icons.Outlined.DeleteOutline, "删除分类", tint = LocalFramePalette.current.tertiaryText, modifier = Modifier.size(18.dp))
                                    }
                                } else if (editingCategoryName != value) {
                                    Text(count.toString(), color = MutedText, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
