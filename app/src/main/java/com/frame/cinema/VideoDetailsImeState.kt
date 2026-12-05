package com.frame.cinema

import android.app.Activity
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import kotlinx.coroutines.delay

@OptIn(ExperimentalFoundationApi::class)
internal class VideoDetailsImeState(
    val bottomPadding: Dp,
    val onFocusChanged: (BringIntoViewRequester, Boolean) -> Unit
)

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun rememberVideoDetailsImeState(
    cardBottomPx: Float,
    onKeyboardVisibilityChanged: (Boolean) -> Unit
): VideoDetailsImeState {
    val context = LocalContext.current
    val density = LocalDensity.current
    var focusedRequester by remember { mutableStateOf<BringIntoViewRequester?>(null) }
    val imeBottomPx = WindowInsets.ime.getBottom(density).toFloat()
    val windowHeightPx = (context as? Activity)?.window?.decorView?.height?.toFloat() ?: 0f
    val overlapPx = if (windowHeightPx > 0f && cardBottomPx > 0f) {
        (imeBottomPx - (windowHeightPx - cardBottomPx).coerceAtLeast(0f)).coerceAtLeast(0f)
    } else 0f
    val bottomPadding = if (imeBottomPx > 0f && overlapPx > 0f) {
        with(density) { overlapPx.toDp() } + 20.dp
    } else 0.dp
    val imeVisible = imeBottomPx > 0f

    LaunchedEffect(imeVisible, focusedRequester) {
        val requester = focusedRequester
        if (imeVisible && requester != null) {
            delay(250)
            requester.bringIntoView()
        }
    }

    return VideoDetailsImeState(bottomPadding) { requester, focused ->
        onKeyboardVisibilityChanged(focused)
        if (focused) focusedRequester = requester
        else if (focusedRequester === requester) focusedRequester = null
    }
}
