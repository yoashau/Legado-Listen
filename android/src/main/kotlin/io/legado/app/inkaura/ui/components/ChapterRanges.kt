// SPDX-License-Identifier: GPL-3.0-only
package io.legado.app.inkaura.ui.components

import io.legado.app.inkaura.model.ChapterItem
import io.legado.app.inkaura.model.ChapterRange
import kotlin.math.roundToInt

internal enum class RangeEnd { START, END }

internal fun ChapterRange.clampTo(total: Int): ChapterRange {
    val last = total.coerceAtLeast(1)
    val first = start.coerceIn(1, last)
    return ChapterRange(first, end.coerceIn(first, last))
}

internal fun ChapterRange.move(bound: RangeEnd, index: Int): ChapterRange = when (bound) {
    RangeEnd.START -> ChapterRange(index, maxOf(end, index))
    RangeEnd.END -> ChapterRange(minOf(start, index), index)
}

internal fun rangePresets(current: Int, total: Int): List<Pair<String, ChapterRange>> {
    val last = total.coerceAtLeast(1)
    val first = current.coerceIn(1, last)
    return buildList {
        add("本章" to ChapterRange(first, first))
        if (last > 3 && last - first >= 2) add("三章" to ChapterRange(first, first + 2))
        if (last > 5 && last - first >= 4) add("五章" to ChapterRange(first, first + 4))
        if (last > 1) add("全书" to ChapterRange(1, last))
    }
}

internal fun chapterAt(ratio: Float, total: Int): Int =
    1 + (ratio.coerceIn(0f, 1f) * (total - 1).coerceAtLeast(0)).roundToInt()

internal fun chapterFraction(index: Int, total: Int): Float =
    if (total <= 1) 0.5f else ((index - 1).toFloat() / (total - 1)).coerceIn(0f, 1f)

// If the two endpoints share the same pixel the initial direction separates them.
internal fun ChapterRange.nearestBound(chapter: Float, direction: Float): RangeEnd {
    val middle = (start + end) / 2f
    return when {
        chapter < middle -> RangeEnd.START
        chapter > middle -> RangeEnd.END
        direction < 0 -> RangeEnd.START
        else -> RangeEnd.END
    }
}

internal fun audioBands(chapters: List<ChapterItem>): List<IntRange> = buildList {
    var first = 0
    var last = 0
    for (chapter in chapters) {
        if (!chapter.hasAudio) continue
        if (first == 0 || last + 1 != chapter.index) {
            if (first != 0) add(first..last)
            first = chapter.index
        }
        last = chapter.index
    }
    if (first != 0) add(first..last)
}

internal fun findChapters(chapters: List<ChapterItem>, text: String): List<ChapterItem> {
    val query = text.trim()
    if (query.isEmpty()) return chapters
    val number = query.toIntOrNull()
    return if (number != null) chapters.filter { it.index == number }
    else chapters.filter { it.title.contains(query, ignoreCase = true) }
}

internal data class ReaderMatch(val chapter: Int, val item: Int, val title: String, val snippet: String?)

// Reader item 0 is the heading. Paragraphs start at item 1, as do saved scroll positions.
internal fun findInBook(chapters: List<ChapterItem>, term: String): List<ReaderMatch> {
    val query = term.trim().ifEmpty { return emptyList() }
    val number = query.toIntOrNull()
    return chapters.mapNotNull { chapter ->
        val index = chapter.paragraphs?.indexOfFirst { it.contains(query, ignoreCase = true) } ?: -1
        if (index < 0 && chapter.index != number && !chapter.title.contains(query, ignoreCase = true)) return@mapNotNull null
        val snippet = chapter.paragraphs?.getOrNull(index)?.let { paragraph ->
            val start = (paragraph.indexOf(query, ignoreCase = true) - 22).coerceAtLeast(0)
            if (start > 0) "…" + paragraph.drop(start).take(110) else paragraph.take(110)
        }
        ReaderMatch(chapter.index, index + 1, chapter.title, snippet)
    }
}
