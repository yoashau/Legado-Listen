// SPDX-License-Identifier: GPL-3.0-only
package io.legado.app.inkaura.ui.components

import android.os.Build
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import io.legado.app.inkaura.ui.glass.GallerySurfaceCard
import io.legado.app.inkaura.ui.glass.GlassActionPill
import io.legado.app.inkaura.ui.glass.GlassDialog
import io.legado.app.inkaura.ui.glass.GlassLayer
import io.legado.app.inkaura.ui.glass.GlassSegments
import io.legado.app.inkaura.ui.glass.glassFinish
import io.legado.app.inkaura.ui.glass.glassMenuSurface
import io.legado.app.inkaura.ui.glass.resolveContainerGlassSpec
import io.legado.app.inkaura.ui.glass.verticalFadingEdge
import io.legado.app.inkaura.ui.theme.LocalCanvasBackdrop
import io.legado.app.inkaura.ui.theme.LocalGlassClarity
import io.legado.app.inkaura.ui.theme.LocalLegadoColors
import io.legado.app.inkaura.ui.theme.LocalPageMetrics

@Composable
internal fun PrimaryList(
    title: String,
    bottomPadding: Dp,
    actions: @Composable RowScope.() -> Unit = {},
    content: LazyListScope.() -> Unit,
) {
    val gutter = LocalPageMetrics.current.gutter
    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding()
            .verticalFadingEdge(topEdgeHeight = 14.dp, bottomEdgeHeight = 28.dp),
        contentPadding = PaddingValues(start = gutter, end = gutter, top = 14.dp, bottom = bottomPadding),
    ) {
        item(key = "header") {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 44.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    title, style = MaterialTheme.typography.displaySmall,
                    color = LocalLegadoColors.current.inkPrimary,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                actions()
            }
        }
        content()
    }
}

@Composable
internal fun SectionTitle(
    title: String,
    modifier: Modifier = Modifier,
    value: String? = null,
) {
    val colors = LocalLegadoColors.current
    Text(
        title, style = MaterialTheme.typography.titleMedium, color = colors.inkPrimary,
        modifier = modifier.fillMaxWidth().semantics { heading() },
        maxLines = 2, overflow = TextOverflow.Ellipsis,
    )
    if (value != null) {
        Text(
            value, style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
internal fun PanelHeading(title: String, detail: String? = null) {
    val inset = LocalPageMetrics.current.inset
    Column(Modifier.padding(start = inset, end = inset, top = inset, bottom = 4.dp)) {
        SectionTitle(title, value = detail)
    }
}

@Composable
internal fun RowEmblem(
    icon: ImageVector,
    tint: Color = LocalLegadoColors.current.accent,
    large: Boolean = false,
) {
    Box(
        Modifier.size(if (large) 48.dp else 34.dp).glassFinish(tint = tint.copy(alpha = 0.115f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(if (large) 24.dp else 18.dp))
    }
}

@Composable
internal fun RowDivider(indent: Dp = 0.dp) {
    val inset = LocalPageMetrics.current.inset
    HorizontalDivider(
        Modifier.padding(start = inset + indent, end = inset),
        color = LocalLegadoColors.current.hairline, thickness = Dp.Hairline,
    )
}

@Composable
internal fun NavigationRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    subtitle: String? = null,
    value: String? = null,
    highlightValue: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = LocalLegadoColors.current
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
            .heightIn(min = 58.dp).padding(horizontal = LocalPageMetrics.current.inset, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowEmblem(icon)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = colors.inkPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.width(8.dp))
        if (value != null) {
            Text(
                value, style = MaterialTheme.typography.bodySmall,
                color = if (highlightValue) colors.accent else colors.inkSecondary,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 120.dp),
            )
            Spacer(Modifier.width(4.dp))
        }
        if (trailing != null) trailing()
        else Icon(Icons.Rounded.ChevronRight, null, tint = colors.inkTertiary, modifier = Modifier.size(18.dp))
    }
}

/**
 * Keep one continuous silhouette while composing only visible rows. Extend the lens beyond
 * each internal seam so that light bends at the outer edges, never between rows.
 */
internal fun <T> LazyListScope.glassRows(
    data: List<T>,
    key: (T) -> Any,
    indent: Dp = 0.dp,
    title: String? = null,
    detail: String? = null,
    divided: Boolean = true,
    content: @Composable (T) -> Unit,
) {
    itemsIndexed(data, key = { _, item -> key(item) }) { index, item ->
        val first = index == 0
        val last = index == data.lastIndex
        val top = if (first) 24.dp else 0.dp
        val bottom = if (last) 24.dp else 0.dp
        val shape = RoundedCornerShape(top, top, bottom, bottom)
        val colors = LocalLegadoColors.current
        val spec = resolveContainerGlassSpec(LocalGlassClarity.current, colors.isDark)
        val fill = if (colors.isDark) Color.White.copy(alpha = spec.surfaceColor.alpha * 0.115f) else spec.surfaceColor
        val canvas = LocalCanvasBackdrop.current
        GlassLayer(
            Modifier.fillMaxWidth().padding(top = if (first && title != null) 16.dp else 0.dp).clip(shape),
            surface = {
                val lens = if (canvas != null && Build.VERSION.SDK_INT >= 33) {
                    this
                        .layout { measurable, bounds ->
                            val topPad = if (first) 0 else 32.dp.roundToPx()
                            val bottomPad = if (last) 0 else 32.dp.roundToPx()
                            val panel = measurable.measure(bounds.offset(vertical = topPad + bottomPad))
                            layout(bounds.maxWidth, bounds.maxHeight) { panel.place(0, -topPad) }
                        }
                        .drawBackdrop(
                            backdrop = canvas, shape = { RoundedCornerShape(24.dp) },
                            shadow = null, highlight = null,
                            effects = {
                                blur(spec.blurDp.toPx())
                                lens(spec.refractionHeightDp.toPx(), spec.refractionAmountDp.toPx())
                            },
                        )
                } else this
                lens.background(fill).drawBehind {
                    val radius = 24.dp.toPx()
                    val padTop = if (first) 0f else radius
                    val padBottom = if (last) 0f else radius
                    val rim = Color.White.copy(alpha = if (colors.isDark) 0.135f else 0.56f)
                    val extended = Size(size.width, size.height + padTop + padBottom)
                    val origin = Offset(0f, -padTop)
                    drawRoundRect(
                        Brush.horizontalGradient(listOf(rim.copy(alpha = rim.alpha * 0.11f), Color.Transparent)),
                        origin, extended, CornerRadius(radius),
                    )
                    drawRoundRect(rim, origin, extended, CornerRadius(radius), style = Stroke(1.35.dp.toPx()))
                }
            },
        ) {
            Column(Modifier.fillMaxWidth()) {
                if (first && title != null) PanelHeading(title, detail)
                if (!first && divided) RowDivider(indent)
                content(item)
            }
        }
    }
}

@Composable
internal fun GalleryEmpty(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    GallerySurfaceCard(modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().padding(26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RowEmblem(icon, large = true)
            Text(label, style = MaterialTheme.typography.bodyMedium, color = LocalLegadoColors.current.inkSecondary)
            action?.invoke()
        }
    }
}

@Composable
internal fun DialogTitle(title: String, detail: String? = null, bottomSpacing: Dp = 16.dp) {
    val colors = LocalLegadoColors.current
    Text(
        title, style = MaterialTheme.typography.titleLarge, color = colors.inkPrimary,
        maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() },
    )
    if (!detail.isNullOrBlank()) {
        Spacer(Modifier.height(4.dp))
        Text(
            detail, style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary,
            maxLines = 3, overflow = TextOverflow.Ellipsis,
        )
    }
    Spacer(Modifier.height(bottomSpacing))
}

@Composable
internal fun Modifier.dialogScroll(state: ScrollState = rememberScrollState()): Modifier {
    val edge = if (state.canScrollBackward || state.canScrollForward) {
        Modifier.verticalFadingEdge(
            topEdgeHeight = if (state.canScrollBackward) 14.dp else 0.dp,
            bottomEdgeHeight = if (state.canScrollForward) 20.dp else 0.dp,
        )
    } else Modifier
    return then(edge).verticalScroll(state)
}

@Composable
internal fun ActionMenu(
    title: String,
    onDismiss: () -> Unit,
    detail: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    GlassDialog(onDismiss = onDismiss) {
        DialogTitle(title, detail)
        Column(
            modifier = Modifier.fillMaxWidth().weight(1f, fill = false).glassMenuSurface().dialogScroll(),
            content = content,
        )
    }
}

@Composable
internal fun DialogActionRow(
    icon: ImageVector,
    title: String,
    tintDanger: Boolean = false,
    disclosure: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = LocalLegadoColors.current
    val tint = if (tintDanger) colors.danger else colors.inkPrimary
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
            .heightIn(min = 52.dp).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(19.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, color = tint, modifier = Modifier.weight(1f))
        if (disclosure) Icon(Icons.Rounded.ChevronRight, null, tint = colors.inkTertiary, modifier = Modifier.size(18.dp))
    }
}

@Composable
internal fun DialogButtons(
    confirm: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    enabled: Boolean = true,
    dismissEnabled: Boolean = true,
    destructive: Boolean = false,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        GlassActionPill("取消", onDismiss, Modifier.weight(1f), enabled = dismissEnabled)
        GlassActionPill(
            confirm, onConfirm, Modifier.weight(1f), primary = true,
            enabled = enabled, destructive = destructive,
        )
    }
}

@Composable
internal fun ConfirmDialog(
    title: String,
    message: String,
    confirm: String,
    onDismiss: () -> Unit,
    destructive: Boolean = true,
    onConfirm: () -> Unit,
) {
    GlassDialog(onDismiss = onDismiss) {
        Column(Modifier.weight(1f, fill = false).dialogScroll()) {
            DialogTitle(title)
            Text(message, style = MaterialTheme.typography.bodyMedium, color = LocalLegadoColors.current.inkSecondary)
        }
        DialogButtons(confirm, onDismiss, onConfirm, destructive = destructive)
    }
}

@Composable
internal fun RemoveBookDialog(title: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    ConfirmDialog("移出书架", "确定移出《$title》？", "移出", onDismiss, onConfirm = onConfirm)
}

@Composable
internal fun ImportDialog(
    title: String,
    modes: List<String>,
    selection: Int,
    onMode: (Int) -> Unit,
    onFile: () -> Unit,
    onDismiss: () -> Unit,
    confirm: String,
    busy: Boolean,
    valid: Boolean,
    onConfirm: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scroll = rememberScrollState()
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    GlassDialog(onDismiss = { if (!busy) onDismiss() }) {
        // Keep space for the first row's shadow inside the scroll viewport.
        DialogTitle(title, bottomSpacing = 8.dp)
        Column(
            Modifier.weight(1f, fill = false).dialogScroll(scroll).padding(top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassSegments(
                    modes, selection, { focus.clearFocus(); onMode(it) },
                    modifier = Modifier.weight(1f), enabled = !busy,
                )
                GlassActionPill(
                    "文件", { focus.clearFocus(); onFile() }, Modifier.heightIn(min = 44.dp),
                    icon = Icons.Rounded.FileOpen, enabled = !busy,
                )
            }
            content()
        }
        DialogButtons(
            confirm = if (busy) "导入中" else confirm, onDismiss = onDismiss,
            enabled = !busy && valid, dismissEnabled = !busy, onConfirm = onConfirm,
        )
    }
}

@Composable
internal fun ChoiceDialog(
    title: String,
    options: List<String>,
    selectedIndex: Int,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit,
) {
    ActionMenu(title, onDismiss) {
        val colors = LocalLegadoColors.current
        options.forEachIndexed { i, option ->
            val current = selectedIndex == i
            if (i > 0) RowDivider()
            Row(
                Modifier.fillMaxWidth().semantics { selected = current }
                    .clickable { onSelect(i) }
                    .heightIn(min = 50.dp).padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    option, style = MaterialTheme.typography.titleSmall,
                    color = if (current) colors.accent else colors.inkPrimary,
                    modifier = Modifier.weight(1f),
                )
                if (current) Icon(Icons.Rounded.Check, null, tint = colors.accent, modifier = Modifier.size(18.dp))
            }
        }
    }
}
