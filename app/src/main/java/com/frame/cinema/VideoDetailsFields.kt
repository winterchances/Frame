package com.frame.cinema

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun VideoDetailsFields(
    details: VideoDetailsDraft,
    editing: Boolean,
    tagInput: String,
    textStyle: TextStyle,
    labelStyle: TextStyle,
    mutedTextColor: Color,
    secondarySurfaceColor: Color,
    onFieldChanged: (String, String) -> Unit,
    onTipsChanged: (String) -> Unit,
    onTagInputChanged: (String) -> Unit,
    onTagRemoved: (String) -> Unit,
    onFocusChanged: (BringIntoViewRequester, Boolean) -> Unit
) {
    val fields = listOf("类型" to details.genre, "制作" to details.production, "平台" to details.platform)
    val visibleFields = if (editing) fields else fields.filter { it.second.isNotBlank() }
    val showTips = editing || details.tips.isNotBlank()
    val showTags = editing || details.tags.orEmpty().isNotEmpty()

    // Keep text, selection and IME composition outside SubcomposeLayout slots.
    var tipsFieldValue by remember { mutableStateOf(TextFieldValue(details.tips)) }
    var tagFieldValue by remember { mutableStateOf(TextFieldValue(tagInput)) }

    LaunchedEffect(details.tips) {
        if (tipsFieldValue.text != details.tips) {
            tipsFieldValue = TextFieldValue(
                text = details.tips,
                selection = TextRange(details.tips.length)
            )
        }
    }
    LaunchedEffect(tagInput) {
        if (tagFieldValue.text != tagInput) {
            tagFieldValue = TextFieldValue(
                text = tagInput,
                selection = TextRange(tagInput.length)
            )
        }
    }

    visibleFields.forEachIndexed { index, field ->
        val requester = remember(field.first) { BringIntoViewRequester() }
        if (index > 0) Spacer(Modifier.height(0.dp))
        Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.Text(field.first, Modifier.width(58.dp), style = labelStyle)
            if (editing) {
                BasicTextField(
                    value = field.second,
                    onValueChange = { onFieldChanged(field.first, it) },
                    modifier = Modifier.weight(1f).fillMaxHeight()
                        .bringIntoViewRequester(requester)
                        .onFocusChanged { onFocusChanged(requester, it.isFocused) },
                    singleLine = true,
                    decorationBox = { inner ->
                        Box(Modifier.fillMaxHeight(), contentAlignment = Alignment.CenterStart) {
                            if (field.second.isEmpty()) {
                                androidx.compose.material3.Text("填写" + field.first, style = textStyle.copy(color = mutedTextColor.copy(alpha = .65f)))
                            }
                            inner()
                        }
                    },
                    textStyle = textStyle
                )
            } else {
                androidx.compose.material3.Text(field.second, Modifier.weight(1f), style = textStyle)
            }
        }
    }

    if (showTips && showTags) {
        val tipsRequester = remember { BringIntoViewRequester() }
        val tagsRequester = remember { BringIntoViewRequester() }
        androidx.compose.ui.layout.SubcomposeLayout(Modifier.fillMaxWidth()) { constraints ->
            val noteMinHeight = 44.dp.roundToPx()
            val notePlaceable = subcompose("note") {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 44.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    androidx.compose.material3.Text(
                        "附记",
                        Modifier.width(58.dp).padding(top = 12.dp),
                        style = labelStyle
                    )
                    if (editing) {
                        BasicTextField(
                            value = tipsFieldValue,
                            onValueChange = { value ->
                                tipsFieldValue = value
                                onTipsChanged(value.text)
                            },
                            modifier = Modifier.weight(1f).padding(top = 12.dp)
                                .bringIntoViewRequester(tipsRequester)
                                .onFocusChanged { onFocusChanged(tipsRequester, it.isFocused) },
                            decorationBox = { inner ->
                                Box {
                                    if (details.tips.isEmpty()) {
                                        androidx.compose.material3.Text(
                                            "填写想补充的影片资料……",
                                            style = textStyle.copy(color = mutedTextColor.copy(alpha = .7f), lineHeight = 20.sp)
                                        )
                                    }
                                    inner()
                                }
                            },
                            textStyle = textStyle.copy(lineHeight = 20.sp)
                        )
                    } else {
                        androidx.compose.material3.Text(
                            details.tips,
                            Modifier.weight(1f).padding(top = 12.dp),
                            style = textStyle.copy(lineHeight = 20.sp)
                        )
                    }
                }
            }.first().measure(constraints)

            val tagPlaceable = subcompose("tags") {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 44.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        Modifier.width(58.dp).height(44.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        androidx.compose.material3.Text("标签", style = labelStyle)
                    }
                    FlowRow(
                        modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        details.tags.orEmpty().forEach { tag ->
                            val interactionSource = remember(tag) { MutableInteractionSource() }
                            Box(
                                Modifier.padding(top = 6.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(secondarySurfaceColor)
                                    .then(
                                        if (editing) Modifier.clickable(
                                            interactionSource = interactionSource,
                                            indication = null,
                                            onClick = { onTagRemoved(tag) }
                                        ) else Modifier
                                    )
                                    .padding(horizontal = 11.dp, vertical = 6.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                androidx.compose.material3.Text(
                                    tag,
                                    style = textStyle.copy(color = mutedTextColor),
                                    softWrap = true
                                )
                            }
                        }
                        if (editing) {
                            Row(Modifier.align(Alignment.CenterVertically), verticalAlignment = Alignment.CenterVertically) {
                                BasicTextField(
                                    value = tagFieldValue,
                                    onValueChange = { value ->
                                        tagFieldValue = value
                                        onTagInputChanged(value.text)
                                    },
                                    modifier = Modifier.widthIn(min = 64.dp, max = 160.dp).height(44.dp)
                                        .bringIntoViewRequester(tagsRequester)
                                        .onFocusChanged { onFocusChanged(tagsRequester, it.isFocused) },
                                    singleLine = true,
                                    decorationBox = { inner ->
                                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                                            if (tagInput.isEmpty()) {
                                                androidx.compose.material3.Text(
                                                    "输入标签",
                                                    style = textStyle.copy(color = mutedTextColor.copy(alpha = .65f))
                                                )
                                            }
                                            inner()
                                        }
                                    },
                                    textStyle = textStyle
                                )
                            }
                        }
                    }
                }
            }.first().measure(constraints)

            val gap = if (notePlaceable.height > noteMinHeight) 12.dp.roundToPx() else 0
            val width = constraints.maxWidth
            val height = notePlaceable.height + gap + tagPlaceable.height
            layout(width, constraints.constrainHeight(height)) {
                notePlaceable.placeRelative(0, 0)
                tagPlaceable.placeRelative(0, notePlaceable.height + gap)
            }
        }
    } else {
        if (showTips) {
            val requester = remember { BringIntoViewRequester() }
            Spacer(Modifier.height(0.dp))
            Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.Top) {
                androidx.compose.material3.Text("附记", Modifier.width(58.dp).padding(top = 12.dp), style = labelStyle)
                if (editing) {
                    BasicTextField(
                        value = tipsFieldValue,
                        onValueChange = { value ->
                            tipsFieldValue = value
                            onTipsChanged(value.text)
                        },
                        modifier = Modifier.weight(1f).padding(top = 12.dp)
                            .bringIntoViewRequester(requester)
                            .onFocusChanged { onFocusChanged(requester, it.isFocused) },
                        decorationBox = { inner ->
                            Box {
                                if (details.tips.isEmpty()) {
                                    androidx.compose.material3.Text(
                                        "填写想补充的影片资料……",
                                        style = textStyle.copy(color = mutedTextColor.copy(alpha = .7f), lineHeight = 20.sp)
                                    )
                                }
                                inner()
                            }
                        },
                        textStyle = textStyle.copy(lineHeight = 20.sp)
                    )
                } else {
                    androidx.compose.material3.Text(
                        details.tips,
                        modifier = Modifier.weight(1f).padding(top = 12.dp),
                        style = textStyle.copy(lineHeight = 20.sp)
                    )
                }
            }
        }
        if (showTags) {
            val requester = remember { BringIntoViewRequester() }
            Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.Top) {
                Box(Modifier.width(58.dp).height(44.dp), contentAlignment = Alignment.CenterStart) {
                    androidx.compose.material3.Text("标签", style = labelStyle)
                }
                FlowRow(
                    modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    details.tags.orEmpty().forEach { tag ->
                        val interactionSource = remember(tag) { MutableInteractionSource() }
                        Box(
                            Modifier.padding(top = 6.dp)
                                .clip(RoundedCornerShape(50))
                                .background(secondarySurfaceColor)
                                .then(
                                    if (editing) Modifier.clickable(
                                        interactionSource = interactionSource,
                                        indication = null,
                                        onClick = { onTagRemoved(tag) }
                                    ) else Modifier
                                )
                                .padding(horizontal = 11.dp, vertical = 6.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            androidx.compose.material3.Text(tag, style = textStyle.copy(color = mutedTextColor), softWrap = true)
                        }
                    }
                    if (editing) {
                        Row(Modifier.align(Alignment.CenterVertically), verticalAlignment = Alignment.CenterVertically) {
                            BasicTextField(
                                value = tagFieldValue,
                                onValueChange = { value ->
                                    tagFieldValue = value
                                    onTagInputChanged(value.text)
                                },
                                modifier = Modifier.widthIn(min = 64.dp, max = 160.dp).height(44.dp)
                                    .bringIntoViewRequester(requester)
                                    .onFocusChanged { onFocusChanged(requester, it.isFocused) },
                                singleLine = true,
                                decorationBox = { inner ->
                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                                        if (tagInput.isEmpty()) {
                                            androidx.compose.material3.Text(
                                                "输入标签",
                                                style = textStyle.copy(color = mutedTextColor.copy(alpha = .65f))
                                            )
                                        }
                                        inner()
                                    }
                                },
                                textStyle = textStyle
                            )
                        }
                    }
                }
            }
        }
    }
}
