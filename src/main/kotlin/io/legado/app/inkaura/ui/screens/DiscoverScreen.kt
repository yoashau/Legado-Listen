// SPDX-License-Identifier: GPL-3.0-only
package io.legado.app.inkaura.ui.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.legado.app.inkaura.model.NavRoute
import io.legado.app.inkaura.state.LegadoAppState
import io.legado.app.inkaura.ui.components.GalleryEmpty
import io.legado.app.inkaura.ui.components.NavigationRow
import io.legado.app.inkaura.ui.components.PrimaryList
import io.legado.app.inkaura.ui.components.glassRows
import io.legado.app.inkaura.ui.glass.GlassActionPill
import io.legado.app.inkaura.ui.glass.LiquidGlassOrbButton

@Composable
internal fun DiscoverScreen(
    appState: LegadoAppState,
    bottomInsetPadding: Dp,
) {
    val enabledSources = appState.sources.filter { it.enabled }

    PrimaryList("发现", bottomInsetPadding, actions = {
        LiquidGlassOrbButton(Icons.Rounded.Search, "搜书", { appState.navigateTo(NavRoute.BookSearch()) })
        LiquidGlassOrbButton(Icons.Rounded.Extension, "书源管理", { appState.navigateTo(NavRoute.Sources) })
    }) {
        if (enabledSources.isEmpty()) {
            item {
                GalleryEmpty(Icons.Rounded.Public, "暂无可用书源") {
                    GlassActionPill("书源管理", { appState.navigateTo(NavRoute.Sources) }, primary = true)
                }
            }
        } else {
            glassRows(enabledSources, title = "书源", key = { it.id }, indent = 46.dp) { source ->
                val pixiv = source.provider == "pixiv"
                val signedIn = appState.pixivStatus == "signed-in"
                NavigationRow(
                    icon = Icons.Rounded.Public, title = source.name,
                    subtitle = when {
                        pixiv && signedIn -> "已登录"
                        pixiv -> null
                        source.paginated -> "分页规则"
                        else -> "小说规则"
                    },
                    onClick = { appState.navigateTo(NavRoute.BookSearch(sourceId = source.id)) },
                    trailing = if (pixiv && !signedIn) {
                        { GlassActionPill("登录", { appState.loginSource(source.nativeKey) }) }
                    } else null,
                )
            }
        }
    }
}
