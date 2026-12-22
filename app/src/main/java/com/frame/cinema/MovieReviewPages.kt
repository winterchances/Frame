package com.frame.cinema

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MovieReviewDetailPage(
    hazeState: HazeState,
    video: VideoItem,
    entry: MovieReviewEntry?,
    stateKey: String = video.id.toString(),
    initialContent: String,
    onBack: () -> Unit,
    onSave: (String, String?) -> Unit,
    onDelete: () -> Unit,
    onRate: (Float) -> Unit,
    onExport: () -> Unit,
    onCopy: () -> Unit
) {
    val initialText = entry?.content ?: initialContent
    var textFieldValue by rememberSaveable(stateKey, entry?.id, stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(initialText, selection = TextRange(initialText.length)))
    }
    val content = textFieldValue.text
    var scoreJson by rememberSaveable(stateKey, entry?.id) { mutableStateOf(entry?.scoreJson) }
    val scores = remember(scoreJson) { parseMovieReviewScores(scoreJson) }
    val averageScore = remember(scoreJson) { movieReviewAverageScore(scoreJson) }
    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
    var isEditing by rememberSaveable(stateKey, entry?.id) { mutableStateOf(entry == null) }
    val bodyScrollState = rememberScrollState()
    val bodyBringIntoViewRequester = remember { BringIntoViewRequester() }
    val density = LocalDensity.current
    val imeVisible = WindowInsets.ime.getBottom(density) > 0

    LaunchedEffect(textFieldValue.selection, textLayoutResult, imeVisible, isEditing, density) {
        if (imeVisible && isEditing) {
            kotlinx.coroutines.delay(300)
            val cursorRect = textLayoutResult?.getCursorRect(textFieldValue.selection.end)
            if (cursorRect != null) {
                withFrameNanos { }
                bodyBringIntoViewRequester.bringIntoView(
                    cursorRect.copy(bottom = cursorRect.bottom + with(density) { 12.dp.toPx() })
                )
            }
        }
    }
    var showMenu by remember { mutableStateOf(false) }

    fun save(): Boolean {
        if (content.isBlank()) return false
        onSave(content, scoreJson)
        isEditing = false
        return true
    }

    BackHandler(enabled = isEditing) { if (!save()) onBack() }

    Column(Modifier.fillMaxSize().background(PageBg).imePadding()) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(top = 24.dp).height(40.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
                Box(
                    Modifier.size(36.dp)
                        .shadow(2.dp, CircleShape, ambientColor = Color.Black.copy(alpha = .03f), spotColor = Color.Black.copy(alpha = .03f))
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface)
                        .clickable { if (isEditing) { if (!save()) onBack() } else onBack() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.ArrowBack, contentDescription = "返回", tint = MainText, modifier = Modifier.size(20.dp))
                }
                Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.fillMaxSize()
                            .shadow(2.dp, CircleShape, ambientColor = Color.Black.copy(alpha = .03f), spotColor = Color.Black.copy(alpha = .03f))
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface)
                            .noRippleClickable { if (isEditing) save() else showMenu = true },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isEditing) {
                            Icon(Icons.Outlined.Check, contentDescription = "完成编辑", tint = MainText, modifier = Modifier.size(20.dp))
                        } else {
                            Icon(Icons.Outlined.MoreHoriz, contentDescription = "更多", tint = MainText, modifier = Modifier.size(20.dp))
                        }
                    }
                    AnimatedDropdownPopup(
                        hazeState = hazeState,
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                        modifier = Modifier.width(112.dp),
                        animateFromAnchor = true
                    ) {
                        CustomSortMenuItem("导出", false) { showMenu = false; onExport() }
                        CustomSortMenuItem("复制", false) { showMenu = false; onCopy() }
                        CustomSortMenuItem("删除", false) { showMenu = false; onDelete() }
                    }
                }
        }
        Column(
            Modifier.weight(1f).fillMaxWidth()
                .padding(horizontal = 20.dp).padding(top = 12.dp)
        ) {
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(bodyScrollState)
            ) {
                MovieReviewWorkHeader(video, scoreJson)
                if (isEditing) {
                    MovieReviewScoreEditor(scores = scores, onScoresChange = { updated -> scoreJson = encodeMovieReviewScores(updated) })
                    Spacer(Modifier.height(16.dp))
                }
                Text(
                    formatMovieReviewDate(entry?.createdAt ?: System.currentTimeMillis()),
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Start,
                    fontSize = 12.sp,
                    color = Color(0xFFAAAAAA)
                )
                Spacer(Modifier.height(18.dp))
                Box(
                    Modifier.fillMaxWidth()
                        .height(0.5.dp)
                        .background(MainText.copy(alpha = 0.12f))
                )
                Spacer(Modifier.height(18.dp))
                if (isEditing) {
                    BasicTextField(
                        value = textFieldValue,
                        onValueChange = { textFieldValue = it },
                        modifier = Modifier.fillMaxWidth()
                            .defaultMinSize(minHeight = 260.dp)
                            .bringIntoViewRequester(bodyBringIntoViewRequester),
                        onTextLayout = { textLayoutResult = it },
                        textStyle = TextStyle.Default.copy(
                            fontSize = 16.sp,
                            lineHeight = 28.sp,
                            letterSpacing = 0.sp,
                            color = MainText,
                        ),
                        decorationBox = { inner ->
                            Box(Modifier.fillMaxWidth()) {
                                if (content.isEmpty()) {
                                    Text(
                                        "写下你对这部作品的整体感受……",
                                        fontSize = 16.sp,
                                        letterSpacing = 0.sp,
                                        color = MutedText,
                                        style = TextStyle.Default.copy(
                                            fontSize = 16.sp,
                                            lineHeight = 28.sp,
                                            letterSpacing = 0.sp,
                                            color = MutedText,
                                        )
                                    )
                                }
                                inner()
                            }
                        }
                    )
                } else {
                    Text(
                        content,
                        modifier = Modifier.fillMaxWidth().clickable { isEditing = true },
                        fontSize = 16.sp,
                        letterSpacing = 0.sp,
                        color = MainText,
                        style = TextStyle.Default.copy(
                            fontSize = 16.sp,
                            lineHeight = 28.sp,
                            letterSpacing = 0.sp,
                            color = MainText,
                        )
                    )
                }
                Spacer(Modifier.height(32.dp))
            }
        }
    }
}

@Composable
private fun MovieReviewWorkHeader(video: VideoItem, scoreJson: String?) {
    Column(
        Modifier.fillMaxWidth().padding(bottom = 6.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Box(
            Modifier.fillMaxWidth().defaultMinSize(minHeight = 56.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            VideoCardTitle(
                name = video.name,
                modifier = Modifier.fillMaxWidth(),
                fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                fontSize = 20.sp,
                color = if (displayVideoName(video.name) == "未命名") MutedText else MainText,
                englishFontSize = 15.sp,
                englishColor = MutedText,
                lineHeight = 26.sp,
                englishSpacing = 2.dp,
                maxLines = 2,
                showEnglish = true,
                textAlign = TextAlign.Start
            )
        }
        Spacer(Modifier.height(3.dp))
        val averageScore = movieReviewAverageScore(scoreJson)
        Row(verticalAlignment = Alignment.CenterVertically) {
            RatingStars(
                rating = (averageScore ?: 0f) / 2f,
                size = 14.dp,
                spacing = 1.dp,
                modifier = Modifier.offset(x = (-4).dp),
                continuousFill = true
            )
            if (averageScore != null) {
                Text(
                    formatMovieReviewScore(averageScore),
                    color = ActiveAccent,
                    fontSize = 14.sp,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Serif,
                    modifier = Modifier.padding(start = 3.dp)
                )
            }
        }
    }
}


@Composable
private fun MovieReviewScoreEditor(
    scores: Map<String, Float>,
    onScoresChange: (Map<String, Float>) -> Unit
) {
    Column(
        Modifier.fillMaxWidth()
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text("多维度评分", color = MainText, fontSize = 14.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)
        Spacer(Modifier.height(8.dp))
        MovieReviewScoreDimensions.forEach { dimension ->
            val score = scores[dimension]
            Row(
                Modifier.fillMaxWidth().padding(vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(dimension, color = MainText, fontSize = 13.sp, modifier = Modifier.width(48.dp))
                RatingStars(
                    rating = (score ?: 0f) / 2f,
                    size = 15.dp,
                    spacing = 0.dp,
                    onRate = { stars ->
                        onScoresChange(scores + (dimension to (stars * 2f).coerceIn(1f, 10f)))
                    }
                )
                Text(
                    score?.let { it.toInt().toString() } ?: "—",
                    color = if (score == null) MutedText else ActiveAccent,
                    fontSize = 12.sp,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(24.dp)
                )
                Text(
                    "清除",
                    color = MutedText,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(start = 5.dp).clickable {
                        onScoresChange(scores - dimension)
                    }
                )
            }
        }
        Text("点击整颗星为偶数分，双击半颗星为奇数分；未填写的维度不参与平均。", color = MutedText, fontSize = 11.sp)
    }
}

private fun formatMovieReviewDate(timestamp: Long): String =
    SimpleDateFormat("yyyy/M/d", Locale.getDefault()).format(Date(timestamp))
