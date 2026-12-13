// SPDX-License-Identifier: GPL-3.0-only
package io.legado.app.inkaura

import android.content.Context
import android.net.Uri
import android.text.Html
import androidx.room.withTransaction
import com.google.gson.JsonParser
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import io.legado.app.data.entities.BookSource
import io.legado.app.data.entities.SearchBook
import io.legado.app.help.book.BookHelp
import io.legado.app.help.http.okHttpClient
import io.legado.app.model.webBook.WebBook
import io.legado.app.utils.GSON
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.InputStream

internal const val pixivRulesUrl = "https://raw.githubusercontent.com/DowneyRem/PixivSource/main/pixiv.json"
internal const val pixivSourceKey = "https://www.pixiv.net/novel"
private const val pixivRepo = "https://github.com/DowneyRem/PixivSource"
private const val importLimit = 16_000_000

internal fun BookSource.isPixivSource() =
    bookSourceUrl == pixivSourceKey && bookSourceComment?.contains(pixivRepo) == true

internal data class ImportResult(val sources: List<BookSource>, val skipped: Int)

internal data class ReadingChapter(
    val book: Book,
    val catalog: List<BookChapter>,
    val position: Int,
    val paragraphs: List<String>,
) {
    val chapter get() = catalog[position]
}

internal class SourceLibrary(private val context: Context) {
    private val settings = context.getSharedPreferences("inkaura_reader", Context.MODE_PRIVATE)
    private val seedLock = Mutex()
    private var checkedPixiv = false
    private val pixivJson by lazy { context.assets.open("pixiv.json").bufferedReader().use { it.readText() } }
    val bundledPixiv: BookSource by lazy { GSON.fromJson(pixivJson, BookSource::class.java) }

    suspend fun importText(text: String): ImportResult = withContext(Dispatchers.IO) {
        require(text.length <= importLimit) { "书源文件超过 16 MB" }
        val json = JsonParser.parseString(text.removePrefix("\uFEFF"))
        val entries = if (json.isJsonArray) json.asJsonArray.toList() else listOf(json)
        val supported = entries.mapNotNull { item ->
            if (!item.isJsonObject) return@mapNotNull null
            runCatching {
                GSON.fromJson(item, BookSource::class.java)
                    ?.takeIf { it.bookSourceType == 0 && it.bookSourceName.isNotBlank() && it.bookSourceUrl.isNotBlank() }
            }.getOrNull()
        }.distinctBy { it.bookSourceUrl }.map { if (it.isPixivSource()) bundledPixiv.copy() else it }
        require(supported.isNotEmpty()) { "没有可导入的 Legado 小说书源" }
        appDb.withTransaction {
            supported.forEach { source ->
                val current = appDb.bookSourceDao.getBookSource(source.bookSourceUrl)
                if (current == null) {
                    appDb.bookSourceDao.insert(source)
                } else {
                    source.enabled = current.enabled
                    source.customOrder = current.customOrder
                    appDb.bookSourceDao.update(source)
                }
            }
        }
        ImportResult(supported, entries.size - supported.size)
    }

    suspend fun loadSource(address: String): Pair<String, String> {
        val url = address.trim().substringBefore('?').removeSuffix("/")
        if (url in listOf(pixivRepo, pixivRulesUrl, "$pixivRepo/blob/main/pixiv.json")) {
            return pixivRulesUrl to pixivJson
        }
        return fetchUrlText(
            address = address,
            allowHttp = false,
            invalidUrlMsg = "请输入书源的 HTTPS 地址",
            httpErrorPrefix = "书源下载失败",
            sizeErrorMsg = "书源文件超过 16 MB",
        )
    }

    suspend fun loadVoicePackUrl(address: String): Pair<String, String> = fetchUrlText(
        address = address,
        allowHttp = true,
        invalidUrlMsg = "请输入有效的音色包链接（http / https）",
        httpErrorPrefix = "音色包下载失败",
        sizeErrorMsg = "音色包超过 16 MB",
    )

    private suspend fun fetchUrlText(
        address: String,
        allowHttp: Boolean,
        invalidUrlMsg: String,
        httpErrorPrefix: String,
        sizeErrorMsg: String,
    ): Pair<String, String> = withContext(Dispatchers.IO) {
        val sourceUrl = address.trim()
        val uri = Uri.parse(sourceUrl)
        val validScheme = uri.scheme == "https" || (allowHttp && uri.scheme == "http")
        require(validScheme && !uri.host.isNullOrBlank() && uri.userInfo == null) { invalidUrlMsg }
        val url = if (uri.host == "github.com") {
            val parts = uri.pathSegments
            if (parts == listOf("DowneyRem", "PixivSource")) pixivRulesUrl
            else if (parts.size >= 5 && parts[2] in setOf("blob", "raw") && parts.last().endsWith(".json")) {
                "https://raw.githubusercontent.com/" + (parts.take(2) + parts.drop(3)).joinToString("/") { Uri.encode(it) }
            } else sourceUrl
        } else sourceUrl
        val request = Request.Builder().url(url).build()
        val text = okHttpClient.newCall(request).awaitResponse().use { response ->
            check(response.isSuccessful) { "$httpErrorPrefix（HTTP ${response.code}）" }
            require(response.body.contentLength() <= importLimit) { sizeErrorMsg }
            response.body.byteStream().use { readSource(it, sizeErrorMsg) }
        }
        url to text
    }

    suspend fun seedPixiv() = seedLock.withLock {
        if (checkedPixiv) return@withLock
        val firstInstall = !settings.getBoolean("pixiv_seeded", false)
        appDb.withTransaction {
            val dao = appDb.bookSourceDao
            val current = dao.getBookSource(pixivSourceKey)
            if (current == null) {
                if (firstInstall) dao.insert(bundledPixiv.copy())
            } else if (current.isPixivSource()) {
                val next = bundledPixiv.copy(enabled = current.enabled, customOrder = current.customOrder)
                if (!current.equal(next)) dao.update(next)
            }
        }
        settings.edit().putBoolean("pixiv_seeded", true).apply()
        checkedPixiv = true
    }

    fun allSources(): List<BookSource> = appDb.bookSourceDao.search("").filter { it.bookSourceType == 0 }

    suspend fun getSource(key: String): BookSource? = withContext(Dispatchers.IO) {
        appDb.bookSourceDao.getBookSource(key)
    }

    suspend fun toggle(key: String, enabled: Boolean) = withContext(Dispatchers.IO) {
        appDb.bookSourceDao.getBookSource(key)?.let { source ->
            source.enabled = enabled
            appDb.bookSourceDao.update(source)
        }
    }

    suspend fun remove(key: String) = withContext(Dispatchers.IO) {
        appDb.bookSourceDao.getBookSource(key)?.let { appDb.bookSourceDao.delete(it) }
    }

    suspend fun search(key: String, selectedSource: String, page: Int): List<SearchBook> = withContext(Dispatchers.IO) {
        val source = requireNotNull(getSource(selectedSource)?.takeIf { it.enabled }) { "请先启用此书源" }
        WebBook.searchBookAwait(source, key, page)
    }

    suspend fun add(result: SearchBook, chapterPosition: Int? = null): ReadingChapter = withContext(Dispatchers.IO) {
        val existing = appDb.bookDao.getBook(result.bookUrl)
        if (existing != null) return@withContext openBook(existing, chapterPosition)
        val source = requireNotNull(appDb.bookSourceDao.getBookSource(result.origin)) { "书源已移除" }
        val book = WebBook.getBookInfoAwait(source, result.toBook())
        val catalog = if (source.getTocRule().chapterList.isNullOrBlank()) {
            listOf(BookChapter(url = book.bookUrl, bookUrl = book.bookUrl, baseUrl = book.bookUrl, title = book.name))
        } else {
            WebBook.getChapterListAwait(source, book, runPerJs = true, isFromBookInfo = true)
                .getOrThrow().filterNot { it.isVolume }
        }
        require(catalog.isNotEmpty()) { "书源没有返回可读章节" }
        book.totalChapterNum = catalog.size
        appDb.withTransaction {
            appDb.bookDao.insert(book)
            appDb.bookChapterDao.insert(*catalog.map { it.copy(bookUrl = book.bookUrl) }.toTypedArray())
        }
        openBook(book, chapterPosition)
    }

    suspend fun refreshCatalog(book: Book): Pair<List<BookChapter>, List<BookChapter>> = withContext(Dispatchers.IO) {
        val key = book.bookUrl
        val source = requireNotNull(getSource(book.origin)?.takeIf { it.enabled }) { "请先启用此书源" }
        val previous = appDb.bookChapterDao.getChapterList(key).filterNot { it.isVolume }
        if (source.getTocRule().chapterList.isNullOrBlank()) return@withContext previous to previous
        val needDetails = book.tocUrl.isBlank()
        val updated = if (needDetails) WebBook.getBookInfoAwait(source, book.copy()) else book.copy()
        val catalog = WebBook.getChapterListAwait(source, updated, runPerJs = true, isFromBookInfo = needDetails)
            .getOrThrow().filterNot { it.isVolume }
        require(catalog.isNotEmpty()) { "书源没有返回可读章节" }
        appDb.withTransaction {
            requireNotNull(appDb.bookDao.getBook(key)) { "书籍已移除" }
            val oldChapter = previous.find { it.index == book.durChapterIndex }
            val current = catalog.find { it.url == oldChapter?.url } ?: catalog.first()
            appDb.bookDao.update(updated.copy(
                bookUrl = key, totalChapterNum = catalog.size,
                durChapterIndex = current.index, durChapterTitle = current.title,
                durChapterPos = if (current.url == oldChapter?.url) book.durChapterPos else 0,
            ))
            appDb.bookChapterDao.delByBook(key)
            appDb.bookChapterDao.insert(*catalog.map { it.copy(bookUrl = key) }.toTypedArray())
        }
        previous to catalog
    }

    suspend fun openBook(
        book: Book, selectedChapter: Int? = null, chapterKey: String? = null, chapterTitle: String? = null,
    ): ReadingChapter = withContext(Dispatchers.IO) {
        val catalog = appDb.bookChapterDao.getChapterList(book.bookUrl).filterNot { it.isVolume }
        require(catalog.isNotEmpty()) { "书架里没有这本书的目录" }
        val position = when {
            chapterKey != null -> catalog.indexOfFirst { it.url == chapterKey }
            selectedChapter != null -> {
                if (chapterTitle == null || catalog.getOrNull(selectedChapter)?.title == chapterTitle) selectedChapter
                else catalog.withIndex().filter { it.value.title == chapterTitle }.singleOrNull()?.index ?: -1
            }
            else -> catalog.indexOfFirst { it.index == book.durChapterIndex }.coerceAtLeast(0)
        }
        val chapter = catalog.getOrNull(position) ?: throw IllegalArgumentException("找不到这个章节")
        val contents = BookHelp.getContent(book, chapter) ?: run {
            val source = requireNotNull(appDb.bookSourceDao.getBookSource(book.origin)) { "该书源已移除，此章未缓存" }
            WebBook.getContentAwait(source, book, chapter, catalog.getOrNull(position + 1)?.url, needSave = true)
        }
        val paragraphs = contents.lineSequence().map { line ->
            if (line.contains('<')) Html.fromHtml(line, 0).toString().replace("\uFFFC", "") else line
        }.flatMap { it.lineSequence() }.map { it.trim() }.filter { it.isNotEmpty() }.toList()
        require(paragraphs.isNotEmpty()) { "这章没有可读正文" }
        ReadingChapter(book, catalog, position, paragraphs)
    }

    fun removeBook(book: Book) {
        appDb.bookDao.delete(book)
        BookHelp.clearCache(book)
    }

    private fun readSource(stream: InputStream, sizeErrorMsg: String = "书源文件超过 16 MB"): String {
        val buffer = ByteArray(8192)
        val data = java.io.ByteArrayOutputStream()
        while (true) {
            val length = stream.read(buffer)
            if (length == -1) break
            require(data.size() + length <= importLimit) { sizeErrorMsg }
            data.write(buffer, 0, length)
        }
        return data.toString(Charsets.UTF_8.name())
    }
}
