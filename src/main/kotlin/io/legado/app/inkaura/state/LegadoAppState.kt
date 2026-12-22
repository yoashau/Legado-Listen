// SPDX-License-Identifier: GPL-3.0-only
package io.legado.app.inkaura.state

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.legado.app.inkaura.ChapterAudioFiles
import io.legado.app.inkaura.ChapterPlayback
import io.legado.app.inkaura.ChapterSynthesisService
import io.legado.app.inkaura.DesktopSubtitleManager
import io.legado.app.inkaura.InkAuraServices
import io.legado.app.inkaura.ModelWorkService
import io.legado.app.inkaura.SubtitleCue
import io.legado.app.inkaura.SubtitleStyleConfig
import io.legado.app.inkaura.SubtitleTrack
import io.legado.app.inkaura.data.AppRepository
import io.legado.app.inkaura.data.JsonCodec
import io.legado.app.inkaura.data.LocalBookImporter
import io.legado.app.inkaura.data.VoiceImportParser
import io.legado.app.inkaura.data.VoiceImportResult
import io.legado.app.inkaura.model.AISettingsState
import io.legado.app.inkaura.model.AppPreferences
import io.legado.app.inkaura.model.BookItem
import io.legado.app.inkaura.model.BookSourceItem
import io.legado.app.inkaura.model.CastCharacter
import io.legado.app.inkaura.model.ChapterItem
import io.legado.app.inkaura.model.ChapterRange
import io.legado.app.inkaura.model.GlassClarityPreset
import io.legado.app.inkaura.model.NavRoute
import io.legado.app.inkaura.model.PlaybackSnapshot
import io.legado.app.inkaura.model.PrimaryTab
import io.legado.app.inkaura.model.ReaderBookmark
import io.legado.app.inkaura.model.ReaderHighlight
import io.legado.app.inkaura.model.ReaderSettings
import io.legado.app.inkaura.model.SearchResultItem
import io.legado.app.inkaura.model.SynthesisTaskSnapshot
import io.legado.app.inkaura.model.ThemeMode
import io.legado.app.inkaura.model.VoiceAlternative
import io.legado.app.inkaura.model.VoiceLibrary
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

@Stable
internal class LegadoAppState(
    private val context: Context,
    private val scope: CoroutineScope,
    private val services: InkAuraServices,
    private val playbackEngine: ChapterPlayback,
    private val audioFiles: ChapterAudioFiles,
    private val pickDocument: suspend (Array<String>) -> Uri?,
    private val createDocument: suspend (filename: String, mimeType: String) -> Uri?,
    private val onThemeChanged: (Boolean) -> Unit,
    private val openOverlayPermission: () -> Unit = {},
) {
    val repo = AppRepository(context)
    val voiceCatalog get() = services.voiceCatalog
    private val auditionPlayer = AudioAuditionPlayer()
    private val repositoryReady = CompletableDeferred<Unit>()
    private var pendingEnableFloatingSubtitles = false

    var books by mutableStateOf<List<BookItem>>(emptyList())
        private set
    var activeBookId by mutableStateOf("")
        private set
    var sources by mutableStateOf<List<BookSourceItem>>(emptyList())
        private set
    var pixivStatus by mutableStateOf("signed-out")
        private set
    var aiSettings by mutableStateOf(AISettingsState())
        private set
    var voiceLibrary by mutableStateOf(VoiceLibrary())
        private set
    var readerSettings by mutableStateOf(ReaderSettings())
        private set
    var bookmarks by mutableStateOf<List<ReaderBookmark>>(emptyList())
        private set
    var highlights by mutableStateOf<List<ReaderHighlight>>(emptyList())
        private set
    var readingPositions by mutableStateOf<Map<String, Int>>(emptyMap())
        private set
    var preferences by mutableStateOf(AppPreferences())
        private set
    var audioCacheBytes by mutableLongStateOf(0L)
        private set

    var activeTab by mutableStateOf(PrimaryTab.BOOKSHELF)
    val backStack = mutableStateListOf<NavRoute>(NavRoute.Main)
    val currentRoute: NavRoute get() = backStack.lastOrNull() ?: NavRoute.Main

    var playback by mutableStateOf(PlaybackSnapshot())
        private set
    var synthesisPaused by mutableStateOf(false)
        private set
    var rateLimitPaused by mutableStateOf(false)
        private set
    var rateLimitCooldownSec by mutableIntStateOf(0)
        private set
    var isRefreshingShelf by mutableStateOf(false)
        private set
    var toastMessage by mutableStateOf<String?>(null)
        private set
    var auditioningVoiceId by mutableStateOf<String?>(null)
        private set

    private var toastJob: Job? = null
    private var auditionJob: Job? = null
    private var playbackRequestId = 0
    private var observedTimerEnds = 0
    private var synthesisRevision = 0L
    private var modelWorkCounter = 0

    val activeBook: BookItem?
        get() = books.firstOrNull { it.id == activeBookId } ?: books.firstOrNull()

    val listeningLibrary by derivedStateOf {
        books.partition { book -> book.chapters.any { it.hasAudio } }
    }

    val playingBook: BookItem?
        get() {
            val audio = listeningLibrary.first
            return audio.firstOrNull { it.id == playback.bookId } ?: audio.firstOrNull()
        }

    val synthesisTasks: List<SynthesisTaskSnapshot> by derivedStateOf {
        buildList {
            for (book in books) {
                val scopeIds = book.castTaskChapters?.toSet()
                for (chapter in book.chapters) {
                    val inScope = chapter.generationScheduled || (scopeIds != null && chapter.index in scopeIds)
                    if (!inScope) continue
                    add(
                        SynthesisTaskSnapshot(
                            id = "${book.id}:${chapter.index}",
                            bookId = book.id,
                            bookTitle = book.title,
                            chapterIndex = chapter.index,
                            chapterTitle = chapter.title,
                            status = chapter.status,
                            percent = chapter.genPercent ?: if (chapter.status == "ready") 100 else 0,
                            errorMessage = chapter.generationError,
                            bookPaused = book.generationPaused,
                        ),
                    )
                }
            }
        }
    }

    val activeSynthesisCount: Int by derivedStateOf {
        synthesisTasks.count { it.status == "generating" || it.status == "queued" }
    }

    fun initialize() {
        DesktopSubtitleManager.setFallbackTransport(
            onTogglePlayPause = ::togglePlayPause,
            onSkipByMs = ::skipBy,
        )
        DesktopSubtitleManager.setOnLockChanged { locked ->
            updatePreferences { it.copy(floatingSubtitleLocked = locked) }
        }
        scope.launch {
            try {
                loadFromRepository()
            } finally {
                repositoryReady.complete(Unit)
            }
            refreshSources()
            refreshAISettings()
            syncInitialPlaybackStatus()
            syncSynthesisStatus()
            if (books.any { !it.nativeKey.isNullOrBlank() }) {
                refreshShelfCatalogs(silent = true)
            }
        }
        startBackgroundLoops()
    }

    private suspend fun loadFromRepository() = withContext(Dispatchers.IO) {
        val loadedBooks = repo.loadBooks()
        val loadedBookmarks = repo.loadBookmarks()
        val loadedHighlights = repo.loadHighlights()
        val loadedPositions = repo.loadReadingPositions()
        val loadedReader = repo.loadReaderSettings()
        val loadedVoices = repo.loadVoiceLibrary()
        val loadedPrefs = repo.loadPreferences()
        val meta = repo.loadPlaybackMeta()
        val cacheBytes = repo.calculateAudioCacheBytes()

        withContext(Dispatchers.Main) {
            books = loadedBooks
            bookmarks = loadedBookmarks
            highlights = loadedHighlights
            readingPositions = loadedPositions
            readerSettings = loadedReader
            voiceLibrary = loadedVoices
            preferences = loadedPrefs
            audioCacheBytes = cacheBytes
            activeBookId = meta.activeBookId?.takeIf { id -> loadedBooks.any { it.id == id } }
                ?: loadedBooks.firstOrNull()?.id.orEmpty()
            val playing = loadedBooks.firstOrNull { it.id == meta.bookId }
            val resume = playing?.playableChapter()
            playback = playback.copy(
                bookId = playing?.id?.takeIf { resume != null },
                chapterIndex = resume?.index ?: 1,
                durationMs = ((resume?.playableSeconds ?: 0.0) * 1000).toLong(),
                speed = meta.speed,
                sleepTimer = meta.sleepTimer,
            )
            pushDesktopSubtitleStyle(loadedPrefs)
            DesktopSubtitleManager.setEnabled(context, loadedPrefs.floatingSubtitles)
            syncDesktopSubtitle(loadedBooks.firstOrNull { it.id == playback.bookId })
        }
    }

    private fun startBackgroundLoops() {
        scope.launch {
            while (isActive) {
                if (playback.isPlaying || currentRoute is NavRoute.Player) {
                    pollPlaybackEngine()
                    delay(450L)
                } else {
                    delay(1200L)
                }
            }
        }
        scope.launch {
            while (isActive) {
                when {
                    playback.isPlaying && !playback.isAudible && activeSynthesisCount > 0 -> {
                        syncSynthesisStatus()
                        delay(500L)
                    }
                    activeSynthesisCount > 0 || currentRoute is NavRoute.SynthesisTasks || currentRoute is NavRoute.CastStudio -> {
                        syncSynthesisStatus()
                        delay(900L)
                    }
                    else -> delay(2500L)
                }
            }
        }
    }

    fun showToast(message: String) {
        toastJob?.cancel()
        toastMessage = message
        toastJob = scope.launch {
            delay(2600L)
            toastMessage = null
        }
    }

    fun navigateTo(route: NavRoute) {
        if (backStack.lastOrNull() == route) return
        val previous = backStack.getOrNull(backStack.lastIndex - 1)
        if (previous == route && (
                (route is NavRoute.Reader && currentRoute is NavRoute.Player) ||
                    (route is NavRoute.Player && currentRoute is NavRoute.Reader)
                )
        ) {
            popBack()
            return
        }
        backStack.add(route)
    }

    fun popBack(): Boolean {
        if (backStack.size > 1) {
            backStack.removeAt(backStack.lastIndex)
            return true
        }
        if (activeTab != PrimaryTab.BOOKSHELF) {
            activeTab = PrimaryTab.BOOKSHELF
            return true
        }
        return false
    }

    fun notifySystemDark(isDark: Boolean) {
        onThemeChanged(isDark)
    }

    fun updatePreferences(transform: (AppPreferences) -> AppPreferences) {
        val next = transform(preferences)
        preferences = next
        scope.launch(Dispatchers.IO) { repo.savePreferences(next) }
    }

    fun updateThemeMode(mode: ThemeMode) = updatePreferences { it.copy(themeMode = mode) }
    fun updateGlassClarity(clarity: GlassClarityPreset) = updatePreferences { it.copy(glassClarity = clarity) }

    fun updateReaderSettings(transform: (ReaderSettings) -> ReaderSettings) {
        val next = transform(readerSettings)
        readerSettings = next
        scope.launch(Dispatchers.IO) { repo.saveReaderSettings(next) }
    }

    fun resetReaderTypography() {
        updateReaderSettings { prev ->
            ReaderSettings(
                lightPaper = prev.lightPaper,
                darkPaper = prev.darkPaper,
            )
        }
        showToast("已恢复默认阅读排版")
    }

    fun openReader(bookId: String, chapterIndex: Int? = null) {
        val target = books.firstOrNull { it.id == bookId } ?: return
        val resolvedChapter = (chapterIndex ?: target.currentChapterIndex).coerceIn(1, target.totalChapters.coerceAtLeast(1))
        val now = System.currentTimeMillis()
        val updated = updateBookItem(bookId) { book ->
            val ch = book.chapters.firstOrNull { it.index == resolvedChapter }
            book.copy(
                currentChapterIndex = resolvedChapter,
                currentChapterTitle = ch?.title ?: book.currentChapterTitle,
                readPercent = computeReadPercent(resolvedChapter, book.totalChapters),
                lastActiveText = "正在阅读",
                lastReadAt = now,
            )
        }
        if (updated != null) {
            activeBookId = bookId
            savePlaybackMetaAsync()
        }
        navigateTo(NavRoute.Reader(bookId))
    }

    fun updateReadingProgress(bookId: String, chapterIndex: Int, scrollOffset: Int) {
        val key = "${bookId}:${chapterIndex}"
        // Scrolling updates a small position file. Rewrite the library only when the chapter changes.
        if (readingPositions[key] != scrollOffset) {
            readingPositions = readingPositions + (key to scrollOffset)
            scope.launch(Dispatchers.IO) {
                synchronized(repo) { repo.saveReadingPositions(readingPositions) }
            }
        }
        if (books.firstOrNull { it.id == bookId }?.currentChapterIndex == chapterIndex) return
        updateBookItem(bookId) { book ->
            val ch = book.chapters.firstOrNull { it.index == chapterIndex }
            book.copy(
                currentChapterIndex = chapterIndex,
                currentChapterTitle = ch?.title ?: book.currentChapterTitle,
                readPercent = computeReadPercent(chapterIndex, book.totalChapters),
                lastActiveText = "已读 ${computeReadPercent(chapterIndex, book.totalChapters)}%",
            )
        }
    }

    suspend fun loadChapterParagraphs(bookId: String, chapterIndex: Int): Result<List<String>> = runCatching {
        val book = books.firstOrNull { it.id == bookId } ?: error("找不到该书籍")
        val chapter = book.chapters.firstOrNull { it.index == chapterIndex } ?: error("找不到章节")
        val existing = chapter.paragraphs
        if (!existing.isNullOrEmpty()) return@runCatching existing
        val cues = chapter.cues
        if (!cues.isNullOrEmpty()) return@runCatching cues.map { it.text }

        val nativeKey = book.nativeKey ?: error("此章节暂无正文内容")
        val body = JSONObject()
            .put("key", nativeKey)
            .put("index", chapterIndex)
            .apply {
                book.nativeSourceKey?.let { put("sourceKey", it) }
                put("title", book.title)
                put("author", book.author)
                chapter.sourceKey?.let { put("chapterKey", it) }
                put("chapterTitle", chapter.title)
            }
        val array = services.request("sources/chapter", body) as JSONArray
        val paragraphs = (0 until array.length()).mapNotNull { array.optString(it).trim().takeIf(String::isNotEmpty) }
        require(paragraphs.isNotEmpty()) { "这章没有可读正文" }
        val words = paragraphs.sumOf { it.length }
        updateBookItem(bookId) { current ->
            current.copy(
                chapters = current.chapters.map { ch ->
                    if (ch.index == chapterIndex) {
                        ch.copy(
                            paragraphs = paragraphs,
                            wordCount = words,
                            durationSec = if (ch.durationSec <= 0) (words / 3.8).coerceAtLeast(12.0) else ch.durationSec,
                        )
                    } else ch
                },
            )
        }
        paragraphs
    }

    fun toggleBookmark(bookId: String, chapterIndex: Int, chapterTitle: String, paragraphIndex: Int, excerpt: String) {
        val existing = bookmarks.firstOrNull { it.bookId == bookId && it.chapterIndex == chapterIndex }
        val next = if (existing != null) {
            showToast("已取消本章书签")
            bookmarks.filterNot { it.id == existing.id }
        } else {
            showToast("已添加书签")
            listOf(
                ReaderBookmark(
                    id = "bm-${System.currentTimeMillis()}",
                    bookId = bookId,
                    chapterIndex = chapterIndex,
                    sourceChapterKey = books.firstOrNull { it.id == bookId }
                        ?.chapters?.firstOrNull { it.index == chapterIndex }?.sourceKey,
                    chapterTitle = chapterTitle,
                    paragraphIndex = paragraphIndex,
                    excerpt = excerpt.take(120),
                    scrollRatio = 0f,
                    createdAt = nowTimeLabel(),
                ),
            ) + bookmarks
        }
        bookmarks = next
        scope.launch(Dispatchers.IO) { repo.saveBookmarks(next) }
    }

    fun removeBookmark(id: String) {
        val next = bookmarks.filterNot { it.id == id }
        bookmarks = next
        scope.launch(Dispatchers.IO) { repo.saveBookmarks(next) }
        showToast("已删除书签")
    }

    fun toggleHighlight(bookId: String, chapterIndex: Int, chapterTitle: String, paragraphIndex: Int, text: String) {
        val existing = highlights.firstOrNull {
            it.bookId == bookId && it.chapterIndex == chapterIndex && it.paragraphIndex == paragraphIndex
        }
        val next = if (existing != null) {
            showToast("已取消划线")
            highlights.filterNot { it.id == existing.id }
        } else {
            showToast("已划线")
            listOf(
                ReaderHighlight(
                    id = "hl-${System.currentTimeMillis()}",
                    bookId = bookId,
                    chapterIndex = chapterIndex,
                    sourceChapterKey = books.firstOrNull { it.id == bookId }
                        ?.chapters?.firstOrNull { it.index == chapterIndex }?.sourceKey,
                    chapterTitle = chapterTitle,
                    paragraphIndex = paragraphIndex,
                    text = text,
                    createdAt = nowTimeLabel(),
                ),
            ) + highlights
        }
        highlights = next
        scope.launch(Dispatchers.IO) { repo.saveHighlights(next) }
    }

    fun removeHighlight(id: String) {
        val next = highlights.filterNot { it.id == id }
        highlights = next
        scope.launch(Dispatchers.IO) { repo.saveHighlights(next) }
        showToast("已删除划线")
    }

    suspend fun explainParagraphWithAI(bookTitle: String, chapterTitle: String, paragraph: String): Result<String> {
        return withModelWork {
            runCatching {
                val payload = JSONObject()
                    .put("system", "你是中文阅读助手。用简洁、通俗、克制的语言解释选中段落的含义、人物情绪或背景线索，不要剧透后续章节。")
                    .put("input", "书名：《$bookTitle》\n章节：$chapterTitle\n段落：$paragraph")
                val res = services.request("chat/POST", payload) as JSONObject
                res.optString("content").ifBlank { "暂时没有生成解析" }
            }
        }
    }

    fun importLocalBookFile() {
        scope.launch {
            runCatching {
                val uri = pickDocument(arrayOf("text/plain", "application/epub+zip", "application/octet-stream", "*/*"))
                    ?: return@launch
                val (book, existing) = importBookFromUri(uri, null, requireExplicitExt = true)
                showToast(if (existing) "书架已有《${book.title}》" else "已导入《${book.title}》（${book.totalChapters} 章）")
                navigateTo(NavRoute.BookDetail(book.id))
            }.onFailure {
                if (it !is CancellationException) showToast(it.message ?: "导入书籍失败")
            }
        }
    }

    var sharedPassage by mutableStateOf<SharedPassage?>(null)
        private set

    fun consumeSharedPassage() {
        sharedPassage = null
    }

    fun openExternalBook(uri: Uri?, mimeType: String?, text: String) {
        scope.launch {
            runCatching {
                val book = when (uri?.scheme) {
                    "file", "content" -> importBookFromUri(uri, mimeType, requireExplicitExt = false).first
                    else -> null
                }
                repositoryReady.await()
                val candidates = if (book == null) books else listOf(book)
                val passage = withContext(Dispatchers.Default) { findSharedPassage(candidates, text) }
                val id = book?.id ?: passage?.bookId
                if (id == null) {
                    showToast("未收到书籍文件，请在文件管理器中用 Legado 打开 TXT 或 EPUB")
                    return@launch
                }
                sharedPassage = passage
                openReader(id, passage?.chapter)
            }.onFailure {
                when (it) {
                    is CancellationException -> throw it
                    is SecurityException, is java.io.IOException ->
                        showToast("无法读取分享的文件，请在书架点「＋」重新选择文件")
                    else -> showToast(it.message ?: "打开失败，请检查文件是否为 TXT 或 EPUB")
                }
            }
        }
    }

    private suspend fun importBookFromUri(
        uri: Uri,
        mimeType: String?,
        requireExplicitExt: Boolean,
    ): Pair<BookItem, Boolean> {
        val (rawName, bytes) = readUriBytes(uri, 36_000_000)
        require(bytes.isNotEmpty()) { "书籍文件为空，请重新选择文件" }
        repositoryReady.await()
        val ext = resolveBookExtension(uri, rawName, mimeType, bytes, requireExplicitExt)
        val effectiveName = ensureBookExtension(rawName, ext)
        val imported = withContext(Dispatchers.IO) { LocalBookImporter.importBytes(effectiveName, bytes, repo.coversDir) }
        val existing = books.firstOrNull { it.id == imported.id }
        if (existing != null) return existing to true
        val savedBook = imported.copy(lastReadAt = System.currentTimeMillis())
        books = mergeBookIntoShelf(savedBook)
        activeBookId = savedBook.id
        withContext(Dispatchers.IO) { saveCurrentBooks() }
        savePlaybackMetaAsync()
        return savedBook to false
    }

    private fun resolveBookExtension(
        uri: Uri,
        rawName: String,
        mimeType: String?,
        bytes: ByteArray,
        requireExplicitExt: Boolean,
    ): String {
        val nameExt = rawName.substringAfterLast('.', "").lowercase()
        val pathExt = uri.lastPathSegment?.substringAfterLast('.', "")?.lowercase().orEmpty()
        val isZipHeader = bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()
        val isPdfHeader = bytes.size >= 4 &&
            bytes[0] == 0x25.toByte() && bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x44.toByte() && bytes[3] == 0x46.toByte()
        require(!isPdfHeader) { "暂不支持 PDF 格式，请选择 .txt 或 .epub 书籍文件" }

        val resolvedMime = mimeType?.lowercase()?.takeIf { it.isNotBlank() && it != "*/*" && it != "application/octet-stream" }
            ?: runCatching { context.contentResolver.getType(uri)?.lowercase() }.getOrNull().orEmpty()

        return when {
            nameExt == "txt" || nameExt == "epub" -> nameExt
            pathExt == "txt" || pathExt == "epub" -> pathExt
            requireExplicitExt -> error("请选择 .txt 或 .epub 书籍文件")
            isZipHeader || resolvedMime == "application/epub+zip" || resolvedMime == "application/epub" -> "epub"
            else -> "txt"
        }
    }

    private fun ensureBookExtension(rawName: String, ext: String): String {
        val clean = rawName.trim().takeIf { it.isNotBlank() && it != "导入文件" } ?: "导入书籍.$ext"
        if (clean.endsWith(".$ext", ignoreCase = true)) return clean
        val stem = clean.substringBeforeLast('.', clean).ifBlank { "导入书籍" }
        return "$stem.$ext"
    }

    fun saveEditedBook(existingBookId: String?, title: String, author: String, chapters: List<Pair<String, List<String>>>) {
        val cleanTitle = title.trim().ifBlank { "未命名自建书" }
        val cleanAuthor = author.trim().ifBlank { "自建创作" }
        val cleanChapters = chapters.filter { it.first.isNotBlank() || it.second.isNotEmpty() }
            .ifEmpty { listOf("第 1 章" to listOf("在此开始创作…")) }

        val bookId = existingBookId ?: "editable:${System.currentTimeMillis()}"
        val previous = books.firstOrNull { it.id == bookId }
        val built = LocalBookImporter.buildBook(
            id = bookId,
            title = cleanTitle,
            author = cleanAuthor,
            sourceLabel = "自建书籍",
            sourceType = "editable",
            rawChapters = cleanChapters,
            lastActiveText = "刚刚编辑",
            coverTheme = previous?.coverTheme ?: LocalBookImporter.themeForSeed(cleanTitle),
            coverUrl = previous?.coverUrl,
            lastReadAt = System.currentTimeMillis(),
        ).copy(
            cast = previous?.cast.orEmpty(),
            mergedSpeakers = previous?.mergedSpeakers.orEmpty(),
            currentChapterIndex = previous?.currentChapterIndex?.coerceIn(1, cleanChapters.size) ?: 1,
        )
        val next = mergeBookIntoShelf(built)
        books = next
        activeBookId = built.id
        scope.launch(Dispatchers.IO) { saveCurrentBooks() }
        savePlaybackMetaAsync()
        showToast("已保存《$cleanTitle》")
    }

    fun deleteBook(bookId: String) {
        val target = books.firstOrNull { it.id == bookId } ?: return
        scope.launch {
            if (!target.nativeKey.isNullOrBlank()) {
                runCatching { services.request("sources/remove-book", JSONObject().put("key", target.nativeKey)) }
            }
            if (playback.bookId == bookId) {
                runCatching { playbackEngine.request("playback/clear", JSONObject()) }
                playback = playback.copy(bookId = null, isPlaying = false)
            }
            val next = books.filterNot { it.id == bookId }
            books = next
            if (activeBookId == bookId) activeBookId = next.firstOrNull()?.id.orEmpty()
            withContext(Dispatchers.IO) { saveCurrentBooks() }
            savePlaybackMetaAsync()
            showToast("已从书架移除《${target.title}》")
        }
    }

    fun refreshShelfCatalogs(silent: Boolean = false) {
        val onlineBooks = books.filter { !it.nativeKey.isNullOrBlank() }
        if (onlineBooks.isEmpty()) {
            if (!silent) showToast("书架暂无需要刷新的书源书籍")
            return
        }
        scope.launch {
            isRefreshingShelf = true
            var updatedCount = 0
            for (book in onlineBooks) {
                val res = refreshBookCatalogInternal(book.id)
                if (res.isSuccess && (res.getOrNull() ?: 0) > 0) updatedCount++
            }
            isRefreshingShelf = false
            if (!silent) {
                showToast(if (updatedCount > 0) "已更新 $updatedCount 本书的新章节" else "目录已是最新")
            }
        }
    }

    fun refreshBookCatalog(bookId: String) {
        scope.launch {
            isRefreshingShelf = true
            refreshBookCatalogInternal(bookId)
                .onSuccess { added -> showToast(if (added > 0) "新增 $added 个章节" else "目录已是最新") }
                .onFailure { showToast(it.message ?: "刷新目录失败") }
            isRefreshingShelf = false
        }
    }

    private suspend fun refreshBookCatalogInternal(bookId: String): Result<Int> = runCatching {
        val book = books.firstOrNull { it.id == bookId } ?: error("找不到书籍")
        val key = book.nativeKey ?: error("本地书籍无需刷新目录")
        val body = JSONObject()
            .put("key", key)
            .put("sourceKey", book.nativeSourceKey.orEmpty())
            .put("title", book.title)
            .put("author", book.author)
        val res = services.request("sources/catalog", body) as JSONObject
        val arr = res.optJSONArray("chapters") ?: JSONArray()
        val latest = books.firstOrNull { it.id == bookId } ?: error("找不到书籍")
        val oldByUrl = latest.chapters.associateBy { it.sourceKey }
        val oldByTitle = latest.chapters.associateBy { it.title }
        val mergedChapters = (0 until arr.length()).map { idx ->
            val obj = arr.getJSONObject(idx)
            val url = obj.optString("sourceKey").takeIf { it.isNotBlank() }
            val title = obj.optString("title", "第 ${idx + 1} 章")
            val old = (url?.let { oldByUrl[it] }) ?: oldByTitle[title]
            old?.copy(index = idx + 1, title = title, sourceKey = url ?: old.sourceKey)
                ?: ChapterItem(index = idx + 1, title = title, sourceKey = url)
        }
        val added = (mergedChapters.size - book.chapters.size).coerceAtLeast(0)
        val refreshedCover = res.optString("coverUrl").takeIf { it.isNotBlank() }
        updateBookItem(bookId) { current ->
            current.copy(
                chapters = mergedChapters,
                totalChapters = mergedChapters.size.coerceAtLeast(1),
                readPercent = computeReadPercent(current.currentChapterIndex, mergedChapters.size),
                coverUrl = refreshedCover ?: current.coverUrl,
            )
        }
        added
    }

    // --- Book Sources & Search ---

    fun refreshSources() {
        scope.launch {
            runCatching {
                val arr = services.request("sources/list", JSONObject()) as JSONArray
                val list = (0 until arr.length()).mapNotNull { idx ->
                    val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                    BookSourceItem(
                        id = obj.optString("id"),
                        name = obj.optString("name"),
                        enabled = obj.optBoolean("enabled", true),
                        nativeKey = obj.optString("nativeKey"),
                        hasLogin = obj.optBoolean("hasLogin", false),
                        paginated = obj.optBoolean("paginated", false),
                        provider = obj.optString("provider").takeIf { it.isNotBlank() },
                        url = obj.optString("url").takeIf { it.isNotBlank() },
                    )
                }
                val account = runCatching {
                    services.request("sources/account", JSONObject()) as? String ?: "signed-out"
                }.getOrDefault("signed-out")
                sources = list
                pixivStatus = account
            }
        }
    }

    fun toggleSource(nativeKey: String, enabled: Boolean) {
        sources = sources.map { if (it.nativeKey == nativeKey) it.copy(enabled = enabled) else it }
        scope.launch {
            runCatching {
                services.request("sources/toggle", JSONObject().put("key", nativeKey).put("enabled", enabled))
            }.onFailure {
                refreshSources()
                showToast(it.message ?: "切换书源失败")
            }
        }
    }

    fun removeSource(nativeKey: String) {
        scope.launch {
            runCatching {
                services.request("sources/remove", JSONObject().put("key", nativeKey))
                refreshSources()
                showToast("已移除书源")
            }.onFailure { showToast(it.message ?: "移除失败") }
        }
    }

    suspend fun importSourceByUrl(url: String): Result<Int> = runCatching {
        val res = services.request("sources/import", JSONObject().put("url", url.trim())) as JSONObject
        val imported = res.optJSONArray("sources")?.length() ?: 0
        require(imported > 0) { "未在该链接中找到可导入的 Legado 小说书源" }
        refreshSources()
        imported
    }

    suspend fun importSourceByRaw(raw: String): Result<Int> = runCatching {
        val res = services.request("sources/import", JSONObject().put("raw", raw.trim())) as JSONObject
        val imported = res.optJSONArray("sources")?.length() ?: 0
        require(imported > 0) { "未识别到有效的 Legado 小说书源 JSON" }
        refreshSources()
        imported
    }

    fun importSourceFromFile() {
        scope.launch {
            runCatching {
                val uri = pickDocument(arrayOf("application/json", "text/plain", "*/*")) ?: return@launch
                val (_, bytes) = readUriBytes(uri, 16_000_000)
                val count = importSourceByRaw(bytes.toString(Charsets.UTF_8)).getOrThrow()
                showToast("已导入 $count 个书源")
            }.onFailure {
                if (it !is CancellationException) showToast(it.message ?: "导入书源失败")
            }
        }
    }

    fun loginSource(nativeKey: String) {
        scope.launch {
            runCatching {
                val status = services.request("sources/login", JSONObject().put("key", nativeKey)) as? String ?: "signed-out"
                if (nativeKey.contains("pixiv")) pixivStatus = status
                refreshSources()
                showToast(if (status == "signed-in") "账号已登录" else "登录状态已更新")
            }.onFailure { showToast(it.message ?: "无法打开登录页") }
        }
    }

    fun logoutSource(nativeKey: String) {
        scope.launch {
            runCatching {
                val status = services.request("sources/logout", JSONObject().put("key", nativeKey)) as? String ?: "signed-out"
                if (nativeKey.contains("pixiv")) pixivStatus = status
                showToast("已退出登录")
            }.onFailure { showToast(it.message ?: "退出登录失败") }
        }
    }

    suspend fun searchSourceBooks(source: BookSourceItem, query: String, page: Int = 1): Result<List<SearchResultItem>> = runCatching {
        val body = JSONObject().put("key", source.nativeKey).put("query", query).put("page", page)
        val arr = services.request("sources/search", body) as JSONArray
        (0 until arr.length()).mapNotNull { idx ->
            val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
            SearchResultItem(
                title = obj.optString("title"),
                author = obj.optString("author", "未知作者"),
                url = obj.optString("url"),
                nativeToken = obj.optString("nativeToken"),
                sourceId = source.id,
                sourceName = source.name,
                format = obj.optString("format", "legado"),
                coverUrl = obj.optString("coverUrl").takeIf { it.isNotBlank() },
            )
        }
    }

    suspend fun addSearchResultToShelf(result: SearchResultItem): Result<BookItem> = runCatching {
        val body = JSONObject()
            .put("token", result.nativeToken)
            .put("title", result.title)
            .put("author", result.author)
            .apply { result.coverUrl?.let { put("coverUrl", it) } }
        val obj = services.request("sources/book", body) as JSONObject
        val key = obj.getString("key")
        val chaptersArr = obj.optJSONArray("chapters") ?: JSONArray()
        val chapters = (0 until chaptersArr.length()).map { idx ->
            val ch = chaptersArr.getJSONObject(idx)
            val paragraphs = ch.optJSONArray("paragraphs")?.let { pArr ->
                (0 until pArr.length()).mapNotNull { pArr.optString(it).takeIf(String::isNotBlank) }
            }?.takeIf { it.isNotEmpty() }
            ChapterItem(
                index = idx + 1,
                title = ch.optString("title", "第 ${idx + 1} 章"),
                sourceKey = ch.optString("sourceKey").takeIf { it.isNotBlank() },
                wordCount = paragraphs?.sumOf { it.length } ?: 0,
                paragraphs = paragraphs,
            )
        }
        val bookId = "legado-book:$key"
        val title = obj.optString("title", result.title)
        val book = BookItem(
            id = bookId,
            title = title,
            author = obj.optString("author", result.author),
            sourceLabel = obj.optString("sourceName", result.sourceName),
            sourceUrl = key,
            nativeKey = key,
            nativeSourceKey = obj.optString("sourceKey"),
            sourceType = "source",
            catalogSourceId = result.sourceId,
            coverTheme = LocalBookImporter.themeForSeed(title),
            currentChapterIndex = obj.optInt("currentIndex", 1).coerceIn(1, chapters.size.coerceAtLeast(1)),
            currentChapterTitle = chapters.firstOrNull()?.title ?: "",
            totalChapters = chapters.size.coerceAtLeast(1),
            readPercent = if (chapters.isNotEmpty()) 1 else 0,
            lastActiveText = "刚刚加入书架",
            chapters = chapters,
            coverUrl = obj.optString("coverUrl").takeIf { it.isNotBlank() } ?: result.coverUrl,
            lastReadAt = System.currentTimeMillis(),
        )
        val next = mergeBookIntoShelf(book)
        books = next
        activeBookId = book.id
        withContext(Dispatchers.IO) { saveCurrentBooks() }
        savePlaybackMetaAsync()
        book
    }

    // --- AI Settings & Voice Library ---

    fun refreshAISettings() {
        scope.launch {
            runCatching {
                val obj = services.request("settings/GET", JSONObject()) as JSONObject
                aiSettings = AISettingsState(
                    source = obj.optString("source", "none"),
                    chatModel = obj.optString("chatModel", aiSettings.chatModel),
                    speechModel = obj.optString("speechModel", aiSettings.speechModel),
                )
            }
        }
    }

    fun clearAIKey() {
        scope.launch {
            runCatching {
                val obj = services.request("settings/DELETE", JSONObject()) as JSONObject
                aiSettings = AISettingsState(
                    source = obj.optString("source", "none"),
                    chatModel = obj.optString("chatModel", aiSettings.chatModel),
                    speechModel = obj.optString("speechModel", aiSettings.speechModel),
                )
                showToast("已清除 OpenRouter 密钥")
            }.onFailure { showToast(it.message ?: "清除失败") }
        }
    }

    suspend fun saveAISettings(key: String, chatModel: String, speechModel: String): Result<Unit> = runCatching {
        val body = JSONObject().put("chatModel", chatModel.trim()).put("speechModel", speechModel.trim())
        if (key.isNotBlank()) body.put("key", key.trim())
        val obj = services.request("settings/models/PUT", body) as JSONObject
        aiSettings = AISettingsState(
            source = obj.optString("source", aiSettings.source),
            chatModel = obj.optString("chatModel", chatModel),
            speechModel = obj.optString("speechModel", speechModel),
        )
        pushSynthesisConfiguration()
    }

    fun resetAIModels() {
        scope.launch {
            runCatching {
                val obj = services.request("settings/models/DELETE", JSONObject()) as JSONObject
                aiSettings = AISettingsState(
                    source = obj.optString("source", aiSettings.source),
                    chatModel = obj.optString("chatModel", aiSettings.chatModel),
                    speechModel = obj.optString("speechModel", aiSettings.speechModel),
                )
                pushSynthesisConfiguration()
                showToast("已恢复默认模型")
            }.onFailure { showToast(it.message ?: "恢复失败") }
        }
    }

    suspend fun testAIService(service: String, candidateKey: String?, model: String): Result<String> = runCatching {
        val body = JSONObject().put("service", service)
        if (!candidateKey.isNullOrBlank()) body.put("key", candidateKey.trim())
        if (service == "chat") body.put("chatModel", model.trim()) else body.put("speechModel", model.trim())
        val res = services.request("settings/test/POST", body)
        if (service == "chat") {
            val content = (res as? JSONObject)?.optString("content").orEmpty()
            "文本模型连接成功：${content.take(40)}"
        } else {
            val bytes = res as? ByteArray ?: ByteArray(0)
            if (bytes.isNotEmpty()) auditionPlayer.playPcm24kMono(bytes)
            "语音模型连接成功（已试听）"
        }
    }

    fun allAvailableVoices(speechModel: String = aiSettings.speechModel): List<VoiceAlternative> {
        return (voiceLibrary.imported + voiceCatalog.voices)
            .filter { isVoiceCompatible(it, speechModel) }
            .distinctBy { it.provider to it.id }
    }

    private fun isVoiceCompatible(voice: VoiceAlternative, model: String): Boolean = when {
        voice.provider == "openai" -> false
        model.startsWith("fish-audio/") -> voice.provider == "fish-audio"
        model.startsWith("google/") -> voice.provider == null || voice.provider == "google"
        else -> true
    }

    fun resolveVoiceForRole(role: CastCharacter): VoiceAlternative {
        val allCatalog = voiceLibrary.imported + role.alternatives + voiceCatalog.voices
        return allCatalog.firstOrNull {
            it.id == role.voiceId && (role.voiceProvider == null || it.provider == role.voiceProvider)
        } ?: allCatalog.firstOrNull { it.id == role.voiceId } ?: VoiceAlternative(
            id = role.voiceId,
            name = role.voiceName,
            styleSummary = role.voiceDesc,
            provider = role.voiceProvider,
        )
    }

    private fun voiceSpeechIdentity(role: CastCharacter, model: String = aiSettings.speechModel): String {
        val voice = resolveVoiceForRole(role)
        val speechId = if (voice.provider == "fish-audio") (voice.remoteId ?: voice.id) else voice.id
        return JSONArray(listOf(model, speechId, voice.provider.orEmpty())).toString()
    }

    fun auditionVoice(voice: VoiceAlternative, customText: String? = null) {
        auditionJob?.cancel()
        if (auditioningVoiceId == voice.id) {
            auditionPlayer.stop()
            auditioningVoiceId = null
            return
        }
        val model = aiSettings.speechModel
        if (!isVoiceCompatible(voice, model)) {
            auditionPlayer.stop()
            auditioningVoiceId = null
            showToast("当前语音模型（${model.substringBefore('/')}）与该音色不兼容，请试听兼容音色或切换模型")
            return
        }
        auditioningVoiceId = voice.id
        auditionJob = scope.launch {
            runCatching {
                val voiceParam = if (voice.provider == "fish-audio") (voice.remoteId ?: voice.id) else voice.id
                val text = customText?.takeIf { it.isNotBlank() }
                    ?: "你好，我是${voice.name}，正在为你试听朗读效果。"
                val body = JSONObject()
                    .put("input", text)
                    .put("voice", voiceParam)
                    .put("model", model)
                val pcm = services.request("speech/POST", body) as ByteArray
                auditionPlayer.playPcm24kMono(pcm)
            }.onFailure {
                if (it !is CancellationException) showToast(it.message ?: "试听失败")
            }
            auditioningVoiceId = null
        }
    }

    fun stopAudition() {
        auditionJob?.cancel()
        auditionPlayer.stop()
        auditioningVoiceId = null
    }

    fun addCustomFishVoice(name: String, remoteId: String, work: String, gender: String, style: String): Boolean {
        val cleanId = remoteId.trim().lowercase()
        if (!Regex("^[a-f0-9]{32}$").matches(cleanId)) {
            showToast("Fish Audio 模型 ID 需为 32 位十六进制字符")
            return false
        }
        val cleanName = name.trim()
        if (cleanName.isBlank()) {
            showToast("请输入音色名称")
            return false
        }
        val entry = VoiceAlternative(
            id = "fish_$cleanId",
            remoteId = cleanId,
            name = cleanName,
            work = work.trim().takeIf { it.isNotBlank() },
            gender = gender,
            styleSummary = style.trim().ifBlank { "自定义 Fish Audio 音色" },
            provider = "fish-audio",
        )
        val next = voiceLibrary.copy(
            imported = listOf(entry) + voiceLibrary.imported.filterNot { it.id == entry.id },
        )
        voiceLibrary = next
        scope.launch(Dispatchers.IO) { repo.saveVoiceLibrary(next) }
        showToast("已添加音色「$cleanName」")
        return true
    }

    fun formatVoiceImportToast(result: VoiceImportResult): String =
        if (result.skipped > 0) {
            "已导入 ${result.voices.size} 个音色，跳过 ${result.skipped} 条不兼容规则"
        } else {
            "已导入 ${result.voices.size} 个音色"
        }

    private fun mergeImportedVoices(incoming: List<VoiceAlternative>) {
        val merged = voiceLibrary.imported.toMutableList()
        val updatedByIdentity = HashMap<String, VoiceAlternative>(incoming.size)
        for (voice in incoming) {
            val idx = merged.indexOfFirst { existing ->
                existing.provider == voice.provider && existing.id == voice.id
            }
            if (idx >= 0) {
                merged[idx] = voice
            } else {
                merged.add(voice)
            }
            updatedByIdentity["${voice.provider.orEmpty()}:${voice.id}"] = voice
        }
        val refreshedBindings = voiceLibrary.globalBindings.map { binding ->
            val replacement = updatedByIdentity["${binding.voice.provider.orEmpty()}:${binding.voice.id}"]
            if (replacement != null) binding.copy(voice = replacement) else binding
        }
        val next = voiceLibrary.copy(imported = merged, globalBindings = refreshedBindings)
        voiceLibrary = next
        scope.launch(Dispatchers.IO) { repo.saveVoiceLibrary(next) }
    }

    fun importVoicesByRaw(raw: String): Result<VoiceImportResult> = runCatching {
        val googleIds = voiceCatalog.google.mapTo(HashSet()) { it.id }
        val parsed = VoiceImportParser.parse(raw, googleIds)
        val voices = parsed.voices.map(voiceCatalog::withCatalogGender)
        mergeImportedVoices(voices)
        parsed.copy(voices = voices)
    }

    suspend fun importVoicesByUrl(url: String): Result<VoiceImportResult> = runCatching {
        val raw = services.request("voices/download", JSONObject().put("url", url.trim())) as String
        importVoicesByRaw(raw).getOrThrow()
    }

    suspend fun importVoicesFromTextOrUrl(input: String): Result<VoiceImportResult> = runCatching {
        val clean = input.trim()
        require(clean.isNotBlank()) { "请输入音色链接或 JSON 内容" }
        if (clean.startsWith("http://", ignoreCase = true) || clean.startsWith("https://", ignoreCase = true)) {
            importVoicesByUrl(clean).getOrThrow()
        } else {
            importVoicesByRaw(clean).getOrThrow()
        }
    }

    fun importVoicesFromFile(onImported: () -> Unit = {}) {
        scope.launch {
            runCatching {
                val uri = pickDocument(arrayOf("application/json", "text/plain", "*/*")) ?: return@launch
                val (_, bytes) = readUriBytes(uri, 16_000_000)
                val result = importVoicesByRaw(bytes.toString(Charsets.UTF_8)).getOrThrow()
                showToast(formatVoiceImportToast(result))
                onImported()
            }.onFailure {
                if (it !is CancellationException) showToast(it.message ?: "导入音色失败")
            }
        }
    }

    fun removeImportedVoice(id: String) {
        val next = voiceLibrary.copy(imported = voiceLibrary.imported.filterNot { it.id == id })
        voiceLibrary = next
        scope.launch(Dispatchers.IO) { repo.saveVoiceLibrary(next) }
        showToast("已删除导入音色")
    }

    fun removeGlobalVoiceBinding(roleName: String, narrator: Boolean) {
        val next = voiceLibrary.copy(
            globalBindings = voiceLibrary.globalBindings.filterNot {
                it.narrator == narrator && it.roleName == roleName
            },
        )
        voiceLibrary = next
        scope.launch(Dispatchers.IO) { repo.saveVoiceLibrary(next) }
    }

    // --- Cast Studio & Background Synthesis ---

    private fun newNarrator(bookId: String, model: String, voices: List<VoiceAlternative>): CastCharacter {
        val defaultId = voiceCatalog.narratorId(model)
        val voice = voiceLibrary.globalBindings.firstOrNull { it.narrator && isVoiceCompatible(it.voice, model) }?.voice
            ?: voices.first { it.id == defaultId }
        return CastCharacter(
            id = "$bookId-narrator",
            name = "旁白",
            roleType = "narrator",
            roleLabel = "全书旁白",
            voiceId = voice.id,
            voiceProvider = voice.provider,
            voiceName = voice.name,
            voiceDesc = voice.styleSummary,
            alternatives = listOf(voice),
        )
    }

    val castAnalyses = mutableStateMapOf<String, CastAnalysisProgress>()

    fun pauseCastAnalysis(bookId: String) {
        val progress = castAnalyses[bookId] ?: return
        castAnalyses[bookId] = progress.copy(pausing = true)
    }

    fun analyzeBookCast(bookId: String, startChapter: Int, endChapter: Int, restart: Boolean = false) {
        if (bookId in castAnalyses) return
        val range = ChapterRange(startChapter, endChapter)
        castAnalyses[bookId] = CastAnalysisProgress(range)
        scope.launch {
            try {
                withModelWork { scanBookCast(bookId, range, restart) }
                val progress = castAnalyses.getValue(bookId)
                val chapters = books.first { it.id == bookId }.chapters.filter { it.index in range.start..range.end }
                val done = chapters.count { it.castIdentified }
                val status = when {
                    done == chapters.size && progress.added > 0 -> "新增 ${progress.added} 个角色"
                    done == chapters.size -> "未发现新角色"
                    progress.pausing -> "识别已暂停 · $done/${chapters.size} 章"
                    else -> "${chapters.size - done} 章未能读取"
                }
                showToast(status)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                showToast("识别中断，${e.message ?: "请继续识别"}")
            } finally {
                castAnalyses.remove(bookId)
            }
        }
    }

    private suspend fun scanBookCast(bookId: String, range: ChapterRange, restart: Boolean) {
        fun currentBook() = books.firstOrNull { it.id == bookId } ?: error("找不到书籍")
        val speechModel = aiSettings.speechModel
        val voices = allAvailableVoices(speechModel)
        require(voices.isNotEmpty()) { "没有可用音色" }
        val indices = range.start..range.end
        val book = currentBook()
        require(book.chapters.any { it.index in indices }) { "请选择有效章节" }
        updateBookItem(bookId) { current ->
            current.copy(
                lastCastRange = range,
                chapters = if (!restart) current.chapters else current.chapters.map {
                    if (it.index in indices) it.copy(castRoleIds = null, castOffset = 0) else it
                },
            )
        }

        scanCastBatches(
            chapters = currentBook().chapters.filter { it.index in indices },
            load = { chapter ->
                currentBook()
                loadChapterParagraphs(bookId, chapter.index).getOrElse {
                    if (it is CancellationException) throw it
                    emptyList()
                }
            },
            shouldPause = { castAnalyses.getValue(bookId).pausing },
        ) { batch ->
            val snapshot = currentBook()
            val request = withContext(Dispatchers.Default) { castRequest(snapshot, batch, voices) }
            if (castAnalyses.getValue(bookId).pausing) return@scanCastBatches
            val response = services.request("chat/POST", request.body) as JSONObject
            val speakers = parseSpeakers(response.optString("content"), batch)
            val current = currentBook()
            val cast = if (current.cast.any { it.roleType == "narrator" }) current.cast
                else listOf(newNarrator(bookId, speechModel, voices)) + current.cast
            val used = cast.mapTo(mutableSetOf()) { it.voiceId }
            val merged = mergeCast(cast, speakers) { speaker ->
                val bound = voiceLibrary.globalBindings.firstOrNull {
                    !it.narrator && it.roleName == speaker.name && isVoiceCompatible(it.voice, speechModel)
                }?.voice
                val preferred = request.voices.firstOrNull { it.id == speaker.voiceId }
                val voice = bound ?: preferred?.takeIf { it.id !in used }
                    ?: request.voices.firstOrNull { it.id !in used } ?: preferred ?: request.voices.first()
                used += voice.id
                CastCharacter(
                    id = "$bookId-role-${java.util.UUID.randomUUID()}",
                    name = speaker.name,
                    roleLabel = speaker.description.ifBlank { "小说人物" },
                    voiceId = voice.id,
                    voiceProvider = voice.provider,
                    voiceName = voice.name,
                    voiceDesc = voice.styleSummary,
                    alternatives = (sequenceOf(voice) + voices.asSequence())
                        .distinctBy { it.provider to it.id }.take(12).toList(),
                )
            }

            val updated = current.copy(
                cast = merged.roles,
                chapters = checkpointCast(current.chapters, batch, merged.byChapter),
            )
            books = books.map { if (it.id == bookId) updated else it }
            val progress = castAnalyses.getValue(bookId)
            castAnalyses[bookId] = progress.copy(added = progress.added + merged.roles.size - cast.size)
            withContext(Dispatchers.IO) { saveCurrentBooks() }
        }
    }

    fun swapCharacterVoice(bookId: String, characterId: String, voice: VoiceAlternative) {
        updateBookItem(bookId) { book ->
            book.copy(
                cast = book.cast.map { role ->
                    if (role.id != characterId) role else {
                        val nextAlternatives = (listOf(voice) + role.alternatives)
                            .distinctBy { "${it.provider.orEmpty()}:${it.id}" }
                            .take(12)
                        role.copy(
                            voiceId = voice.id,
                            voiceProvider = voice.provider,
                            voiceName = voice.name,
                            voiceDesc = voice.styleSummary,
                            alternatives = nextAlternatives,
                            locked = false,
                            voiceLock = null,
                        )
                    }
                },
            )
        }
        showToast("已更换声线为「${voice.name}」")
    }

    fun toggleCharacterLock(bookId: String, characterId: String) {
        updateBookItem(bookId) { book ->
            book.copy(
                cast = book.cast.map { role ->
                    if (role.id != characterId) role else {
                        val resolved = resolveVoiceForRole(role)
                        val nextLocked = !role.locked
                        val nextAlternatives = if (nextLocked) {
                            (listOf(resolved) + role.alternatives)
                                .distinctBy { "${it.provider.orEmpty()}:${it.id}" }
                                .take(12)
                        } else {
                            role.alternatives
                        }
                        role.copy(
                            voiceProvider = resolved.provider ?: role.voiceProvider,
                            alternatives = nextAlternatives,
                            locked = nextLocked,
                            voiceLock = if (nextLocked) voiceSpeechIdentity(role) else null,
                        )
                    }
                },
            )
        }
    }

    fun startChapterSynthesis(bookId: String, startChapter: Int, endChapter: Int) {
        val book = books.firstOrNull { it.id == bookId } ?: return
        val rangeStart = startChapter.coerceIn(1, book.totalChapters.coerceAtLeast(1))
        val rangeEnd = endChapter.coerceIn(rangeStart, book.totalChapters.coerceAtLeast(1))
        val ensuredCast = if (book.cast.any { it.roleType == "narrator" }) book.cast
        else listOf(newNarrator(book.id, aiSettings.speechModel, allAvailableVoices())) + book.cast

        val scopeIndices = (rangeStart..rangeEnd).toSet()
        val existingScope = book.castTaskChapters.orEmpty().toSet()
        val mergedScope = (existingScope + scopeIndices).sorted()

        updateBookItem(bookId) { current ->
            current.copy(
                cast = ensuredCast,
                generationPaused = false,
                lastCastRange = ChapterRange(rangeStart, rangeEnd),
                castTaskChapters = mergedScope,
                chapters = current.chapters.map { ch ->
                    if (ch.index in scopeIndices && ch.status != "ready") {
                        ch.copy(
                            status = "queued",
                            generationScheduled = true,
                            generationError = null,
                        )
                    } else ch
                },
            )
        }
        synthesisPaused = false
        pushSynthesisConfiguration()
        showToast("已加入配音队列（第 $rangeStart–$rangeEnd 章）")
    }

    fun toggleBookSynthesisPaused(bookId: String) {
        val current = books.firstOrNull { it.id == bookId } ?: return
        val nextPaused = !current.generationPaused
        updateBookItem(bookId) { it.copy(generationPaused = nextPaused) }
        pushSynthesisConfiguration()
        showToast(if (nextPaused) "已暂停《${current.title}》配音" else "已继续《${current.title}》配音")
    }

    fun toggleGlobalSynthesisPaused() {
        synthesisPaused = !synthesisPaused
        scope.launch {
            if (!synthesisPaused) {
                runCatching { ChapterSynthesisService.request(context, "synthesis/resume", JSONObject().put("since", synthesisRevision)) }
            }
            pushSynthesisConfiguration()
        }
        showToast(if (synthesisPaused) "已暂停全部配音任务" else "已恢复全部配音任务")
    }

    fun retrySynthesisTask(bookId: String, chapterIndex: Int) {
        updateBookItem(bookId) { book ->
            book.copy(
                generationPaused = false,
                chapters = book.chapters.map { ch ->
                    if (ch.index == chapterIndex) ch.copy(status = "queued", generationScheduled = true, generationError = null)
                    else ch
                },
            )
        }
        pushSynthesisConfiguration()
        showToast("已重新加入排队")
    }

    fun removeSynthesisTask(bookId: String, chapterIndex: Int) {
        updateBookItem(bookId) { book ->
            val remaining = book.castTaskChapters.orEmpty().filterNot { it == chapterIndex }
            book.copy(
                castTaskChapters = remaining.takeIf { it.isNotEmpty() },
                chapters = book.chapters.map { ch ->
                    if (ch.index == chapterIndex) {
                        ch.copy(
                            generationScheduled = false,
                            status = if (!ch.audioKey.isNullOrBlank()) "ready" else "queued",
                        )
                    } else ch
                },
            )
        }
        pushSynthesisConfiguration()
    }

    fun clearCompletedSynthesisTasks() {
        books = books.map { it.withoutCompletedTasks() }
        scope.launch(Dispatchers.IO) { saveCurrentBooks() }
        pushSynthesisConfiguration()
        showToast("已移除完成的任务")
    }

    private fun pushSynthesisConfiguration() {
        scope.launch {
            runCatching {
                val tasksArr = JSONArray()
                val booksObj = JSONObject()
                for (book in books) {
                    val scheduled = book.chapters.filter { it.generationScheduled && it.status != "ready" }
                    if (scheduled.isEmpty()) continue
                    booksObj.put(
                        book.id,
                        JSONObject()
                            .put("id", book.id)
                            .put("title", book.title)
                            .put("author", book.author)
                            .put("cast", JSONArray(book.cast.map(JsonCodec::encodeCastCharacter)))
                            .put("mergedSpeakers", JSONObject(book.mergedSpeakers))
                            .apply {
                                book.nativeKey?.let { put("nativeKey", it) }
                                book.nativeSourceKey?.let { put("nativeSourceKey", it) }
                            },
                    )
                    for (ch in scheduled) {
                        val taskId = "${book.id}:${ch.index}#${ch.recastRound ?: 0}"
                        tasksArr.put(
                            JSONObject()
                                .put("id", taskId)
                                .put("bookId", book.id)
                                .put("blocked", book.generationPaused)
                                .put("chapter", JsonCodec.encodeChapter(ch)),
                        )
                    }
                }
                val body = JSONObject()
                    .put("tasks", tasksArr)
                    .put("paused", synthesisPaused)
                    .put("books", booksObj)
                    .put("library", JsonCodec.encodeVoiceLibrary(voiceLibrary))
                    .put("since", synthesisRevision)
                val status = ChapterSynthesisService.request(context, "synthesis/configure", body) as? JSONObject
                if (status != null) applySynthesisStatus(status)
            }
        }
    }

    private suspend fun syncSynthesisStatus() {
        runCatching {
            val status = ChapterSynthesisService.request(
                context,
                "synthesis/status",
                JSONObject().put("since", synthesisRevision),
            ) as? JSONObject ?: return
            applySynthesisStatus(status)
        }
    }

    private fun applySynthesisStatus(status: JSONObject) {
        val rev = status.optLong("revision", synthesisRevision)
        synthesisRevision = maxOf(synthesisRevision, rev)
        val rate = status.optJSONObject("rate")
        if (rate != null) {
            rateLimitPaused = rate.optBoolean("paused", false)
            val until = rate.optLong("until", 0L)
            rateLimitCooldownSec = ((until - System.currentTimeMillis()) / 1000L).toInt().coerceAtLeast(0)
        }
        val updates = status.optJSONArray("updates") ?: return
        if (updates.length() == 0) return

        var mutatedBooks = books
        var playbackAudioUpdated = false
        for (i in 0 until updates.length()) {
            val upd = updates.optJSONObject(i) ?: continue
            val bookId = upd.optString("bookId")
            val chapterIndex = upd.optInt("chapterIndex")
            val nextStatus = upd.optString("status").takeIf { it.isNotBlank() }
            val percent = if (upd.has("percent")) upd.optInt("percent") else null
            val message = upd.optString("message").takeIf { it.isNotBlank() }
            val partial = upd.optJSONObject("partialAudio")?.let { pa ->
                JsonCodec.decodeChapter(JSONObject().put("partialAudio", pa)).partialAudio
            }
            val result = upd.optJSONObject("result")
            val castChanges = upd.optJSONArray("changes")

            mutatedBooks = mutatedBooks.map { book ->
                if (book.id != bookId) book else {
                    var nextCast = book.cast
                    if (castChanges != null) {
                        val byId = nextCast.associateBy { it.id }.toMutableMap()
                        for (cIdx in 0 until castChanges.length()) {
                            val roleObj = castChanges.optJSONObject(cIdx)?.optJSONObject("role") ?: continue
                            val decodedRole = JsonCodec.decodeCastCharacter(roleObj)
                            if (decodedRole.id.isNotBlank()) byId[decodedRole.id] = decodedRole
                        }
                        nextCast = byId.values.toList()
                    }
                    val nextChapters = book.chapters.map { ch ->
                        if (ch.index != chapterIndex) ch else {
                            val resultAudioKey = result?.optString("audioKey")?.takeIf { it.isNotBlank() } ?: ch.audioKey
                            val resultDuration = if (result != null && result.has("durationSec")) result.optDouble("durationSec", ch.durationSec) else ch.durationSec
                            val resultCues = result?.optJSONArray("cues")?.let { arr ->
                                (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(JsonCodec::decodeCue) }
                            } ?: ch.cues
                            val resultPartial = result?.optJSONObject("partialAudio")?.let { pa ->
                                JsonCodec.decodeChapter(JSONObject().put("partialAudio", pa)).partialAudio
                            } ?: partial ?: ch.partialAudio
                            val audioChanged = resultAudioKey != ch.audioKey || resultPartial != ch.partialAudio
                            if (audioChanged && book.id == playback.bookId) {
                                playbackAudioUpdated = true
                            }
                            ch.copy(
                                status = nextStatus ?: ch.status,
                                genPercent = percent ?: ch.genPercent,
                                generationError = message ?: if (nextStatus == "ready") null else ch.generationError,
                                audioKey = resultAudioKey,
                                durationSec = resultDuration,
                                cues = resultCues,
                                partialAudio = resultPartial,
                                generationScheduled = if (nextStatus == "ready" || nextStatus == "failed") false else ch.generationScheduled,
                            )
                        }
                    }
                    val readyCount = nextChapters.count { it.hasAudio }
                    book.copy(
                        cast = nextCast,
                        chapters = nextChapters,
                        audioReadyChapters = readyCount,
                        hasMultiVoice = readyCount > 0,
                    )
                }
            }
        }
        books = mutatedBooks
        val refreshedPlayingBook = playback.bookId?.let { id -> mutatedBooks.firstOrNull { it.id == id } }
        val refreshedPlayingChapter = refreshedPlayingBook?.chapters?.firstOrNull { it.index == playback.chapterIndex }
        if (refreshedPlayingChapter != null) {
            val updatedDurationMs = (refreshedPlayingChapter.playableSeconds * 1000.0).toLong().coerceAtLeast(1000L)
            if (updatedDurationMs > playback.durationMs) {
                playback = playback.copy(durationMs = updatedDurationMs)
            }
        }
        syncDesktopSubtitle(refreshedPlayingBook)
        if (playbackAudioUpdated && playback.isPlaying && refreshedPlayingBook != null) {
            pushPlaybackItemsToEngine(
                book = refreshedPlayingBook,
                chapterIndex = playback.chapterIndex,
                startPlaying = true,
                positionMs = playback.positionMs,
            )
        }
        scope.launch(Dispatchers.IO) {
            saveCurrentBooks()
            audioCacheBytes = repo.calculateAudioCacheBytes()
        }
    }

    // --- Media3 Playback ---

    fun playBookChapter(bookId: String, chapterIndex: Int? = null, openPlayer: Boolean = false) {
        val book = books.firstOrNull { it.id == bookId } ?: return
        val targetIndex = book.playableChapter(chapterIndex)?.index
        if (targetIndex == null) {
            showToast("请先合成章节音频")
            if (openPlayer) navigateTo(NavRoute.CastStudio(bookId))
            return
        }

        activeBookId = bookId
        updateBookItem(bookId) {
            it.copy(
                listeningChapterIndex = targetIndex,
                lastReadAt = System.currentTimeMillis(),
            )
        }
        configureAndPlay(book, targetIndex, startPlaying = true, positionMs = 0L)
        if (openPlayer) navigateTo(NavRoute.Player(bookId))
    }

    fun preparePlayer(bookId: String, chapterIndex: Int) {
        val book = books.find { it.id == bookId } ?: return
        configureAndPlay(book, chapterIndex, startPlaying = false, positionMs = 0L)
    }

    fun togglePlayPause() {
        val book = playingBook ?: return
        val preferred = playback.chapterIndex.takeIf { playback.bookId == book.id }
        val chapter = book.playableChapter(preferred) ?: return
        val sameSelection = preferred == chapter.index
        configureAndPlay(
            book, chapter.index, startPlaying = !sameSelection || !playback.isPlaying,
            positionMs = if (sameSelection) playback.positionMs else 0L,
        )
    }

    fun seekTo(positionMs: Long) {
        val bookId = playback.bookId ?: return
        val mediaId = "${bookId}:${playback.chapterIndex}"
        playback = playback.copy(positionMs = positionMs.coerceAtLeast(0L))
        syncDesktopSubtitle(playingBook)
        scope.launch {
            runCatching {
                val res = playbackEngine.request(
                    "playback/seek",
                    JSONObject().put("id", mediaId).put("position", positionMs.coerceAtLeast(0L)),
                )
                if (res != null) applyPlaybackStatus(res)
            }
        }
    }

    fun skipBy(deltaMs: Long) {
        val nextPos = (playback.positionMs + deltaMs).coerceIn(0L, playback.durationMs.coerceAtLeast(1L))
        seekTo(nextPos)
    }

    fun skipChapter(delta: Int) {
        val book = playingBook ?: return
        val playable = book.chapters.filter { it.hasAudio }
        val currentIdx = playable.indexOfFirst { it.index == playback.chapterIndex }
        if (currentIdx < 0) return
        val target = playable.getOrNull(currentIdx + delta) ?: return
        playBookChapter(book.id, target.index, openPlayer = false)
    }

    fun setPlaybackSpeed(speed: Float) {
        playback = playback.copy(speed = speed)
        savePlaybackMetaAsync()
        val book = playingBook ?: return
        if (playback.bookId == book.id) {
            configureAndPlay(book, playback.chapterIndex, startPlaying = playback.isPlaying, positionMs = playback.positionMs)
        }
    }

    fun setSleepTimer(timer: String) {
        playback = playback.copy(sleepTimer = timer)
        savePlaybackMetaAsync()
        val book = playingBook ?: return
        if (playback.bookId == book.id) {
            configureAndPlay(book, playback.chapterIndex, startPlaying = playback.isPlaying, positionMs = playback.positionMs)
        }
        showToast(if (timer == "关闭") "已关闭定时停止" else "定时关闭：$timer")
    }

    private fun configureAndPlay(book: BookItem, chapterIndex: Int, startPlaying: Boolean, positionMs: Long) {
        val playable = book.chapters.filter { it.hasAudio }
        if (playable.isEmpty()) return
        val chapter = playable.firstOrNull { it.index == chapterIndex } ?: playable.first()
        val sameSelection = playback.bookId == book.id && playback.chapterIndex == chapter.index
        playback = playback.copy(
            bookId = book.id,
            chapterIndex = chapter.index,
            durationMs = (chapter.playableSeconds * 1000.0).toLong().coerceAtLeast(1000L),
            isPlaying = startPlaying,
            isAudible = if (startPlaying && sameSelection) playback.isAudible else false,
            positionMs = positionMs,
        )
        syncDesktopSubtitle(book)
        savePlaybackMetaAsync()
        pushPlaybackItemsToEngine(book, chapter.index, startPlaying, positionMs)
    }

    private fun pushPlaybackItemsToEngine(book: BookItem, chapterIndex: Int, startPlaying: Boolean, positionMs: Long) {
        val playable = book.chapters.filter { it.hasAudio }
        if (playable.isEmpty()) return
        val selectedId = "${book.id}:$chapterIndex"
        scope.launch {
            runCatching {
                val itemsArr = JSONArray()
                for (ch in playable) {
                    val pcmKeys = ch.partialAudio?.segments?.map { it.pcmKey }.orEmpty()
                    itemsArr.put(
                        JSONObject()
                            .put("id", "${book.id}:${ch.index}")
                            .put("title", ch.title)
                            .put("author", book.author)
                            .put("book", book.title)
                            .apply {
                                ch.audioKey?.let { put("key", it) }
                                if (pcmKeys.isNotEmpty()) put("pcm", JSONArray(pcmKeys))
                            },
                    )
                }
                val body = JSONObject()
                    .put("id", selectedId)
                    .put("requestId", ++playbackRequestId)
                    .put("playing", startPlaying)
                    .put("position", positionMs.coerceAtLeast(0L))
                    .put("speed", playback.speed.toDouble())
                    .put("sleepTimer", playback.sleepTimer)
                    .put("items", itemsArr)
                val res = playbackEngine.request("playback/configure", body)
                if (res != null) applyPlaybackStatus(res)
            }.onFailure {
                showToast(it.message ?: "无法播放章节音频")
            }
        }
    }

    private suspend fun syncInitialPlaybackStatus() {
        runCatching {
            val res = playbackEngine.request("playback/status", JSONObject())
            if (res != null) applyPlaybackStatus(res)
        }
    }

    private suspend fun pollPlaybackEngine() {
        runCatching {
            val res = playbackEngine.request("playback/status", JSONObject())
            if (res != null) applyPlaybackStatus(res)
        }
    }

    private fun applyPlaybackStatus(res: JSONObject) {
        val mediaId = res.optString("id").takeIf { it.isNotBlank() && it != "null" }
        val positionMs = res.optLong("position", playback.positionMs).coerceAtLeast(0L)
        val audible = res.optBoolean("audible", false)
        val requested = res.optBoolean("requested", false)
        val ended = res.optBoolean("ended", false)
        val timerEnds = res.optInt("timerEnded", 0)
        val timerExpired = timerEnds > observedTimerEnds && playback.sleepTimer != "关闭"
        observedTimerEnds = timerEnds
        val error = res.optString("error").takeIf { it.isNotBlank() && it != "null" }

        var bookId = playback.bookId
        var chapterIndex = playback.chapterIndex
        if (mediaId != null && mediaId.contains(':')) {
            val lastColon = mediaId.lastIndexOf(':')
            val parsedBook = mediaId.substring(0, lastColon)
            val parsedIndex = mediaId.substring(lastColon + 1).toIntOrNull()
            if (parsedIndex != null && books.any { it.id == parsedBook }) {
                bookId = parsedBook
                chapterIndex = parsedIndex
            }
        }
        val book = bookId?.let { id -> books.firstOrNull { it.id == id } }
        val chapter = book?.chapters?.firstOrNull { it.index == chapterIndex }
        val waitingForMore = requested && ended && !audible && activeSynthesisCount > 0 &&
            book?.chapters?.any {
                it.index >= chapterIndex && it.generationScheduled && (it.status == "generating" || it.status == "queued")
            } == true
        val playing = audible || (requested && !ended) || waitingForMore
        val durationMs = ((chapter?.playableSeconds ?: 0.0) * 1000.0).toLong().coerceAtLeast(1000L)

        val posSec = positionMs / 1000.0
        val cues = chapter?.cues ?: chapter?.partialAudio?.segments?.map {
            io.legado.app.inkaura.model.DialogueCue(it.startSec, it.endSec, it.characterId, it.voiceName, it.text)
        }.orEmpty()
        val activeCue = cues.firstOrNull { posSec >= it.startSec && posSec <= it.endSec }
            ?: cues.lastOrNull { it.startSec <= posSec }
        val speakerName = activeCue?.let { cue ->
            cue.voiceName ?: book?.cast?.firstOrNull { it.id == cue.characterId }?.name
        }

        playback = playback.copy(
            bookId = bookId,
            chapterIndex = chapterIndex,
            positionMs = positionMs.coerceAtMost(durationMs),
            durationMs = durationMs,
            isPlaying = playing,
            isAudible = audible,
            activeCueText = activeCue?.text,
            activeSpeakerName = speakerName,
            sleepTimer = if (timerExpired) "关闭" else playback.sleepTimer,
            errorMessage = error,
        )
        if (timerExpired) savePlaybackMetaAsync()
        syncDesktopSubtitle(book)
    }

    // --- Desktop Floating Subtitles ---

    fun canDrawFloatingSubtitles(): Boolean = DesktopSubtitleManager.canDrawOverlays(context)

    fun setFloatingSubtitlesEnabled(enable: Boolean) {
        updatePreferences { it.copy(floatingSubtitles = enable) }
        pushDesktopSubtitleStyle()
        DesktopSubtitleManager.setEnabled(context, enable)
        syncDesktopSubtitle()
        showToast(if (enable) "已开启悬浮字幕，切到后台自动显示" else "已关闭桌面悬浮字幕")
    }

    fun updateFloatingSubtitleFont(sp: Float) {
        val clamped = sp.coerceIn(14f, 26f)
        updatePreferences { it.copy(floatingSubtitleFontSp = clamped) }
        pushDesktopSubtitleStyle(preferences)
    }

    fun updateFloatingSubtitleLines(lines: Int) {
        val clamped = lines.coerceIn(1, 3)
        updatePreferences { it.copy(floatingSubtitleLines = clamped) }
        pushDesktopSubtitleStyle(preferences)
    }

    fun updateFloatingSubtitleOpacity(opacity: Float) {
        val clamped = opacity.coerceIn(0.45f, 0.95f)
        updatePreferences { it.copy(floatingSubtitleOpacity = clamped) }
        pushDesktopSubtitleStyle(preferences)
    }

    fun updateFloatingSubtitleShowSpeaker(show: Boolean) {
        updatePreferences { it.copy(floatingSubtitleShowSpeaker = show) }
        pushDesktopSubtitleStyle(preferences)
    }

    fun updateFloatingSubtitleLocked(locked: Boolean) {
        updatePreferences { it.copy(floatingSubtitleLocked = locked) }
        pushDesktopSubtitleStyle(preferences)
    }

    fun resetFloatingSubtitlePosition() {
        DesktopSubtitleManager.resetPosition(context)
        showToast("已重置悬浮字幕位置")
    }

    private fun pushDesktopSubtitleStyle(p: AppPreferences = preferences) {
        DesktopSubtitleManager.updateStyle(context, SubtitleStyleConfig(p))
    }

    fun requestFloatingSubtitlePermission() {
        pendingEnableFloatingSubtitles = true
        openOverlayPermission()
    }

    fun onAppForegrounded() {
        scope.launch { syncInitialPlaybackStatus() }
        if (pendingEnableFloatingSubtitles) {
            pendingEnableFloatingSubtitles = false
            if (canDrawFloatingSubtitles()) {
                setFloatingSubtitlesEnabled(true)
            }
        }
    }

    private fun buildSubtitleTracks(book: BookItem): Map<String, SubtitleTrack> =
        book.chapters.associate { ch ->
            val mediaId = "${book.id}:${ch.index}"
            val rawCues = ch.cues?.filter { it.text.isNotBlank() }.takeIf { !it.isNullOrEmpty() }
                ?: ch.partialAudio?.segments
                    ?.filter { it.text.isNotBlank() }
                    ?.map {
                        io.legado.app.inkaura.model.DialogueCue(
                            startSec = it.startSec,
                            endSec = it.endSec,
                            characterId = it.characterId,
                            voiceName = it.voiceName,
                            text = it.text,
                        )
                    }
                    .orEmpty()
            val mappedCues = if (rawCues.isNotEmpty()) {
                rawCues.map { cue ->
                    val role = book.cast.firstOrNull { it.id == cue.characterId }
                    val rawName = role?.name ?: cue.voiceName
                    val speaker = rawName?.takeIf {
                        it.isNotBlank() && it != "旁白" && role?.roleType != "narrator"
                    }
                    SubtitleCue(
                        startSec = cue.startSec.coerceAtLeast(0.0),
                        endSec = cue.endSec.coerceAtLeast(cue.startSec + 0.1),
                        speakerName = speaker,
                        text = cue.text.trim(),
                    )
                }
            } else {
                val paragraphs = ch.paragraphs?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
                val totalDurSec = ch.playableSeconds.takeIf { it > 0.0 } ?: ch.durationSec.takeIf { it > 0.0 } ?: 1.0
                if (paragraphs.isEmpty()) {
                    emptyList()
                } else {
                    val totalChars = paragraphs.sumOf { it.length.coerceAtLeast(1) }.toDouble()
                    var cursor = 0.0
                    paragraphs.mapIndexed { idx, para ->
                        val weight = para.length.coerceAtLeast(1) / totalChars
                        val start = cursor
                        val end = if (idx == paragraphs.lastIndex) totalDurSec else cursor + totalDurSec * weight
                        cursor = end
                        SubtitleCue(start, end, null, para)
                    }
                }
            }
            mediaId to SubtitleTrack(
                mediaId = mediaId,
                bookTitle = book.title,
                chapterTitle = ch.title,
                cues = mappedCues,
            )
        }

    private fun syncDesktopSubtitle(book: BookItem? = playingBook) {
        book?.let { DesktopSubtitleManager.updateTracks(context, buildSubtitleTracks(it)) }
        val mediaId = playback.bookId?.let { "$it:${playback.chapterIndex}" }
        DesktopSubtitleManager.updatePlaybackSnapshot(
            context = context,
            mediaId = mediaId,
            positionMs = playback.positionMs,
            durationMs = playback.durationMs,
            isPlaying = playback.isAudible,
            speed = playback.speed,
        )
    }

    // --- Backup & Cache Management ---

    fun exportLibraryBackup() {
        scope.launch {
            runCatching {
                val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.getDefault()).format(Date())
                val uri = createDocument("legado-backup-$stamp.json", "application/json") ?: return@launch
                val json = withContext(Dispatchers.IO) {
                    repo.exportBackupJson(
                        books = books,
                        bookmarks = bookmarks,
                        highlights = highlights,
                        readerSettings = readerSettings,
                        preferences = preferences,
                        readingPositions = readingPositions,
                        speed = playback.speed,
                        voiceLibrary = voiceLibrary,
                    )
                }
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri, "w")?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("无法写入备份文件")
                }
                showToast("已导出书架备份")
            }.onFailure {
                if (it !is CancellationException) showToast(it.message ?: "导出备份失败")
            }
        }
    }

    fun importLibraryBackup() {
        scope.launch {
            runCatching {
                val uri = pickDocument(arrayOf("application/json", "*/*")) ?: return@launch
                val (_, bytes) = readUriBytes(uri, 36_000_000)
                val parsed = withContext(Dispatchers.IO) { repo.parseBackupJson(bytes.toString(Charsets.UTF_8)) }

                val existingIds = books.map { it.id }.toSet()
                val nextBooks = books + parsed.books.filterNot { it.id in existingIds }
                val bmIds = bookmarks.map { it.id }.toSet()
                val nextBookmarks = bookmarks + parsed.bookmarks.filterNot { it.id in bmIds }
                val hlIds = highlights.map { it.id }.toSet()
                val nextHighlights = highlights + parsed.highlights.filterNot { it.id in hlIds }
                val nextPositions = readingPositions.toMutableMap().apply { putAll(parsed.readingPositions) }

                books = nextBooks
                bookmarks = nextBookmarks
                highlights = nextHighlights
                readingPositions = nextPositions
                parsed.readerSettings?.let { readerSettings = it }
                parsed.voiceLibrary?.let { voiceLibrary = it }
                parsed.speed?.let { playback = playback.copy(speed = it) }

                withContext(Dispatchers.IO) {
                    saveCurrentBooks()
                    repo.saveBookmarks(nextBookmarks)
                    repo.saveHighlights(nextHighlights)
                    repo.saveReadingPositions(nextPositions)
                    parsed.readerSettings?.let(repo::saveReaderSettings)
                    parsed.voiceLibrary?.let(repo::saveVoiceLibrary)
                }
                showToast("已导入 ${parsed.books.size} 本书及阅读记录")
            }.onFailure {
                if (it !is CancellationException) showToast(it.message ?: "导入备份失败")
            }
        }
    }

    fun clearAudioCache() {
        scope.launch {
            runCatching {
                ChapterSynthesisService.request(context, "synthesis/clear", JSONObject())
                playbackEngine.request("playback/clear", JSONObject())
                withContext(Dispatchers.IO) { audioFiles.clear() }
                books = books.map { book ->
                    book.copy(
                        audioReadyChapters = 0,
                        hasMultiVoice = false,
                        castTaskChapters = null,
                        lastCastRange = null,
                        chapters = book.chapters.map { ch ->
                            ch.copy(
                                status = "queued",
                                genPercent = null,
                                generationScheduled = false,
                                audioKey = null,
                                partialAudio = null,
                                cues = null,
                            )
                        },
                    )
                }
                playback = playback.copy(bookId = null, isPlaying = false, positionMs = 0L)
                withContext(Dispatchers.IO) {
                    saveCurrentBooks()
                    audioCacheBytes = repo.calculateAudioCacheBytes()
                }
                savePlaybackMetaAsync()
                showToast("已清理音频缓存与合成队列")
            }.onFailure { showToast(it.message ?: "清理失败") }
        }
    }

    // --- Helpers ---

    private fun mergeBookIntoShelf(book: BookItem): List<BookItem> {
        val existing = books.indexOfFirst { it.id == book.id }
        return if (existing >= 0) {
            books.toMutableList().apply { set(existing, book) }
        } else {
            listOf(book) + books
        }
    }

    // Chapter downloads, synthesis and analysis share a single AtomicFile. Read the latest
    // snapshot inside the lock so an older queued write cannot roll back a checkpoint.
    private fun saveCurrentBooks() = synchronized(repo) { repo.saveBooks(books) }

    private fun updateBookItem(bookId: String, transform: (BookItem) -> BookItem): BookItem? {
        var result: BookItem? = null
        val next = books.map { b ->
            if (b.id == bookId) transform(b).also { result = it } else b
        }
        if (result != null) {
            books = next
            scope.launch(Dispatchers.IO) { saveCurrentBooks() }
        }
        return result
    }

    private fun savePlaybackMetaAsync() {
        val meta = AppRepository.PlaybackMeta(
            bookId = playback.bookId,
            speed = playback.speed,
            sleepTimer = playback.sleepTimer,
            activeBookId = activeBookId,
        )
        scope.launch(Dispatchers.IO) { repo.savePlaybackMeta(meta) }
    }

    private suspend fun <T> withModelWork(block: suspend () -> T): T {
        val id = ++modelWorkCounter
        if (id == 1) ModelWorkService.keepRunning(context)
        return try {
            block()
        } finally {
            modelWorkCounter = (modelWorkCounter - 1).coerceAtLeast(0)
            if (modelWorkCounter == 0) ModelWorkService.stopKeeping(context)
        }
    }

    private suspend fun readUriBytes(uri: Uri, limit: Int): Pair<String, ByteArray> = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val fallbackName = uri.lastPathSegment
            ?.substringAfterLast('/')
            ?.takeIf { it.isNotBlank() }
            ?: "导入文件"
        val name = runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull() ?: fallbackName
        val bytes = requireNotNull(resolver.openInputStream(uri)) { "无法读取所选文件" }.use { stream ->
            val output = ByteArrayOutputStream()
            val buf = ByteArray(8192)
            while (true) {
                val read = stream.read(buf)
                if (read == -1) break
                require(output.size() + read <= limit) { "文件大小超出上限" }
                output.write(buf, 0, read)
            }
            output.toByteArray()
        }
        name to bytes
    }

    private fun computeReadPercent(chapterIndex: Int, totalChapters: Int): Int {
        if (totalChapters <= 0) return 0
        return ((chapterIndex.toFloat() / totalChapters.toFloat()) * 100f).toInt().coerceIn(1, 100)
    }

    private fun nowTimeLabel(): String = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date())

    fun close() {
        auditionPlayer.stop()
    }
}

internal data class SharedPassage(val bookId: String, val chapter: Int, val item: Int)

// A share may contain a selected passage alongside a book link or file.
// Only jump when the excerpt identifies a single paragraph.
internal fun findSharedPassage(books: List<BookItem>, text: String): SharedPassage? {
    val excerpt = text.lineSequence().map { it.trim() }
        .filter { it.length >= 12 && !it.contains("://") }
        .maxByOrNull { it.length } ?: return null
    var match: SharedPassage? = null
    for (book in books) {
        for (chapter in book.chapters) {
            chapter.paragraphs?.forEachIndexed { index, paragraph ->
                if (excerpt in paragraph) {
                    if (match != null) return null
                    match = SharedPassage(book.id, chapter.index, index + 1)
                }
            }
        }
    }
    return match
}

internal fun BookItem.withoutCompletedTasks(): BookItem {
    val tracked = castTaskChapters.orEmpty().toSet()
    val completed = chapters.filter { it.status == "ready" && (it.generationScheduled || it.index in tracked) }
        .mapTo(mutableSetOf()) { it.index }
    if (completed.isEmpty()) return this
    return copy(
        castTaskChapters = castTaskChapters?.filterNot { it in completed }?.ifEmpty { null },
        chapters = chapters.map {
            if (it.index in completed && it.generationScheduled) it.copy(generationScheduled = false) else it
        },
    )
}
