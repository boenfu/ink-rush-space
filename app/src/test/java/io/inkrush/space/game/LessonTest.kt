package io.inkrush.space.game

import com.pico.spatial.core.math.Vector3 as V
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class LessonTest {
    val game = Round()
    val input = Controls(game, firstTime = true)
    val lesson get() = input.lesson
    val left = Tip(V(-.16f,-.06f,-.5f),.07f)
    val right = Tip(V(.18f,-.09f,-.5f),.07f)
    val pinched = right.copy(gap=.016f)
    fun frame(l: Tip?=left,r: Tip?=right,aim: V=V.BACK) =
        input.update(.04f,HandsFrame(l,r,aim),V.ZERO,0f)
    fun ring(size: Float=.082f) {
        for (i in 0..48) {
            val a = i*6.283f/48
            frame(Tip(left.point+V(cos(a),sin(a),0f)*size,.012f))
        }
    }

    @Test fun waitingIsFreeAndLostHandsDoNotGenerateLoads() {
        repeat(300) { frame(null,null) }
        assertTrue(lesson.active)
        assertEquals(Phase.TITLE,game.phase)
        repeat(105) { frame() }
        assertEquals(Prompt.PINCH,lesson.prompt)
        ring(.008f)
        frame()
        assertEquals(Prompt.SMALL,lesson.prompt)
        ring(.015f)
        assertEquals(Prompt.RELEASE,lesson.prompt)
        frame(null)
        assertEquals(0,game.ammo)
        assertEquals(Phase.TITLE,game.phase)
    }

    @Test fun successfulPracticeIsFreeAndCannotStartRoundByHolding() {
        repeat(105) { frame() }
        ring()
        frame()
        assertEquals(Phase.PRACTICE,game.phase)
        val target = game.foes.single { it.hp>0 }
        assertEquals(Kind.MANTA,target.kind)
        repeat(125) { frame(aim=V.RIGHT) }
        repeat(30) { assertNull(frame(r=pinched,aim=V.RIGHT)) }
        assertEquals(60f,game.seconds,0f)
        assertEquals(Ink.WAVE.rounds,game.ammo)
        val aim = target.at-right.point
        repeat(24) { frame(aim=aim) }
        assertEquals(Prompt.FIRE,lesson.prompt)
        assertTrue(frame(r=pinched,aim=aim)!!.hits.single().popped)
        assertEquals(Prompt.HIT,lesson.prompt)
        repeat(550) { frame(r=pinched,aim=aim) }
        assertFalse(lesson.active)
        assertEquals(Phase.TITLE,game.phase)
        assertEquals(0,game.score)
        assertEquals(60f,game.seconds,0f)
        ring()
        frame()
        assertEquals(Phase.READY,game.phase)
    }

    @Test fun aimWobbleDoesNotRestartSpokenInstructions() {
        ring()
        frame()
        val aim = game.foes.single { it.hp>0 }.at-right.point
        repeat(20) { frame(aim=aim) }
        assertEquals(Prompt.FIRE,lesson.prompt)
        frame(aim=V.RIGHT)
        assertEquals(Prompt.FIRE,lesson.prompt)
        repeat(30) { frame(aim=V.RIGHT) }
        assertEquals(Prompt.AIM,lesson.prompt)
        repeat(40) { frame(r=null) }
        assertEquals(Prompt.HANDS,lesson.prompt)
        assertEquals(Ink.WAVE.rounds,game.ammo)
    }

    @Test fun quickReloadAfterPracticeKeepsFirstPointAndStartsARealRound() {
        ring()
        frame()
        val aim = game.foes.single { it.hp>0 }.at-right.point
        repeat(20) { frame(aim=aim) }
        frame(r=pinched,aim=aim)
        repeat(110) { frame() }
        assertEquals(Prompt.OPTIONS,lesson.prompt)
        ring()
        frame()
        assertFalse(lesson.active)
        assertEquals(Phase.READY,game.phase)
        assertEquals(0,game.score)
        assertEquals(Ink.WAVE.rounds,game.ammo)
    }

    private fun look(item: Choice) {
        repeat(25) { input.update(.04f,HandsFrame(null,null,null),V.ZERO,0f,Ray(V.ZERO,item.position.normalize())) }
        repeat(10) { frame(null,null) }
    }

    @Test fun menuSkipsMidPracticeAndReplaysManuallyOnly() {
        ring()
        frame()
        repeat(70) { frame(r=pinched,aim=V.RIGHT) }
        assertTrue(lesson.active)
        look(Choice.SKIP)
        assertFalse(lesson.active)
        assertEquals(Phase.TITLE,game.phase)
        assertTrue(game.foes.none { it.hp>0 })
        repeat(210) { frame(r=pinched) }
        assertFalse(lesson.active)
        look(Choice.GUIDE)
        assertEquals(Prompt.HELLO,lesson.prompt)
    }

    @Test fun introductionIsConsumedOnDisplayIncludingLegacySaves() {
        assertTrue(autoGuide(seen=false,trained=false,best=0))
        assertFalse(autoGuide(seen=true,trained=false,best=0))
        assertFalse(autoGuide(seen=false,trained=true,best=0))
        assertFalse(autoGuide(seen=false,trained=false,best=350))
    }
}
