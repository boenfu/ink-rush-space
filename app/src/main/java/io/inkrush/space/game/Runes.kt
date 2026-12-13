package io.inkrush.space.game

import com.pico.spatial.core.math.Vector3 as V
import kotlin.math.*

enum class Ink(val rounds: Int, val cooldown: Float, val label: String, val rgb: Int, val glyph: String) {
    WAVE(20, .105f, "爆破", 0x32dfcc,"○"),
    FAN(24, .091f, "散射", 0xffb649,"V"),
    VOLT(15, .126f, "连锁", 0xff5688,"Z"),
    BASIC(0, .116f, "水弹", 0x86d8ff,"∞")
}

class Pinch {
    var down = false
        private set

    fun update(gap: Float) {
        // Two thresholds prevent chatter as the fingertips separate.
        down = gap < if (down) .039f else .024f
    }
}

// The pen and recognizer share a two-dimensional stroke threshold in metres.
private const val MIN_SPAN = .026f
private fun List<V>.width() = maxOf { it.x } - minOf { it.x }
private fun List<V>.height() = maxOf { it.y } - minOf { it.y }

class Pen {
    private val pinch = Pinch()
    val path = mutableListOf<V>()
    var tooSmall = false
        private set
    val circleClosed get() = path.size>=8 && recognize(path)==Ink.WAVE
    var rejected = false
        private set

    fun sample(point: V?, gap: Float): Ink? {
        rejected = false
        if (point == null) {
            path.clear()
            pinch.update(1f)
            return null
        }
        pinch.update(gap)
        if (pinch.down) {
            val last = path.lastOrNull()
            if (last==null || hypot(point.x-last.x,point.y-last.y) >= .0025f) {
                if (path.size < 256) path.add(point)
            }
            return null
        }
        if (path.isEmpty()) return null
        val ink = recognize(path)
        rejected = ink == null
        tooSmall = rejected && max(path.width(),path.height()) < MIN_SPAN
        path.clear()
        return ink
    }
}

// Work in the vertical plane facing the player. Sample by distance, not frame rate.
fun recognize(path: List<V>): Ink? {
    if (path.size < 3) return null
    val left = path.minOf { it.x }
    val bottom = path.minOf { it.y }
    val w = path.width()
    val h = path.height()
    if (min(w,h) < .016f || max(w,h) < MIN_SPAN || w/h !in .4f..2.4f) return null
    val p = path.map { V((it.x-left)/w, (it.y-bottom)/h, 0f) }
    val distance = FloatArray(p.size)
    for (i in 1..p.lastIndex) distance[i] = distance[i-1] + (p[i]-p[i-1]).length()
    val length = distance.last()
    if (length !in 2f..4.65f) return null
    var edge = 1
    val samples = List(33) { k ->
        val d = length * k / 32f
        while (distance[edge] < d && edge < p.lastIndex) edge++
        val t = (d - distance[edge-1]) / (distance[edge]-distance[edge-1]).coerceAtLeast(.0001f)
        p[edge-1] + (p[edge]-p[edge-1])*t
    }
    val a = samples.first()
    val b = samples.last()
    if ((a-b).length() < .45f && length in 2.5f..4.15f) {
        val radialError = samples.sumOf { abs(hypot(it.x-.5f,it.y-.5f)-.5f).toDouble() }
        if (radialError / samples.size < .09) return Ink.WAVE
    }
    val stroke = if (a.x < b.x) samples else samples.reversed()
    if (stroke.first().y < .62f || stroke.first().x > .34f || stroke.last().x < .66f) return null
    val isV = stroke.last().y > .62f
    if (!isV && stroke.last().y > .38f) return null
    var error = 0f
    for ((i, point) in stroke.withIndex()) {
        val t = i / 32f
        val expected = when {
            isV -> V(t, abs(2f*t-1f), 0f)
            t < .293f -> V(t/.293f,1f,0f)
            t > .707f -> V((t-.707f)/.293f,0f,0f)
            else -> V((.707f-t)/.414f,(.707f-t)/.414f,0f)
        }
        error += (point - expected).length()
    }
    if (error / samples.size > .196f) return null
    return if (isV) Ink.FAN else Ink.VOLT
}
