package com.novel.book.app.presentation.components

import androidx.compose.ui.graphics.vector.ImageVector

internal data class ReaderMenuAction(
    val title: String,
    val icon: ImageVector? = null,
    val selected: Boolean = false,
    val summary: String? = null,
    val children: List<ReaderMenuAction> = emptyList(),
    val onClick: () -> Unit = {},
)
