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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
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
    displayTitle: String = video.name,
    entry: MovieReviewEntry?,
    stateKey: String = video.id.toString(),
    initialContent: String,
    onBack: () -> Unit,
    onSave: (String, String?) -> Boolean,
    onDelete: () -> Unit,
    onExport: () -> Unit,
    onCopy: () -> Unit
) {
    val initialText = entry?.content ?: initialContent
    val initialBody = remember(stateKey, entry?.id) { decodeMovieReviewBody(initialText) }
    var plotText by rememberSaveable(stateKey, entry?.id) { mutableStateOf(initialBody.plot) }
    var modelingText by rememberSaveable(stateKey, entry?.id) { mutableStateOf(initialBody.modeling) }
    var characterText by rememberSaveable(stateKey, entry?.id) { mutableStateOf(initialBody.character) }
    var productionText by rememberSaveable(stateKey, entry?.id) { mutableStateOf(initialBody.production) }
    var textFieldValue by rememberSaveable(stateKey, entry?.id, stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(initialBody.freeText, selection = TextRange(initialBody.freeText.length)))
    }
    val body = MovieReviewBodySections(
        plot = plotText,
        modeling = modelingText,
        character = characterText,
        production = productionText,
        freeText = textFieldValue.text
    )
    val content = encodeMovieReviewBody(body)
    var scoreJson by rememberSaveable(stateKey, entry?.id) { mutableStateOf(entry?.scoreJson) }
    val scores = remember(scoreJson) { parseMovieReviewScores(scoreJson) }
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

    fun hasReviewData(): Boolean = body.plot.isNotBlank() || body.modeling.isNotBlank() || body.character.isNotBlank() || body.production.isNotBlank() || body.freeText.isNotBlank() || !scoreJson.isNullOrBlank()

    fun save(): Boolean {
        if (!hasReviewData()) return false
        if (!onSave(content, scoreJson)) return false
        isEditing = false
        return true
    }

    BackHandler(enabled = isEditing) {
        if (hasReviewData()) save() else onBack()
    }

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
                        .noRippleClickable { if (isEditing) { if (hasReviewData()) save() else onBack() } else onBack() },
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
                MovieReviewWorkHeader(displayTitle, scoreJson)
                if (!isEditing && scores.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    MovieReviewScoreDimensionsView(scores)
                }
                Spacer(Modifier.height(12.dp))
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
                        .background(Color(0xFFEBEBEB))
                )
                Spacer(Modifier.height(18.dp))
                if (isEditing) {
                    MovieReviewScoreEditor(
                        scores = scores,
                        onScoresChange = { updated -> scoreJson = encodeMovieReviewScores(updated) }
                    )
                    Spacer(Modifier.height(18.dp))
                    Box(
                        Modifier.fillMaxWidth()
                            .height(0.5.dp)
                            .background(Color(0xFFEBEBEB))
                    )
                    Spacer(Modifier.height(18.dp))
                }
                if (isEditing) {
                    MovieReviewBodyEditorField("剧情：", plotText, { plotText = it })
                    Spacer(Modifier.height(28.dp))
                    MovieReviewBodyEditorField("建模：", modelingText, { modelingText = it })
                    Spacer(Modifier.height(28.dp))
                    MovieReviewBodyEditorField("人设：", characterText, { characterText = it })
                    Spacer(Modifier.height(28.dp))
                    MovieReviewBodyEditorField("制作：", productionText, { productionText = it })
                    Spacer(Modifier.height(28.dp))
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
                                inner()
                            }
                        }
                    )
                } else {
                    Text(
                        formatMovieReviewBody(content),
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
private fun MovieReviewScoreDimensionsView(scores: Map<String, Float>) {
    val ratedDimensions = MovieReviewScoreDimensions.filter { it in scores }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        ratedDimensions.chunked(3).forEach { rowDimensions ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                rowDimensions.forEachIndexed { index, dimension ->
                    val score = scores[dimension] ?: return@forEachIndexed
                    if (index > 0) {
                        Text(
                            "·",
                            color = MutedText,
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            dimension,
                            color = MutedText,
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        )
                        Box(
                            modifier = Modifier.width(24.dp),
                            contentAlignment = Alignment.CenterEnd
                        ) {
                            Text(
                                if (score % 1f == 0f) score.toInt().toString() else formatMovieReviewScore(score),
                                color = ActiveAccent,
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Serif,
                                textAlign = TextAlign.End,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MovieReviewBodyEditorField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit
) {
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 28.dp)
            .onGloballyPositioned { coordinates ->
                val position = coordinates.positionInRoot()
                FrameDiagnosticLogger.event(
                    area = "movie_review_layout",
                    name = "body_field_row_layout",
                    fields = mapOf(
                        "field" to label,
                        "width_px" to coordinates.size.width.toString(),
                        "height_px" to coordinates.size.height.toString(),
                        "root_y_px" to position.y.toString()
                    ),
                    detailedOnly = true
                )
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            modifier = Modifier.alignByBaseline()
                .onGloballyPositioned { coordinates ->
                    val position = coordinates.positionInRoot()
                    FrameDiagnosticLogger.event(
                        area = "movie_review_layout",
                        name = "body_field_label_layout",
                        fields = mapOf(
                            "field" to label,
                            "height_px" to coordinates.size.height.toString(),
                            "root_y_px" to position.y.toString()
                        ),
                        detailedOnly = true
                    )
                },
            fontSize = 16.sp,
            lineHeight = 28.sp,
            letterSpacing = 0.sp,
            color = MainText
        )
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f).alignByBaseline().heightIn(min = 28.dp)
                .onFocusChanged { focusState ->
                    FrameDiagnosticLogger.event(
                        area = "movie_review_layout",
                        name = "body_field_focus",
                        fields = mapOf(
                            "field" to label,
                            "focused" to focusState.isFocused.toString(),
                            "value_length" to value.length.toString()
                        ),
                        detailedOnly = true
                    )
                }
                .onGloballyPositioned { coordinates ->
                    val position = coordinates.positionInRoot()
                    FrameDiagnosticLogger.event(
                        area = "movie_review_layout",
                        name = "body_field_input_layout",
                        fields = mapOf(
                            "field" to label,
                            "value_length" to value.length.toString(),
                            "width_px" to coordinates.size.width.toString(),
                            "height_px" to coordinates.size.height.toString(),
                            "root_y_px" to position.y.toString()
                        ),
                        detailedOnly = true
                    )
                },
            onTextLayout = { result ->
                FrameDiagnosticLogger.event(
                    area = "movie_review_layout",
                    name = "body_field_text_layout",
                    fields = mapOf(
                        "field" to label,
                        "value_length" to value.length.toString(),
                        "line_count" to result.lineCount.toString(),
                        "first_baseline_px" to result.firstBaseline.toString(),
                        "last_baseline_px" to result.lastBaseline.toString(),
                        "layout_height_px" to result.size.height.toString()
                    ),
                    detailedOnly = true
                )
            },
            textStyle = TextStyle.Default.copy(
                fontSize = 16.sp,
                lineHeight = 28.sp,
                letterSpacing = 0.sp,
                color = MainText
            )
        )
    }
}

@Composable
private fun MovieReviewWorkHeader(displayTitle: String, scoreJson: String?) {
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.Start
    ) {
        Box(
            Modifier.fillMaxWidth().height(56.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            VideoCardTitle(
                name = displayTitle,
                modifier = Modifier.fillMaxWidth(),
                fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                fontSize = 20.sp,
                color = if (displayVideoName(displayTitle) == "未命名") MutedText else MainText,
                englishFontSize = 15.sp,
                englishColor = MutedText,
                lineHeight = 26.sp,
                englishSpacing = 2.dp,
                maxLines = 2,
                showEnglish = true,
                textAlign = TextAlign.Start
            )
        }
        Spacer(Modifier.height(8.dp))
        val averageScore = movieReviewAverageScore(scoreJson)
        Row(
            Modifier.fillMaxWidth().height(22.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RatingStars(
                rating = (averageScore ?: 0f) / 2f,
                size = 17.dp,
                spacing = 2.dp,
                modifier = Modifier.offset(x = (-4).dp)
            )
            if (averageScore != null) {
                Text(
                    formatMovieReviewScore(averageScore),
                    color = ActiveAccent,
                    fontSize = 17.sp,
                    lineHeight = 20.sp,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Serif,
                    modifier = Modifier.padding(start = 5.dp),
                    style = TextStyle(platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false))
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
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        MovieReviewScoreDimensions.chunked(2).forEach { rowDimensions ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                rowDimensions.forEach { dimension ->
                    val score = scores[dimension]
                    Row(
                        Modifier.weight(1f).height(32.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.width(36.dp).fillMaxHeight(),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(dimension, color = MainText, fontSize = 13.sp)
                        }
                        Box(
                            Modifier.weight(1f).fillMaxHeight(),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            RatingStars(
                                rating = (score ?: 0f) / 2f,
                                size = 15.dp,
                                spacing = 2.dp,
                                onRate = { stars ->
                                    val selectedScore = (stars * 2f).coerceIn(1f, 10f)
                                    if (score != null && kotlin.math.abs(score - selectedScore) < 0.001f) {
                                        onScoresChange(scores - dimension)
                                    } else {
                                        onScoresChange(scores + (dimension to selectedScore))
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatMovieReviewDate(timestamp: Long): String =
    SimpleDateFormat("yyyy/M/d", Locale.getDefault()).format(Date(timestamp))
