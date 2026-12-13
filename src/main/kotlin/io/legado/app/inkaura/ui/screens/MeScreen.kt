// SPDX-License-Identifier: GPL-3.0-only
package io.legado.app.inkaura.ui.screens

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ListAlt
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.legado.app.inkaura.model.NavRoute
import io.legado.app.inkaura.state.LegadoAppState
import io.legado.app.inkaura.ui.components.NavigationRow
import io.legado.app.inkaura.ui.components.PanelHeading
import io.legado.app.inkaura.ui.components.PrimaryList
import io.legado.app.inkaura.ui.components.RowDivider
import io.legado.app.inkaura.ui.glass.GallerySurfaceCard

@Composable
internal fun MeScreen(
    appState: LegadoAppState,
    bottomInsetPadding: Dp,
) {
    val voiceCount = (appState.voiceLibrary.imported + appState.voiceCatalog.voices)
        .distinctBy { it.provider to it.id }.size
    val cacheMb = String.format("%.1f MB", appState.audioCacheBytes / (1024f * 1024f))

    PrimaryList("我的", bottomInsetPadding) {
        item(key = "group_appearance") {
            GallerySurfaceCard(Modifier.fillMaxWidth().padding(top = 16.dp)) {
                PanelHeading("界面")
                NavigationRow(
                    icon = Icons.Rounded.Palette,
                    title = "外观设置",
                    value = "${appState.preferences.themeMode.label} · ${appState.preferences.glassClarity.label}",
                    onClick = { appState.navigateTo(NavRoute.Appearance) },
                )
            }
        }

        item(key = "group_ai") {
            GallerySurfaceCard(Modifier.fillMaxWidth().padding(top = 16.dp)) {
                PanelHeading("配音")
                NavigationRow(
                    icon = Icons.Rounded.AutoAwesome,
                    title = "模型设置",
                    value = if (appState.aiSettings.configured) "已配置" else "未配置",
                    highlightValue = !appState.aiSettings.configured,
                    onClick = { appState.navigateTo(NavRoute.AISettings) },
                )
                RowDivider(46.dp)
                NavigationRow(
                    icon = Icons.Rounded.RecordVoiceOver,
                    title = "音色管理",
                    value = "$voiceCount",
                    onClick = { appState.navigateTo(NavRoute.VoiceLibrary) },
                )
                RowDivider(46.dp)
                NavigationRow(
                    icon = Icons.AutoMirrored.Rounded.ListAlt,
                    title = "合成队列",
                    value = if (appState.activeSynthesisCount > 0) "${appState.activeSynthesisCount}" else "空闲",
                    highlightValue = appState.activeSynthesisCount > 0,
                    onClick = { appState.navigateTo(NavRoute.SynthesisTasks) },
                )
                RowDivider(46.dp)
                NavigationRow(
                    icon = Icons.Rounded.Subtitles,
                    title = "悬浮字幕",
                    value = if (appState.preferences.floatingSubtitles) "已开启" else "未开启",
                    highlightValue = appState.preferences.floatingSubtitles,
                    onClick = { appState.navigateTo(NavRoute.FloatingSubtitleSettings) },
                )
            }
        }

        item(key = "group_content") {
            GallerySurfaceCard(Modifier.fillMaxWidth().padding(top = 16.dp)) {
                PanelHeading("数据")
                NavigationRow(
                    icon = Icons.Rounded.Extension,
                    title = "书源管理",
                    value = "${appState.sources.count { it.enabled }}/${appState.sources.size}",
                    onClick = { appState.navigateTo(NavRoute.Sources) },
                )
                RowDivider(46.dp)
                NavigationRow(
                    icon = Icons.Rounded.Backup,
                    title = "备份与缓存",
                    value = cacheMb,
                    onClick = { appState.navigateTo(NavRoute.DataBackup) },
                )
            }
        }
    }
}
