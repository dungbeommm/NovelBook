package com.novel.book.app.presentation.screens

import android.content.Context
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.novel.book.app.engine.extensions.NovelBookExtension
import com.novel.book.app.engine.extensions.NovelBookExtensionPolicy
import com.novel.book.app.engine.extensions.NovelBookRepoItem
import com.novel.book.app.presentation.components.ReaderIcons
import top.yukonga.miuix.kmp.basic.Icon

internal fun sourceMenuIconRequest(
    context: Context,
    source: NovelBookExtension,
    repoItems: List<NovelBookRepoItem>,
): ImageRequest? {
    val model = source.localIconFileFast() ?: normalizeIconUrl(source.iconUrl.ifBlank {
        repoItems.firstOrNull { NovelBookExtensionPolicy.matchesRepoItem(source, it) }?.icon.orEmpty()
    })
    return model?.let { buildExtensionIconRequest(context, it) }
}

@Composable
internal fun SourceMenuIcon(
    request: ImageRequest?,
    label: String,
    modifier: Modifier,
) {
    var loadFailed by remember(request) { mutableStateOf(false) }
    if (request != null && !loadFailed) {
        AsyncImage(
            model = request,
            contentDescription = label,
            contentScale = ContentScale.Fit,
            onError = { loadFailed = true },
            modifier = modifier.clip(RoundedCornerShape(6.dp)),
        )
    } else {
        Icon(ReaderIcons.ThirdPartyAppsData, null, modifier)
    }
}
