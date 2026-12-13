// SPDX-License-Identifier: LicenseRef-ReactBits
// Android adaptation of React Bits Iridescence (Classic), Copyright (c) 2026 David Haz.
// https://github.com/DavidHDev/react-bits/blob/main/src/content/Backgrounds/Iridescence/Iridescence.jsx
// Copyright and permission notice distributed with the app in assets/react-bits-license.md.
package io.legado.app.inkaura.ui.theme

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.RuntimeShader
import android.graphics.Shader
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.tanh
import kotlinx.coroutines.isActive

internal val LocalIridescence = staticCompositionLocalOf<IridescenceMotion?> { null }

// Observe the first contact without taking gestures away from scrolling, sliders or the dock.
internal fun Modifier.observeLight(motion: IridescenceMotion?): Modifier {
    if (motion == null) return this
    return pointerInput(motion) {
        try {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val finger = event.changes.firstOrNull { it.pressed }
                    if (finger == null) {
                        motion.release()
                    } else {
                        motion.touch(
                            finger.position.x / size.width.coerceAtLeast(1),
                            1f - finger.position.y / size.height.coerceAtLeast(1),
                            !finger.previousPressed,
                        )
                    }
                }
            }
        } finally {
            motion.release()
        }
    }
}

private const val COLUMNS = 48
private const val SWIRLS = 6
private const val LIFE = 3.2f

@RequiresApi(33)
private class Displacement(val rows: Int) {
    private var field = FloatArray(COLUMNS * rows * 2)
    private var scratch = FloatArray(field.size)
    private val pixels = IntArray(COLUMNS * rows)
    private val texture = Bitmap.createBitmap(COLUMNS, rows, Bitmap.Config.ARGB_8888)
    init { texture.setPremultiplied(false) }
    val sampler = BitmapShader(texture, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
        filterMode = BitmapShader.FILTER_MODE_LINEAR
    }
    var active = false
        private set

    fun brush(x: Float, y: Float, dx: Float, dy: Float, aspect: Float) {
        val radius = 0.22f
        for (j in 0 until rows) {
            val oy = (j + 0.5f) / rows - y
            if (oy * oy >= radius * radius) continue
            for (i in 0 until COLUMNS) {
                val ox = ((i + 0.5f) / COLUMNS - x) * aspect
                val t = 1f - (ox * ox + oy * oy) / (radius * radius)
                if (t <= 0f) continue
                val k = (j * COLUMNS + i) * 2
                val px = field[k] + dx * t * t * 3.2f
                val py = field[k + 1] + dy * t * t * 3.2f
                val length = hypot(px, py)
                val gain = if (length > 0f) 0.4f * tanh(length / 0.4f) / length else 0f
                field[k] = px * gain
                field[k + 1] = py * gain
            }
        }
        active = true
    }

    fun relax(dt: Float) {
        if (!active) return
        val decay = exp(-dt * 1.4f) / 16f
        var peak = 0f
        for (j in 0 until rows) for (i in 0 until COLUMNS) {
            val cell = j * COLUMNS + i
            val left = if (i == 0) 0 else 2
            val right = if (i == COLUMNS - 1) 0 else 2
            val up = if (j == 0) 0 else COLUMNS * 2
            val down = if (j == rows - 1) 0 else COLUMNS * 2
            for (k in 2 * cell..2 * cell + 1) {
                val value = (field[k] * 12 + field[k - left] + field[k + right] + field[k - up] + field[k + down]) * decay
                scratch[k] = value
                peak = maxOf(peak, kotlin.math.abs(value))
            }
            // Two signed channels packed into RG and BA. Linear filtering commutes with decoding.
            val x = ((scratch[cell * 2] + 0.5f) * 65536).roundToInt()
            val y = ((scratch[cell * 2 + 1] + 0.5f) * 65536).roundToInt()
            pixels[cell] = (x shl 8) or (y ushr 8) or (y shl 24)
        }
        val old = field
        field = scratch
        scratch = old
        active = peak >= 0.0004f
        if (!active) field.fill(0f)
        texture.setPixels(pixels, 0, COLUMNS, 0, 0, COLUMNS, rows)
    }
}

internal class IridescenceMotion {
    private data class Swirl(val x: Float, val y: Float, var age: Float = 0f)
    private val swirls = ArrayList<Swirl>(SWIRLS)
    private var field: Displacement? = null
    private var aspect = 1f
    private var x = 0.5f
    private var y = 0.5f
    private var mouseX = x
    private var mouseY = y
    private var pressed = false
    private var presence = 0f
    private var last = 0L
    private val vortices = FloatArray(SWIRLS * 4)
    private val phase = mutableFloatStateOf(0f)

    fun resize(width: Float, height: Float) {
        aspect = width / height
        val rows = (COLUMNS / aspect).roundToInt().coerceIn(6, 96)
        if (field?.rows != rows) field = Displacement(rows)
    }

    fun touch(u: Float, v: Float, down: Boolean) {
        if (down) {
            if (swirls.size == SWIRLS && swirls.first().age >= LIFE - 0.4f) swirls.removeAt(0)
            if (swirls.size < SWIRLS) swirls.add(Swirl(u, v))
        } else if (pressed) {
            field?.brush(u, v, u - x, v - y, aspect)
        }
        pressed = true
        x = u
        y = v
    }

    fun release() { pressed = false }

    fun advance(now: Long) {
        // Outgoing and entering pages can share the same frame during navigation.
        if (last == now) return
        val elapsed = (now - last) / 1e9f
        last = now
        // Keep the same speed on low-refresh windows without advancing through background pauses.
        val dt = if (elapsed in 0f..0.1f) elapsed else 1f / 60f
        val follow = 1f - exp(-dt * 5f)
        mouseX += (x - mouseX) * follow
        mouseY += (y - mouseY) * follow
        presence += ((if (pressed) 1f else 0f) - presence) * (1f - exp(-dt * 4f))
        if (dt > 0.05f) {
            field?.relax(dt / 2)
            field?.relax(dt / 2)
        } else field?.relax(dt)
        swirls.removeAll { it.age += dt; it.age >= LIFE }
        vortices.fill(0f)
        swirls.forEachIndexed { i, swirl ->
            val age = swirl.age
            val growth = 1f + 0.4f * age
            val ease = exp(-age * 1.35f) - exp(-age * 10f)
            val fade = minOf(1f, (LIFE - age) / 0.8f)
            vortices[i * 4] = swirl.x
            vortices[i * 4 + 1] = swirl.y
            vortices[i * 4 + 2] = 0.21f * growth
            vortices[i * 4 + 3] = 3f * ease * fade / (growth * growth)
        }
        phase.floatValue += dt
    }

    @RequiresApi(33)
    fun bind(shader: RuntimeShader) {
        val grid = field ?: return
        shader.setInputBuffer("field", grid.sampler)
        shader.setFloatUniform("grid", COLUMNS.toFloat(), grid.rows.toFloat())
        shader.setFloatUniform("stir", if (grid.active) 0.5f else 0f)
        shader.setFloatUniform("mouse", mouseX, mouseY)
        shader.setFloatUniform("pointer", x, y, presence)
        shader.setFloatUniform("swirls", vortices)
        shader.setFloatUniform("time", phase.floatValue)
    }
}

@RequiresApi(33)
@Composable
internal fun Iridescence(modifier: Modifier, strength: Float) {
    val dark = LocalLegadoColors.current.isDark
    val shader = remember { RuntimeShader(CLASSIC) }
    val brush = remember(shader) { ShaderBrush(shader) }
    val shared = LocalIridescence.current
    val motion = shared ?: remember { IridescenceMotion() }
    LaunchedEffect(motion) {
        if (shared == null) return@LaunchedEffect
        while (isActive) withFrameNanos(motion::advance)
    }
    Canvas(modifier) {
        if (size.minDimension <= 0f) return@Canvas
        motion.resize(size.width, size.height)
        motion.bind(shader)
        shader.setFloatUniform("resolution", size.width, size.height)
        shader.setFloatUniform("strength", strength)
        shader.setFloatUniform("night", if (dark) 1f else 0f)
        drawRect(brush)
    }
}

// Classic at scale 1, rotation 0, detail 8 and warp 1. Flip Android's Y axis
// to match WebGL. Only the output transfer is changed, to a single cool silver.
private const val CLASSIC = """
uniform float2 resolution;
uniform float time;
uniform float2 mouse;
uniform float3 pointer;
uniform float4 swirls[6];
uniform shader field;
uniform float2 grid;
uniform float stir;
uniform float strength;
uniform float night;

half4 main(float2 point) {
    float2 aspect = resolution / min(resolution.x, resolution.y);
    float2 pos = point / resolution;
    pos.y = 1.0 - pos.y;
    float2 st = pos;
    if (stir > 0.0) {
        float4 sampleXY = field.eval(pos * grid) * 255.;
        st -= ((sampleXY.rb * 256. + sampleXY.ga) / 65536. - .5) * stir;
    }
    for (int k = 0; k < 6; k++) {
        float4 swirl = swirls[k];
        if (swirl.w != 0.) {
            float2 delta = (st - swirl.xy) * aspect;
            float angle = swirl.w * exp(-dot(delta, delta) / (swirl.z * swirl.z));
            float c = cos(angle), s = sin(angle);
            st = swirl.xy + float2(c*delta.x - s*delta.y, s*delta.x + c*delta.y) / aspect;
        }
    }
    float2 uv = (st * 2. - 1.) * aspect + (mouse - .5) * .1;
    float d = -.5 * time;
    float a = 0.;
    for (int i = 0; i < 8; i++) {
        float n = float(i);
        a += cos(n - d - a * uv.x);
        d += sin(uv.y * n + a);
    }
    d += .5 * time;
    float3 col = float3(cos(uv * float2(d,a)) * .6 + .4, cos(a+d)*.5 + .5);
    col = cos(col * cos(float3(d,a,2.5)) * .5 + .5);
    float2 dist = (pos - pointer.xy) * aspect;
    col *= 1. + pointer.z * .24 * exp(-dot(dist,dist) / .09);
    float luma = dot(col, float3(.2126,.7152,.0722));
    float light = clamp(.62 + (luma - .82) * 2.15 * strength, 0., 1.);
    float3 shade = mix(float3(.69,.735,.78), float3(.043,.060,.084), night);
    float3 shine = mix(float3(.966,.977,.987), float3(.187,.224,.264), night);
    return half4(mix(shade, shine, light), 1.);
}
"""
