// SPDX-License-Identifier: GPL-3.0-only
package io.legado.app.inkaura.ui.components

import io.legado.app.inkaura.model.ChapterItem

// One heading and N paragraphs per chapter. Offsets are per chapter, never per paragraph.
// A missing chapter occupies one extra slot until the source provides its text.
internal class ReaderFlow(private val chapters: List<ChapterItem>) {
    private val starts = IntArray(chapters.size)
    val size: Int

    init {
        var count = 0
        chapters.forEachIndexed { i, chapter ->
            starts[i] = count
            count += 1 + chapter.lineCount.coerceAtLeast(1)
        }
        size = count
    }

    fun position(chapter: Int, item: Int): Int {
        val i = chapters.binarySearchBy(chapter) { it.index }
        if (i < 0) return 0
        return starts[i] + item.coerceIn(0, chapters[i].lineCount)
    }

    fun at(position: Int): ReadingAnchor {
        val found = starts.binarySearch(position)
        val i = if (found >= 0) found else -found - 2
        return ReadingAnchor(chapters[i].index, position - starts[i])
    }
}

internal val ChapterItem.lineCount: Int
    get() = paragraphs?.size?.takeIf { it > 0 } ?: cues.orEmpty().size

internal fun ChapterItem.lineAt(index: Int): String? =
    paragraphs?.getOrNull(index) ?: cues?.getOrNull(index)?.text

internal data class ReadingAnchor(val chapter: Int, val item: Int) {
    val key: Long get() = (chapter.toLong() shl 32) or item.toLong()

    companion object {
        fun fromKey(key: Long) = ReadingAnchor((key ushr 32).toInt(), key.toInt())
    }
}
