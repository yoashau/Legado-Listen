// SPDX-License-Identifier: GPL-3.0-only
package io.legado.app.inkaura.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.legado.app.inkaura.model.BookItem
import io.legado.app.inkaura.model.NavRoute
import io.legado.app.inkaura.state.LegadoAppState
import io.legado.app.inkaura.ui.components.ActionMenu
import io.legado.app.inkaura.ui.components.BookPosterCover
import io.legado.app.inkaura.ui.components.DialogActionRow
import io.legado.app.inkaura.ui.components.GalleryEmpty
import io.legado.app.inkaura.ui.components.PrimaryList
import io.legado.app.inkaura.ui.components.RemoveBookDialog
import io.legado.app.inkaura.ui.components.RowDivider
import io.legado.app.inkaura.ui.components.glassRows
import io.legado.app.inkaura.ui.glass.GlassActionPill
import io.legado.app.inkaura.ui.glass.LiquidGlassOrbButton
import io.legado.app.inkaura.ui.glass.LiquidGlassRefreshIndicator
import io.legado.app.inkaura.ui.theme.LocalLegadoColors
import io.legado.app.inkaura.ui.theme.LocalPageMetrics

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BookshelfScreen(
    appState: LegadoAppState,
    bottomInsetPadding: Dp,
) {
    val books = remember(appState.books) { appState.books.sortedByDescending { it.lastReadAt } }
    val heroBook = appState.activeBook
    var showAddMenu by remember { mutableStateOf(false) }
    var actionTargetBook by remember { mutableStateOf<BookItem?>(null) }

    var removeTarget by remember { mutableStateOf<BookItem?>(null) }
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val shortWindow = LocalConfiguration.current.screenHeightDp < 400
        val columns = when {
            shortWindow && maxWidth >= 640.dp -> 6
            shortWindow && maxWidth >= 520.dp -> 5
            maxWidth < 320.dp || (maxWidth < 360.dp && LocalDensity.current.fontScale > 1.4f) -> 2
            maxWidth < 500.dp -> 3
            maxWidth < 640.dp -> 4
            maxWidth < 760.dp -> 5
            else -> 6
        }
        val gap = if (LocalPageMetrics.current.compact) 10.dp else 14.dp
        val sectionGroups = remember(books) {
            val specs = listOf(
                "source" to "在线书源",
                "local" to "本地书籍",
                "editable" to "自建书稿",
            )
            val buckets = linkedMapOf<String, MutableList<BookItem>>()
            books.forEach { book ->
                val key = when {
                    book.sourceType == "editable" -> "editable"
                    book.sourceType == "source" -> "source"
                    else -> "local"
                }
                buckets.getOrPut(key) { mutableListOf() }.add(book)
            }
            specs.withIndex().mapNotNull { (priority, spec) ->
                val items = buckets[spec.first]?.toList() ?: return@mapNotNull null
                Triple(priority, spec, items)
            }.sortedWith(
                compareByDescending<Triple<Int, Pair<String, String>, List<BookItem>>> {
                    it.third.maxOfOrNull { book -> book.lastReadAt } ?: 0L
                }.thenBy { it.first },
            ).map { (_, spec, items) -> spec to items }
        }
        val pullState = rememberPullToRefreshState()

        PullToRefreshBox(
            isRefreshing = appState.isRefreshingShelf,
            onRefresh = { appState.refreshShelfCatalogs() },
            state = pullState,
            indicator = {
                LiquidGlassRefreshIndicator(
                    state = pullState,
                    isRefreshing = appState.isRefreshingShelf,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 14.dp),
                )
            },
            modifier = Modifier.fillMaxSize(),
        ) {
            PrimaryList("书架", bottomInsetPadding, actions = {
                LiquidGlassOrbButton(
                    Icons.Rounded.Search, "搜书",
                    onClick = { appState.navigateTo(NavRoute.BookSearch()) },
                )
                LiquidGlassOrbButton(Icons.Rounded.Add, "添加书籍", onClick = { showAddMenu = true })
            }) {
                if (books.isEmpty()) {
                    item {
                        GalleryEmpty(Icons.Rounded.AutoStories, "暂无藏书", Modifier.padding(top = 22.dp)) {
                            GlassActionPill(
                                "添加书籍", onClick = { showAddMenu = true }, primary = true,
                            )
                        }
                    }
                }
                sectionGroups.forEach { (spec, sectionBooks) ->
                    val (sectionKey, title) = spec
                    val rows = sectionBooks.chunked(columns)
                    glassRows(
                        rows, key = { row -> "$sectionKey:${row.first().id}" }, title = title, divided = false,
                    ) { rowBooks ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = LocalPageMetrics.current.inset)
                                .padding(top = if (rowBooks === rows.first()) 9.dp else 0.dp, bottom = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(gap),
                        ) {
                            for (index in 0 until columns) {
                                val book = rowBooks.getOrNull(index)
                                if (book != null) {
                                    PosterBookTile(
                                        book = book,
                                        isActive = book.id == heroBook?.id,
                                        onClick = {
                                            if (book.chapters.isNotEmpty()) {
                                                appState.openReader(book.id)
                                            } else {
                                                appState.navigateTo(NavRoute.BookDetail(book.id))
                                            }
                                        },
                                        onLongPress = { actionTargetBook = book },
                                        modifier = Modifier.weight(1f),
                                    )
                                } else {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

        }
    }

    if (showAddMenu) {
        ActionMenu("添加书籍", { showAddMenu = false }) {
            DialogActionRow(
                icon = Icons.Rounded.FileOpen,
                title = "导入书籍",
                disclosure = true,
                onClick = {
                    showAddMenu = false
                    appState.importLocalBookFile()
                },
            )
            RowDivider(32.dp)
            DialogActionRow(
                icon = Icons.Rounded.Search,
                title = "搜索书籍",
                disclosure = true,
                onClick = {
                    showAddMenu = false
                    appState.navigateTo(NavRoute.BookSearch())
                },
            )
            RowDivider(32.dp)
            DialogActionRow(
                icon = Icons.Rounded.Edit,
                title = "新建书稿",
                disclosure = true,
                onClick = {
                    showAddMenu = false
                    appState.navigateTo(NavRoute.EditBook())
                },
            )
        }
    }

    actionTargetBook?.let { target ->
        ActionMenu(target.title, { actionTargetBook = null }, target.author) {
            DialogActionRow(
                icon = Icons.Rounded.Info,
                title = "书籍详情",
                disclosure = true,
                onClick = {
                    actionTargetBook = null
                    appState.navigateTo(NavRoute.BookDetail(target.id))
                },
            )
            RowDivider(32.dp)
            DialogActionRow(
                icon = Icons.Rounded.GraphicEq,
                title = "配音设置",
                disclosure = true,
                onClick = {
                    actionTargetBook = null
                    appState.navigateTo(NavRoute.CastStudio(target.id))
                },
            )
            if (!target.nativeKey.isNullOrBlank()) {
                RowDivider(32.dp)
                DialogActionRow(
                    icon = Icons.Rounded.Refresh,
                    title = "刷新目录",
                    onClick = {
                        actionTargetBook = null
                        appState.refreshBookCatalog(target.id)
                    },
                )
            }
            if (target.sourceType == "editable") {
                RowDivider(32.dp)
                DialogActionRow(
                    icon = Icons.Rounded.Edit,
                    title = "编辑书稿",
                    disclosure = true,
                    onClick = {
                        actionTargetBook = null
                        appState.navigateTo(NavRoute.EditBook(target.id))
                    },
                )
            }
            RowDivider(32.dp)
            DialogActionRow(
                icon = Icons.Rounded.DeleteOutline,
                title = "移出书架",
                tintDanger = true,
                onClick = {
                    actionTargetBook = null
                    removeTarget = target
                },
            )
        }
    }
    removeTarget?.let { target ->
        RemoveBookDialog(target.title, { removeTarget = null }) {
            removeTarget = null
            appState.deleteBook(target.id)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PosterBookTile(
    book: BookItem,
    isActive: Boolean,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLegadoColors.current
    Column(
        modifier = modifier
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
                onLongClick = onLongPress,
            ),
    ) {
        BookPosterCover(
            book = book,
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 14.dp,
            compact = true,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = book.title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
            color = if (isActive) colors.accent else colors.inkPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = if (book.totalChapters > 0) "${book.currentChapterIndex}/${book.totalChapters} 章" else book.author,
            style = MaterialTheme.typography.bodySmall,
            color = colors.inkTertiary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
