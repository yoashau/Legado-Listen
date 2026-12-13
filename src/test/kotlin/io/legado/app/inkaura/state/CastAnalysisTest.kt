// SPDX-License-Identifier: GPL-3.0-only
package io.legado.app.inkaura.state

import io.legado.app.inkaura.data.JsonCodec
import io.legado.app.inkaura.model.AudioSegment
import io.legado.app.inkaura.model.DialogueCue
import io.legado.app.inkaura.model.PartialAudio
import io.legado.app.inkaura.model.BookItem
import io.legado.app.inkaura.model.CastCharacter
import io.legado.app.inkaura.model.ChapterItem
import io.legado.app.inkaura.model.VoiceAlternative
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class CastAnalysisTest {
    private val book = BookItem("book", "测试", "作者", "本地")
    private val voices = listOf(VoiceAlternative("v", "测试声线", ""))
    private val load: suspend (ChapterItem) -> List<String> = { it.paragraphs.orEmpty() }

    @Test fun allHundredChaptersReachModelIncludingLateDialogue() = runBlocking {
        val chapters = (1..100).map { i ->
            ChapterItem(i, "第${i}章", paragraphs = (1..40).map { "段落 $i-$it " + "甲".repeat(60) } + "角色$i 说：“晚安。”")
        }
        var saved = chapters
        val received = mutableListOf<String>()
        scanCastBatches(chapters, load, { false }) { batch ->
            val request = castRequest(book, batch, voices)
            val input = request.body.getString("input")
            assertTrue(input.length <= 45000)
            val data = JSONObject(input).getJSONArray("chapters")
            for (i in 0 until data.length()) received.add(data.getJSONObject(i).getString("text"))
            saved = checkpointCast(saved, batch)
        }
        assertEquals(chapters.map { it.paragraphs!!.joinToString("\n") }, received)
        assertTrue(saved.all { it.castIdentified })
    }

    @Test fun pauseResumesInsideLongParagraphAfterReload() = runBlocking {
        val text = "文".repeat(6999) + "😄" + "长".repeat(15000) + "最后一句"
        var chapters = listOf(ChapterItem(1, "第一章", paragraphs = listOf(text)))
        val received = StringBuilder()
        var paused = false
        scanCastBatches(chapters, load, { paused }) { batch ->
            received.append(batch.single().text)
            assertFalse(received.last().isHighSurrogate())
            chapters = checkpointCast(chapters, batch)
            paused = true
        }
        chapters = chapters.map { JsonCodec.decodeChapter(JsonCodec.encodeChapter(it)) }
        assertFalse(chapters.single().castIdentified)
        assertEquals(received.length, chapters.single().castOffset)
        scanCastBatches(chapters, load, { false }) { batch ->
            received.append(batch.single().text)
            chapters = checkpointCast(chapters, batch)
        }
        assertEquals(text, received.toString())
        assertTrue(chapters.single().castIdentified)
        assertEquals(0, chapters.single().castOffset)
    }

    @Test fun skipVerifiedChaptersOnlyAndNeverMarkUnreadableOnes() = runBlocking {
        val legacy = JsonCodec.decodeChapter(JSONObject().put("index", 1).put("castIdentified", true))
        val verified = JsonCodec.decodeChapter(JsonCodec.encodeChapter(ChapterItem(2, "第二章", castRoleIds = emptyList())))
        val chapters = listOf(legacy, verified, ChapterItem(3, "空章"), ChapterItem(4, "末章"))
        var saved = chapters
        val loaded = mutableListOf<Int>()
        scanCastBatches(chapters, {
            loaded += it.index
            if (it.index == 3) emptyList() else listOf("台词")
        }, { false }) { batch -> saved = checkpointCast(saved, batch) }
        assertEquals(listOf(1, 3, 4), loaded)
        assertEquals(listOf(true, true, false, true), saved.map { it.castIdentified })
    }

    @Test fun aliasesDoNotReplaceLocksOrManualVoices() {
        val locked = CastCharacter("a", "沈云", aliases = "阿云", voiceId = "custom", locked = true, voiceLock = "lock")
        val manual = CastCharacter("b", "林风", voiceId = "manual")
        val part = CastPart(ChapterItem(1, "相遇"), "云姐又名阿云。林风说：“快来！”", 0)
        val speakers = parseSpeakers("""{"characters":[{"name":"阿云","aliases":["云姐","虚构别名"]},
            {"name":"云姐"},{"name":"林风"},{"name":"旁白"},{"name":"小白"},{"name":"小白"}]}""", listOf(part))
        val cast = mergeCast(listOf(locked, manual), speakers) { CastCharacter("c", it.name) }.roles
        assertEquals(listOf("沈云", "林风", "小白"), cast.map { it.name })
        assertEquals(locked.copy(aliases = "阿云 / 云姐"), cast.first())
        assertEquals(manual, cast[1])
    }

    @Test fun commonTitlesAndChapterExtrasCannotMergeDistinctPeople() {
        val extra = CastCharacter("guard", "侍卫", localChapter = 1)
        val speakers = listOf("赵文", "周明", "郭平").map {
            IdentifiedSpeaker(it, listOf("老师", "侍卫"), "", "v", setOf(1))
        }
        val merged = mergeCast(listOf(extra), speakers) { CastCharacter(it.name, it.name) }.roles
        assertEquals(listOf("侍卫", "赵文", "周明", "郭平"), merged.map { it.name })
        assertTrue(merged.all { it.aliases == null })
    }

    @Test fun laterBatchUsesKnownCastAndOnlySendsOutstandingChapters() = runBlocking {
        val chapters = (1..100).map { ChapterItem(it, "第${it}章", castRoleIds = if (it < 99) emptyList() else null, paragraphs = listOf("小林说：“请进。”")) }
        val cast = listOf(CastCharacter("lin", "林青", aliases = "小林"))
        val seen = mutableListOf<Int>()
        scanCastBatches(chapters, load, { false }) { batch ->
            val request = castRequest(book.copy(cast = cast), batch, voices)
            val input = JSONObject(request.body.getString("input"))
            assertEquals("林青", input.getJSONArray("known").getJSONObject(0).getString("name"))
            seen.addAll(batch.map { it.chapter.index })
        }
        assertEquals(listOf(99, 100), seen)
    }

    @Test fun invalidModelResultDoesNotAdvancePastLastGoodBatch() = runBlocking {
        var saved = (1..3).map { ChapterItem(it, "章$it", paragraphs = listOf("甲".repeat(5000))) }
        val result = runCatching {
            scanCastBatches(saved, load, { false }) { batch ->
                parseSpeakers(if (batch.first().chapter.index == 1) """{"characters":[]}""" else "{}", batch)
                saved = checkpointCast(saved, batch)
            }
        }
        assertTrue(result.isFailure)
        assertEquals(listOf(true, false, false), saved.map { it.castIdentified })
    }

    @Test fun multiChapterBatchKeepsRepeatedSpeakersAndAliasesInTheRightChapters() {
        val parts = listOf(5, 7, 8).map { CastPart(ChapterItem(it, "章$it"), "小林和小白", 0) }
        val speakers = parseSpeakers("""{"characters":[{"name":"小林","chapters":[5,7]},
            {"name":"小白","chapters":[7]}]}""", parts)
        val narrator = CastCharacter("n", "旁白", roleType = "narrator")
        val lin = CastCharacter("l", "林青", aliases = "小林", locked = true)
        val merged = mergeCast(listOf(narrator, lin, CastCharacter("other", "其他角色")), speakers) {
            CastCharacter("b", it.name)
        }
        val chapters = checkpointCast(parts.map { it.chapter }, parts, merged.byChapter).map {
            JsonCodec.decodeChapter(JsonCodec.encodeChapter(it, stripAudio = true))
        }
        fun selected(vararg indices: Int) = castForChapters(merged.roles, chapters.filter { it.index in indices }, emptyMap())
        assertEquals(listOf(narrator, lin), selected(5))
        assertEquals(listOf("n", "l", "b"), selected(5, 7).map { it.id })
        assertEquals(listOf(narrator), selected(8))
        assertTrue(chapters.last().castIdentified)
        assertFalse(ChapterItem(9, "未识别").castIdentified)
    }

    @Test fun invalidOrMissingChapterMembershipCannotPolluteASharedBatch() {
        val parts = listOf(7, 9).map { CastPart(ChapterItem(it, "章"), "角色", 0) }
        for (value in listOf("null", "[]", "[7,8]", "[7.5]")) {
            assertTrue(runCatching {
                parseSpeakers("""{"characters":[{"name":"林青","chapters":$value}]}""", parts)
            }.isFailure)
        }
    }

    @Test fun pausedLongChapterAccumulatesSpeakersAndRescanReplacesThem() {
        val ch = ChapterItem(4, "长章节")
        fun checkpoint(item: ChapterItem, offset: Int, vararg ids: String) =
            checkpointCast(listOf(item), listOf(CastPart(item, "片段", offset)), mapOf(4 to ids.toSet())).single()
        val partial = JsonCodec.decodeChapter(JsonCodec.encodeChapter(checkpoint(ch, 5000, "a")))
        assertFalse(partial.castIdentified)
        val done = checkpoint(partial, 0, "b", "a")
        assertEquals(listOf("a", "b"), done.castRoleIds)
        assertTrue(done.castIdentified)
        assertEquals(listOf("c"), checkpoint(done, 0, "c").castRoleIds)
    }

    @Test fun chapterCastIncludesAudioAndLocalSpeakersOnlyInTheirOwnRange() {
        val roles = listOf("a", "b", "c").map { CastCharacter(it, it) } +
            CastCharacter("local", "侍卫", localChapter = 3)
        val chapter = ChapterItem(3, "三",
            cues = listOf(DialogueCue(0.0, 1.0, "old", text = "甲")),
            partialAudio = PartialAudio("plan", listOf(AudioSegment(1.0, 2.0, "b", text = "乙", pcmKey = "pcm"))))
        assertEquals(listOf("a", "b", "local"),
            castForChapters(roles, listOf(chapter), mapOf("old" to "a")).map { it.id })
        assertTrue(castForChapters(roles, listOf(ChapterItem(4, "四")), emptyMap()).isEmpty())
    }

    @Test fun everyBundledVoiceHasAGenderAndDescriptionsAreOptional() {
        val catalog = JSONObject(java.io.File("src/main/assets/voiceCatalog.json").readText())
        for (provider in listOf("fish-audio", "google")) {
            val entries = catalog.getJSONArray(provider)
            for (i in 0 until entries.length()) {
                val voice = JsonCodec.decodeVoice(entries.getJSONObject(i))
                assertTrue(voice.name, voice.gender in setOf("女声", "男声", "中性"))
            }
        }
    }
}
