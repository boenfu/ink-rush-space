package io.inkrush.space.game

import com.pico.spatial.core.math.Vector3 as V
import org.junit.Assert.*
import org.junit.Test

class ControlsTest {
    private val game = Round()
    private val controls = Controls(game)
    private fun frame(pen: Tip? = null, trigger: Tip? = null, aim: V? = null) =
        controls.update(.016f, HandsFrame(pen,trigger,aim),V.ZERO,0f)

    @Test fun drawingThenAimingThenPinchingStartsTheClock() {
        val point = V(.14f,-.12f,-.5f)
        for (p in listOf(V(-.2f,.1f,-.4f),V(-.1f,0f,-.4f),V(0f,.1f,-.4f))) {
            frame(Tip(p,.01f))
        }
        frame(Tip(V.ZERO,.07f))
        assertEquals(Ink.FAN,game.ink)
        assertEquals(Phase.READY,game.phase)
        frame(trigger=Tip(point,.06f),aim=-point+game.foes.first().at)
        assertSame(game.foes.first(),game.target(controls.ray!!))
        val shot = frame(trigger=Tip(point,.018f),aim=V.RIGHT)
        assertTrue(shot!!.hits.isNotEmpty())
        assertEquals(Phase.PLAY,game.phase)
        frame()
        assertNull(controls.ray)
        assertTrue(controls.paused)
    }

    @Test fun pinchMustStartOpenButThenRepeatsUntilRelease() {
        game.load(Ink.VOLT)
        val closed = Tip(V(.16f,-.15f,-.5f),.02f)
        frame(trigger=closed)
        assertEquals(Ink.VOLT.rounds,game.ammo)
        frame(trigger=closed.copy(gap=.07f))
        frame(trigger=closed)
        assertEquals(Ink.VOLT.rounds-1,game.ammo)
        repeat(40) { frame(trigger=closed) }
        assertTrue(game.ammo<=Ink.VOLT.rounds-5)
    }
}
