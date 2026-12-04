package com.frame.cinema

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun UnreviewedVideoSearchResultDetails(
    title: @Composable () -> Unit,
    matchingMetadata: String
) {
    title()
    if (matchingMetadata.isNotEmpty()) {
        Text(
            matchingMetadata,
            color = MutedText,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 3.dp)
        )
    }
}
