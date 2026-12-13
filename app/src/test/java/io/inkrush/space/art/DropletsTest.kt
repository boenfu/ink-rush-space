package io.inkrush.space.art

import org.junit.Assert.*
import org.junit.Test

class DropletsTest {
    @Test fun inkIsSmallNearTheFingertipAndAtFullSizeNearTarget() {
        assertTrue(projectedRadius(.11f,.39f)<.017f)
        assertEquals(.11f,projectedRadius(.11f,3.5f),.0001f)
        assertEquals(0f,projectedRadius(.11f,-.1f),.0001f)
        assertEquals(.013f,projectedRadius(.013f,.6f),.0001f)
    }

    @Test fun closedSmoothSurfaceAcrossEveryDropWithNoCrossConnections() {
        val ball = Sphere()
        val n = ball.normals.size
        assertTrue(n>60)
        assertTrue(ball.normals.all { kotlin.math.abs(it.length()-1f)<.001f })
        val indices = ball.indices(212)
        assertEquals(212*(n-2)*6,indices.size)
        val edges = mutableMapOf<Pair<Int,Int>,Int>()
        for (i in indices.indices step 3) {
            val vertices = List(3) { indices[i+it].toInt() and 65535 }
            assertTrue(vertices.all { it/n==i/((n-2)*6) })
            if (vertices.first()>=n) continue
            for (j in vertices.indices) {
                val p = vertices[j]
                val q = vertices[(j+1)%3]
                val key = minOf(p,q) to maxOf(p,q)
                edges[key] = (edges[key] ?: 0)+1
            }
        }
        assertTrue(edges.isNotEmpty() && edges.values.all { it==2 })
    }
}
