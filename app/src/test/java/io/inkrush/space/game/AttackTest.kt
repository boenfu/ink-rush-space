package io.inkrush.space.game

import com.pico.spatial.core.math.Vector3 as V
import org.junit.Assert.*
import org.junit.Test

class AttackTest {
    private val game=Round()
    private fun until(check: ()->Boolean) {
        repeat(300) {
            if (check()) return
            game.tick(.025f,true)
        }
        fail("No attack event within 7.5s")
    }
    private fun start() {
        game.load(Ink.FAN)
        game.fire(Ray(V.ZERO,V.UP))
        until { game.attack.charging!=null }
    }
    @Test fun chargeThenProjectileThenRecoverableDamage() {
        start()
        assertEquals(3,game.attack.shield)
        repeat(10) { game.tick(.1f,false) }
        assertNotNull(game.attack.charging)
        until { game.attack.orb!=null }
        val z=game.attack.orb!!.z
        game.tick(.12f,true)
        assertTrue(game.attack.orb!!.z>z)
        until { game.attack.damage>0 }
        assertTrue(game.attack.stain!=null)
        val stain=game.attack.stain!!
        assertEquals(game.attack.color,stain.color)
        assertEquals(0f,stain.age,.001f)
        repeat(12) { game.tick(.04f,true) }
        assertTrue(stain.age>.4f)
        assertEquals(2,game.attack.shield)
        assertEquals(Phase.PLAY,game.phase)
        game.foes.forEach { it.reset(12f) }
        until { game.attack.shield==3 }
        assertNull(game.attack.stain)
    }

    @Test fun poppingTheAttackerCancelsWindup() {
        start()
        game.attack.charging!!.retreat()
        repeat(54) { game.tick(.025f,true) }
        assertNull(game.attack.orb)
        assertNull(game.attack.stain)
        assertEquals(3,game.attack.shield)
    }

    @Test fun leaningClearOfTheAimedPositionDodgesTheBubble() {
        start()
        until { game.attack.orb!=null }
        repeat(50) { game.tick(.025f,true,V(.5f,0f,0f)) }
        assertNull(game.attack.orb)
        assertNull(game.attack.stain)
        assertEquals(3,game.attack.shield)
    }

    @Test fun repeatedHitsBreakTheShieldWithoutEndingPlay() {
        start()
        repeat(3) {
            until { game.attack.orb!=null }
            until { game.attack.damage>0 }
        }
        assertEquals(0,game.attack.shield)
        assertEquals(Phase.PLAY,game.phase)
        until { game.attack.shield==3 }
    }

    @Test fun sameFrameInterceptionKeepsLaunchPositionForAudio() {
        start()
        until { game.attack.orb!=null }
        val origin = game.attack.orb!!
        assertTrue(game.fire(Ray(V.ZERO,origin.normalize()))!!.parried)
        assertNull(game.attack.orb)
        assertEquals(origin,game.attack.launchedAt)
        game.tick(.016f,true)
        assertNull(game.attack.launchedAt)
    }

    @Test fun playerInkInterceptsFlyingBubble() {
        start()
        until { game.attack.orb!=null }
        val shot=game.fire(Ray(V.ZERO,game.attack.orb!!.normalize()))!!
        assertTrue(shot.parried)
        assertNull(game.attack.orb)
        repeat(58) { game.tick(.025f,true) }
        assertEquals(3,game.attack.shield)
        assertTrue(game.score>0)
    }
}
