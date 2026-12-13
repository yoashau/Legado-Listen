// SPDX-License-Identifier: GPL-3.0-only
package io.legado.app.inkaura.model

import androidx.compose.runtime.Immutable

enum class PrimaryTab(val label: String) {
    BOOKSHELF("书架"),
    DISCOVER("发现"),
    LISTEN("听书"),
    ME("我的"),
}

enum class ThemeMode(val label: String) {
    SYSTEM("自动"),
    LIGHT("浅色"),
    DARK("深色"),
}

enum class GlassClarityPreset(val label: String, val subtitle: String) {
    CLEAR("清透", "高透锐利"),
    BALANCED("均衡", "通透平衡"),
    FROSTED("柔雾", "柔和雾面"),
}

enum class PaperTheme(
    val id: String,
    val label: String,
    val isDark: Boolean,
    val paperHex: Long,
    val textHex: Long,
) {
    IVORY("ivory", "宣纸", false, 0xFFFAF8F3, 0xFF1C1917),
    SNOW("snow", "素雪", false, 0xFFFFFFFF, 0xFF17191E),
    SAGE("sage", "竹韵", false, 0xFFE7EFE5, 0xFF1D2B22),
    PARCHMENT("parchment", "羊皮", false, 0xFFF1E7D2, 0xFF2B2118),
    INK("ink", "深墨", true, 0xFF131519, 0xFFD2D7DF),
    OLED("oled", "炭黑", true, 0xFF080A0D, 0xFFBCC3CF);

    companion object {
        fun fromId(id: String?, fallback: PaperTheme): PaperTheme =
            entries.firstOrNull { it.id == id } ?: fallback
    }
}

@Immutable
data class CoverTheme(
    val bgFrom: String = "#233B5E",
    val bgTo: String = "#6B4334",
    val accent: String = "#E2BE8E",
    val auraPrimary: String = "#3E5E8C",
    val auraSecondary: String = "#9E6A4F",
    val motif: String = "teyvat",
)

@Immutable
data class VoiceAlternative(
    val id: String,
    val name: String,
    val styleSummary: String,
    val provider: String? = null,
    val gender: String? = null,   // "男声" | "女声" | "中性"
    val remoteId: String? = null,
    val work: String? = null,
    val aliases: List<String> = emptyList(),
    val genericSafe: Boolean = false,
)

@Immutable
data class CastCharacter(
    val id: String,
    val name: String,
    val aliases: String? = null,
    val roleType: String = "original", // "narrator" | "ip" | "original" | "pending"
    val roleLabel: String = "小说人物",
    val voiceId: String = "Charon",
    val voiceProvider: String? = null,
    val voiceName: String = "清晰叙事",
    val voiceDesc: String = "平稳克制，适合旁白",
    val locked: Boolean = false,
    val voiceLock: String? = null,
    val alternatives: List<VoiceAlternative> = emptyList(),
    val work: String? = null,
    val localChapter: Int? = null,
    val suggestedVoiceId: String? = null,
    val autoCast: Boolean = false,
)

@Immutable
data class DialogueCue(
    val startSec: Double,
    val endSec: Double,
    val characterId: String,
    val voiceName: String? = null,
    val text: String,
)

@Immutable
data class AudioSegment(
    val startSec: Double,
    val endSec: Double,
    val characterId: String,
    val voiceName: String? = null,
    val text: String,
    val pcmKey: String,
    val sourceIndex: Int? = null,
)

@Immutable
data class PartialAudio(
    val planKey: String,
    val segments: List<AudioSegment> = emptyList(),
)

@Immutable
data class ChapterItem(
    val index: Int,
    val title: String,
    val sourceKey: String? = null,
    val positionId: String? = null,
    val durationSec: Double = 0.0,
    val status: String = "queued", // "ready" | "generating" | "queued" | "failed"
    val genPercent: Int? = null,
    val generationScheduled: Boolean = false,
    // null until the first accepted scan. An empty list means no speakers found.
    val castRoleIds: List<String>? = null,
    val castOffset: Int = 0,
    val wordCount: Int = 0,
    val paragraphs: List<String>? = null,
    val cues: List<DialogueCue>? = null,
    val audioKey: String? = null,
    val partialAudio: PartialAudio? = null,
    val recastRoles: List<String>? = null,
    val recastAfterRun: Boolean? = null,
    val recastRound: Int? = null,
    val generationError: String? = null,
) {
    val castIdentified: Boolean get() = castRoleIds != null && castOffset == 0

    val playableSeconds: Double
        get() = if (!audioKey.isNullOrBlank()) durationSec
        else partialAudio?.segments?.lastOrNull()?.endSec ?: 0.0

    val hasAudio: Boolean
        get() = !audioKey.isNullOrBlank() || (partialAudio?.segments?.isNotEmpty() == true)
}

@Immutable
data class ChapterRange(val start: Int, val end: Int)

@Immutable
data class BookItem(
    val id: String,
    val title: String,
    val author: String,
    val sourceLabel: String,
    val sourceUrl: String? = null,
    val nativeKey: String? = null,
    val nativeSourceKey: String? = null,
    val sourceType: String = "local-txt", // "source" | "local-epub" | "local-txt" | "editable"
    val catalogSourceId: String? = null,
    val coverTheme: CoverTheme = CoverTheme(),
    val currentChapterIndex: Int = 1,
    val currentChapterTitle: String = "",
    val totalChapters: Int = 1,
    val readPercent: Int = 0,
    val audioReadyChapters: Int = 0,
    val hasMultiVoice: Boolean = false,
    val lastActiveText: String = "",
    val chapters: List<ChapterItem> = emptyList(),
    val cast: List<CastCharacter> = emptyList(),
    val mergedSpeakers: Map<String, String> = emptyMap(),
    val lastCastRange: ChapterRange? = null,
    val castTaskChapters: List<Int>? = null,
    val generationPaused: Boolean = false,
    val listeningChapterIndex: Int? = null,
    val coverUrl: String? = null,
    val lastReadAt: Long = 0L,
) {
    fun playableChapter(preferred: Int? = null): ChapterItem? {
        fun lookup(index: Int?) = index?.let { i -> chapters.firstOrNull { it.index == i && it.hasAudio } }
        return lookup(preferred) ?: lookup(listeningChapterIndex) ?: chapters.firstOrNull { it.hasAudio }
    }
}

@Immutable
data class BookSourceItem(
    val id: String,
    val name: String,
    val enabled: Boolean,
    val nativeKey: String,
    val hasLogin: Boolean = false,
    val paginated: Boolean = false,
    val provider: String? = null,
    val url: String? = null,
)

@Immutable
data class SearchResultItem(
    val title: String,
    val author: String,
    val url: String,
    val nativeToken: String,
    val sourceId: String,
    val sourceName: String,
    val format: String = "legado",
    val coverUrl: String? = null,
)

@Immutable
data class ReaderSettings(
    val lightPaper: String = PaperTheme.IVORY.id,
    val darkPaper: String = PaperTheme.INK.id,
    val fontSize: Int = 18,
    val lineHeight: Float = 1.82f,
    val fontFamily: String = "serif", // "serif" | "sans" | "kai"
    val margin: String = "standard", // "narrow" | "standard" | "wide"
    val indent: Boolean = true,
    val brightness: Int = 100,
    val autoScrollSpeed: Float = 1.0f,
)

@Immutable
data class ReaderBookmark(
    val id: String,
    val bookId: String,
    val chapterIndex: Int,
    val sourceChapterKey: String? = null,
    val chapterTitle: String,
    val paragraphIndex: Int,
    val excerpt: String,
    val scrollRatio: Float = 0f,
    val createdAt: String = "",
)

@Immutable
data class ReaderHighlight(
    val id: String,
    val bookId: String,
    val chapterIndex: Int,
    val sourceChapterKey: String? = null,
    val chapterTitle: String,
    val paragraphIndex: Int,
    val text: String,
    val startOffset: Int? = null,
    val endOffset: Int? = null,
    val createdAt: String = "",
)

@Immutable
data class GlobalVoiceBinding(
    val roleName: String,
    val narrator: Boolean,
    val voice: VoiceAlternative,
)

@Immutable
data class VoiceLibrary(
    val imported: List<VoiceAlternative> = emptyList(),
    val globalBindings: List<GlobalVoiceBinding> = emptyList(),
)

@Immutable
data class AISettingsState(
    val source: String = "none", // "saved" | "none"
    val chatModel: String = "openai/gpt-6.2-sol",
    val speechModel: String = "fish-audio/s3-pro:free",
) {
    val configured: Boolean get() = source == "saved"
}

@Immutable
data class PlaybackSnapshot(
    val bookId: String? = null,
    val chapterIndex: Int = 1,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isPlaying: Boolean = false,
    val isAudible: Boolean = false,
    val speed: Float = 1.0f,
    val sleepTimer: String = "关闭",
    val activeCueText: String? = null,
    val activeSpeakerName: String? = null,
    val errorMessage: String? = null,
)

@Immutable
data class SynthesisTaskSnapshot(
    val id: String,
    val bookId: String,
    val bookTitle: String,
    val chapterIndex: Int,
    val chapterTitle: String,
    val status: String, // "generating" | "queued" | "ready" | "failed"
    val percent: Int = 0,
    val errorMessage: String? = null,
    val bookPaused: Boolean = false,
)

@Immutable
data class AppPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val glassClarity: GlassClarityPreset = GlassClarityPreset.BALANCED,
    val floatingSubtitles: Boolean = false,
    val floatingSubtitleFontSp: Float = 17f,
    val floatingSubtitleLines: Int = 3,
    val floatingSubtitleOpacity: Float = 0.58f,
    val floatingSubtitleShowSpeaker: Boolean = false,
    val floatingSubtitleLocked: Boolean = true,
)

sealed interface NavRoute {
    data object Main : NavRoute
    data class Reader(val bookId: String) : NavRoute
    data class Player(val bookId: String) : NavRoute
    data class BookDetail(val bookId: String) : NavRoute
    data class BookSearch(val initialQuery: String = "", val sourceId: String? = null) : NavRoute
    data object Sources : NavRoute
    data class CastStudio(val bookId: String) : NavRoute
    data object SynthesisTasks : NavRoute
    data class EditBook(val bookId: String? = null) : NavRoute
    data object AISettings : NavRoute
    data object VoiceLibrary : NavRoute
    data class VoicePicker(val bookId: String, val roleId: String) : NavRoute
    data class VoiceGroup(val groupKey: String, val title: String) : NavRoute
    data object Appearance : NavRoute
    data object FloatingSubtitleSettings : NavRoute
    data object DataBackup : NavRoute
}
