package io.inkrush.space.art

import org.junit.Assert.*
import org.junit.Test

class BeamTest {
    @Test fun oversizedLaunchAndFinisherLeaveTheMiddleClear() {
        val idle=beamForce(1.33f)
        assertTrue(idle in .8f..1.15f)
        assertTrue(beamForce(.065f)>1.6f*idle)
        assertTrue(beamForce(2.72f)<.8f*idle)
        assertTrue(beamForce(2.85f)>1.6f*idle)
        assertEquals(0f,beamForce(3f),.001f)
        for (i in 0..300) assertTrue(beamForce(i*.01f) in 0f..2.15f)
    }

    @Test fun lensInkSlidesToTheEdgeThenDisappearsWithoutBlockingAim() {
        for(i in 0..140) {
            val t=i*.01f
            assertTrue(stainAlpha(t) in 0f..1f)
            for(radius in listOf(.031f,.17f,.34f)) {
                val center=stainCenter(.041f,radius,t)
                assertTrue(center-radius>=.118f)
                assertEquals(.92f,stainCenter(.92f,radius,t),.0001f)
            }
        }
        assertTrue(stainAlpha(.11f)>.82f)
        assertTrue(stainAlpha(1.07f)<.64f)
        assertEquals(0f,stainAlpha(1.41f),0f)
    }
}
