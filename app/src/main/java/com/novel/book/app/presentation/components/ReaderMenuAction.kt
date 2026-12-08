package com.novel.book.app.presentation.components

import androidx.compose.ui.graphics.vector.ImageVector

internal data class ReaderMenuAction(
    val title: String,
    val icon: ImageVector,
    val onClick: () -> Unit,
)
