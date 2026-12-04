package com.frame.cinema

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.dp

@Composable
internal fun VideoDetailsCard(
    modifier: Modifier = Modifier,
    poster: @Composable () -> Unit,
    toolbar: @Composable () -> Unit,
    content: @Composable () -> Unit
) {
    Column(
        modifier.fillMaxSize()
            .shadow(4.dp, RoundedCornerShape(24.dp), ambientColor = androidx.compose.ui.graphics.Color.Black.copy(alpha = .04f), spotColor = androidx.compose.ui.graphics.Color.Black.copy(alpha = .04f))
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surface)
    ) {
        poster()
        toolbar()
        content()
    }
}
