// SPDX-License-Identifier: GPL-3.0-only
package io.legado.app.inkaura.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import io.legado.app.inkaura.state.LegadoAppState
import io.legado.app.inkaura.ui.components.ConfirmDialog
import io.legado.app.inkaura.ui.components.NavigationRow
import io.legado.app.inkaura.ui.components.SectionTitle
import io.legado.app.inkaura.ui.glass.FullScreenTopBar
import io.legado.app.inkaura.ui.glass.GallerySurfaceCard
import io.legado.app.inkaura.ui.glass.GalleryTextField
import io.legado.app.inkaura.ui.glass.GlassActionPill
import io.legado.app.inkaura.ui.glass.GlassIconButton
import io.legado.app.inkaura.ui.glass.GlassSegments
import io.legado.app.inkaura.ui.glass.GlassTextButton
import io.legado.app.inkaura.ui.glass.LiquidGlassOrbButton
import io.legado.app.inkaura.ui.glass.verticalFadingEdge
import io.legado.app.inkaura.ui.theme.LocalPageMetrics
import kotlinx.coroutines.launch

@Composable
internal fun SettingsPage(
    title: String,
    appState: LegadoAppState,
    actions: @Composable BoxScope.() -> Unit = {},
    content: LazyListScope.() -> Unit,
) {
    val metrics = LocalPageMetrics.current
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        FullScreenTopBar(title, { appState.popBack() }, trailing = actions)
        LazyColumn(
            Modifier.fillMaxSize().verticalFadingEdge(14.dp, 24.dp),
            contentPadding = metrics.listPadding,
            verticalArrangement = Arrangement.spacedBy(16.dp), content = content,
        )
    }
}

@Composable
internal fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    GallerySurfaceCard(Modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().padding(LocalPageMetrics.current.inset),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            content = content,
        )
    }
}

@Composable
internal fun PresetSetting(title: String, labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionTitle(title)
        GlassSegments(labels, selected, onSelect)
    }
}

@Composable
internal fun DataBackupScreen(appState: LegadoAppState) {
    val cacheMb = String.format("%.1f MB", appState.audioCacheBytes / (1024f * 1024f))
    var confirmClear by remember { mutableStateOf(false) }
    SettingsPage("备份与缓存", appState) {
        item {
            SettingsCard {
                SectionTitle("书架数据")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassActionPill(
                        "导入备份", { appState.importLibraryBackup() }, Modifier.weight(1f),
                        icon = Icons.Rounded.Download,
                    )
                    GlassActionPill(
                        "导出备份", { appState.exportLibraryBackup() }, Modifier.weight(1f),
                        icon = Icons.Rounded.Upload, primary = true,
                    )
                }
            }
        }
        item {
            GallerySurfaceCard(Modifier.fillMaxWidth()) {
                NavigationRow(
                    Icons.Rounded.DeleteOutline, "清理音频缓存",
                    onClick = { confirmClear = true }, value = cacheMb,
                )
            }
        }
    }
    if (confirmClear) {
        ConfirmDialog(
            "清理缓存", "将删除全部已合成音频。", "清理", { confirmClear = false },
        ) {
            confirmClear = false
            appState.clearAudioCache()
        }
    }
}

@Composable
internal fun AISettingsScreen(appState: LegadoAppState) {
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val saved = appState.aiSettings
    // Never persist a draft credential in a Bundle.
    var keyInput by remember { mutableStateOf("") }
    var chat by remember(saved.chatModel) { mutableStateOf(saved.chatModel) }
    var speech by remember(saved.speechModel) { mutableStateOf(saved.speechModel) }
    var running by remember { mutableStateOf<String?>(null) }
    var clearKey by remember { mutableStateOf(false) }
    var restore by remember { mutableStateOf(false) }
    val changed = keyInput.isNotBlank() || chat.trim() != saved.chatModel || speech.trim() != saved.speechModel
    val canSave = changed && running == null && chat.isNotBlank() && speech.isNotBlank()

    fun test(service: String, model: String) {
        focus.clearFocus()
        if (keyInput.isBlank() && !saved.configured) {
            appState.showToast("请先输入密钥")
            return
        }
        running = service
        scope.launch {
            appState.testAIService(service, keyInput, model.trim())
                .onSuccess { appState.showToast(if (service == "chat") "文本模型连接成功" else "语音模型连接成功") }
                .onFailure { appState.showToast(it.message ?: "连接失败") }
            running = null
        }
    }

    SettingsPage("模型设置", appState, actions = {
        LiquidGlassOrbButton(Icons.Rounded.Restore, "恢复默认模型", { restore = true }, enabled = running == null)
    }) {
        item {
            SettingsCard {
                SectionTitle("OpenRouter 密钥")
                GalleryTextField(
                    value = keyInput, onValueChange = { keyInput = it },
                    placeholder = if (saved.configured) "已保存" else "sk-or-v1-…",
                    leadingIcon = Icons.Rounded.Key, isPassword = true, enabled = running == null,
                    trailing = if (saved.configured) {
                        { GlassIconButton(Icons.Rounded.DeleteOutline, "清除密钥", { clearKey = true }, enabled = running == null) }
                    } else null,
                )
            }
        }
        item {
            SettingsCard {
                ModelField("文本模型", chat, { chat = it }, running == null, running == "chat") { test("chat", chat) }
                ModelField("语音模型", speech, { speech = it }, running == null, running == "speech") { test("speech", speech) }
            }
        }
        item {
            GlassActionPill(
                if (running == "save") "保存中" else "保存设置",
                primary = true, enabled = canSave, modifier = Modifier.fillMaxWidth(),
                onClick = {
                    focus.clearFocus()
                    running = "save"
                    scope.launch {
                        appState.saveAISettings(keyInput, chat, speech)
                            .onSuccess {
                                keyInput = ""
                                appState.showToast("设置已保存")
                            }
                            .onFailure { appState.showToast(it.message ?: "保存失败") }
                        running = null
                    }
                },
            )
        }
    }
    if (clearKey) {
        ConfirmDialog("清除密钥", "清除后需要重新输入密钥。", "清除", { clearKey = false }) {
            clearKey = false
            keyInput = ""
            appState.clearAIKey()
        }
    }
    if (restore) {
        ConfirmDialog(
            "恢复默认模型", "将重置文本和语音模型，保留密钥。", "恢复",
            onDismiss = { restore = false }, destructive = false,
        ) {
            restore = false
            chat = saved.chatModel
            speech = saved.speechModel
            appState.resetAIModels()
        }
    }
}

@Composable
private fun ModelField(
    title: String,
    value: String,
    onChange: (String) -> Unit,
    enabled: Boolean,
    testing: Boolean,
    onTest: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionTitle(title)
        GalleryTextField(
            value, onChange, "模型 ID", enabled = enabled,
            trailing = {
                GlassTextButton(
                    if (testing) "测试中" else "测试", onTest,
                    description = "测试$title", enabled = enabled && value.isNotBlank(),
                )
            },
        )
    }
}
