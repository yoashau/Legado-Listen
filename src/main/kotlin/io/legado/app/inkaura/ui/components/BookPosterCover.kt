// SPDX-License-Identifier: GPL-3.0-only
package io.legado.app.inkaura.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.bumptech.glide.request.FutureTarget
import com.bumptech.glide.request.RequestOptions
import io.legado.app.help.glide.ImageLoader
import io.legado.app.help.glide.OkHttpModelLoader
import io.legado.app.inkaura.model.BookItem
import io.legado.app.inkaura.model.CoverTheme
import io.legado.app.inkaura.ui.glass.glassFinish
import io.legado.app.inkaura.ui.glass.glassSpecularRimBrush
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal fun parseHexColor(hex: String, fallback: Color = Color(0xFF233B5E)): Color =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(fallback)

@Composable
internal fun rememberBookCoverBitmap(
    coverUrl: String?,
    sourceOrigin: String? = null,
    targetWidth: Int = 420,
    targetHeight: Int = 600,
): ImageBitmap? {
    val appContext = LocalContext.current.applicationContext
    val cleanUrl = coverUrl?.trim().takeIf { !it.isNullOrBlank() }
    val bitmap by produceState<ImageBitmap?>(initialValue = null, cleanUrl, sourceOrigin, targetWidth, targetHeight) {
        value = null
        if (cleanUrl == null) return@produceState
        var target: FutureTarget<Bitmap>? = null
        try {
            value = withContext(Dispatchers.IO) {
                var options = RequestOptions().diskCacheStrategy(DiskCacheStrategy.AUTOMATIC)
                if (!sourceOrigin.isNullOrBlank()) {
                    options = options.set(OkHttpModelLoader.sourceOriginOption, sourceOrigin)
                }
                val future = ImageLoader.loadBitmap(appContext, cleanUrl)
                    .apply(options)
                    .override(targetWidth, targetHeight)
                    .centerCrop()
                    .submit()
                target = future
                future.get()?.asImageBitmap()
            }
            // Hold the Glide resource until the last frame using it has left composition.
            if (value != null) awaitDispose {}
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            value = null
        } finally {
            target?.let { pending ->
                runCatching { Glide.with(appContext).clear(pending) }
            }
        }
    }
    return bitmap
}

@Composable
internal fun BookPosterCover(
    book: BookItem,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 14.dp,
    compact: Boolean = false,
    showAudioBadge: Boolean = book.chapters.any { it.hasAudio },
) {
    val coverBitmap = rememberBookCoverBitmap(
        coverUrl = book.coverUrl,
        sourceOrigin = book.nativeSourceKey,
    )
    PosterArtworkFrame(
        title = book.title,
        author = book.author,
        sourceLabel = book.sourceLabel,
        coverTheme = book.coverTheme,
        coverBitmap = coverBitmap,
        modifier = modifier,
        cornerRadius = cornerRadius,
        compact = compact,
        showAudioBadge = showAudioBadge,
    )
}

@Composable
internal fun PosterArtworkFrame(
    title: String,
    author: String,
    sourceLabel: String,
    coverTheme: CoverTheme,
    coverBitmap: ImageBitmap?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 14.dp,
    compact: Boolean = false,
    showAudioBadge: Boolean = false,
) {
    val bgFrom = parseHexColor(coverTheme.bgFrom, Color(0xFF233B5E))
    val bgTo = parseHexColor(coverTheme.bgTo, Color(0xFF475A6E))
    val accent = parseHexColor(coverTheme.accent, Color(0xFFE2BE8E))
    val shape = RoundedCornerShape(cornerRadius)

    BoxWithConstraints(
        modifier = modifier
            .aspectRatio(0.68f)
            .shadow(
                elevation = if (compact) 8.dp else 14.dp,
                shape = shape,
                ambientColor = bgFrom.copy(alpha = 0.24f),
                spotColor = Color.Black.copy(alpha = 0.22f),
            )
            .clip(shape)
            .background(Brush.linearGradient(listOf(bgFrom, bgTo)))
            .border(0.6.dp, glassSpecularRimBrush(isDark = true, subtle = true), shape),
    ) {
        val isThumbnail = maxWidth < 76.dp
        val variant = (title.hashCode() ushr 1) % 7
        if (coverBitmap != null) {
            Image(
                bitmap = coverBitmap,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.horizontalGradient(
                        0f to Color.White.copy(alpha = 0.16f),
                        0.08f to Color.Transparent,
                    ),
                )
            }
        } else {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val tilt = (variant - 3) * 0.032f
                val sun = Offset(w * (0.70f - tilt * 2.5f), h * (0.54f + tilt * 0.55f))
                drawRect(
                    Brush.radialGradient(
                        listOf(accent.copy(alpha = 0.37f), Color.Transparent), sun, w * 0.82f,
                    ),
                )
                drawCircle(
                    brush = Brush.verticalGradient(
                        listOf(accent.copy(alpha = 0.84f), accent.copy(alpha = 0.06f)),
                        sun.y - w * 0.14f, sun.y + w * 0.15f,
                    ),
                    radius = w * (0.105f + variant * 0.008f), center = sun,
                )
                // The curves and light vary with the book, independently of its download state.
                repeat(4) { i ->
                    val y = (0.58f + i * 0.073f) * h
                    val slope = (if (i % 2 == 0) 0.095f else -0.07f) + tilt
                    val edge = Path().apply {
                        moveTo(0f, y + slope * h)
                        cubicTo(w * 0.36f, y - h * 0.14f, w * 0.68f, y + h * 0.10f, w, y - slope * h)
                    }
                    val sheet = Path().apply {
                        addPath(edge)
                        lineTo(w, h)
                        lineTo(0f, h)
                        close()
                    }
                    drawPath(
                        sheet,
                        Brush.verticalGradient(
                            listOf(
                                lerp(bgTo, accent, 0.56f - i * 0.12f).copy(alpha = 0.69f),
                                bgFrom.copy(alpha = 0.92f),
                            ), y - h * 0.06f, h,
                        ),
                    )
                    drawPath(edge, accent.copy(alpha = 0.48f), style = Stroke(w * 0.004f))
                }
                drawRect(Brush.verticalGradient(
                    listOf(Color.Black.copy(alpha = 0.18f), Color.Transparent, Color.Black.copy(alpha = 0.19f)),
                ))
                drawRect(Brush.horizontalGradient(
                    0f to Color.White.copy(alpha = 0.15f),
                    0.035f to Color.Black.copy(alpha = 0.08f),
                    0.047f to Color.White.copy(alpha = 0.10f),
                    0.085f to Color.Transparent,
                ))
            }

            // The lettering belongs to the artwork. Its accessible caption below follows system text size.
            val density = LocalDensity.current
            val titleSize = when {
                isThumbnail -> (maxWidth * 0.16f).coerceAtMost(11.dp)
                compact -> (maxWidth * 0.14f).coerceAtMost(14.dp)
                else -> (maxWidth * 0.14f).coerceAtMost(18.dp)
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = if (isThumbnail) 7.dp else if (compact) 11.dp else 16.dp,
                        end = if (isThumbnail) 6.dp else if (compact) 10.dp else 14.dp,
                        top = if (isThumbnail) 9.dp else if (compact) 17.dp else 16.dp,
                        bottom = if (isThumbnail) 6.dp else if (compact) 10.dp else 14.dp,
                    ),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    if (!isThumbnail && !compact) {
                        Text(
                            text = sourceLabel,
                            fontSize = with(density) { 10.dp.toSp() },
                            color = accent.copy(alpha = 0.86f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    Text(
                        text = title,
                        style = TextStyle(lineBreak = LineBreak.Heading),
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = with(density) { titleSize.toSp() },
                        lineHeight = with(density) { (titleSize * 1.32f).toSp() },
                        color = Color(0xFFFDFBF7),
                        maxLines = if (this@BoxWithConstraints.maxWidth < 110.dp) 2 else 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!isThumbnail) {
                    Text(
                        text = author,
                        modifier = if (showAudioBadge) Modifier.padding(end = 22.dp) else Modifier,
                        fontSize = with(density) { (if (compact) 10.dp else 12.dp).toSp() },
                        color = Color.White.copy(alpha = 0.74f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        if (showAudioBadge) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(if (compact) 7.dp else 10.dp)
                    .size(if (compact) 22.dp else 26.dp)
                    .glassFinish(tint = Color.Black.copy(alpha = 0.36f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Headphones,
                    contentDescription = "有声",
                    tint = Color.White,
                    modifier = Modifier.size(if (compact) 12.dp else 14.dp),
                )
            }
        }
    }
}

@Composable
internal fun BookDiscCover(
    theme: CoverTheme,
    size: Dp,
    modifier: Modifier = Modifier,
    coverUrl: String? = null,
    sourceOrigin: String? = null,
) {
    val coverBitmap = rememberBookCoverBitmap(
        coverUrl = coverUrl,
        sourceOrigin = sourceOrigin,
        targetWidth = 180,
        targetHeight = 180,
    )
    val bgFrom = parseHexColor(theme.bgFrom, Color(0xFF233B5E))
    val bgTo = parseHexColor(theme.bgTo, Color(0xFF475A6E))
    val accent = parseHexColor(theme.accent, Color(0xFFE2BE8E))
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(bgFrom, bgTo)))
            .border(0.65.dp, glassSpecularRimBrush(isDark = true, subtle = true), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (coverBitmap != null) {
            Image(
                bitmap = coverBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Canvas(Modifier.fillMaxSize()) {
            repeat(5) {
                drawCircle(Color.White.copy(alpha = 0.12f), this.size.width * (0.27f + it * 0.043f), style = Stroke(0.55.dp.toPx()))
            }
            drawRect(Brush.sweepGradient(
                listOf(Color.Transparent, Color.White.copy(alpha = 0.19f), Color.Transparent, Color.White.copy(alpha = 0.10f), Color.Transparent),
            ))
        }
        Box(
            modifier = Modifier
                .size(size * 0.28f)
                .background(accent.copy(alpha = 0.85f), CircleShape)
                .border(0.75.dp, glassSpecularRimBrush(isDark = true, subtle = false), CircleShape),
        )
    }
}
