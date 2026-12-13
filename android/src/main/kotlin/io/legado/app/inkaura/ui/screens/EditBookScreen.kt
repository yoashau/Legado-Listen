// SPDX-License-Identifier: GPL-3.0-only
package io.legado.app.inkaura.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.legado.app.inkaura.state.LegadoAppState
import io.legado.app.inkaura.ui.components.ConfirmDialog
import io.legado.app.inkaura.ui.components.SectionTitle
import io.legado.app.inkaura.ui.glass.FullScreenTopBar
import io.legado.app.inkaura.ui.glass.GallerySurfaceCard
import io.legado.app.inkaura.ui.glass.GalleryTextField
import io.legado.app.inkaura.ui.glass.GlassActionPill
import io.legado.app.inkaura.ui.glass.GlassIconButton
import io.legado.app.inkaura.ui.glass.LiquidGlassOrbButton
import io.legado.app.inkaura.ui.glass.verticalFadingEdge
import io.legado.app.inkaura.ui.theme.LocalLegadoColors
import io.legado.app.inkaura.ui.theme.LocalPageMetrics

private class EditableChapterDraft(title: String, body: String) {
    val key = java.util.UUID.randomUUID().toString()
    var title by mutableStateOf(title)
    var body by mutableStateOf(body)
}

@Composable
internal fun EditBookScreen(
    appState: LegadoAppState,
    bookId: String?,
) {
    val colors = LocalLegadoColors.current
    val existing = remember(bookId) { bookId?.let { id -> appState.books.firstOrNull { it.id == id } } }

    val metrics = LocalPageMetrics.current
    var removeChapter by remember { mutableStateOf<EditableChapterDraft?>(null) }
    var confirmExit by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var author by remember { mutableStateOf(existing?.author ?: "") }
    val chapters = remember(existing) {
        mutableStateListOf<EditableChapterDraft>().apply {
            if (existing != null && existing.chapters.isNotEmpty()) {
                existing.chapters.forEach { ch ->
                    add(EditableChapterDraft(ch.title, ch.paragraphs.orEmpty().joinToString("\n\n")))
                }
            } else {
                add(EditableChapterDraft("第 1 章", ""))
            }
        }
    }

    fun close() {
        val original = existing?.chapters.orEmpty()
        val changed = title != existing?.title.orEmpty() || author != existing?.author.orEmpty() ||
            chapters.size != original.size.coerceAtLeast(1) || chapters.withIndex().any { (i, draft) ->
                val chapter = original.getOrNull(i)
                draft.title != (chapter?.title ?: "第 1 章") ||
                    draft.body != chapter?.paragraphs.orEmpty().joinToString("\n\n")
            }
        if (changed) confirmExit = true else appState.popBack()
    }
    BackHandler(enabled = !confirmExit && removeChapter == null) { close() }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        FullScreenTopBar(
            title = if (existing == null) "新建书稿" else "编辑书稿",
            onBack = ::close,
            trailing = {
                LiquidGlassOrbButton(
                    icon = Icons.Rounded.Check,
                    contentDescription = "保存书稿",
                    tint = colors.accent,
                    onClick = {
                        val parsedChapters = chapters.mapIndexed { index, draft ->
                            val chTitle = draft.title.trim().ifBlank { "第 ${index + 1} 章" }
                            val paragraphs = draft.body.split(Regex("\\n+"))
                                .map { it.trim() }
                                .filter { it.isNotEmpty() }
                                .ifEmpty { listOf("暂无正文内容") }
                            chTitle to paragraphs
                        }
                        appState.saveEditedBook(existing?.id, title, author, parsedChapters)
                        appState.popBack()
                    },
                )
            },
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .verticalFadingEdge(topEdgeHeight = 18.dp, bottomEdgeHeight = 24.dp),
            contentPadding = metrics.listPadding,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "meta") {
                GallerySurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(metrics.inset),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        SectionTitle("基本信息")
                        GalleryTextField(
                            value = title,
                            onValueChange = { title = it },
                            placeholder = "书名",
                        )
                        GalleryTextField(
                            value = author,
                            onValueChange = { author = it },
                            placeholder = "作者（可选）",
                        )
                    }
                }
            }

            itemsIndexed(chapters, key = { _, draft -> draft.key }) { idx, draft ->
                GallerySurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(metrics.inset),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SectionTitle(if (chapters.size == 1) "章节内容" else "章节 ${idx + 1}")
                        GalleryTextField(
                            value = draft.title,
                            onValueChange = { draft.title = it },
                            placeholder = "章节标题",
                            trailing = if (chapters.size > 1) {
                                { GlassIconButton(
                                    Icons.Rounded.DeleteOutline, "删除章节",
                                    onClick = { removeChapter = draft }, tint = colors.inkSecondary,
                                ) }
                            } else null,
                        )
                        GalleryTextField(
                            value = draft.body,
                            onValueChange = { draft.body = it },
                            placeholder = "正文",
                            singleLine = false,
                            minLines = 5,
                            maxLines = 14,
                        )
                    }
                }
            }

            item(key = "add_chapter") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    GlassActionPill(
                        label = "新增章节",
                        icon = Icons.Rounded.Add,
                        onClick = { chapters.add(EditableChapterDraft("第 ${chapters.size + 1} 章", "")) },
                    )
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
    removeChapter?.let { chapter ->
        ConfirmDialog("删除章节", "确定删除「${chapter.title.ifBlank { "未命名章节" }}」？", "删除", { removeChapter = null }) {
            chapters.remove(chapter)
            removeChapter = null
        }
    }
    if (confirmExit) {
        ConfirmDialog("放弃修改", "尚有未保存的内容，确定离开？", "放弃", { confirmExit = false }) {
            confirmExit = false
            appState.popBack()
        }
    }
}
