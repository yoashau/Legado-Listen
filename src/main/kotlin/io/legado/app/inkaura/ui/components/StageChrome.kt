// SPDX-License-Identifier: GPL-3.0-only
package io.legado.app.inkaura.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import io.legado.app.inkaura.ui.glass.GlassIconButton
import io.legado.app.inkaura.ui.glass.glassControlTint
import io.legado.app.inkaura.ui.glass.glassFinish
import io.legado.app.inkaura.ui.glass.liquidGlassChrome
import io.legado.app.inkaura.ui.theme.LocalLegadoColors

@Composable
internal fun StageHeader(
    backdrop: Backdrop,
    title: String,
    subtitle: String,
    icon: ImageVector,
    label: String,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit,
) {
    val colors = LocalLegadoColors.current
    Row(
        modifier = Modifier.widthIn(max = 580.dp).fillMaxWidth()
            .liquidGlassChrome(CircleShape, backdrop = backdrop, refractionMultiplier = 0.78f)
            .padding(7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        GlassIconButton(icon, label, onBack, grouped = true)
        Column(Modifier.weight(1f).padding(horizontal = 5.dp)) {
            Text(
                title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                color = colors.inkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                subtitle, style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        actions()
    }
}

@Composable
internal fun StageBar(
    backdrop: Backdrop,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = Modifier.widthIn(max = 540.dp).fillMaxWidth()
            .liquidGlassChrome(CircleShape, backdrop = backdrop, refractionMultiplier = 0.82f)
            .padding(horizontal = 9.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
internal fun RowScope.StageAction(
    icon: ImageVector,
    label: String,
    enabled: Boolean = true,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = LocalLegadoColors.current
    val tint = when {
        !enabled -> colors.inkTertiary.copy(alpha = 0.64f)
        active -> colors.accent
        else -> colors.inkPrimary
    }
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            .then(
                if (active) Modifier.glassFinish(shape, glassControlTint(selected = true), raised = true)
                else Modifier.clip(shape)
            )
            .clickable(role = Role.Button, enabled = enabled, onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(19.dp))
        Text(
            label, style = MaterialTheme.typography.labelSmall, color = tint,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}
