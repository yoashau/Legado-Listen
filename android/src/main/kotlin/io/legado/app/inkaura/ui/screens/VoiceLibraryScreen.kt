// SPDX-License-Identifier: GPL-3.0-only
package io.legado.app.inkaura.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.legado.app.inkaura.model.GlobalVoiceBinding
import io.legado.app.inkaura.model.NavRoute
import io.legado.app.inkaura.model.VoiceAlternative
import io.legado.app.inkaura.state.LegadoAppState
import io.legado.app.inkaura.ui.components.ConfirmDialog
import io.legado.app.inkaura.ui.components.FilterField
import io.legado.app.inkaura.ui.components.GalleryEmpty
import io.legado.app.inkaura.ui.components.ImportDialog
import io.legado.app.inkaura.ui.components.NavigationRow
import io.legado.app.inkaura.ui.components.glassRows
import io.legado.app.inkaura.ui.glass.FullScreenTopBar
import io.legado.app.inkaura.ui.glass.GalleryTextField
import io.legado.app.inkaura.ui.glass.GlassIconButton
import io.legado.app.inkaura.ui.glass.GlassSegments
import io.legado.app.inkaura.ui.glass.GlassToolGroup
import io.legado.app.inkaura.ui.glass.LiquidGlassOrbButton
import io.legado.app.inkaura.ui.glass.verticalFadingEdge
import io.legado.app.inkaura.ui.theme.LocalLegadoColors
import io.legado.app.inkaura.ui.theme.LocalPageMetrics
import kotlinx.coroutines.launch

@Composable
internal fun VoiceLibraryScreen(appState: LegadoAppState) {
    VoiceBrowser(appState, groupKey = null, fallbackTitle = "音色管理")
}

@Composable
internal fun VoiceGroupDetailScreen(appState: LegadoAppState, groupKey: String, fallbackTitle: String) {
    VoiceBrowser(appState, groupKey, fallbackTitle)
}

@Composable
private fun VoiceBrowser(appState: LegadoAppState, groupKey: String?, fallbackTitle: String) {
    val colors = LocalLegadoColors.current
    val metrics = LocalPageMetrics.current
    var query by rememberSaveable { mutableStateOf("") }
    var adding by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf<VoiceAlternative?>(null) }
    var unbinding by remember { mutableStateOf<GlobalVoiceBinding?>(null) }
    val library = appState.voiceLibrary
    val importedIds = remember(library) { library.imported.mapTo(HashSet()) { it.provider to it.id } }
    val groups = remember(library, appState.aiSettings.speechModel, appState.voiceCatalog) {
        buildVoiceSectionGroups(appState)
    }
    val group = groups.find { it.key == groupKey }
    val browsing = groupKey == null && query.isBlank()
    val filtered = remember(groups, groupKey, query) {
        val all = if (groupKey == null) groups.flatMap { it.voices } else group?.voices.orEmpty()
        filterVoiceAlternatives(all, query).distinctBy { it.provider to it.id }
    }
    DisposableEffect(Unit) { onDispose { appState.stopAudition() } }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        FullScreenTopBar(group?.title ?: fallbackTitle, { appState.popBack() }, trailing = {
            LiquidGlassOrbButton(Icons.Rounded.Add, "添加音色", { adding = true })
        })
        FilterField(query, { query = it }, "音色、性别、作品或风格", Modifier.padding(horizontal = metrics.gutter, vertical = 10.dp))
        if (browsing) {
            LazyColumn(
                Modifier.fillMaxSize().verticalFadingEdge(10.dp, 18.dp),
                contentPadding = PaddingValues(start = metrics.gutter, end = metrics.gutter, bottom = 18.dp),
            ) {
                if (library.globalBindings.isNotEmpty()) {
                    glassRows(library.globalBindings, title = "全局绑定", key = { "binding:${it.narrator}:${it.roleName}" }, indent = 46.dp) { binding ->
                        NavigationRow(
                            Icons.Rounded.GraphicEq, if (binding.narrator) "旁白" else binding.roleName,
                            onClick = { appState.auditionVoice(binding.voice) }, subtitle = binding.voice.name,
                        ) {
                            GlassIconButton(Icons.Rounded.DeleteOutline, "解绑", { unbinding = binding }, tint = colors.inkSecondary)
                        }
                    }
                }
                VoiceGroupCategory.entries.forEach { category ->
                    val entries = groups.filter { it.category == category }
                    if (entries.isNotEmpty()) {
                        val title = if (category == VoiceGroupCategory.IMPORTED) "导入音色" else "内置音色"
                        glassRows(entries, title = title, key = { "group:${it.key}" }, indent = 46.dp) { entry ->
                            val icon = when {
                                entry.key == "fish-audio" -> Icons.Rounded.Waves
                                entry.key == "google" -> Icons.Rounded.AutoAwesome
                                entry.isWorkGroup -> Icons.Rounded.GraphicEq
                                else -> Icons.Rounded.Tune
                            }
                            NavigationRow(
                                icon, entry.title,
                                onClick = { appState.navigateTo(NavRoute.VoiceGroup(entry.key, entry.title)) },
                                value = if (entry.isActiveProvider) "当前 · ${entry.voices.size}" else entry.voices.size.toString(),
                                highlightValue = entry.isActiveProvider,
                            )
                        }
                    }
                }
            }
        } else if (filtered.isEmpty()) {
            GalleryEmpty(
                Icons.Rounded.GraphicEq, if (query.isBlank()) "暂无音色" else "未找到音色",
                Modifier.padding(metrics.listPadding),
            )
        } else {
            VoiceList(filtered, query) { voice ->
                VoiceRowContent(
                    voice = voice, showWorkPrefix = group?.isWorkGroup != true,
                    isAuditioning = appState.auditioningVoiceId == voice.id,
                    onAudition = { appState.auditionVoice(voice) },
                    onDelete = if ((voice.provider to voice.id) in importedIds) ({ removing = voice }) else null,
                )
            }
        }
    }
    if (adding) {
        AddVoiceGlassDialog(appState, if (group?.isWorkGroup == true) group.title else "", { adding = false })
    }
    removing?.let { voice ->
        ConfirmDialog("移除音色", "确定移除「${voice.name}」？", "移除", { removing = null }) {
            removing = null
            appState.removeImportedVoice(voice.id)
        }
    }
    unbinding?.let { binding ->
        val role = if (binding.narrator) "旁白" else binding.roleName
        ConfirmDialog("解除绑定", "解除「$role」与「${binding.voice.name}」的绑定？", "解绑", { unbinding = null }) {
            unbinding = null
            appState.removeGlobalVoiceBinding(binding.roleName, binding.narrator)
        }
    }
}

@Composable
internal fun VoiceList(
    voices: List<VoiceAlternative>,
    query: String,
    row: @Composable (VoiceAlternative) -> Unit,
) {
    val metrics = LocalPageMetrics.current
    key(query) {
        LazyColumn(Modifier.fillMaxSize().verticalFadingEdge(14.dp, 22.dp), contentPadding = metrics.listPadding) {
            glassRows(voices, key = { "${it.provider}:${it.id}" }, content = row)
        }
    }
}

@Composable
private fun AddVoiceGlassDialog(
    appState: LegadoAppState,
    initialWork: String,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var addMode by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf("") }
    var remoteId by remember { mutableStateOf("") }
    var work by remember(initialWork) { mutableStateOf(initialWork) }
    var gender by remember { mutableStateOf("女声") }
    var style by remember { mutableStateOf("") }
    var importInput by remember { mutableStateOf("") }
    var importing by remember { mutableStateOf(false) }

    val genders = listOf("女声", "男声", "中性")
    ImportDialog(
        title = "添加音色", modes = listOf("手动", "链接或文本"),
        selection = addMode, onMode = { addMode = it }, busy = importing,
        onFile = { appState.importVoicesFromFile { onDismiss() } },
        onDismiss = onDismiss, confirm = if (addMode == 0) "添加" else "导入",
        valid = if (addMode == 0) name.isNotBlank() && remoteId.isNotBlank() else importInput.isNotBlank(),
        onConfirm = {
            if (addMode == 0) {
                if (appState.addCustomFishVoice(name, remoteId, work, gender, style)) onDismiss()
            } else {
                importing = true
                scope.launch {
                    val result = appState.importVoicesFromTextOrUrl(importInput)
                    importing = false
                    result.onSuccess {
                        appState.showToast(appState.formatVoiceImportToast(it))
                        onDismiss()
                    }.onFailure { appState.showToast(it.message ?: "导入失败") }
                }
            }
        },
    ) {
        if (addMode == 0) {
            GalleryTextField(name, { name = it }, "音色名称")
            GalleryTextField(remoteId, { remoteId = it }, "Fish Audio 模型 ID")
            GalleryTextField(work, { work = it }, "作品（可选）")
            GlassSegments(genders, genders.indexOf(gender), { gender = genders[it] })
            GalleryTextField(style, { style = it }, "风格（可选）")
        } else {
            GalleryTextField(
                importInput, { importInput = it }, "音色包或 HttpTTS 链接、JSON",
                singleLine = false, minLines = 4, enabled = !importing,
            )
        }
    }
}

@Composable
internal fun VoiceRowContent(
    voice: VoiceAlternative,
    showWorkPrefix: Boolean,
    isAuditioning: Boolean,
    onAudition: () -> Unit,
    onDelete: (() -> Unit)? = null,
    selected: Boolean = false,
    onSelect: (() -> Unit)? = null,
) {
    val colors = LocalLegadoColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect ?: onAudition)
            .padding(start = LocalPageMetrics.current.inset, end = 10.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            val title = if (showWorkPrefix && !voice.work.isNullOrBlank()) {
                "${voice.work} · ${voice.name}"
            } else {
                voice.name
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                color = if (isAuditioning || selected) colors.accent else colors.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val subtitle = listOfNotNull(
                voice.gender,
                voice.styleSummary.takeIf { it.isNotBlank() },
            ).joinToString(" · ")
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        if (selected) {
            Icon(Icons.Rounded.Check, "当前音色", tint = colors.accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
        }
        if (onDelete != null) {
            GlassToolGroup {
                GlassIconButton(Icons.AutoMirrored.Rounded.VolumeUp, "试听", onAudition, grouped = true, busy = isAuditioning)
                GlassIconButton(Icons.Rounded.DeleteOutline, "移除", onDelete, grouped = true, tint = colors.danger)
            }
        } else {
            GlassIconButton(Icons.AutoMirrored.Rounded.VolumeUp, "试听", onAudition, busy = isAuditioning)
        }
    }
}

private enum class VoiceGroupCategory {
    IMPORTED,
    PROVIDER,
}

private data class VoiceSectionGroup(
    val key: String,
    val title: String,
    val category: VoiceGroupCategory,
    val isActiveProvider: Boolean,
    val voices: List<VoiceAlternative>,
    val isWorkGroup: Boolean = false,
)

internal fun filterVoiceAlternatives(list: List<VoiceAlternative>, query: String): List<VoiceAlternative> {
    val q = query.trim()
    if (q.isEmpty()) return list
    return list.filter {
        it.name.contains(q, true) ||
            it.gender?.contains(q, true) == true ||
            it.styleSummary.contains(q, true) ||
            (it.work?.contains(q, true) == true) ||
            it.aliases.any { alias -> alias.contains(q, true) }
    }
}

private fun buildVoiceSectionGroups(
    appState: LegadoAppState,
): List<VoiceSectionGroup> {
    val importedIds = appState.voiceLibrary.imported.mapTo(HashSet()) { it.id }
    val importedRemoteIds = appState.voiceLibrary.imported.mapNotNullTo(HashSet()) { it.remoteId?.lowercase() }
    val activeModel = appState.aiSettings.speechModel
    val activeProviderKey = when {
        activeModel.startsWith("fish-audio/") -> "fish-audio"
        activeModel.startsWith("google/") -> "google"
        else -> ""
    }
    val remainingBuiltInFish = appState.voiceCatalog.fish.filterNot {
        it.id in importedIds || (!it.remoteId.isNullOrBlank() && it.remoteId.lowercase() in importedRemoteIds)
    }
    val providerSections = listOf(
        Triple("fish-audio", "Fish Audio", remainingBuiltInFish),
        Triple("google", "Google Gemini", appState.voiceCatalog.google),
    ).sortedByDescending { it.first == activeProviderKey }

    return buildList {
        val importedFiltered = appState.voiceLibrary.imported
        if (importedFiltered.isNotEmpty()) {
            val byWork = LinkedHashMap<String, MutableList<VoiceAlternative>>()
            val ungrouped = mutableListOf<VoiceAlternative>()
            for (voice in importedFiltered) {
                val work = voice.work?.trim().orEmpty()
                if (work.isNotBlank()) {
                    byWork.getOrPut(work) { mutableListOf() }.add(voice)
                } else {
                    ungrouped.add(voice)
                }
            }
            byWork.forEach { (work, list) ->
                add(
                    VoiceSectionGroup(
                        key = "work-$work",
                        title = work,
                        category = VoiceGroupCategory.IMPORTED,
                        isActiveProvider = false,
                        voices = list,
                        isWorkGroup = true,
                    ),
                )
            }
            if (ungrouped.isNotEmpty()) {
                add(
                    VoiceSectionGroup(
                        key = "custom",
                        title = "自定义音色",
                        category = VoiceGroupCategory.IMPORTED,
                        isActiveProvider = false,
                        voices = ungrouped,
                        isWorkGroup = false,
                    ),
                )
            }
        }
        providerSections.forEach { (key, title, list) ->
            if (list.isNotEmpty()) {
                add(
                    VoiceSectionGroup(
                        key = key,
                        title = title,
                        category = VoiceGroupCategory.PROVIDER,
                        isActiveProvider = key == activeProviderKey,
                        voices = list,
                    ),
                )
            }
        }
    }
}
