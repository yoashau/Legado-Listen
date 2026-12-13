// SPDX-License-Identifier: GPL-3.0-only
package io.legado.app.inkaura

import android.content.Context
import android.util.LruCache
import com.script.rhino.runScriptWithContext
import io.legado.app.data.appDb
import io.legado.app.data.entities.BookChapter
import io.legado.app.data.entities.BookSource
import io.legado.app.data.entities.SearchBook
import io.legado.app.exception.NoStackTraceException
import io.legado.app.help.CacheManager
import io.legado.app.inkaura.data.VoiceCatalog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private const val pixivBackupKey = "https://www.pixiv.net"

internal class ReaderServiceException(
    message: String, val code: String? = null, val retryAfter: String? = null,
    val rateLimitReset: String? = null, val limitSource: String? = null,
) : Exception(message)

internal class InkAuraServices(context: Context, private val openLogin: suspend (String) -> Unit) {
    private val library = SourceLibrary(context)
    val voiceCatalog = VoiceCatalog(context)
    private val router = OpenRouterService(context, voiceCatalog)
    private val searchResults = LruCache<String, SearchBook>(240)

    suspend fun request(route: String, body: JSONObject): Any? = withContext(Dispatchers.IO) {
        when (route) {
            "voices/download" -> library.loadVoicePackUrl(body.getString("url")).second
            "sources/list" -> {
                library.seedPixiv()
                JSONArray(library.allSources().filterNot { it.bookSourceUrl == pixivBackupKey }.map { describeSource(it) })
            }
            "sources/import" -> {
                val (url, raw) = if (body.has("url")) library.loadSource(body.getString("url"))
                else null to body.getString("raw")
                val imported = library.importText(raw)
                val hasPixiv = imported.sources.any { it.bookSourceUrl == pixivSourceKey }
                val sources = imported.sources.filterNot { hasPixiv && it.bookSourceUrl == pixivBackupKey }
                JSONObject().put("sources", JSONArray(sources.map { describeSource(it, url) })).put("skipped", imported.skipped)
            }
            "sources/toggle" -> library.toggle(body.getString("key"), body.getBoolean("enabled"))
            "sources/remove" -> {
                val key = body.getString("key")
                library.remove(key)
                if (key == pixivSourceKey) library.remove(pixivBackupKey)
                Unit
            }
            "sources/search" -> search(body)
            "sources/book" -> addBook(body)
            "sources/catalog" -> {
                val key = body.getString("key")
                val saved = appDb.bookDao.getBook(key)
                val (previous, catalog) = if (saved != null) library.refreshCatalog(saved) else {
                    val source = body.optString("sourceKey")
                    require(source.isNotBlank()) { "找不到此书，请从书源重新导入" }
                    val restored = library.add(SearchBook(bookUrl = key, origin = source, name = body.optString("title"),
                        author = body.optString("author")))
                    emptyList<BookChapter>() to restored.catalog
                }
                JSONObject().put("previous", describeCatalog(previous)).put("chapters", describeCatalog(catalog))
                    .put("coverUrl", saved?.getDisplayCover().orEmpty())
            }
            "sources/chapter" -> {
                val key = body.getString("key")
                val index = body.getInt("index") - 1
                val saved = appDb.bookDao.getBook(key)
                val chapterKey = body.optString("chapterKey").takeIf { body.has("chapterKey") }
                val chapterTitle = body.optString("chapterTitle").takeIf { body.has("chapterTitle") }
                val chapter = if (saved != null) library.openBook(saved, index, chapterKey, chapterTitle) else {
                    val source = body.optString("sourceKey")
                    require(source.isNotBlank()) { "找不到此书，请从书源重新导入" }
                    val restored = library.add(SearchBook(bookUrl = key, origin = source, name = body.optString("title"),
                        author = body.optString("author")))
                    library.openBook(restored.book, index, chapterKey, chapterTitle)
                }
                JSONArray(chapter.paragraphs)
            }
            "sources/remove-book" -> appDb.bookDao.getBook(body.getString("key"))?.let(library::removeBook)
            "sources/account" -> accountStatus(body.optString("key", pixivSourceKey))
            "sources/login" -> {
                val key = body.optString("key", pixivSourceKey)
                if (key == pixivSourceKey) library.seedPixiv()
                val source = requireNotNull(library.getSource(key)) { "请先导入书源" }
                val url = source.loginUrl.orEmpty().trim()
                require(url.isNotBlank()) { "此书源无需登录" }
                if (source.isPixivSource()) {
                    loginPixiv()
                } else if (url.startsWith("http://") || url.startsWith("https://")) {
                    withContext(Dispatchers.Main) { openLogin(key) }
                } else {
                    runScriptWithContext { source.login() }
                }
                accountStatus(key)
            }
            "sources/logout" -> {
                val key = body.getString("key")
                val source = requireNotNull(library.getSource(key)) { "找不到该书源" }
                if (key == pixivSourceKey) {
                    runScriptWithContext {
                        source.evalJS(source.getLoginJs().orEmpty() + "\nremoveCookie();")
                    }
                } else {
                    source.removeLoginHeader()
                    source.removeLoginInfo()
                }
                accountStatus(key)
            }
            else -> router.request(route, body)
        }.let { if (it == Unit) null else it }
    }

    private suspend fun loginPixiv() {
        val confirmed = try {
            runScriptWithContext { library.bundledPixiv.evalJS("loginPixiv()") }
        } catch (error: Exception) {
            // Sigma signals Back with an empty verification result wrapped by Rhino.
            val cancelled = generateSequence<Throwable>(error) { it.cause }.any {
                it is NoStackTraceException && it.message == "验证结果为空"
            }
            if (cancelled) throw ReaderServiceException("已取消 Pixiv 登录")
            throw error
        }
        if (confirmed != true) {
            throw ReaderServiceException("未确认 Pixiv 登录，请等主页加载完成后再点右上角的勾")
        }
    }

    private fun describeSource(source: BookSource, importUrl: String? = null): JSONObject {
        val key = source.bookSourceUrl
        val pixiv = key == pixivSourceKey
        return JSONObject()
            .put("id", if (pixiv) "pixiv-novels" else "legado:$key")
            .put("name", source.bookSourceName.removePrefix("🅿️").trim())
            .put("enabled", source.enabled).put("books", JSONArray())
            .put("nativeKey", key).put("hasLogin", !source.loginUrl.isNullOrBlank())
            .put("paginated", source.searchUrl?.let { it.contains("page") || it.contains("@js:") } ?: false)
            .apply {
                if (pixiv) put("provider", "pixiv")
                (importUrl ?: pixivRulesUrl.takeIf { pixiv })?.let { put("url", it) }
            }
    }

    private suspend fun accountStatus(key: String): String {
        if (key != pixivSourceKey || CacheManager.get("pixivCsrfToken").isNullOrBlank()) return "signed-out"
        val source = library.getSource(key) ?: return "signed-out"
        // Never run a user-imported script as a side effect of refreshing the account badge.
        if (!source.isPixivSource()) return "signed-in"
        val signedIn = runScriptWithContext { library.bundledPixiv.evalJS("isLogin()") }
        return if (signedIn == true) "signed-in" else "signed-out"
    }

    private suspend fun search(body: JSONObject): JSONArray {
        val key = body.getString("key")
        val query = body.getString("query").take(320)
        if (key == pixivSourceKey) {
            if (query.isBlank()) return JSONArray()
            library.seedPixiv()
            if (accountStatus(key) == "signed-out") {
                throw ReaderServiceException("Pixiv 需要登录", "pixiv-login-required")
            }
        }
        val page = body.optInt("page", 1).coerceAtLeast(1)
        val result = runCatching { library.search(query, key, page) }
        result.exceptionOrNull()?.let { if (it is CancellationException) throw it }
        if (key == pixivSourceKey && result.getOrNull().isNullOrEmpty() && accountStatus(key) == "signed-out") {
            throw ReaderServiceException("Pixiv 需要登录", "pixiv-login-required")
        }
        val found = result.getOrThrow()
        return JSONArray(found.take(60).map { book ->
            val token = key + "\n" + book.bookUrl
            searchResults.put(token, book)
            JSONObject().put("title", book.name).put("author", book.author).put("url", book.bookUrl)
                .put("nativeToken", token).put("format", if (key == pixivSourceKey) "pixiv" else "legado")
                .put("coverUrl", book.coverUrl.orEmpty())
        })
    }

    private suspend fun addBook(body: JSONObject): JSONObject {
        val token = body.getString("token")
        val result = searchResults.get(token) ?: token.split("\n", limit = 2).let { parts ->
            require(parts.size == 2) { "请重新搜索此书" }
            SearchBook(
                bookUrl = parts[1],
                origin = parts[0],
                name = body.optString("title"),
                author = body.optString("author"),
                coverUrl = body.optString("coverUrl").takeIf { it.isNotBlank() },
            )
        }
        return describeBook(library.add(result))
    }

    private fun describeBook(chapter: ReadingChapter): JSONObject {
        val book = chapter.book
        return JSONObject().put("key", book.bookUrl).put("title", book.name).put("author", book.author)
            .put("sourceKey", book.origin)
            .put("sourceName", book.originName.removePrefix("🅿️").trim())
            .put("coverUrl", book.getDisplayCover().orEmpty())
            .put("currentIndex", chapter.position + 1)
            .put("chapters", JSONArray(chapter.catalog.mapIndexed { index, entry ->
                JSONObject().put("title", entry.title).put("sourceKey", entry.url)
                    .put("paragraphs", if (index == chapter.position) JSONArray(chapter.paragraphs) else JSONArray())
            }))
    }

    private fun describeCatalog(catalog: List<BookChapter>) =
        JSONArray(catalog.map { JSONObject().put("title", it.title).put("sourceKey", it.url) })

}

internal fun okhttp3.ResponseBody.readLimited(limit: Long): ByteArray {
    val input = source()
    require(contentLength() <= limit && !input.request(limit + 1)) { "响应超过大小上限" }
    return input.readByteArray()
}
