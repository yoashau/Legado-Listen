// SPDX-License-Identifier: GPL-3.0-only
package io.legado.app.inkaura.ui.screens

import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Public
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.legado.app.inkaura.model.BookSourceItem
import io.legado.app.inkaura.state.LegadoAppState
import io.legado.app.inkaura.ui.components.ActionMenu
import io.legado.app.inkaura.ui.components.ConfirmDialog
import io.legado.app.inkaura.ui.components.DialogActionRow
import io.legado.app.inkaura.ui.components.GalleryEmpty
import io.legado.app.inkaura.ui.components.ImportDialog
import io.legado.app.inkaura.ui.components.NavigationRow
import io.legado.app.inkaura.ui.components.RowDivider
import io.legado.app.inkaura.ui.components.glassRows
import io.legado.app.inkaura.ui.glass.FullScreenTopBar
import io.legado.app.inkaura.ui.glass.GalleryTextField
import io.legado.app.inkaura.ui.glass.GlassActionPill
import io.legado.app.inkaura.ui.glass.GlassSwitch
import io.legado.app.inkaura.ui.glass.LiquidGlassOrbButton
import io.legado.app.inkaura.ui.glass.verticalFadingEdge
import io.legado.app.inkaura.ui.theme.LocalPageMetrics
import kotlinx.coroutines.launch

@Composable
internal fun SourcesScreen(appState: LegadoAppState) {
    val scope = rememberCoroutineScope()
    var showImportDialog by remember { mutableStateOf(false) }
    var importMode by remember { mutableIntStateOf(0) } // 0 = URL, 1 = JSON
    var importText by remember { mutableStateOf("") }
    var importing by remember { mutableStateOf(false) }
    var actionTargetSource by remember { mutableStateOf<BookSourceItem?>(null) }

    var removeTarget by remember { mutableStateOf<BookSourceItem?>(null) }
    val metrics = LocalPageMetrics.current
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        FullScreenTopBar("书源管理", { appState.popBack() }, trailing = {
            LiquidGlassOrbButton(Icons.Rounded.Add, "导入书源", { showImportDialog = true })
        })
        LazyColumn(
            Modifier.fillMaxSize().verticalFadingEdge(14.dp, 24.dp),
            contentPadding = metrics.listPadding,
        ) {
            if (appState.sources.isEmpty()) {
                item {
                    GalleryEmpty(Icons.Rounded.Public, "暂无书源") {
                        GlassActionPill("导入书源", { showImportDialog = true }, primary = true)
                    }
                }
            }
            glassRows(appState.sources, key = { it.id }, indent = 46.dp) { src ->
                val host = remember(src.nativeKey) { extractSourceHost(src.nativeKey) }
                val suffix = when {
                    src.provider == "pixiv" -> if (appState.pixivStatus == "signed-in") "已登录" else "未登录"
                    src.hasLogin -> "可登录"
                    src.paginated -> "分页规则"
                    else -> ""
                }
                NavigationRow(
                    Icons.Rounded.Public, src.name, { actionTargetSource = src },
                    subtitle = listOf(host, suffix).filter(String::isNotBlank).joinToString(" · "),
                ) {
                    GlassSwitch(
                        checked = src.enabled,
                        onCheckedChange = { appState.toggleSource(src.nativeKey, it) },
                        modifier = Modifier.semantics { contentDescription = src.name },
                    )
                }
            }
        }
    }

    actionTargetSource?.let { src ->
        val hostLabel = remember(src.nativeKey) { extractSourceHost(src.nativeKey) }
        val supportsLogin = src.provider == "pixiv" || src.hasLogin
        val loggedIn = src.provider == "pixiv" && appState.pixivStatus == "signed-in"
        ActionMenu(src.name, { actionTargetSource = null }, hostLabel) {
            if (supportsLogin) {
                DialogActionRow(
                    icon = if (loggedIn) Icons.AutoMirrored.Rounded.Logout else Icons.AutoMirrored.Rounded.Login,
                    title = if (loggedIn) "退出登录" else "账号登录",
                    onClick = {
                        actionTargetSource = null
                        if (loggedIn) appState.logoutSource(src.nativeKey)
                        else appState.loginSource(src.nativeKey)
                    },
                )
                RowDivider(32.dp)
            }
            DialogActionRow(
                icon = Icons.Rounded.PowerSettingsNew,
                title = if (src.enabled) "停用书源" else "启用书源",
                onClick = {
                    actionTargetSource = null
                    appState.toggleSource(src.nativeKey, !src.enabled)
                },
            )
            RowDivider(32.dp)
            DialogActionRow(
                icon = Icons.Rounded.DeleteOutline,
                title = "删除书源",
                tintDanger = true,
                onClick = {
                    actionTargetSource = null
                    removeTarget = src
                },
            )
        }
    }

    removeTarget?.let { src ->
        ConfirmDialog("删除书源", "确定删除「${src.name}」？", "删除", { removeTarget = null }) {
            removeTarget = null
            appState.removeSource(src.nativeKey)
        }
    }

    if (showImportDialog) {
        ImportDialog(
            title = "导入书源", modes = listOf("链接", "文本"),
            selection = importMode, onMode = { importMode = it },
            onFile = {
                showImportDialog = false
                appState.importSourceFromFile()
            },
            onDismiss = { showImportDialog = false },
            confirm = "导入", busy = importing, valid = importText.isNotBlank(),
            onConfirm = {
                importing = true
                scope.launch {
                    val result = if (importMode == 0) appState.importSourceByUrl(importText)
                    else appState.importSourceByRaw(importText)
                    importing = false
                    result.onSuccess { count ->
                        appState.showToast("已导入 $count 个书源")
                        importText = ""
                        showImportDialog = false
                    }.onFailure { appState.showToast(it.message ?: "导入失败") }
                }
            },
        ) {
            GalleryTextField(
                value = importText, onValueChange = { importText = it },
                placeholder = if (importMode == 0) "书源链接" else "书源 JSON",
                singleLine = importMode == 0, minLines = if (importMode == 0) 1 else 4,
                enabled = !importing,
            )
        }
    }
}

private fun extractSourceHost(nativeKey: String): String =
    runCatching { Uri.parse(nativeKey).host?.removePrefix("www.") }
        .getOrNull()
        ?.takeIf { it.isNotBlank() }
        ?: "书源规则"
