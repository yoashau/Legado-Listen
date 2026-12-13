// SPDX-License-Identifier: GPL-3.0-only
package io.legado.app.inkaura.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Forward5
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay5
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.legado.app.inkaura.state.LegadoAppState
import io.legado.app.inkaura.ui.glass.GallerySurfaceCard
import io.legado.app.inkaura.ui.glass.GlassActionPill
import io.legado.app.inkaura.ui.glass.GlassSwitch
import io.legado.app.inkaura.ui.glass.glassFinish
import io.legado.app.inkaura.ui.glass.glassSpecularRimBrush
import io.legado.app.inkaura.ui.glass.liquidGlassContainer
import io.legado.app.inkaura.ui.theme.LocalLegadoColors
import io.legado.app.inkaura.ui.theme.LocalPageMetrics

@Composable
internal fun FloatingSubtitleSettingsScreen(appState: LegadoAppState) {
    val colors = LocalLegadoColors.current
    val prefs = appState.preferences
    var showOverlayDialog by remember { mutableStateOf(false) }

    SettingsPage("悬浮字幕", appState) {
        item(key = "subtitle_preview") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 194.dp)
                    .liquidGlassContainer(RoundedCornerShape(24.dp))
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                Color(0x48203548),
                                Color(0x28667D90),
                                Color(0x6039485A),
                            ),
                        ),
                    )
                    .border(0.65.dp, glassSpecularRimBrush(colors.isDark, subtle = true), RoundedCornerShape(24.dp))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    val cardAlpha = prefs.floatingSubtitleOpacity.coerceIn(0.45f, 0.95f)
                    val bodyShape = RoundedCornerShape(20.dp)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(bodyShape)
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color(0xFF121C2E).copy(alpha = cardAlpha),
                                        Color(0xFF090F1B).copy(alpha = (cardAlpha + 0.06f).coerceAtMost(0.96f)),
                                    ),
                                ),
                                bodyShape,
                            )
                            .border(0.65.dp, glassSpecularRimBrush(isDark = true, subtle = false), bodyShape)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (prefs.floatingSubtitleShowSpeaker) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF7FB3FF)),
                                )
                                Text(
                                    text = "沈听澜",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF93BCFF),
                                )
                            }
                            Spacer(Modifier.height(3.dp))
                        }
                        val previewSp = prefs.floatingSubtitleFontSp.coerceIn(15f, 23f)
                        Text(
                            text = buildAnnotatedString {
                                withStyle(SpanStyle(color = Color.White)) {
                                    append("“阁下既已至此，")
                                }
                                withStyle(SpanStyle(color = Color(0xFFB3C5E3))) {
                                    append("何必还站在廊外吹雪？这局残棋正好缺一枚落子。”")
                                }
                            },
                            fontSize = previewSp.sp,
                            lineHeight = (previewSp * 1.38f).sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = prefs.floatingSubtitleLines.coerceIn(1, 3),
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    val dockShape = CircleShape
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(38.dp)
                            .clip(dockShape)
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color(0xFF152033).copy(alpha = (cardAlpha + 0.08f).coerceAtMost(0.94f)),
                                        Color(0xFF0C1320).copy(alpha = (cardAlpha + 0.12f).coerceAtMost(0.96f)),
                                    ),
                                ),
                                dockShape,
                            )
                            .border(0.65.dp, glassSpecularRimBrush(isDark = true, subtle = false), dockShape)
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        Icon(Icons.Rounded.Replay5, contentDescription = null, tint = Color(0xEDEAF2FF), modifier = Modifier.size(18.dp))
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .glassFinish(tint = Color(0x287FB3FF))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            Icon(Icons.Rounded.Pause, contentDescription = null, tint = Color(0xFF7FB3FF), modifier = Modifier.size(18.dp))
                        }
                        Icon(Icons.Rounded.Forward5, contentDescription = null, tint = Color(0xEDEAF2FF), modifier = Modifier.size(18.dp))
                        Box(
                            modifier = Modifier
                                .width(0.75.dp)
                                .height(14.dp)
                                .background(Color.White.copy(alpha = 0.16f)),
                        )
                        Icon(
                            imageVector = if (prefs.floatingSubtitleLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                            contentDescription = null,
                            tint = if (prefs.floatingSubtitleLocked) Color(0xFF7FB3FF) else Color(0xEDEAF2FF),
                            modifier = Modifier.size(17.dp),
                        )
                        Icon(Icons.Rounded.Close, contentDescription = null, tint = Color(0xEDEAF2FF), modifier = Modifier.size(17.dp))
                    }
                }
            }
        }

        item(key = "subtitle_switches") {
            GallerySurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(horizontal = LocalPageMetrics.current.inset, vertical = 4.dp)) {
                    SubtitleSwitchRow(
                        title = "桌面字幕",
                        checked = prefs.floatingSubtitles,
                        onCheckedChange = { enable ->
                            if (!enable) {
                                appState.setFloatingSubtitlesEnabled(false)
                            } else if (appState.canDrawFloatingSubtitles()) {
                                appState.setFloatingSubtitlesEnabled(true)
                            } else {
                                showOverlayDialog = true
                            }
                        },
                    )
                    HorizontalDivider(color = colors.hairline, thickness = 0.5.dp)
                    SubtitleSwitchRow(
                        title = "位置锁定",
                        checked = prefs.floatingSubtitleLocked,
                        onCheckedChange = { appState.updateFloatingSubtitleLocked(it) },
                    )
                    HorizontalDivider(color = colors.hairline, thickness = 0.5.dp)
                    SubtitleSwitchRow(
                        title = "显示角色",
                        checked = prefs.floatingSubtitleShowSpeaker,
                        onCheckedChange = { appState.updateFloatingSubtitleShowSpeaker(it) },
                    )
                }
            }
        }

        item(key = "subtitle_appearance") {
            SettingsCard {
                val sizes = listOf(15f, 17f, 20f, 23f)
                val opacity = listOf(0.58f, 0.78f, 0.90f)
                PresetSetting(
                    "字号", listOf("小", "适中", "大", "特大"),
                    sizes.indexOfFirst { kotlin.math.abs(prefs.floatingSubtitleFontSp - it) < 0.5f },
                ) { appState.updateFloatingSubtitleFont(sizes[it]) }
                PresetSetting("行数", listOf("单行", "双行", "三行"), prefs.floatingSubtitleLines - 1) {
                    appState.updateFloatingSubtitleLines(it + 1)
                }
                PresetSetting(
                    "浓度", listOf("清透", "均衡", "深邃"),
                    opacity.indexOfFirst { kotlin.math.abs(prefs.floatingSubtitleOpacity - it) < 0.04f },
                ) { appState.updateFloatingSubtitleOpacity(opacity[it]) }
            }
        }
        item {
            GlassActionPill(
                "重置位置", { appState.resetFloatingSubtitlePosition() },
                Modifier.fillMaxWidth(), icon = Icons.Rounded.Refresh,
            )
        }
    }

    if (showOverlayDialog) {
        FloatingSubtitlePermissionDialog(
            onDismiss = { showOverlayDialog = false },
            onConfirm = {
                showOverlayDialog = false
                appState.requestFloatingSubtitlePermission()
            },
        )
    }
}

@Composable
private fun SubtitleSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = LocalLegadoColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = colors.inkPrimary,
            modifier = Modifier.weight(1f),
        )
        GlassSwitch(
            checked = checked,
            modifier = Modifier.semantics { contentDescription = title },
            onCheckedChange = onCheckedChange,
        )
    }
}
