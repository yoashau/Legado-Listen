// SPDX-License-Identifier: GPL-3.0-only
package io.legado.app.inkaura.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.legado.app.inkaura.ReaderServiceException
import io.legado.app.inkaura.data.LocalBookImporter
import io.legado.app.inkaura.model.NavRoute
import io.legado.app.inkaura.model.SearchResultItem
import io.legado.app.inkaura.state.LegadoAppState
import io.legado.app.inkaura.ui.components.DialogTitle
import io.legado.app.inkaura.ui.components.GalleryEmpty
import io.legado.app.inkaura.ui.components.NavigationRow
import io.legado.app.inkaura.ui.components.PosterArtworkFrame
import io.legado.app.inkaura.ui.components.RowDivider
import io.legado.app.inkaura.ui.components.glassRows
import io.legado.app.inkaura.ui.components.rememberBookCoverBitmap
import io.legado.app.inkaura.ui.glass.FullScreenTopBar
import io.legado.app.inkaura.ui.glass.GallerySurfaceCard
import io.legado.app.inkaura.ui.glass.GalleryTextField
import io.legado.app.inkaura.ui.glass.GlassActionPill
import io.legado.app.inkaura.ui.glass.GlassDialog
import io.legado.app.inkaura.ui.glass.GlassTextButton
import io.legado.app.inkaura.ui.glass.LiquidGlassOrbButton
import io.legado.app.inkaura.ui.glass.liquidGlassInset
import io.legado.app.inkaura.ui.glass.verticalFadingEdge
import io.legado.app.inkaura.ui.theme.LocalLegadoColors
import io.legado.app.inkaura.ui.theme.LocalPageMetrics
import kotlinx.coroutines.launch

// Retained only while the search is on the stack. Results can contain large provider tokens.
internal class BookSearchSession(route: NavRoute.BookSearch) {
    var source by mutableStateOf(route.sourceId)
    var query by mutableStateOf(route.initialQuery)
    var results by mutableStateOf<List<SearchResultItem>>(emptyList())
    var searched by mutableStateOf("")
    var page by mutableIntStateOf(0)
    var needsLogin by mutableStateOf(false)
}

@Composable
internal fun BookSearchScreen(appState: LegadoAppState, search: BookSearchSession) {
    val colors = LocalLegadoColors.current
    val metrics = LocalPageMetrics.current
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val list = rememberLazyListState()
    val enabled = remember(appState.sources) { appState.sources.filter { it.enabled } }
    val origins = remember(enabled) { enabled.associate { it.id to it.nativeKey } }
    val shelf = remember(appState.books) { appState.books.associateBy { it.nativeKey } }
    var searching by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    var addingUrl by remember { mutableStateOf<String?>(null) }
    val source = enabled.find { it.id == search.source }

    fun runSearch(targetPage: Int = 1) {
        val query = search.query.trim()
        if (query.isBlank() || searching) return
        focus.clearFocus()
        val targets = source?.let { listOf(it) } ?: enabled
        if (targets.isEmpty()) {
            appState.showToast("请先启用书源")
            return
        }
        searching = true
        search.needsLogin = false
        if (targetPage == 1) search.results = emptyList()
        scope.launch {
            val collected = mutableListOf<SearchResultItem>()
            var lastError: Throwable? = null
            for (src in targets) {
                appState.searchSourceBooks(src, query, targetPage)
                    .onSuccess { collected.addAll(it) }
                    .onFailure {
                        lastError = it
                        if ((it as? ReaderServiceException)?.code == "pixiv-login-required") {
                            appState.refreshSources()
                            search.needsLogin = true
                        }
                    }
            }
            search.results = (search.results + collected).distinctBy { it.nativeToken }
            search.searched = query
            search.page = targetPage
            searching = false
            if (targetPage == 1) list.scrollToItem(0)
            if (collected.isEmpty() && !search.needsLogin && lastError != null) {
                appState.showToast(lastError.message?.takeIf { it.isNotBlank() } ?: "搜索失败")
            }
        }
    }
    LaunchedEffect(search) {
        if (search.query.isNotBlank() && search.page == 0) runSearch()
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        FullScreenTopBar(
            title = "搜索书籍", subtitle = source?.name ?: "全部书源",
            onBack = { appState.popBack() },
            trailing = {
                LiquidGlassOrbButton(Icons.Rounded.FilterList, "选择书源", {
                    if (!searching) {
                        focus.clearFocus()
                        if (enabled.isEmpty()) appState.navigateTo(NavRoute.Sources) else picking = true
                    }
                })
            },
        )
        GalleryTextField(
            value = search.query, onValueChange = { search.query = it }, enabled = !searching,
            placeholder = "书名或作者", modifier = Modifier.padding(horizontal = metrics.gutter, vertical = 10.dp),
            leadingIcon = Icons.Rounded.Search, autoFocus = search.query.isBlank() && enabled.isNotEmpty(),
            onImeAction = { runSearch() },
            trailing = {
                if (searching) CircularProgressIndicator(
                    Modifier.padding(horizontal = 12.dp).size(18.dp), color = colors.accent, strokeWidth = 2.dp,
                )
                else GlassTextButton("搜索", { runSearch() }, enabled = search.query.isNotBlank())
            },
        )
        LazyColumn(
            Modifier.fillMaxSize().verticalFadingEdge(12.dp, 20.dp),
            state = list, contentPadding = metrics.listPadding,
        ) {
            if (enabled.isEmpty()) {
                item {
                    GalleryEmpty(Icons.Rounded.Public, "暂无可用书源") {
                        GlassActionPill("书源管理", { appState.navigateTo(NavRoute.Sources) }, primary = true)
                    }
                }
            } else if (search.needsLogin && appState.pixivStatus != "signed-in") {
                enabled.find { it.provider == "pixiv" }?.let { pixiv ->
                    item {
                        GallerySurfaceCard(Modifier.padding(bottom = 12.dp)) {
                            NavigationRow(Icons.Rounded.Public, pixiv.name, { appState.loginSource(pixiv.nativeKey) }) {
                                GlassActionPill("登录", { appState.loginSource(pixiv.nativeKey) })
                            }
                        }
                    }
                }
            } else if (search.results.isEmpty() && search.page > 0 && !searching) {
                item { GalleryEmpty(Icons.Rounded.Search, "未找到书籍") }
            }
            glassRows(search.results, key = { "result:${it.nativeToken}" }, indent = 56.dp) { item ->
                val inShelf = shelf[item.url]
                val isAdding = addingUrl == item.url
                val sourceOrigin = origins[item.sourceId]
                val coverBitmap = rememberBookCoverBitmap(
                    coverUrl = item.coverUrl,
                    sourceOrigin = sourceOrigin,
                    targetWidth = 240,
                    targetHeight = 340,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = metrics.inset, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PosterArtworkFrame(
                        title = item.title,
                        author = item.author,
                        sourceLabel = item.sourceName,
                        coverTheme = LocalBookImporter.themeForSeed(item.title),
                        coverBitmap = coverBitmap,
                        modifier = Modifier.width(44.dp),
                        cornerRadius = 8.dp,
                        compact = true,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.inkPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${item.author} · ${item.sourceName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    if (inShelf != null) {
                        GlassActionPill(
                            label = "阅读",
                            icon = Icons.Rounded.AutoStories,
                            onClick = { appState.openReader(inShelf.id) },
                        )
                    } else {
                        GlassActionPill(
                            label = if (isAdding) "添加中…" else "添加",
                            icon = if (isAdding) null else Icons.Rounded.Add,
                            primary = true,
                            enabled = addingUrl == null,
                            onClick = {
                                addingUrl = item.url
                                scope.launch {
                                    appState.addSearchResultToShelf(item)
                                        .onSuccess { addedBook ->
                                            appState.showToast("已加入 ${addedBook.title}")
                                            appState.navigateTo(NavRoute.BookDetail(addedBook.id))
                                        }
                                        .onFailure { appState.showToast(it.message ?: "加入失败") }
                                    addingUrl = null
                                }
                            },
                        )
                    }
                }
            }
            if (search.results.isNotEmpty() && !searching && search.searched == search.query.trim()) {
                item {
                    GlassActionPill("加载更多", { runSearch(search.page + 1) }, Modifier.fillMaxWidth().padding(vertical = 12.dp))
                }
            }
        }
    }
    if (picking) {
        GlassDialog({ picking = false }) {
            DialogTitle("选择书源")
            val panel = RoundedCornerShape(18.dp)
            LazyColumn(
                Modifier.fillMaxWidth().heightIn(max = 360.dp)
                    .liquidGlassInset(panel).clip(panel).verticalFadingEdge(8.dp, 10.dp),
            ) {
                items(enabled.size + 1) { i ->
                    val entry = enabled.getOrNull(i - 1)
                    if (i != 0) RowDivider(46.dp)
                    NavigationRow(Icons.Rounded.Public, entry?.name ?: "全部书源", {
                        if (entry?.id != search.source) {
                            search.source = entry?.id
                            search.results = emptyList()
                            search.page = 0
                            search.needsLogin = false
                        }
                        picking = false
                    }) {
                        if (entry?.id == source?.id) Icon(Icons.Rounded.Check, "已选", tint = colors.accent, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}
