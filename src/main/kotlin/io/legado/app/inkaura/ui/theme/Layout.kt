// SPDX-License-Identifier: GPL-3.0-only
package io.legado.app.inkaura.ui.theme

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
internal data class PageMetrics(val gutter: Dp, val compact: Boolean) {
    val inset = if (compact) 14.dp else 16.dp
    val listPadding = PaddingValues(start = gutter, end = gutter, top = 12.dp, bottom = 24.dp)

    companion object {
        fun forWidth(width: Dp) = when {
            width < 360.dp -> PageMetrics(14.dp, true)
            width < 390.dp -> PageMetrics(18.dp, false)
            width < 600.dp -> PageMetrics(20.dp, false)
            else -> PageMetrics(28.dp, false)
        }
    }
}

internal val LocalPageMetrics = staticCompositionLocalOf { PageMetrics(20.dp, false) }
