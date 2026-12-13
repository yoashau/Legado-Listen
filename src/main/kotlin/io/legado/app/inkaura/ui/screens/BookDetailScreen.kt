// SPDX-License-Identifier: GPL-3.0-only
package io.legado.app.inkaura.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.legado.app.inkaura.model.NavRoute
import io.legado.app.inkaura.state.LegadoAppState
import io.legado.app.inkaura.ui.components.BookPosterCover
import io.legado.app.inkaura.ui.components.ChapterRow
import io.legado.app.inkaura.ui.components.RemoveBookDialog
import io.legado.app.inkaura.ui.components.glassRows
import io.legado.app.inkaura.ui.glass.FullScreenTopBar
import io.legado.app.inkaura.ui.glass.GallerySurfaceCard
import io.legado.app.inkaura.ui.glass.GlassActionPill
import io.legado.app.inkaura.ui.glass.LiquidGlassOrbButton
import io.legado.app.inkaura.ui.glass.verticalFadingEdge
import io.legado.app.inkaura.ui.theme.LocalLegadoColors
import io.legado.app.inkaura.ui.theme.LocalPageMetrics

@Composable
internal fun BookDetailScreen(
    appState: LegadoAppState,
    bookId: String,
) {
    val colors = LocalLegadoColors.current
    val metrics = LocalPageMetrics.current
    val book = appState.books.firstOrNull { it.id == bookId }
    if (book == null) {
        LaunchedEffect(bookId) { if (appState.currentRoute == NavRoute.BookDetail(bookId)) appState.popBack() }
        return
    }
    var confirmDelete by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        FullScreenTopBar(
            title = "书籍详情",
            onBack = { appState.popBack() },
            trailing = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!book.nativeKey.isNullOrBlank()) {
                        LiquidGlassOrbButton(Icons.Rounded.Refresh, "刷新目录", { appState.refreshBookCatalog(book.id) })
                    }
                    if (book.sourceType == "editable") {
                        LiquidGlassOrbButton(Icons.Rounded.Edit, "编辑书稿", { appState.navigateTo(NavRoute.EditBook(book.id)) })
                    }
                    LiquidGlassOrbButton(Icons.Rounded.DeleteOutline, "移出书架", { confirmDelete = true })
                }
            },
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .verticalFadingEdge(topEdgeHeight = 18.dp, bottomEdgeHeight = 24.dp),
            contentPadding = metrics.listPadding,
        ) {
            item(key = "hero") {
                GallerySurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(metrics.inset)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            BookPosterCover(
                                book = book,
                                modifier = Modifier.width(if (metrics.compact) 84.dp else 104.dp),
                                showAudioBadge = false,
                                cornerRadius = 15.dp,
                            )
                            Spacer(Modifier.width(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = book.title,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = colors.inkPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = book.author,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.inkSecondary,
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "${book.sourceLabel} · ${book.totalChapters} 章",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.inkTertiary,
                                )
                                if (book.audioReadyChapters > 0) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "已配音 ${book.audioReadyChapters} 章",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.accent,
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            GlassActionPill(
                                "配音", { appState.navigateTo(NavRoute.CastStudio(book.id)) },
                                Modifier.weight(1f), icon = Icons.Rounded.GraphicEq,
                            )
                            GlassActionPill(
                                "阅读", { appState.openReader(book.id) },
                                Modifier.weight(1f), icon = Icons.Rounded.AutoStories, primary = true,
                            )
                        }
                    }
                }
            }
            glassRows(book.chapters, title = "目录", key = { it.index }) { chapter ->
                ChapterRow(
                    chapter, current = chapter.index == book.currentChapterIndex,
                    onSelect = { appState.openReader(book.id, chapter.index) },
                )
            }
        }
    }

    if (confirmDelete) {
        RemoveBookDialog(book.title, { confirmDelete = false }) {
            confirmDelete = false
            appState.deleteBook(book.id)
            appState.popBack()
        }
    }
}
