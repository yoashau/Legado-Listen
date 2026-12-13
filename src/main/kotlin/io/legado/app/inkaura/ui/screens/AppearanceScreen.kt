// SPDX-License-Identifier: GPL-3.0-only
package io.legado.app.inkaura.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import io.legado.app.inkaura.model.BookItem
import io.legado.app.inkaura.model.CoverTheme
import io.legado.app.inkaura.model.GlassClarityPreset
import io.legado.app.inkaura.model.ThemeMode
import io.legado.app.inkaura.state.LegadoAppState
import io.legado.app.inkaura.ui.components.BookPosterCover
import io.legado.app.inkaura.ui.components.parseHexColor
import io.legado.app.inkaura.ui.glass.GallerySurfaceCard
import io.legado.app.inkaura.ui.glass.GlassIconButton
import io.legado.app.inkaura.ui.glass.liquidGlassChrome
import io.legado.app.inkaura.ui.theme.LocalLegadoColors
import kotlin.math.abs
import kotlinx.coroutines.launch

@Composable
internal fun AppearanceScreen(appState: LegadoAppState) {
    val books = remember(appState.books) {
        val shelf = appState.books.take(9)
        shelf + previewBooks.take((3 - shelf.size).coerceAtLeast(0))
    }
    SettingsPage("外观设置", appState) {
        item { AppearancePreview(books) }
        item {
            SettingsCard {
                PresetSetting("主题", ThemeMode.entries.map { it.label }, appState.preferences.themeMode.ordinal) {
                    appState.updateThemeMode(ThemeMode.entries[it])
                }
                PresetSetting("玻璃质感", GlassClarityPreset.entries.map { it.label }, appState.preferences.glassClarity.ordinal) {
                    appState.updateGlassClarity(GlassClarityPreset.entries[it])
                }
            }
        }
    }
}

// This preview never changes reading or playback progress.
@Composable
private fun AppearancePreview(books: List<BookItem>) {
    val colors = LocalLegadoColors.current
    val state = rememberPagerState(initialPage = 1, pageCount = { books.size })
    val page = state.currentPage.coerceIn(books.indices)
    val book = books[page]
    val scope = rememberCoroutineScope()
    val canvas = rememberLayerBackdrop()
    GallerySurfaceCard(Modifier.fillMaxWidth()) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(254.dp)) {
            val width = minOf(maxWidth * 0.415f, 142.dp)
            val inset = (maxWidth - width) / 2
            val tint = parseHexColor(book.coverTheme.bgTo, colors.accent)
            val aura by androidx.compose.animation.animateColorAsState(tint, label = "previewLight")
            Box(
                Modifier.matchParentSize().layerBackdrop(canvas)
                    .background(Brush.radialGradient(listOf(aura.copy(alpha = 0.45f), Color.Transparent))),
            ) {
                HorizontalPager(
                    state = state, pageSize = PageSize.Fixed(width), pageSpacing = 12.dp,
                    contentPadding = PaddingValues(horizontal = inset),
                    modifier = Modifier.fillMaxSize().padding(bottom = 20.dp),
                ) { i ->
                    BookPosterCover(
                        book = books[i], compact = true, showAudioBadge = false,
                        modifier = Modifier.fillMaxWidth().graphicsLayer {
                            val distance = (i - state.currentPage - state.currentPageOffsetFraction).coerceIn(-1f, 1f)
                            rotationZ = distance * 7f
                            scaleX = 1f - abs(distance) * 0.14f
                            scaleY = scaleX
                            translationY = abs(distance) * 12.dp.toPx()
                        },
                    )
                }
            }
            Row(
                modifier = Modifier.align(Alignment.BottomCenter).padding(14.dp)
                    .fillMaxWidth().liquidGlassChrome(CircleShape, backdrop = canvas).padding(7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassIconButton(
                    Icons.Rounded.ChevronLeft, "上一本",
                    { scope.launch { state.animateScrollToPage((page - 1 + books.size) % books.size) } },
                )
                Column(Modifier.weight(1f).padding(horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        book.title, style = MaterialTheme.typography.titleSmall, color = colors.inkPrimary,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    if (book.author.isNotBlank()) Text(
                        book.author, style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                GlassIconButton(
                    Icons.Rounded.ChevronRight, "下一本",
                    { scope.launch { state.animateScrollToPage((page + 1) % books.size) } },
                )
            }
        }
    }
}

private val previewBooks = listOf(
    BookItem("sample:1", "山前有雾", "方迟", "", coverTheme = CoverTheme("#35463B", "#728F84", "#FFF1BF")),
    BookItem("sample:2", "潮汐来信", "陆之遥", "", coverTheme = CoverTheme("#163854", "#587F91", "#B5E1E7")),
    BookItem("sample:3", "春日书简", "黎清", "", coverTheme = CoverTheme("#76453E", "#C38E71", "#FFE8BE")),
)
