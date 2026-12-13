package io.inkrush.space.game

import com.pico.spatial.core.math.Vector3 as V
import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test

class RunesTest {
    private val ring = (0..39).map { V(cos(it*.16f), sin(it*.16f), 0f) * .075f }
    private val vee = listOf(V(-.09f,.08f,0f), V(0f,-.08f,0f), V(.09f,.08f,0f))
    private val zig = listOf(vee[0], vee[2], -vee[2], -vee[0])

    @Test fun bottleCapStrokesWorkBothWaysAtThirtyOrSixtyHertz() {
        for (hz in listOf(30,60)) for ((shape,ink) in listOf(ring to Ink.WAVE,vee to Ink.FAN,zig to Ink.VOLT)) {
            val path = if (shape===ring) (0..hz/2).map { i ->
                V(cos(12.56637f*i/hz),sin(12.56637f*i/hz),0f)*.015f
            } else shape.zipWithNext().flatMap { (a,b) ->
                (0..hz/6).map { (a+(b-a)*(it*6f/hz))*.18f }
            }
            for (points in listOf(path,path.reversed())) {
                val pen = Pen()
                points.forEachIndexed { i,p ->
                    pen.sample(p+V(.0006f*sin(i*2f),.0007f*cos(i*2f),.008f*sin(i*.9f)),.016f)
                }
                assertEquals(ink==Ink.WAVE,pen.circleClosed)
                assertEquals(ink,pen.sample(V.ZERO,.072f))
            }
        }
    }

    @Test fun restingHandAndDepthDriftNeverLoadInk() {
        val pen=Pen()
        repeat(90) { i -> pen.sample(V(.002f*cos(i*2f),.003f*sin(i*2f),i*.001f),.017f) }
        assertNull(pen.sample(V.ZERO,.075f))
        assertTrue(pen.tooSmall)
    }

    @Test fun worksInEitherDirectionAndAtDifferentScales() {
        for ((shape, ink) in listOf(ring to Ink.WAVE, vee to Ink.FAN, zig to Ink.VOLT)) {
            assertEquals(ink, recognize(shape))
            assertEquals(ink, recognize(shape.reversed().map { it * .62f + V(-.2f,.14f,-.6f) }))
        }
    }

    @Test fun toleratesAnOpenLoopSlantUnevenSpeedAndDepthNoise() {
        assertEquals(Ink.WAVE, recognize(ring.dropLast(4)))
        for ((shape, ink) in listOf(vee to Ink.FAN, zig to Ink.VOLT)) {
            val path = shape.zipWithNext().flatMapIndexed { i, (a,b) ->
                (0..(i+1)*9).map { j ->
                    val p = a + (b-a) * (j / ((i+1)*9f))
                    V(p.x + .18f*p.y, p.y + .003f*sin(j.toFloat()), .033f*cos(j*.19f))
                }
            }
            assertEquals(ink, recognize(path))
        }
    }

    @Test fun tapsSmallLoopsSwipesAndScribblesGiveNoAmmo() {
        for (path in listOf(emptyList(), listOf(V.ZERO), ring.map { it * .16f },
            listOf(vee.first(), vee.last()), ring + ring, vee + vee.reversed(), zig.map { V(it.x,-it.y,0f) })) {
            assertNull(recognize(path))
        }
    }

    @Test fun pinchHysteresisAndLostTrackingNeverCompleteAPartialRune() {
        val pen = Pen()
        for (p in ring) assertNull(pen.sample(p,.019f))
        assertNull(pen.sample(ring.last(),.031f))
        assertFalse(pen.path.isEmpty())
        assertNull(pen.sample(null,0f))
        assertTrue(pen.path.isEmpty())
        assertNull(pen.sample(ring.last(),.055f))
        for (p in ring) pen.sample(p,.018f)
        assertEquals(Ink.WAVE, pen.sample(ring.last(),.055f))
        assertNull(pen.sample(ring.last(),.055f))
    }
}
