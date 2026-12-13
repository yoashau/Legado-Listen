// SPDX-License-Identifier: GPL-3.0-only
package io.legado.app.inkaura.data

import android.content.Context
import android.util.AtomicFile
import io.legado.app.inkaura.model.AppPreferences
import io.legado.app.inkaura.model.BookItem
import io.legado.app.inkaura.model.ReaderBookmark
import io.legado.app.inkaura.model.ReaderHighlight
import io.legado.app.inkaura.model.ReaderSettings
import io.legado.app.inkaura.model.ThemeMode
import io.legado.app.inkaura.model.VoiceLibrary
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

internal class AppRepository(private val context: Context) {
    private val dir = File(context.filesDir, "inkaura-native").apply { mkdirs() }
    val coversDir: File = File(dir, "covers").apply { mkdirs() }

    private val booksFile = File(dir, "books.json")
    private val bookmarksFile = File(dir, "bookmarks.json")
    private val highlightsFile = File(dir, "highlights.json")
    private val positionsFile = File(dir, "reading_positions.json")
    private val readerSettingsFile = File(dir, "reader_settings.json")
    private val voiceLibraryFile = File(dir, "voice_library.json")
    private val preferencesFile = File(dir, "preferences.json")
    private val playbackMetaFile = File(dir, "playback_meta.json")

    fun loadBooks(): List<BookItem> = JsonCodec.decodeBooks(readJsonArray(booksFile))

    fun saveBooks(books: List<BookItem>) {
        writeText(booksFile, JSONArray(books.map { JsonCodec.encodeBook(it) }).toString())
    }

    fun loadBookmarks(): List<ReaderBookmark> =
        readJsonArray(bookmarksFile)?.let { arr ->
            (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(JsonCodec::decodeBookmark) }
        }.orEmpty()

    fun saveBookmarks(items: List<ReaderBookmark>) {
        writeText(bookmarksFile, JSONArray(items.map(JsonCodec::encodeBookmark)).toString())
    }

    fun loadHighlights(): List<ReaderHighlight> =
        readJsonArray(highlightsFile)?.let { arr ->
            (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(JsonCodec::decodeHighlight) }
        }.orEmpty()

    fun saveHighlights(items: List<ReaderHighlight>) {
        writeText(highlightsFile, JSONArray(items.map(JsonCodec::encodeHighlight)).toString())
    }

    fun loadReadingPositions(): Map<String, Int> =
        readJsonObject(positionsFile)?.let { obj ->
            obj.keys().asSequence().associateWith { obj.optInt(it, 0) }
        }.orEmpty()

    fun saveReadingPositions(positions: Map<String, Int>) {
        writeText(positionsFile, JSONObject(positions).toString())
    }

    fun loadReaderSettings(): ReaderSettings =
        JsonCodec.decodeReaderSettings(readJsonObject(readerSettingsFile))

    fun saveReaderSettings(settings: ReaderSettings) {
        writeText(readerSettingsFile, JsonCodec.encodeReaderSettings(settings).toString())
    }

    fun loadVoiceLibrary(): VoiceLibrary =
        JsonCodec.decodeVoiceLibrary(readJsonObject(voiceLibraryFile))

    fun saveVoiceLibrary(library: VoiceLibrary) {
        writeText(voiceLibraryFile, JsonCodec.encodeVoiceLibrary(library).toString())
    }

    fun loadPreferences(): AppPreferences =
        JsonCodec.decodePreferences(readJsonObject(preferencesFile))

    fun savePreferences(preferences: AppPreferences) {
        writeText(preferencesFile, JsonCodec.encodePreferences(preferences).toString())
    }

    data class PlaybackMeta(
        val bookId: String? = null,
        val speed: Float = 1.0f,
        val sleepTimer: String = "关闭",
        val activeBookId: String? = null,
    )

    fun loadPlaybackMeta(): PlaybackMeta {
        val obj = readJsonObject(playbackMetaFile) ?: return PlaybackMeta()
        return PlaybackMeta(
            bookId = obj.optString("bookId").takeIf { it.isNotBlank() },
            speed = obj.optDouble("speed", 1.0).toFloat().coerceIn(0.5f, 2.5f),
            sleepTimer = obj.optString("sleepTimer", "关闭"),
            activeBookId = obj.optString("activeBookId").takeIf { it.isNotBlank() },
        )
    }

    fun savePlaybackMeta(meta: PlaybackMeta) {
        val obj = JSONObject()
            .put("speed", meta.speed.toDouble())
            .put("sleepTimer", meta.sleepTimer)
        meta.bookId?.let { obj.put("bookId", it) }
        meta.activeBookId?.let { obj.put("activeBookId", it) }
        writeText(playbackMetaFile, obj.toString())
    }

    fun exportBackupJson(
        books: List<BookItem>,
        bookmarks: List<ReaderBookmark>,
        highlights: List<ReaderHighlight>,
        readerSettings: ReaderSettings,
        preferences: AppPreferences,
        readingPositions: Map<String, Int>,
        speed: Float,
        voiceLibrary: VoiceLibrary,
    ): String {
        val root = JSONObject()
            .put("format", "legado-library")
            .put("version", 1)
            .put("books", JSONArray(books.map { JsonCodec.encodeBook(it, stripAudio = true) }))
            .put("sources", JSONArray())
            .put("bookmarks", JSONArray(bookmarks.map(JsonCodec::encodeBookmark)))
            .put("highlights", JSONArray(highlights.map(JsonCodec::encodeHighlight)))
            .put("settings", JsonCodec.encodeReaderSettings(readerSettings))
            .put("mode", if (preferences.themeMode == ThemeMode.DARK) "dark" else "light")
            .put("readingPositions", JSONObject(readingPositions))
            .put("speed", speed.toDouble())
            .put("voiceLibrary", JsonCodec.encodeVoiceLibrary(voiceLibrary))
        return root.toString(2)
    }

    data class ImportedBackup(
        val books: List<BookItem>,
        val bookmarks: List<ReaderBookmark>,
        val highlights: List<ReaderHighlight>,
        val readerSettings: ReaderSettings?,
        val readingPositions: Map<String, Int>,
        val voiceLibrary: VoiceLibrary?,
        val speed: Float?,
    )

    fun parseBackupJson(raw: String): ImportedBackup {
        val root = JSONObject(raw)
        require(root.optString("format") == "legado-library" && root.optInt("version") == 1) {
            "文件不是可用的 Legado 书架备份"
        }
        val books = JsonCodec.decodeBooks(root.optJSONArray("books"))
        val bookmarks = root.optJSONArray("bookmarks")?.let { arr ->
            (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(JsonCodec::decodeBookmark) }
        }.orEmpty()
        val highlights = root.optJSONArray("highlights")?.let { arr ->
            (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(JsonCodec::decodeHighlight) }
        }.orEmpty()
        val positions = root.optJSONObject("readingPositions")?.let { obj ->
            obj.keys().asSequence().associateWith { obj.optInt(it, 0) }
        }.orEmpty()
        val settings = root.optJSONObject("settings")?.let(JsonCodec::decodeReaderSettings)
        val library = root.optJSONObject("voiceLibrary")?.let(JsonCodec::decodeVoiceLibrary)
        val speed = if (root.has("speed")) root.optDouble("speed", 1.0).toFloat() else null
        return ImportedBackup(books, bookmarks, highlights, settings, positions, library, speed)
    }

    fun calculateAudioCacheBytes(): Long {
        val audioDir = File(context.filesDir, "inkaura-audio")
        if (!audioDir.exists()) return 0L
        return audioDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    private fun readJsonObject(file: File): JSONObject? = if (!file.isFile) null else runCatching {
        JSONObject(AtomicFile(file).readFully().toString(Charsets.UTF_8))
    }.getOrNull()

    private fun readJsonArray(file: File): JSONArray? = if (!file.isFile) null else runCatching {
        JSONArray(AtomicFile(file).readFully().toString(Charsets.UTF_8))
    }.getOrNull()

    private fun writeText(file: File, text: String) {
        val atomic = AtomicFile(file)
        val out = atomic.startWrite()
        try {
            out.write(text.toByteArray(Charsets.UTF_8))
            atomic.finishWrite(out)
        } catch (t: Throwable) {
            atomic.failWrite(out)
            throw t
        }
    }
}
