package io.inkrush.space.game

// Scene update cadence and application work, in microseconds. These are not display FPS.
// Only counters survive a frame. No hand, eye or headset poses are retained.
internal class FrameWindow {
    var samples=0
        private set
    var over20=0
        private set
    var longest=0L
        private set
    private val work=IntArray(401)

    fun add(interval: Long,workUs: Int) {
        samples++
        if (interval>20_000) over20++
        longest=maxOf(longest,interval)
        work[((workUs+249)/250).coerceAtMost(work.lastIndex)]++
    }

    fun p95WorkUs(): Int {
        var left=(samples*95+99)/100
        for (i in work.indices) {
            left-=work[i]
            if (left<=0) return i*250
        }
        return 0
    }

    fun clear() {
        samples=0
        over20=0
        longest=0
        work.fill(0)
    }

    override fun toString() = "$samples/${p95WorkUs()}/$longest/$over20"
}

internal class FrameTimings {
    val all=FrameWindow()
    val crowd=FrameWindow()
    val firing=FrameWindow()
    val burst=FrameWindow()
    val laser=FrameWindow()
    private var last=-1L
    private var cost=0
    private var crowded=false
    private var shooting=false
    private var popping=false
    private var beam=false

    fun pause() { last=-1L }

    fun reset() {
        pause()
        all.clear()
        crowd.clear()
        firing.clear()
        burst.clear()
        laser.clear()
    }

    // Attribute the interval until the next update to the frame we just drew.
    fun frame(startUs: Long,workUs: Int,foes: Int,firing: Boolean,burst: Boolean,laser: Boolean) {
        if (last>=0) {
            val dt=startUs-last
            all.add(dt,cost)
            if (crowded) crowd.add(dt,cost)
            if (shooting) this.firing.add(dt,cost)
            if (popping) this.burst.add(dt,cost)
            if (beam) this.laser.add(dt,cost)
        }
        last=startUs
        cost=workUs
        crowded=foes>=7
        shooting=firing
        popping=burst
        beam=laser
    }

    override fun toString() = "n/p95WorkUs/maxGapUs/over20ms all=$all crowd=$crowd firing=$firing burst=$burst laser=$laser"
}
