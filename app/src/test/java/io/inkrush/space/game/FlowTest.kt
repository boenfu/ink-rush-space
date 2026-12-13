package io.inkrush.space.game

import com.pico.spatial.core.math.Vector3 as V
import org.junit.Assert.*
import org.junit.Test

class FlowTest {
    private val game = Round()
    private val controls = Controls(game)
    private val left = Tip(V(-.16f,0f,-.5f),.07f)
    private val right = Tip(V(.16f,0f,-.5f),.07f)
    private val held = left.copy(gap=.01f)
    private fun frame(l: Tip?=left,r: Tip?=right) =
        controls.update(.02f,controls.grip.frame(l,r,V.BACK,V.UP),V.ZERO,0f)

    @Test fun gazeSelectsThePhysicalHandAndPinchingDoesNotOpenMenus() {
        fun look(item: Choice) = repeat(43) {
            controls.update(.02f,HandsFrame(null,null,null),V.ZERO,0f,Ray(V.ZERO,item.position.normalize()))
        }
        frame()
        assertEquals(Grip.LEFT,controls.grip)
        assertEquals(V.BACK,controls.ray!!.direction)
        repeat(145) { frame(held,right.copy(gap=.012f)) }
        assertFalse(controls.settings)
        frame()
        look(Choice.SETTINGS)
        assertTrue(controls.settings)
        repeat(14) { frame() }
        look(Choice.RIGHT)
        assertEquals(Grip.RIGHT,controls.grip)
        assertFalse(controls.settings)
        assertFalse(controls.lesson.active)
        frame()
        assertEquals(V.UP,controls.ray!!.direction)
        assertEquals(Phase.TITLE,game.phase)
        assertTrue(Prompt.FIRE.text(Grip.LEFT).contains("左手"))
        assertTrue(Prompt.FIRE.text(Grip.RIGHT).contains("右手"))
        assertTrue(Prompt.PINCH.text(Grip.LEFT).contains("右手"))
    }

    @Test fun bothNarrationsAreComplete() {
        for (grip in Grip.entries) for (cue in Prompt.entries) {
            val path=java.io.File("src/main/assets/voice/${cue.audio(grip)}.wav")
            assertTrue(path.toString(),path.length()>48_000L)
        }
    }
    @Test fun emptySpecialDoesNotStopHeldFireAndDrawingIsIndependent() {
        game.load(Ink.WAVE)
        frame()
        val shots = (0 until 250).mapNotNull { frame(held) }
        assertTrue(shots.size>=39)
        assertEquals(Ink.WAVE.rounds,shots.count { it.ink==Ink.WAVE })
        assertEquals(Ink.BASIC,shots.last().ink)
        val volley = (0..40).mapNotNull { i ->
            val x = i/200f-.1f
            frame(held,Tip(V(x,kotlin.math.abs(x)*2f,-.48f),.014f))
        }
        assertTrue(volley.size>=6)
        frame(held)
        assertEquals(Ink.FAN,game.ink)
        assertTrue((0..7).any { frame(held)?.ink==Ink.FAN })
    }

    @Test fun everySpawnIsDistantEvenAfterThePlayerStepsForward() {
        game.load(Ink.WAVE)
        game.fire(Ray(V.ZERO,V.UP))
        val eye=V(.41f,0f,-.95f)
        val seen = mutableSetOf<Kind>()
        repeat(1180) {
            game.tick(.05f,true,eye)
            for (f in game.foes) if(f.hp>0) {
                seen += f.kind
                assertTrue((f.at-eye).length()>=3.45f)
                if(f.age<.5f) assertTrue((f.at-eye).length()>=5.8f)
            }
        }
        assertEquals(Kind.entries.size,seen.size)
        assertTrue(Kind.DJ.hp>=3)
    }

    @Test fun fastFollowupDoesNotEraseLateChainHits() {
        val hits = game.foes.take(3).map { Hit(it,it.at,20,false,false,1) }
        val fx = Feedback()
        fx.update(0f,Shot(Ink.VOLT,emptyList(),hits))
        val delivered = mutableListOf<Hit>()
        repeat(5) {
            fx.update(.05f,if(it==1) Shot(Ink.WAVE,emptyList(),emptyList()) else null)
            delivered.addAll(fx.impacts)
        }
        assertEquals(hits,delivered)
    }
}
