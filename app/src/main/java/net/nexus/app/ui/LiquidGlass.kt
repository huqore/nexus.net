package net.nexus.app.ui

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlin.math.abs

/**
 * Where the light comes from, driven by the device's gravity sensor (like iOS Liquid Glass:
 * tilt the phone and the speculars slide across every glass surface).
 * x: -1 (light from the left) .. 1 (right); y: 0 = light from the top edge .. 1 = from the bottom.
 * Read only inside draw lambdas, so a change redraws the glass without recomposition.
 */
object GlassLight {
    var x by mutableFloatStateOf(-0.35f)
    var y by mutableFloatStateOf(0.0f)
    /** Raw tilt from the sensor; [x]/[y] glide towards it every frame (see [GlassLightSensor]). */
    @Volatile internal var targetX = -0.35f
    @Volatile internal var targetY = 0f
}

/**
 * Tilt-driven light for Liquid Glass while the app is resumed. Deliberately lazy (owner: "very
 * insensitive, hyper smooth"): half the old sensitivity, a dead zone for hand tremor, and the light
 * glides to the new angle with a ~0.5 s time constant on the frame clock instead of jumping in
 * 0.012 steps per sensor event (that stepping read as the effect blinking on and off).
 */
@Composable
fun GlassLightSensor() {
    val ctx = LocalContext.current
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            val now = androidx.compose.runtime.withFrameNanos { it }
            val dt = if (last == 0L) 0.016f else ((now - last) / 1e9f).coerceIn(0.001f, 0.1f)
            last = now
            val k = 1f - kotlin.math.exp(-dt / 0.5f)
            val dx = GlassLight.targetX - GlassLight.x
            val dy = GlassLight.targetY - GlassLight.y
            if (abs(dx) > 0.0015f || abs(dy) > 0.0015f) {
                GlassLight.x += dx * k
                GlassLight.y += dy * k
            } else {
                kotlinx.coroutines.delay(120) // at rest: no per-frame work
                last = 0L
            }
        }
    }
    DisposableEffect(ctx, owner) {
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sm?.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        var sx = GlassLight.targetX
        var sy = GlassLight.targetY
        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                val g = SensorManager.GRAVITY_EARTH
                // Phone upright (gravity along -y of screen) -> light from the top edge.
                val tx = (-e.values[0] / g * 0.6f).coerceIn(-0.7f, 0.7f)
                val ty = (1f - (e.values[1] / g)).coerceIn(0f, 1f) * 0.45f
                // low-pass, then ignore tiny wobble
                sx += (tx - sx) * 0.05f
                sy += (ty - sy) * 0.05f
                if (abs(sx - GlassLight.targetX) > 0.02f) GlassLight.targetX = sx
                if (abs(sy - GlassLight.targetY) > 0.02f) GlassLight.targetY = sy
            }
            override fun onAccuracyChanged(s: Sensor?, a: Int) = Unit
        }
        fun start() { if (sensor != null) sm?.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI) }
        fun stop() { sm?.unregisterListener(listener) }
        val obs = LifecycleEventObserver { _, ev ->
            when (ev) {
                Lifecycle.Event.ON_RESUME -> start()
                Lifecycle.Event.ON_PAUSE -> stop()
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(obs)
        if (owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) start()
        onDispose {
            owner.lifecycle.removeObserver(obs)
            stop()
        }
    }
}

private fun Int.dp(scope: androidx.compose.ui.unit.Density): Float = with(scope) { this@dp.toFloat() * density }
