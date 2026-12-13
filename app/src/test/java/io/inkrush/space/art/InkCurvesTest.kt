package io.inkrush.space.art

import com.pico.spatial.core.math.Vector3 as V
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class InkCurvesTest {
    @Test fun strokesMatchTheOriginalRibbonAtEverySampleIncludingBothEnds() {
        val stroke=InkStroke()
        val p=V(-.95f,1.7f,-5f)
        for (flat in listOf(true,false)) for (length in listOf(.025f,1.58f,TAU)) {
            val n=max(6,(length*7).toInt())
            val r=.19f
            val a=3.81f
            val width=.022f
            val x=if (flat) V.RIGHT else V.cross(p,V.UP).normalize()
            val y=if (flat) V.BACK else V.UP
            val reference=List(n+1) {
                val angle=a+length*it/n
                p+(x*cos(angle)+y*sin(angle))*r
            }
            stroke.arc(p,r,a,length,flat,n)
            var pairs=0
            stroke.edges(n,width,length<TAU,flat) { lx,ly,lz,rx,ry,rz ->
                val i=pairs++
                val center=reference[i]
                val tangent=reference[min(n,i+1)]-reference[max(0,i-1)]
                val normal=V.cross(tangent,if(flat) V.UP else center)
                val w=if (length<TAU) width*sqrt(max(0f,sin(.5f*TAU*i/n))) else width
                val side=normal*(w/max(.00001f,normal.length()))
                assertTrue((V(lx,ly,lz)-(center-side)).length()<.00003f)
                assertTrue((V(rx,ry,rz)-(center+side)).length()<.00003f)
            }
            assertEquals(n+1,pairs)
        }
    }

    @Test fun longFingerPathAndRepeatedPointsHaveFiniteEdges() {
        val stroke=InkStroke()
        repeat(256) { stroke.point(it,V.UP) }
        var pairs=0
        stroke.edges(255,.012f,false,false) { x,y,z,a,b,c ->
            assertEquals(V.UP,V(x,y,z))
            assertEquals(V.UP,V(a,b,c))
            pairs++
        }
        assertEquals(256,pairs)
    }

    @Test fun everyRingOfTheInkCrownUsesTheSameMovingOutline() {
        val outline=BurstOutline()
        for (age in listOf(0f,.3f,1f)) {
            outline.update(age,1.52f,-.83f)
            for (j in 0..40) {
                val a=TAU*j/40
                val expected=sin(a*6f+.8f*age+1.52f)*.58f+cos(a*9f+.83f)*.29f+.13f*sin(a*13f)
                assertEquals(expected,outline.lobes[j],.00001f)
            }
        }
    }
}
