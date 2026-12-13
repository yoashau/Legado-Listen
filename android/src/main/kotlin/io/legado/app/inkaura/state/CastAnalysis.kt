// SPDX-License-Identifier: GPL-3.0-only
package io.legado.app.inkaura.state

import io.legado.app.inkaura.model.CastCharacter
import io.legado.app.inkaura.model.ChapterItem
import io.legado.app.inkaura.model.ChapterRange
import java.text.Normalizer

internal data class CastAnalysisProgress(
    val range: ChapterRange,
    val added: Int = 0,
    val pausing: Boolean = false,
)

internal data class CastPart(
    val chapter: ChapterItem,
    val text: String,
    val nextOffset: Int,
    val before: String = "",
    val after: String = "",
)

private const val BATCH_SIZE = 7000
private val breakChars = charArrayOf('\n', '。', '！', '？', '”')

private fun String.safeBoundary(index: Int): Int =
    if (index in 1 until length && this[index - 1].isHighSurrogate()) index - 1 else index

// Keep normal chapters together. A long chapter can resume at the last accepted boundary.
internal suspend fun scanCastBatches(
    chapters: List<ChapterItem>,
    load: suspend (ChapterItem) -> List<String>,
    shouldPause: () -> Boolean,
    analyze: suspend (List<CastPart>) -> Unit,
) {
    val batch = mutableListOf<CastPart>()
    var size = 0
    suspend fun flush() {
        if (batch.isEmpty() || shouldPause()) return
        analyze(batch.toList())
        batch.clear()
        size = 0
    }

    for (chapter in chapters) {
        if (shouldPause()) return
        if (chapter.castIdentified) continue
        val text = load(chapter).joinToString("\n")
        if (text.isBlank()) continue
        var start = chapter.castOffset.takeIf { it in 0 until text.length } ?: 0
        if (size + text.length - start > BATCH_SIZE) flush()
        while (start < text.length) {
            if (shouldPause()) return
            var end = minOf(start + BATCH_SIZE, text.length)
            if (end < text.length) {
                val boundary = text.lastIndexOfAny(breakChars, end - 1)
                if (boundary >= start + BATCH_SIZE / 2) end = boundary + 1
                end = text.safeBoundary(end)
            }
            batch += CastPart(
                chapter, text.substring(start, end), if (end == text.length) 0 else end,
                text.substring(text.safeBoundary(maxOf(0, start - 160)), start),
                text.substring(end, text.safeBoundary(minOf(text.length, end + 160))),
            )
            size += end - start
            start = end
            if (start < text.length || size >= BATCH_SIZE || batch.size >= 24) flush()
        }
    }
    flush()
}

internal data class IdentifiedSpeaker(
    val name: String,
    val aliases: List<String>,
    val description: String,
    val voiceId: String,
    val chapters: Set<Int>,
)

// Match the exclusions for shared titles in rollingCasting.ts.
private val sharedTitles = setOf(
    "队长", "小姐", "少爷", "大人", "少女", "男人", "女人", "先生", "女士", "长老",
    "侍卫", "佣人", "卫兵", "路人", "将军", "老师", "哥哥", "姐姐",
)
private val aliasSeparator = Regex("[/、，,]+")
private val whitespace = Regex("\\s+")
private fun String.nameKey() = Normalizer.normalize(this, Normalizer.Form.NFKC).lowercase().replace(whitespace, "")
internal fun CastCharacter.aliasNames() = aliases.orEmpty().split(aliasSeparator).map { it.trim() }.filter { it.isNotEmpty() }

internal data class CastMerge(
    val roles: List<CastCharacter>,
    val byChapter: Map<Int, Set<String>>,
)

internal fun mergeCast(
    cast: List<CastCharacter>,
    speakers: List<IdentifiedSpeaker>,
    create: (IdentifiedSpeaker) -> CastCharacter,
): CastMerge {
    val byChapter = mutableMapOf<Int, MutableSet<String>>()
    val roles = cast.toMutableList()
    val byName = mutableMapOf<String, MutableSet<Int>>()
    val byAlias = mutableMapOf<String, MutableSet<Int>>()
    fun indexRole(index: Int, role: CastCharacter) {
        if (role.roleType == "narrator" || role.localChapter != null) return
        byName.getOrPut(role.name.nameKey()) { mutableSetOf() }.add(index)
        for (alias in role.aliasNames()) {
            if (alias !in sharedTitles) byAlias.getOrPut(alias.nameKey()) { mutableSetOf() }.add(index)
        }
    }
    roles.forEachIndexed(::indexRole)
    for (speaker in speakers) {
        val key = speaker.name.nameKey()
        val exact = byName[key].orEmpty()
        if (exact.size > 1) continue
        val aliases = speaker.aliases.filterNot { it in sharedTitles }
        val match = exact.singleOrNull() ?: (byAlias[key].orEmpty() +
            aliases.flatMap { byName[it.nameKey()].orEmpty() }).singleOrNull()
        val index = match ?: roles.size
        val role = if (match == null) create(speaker) else roles[match]
        val additions = (aliases + speaker.name).filter { alias ->
            val name = alias.nameKey()
            name != role.name.nameKey() && name !in byName && name !in byAlias && alias !in sharedTitles
        }
        val merged = if (additions.isEmpty()) role else role.copy(
            aliases = (role.aliasNames() + additions).distinctBy { it.nameKey() }.joinToString(" / "),
        )
        if (match == null) roles.add(merged) else roles[match] = merged
        indexRole(index, merged)
        for (chapter in speaker.chapters) byChapter.getOrPut(chapter) { mutableSetOf() }.add(merged.id)
    }
    return CastMerge(roles, byChapter)
}

internal fun checkpointCast(
    chapters: List<ChapterItem>,
    batch: List<CastPart>,
    byChapter: Map<Int, Set<String>> = emptyMap(),
): List<ChapterItem> {
    val parts = batch.associateBy { it.chapter.index }.toMutableMap()
    val updated = chapters.map { chapter ->
        val part = parts.remove(chapter.index) ?: return@map chapter
        check(chapter.title == part.chapter.title && chapter.sourceKey == part.chapter.sourceKey &&
            (part.chapter.paragraphs == null || chapter.paragraphs == part.chapter.paragraphs)) {
            "章节内容有变化，请重新选择章节"
        }
        val previous = if (chapter.castOffset > 0) chapter.castRoleIds.orEmpty() else emptyList()
        chapter.copy(
            castRoleIds = (previous + byChapter[chapter.index].orEmpty()).distinct(),
            castOffset = part.nextOffset,
        )
    }
    check(parts.isEmpty()) { "章节目录有变化，请重新选择章节" }
    return updated
}

internal fun castForChapters(
    cast: List<CastCharacter>,
    chapters: List<ChapterItem>,
    mergedSpeakers: Map<String, String>,
): List<CastCharacter> {
    val indices = chapters.mapTo(mutableSetOf()) { it.index }
    val ids = mutableSetOf<String>()
    for (chapter in chapters) {
        ids.addAll(chapter.castRoleIds.orEmpty())
        chapter.cues?.forEach { ids.add(it.characterId) }
        chapter.partialAudio?.segments?.forEach { ids.add(it.characterId) }
    }
    val speakers = if (mergedSpeakers.isEmpty()) ids else ids.mapTo(mutableSetOf()) { id ->
        var current = id
        val visited = mutableSetOf<String>()
        while (visited.add(current)) current = mergedSpeakers[current] ?: break
        current
    }
    return cast.filter { role ->
        role.roleType == "narrator" || role.id in speakers || role.localChapter in indices
    }
}
