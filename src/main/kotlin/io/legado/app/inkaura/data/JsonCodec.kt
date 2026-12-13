// SPDX-License-Identifier: GPL-3.0-only
package io.legado.app.inkaura.data

import io.legado.app.inkaura.model.AppPreferences
import io.legado.app.inkaura.model.AudioSegment
import io.legado.app.inkaura.model.BookItem
import io.legado.app.inkaura.model.CastCharacter
import io.legado.app.inkaura.model.ChapterItem
import io.legado.app.inkaura.model.ChapterRange
import io.legado.app.inkaura.model.CoverTheme
import io.legado.app.inkaura.model.DialogueCue
import io.legado.app.inkaura.model.GlassClarityPreset
import io.legado.app.inkaura.model.GlobalVoiceBinding
import io.legado.app.inkaura.model.PartialAudio
import io.legado.app.inkaura.model.ReaderBookmark
import io.legado.app.inkaura.model.ReaderHighlight
import io.legado.app.inkaura.model.ReaderSettings
import io.legado.app.inkaura.model.ThemeMode
import io.legado.app.inkaura.model.VoiceAlternative
import io.legado.app.inkaura.model.VoiceLibrary
import org.json.JSONArray
import org.json.JSONObject

internal object JsonCodec {

    fun encodeCoverTheme(theme: CoverTheme): JSONObject = JSONObject()
        .put("bgFrom", theme.bgFrom)
        .put("bgTo", theme.bgTo)
        .put("accent", theme.accent)
        .put("auraPrimary", theme.auraPrimary)
        .put("auraSecondary", theme.auraSecondary)
        .put("motif", theme.motif)

    fun decodeCoverTheme(json: JSONObject?): CoverTheme = if (json == null) CoverTheme() else CoverTheme(
        bgFrom = json.optString("bgFrom", "#233B5E"),
        bgTo = json.optString("bgTo", "#6B4334"),
        accent = json.optString("accent", "#E2BE8E"),
        auraPrimary = json.optString("auraPrimary", "#3E5E8C"),
        auraSecondary = json.optString("auraSecondary", "#9E6A4F"),
        motif = json.optString("motif", "teyvat"),
    )

    fun encodeVoice(v: VoiceAlternative): JSONObject = JSONObject()
        .put("id", v.id)
        .put("name", v.name)
        .put("styleSummary", v.styleSummary)
        .apply {
            v.provider?.let { put("provider", it) }
            v.gender?.let { put("gender", it) }
            v.remoteId?.let { put("remoteId", it) }
            v.work?.let { put("work", it) }
            if (v.aliases.isNotEmpty()) put("aliases", JSONArray(v.aliases))
            if (v.genericSafe) put("genericSafe", true)
        }

    fun decodeVoice(json: JSONObject): VoiceAlternative = VoiceAlternative(
        id = json.optString("id"),
        name = json.optString("name"),
        styleSummary = json.optString("styleSummary", json.optString("style")),
        provider = json.optString("provider").takeIf { it.isNotBlank() },
        gender = json.optString("gender").takeIf { it.isNotBlank() },
        remoteId = json.optString("remoteId").takeIf { it.isNotBlank() },
        work = json.optString("work").takeIf { it.isNotBlank() },
        aliases = json.optJSONArray("aliases")?.let { arr ->
            (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotBlank) }
        }.orEmpty(),
        genericSafe = json.optBoolean("genericSafe", false),
    )

    fun encodeCastCharacter(c: CastCharacter): JSONObject = JSONObject()
        .put("id", c.id)
        .put("name", c.name)
        .put("roleType", c.roleType)
        .put("roleLabel", c.roleLabel)
        .put("voiceId", c.voiceId)
        .put("voiceName", c.voiceName)
        .put("voiceDesc", c.voiceDesc)
        .put("locked", c.locked)
        .put("alternatives", JSONArray(c.alternatives.map(::encodeVoice)))
        .apply {
            c.aliases?.let { put("aliases", it) }
            c.voiceProvider?.let { put("voiceProvider", it) }
            c.voiceLock?.let { put("voiceLock", it) }
            c.work?.let { put("work", it) }
            c.localChapter?.let { put("localChapter", it) }
            c.suggestedVoiceId?.let { put("suggestedVoiceId", it) }
            if (c.autoCast) put("autoCast", true)
        }

    fun decodeCastCharacter(json: JSONObject): CastCharacter = CastCharacter(
        id = json.optString("id"),
        name = json.optString("name"),
        aliases = json.optString("aliases").takeIf { it.isNotBlank() },
        roleType = json.optString("roleType", "original"),
        roleLabel = json.optString("roleLabel", "小说人物"),
        voiceId = json.optString("voiceId", "Charon"),
        voiceProvider = json.optString("voiceProvider").takeIf { it.isNotBlank() },
        voiceName = json.optString("voiceName", "清晰叙事"),
        voiceDesc = json.optString("voiceDesc", ""),
        locked = json.optBoolean("locked", false),
        voiceLock = json.optString("voiceLock").takeIf { it.isNotBlank() },
        alternatives = json.optJSONArray("alternatives")?.let { arr ->
            (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(::decodeVoice) }
        }.orEmpty(),
        work = json.optString("work").takeIf { it.isNotBlank() },
        localChapter = if (json.has("localChapter") && !json.isNull("localChapter")) json.optInt("localChapter") else null,
        suggestedVoiceId = json.optString("suggestedVoiceId").takeIf { it.isNotBlank() },
        autoCast = json.optBoolean("autoCast", false),
    )

    fun encodeCue(cue: DialogueCue): JSONObject = JSONObject()
        .put("startSec", cue.startSec)
        .put("endSec", cue.endSec)
        .put("characterId", cue.characterId)
        .put("text", cue.text)
        .apply { cue.voiceName?.let { put("voiceName", it) } }

    fun decodeCue(json: JSONObject): DialogueCue = DialogueCue(
        startSec = json.optDouble("startSec", 0.0),
        endSec = json.optDouble("endSec", 0.0),
        characterId = json.optString("characterId"),
        voiceName = json.optString("voiceName").takeIf { it.isNotBlank() },
        text = json.optString("text"),
    )

    fun encodeSegment(seg: AudioSegment): JSONObject = JSONObject()
        .put("startSec", seg.startSec)
        .put("endSec", seg.endSec)
        .put("characterId", seg.characterId)
        .put("text", seg.text)
        .put("pcmKey", seg.pcmKey)
        .apply {
            seg.voiceName?.let { put("voiceName", it) }
            seg.sourceIndex?.let { put("sourceIndex", it) }
        }

    fun decodeSegment(json: JSONObject): AudioSegment = AudioSegment(
        startSec = json.optDouble("startSec", 0.0),
        endSec = json.optDouble("endSec", 0.0),
        characterId = json.optString("characterId"),
        voiceName = json.optString("voiceName").takeIf { it.isNotBlank() },
        text = json.optString("text"),
        pcmKey = json.optString("pcmKey"),
        sourceIndex = if (json.has("sourceIndex") && !json.isNull("sourceIndex")) json.optInt("sourceIndex") else null,
    )

    fun encodeChapter(ch: ChapterItem, stripAudio: Boolean = false): JSONObject = JSONObject()
        .put("index", ch.index)
        .put("title", ch.title)
        .put("durationSec", ch.durationSec)
        .put("status", if (stripAudio) "queued" else ch.status)
        .put("wordCount", ch.wordCount)
        .apply {
            ch.sourceKey?.let { put("sourceKey", it) }
            ch.positionId?.let { put("positionId", it) }
            if (!stripAudio) {
                ch.genPercent?.let { put("genPercent", it) }
                if (ch.generationScheduled) put("generationScheduled", true)
                ch.audioKey?.let { put("audioKey", it) }
                ch.partialAudio?.let { pa ->
                    put("partialAudio", JSONObject()
                        .put("planKey", pa.planKey)
                        .put("segments", JSONArray(pa.segments.map(::encodeSegment))))
                }
                ch.cues?.let { put("cues", JSONArray(it.map(::encodeCue))) }
                ch.recastRoles?.let { put("recastRoles", JSONArray(it)) }
                ch.recastAfterRun?.let { put("recastAfterRun", it) }
                ch.recastRound?.let { put("recastRound", it) }
                ch.generationError?.let { put("generationError", it) }
            }
            ch.castRoleIds?.let { put("castRoleIds", JSONArray(it)) }
            if (ch.castOffset > 0) put("castOffset", ch.castOffset)
            ch.paragraphs?.let { put("paragraphs", JSONArray(it)) }
        }

    fun decodeChapter(json: JSONObject): ChapterItem = ChapterItem(
        index = json.optInt("index", 1),
        title = json.optString("title", "章节"),
        sourceKey = json.optString("sourceKey").takeIf { it.isNotBlank() },
        positionId = json.optString("positionId").takeIf { it.isNotBlank() },
        durationSec = json.optDouble("durationSec", 0.0),
        status = json.optString("status", "queued"),
        genPercent = if (json.has("genPercent") && !json.isNull("genPercent")) json.optInt("genPercent") else null,
        generationScheduled = json.optBoolean("generationScheduled", false),
        castRoleIds = json.optJSONArray("castRoleIds")?.let { ids ->
            List(ids.length()) { ids.getString(it) }
        },
        castOffset = if (json.has("castRoleIds")) json.optInt("castOffset") else 0,
        wordCount = json.optInt("wordCount", 0),
        paragraphs = json.optJSONArray("paragraphs")?.let { arr ->
            (0 until arr.length()).map { arr.optString(it) }
        },
        cues = json.optJSONArray("cues")?.let { arr ->
            (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(::decodeCue) }
        },
        audioKey = json.optString("audioKey").takeIf { it.isNotBlank() },
        partialAudio = json.optJSONObject("partialAudio")?.let { pa ->
            val segments = pa.optJSONArray("segments")?.let { arr ->
                (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(::decodeSegment) }
            }.orEmpty()
            PartialAudio(planKey = pa.optString("planKey"), segments = segments)
        },
        recastRoles = json.optJSONArray("recastRoles")?.let { arr ->
            (0 until arr.length()).map { arr.optString(it) }
        },
        recastAfterRun = if (json.has("recastAfterRun")) json.optBoolean("recastAfterRun") else null,
        recastRound = if (json.has("recastRound") && !json.isNull("recastRound")) json.optInt("recastRound") else null,
        generationError = json.optString("generationError").takeIf { it.isNotBlank() },
    )

    fun encodeBook(book: BookItem, stripAudio: Boolean = false): JSONObject = JSONObject()
        .put("id", book.id)
        .put("title", book.title)
        .put("author", book.author)
        .put("sourceLabel", book.sourceLabel)
        .put("sourceType", book.sourceType)
        .put("coverTheme", encodeCoverTheme(book.coverTheme))
        .put("currentChapterIndex", book.currentChapterIndex)
        .put("currentChapterTitle", book.currentChapterTitle)
        .put("totalChapters", book.totalChapters)
        .put("readPercent", book.readPercent)
        .put("audioReadyChapters", if (stripAudio) 0 else book.audioReadyChapters)
        .put("hasMultiVoice", if (stripAudio) false else book.hasMultiVoice)
        .put("lastActiveText", book.lastActiveText)
        .put("chapters", JSONArray(book.chapters.map { encodeChapter(it, stripAudio) }))
        .put("cast", JSONArray(book.cast.map(::encodeCastCharacter)))
        .apply {
            book.sourceUrl?.let { put("sourceUrl", it) }
            book.nativeKey?.let { put("nativeKey", it) }
            book.nativeSourceKey?.let { put("nativeSourceKey", it) }
            book.catalogSourceId?.let { put("catalogSourceId", it) }
            book.coverUrl?.takeIf { it.isNotBlank() }?.let { put("coverUrl", it) }
            if (book.lastReadAt > 0L) put("lastReadAt", book.lastReadAt)
            if (book.mergedSpeakers.isNotEmpty()) {
                put("mergedSpeakers", JSONObject(book.mergedSpeakers))
            }
            if (!stripAudio) {
                book.lastCastRange?.let { put("lastCastRange", JSONObject().put("start", it.start).put("end", it.end)) }
                book.castTaskChapters?.let { put("castTaskChapters", JSONArray(it)) }
                if (book.generationPaused) put("generationPaused", true)
                book.listeningChapterIndex?.let { put("listeningChapterIndex", it) }
            }
        }

    fun decodeBooks(array: JSONArray?): List<BookItem> = array?.let {
        (0 until it.length()).mapNotNull { index -> it.optJSONObject(index)?.let(::decodeBook) }
    }.orEmpty()

    private fun decodeBook(json: JSONObject): BookItem {
        val chapters = json.optJSONArray("chapters")?.let { arr ->
            (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(::decodeChapter) }
        }.orEmpty()
        val merged = json.optJSONObject("mergedSpeakers")?.let { obj ->
            obj.keys().asSequence().associateWith { obj.optString(it) }
        }.orEmpty()
        val range = json.optJSONObject("lastCastRange")?.let {
            ChapterRange(it.optInt("start", 1), it.optInt("end", 1))
        }
        val taskChapters = json.optJSONArray("castTaskChapters")?.let { arr ->
            (0 until arr.length()).map { arr.optInt(it) }
        }
        return BookItem(
            id = json.optString("id"),
            title = json.optString("title", "未命名书籍"),
            author = json.optString("author", "未知作者"),
            sourceLabel = json.optString("sourceLabel", "书源"),
            sourceUrl = json.optString("sourceUrl").takeIf { it.isNotBlank() },
            nativeKey = json.optString("nativeKey").takeIf { it.isNotBlank() },
            nativeSourceKey = json.optString("nativeSourceKey").takeIf { it.isNotBlank() },
            sourceType = json.optString("sourceType", "source"),
            catalogSourceId = json.optString("catalogSourceId").takeIf { it.isNotBlank() },
            coverTheme = decodeCoverTheme(json.optJSONObject("coverTheme")),
            currentChapterIndex = json.optInt("currentChapterIndex", 1).coerceAtLeast(1),
            currentChapterTitle = json.optString("currentChapterTitle", chapters.firstOrNull()?.title ?: ""),
            totalChapters = json.optInt("totalChapters", chapters.size).coerceAtLeast(chapters.size),
            readPercent = json.optInt("readPercent", 0).coerceIn(0, 100),
            audioReadyChapters = json.optInt("audioReadyChapters", 0),
            hasMultiVoice = json.optBoolean("hasMultiVoice", false),
            lastActiveText = json.optString("lastActiveText", ""),
            chapters = chapters,
            cast = json.optJSONArray("cast")?.let { arr ->
                (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(::decodeCastCharacter) }
            }.orEmpty(),
            mergedSpeakers = merged,
            lastCastRange = range,
            castTaskChapters = taskChapters,
            generationPaused = json.optBoolean("generationPaused", false),
            listeningChapterIndex = if (json.has("listeningChapterIndex") && !json.isNull("listeningChapterIndex"))
                json.optInt("listeningChapterIndex") else null,
            coverUrl = json.optString("coverUrl").takeIf { it.isNotBlank() },
            lastReadAt = json.optLong("lastReadAt", 0L),
        )
    }

    fun encodeBookmark(b: ReaderBookmark): JSONObject = JSONObject()
        .put("id", b.id)
        .put("bookId", b.bookId)
        .put("chapterIndex", b.chapterIndex)
        .put("chapterTitle", b.chapterTitle)
        .put("paragraphIndex", b.paragraphIndex)
        .put("excerpt", b.excerpt)
        .put("scrollRatio", b.scrollRatio.toDouble())
        .put("createdAt", b.createdAt)
        .apply { b.sourceChapterKey?.let { put("sourceChapterKey", it) } }

    fun decodeBookmark(json: JSONObject): ReaderBookmark = ReaderBookmark(
        id = json.optString("id"),
        bookId = json.optString("bookId"),
        chapterIndex = json.optInt("chapterIndex", 1),
        sourceChapterKey = json.optString("sourceChapterKey").takeIf { it.isNotBlank() },
        chapterTitle = json.optString("chapterTitle"),
        paragraphIndex = json.optInt("paragraphIndex", 0),
        excerpt = json.optString("excerpt"),
        scrollRatio = json.optDouble("scrollRatio", 0.0).toFloat(),
        createdAt = json.optString("createdAt"),
    )

    fun encodeHighlight(h: ReaderHighlight): JSONObject = JSONObject()
        .put("id", h.id)
        .put("bookId", h.bookId)
        .put("chapterIndex", h.chapterIndex)
        .put("chapterTitle", h.chapterTitle)
        .put("paragraphIndex", h.paragraphIndex)
        .put("text", h.text)
        .put("createdAt", h.createdAt)
        .apply {
            h.sourceChapterKey?.let { put("sourceChapterKey", it) }
            h.startOffset?.let { put("startOffset", it) }
            h.endOffset?.let { put("endOffset", it) }
        }

    fun decodeHighlight(json: JSONObject): ReaderHighlight = ReaderHighlight(
        id = json.optString("id"),
        bookId = json.optString("bookId"),
        chapterIndex = json.optInt("chapterIndex", 1),
        sourceChapterKey = json.optString("sourceChapterKey").takeIf { it.isNotBlank() },
        chapterTitle = json.optString("chapterTitle"),
        paragraphIndex = json.optInt("paragraphIndex", 0),
        text = json.optString("text"),
        startOffset = if (json.has("startOffset") && !json.isNull("startOffset")) json.optInt("startOffset") else null,
        endOffset = if (json.has("endOffset") && !json.isNull("endOffset")) json.optInt("endOffset") else null,
        createdAt = json.optString("createdAt"),
    )

    fun encodeReaderSettings(s: ReaderSettings): JSONObject = JSONObject()
        .put("lightPaper", s.lightPaper)
        .put("darkPaper", s.darkPaper)
        .put("fontSize", s.fontSize)
        .put("lineHeight", s.lineHeight.toDouble())
        .put("fontFamily", s.fontFamily)
        .put("margin", s.margin)
        .put("indent", s.indent)
        .put("brightness", s.brightness)
        .put("autoScrollSpeed", s.autoScrollSpeed.toDouble())

    fun decodeReaderSettings(json: JSONObject?): ReaderSettings = if (json == null) ReaderSettings() else ReaderSettings(
        lightPaper = json.optString("lightPaper", "ivory"),
        darkPaper = json.optString("darkPaper", "ink"),
        fontSize = json.optInt("fontSize", 18).coerceIn(14, 28),
        lineHeight = json.optDouble("lineHeight", 1.82).toFloat().coerceIn(1.4f, 2.5f),
        fontFamily = json.optString("fontFamily", "serif"),
        margin = json.optString("margin", "standard"),
        indent = json.optBoolean("indent", true),
        brightness = json.optInt("brightness", 100).coerceIn(35, 100),
        autoScrollSpeed = json.optDouble("autoScrollSpeed", 1.0).toFloat().coerceIn(0.5f, 5.0f),
    )

    fun encodeVoiceLibrary(lib: VoiceLibrary): JSONObject = JSONObject()
        .put("imported", JSONArray(lib.imported.map(::encodeVoice)))
        .put("globalBindings", JSONArray(lib.globalBindings.map { b ->
            JSONObject().put("roleName", b.roleName).put("narrator", b.narrator).put("voice", encodeVoice(b.voice))
        }))

    fun decodeVoiceLibrary(json: JSONObject?): VoiceLibrary = if (json == null) VoiceLibrary() else VoiceLibrary(
        imported = json.optJSONArray("imported")?.let { arr ->
            (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(::decodeVoice) }
        }.orEmpty(),
        globalBindings = json.optJSONArray("globalBindings")?.let { arr ->
            (0 until arr.length()).mapNotNull { idx ->
                arr.optJSONObject(idx)?.let { obj ->
                    obj.optJSONObject("voice")?.let(::decodeVoice)?.let { voice ->
                        GlobalVoiceBinding(
                            roleName = obj.optString("roleName"),
                            narrator = obj.optBoolean("narrator", false),
                            voice = voice,
                        )
                    }
                }
            }
        }.orEmpty(),
    )

    fun encodePreferences(p: AppPreferences): JSONObject = JSONObject()
        .put("themeMode", p.themeMode.name)
        .put("glassClarity", p.glassClarity.name)
        .put("floatingSubtitles", p.floatingSubtitles)
        .put("floatingSubtitleFontSp", p.floatingSubtitleFontSp.toDouble())
        .put("floatingSubtitleLines", p.floatingSubtitleLines)
        .put("floatingSubtitleOpacity", p.floatingSubtitleOpacity.toDouble())
        .put("floatingSubtitleShowSpeaker", p.floatingSubtitleShowSpeaker)
        .put("floatingSubtitleLocked", p.floatingSubtitleLocked)

    fun decodePreferences(json: JSONObject?): AppPreferences {
        val defaults = AppPreferences()
        if (json == null) return defaults
        return AppPreferences(
            themeMode = runCatching { ThemeMode.valueOf(json.optString("themeMode")) }.getOrDefault(defaults.themeMode),
            glassClarity = runCatching { GlassClarityPreset.valueOf(json.optString("glassClarity")) }.getOrDefault(defaults.glassClarity),
            floatingSubtitles = json.optBoolean("floatingSubtitles", defaults.floatingSubtitles),
            floatingSubtitleFontSp = json.optDouble("floatingSubtitleFontSp", defaults.floatingSubtitleFontSp.toDouble()).toFloat().coerceIn(14f, 26f),
            floatingSubtitleLines = json.optInt("floatingSubtitleLines", defaults.floatingSubtitleLines).coerceIn(1, 3),
            floatingSubtitleOpacity = json.optDouble("floatingSubtitleOpacity", defaults.floatingSubtitleOpacity.toDouble()).toFloat().coerceIn(0.45f, 0.95f),
            floatingSubtitleShowSpeaker = json.optBoolean("floatingSubtitleShowSpeaker", defaults.floatingSubtitleShowSpeaker),
            floatingSubtitleLocked = json.optBoolean("floatingSubtitleLocked", defaults.floatingSubtitleLocked),
        )
    }
}
