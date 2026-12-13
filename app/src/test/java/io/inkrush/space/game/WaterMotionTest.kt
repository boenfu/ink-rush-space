package io.inkrush.space.game

import com.pico.spatial.core.math.Vector3 as V
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.cos

class WaterMotionTest {
    @Test fun simulationAndVisualsTrackTheSameFallingDrop() {
        val at=V(-2f,2.67f,-7f)
        val tide=Tide()
        tide.burst(at,0xab2348,.45f)
        tide.tick(.13f)
        val d=tide.drops.first()
        var p=at
        var v=V(d.vx,d.vy+.13f*9.81f,d.vz)
        for (i in 0..30) {
            val dt=if (i==0) .13f else 1f/90
            if (i>0) tide.tick(dt)
            v -= V.UP*(dt*9.81f)
            p += v*dt
            assertEquals(p.x,d.x,.00001f)
            assertEquals(p.y,d.y,.00001f)
            assertEquals(p.z,d.z,.00001f)
        }
    }

    @Test fun ripplesKeepTheirShapeAtEveryAgeAndDistance() {
        val ripple=Splash(V.ZERO,0x6718cd,1.91f)
        for (step in 0..50) {
            ripple.age=step*.034f
            for (ix in 0..420) {
                val distance=ix*.013f
                val q=(ripple.front-distance)*3.6f
                val expected=if (q < -1f || q>4f || ripple.age>1.62f) 0f else
                    .138f*ripple.power*(1f-ripple.age/1.62f)*cos(q*1.95f)/(1f+q*q)
                assertEquals(expected,ripple.height(distance),.00002f)
            }
        }
    }

    @Test fun simultaneousPopsStayWithinTheParticleBudgetAndDrain() {
        val tide=Tide()
        val p=V(0f,.1f,-3.2f)
        repeat(60) {
            repeat(10) { tide.burst(p,0x33cccc,.39f) }
            tide.spray(p,0xff67ab,1.5f)
            tide.tick(.02f)
            assertTrue(tide.drops.size<=100)
            assertTrue(tide.splashes.size<=22)
        }
        repeat(280) { tide.tick(.025f) }
        assertTrue(tide.bursts.isEmpty() && tide.splashes.isEmpty() && tide.drops.isEmpty())
    }
}
