package io.inkrush.space.game

import com.pico.spatial.core.math.Vector3 as V
import org.junit.Assert.*
import org.junit.Test

class TideTest {
    @Test fun lampPulseTracksTheDownbeatOnlyWhilePlaying() {
        val g = Round()
        g.load(Ink.WAVE)
        assertEquals(0f,g.pulse,0f)
        g.fire(Ray(V.ZERO,V.UP))
        g.tick(.115f,true)
        assertTrue(g.pulse>.88f)
        val previous=g.pulse
        g.tick(.20f,false)
        assertEquals(previous,g.pulse,0f)
        g.tick(.2f,true)
        assertTrue(g.pulse<.10f)
        g.tick(60f/144f-.2f,true)
        assertTrue(g.pulse>.88f)
        g.tick(60f,true)
        assertEquals(0f,g.pulse,0f)
    }

    private val tide = Tide()
    private val at = V(.5f,.3f,-3.3f)

    @Test fun compressionSprayGravityDyeAndDissipation() {
        tide.burst(at,0xff4477,.35f)
        tide.tick(.06f)
        assertTrue(tide.drops.isEmpty())
        tide.tick(.08f)
        assertTrue(tide.drops.size>=12)
        assertTrue(tide.splashes.isEmpty())
        val drop = tide.drops.first()
        val up = drop.vy
        tide.tick(.08f)
        assertTrue(drop.vy < up)
        repeat(90) { tide.tick(.02f) }
        assertTrue(tide.drops.none { !it.foam })
        assertTrue(tide.splashes.any { it.rgb==0xff4477 && it.age>0 })
        repeat(240) { tide.tick(.02f) }
        assertTrue(tide.splashes.isEmpty())
        assertTrue(tide.drops.isEmpty())
    }

    @Test fun shockfrontReachesNearbyLightsBeforeDistantOnes() {
        tide.splash(at,0xff5544,1f)
        tide.tick(.25f)
        assertTrue(tide.wake(at.x+.8f,at.z)>.02f)
        assertEquals(0f,tide.wake(at.x+3f,at.z),.001f)
    }

    @Test fun limitsWorkEvenWhenSeveralGroupsPopTogether() {
        repeat(90) { tide.burst(at,0x12faab,.5f) }
        repeat(80) {
            tide.tick(.02f)
            assertTrue(tide.drops.size <= 180)
            assertTrue(tide.splashes.size <= 64)
        }
    }
}
