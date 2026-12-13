// SPDX-License-Identifier: GPL-3.0-only
package io.legado.app.inkaura.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ListAlt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.legado.app.inkaura.state.LegadoAppState
import io.legado.app.inkaura.ui.components.GalleryEmpty
import io.legado.app.inkaura.ui.components.glassRows
import io.legado.app.inkaura.ui.glass.FullScreenTopBar
import io.legado.app.inkaura.ui.glass.GlassIconButton
import io.legado.app.inkaura.ui.glass.GlassProgress
import io.legado.app.inkaura.ui.glass.GlassToolGroup
import io.legado.app.inkaura.ui.glass.LiquidGlassOrbButton
import io.legado.app.inkaura.ui.glass.verticalFadingEdge
import io.legado.app.inkaura.ui.theme.LocalLegadoColors
import io.legado.app.inkaura.ui.theme.LocalPageMetrics

@Composable
internal fun SynthesisTasksScreen(appState: LegadoAppState) {
    val colors = LocalLegadoColors.current
    val metrics = LocalPageMetrics.current
    val tasks = appState.synthesisTasks
    val groups = remember(tasks) { tasks.groupBy { it.bookId } }

    LaunchedEffect(appState.rateLimitPaused, appState.rateLimitCooldownSec > 0) {
        if (appState.rateLimitPaused) {
            appState.showToast("频率受限，队列已暂停")
        } else if (appState.rateLimitCooldownSec > 0) {
            appState.showToast("频率受限，${appState.rateLimitCooldownSec} 秒后恢复")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        FullScreenTopBar(
            title = "合成队列",
            onBack = { appState.popBack() },
            trailing = {
                if (tasks.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LiquidGlassOrbButton(
                        icon = if (appState.synthesisPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                        contentDescription = if (appState.synthesisPaused) "恢复" else "暂停",
                        enabled = appState.activeSynthesisCount > 0 || appState.synthesisPaused,
                        onClick = { appState.toggleGlobalSynthesisPaused() },
                    )
                    LiquidGlassOrbButton(
                        icon = Icons.Rounded.DoneAll,
                        contentDescription = "清理已完成任务",
                        enabled = tasks.any { it.status == "ready" },
                        onClick = { appState.clearCompletedSynthesisTasks() },
                    )
                }
            },
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize().verticalFadingEdge(14.dp, 24.dp),
            contentPadding = PaddingValues(start = metrics.gutter, end = metrics.gutter, bottom = 24.dp),
        ) {
            if (tasks.isEmpty()) {
                item { GalleryEmpty(Icons.AutoMirrored.Rounded.ListAlt, "暂无任务") }
            }
            groups.forEach { (bookId, batch) ->
                glassRows(
                    batch, key = { "task:${it.id}" }, title = batch.first().bookTitle,
                    detail = "已完成 ${batch.count { it.status == "ready" }}/${batch.size}",
                ) { task ->
                    Column(
                        Modifier.fillMaxWidth().padding(start = metrics.inset, end = 12.dp, top = 12.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    task.chapterTitle, style = MaterialTheme.typography.titleSmall,
                                    color = colors.inkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = when (task.status) {
                                        "generating" -> "合成中 · ${task.percent}%"
                                        "ready" -> "已完成"
                                        "failed" -> task.errorMessage?.takeIf(String::isNotBlank) ?: "合成失败"
                                        else -> if (task.bookPaused || appState.synthesisPaused) "已暂停" else "排队中"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = when (task.status) {
                                        "generating" -> colors.accent
                                        "ready" -> colors.success
                                        "failed" -> colors.danger
                                        else -> colors.inkSecondary
                                    },
                                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                                )
                            }
                            val remove = { appState.removeSynthesisTask(task.bookId, task.chapterIndex) }
                            if (task.status == "failed") {
                                GlassToolGroup {
                                    GlassIconButton(Icons.Rounded.Refresh, "重试", {
                                        appState.retrySynthesisTask(task.bookId, task.chapterIndex)
                                    }, grouped = true, tint = colors.accent)
                                    GlassIconButton(Icons.Rounded.DeleteOutline, "移除", remove, grouped = true, tint = colors.inkSecondary)
                                }
                            } else {
                                GlassIconButton(Icons.Rounded.DeleteOutline, "移除", remove, tint = colors.inkSecondary)
                            }
                        }
                        if (task.status == "generating") GlassProgress(task.percent / 100f)
                    }
                }
                item(key = "space:$bookId") { Spacer(Modifier.height(14.dp)) }
            }
        }
    }
}
