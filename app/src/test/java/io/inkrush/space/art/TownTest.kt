package io.inkrush.space.art

import kotlin.math.hypot
import org.junit.Assert.*
import org.junit.Test

class TownTest {
    @Test fun distantShoreUsesOneBoundedColoredMeshAndKeepsTheArenaClear() {
        val m = townMesh()
        assertEquals(m.positions.size,m.colors!!.size)
        assertTrue(m.positions.size < 65535)
        assertTrue(m.triangleIndices.size/3 in 2000..14500)
        assertTrue(m.triangleIndices.all { it in m.positions.indices })
        assertTrue(m.positions.all { it.isFinite() && hypot(it.x,it.z)>12f })
        assertTrue(m.positions.any { it.x < -8f && it.y>0f && it.z < -14f })
        assertTrue(m.positions.any { it.x > 8f && it.y>0f && it.z < -14f })
        assertTrue(m.positions.any { it.z>0f })
        assertTrue(m.positions.any { it.x in 7f..16f && it.y>2f && it.z< -18f })
    }
}
