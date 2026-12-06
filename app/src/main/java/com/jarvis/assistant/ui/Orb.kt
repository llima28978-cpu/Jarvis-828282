package com.jarvis.assistant.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import com.jarvis.assistant.core.Mode
import com.jarvis.assistant.core.UiState
import kotlin.math.*
import kotlin.random.Random

val Cyan = Color(0xFF00E5FF)

private const val COUNT = 1100

private class Particle(val x: Float, val y: Float, val z: Float, val core: Float, val v: Float, val phase: Float)

/** Nuvem de partículas e as ligações entre elas. Calculada uma única vez. */
private class Cloud {
    private val random = Random(7)
    val particles: List<Particle>
    val links: IntArray

    private fun unit(x: Float, y: Float, z: Float): FloatArray {
        val l = sqrt(x * x + y * y + z * z).coerceAtLeast(1e-6f)
        return floatArrayOf(x / l, y / l, z / l)
    }

    private fun direction(): FloatArray {
        val y = random.nextFloat() * 2f - 1f
        val a = random.nextFloat() * 2f * PI.toFloat()
        val r = sqrt(1f - y * y)
        return floatArrayOf(cos(a) * r, y, sin(a) * r)
    }

    init {
        // Quatro anéis concentram partículas e formam os filamentos brilhantes.
        val rings = List(4) {
            val n = direction()
            val a = unit(-n[1], n[0], 0.001f)
            val b = floatArrayOf(n[1] * a[2] - n[2] * a[1], n[2] * a[0] - n[0] * a[2], n[0] * a[1] - n[1] * a[0])
            a to b
        }
        particles = List(COUNT) { i ->
            val d = if (i % 5 < 2) {
                val (a, b) = rings[(i / 5) % 4]
                val t = random.nextFloat() * 2f * PI.toFloat()
                val j = direction()
                val p = FloatArray(3) { k -> a[k] * cos(t) + b[k] * sin(t) + j[k] * 0.05f }
                unit(p[0], p[1], p[2])
            } else direction()
            val u = random.nextFloat()
            Particle(d[0], d[1], d[2], 0.04f + u * u * u * u * 1.25f, random.nextFloat(),
                random.nextFloat() * 2f * PI.toFloat())
        }

        fun dot(i: Int, j: Int): Float {
            val a = particles[i]; val b = particles[j]
            return a.x * b.x + a.y * b.y + a.z * b.z
        }
        val pairs = mutableListOf<Int>()
        for (i in 0 until COUNT) {
            val near = mutableListOf<Pair<Float, Int>>()
            for (j in i + 1 until COUNT) {
                val s = dot(i, j)
                if (s > 0.92f) near.add(s to j)
            }
            near.sortByDescending { it.first }
            near.take(5).forEach { pairs.add(i); pairs.add(it.second) }
        }
        var long = 0
        while (long < 340) {
            val i = random.nextInt(COUNT)
            val j = random.nextInt(COUNT)
            val s = dot(i, j)
            if (s > 0.55f && s < 0.88f) {
                pairs.add(i); pairs.add(j); long++
            }
        }
        links = pairs.toIntArray()
    }
}

/** Valores animados que mudam suavemente entre os estados. */
private class Motion {
    var time = 0f
    var spin = 0f
    var shell = 0f
    var scale = 0.85f

    fun step(dt: Float, mode: Mode, level: Float) {
        time += dt
        spin += dt * when (mode) {
            Mode.THINKING -> 1.6f
            Mode.SPEAKING -> 0.35f
            Mode.LISTENING -> 0.45f
            Mode.IDLE -> 0.22f
            Mode.OFF -> 0.05f
        }
        val targetShell = when (mode) {
            Mode.THINKING, Mode.SPEAKING -> 1f
            Mode.LISTENING -> 0.12f
            else -> 0f
        }
        val targetScale = when (mode) {
            Mode.SPEAKING ->
                if (level > 0.02f) 1.7f + level * 1.1f else 2.1f + 0.16f * sin(time * 5f) + 0.08f * sin(time * 11f)
            Mode.THINKING -> 0.95f
            Mode.LISTENING -> 1.05f + level * 0.35f
            Mode.IDLE -> 0.85f
            Mode.OFF -> 0.7f
        }
        val ease = 1f - exp(-dt * (if (level > 0.02f) 10f else 3.5f))
        shell += (targetShell - shell) * ease
        scale += (targetScale - scale) * ease
    }
}

/** Núcleo compacto em repouso; ao responder, abre-se numa teia que toma a tela. */
@Composable
fun Orb(mode: Mode, modifier: Modifier = Modifier) {
    val current by rememberUpdatedState(mode)
    val cloud = remember { Cloud() }
    val motion = remember { Motion() }
    var frame by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = if (last == 0L) 0f else ((now - last) / 1e9f).coerceAtMost(0.05f)
                last = now
                motion.step(dt, current, UiState.level)
                UiState.level *= exp(-dt * 3f)
                frame = now
            }
        }
    }
    val sx = remember { FloatArray(COUNT) }
    val sy = remember { FloatArray(COUNT) }
    val sz = remember { FloatArray(COUNT) }

    Canvas(modifier.clipToBounds()) {
        frame // a leitura faz o desenho se repetir a cada quadro
        val t = motion.time
        val shell = motion.shell
        val alpha = if (mode == Mode.OFF) 0.35f else 1f
        val c = Offset(size.width / 2, size.height / 2)
        val radius = min(size.width, size.height) * 0.32f * motion.scale
        val sinY = sin(motion.spin); val cosY = cos(motion.spin)
        val sinT = sin(0.4f); val cosT = cos(0.4f)

        cloud.particles.forEachIndexed { i, p ->
            val warp = 1f + 0.18f * sin(3f * p.x + 2f * p.y + t * 0.9f) +
                0.14f * sin(4f * p.y + 3f * p.z - t * 0.7f) + 0.10f * sin(6f * p.z + t * 1.3f)
            val core = p.core * (1f + 0.15f * sin(t * 1.5f + p.phase))
            val r = core + (warp * (0.9f + 0.2f * p.v) - core) * shell
            val x1 = p.x * cosY + p.z * sinY
            val z1 = p.z * cosY - p.x * sinY
            val y2 = p.y * cosT - z1 * sinT
            val z2 = p.y * sinT + z1 * cosT
            val k = r * 3f / (3f - z2 * r * 0.6f)
            sx[i] = c.x + x1 * k * radius
            sy[i] = c.y + y2 * k * radius
            sz[i] = z2
        }

        val glow = radius * (0.55f + 0.7f * shell)
        drawCircle(
            Brush.radialGradient(
                listOf(Cyan.copy(alpha = (0.38f - 0.28f * shell) * alpha), Color.Transparent),
                center = c, radius = glow,
            ), glow, c,
        )

        // Ligações em três faixas de profundidade; as longas só aparecem com a esfera aberta.
        val lines = List(3) { ArrayList<Offset>(2048) }
        val limit = radius * (0.17f + 3f * shell)
        val limit2 = limit * limit
        val links = cloud.links
        for (n in links.indices step 2) {
            val i = links[n]; val j = links[n + 1]
            val dx = sx[i] - sx[j]; val dy = sy[i] - sy[j]
            if (dx * dx + dy * dy > limit2) continue
            val band = (((sz[i] + sz[j]) / 2f + 1f) * 1.5f).toInt().coerceIn(0, 2)
            lines[band].add(Offset(sx[i], sy[i]))
            lines[band].add(Offset(sx[j], sy[j]))
        }
        val strength = (0.35f + 0.65f * shell) * alpha
        val lineAlpha = floatArrayOf(0.11f, 0.22f, 0.4f)
        lines.forEachIndexed { band, points ->
            drawPoints(points, PointMode.Lines, Color(0xFF23C8EB), strokeWidth = 0.7.dp.toPx(),
                alpha = lineAlpha[band] * strength, blendMode = BlendMode.Plus)
        }

        val dots = List(3) { ArrayList<Offset>(512) }
        for (i in 0 until COUNT) {
            val band = ((sz[i] + 1f) * 1.5f).toInt().coerceIn(0, 2)
            dots[band].add(Offset(sx[i], sy[i]))
        }
        dots.forEachIndexed { band, points ->
            drawPoints(points, PointMode.Points, Color(0xFF78EBFF), strokeWidth = (1.2f + 0.6f * band).dp.toPx(),
                cap = StrokeCap.Round, alpha = (0.35f + 0.28f * band) * alpha, blendMode = BlendMode.Plus)
        }
    }
}
