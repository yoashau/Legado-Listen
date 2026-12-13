// SPDX-License-Identifier: GPL-3.0-only
package io.legado.app.inkaura.data

import io.legado.app.inkaura.model.BookItem
import io.legado.app.inkaura.model.ChapterItem
import io.legado.app.inkaura.model.CoverTheme
import org.jsoup.Jsoup
import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.charset.Charset
import java.security.MessageDigest
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

internal object LocalBookImporter {

    private val coverThemes = listOf(
        CoverTheme("#233B5E", "#6B4334", "#E2BE8E", "#3E5E8C", "#9E6A4F", "teyvat"),
        CoverTheme("#273A4F", "#475A6E", "#CAD8E8", "#3B5978", "#6C88A4", "mysteries"),
        CoverTheme("#22423B", "#524C39", "#DFCFAF", "#386B5E", "#968560", "jiangnan"),
        CoverTheme("#462825", "#241D1B", "#E2B887", "#7A4136", "#AC8254", "changan"),
        CoverTheme("#232B42", "#4B3B61", "#D8C6EB", "#424D78", "#7E629E", "space"),
        CoverTheme("#4D3B26", "#261F18", "#E6C792", "#87653C", "#B08D55", "dune"),
    )

    private val chapterHeadingRegex = Regex(
        """^\s*(?:第[零一二三四五六七八九十百千万两0-9]+[章节回卷集部篇](?:[\s　：:.\-—].*)?|Chapter\s+\d+.*|序[章言曲]?|楔子|引子|尾声|番外.*)\s*$""",
        RegexOption.IGNORE_CASE,
    )

    fun themeForSeed(seed: String): CoverTheme {
        val idx = (seed.hashCode() and 0x7fffffff) % coverThemes.size
        return coverThemes[idx]
    }

    fun importBytes(filename: String, bytes: ByteArray, coversDir: File? = null): BookItem {
        val ext = filename.substringAfterLast('.', "").lowercase()
        val baseTitle = filename.substringBeforeLast('.').ifBlank { "本地书籍" }.take(80)
        return when (ext) {
            "epub" -> importEpub(baseTitle, bytes, coversDir)
            else -> importTxt(baseTitle, bytes)
        }
    }

    private fun importTxt(title: String, bytes: ByteArray): BookItem {
        val text = decodeText(bytes).replace("\r\n", "\n").replace('\r', '\n')
        val lines = text.lines()
        val chapters = mutableListOf<Pair<String, List<String>>>()
        var currentTitle = "正文"
        val currentParagraphs = mutableListOf<String>()

        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            if (line.length <= 64 && chapterHeadingRegex.matches(line)) {
                if (currentParagraphs.isNotEmpty()) {
                    chapters.add(currentTitle to currentParagraphs.toList())
                    currentParagraphs.clear()
                }
                currentTitle = line
            } else {
                currentParagraphs.add(line)
            }
        }
        if (currentParagraphs.isNotEmpty()) {
            chapters.add(currentTitle to currentParagraphs.toList())
        }

        // If no chapter headings matched and text is huge, split every ~80 paragraphs cleanly.
        val normalizedChapters = if (chapters.size <= 1 && (chapters.firstOrNull()?.second?.size ?: 0) > 120) {
            val all = chapters.firstOrNull()?.second.orEmpty()
            all.chunked(70).mapIndexed { index, chunk ->
                "第 ${index + 1} 节" to chunk
            }
        } else {
            chapters
        }.ifEmpty { listOf("第 1 章" to listOf("暂无正文内容")) }

        val bookId = "local-txt:${sha1("${title}:${bytes.size}").take(16)}"
        return buildBook(
            id = bookId,
            title = title,
            author = "本地导入",
            sourceLabel = "本地 TXT",
            sourceType = "local-txt",
            rawChapters = normalizedChapters,
        )
    }

    private fun importEpub(fallbackTitle: String, bytes: ByteArray, coversDir: File? = null): BookItem {
        val entries = linkedMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                if (!entry.isDirectory && entry.name.isNotBlank()) {
                    entries[entry.name] = zis.readBytes()
                }
                zis.closeEntry()
            }
        }
        require(entries.isNotEmpty()) { "无法解析 EPUB 压缩内容" }

        val opfPath = findOpfPath(entries)
        val opfBytes = opfPath?.let { entries[it] }
        val opfDir = opfPath?.substringBeforeLast('/', "")?.let { if (it.isEmpty()) "" else "$it/" } ?: ""

        var bookTitle = fallbackTitle
        var bookAuthor = "本地 EPUB"
        var coverZipPath: String? = null
        val spinePaths = mutableListOf<String>()

        if (opfBytes != null) {
            val doc = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = false
            }.newDocumentBuilder().parse(ByteArrayInputStream(opfBytes))
            doc.documentElement.normalize()

            val titleNodes = doc.getElementsByTagName("dc:title")
            if (titleNodes.length > 0) {
                titleNodes.item(0).textContent?.trim()?.takeIf { it.isNotEmpty() }?.let { bookTitle = it }
            } else {
                val alt = doc.getElementsByTagName("title")
                if (alt.length > 0) alt.item(0).textContent?.trim()?.takeIf { it.isNotEmpty() }?.let { bookTitle = it }
            }

            val authorNodes = doc.getElementsByTagName("dc:creator")
            if (authorNodes.length > 0) {
                authorNodes.item(0).textContent?.trim()?.takeIf { it.isNotEmpty() }?.let { bookAuthor = it }
            }

            var metaCoverId: String? = null
            val metas = doc.getElementsByTagName("meta")
            for (i in 0 until metas.length) {
                val el = metas.item(i) as? Element ?: continue
                if (el.getAttribute("name").equals("cover", ignoreCase = true)) {
                    metaCoverId = el.getAttribute("content").takeIf { it.isNotBlank() }
                    break
                }
            }

            val manifestMap = mutableMapOf<String, Pair<String, String>>()
            val items = doc.getElementsByTagName("item")
            var propertiesCoverPath: String? = null
            var heuristicCoverPath: String? = null
            for (i in 0 until items.length) {
                val el = items.item(i) as? Element ?: continue
                val id = el.getAttribute("id")
                val href = el.getAttribute("href")
                val mediaType = el.getAttribute("media-type")
                val props = el.getAttribute("properties")
                if (id.isNotBlank() && href.isNotBlank()) {
                    val resolved = resolveZipPath(opfDir, href)
                    manifestMap[id] = resolved to mediaType
                    if (props.split(Regex("\\s+")).any { it == "cover-image" } && mediaType.startsWith("image/", true)) {
                        propertiesCoverPath = resolved
                    } else if (heuristicCoverPath == null && mediaType.startsWith("image/", true) &&
                        (id.contains("cover", ignoreCase = true) || href.contains("cover", ignoreCase = true))
                    ) {
                        heuristicCoverPath = resolved
                    }
                }
            }
            coverZipPath = propertiesCoverPath
                ?: metaCoverId?.let { manifestMap[it]?.takeIf { pair -> pair.second.startsWith("image/", true) }?.first }
                ?: heuristicCoverPath
            val itemRefs = doc.getElementsByTagName("itemref")
            for (i in 0 until itemRefs.length) {
                val el = itemRefs.item(i) as? Element ?: continue
                val idRef = el.getAttribute("idref")
                val (path, mediaType) = manifestMap[idRef] ?: continue
                if (mediaType.isBlank() || mediaType.contains("html") || mediaType.contains("xml")) {
                    spinePaths.add(path)
                }
            }
        }

        val candidatePaths = if (spinePaths.isNotEmpty()) spinePaths else {
            entries.keys.filter { it.endsWith(".html", true) || it.endsWith(".xhtml", true) || it.endsWith(".htm", true) }.sorted()
        }

        val parsedChapters = mutableListOf<Pair<String, List<String>>>()
        for (path in candidatePaths) {
            val htmlBytes = entries[path] ?: continue
            val html = htmlBytes.toString(Charsets.UTF_8)
            val doc = Jsoup.parse(html)
            doc.select("script, style, nav").remove()
            val heading = doc.selectFirst("h1, h2, h3, title")?.text()?.trim()?.takeIf { it.isNotBlank() }
            val paragraphs = doc.select("p, h1, h2, h3, h4, li, blockquote")
                .map { it.text().trim() }
                .filter { it.isNotEmpty() }
                .ifEmpty {
                    doc.body().text().split(Regex("\n+")).map { it.trim() }.filter { it.isNotEmpty() }
                }
            if (paragraphs.isNotEmpty()) {
                val chapterTitle = heading ?: "第 ${parsedChapters.size + 1} 章"
                val cleanBody = if (paragraphs.firstOrNull() == chapterTitle && paragraphs.size > 1) {
                    paragraphs.drop(1)
                } else paragraphs
                parsedChapters.add(chapterTitle to cleanBody)
            }
        }

        require(parsedChapters.isNotEmpty()) { "EPUB 文件中没有可读正文章节" }
        val bookId = "local-epub:${sha1("${bookTitle}:${bytes.size}").take(16)}"
        val savedCoverUrl = if (coversDir != null && coverZipPath != null) {
            entries[coverZipPath]?.takeIf { it.isNotEmpty() && it.size <= 8 * 1024 * 1024 }?.let { coverBytes ->
                runCatching {
                    coversDir.mkdirs()
                    val outFile = File(coversDir, "${sha1(bookId)}.img")
                    outFile.writeBytes(coverBytes)
                    outFile.absolutePath
                }.getOrNull()
            }
        } else null
        return buildBook(
            id = bookId,
            title = bookTitle,
            author = bookAuthor,
            sourceLabel = "本地 EPUB",
            sourceType = "local-epub",
            rawChapters = parsedChapters,
            coverUrl = savedCoverUrl,
        )
    }

    private fun findOpfPath(entries: Map<String, ByteArray>): String? {
        val container = entries["META-INF/container.xml"]
        if (container != null) {
            runCatching {
                val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(ByteArrayInputStream(container))
                val rootfiles = doc.getElementsByTagName("rootfile")
                for (i in 0 until rootfiles.length) {
                    val el = rootfiles.item(i) as? Element ?: continue
                    val fullPath = el.getAttribute("full-path")
                    if (fullPath.isNotBlank()) return fullPath
                }
            }
        }
        return entries.keys.firstOrNull { it.endsWith(".opf", ignoreCase = true) }
    }

    private fun resolveZipPath(baseDir: String, href: String): String {
        val cleanHref = href.substringBefore('#').removePrefix("./")
        val combined = if (baseDir.isEmpty()) cleanHref else "$baseDir$cleanHref"
        val stack = mutableListOf<String>()
        for (part in combined.split('/')) {
            when (part) {
                "", "." -> Unit
                ".." -> if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex)
                else -> stack.add(part)
            }
        }
        return stack.joinToString("/")
    }

    fun buildBook(
        id: String,
        title: String,
        author: String,
        sourceLabel: String,
        sourceType: String,
        rawChapters: List<Pair<String, List<String>>>,
        sourceUrl: String? = null,
        lastActiveText: String = "刚刚导入",
        coverTheme: CoverTheme = themeForSeed(title),
        coverUrl: String? = null,
        lastReadAt: Long = 0L,
    ): BookItem {
        val chapters = rawChapters.mapIndexed { idx, (chTitle, paragraphs) ->
            val words = paragraphs.sumOf { it.length }
            ChapterItem(
                index = idx + 1,
                title = chTitle,
                durationSec = (words / 3.8).coerceAtLeast(12.0),
                status = "queued",
                wordCount = words,
                paragraphs = paragraphs,
            )
        }
        return BookItem(
            id = id,
            title = title,
            author = author,
            sourceLabel = sourceLabel,
            sourceUrl = sourceUrl,
            sourceType = sourceType,
            coverTheme = coverTheme,
            currentChapterIndex = 1,
            currentChapterTitle = chapters.firstOrNull()?.title ?: "暂无章节",
            totalChapters = chapters.size,
            readPercent = if (chapters.isNotEmpty()) 1 else 0,
            audioReadyChapters = 0,
            hasMultiVoice = false,
            lastActiveText = lastActiveText,
            chapters = chapters,
            coverUrl = coverUrl,
            lastReadAt = lastReadAt,
        )
    }

    private fun decodeText(bytes: ByteArray): String {
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) {
            return String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
        }
        val utf8 = String(bytes, Charsets.UTF_8)
        // Simple replacement-character heuristic for GB18030 / GBK text files.
        val replacementCount = utf8.count { it == '\uFFFD' }
        return if (replacementCount > (utf8.length / 80).coerceAtLeast(3)) {
            runCatching { String(bytes, Charset.forName("GB18030")) }.getOrDefault(utf8)
        } else {
            utf8
        }
    }

    private fun sha1(input: String): String =
        MessageDigest.getInstance("SHA-1")
            .digest(input.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
}
