package com.frame.cinema

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun ReviewedRecordSearchResultDetails(
    title: @Composable () -> Unit,
    content: String,
    matchingMetadata: String = ""
) {
    title()
    if (content.isNotBlank()) {
        Text(
            content,
            color = MutedText,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 3.dp)
        )
    }
    if (matchingMetadata.isNotBlank()) {
        Text(
            matchingMetadata,
            color = MutedText,
            fontSize = 11.sp,
            lineHeight = 15.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}
