package io.inkrush.space.game

import com.pico.spatial.core.math.Vector3 as V
import org.junit.Assert.*
import org.junit.Test

class FeedbackTest {
    private val foes = listOf(Kind.DJ,Kind.PUNK,Kind.PUFF).mapIndexed { i,kind ->
        Foe(kind,i*.22f,.1f,0f).apply { reset(0f) }
    }
    private val hits = foes.map { Hit(it,it.at,it.kind.points,true,false,1) }
    private fun shot(ink: Ink) = Shot(ink,hits.map { Line(V.BACK,it.at) },hits)

    @Test fun chainLandsInOrderAndOnlyOnceEvenOnSlowFrames() {
        val fx = Feedback()
        fx.update(.02f,shot(Ink.VOLT))
        assertTrue(fx.impacts.isEmpty())
        assertTrue(fx.waiting(foes[0]))
        fx.update(.1f,null)
        assertEquals(hits.take(1),fx.impacts)
        assertFalse(fx.waiting(foes[0]))
        assertTrue(fx.waiting(foes[2]))
        fx.update(.1f,null)
        assertEquals(hits.drop(1),fx.impacts)
        fx.update(.1f,null)
        assertTrue(fx.impacts.isEmpty())
    }

    @Test fun simultaneousPopsAreOneChordAndNewShotsResetTheTrail() {
        val fx = Feedback()
        fx.update(.016f,shot(Ink.FAN))
        fx.update(.1f,null)
        assertEquals(hits,fx.impacts)
        fx.update(.2f,shot(Ink.WAVE))
        assertEquals(Ink.WAVE,fx.flights.last().shot.ink)
        assertEquals(0f,fx.flights.last().age,0f)
        assertTrue(fx.impacts.isEmpty())
    }

    @Test fun timeUpCancelsUnfinishedGesture() {
        val game = Round()
        val control = Controls(game)
        game.load(Ink.WAVE)
        game.fire(Ray(V.ZERO,V.BACK))
        game.tick(59.93f,true)
        for ((i,p) in listOf(V(-.2f,.1f,-.4f),V(-.1f,0f,-.4f),V(0f,.1f,-.4f),V.ZERO).withIndex()) {
            control.update(.02f,HandsFrame(Tip(p,if(i==3) .07f else .01f),null,null),V.ZERO,0f)
        }
        assertEquals(Phase.END,game.phase)
        assertNull(control.loaded)
    }
}
