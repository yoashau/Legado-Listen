// SPDX-License-Identifier: GPL-3.0-only
package io.legado.app.inkaura.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.legado.app.inkaura.model.ChapterItem
import io.legado.app.inkaura.ui.glass.GalleryTextField
import io.legado.app.inkaura.ui.glass.GlassDialog
import io.legado.app.inkaura.ui.glass.GlassIconButton
import io.legado.app.inkaura.ui.glass.liquidGlassInset
import io.legado.app.inkaura.ui.glass.verticalFadingEdge
import io.legado.app.inkaura.ui.theme.LocalLegadoColors
import io.legado.app.inkaura.ui.theme.LocalPageMetrics

@Composable
internal fun ChapterRow(
    chapter: ChapterItem,
    current: Boolean,
    onSelect: () -> Unit,
    showAudio: Boolean = true,
    inRange: Boolean = true,
    duration: String? = null,
) {
    val colors = LocalLegadoColors.current
    Row(
        modifier = Modifier.fillMaxWidth()
            .semantics { selected = current }
            .then(if (current) Modifier.background(colors.accentSoft) else Modifier)
            .clickable(onClick = onSelect)
            .heightIn(min = 50.dp).padding(horizontal = LocalPageMetrics.current.inset, vertical = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            chapter.title.ifBlank { "第 ${chapter.index} 章" },
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal,
            color = when {
                current -> colors.accent
                inRange -> colors.inkPrimary
                else -> colors.inkSecondary
            },
            modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        if (duration != null) {
            Text(duration, style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
        }
        if (showAudio && chapter.hasAudio) {
            Icon(Icons.Rounded.Headphones, "已配音", tint = colors.accent, modifier = Modifier.size(16.dp))
        }
        if (current) Icon(Icons.Rounded.Check, null, tint = colors.accent, modifier = Modifier.size(18.dp))
    }
}

@Composable
internal fun FilterField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    onSubmit: (() -> Unit)? = null,
    autoFocus: Boolean = false,
) {
    GalleryTextField(
        value = query, onValueChange = onQueryChange, placeholder = placeholder,
        modifier = modifier, leadingIcon = Icons.Rounded.Search,
        trailing = if (query.isNotEmpty()) {
            { GlassIconButton(Icons.Rounded.Close, "清空", { onQueryChange("") }, grouped = true) }
        } else null,
        onImeAction = onSubmit, autoFocus = autoFocus,
    )
}

@Composable
internal fun ChapterPicker(
    title: String,
    chapters: List<ChapterItem>,
    current: Int,
    onDismiss: () -> Unit,
    range: IntRange? = null,
    showAudio: Boolean = true,
    duration: ((ChapterItem) -> String)? = null,
    onSelect: (ChapterItem) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val filtered = remember(chapters, query) { findChapters(chapters, query) }
    val initialIndex = remember(chapters, current) { (chapters.indexOfFirst { it.index == current } - 2).coerceAtLeast(0) }
    GlassDialog(onDismiss = onDismiss) {
        DialogTitle(title)
        if (chapters.size > 10) {
            FilterField(query, { query = it }, "章节名或章号", onSubmit = { filtered.singleOrNull()?.let(onSelect) })
            Spacer(Modifier.height(12.dp))
        }
        val shape = RoundedCornerShape(18.dp)
        Box(
            modifier = Modifier.fillMaxWidth()
                .then(if (chapters.size > 10) Modifier.height(360.dp) else Modifier.heightIn(max = 360.dp))
                .liquidGlassInset(shape).clip(shape),
        ) {
            if (filtered.isEmpty()) {
                Text(
                    if (chapters.isEmpty()) "暂无章节" else "未找到章节",
                    modifier = Modifier.align(Alignment.Center).padding(24.dp),
                    style = MaterialTheme.typography.bodyMedium, color = LocalLegadoColors.current.inkSecondary,
                )
            } else {
                key(query.trim()) {
                    val state = rememberLazyListState(if (query.isBlank()) initialIndex else 0)
                    LazyColumn(
                        Modifier.verticalFadingEdge(8.dp, 10.dp),
                        state = state,
                    ) {
                        itemsIndexed(filtered, key = { _, chapter -> chapter.index }) { i, chapter ->
                            if (i != 0) RowDivider()
                            ChapterRow(
                                chapter = chapter,
                                current = chapter.index == current,
                                onSelect = { onSelect(chapter) },
                                showAudio = showAudio,
                                duration = duration?.invoke(chapter),
                                inRange = query.isNotBlank() || range == null || chapter.index in range,
                            )
                        }
                    }
                }
            }
        }
    }
}
