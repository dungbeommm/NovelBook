package com.novel.book.app.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector

internal data class ReaderMenuAction(
    val title: String,
    val icon: ImageVector? = null,
    val customIcon: (@Composable (Modifier) -> Unit)? = null,
    val selected: Boolean = false,
    val summary: String? = null,
    val children: List<ReaderMenuAction> = emptyList(),
    val onClick: () -> Unit = {},
)
