package io.inkrush.space.game

import com.pico.spatial.core.math.Vector3 as V
import org.junit.Assert.*
import org.junit.Test

class NavigationTest {
    private val game = Round()
    private val controls=Controls(game)
    private val eye=V(.42f,.14f,.19f)
    private fun look(c: Choice?,frames: Int=43) {
        val ray=c?.let { Ray(eye,(it.position-eye).normalize()) }
        repeat(frames) { controls.update(.02f,HandsFrame(null,null,null),eye,0f,ray) }
    }

    @Test fun glancingAndTrackingLossCannotConfirmAndDwellUsesTheRealEyeOrigin() {
        look(Choice.START,19)
        assertTrue(controls.menu.progress in .3f.. .7f)
        look(null,10)
        look(Choice.START,21)
        assertEquals(Phase.TITLE,game.phase)
        look(Choice.GUIDE,16)
        look(Choice.START)
        assertEquals(Phase.SELECT,game.phase)
        look(Choice.START,100)
        assertEquals(Phase.SELECT,game.phase)
        assertEquals(0,game.ammo)
        look(null)
        look(Choice.HOME)
        assertEquals(Phase.TITLE,game.phase)
    }
    @Test fun countdownRespectsPausesAndOnlyAdvancesOnWholeSecondBoundaries() {
        game.load(Ink.WAVE)
        game.fire(Ray(V.ZERO,V.UP))
        game.tick(49.9f,true)
        assertEquals(0,game.countdown)
        game.tick(.11f,true)
        assertEquals(10,game.countdown)
        game.tick(8f,false)
        assertEquals(10,game.countdown)
        for(i in 9 downTo 1) {
            game.tick(1f,true)
            assertEquals(i,game.countdown)
        }
        game.tick(1f,true)
        assertEquals(Phase.END,game.phase)
        assertEquals(0,game.countdown)
        assertFalse(game.newRecord)
        assertTrue(controls.choices.isEmpty())
        game.tick(2.25f,false)
        look(Choice.AGAIN)
        assertEquals(Phase.SELECT,game.phase)
    }
    @Test fun onlyStrictImprovementsEarnACelebrationAndResultsDoNotRepeat() {
        game.load(Ink.WAVE)
        game.fire(Ray(V.ZERO,game.foes.first().at.normalize()))
        game.tick(61f,true)
        assertTrue(game.newRecord)
        assertEquals(game.score,game.best)
        assertEquals(0,game.previousBest)
        game.tick(3f,true)
        assertEquals(0,game.previousBest)
        game.load(Ink.WAVE)
        assertFalse(game.newRecord)
        game.fire(Ray(V.ZERO,game.foes.first().at.normalize()))
        game.tick(61f,true)
        assertEquals(game.score,game.best)
        assertFalse(game.newRecord)
    }
}
