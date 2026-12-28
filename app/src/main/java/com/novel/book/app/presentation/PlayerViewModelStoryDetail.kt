package com.novel.book.app.presentation

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import org.json.JSONObject
import com.novel.book.app.engine.ReadingEngine
import com.novel.book.app.engine.Store
import com.novel.book.app.engine.UrlPolicy
import com.novel.book.app.engine.extensions.NovelBookBookItem
import com.novel.book.app.engine.extensions.NovelBookExtension
import com.novel.book.app.engine.extensions.NovelBookExtensionStore
import com.novel.book.app.engine.extensions.NovelBookJsEngine
import com.novel.book.app.engine.extensions.NovelBookTab
import com.novel.book.app.model.ChapterListenStatus
import com.novel.book.app.model.ChapterUiModel
import com.novel.book.app.model.DEFAULT_ACCENT
import com.novel.book.app.model.Story
import com.novel.book.app.model.StoryIds
import com.novel.book.app.model.StorySourceType
import com.novel.book.app.model.WebSearchHit
import com.novel.book.app.model.placeholderStory

/** Opens the NovelBook-style Story Info / Detail page for an existing [Story]. */
fun PlayerViewModel.openStoryDetail(story: Story) {
    if (story.id == placeholderStory.id) {
        openPaste()
        return
    }
    val cur = currentUi()
    val matchedExisting = cur.activeStory?.takeIf { isSameStory(it, story) }
        ?: cur.libraryItems.firstOrNull { isSameStory(it, story) }
        ?: cur.historyItems.firstOrNull { isSameStory(it, story) }
    val canonicalStory = if (matchedExisting != null) {
        val preferredExtId = story.extensionId?.takeIf { it.isNotBlank() } ?: matchedExisting.extensionId
        val preferredSource = if (!story.extensionId.isNullOrBlank() && !story.source.isNullOrBlank()) {
            story.source
        } else {
            matchedExisting.source ?: story.source
        }
        matchedExisting.copy(
            coverUrl = matchedExisting.coverUrl.ifBlank { story.coverUrl },
            extensionId = preferredExtId,
            source = preferredSource,
            storyUrl = matchedExisting.storyUrl?.takeIf { it.isNotBlank() } ?: story.storyUrl,
        )
    } else {
        story
    }
    val readingUrl = canonicalStory.chapterUrl.orEmpty().ifBlank {
        cur.activeStory?.takeIf { isSameStory(it, canonicalStory) }?.chapterUrl.orEmpty()
    }
    val initialStoryUrl = canonicalStory.storyUrl.orEmpty().ifBlank {
        if (canonicalStory.sourceType == StorySourceType.ONLINE) {
            readingUrl.takeIf { it.isNotBlank() }?.let { ReadingEngine.resolveStoryUrl(it) }.orEmpty()
        } else ""
    }
    val sourceLabel = when {
        canonicalStory.sourceType == StorySourceType.EPUB -> "EPUB ngoại tuyến"
        !canonicalStory.source.isNullOrBlank() -> canonicalStory.source.orEmpty()
        initialStoryUrl.isNotBlank() -> StoryIds.sourceLabel(initialStoryUrl)
        else -> StoryIds.sourceLabel(readingUrl)
    }

    updateUiState { st ->
        st.copy(
            isPlayerOpen = false,
            sheet = null,
            pasteOpen = false,
            storyDetail = StoryDetailUiState(
                isOpen = true,
                story = canonicalStory,
                sourceLabel = sourceLabel,
                storyUrl = initialStoryUrl,
                readingChapterUrl = readingUrl,
                mirrorUrls = canonicalStory.mirrorUrls,
                loadingDetail = canonicalStory.sourceType == StorySourceType.ONLINE,
                loadingChapters = true,
            ),
        )
    }
    loadStoryDetailData(canonicalStory, initialStoryUrl, forceRefresh = false)
}

/** Opens the Story Detail page when tapping a web search hit instead of jumping directly into audio. */
fun PlayerViewModel.openStoryDetailFromSearch(hit: WebSearchHit) {
    val cleanUrl = UrlPolicy.normalizeHttpOrHttps(hit.url) ?: hit.url.trim()
    val source = hit.source.ifBlank { StoryIds.sourceLabel(cleanUrl) }
    val sid = StoryIds.storyId(storyUrl = cleanUrl, title = hit.title, source = source)
    val existing = currentUi().let { cur ->
        cur.libraryItems.firstOrNull { it.id == sid || StoryIds.normalizeUrl(it.storyUrl) == StoryIds.normalizeUrl(cleanUrl) }
            ?: cur.historyItems.firstOrNull { it.id == sid || StoryIds.normalizeUrl(it.storyUrl) == StoryIds.normalizeUrl(cleanUrl) }
    }
    val resolvedExtId = hit.extensionId?.takeIf { it.isNotBlank() } ?: existing?.extensionId
    val resolvedExt = resolvedExtId?.let { NovelBookExtensionStore.findById(it) }
    val resolvedSource = resolvedExt?.metadata?.name?.takeIf { it.isNotBlank() } ?: source
    val inferredVideo = existing?.isVideo == true ||
        com.novel.book.app.engine.extensions.NovelBookExtensionPolicy.isVideoType(resolvedExt?.metadata?.type)
    val inferredComic = existing?.isComic == true || inferredVideo ||
        com.novel.book.app.engine.extensions.NovelBookExtensionPolicy.isComicType(resolvedExt?.metadata?.type)
    val story = existing?.copy(
        title = existing.title.ifBlank { hit.title },
        author = existing.author.ifBlank { hit.author },
        coverUrl = hit.coverUrl.ifBlank { existing.coverUrl },
        storyUrl = existing.storyUrl ?: cleanUrl,
        source = resolvedSource.ifBlank { existing.source.orEmpty() },
        mirrorUrls = (existing.mirrorUrls + hit.mirrors).filter { it.isNotBlank() && it != cleanUrl }.distinct(),
        extensionId = resolvedExtId,
        isComic = inferredComic,
        isVideo = inferredVideo,
    ) ?: Story(
        id = sid,
        title = hit.title.ifBlank { "Truyện" },
        author = hit.author,
        coverUrl = hit.coverUrl,
        totalChapters = 0,
        tags = emptyList(),
        color = DEFAULT_ACCENT,
        currentChapter = 1,
        source = resolvedSource,
        storyUrl = cleanUrl,
        mirrorUrls = hit.mirrors,
        extensionId = resolvedExtId,
        isComic = inferredComic,
        isVideo = inferredVideo,
    )
    openStoryDetail(story)
}

/** Opens the Story Detail page from the NovelBook extension explore sheet (stacked above the modal). */
fun PlayerViewModel.openStoryDetailFromExplore(item: NovelBookBookItem, ext: NovelBookExtension?) {
    val cleanUrl = UrlPolicy.normalizeHttpOrHttps(item.link) ?: item.link.trim()
    val source = ext?.metadata?.name?.takeIf { it.isNotBlank() } ?: StoryIds.sourceLabel(cleanUrl)
    val sid = StoryIds.storyId(storyUrl = cleanUrl, title = item.name, source = source)
    val existing = currentUi().let { cur ->
        cur.libraryItems.firstOrNull { it.id == sid || StoryIds.normalizeUrl(it.storyUrl) == StoryIds.normalizeUrl(cleanUrl) }
            ?: cur.historyItems.firstOrNull { it.id == sid || StoryIds.normalizeUrl(it.storyUrl) == StoryIds.normalizeUrl(cleanUrl) }
    }
    val pinnedExtId = ext?.id?.takeIf { it.isNotBlank() } ?: existing?.extensionId
    val inferredVideo = existing?.isVideo == true ||
        com.novel.book.app.engine.extensions.NovelBookExtensionPolicy.isVideoType(ext?.metadata?.type)
    val inferredComic = existing?.isComic == true || inferredVideo ||
        com.novel.book.app.engine.extensions.NovelBookExtensionPolicy.isComicType(ext?.metadata?.type)
    val story = existing?.copy(
        title = existing.title.ifBlank { item.name },
        coverUrl = item.cover.ifBlank { existing.coverUrl },
        storyUrl = existing.storyUrl ?: cleanUrl,
        source = ext?.metadata?.name?.takeIf { it.isNotBlank() } ?: existing.source ?: source,
        extensionId = pinnedExtId,
        isComic = inferredComic,
        isVideo = inferredVideo,
    ) ?: Story(
        id = sid,
        title = item.name.ifBlank { "Truyện" },
        author = "",
        coverUrl = item.cover,
        totalChapters = 0,
        tags = listOfNotNull(item.tag.takeIf { it.isNotBlank() }),
        color = DEFAULT_ACCENT,
        currentChapter = 1,
        source = source,
        storyUrl = cleanUrl,
        extensionId = pinnedExtId,
        isComic = inferredComic,
        isVideo = inferredVideo,
    )
    openStoryDetail(story)
}

fun PlayerViewModel.closeStoryDetail() {
    storyDetailJob?.cancel()
    storyDetailJob = null
    updateUiState {
        it.copy(
            storyDetail = it.storyDetail.copy(
                isOpen = false,
                loadingDetail = false,
                loadingChapters = false,
                refreshingChapters = false,
                errorMessage = null,
                chaptersError = null,
            )
        )
    }
}

fun PlayerViewModel.toggleDetailChapterOrder() {
    updateUiState { it.copy(storyDetail = it.storyDetail.copy(reverseChapters = !it.storyDetail.reverseChapters)) }
}

fun PlayerViewModel.setDetailChapterSearch(query: String) {
    updateUiState { it.copy(storyDetail = it.storyDetail.copy(chapterSearchQuery = query)) }
}

fun PlayerViewModel.refreshStoryDetail() {
    val detail = currentUi().storyDetail
    if (detail.refreshingChapters || detail.loadingChapters || detail.loadingDetail) return
    val story = detail.story ?: return
    val url = detail.storyUrl.ifBlank { story.storyUrl.orEmpty() }
    updateUiState {
        it.copy(
            storyDetail = it.storyDetail.copy(
                refreshingChapters = true,
                errorMessage = null,
                chaptersError = null,
            ),
        )
    }
    loadStoryDetailData(story, url, forceRefresh = true)
}

fun PlayerViewModel.toggleLibraryFromDetail() {
    val detail = currentUi().storyDetail
    val base = detail.story ?: return
    val saved = currentUi().libraryItems.any { isSameStory(it, base) }
    if (saved) {
        askDelete(base)
        return
    }
    val enriched = base.copy(
        totalChapters = maxOf(base.totalChapters, detail.chapters.size),
        storyUrl = base.storyUrl ?: detail.storyUrl.takeIf { it.isNotBlank() },
        chapterUrl = base.chapterUrl ?: detail.chapters.firstOrNull()?.url,
        tags = if (base.tags.isNotEmpty()) base.tags else detail.genres.map { it.title }.take(5),
    )
    saveToLibrary(enriched)
    updateUiState { st ->
        if (!st.storyDetail.isOpen) st else st.copy(storyDetail = st.storyDetail.copy(story = enriched))
    }
}

/** Plays or resumes the story currently displayed on the Story Detail screen. */
fun PlayerViewModel.playFromStoryDetail(readText: Boolean = false) {
    val cur = currentUi()
    val detail = cur.storyDetail
    val story = detail.story ?: return
    val active = cur.activeStory
    val playerHasChapter = cur.sentences.isNotEmpty() || cur.comicImages.isNotEmpty() || cur.videoStream != null || cur.isBuffering || cur.chapterLoadError != null
    if (active != null && isSameStory(active, story) && playerHasChapter) {
        if (active.isComic || cur.textChapter != null || cur.isTextReader == readText) {
            closeStoryDetail()
            openPlayer(active)
            if (!active.isComic) when {
                readText -> openTextReader()
                cur.isTextReader -> listenFromReader()
                !cur.isPlaying && !cur.isBuffering -> togglePlay()
            }
            return
        }
        // A switch while the previous request is loading must carry the new intent.
        val url = active.chapterUrl ?: return
        startChapterPlaybackFromDetail(active.copy(readText = readText), url, active.currentChapter, active.sentenceIndex)
        return
    }
    val targetChapterUrl = story.chapterUrl?.takeIf { it.isNotBlank() }
        ?: detail.chapters.firstOrNull()?.url?.takeIf { it.isNotBlank() }
    if (targetChapterUrl != null) {
        val targetIndex = if (!story.chapterUrl.isNullOrBlank()) {
            val k = StoryIds.chapterKey(story.chapterUrl)
            detail.chapters.firstOrNull { StoryIds.chapterKey(it.url) == k || it.url == story.chapterUrl }?.index
                ?: story.currentChapter
        } else {
            detail.chapters.firstOrNull()?.index ?: 1
        }
        val enrichedStory = story.copy(
            readText = readText && !story.isComic,
            totalChapters = maxOf(story.totalChapters, detail.chapters.size),
            storyUrl = story.storyUrl ?: detail.storyUrl.takeIf { it.isNotBlank() },
            chapterUrl = targetChapterUrl,
            currentChapter = targetIndex,
            chapterTitle = story.chapterTitle.ifBlank {
                detail.chapters.firstOrNull { it.index == targetIndex }?.title.orEmpty()
            },
        )
        startChapterPlaybackFromDetail(
            story = enrichedStory,
            chapterUrl = targetChapterUrl,
            chapterIndex = targetIndex,
            resumeSentence = if (StoryIds.chapterKey(targetChapterUrl) == StoryIds.chapterKey(story.chapterUrl)) {
                story.sentenceIndex
            } else 0,
        )
        return
    }
    if (detail.storyUrl.isNotBlank()) {
        playFirstChapter(
            WebSearchHit(
                title = story.title,
                url = detail.storyUrl,
                author = story.author,
                coverUrl = story.coverUrl,
                source = story.source.orEmpty(),
                mirrors = story.mirrorUrls,
                extensionId = story.extensionId,
            ),
            fromDetailStoryId = story.id,
            readText = readText && !story.isComic,
        )
    }
}

/** Starts playback directly at a specific chapter chosen from the Story Detail TOC. */
fun PlayerViewModel.playDetailChapter(chapter: ChapterUiModel) {
    val detail = currentUi().storyDetail
    val story = detail.story ?: return
    if (chapter.url.isBlank()) return
    val prevChapUrl = detail.chapters.getOrNull(detail.chapters.indexOfFirst { it.index == chapter.index } - 1)?.url
    val nextChapUrl = detail.chapters.getOrNull(detail.chapters.indexOfFirst { it.index == chapter.index } + 1)?.url
    val active = currentUi().activeStory?.takeIf { isSameStory(it, story) }
    val read = !story.isComic && (if (active != null) currentUi().isTextReader else story.readText)
    if (StoryIds.chapterKey(chapter.url) == StoryIds.chapterKey((active ?: story).chapterUrl) &&
        !(active ?: story).chapterUrl.isNullOrBlank()
    ) {
        playFromStoryDetail(read)
        return
    }
    val targetStory = story.copy(
        readText = read,
        textOffset = -1,
        totalChapters = maxOf(story.totalChapters, detail.chapters.size),
        storyUrl = story.storyUrl ?: detail.storyUrl.takeIf { it.isNotBlank() },
        chapterUrl = chapter.url,
        chapterTitle = chapter.title,
        currentChapter = chapter.index,
        prevUrl = prevChapUrl,
        nextUrl = nextChapUrl,
        sentenceIndex = 0,
    )
    startChapterPlaybackFromDetail(
        story = targetStory,
        chapterUrl = chapter.url,
        chapterIndex = chapter.index,
        resumeSentence = 0,
    )
}

private fun PlayerViewModel.startChapterPlaybackFromDetail(
    story: Story,
    chapterUrl: String,
    chapterIndex: Int,
    resumeSentence: Int,
) {
    val cur = currentUi()
    val detailChapters = cur.storyDetail.chapters
    val activeKey = StoryIds.chapterKey(chapterUrl)
    val urls = detailChapters.map { it.url }
    val titles = detailChapters.map { it.title }
    val updatedItems = detailChapters.map { ch ->
        val isCur = (activeKey.isNotBlank() && StoryIds.chapterKey(ch.url) == activeKey) || ch.index == chapterIndex
        if (ch.isCurrent == isCur) ch else ch.copy(isCurrent = isCur)
    }
    storyDetailJob?.cancel()
    storyDetailJob = null
    forceSaveProgress()
    updateUiState { st ->
        st.copy(
            activeStory = story,
            comicImages = emptyList(),
            comicPageIndex = 0,
            isPlayerOpen = true,
            hiddenMiniPlayerStoryId = null,
            sheet = null,
            isKaraoke = false,
            activeSentenceIndex = resumeSentence,
            chapterNumber = chapterIndex,
            chapterTitle = story.chapterTitle,
            storyDetail = StoryDetailUiState(),
        )
    }
    loadChapterFromExternal(
        url = chapterUrl,
        autoPlay = !story.isComic && !story.readText,
        baseStory = story,
        resumeSentence = resumeSentence,
        chapterNumberHint = chapterIndex,
        preloadedUrls = urls,
        preloadedTitles = titles,
        preloadedItems = updatedItems,
    )
}

private fun PlayerViewModel.loadStoryDetailData(
    baseStory: Story,
    storyUrl: String,
    forceRefresh: Boolean,
) {
    storyDetailJob?.cancel()
    storyDetailJob = launchIoJob {
        ensureReady()
        val epubId = baseStory.localBookId ?: resolveEpubRef(baseStory.chapterUrl.orEmpty())?.first
        val isEpub = baseStory.sourceType == StorySourceType.EPUB || epubId != null
        if (isEpub && epubId != null) {
            runCatching { JSONObject(ReadingEngine.epubInfo(epubId)) }.fold(
                onSuccess = { obj ->
                    val arr = obj.optJSONArray("chapters")
                    val items = buildList {
                        if (arr != null) {
                            val historyByUrl = Store.getChapterHistory(baseStory.id).associateBy { item ->
                                val raw = (item["chapterUrl"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                                StoryIds.chapterKey(raw).ifBlank { StoryIds.normalizeUrl(raw) }
                            }
                            for (i in 0 until arr.length()) {
                                val ch = arr.optJSONObject(i) ?: continue
                                val u = ch.optString("url").ifBlank { "epub://$epubId/$i" }
                                val hist = historyByUrl[StoryIds.chapterKey(u)] ?: historyByUrl[StoryIds.normalizeUrl(u)]
                                val statusRaw = (hist?.get("status") as? JsonPrimitive)?.contentOrNull.orEmpty()
                                val status = runCatching { ChapterListenStatus.valueOf(statusRaw) }
                                    .getOrDefault(ChapterListenStatus.UNPLAYED)
                                val prog = (hist?.get("progress") as? JsonPrimitive)?.contentOrNull?.toFloatOrNull() ?: 0f
                                val lastTs = (hist?.get("lastListenedAt") as? JsonPrimitive)?.contentOrNull?.toLongOrNull() ?: 0L
                                add(
                                    ChapterUiModel(
                                        index = i + 1,
                                        title = ch.optString("title").ifBlank { "Chương ${i + 1}" },
                                        url = u,
                                        chapterId = "epub:$epubId:$i",
                                        status = status,
                                        progress = prog,
                                        isCurrent = i + 1 == baseStory.currentChapter,
                                        lastListenedAt = lastTs,
                                    ),
                                )
                            }
                        }
                    }
                    updateUiState { cur ->
                        val sd = cur.storyDetail
                        if (!sd.isOpen || sd.story?.id != baseStory.id) cur
                        else cur.copy(
                            storyDetail = sd.copy(
                                story = sd.story.copy(totalChapters = maxOf(sd.story.totalChapters, items.size)),
                                chapters = items,
                                ongoing = false,
                                loadingDetail = false,
                                loadingChapters = false,
                                refreshingChapters = false,
                            ),
                        )
                    }
                },
                onFailure = { err ->
                    updateUiState { cur ->
                        cur.copy(
                            storyDetail = cur.storyDetail.copy(
                                loadingDetail = false,
                                loadingChapters = false,
                                refreshingChapters = false,
                                chaptersError = err.message ?: "Không đọc được mục lục EPUB",
                            ),
                        )
                    }
                },
            )
            return@launchIoJob
        }

        val targetUrl = storyUrl.ifBlank {
            baseStory.chapterUrl?.let { ReadingEngine.resolveStoryUrl(it) }.orEmpty()
        }
        if (targetUrl.isBlank()) {
            updateUiState { cur ->
                cur.copy(
                    storyDetail = cur.storyDetail.copy(
                        loadingDetail = false,
                        loadingChapters = false,
                        refreshingChapters = false,
                        errorMessage = "Truyện này chưa có liên kết nguồn để tải thông tin chi tiết.",
                    ),
                )
            }
            return@launchIoJob
        }

        // 1. Show persisted NovelBook DbTocLink chapters immediately before waiting on network.
        val pinnedExtId = baseStory.extensionId
        if (!forceRefresh) {
            ReadingEngine.cachedTocJson(targetUrl, extensionId = pinnedExtId)?.let { cachedStr ->
                runCatching { JSONObject(cachedStr) }.getOrNull()?.let { cachedObj ->
                    val cachedItems = parseTocChaptersFromJson(baseStory, cachedObj)
                    if (cachedItems.isNotEmpty()) {
                        updateUiState { cur ->
                            val sd = cur.storyDetail
                            if (!sd.isOpen || sd.story?.id != baseStory.id) cur
                            else cur.copy(
                                storyDetail = sd.copy(
                                    story = sd.story?.copy(
                                        title = cachedObj.optString("story_title").ifBlank { sd.story.title },
                                        author = cachedObj.optString("author").ifBlank { sd.story.author },
                                        coverUrl = cachedObj.optString("cover_url").ifBlank { sd.story.coverUrl },
                                        totalChapters = maxOf(sd.story.totalChapters, cachedItems.size),
                                    ),
                                    description = sd.description.ifBlank { cachedObj.optString("description") },
                                    detailInfo = sd.detailInfo.ifBlank { cachedObj.optString("detail") },
                                    chapters = cachedItems,
                                    loadingChapters = false,
                                ),
                            )
                        }
                    }
                }
            }
        }

        // 2. Fetch full NovelBook detail.js and page.js/toc.js concurrently.
        coroutineScope {
            val detailDeferred = async {
                runCatching {
                    ReadingEngine.storyDetail(targetUrl, forceRefresh = forceRefresh, extensionId = pinnedExtId)
                }
            }
            val tocDeferred = async {
                runCatching {
                    JSONObject(ReadingEngine.toc(targetUrl, forceRefresh = forceRefresh, extensionId = pinnedExtId))
                }
            }

            val detailRes = detailDeferred.await()
            val tocRes = tocDeferred.await()

            val meta = detailRes.getOrNull()
            val tocObj = tocRes.getOrNull()
            val parsedChapters = tocObj?.let { parseTocChaptersFromJson(baseStory, it) }

            updateUiState { cur ->
                val sd = cur.storyDetail
                if (!sd.isOpen || sd.story?.id != baseStory.id) return@updateUiState cur
                val prevStory = sd.story
                val mergedTitle = meta?.title?.takeIf { it.isNotBlank() }
                    ?: tocObj?.optString("story_title")?.takeIf { it.isNotBlank() }
                    ?: prevStory.title
                val mergedAuthor = meta?.author?.takeIf { it.isNotBlank() }
                    ?: tocObj?.optString("author")?.takeIf { it.isNotBlank() }
                    ?: prevStory.author
                val mergedCover = meta?.coverUrl?.takeIf { it.isNotBlank() }
                    ?: tocObj?.optString("cover_url")?.takeIf { it.isNotBlank() }
                    ?: prevStory.coverUrl
                val mergedChapters = parsedChapters?.takeIf { it.isNotEmpty() } ?: sd.chapters
                val updatedStory = prevStory.copy(
                    title = mergedTitle,
                    author = mergedAuthor,
                    coverUrl = mergedCover,
                    storyUrl = prevStory.storyUrl ?: meta?.storyUrl?.ifBlank { null } ?: targetUrl,
                    source = prevStory.source ?: meta?.source?.ifBlank { null },
                    totalChapters = maxOf(prevStory.totalChapters, mergedChapters.size),
                    tags = if (prevStory.tags.isNotEmpty()) prevStory.tags else meta?.genres?.map { it.title }?.take(5).orEmpty(),
                )
                val syncedActive = cur.activeStory?.let { act ->
                    if (isSameStory(act, updatedStory) && act.coverUrl.isBlank() && updatedStory.coverUrl.isNotBlank()) {
                        act.copy(coverUrl = updatedStory.coverUrl)
                    } else act
                }
                val syncedLibrary = if (updatedStory.coverUrl.isNotBlank()) {
                    cur.libraryItems.map { item ->
                        if (isSameStory(item, updatedStory) && item.coverUrl.isBlank()) {
                            item.copy(coverUrl = updatedStory.coverUrl)
                        } else item
                    }
                } else cur.libraryItems
                val syncedHistory = if (updatedStory.coverUrl.isNotBlank()) {
                    cur.historyItems.map { item ->
                        if (isSameStory(item, updatedStory) && item.coverUrl.isBlank()) {
                            item.copy(coverUrl = updatedStory.coverUrl)
                        } else item
                    }
                } else cur.historyItems
                cur.copy(
                    activeStory = syncedActive,
                    libraryItems = syncedLibrary,
                    historyItems = syncedHistory,
                    storyDetail = sd.copy(
                        story = updatedStory,
                        description = meta?.description?.ifBlank { sd.description } ?: sd.description,
                        detailInfo = meta?.detail?.ifBlank { sd.detailInfo } ?: sd.detailInfo,
                        ongoing = meta?.ongoing ?: sd.ongoing,
                        sourceLabel = meta?.source?.ifBlank { sd.sourceLabel } ?: sd.sourceLabel,
                        storyUrl = meta?.storyUrl?.ifBlank { sd.storyUrl } ?: targetUrl,
                        genres = meta?.genres?.ifEmpty { sd.genres } ?: sd.genres,
                        suggests = meta?.suggests?.ifEmpty { sd.suggests } ?: sd.suggests,
                        chapters = mergedChapters,
                        loadingDetail = false,
                        loadingChapters = false,
                        refreshingChapters = false,
                        errorMessage = if (meta == null && mergedChapters.isEmpty()) {
                            detailRes.exceptionOrNull()?.message ?: "Không tải được thông tin truyện."
                        } else null,
                        chaptersError = if (tocRes.isFailure && mergedChapters.isEmpty()) {
                            tocRes.exceptionOrNull()?.message ?: "Không tải được danh sách chương."
                        } else null,
                    ),
                )
            }

            // 3. Lazy-load first suggest tab from extension when declared in detail.js.
            val firstSuggest = meta?.suggests?.firstOrNull()
            val ext = NovelBookExtensionStore.findForUrl(targetUrl, pinnedExtId)
            if (firstSuggest != null && ext != null && isStillViewingDetail(baseStory.id)) {
                val suggested = runCatching {
                    NovelBookJsEngine.browseTab(ext, firstSuggest.script, firstSuggest.input, "")
                }.getOrNull()?.items.orEmpty().distinctBy { it.link }
                if (suggested.isNotEmpty() && isStillViewingDetail(baseStory.id)) {
                    updateUiState { cur ->
                        cur.copy(storyDetail = cur.storyDetail.copy(suggestBooks = suggested))
                    }
                }
            }
        }
    }
}

private fun PlayerViewModel.isStillViewingDetail(storyId: String): Boolean {
    val sd = currentUi().storyDetail
    return sd.isOpen && sd.story?.id == storyId
}

private fun PlayerViewModel.parseTocChaptersFromJson(
    story: Story,
    res: JSONObject,
): List<ChapterUiModel> {
    val arr = res.optJSONArray("chapters") ?: return emptyList()
    val historyByKey = Store.getChapterHistory(story.id).associateBy { item ->
        val rawUrl = (item["chapterUrl"] as? JsonPrimitive)?.contentOrNull.orEmpty()
        StoryIds.chapterKey(rawUrl).ifBlank { StoryIds.normalizeUrl(rawUrl) }
    }
    val curUrl = currentUi().activeStory?.takeIf { isSameStory(it, story) }?.chapterUrl ?: story.chapterUrl
    val curKey = StoryIds.chapterKey(curUrl)
    val curNorm = StoryIds.normalizeUrl(curUrl)
    val out = ArrayList<ChapterUiModel>(arr.length())
    for (i in 0 until arr.length()) {
        val ch = arr.optJSONObject(i) ?: continue
        val u = ch.optString("url").trim()
        if (u.isBlank()) continue
        val idx = out.size + 1
        val chKey = StoryIds.chapterKey(u)
        val chNorm = StoryIds.normalizeUrl(u)
        val hist = historyByKey[chKey] ?: historyByKey[chNorm]
        fun histStr(key: String) = (hist?.get(key) as? JsonPrimitive)?.contentOrNull.orEmpty()
        val status = runCatching {
            ChapterListenStatus.valueOf(histStr("status").ifBlank { ChapterListenStatus.UNPLAYED.name })
        }.getOrDefault(ChapterListenStatus.UNPLAYED)
        val isCurrent = (curKey.isNotBlank() && chKey == curKey) ||
            (curNorm.isNotBlank() && chNorm == curNorm) ||
            (curUrl.isNullOrBlank() && idx == story.currentChapter &&
                (story.lastListenedAt > 0L || (story.isComic && story.sentenceCount > 0)))
        out += ChapterUiModel(
            index = idx,
            title = ch.optString("title").ifBlank { "Chương $idx" },
            url = u,
            chapterId = StoryIds.chapterId(u, idx),
            status = if (isCurrent && status == ChapterListenStatus.UNPLAYED) ChapterListenStatus.IN_PROGRESS else status,
            progress = histStr("progress").toFloatOrNull() ?: 0f,
            isCurrent = isCurrent,
            lastListenedAt = histStr("lastListenedAt").toLongOrNull() ?: 0L,
            locked = ch.optBoolean("locked", false),
            section = ch.optString("section"),
        )
    }
    return out
}
