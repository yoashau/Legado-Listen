// SPDX-License-Identifier: GPL-3.0-only
package io.legado.app.inkaura.ui

import androidx.compose.ui.unit.dp
import io.legado.app.inkaura.model.AudioSegment
import io.legado.app.inkaura.model.BookItem
import io.legado.app.inkaura.model.CastCharacter
import io.legado.app.inkaura.model.ChapterItem
import io.legado.app.inkaura.model.ChapterRange
import io.legado.app.inkaura.model.DialogueCue
import io.legado.app.inkaura.model.PartialAudio
import io.legado.app.inkaura.model.VoiceAlternative
import io.legado.app.inkaura.state.SharedPassage
import io.legado.app.inkaura.state.findSharedPassage
import io.legado.app.inkaura.state.withoutCompletedTasks
import io.legado.app.inkaura.ui.components.RangeEnd
import io.legado.app.inkaura.ui.components.ReaderFlow
import io.legado.app.inkaura.ui.components.ReadingAnchor
import io.legado.app.inkaura.ui.components.audioBands
import io.legado.app.inkaura.ui.components.chapterAt
import io.legado.app.inkaura.ui.components.chapterFraction
import io.legado.app.inkaura.ui.components.chapterPercent
import io.legado.app.inkaura.ui.components.clampTo
import io.legado.app.inkaura.ui.components.findChapters
import io.legado.app.inkaura.ui.components.findInBook
import io.legado.app.inkaura.ui.components.lineAt
import io.legado.app.inkaura.ui.components.move
import io.legado.app.inkaura.ui.components.nearestBound
import io.legado.app.inkaura.ui.components.rangePresets
import io.legado.app.inkaura.ui.screens.filterCast
import io.legado.app.inkaura.ui.screens.filterVoiceAlternatives
import io.legado.app.inkaura.ui.theme.PageMetrics
import org.junit.Assert.*
import org.junit.Test

class ReaderUiTest {
    @Test fun progressTracksTheTopParagraphAndResetsAtTheNextHeading() {
        assertEquals(0, chapterPercent(4, 0, 0.5f, false))
        assertEquals(25, chapterPercent(4, 2, 0f, false))
        assertEquals(75, chapterPercent(1, 1, 0.75f, false))
        assertEquals(100, chapterPercent(4, 4, 1f, false))
        assertEquals(100, chapterPercent(1, 0, 0f, true))
        assertNull(chapterPercent(0, 1, 0f, true))
    }

    @Test fun sharedExcerptMustIdentifyOneParagraph() {
        val excerpt = "天色暗下来，远处亮起了第一盏灯。"
        val book = BookItem("book", "归途", "作者", "TXT", chapters = listOf(
            ChapterItem(2, "夜", paragraphs = listOf("序", "后来，$excerpt")),
        ))
        assertEquals(SharedPassage("book", 2, 2), findSharedPassage(listOf(book), "《归途》\n$excerpt\nhttps://example.org"))
        assertNull(findSharedPassage(listOf(book), "https://example.org"))
        assertNull(findSharedPassage(listOf(book), "远处"))
        assertNull(findSharedPassage(listOf(book, book.copy(id = "other")), excerpt))
    }

    @Test fun continuousFlowHasNoGapBetweenTheLastLineAndNextHeading() {
        val chapters = (1..2601).map { i -> ChapterItem(i, "第${i}章", paragraphs = List(i % 7 + 1) { "正文" }) }
        val flow = ReaderFlow(chapters)
        var row = 0
        chapters.forEach { ch ->
            for (item in 0..ch.paragraphs!!.size) {
                val anchor = ReadingAnchor(ch.index, item)
                assertEquals(anchor, flow.at(row))
                assertEquals(row++, flow.position(ch.index, item))
                assertEquals(anchor, ReadingAnchor.fromKey(anchor.key))
            }
        }
        assertEquals(row, flow.size)
        assertEquals(ReadingAnchor(2601, 5), flow.at(flow.size - 1))
    }

    @Test fun loadingAPreviousChapterKeepsTheVisibleParagraphKey() {
        val first = ChapterItem(1, "在线")
        val second = ChapterItem(2, "缓存", paragraphs = listOf("甲", "乙"))
        val original = ReaderFlow(listOf(first, second))
        val before = original.at(original.position(2, 2))
        val updated = ReaderFlow(listOf(first.copy(paragraphs = List(800) { "正文" }), second))
        val newIndex = updated.position(before.chapter, before.item)
        assertEquals(803, newIndex)
        assertEquals(before.key, updated.at(newIndex).key)
        assertEquals(ReadingAnchor(1, 800), updated.at(updated.position(2, 0) - 1))
        assertEquals(newIndex, updated.position(2, 100))
    }

    @Test fun cueOnlyChaptersAndUnloadedChaptersKeepDistinctRows() {
        val audio = ChapterItem(1, "有声", cues = listOf(DialogueCue(0.0, 1.0, "a", text = "白塔")))
        val pending = ChapterItem(2, "空")
        val flow = ReaderFlow(listOf(audio, pending))
        assertEquals("白塔", audio.lineAt(0))
        assertNull(pending.lineAt(0))
        assertEquals(ReadingAnchor(1, 1), flow.at(1))
        assertEquals(ReadingAnchor(2, 0), flow.at(2))
        assertEquals(ReadingAnchor(2, 1), flow.at(3))
        assertEquals(2, flow.position(2, 50))
    }

    @Test fun presetsAreUniqueAndNeverClaimMoreThanTheBookContains() {
        for (total in listOf(1, 2, 3, 4, 5, 6, 100, 2601)) {
            for (current in listOf(1, 2, total - 1, total, total + 1)) {
                val presets = rangePresets(current, total)
                val values = presets.map { it.second }
                assertEquals(values.size, values.distinct().size)
                assertTrue(ChapterRange(1, total) in values)
                presets.forEach { (name, range) ->
                    assertTrue(range.start in 1..range.end && range.end <= total)
                    val size = mapOf("本章" to 1, "三章" to 3, "五章" to 5, "全书" to total)
                    assertEquals(size.getValue(name), range.end - range.start + 1)
                }
            }
        }
    }

    @Test fun oneChapterHandleSplitsEitherWay() {
        val range = ChapterRange(99, 99)
        assertEquals(RangeEnd.START, range.nearestBound(99f, -1f))
        assertEquals(RangeEnd.END, range.nearestBound(99f, 1f))
        assertEquals(ChapterRange(1, 99), range.move(RangeEnd.START, 1))
        assertEquals(ChapterRange(99, 2601), range.move(RangeEnd.END, 2601))
        assertEquals(ChapterRange(75, 75), range.move(RangeEnd.END, 75))
        assertEquals(ChapterRange(101, 101), range.move(RangeEnd.START, 101))
    }

    @Test fun storedRangeSurvivesShorterCatalog() {
        assertEquals(ChapterRange(30, 30), ChapterRange(90, 99).clampTo(30))
        assertEquals(ChapterRange(1, 1), ChapterRange(-1, 0).clampTo(0))
        assertEquals(ChapterRange(4, 4), ChapterRange(4, 2).clampTo(100))
    }

    @Test fun railMapsFullExtentWithoutRoundingLoss() {
        for (total in listOf(1, 100, 2601, 10000)) {
            assertEquals(1, chapterAt(-1f, total))
            assertEquals(total, chapterAt(1.1f, total))
            for (chapter in 1..total) assertEquals(chapter, chapterAt(chapterFraction(chapter, total), total))
        }
    }

    @Test fun audioBandsDoNotBridgeMissingChapters() {
        val chapters = (1..100).map { i ->
            ChapterItem(i, "段落", audioKey = if (i in 1..12 || i in 45..66 || i == 100) "$i" else null)
        }
        assertEquals(listOf(1..12, 45..66, 100..100), audioBands(chapters))
        assertTrue(audioBands(emptyList()).isEmpty())
    }

    @Test fun numberFilterTargetsOnlyExactChapter() {
        val chapters = (1..2601).map { ChapterItem(it, "第${it}章 归途") }
        assertEquals(100, findChapters(chapters, " 100 ").single().index)
        assertEquals(2088, findChapters(chapters, "2088").single().index)
        assertEquals(2601, findChapters(chapters, "归途").size)
        assertTrue(findChapters(chapters, "0").isEmpty())
    }

    @Test fun searchJumpsToMatchingParagraphNotPreviousItem() {
        val chapters = listOf(
            ChapterItem(1, "启程", paragraphs = listOf("序", "岸边", "海".repeat(600) + "潮汐")),
            ChapterItem(2, "潮汐"),
        )
        val matches = findInBook(chapters, "潮汐")
        assertEquals(listOf(3, 0), matches.map { it.item })
        assertTrue(matches.first().snippet.orEmpty().contains("潮汐"))
        assertNull(matches.last().snippet)
        assertTrue(findInBook(chapters, " ").isEmpty())
    }

    @Test fun pickerLooksThroughWorksAliasesAndStyles() {
        val voices = listOf(VoiceAlternative("one", "星河", "温柔", work = "海岸", aliases = listOf("STAR")))
        listOf("星", " 温柔 ", "海岸", "star").forEach { query ->
            assertEquals(voices, filterVoiceAlternatives(voices, query))
        }
        assertTrue(filterVoiceAlternatives(voices, "missing").isEmpty())
    }

    @Test fun smallBooksStillExposeWholeBookPreset() {
        assertEquals(listOf("本章"), rangePresets(1, 1).map { it.first })
        assertEquals(listOf("本章", "全书"), rangePresets(1, 3).map { it.first })
        assertEquals(listOf("本章", "三章", "全书"), rangePresets(1, 5).map { it.first })
    }

    @Test fun findRoleByAliasVoiceAndDescriptionEvenInLongCast() {
        val last = CastCharacter("200", "星河", aliases = "Star", voiceName = "听风", roleLabel = "绘图员")
        val roles = List(199) { CastCharacter(it.toString(), "旅客$it") } + last
        listOf("河", "star", " 听风 ", "绘图").forEach { text ->
            assertEquals(listOf(last), filterCast(roles, text))
        }
        assertEquals(roles, filterCast(roles, " "))
        assertTrue(filterCast(roles, "unknown").isEmpty())
    }

    @Test fun miniPlayerAndFullPlayerPreferTheSamePlayableChapter() {
        val chapters = listOf(
            ChapterItem(1, "未配音"),
            ChapterItem(5, "已配音", audioKey = "5"),
            ChapterItem(7, "正在合成", partialAudio = PartialAudio(
                "plan", listOf(AudioSegment(0.0, 4.0, "0", text = "春日", pcmKey = "sample")),
            )),
        )
        val book = BookItem("book", "标题", "作者", "TXT", chapters = chapters, listeningChapterIndex = 7)
        assertEquals(7, book.playableChapter()?.index)
        assertEquals(7, book.playableChapter(1)?.index)
        assertEquals(5, book.playableChapter(5)?.index)
        assertEquals(5, book.copy(listeningChapterIndex = 99).playableChapter()?.index)
        assertNull(book.copy(chapters = chapters.take(1), hasMultiVoice = true).playableChapter())
    }

    @Test fun clearingFinishedTasksPreservesRetryTargetsAndCastProgress() {
        val chapters = listOf(
            ChapterItem(1, "完成", status = "ready", audioKey = "1", generationScheduled = true),
            ChapterItem(2, "失败", status = "failed", generationError = "网络中断"),
            ChapterItem(3, "等待", status = "queued", generationScheduled = true),
        )
        val book = BookItem(
            "book", "标题", "作者", "TXT", chapters = chapters,
            castTaskChapters = listOf(1, 2, 3), lastCastRange = ChapterRange(1, 3),
        )
        val result = book.withoutCompletedTasks()
        assertEquals(listOf(2, 3), result.castTaskChapters)
        assertFalse(result.chapters.first().generationScheduled)
        assertTrue(result.chapters.first().hasAudio)
        assertEquals(chapters.drop(1), result.chapters.drop(1))
        assertEquals(book.lastCastRange, result.lastCastRange)
        assertSame(result, result.withoutCompletedTasks())
    }

    @Test fun layoutScalesWithWidth() {
        val widths = listOf(320, 359, 360, 390, 600, 720).map { PageMetrics.forWidth(it.dp) }
        assertEquals(listOf(14, 14, 18, 20, 28, 28).map { it.dp }, widths.map { it.gutter })
        assertTrue(widths[0].compact)
        assertFalse(widths.last().compact)
    }
}
