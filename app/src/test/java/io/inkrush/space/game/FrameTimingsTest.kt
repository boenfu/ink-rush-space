package io.inkrush.space.game

import org.junit.Assert.*
import org.junit.Test

class FrameTimingsTest {
    @Test fun longIntervalBelongsToTheFrameThatCausedItEvenIfFoesDisappeared() {
        val meter=FrameTimings()
        meter.frame(1000L,3800,8,true,true,false)
        meter.frame(47000L,1100,3,false,false,true)
        meter.frame(58000L,1250,3,false,false,true)
        assertEquals(2,meter.all.samples)
        assertEquals(1,meter.all.over20)
        assertEquals(46000L,meter.crowd.longest)
        assertEquals(46000L,meter.firing.longest)
        assertEquals(46000L,meter.burst.longest)
        assertEquals(11000L,meter.laser.longest)
        assertEquals(4000,meter.all.p95WorkUs())
    }

    @Test fun pausesAndNewRoundsAreNotReportedAsMissedFrames() {
        val meter=FrameTimings()
        meter.frame(10L,510,7,false,false,true)
        meter.pause()
        repeat(101) {
            meter.frame(2000000L+it*16666L,if (it<95) 1220 else 9250,5,true,false,false)
        }
        assertEquals(100,meter.all.samples)
        assertEquals(0,meter.all.over20)
        assertEquals(1250,meter.firing.p95WorkUs())
        assertEquals(0,meter.laser.samples)
        meter.reset()
        meter.frame(9000000L,1800,0,false,false,false)
        assertEquals(0,meter.all.samples)
        assertEquals(0,meter.firing.p95WorkUs())
        assertEquals(0L,meter.all.longest)
    }
}
