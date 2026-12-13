package io.inkrush.space.game

import com.pico.spatial.core.math.Vector3 as V
import org.junit.Assert.*
import org.junit.Test

class RoundTest {
    private val game = Round()
    private val front = Ray(V.ZERO,V.BACK)
    private fun place(vararg positions: V) {
        game.foes.forEachIndexed { i, f ->
            f.hp = if (i in positions.indices) 1 else 0
            if (f.hp > 0) f.at = positions[i]
        }
    }

    @Test fun noTimerBeforeFirstShotAndNoAmmoUntilDrawing() {
        assertNull(game.fire(front))
        game.load(Ink.WAVE)
        repeat(80) { game.tick(.1f, true) }
        assertEquals(Phase.READY,game.phase)
        assertEquals(60f,game.seconds,0f)
        assertTrue(game.foes.any { it.hp > 0 })
        game.fire(front)
        assertEquals(Phase.PLAY,game.phase)
        assertEquals(Ink.WAVE.rounds-1,game.ammo)
        assertNull(game.fire(front))
        repeat(80) { game.tick(.1f,false) }
        assertEquals(60f,game.seconds,0f)
    }

    @Test fun raySelectsClosestInFrontAndWaveDamagesOnlyLocalGroup() {
        game.load(Ink.WAVE)
        place(V(0f,0f,-6f), V(0f,0f,-3f), V(.87f,.21f,-3.2f), V(0f,0f,1f))
        assertSame(game.foes[1],game.target(front))
        val shot = game.fire(front)!!
        assertEquals(2,shot.hits.size)
        assertEquals(listOf(1,0,0,1),game.foes.take(4).map { it.hp })
        assertEquals(2,game.streak)
        assertTrue(game.score >= 200)
    }

    @Test fun fanHasThreeDifferentRaysAndCannotTripleHitOneFoe() {
        game.load(Ink.FAN)
        place(V(-.85f,0f,-3f), V(0f,0f,-3f), V(.85f,0f,-3f))
        val shot = game.fire(front)!!
        assertEquals(3,shot.lines.size)
        assertEquals(3,shot.hits.size)
        game.tick(.5f,true)
        place(V(0f,0f,-1f))
        game.foes.first().hp = 3
        assertEquals(1,game.fire(front)!!.hits.size)
        assertEquals(2,game.foes.first().hp)
    }

    @Test fun boltJumpsBetweenDistinctNeighborsAndNeverAutoHitsOnMiss() {
        game.load(Ink.VOLT)
        place(V(0f,0f,-3f),V(1.8f,0f,-3f),V(3.6f,0f,-3f),V(4.2f,0f,-3f))
        val shot = game.fire(front)!!
        assertEquals(3,shot.hits.size)
        assertEquals(3,shot.lines.size)
        assertEquals(shot.lines.first().end,shot.lines[1].start)
        val earned = game.score
        game.tick(.6f,true)
        assertTrue(game.fire(Ray(V.ZERO,V.UP))!!.hits.isEmpty())
        assertEquals(earned,game.score)
        assertEquals(0,game.streak)
    }

    @Test fun roundEndsOnceThenNewRuneStartsFresh() {
        game.load(Ink.VOLT)
        repeat(Ink.VOLT.rounds) {
            game.fire(front)
            game.tick(.65f,true)
        }
        assertEquals(0,game.ammo)
        assertEquals(Ink.BASIC,game.fire(front)!!.ink)
        repeat(610) { game.tick(.1f,true) }
        assertEquals(Phase.END,game.phase)
        assertEquals(0f,game.seconds,0f)
        assertNull(game.fire(front))
        game.load(Ink.FAN)
        assertEquals(Phase.READY,game.phase)
        assertEquals(0,game.score)
        assertEquals(60f,game.seconds,0f)
    }
}
