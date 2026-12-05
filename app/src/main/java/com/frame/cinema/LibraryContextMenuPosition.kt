package com.frame.cinema

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal data class LibraryContextMenuPosition(
    val x: Dp,
    val y: Dp
)

internal fun calculateLibraryContextMenuPosition(
    anchorLeft: Dp,
    anchorTop: Dp,
    anchorRight: Dp,
    anchorBottom: Dp,
    menuWidth: Dp,
    menuHeight: Dp,
    viewportWidth: Dp,
    viewportHeight: Dp
): LibraryContextMenuPosition {
    val horizontalInset = 16.dp
    val verticalInsetTop = 60.dp
    val verticalInsetBottom = 80.dp
    val gap = 8.dp

    val centeredX = (anchorLeft + (anchorRight - anchorLeft) / 2f - menuWidth / 2f)
        .coerceIn(
            horizontalInset,
            (viewportWidth - menuWidth - horizontalInset).coerceAtLeast(horizontalInset)
        )

    val spaceAbove = (anchorTop - verticalInsetTop - gap).coerceAtLeast(0.dp)
    val spaceBelow = (viewportHeight - verticalInsetBottom - anchorBottom - gap).coerceAtLeast(0.dp)

    if (spaceBelow >= menuHeight) {
        return LibraryContextMenuPosition(centeredX, anchorBottom + gap)
    }
    if (spaceAbove >= menuHeight) {
        return LibraryContextMenuPosition(centeredX, anchorTop - menuHeight - gap)
    }

    val availableHeight = viewportHeight - verticalInsetTop - verticalInsetBottom
    val spaceLeft = anchorLeft - horizontalInset - gap
    val spaceRight = viewportWidth - horizontalInset - anchorRight - gap
    val canPlaceBeside = menuHeight <= availableHeight
    val canPlaceLeft = canPlaceBeside && spaceLeft >= menuWidth
    val canPlaceRight = canPlaceBeside && spaceRight >= menuWidth

    if (canPlaceLeft || canPlaceRight) {
        val placeRight = when {
            canPlaceRight && !canPlaceLeft -> true
            canPlaceLeft && !canPlaceRight -> false
            else -> spaceRight >= spaceLeft
        }
        val x = if (placeRight) anchorRight + gap else anchorLeft - menuWidth - gap
        val maxY = (viewportHeight - verticalInsetBottom - menuHeight).coerceAtLeast(verticalInsetTop)
        val y = (anchorTop + (anchorBottom - anchorTop) / 2f - menuHeight / 2f)
            .coerceIn(verticalInsetTop, maxY)
        return LibraryContextMenuPosition(x, y)
    }

    // If no full placement fits, keep the menu horizontally visible and use the roomier vertical side.
    val fallbackY = if (spaceBelow >= spaceAbove) {
        anchorBottom + gap
    } else {
        anchorTop - menuHeight - gap
    }
    val maxY = (viewportHeight - verticalInsetBottom - menuHeight).coerceAtLeast(verticalInsetTop)
    return LibraryContextMenuPosition(
        centeredX,
        fallbackY.coerceIn(verticalInsetTop, maxY)
    )
}
